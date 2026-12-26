package com.railtime.app.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.railtime.app.core.time.ClockProvider
import com.railtime.app.data.local.cache.LocalTimetableCacheStore
import com.railtime.app.domain.model.DailyTimetable
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.model.toRailError
import com.railtime.app.domain.provider.TransitProviderRegistry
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
 * 多實例桌面小工具協調器（單一快取真相來源 + 樂觀秒套用 + Application 級單飛協程）：
 * - 直接共用 App 的 [LocalTimetableCacheStore] 與 [TimetableRepository]，徹底消除小工具自建 JSON 雙迴路快取。
 * - 同路線當日在 App 或任一小工具查詢後，其餘所有實例皆 0 網路直接命中 Room 當日快取。
 */
class WidgetOrchestrator(
    private val appContext: Context,
    private val registry: TransitProviderRegistry,
    private val widgetConfigRepository: WidgetConfigRepository,
    private val timetableRepository: TimetableRepository,
    private val timetableCacheStore: LocalTimetableCacheStore,
    private val advanceScheduler: WidgetAdvanceScheduler,
    private val clockProvider: ClockProvider,
    private val backgroundScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private val stateFlows = ConcurrentHashMap<Int, MutableStateFlow<WidgetRenderState>>()
    private val inFlightJobs = ConcurrentHashMap<Int, Job>()

    fun observeRenderState(appWidgetId: Int): StateFlow<WidgetRenderState> =
        stateFlowFor(appWidgetId).asStateFlow()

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
        val cached = findValidCache(config, origin, dest, now.toLocalDate())

        if (cached != null) {
            val ready = buildReadyAndSchedule(config, origin, dest, cached, now)
            stateFlowFor(appWidgetId).value = ready
            return ready
        }

        val loading = WidgetRenderState.Loading(
            config = config,
            originStation = origin,
            destinationStation = dest
        )
        stateFlowFor(appWidgetId).value = loading
        launchFetchForWidget(config, origin, dest, now.toLocalDate(), forceRefresh = false)
        return loading
    }

    suspend fun saveAndApplyConfig(config: WidgetConfig) {
        widgetConfigRepository.upsert(config)
        val (origin, dest) = resolveStations(config)
        val now = clockProvider.nowDateTime()
        val cached = findValidCache(config, origin, dest, now.toLocalDate())

        if (cached != null) {
            inFlightJobs.remove(config.appWidgetId)?.cancel()
            stateFlowFor(config.appWidgetId).value =
                buildReadyAndSchedule(config, origin, dest, cached, now)
            backgroundScope.launch { updateSingleGlanceWidget(config.appWidgetId) }
        } else {
            stateFlowFor(config.appWidgetId).value = WidgetRenderState.Loading(
                config = config,
                originStation = origin,
                destinationStation = dest
            )
            backgroundScope.launch { updateSingleGlanceWidget(config.appWidgetId) }
            launchFetchForWidget(config, origin, dest, now.toLocalDate(), forceRefresh = false)
        }
    }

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
        launchFetchForWidget(config, origin, dest, clockProvider.today(), forceRefresh = true)
    }

    suspend fun advanceWidgetLocally(appWidgetId: Int) {
        syncRenderState(appWidgetId)
        updateSingleGlanceWidget(appWidgetId)
    }

    suspend fun advanceAllLocallyIfNeeded() {
        val glanceManager = GlanceAppWidgetManager(appContext)
        val glanceIds = glanceManager.getGlanceIds(RailTimetableGlanceWidget::class.java)
        val activeIds = glanceIds.map { glanceManager.getAppWidgetId(it) }.toSet()
        widgetConfigRepository.deleteNotIn(activeIds)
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

    private suspend fun findValidCache(
        config: WidgetConfig,
        origin: Station,
        dest: Station,
        today: LocalDate
    ): DailyTimetable? = runCatching {
        timetableCacheStore.get(
            operator = config.operator,
            origin = origin,
            destination = dest,
            serviceDate = today,
            today = today,
            stationLookup = registry::findStation
        )
    }.getOrNull()

    private fun buildReadyAndSchedule(
        config: WidgetConfig,
        origin: Station,
        dest: Station,
        timetable: DailyTimetable,
        now: LocalDateTime
    ): WidgetRenderState.Ready {
        val items = WidgetAdvancePolicy.toWidgetTrainItems(timetable.services)
        val upcoming = WidgetAdvancePolicy.filterUpcoming(
            trains = items,
            now = now,
            displayCount = config.displayCount
        )
        val nextTrigger = WidgetAdvancePolicy.computeNextAdvanceEpochMillis(
            trains = items,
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
        date: LocalDate,
        forceRefresh: Boolean
    ) {
        val widgetId = config.appWidgetId
        inFlightJobs.remove(widgetId)?.cancel()
        val job = backgroundScope.launch {
            try {
                val fetched = withTimeoutOrNull(FETCH_TIMEOUT_MS) {
                    timetableRepository.getDailyTimetable(
                        operator = config.operator,
                        originId = origin.id,
                        destinationId = dest.id,
                        date = date,
                        forceRefresh = forceRefresh
                    )
                }
                val data = fetched?.getOrNull()
                val nextState = if (data != null) {
                    buildReadyAndSchedule(config, origin, dest, data, clockProvider.nowDateTime())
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
