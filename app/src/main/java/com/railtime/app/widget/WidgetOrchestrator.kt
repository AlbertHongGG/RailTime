package com.railtime.app.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.model.toRailError
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.TimetableRepository
import com.railtime.app.domain.repository.WidgetConfigRepository
import kotlinx.coroutines.withTimeoutOrNull

data class WidgetRenderState(
    val config: WidgetConfig,
    val originStation: Station,
    val destinationStation: Station,
    val upcomingTrains: List<WidgetTrainItem>,
    val errorMessage: String? = null
)

/**
 * 多實例桌面小工具協調器（本地無網路自動推進架構）：
 * - 每個小工具持有獨立 ~3–5KB 當日輕量快照 [WidgetScheduleCache]。
 * - 同日時間推進 0 網路直接讀取本地檔剔除已發車並遞補；跨日或點擊手動刷新 `↻` 才向官方 API 抓取。
 * - 使用非喚醒 [WidgetAdvanceScheduler]（`AlarmManager.RTC`），鎖屏休眠期間 0 喚醒、亮屏即補發。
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
    suspend fun getOrCreateDefaultConfig(appWidgetId: Int): WidgetConfig {
        return widgetConfigRepository.getByWidgetId(appWidgetId) ?: run {
            val defaultProvider = registry.getProvider(RailOperator.THSR)
            WidgetConfig(
                appWidgetId = appWidgetId,
                operator = RailOperator.THSR,
                originStationId = defaultProvider.defaultOrigin().id,
                destinationStationId = defaultProvider.defaultDestination().id
            )
        }
    }

    /**
     * 供 Glance `provideGlance` 呼叫：優先讀取當日有效本地檔（零網路瞬繪），
     * 若無檔或已跨日則抓取當日班表寫入本地檔後繪製，並預約下次非喚醒 RTC 推進。
     */
    suspend fun loadRenderState(appWidgetId: Int): WidgetRenderState {
        val config = getOrCreateDefaultConfig(appWidgetId)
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
                return WidgetRenderState(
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

        return WidgetRenderState(
            config = config,
            originStation = origin,
            destinationStation = dest,
            upcomingTrains = upcoming
        )
    }

    /**
     * 儲存小工具設定：若路線未變且本地已有當日檔，直接 0 網路套用外觀／班次數並重繪；
     * 若為新小工具或路線變更，立即抓取當日班表寫入本地檔並重繪。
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
        updateSingleGlanceWidget(config.appWidgetId)
    }

    /**
     * 使用者點擊小工具右上角手動刷新 `↻`：強制向官方 API 重抓今日班表。
     */
    suspend fun refreshSingleWidget(appWidgetId: Int) {
        val config = getOrCreateDefaultConfig(appWidgetId)
        val provider = registry.getProvider(config.operator)
        val origin = registry.findStation(config.originStationId) ?: provider.defaultOrigin()
        val dest = registry.findStation(config.destinationStationId) ?: provider.defaultDestination()
        withTimeoutOrNull(10_000L) {
            fetchAndStoreTodaySchedule(config, origin, dest, clockProvider.today())
        }
        updateSingleGlanceWidget(appWidgetId)
    }

    /**
     * 接收 RTC 推進事件：同日零網路直接重繪遞補；跨日則由 [loadRenderState] 自動更新新一日班表。
     */
    suspend fun advanceWidgetLocally(appWidgetId: Int) {
        updateSingleGlanceWidget(appWidgetId)
    }

    /**
     * App 返回前景或開機完成時順手檢查並本地推進所有已釘選小工具（清理孤兒設定與檔案）。
     */
    suspend fun advanceAllLocallyIfNeeded() {
        val glanceManager = GlanceAppWidgetManager(appContext)
        val glanceIds = glanceManager.getGlanceIds(RailTimetableGlanceWidget::class.java)
        val activeIds = glanceIds.map { glanceManager.getAppWidgetId(it) }.toSet()
        widgetConfigRepository.deleteNotIn(activeIds)
        scheduleStore.deleteNotIn(activeIds)

        val widget = RailTimetableGlanceWidget()
        for (glanceId in glanceIds) {
            runCatching { widget.update(appContext, glanceId) }
        }
    }

    suspend fun onWidgetsDeleted(appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            advanceScheduler.cancel(id)
            scheduleStore.delete(id)
            widgetConfigRepository.deleteByWidgetId(id)
        }
    }

    private suspend fun fetchAndStoreTodaySchedule(
        config: WidgetConfig,
        origin: Station,
        dest: Station,
        date: java.time.LocalDate
    ): kotlin.Result<WidgetScheduleCache> {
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
