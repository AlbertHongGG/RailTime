package com.railtime.app.widget

import com.railtime.app.domain.model.TrainService
import java.time.LocalDateTime
import java.time.ZoneId

data class WidgetTrainItem(
    val trainNumber: String,
    val departureIso: String,
    val arrivalIso: String,
    val durationMinutes: Long,
    val secondaryBadge: String = "",
    val arrivesNextDay: Boolean = false
)

/**
 * 純函式桌面小工具推進策略（零 Android / Compose 依賴，100% 可單元測試）：
 * - 根據當前時間過濾未發車班次並忠實保留使用者設定之 `displayCount`。
 * - 計算下一次非喚醒 RTC 推進時間點：
 *   - 若尚有未發車班次 → 第一班發車時間 + 1 分鐘
 *   - 若今日已無剩餘班次 → 明日 00:05（半夜零喚醒）
 */
object WidgetAdvancePolicy {

    fun toWidgetTrainItems(services: List<TrainService>): List<WidgetTrainItem> =
        services.map { train ->
            WidgetTrainItem(
                trainNumber = train.trainNumber,
                departureIso = train.departureDateTime.toString(),
                arrivalIso = train.arrivalDateTime.toString(),
                durationMinutes = train.duration.toMinutes().coerceAtLeast(0L),
                secondaryBadge = train.extras.widgetSecondaryBadge.orEmpty(),
                arrivesNextDay = train.arrivesNextDay
            )
        }

    fun filterUpcoming(
        trains: List<WidgetTrainItem>,
        now: LocalDateTime,
        displayCount: Int
    ): List<WidgetTrainItem> {
        if (displayCount <= 0) return emptyList()
        return trains
            .mapNotNull { item ->
                val dep = runCatching { LocalDateTime.parse(item.departureIso) }.getOrNull()
                    ?: return@mapNotNull null
                if (!dep.isBefore(now)) dep to item else null
            }
            .sortedBy { it.first }
            .take(displayCount)
            .map { it.second }
    }

    fun computeNextAdvanceEpochMillis(
        trains: List<WidgetTrainItem>,
        now: LocalDateTime,
        zoneId: ZoneId
    ): Long {
        val nextDeparture = trains
            .mapNotNull { runCatching { LocalDateTime.parse(it.departureIso) }.getOrNull() }
            .filter { !it.isBefore(now) }
            .minOrNull()

        val targetDateTime = if (nextDeparture != null) {
            nextDeparture.plusMinutes(1)
        } else {
            now.toLocalDate().plusDays(1).atTime(0, 5)
        }

        val minSafe = now.plusMinutes(1)
        val finalTarget = if (targetDateTime.isBefore(minSafe)) minSafe else targetDateTime
        return finalTarget.atZone(zoneId).toInstant().toEpochMilli()
    }
}
