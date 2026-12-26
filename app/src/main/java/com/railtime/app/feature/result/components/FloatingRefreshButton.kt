package com.railtime.app.feature.result.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme

/**
 * 底部中央純圖示懸浮重新整理按鈕（無文字）：
 * 視覺語言對齊 FloatingTransitNavBar（半透明毛玻璃圓形膠囊 + 微邊框 + 柔陰影），
 * 刷新中於按鈕內顯示輕量轉圈動畫，避免清空列表造成畫面閃爍。
 */
@Composable
fun FloatingRefreshButton(
    isRefreshing: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val containerColor = if (isDark) {
        AppColors.surfaceDark.copy(alpha = 0.92f)
    } else {
        Color.White.copy(alpha = 0.95f)
    }

    Surface(
        modifier = modifier
            .size(52.dp)
            .shadow(
                elevation = if (isDark) 12.dp else 16.dp,
                shape = CircleShape,
                spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.16f)
            ),
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(
            1.dp,
            if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)
        )
    ) {
        Box(
            modifier = Modifier
                .clickable(
                    enabled = !isRefreshing,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true)
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            contentAlignment = Alignment.Center
        ) {
            if (isRefreshing) {
                CircularProgressIndicator(
                    color = accentColor,
                    strokeWidth = 2.2.dp,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "重新整理",
                    tint = accentColor,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
    }
}
