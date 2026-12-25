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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap

/**
 * 明確區分「尚未完成設定」、「背景載入中」與「已就緒」三種小工具狀態：
 * - 設定頁按「套用」後立即進入 [Loading] 並於 < 30ms 返回桌面，絕不阻塞等待 API。
 * - Launcher 在按「套用」前搶先回呼時維持 [Unconfigured]，絕不偽造預設路線。
 */
sealed interface WidgetRenderState {
    data class Unconfigured(val appWidgetId: Int) : WidgetRenderState

    data class Loading(
        val config: WidgetConfig,
        val originStation: Station,
        val destinationStation: Station
    ) : WidgetRenderState

    data class Ready(
        val config: WidgetConfig,
        val originStation: Station,
        val destinationStation: Station,
        val upcomingTrains: List<WidgetTrainItem>,
        val errorMessage: String? = null
    ) : WidgetRenderState
}

/**
 * 多實例桌面小工具協調器（樂觀秒套用 + Application 級單飛協程 + 本地無網路自動推進）：
 * - 為每個 `appWidgetId` 維護獨立的 [StateFlow]，確保 Glance 活體會話期間任何
 *   「套用設定／手動刷新／RTC 推進」皆能透過 `collectAsState()` 即時重組。
 * - 背景抓取掛載於 [backgroundScope] 並由 [inFlightJobs] 進行單飛去重，
 *   設定頁 `finish()` 後不中斷，且杜絕 `provideGlance` 觸發雙重逾時請求。
 */
