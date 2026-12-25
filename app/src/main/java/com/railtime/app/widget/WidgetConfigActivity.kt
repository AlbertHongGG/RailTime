package com.railtime.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import com.railtime.app.core.designsystem.component.AppSwitch
import com.railtime.app.core.designsystem.component.PremiumConfigHeader
import com.railtime.app.core.designsystem.component.RailSegmentSelector
import com.railtime.app.core.designsystem.component.SettingsDivider
import com.railtime.app.core.designsystem.component.SettingsSection
import com.railtime.app.core.designsystem.component.SettingsTile
import com.railtime.app.core.designsystem.notification.GlobalNotificationOverlay
import com.railtime.app.core.designsystem.notification.LocalNotificationController
import com.railtime.app.core.designsystem.sheet.RailFixedSheet
import com.railtime.app.core.designsystem.sheet.RailSheetHandle
import com.railtime.app.core.designsystem.sheet.RailSheetHeader
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.core.designsystem.theme.RailTimeTheme
import com.railtime.app.core.designsystem.theme.ThemePreference
import com.railtime.app.core.di.requireAppGraph
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.WidgetThemeStyle
import com.railtime.app.feature.timetable.components.StationPickerSheet

/**
 * Android 原生桌面小工具新增／長按重新設定頁（零冗長說明文字）。
 */
class WidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    private val viewModel: WidgetConfigViewModel by viewModels {
        requireAppGraph().widgetConfigViewModelFactory(appWidgetId)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setResult(Activity.RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val graph = requireAppGraph()
        val prefsRepo = graph.userPreferencesRepository

        setContent {
            val prefs by prefsRepo.preferences.collectAsState(initial = null)
            val state by viewModel.uiState.collectAsState()

            LaunchedEffect(state.isSaved) {
                if (state.isSaved) {
                    val resultIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    setResult(Activity.RESULT_OK, resultIntent)
                    finish()
                }
            }

            RailTimeTheme(themePreference = prefs?.themePreference ?: ThemePreference.SYSTEM) {
                CompositionLocalProvider(LocalNotificationController provides graph.notificationController) {
                    GlobalNotificationOverlay(notificationController = graph.notificationController) {
                        WidgetConfigScreen(state = state, viewModel = viewModel)
                    }
                }
            }
        }
    }
}

private enum class WidgetConfigSheet { NONE, ORIGIN, DESTINATION, THEME }

@Composable
private fun WidgetConfigScreen(
    state: WidgetConfigUiState,
    viewModel: WidgetConfigViewModel
) {
    val isDark = LocalIsDarkTheme.current
    var activeSheet by remember { mutableStateOf(WidgetConfigSheet.NONE) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.background(isDark))
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 100.dp)
        ) {
            PremiumConfigHeader(
                title = "小工具設定",
                subtitle = "WIDGET"
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                color = AppColors.surface(isDark),
                border = BorderStroke(1.dp, AppColors.border(isDark))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WidgetStationBox(
                        label = "出發站",
                        station = state.origin,
                        onClick = { activeSheet = WidgetConfigSheet.ORIGIN },
                        modifier = Modifier.weight(1f)
                    )

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 10.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(AppColors.thsrAccent.copy(alpha = 0.16f))
                            .clickable { viewModel.swapStations() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "互換",
                            tint = AppColors.thsrAccent
                        )
                    }

                    WidgetStationBox(
                        label = "抵達站",
                        station = state.destination,
                        onClick = { activeSheet = WidgetConfigSheet.DESTINATION },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            SettingsSection(title = "顯示") {
                SettingsTile(
                    icon = Icons.Rounded.Palette,
                    iconColor = AppColors.thsrAccent,
                    title = "外觀風格",
                    subtitle = state.themeStyle.displayName,
                    onTap = { activeSheet = WidgetConfigSheet.THEME }
                )
                SettingsDivider()
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ViewList,
                            contentDescription = null,
                            tint = AppColors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "顯示班次",
                            style = AppTypography.tileTitle.copy(color = AppColors.textPrimary(isDark))
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val countOptions = listOf(2, 3, 4, 5)
                    RailSegmentSelector(
                        items = countOptions,
                        selectedIndex = countOptions.indexOf(state.displayCount).coerceAtLeast(0),
                        onItemSelected = { viewModel.setDisplayCount(countOptions[it]) },
                        itemTitle = { "$it 班" }
                    )
                }
                SettingsDivider()
                SettingsTile(
                    icon = Icons.Rounded.DirectionsTransit,
                    iconColor = AppColors.primary,
                    title = "顯示自由座",
                    trailing = {
                        AppSwitch(
                            checked = state.showNonReservedCar,
                            onCheckedChange = viewModel::setShowNonReservedCar
                        )
                    }
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(AppColors.thsrAccent)
                    .clickable(enabled = !state.isSaving) { viewModel.save() }
                    .padding(vertical = 15.dp),
                contentAlignment = Alignment.Center
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = "套用",
                        style = AppTypography.cardTitle.copy(color = Color.White)
                    )
                }
            }
        }

        when (activeSheet) {
            WidgetConfigSheet.ORIGIN -> {
                StationPickerSheet(
                    title = "選擇出發站",
                    stations = state.stations,
                    selectedStation = state.origin,
                    oppositeStation = state.destination,
                    onSelect = viewModel::selectOrigin,
                    onDismiss = { activeSheet = WidgetConfigSheet.NONE }
                )
            }

            WidgetConfigSheet.DESTINATION -> {
                StationPickerSheet(
                    title = "選擇抵達站",
                    stations = state.stations,
                    selectedStation = state.destination,
                    oppositeStation = state.origin,
                    onSelect = viewModel::selectDestination,
                    onDismiss = { activeSheet = WidgetConfigSheet.NONE }
                )
            }

            WidgetConfigSheet.THEME -> {
                WidgetThemeSheet(
                    selected = state.themeStyle,
                    onSelect = {
                        viewModel.setThemeStyle(it)
                        activeSheet = WidgetConfigSheet.NONE
                    },
                    onDismiss = { activeSheet = WidgetConfigSheet.NONE }
                )
            }

            WidgetConfigSheet.NONE -> Unit
        }
    }
}

@Composable
private fun WidgetStationBox(
    label: String,
    station: Station,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(AppColors.surfaceElevated(isDark))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            style = AppTypography.caption.copy(color = AppColors.textMuted(isDark))
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = station.nameZh,
            style = AppTypography.stationLarge.copy(color = AppColors.textPrimary(isDark))
        )
    }
}

@Composable
private fun WidgetThemeSheet(
    selected: WidgetThemeStyle,
    onSelect: (WidgetThemeStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    RailFixedSheet(
        onDismissRequest = onDismiss,
        headerContent = { dragModifier ->
            Column(modifier = Modifier.fillMaxWidth().then(dragModifier)) {
                RailSheetHandle()
                RailSheetHeader(title = "外觀風格")
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WidgetThemeStyle.entries.forEach { style ->
                val isSelected = style == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) AppColors.thsrAccent.copy(alpha = 0.14f)
                            else AppColors.surfaceElevated(isDark)
                        )
                        .border(
                            BorderStroke(
                                1.dp,
                                if (isSelected) AppColors.thsrAccent.copy(alpha = 0.45f) else Color.Transparent
                            ),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelect(style) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = style.displayName,
                        style = AppTypography.tileTitle.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) AppColors.thsrAccent else AppColors.textPrimary(isDark)
                        )
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = AppColors.thsrAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
