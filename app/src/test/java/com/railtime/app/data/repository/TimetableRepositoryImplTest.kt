package com.railtime.app.data.repository

import com.railtime.app.data.provider.thsr.ThsrFilterPolicy
import com.railtime.app.data.provider.thsr.ThsrStationCatalog
import com.railtime.app.domain.model.DailyTimetable
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.RailError
import com.railtime.app.domain.model.RailException
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.TrainDetail
import com.railtime.app.domain.model.TrainService
import com.railtime.app.domain.provider.StationPickerStyle
import com.railtime.app.domain.provider.TransitDescriptor
import com.railtime.app.domain.provider.TransitFilterPolicy
import com.railtime.app.domain.provider.TransitProvider
import com.railtime.app.domain.provider.TransitProviderRegistry
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger

class TimetableRepositoryImplTest {

    private val taipei = ThsrStationCatalog.findByCode("TaiPei")!!
    private val tainan = ThsrStationCatalog.findByCode("TaiNan")!!

    private val thsrDescriptor = TransitDescriptor(
        operator = RailOperator.THSR,
        maxAdvanceDays = 29,
        stationPickerStyle = StationPickerStyle.LINEAR_AXIS,
        supportsNonStopStations = true,
        supportsFares = true
    )

    @Test
    fun `deduplicates concurrent in-flight requests and delegates subsequent calls to provider`() = runTest {
        val remoteCalls = AtomicInteger(0)
        val provider = object : TransitProvider {
            override val descriptor: TransitDescriptor = thsrDescriptor
            override val filterPolicy: TransitFilterPolicy = ThsrFilterPolicy()
            override fun getStations(): List<Station> = ThsrStationCatalog.stations
            override fun defaultOrigin(): Station = taipei
            override fun defaultDestination(): Station = tainan
            override suspend fun getDailyTimetable(
                origin: Station,
                destination: Station,
                date: LocalDate,
                forceRefresh: Boolean
            ): Result<DailyTimetable> {
                remoteCalls.incrementAndGet()
                delay(80)
                return Result.success(
                    DailyTimetable(
                        operator = RailOperator.THSR,
                        originStation = origin,
                        destinationStation = destination,
                        serviceDate = date,
                        services = emptyList(),
                        fares = emptyList()
                    )
                )
            }

            override suspend fun getTrainDetail(service: TrainService): Result<TrainDetail> =
                Result.success(TrainDetail(service, service.stops))

            override suspend fun getFares(
                origin: Station,
                destination: Station,
                date: LocalDate,
                forceRefresh: Boolean
            ): Result<List<FareOption>> = Result.success(emptyList())
        }

        val repo = TimetableRepositoryImpl(
            registry = TransitProviderRegistry(mapOf(RailOperator.THSR to provider))
        )

        val date = LocalDate.of(2026, 12, 25)
        val concurrent = listOf(
            async { repo.getDailyTimetable(RailOperator.THSR, taipei.id, tainan.id, date) },
            async { repo.getDailyTimetable(RailOperator.THSR, taipei.id, tainan.id, date) }
        ).awaitAll()
        assertTrue(concurrent.all { it.isSuccess })
        assertEquals(1, remoteCalls.get())

        val second = repo.getDailyTimetable(RailOperator.THSR, taipei.id, tainan.id, date)
        assertTrue(second.isSuccess)
        assertEquals(2, remoteCalls.get())
    }

    @Test
    fun `maps network timeout to user-friendly RailError Timeout`() = runTest {
        val provider = object : TransitProvider {
            override val descriptor: TransitDescriptor = thsrDescriptor
            override val filterPolicy: TransitFilterPolicy = ThsrFilterPolicy()
            override fun getStations(): List<Station> = ThsrStationCatalog.stations
            override fun defaultOrigin(): Station = taipei
            override fun defaultDestination(): Station = tainan
            override suspend fun getDailyTimetable(
                origin: Station,
                destination: Station,
                date: LocalDate,
                forceRefresh: Boolean
            ): Result<DailyTimetable> = Result.failure(SocketTimeoutException("read timed out"))

            override suspend fun getTrainDetail(service: TrainService): Result<TrainDetail> =
                Result.failure(UnsupportedOperationException())

            override suspend fun getFares(
                origin: Station,
                destination: Station,
                date: LocalDate,
                forceRefresh: Boolean
            ): Result<List<FareOption>> = Result.failure(UnsupportedOperationException())
        }

        val repo = TimetableRepositoryImpl(
            registry = TransitProviderRegistry(mapOf(RailOperator.THSR to provider))
        )

        val result = repo.getDailyTimetable(RailOperator.THSR, taipei.id, tainan.id, LocalDate.of(2026, 12, 25))
        assertTrue(result.isFailure)
        val ex = result.exceptionOrNull() as RailException
        assertEquals(RailError.Timeout, ex.error)
    }
}
