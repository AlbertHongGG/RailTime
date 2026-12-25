package com.railtime.app.core.designsystem.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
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
 * 全 App 無返回鍵之右滑返回容器（延續 LensWise CupertinoSwipeBackContainer 規範）。
 * 支援左側 36dp 邊緣右滑返回、33% 底層視差、25% 漸層遮罩、16dp 立體陰影與底層觸控護盾。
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

        val topTranslationX = state.currentOffset
        val progress = state.progress
        val underlyingTranslationX = -screenWidthPx * 0.33f * (1f - progress)
        val scrimAlpha = 0.25f * (1f - progress)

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
                                translationX = if (isTop) topTranslationX else underlyingTranslationX
                            }
                            .touchShield(enabled = !isTop)
                    ) {
                        CompositionLocalProvider(LocalViewModelStoreOwner provides entryStoreOwner) {
                            saveableStateHolder.SaveableStateProvider(key = entry.id) {
                                content(entry.route)
                            }
                        }

                        if (isTop && topTranslationX > 0f) {
                            Box(
                                modifier = Modifier
                                    .width(16.dp)
                                    .fillMaxHeight()
                                    .align(Alignment.CenterStart)
                                    .offset(x = (-16).dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.22f))
                                        )
                                    )
                            )
                        }

                        if (!isTop && scrimAlpha > 0.001f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = scrimAlpha))
                            )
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
