package com.railtime.app.data.repository

import com.railtime.app.data.provider.thsr.ThsrStationCatalog
import com.railtime.app.domain.model.DailyTimetableData
import com.railtime.app.domain.model.RailError
import com.railtime.app.domain.model.RailException
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.provider.TimetableProvider
import com.railtime.app.domain.provider.TimetableProviderRegistry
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

    @Test
    fun `deduplicates concurrent in-flight requests and fetches fresh on subsequent calls`() = runTest {
        val remoteCalls = AtomicInteger(0)
        val provider = object : TimetableProvider {
            override val operator: RailOperator = RailOperator.THSR
            override fun getStations(): List<Station> = ThsrStationCatalog.stations
            override fun defaultOrigin(): Station = taipei
            override fun defaultDestination(): Station = tainan
            override suspend fun fetchDailyTimetable(
                origin: Station,
                destination: Station,
                date: LocalDate
            ): Result<DailyTimetableData> {
                remoteCalls.incrementAndGet()
                delay(80)
                return Result.success(
                    DailyTimetableData(
                        operator = RailOperator.THSR,
                        originStation = origin,
                        destinationStation = destination,
                        serviceDate = date,
                        services = emptyList(),
                        fares = emptyList()
                    )
                )
            }
        }

        val repo = TimetableRepositoryImpl(
            registry = TimetableProviderRegistry(mapOf(RailOperator.THSR to provider))
        )

        val date = LocalDate.of(2026, 12, 25)
        // Concurrent calls share the same in-flight request
        val concurrent = listOf(
            async { repo.getDailyTimetable(RailOperator.THSR, taipei.id, tainan.id, date) },
            async { repo.getDailyTimetable(RailOperator.THSR, taipei.id, tainan.id, date) }
        ).awaitAll()
        assertTrue(concurrent.all { it.isSuccess })
        assertEquals(1, remoteCalls.get())

        // Subsequent search fetches fresh (zero cache)
        val second = repo.getDailyTimetable(RailOperator.THSR, taipei.id, tainan.id, date)
        assertTrue(second.isSuccess)
        assertEquals(2, remoteCalls.get())
    }

    @Test
    fun `maps network timeout to user-friendly RailError Timeout`() = runTest {
        val provider = object : TimetableProvider {
            override val operator: RailOperator = RailOperator.THSR
            override fun getStations(): List<Station> = ThsrStationCatalog.stations
            override fun defaultOrigin(): Station = taipei
            override fun defaultDestination(): Station = tainan
            override suspend fun fetchDailyTimetable(
                origin: Station,
                destination: Station,
                date: LocalDate
            ): Result<DailyTimetableData> = Result.failure(SocketTimeoutException("read timed out"))
        }

        val repo = TimetableRepositoryImpl(
            registry = TimetableProviderRegistry(mapOf(RailOperator.THSR to provider))
        )

        val result = repo.getDailyTimetable(RailOperator.THSR, taipei.id, tainan.id, LocalDate.of(2026, 12, 25))
        assertTrue(result.isFailure)
        val ex = result.exceptionOrNull() as RailException
        assertEquals(RailError.Timeout, ex.error)
    }
}
