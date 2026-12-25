package com.railtime.app.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.railtime.app.core.designsystem.component.GlassIconButton
import com.railtime.app.core.designsystem.component.PremiumConfigHeader
import com.railtime.app.core.designsystem.component.RailSegmentSelector
import com.railtime.app.core.designsystem.navigation.AppRoute
import com.railtime.app.core.designsystem.picker.CalendarPickerSheet
import com.railtime.app.core.designsystem.picker.TimePickerSheet
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.feature.search.components.FavoriteRoutesSection
import com.railtime.app.feature.search.components.RouteSearchCard
import com.railtime.app.feature.timetable.components.StationPickerSheet
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter

private enum class SearchSheet {
    NONE,
    ORIGIN,
    DESTINATION,
    DATE,
    TIME
}

/**
 * 極簡專注的時刻表查詢主頁：
 * 僅組裝 [RouteSearchCard]、[FavoriteRoutesSection] 與底部選擇抽屜。
 */
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onNavigateToResult: (AppRoute.TimetableResult) -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val state by viewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    var activeSheet by remember { mutableStateOf(SearchSheet.NONE) }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("MM/dd") }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val weekdayText = remember(state.selectedDate) {
        when (state.selectedDate.dayOfWeek) {
            DayOfWeek.MONDAY -> "一"
            DayOfWeek.TUESDAY -> "二"
            DayOfWeek.WEDNESDAY -> "三"
            DayOfWeek.THURSDAY -> "四"
            DayOfWeek.FRIDAY -> "五"
            DayOfWeek.SATURDAY -> "六"
            DayOfWeek.SUNDAY -> "日"
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshToday()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.background(isDark))
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 36.dp)
        ) {
            PremiumConfigHeader(
                title = "時刻表",
                subtitle = state.selectedOperator.displayNameZh,
                trailing = {
                    GlassIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "設定",
                        onClick = onNavigateToSettings
                    )
                }
            )

            if (state.availableOperators.size > 1) {
                RailSegmentSelector(
                    items = state.availableOperators,
                    selectedIndex = state.availableOperators.indexOf(state.selectedOperator),
                    onItemSelected = { viewModel.selectOperator(state.availableOperators[it]) },
                    itemTitle = { it.displayNameZh },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            RouteSearchCard(
                originStation = state.originStation,
                destinationStation = state.destinationStation,
                dateText = "${state.selectedDate.format(dateFormatter)} ($weekdayText)",
                timeText = state.selectedTime?.let { "${it.format(timeFormatter)} 起" },
                onOriginClick = { activeSheet = SearchSheet.ORIGIN },
                onDestinationClick = { activeSheet = SearchSheet.DESTINATION },
                onSwapStations = viewModel::swapStations,
                onDateClick = { activeSheet = SearchSheet.DATE },
                onTimeClick = { activeSheet = SearchSheet.TIME },
                onClearTime = viewModel::clearTime,
                onSearchClick = { onNavigateToResult(viewModel.buildSearchRoute()) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            FavoriteRoutesSection(
                favorites = state.favorites,
                activeOriginId = state.originStation.id,
                activeDestinationId = state.destinationStation.id,
                resolveStationName = viewModel::resolveStationName,
                onFavoriteClick = viewModel::applyFavorite,
                onRemoveClick = viewModel::removeFavorite
            )
        }

        when (activeSheet) {
            SearchSheet.ORIGIN -> {
                StationPickerSheet(
                    title = "選擇出發站",
                    stations = state.stations,
                    selectedStation = state.originStation,
                    oppositeStation = state.destinationStation,
                    onSelect = viewModel::selectOrigin,
                    onDismiss = { activeSheet = SearchSheet.NONE }
                )
            }

            SearchSheet.DESTINATION -> {
                StationPickerSheet(
                    title = "選擇抵達站",
                    stations = state.stations,
                    selectedStation = state.destinationStation,
                    oppositeStation = state.originStation,
                    onSelect = viewModel::selectDestination,
                    onDismiss = { activeSheet = SearchSheet.NONE }
                )
            }

            SearchSheet.DATE -> {
                CalendarPickerSheet(
                    initialDate = state.selectedDate,
                    today = state.today,
                    onConfirm = {
                        viewModel.selectDate(it)
                        activeSheet = SearchSheet.NONE
                    },
                    onDismiss = { activeSheet = SearchSheet.NONE }
                )
            }

            SearchSheet.TIME -> {
                TimePickerSheet(
                    initialTime = state.selectedTime ?: viewModel.nowTime(),
                    nowTime = viewModel.nowTime(),
                    onConfirm = {
                        viewModel.selectTime(it)
                        activeSheet = SearchSheet.NONE
                    },
                    onDismiss = { activeSheet = SearchSheet.NONE }
                )
            }

            SearchSheet.NONE -> Unit
        }
    }
}
