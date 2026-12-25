package com.railtime.app.feature.result

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.component.AppSwitch
import com.railtime.app.core.designsystem.component.SettingsDivider
import com.railtime.app.core.designsystem.sheet.RailFixedSheet
import com.railtime.app.core.designsystem.sheet.RailSheetHandle
import com.railtime.app.core.designsystem.sheet.RailSheetHeader
import com.railtime.app.core.designsystem.sheet.SheetHeaderAction
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.feature.result.components.TimetableResultHeader
import com.railtime.app.feature.timetable.components.FareDetailSheet
import com.railtime.app.feature.timetable.components.TrainCard
import com.railtime.app.feature.timetable.components.TrainStopsDrawer
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter

private enum class ResultSheet {
    NONE,
    FILTER,
    FARE
}

/**
 * 獨立班次查詢結果頁：
 * - 上方固定看板（起訖站、日期班次摘要、收藏／篩選鈕、標準｜商務｜自由三車廂票價條）絕不隨列表捲動。
 * - 下方獨立捲動班次清單：「不限時間」完整列出當日全部班次，載入完成一次性自動定位至下一班未發車班次，並可自由往上滑檢視已發車班次。
 */
@Composable
fun TimetableResultScreen(
    viewModel: TimetableResultViewModel,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val state by viewModel.uiState.collectAsState()
    var activeSheet by remember { mutableStateOf(ResultSheet.NONE) }
    val listState = rememberLazyListState()

    val dateFormatter = remember { DateTimeFormatter.ofPattern("MM/dd") }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val weekdayText = remember(state.serviceDate) {
        when (state.serviceDate.dayOfWeek) {
            DayOfWeek.MONDAY -> "一"
            DayOfWeek.TUESDAY -> "二"
            DayOfWeek.WEDNESDAY -> "三"
            DayOfWeek.THURSDAY -> "四"
            DayOfWeek.FRIDAY -> "五"
            DayOfWeek.SATURDAY -> "六"
            DayOfWeek.SUNDAY -> "日"
        }
    }

    val displayedServices = state.displayedServices
    val focusResult = state.focusResult

    // 單次事件令牌：僅於時刻表載入完成時自動定位一次，後續不搶奪使用者手動捲動位置
    LaunchedEffect(state.autoScrollTriggerId) {
        if (state.autoScrollTriggerId == 0L) return@LaunchedEffect
        val targetIndex = focusResult.initialScrollIndex ?: return@LaunchedEffect
        if (targetIndex in displayedServices.indices) {
            listState.scrollToItem(index = targetIndex, scrollOffset = 0)
        }
    }

    val subtitleText = buildString {
        append("${state.serviceDate.format(dateFormatter)} ($weekdayText)")
        state.startTime?.let { append(" · ${it.format(timeFormatter)} 起") }
        if (!state.isLoading && state.errorMessage == null) {
            append(" · ${displayedServices.size} 班")
        }
    }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.background(isDark))
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. 固定頂部看板（永不捲動消失）
            TimetableResultHeader(
                routeTitle = "${state.origin.nameZh} → ${state.destination.nameZh}",
                subtitle = subtitleText,
                isFavorite = state.isFavorite,
                hasActiveFilter = state.hasActiveFilterIndicator,
                orderedFares = state.orderedFares,
                onToggleFavorite = viewModel::toggleFavorite,
                onOpenFilter = { activeSheet = ResultSheet.FILTER },
                onOpenFareDetail = { activeSheet = ResultSheet.FARE }
            )

            // 2. 下方獨立捲動內容區
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    state.isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = AppColors.thsrAccent,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    state.errorMessage != null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = state.errorMessage.orEmpty(),
                                style = AppTypography.body.copy(color = AppColors.textSecondary(isDark))
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(AppColors.thsrAccent)
                                    .clickable { viewModel.retry() }
                                    .padding(horizontal = 22.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "重試",
                                    style = AppTypography.tileTitle.copy(color = Color.White)
                                )
                            }
                        }
                    }

                    displayedServices.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Train,
                                contentDescription = null,
                                tint = AppColors.textMuted(isDark),
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "查無符合班次",
                                style = AppTypography.cardTitle.copy(color = AppColors.textPrimary(isDark))
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = navBottom + 28.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(
                                items = displayedServices,
                                key = { _, it -> "${it.trainNumber}_${it.departureDateTime}" }
                            ) { index, train ->
                                val isDeparted = state.isToday &&
                                    train.departureDateTime.isBefore(state.querySnapshotNow)
                                TrainCard(
                                    train = train,
                                    isDeparted = isDeparted,
                                    isNextUpcoming = focusResult.nextUpcomingIndex == index,
                                    onClick = { viewModel.openTrainStops(train) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Sheets
        when (activeSheet) {
            ResultSheet.FILTER -> {
                TimetableFilterSheet(
                    initialFilter = state.filter,
                    showHideDepartedOption = state.isToday && state.startTime == null,
                    onConfirm = {
                        viewModel.applyFilter(it)
                        activeSheet = ResultSheet.NONE
                    },
                    onDismiss = { activeSheet = ResultSheet.NONE }
                )
            }

            ResultSheet.FARE -> {
                FareDetailSheet(
                    originName = state.origin.nameZh,
                    destinationName = state.destination.nameZh,
                    fares = state.orderedFares,
                    onDismiss = { activeSheet = ResultSheet.NONE }
                )
            }

            ResultSheet.NONE -> Unit
        }

        state.selectedTrainForStops?.let { selectedTrain ->
            TrainStopsDrawer(
                train = selectedTrain,
                showNonStopping = state.showNonStopStations,
                onDismiss = viewModel::dismissTrainStops
            )
        }
    }
}

@Composable
private fun TimetableFilterSheet(
    initialFilter: TimetableFilterState,
    showHideDepartedOption: Boolean,
    onConfirm: (TimetableFilterState) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(initialFilter) { mutableStateOf(initialFilter) }

    RailFixedSheet(
        onDismissRequest = onDismiss,
        headerContent = { dragModifier ->
            Column(modifier = Modifier.fillMaxWidth().then(dragModifier)) {
                RailSheetHandle()
                RailSheetHeader(
                    title = "篩選班次",
                    leadingAction = SheetHeaderAction(
                        icon = Icons.Rounded.RestartAlt,
                        contentDescription = "重設篩選",
                        onClick = {
                            draft = TimetableFilterState()
                        }
                    ),
                    onConfirm = { onConfirm(draft) },
                    confirmColor = AppColors.thsrAccent
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            if (showHideDepartedOption) {
                FilterToggleRow(
                    title = "隱藏已發車",
                    checked = draft.hideDeparted,
                    onCheckedChange = { draft = draft.copy(hideDeparted = it) }
                )
                SettingsDivider()
            }
            FilterToggleRow(
                title = "僅看直達",
                checked = draft.onlyDirect,
                onCheckedChange = { draft = draft.copy(onlyDirect = it) }
            )
            SettingsDivider()
            FilterToggleRow(
                title = "優惠車次",
                checked = draft.onlyDiscounted,
                onCheckedChange = { draft = draft.copy(onlyDiscounted = it) }
            )
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun FilterToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = AppTypography.tileTitle.copy(
                fontSize = 15.5.sp,
                color = AppColors.textPrimary(isDark)
            )
        )
        AppSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
