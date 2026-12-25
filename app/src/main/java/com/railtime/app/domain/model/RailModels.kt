package com.railtime.app.domain.model

import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * 軌道運具枚舉。
 * Phase 1~5 完整實作 THSR（台灣高鐵），架構原生支援於後續階段直接掛載 TRA（台灣鐵路）。
 */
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

/**
 * 強型別全域車站識別碼，格式為 "<OPERATOR>:<CODE>"（例："THSR:TaiPei"），
 * 在編譯期杜絕站名與站碼混用。
 */
@JvmInline
@Serializable
value class StationId(val raw: String) {
    val operatorCode: String get() = raw.substringBefore(':', "")
    val stationCode: String get() = raw.substringAfter(':', raw)

    companion object {
        fun of(operator: RailOperator, code: String): StationId = StationId("${operator.code}:$code")
    }
}

/**
 * 統一車站領域模型。
 * [transferHubId] 輕量預留跨運具轉乘樞紐（如高鐵台南站與未來台鐵沙崙站共用 "HUB_TAINAN_SHALUN"）。
 */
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

/**
 * 單一停靠／經過車站節點。
 */
data class StopTime(
    val station: Station,
    val departureTime: LocalTime?,
    val isStopping: Boolean,
    val segmentRole: StopSegmentRole,
    val colorClass: String = ""
)

data class DiscountBadge(
    val id: String,
    val name: String,
    val valueLabel: String,
    val colorHex: String,
    val discountRate: String
)

/**
 * 各運具專屬擴展資訊，透過 sealed interface 保持型別安全且不汙染核心車次模型。
 */
sealed interface TrainExtras {
    data class Thsr(
        val nonReservedCar: String,
        val isNonReservedDesignated: Boolean,
        val discounts: List<DiscountBadge>,
        val note: String
    ) : TrainExtras
}

data class FareOption(
    val cabinName: String,
    val fullPrice: Int,
    val concessionPrice: Int
)

/**
 * 統一單趟車次領域模型。
 */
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
    /**
     * 起迄區間內（含起迄站）實際停靠的所有車站。
     */
    val journeyStoppingStops: List<StopTime>
        get() = stops.filter {
            it.isStopping && (
                it.segmentRole == StopSegmentRole.BOARDING ||
                    it.segmentRole == StopSegmentRole.IN_JOURNEY ||
                    it.segmentRole == StopSegmentRole.ALIGHTING
                )
        }

    /**
     * 起迄區間中間的停靠站（不含上車與下車站），用於卡片精簡預覽。
     */
    val intermediateStoppingStops: List<StopTime>
        get() = stops.filter { it.isStopping && it.segmentRole == StopSegmentRole.IN_JOURNEY }

    /**
     * 是否為該區間直達車（中間無停靠其他站）。
     */
    val isDirectBetweenJourney: Boolean
        get() = intermediateStoppingStops.isEmpty()

    /**
     * 抵達日是否晚於出發日（用於顯示 +1 跨夜徽章）。
     */
    val arrivesNextDay: Boolean
        get() = arrivalDateTime.toLocalDate().isAfter(departureDateTime.toLocalDate())
}

/**
 * 單日完整路線時刻表結果（高鐵單次 API 即回傳全天車次與票價）。
 */
data class DailyTimetableData(
    val operator: RailOperator,
    val originStation: Station,
    val destinationStation: Station,
    val serviceDate: LocalDate,
    val services: List<TrainService>,
    val fares: List<FareOption>,
    val fetchedAt: Instant,
    val isFromCache: Boolean
)
