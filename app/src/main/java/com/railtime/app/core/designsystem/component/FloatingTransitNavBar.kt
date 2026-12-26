package com.railtime.app.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.core.designsystem.theme.TransitUiMeta
import com.railtime.app.domain.model.RailOperator

private val FLOATING_NAV_SHAPE = RoundedCornerShape(30.dp)
private val FLOATING_ITEM_SHAPE = RoundedCornerShape(20.dp)

/**
 * 底部懸浮交通運具切換器（對齊 EquityTracker CustomBottomNavBar 懸浮膠囊風格）：
 * - 僅於已註冊 2 種以上運具時顯示，未來新增台鐵或捷運無需修改呼叫端即自動浮現。
 * - 選中項目套用該運具品牌色柔光底色與觸覺回饋。
 */
@Composable
fun FloatingTransitNavBar(
    operators: List<RailOperator>,
    selectedOperator: RailOperator,
    onSelectOperator: (RailOperator) -> Unit,
    modifier: Modifier = Modifier
) {
    if (operators.size <= 1) return

    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val containerColor = if (isDark) {
        AppColors.surfaceDark.copy(alpha = 0.92f)
    } else {
        Color.White.copy(alpha = 0.94f)
    }

    Surface(
        modifier = modifier
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .shadow(
                elevation = if (isDark) 14.dp else 18.dp,
                shape = FLOATING_NAV_SHAPE,
                spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.14f)
            ),
        shape = FLOATING_NAV_SHAPE,
        color = containerColor,
        border = BorderStroke(
            1.dp,
            if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            operators.forEach { operator ->
                val isSelected = operator == selectedOperator
                val accent = TransitUiMeta.accentColorOf(operator)
                val pillBg by animateColorAsState(
                    targetValue = if (isSelected) accent.copy(alpha = if (isDark) 0.22f else 0.13f) else Color.Transparent,
                    animationSpec = tween(durationMillis = 200),
                    label = "floatingNavBg"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) accent else AppColors.textSecondary(isDark),
                    animationSpec = tween(durationMillis = 200),
                    label = "floatingNavContent"
                )

                Box(
                    modifier = Modifier
                        .clip(FLOATING_ITEM_SHAPE)
                        .background(pillBg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (!isSelected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectOperator(operator)
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = TransitUiMeta.iconOf(operator),
                            contentDescription = operator.displayNameZh,
                            tint = contentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = operator.shortNameZh,
                            style = (if (isSelected) AppTypography.tabSelected else AppTypography.tabUnselected)
                                .copy(color = contentColor),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
