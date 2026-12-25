package com.railtime.app.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme

/**
 * 頁面頂部大標題標頭（對齊 LensWise PremiumConfigHeader，無任何返回按鈕）。
 */
@Composable
fun PremiumConfigHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    accentColor: Color = AppColors.thsrAccent,
    subtitleTrailing: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val isDark = LocalIsDarkTheme.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 20.dp, top = 24.dp, bottom = 16.dp)
    ) {
        // Subtle ambient glow orb (zero layout footprint)
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    layout(0, 0) {
                        placeable.placeRelative(
                            -placeable.width + 24.dp.roundToPx(),
                            -placeable.height / 2
                        )
                    }
                }
                .size(150.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (isDark) 0.22f else 0.12f),
                            Color.Transparent
                        )
                    )
                )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = AppTypography.heroTitle.copy(
                        color = AppColors.textPrimary(isDark),
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                        lineHeightStyle = LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Center,
                            trim = LineHeightStyle.Trim.Both
                        )
                    )
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = subtitle.uppercase(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = AppTypography.heroSubtitle.copy(
                            color = AppColors.textSecondary(isDark),
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                            lineHeightStyle = LineHeightStyle(
                                alignment = LineHeightStyle.Alignment.Center,
                                trim = LineHeightStyle.Trim.Both
                            )
                        ),
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (subtitleTrailing != null) {
                        subtitleTrailing()
                    }
                }
            }

            if (trailing != null) {
                Spacer(modifier = Modifier.width(12.dp))
                trailing()
            }
        }
    }
}

/**
 * 標頭右側圓形質感操作鈕。
 */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val bgColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White
    val iconColor = tint ?: AppColors.textPrimary(isDark)

    Box(
        modifier = modifier
            .size(40.dp)
            .shadow(
                elevation = if (isDark) 0.dp else 4.dp,
                shape = CircleShape,
                spotColor = Color.Black.copy(alpha = 0.08f)
            )
            .clip(CircleShape)
            .background(bgColor)
            .border(BorderStroke(1.dp, AppColors.border(isDark)), CircleShape)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconColor,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * 分組設定卡片容器（1:1 對齊 LensWise SettingsSection）。
 */
@Composable
fun SettingsSection(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDarkTheme.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        if (title != null) {
            Text(
                text = title,
                style = AppTypography.sectionHeader.copy(
                    color = if (isDark) Color.White.copy(alpha = 0.54f) else Color(0xFF64748B)
                ),
                modifier = Modifier.padding(start = 14.dp, bottom = 8.dp, top = 20.dp)
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (isDark) 4.dp else 8.dp,
                    shape = RoundedCornerShape(18.dp),
                    spotColor = if (isDark) Color.Black.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.10f)
                ),
            shape = RoundedCornerShape(18.dp),
            color = AppColors.surface(isDark),
            border = BorderStroke(1.dp, AppColors.border(isDark))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
fun SettingsDivider() {
    val isDark = LocalIsDarkTheme.current
    HorizontalDivider(
        modifier = Modifier.padding(start = 60.dp, end = 16.dp),
        thickness = 1.dp,
        color = AppColors.divider(isDark)
    )
}

/**
 * 設定清單項目列（1:1 對齊 LensWise SettingsTile）。
 */
@Composable
fun SettingsTile(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    iconColor: Color = AppColors.primary,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onTap: (() -> Unit)? = null,
    enabled: Boolean = true,
    isDestructive: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    val displayIconColor = if (isDestructive) AppColors.danger else iconColor
    val textColor = if (isDestructive) AppColors.danger else AppColors.textPrimary(isDark)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled && onTap != null) { onTap?.invoke() }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(displayIconColor.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = displayIconColor
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppTypography.tileTitle.copy(fontSize = 15.5.sp, color = textColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = AppTypography.caption.copy(color = AppColors.textSecondary(isDark)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        } else if (onTap != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = AppColors.textMuted(isDark)
            )
        }
    }
}

/**
 * 質感開關切換元件（1:1 延續 LensWise AppSwitch 手感與按壓伸展動效）。
 */
@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeColor: Color = AppColors.thsrAccent,
    width: Dp = 50.dp,
    height: Dp = 28.dp,
    padding: Dp = 2.dp
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val inactiveColor = if (isDark) Color(0x3DFFFFFF) else Color(0x1F000000)
    val trackColor by animateColorAsState(
        targetValue = if (checked) activeColor else inactiveColor,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "switchTrack"
    )

    val thumbSize = height - (padding * 2)
    val animatedThumbWidth by animateDpAsState(
        targetValue = if (isPressed && enabled) thumbSize * 1.22f else thumbSize,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "switchThumbWidth"
    )
    val maxOffset = width - (padding * 2) - animatedThumbWidth
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) maxOffset else 0.dp,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "switchThumbOffset"
    )

    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(height / 2))
            .background(trackColor)
            .semantics { role = Role.Switch }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled && onCheckedChange != null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onCheckedChange?.invoke(!checked)
            }
            .padding(padding),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(animatedThumbWidth)
                .height(thumbSize)
                .shadow(elevation = 3.dp, shape = RoundedCornerShape(thumbSize / 2), clip = false)
                .background(Color.White, RoundedCornerShape(thumbSize / 2))
        )
    }
}

/**
 * 膠囊滑動分段切換列（支援未來多運具切換與小工具主題選擇）。
 */
@Composable
fun <T> RailSegmentSelector(
    items: List<T>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    itemTitle: (T) -> String,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val isDark = LocalIsDarkTheme.current
    val density = LocalDensity.current
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.045f))
            .padding(4.dp)
    ) {
        val tabWidth = maxWidth / items.size
        val targetOffsetPx = with(density) { (tabWidth * safeIndex).toPx() }
        val indicatorAnim = remember(items.size, maxWidth) { Animatable(targetOffsetPx) }
        var lastIndex by remember { mutableIntStateOf(safeIndex) }

        LaunchedEffect(safeIndex, targetOffsetPx) {
            if (lastIndex != safeIndex) {
                lastIndex = safeIndex
                indicatorAnim.animateTo(
                    targetValue = targetOffsetPx,
                    animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f)
                )
            } else {
                indicatorAnim.snapTo(targetOffsetPx)
            }
        }

        val indicatorOffsetDp = with(density) { indicatorAnim.value.toDp() }

        Box(
            modifier = Modifier
                .offset(x = indicatorOffsetDp)
                .width(tabWidth)
                .height(36.dp)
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
                val isSelected = index == safeIndex
                Box(
                    modifier = Modifier
                        .width(tabWidth)
                        .height(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onItemSelected(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = itemTitle(item),
                        maxLines = 1,
                        style = (if (isSelected) AppTypography.tabSelected else AppTypography.tabUnselected).copy(
                            color = if (isSelected) AppColors.textPrimary(isDark) else AppColors.textSecondary(isDark)
                        )
                    )
                }
            }
        }
    }
}
