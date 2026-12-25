package com.railtime.app.feature.widgetmanager

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.railtime.app.core.designsystem.component.AppSwitch
import com.railtime.app.core.designsystem.component.GlassIconButton
import com.railtime.app.core.designsystem.component.PremiumConfigHeader
import com.railtime.app.core.designsystem.component.RailSegmentSelector
import com.railtime.app.core.designsystem.sheet.RailFixedSheet
import com.railtime.app.core.designsystem.sheet.RailSheetHandle
import com.railtime.app.core.designsystem.sheet.RailSheetHeader
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.feature.timetable.components.StationPickerSheet
import com.railtime.app.widget.WidgetStationButton
import com.railtime.app.widget.WidgetThemePickerSheet

@Composable
fun WidgetManagerScreen(
    viewModel: WidgetManagerViewModel,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val state by viewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.reconcileActiveWidgets()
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                PremiumConfigHeader(
                    title = "桌面小工具",
                    subtitle = "MULTI-INSTANCE WIDGET HUB",
                    trailing = {
                        if (state.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = AppColors.thsrAccent
                            )
                        } else {
                            GlassIconButton(
                                icon = Icons.Rounded.Refresh,
                                contentDescription = "立即同步所有小工具",
                                onClick = viewModel::syncAllWidgets
                            )
                        }
                    }
                )
            }

            // Explanation banner card
            item(key = "guide") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = AppColors.thsrAccent.copy(alpha = if (isDark) 0.14f else 0.08f),
                    border = BorderStroke(1.dp, AppColors.thsrAccent.copy(alpha = 0.25f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "支援同時擺放多個獨立小工具",
                            style = AppTypography.cardTitle.copy(color = AppColors.thsrAccent)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "每一組小工具皆擁有獨立的起訖站、外觀風格與顯示班次數，並可直接在桌面一鍵反轉方向（⇄）。右滑可返回主頁。",
                            style = AppTypography.caption.copy(
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                color = AppColors.textSecondary(isDark)
                            )
                        )
                    }
                }
            }

            if (state.configs.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = null,
                            tint = AppColors.textMuted(isDark),
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "尚未建立桌面小工具",
                            style = AppTypography.cardTitle.copy(color = AppColors.textPrimary(isDark))
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "點擊下方「新增至桌面」或於桌面長按新增 RailTime 小工具，即可同時監控多段行程班次。",
                            style = AppTypography.caption.copy(
                                color = AppColors.textSecondary(isDark),
                                lineHeight = 18.sp
                            )
                        )
                    }
                }
            } else {
                items(state.configs, key = { it.appWidgetId }) { config ->
                    val originName = viewModel.resolveStation(config.originStationId)?.nameZh
                        ?: config.originStationId.stationCode
                    val destName = viewModel.resolveStation(config.destinationStationId)?.nameZh
                        ?: config.destinationStationId.stationCode

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { viewModel.startEditing(config) },
                        shape = RoundedCornerShape(18.dp),
                        color = AppColors.surface(isDark),
                        border = BorderStroke(1.dp, AppColors.border(isDark))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(AppColors.thsrAccent.copy(alpha = 0.14f))
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = config.operator.shortNameZh,
                                            style = AppTypography.badge.copy(color = AppColors.thsrAccent)
                                        )
                                    }
                                    Text(
                                        text = "$originName → $destName",
                                        style = AppTypography.cardTitle.copy(color = AppColors.textPrimary(isDark))
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "ID #${config.appWidgetId} · 顯示 ${config.displayCount} 班 · ${config.themeStyle.displayName}",
                                    style = AppTypography.caption.copy(
                                        fontFeatureSettings = "tnum",
                                        color = AppColors.textSecondary(isDark)
                                    )
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(AppColors.surfaceElevated(isDark))
                                    .clickable { viewModel.swapWidgetDirection(config.appWidgetId) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = "反轉小工具方向",
                                    tint = AppColors.thsrAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Pin New Widget CTA
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(AppColors.thsrAccent)
                    .clickable { viewModel.requestPinNewWidget() }
                    .padding(vertical = 15.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "新增桌面小工具",
                    style = AppTypography.cardTitle.copy(color = Color.White)
                )
            }
        }

        // Edit existing widget bottom sheet (Zero centered modal!)
        state.editingConfig?.let { editing ->
            WidgetEditBottomSheet(
                initialConfig = editing,
                viewModel = viewModel,
                onConfirm = viewModel::saveEditedConfig,
                onDismiss = viewModel::dismissEditing
            )
        }
    }
}

private enum class EditSubSheet { NONE, ORIGIN, DESTINATION, THEME }

