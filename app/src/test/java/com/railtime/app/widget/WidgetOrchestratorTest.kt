package com.railtime.app.widget

import android.content.ContextWrapper
import com.railtime.app.core.time.ClockProvider
import com.railtime.app.data.provider.thsr.ThsrStationCatalog
import com.railtime.app.domain.model.DailyTimetableData
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.TrainExtras
import com.railtime.app.domain.model.TrainService
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.provider.TimetableProvider
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.TimetableRepository
import com.railtime.app.domain.repository.WidgetConfigRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class WidgetOrchestratorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val taipei = ThsrStationCatalog.findByCode("TaiPei")!!
    private val tainan = ThsrStationCatalog.findByCode("TaiNan")!!
    private val zoneId = ZoneId.of("Asia/Taipei")
    private val fixedDate = LocalDate.of(2026, 12, 26)
    private val fixedClock = object : ClockProvider {
        override val zoneId: ZoneId = this@WidgetOrchestratorTest.zoneId
        override fun nowInstant(): Instant =
            LocalDateTime.of(fixedDate, LocalTime.of(10, 0)).atZone(zoneId).toInstant()
    }

    private fun sampleConfig(widgetId: Int, displayCount: Int = 4) = WidgetConfig(
        appWidgetId = widgetId,
        operator = RailOperator.THSR,
        originStationId = taipei.id,
        destinationStationId = tainan.id,
        displayCount = displayCount
    )

    private fun sampleService(no: String, hour: Int, minute: Int): TrainService {
        val dep = LocalDateTime.of(fixedDate, LocalTime.of(hour, minute))
        return TrainService(
            operator = RailOperator.THSR,
            trainNumber = no,
            serviceDate = fixedDate,
            departureDateTime = dep,
            arrivalDateTime = dep.plusMinutes(100),
            duration = Duration.ofMinutes(100),
            isCrossNight = false,
            originStation = taipei,
            destinationStation = tainan,
            stops = emptyList(),
            extras = TrainExtras.Thsr(
                nonReservedCar = "9-12",
                isNonReservedDesignated = false,
                note = ""
            )
        )
    }

    private fun createRegistry(): TimetableProviderRegistry {
        val provider = object : TimetableProvider {
            override val operator: RailOperator = RailOperator.THSR
            override fun getStations(): List<Station> = ThsrStationCatalog.stations
            override fun defaultOrigin(): Station = taipei
            override fun defaultDestination(): Station = tainan
            override suspend fun fetchDailyTimetable(
                origin: Station,
                destination: Station,
                date: LocalDate
            ): Result<DailyTimetableData> = Result.failure(UnsupportedOperationException())
        }
        return TimetableProviderRegistry(mapOf(RailOperator.THSR to provider))
    }

    private class FakeWidgetConfigRepository : WidgetConfigRepository {
        private val map = linkedMapOf<Int, WidgetConfig>()
        private val flow = MutableStateFlow<List<WidgetConfig>>(emptyList())

        override fun observeAll(): Flow<List<WidgetConfig>> = flow
        override suspend fun getAll(): List<WidgetConfig> = map.values.toList()
        override suspend fun getByWidgetId(appWidgetId: Int): WidgetConfig? = map[appWidgetId]
        override suspend fun upsert(config: WidgetConfig) {
            map[config.appWidgetId] = config
            flow.value = map.values.toList()
        }
        override suspend fun deleteByWidgetId(appWidgetId: Int) {
            map.remove(appWidgetId)
            flow.value = map.values.toList()
        }
        override suspend fun deleteNotIn(activeIds: Set<Int>) {
            map.keys.retainAll(activeIds)
            flow.value = map.values.toList()
        }
    }

    private fun createOrchestrator(
        testScope: TestScope,
        configRepo: WidgetConfigRepository,
        timetableRepo: TimetableRepository,
        store: WidgetScheduleStore
    ): WidgetOrchestrator {
        val fakeContext = ContextWrapper(null)
        return WidgetOrchestrator(
            appContext = fakeContext,
            registry = createRegistry(),
            widgetConfigRepository = configRepo,
            timetableRepository = timetableRepo,
            scheduleStore = store,
            advanceScheduler = WidgetAdvanceScheduler(fakeContext),
            clockProvider = fixedClock,
            backgroundScope = testScope
        )
    }

    @Test
    fun `saveAndApplyConfig returns immediately in Loading then transitions to Ready`() = runTest {
        val gate = CompletableDeferred<Result<DailyTimetableData>>()
        val fetchCount = AtomicInteger(0)
        val timetableRepo = object : TimetableRepository {
            override suspend fun getDailyTimetable(
                operator: RailOperator,
                originId: StationId,
                destinationId: StationId,
                date: LocalDate
            ): Result<DailyTimetableData> {
                fetchCount.incrementAndGet()
                return gate.await()
            }
        }
        val store = WidgetScheduleStore(tempFolder.newFolder("w1"))
        val bgScope = TestScope(StandardTestDispatcher(testScheduler))
        val orchestrator = createOrchestrator(
            testScope = bgScope,
            configRepo = FakeWidgetConfigRepository(),
            timetableRepo = timetableRepo,
            store = store
        )

        orchestrator.saveAndApplyConfig(sampleConfig(10))

        // Immediately Loading before background network completes
        val loadingState = orchestrator.observeRenderState(10).value
        assertTrue(loadingState is WidgetRenderState.Loading)

        // Complete the deferred network call and drain background scope
        gate.complete(
            Result.success(
                DailyTimetableData(
                    operator = RailOperator.THSR,
                    originStation = taipei,
                    destinationStation = tainan,
                    serviceDate = fixedDate,
                    services = listOf(sampleService("0625", 10, 46)),
                    fares = emptyList()
                )
            )
        )
        bgScope.advanceUntilIdle()

        val readyState = orchestrator.observeRenderState(10).value
        assertTrue(readyState is WidgetRenderState.Ready)
        assertEquals(listOf("0625"), (readyState as WidgetRenderState.Ready).upcomingTrains.map { it.trainNumber })
        assertEquals(1, fetchCount.get())
    }

    @Test
    fun `saveAndApplyConfig uses valid same-day cache with zero network calls`() = runTest {
        val fetchCount = AtomicInteger(0)
        val timetableRepo = object : TimetableRepository {
            override suspend fun getDailyTimetable(
                operator: RailOperator,
                originId: StationId,
                destinationId: StationId,
                date: LocalDate
            ): Result<DailyTimetableData> {
                fetchCount.incrementAndGet()
                return Result.failure(AssertionError("Should not call network on cache hit"))
            }
        }
        val store = WidgetScheduleStore(tempFolder.newFolder("w2"))
        store.write(
            WidgetScheduleCache(
                appWidgetId = 20,
                operatorCode = RailOperator.THSR.code,
                originStationId = taipei.id.raw,
                destinationStationId = tainan.id.raw,
                serviceDateIso = fixedDate.toString(),
                trains = listOf(
                    WidgetTrainItem(
                        trainNumber = "0631",
                        departureIso = LocalDateTime.of(fixedDate, LocalTime.of(11, 21)).toString(),
                        arrivalIso = LocalDateTime.of(fixedDate, LocalTime.of(13, 6)).toString(),
                        durationMinutes = 105L,
                        nonReservedCar = "9-12"
                    )
                )
            )
        )
        val bgScope = TestScope(StandardTestDispatcher(testScheduler))
        val orchestrator = createOrchestrator(
            testScope = bgScope,
            configRepo = FakeWidgetConfigRepository(),
            timetableRepo = timetableRepo,
            store = store
        )

        orchestrator.saveAndApplyConfig(sampleConfig(20, displayCount = 3))

        val state = orchestrator.observeRenderState(20).value
        assertTrue(state is WidgetRenderState.Ready)
        assertEquals(listOf("0631"), (state as WidgetRenderState.Ready).upcomingTrains.map { it.trainNumber })
        assertEquals(0, fetchCount.get())
    }

    @Test
    fun `syncRenderState deduplicates in-flight fetch without firing second API request`() = runTest {
        val gate = CompletableDeferred<Result<DailyTimetableData>>()
        val fetchCount = AtomicInteger(0)
        val timetableRepo = object : TimetableRepository {
            override suspend fun getDailyTimetable(
                operator: RailOperator,
                originId: StationId,
                destinationId: StationId,
                date: LocalDate
            ): Result<DailyTimetableData> {
                fetchCount.incrementAndGet()
                return gate.await()
            }
        }
        val store = WidgetScheduleStore(tempFolder.newFolder("w3"))
        val bgScope = TestScope(StandardTestDispatcher(testScheduler))
        val orchestrator = createOrchestrator(
            testScope = bgScope,
            configRepo = FakeWidgetConfigRepository(),
            timetableRepo = timetableRepo,
            store = store
        )

        orchestrator.saveAndApplyConfig(sampleConfig(30))
        bgScope.testScheduler.runCurrent()
        assertEquals(1, fetchCount.get())

        // Simulate Launcher calling provideGlance -> syncRenderState while fetch is still in flight
        val synced = orchestrator.syncRenderState(30)
        assertTrue(synced is WidgetRenderState.Loading)
        assertEquals(1, fetchCount.get())

        gate.complete(
            Result.success(
                DailyTimetableData(
                    operator = RailOperator.THSR,
                    originStation = taipei,
                    destinationStation = tainan,
                    serviceDate = fixedDate,
                    services = listOf(sampleService("0633", 11, 46)),
                    fares = emptyList()
                )
            )
        )
        bgScope.advanceUntilIdle()

        assertTrue(orchestrator.observeRenderState(30).value is WidgetRenderState.Ready)
        assertEquals(1, fetchCount.get())
    }

    @Test
    fun `syncRenderState returns Unconfigured for unknown widgetId without calling network`() = runTest {
        val fetchCount = AtomicInteger(0)
        val timetableRepo = object : TimetableRepository {
            override suspend fun getDailyTimetable(
                operator: RailOperator,
                originId: StationId,
                destinationId: StationId,
                date: LocalDate
            ): Result<DailyTimetableData> {
                fetchCount.incrementAndGet()
                return Result.failure(AssertionError("Should not call network for unconfigured widget"))
            }
        }
        val store = WidgetScheduleStore(tempFolder.newFolder("w4"))
        val bgScope = TestScope(StandardTestDispatcher(testScheduler))
        val orchestrator = createOrchestrator(
            testScope = bgScope,
            configRepo = FakeWidgetConfigRepository(),
            timetableRepo = timetableRepo,
            store = store
        )

        val state = orchestrator.syncRenderState(999)
        assertTrue(state is WidgetRenderState.Unconfigured)
        assertEquals(0, fetchCount.get())
    }
}
