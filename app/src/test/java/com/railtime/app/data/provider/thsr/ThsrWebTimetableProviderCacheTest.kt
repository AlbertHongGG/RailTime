package com.railtime.app.data.provider.thsr

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.data.local.cache.LocalFareCacheStore
import com.railtime.app.data.local.cache.LocalTimetableCacheStore
import com.railtime.app.domain.model.DailyTimetable
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger

class ThsrWebTimetableProviderCacheTest {

    private val taipei = ThsrStationCatalog.findByCode("TaiPei")!!
    private val tainan = ThsrStationCatalog.findByCode("TaiNan")!!
    private val zoneId = ZoneId.of("Asia/Taipei")

    private var currentDate: LocalDate = LocalDate.of(2026, 12, 26)
    private val clock = object : ClockProvider {
        override val zoneId: ZoneId = this@ThsrWebTimetableProviderCacheTest.zoneId
        override fun nowInstant(): Instant =
            LocalDateTime.of(currentDate, LocalTime.of(10, 0)).atZone(zoneId).toInstant()
    }

    private class InMemoryTimetableCache : LocalTimetableCacheStore {
        private val map = mutableMapOf<String, Pair<LocalDate, DailyTimetable>>()

        override suspend fun get(
            operator: RailOperator,
            origin: Station,
            destination: Station,
            serviceDate: LocalDate,
            today: LocalDate,
            stationLookup: (StationId) -> Station?
        ): DailyTimetable? {
            val key = "${operator.code}|${origin.id.raw}|${destination.id.raw}|$serviceDate"
            val (fetchedDate, data) = map[key] ?: return null
            return if (fetchedDate == today) data else null
        }

        override suspend fun put(timetable: DailyTimetable, today: LocalDate) {
            val key = "${timetable.operator.code}|${timetable.originStation.id.raw}|${timetable.destinationStation.id.raw}|${timetable.serviceDate}"
            map[key] = today to timetable
        }

        override suspend fun evictPastDates(today: LocalDate) {
            map.entries.removeIf { it.value.second.serviceDate.isBefore(today) }
        }
    }

    private class InMemoryFareCache : LocalFareCacheStore {
        private val map = mutableMapOf<String, Pair<Long, List<FareOption>>>()

        override suspend fun get(
            operator: RailOperator,
            originId: StationId,
            destinationId: StationId,
            nowEpochMillis: Long,
            ttlMillis: Long
        ): List<FareOption>? {
            val key = "${operator.code}|${originId.raw}|${destinationId.raw}"
            val (ts, fares) = map[key] ?: return null
            return if (nowEpochMillis - ts <= ttlMillis) fares else null
        }

        override suspend fun put(
            operator: RailOperator,
            originId: StationId,
            destinationId: StationId,
            fares: List<FareOption>,
            nowEpochMillis: Long
        ) {
            if (fares.isEmpty()) return
            val key = "${operator.code}|${originId.raw}|${destinationId.raw}"
            map[key] = nowEpochMillis to fares
        }
    }

    @Test
    fun `hits same-day cache with zero extra API calls, supports forceRefresh, and invalidates next day`() = runTest {
        val apiCalls = AtomicInteger(0)
        val fakeApi = object : ThsrApiService {
            override suspend fun searchTimetable(
                searchType: String,
                lang: String,
                startStation: String,
                endStation: String,
                outwardSearchDate: String,
                outwardSearchTime: String,
                returnSearchDate: String,
                returnSearchTime: String,
                discountType: String
            ): ThsrSearchResponseDto {
                apiCalls.incrementAndGet()
                return ThsrSearchResponseDto(
                    success = true,
                    data = ThsrSearchDataDto(
                        departureTable = ThsrDepartureTableDto(
                            trainItems = listOf(
                                ThsrTrainItemDto(
                                    trainNumber = "0803",
                                    departureTime = "06:26",
                                    destinationTime = "08:26",
                                    duration = "02:00",
                                    runDate = outwardSearchDate
                                )
                            )
                        ),
                        priceTable = ThsrPriceTableDto(
                            coach = listOf("\$1350", "\$675")
                        )
                    )
                )
            }
        }

        val provider = ThsrWebTimetableProvider(
            apiService = fakeApi,
            mapper = ThsrTimetableMapper(),
            timetableCacheStore = InMemoryTimetableCache(),
            fareCacheStore = InMemoryFareCache(),
            clockProvider = clock
        )

        val targetDate = LocalDate.of(2026, 12, 27)

        // 1st call -> hits network
        assertTrue(provider.getDailyTimetable(taipei, tainan, targetDate).isSuccess)
        assertEquals(1, apiCalls.get())

        // 2nd call same day -> hits cache (0 network)
        assertTrue(provider.getDailyTimetable(taipei, tainan, targetDate).isSuccess)
        assertEquals(1, apiCalls.get())

        // getFares -> hits fare cache (0 network)
        val fares = provider.getFares(taipei, tainan, targetDate).getOrThrow()
        assertEquals(1350, fares.first().fullPrice)
        assertEquals(1, apiCalls.get())

        // forceRefresh -> bypasses cache
        assertTrue(provider.getDailyTimetable(taipei, tainan, targetDate, forceRefresh = true).isSuccess)
        assertEquals(2, apiCalls.get())

        // Cross-day rollover (yesterday's fetch for tomorrow is invalidated today)
        currentDate = LocalDate.of(2026, 12, 27)
        assertTrue(provider.getDailyTimetable(taipei, tainan, targetDate).isSuccess)
        assertEquals(3, apiCalls.get())
    }
}
