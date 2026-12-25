package com.railtime.app.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Serializable
enum class RailOperator(
    val displayNameZh: String,
    val shortNameZh: String,
    val code: String
) {
    THSR(displayNameZh = "台灣高鐵", shortNameZh = "高鐵", code = "THSR");

    companion object {
        fun fromCode(code: String): RailOperator =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: THSR
    }
}

@JvmInline
@Serializable
value class StationId(val raw: String) {
    val operatorCode: String get() = raw.substringBefore(':', "")
    val stationCode: String get() = raw.substringAfter(':', raw)

    companion object {
        fun of(operator: RailOperator, code: String): StationId = StationId("${operator.code}:$code")
    }
}

@Immutable
data class Station(
    val id: StationId,
    val operator: RailOperator,
    val code: String,
    val stationNo: String,
    val nameZh: String,
    val nameEn: String,
    val sortOrder: Int,
    val transferHubId: String? = null
)

enum class StopSegmentRole {
    BEFORE_BOARDING,
    BOARDING,
    IN_JOURNEY,
    ALIGHTING,
    AFTER_ALIGHTING
}

@Immutable
data class StopTime(
    val station: Station,
    val departureTime: LocalTime?,
    val isStopping: Boolean,
    val segmentRole: StopSegmentRole,
    val colorClass: String = ""
)

@Immutable
data class DiscountBadge(
    val id: String,
    val name: String,
    val valueLabel: String,
    val colorHex: String,
    val discountRate: String
)

@Immutable
sealed interface TrainExtras {
    @Immutable
    data class Thsr(
        val nonReservedCar: String,
        val isNonReservedDesignated: Boolean,
        val discounts: List<DiscountBadge>,
        val note: String
    ) : TrainExtras
}

/**
 * 強型別車廂票種枚舉，取代脆弱的字串比對。
 */
enum class FareCabin(
    val displayName: String,
    val shortName: String,
    val displayOrder: Int
) {
    STANDARD("標準車廂", "標準", 0),
    BUSINESS("商務車廂", "商務", 1),
    UNRESERVED("自由座", "自由", 2);

    companion object {
        fun fromName(name: String): FareCabin =
            entries.firstOrNull { it.name == name } ?: STANDARD
    }
}

@Immutable
data class FareOption(
    val cabin: FareCabin,
    val fullPrice: Int,
    val concessionPrice: Int
)

@Immutable
data class TrainService(
    val operator: RailOperator,
    val trainNumber: String,
    val serviceDate: LocalDate,
    val departureDateTime: LocalDateTime,
    val arrivalDateTime: LocalDateTime,
    val duration: Duration,
    val isCrossNight: Boolean,
    val originStation: Station,
    val destinationStation: Station,
    val stops: List<StopTime>,
    val extras: TrainExtras
) {
    val intermediateStoppingStops: List<StopTime>
        get() = stops.filter { it.isStopping && it.segmentRole == StopSegmentRole.IN_JOURNEY }

    val isDirectBetweenJourney: Boolean
        get() = intermediateStoppingStops.isEmpty()

    val arrivesNextDay: Boolean
        get() = arrivalDateTime.toLocalDate().isAfter(departureDateTime.toLocalDate())
}

data class DailyTimetableData(
    val operator: RailOperator,
    val originStation: Station,
    val destinationStation: Station,
    val serviceDate: LocalDate,
    val services: List<TrainService>,
    val fares: List<FareOption>
)
