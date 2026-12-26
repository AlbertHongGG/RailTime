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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.railtime.app.core.designsystem.component.AppSwitch
import com.railtime.app.core.designsystem.component.PremiumConfigHeader
import com.railtime.app.core.designsystem.component.RailPillTabBar
import com.railtime.app.core.designsystem.component.SettingsDivider
import com.railtime.app.core.designsystem.component.SettingsSection
import com.railtime.app.core.designsystem.component.SettingsTile
import com.railtime.app.core.designsystem.notification.GlobalNotificationOverlay
import com.railtime.app.core.designsystem.notification.LocalNotificationController
import com.railtime.app.core.designsystem.sheet.RailOptionBottomSheet
import com.railtime.app.core.designsystem.sheet.RailOptionItem
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalAccentColor
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.core.designsystem.theme.RailTimeTheme
import com.railtime.app.core.designsystem.theme.TransitUiMeta
import com.railtime.app.core.di.requireAppGraph
import com.railtime.app.domain.model.WidgetThemeStyle
import com.railtime.app.feature.timetable.components.RouteEndpointSelector
import com.railtime.app.feature.timetable.components.StationPickerSheet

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

            RailTimeTheme(isDark = prefs?.isDarkMode ?: false) {
                CompositionLocalProvider(LocalNotificationController provides graph.notificationController) {
                    GlobalNotificationOverlay(notificationController = graph.notificationController) {
                        WidgetConfigScreen(state = state, viewModel = viewModel)
                    }
                }
            }
        }
    }
}

private enum class WidgetConfigSheet { NONE, ORIGIN, DESTINATION, THEME, COUNT }

@Composable
private fun WidgetConfigScreen(
    state: WidgetConfigUiState,
    viewModel: WidgetConfigViewModel
) {
    val isDark = LocalIsDarkTheme.current
    var activeSheet by remember { mutableStateOf(WidgetConfigSheet.NONE) }
    val accentColor = TransitUiMeta.accentColorOf(state.operator)
    val cardShape = RoundedCornerShape(24.dp)

    CompositionLocalProvider(LocalAccentColor provides accentColor) {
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
                subtitle = state.operator.displayNameZh
            )

            if (state.availableOperators.size > 1) {
                RailPillTabBar(
                    items = state.availableOperators,
                    selectedIndex = state.availableOperators.indexOf(state.operator),
                    onItemSelected = { viewModel.selectOperator(state.availableOperators[it]) },
                    itemTitle = { it.shortNameZh },
                    itemIcon = { TransitUiMeta.iconOf(it) }
                )
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .shadow(
                        elevation = if (isDark) 6.dp else 10.dp,
                        shape = cardShape,
                        spotColor = if (isDark) Color.Black.copy(alpha = 0.40f) else Color.Black.copy(alpha = 0.08f)
                    ),
                shape = cardShape,
                color = AppColors.surface(isDark),
                border = BorderStroke(1.dp, AppColors.border(isDark))
            ) {
                RouteEndpointSelector(
                    originStation = state.origin,
                    destinationStation = state.destination,
                    onOriginClick = { activeSheet = WidgetConfigSheet.ORIGIN },
                    onDestinationClick = { activeSheet = WidgetConfigSheet.DESTINATION },
                    onSwapStations = viewModel::swapStations,
                    accentColor = accentColor,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp)
                )
            }

            SettingsSection(title = "顯示") {
                SettingsTile(
                    icon = Icons.Rounded.Palette,
                    iconColor = accentColor,
                    title = "外觀風格",
                    subtitle = state.themeStyle.displayName,
                    onTap = { activeSheet = WidgetConfigSheet.THEME }
                )
                SettingsDivider()
                SettingsTile(
                    icon = Icons.AutoMirrored.Rounded.ViewList,
                    iconColor = AppColors.primary,
                    title = "顯示班次",
                    subtitle = "${state.displayCount} 班",
                    onTap = { activeSheet = WidgetConfigSheet.COUNT }
                )
                SettingsDivider()
                SettingsTile(
                    icon = Icons.Rounded.DirectionsTransit,
                    iconColor = AppColors.primary,
                    title = TransitUiMeta.widgetSecondaryOptionLabel(state.operator),
                    trailing = {
                        AppSwitch(
                            checked = state.showSecondaryBadge,
                            onCheckedChange = viewModel::setShowSecondaryBadge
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
                    .background(accentColor)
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
                    style = state.stationPickerStyle,
                    stations = state.stations,
                    selectedStation = state.origin,
                    oppositeStation = state.destination,
                    accentColor = accentColor,
                    onSelect = viewModel::selectOrigin,
                    onDismiss = { activeSheet = WidgetConfigSheet.NONE }
                )
            }

            WidgetConfigSheet.DESTINATION -> {
                StationPickerSheet(
                    title = "選擇抵達站",
                    style = state.stationPickerStyle,
                    stations = state.stations,
                    selectedStation = state.destination,
                    oppositeStation = state.origin,
                    accentColor = accentColor,
                    onSelect = viewModel::selectDestination,
                    onDismiss = { activeSheet = WidgetConfigSheet.NONE }
                )
            }

            WidgetConfigSheet.THEME -> {
                val themeOptions = remember {
                    listOf(
                        RailOptionItem(WidgetThemeStyle.SYSTEM, WidgetThemeStyle.SYSTEM.displayName, Icons.Rounded.BrightnessAuto),
                        RailOptionItem(WidgetThemeStyle.DARK, WidgetThemeStyle.DARK.displayName, Icons.Rounded.DarkMode),
                        RailOptionItem(WidgetThemeStyle.LIGHT, WidgetThemeStyle.LIGHT.displayName, Icons.Rounded.LightMode),
                        RailOptionItem(WidgetThemeStyle.FROSTED_DARK, WidgetThemeStyle.FROSTED_DARK.displayName, Icons.Rounded.BlurOn),
                        RailOptionItem(WidgetThemeStyle.FROSTED_LIGHT, WidgetThemeStyle.FROSTED_LIGHT.displayName, Icons.Rounded.BlurOn)
                    )
                }
                RailOptionBottomSheet(
                    title = "選擇外觀風格",
                    items = themeOptions,
                    selectedValue = state.themeStyle,
                    onItemSelected = viewModel::setThemeStyle,
                    onDismissRequest = { activeSheet = WidgetConfigSheet.NONE }
                )
            }

            WidgetConfigSheet.COUNT -> {
                val countOptions = remember {
                    listOf(2, 3, 4, 5).map { count ->
                        RailOptionItem(
                            value = count,
                            title = "$count 班",
                            icon = Icons.AutoMirrored.Rounded.ViewList
                        )
                    }
                }
                RailOptionBottomSheet(
                    title = "選擇顯示班次",
                    items = countOptions,
                    selectedValue = state.displayCount,
                    onItemSelected = viewModel::setDisplayCount,
                    onDismissRequest = { activeSheet = WidgetConfigSheet.NONE }
                )
            }

            WidgetConfigSheet.NONE -> Unit
        }
    }
    }
}
