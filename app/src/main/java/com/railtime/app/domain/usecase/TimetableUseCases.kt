package com.railtime.app.domain.usecase

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.model.DailyTimetableData
import com.railtime.app.domain.model.RailError
import com.railtime.app.domain.model.RailException
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.TrainService
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.model.WidgetTimetableSnapshot
import com.railtime.app.domain.model.toRailError
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.TimetableRepository
import com.railtime.app.domain.repository.WidgetConfigRepository
import java.time.LocalDate

/**
 * 查詢單日時刻表（整合快取、強制重新整理與領域防呆檢核）。
 */
class QueryTimetableUseCase(
    private val timetableRepository: TimetableRepository
) {
    suspend operator fun invoke(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId,
        date: LocalDate,
        forceRefresh: Boolean = false
    ): Result<DailyTimetableData> {
        if (originId == destinationId) {
            return Result.failure(RailException(RailError.SameStation))
        }
        return timetableRepository.getDailyTimetable(
            operator = operator,
            originId = originId,
            destinationId = destinationId,
            date = date,
            forceRefresh = forceRefresh
        )
    }
}

/**
 * 取得指定桌面小工具接下來要發車的 N 班車次。
 * - 支援 [cacheOnly] 零網路快速通道，確保 Glance 渲染不被慢速網路卡死。
 * - 若深夜剩餘班次不足 displayCount，自動銜接明日頭班車次。
 */
class GetUpcomingWidgetTrainsUseCase(
    private val registry: TimetableProviderRegistry,
    private val timetableRepository: TimetableRepository,
    private val clockProvider: ClockProvider
) {
    suspend operator fun invoke(
        config: WidgetConfig,
        forceRefresh: Boolean = false,
        cacheOnly: Boolean = false
    ): WidgetTimetableSnapshot {
        val provider = registry.getProvider(config.operator)
        val origin = registry.findStation(config.originStationId) ?: provider.defaultOrigin()
        val destination = registry.findStation(config.destinationStationId) ?: provider.defaultDestination()
        val now = clockProvider.nowDateTime()
        val today = now.toLocalDate()

        val todayResult = timetableRepository.getDailyTimetable(
            operator = config.operator,
            originId = origin.id,
            destinationId = destination.id,
            date = today,
            forceRefresh = forceRefresh,
            cacheOnly = cacheOnly
        )

        val todayData = todayResult.getOrNull()
        if (todayData == null) {
            val errorMsg = todayResult.exceptionOrNull()?.toRailError()?.userMessage ?: "無法取得時刻表"
            return WidgetTimetableSnapshot(
                config = config,
                originStation = origin,
                destinationStation = destination,
                upcomingTrains = emptyList(),
                updatedAt = clockProvider.nowInstant(),
                isFromCache = false,
                errorMessage = if (cacheOnly) null else errorMsg
            )
        }

        val combined = mutableListOf<TrainService>()
        combined.addAll(todayData.services.filter { !it.departureDateTime.isBefore(now) })

        if (combined.size < config.displayCount) {
            val tomorrow = today.plusDays(1)
            val tomorrowData = timetableRepository.getDailyTimetable(
                operator = config.operator,
                originId = origin.id,
                destinationId = destination.id,
                date = tomorrow,
                forceRefresh = false,
                cacheOnly = cacheOnly
            ).getOrNull()
            if (tomorrowData != null) {
                val existingKeys = combined.map { "${it.trainNumber}_${it.departureDateTime}" }.toSet()
                tomorrowData.services
                    .filter { !it.departureDateTime.isBefore(now) }
                    .filter { "${it.trainNumber}_${it.departureDateTime}" !in existingKeys }
                    .forEach { combined.add(it) }
            }
        }

        return WidgetTimetableSnapshot(
            config = config,
            originStation = origin,
            destinationStation = destination,
            upcomingTrains = combined.sortedBy { it.departureDateTime }.take(config.displayCount),
            updatedAt = todayData.fetchedAt,
            isFromCache = todayData.isFromCache
        )
    }
}

/**
 * 桌面小工具一鍵反轉起訖方向（例如 台北 → 台南 ⇄ 台南 → 台北）。
 */
class SwapWidgetDirectionUseCase(
    private val widgetConfigRepository: WidgetConfigRepository
) {
    suspend operator fun invoke(appWidgetId: Int): WidgetConfig? {
        val current = widgetConfigRepository.getByWidgetId(appWidgetId) ?: return null
        val swapped = current.copy(
            originStationId = current.destinationStationId,
            destinationStationId = current.originStationId
        )
        widgetConfigRepository.upsert(swapped)
        return swapped
    }
}
