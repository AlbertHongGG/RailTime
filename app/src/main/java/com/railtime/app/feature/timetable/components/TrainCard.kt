package com.railtime.app.feature.timetable.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.domain.model.TrainExtras
import com.railtime.app.domain.model.TrainService
import java.time.format.DateTimeFormatter

/**
 * 極簡車次卡片：僅呈現車次、自由座、優惠與起迄時間／時長。
 * 不顯示途經站點（點擊抽屜檢視）、不顯示假即時倒數、不重複顯示票價。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrainCard(
    train: TrainService,
    isDeparted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isNextUpcoming: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val durationText = remember(train.duration) {
        val h = train.duration.toHours()
        val m = train.duration.toMinutes() % 60
        when {
            h > 0 && m > 0 -> "${h}時${m}分"
            h > 0 -> "${h}小時"
            else -> "${m}分"
        }
    }

    val thsrExtras = train.extras as? TrainExtras.Thsr

    val borderStroke = if (isNextUpcoming && !isDeparted) {
        BorderStroke(1.5.dp, AppColors.thsrAccent.copy(alpha = if (isDark) 0.65f else 0.55f))
    } else {
        BorderStroke(1.dp, AppColors.border(isDark))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (isDeparted) 0.48f else 1f)
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = AppColors.surface(isDark),
        border = borderStroke
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Top Row: Train No + Non-reserved Car | Discounts (if any)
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
                            .clip(RoundedCornerShape(8.dp))
                            .background(AppColors.thsrAccent.copy(alpha = if (isDark) 0.20f else 0.12f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${train.operator.shortNameZh} ${train.trainNumber}",
                            style = AppTypography.badge.copy(color = AppColors.thsrAccent)
                        )
                    }

                    if (thsrExtras != null && thsrExtras.nonReservedCar.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppColors.surfaceElevated(isDark))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "自由座 ${thsrExtras.nonReservedCar}",
                                style = AppTypography.badge.copy(
                                    fontWeight = FontWeight.Medium,
                                    color = AppColors.textSecondary(isDark)
                                )
                            )
                        }
                    }
                }

                if (isDeparted) {
                    Text(
                        text = "已發車",
                        style = AppTypography.badge.copy(color = AppColors.textMuted(isDark))
                    )
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (isNextUpcoming) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(AppColors.thsrAccent.copy(alpha = if (isDark) 0.22f else 0.14f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "下一班",
                                    style = AppTypography.badge.copy(color = AppColors.thsrAccent)
                                )
                            }
                        }
                        if (thsrExtras != null && thsrExtras.discounts.isNotEmpty()) {
                            thsrExtras.discounts.take(if (isNextUpcoming) 1 else 2).forEach { badge ->
                                val parsedColor = parseHexColor(badge.colorHex) ?: AppColors.info
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(parsedColor.copy(alpha = 0.14f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${badge.name} ${badge.valueLabel}".trim(),
                                        style = AppTypography.badge.copy(color = parsedColor)
                                    )
                                }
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
                        text = train.departureDateTime.format(timeFormatter),
                        style = AppTypography.timePrimary.copy(color = AppColors.textPrimary(isDark))
                    )
                    Text(
                        text = train.originStation.nameZh,
                        style = AppTypography.caption.copy(color = AppColors.textSecondary(isDark))
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = durationText,
                        style = AppTypography.caption.copy(
                            fontSize = 11.5.sp,
                            fontFeatureSettings = "tnum",
                            color = AppColors.textSecondary(isDark)
                        )
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(AppColors.thsrAccent)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.5.dp)
                                .background(AppColors.divider(isDark).copy(alpha = if (isDark) 0.25f else 0.18f))
                        )
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(AppColors.thsrAccent)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = train.arrivalDateTime.format(timeFormatter),
                            style = AppTypography.timePrimary.copy(color = AppColors.textPrimary(isDark))
                        )
                        if (train.arrivesNextDay) {
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "+1",
                                style = AppTypography.badge.copy(
                                    fontSize = 10.sp,
                                    color = AppColors.warning
                                )
                            )
                        }
                    }
                    Text(
                        text = train.destinationStation.nameZh,
                        style = AppTypography.caption.copy(color = AppColors.textSecondary(isDark))
                    )
                }
            }
        }
    }
}

private fun parseHexColor(raw: String): Color? {
    val cleaned = raw.trim().removePrefix("#")
    if (cleaned.length != 6 && cleaned.length != 8) return null
    return runCatching {
        val colorInt = cleaned.toLong(16)
        if (cleaned.length == 6) Color(colorInt or 0xFF000000L) else Color(colorInt)
    }.getOrNull()
}
