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
    THSR(displayNameZh = "台灣高鐵", shortNameZh = "高鐵", code = "THSR"),
    TRA(displayNameZh = "台灣鐵路", shortNameZh = "台鐵", code = "TRA");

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
    val region: String = "",
    val stationClass: String = "",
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
    val arrivalTime: LocalTime? = null,
    val departureTime: LocalTime?,
    val isStopping: Boolean,
    val segmentRole: StopSegmentRole
) {
    val displayTime: LocalTime?
        get() = departureTime ?: arrivalTime
}

/**
 * 多型運具附加資訊：
 * 各運具透過子類別封裝自身特有資訊並提供統一呈現介面，避免 UI 層充斥 `if (operator == ...)` 判斷。
 */
@Immutable
sealed interface TrainExtras {
    fun primaryBadge(operator: RailOperator, trainNumber: String): String =
        "${operator.shortNameZh} $trainNumber"

    val secondaryBadge: String? get() = null
    val widgetSecondaryBadge: String? get() = null
    val note: String get() = ""
    val isSuspended: Boolean get() = false

    @Immutable
    data class Thsr(
        val nonReservedCar: String,
        val isNonReservedDesignated: Boolean,
        override val note: String
    ) : TrainExtras {
        override val secondaryBadge: String?
            get() = nonReservedCar.takeIf { it.isNotBlank() }?.let { "自由座 $it" }

        override val widgetSecondaryBadge: String?
            get() = nonReservedCar.takeIf { it.isNotBlank() }?.let { "自由 $it" }
    }
}

/**
 * 運具無關的票價選項模型：
 * 高鐵對應（標準 / 商務 / 自由座），未來台鐵對應（自強 / 莒光 / 區間）。
 */
@Immutable
data class FareOption(
    val tierId: String,
    val displayName: String,
    val shortName: String,
    val displayOrder: Int,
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

@Immutable
data class TrainDetail(
    val service: TrainService,
    val stops: List<StopTime>,
    val note: String = service.extras.note
)

data class DailyTimetable(
    val operator: RailOperator,
    val originStation: Station,
    val destinationStation: Station,
    val serviceDate: LocalDate,
    val services: List<TrainService>,
    val fares: List<FareOption> = emptyList(),
    val fetchedAtEpochMillis: Long = 0L
)
