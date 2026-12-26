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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.railtime.app.core.designsystem.component.FloatingTransitNavBar
import com.railtime.app.core.designsystem.component.GlassIconButton
import com.railtime.app.core.designsystem.component.PremiumConfigHeader
import com.railtime.app.core.designsystem.navigation.AppRoute
import com.railtime.app.core.designsystem.picker.CalendarPickerSheet
import com.railtime.app.core.designsystem.picker.TimePickerSheet
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.core.designsystem.theme.TransitUiMeta
import com.railtime.app.feature.search.components.FavoriteRoutesSection
import com.railtime.app.feature.search.components.RouteSearchCard
import com.railtime.app.feature.search.components.SearchHistorySection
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
 * - 組裝 [RouteSearchCard]、[SearchHistorySection]、[FavoriteRoutesSection]。
 * - 底部搭載 [FloatingTransitNavBar]（對齊 EquityTracker 懸浮膠囊風格），於多運具註冊後自動浮現切換。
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
    val accentColor = TransitUiMeta.accentColorOf(state.selectedOperator)
    val hasFloatingNav = state.availableOperators.size > 1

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
                .padding(bottom = if (hasFloatingNav) 108.dp else 36.dp)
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

            Spacer(modifier = Modifier.height(6.dp))

            RouteSearchCard(
                originStation = state.originStation,
                destinationStation = state.destinationStation,
                dateText = "${state.selectedDate.format(dateFormatter)} ($weekdayText)",
                timeText = state.selectedTime?.let { "${it.format(timeFormatter)} 起" },
                accentColor = accentColor,
                onOriginClick = { activeSheet = SearchSheet.ORIGIN },
                onDestinationClick = { activeSheet = SearchSheet.DESTINATION },
                onSwapStations = viewModel::swapStations,
                onDateClick = { activeSheet = SearchSheet.DATE },
                onTimeClick = { activeSheet = SearchSheet.TIME },
                onClearTime = viewModel::clearTime,
                onSearchClick = { onNavigateToResult(viewModel.buildSearchRoute()) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            SearchHistorySection(
                history = state.searchHistory,
                accentColor = accentColor,
                resolveStationName = viewModel::resolveStationName,
                onHistoryClick = viewModel::applyHistory,
                onClearAll = viewModel::clearSearchHistory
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

        FloatingTransitNavBar(
            operators = state.availableOperators,
            selectedOperator = state.selectedOperator,
            onSelectOperator = viewModel::selectOperator,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )

        when (activeSheet) {
            SearchSheet.ORIGIN -> {
                StationPickerSheet(
                    title = "選擇出發站",
                    style = state.stationPickerStyle,
                    stations = state.stations,
                    selectedStation = state.originStation,
                    oppositeStation = state.destinationStation,
                    accentColor = accentColor,
                    onSelect = viewModel::selectOrigin,
                    onDismiss = { activeSheet = SearchSheet.NONE }
                )
            }

            SearchSheet.DESTINATION -> {
                StationPickerSheet(
                    title = "選擇抵達站",
                    style = state.stationPickerStyle,
                    stations = state.stations,
                    selectedStation = state.destinationStation,
                    oppositeStation = state.originStation,
                    accentColor = accentColor,
                    onSelect = viewModel::selectDestination,
                    onDismiss = { activeSheet = SearchSheet.NONE }
                )
            }

            SearchSheet.DATE -> {
                CalendarPickerSheet(
                    initialDate = state.selectedDate,
                    today = state.today,
                    maxDaysAhead = state.maxAdvanceDays,
                    accentColor = accentColor,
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
