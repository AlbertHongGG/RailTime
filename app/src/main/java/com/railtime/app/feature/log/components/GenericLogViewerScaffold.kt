package com.railtime.app.feature.log.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.railtime.app.core.designsystem.component.DragDropTrashContainer
import com.railtime.app.core.designsystem.component.GlassmorphicTrashControl
import com.railtime.app.core.designsystem.component.SwipeToConfirmDrawer
import com.railtime.app.core.designsystem.component.draggableToTrash
import com.railtime.app.core.designsystem.component.rememberDragDropTrashState
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.domain.model.log.DeletableLog
import kotlinx.coroutines.launch

/**
 * 系統日誌與 API 日誌共用骨架（對齊 LensWise / EquityTracker GenericLogViewerScaffold）：
 * 整合長按拖曳垃圾桶單刪、懸浮垃圾桶按鈕與滑動抹除確認抽屜。
 */
@Composable
fun <T : DeletableLog> GenericLogViewerScaffold(
    items: List<T>,
    onDeleteSingle: suspend (T) -> Unit,
    onClearAll: suspend () -> Unit,
    clearDrawerTitle: String,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit,
    emptyState: @Composable () -> Unit,
    itemContent: @Composable (item: T, isDragging: Boolean, modifier: Modifier) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val dragDropState = rememberDragDropTrashState<T>()
    var showClearDrawer by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.background(isDark))
            .statusBarsPadding()
    ) {
        DragDropTrashContainer(
            state = dragDropState,
            onDropOnTrash = { item ->
                scope.launch { onDeleteSingle(item) }
            }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                header()

                if (items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        emptyState()
                    }
                } else {
                    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 6.dp,
                            bottom = navBottom + 108.dp
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        items(items = items, key = { it.id }) { item ->
                            val isBeingDragged = dragDropState.isDragging && dragDropState.activeItem?.id == item.id
                            itemContent(
                                item,
                                isBeingDragged,
                                Modifier.draggableToTrash(
                                    item = item,
                                    state = dragDropState,
                                    feedback = { itemContent(item, false, Modifier) }
                                )
                            )
                        }
                    }
                }
            }

            if (items.isNotEmpty()) {
                GlassmorphicTrashControl(
                    onClick = { showClearDrawer = true },
                    isHovering = dragDropState.isHoveringTrash,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .onGloballyPositioned { dragDropState.trashBoundsInWindow = it.boundsInWindow() }
                )
            }
        }

        if (showClearDrawer) {
            SwipeToConfirmDrawer(
                title = clearDrawerTitle,
                onConfirm = {
                    scope.launch {
                        onClearAll()
                        showClearDrawer = false
                    }
                },
                onDismiss = { showClearDrawer = false }
            )
        }
    }
}
