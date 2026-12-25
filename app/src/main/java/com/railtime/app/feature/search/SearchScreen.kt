package com.railtime.app.feature.search

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.domain.model.Station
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
 * 僅呈現搜尋卡片與常用路線，點擊「查詢班次」推入獨立的班次結果頁（右滑返回）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onNavigateToResult: (AppRoute.TimetableResult) -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val state by viewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    var activeSheet by remember { mutableStateOf(SearchSheet.NONE) }
    var swapTurns by remember { mutableIntStateOf(0) }
    val swapRotation by animateFloatAsState(
        targetValue = swapTurns * 180f,
        animationSpec = tween(durationMillis = 280),
        label = "swapRotation"
    )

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
            // Top Header: ONLY Settings button on right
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

            // Operator switcher (auto-visible when TRA is added in Phase 6)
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

            // Main Search Card (Clean, airy, zero shortcut clutter)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .shadow(
                        elevation = if (isDark) 6.dp else 12.dp,
                        shape = RoundedCornerShape(24.dp),
                        spotColor = if (isDark) Color.Black.copy(alpha = 0.42f) else Color.Black.copy(alpha = 0.10f)
                    ),
                shape = RoundedCornerShape(24.dp),
                color = AppColors.surface(isDark),
                border = BorderStroke(1.dp, AppColors.border(isDark))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    // Origin <-> Destination
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SearchStationCell(
                            label = "出發站",
                            station = state.originStation,
                            alignment = Alignment.Start,
                            onClick = { activeSheet = SearchSheet.ORIGIN },
                            modifier = Modifier.weight(1f)
                        )

                        Box(
                            modifier = Modifier
                                .padding(horizontal = 10.dp)
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(AppColors.thsrAccent.copy(alpha = if (isDark) 0.18f else 0.12f))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    swapTurns++
                                    viewModel.swapStations()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "互換起訖站",
                                tint = AppColors.thsrAccent,
                                modifier = Modifier
                                    .size(22.dp)
                                    .rotate(swapRotation)
                            )
                        }

                        SearchStationCell(
                            label = "抵達站",
                            station = state.destinationStation,
                            alignment = Alignment.End,
                            onClick = { activeSheet = SearchSheet.DESTINATION },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Date + Time Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(AppColors.surfaceElevated(isDark))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeSheet = SearchSheet.DATE
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                tint = AppColors.thsrAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${state.selectedDate.format(dateFormatter)} ($weekdayText)",
                                style = AppTypography.body.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                    color = AppColors.textPrimary(isDark)
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val hasTime = state.selectedTime != null
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (hasTime) AppColors.thsrAccent.copy(alpha = 0.14f)
                                    else AppColors.surfaceElevated(isDark)
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeSheet = SearchSheet.TIME
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = if (hasTime) AppColors.thsrAccent else AppColors.textSecondary(isDark),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = state.selectedTime?.let { "${it.format(timeFormatter)} 起" } ?: "不限時間",
                                modifier = Modifier.weight(1f),
                                style = AppTypography.body.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                    color = if (hasTime) AppColors.thsrAccent else AppColors.textPrimary(isDark)
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (hasTime) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "清除時間",
                                    tint = AppColors.thsrAccent,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { viewModel.clearTime() }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Primary Search CTA
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(AppColors.thsrAccent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onNavigateToResult(viewModel.buildSearchRoute())
                            }
                            .padding(vertical = 15.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "查詢班次",
                            style = AppTypography.cardTitle.copy(color = Color.White)
                        )
                    }
                }
            }

            // Favorite Routes Section (only when user has saved routes)
            if (state.favorites.isNotEmpty()) {
                Spacer(modifier = Modifier.height(26.dp))
                Text(
                    text = "常用路線",
                    style = AppTypography.sectionHeader.copy(
                        color = if (isDark) Color.White.copy(alpha = 0.54f) else Color(0xFF64748B)
                    ),
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 6.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.favorites.forEach { fav ->
                        val originName = viewModel.resolveStationName(fav.originStationId)
                        val destName = viewModel.resolveStationName(fav.destinationStationId)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(AppColors.surface(isDark))
                                .border(BorderStroke(1.dp, AppColors.border(isDark)), RoundedCornerShape(14.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onNavigateToResult(viewModel.buildFavoriteRoute(fav))
                                }
                                .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$originName → $destName",
                                style = AppTypography.tileTitle.copy(
                                    fontSize = 14.sp,
                                    color = AppColors.textPrimary(isDark)
                                )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "移除",
                                tint = AppColors.textMuted(isDark),
                                modifier = Modifier
                                    .size(15.dp)
                                    .clickable { viewModel.removeFavorite(fav) }
                            )
                        }
                    }
                }
            }
        }

        // Bottom Sheets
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

@Composable
private fun SearchStationCell(
    label: String,
    station: Station,
    alignment: Alignment.Horizontal,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.surfaceElevated(isDark))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalAlignment = alignment
    ) {
        Text(
            text = label,
            style = AppTypography.caption.copy(color = AppColors.textMuted(isDark))
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = station.nameZh,
            style = AppTypography.stationLarge.copy(color = AppColors.textPrimary(isDark))
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "${station.stationNo} · ${station.nameEn}",
            style = AppTypography.caption.copy(
                fontSize = 11.sp,
                fontFeatureSettings = "tnum",
                color = AppColors.textSecondary(isDark)
            )
        )
    }
}
