package com.railtime.app.data.repository

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.data.local.cache.TimetableCacheSerializer
import com.railtime.app.data.local.db.TimetableCacheDao
import com.railtime.app.data.local.db.TimetableCacheEntity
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
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger

class TimetableRepositoryImplTest {

    private val taipei = ThsrStationCatalog.findByCode("TaiPei")!!
    private val tainan = ThsrStationCatalog.findByCode("TaiNan")!!
    private val fixedInstant = Instant.parse("2026-12-25T04:00:00Z")

    private val fakeClock = object : ClockProvider {
        override val zoneId: ZoneId = ZoneId.of("Asia/Taipei")
        override fun nowInstant(): Instant = fixedInstant
    }

    private class InMemoryCacheDao : TimetableCacheDao {
        private val map = mutableMapOf<String, TimetableCacheEntity>()
        override suspend fun getByKey(cacheKey: String): TimetableCacheEntity? = map[cacheKey]
        override suspend fun upsert(entity: TimetableCacheEntity) { map[entity.cacheKey] = entity }
        override suspend fun deleteExpiredBefore(cutoffDateIso: String) {
            map.entries.removeIf { it.value.serviceDateIso < cutoffDateIso }
        }
        override suspend fun count(): Int = map.size
        override suspend fun totalPayloadBytes(): Long = map.values.sumOf { it.payloadJson.length.toLong() }
        override suspend fun clearAll() = map.clear()
    }

    @Test
    fun `deduplicates concurrent in-flight requests for the same route and date`() = runTest {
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
                delay(100)
                return Result.success(
                    DailyTimetableData(
                        operator = RailOperator.THSR,
                        originStation = origin,
                        destinationStation = destination,
                        serviceDate = date,
                        services = emptyList(),
                        fares = emptyList(),
                        fetchedAt = fixedInstant,
                        isFromCache = false
                    )
                )
            }
        }

        val repo = TimetableRepositoryImpl(
            registry = TimetableProviderRegistry(mapOf(RailOperator.THSR to provider)),
            cacheDao = InMemoryCacheDao(),
            cacheSerializer = TimetableCacheSerializer(Json { ignoreUnknownKeys = true }),
            clockProvider = fakeClock
        )

        val date = LocalDate.of(2026, 12, 25)
        val results = listOf(
            async { repo.getDailyTimetable(RailOperator.THSR, taipei.id, tainan.id, date) },
            async { repo.getDailyTimetable(RailOperator.THSR, taipei.id, tainan.id, date) },
            async { repo.getDailyTimetable(RailOperator.THSR, taipei.id, tainan.id, date) }
        ).awaitAll()

        assertTrue(results.all { it.isSuccess })
        assertEquals(1, remoteCalls.get())
    }

    @Test
    fun `maps network timeout to user-friendly RailError Timeout when cache is empty`() = runTest {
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
            registry = TimetableProviderRegistry(mapOf(RailOperator.THSR to provider)),
            cacheDao = InMemoryCacheDao(),
            cacheSerializer = TimetableCacheSerializer(Json { ignoreUnknownKeys = true }),
            clockProvider = fakeClock
        )

        val result = repo.getDailyTimetable(RailOperator.THSR, taipei.id, tainan.id, LocalDate.of(2026, 12, 25))
        assertTrue(result.isFailure)
        val ex = result.exceptionOrNull() as RailException
        assertEquals(RailError.Timeout, ex.error)
    }
}
