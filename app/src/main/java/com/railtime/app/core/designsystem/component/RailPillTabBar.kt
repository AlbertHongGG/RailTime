package com.railtime.app.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalAccentColor
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme

/**
 * 固定膠囊分頁欄（對齊 LensWise / EquityTracker LensWisePillTabBar，支援圖示與零閃爍首幀定位）。
 */
@Composable
fun <T> RailPillTabBar(
    items: List<T>,
    selectedIndex: Int,
    onItemSelected: (index: Int) -> Unit,
    itemTitle: (T) -> String,
    itemIcon: (T) -> ImageVector,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val isDark = LocalIsDarkTheme.current
    val accentColor = LocalAccentColor.current
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isDark) Color.White.copy(alpha = 0.06f)
                else Color.Black.copy(alpha = 0.045f)
            )
            .padding(4.dp)
    ) {
        val tabWidth = maxWidth / items.size
        val tabHeight = 38.dp
        val safeSelected = selectedIndex.coerceIn(0, items.lastIndex)
        val targetOffsetPx = with(density) { (tabWidth * safeSelected).toPx() }

        val indicatorAnim = remember(items.size, maxWidth) { Animatable(targetOffsetPx) }
        var lastIndex by remember { mutableIntStateOf(safeSelected) }

        LaunchedEffect(safeSelected, targetOffsetPx) {
            if (lastIndex != safeSelected) {
                lastIndex = safeSelected
                indicatorAnim.animateTo(
                    targetValue = targetOffsetPx,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)
                )
            } else {
                indicatorAnim.snapTo(targetOffsetPx)
            }
        }

        val indicatorOffset = with(density) { indicatorAnim.value.toDp() }

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(tabWidth)
                .height(tabHeight)
                .shadow(
                    elevation = if (isDark) 0.dp else 4.dp,
                    shape = RoundedCornerShape(12.dp),
                    spotColor = Color.Black.copy(alpha = 0.08f)
                )
                .clip(RoundedCornerShape(12.dp))
                .background(if (isDark) AppColors.surfaceElevatedDark else Color.White)
        )

        Row(modifier = Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, item ->
                val isSelected = index == safeSelected
                val color = when {
                    isSelected && isDark -> Color.White
                    isSelected -> accentColor
                    isDark -> Color.White.copy(alpha = 0.54f)
                    else -> Color.Black.copy(alpha = 0.52f)
                }

                Box(
                    modifier = Modifier
                        .width(tabWidth)
                        .height(tabHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onItemSelected(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = itemIcon(item),
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = itemTitle(item),
                            maxLines = 1,
                            style = (if (isSelected) AppTypography.tabSelected else AppTypography.tabUnselected)
                                .copy(color = color)
                        )
                    }
                }
            }
        }
    }
}
