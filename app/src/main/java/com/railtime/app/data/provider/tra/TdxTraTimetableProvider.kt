package com.railtime.app.data.provider.tra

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
import retrofit2.HttpException
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * 台灣鐵路（TDX v3）獨立 Provider：
 * - `getDailyTimetable`：呼叫 `/DailyTrainTimetable/OD/{O}/to/{D}/{Date}`，同路線當日僅打 1 次並共用 Room 快取。
 * - `getTrainDetail`：按需呼叫 `/DailyTrainTimetable/TrainNo/{TrainNo}/TrainDate/{Date}` 取得完整停靠站，同日記憶體快取。
 * - `getFares`：呼叫 `/ODFare/{O}/to/{D}` 並快取 30 天，與班表查詢解耦互不拖慢。
 */
class TdxTraTimetableProvider(
    private val apiService: TdxTraApiService,
    private val mapper: TraTimetableMapper,
    private val stationCatalog: TraStationCatalog,
    private val timetableCacheStore: LocalTimetableCacheStore,
    private val fareCacheStore: LocalFareCacheStore,
    private val clockProvider: ClockProvider
) : TransitProvider {

    companion object {
        private val FARE_TTL_MILLIS = TimeUnit.DAYS.toMillis(30)
    }

    private val detailCache = ConcurrentHashMap<String, Pair<LocalDate, TrainDetail>>()

    override val descriptor: TransitDescriptor = TransitDescriptor(
        operator = RailOperator.TRA,
        maxAdvanceDays = 60,
        stationPickerStyle = StationPickerStyle.SEARCHABLE_GROUPED,
        supportsNonStopStations = false,
        supportsFares = true,
        requiresTdxCredentials = true
    )

    override val filterPolicy: TransitFilterPolicy = TraFilterPolicy()

    override fun getStations(): List<Station> = stationCatalog.stations

    override fun defaultOrigin(): Station = stationCatalog.defaultOrigin

    override fun defaultDestination(): Station = stationCatalog.defaultDestination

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
                    operator = RailOperator.TRA,
                    origin = origin,
                    destination = destination,
                    serviceDate = date,
                    today = today,
                    stationLookup = stationCatalog::findById
                )
            }.getOrNull()
            if (cached != null) {
                return Result.success(cached)
            }
        }

        return try {
            val response = apiService.getDailyTimetableOd(
                originStationId = origin.code,
                destStationId = destination.code,
                trainDateIso = date.toString()
            )
            val nowMillis = clockProvider.nowInstant().toEpochMilli()
            val mapped = withContext(Dispatchers.Default) {
                mapper.mapDailyTimetable(
                    response = response,
                    origin = origin,
                    destination = destination,
                    requestedDate = date,
                    fetchedAtEpochMillis = nowMillis
                )
            }
            runCatching {
                timetableCacheStore.put(mapped, today)
                timetableCacheStore.evictPastDates(today)
            }
            Result.success(mapped)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(mapTdxException(e))
        }
    }

    override suspend fun getTrainDetail(service: TrainService): Result<TrainDetail> {
        val today = clockProvider.today()
        val cacheKey = "${service.trainNumber}|${service.serviceDate}|${service.originStation.code}|${service.destinationStation.code}"
        detailCache[cacheKey]?.let { (fetchedDate, detail) ->
            if (fetchedDate == today) {
                return Result.success(detail)
            }
        }

        return try {
            val response = apiService.getTrainTimetableByFilter(
                trainDateIso = service.serviceDate.toString(),
                filter = "TrainInfo/TrainNo eq '${service.trainNumber}'"
            )
            val detail = withContext(Dispatchers.Default) {
                mapper.mapTrainDetail(
                    service = service,
                    response = response,
                    stationResolver = stationCatalog::findByCode
                )
            }
            detailCache[cacheKey] = today to detail
            Result.success(detail)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            // 若詳細停靠站暫時取得失敗，回傳錯誤讓呼叫端決定是否退回起訖兩站
            Result.failure(mapTdxException(e))
        }
    }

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
                    operator = RailOperator.TRA,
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

        return try {
            val response = apiService.getOdFare(
                originStationId = origin.code,
                destStationId = destination.code
            )
            val fares = withContext(Dispatchers.Default) {
                mapper.mapFares(response)
            }
            runCatching {
                fareCacheStore.put(RailOperator.TRA, origin.id, destination.id, fares, nowMillis)
            }
            Result.success(fares)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(mapTdxException(e))
        }
    }

    private fun mapTdxException(e: Exception): RailException {
        if (e is RailException) return e
        if (e is HttpException) {
            val err = when (e.code()) {
                401, 403 -> RailError.AuthFailed()
                429 -> RailError.RateLimited
                else -> RailError.ServerError("台鐵 TDX 系統暫時無法服務 (HTTP ${e.code()})")
            }
            return RailException(err, e)
        }
        return RailException(e.toRailError(), e)
    }
}