class WidgetOrchestrator(
    private val appContext: Context,
    private val registry: TimetableProviderRegistry,
    private val widgetConfigRepository: WidgetConfigRepository,
    private val timetableRepository: TimetableRepository,
    private val scheduleStore: WidgetScheduleStore,
    private val advanceScheduler: WidgetAdvanceScheduler,
    private val clockProvider: ClockProvider,
    private val backgroundScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private val stateFlows = ConcurrentHashMap<Int, MutableStateFlow<WidgetRenderState>>()
    private val inFlightJobs = ConcurrentHashMap<Int, Job>()

    fun observeRenderState(appWidgetId: Int): StateFlow<WidgetRenderState> =
        stateFlowFor(appWidgetId).asStateFlow()

    /**
     * 從 Room DB 與本地檔同步指定小工具的響應式狀態：
     * - 若該小工具已有背景抓取任務進行中，直接沿用目前狀態（避免重複發起 API 請求）。
     * - 若本地檔有效，0 網路直接產出 [WidgetRenderState.Ready] 並預約下次 RTC 推進。
     * - 若本地檔缺失或跨日，立刻回傳 [WidgetRenderState.Loading] 並於背景單飛抓取。
     */
    suspend fun syncRenderState(appWidgetId: Int): WidgetRenderState {
        if (inFlightJobs[appWidgetId]?.isActive == true) {
            return stateFlowFor(appWidgetId).value
        }

        val config = widgetConfigRepository.getByWidgetId(appWidgetId) ?: run {
            return WidgetRenderState.Unconfigured(appWidgetId).also {
                stateFlowFor(appWidgetId).value = it
            }
        }

        val (origin, dest) = resolveStations(config)
        val now = clockProvider.nowDateTime()
        val validCache = findValidCache(config, origin, dest, now.toLocalDate().toString())

        if (validCache != null) {
            val ready = buildReadyAndSchedule(config, origin, dest, validCache, now)
            stateFlowFor(appWidgetId).value = ready
            return ready
        }

        val loading = WidgetRenderState.Loading(
            config = config,
            originStation = origin,
            destinationStation = dest
        )
        stateFlowFor(appWidgetId).value = loading
        launchFetchForWidget(config, origin, dest, now.toLocalDate())
        return loading
    }

    /**
     * 樂觀秒套用設定：僅同步寫入 DB 與檢查本地快取（< 30ms 即返回），
     * 未命中當日同路線快取時立即推送 [WidgetRenderState.Loading] 並交由背景單飛任務抓 API。
     */
    suspend fun saveAndApplyConfig(config: WidgetConfig) {
        widgetConfigRepository.upsert(config)
        val (origin, dest) = resolveStations(config)
        val now = clockProvider.nowDateTime()
        val validCache = findValidCache(config, origin, dest, now.toLocalDate().toString())

        if (validCache != null) {
            inFlightJobs.remove(config.appWidgetId)?.cancel()
            stateFlowFor(config.appWidgetId).value =
                buildReadyAndSchedule(config, origin, dest, validCache, now)
            backgroundScope.launch { updateSingleGlanceWidget(config.appWidgetId) }
        } else {
            stateFlowFor(config.appWidgetId).value = WidgetRenderState.Loading(
                config = config,
                originStation = origin,
                destinationStation = dest
            )
            backgroundScope.launch { updateSingleGlanceWidget(config.appWidgetId) }
            launchFetchForWidget(config, origin, dest, now.toLocalDate())
        }
    }

    /**
     * 使用者點擊小工具右上角手動刷新 `↻`：
     * 立即切入 [WidgetRenderState.Loading] 提供即時觸控回饋，再於背景單飛重抓今日班表。
     */
    suspend fun refreshSingleWidget(appWidgetId: Int) {
        val config = widgetConfigRepository.getByWidgetId(appWidgetId) ?: run {
            inFlightJobs.remove(appWidgetId)?.cancel()
            stateFlowFor(appWidgetId).value = WidgetRenderState.Unconfigured(appWidgetId)
            updateSingleGlanceWidget(appWidgetId)
            return
        }
        val (origin, dest) = resolveStations(config)
        stateFlowFor(appWidgetId).value = WidgetRenderState.Loading(
            config = config,
            originStation = origin,
            destinationStation = dest
        )
        backgroundScope.launch { updateSingleGlanceWidget(appWidgetId) }
        launchFetchForWidget(config, origin, dest, clockProvider.today())
    }

    /**
     * 接收 RTC 推進事件：先以本地檔重新計算最新未發車清單並推送 StateFlow，再觸發 Glance 重繪。
     */
    suspend fun advanceWidgetLocally(appWidgetId: Int) {
        syncRenderState(appWidgetId)
        updateSingleGlanceWidget(appWidgetId)
    }

    /**
     * App 返回前景或開機完成時順手檢查並本地推進所有已釘選小工具（清理孤兒設定、任務、檔案與 StateFlow）。
     */
    suspend fun advanceAllLocallyIfNeeded() {
        val glanceManager = GlanceAppWidgetManager(appContext)
        val glanceIds = glanceManager.getGlanceIds(RailTimetableGlanceWidget::class.java)
        val activeIds = glanceIds.map { glanceManager.getAppWidgetId(it) }.toSet()
        widgetConfigRepository.deleteNotIn(activeIds)
        scheduleStore.deleteNotIn(activeIds)
        inFlightJobs.keys.filterNot { it in activeIds }.forEach { orphanId ->
            inFlightJobs.remove(orphanId)?.cancel()
        }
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
            inFlightJobs.remove(id)?.cancel()
            advanceScheduler.cancel(id)
            scheduleStore.delete(id)
            widgetConfigRepository.deleteByWidgetId(id)
            stateFlows.remove(id)
        }
    }

    private fun resolveStations(config: WidgetConfig): Pair<Station, Station> {
        val provider = registry.getProvider(config.operator)
        val origin = registry.findStation(config.originStationId) ?: provider.defaultOrigin()
        val dest = registry.findStation(config.destinationStationId) ?: provider.defaultDestination()
        return origin to dest
    }

    private fun findValidCache(
        config: WidgetConfig,
        origin: Station,
        dest: Station,
        todayIso: String
    ): WidgetScheduleCache? {
        return scheduleStore.read(config.appWidgetId)?.takeIf {
            it.serviceDateIso == todayIso &&
                it.matchesRoute(config.operator.code, origin.id.raw, dest.id.raw)
        }
    }

    private fun buildReadyAndSchedule(
        config: WidgetConfig,
        origin: Station,
        dest: Station,
        cache: WidgetScheduleCache,
        now: LocalDateTime
    ): WidgetRenderState.Ready {
        val upcoming = WidgetAdvancePolicy.filterUpcoming(
            trains = cache.trains,
            now = now,
            displayCount = config.displayCount
        )
        val nextTrigger = WidgetAdvancePolicy.computeNextAdvanceEpochMillis(
            trains = cache.trains,
            now = now,
            zoneId = clockProvider.zoneId
        )
        advanceScheduler.scheduleAdvance(config.appWidgetId, nextTrigger)
        return WidgetRenderState.Ready(
            config = config,
            originStation = origin,
            destinationStation = dest,
            upcomingTrains = upcoming
        )
    }

    private fun launchFetchForWidget(
        config: WidgetConfig,
        origin: Station,
        dest: Station,
        date: LocalDate
    ) {
        val widgetId = config.appWidgetId
        inFlightJobs.remove(widgetId)?.cancel()
        val job = backgroundScope.launch {
            try {
                val fetched = withTimeoutOrNull(FETCH_TIMEOUT_MS) {
                    fetchAndStoreTodaySchedule(config, origin, dest, date)
                }
                val cache = fetched?.getOrNull()
                val nextState = if (cache != null) {
                    buildReadyAndSchedule(config, origin, dest, cache, clockProvider.nowDateTime())
                } else {
                    val errorMsg = fetched?.exceptionOrNull()?.toRailError()?.userMessage
                        ?: "暫時無法載入時刻表"
                    WidgetRenderState.Ready(
                        config = config,
                        originStation = origin,
                        destinationStation = dest,
                        upcomingTrains = emptyList(),
                        errorMessage = errorMsg
                    )
                }
                stateFlowFor(widgetId).value = nextState
                updateSingleGlanceWidget(widgetId)
            } finally {
                inFlightJobs.remove(widgetId, coroutineContext[Job])
            }
        }
        inFlightJobs[widgetId] = job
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
        runCatching {
            val glanceManager = GlanceAppWidgetManager(appContext)
            val glanceId = glanceManager.getGlanceIdBy(appWidgetId)
            RailTimetableGlanceWidget().update(appContext, glanceId)
        }
    }

    private companion object {
        const val FETCH_TIMEOUT_MS = 10_000L
    }
}
