package com.railtime.app.core.designsystem.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

private fun Modifier.touchShield(enabled: Boolean): Modifier = if (!enabled) this else {
    this.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            }
        }
    }
}

/**
 * 零每幀重組且零底層過度繪製之右滑返回容器：
 * - 所有位移、視差、底層壓暗遮罩與左側陰影皆延後至 Layer / Draw 階段讀取，
 *   推入動畫與右滑手勢期間達成 0 次每幀重組。
 * - 靜止瀏覽狀態下底層頁面完全略過 GPU 繪製，消除 2x–4x Full-Screen Overdraw。
 */
@Composable
fun CupertinoSwipeBackContainer(
    backStack: NavBackStack,
    modifier: Modifier = Modifier,
    content: @Composable (route: AppRoute) -> Unit
) {
    val saveableStateHolder = rememberSaveableStateHolder()
    val entryViewModelStores = remember { mutableMapOf<String, ViewModelStore>() }
    val scope = rememberCoroutineScope()
    val state = rememberCupertinoSwipeBackState(coroutineScope = scope)

    DisposableEffect(Unit) {
        onDispose {
            entryViewModelStores.values.forEach { it.clear() }
            entryViewModelStores.clear()
        }
    }

    fun cleanupEntry(entryId: String) {
        saveableStateHolder.removeState(entryId)
        entryViewModelStores.remove(entryId)?.clear()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenWidthPx = constraints.maxWidth.toFloat()
        state.screenWidthPx = screenWidthPx

        val navigator = remember(state, backStack, saveableStateHolder) {
            object : CupertinoNavigator {
                override fun push(route: AppRoute) {
                    scope.launch { state.push { backStack.push(route) } }
                }

                override fun pop() {
                    scope.launch {
                        state.pop(backStack.canPop) {
                            backStack.pop()?.let { cleanupEntry(it.id) }
                        }
                    }
                }

                override fun replace(route: AppRoute) {
                    scope.launch {
                        state.snapToIdle()
                        backStack.replace(route)?.let { cleanupEntry(it.id) }
                    }
                }
            }
        }

        BackHandler(enabled = backStack.canPop && !state.isTransitioning) {
            scope.launch {
                state.pop(backStack.canPop) {
                    backStack.pop()?.let { cleanupEntry(it.id) }
                }
            }
        }

        val visibleEntries = backStack.visibleEntries(windowSize = 2)
        val topRoute = backStack.topEntry.route

        CompositionLocalProvider(LocalCupertinoNavigator provides navigator) {
            visibleEntries.forEachIndexed { index, entry ->
                val isTop = index == visibleEntries.lastIndex
                key(entry.id) {
                    val entryStoreOwner = remember(entry.id) {
                        val store = entryViewModelStores.getOrPut(entry.id) { ViewModelStore() }
                        object : ViewModelStoreOwner {
                            override val viewModelStore: ViewModelStore = store
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = when {
                                    !state.isTransitioning -> 0f
                                    isTop -> state.currentOffset
                                    else -> -screenWidthPx * 0.33f * (1f - state.progress)
                                }
                            }
                            .drawWithContent {
                                if (!isTop && !state.isTransitioning) return@drawWithContent
                                drawContent()
                                if (isTop) {
                                    val offset = state.currentOffset
                                    if (offset > 0f) {
                                        val shadowWidth = 16.dp.toPx()
                                        drawRect(
                                            brush = Brush.horizontalGradient(
                                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.22f)),
                                                startX = -shadowWidth,
                                                endX = 0f
                                            ),
                                            topLeft = Offset(-shadowWidth, 0f),
                                            size = Size(shadowWidth, size.height)
                                        )
                                    }
                                } else {
                                    val scrimAlpha = 0.25f * (1f - state.progress)
                                    if (scrimAlpha > 0.001f) {
                                        drawRect(color = Color.Black.copy(alpha = scrimAlpha))
                                    }
                                }
                            }
                            .touchShield(enabled = !isTop)
                    ) {
                        CompositionLocalProvider(LocalViewModelStoreOwner provides entryStoreOwner) {
                            saveableStateHolder.SaveableStateProvider(key = entry.id) {
                                content(entry.route)
                            }
                        }
                    }
                }
            }

            if ((backStack.canPop && topRoute.isSwipeBackEnabled) || state.isTransitioning) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(36.dp)
                        .align(Alignment.CenterStart)
                        .pointerInput(state, backStack, saveableStateHolder) {
                            val velocityTracker = VelocityTracker()
                            val edgeThresholdPx = 36.dp.toPx()
                            val touchSlop = viewConfiguration.touchSlop

                            coroutineScope {
                                while (isActive) {
                                    awaitPointerEventScope {
                                        val down = awaitFirstDown(
                                            requireUnconsumed = false,
                                            pass = PointerEventPass.Initial
                                        )
                                        if (
                                            down.position.x > edgeThresholdPx ||
                                            state.isTransitioning ||
                                            !backStack.canPop ||
                                            !backStack.topEntry.route.isSwipeBackEnabled
                                        ) {
                                            return@awaitPointerEventScope
                                        }

                                        val startX = down.position.x
                                        val startY = down.position.y
                                        velocityTracker.resetTracking()
                                        velocityTracker.addPosition(down.uptimeMillis, down.position)

                                        var isGestureClaimed = false
                                        try {
                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                val change = event.changes.firstOrNull { it.id == down.id } ?: break

                                                if (!change.pressed) {
                                                    if (isGestureClaimed) {
                                                        change.consume()
                                                        val vx = velocityTracker.calculateVelocity().x
                                                        launch {
                                                            state.onDragEnd(vx) {
                                                                backStack.pop()?.let {
                                                                    cleanupEntry(it.id)
                                                                }
                                                            }
                                                        }
                                                    }
                                                    break
                                                }

                                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                                val dx = change.position.x - startX
                                                val dy = change.position.y - startY

                                                if (!isGestureClaimed) {
                                                    if (dx > touchSlop && dx > abs(dy) * 1.1f) {
                                                        isGestureClaimed = state.onDragStart(backStack.canPop)
                                                        if (isGestureClaimed) {
                                                            change.consume()
                                                            state.setDragOffset(dx - touchSlop)
                                                        }
                                                    } else if (abs(dy) > touchSlop) {
                                                        break
                                                    }
                                                } else {
                                                    change.consume()
                                                    state.setDragOffset(dx - touchSlop)
                                                }
                                            }
                                        } finally {
                                            if (isGestureClaimed && state.motionState == CupertinoMotionState.DRAGGING) {
                                                launch { state.onDragCancel() }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                )
            }
        }
    }
}
