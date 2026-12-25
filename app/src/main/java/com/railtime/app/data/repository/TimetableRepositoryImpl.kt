package com.railtime.app.data.repository

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.data.local.cache.TimetableCacheSerializer
import com.railtime.app.data.local.db.TimetableCacheDao
import com.railtime.app.data.local.db.TimetableCacheEntity
import com.railtime.app.domain.model.DailyTimetableData
import com.railtime.app.domain.model.RailError
import com.railtime.app.domain.model.RailException
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.toRailError
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.CacheStats
import com.railtime.app.domain.repository.TimetableRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/**
 * 單一職責時刻表倉儲：
 * 1. 每日路線 Room 快取（TTL 6 小時），支援 [cacheOnly] 零網路極速讀取。
 * 2. In-Flight Request Deduplication：同一路線與日期若已有遠端請求進行中，併發呼叫自動共用同一結果，
 *    避免對高鐵伺服器重複發送耗時 3~6 秒的請求。
 * 3. 網路異常時自動降級回傳過期本地快取，確保離線與弱網體驗不中斷。
 */
class TimetableRepositoryImpl(
    private val registry: TimetableProviderRegistry,
    private val cacheDao: TimetableCacheDao,
    private val cacheSerializer: TimetableCacheSerializer,
    private val clockProvider: ClockProvider
) : TimetableRepository {

    companion object {
        private val CACHE_TTL: Duration = Duration.ofHours(6)
    }

    private val inFlightRequests = ConcurrentHashMap<String, Deferred<Result<DailyTimetableData>>>()

    override suspend fun getDailyTimetable(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId,
        date: LocalDate,
        forceRefresh: Boolean,
        cacheOnly: Boolean
    ): Result<DailyTimetableData> {
        val origin = registry.findStation(originId)
            ?: return Result.failure(RailException(RailError.Unknown("找不到起站 $originId")))
        val destination = registry.findStation(destinationId)
            ?: return Result.failure(RailException(RailError.Unknown("找不到迄站 $destinationId")))

        val cacheKey = buildCacheKey(operator, originId, destinationId, date)
        val now = clockProvider.nowInstant()

        val cachedData = cacheDao.getByKey(cacheKey)?.let { entity ->
            cacheSerializer.decode(
                rawJson = entity.payloadJson,
                origin = origin,
                destination = destination,
                stationLookup = { registry.findStation(it) },
                fetchedAt = Instant.ofEpochMilli(entity.fetchedAtEpochMillis)
            )
        }

        if (cacheOnly) {
            return if (cachedData != null) {
                Result.success(cachedData)
            } else {
                Result.failure(RailException(RailError.NetworkUnavailable))
            }
        }

        if (!forceRefresh && cachedData != null) {
            val age = Duration.between(cachedData.fetchedAt, now)
            if (age < CACHE_TTL) {
                return Result.success(cachedData)
            }
        }

        // In-Flight Request Deduplication
        val newDeferred = CompletableDeferred<Result<DailyTimetableData>>()
        val existingDeferred = inFlightRequests.putIfAbsent(cacheKey, newDeferred)
        if (existingDeferred != null) {
            return existingDeferred.await()
        }

        return try {
            val provider = registry.getProvider(operator)
            val remoteResult = provider.fetchDailyTimetable(origin, destination, date)

            val resolved = remoteResult.fold(
                onSuccess = { freshData ->
                    val encoded = cacheSerializer.encode(freshData)
                    cacheDao.upsert(
                        TimetableCacheEntity(
                            cacheKey = cacheKey,
                            operatorCode = operator.code,
                            originStationId = origin.id.raw,
                            destinationStationId = destination.id.raw,
                            serviceDateIso = date.toString(),
                            payloadJson = encoded,
                            fetchedAtEpochMillis = freshData.fetchedAt.toEpochMilli()
                        )
                    )
                    cacheDao.deleteExpiredBefore(clockProvider.today().minusDays(2).toString())
                    Result.success(freshData)
                },
                onFailure = { error ->
                    if (cachedData != null) {
                        Result.success(cachedData)
                    } else {
                        Result.failure(RailException(error.toRailError(), error))
                    }
                }
            )
            newDeferred.complete(resolved)
            resolved
        } catch (t: Throwable) {
            newDeferred.completeExceptionally(t)
            throw t
        } finally {
            inFlightRequests.remove(cacheKey, newDeferred)
        }
    }

    override suspend fun getCacheStats(): CacheStats {
        val count = cacheDao.count()
        val bytes = cacheDao.totalPayloadBytes()
        return CacheStats(entryCount = count, totalBytes = bytes)
    }

    override suspend fun clearCache() = cacheDao.clearAll()

    private fun buildCacheKey(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId,
        date: LocalDate
    ): String = "${operator.code}|${originId.raw}|${destinationId.raw}|$date"
}
