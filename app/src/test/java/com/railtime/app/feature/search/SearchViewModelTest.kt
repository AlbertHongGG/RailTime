package com.railtime.app.feature.search

import com.railtime.app.core.designsystem.notification.NotificationController
import com.railtime.app.core.time.ClockProvider
import com.railtime.app.data.provider.thsr.ThsrFilterPolicy
import com.railtime.app.data.provider.thsr.ThsrStationCatalog
import com.railtime.app.domain.model.DailyTimetable
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.FavoriteRoute
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.SearchHistoryEntry
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.TrainDetail
import com.railtime.app.domain.model.TrainService
import com.railtime.app.domain.provider.StationPickerStyle
import com.railtime.app.domain.provider.TransitDescriptor
import com.railtime.app.domain.provider.TransitFilterPolicy
import com.railtime.app.domain.provider.TransitProvider
import com.railtime.app.domain.provider.TransitProviderRegistry
import com.railtime.app.domain.repository.FavoriteRouteRepository
import com.railtime.app.domain.repository.SearchHistoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private val fakeClock = object : ClockProvider {
        override val zoneId: ZoneId = ZoneId.of("Asia/Taipei")
        override fun nowInstant(): Instant = Instant.parse("2026-12-25T10:00:00Z")
    }

    private val fakeProvider = object : TransitProvider {
        override val descriptor: TransitDescriptor = TransitDescriptor(
            operator = RailOperator.THSR,
            maxAdvanceDays = 29,
            stationPickerStyle = StationPickerStyle.LINEAR_AXIS,
            supportsNonStopStations = true,
            supportsFares = true
        )
        override val filterPolicy: TransitFilterPolicy = ThsrFilterPolicy()
        override fun getStations(): List<Station> = ThsrStationCatalog.stations
        override fun defaultOrigin(): Station = ThsrStationCatalog.defaultOrigin
        override fun defaultDestination(): Station = ThsrStationCatalog.defaultDestination
        override suspend fun getDailyTimetable(
            origin: Station,
            destination: Station,
            date: LocalDate,
            forceRefresh: Boolean
        ): Result<DailyTimetable> = error("Not used")

        override suspend fun getTrainDetail(service: TrainService): Result<TrainDetail> = error("Not used")
        override suspend fun getFares(
            origin: Station,
            destination: Station,
            date: LocalDate,
            forceRefresh: Boolean
        ): Result<List<FareOption>> = error("Not used")
    }

    private val fakeRegistry = TransitProviderRegistry(mapOf(RailOperator.THSR to fakeProvider))

    private class FakeFavoriteRepo : FavoriteRouteRepository {
        private val flow = MutableStateFlow<List<FavoriteRoute>>(emptyList())
        override fun observeFavorites(): Flow<List<FavoriteRoute>> = flow
        override fun observeByOperator(operator: RailOperator): Flow<List<FavoriteRoute>> =
            flow.map { list -> list.filter { it.operator == operator } }
        override suspend fun addFavorite(operator: RailOperator, originId: StationId, destinationId: StationId) = Unit
        override suspend fun removeFavorite(operator: RailOperator, originId: StationId, destinationId: StationId) = Unit
        override suspend fun removeFavoriteById(id: Long) = Unit
    }

    private class FakeHistoryRepo : SearchHistoryRepository {
        private val flow = MutableStateFlow<List<SearchHistoryEntry>>(emptyList())
        override fun observeByOperator(operator: RailOperator, limit: Int): Flow<List<SearchHistoryEntry>> =
            flow.map { list -> list.filter { it.operator == operator }.take(limit) }
        override suspend fun recordSearch(operator: RailOperator, originId: StationId, destinationId: StationId) = Unit
        override suspend fun removeById(id: Long) = Unit
        override suspend fun clearByOperator(operator: RailOperator) = Unit
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `applyFavorite updates only stations and strictly preserves selected date and time`() {
        val vm = SearchViewModel(
            registry = fakeRegistry,
            favoriteRouteRepository = FakeFavoriteRepo(),
            searchHistoryRepository = FakeHistoryRepo(),
            clockProvider = fakeClock,
            notificationController = NotificationController(dispatcher = testDispatcher)
        )

        val chosenDate = LocalDate.of(2026, 12, 28)
        val chosenTime = LocalTime.of(9, 15)
        vm.selectDate(chosenDate)
        vm.selectTime(chosenTime)

        val fav = FavoriteRoute(
            id = 1L,
            operator = RailOperator.THSR,
            originStationId = StationId.of(RailOperator.THSR, "BanQiao"),
            destinationStationId = StationId.of(RailOperator.THSR, "ZuoYing"),
            createdAtEpochMillis = 0L
        )
        vm.applyFavorite(fav)

        val state = vm.uiState.value
        assertEquals("板橋", state.originStation.nameZh)
        assertEquals("左營", state.destinationStation.nameZh)
        assertEquals(chosenDate, state.selectedDate)
        assertEquals(chosenTime, state.selectedTime)

        val route = vm.buildSearchRoute()
        assertEquals(fav.originStationId.raw, route.originStationId)
        assertEquals(fav.destinationStationId.raw, route.destinationStationId)
        assertEquals(chosenDate.toString(), route.serviceDateIso)
        assertEquals(chosenTime.toString(), route.startTimeIso)
    }

    @Test
    fun `applyFavorite ignores invalid station ids without mutating current state`() {
        val vm = SearchViewModel(
            registry = fakeRegistry,
            favoriteRouteRepository = FakeFavoriteRepo(),
            searchHistoryRepository = FakeHistoryRepo(),
            clockProvider = fakeClock,
            notificationController = NotificationController(dispatcher = testDispatcher)
        )
        val before = vm.uiState.value

        vm.applyFavorite(
            FavoriteRoute(
                id = 2L,
                operator = RailOperator.THSR,
                originStationId = StationId("THSR:Unknown"),
                destinationStationId = StationId.of(RailOperator.THSR, "TaiNan"),
                createdAtEpochMillis = 0L
            )
        )

        assertEquals(before.originStation.id, vm.uiState.value.originStation.id)
        assertEquals(before.destinationStation.id, vm.uiState.value.destinationStation.id)
    }
}
