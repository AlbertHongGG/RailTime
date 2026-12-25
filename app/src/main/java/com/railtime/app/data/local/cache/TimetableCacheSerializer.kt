package com.railtime.app.data.local.cache

import com.railtime.app.domain.model.DailyTimetableData
import com.railtime.app.domain.model.DiscountBadge
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.StopSegmentRole
import com.railtime.app.domain.model.StopTime
import com.railtime.app.domain.model.TrainExtras
import com.railtime.app.domain.model.TrainService
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class CachedDailyTimetablePayload(
    val operatorCode: String,
    val serviceDateIso: String,
    val services: List<CachedTrainServiceDto>,
    val fares: List<CachedFareOptionDto>
)

@Serializable
private data class CachedTrainServiceDto(
    val trainNumber: String,
    val departureDateTimeIso: String,
    val arrivalDateTimeIso: String,
    val durationMinutes: Long,
    val isCrossNight: Boolean,
    val stops: List<CachedStopTimeDto>,
    val nonReservedCar: String = "",
    val isNonReservedDesignated: Boolean = false,
    val discounts: List<CachedDiscountDto> = emptyList(),
    val note: String = ""
)

@Serializable
private data class CachedStopTimeDto(
    val stationIdRaw: String,
    val departureTimeIso: String?,
    val isStopping: Boolean,
    val segmentRoleName: String,
    val colorClass: String
)

@Serializable
private data class CachedDiscountDto(
    val id: String,
    val name: String,
    val valueLabel: String,
    val colorHex: String,
    val discountRate: String
)

@Serializable
private data class CachedFareOptionDto(
    val cabinName: String,
    val fullPrice: Int,
    val concessionPrice: Int
)

/**
 * 負責將 [DailyTimetableData] 序列化存入 Room 每日快取，並毫秒級無損反序列化還原。
 */
@Singleton
class TimetableCacheSerializer @Inject constructor(
    private val json: Json
) {
    fun encode(data: DailyTimetableData): String {
        val payload = CachedDailyTimetablePayload(
            operatorCode = data.operator.code,
            serviceDateIso = data.serviceDate.toString(),
            services = data.services.map { service ->
                val thsrExtras = service.extras as? TrainExtras.Thsr
                CachedTrainServiceDto(
                    trainNumber = service.trainNumber,
                    departureDateTimeIso = service.departureDateTime.toString(),
                    arrivalDateTimeIso = service.arrivalDateTime.toString(),
                    durationMinutes = service.duration.toMinutes(),
                    isCrossNight = service.isCrossNight,
                    stops = service.stops.map { stop ->
                        CachedStopTimeDto(
                            stationIdRaw = stop.station.id.raw,
                            departureTimeIso = stop.departureTime?.toString(),
                            isStopping = stop.isStopping,
                            segmentRoleName = stop.segmentRole.name,
                            colorClass = stop.colorClass
                        )
                    },
                    nonReservedCar = thsrExtras?.nonReservedCar.orEmpty(),
                    isNonReservedDesignated = thsrExtras?.isNonReservedDesignated ?: false,
                    discounts = thsrExtras?.discounts.orEmpty().map {
                        CachedDiscountDto(it.id, it.name, it.valueLabel, it.colorHex, it.discountRate)
                    },
                    note = thsrExtras?.note.orEmpty()
                )
            },
            fares = data.fares.map { CachedFareOptionDto(it.cabinName, it.fullPrice, it.concessionPrice) }
        )
        return json.encodeToString(payload)
    }

    fun decode(
        rawJson: String,
        origin: Station,
        destination: Station,
        stationLookup: (StationId) -> Station?,
        fetchedAt: Instant
    ): DailyTimetableData? {
        val payload = runCatching { json.decodeFromString<CachedDailyTimetablePayload>(rawJson) }.getOrNull()
            ?: return null
        val operator = RailOperator.fromCode(payload.operatorCode)
        val serviceDate = runCatching { LocalDate.parse(payload.serviceDateIso) }.getOrNull() ?: return null

        val services = payload.services.mapNotNull { cached ->
            val departure = runCatching { LocalDateTime.parse(cached.departureDateTimeIso) }.getOrNull()
                ?: return@mapNotNull null
            val arrival = runCatching { LocalDateTime.parse(cached.arrivalDateTimeIso) }.getOrNull()
                ?: return@mapNotNull null
            val stops = cached.stops.mapNotNull { stop ->
                val station = stationLookup(StationId(stop.stationIdRaw)) ?: return@mapNotNull null
                val role = runCatching { StopSegmentRole.valueOf(stop.segmentRoleName) }
                    .getOrDefault(StopSegmentRole.IN_JOURNEY)
                StopTime(
                    station = station,
                    departureTime = stop.departureTimeIso?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
                    isStopping = stop.isStopping,
                    segmentRole = role,
                    colorClass = stop.colorClass
                )
            }
            TrainService(
                operator = operator,
                trainNumber = cached.trainNumber,
                serviceDate = serviceDate,
                departureDateTime = departure,
                arrivalDateTime = arrival,
                duration = Duration.ofMinutes(cached.durationMinutes),
                isCrossNight = cached.isCrossNight,
                originStation = origin,
                destinationStation = destination,
                stops = stops,
                extras = TrainExtras.Thsr(
                    nonReservedCar = cached.nonReservedCar,
                    isNonReservedDesignated = cached.isNonReservedDesignated,
                    discounts = cached.discounts.map {
                        DiscountBadge(it.id, it.name, it.valueLabel, it.colorHex, it.discountRate)
                    },
                    note = cached.note
                )
            )
        }

        val fares = payload.fares.map { FareOption(it.cabinName, it.fullPrice, it.concessionPrice) }

        return DailyTimetableData(
            operator = operator,
            originStation = origin,
            destinationStation = destination,
            serviceDate = serviceDate,
            services = services,
            fares = fares,
            fetchedAt = fetchedAt,
            isFromCache = true
        )
    }
}
