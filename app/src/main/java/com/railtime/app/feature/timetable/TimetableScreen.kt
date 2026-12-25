package com.railtime.app.feature.timetable

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.railtime.app.core.designsystem.component.GlassIconButton
import com.railtime.app.core.designsystem.component.PremiumConfigHeader
import com.railtime.app.core.designsystem.component.RailSegmentSelector
import com.railtime.app.core.designsystem.picker.CalendarPickerSheet
import com.railtime.app.core.designsystem.picker.TimePickerSheet
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.feature.timetable.components.FareDetailSheet
import com.railtime.app.feature.timetable.components.FavoriteRoutesStrip
import com.railtime.app.feature.timetable.components.RouteSearchCard
import com.railtime.app.feature.timetable.components.StationPickerSheet
import com.railtime.app.feature.timetable.components.TrainCard
import com.railtime.app.feature.timetable.components.TrainStopsDrawer
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class ActiveSheet {
    NONE,
    ORIGIN_STATION,
    DESTINATION_STATION,
    DATE_PICKER,
    TIME_PICKER,
    FARE_DETAIL
}

@Composable
fun TimetableScreen(
    viewModel: TimetableViewModel,
    onNavigateToWidgetManager: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val state by viewModel.uiState.collectAsState()
    var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }
    val listState = rememberLazyListState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val updatedFormatter = remember {
        DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.of("Asia/Taipei"))
    }

    // Refresh clock immediately when returning to foreground
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshClock()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val headerItemCount = remember(state.availableOperators.size, state.favorites.isNotEmpty()) {
        3 + (if (state.availableOperators.size > 1) 1 else 0) + (if (state.favorites.isNotEmpty()) 1 else 0)
    }

    // Auto-scroll to next upcoming train with exact dynamic header offset
    LaunchedEffect(
        state.originStation?.id,
        state.destinationStation?.id,
        state.selectedDate,
        state.allServices.size
    ) {
        if (state.autoScrollToNextTrain && state.isToday && !state.hideDeparted && state.displayedServices.isNotEmpty()) {
            val targetIndex = state.nextUpcomingTrainIndex
            if (targetIndex > 0) {
                listState.animateScrollToItem(targetIndex + headerItemCount)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.background(isDark))
            .statusBarsPadding()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Header (Zero back button; right circular glass buttons for Widget Manager & Settings)
            item(key = "header") {
                PremiumConfigHeader(
                    title = "時刻表",
                    subtitle = "${state.selectedOperator.displayNameZh} · RAIL TIMETABLE",
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassIconButton(
                                icon = Icons.Rounded.Widgets,
                                contentDescription = "桌面小工具管理",
                                onClick = onNavigateToWidgetManager
                            )
                            GlassIconButton(
                                icon = Icons.Rounded.Settings,
                                contentDescription = "偏好設定",
                                onClick = onNavigateToSettings
                            )
                        }
                    }
                )
            }

            // 2. Operator Segment Selector (Auto-renders only when 2+ operators registered, e.g., Phase 6 TRA)
            if (state.availableOperators.size > 1) {
                item(key = "operator_selector") {
                    RailSegmentSelector(
                        items = state.availableOperators,
                        selectedIndex = state.availableOperators.indexOf(state.selectedOperator),
                        onItemSelected = { viewModel.selectOperator(state.availableOperators[it]) },
                        itemTitle = { it.displayNameZh },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // 3. Route Search Card
            item(key = "search_card") {
                RouteSearchCard(
                    origin = state.originStation,
                    destination = state.destinationStation,
                    selectedDate = state.selectedDate,
                    today = state.nowDateTime.toLocalDate(),
                    selectedTime = state.selectedTime,
                    useTimeFilter = state.useTimeFilter,
                    isFavorite = state.isCurrentRouteFavorite,
                    onOriginClick = { activeSheet = ActiveSheet.ORIGIN_STATION },
                    onDestinationClick = { activeSheet = ActiveSheet.DESTINATION_STATION },
                    onSwapClick = viewModel::swapStations,
                    onDateClick = { activeSheet = ActiveSheet.DATE_PICKER },
                    onQuickDateSelect = viewModel::selectDate,
                    onTimeClick = { activeSheet = ActiveSheet.TIME_PICKER },
                    onClearTimeFilter = viewModel::clearTimeFilter,
                    onToggleFavorite = viewModel::toggleCurrentFavorite
                )
            }

            // 4. Favorite Routes Strip
            if (state.favorites.isNotEmpty()) {
                item(key = "favorites") {
                    FavoriteRoutesStrip(
                        favorites = state.favorites,
                        currentOriginId = state.originStation?.id,
                        currentDestinationId = state.destinationStation?.id,
                        resolveStationName = viewModel::resolveStationName,
                        onSelect = viewModel::applyFavorite,
                        onRemove = viewModel::removeFavorite
                    )
                }
            }

            // 5. Fare Summary + Filters + Refresh row
            item(key = "controls") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Fare summary & refresh bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val standardFare = state.fares.firstOrNull { it.cabinName.contains("標準") }
                        val unreservedFare = state.fares.firstOrNull { it.cabinName.contains("自由") }

                        if (standardFare != null) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(AppColors.surface(isDark))
                                    .border(BorderStroke(1.dp, AppColors.border(isDark)), RoundedCornerShape(12.dp))
                                    .clickable { activeSheet = ActiveSheet.FARE_DETAIL }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ConfirmationNumber,
                                    contentDescription = null,
                                    tint = AppColors.thsrAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = buildString {
                                        append("標準 \$${standardFare.fullPrice}")
                                        if (unreservedFare != null) {
                                            append(" · 自由 \$${unreservedFare.fullPrice}")
                                        }
                                    },
                                    style = AppTypography.caption.copy(
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.Medium,
                                        color = AppColors.textPrimary(isDark)
                                    )
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.fetchedAt?.let { fetchedAt ->
                                Text(
                                    text = "${if (state.isFromCache) "快取 " else ""}${updatedFormatter.format(fetchedAt)}",
                                    style = AppTypography.caption.copy(
                                        fontSize = 11.sp,
                                        fontFeatureSettings = "tnum",
                                        color = AppColors.textMuted(isDark)
                                    )
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AppColors.surface(isDark))
                                    .border(BorderStroke(1.dp, AppColors.border(isDark)), RoundedCornerShape(10.dp))
                                    .clickable(enabled = !state.isRefreshing) { viewModel.refresh() },
                                contentAlignment = Alignment.Center
                            ) {
                                if (state.isRefreshing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = AppColors.thsrAccent
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "重新整理時刻表",
                                        tint = AppColors.textSecondary(isDark),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Filter chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.isToday && !state.useTimeFilter) {
                            FilterChipPill(
                                label = "隱藏已發車",
                                selected = state.hideDeparted,
                                onClick = viewModel::toggleHideDeparted
                            )
                        }
                        FilterChipPill(
                            label = "僅看直達",
                            selected = state.onlyDirect,
                            onClick = viewModel::toggleOnlyDirect
                        )
                        FilterChipPill(
                            label = "優惠車次",
                            selected = state.onlyDiscounted,
                            onClick = viewModel::toggleOnlyDiscounted
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        if (!state.isLoading) {
                            Text(
                                text = "共 ${state.displayedServices.size} 班",
                                style = AppTypography.caption.copy(
                                    fontFeatureSettings = "tnum",
                                    color = AppColors.textMuted(isDark)
                                )
                            )
                        }
                    }
                }
            }

            // 6. Content: Loading / Error / Empty / Train List
            when {
                state.isLoading -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(
                                    color = AppColors.thsrAccent,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "正在載入時刻表...",
                                    style = AppTypography.body.copy(color = AppColors.textSecondary(isDark))
                                )
                            }
                        }
                    }
                }

                state.errorMessage != null && state.allServices.isEmpty() -> {
                    item(key = "error") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "無法載入時刻表",
                                style = AppTypography.cardTitle.copy(color = AppColors.textPrimary(isDark))
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = state.errorMessage.orEmpty(),
                                style = AppTypography.caption.copy(color = AppColors.textSecondary(isDark))
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(AppColors.thsrAccent)
                                    .clickable { viewModel.refresh() }
                                    .padding(horizontal = 22.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "重新查詢",
                                    style = AppTypography.tileTitle.copy(color = Color.White)
                                )
                            }
                        }
                    }
                }

                state.displayedServices.isEmpty() -> {
                    item(key = "empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 48.dp),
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
                                text = "目前篩選條件下無符合班次",
                                style = AppTypography.cardTitle.copy(color = AppColors.textPrimary(isDark))
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "可嘗試關閉篩選條件或切換至明日查詢",
                                style = AppTypography.caption.copy(color = AppColors.textSecondary(isDark))
                            )
                        }
                    }
                }

                else -> {
                    items(
                        items = state.displayedServices,
                        key = { "${it.trainNumber}_${it.departureDateTime}" }
                    ) { train ->
                        TrainCard(
                            train = train,
                            nowDateTime = state.nowDateTime,
                            isToday = state.isToday,
                            onClick = { viewModel.openTrainStops(train) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }

        // Bottom Sheets (Zero centered modals!)
        when (activeSheet) {
            ActiveSheet.ORIGIN_STATION -> {
                StationPickerSheet(
                    title = "選擇出發站",
                    stations = state.stations,
                    selectedStation = state.originStation,
                    oppositeStation = state.destinationStation,
                    onSelect = viewModel::selectOrigin,
                    onDismiss = { activeSheet = ActiveSheet.NONE }
                )
            }

            ActiveSheet.DESTINATION_STATION -> {
                StationPickerSheet(
                    title = "選擇抵達站",
                    stations = state.stations,
                    selectedStation = state.destinationStation,
                    oppositeStation = state.originStation,
                    onSelect = viewModel::selectDestination,
                    onDismiss = { activeSheet = ActiveSheet.NONE }
                )
            }

            ActiveSheet.DATE_PICKER -> {
                CalendarPickerSheet(
                    initialDate = state.selectedDate,
                    today = state.nowDateTime.toLocalDate(),
                    onConfirm = {
                        viewModel.selectDate(it)
                        activeSheet = ActiveSheet.NONE
                    },
                    onDismiss = { activeSheet = ActiveSheet.NONE }
                )
            }

            ActiveSheet.TIME_PICKER -> {
                TimePickerSheet(
                    initialTime = state.selectedTime,
                    nowTime = state.nowDateTime.toLocalTime().withSecond(0).withNano(0),
                    onConfirm = {
                        viewModel.selectTimeFilter(it)
                        activeSheet = ActiveSheet.NONE
                    },
                    onDismiss = { activeSheet = ActiveSheet.NONE }
                )
            }

            ActiveSheet.FARE_DETAIL -> {
                FareDetailSheet(
                    originName = state.originStation?.nameZh.orEmpty(),
                    destinationName = state.destinationStation?.nameZh.orEmpty(),
                    fares = state.fares,
                    onDismiss = { activeSheet = ActiveSheet.NONE }
                )
            }

            ActiveSheet.NONE -> Unit
        }

        // Train Stops Adjustable Drawer
        state.selectedTrainForStops?.let { selectedTrain ->
            TrainStopsDrawer(
                train = selectedTrain,
                fares = state.fares,
                showNonStopDefault = state.showNonStopStationsByDefault,
                onPinWidgetClick = {
                    viewModel.dismissTrainStops()
                    onNavigateToWidgetManager()
                },
                onDismiss = viewModel::dismissTrainStops
            )
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(11.dp)

    Box(
        modifier = Modifier
            .clip(shape)
            .background(
                if (selected) AppColors.thsrAccent.copy(alpha = 0.16f)
                else AppColors.surface(isDark)
            )
            .border(
                BorderStroke(
                    1.dp,
                    if (selected) AppColors.thsrAccent.copy(alpha = 0.45f) else AppColors.border(isDark)
                ),
                shape
            )
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = AppTypography.caption.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) AppColors.thsrAccent else AppColors.textSecondary(isDark)
            )
        )
    }
}
