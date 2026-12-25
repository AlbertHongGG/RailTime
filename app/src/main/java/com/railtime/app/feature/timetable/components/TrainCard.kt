package com.railtime.app.feature.timetable.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.feature.result.TrainCardUiModel

private val CARD_SHAPE = RoundedCornerShape(18.dp)
private val BADGE_SHAPE = RoundedCornerShape(8.dp)
private val DISCOUNT_SHAPE = RoundedCornerShape(7.dp)

/**
 * 預建不可變卡片色盤與文字樣式表：
 * 由列表層級依 [isDark] 建構一次，滑動期間每張 [TrainCard] 零 [TextStyle.copy] 物件分配。
 */
@Immutable
class TrainCardStyleSet(isDark: Boolean) {
    val surfaceColor: Color = AppColors.surface(isDark)
    val nextUpcomingBorder: BorderStroke = BorderStroke(
        1.5.dp,
        AppColors.thsrAccent.copy(alpha = if (isDark) 0.72f else 0.62f)
    )

    val activeAccent: Color = AppColors.thsrAccent
    val departedAccent: Color = AppColors.thsrAccent.copy(alpha = 0.42f)

    val activeBadgeBg: Color = AppColors.thsrAccent.copy(alpha = if (isDark) 0.20f else 0.12f)
    val departedBadgeBg: Color = AppColors.thsrAccent.copy(alpha = if (isDark) 0.10f else 0.06f)

    val activeNonReservedBg: Color = AppColors.surfaceElevated(isDark)
    val departedNonReservedBg: Color = AppColors.surfaceElevated(isDark).copy(alpha = 0.58f)

    val activeLineColor: Color = AppColors.divider(isDark).copy(alpha = if (isDark) 0.25f else 0.18f)
    val departedLineColor: Color = AppColors.divider(isDark).copy(alpha = 0.12f)

    val activeTimeStyle: TextStyle = AppTypography.timePrimary.copy(color = AppColors.textPrimary(isDark))
    val departedTimeStyle: TextStyle = AppTypography.timePrimary.copy(color = AppColors.textPrimary(isDark).copy(alpha = 0.40f))

    val activeCaptionStyle: TextStyle = AppTypography.caption.copy(color = AppColors.textSecondary(isDark))
    val departedCaptionStyle: TextStyle = AppTypography.caption.copy(color = AppColors.textSecondary(isDark).copy(alpha = 0.45f))

    val activeDurationStyle: TextStyle = AppTypography.caption.copy(
        fontSize = 11.5.sp,
        fontFeatureSettings = "tnum",
        color = AppColors.textSecondary(isDark)
    )
    val departedDurationStyle: TextStyle = AppTypography.caption.copy(
        fontSize = 11.5.sp,
        fontFeatureSettings = "tnum",
        color = AppColors.textSecondary(isDark).copy(alpha = 0.45f)
    )

    val activeTrainBadgeStyle: TextStyle = AppTypography.badge.copy(color = activeAccent)
    val departedTrainBadgeStyle: TextStyle = AppTypography.badge.copy(color = departedAccent)

    val activeNonReservedStyle: TextStyle = AppTypography.badge.copy(
        fontWeight = FontWeight.Medium,
        color = AppColors.textSecondary(isDark)
    )
    val departedNonReservedStyle: TextStyle = AppTypography.badge.copy(
        fontWeight = FontWeight.Medium,
        color = AppColors.textSecondary(isDark).copy(alpha = 0.48f)
    )

    val departedStatusStyle: TextStyle = AppTypography.badge.copy(
        color = AppColors.textMuted(isDark).copy(alpha = 0.65f)
    )

    val activeNextDayStyle: TextStyle = AppTypography.badge.copy(
        fontSize = 10.sp,
        color = AppColors.warning
    )
    val departedNextDayStyle: TextStyle = AppTypography.badge.copy(
        fontSize = 10.sp,
        color = AppColors.warning.copy(alpha = 0.45f)
    )
}

