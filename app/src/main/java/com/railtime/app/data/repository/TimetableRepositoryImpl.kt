package com.railtime.app.data.repository

import com.railtime.app.domain.model.DailyTimetableData
import com.railtime.app.domain.model.RailError
import com.railtime.app.domain.model.RailException
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.toRailError
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.TimetableRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/**
 * 純粹直連時刻表倉儲：
 * 每次查詢直接向官方 API 取得當日班表，不設多餘本地快取；
 * 僅保留進行中請求去重 (In-Flight Deduplication) 以防短時間連點重複發送相同請求。
 */
class TimetableRepositoryImpl(
    private val registry: TimetableProviderRegistry
) : TimetableRepository {

    private val inFlightRequests = ConcurrentHashMap<String, Deferred<Result<DailyTimetableData>>>()

    override suspend fun getDailyTimetable(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId,
        date: LocalDate
    ): Result<DailyTimetableData> {
        val origin = registry.findStation(originId)
            ?: return Result.failure(RailException(RailError.Unknown("找不到起站")))
        val destination = registry.findStation(destinationId)
            ?: return Result.failure(RailException(RailError.Unknown("找不到迄站")))

        val requestKey = "${operator.code}|${originId.raw}|${destinationId.raw}|$date"
        val newDeferred = CompletableDeferred<Result<DailyTimetableData>>()
        val existing = inFlightRequests.putIfAbsent(requestKey, newDeferred)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val provider = registry.getProvider(operator)
            val result = provider.fetchDailyTimetable(origin, destination, date)
                .recoverCatching { throw RailException(it.toRailError(), it) }
            newDeferred.complete(result)
            result
        } catch (t: Throwable) {
            newDeferred.completeExceptionally(t)
            throw t
        } finally {
            inFlightRequests.remove(requestKey, newDeferred)
        }
    }
}
