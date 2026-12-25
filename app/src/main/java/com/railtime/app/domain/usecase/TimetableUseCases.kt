package com.railtime.app.domain.usecase

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.model.DailyTimetableData
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.TrainService
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.model.WidgetTimetableSnapshot
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.TimetableRepository
import com.railtime.app.domain.repository.WidgetConfigRepository
import java.time.LocalDate
import javax.inject.Inject

/**
 * 查詢單日時刻表（整合快取、強制重新整理與防呆檢核）。
 */
class QueryTimetableUseCase @Inject constructor(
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
            return Result.failure(IllegalArgumentException("起訖車站不可相同"))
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
 * 若深夜剩餘班次不足 displayCount，自動銜接明日早班車，確保小工具隨時呈現有效資訊。
 */
class GetUpcomingWidgetTrainsUseCase @Inject constructor(
    private val registry: TimetableProviderRegistry,
    private val timetableRepository: TimetableRepository,
    private val clockProvider: ClockProvider
) {
    suspend operator fun invoke(
        config: WidgetConfig,
        forceRefresh: Boolean = false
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
            forceRefresh = forceRefresh
        )

        val todayData = todayResult.getOrNull()
        if (todayData == null) {
            return WidgetTimetableSnapshot(
                config = config,
                originStation = origin,
                destinationStation = destination,
                upcomingTrains = emptyList(),
                updatedAt = clockProvider.nowInstant(),
                isFromCache = false,
                errorMessage = todayResult.exceptionOrNull()?.message ?: "無法取得時刻表"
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
                forceRefresh = false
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
class SwapWidgetDirectionUseCase @Inject constructor(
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
