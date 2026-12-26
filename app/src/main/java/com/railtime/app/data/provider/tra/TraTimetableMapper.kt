package com.railtime.app.data.provider.tra

import com.railtime.app.domain.model.DailyTimetable
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.StopSegmentRole
import com.railtime.app.domain.model.StopTime
import com.railtime.app.domain.model.TraTrainCategory
import com.railtime.app.domain.model.TraTripLine
import com.railtime.app.domain.model.TrainDetail
import com.railtime.app.domain.model.TrainExtras
import com.railtime.app.domain.model.TrainService
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class TraTimetableMapper {

    fun mapDailyTimetable(
        response: TdxTraDailyTimetableResponseDto,
        origin: Station,
        destination: Station,
        requestedDate: LocalDate,
        fetchedAtEpochMillis: Long = System.currentTimeMillis()
    ): DailyTimetable {
        val services = response.trainTimetables
            .mapNotNull { dto -> mapTrainService(dto, origin, destination, requestedDate) }
            .sortedBy { it.departureDateTime }

        return DailyTimetable(
            operator = RailOperator.TRA,
            originStation = origin,
            destinationStation = destination,
            serviceDate = requestedDate,
            services = services,
            fares = emptyList(),
            fetchedAtEpochMillis = fetchedAtEpochMillis
        )
    }

    fun mapTrainDetail(
        service: TrainService,
        response: TdxTraDailyTimetableResponseDto,
        stationResolver: (String) -> Station?
    ): TrainDetail {
        val timetable = response.trainTimetables.firstOrNull()
            ?: return TrainDetail(service = service, stops = service.stops)

        val orderedDtos = timetable.stopTimes.sortedBy { it.stopSequence }
        val originIdx = orderedDtos.indexOfFirst { it.stationId == service.originStation.code }
        val destIdx = orderedDtos.indexOfFirst { it.stationId == service.destinationStation.code }

        val stops = orderedDtos.mapIndexed { index, dto ->
            val station = stationResolver(dto.stationId) ?: Station(
                id = StationId.of(RailOperator.TRA, dto.stationId),
                operator = RailOperator.TRA,
                code = dto.stationId,
                stationNo = dto.stationId,
                nameZh = dto.stationName.zhTw.replace('臺', '台').ifBlank { dto.stationId },
                nameEn = dto.stationName.en,
                sortOrder = index
            )
            val role = when {
                originIdx == -1 || destIdx == -1 -> StopSegmentRole.IN_JOURNEY
                index < originIdx -> StopSegmentRole.BEFORE_BOARDING
                index == originIdx -> StopSegmentRole.BOARDING
                index < destIdx -> StopSegmentRole.IN_JOURNEY
                index == destIdx -> StopSegmentRole.ALIGHTING
                else -> StopSegmentRole.AFTER_ALIGHTING
            }
            StopTime(
                station = station,
                arrivalTime = parseLocalTime(dto.arrivalTime),
                departureTime = parseLocalTime(dto.departureTime),
                isStopping = dto.suspendedFlag == 0,
                segmentRole = role
            )
        }

        val note = timetable.trainInfo.note.trim().ifBlank { service.extras.note }
        return TrainDetail(service = service, stops = stops, note = note)
    }

    fun mapFares(response: TdxTraOdFareResponseDto): List<FareOption> {
        data class TierDef(
            val tierId: String,
            val displayName: String,
            val shortName: String,
            val displayOrder: Int,
            val trainTypes: Set<Int>
        )

        val tiers = listOf(
            TierDef("TZE_CHIANG", "自強號", "自強", 0, setOf(1, 2, 3, 11)),
            TierDef("CHU_KUANG", "莒光號", "莒光", 1, setOf(4)),
            TierDef("LOCAL", "區間車", "區間", 2, setOf(6, 10))
        )

        val result = mutableListOf<FareOption>()
        for (tier in tiers) {
            val matching = response.odFares.filter { it.trainType in tier.trainTypes }
            if (matching.isEmpty()) continue

            val candidatePrices = matching.mapNotNull { od ->
                val standardSingle = od.fares.filter { it.ticketType == 1 && it.cabinClass == 1 }
                val adult = standardSingle.firstOrNull { it.fareClass == 1 }?.price
                    ?: return@mapNotNull null
                val concession = standardSingle.firstOrNull { it.fareClass == 4 }?.price
                    ?: standardSingle.firstOrNull { it.fareClass == 3 }?.price
                    ?: (adult / 2)
                adult to concession
            }

            val best = candidatePrices.minByOrNull { it.first } ?: continue
            result.add(
                FareOption(
                    tierId = tier.tierId,
                    displayName = tier.displayName,
                    shortName = tier.shortName,
                    displayOrder = tier.displayOrder,
                    fullPrice = best.first,
                    concessionPrice = best.second
                )
            )
        }
        return result.sortedBy { it.displayOrder }
    }

    private fun mapTrainService(
        dto: TdxTraTrainTimetableDto,
        origin: Station,
        destination: Station,
        requestedDate: LocalDate
    ): TrainService? {
        val info = dto.trainInfo
        val trainNo = info.trainNo.trim()
        if (trainNo.isBlank() || dto.stopTimes.size < 2) return null

        val orderedStops = dto.stopTimes.sortedBy { it.stopSequence }
        val originDto = orderedStops.first()
        val destDto = orderedStops.last()

        val depTime = parseLocalTime(originDto.departureTime)
            ?: parseLocalTime(originDto.arrivalTime)
            ?: return null
        val arrTime = parseLocalTime(destDto.arrivalTime)
            ?: parseLocalTime(destDto.departureTime)
            ?: return null

        val departureDateTime = requestedDate.atTime(depTime)
        var arrivalDateTime = requestedDate.atTime(arrTime)
        if (arrivalDateTime.isBefore(departureDateTime)) {
            arrivalDateTime = arrivalDateTime.plusDays(1)
        }

        val duration = Duration.between(departureDateTime, arrivalDateTime).coerceAtLeast(Duration.ZERO)
        val category = resolveTrainCategory(info)
        val tripLine = TraTripLine.fromCode(info.tripLine)

        val initialStops = listOf(
            StopTime(
                station = origin,
                arrivalTime = parseLocalTime(originDto.arrivalTime),
                departureTime = depTime,
                isStopping = true,
                segmentRole = StopSegmentRole.BOARDING
            ),
            StopTime(
                station = destination,
                arrivalTime = arrTime,
                departureTime = parseLocalTime(destDto.departureTime),
                isStopping = true,
                segmentRole = StopSegmentRole.ALIGHTING
            )
        )

        return TrainService(
            operator = RailOperator.TRA,
            trainNumber = trainNo,
            serviceDate = requestedDate,
            departureDateTime = departureDateTime,
            arrivalDateTime = arrivalDateTime,
            duration = duration,
            isCrossNight = arrivalDateTime.toLocalDate().isAfter(departureDateTime.toLocalDate()),
            originStation = origin,
            destinationStation = destination,
            stops = initialStops,
            extras = TrainExtras.Tra(
                category = category,
                tripLine = tripLine,
                isSuspended = info.suspendedFlag != 0,
                isExtraTrain = info.extraTrainFlag != 0,
                note = info.note.trim()
            )
        )
    }

    internal fun resolveTrainCategory(info: TdxTraTrainInfoDto): TraTrainCategory {
        val rawName = info.trainTypeName.zhTw
        if (info.serviceType == 4 || info.trainTypeId == "1106" || rawName.contains("專開")) {
            return TraTrainCategory.SPECIAL
        }
        return when (info.trainTypeCode.trim()) {
            "1" -> TraTrainCategory.TAROKO
            "2" -> TraTrainCategory.PUYUMA
            "11" -> TraTrainCategory.EMU3000
            "3" -> TraTrainCategory.TZE_CHIANG
            "4" -> TraTrainCategory.CHU_KUANG
            "10" -> TraTrainCategory.LOCAL_FAST
            "6", "5", "7" -> TraTrainCategory.LOCAL
            else -> when {
                rawName.contains("3000") -> TraTrainCategory.EMU3000
                rawName.contains("普悠瑪") -> TraTrainCategory.PUYUMA
                rawName.contains("太魯閣") -> TraTrainCategory.TAROKO
                rawName.contains("自強") -> TraTrainCategory.TZE_CHIANG
                rawName.contains("莒光") -> TraTrainCategory.CHU_KUANG
                rawName.contains("區間快") -> TraTrainCategory.LOCAL_FAST
                else -> TraTrainCategory.LOCAL
            }
        }
    }

    private fun parseLocalTime(raw: String?): LocalTime? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.trim().split(":")
        if (parts.size < 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return LocalTime.of(hour, minute)
    }
}
