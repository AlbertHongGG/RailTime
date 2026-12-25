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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.domain.model.TrainExtras
import com.railtime.app.domain.model.TrainService
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrainCard(
    train: TrainService,
    nowDateTime: LocalDateTime,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val isDeparted = isToday && train.departureDateTime.isBefore(nowDateTime)
    val minutesUntilDeparture = remember(train.departureDateTime, nowDateTime, isToday) {
        if (!isToday || isDeparted) null
        else Duration.between(nowDateTime, train.departureDateTime).toMinutes()
    }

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
    val intermediateStops = train.intermediateStoppingStops

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (isDeparted) 0.52f else 1f)
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = AppColors.surface(isDark),
        border = BorderStroke(
            width = 1.dp,
            color = if (minutesUntilDeparture != null && minutesUntilDeparture <= 30) {
                AppColors.thsrAccent.copy(alpha = 0.45f)
            } else {
                AppColors.border(isDark)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Top Row: Train No + Countdown / Departed + Non-reserved Car
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Train number pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(AppColors.thsrAccent.copy(alpha = if (isDark) 0.20f else 0.12f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "高鐵 ${train.trainNumber}",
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

                // Status badge
                when {
                    isDeparted -> {
                        Text(
                            text = "已發車",
                            style = AppTypography.badge.copy(color = AppColors.textMuted(isDark))
                        )
                    }
                    minutesUntilDeparture != null && minutesUntilDeparture <= 120 -> {
                        val label = when {
                            minutesUntilDeparture <= 0 -> "即將發車"
                            minutesUntilDeparture < 60 -> "$minutesUntilDeparture 分後"
                            else -> "${minutesUntilDeparture / 60}時${minutesUntilDeparture % 60}分後"
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (minutesUntilDeparture <= 20) AppColors.success.copy(alpha = 0.16f)
                                    else AppColors.surfaceElevated(isDark)
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = label,
                                style = AppTypography.badge.copy(
                                    color = if (minutesUntilDeparture <= 20) AppColors.success
                                    else AppColors.textSecondary(isDark)
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Middle Row: Departure Time  --- Duration --->  Arrival Time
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

                // Center duration connector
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

            // Bottom Row: Stopping preview + Discounts
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val stopsSummary = if (train.isDirectBetweenJourney) {
                    "直達不停"
                } else {
                    val names = intermediateStops.joinToString(" · ") { it.station.nameZh }
                    "途經 ${intermediateStops.size} 站 · $names"
                }

                Text(
                    text = stopsSummary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = AppTypography.caption.copy(
                        color = if (train.isDirectBetweenJourney) AppColors.success else AppColors.textSecondary(isDark),
                        fontWeight = if (train.isDirectBetweenJourney) FontWeight.SemiBold else FontWeight.Normal
                    )
                )
            }

            if (thsrExtras != null && thsrExtras.discounts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    thsrExtras.discounts.forEach { badge ->
                        val parsedColor = parseHexColor(badge.colorHex) ?: AppColors.info
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(parsedColor.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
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
}

internal fun parseHexColor(hex: String): Color? = runCatching {
    val clean = hex.trim().removePrefix("#")
    val colorInt = android.graphics.Color.parseColor("#$clean")
    Color(colorInt)
}.getOrNull()
