package com.railtime.app.feature.result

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.railtime.app.core.designsystem.component.AppSwitch
import com.railtime.app.core.designsystem.component.GlassIconButton
import com.railtime.app.core.designsystem.component.PremiumConfigHeader
import com.railtime.app.core.designsystem.component.SettingsDivider
import com.railtime.app.core.designsystem.sheet.RailFixedSheet
import com.railtime.app.core.designsystem.sheet.RailSheetHandle
import com.railtime.app.core.designsystem.sheet.RailSheetHeader
import com.railtime.app.core.designsystem.sheet.SheetHeaderAction
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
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
 * 獨立班次查詢結果頁（右滑返回搜尋主頁、無返回鍵、無行內篩選標籤、無刷新按鈕與時間戳）。
 */
@Composable
fun TimetableResultScreen(
    viewModel: TimetableResultViewModel,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val state by viewModel.uiState.collectAsState()
    var activeSheet by remember { mutableStateOf(ResultSheet.NONE) }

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

    val subtitleText = buildString {
        append("${state.serviceDate.format(dateFormatter)} ($weekdayText)")
        state.startTime?.let { append(" · ${it.format(timeFormatter)} 起") }
        if (!state.isLoading && state.errorMessage == null) {
            append(" · ${state.displayedServices.size} 班")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.background(isDark))
            .statusBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Header: Route Title + Favorite & Filter buttons
            item(key = "header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PremiumConfigHeader(
                        title = "${state.origin.nameZh} → ${state.destination.nameZh}",
                        subtitle = subtitleText,
                        trailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassIconButton(
                                    icon = if (state.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "收藏路線",
                                    tint = if (state.isFavorite) AppColors.danger else null,
                                    onClick = viewModel::toggleFavorite
                                )
                                Box {
                                    GlassIconButton(
                                        icon = Icons.Rounded.Tune,
                                        contentDescription = "篩選",
                                        tint = if (state.hasActiveFilterIndicator) AppColors.thsrAccent else null,
                                        onClick = { activeSheet = ResultSheet.FILTER }
                                    )
                                    if (state.hasActiveFilterIndicator) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 2.dp, end = 2.dp)
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(AppColors.thsrAccent)
                                        )
                                    }
                                }
                            }
                        }
                    )

                    // Single Source of Truth Fare Tag (chosen cabin from Settings; tap for full breakdown)
                    state.preferredFare?.let { fare ->
                        Row(
                            modifier = Modifier
                                .padding(start = 24.dp, bottom = 6.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AppColors.surface(isDark))
                                .border(BorderStroke(1.dp, AppColors.border(isDark)), RoundedCornerShape(10.dp))
                                .clickable { activeSheet = ResultSheet.FARE }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ConfirmationNumber,
                                contentDescription = null,
                                tint = AppColors.thsrAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${fare.cabin.shortName} \$${fare.fullPrice}",
                                style = AppTypography.caption.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                    color = AppColors.textPrimary(isDark)
                                )
                            )
                        }
                    }
                }
            }

            // 2. Content: Loading / Error / Empty / Minimal Train Cards
            when {
                state.isLoading -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 80.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = AppColors.thsrAccent,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                state.errorMessage != null -> {
                    item(key = "error") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 64.dp),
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
                }

                state.displayedServices.isEmpty() -> {
                    item(key = "empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 64.dp),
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
                }

                else -> {
                    items(
                        items = state.displayedServices,
                        key = { "${it.trainNumber}_${it.departureDateTime}" }
                    ) { train ->
                        TrainCard(
                            train = train,
                            isDeparted = state.isToday && train.departureDateTime.isBefore(state.querySnapshotNow),
                            onClick = { viewModel.openTrainStops(train) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }

        // Filter Bottom Sheet (Zero inline tags!)
        when (activeSheet) {
            ResultSheet.FILTER -> {
                TimetableFilterSheet(
                    initialFilter = state.filter,
                    showHideDepartedOption = state.isToday && state.startTime == null,
                    defaultHideDeparted = state.defaultHideDeparted,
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
                    fares = state.fares,
                    onDismiss = { activeSheet = ResultSheet.NONE }
                )
            }

            ResultSheet.NONE -> Unit
        }

        // Pure Train Stops Adjustable Drawer (obeys global setting, zero switches inside)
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
    defaultHideDeparted: Boolean,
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
                            draft = TimetableFilterState(
                                hideDeparted = defaultHideDeparted,
                                onlyDirect = false,
                                onlyDiscounted = false
                            )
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
