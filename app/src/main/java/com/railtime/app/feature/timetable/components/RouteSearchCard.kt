package com.railtime.app.feature.timetable.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.domain.model.FavoriteRoute
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun RouteSearchCard(
    origin: Station?,
    destination: Station?,
    selectedDate: LocalDate,
    today: LocalDate,
    selectedTime: LocalTime,
    useTimeFilter: Boolean,
    isFavorite: Boolean,
    onOriginClick: () -> Unit,
    onDestinationClick: () -> Unit,
    onSwapClick: () -> Unit,
    onDateClick: () -> Unit,
    onQuickDateSelect: (LocalDate) -> Unit,
    onTimeClick: () -> Unit,
    onClearTimeFilter: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    var swapTurns by remember { mutableIntStateOf(0) }
    val swapRotation by animateFloatAsState(
        targetValue = swapTurns * 180f,
        animationSpec = tween(durationMillis = 280),
        label = "swapRotation"
    )

    val dateFormatter = remember { DateTimeFormatter.ofPattern("MM/dd") }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val weekdayText = remember(selectedDate) {
        when (selectedDate.dayOfWeek) {
            DayOfWeek.MONDAY -> "一"
            DayOfWeek.TUESDAY -> "二"
            DayOfWeek.WEDNESDAY -> "三"
            DayOfWeek.THURSDAY -> "四"
            DayOfWeek.FRIDAY -> "五"
            DayOfWeek.SATURDAY -> "六"
            DayOfWeek.SUNDAY -> "日"
        }
    }

    val dateLabel = when (selectedDate) {
        today -> "今天 · ${selectedDate.format(dateFormatter)} ($weekdayText)"
        today.plusDays(1) -> "明天 · ${selectedDate.format(dateFormatter)} ($weekdayText)"
        else -> "${selectedDate.format(dateFormatter)} (週$weekdayText)"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .shadow(
                elevation = if (isDark) 6.dp else 12.dp,
                shape = RoundedCornerShape(22.dp),
                spotColor = if (isDark) Color.Black.copy(alpha = 0.42f) else Color.Black.copy(alpha = 0.10f)
            ),
        shape = RoundedCornerShape(22.dp),
        color = AppColors.surface(isDark),
        border = BorderStroke(1.dp, AppColors.border(isDark))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Origin <-> Destination row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StationBox(
                    label = "出發站",
                    station = origin,
                    alignment = Alignment.Start,
                    onClick = onOriginClick,
                    modifier = Modifier.weight(1f)
                )

                // Tactile Swap Button
                Box(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(AppColors.thsrAccent.copy(alpha = if (isDark) 0.18f else 0.12f))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            swapTurns++
                            onSwapClick()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "互換起訖站",
                        tint = AppColors.thsrAccent,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(swapRotation)
                    )
                }

                StationBox(
                    label = "抵達站",
                    station = destination,
                    alignment = Alignment.End,
                    onClick = onDestinationClick,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Date & Time & Favorite row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Date picker pill
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(AppColors.surfaceElevated(isDark))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDateClick()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = AppColors.thsrAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = dateLabel,
                        style = AppTypography.body.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                            color = AppColors.textPrimary(isDark)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Time picker pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (useTimeFilter) AppColors.thsrAccent.copy(alpha = 0.16f)
                            else AppColors.surfaceElevated(isDark)
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onTimeClick()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = if (useTimeFilter) AppColors.thsrAccent else AppColors.textSecondary(isDark),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (useTimeFilter) "${selectedTime.format(timeFormatter)} 起" else "不限時間",
                        style = AppTypography.body.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                            color = if (useTimeFilter) AppColors.thsrAccent else AppColors.textPrimary(isDark)
                        )
                    )
                    if (useTimeFilter) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "清除時間篩選",
                            tint = AppColors.thsrAccent,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable { onClearTimeFilter() }
                        )
                    }
                }

                // Favorite route toggle button
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            if (isFavorite) AppColors.danger.copy(alpha = 0.14f)
                            else AppColors.surfaceElevated(isDark)
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleFavorite()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "收藏路線",
                        tint = if (isFavorite) AppColors.danger else AppColors.textSecondary(isDark),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Quick Today / Tomorrow chips
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickDayPill(
                    label = "今天",
                    selected = selectedDate == today,
                    onClick = { onQuickDateSelect(today) }
                )
                QuickDayPill(
                    label = "明天",
                    selected = selectedDate == today.plusDays(1),
                    onClick = { onQuickDateSelect(today.plusDays(1)) }
                )
                QuickDayPill(
                    label = "後天",
                    selected = selectedDate == today.plusDays(2),
                    onClick = { onQuickDateSelect(today.plusDays(2)) }
                )
            }
        }
    }
}

@Composable
private fun StationBox(
    label: String,
    station: Station?,
    alignment: Alignment.Horizontal,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.surfaceElevated(isDark))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = alignment
    ) {
        Text(
            text = label,
            style = AppTypography.caption.copy(
                fontSize = 11.sp,
                color = AppColors.textMuted(isDark),
                fontWeight = FontWeight.Medium
            )
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = station?.nameZh ?: "--",
            style = AppTypography.stationLarge.copy(color = AppColors.textPrimary(isDark)),
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = station?.let { "${it.stationNo} · ${it.nameEn}" } ?: "",
            style = AppTypography.caption.copy(
                fontSize = 11.sp,
                fontFeatureSettings = "tnum",
                color = AppColors.textSecondary(isDark)
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickDayPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val bgColor = when {
        selected -> AppColors.thsrAccent.copy(alpha = 0.16f)
        isDark -> Color.White.copy(alpha = 0.05f)
        else -> Color.Black.copy(alpha = 0.04f)
    }
    val textColor = if (selected) AppColors.thsrAccent else AppColors.textSecondary(isDark)

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = AppTypography.caption.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = textColor
            )
        )
    }
}

@Composable
fun FavoriteRoutesStrip(
    favorites: List<FavoriteRoute>,
    currentOriginId: StationId?,
    currentDestinationId: StationId?,
    resolveStationName: (StationId) -> String,
    onSelect: (FavoriteRoute) -> Unit,
    onRemove: (FavoriteRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    if (favorites.isEmpty()) return
    val isDark = LocalIsDarkTheme.current

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(favorites, key = { it.id }) { fav ->
            val isActive = fav.originStationId == currentOriginId && fav.destinationStationId == currentDestinationId
            val shape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(
                        if (isActive) AppColors.thsrAccent.copy(alpha = 0.16f)
                        else AppColors.surface(isDark)
                    )
                    .border(
                        BorderStroke(
                            1.dp,
                            if (isActive) AppColors.thsrAccent.copy(alpha = 0.45f) else AppColors.border(isDark)
                        ),
                        shape
                    )
                    .clickable { onSelect(fav) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${resolveStationName(fav.originStationId)} → ${resolveStationName(fav.destinationStationId)}",
                    style = AppTypography.caption.copy(
                        fontSize = 12.5.sp,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isActive) AppColors.thsrAccent else AppColors.textPrimary(isDark)
                    )
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "刪除常用路線",
                    tint = AppColors.textMuted(isDark),
                    modifier = Modifier
                        .size(14.dp)
                        .clickable { onRemove(fav) }
                )
            }
        }
    }
}
