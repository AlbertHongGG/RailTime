package com.railtime.app.feature.result

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.domain.model.TrainExtras
import com.railtime.app.domain.model.TrainService
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val CARD_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Immutable
data class DiscountBadgeUiModel(
    val label: String,
    val color: Color
)

/**
 * 專供 [LazyColumn] 渲染使用之不可變預計算卡片模型：
 * 所有時間格式化、時長字串、十六進位色碼解析與發車狀態皆於背景一次性算好，
 * 達成滑動階段零配置、零重複解析、100% Compose Skippable。
 */
@Immutable
data class TrainCardUiModel(
    val key: String,
    val trainBadgeText: String,
    val nonReservedCarText: String?,
    val departureTimeText: String,
    val arrivalTimeText: String,
    val arrivesNextDay: Boolean,
    val originName: String,
    val destinationName: String,
    val durationText: String,
    val discounts: List<DiscountBadgeUiModel>,
    val isDeparted: Boolean,
    val isNextUpcoming: Boolean,
    val source: TrainService
) {
    companion object {
        fun from(
            train: TrainService,
            isToday: Boolean,
            referenceNow: LocalDateTime,
            isNextUpcoming: Boolean
        ): TrainCardUiModel {
            val thsrExtras = train.extras as? TrainExtras.Thsr
            val h = train.duration.toHours()
            val m = train.duration.toMinutes() % 60
            val durationText = when {
                h > 0 && m > 0 -> "${h}時${m}分"
                h > 0 -> "${h}小時"
                else -> "${m}分"
            }

            val isDeparted = isToday && train.departureDateTime.isBefore(referenceNow)
            val discounts = if (!isDeparted && thsrExtras != null && thsrExtras.discounts.isNotEmpty()) {
                thsrExtras.discounts.take(2).map { badge ->
                    DiscountBadgeUiModel(
                        label = "${badge.name} ${badge.valueLabel}".trim(),
                        color = parseHexColor(badge.colorHex) ?: AppColors.info
                    )
                }
            } else {
                emptyList()
            }

            return TrainCardUiModel(
                key = "${train.trainNumber}_${train.departureDateTime}",
                trainBadgeText = "${train.operator.shortNameZh} ${train.trainNumber}",
                nonReservedCarText = thsrExtras?.nonReservedCar?.takeIf { it.isNotBlank() }?.let { "自由座 $it" },
                departureTimeText = train.departureDateTime.format(CARD_TIME_FORMATTER),
                arrivalTimeText = train.arrivalDateTime.format(CARD_TIME_FORMATTER),
                arrivesNextDay = train.arrivesNextDay,
                originName = train.originStation.nameZh,
                destinationName = train.destinationStation.nameZh,
                durationText = durationText,
                discounts = discounts,
                isDeparted = isDeparted,
                isNextUpcoming = isNextUpcoming && !isDeparted,
                source = train
            )
        }

        private fun parseHexColor(raw: String): Color? {
            val cleaned = raw.trim().removePrefix("#")
            if (cleaned.length != 6 && cleaned.length != 8) return null
            return runCatching {
                val colorInt = cleaned.toLong(16)
                if (cleaned.length == 6) Color(colorInt or 0xFF000000L) else Color(colorInt)
            }.getOrNull()
        }
    }
}
