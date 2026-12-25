package com.railtime.app.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.model.toRailError
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.TimetableRepository
import com.railtime.app.domain.repository.WidgetConfigRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/**
 * 明確區分「尚未完成設定」與「已就緒」兩種小工具狀態，
 * 徹底杜絕 Launcher 在按「套用」前搶先偽造預設 `台北 → 台南` 路線。
 */
sealed interface WidgetRenderState {
    data class Unconfigured(val appWidgetId: Int) : WidgetRenderState
    data class Ready(
        val config: WidgetConfig,
        val originStation: Station,
        val destinationStation: Station,
        val upcomingTrains: List<WidgetTrainItem>,
        val errorMessage: String? = null
    ) : WidgetRenderState
}

/**
 * 多實例桌面小工具協調器（響應式 StateFlow + 本地無網路自動推進架構）：
 * - 為每個 `appWidgetId` 維護獨立的 [StateFlow]，確保 Glance 活體會話期間任何
 *   「套用設定／手動刷新／RTC 推進」皆能透過 `collectAsState()` 即時重組，永不凍結舊快照。
 * - 同日時間推進與外觀／班次數修改 0 網路直接讀取本地輕量檔重繪；跨日或點擊 `↻` 才抓 API。
 */
class WidgetOrchestrator(
    private val appContext: Context,
    private val registry: TimetableProviderRegistry,
    private val widgetConfigRepository: WidgetConfigRepository,
    private val timetableRepository: TimetableRepository,
    private val scheduleStore: WidgetScheduleStore,
    private val advanceScheduler: WidgetAdvanceScheduler,
    private val clockProvider: ClockProvider
) {
    private val stateFlows = ConcurrentHashMap<Int, MutableStateFlow<WidgetRenderState>>()

    fun observeRenderState(appWidgetId: Int): StateFlow<WidgetRenderState> =
        stateFlowFor(appWidgetId).asStateFlow()

    /**
     * 從 Room DB 與本地檔同步指定小工具的響應式狀態（若尚未設定則設為 [WidgetRenderState.Unconfigured]，不打 API）。
     */
    suspend fun syncRenderState(appWidgetId: Int): WidgetRenderState {
        val state = loadRenderState(appWidgetId)
        stateFlowFor(appWidgetId).value = state
        return state
    }

    internal suspend fun loadRenderState(appWidgetId: Int): WidgetRenderState {
        val config = widgetConfigRepository.getByWidgetId(appWidgetId)
            ?: return WidgetRenderState.Unconfigured(appWidgetId)

        val provider = registry.getProvider(config.operator)
        val origin = registry.findStation(config.originStationId) ?: provider.defaultOrigin()
        val dest = registry.findStation(config.destinationStationId) ?: provider.defaultDestination()
        val now = clockProvider.nowDateTime()
        val todayIso = now.toLocalDate().toString()

        val cached = scheduleStore.read(appWidgetId)
        val validCache = cached?.takeIf {
            it.serviceDateIso == todayIso &&
                it.matchesRoute(config.operator.code, origin.id.raw, dest.id.raw)
        }

        val activeCache = validCache ?: run {
            val fetched = withTimeoutOrNull(10_000L) {
                fetchAndStoreTodaySchedule(config, origin, dest, now.toLocalDate())
            }
            if (fetched?.getOrNull() != null) {
                fetched.getOrThrow()
            } else {
                val errorMsg = fetched?.exceptionOrNull()?.toRailError()?.userMessage ?: "暫時無法載入時刻表"
                return WidgetRenderState.Ready(
                    config = config,
                    originStation = origin,
                    destinationStation = dest,
                    upcomingTrains = emptyList(),
                    errorMessage = errorMsg
                )
            }
        }

        val upcoming = WidgetAdvancePolicy.filterUpcoming(
            trains = activeCache.trains,
            now = now,
            displayCount = config.displayCount
        )
        val nextTrigger = WidgetAdvancePolicy.computeNextAdvanceEpochMillis(
            trains = activeCache.trains,
            now = now,
            zoneId = clockProvider.zoneId
        )
        advanceScheduler.scheduleAdvance(appWidgetId, nextTrigger)

        return WidgetRenderState.Ready(
            config = config,
            originStation = origin,
            destinationStation = dest,
            upcomingTrains = upcoming
        )
    }

    /**
     * 儲存小工具設定：更新 DB、視需要抓當日班表，立刻寫入對應 StateFlow 並通知 Glance 重繪。
     */
    suspend fun saveAndApplyConfig(config: WidgetConfig) {
        widgetConfigRepository.upsert(config)
        val todayIso = clockProvider.today().toString()
        val cached = scheduleStore.read(config.appWidgetId)
        val needFetch = cached == null ||
            cached.serviceDateIso != todayIso ||
            !cached.matchesRoute(
                config.operator.code,
                config.originStationId.raw,
                config.destinationStationId.raw
            )

        if (needFetch) {
            val provider = registry.getProvider(config.operator)
            val origin = registry.findStation(config.originStationId) ?: provider.defaultOrigin()
            val dest = registry.findStation(config.destinationStationId) ?: provider.defaultDestination()
            withTimeoutOrNull(10_000L) {
                fetchAndStoreTodaySchedule(config, origin, dest, clockProvider.today())
            }
        }
        syncRenderState(config.appWidgetId)
        updateSingleGlanceWidget(config.appWidgetId)
    }

    /**
     * 使用者點擊小工具右上角手動刷新 `↻`：強制向官方 API 重抓今日班表並推送最新 StateFlow。
     */
    suspend fun refreshSingleWidget(appWidgetId: Int) {
        val config = widgetConfigRepository.getByWidgetId(appWidgetId) ?: run {
            stateFlowFor(appWidgetId).value = WidgetRenderState.Unconfigured(appWidgetId)
            updateSingleGlanceWidget(appWidgetId)
            return
        }
        val provider = registry.getProvider(config.operator)
        val origin = registry.findStation(config.originStationId) ?: provider.defaultOrigin()
        val dest = registry.findStation(config.destinationStationId) ?: provider.defaultDestination()
        withTimeoutOrNull(10_000L) {
            fetchAndStoreTodaySchedule(config, origin, dest, clockProvider.today())
        }
        syncRenderState(appWidgetId)
        updateSingleGlanceWidget(appWidgetId)
    }

    /**
     * 接收 RTC 推進事件：先以本地檔重新計算最新未發車清單並推送 StateFlow，再觸發 Glance 重繪。
     */
    suspend fun advanceWidgetLocally(appWidgetId: Int) {
        syncRenderState(appWidgetId)
        updateSingleGlanceWidget(appWidgetId)
    }

    /**
     * App 返回前景或開機完成時順手檢查並本地推進所有已釘選小工具（清理孤兒設定、檔案與 StateFlow）。
     */
    suspend fun advanceAllLocallyIfNeeded() {
        val glanceManager = GlanceAppWidgetManager(appContext)
        val glanceIds = glanceManager.getGlanceIds(RailTimetableGlanceWidget::class.java)
        val activeIds = glanceIds.map { glanceManager.getAppWidgetId(it) }.toSet()
        widgetConfigRepository.deleteNotIn(activeIds)
        scheduleStore.deleteNotIn(activeIds)
        stateFlows.keys.retainAll(activeIds)

        val widget = RailTimetableGlanceWidget()
        for (glanceId in glanceIds) {
            val id = glanceManager.getAppWidgetId(glanceId)
            syncRenderState(id)
            runCatching { widget.update(appContext, glanceId) }
        }
    }

    suspend fun onWidgetsDeleted(appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            advanceScheduler.cancel(id)
            scheduleStore.delete(id)
            widgetConfigRepository.deleteByWidgetId(id)
            stateFlows.remove(id)
        }
    }

    private fun stateFlowFor(appWidgetId: Int): MutableStateFlow<WidgetRenderState> =
        stateFlows.computeIfAbsent(appWidgetId) {
            MutableStateFlow(WidgetRenderState.Unconfigured(appWidgetId))
        }

    private suspend fun fetchAndStoreTodaySchedule(
        config: WidgetConfig,
        origin: Station,
        dest: Station,
        date: LocalDate
    ): Result<WidgetScheduleCache> {
        val result = timetableRepository.getDailyTimetable(
            operator = config.operator,
            originId = origin.id,
            destinationId = dest.id,
            date = date
        )
        return result.map { data ->
            val cache = WidgetScheduleCache(
                appWidgetId = config.appWidgetId,
                operatorCode = config.operator.code,
                originStationId = origin.id.raw,
                destinationStationId = dest.id.raw,
                serviceDateIso = date.toString(),
                trains = WidgetAdvancePolicy.toWidgetTrainItems(data.services)
            )
            scheduleStore.write(cache)
            cache
        }
    }

    private suspend fun updateSingleGlanceWidget(appWidgetId: Int) {
        val glanceManager = GlanceAppWidgetManager(appContext)
        runCatching {
            val glanceId = glanceManager.getGlanceIdBy(appWidgetId)
            RailTimetableGlanceWidget().update(appContext, glanceId)
        }
    }
}
