package com.railtime.app.feature.result

import androidx.compose.runtime.Immutable
import com.railtime.app.domain.model.TrainService
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val CARD_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/**
 * 專供 [LazyColumn] 渲染使用之不可變預計算卡片模型：
 * 全面透過 [TrainService.extras] 多型介面產生徽章文字，零運具 `if` 硬編碼，
 * 達成滑動階段零配置、100% Compose Skippable。
 */
@Immutable
data class TrainCardUiModel(
    val key: String,
    val primaryBadgeText: String,
    val secondaryBadgeText: String?,
    val departureTimeText: String,
    val arrivalTimeText: String,
    val arrivesNextDay: Boolean,
    val originName: String,
    val destinationName: String,
    val durationText: String,
    val isDeparted: Boolean,
    val isSuspended: Boolean,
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
            val h = train.duration.toHours()
            val m = train.duration.toMinutes() % 60
            val durationText = when {
                h > 0 && m > 0 -> "${h}時${m}分"
                h > 0 -> "${h}小時"
                else -> "${m}分"
            }

            val isDeparted = isToday && train.departureDateTime.isBefore(referenceNow)
            val isSuspended = train.extras.isSuspended

            return TrainCardUiModel(
                key = "${train.trainNumber}_${train.departureDateTime}",
                primaryBadgeText = train.extras.primaryBadge(train.operator, train.trainNumber),
                secondaryBadgeText = train.extras.secondaryBadge,
                departureTimeText = train.departureDateTime.format(CARD_TIME_FORMATTER),
                arrivalTimeText = train.arrivalDateTime.format(CARD_TIME_FORMATTER),
                arrivesNextDay = train.arrivesNextDay,
                originName = train.originStation.nameZh,
                destinationName = train.destinationStation.nameZh,
                durationText = durationText,
                isDeparted = isDeparted,
                isSuspended = isSuspended,
                isNextUpcoming = isNextUpcoming && !isDeparted && !isSuspended,
                source = train
            )
        }
    }
}
