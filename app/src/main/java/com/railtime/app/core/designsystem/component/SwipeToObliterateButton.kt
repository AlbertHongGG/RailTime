package com.railtime.app.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 雙段式滑動抹除確認按鈕（1:1 還原 LensWise / EquityTracker 視覺與手感）。
 * 80% 切換提示文字，85% 進入武裝鮮紅垃圾桶態並觸發震動。
 */
@Composable
fun SwipeToObliterateButton(
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "SLIDE TO WIPE",
    confirmedTitle: String = "RELEASE TO CLEAR",
    activeColor: Color = AppColors.danger
) {
    val isDark = LocalIsDarkTheme.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val trackHeight = 68.dp
    val thumbSize = 56.dp
    val thumbPadding = 6.dp
    val trackShape = RoundedCornerShape(trackHeight / 2)

    val trackColor = if (isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)
    val textColor = if (isDark) Color.White.copy(alpha = 0.50f) else Color.Black.copy(alpha = 0.42f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(trackHeight)
    ) {
        val maxDragPx = with(density) {
            (maxWidth - thumbSize - (thumbPadding * 2)).toPx().coerceAtLeast(0f)
        }
        val dragOffsetX = remember { Animatable(0f) }
        val progress by remember(maxDragPx) {
            derivedStateOf {
                if (maxDragPx > 0f) (dragOffsetX.value / maxDragPx).coerceIn(0f, 1f) else 0f
            }
        }
        val isReleaseText = progress > 0.80f
        val isArmed = progress > 0.85f

        var wasArmed by remember { mutableStateOf(false) }
        LaunchedEffect(isArmed) {
            if (isArmed && !wasArmed) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            wasArmed = isArmed
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(
                    elevation = if (isArmed) 12.dp else 6.dp,
                    shape = trackShape,
                    ambientColor = if (isArmed) activeColor.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.14f),
                    spotColor = if (isArmed) activeColor.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.22f)
                )
                .clip(trackShape)
                .background(trackColor)
                .border(
                    width = 1.dp,
                    color = if (isArmed) activeColor.copy(alpha = 0.40f) else AppColors.border(isDark),
                    shape = trackShape
                )
        ) {
            if (dragOffsetX.value > 0f) {
                val revealWidthDp = with(density) {
                    (thumbSize.toPx() + (thumbPadding * 2).toPx() + dragOffsetX.value).toDp()
                }
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(revealWidthDp)
                        .clip(trackShape)
                        .background(activeColor.copy(alpha = 0.35f + (progress * 0.65f)))
                )
            }

            Text(
                text = if (isReleaseText) confirmedTitle.uppercase() else title.uppercase(),
                style = AppTypography.sheetHeader.copy(
                    letterSpacing = 1.5.sp,
                    color = if (isArmed) Color.White.copy(alpha = 0.92f) else textColor
                ),
                modifier = Modifier.align(Alignment.Center)
            )
        }

        val currentMaxDragPx by rememberUpdatedState(maxDragPx)
        val currentOnConfirmed by rememberUpdatedState(onConfirmed)

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (thumbPadding.toPx() + dragOffsetX.value).roundToInt(),
                        y = thumbPadding.toPx().roundToInt()
                    )
                }
                .size(thumbSize)
                .shadow(
                    elevation = if (isArmed) 10.dp else 6.dp,
                    shape = CircleShape,
                    spotColor = Color.Black.copy(alpha = 0.28f)
                )
                .clip(CircleShape)
                .background(if (isArmed) activeColor else Color.White)
                .border(
                    width = if (isArmed) 1.5.dp else 1.dp,
                    color = if (isArmed) Color.White.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.06f),
                    shape = CircleShape
                )
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            dragOffsetX.snapTo((dragOffsetX.value + delta).coerceIn(0f, currentMaxDragPx))
                        }
                    },
                    onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
                    onDragStopped = {
                        scope.launch {
                            val ratio = if (currentMaxDragPx > 0f) dragOffsetX.value / currentMaxDragPx else 0f
                            if (ratio >= 0.85f) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                currentOnConfirmed()
                            } else {
                                dragOffsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
                                )
                            }
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isArmed) Icons.Filled.DeleteForever else Icons.AutoMirrored.Rounded.ArrowForwardIos,
                contentDescription = null,
                tint = if (isArmed) Color.White else activeColor,
                modifier = Modifier.size(if (isArmed) 24.dp else 18.dp)
            )
        }
    }
}
