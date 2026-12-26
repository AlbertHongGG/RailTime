package com.railtime.app.data.provider.thsr

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.data.local.cache.LocalFareCacheStore
import com.railtime.app.data.local.cache.LocalTimetableCacheStore
import com.railtime.app.domain.model.DailyTimetable
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.RailError
import com.railtime.app.domain.model.RailException
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.TrainDetail
import com.railtime.app.domain.model.TrainService
import com.railtime.app.domain.model.toRailError
import com.railtime.app.domain.provider.StationPickerStyle
import com.railtime.app.domain.provider.TransitDescriptor
import com.railtime.app.domain.provider.TransitFilterPolicy
import com.railtime.app.domain.provider.TransitProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/**
 * 台灣高鐵獨立 Provider：
 * - 內部整合高鐵官網 `TimeTable/Search` 與 Room 當日／票價快取。
 * - 同路線當日僅請求 1 次 API（主 App 與桌面小工具共用同一快取真相來源），並支援 `forceRefresh`。
 */
class ThsrWebTimetableProvider(
    private val apiService: ThsrApiService,
    private val mapper: ThsrTimetableMapper,
    private val timetableCacheStore: LocalTimetableCacheStore,
    private val fareCacheStore: LocalFareCacheStore,
    private val clockProvider: ClockProvider
) : TransitProvider {

    companion object {
        private val FARE_TTL_MILLIS = TimeUnit.DAYS.toMillis(30)
    }

    private val apiDateFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd")

    override val descriptor: TransitDescriptor = TransitDescriptor(
        operator = RailOperator.THSR,
        maxAdvanceDays = 29,
        stationPickerStyle = StationPickerStyle.LINEAR_AXIS,
        supportsNonStopStations = true,
        supportsFares = true,
        requiresTdxCredentials = false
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
    ): Result<DailyTimetable> {
        val today = clockProvider.today()
        if (!forceRefresh) {
            val cached = runCatching {
                timetableCacheStore.get(
                    operator = RailOperator.THSR,
                    origin = origin,
                    destination = destination,
                    serviceDate = date,
                    today = today,
                    stationLookup = { id -> ThsrStationCatalog.findByCode(id.stationCode) }
                )
            }.getOrNull()
            if (cached != null) {
                return Result.success(cached)
            }
        }

        return try {
            val formattedDate = date.format(apiDateFormatter)
            val response = apiService.searchTimetable(
                searchType = "S",
                lang = "TW",
                startStation = origin.code,
                endStation = destination.code,
                outwardSearchDate = formattedDate,
                outwardSearchTime = "00:30",
                returnSearchDate = formattedDate,
                returnSearchTime = "23:30",
                discountType = ""
            )

            if (!response.success) {
                return Result.failure(RailException(RailError.ServerError(response.message)))
            }

            val nowMillis = clockProvider.nowInstant().toEpochMilli()
            val mapped = withContext(Dispatchers.Default) {
                mapper.map(
                    response = response,
                    origin = origin,
                    destination = destination,
                    requestedDate = date,
                    fetchedAtEpochMillis = nowMillis
                )
            }

            runCatching {
                timetableCacheStore.put(mapped, today)
                fareCacheStore.put(RailOperator.THSR, origin.id, destination.id, mapped.fares, nowMillis)
                timetableCacheStore.evictPastDates(today)
            }

            Result.success(mapped)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(RailException(e.toRailError(), e))
        }
    }

    override suspend fun getTrainDetail(service: TrainService): Result<TrainDetail> =
        Result.success(TrainDetail(service = service, stops = service.stops))

    override suspend fun getFares(
        origin: Station,
        destination: Station,
        date: LocalDate,
        forceRefresh: Boolean
    ): Result<List<FareOption>> {
        val nowMillis = clockProvider.nowInstant().toEpochMilli()
        if (!forceRefresh) {
            val cached = runCatching {
                fareCacheStore.get(
                    operator = RailOperator.THSR,
                    originId = origin.id,
                    destinationId = destination.id,
                    nowEpochMillis = nowMillis,
                    ttlMillis = FARE_TTL_MILLIS
                )
            }.getOrNull()
            if (cached != null) {
                return Result.success(cached)
            }
        }

        return getDailyTimetable(origin, destination, date, forceRefresh).map { it.fares }
    }
}
