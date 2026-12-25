package com.railtime.app.core.designsystem.sheet

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class SheetHeaderAction(
    val icon: ImageVector,
    val contentDescription: String? = null,
    val onClick: () -> Unit
)

/**
 * 統一抽屜頂部把手條 (Handle Pill)。
 */
@Composable
fun RailSheetHandle(
    modifier: Modifier = Modifier,
    isDark: Boolean = LocalIsDarkTheme.current
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(48.dp)
                .height(5.dp)
                .clip(RoundedCornerShape(2.5.dp))
                .background(
                    if (isDark) Color.White.copy(alpha = 0.28f)
                    else Color.Black.copy(alpha = 0.18f)
                )
        )
    }
}

/**
 * 統一對稱式抽屜標題列 (對齊 EquityTracker / LensWiseSheetHeader)。
 * 左側 48dp 槽位（可選次要動作）+ 置中大寫追蹤標題 + 右側 48dp 確認圓鈕（可選）。
 */
@Composable
fun RailSheetHeader(
    title: String,
    modifier: Modifier = Modifier,
    leadingAction: SheetHeaderAction? = null,
    onConfirm: (() -> Unit)? = null,
    confirmColor: Color? = null,
    isDark: Boolean = LocalIsDarkTheme.current
) {
    val haptic = LocalHapticFeedback.current
    val secondaryTextColor = if (isDark) Color.White.copy(alpha = 0.56f) else Color.Black.copy(alpha = 0.54f)
    val checkBgColor = confirmColor ?: if (isDark) AppColors.primary else AppColors.primaryDark
    val leadingBgColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
    val leadingIconColor = if (isDark) Color.White.copy(alpha = 0.80f) else AppColors.primary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingAction != null) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        leadingAction.onClick()
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(leadingBgColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = leadingAction.icon,
                        contentDescription = leadingAction.contentDescription,
                        tint = leadingIconColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.width(44.dp))
        }

        Text(
            text = title.uppercase(),
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = AppTypography.sheetHeader.copy(color = secondaryTextColor)
        )

        if (onConfirm != null) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onConfirm()
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(checkBgColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "確認",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.width(44.dp))
        }
    }
}

/**
 * Type A：固定／自適應下拉式面板（完全取代置中 Modal Dialog）。
 */
@Composable
fun RailFixedSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    heightRatio: Float? = null,
    hasScrim: Boolean = true,
    dismissDistanceThresholdDp: Dp = 100.dp,
    headerContent: @Composable (dragModifier: Modifier) -> Unit,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val thresholdPx = with(density) { dismissDistanceThresholdDp.toPx() }

    val dragOffsetY = remember { Animatable(0f) }
    val enterAnimOffsetY = remember { Animatable(1400f) }
    var isDismissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        enterAnimOffsetY.animateTo(
            targetValue = 0f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
        )
    }

    fun dismissWithAnimation() {
        if (isDismissing) return
        isDismissing = true
        coroutineScope.launch {
            dragOffsetY.animateTo(
                targetValue = 1800f,
                animationSpec = tween(durationMillis = 200)
            )
            onDismissRequest()
        }
    }

    BackHandler(enabled = true) { dismissWithAnimation() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val totalOffset = enterAnimOffsetY.value + dragOffsetY.value
        val progress = (1f - (dragOffsetY.value / 600f)).coerceIn(0f, 1f)

        if (hasScrim) {
            val scrimAlpha = (0.52f * progress).coerceIn(0f, 0.52f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { dismissWithAnimation() }
            )
        }

        val dragModifier = Modifier.pointerInput(Unit) {
            detectVerticalDragGestures(
                onVerticalDrag = { change, dragAmountPx ->
                    change.consume()
                    val nextOffset = (dragOffsetY.value + dragAmountPx).coerceAtLeast(0f)
                    coroutineScope.launch { dragOffsetY.snapTo(nextOffset) }
                },
                onDragEnd = {
                    coroutineScope.launch {
                        if (dragOffsetY.value > thresholdPx) {
                            dismissWithAnimation()
                        } else {
                            dragOffsetY.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                    }
                }
            )
        }

        val sheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        val sheetModifier = if (heightRatio != null) {
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(heightRatio)
        } else {
            Modifier
                .fillMaxWidth()
                .wrapContentHeight()
        }

        Box(
            modifier = sheetModifier
                .align(Alignment.BottomCenter)
                .offset { IntOffset(0, totalOffset.roundToInt()) }
                .shadow(
                    elevation = 24.dp,
                    shape = sheetShape,
                    spotColor = Color.Black.copy(alpha = 0.35f)
                )
                .clip(sheetShape)
                .background(AppColors.sheet(isDark))
                .border(BorderStroke(1.dp, AppColors.border(isDark)), sheetShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                headerContent(dragModifier)
                if (heightRatio != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        content()
                    }
                } else {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        content()
                    }
                }
            }
        }
    }
}

/**
 * Type B：自由調整高度抽屜（適用於列車停靠站時間軸詳情等長內容）。
 */
@Composable
fun RailAdjustableDrawer(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    defaultHeightRatio: Float = 0.62f,
    maxHeightRatio: Float = 0.90f,
    dismissThreshold: Float = 0.24f,
    hasScrim: Boolean = true,
    headerContent: @Composable (dragModifier: Modifier) -> Unit,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    val currentHeightRatio = remember { Animatable(0f) }
    var isDismissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        currentHeightRatio.animateTo(
            targetValue = defaultHeightRatio,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
        )
    }

    fun dismissWithAnimation() {
        if (isDismissing) return
        isDismissing = true
        coroutineScope.launch {
            currentHeightRatio.animateTo(0f, animationSpec = tween(durationMillis = 200))
            onDismissRequest()
        }
    }

    BackHandler(enabled = true) { dismissWithAnimation() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val totalHeightPx = with(density) { maxHeight.toPx() }
        val currentSheetHeight = maxHeight * currentHeightRatio.value.coerceIn(0f, 1f)

        if (hasScrim) {
            val scrimAlpha = (0.50f * (currentHeightRatio.value / maxHeightRatio)).coerceIn(0f, 0.50f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { dismissWithAnimation() }
            )
        }

        val dragModifier = Modifier.pointerInput(totalHeightPx) {
            detectVerticalDragGestures(
                onVerticalDrag = { change, dragAmountPx ->
                    change.consume()
                    val deltaRatio = -dragAmountPx / totalHeightPx
                    val nextRatio = (currentHeightRatio.value + deltaRatio).coerceIn(0.08f, maxHeightRatio)
                    coroutineScope.launch { currentHeightRatio.snapTo(nextRatio) }
                },
                onDragEnd = {
                    if (currentHeightRatio.value < dismissThreshold) {
                        dismissWithAnimation()
                    }
                }
            )
        }

        val sheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(currentSheetHeight)
                .align(Alignment.BottomCenter)
                .shadow(
                    elevation = 24.dp,
                    shape = sheetShape,
                    spotColor = Color.Black.copy(alpha = 0.38f)
                )
                .clip(sheetShape)
                .background(AppColors.sheet(isDark))
                .border(BorderStroke(1.dp, AppColors.border(isDark)), sheetShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                headerContent(dragModifier)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    content()
                }
            }
        }
    }
}
