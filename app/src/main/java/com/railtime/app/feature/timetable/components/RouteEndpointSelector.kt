package com.railtime.app.feature.timetable.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalAccentColor
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.domain.model.Station

private val ENDPOINT_TAP_SHAPE = RoundedCornerShape(14.dp)

/**
 * 共用一體化起訖站選擇列（搜尋主頁與桌面小工具設定頁共用）：
 * 無嵌套灰塊、無冗餘站號，中央 38dp 圓形互換鈕支援 180° 旋轉動畫。
 */
@Composable
fun RouteEndpointSelector(
    originStation: Station,
    destinationStation: Station,
    onOriginClick: () -> Unit,
    onDestinationClick: () -> Unit,
    onSwapStations: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalAccentColor.current
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    var swapTurns by remember { mutableIntStateOf(0) }
    val swapRotation by animateFloatAsState(
        targetValue = swapTurns * 180f,
        animationSpec = tween(durationMillis = 280),
        label = "swapRotation"
    )

    Row(
        modifier = modifier.fillMaxWidth(),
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
                .background(accentColor.copy(alpha = if (isDark) 0.18f else 0.12f))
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
                tint = accentColor,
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
            .clip(ENDPOINT_TAP_SHAPE)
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
