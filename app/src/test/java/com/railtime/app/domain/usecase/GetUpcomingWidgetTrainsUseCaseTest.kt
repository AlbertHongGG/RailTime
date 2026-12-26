package com.railtime.app.domain.usecase

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.data.provider.thsr.ThsrFilterPolicy
import com.railtime.app.data.provider.thsr.ThsrStationCatalog
import com.railtime.app.domain.model.DailyTimetable
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.TrainDetail
import com.railtime.app.domain.model.TrainExtras
import com.railtime.app.domain.model.TrainService
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.provider.StationPickerStyle
import com.railtime.app.domain.provider.TransitDescriptor
import com.railtime.app.domain.provider.TransitFilterPolicy
import com.railtime.app.domain.provider.TransitProvider
import com.railtime.app.domain.provider.TransitProviderRegistry
import com.railtime.app.domain.repository.TimetableRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class GetUpcomingWidgetTrainsUseCaseTest {

    private val taipei = ThsrStationCatalog.findByCode("TaiPei")!!
    private val tainan = ThsrStationCatalog.findByCode("TaiNan")!!

    @Test
    fun `rolls over to tomorrow trains when late night has fewer remaining services than displayCount`() = runTest {
        val zone = ZoneId.of("Asia/Taipei")
        val nowLocal = LocalDateTime.of(2026, 12, 25, 22, 30)
        val fakeClock = object : ClockProvider {
            override val zoneId: ZoneId = zone
            override fun nowInstant(): Instant = nowLocal.atZone(zone).toInstant()
        }

        val fakeProvider = object : TransitProvider {
            override val descriptor: TransitDescriptor = TransitDescriptor(
                operator = RailOperator.THSR,
                maxAdvanceDays = 29,
                stationPickerStyle = StationPickerStyle.LINEAR_AXIS,
                supportsNonStopStations = true,
                supportsFares = true
            )
            override val filterPolicy: TransitFilterPolicy = ThsrFilterPolicy()
            override fun getStations(): List<Station> = ThsrStationCatalog.stations
            override fun defaultOrigin(): Station = taipei
            override fun defaultDestination(): Station = tainan
            override suspend fun getDailyTimetable(
                origin: Station,
                destination: Station,
                date: LocalDate,
                forceRefresh: Boolean
            ): Result<DailyTimetable> = Result.failure(UnsupportedOperationException())

            override suspend fun getTrainDetail(service: TrainService): Result<TrainDetail> =
                Result.failure(UnsupportedOperationException())

            override suspend fun getFares(
                origin: Station,
                destination: Station,
                date: LocalDate,
                forceRefresh: Boolean
            ): Result<List<FareOption>> = Result.failure(UnsupportedOperationException())
        }

        val fakeRepo = object : TimetableRepository {
            override suspend fun getDailyTimetable(
                operator: RailOperator,
                originId: StationId,
                destinationId: StationId,
                date: LocalDate,
                forceRefresh: Boolean
            ): Result<DailyTimetable> {
                val trains = if (date == LocalDate.of(2026, 12, 25)) {
                    listOf(
                        train("0855", LocalDateTime.of(2026, 12, 25, 21, 0)),
                        train("0295", LocalDateTime.of(2026, 12, 25, 22, 46))
                    )
                } else {
                    listOf(
                        train("0803", LocalDateTime.of(2026, 12, 26, 6, 26)),
                        train("0603", LocalDateTime.of(2026, 12, 26, 6, 51)),
                        train("0805", LocalDateTime.of(2026, 12, 26, 7, 11))
                    )
                }
                return Result.success(
                    DailyTimetable(
                        operator = RailOperator.THSR,
                        originStation = taipei,
                        destinationStation = tainan,
                        serviceDate = date,
                        services = trains,
                        fares = emptyList()
                    )
                )
            }

            override suspend fun getTrainDetail(service: TrainService): Result<TrainDetail> =
                Result.success(TrainDetail(service, service.stops))

            override suspend fun getFares(
                operator: RailOperator,
                originId: StationId,
                destinationId: StationId,
                date: LocalDate,
                forceRefresh: Boolean
            ): Result<List<FareOption>> = Result.success(emptyList())
        }

        val useCase = GetUpcomingWidgetTrainsUseCase(
            registry = TransitProviderRegistry(mapOf(RailOperator.THSR to fakeProvider)),
            timetableRepository = fakeRepo,
            clockProvider = fakeClock
        )

        val snapshot = useCase(
            WidgetConfig(
                appWidgetId = 42,
                operator = RailOperator.THSR,
                originStationId = taipei.id,
                destinationStationId = tainan.id,
                displayCount = 3
            )
        )

        assertEquals(3, snapshot.upcomingTrains.size)
        assertEquals(listOf("0295", "0803", "0603"), snapshot.upcomingTrains.map { it.trainNumber })
    }

    private fun train(number: String, dep: LocalDateTime) = TrainService(
        operator = RailOperator.THSR,
        trainNumber = number,
        serviceDate = dep.toLocalDate(),
        departureDateTime = dep,
        arrivalDateTime = dep.plusMinutes(100),
        duration = Duration.ofMinutes(100),
        isCrossNight = false,
        originStation = taipei,
        destinationStation = tainan,
        stops = emptyList(),
        extras = TrainExtras.Thsr("10-12", false, "")
    )
}
