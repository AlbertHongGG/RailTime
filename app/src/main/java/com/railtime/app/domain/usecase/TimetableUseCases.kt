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

class QueryTimetableUseCase(
    private val timetableRepository: TimetableRepository
) {
    suspend operator fun invoke(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId,
        date: LocalDate
    ): Result<DailyTimetableData> {
        if (originId == destinationId) {
            return Result.failure(RailException(RailError.SameStation))
        }
        return timetableRepository.getDailyTimetable(
            operator = operator,
            originId = originId,
            destinationId = destinationId,
            date = date
        )
    }
}

class GetUpcomingWidgetTrainsUseCase(
    private val registry: TimetableProviderRegistry,
    private val timetableRepository: TimetableRepository,
    private val clockProvider: ClockProvider
) {
    suspend operator fun invoke(config: WidgetConfig): WidgetTimetableSnapshot {
        val provider = registry.getProvider(config.operator)
        val origin = registry.findStation(config.originStationId) ?: provider.defaultOrigin()
        val destination = registry.findStation(config.destinationStationId) ?: provider.defaultDestination()
        val now = clockProvider.nowDateTime()
        val today = now.toLocalDate()

        val todayResult = timetableRepository.getDailyTimetable(
            operator = config.operator,
            originId = origin.id,
            destinationId = destination.id,
            date = today
        )

        val todayData = todayResult.getOrNull()
        if (todayData == null) {
            val errorMsg = todayResult.exceptionOrNull()?.toRailError()?.userMessage ?: "無法取得時刻表"
            return WidgetTimetableSnapshot(
                config = config,
                originStation = origin,
                destinationStation = destination,
                upcomingTrains = emptyList(),
                errorMessage = errorMsg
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
                date = tomorrow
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
            upcomingTrains = combined.sortedBy { it.departureDateTime }.take(config.displayCount)
        )
    }
}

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
