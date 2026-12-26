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

/**
 * 預建不可變卡片色盤與文字樣式表：
 * 依 [isDark] 與運具 [accentColor] 建構一次，滑動期間每張 [TrainCard] 零 [TextStyle.copy] 物件分配。
 */
@Immutable
class TrainCardStyleSet(isDark: Boolean, accentColor: Color) {
    val surfaceColor: Color = AppColors.surface(isDark)
    val nextUpcomingBorder: BorderStroke = BorderStroke(
        1.5.dp,
        accentColor.copy(alpha = if (isDark) 0.72f else 0.62f)
    )

    val activeAccent: Color = accentColor
    val departedAccent: Color = accentColor.copy(alpha = 0.42f)

    val activeBadgeBg: Color = accentColor.copy(alpha = if (isDark) 0.20f else 0.12f)
    val departedBadgeBg: Color = accentColor.copy(alpha = if (isDark) 0.10f else 0.06f)

    val activeSecondaryBg: Color = AppColors.surfaceElevated(isDark)
    val departedSecondaryBg: Color = AppColors.surfaceElevated(isDark).copy(alpha = 0.58f)

    val suspendedBadgeBg: Color = AppColors.danger.copy(alpha = if (isDark) 0.22f else 0.12f)
    val suspendedBadgeStyle: TextStyle = AppTypography.badge.copy(color = AppColors.danger)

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

    val activeSecondaryStyle: TextStyle = AppTypography.badge.copy(
        fontWeight = FontWeight.Medium,
        color = AppColors.textSecondary(isDark)
    )
    val departedSecondaryStyle: TextStyle = AppTypography.badge.copy(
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
fun rememberTrainCardStyleSet(isDark: Boolean, accentColor: Color): TrainCardStyleSet =
    remember(isDark, accentColor) { TrainCardStyleSet(isDark, accentColor) }

@Composable
fun TrainCard(
    model: TrainCardUiModel,
    styles: TrainCardStyleSet,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isMuted = model.isDeparted || model.isSuspended
    val dotColor = if (isMuted) styles.departedAccent else styles.activeAccent
    val lineColor = if (isMuted) styles.departedLineColor else styles.activeLineColor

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
                            color = if (isMuted) styles.departedBadgeBg else styles.activeBadgeBg,
                            shape = BADGE_SHAPE
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = model.primaryBadgeText,
                        style = if (isMuted) styles.departedTrainBadgeStyle else styles.activeTrainBadgeStyle
                    )
                }

                if (model.secondaryBadgeText != null) {
                    Box(
                        modifier = Modifier
                            .background(
                                color = if (isMuted) styles.departedSecondaryBg else styles.activeSecondaryBg,
                                shape = BADGE_SHAPE
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = model.secondaryBadgeText,
                            style = if (isMuted) styles.departedSecondaryStyle else styles.activeSecondaryStyle
                        )
                    }
                }
            }

            if (model.isSuspended) {
                Box(
                    modifier = Modifier
                        .background(color = styles.suspendedBadgeBg, shape = BADGE_SHAPE)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "停駛",
                        style = styles.suspendedBadgeStyle
                    )
                }
            } else if (model.isDeparted) {
                Text(
                    text = "已發車",
                    style = styles.departedStatusStyle
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = model.departureTimeText,
                    style = if (isMuted) styles.departedTimeStyle else styles.activeTimeStyle
                )
                Text(
                    text = model.originName,
                    style = if (isMuted) styles.departedCaptionStyle else styles.activeCaptionStyle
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
                    style = if (isMuted) styles.departedDurationStyle else styles.activeDurationStyle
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
                        style = if (isMuted) styles.departedTimeStyle else styles.activeTimeStyle
                    )
                    if (model.arrivesNextDay) {
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "+1",
                            style = if (isMuted) styles.departedNextDayStyle else styles.activeNextDayStyle
                        )
                    }
                }
                Text(
                    text = model.destinationName,
                    style = if (isMuted) styles.departedCaptionStyle else styles.activeCaptionStyle
                )
            }
        }
    }
}
