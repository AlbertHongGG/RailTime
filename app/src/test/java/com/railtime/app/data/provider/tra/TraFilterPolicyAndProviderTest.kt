package com.railtime.app.data.provider.tra

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.data.local.cache.LocalFareCacheStore
import com.railtime.app.data.local.cache.LocalTimetableCacheStore
import com.railtime.app.domain.model.DailyTimetable
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.provider.FilterContext
import com.railtime.app.domain.provider.TransitFilterCriteria
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger

class TraFilterPolicyAndProviderTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val catalog by lazy {
        TraStationCatalog.fromJson(File("src/main/assets/tra_stations.json").readText(Charsets.UTF_8), json)
    }
    private val zoneId = ZoneId.of("Asia/Taipei")
    private val fixedDate = LocalDate.of(2026, 12, 26)
    private val clock = object : ClockProvider {
        override val zoneId: ZoneId = this@TraFilterPolicyAndProviderTest.zoneId
        override fun nowInstant(): Instant =
            LocalDateTime.of(fixedDate, LocalTime.of(9, 0)).atZone(zoneId).toInstant()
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
        ): DailyTimetable? = map["${operator.code}|${origin.id.raw}|${destination.id.raw}|$serviceDate"]
            ?.takeIf { it.first == today }?.second

        override suspend fun put(timetable: DailyTimetable, today: LocalDate) {
            val k = "${timetable.operator.code}|${timetable.originStation.id.raw}|${timetable.destinationStation.id.raw}|${timetable.serviceDate}"
            map[k] = today to timetable
        }

        override suspend fun evictPastDates(today: LocalDate) = Unit
    }

    private class InMemoryFareCache : LocalFareCacheStore {
        private val map = mutableMapOf<String, Pair<Long, List<FareOption>>>()
        override suspend fun get(
            operator: RailOperator,
            originId: StationId,
            destinationId: StationId,
            nowEpochMillis: Long,
            ttlMillis: Long
        ): List<FareOption>? = map["${operator.code}|${originId.raw}|${destinationId.raw}"]
            ?.takeIf { nowEpochMillis - it.first <= ttlMillis }?.second

        override suspend fun put(
            operator: RailOperator,
            originId: StationId,
            destinationId: StationId,
            fares: List<FareOption>,
            nowEpochMillis: Long
        ) {
            map["${operator.code}|${originId.raw}|${destinationId.raw}"] = nowEpochMillis to fares
        }
    }

    @Test
    fun `caches OD timetable, train detail, and 30-day fares independently with zero redundant API calls`() = runTest {
        val odCalls = AtomicInteger(0)
        val detailCalls = AtomicInteger(0)
        val fareCalls = AtomicInteger(0)

        val fakeApi = object : TdxTraApiService {
            override suspend fun getDailyTimetableOd(
                originStationId: String,
                destStationId: String,
                trainDateIso: String,
                format: String
            ): TdxTraDailyTimetableResponseDto {
                odCalls.incrementAndGet()
                return TdxTraDailyTimetableResponseDto(
                    trainTimetables = listOf(
                        TdxTraTrainTimetableDto(
                            trainInfo = TdxTraTrainInfoDto(trainNo = "1", trainTypeCode = "3", serviceType = 4),
                            stopTimes = listOf(
                                TdxTraStopTimeDto(1, "1000", TdxLocalizedNameDto("臺北"), "06:22", "06:22"),
                                TdxTraStopTimeDto(2, "4400", TdxLocalizedNameDto("高雄"), "11:18", "11:20")
                            )
                        ),
                        TdxTraTrainTimetableDto(
                            trainInfo = TdxTraTrainInfoDto(trainNo = "111", trainTypeCode = "11", tripLine = 1),
                            stopTimes = listOf(
                                TdxTraStopTimeDto(1, "1000", TdxLocalizedNameDto("臺北"), "10:00", "10:00"),
                                TdxTraStopTimeDto(2, "4400", TdxLocalizedNameDto("高雄"), "14:04", "14:06")
                            )
                        ),
                        TdxTraTrainTimetableDto(
                            trainInfo = TdxTraTrainInfoDto(trainNo = "2008", trainTypeCode = "10", tripLine = 0),
                            stopTimes = listOf(
                                TdxTraStopTimeDto(1, "1000", TdxLocalizedNameDto("臺北"), "11:00", "11:00"),
                                TdxTraStopTimeDto(2, "4400", TdxLocalizedNameDto("高雄"), "16:30", "16:30")
                            )
                        )
                    )
                )
            }

            override suspend fun getTrainTimetableByFilter(
                trainDateIso: String,
                filter: String,
                format: String
            ): TdxTraDailyTimetableResponseDto {
                detailCalls.incrementAndGet()
                val trainNo = filter.substringAfter("'").substringBefore("'")
                return TdxTraDailyTimetableResponseDto(
                    trainTimetables = listOf(
                        TdxTraTrainTimetableDto(
                            trainInfo = TdxTraTrainInfoDto(trainNo = trainNo),
                            stopTimes = listOf(
                                TdxTraStopTimeDto(1, "1000", TdxLocalizedNameDto("臺北"), "10:00", "10:00"),
                                TdxTraStopTimeDto(2, "3300", TdxLocalizedNameDto("臺中"), "12:00", "12:02"),
                                TdxTraStopTimeDto(3, "4400", TdxLocalizedNameDto("高雄"), "14:04", "14:06")
                            )
                        )
                    )
                )
            }

            override suspend fun getOdFare(
                originStationId: String,
                destStationId: String,
                format: String
            ): TdxTraOdFareResponseDto {
                fareCalls.incrementAndGet()
                return TdxTraOdFareResponseDto(
                    odFares = listOf(
                        TdxTraOdFareDto(
                            trainType = 11,
                            fares = listOf(TdxTraFareItemDto(1, 1, 1, 994))
                        )
                    )
                )
            }
        }

        val provider = TdxTraTimetableProvider(
            apiService = fakeApi,
            mapper = TraTimetableMapper(),
            stationCatalog = catalog,
            timetableCacheStore = InMemoryTimetableCache(),
            fareCacheStore = InMemoryFareCache(),
            clockProvider = clock
        )

        val origin = catalog.defaultOrigin
        val dest = catalog.defaultDestination

        // 1. Same-day OD cache hit
        val tt1 = provider.getDailyTimetable(origin, dest, fixedDate).getOrThrow()
        val tt2 = provider.getDailyTimetable(origin, dest, fixedDate).getOrThrow()
        assertEquals(3, tt1.services.size)
        assertEquals(3, tt2.services.size)
        assertEquals(1, odCalls.get())

        // 2. TraFilterPolicy default hides SPECIAL train "1"
        val ctx = FilterContext(fixedDate, isToday = true, startTime = null, referenceNow = LocalDateTime.of(fixedDate, LocalTime.of(9, 0)))
        val defaultFiltered = provider.filterPolicy.apply(tt1.services, provider.filterPolicy.defaultCriteria(ctx), ctx)
        assertEquals(listOf("111", "2008"), defaultFiltered.map { it.trainNumber })

        // Filter only local group
        val localOnly = provider.filterPolicy.apply(
            tt1.services,
            TransitFilterCriteria(
                toggles = mapOf(TraFilterPolicy.KEY_HIDE_SPECIAL to true),
                multiChoices = mapOf(TraFilterPolicy.KEY_TRAIN_GROUPS to setOf(TraFilterPolicy.GROUP_LOCAL))
            ),
            ctx
        )
        assertEquals(listOf("2008"), localOnly.map { it.trainNumber })

        // 3. On-demand TrainDetail cache hit
        val train111 = defaultFiltered.first()
        val detail1 = provider.getTrainDetail(train111).getOrThrow()
        val detail2 = provider.getTrainDetail(train111).getOrThrow()
        assertEquals(3, detail1.stops.size)
        assertEquals(3, detail2.stops.size)
        assertEquals(1, detailCalls.get())

        // 4. 30-day Fare cache hit
        val fares1 = provider.getFares(origin, dest, fixedDate).getOrThrow()
        val fares2 = provider.getFares(origin, dest, fixedDate).getOrThrow()
        assertTrue(fares1.isNotEmpty())
        assertEquals(994, fares2.first().fullPrice)
        assertEquals(1, fareCalls.get())
    }
}
