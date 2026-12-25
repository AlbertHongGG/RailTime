package com.railtime.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.railtime.app.core.designsystem.component.GlobalToastOverlay
import com.railtime.app.core.designsystem.component.LocalToastController
import com.railtime.app.core.designsystem.navigation.AppRoute
import com.railtime.app.core.designsystem.navigation.CupertinoSwipeBackContainer
import com.railtime.app.core.designsystem.navigation.LocalCupertinoNavigator
import com.railtime.app.core.designsystem.navigation.rememberNavBackStack
import com.railtime.app.core.designsystem.theme.RailTimeTheme
import com.railtime.app.core.di.requireAppGraph
import com.railtime.app.feature.settings.ApiLogViewerScreen
import com.railtime.app.feature.settings.SettingsScreen
import com.railtime.app.feature.settings.SettingsViewModel
import com.railtime.app.feature.timetable.TimetableScreen
import com.railtime.app.feature.timetable.TimetableViewModel
import com.railtime.app.feature.widgetmanager.WidgetManagerScreen
import com.railtime.app.feature.widgetmanager.WidgetManagerViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val appGraph by lazy { requireAppGraph() }

    private val timetableViewModel: TimetableViewModel by viewModels {
        appGraph.timetableViewModelFactory
    }
    private val widgetManagerViewModel: WidgetManagerViewModel by viewModels {
        appGraph.widgetManagerViewModelFactory
    }
    private val settingsViewModel: SettingsViewModel by viewModels {
        appGraph.settingsViewModelFactory
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        handleDeepLink(intent)

        setContent {
            val settingsState by settingsViewModel.uiState.collectAsState()

            RailTimeTheme(themePreference = settingsState.preferences.themePreference) {
                CompositionLocalProvider(LocalToastController provides appGraph.toastController) {
                    GlobalToastOverlay(toastController = appGraph.toastController) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            RailTimeNavigationHost(
                                timetableViewModel = timetableViewModel,
                                widgetManagerViewModel = widgetManagerViewModel,
                                settingsViewModel = settingsViewModel
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 零網路耗電：回前景時利用本地快取推進所有桌面小工具的下一班車次
        lifecycleScope.launch {
            appGraph.widgetOrchestrator.refreshAllWidgetsFromCacheOnly()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "railtime" && uri.host == "route") {
            val op = uri.getQueryParameter("op") ?: return
            val origin = uri.getQueryParameter("origin") ?: return
            val dest = uri.getQueryParameter("dest") ?: return
            val train = uri.getQueryParameter("train")
            timetableViewModel.openFromDeepLink(
                operatorCode = op,
                originIdRaw = origin,
                destinationIdRaw = dest,
                trainNumber = train
            )
        }
    }
}

@Composable
private fun RailTimeNavigationHost(
    timetableViewModel: TimetableViewModel,
    widgetManagerViewModel: WidgetManagerViewModel,
    settingsViewModel: SettingsViewModel
) {
    val backStack = rememberNavBackStack(initialRoute = AppRoute.Timetable)

    CupertinoSwipeBackContainer(backStack = backStack) { route ->
        val navigator = LocalCupertinoNavigator.current
        when (route) {
            AppRoute.Timetable -> {
                TimetableScreen(
                    viewModel = timetableViewModel,
                    onNavigateToWidgetManager = { navigator.push(AppRoute.WidgetManager) },
                    onNavigateToSettings = { navigator.push(AppRoute.Settings) }
                )
            }

            AppRoute.WidgetManager -> {
                WidgetManagerScreen(viewModel = widgetManagerViewModel)
            }

            AppRoute.Settings -> {
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onNavigateToWidgetManager = { navigator.push(AppRoute.WidgetManager) },
                    onNavigateToApiLogs = { navigator.push(AppRoute.ApiLogs) }
                )
            }

            AppRoute.ApiLogs -> {
                ApiLogViewerScreen(viewModel = settingsViewModel)
            }
        }
    }
}
