package com.railtime.app.feature.search.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.railtime.app.feature.timetable.components.RouteEndpointSelector

private val SEARCH_CARD_SHAPE = RoundedCornerShape(24.dp)
private val FIELD_PILL_SHAPE = RoundedCornerShape(14.dp)
private val CTA_SHAPE = RoundedCornerShape(16.dp)

/**
 * 一體化搜尋主卡片：複用共用元件 [RouteEndpointSelector]，與小工具設定頁保持 100% 視覺一致。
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
            RouteEndpointSelector(
                originStation = originStation,
                destinationStation = destinationStation,
                onOriginClick = onOriginClick,
                onDestinationClick = onDestinationClick,
                onSwapStations = onSwapStations
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Date + Time Row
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

            // Primary Search CTA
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