@Composable
private fun WidgetEditBottomSheet(
    initialConfig: WidgetConfig,
    viewModel: WidgetManagerViewModel,
    onConfirm: (WidgetConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val stations = remember(initialConfig.operator) { viewModel.getStations(initialConfig.operator) }
    var origin by remember(initialConfig) {
        mutableStateOf(viewModel.resolveStation(initialConfig.originStationId) ?: stations.first())
    }
    var destination by remember(initialConfig) {
        mutableStateOf(viewModel.resolveStation(initialConfig.destinationStationId) ?: stations.last())
    }
    var displayCount by remember(initialConfig) { mutableIntStateOf(initialConfig.displayCount) }
    var themeStyle by remember(initialConfig) { mutableStateOf(initialConfig.themeStyle) }
    var showNonReserved by remember(initialConfig) { mutableStateOf(initialConfig.showNonReservedCar) }
    var subSheet by remember { mutableStateOf(EditSubSheet.NONE) }

    Box(modifier = Modifier.fillMaxSize()) {
        RailFixedSheet(
            onDismissRequest = onDismiss,
            headerContent = { dragModifier ->
                Column(modifier = Modifier.fillMaxWidth().then(dragModifier)) {
                    RailSheetHandle()
                    RailSheetHeader(
                        title = "編輯小工具 #${initialConfig.appWidgetId}",
                        onConfirm = {
                            onConfirm(
                                initialConfig.copy(
                                    originStationId = origin.id,
                                    destinationStationId = destination.id,
                                    displayCount = displayCount,
                                    themeStyle = themeStyle,
                                    showNonReservedCar = showNonReserved
                                )
                            )
                        },
                        confirmColor = AppColors.thsrAccent
                    )
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WidgetStationButton(
                        label = "出發站",
                        station = origin,
                        onClick = { subSheet = EditSubSheet.ORIGIN },
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 10.dp)
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(AppColors.thsrAccent.copy(alpha = 0.16f))
                            .clickable {
                                val tmp = origin
                                origin = destination
                                destination = tmp
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "互換",
                            tint = AppColors.thsrAccent
                        )
                    }
                    WidgetStationButton(
                        label = "抵達站",
                        station = destination,
                        onClick = { subSheet = EditSubSheet.DESTINATION },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Count selector
                Column {
                    Text(
                        text = "顯示班次數",
                        style = AppTypography.caption.copy(color = AppColors.textSecondary(isDark))
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val countOptions = listOf(2, 3, 4, 5)
                    RailSegmentSelector(
                        items = countOptions,
                        selectedIndex = countOptions.indexOf(displayCount).coerceAtLeast(0),
                        onItemSelected = { displayCount = countOptions[it] },
                        itemTitle = { "$it 班" }
                    )
                }

                // Theme picker row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(AppColors.surfaceElevated(isDark))
                        .clickable { subSheet = EditSubSheet.THEME }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = AppColors.thsrAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "外觀風格",
                            style = AppTypography.tileTitle.copy(color = AppColors.textPrimary(isDark))
                        )
                    }
                    Text(
                        text = themeStyle.displayName,
                        style = AppTypography.body.copy(
                            color = AppColors.thsrAccent,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }

                // Show non-reserved toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "顯示自由座車廂資訊",
                        style = AppTypography.tileTitle.copy(color = AppColors.textPrimary(isDark))
                    )
                    AppSwitch(
                        checked = showNonReserved,
                        onCheckedChange = { showNonReserved = it }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        when (subSheet) {
            EditSubSheet.ORIGIN -> {
                StationPickerSheet(
                    title = "選擇出發站",
                    stations = stations,
                    selectedStation = origin,
                    oppositeStation = destination,
                    onSelect = { selected ->
                        if (selected.id == destination.id) destination = origin
                        origin = selected
                    },
                    onDismiss = { subSheet = EditSubSheet.NONE }
                )
            }

            EditSubSheet.DESTINATION -> {
                StationPickerSheet(
                    title = "選擇抵達站",
                    stations = stations,
                    selectedStation = destination,
                    oppositeStation = origin,
                    onSelect = { selected ->
                        if (selected.id == origin.id) origin = destination
                        destination = selected
                    },
                    onDismiss = { subSheet = EditSubSheet.NONE }
                )
            }

            EditSubSheet.THEME -> {
                WidgetThemePickerSheet(
                    selected = themeStyle,
                    onSelect = {
                        themeStyle = it
                        subSheet = EditSubSheet.NONE
                    },
                    onDismiss = { subSheet = EditSubSheet.NONE }
                )
            }

            EditSubSheet.NONE -> Unit
        }
    }
}
