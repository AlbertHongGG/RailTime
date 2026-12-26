package com.railtime.app.data.repository

import com.railtime.app.domain.model.DailyTimetable
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.RailError
import com.railtime.app.domain.model.RailException
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.TrainDetail
import com.railtime.app.domain.model.TrainService
import com.railtime.app.domain.model.toRailError
import com.railtime.app.domain.provider.TransitProviderRegistry
import com.railtime.app.domain.repository.TimetableRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/**
 * 運具時刻表統一門面倉儲：
 * - 透過 [TransitProviderRegistry] 分派請求給各獨立 Provider，上層完全不感知快取與 API 細節。
 * - 提供並發單飛去重 (In-Flight Deduplication)，防止同一路線同時發出重複請求。
 */
class TimetableRepositoryImpl(
    private val registry: TransitProviderRegistry
) : TimetableRepository {

    private val inFlightRequests = ConcurrentHashMap<String, Deferred<Result<DailyTimetable>>>()

    override suspend fun getDailyTimetable(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId,
        date: LocalDate,
        forceRefresh: Boolean
    ): Result<DailyTimetable> {
        val origin = registry.findStation(originId)
            ?: return Result.failure(RailException(RailError.Unknown("找不到出發站")))
        val destination = registry.findStation(destinationId)
            ?: return Result.failure(RailException(RailError.Unknown("找不到抵達站")))

        val requestKey = "${operator.code}|${originId.raw}|${destinationId.raw}|$date|$forceRefresh"
        val newDeferred = CompletableDeferred<Result<DailyTimetable>>()
        val existing = inFlightRequests.putIfAbsent(requestKey, newDeferred)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val provider = registry.getProvider(operator)
            val result = provider.getDailyTimetable(origin, destination, date, forceRefresh)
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

    override suspend fun getTrainDetail(service: TrainService): Result<TrainDetail> {
        val provider = registry.getProvider(service.operator)
        return provider.getTrainDetail(service)
            .recoverCatching { throw RailException(it.toRailError(), it) }
    }

    override suspend fun getFares(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId,
        date: LocalDate,
        forceRefresh: Boolean
    ): Result<List<FareOption>> {
        val origin = registry.findStation(originId)
            ?: return Result.failure(RailException(RailError.Unknown("找不到出發站")))
        val destination = registry.findStation(destinationId)
            ?: return Result.failure(RailException(RailError.Unknown("找不到抵達站")))
        val provider = registry.getProvider(operator)
        return provider.getFares(origin, destination, date, forceRefresh)
            .recoverCatching { throw RailException(it.toRailError(), it) }
    }
}
