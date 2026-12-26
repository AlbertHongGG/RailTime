package com.railtime.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.railtime.app.core.designsystem.notification.GlobalNotificationOverlay
import com.railtime.app.core.designsystem.notification.LocalNotificationController
import com.railtime.app.core.designsystem.navigation.AppRoute
import com.railtime.app.core.designsystem.navigation.CupertinoSwipeBackContainer
import com.railtime.app.core.designsystem.navigation.LocalCupertinoNavigator
import com.railtime.app.core.designsystem.navigation.rememberNavBackStack
import com.railtime.app.core.designsystem.theme.RailTimeTheme
import com.railtime.app.core.di.RailTimeAppGraph
import com.railtime.app.core.di.requireAppGraph
import com.railtime.app.feature.log.ApiLogDetailScreen
import com.railtime.app.feature.log.ApiLogViewerScreen
import com.railtime.app.feature.log.SystemLogScreen
import com.railtime.app.feature.result.TimetableResultScreen
import com.railtime.app.feature.result.TimetableResultViewModel
import com.railtime.app.feature.search.SearchScreen
import com.railtime.app.feature.search.SearchViewModel
import com.railtime.app.feature.settings.SettingsScreen
import com.railtime.app.feature.settings.SettingsViewModel
import com.railtime.app.feature.settings.TdxConfigScreen
import com.railtime.app.feature.settings.TdxConfigViewModel
import com.railtime.app.feature.splash.SplashScreen
import com.railtime.app.feature.splash.SplashTimeline

class MainActivity : ComponentActivity() {

    private val appGraph by lazy { requireAppGraph() }

    private val searchViewModel: SearchViewModel by viewModels {
        appGraph.searchViewModelFactory
    }
    private val settingsViewModel: SettingsViewModel by viewModels {
        appGraph.settingsViewModelFactory
    }

    private var pendingDeepLinkRoute by mutableStateOf<AppRoute.TimetableResult?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Switch away from transparent LaunchTheme before super.onCreate (LensWise pattern)
        setTheme(R.style.Theme_RailTime)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        super.onCreate(savedInstanceState)

        val initialDeepLink = parseDeepLink(intent)
        if (initialDeepLink != null) {
            pendingDeepLinkRoute = initialDeepLink
        }

        setContent {
            val prefs by settingsViewModel.preferences.collectAsState()
            var showSplash by rememberSaveable { mutableStateOf(initialDeepLink == null) }

            // 啟動動畫結束進入主畫面後將窗口轉回不透明模式，避免 SurfaceFlinger 永久在背景合成桌面
            LaunchedEffect(showSplash) {
                if (!showSplash && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    setTranslucent(false)
                }
            }

            AnimatedContent(
                targetState = showSplash,
                transitionSpec = {
                    fadeIn(animationSpec = tween(SplashTimeline.EXIT_FADE_DURATION_MS)) togetherWith
                        fadeOut(animationSpec = tween(SplashTimeline.EXIT_FADE_DURATION_MS))
                },
                label = "splashTransition"
            ) { isSplash ->
                if (isSplash) {
                    SplashScreen(
                        onAnimationFinished = { showSplash = false }
                    )
                } else {
                    RailTimeTheme(isDark = prefs.isDarkMode) {
                        CompositionLocalProvider(LocalNotificationController provides appGraph.notificationController) {
                            GlobalNotificationOverlay(notificationController = appGraph.notificationController) {
                                Surface(
                                    modifier = Modifier.fillMaxSize(),
                                    color = MaterialTheme.colorScheme.background
                                ) {
                                    RailTimeNavigationHost(
                                        appGraph = appGraph,
                                        searchViewModel = searchViewModel,
                                        settingsViewModel = settingsViewModel,
                                        pendingDeepLink = pendingDeepLinkRoute,
                                        onDeepLinkConsumed = { pendingDeepLinkRoute = null }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch(Dispatchers.IO) {
            appGraph.widgetOrchestrator.advanceAllLocallyIfNeeded()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseDeepLink(intent)?.let { pendingDeepLinkRoute = it }
    }

    private fun parseDeepLink(intent: Intent?): AppRoute.TimetableResult? {
        val uri = intent?.data ?: return null
        if (uri.scheme != "railtime" || uri.host != "route") return null
        val op = uri.getQueryParameter("op") ?: return null
        val origin = uri.getQueryParameter("origin") ?: return null
        val dest = uri.getQueryParameter("dest") ?: return null
        val train = uri.getQueryParameter("train")
        return AppRoute.TimetableResult(
            operatorCode = op,
            originStationId = origin,
            destinationStationId = dest,
            serviceDateIso = appGraph.clockProvider.today().toString(),
            highlightTrainNumber = train
        )
    }
}

@Composable
private fun RailTimeNavigationHost(
    appGraph: RailTimeAppGraph,
    searchViewModel: SearchViewModel,
    settingsViewModel: SettingsViewModel,
    pendingDeepLink: AppRoute.TimetableResult?,
    onDeepLinkConsumed: () -> Unit
) {
    val backStack = rememberNavBackStack(initialRoute = AppRoute.Search)

    LaunchedEffect(pendingDeepLink) {
        val target = pendingDeepLink ?: return@LaunchedEffect
        backStack.push(target)
        onDeepLinkConsumed()
    }

    CupertinoSwipeBackContainer(backStack = backStack) { route ->
        val navigator = LocalCupertinoNavigator.current
        when (route) {
            AppRoute.Search -> {
                SearchScreen(
                    viewModel = searchViewModel,
                    onNavigateToResult = { navigator.push(it) },
                    onNavigateToSettings = { navigator.push(AppRoute.Settings) }
                )
            }

            is AppRoute.TimetableResult -> {
                val resultViewModel: TimetableResultViewModel = viewModel(
                    factory = appGraph.timetableResultViewModelFactory(route)
                )
                TimetableResultScreen(
                    viewModel = resultViewModel,
                    onNavigateToTdxConfig = { navigator.push(AppRoute.TdxConfig) }
                )
            }

            AppRoute.Settings -> {
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onNavigateToTdxConfig = { navigator.push(AppRoute.TdxConfig) },
                    onNavigateToSystemLogs = { navigator.push(AppRoute.SystemLogs) },
                    onNavigateToApiLogs = { navigator.push(AppRoute.ApiLogs) }
                )
            }

            AppRoute.TdxConfig -> {
                val tdxConfigViewModel: TdxConfigViewModel = viewModel(
                    factory = appGraph.tdxConfigViewModelFactory
                )
                TdxConfigScreen(viewModel = tdxConfigViewModel)
            }

            AppRoute.SystemLogs -> {
                SystemLogScreen(logManager = appGraph.systemLogManager)
            }

            AppRoute.ApiLogs -> {
                ApiLogViewerScreen(
                    apiLogManager = appGraph.apiLogManager,
                    onNavigateToDetail = { logId -> navigator.push(AppRoute.ApiLogDetail(logId)) }
                )
            }

            is AppRoute.ApiLogDetail -> {
                ApiLogDetailScreen(
                    logId = route.logId,
                    apiLogManager = appGraph.apiLogManager
                )
            }
        }
    }
}