@Composable
fun rememberTrainCardStyleSet(isDark: Boolean): TrainCardStyleSet =
    remember(isDark) { TrainCardStyleSet(isDark) }

/**
 * 極致輕量車次卡片：
 * - 僅下一班未發車班次加上品牌色外框，已發車與一般卡片皆保持純淨無外框。
 * - 全程使用 `background(color, shape)` 與單一 `Canvas` 繪製時間連線，消除多層 Skia clip 與 GPU `saveLayer`。
 * - 消費預建 [TrainCardStyleSet]，滑動期間零 `TextStyle.copy()` 配置。
 */
@Composable
fun TrainCard(
    model: TrainCardUiModel,
    styles: TrainCardStyleSet,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDeparted = model.isDeparted
    val dotColor = if (isDeparted) styles.departedAccent else styles.activeAccent
    val lineColor = if (isDeparted) styles.departedLineColor else styles.activeLineColor

    val containerModifier = modifier
        .fillMaxWidth()
        .clip(CARD_SHAPE)
        .background(styles.surfaceColor)
        .then(
            if (model.isNextUpcoming) {
                Modifier.border(styles.nextUpcomingBorder, CARD_SHAPE)
            } else {
                Modifier
            }
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 14.dp)

    Column(modifier = containerModifier) {
        // Top Row: Train No + Non-reserved Car | Departed or Discounts
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            color = if (isDeparted) styles.departedBadgeBg else styles.activeBadgeBg,
                            shape = BADGE_SHAPE
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = model.trainBadgeText,
                        style = if (isDeparted) styles.departedTrainBadgeStyle else styles.activeTrainBadgeStyle
                    )
                }

                if (model.nonReservedCarText != null) {
                    Box(
                        modifier = Modifier
                            .background(
                                color = if (isDeparted) styles.departedNonReservedBg else styles.activeNonReservedBg,
                                shape = BADGE_SHAPE
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = model.nonReservedCarText,
                            style = if (isDeparted) styles.departedNonReservedStyle else styles.activeNonReservedStyle
                        )
                    }
                }
            }

            if (isDeparted) {
                Text(
                    text = "已發車",
                    style = styles.departedStatusStyle
                )
            } else if (model.discounts.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    model.discounts.forEach { badge ->
                        Box(
                            modifier = Modifier
                                .background(
                                    color = badge.color.copy(alpha = 0.14f),
                                    shape = DISCOUNT_SHAPE
                                )
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = badge.label,
                                color = badge.color,
                                style = AppTypography.badge
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Main Row: Departure --- Duration ---> Arrival
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = model.departureTimeText,
                    style = if (isDeparted) styles.departedTimeStyle else styles.activeTimeStyle
                )
                Text(
                    text = model.originName,
                    style = if (isDeparted) styles.departedCaptionStyle else styles.activeCaptionStyle
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = model.durationText,
                    style = if (isDeparted) styles.departedDurationStyle else styles.activeDurationStyle
                )
                Spacer(modifier = Modifier.height(5.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                ) {
                    val radius = size.height / 2f
                    val centerY = size.height / 2f
                    drawLine(
                        color = lineColor,
                        start = Offset(radius, centerY),
                        end = Offset(size.width - radius, centerY),
                        strokeWidth = 1.5.dp.toPx()
                    )
                    drawCircle(
                        color = dotColor,
                        radius = radius,
                        center = Offset(radius, centerY)
                    )
                    drawCircle(
                        color = dotColor,
                        radius = radius,
                        center = Offset(size.width - radius, centerY)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = model.arrivalTimeText,
                        style = if (isDeparted) styles.departedTimeStyle else styles.activeTimeStyle
                    )
                    if (model.arrivesNextDay) {
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "+1",
                            style = if (isDeparted) styles.departedNextDayStyle else styles.activeNextDayStyle
                        )
                    }
                }
                Text(
                    text = model.destinationName,
                    style = if (isDeparted) styles.departedCaptionStyle else styles.activeCaptionStyle
                )
            }
        }
    }
}
