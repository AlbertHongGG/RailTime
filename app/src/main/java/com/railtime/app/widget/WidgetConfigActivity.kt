package com.railtime.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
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
import androidx.compose.material3.CircularProgressIndicator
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
import com.railtime.app.core.designsystem.component.PremiumConfigHeader
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.core.designsystem.theme.RailTimeTheme
import com.railtime.app.core.designsystem.theme.ThemePreference
import com.railtime.app.core.di.requireAppGraph
import com.railtime.app.feature.timetable.components.StationPickerSheet
import com.railtime.app.widget.ui.WidgetConfigFormContent
import com.railtime.app.widget.ui.WidgetThemePickerSheet

/**
 * 桌面新增或重新設定小工具時由系統自動開啟的獨立設定頁面。
 * 遵循單向資料流 (WidgetConfigViewModel) 並與 WidgetManagerScreen 共用同一套表單 UI。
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

        val prefsRepo = requireAppGraph().userPreferencesRepository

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
                WidgetConfigScreen(
                    state = state,
                    viewModel = viewModel
                )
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
                title = "設定小工具",
                subtitle = "WIDGET #${state.appWidgetId} CONFIGURATION"
            )

            WidgetConfigFormContent(
                origin = state.origin,
                destination = state.destination,
                displayCount = state.displayCount,
                themeStyle = state.themeStyle,
                showNonReservedCar = state.showNonReservedCar,
                onOriginClick = { activeSheet = WidgetConfigSheet.ORIGIN },
                onDestinationClick = { activeSheet = WidgetConfigSheet.DESTINATION },
                onSwapStations = viewModel::swapStations,
                onThemeClick = { activeSheet = WidgetConfigSheet.THEME },
                onDisplayCountChange = viewModel::setDisplayCount,
                onShowNonReservedCarChange = viewModel::setShowNonReservedCar
            )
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
                        text = "套用並建立小工具",
                        style = AppTypography.cardTitle.copy(color = Color.White)
                    )
                }
            }
        }

        when (activeSheet) {
            WidgetConfigSheet.ORIGIN -> {
                StationPickerSheet(
                    title = "選擇小工具出發站",
                    stations = state.stations,
                    selectedStation = state.origin,
                    oppositeStation = state.destination,
                    onSelect = viewModel::selectOrigin,
                    onDismiss = { activeSheet = WidgetConfigSheet.NONE }
                )
            }

            WidgetConfigSheet.DESTINATION -> {
                StationPickerSheet(
                    title = "選擇小工具抵達站",
                    stations = state.stations,
                    selectedStation = state.destination,
                    oppositeStation = state.origin,
                    onSelect = viewModel::selectDestination,
                    onDismiss = { activeSheet = WidgetConfigSheet.NONE }
                )
            }

            WidgetConfigSheet.THEME -> {
                WidgetThemePickerSheet(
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
