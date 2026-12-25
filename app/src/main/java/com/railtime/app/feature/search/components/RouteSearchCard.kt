package com.railtime.app.feature.search.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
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
import com.railtime.app.domain.model.Station

private val SEARCH_CARD_SHAPE = RoundedCornerShape(24.dp)
private val STATION_TAP_SHAPE = RoundedCornerShape(14.dp)
private val FIELD_PILL_SHAPE = RoundedCornerShape(14.dp)
private val CTA_SHAPE = RoundedCornerShape(16.dp)

/**
 * 一體化搜尋主卡片：
 * - 起訖站直接排版於主卡片上半部（無嵌套灰塊、無冗餘站號），視覺比例舒展對稱。
 * - 以細分隔線清晰區隔起訖站與日期／時間條件列。
 */
@Composable
fun RouteSearchCard(
    originStation: Station,
    destinationStation: Station,
    dateText: String,
    timeText: String?,
    onOriginClick: () -> Unit,
    onDestinationClick: () -> Unit,
    onSwapStations: () -> Unit,
    onDateClick: () -> Unit,
    onTimeClick: () -> Unit,
    onClearTime: () -> Unit,
    onSearchClick: () -> Unit,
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

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (isDark) 6.dp else 12.dp,
                shape = SEARCH_CARD_SHAPE,
                spotColor = if (isDark) Color.Black.copy(alpha = 0.42f) else Color.Black.copy(alpha = 0.10f)
            ),
        shape = SEARCH_CARD_SHAPE,
        color = AppColors.surface(isDark),
        border = BorderStroke(1.dp, AppColors.border(isDark))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp)
        ) {
            // 1. Unified Origin <-> Destination Row (no nested grey cards, no station number noise)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StationEndpoint(
                    label = "出發站",
                    station = originStation,
                    alignment = Alignment.Start,
                    onClick = onOriginClick,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(AppColors.thsrAccent.copy(alpha = if (isDark) 0.18f else 0.12f))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            swapTurns++
                            onSwapStations()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "互換起訖站",
                        tint = AppColors.thsrAccent,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(swapRotation)
                    )
                }

                StationEndpoint(
                    label = "抵達站",
                    station = destinationStation,
                    alignment = Alignment.End,
                    onClick = onDestinationClick,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 2. Date + Time Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(FIELD_PILL_SHAPE)
                        .background(AppColors.surfaceElevated(isDark))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDateClick()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = AppColors.thsrAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = dateText,
                        style = AppTypography.body.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                            color = AppColors.textPrimary(isDark)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val hasTime = timeText != null
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(FIELD_PILL_SHAPE)
                        .background(
                            if (hasTime) AppColors.thsrAccent.copy(alpha = 0.14f)
                            else AppColors.surfaceElevated(isDark)
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onTimeClick()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = if (hasTime) AppColors.thsrAccent else AppColors.textSecondary(isDark),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = timeText ?: "不限時間",
                        modifier = Modifier.weight(1f),
                        style = AppTypography.body.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                            color = if (hasTime) AppColors.thsrAccent else AppColors.textPrimary(isDark)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (hasTime) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "清除時間",
                            tint = AppColors.thsrAccent,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable(onClick = onClearTime)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 3. Primary Search CTA
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CTA_SHAPE)
                    .background(AppColors.thsrAccent)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSearchClick()
                    }
                    .padding(vertical = 15.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "查詢班次",
                    style = AppTypography.cardTitle.copy(color = Color.White)
                )
            }
        }
    }
}

@Composable
private fun StationEndpoint(
    label: String,
    station: Station,
    alignment: Alignment.Horizontal,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Column(
        modifier = modifier
            .clip(STATION_TAP_SHAPE)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = alignment
    ) {
        Text(
            text = label,
            style = AppTypography.caption.copy(
                fontSize = 12.sp,
                color = AppColors.textMuted(isDark)
            )
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = station.nameZh,
            style = AppTypography.stationLarge.copy(
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = AppColors.textPrimary(isDark)
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = station.nameEn,
            style = AppTypography.caption.copy(
                fontSize = 11.5.sp,
                color = AppColors.textSecondary(isDark)
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
