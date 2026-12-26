package com.railtime.app.feature.result

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.railtime.app.core.designsystem.component.SettingsDivider
import com.railtime.app.core.designsystem.sheet.RailFixedSheet
import com.railtime.app.core.designsystem.sheet.RailSheetHandle
import com.railtime.app.core.designsystem.sheet.RailSheetHeader
import com.railtime.app.core.designsystem.sheet.SheetHeaderAction
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalAccentColor
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.core.designsystem.theme.TransitUiMeta
import com.railtime.app.domain.provider.FilterOptionSpec
import com.railtime.app.domain.provider.TransitFilterCriteria
import com.railtime.app.feature.result.components.FloatingRefreshButton
import com.railtime.app.feature.result.components.TimetableResultHeader
import com.railtime.app.feature.timetable.components.FareDetailSheet
import com.railtime.app.feature.timetable.components.TrainCard
import com.railtime.app.feature.timetable.components.TrainStopsDrawer
import com.railtime.app.feature.timetable.components.rememberTrainCardStyleSet
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter

private val HEADER_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MM/dd")
private val HEADER_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private enum class ResultSheet {
    NONE,
    FILTER,
    FARE
}

@Composable
fun TimetableResultScreen(
    viewModel: TimetableResultViewModel,
    onNavigateToTdxConfig: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val state by viewModel.uiState.collectAsState()
    var activeSheet by remember { mutableStateOf(ResultSheet.NONE) }
    val accentColor = TransitUiMeta.accentColorOf(state.operator)
    val cardStyles = rememberTrainCardStyleSet(isDark, accentColor)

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

    val subtitleText = remember(state.serviceDate, state.startTime) {
        buildString {
            append("${state.serviceDate.format(HEADER_DATE_FORMATTER)} ($weekdayText)")
            state.startTime?.let { append(" · ${it.format(HEADER_TIME_FORMATTER)} 起") }
        }
    }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    CompositionLocalProvider(LocalAccentColor provides accentColor) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.background(isDark))
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TimetableResultHeader(
                routeTitle = "${state.origin.nameZh} → ${state.destination.nameZh}",
                subtitle = subtitleText,
                accentColor = accentColor,
                isFavorite = state.isFavorite,
                hasActiveFilter = state.hasActiveFilterIndicator,
                hasFilterSpecs = state.filterSpecs.isNotEmpty(),
                displayFare = state.displayFare,
                onToggleFavorite = viewModel::toggleFavorite,
                onOpenFilter = { activeSheet = ResultSheet.FILTER },
                onOpenFareDetail = { activeSheet = ResultSheet.FARE }
            )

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
                                color = accentColor,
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
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (state.needsCredentialsSetup) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(accentColor)
                                            .clickable { onNavigateToTdxConfig() }
                                            .padding(horizontal = 20.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = "前往設定 TDX 憑證",
                                            style = AppTypography.tileTitle.copy(color = Color.White)
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (state.needsCredentialsSetup) AppColors.surfaceElevated(isDark)
                                            else accentColor
                                        )
                                        .clickable { viewModel.retry() }
                                        .padding(horizontal = 22.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "重試",
                                        style = AppTypography.tileTitle.copy(
                                            color = if (state.needsCredentialsSetup) AppColors.textPrimary(isDark) else Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }

                    state.displayItems.isEmpty() -> {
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
                        key(state.autoScrollTriggerId) {
                            val initialIndex = (state.initialScrollIndex ?: 0)
                                .coerceIn(0, (state.displayItems.size - 1).coerceAtLeast(0))
                            val listState = rememberLazyListState(
                                initialFirstVisibleItemIndex = initialIndex
                            )
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 8.dp,
                                    bottom = navBottom + 88.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(
                                    items = state.displayItems,
                                    key = { it.key },
                                    contentType = { "train_card" }
                                ) { item ->
                                    TrainCard(
                                        model = item,
                                        styles = cardStyles,
                                        onClick = { viewModel.openTrainStops(item.source) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!state.isLoading && state.errorMessage == null) {
            FloatingRefreshButton(
                isRefreshing = state.isRefreshing,
                accentColor = accentColor,
                onClick = viewModel::refresh,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp)
            )
        }

        when (activeSheet) {
            ResultSheet.FILTER -> {
                TimetableFilterSheet(
                    specs = state.filterSpecs,
                    initialCriteria = state.filterCriteria,
                    defaultCriteria = state.defaultFilterCriteria,
                    accentColor = accentColor,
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
                    accentColor = accentColor,
                    onDismiss = { activeSheet = ResultSheet.NONE }
                )
            }

            ResultSheet.NONE -> Unit
        }

        state.selectedTrainDetail?.let { detail ->
            TrainStopsDrawer(
                detail = detail,
                showNonStopping = state.supportsNonStopStations && state.showNonStopStations,
                isLoadingStops = state.isLoadingTrainDetail,
                accentColor = accentColor,
                onDismiss = viewModel::dismissTrainStops
            )
        }
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimetableFilterSheet(
    specs: List<FilterOptionSpec>,
    initialCriteria: TransitFilterCriteria,
    defaultCriteria: TransitFilterCriteria,
    accentColor: Color,
    onConfirm: (TransitFilterCriteria) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    var draft by remember(initialCriteria) { mutableStateOf(initialCriteria) }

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
                        onClick = { draft = defaultCriteria }
                    ),
                    onConfirm = { onConfirm(draft) },
                    confirmColor = accentColor
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            specs.forEachIndexed { index, spec ->
                if (index > 0) {
                    SettingsDivider()
                }
                when (spec) {
                    is FilterOptionSpec.Toggle -> {
                        val checked = draft.toggleValue(spec.id, spec.defaultValue)
                        FilterToggleRow(
                            title = spec.label,
                            checked = checked,
                            onCheckedChange = { newVal ->
                                draft = draft.copy(toggles = draft.toggles + (spec.id to newVal))
                            }
                        )
                    }

                    is FilterOptionSpec.MultiChoice -> {
                        val selected = draft.selectedChoices(spec.id)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 14.dp)
                        ) {
                            Text(
                                text = spec.label,
                                style = AppTypography.tileTitle.copy(
                                    fontSize = 15.5.sp,
                                    color = AppColors.textPrimary(isDark)
                                )
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                spec.choices.forEach { choice ->
                                    val isSelected = choice.id in selected
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isSelected) {
                                            accentColor.copy(alpha = if (isDark) 0.22f else 0.14f)
                                        } else {
                                            AppColors.surfaceElevated(isDark)
                                        },
                                        border = if (isSelected) BorderStroke(1.dp, accentColor) else null,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                val updated = if (isSelected) {
                                                    selected - choice.id
                                                } else {
                                                    selected + choice.id
                                                }
                                                draft = draft.copy(
                                                    multiChoices = draft.multiChoices + (spec.id to updated)
                                                )
                                            }
                                    ) {
                                        Text(
                                            text = choice.label,
                                            style = AppTypography.badge.copy(
                                                fontSize = 13.sp,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (isSelected) accentColor else AppColors.textSecondary(isDark)
                                            ),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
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
