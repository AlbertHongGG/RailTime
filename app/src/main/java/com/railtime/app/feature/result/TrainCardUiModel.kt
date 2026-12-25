package com.railtime.app.feature.result

import androidx.compose.runtime.Immutable
import com.railtime.app.domain.model.TrainExtras
import com.railtime.app.domain.model.TrainService
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val CARD_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/**
 * 專供 [LazyColumn] 渲染使用之不可變預計算卡片模型：
 * 所有時間格式化、時長字串與發車狀態皆於背景一次性算好，
 * 達成滑動階段零配置、100% Compose Skippable。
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
                isDeparted = isDeparted,
                isNextUpcoming = isNextUpcoming && !isDeparted,
                source = train
            )
        }
    }
}
