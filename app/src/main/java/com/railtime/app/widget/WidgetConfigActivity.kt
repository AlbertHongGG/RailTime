package com.railtime.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.railtime.app.core.designsystem.component.AppSwitch
import com.railtime.app.core.designsystem.component.PremiumConfigHeader
import com.railtime.app.core.designsystem.component.RailSegmentSelector
import com.railtime.app.core.designsystem.component.SettingsDivider
import com.railtime.app.core.designsystem.component.SettingsSection
import com.railtime.app.core.designsystem.component.SettingsTile
import com.railtime.app.core.designsystem.sheet.RailFixedSheet
import com.railtime.app.core.designsystem.sheet.RailSheetHandle
import com.railtime.app.core.designsystem.sheet.RailSheetHeader
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.core.designsystem.theme.RailTimeTheme
import com.railtime.app.core.designsystem.theme.ThemePreference
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.model.WidgetThemeStyle
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.UserPreferencesRepository
import com.railtime.app.domain.repository.WidgetConfigRepository
import com.railtime.app.domain.usecase.GetUpcomingWidgetTrainsUseCase
import com.railtime.app.feature.timetable.components.StationPickerSheet
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 桌面新增或重新設定小工具時由系統自動開啟的獨立設定頁面。
 * 完整復用 RailTime Design System（無返回鍵、全下拉式選擇面板）。
 */
@AndroidEntryPoint
class WidgetConfigActivity : ComponentActivity() {

    @Inject lateinit var registry: TimetableProviderRegistry
    @Inject lateinit var widgetConfigRepository: WidgetConfigRepository
    @Inject lateinit var getUpcomingWidgetTrainsUseCase: GetUpcomingWidgetTrainsUseCase
    @Inject lateinit var userPreferencesRepository: UserPreferencesRepository
    @Inject lateinit var widgetScheduler: WidgetScheduler

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Default to CANCELED if user exits before confirming
        setResult(Activity.RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContent {
            val prefs by userPreferencesRepository.preferences.collectAsState(initial = null)
            RailTimeTheme(themePreference = prefs?.themePreference ?: ThemePreference.SYSTEM) {
                WidgetConfigScreen(
                    appWidgetId = appWidgetId,
                    registry = registry,
                    widgetConfigRepository = widgetConfigRepository,
                    onSave = { config ->
                        widgetConfigRepository.upsert(config)
                        getUpcomingWidgetTrainsUseCase(config = config, forceRefresh = false)
                        val glanceManager = GlanceAppWidgetManager(this@WidgetConfigActivity)
                        runCatching {
                            val glanceId = glanceManager.getGlanceIdBy(appWidgetId)
                            RailTimetableGlanceWidget().update(this@WidgetConfigActivity, glanceId)
                        }
                        val interval = userPreferencesRepository.getCurrentPreferences().widgetSyncIntervalMinutes
                        widgetScheduler.schedulePeriodicSync(interval)

                        val resultIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        setResult(Activity.RESULT_OK, resultIntent)
                        finish()
                    }
                )
            }
        }
    }
}

private enum class WidgetConfigSheet { NONE, ORIGIN, DESTINATION, THEME }

@Composable
private fun WidgetConfigScreen(
    appWidgetId: Int,
    registry: TimetableProviderRegistry,
    widgetConfigRepository: WidgetConfigRepository,
    onSave: suspend (WidgetConfig) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val defaultProvider = remember { registry.getProvider(RailOperator.THSR) }

    var operator by remember { mutableStateOf(RailOperator.THSR) }
    var origin by remember { mutableStateOf(defaultProvider.defaultOrigin()) }
    var destination by remember { mutableStateOf(defaultProvider.defaultDestination()) }
    var displayCount by remember { mutableIntStateOf(4) }
    var themeStyle by remember { mutableStateOf(WidgetThemeStyle.SYSTEM) }
    var showNonReservedCar by remember { mutableStateOf(true) }
    var activeSheet by remember { mutableStateOf(WidgetConfigSheet.NONE) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(appWidgetId) {
        val existing = widgetConfigRepository.getByWidgetId(appWidgetId)
        if (existing != null) {
            operator = existing.operator
            origin = registry.findStation(existing.originStationId) ?: defaultProvider.defaultOrigin()
            destination = registry.findStation(existing.destinationStationId) ?: defaultProvider.defaultDestination()
            displayCount = existing.displayCount
            themeStyle = existing.themeStyle
            showNonReservedCar = existing.showNonReservedCar
        }
    }

    val stations = remember(operator) { registry.getStations(operator) }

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
                subtitle = "WIDGET #$appWidgetId CONFIGURATION"
            )

            // Route preview & selector card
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
                    WidgetStationButton(
                        label = "出發站",
                        station = origin,
                        onClick = { activeSheet = WidgetConfigSheet.ORIGIN },
                        modifier = Modifier.weight(1f)
                    )

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 10.dp)
                            .size(40.dp)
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
                        onClick = { activeSheet = WidgetConfigSheet.DESTINATION },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            SettingsSection(title = "顯示偏好") {
                SettingsTile(
                    icon = Icons.Rounded.Palette,
                    iconColor = AppColors.thsrAccent,
                    title = "小工具外觀風格",
                    subtitle = themeStyle.displayName,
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
                            text = "顯示接下來班次數",
                            style = AppTypography.tileTitle.copy(color = AppColors.textPrimary(isDark))
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val countOptions = listOf(2, 3, 4, 5)
                    RailSegmentSelector(
                        items = countOptions,
                        selectedIndex = countOptions.indexOf(displayCount).coerceAtLeast(0),
                        onItemSelected = { displayCount = countOptions[it] },
                        itemTitle = { "$it 班" }
                    )
                }
                SettingsDivider()
                SettingsTile(
                    icon = Icons.Rounded.DirectionsTransit,
                    iconColor = AppColors.primary,
                    title = "顯示自由座車廂",
                    subtitle = "較寬小工具自動顯示車廂範圍",
                    trailing = {
                        AppSwitch(
                            checked = showNonReservedCar,
                            onCheckedChange = { showNonReservedCar = it }
                        )
                    }
                )
            }
        }

        // Floating Bottom Confirm Button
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
                    .clickable(enabled = !isSaving) {
                        isSaving = true
                        scope.launch {
                            onSave(
                                WidgetConfig(
                                    appWidgetId = appWidgetId,
                                    operator = operator,
                                    originStationId = origin.id,
                                    destinationStationId = destination.id,
                                    displayCount = displayCount,
                                    themeStyle = themeStyle,
                                    showNonReservedCar = showNonReservedCar
                                )
                            )
                        }
                    }
                    .padding(vertical = 15.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "正在套用小工具...",
                        style = AppTypography.cardTitle.copy(color = Color.White)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "建立「${origin.nameZh} → ${destination.nameZh}」小工具",
                        style = AppTypography.cardTitle.copy(color = Color.White)
                    )
                }
            }
        }

        when (activeSheet) {
            WidgetConfigSheet.ORIGIN -> {
                StationPickerSheet(
                    title = "選擇小工具出發站",
                    stations = stations,
                    selectedStation = origin,
                    oppositeStation = destination,
                    onSelect = { selected ->
                        if (selected.id == destination.id) destination = origin
                        origin = selected
                    },
                    onDismiss = { activeSheet = WidgetConfigSheet.NONE }
                )
            }

            WidgetConfigSheet.DESTINATION -> {
                StationPickerSheet(
                    title = "選擇小工具抵達站",
                    stations = stations,
                    selectedStation = destination,
                    oppositeStation = origin,
                    onSelect = { selected ->
                        if (selected.id == origin.id) origin = destination
                        destination = selected
                    },
                    onDismiss = { activeSheet = WidgetConfigSheet.NONE }
                )
            }

            WidgetConfigSheet.THEME -> {
                WidgetThemePickerSheet(
                    selected = themeStyle,
                    onSelect = {
                        themeStyle = it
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
internal fun WidgetStationButton(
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
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = AppTypography.caption.copy(color = AppColors.textMuted(isDark))
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = station.nameZh,
            style = AppTypography.stationLarge.copy(fontSize = 20.sp, color = AppColors.textPrimary(isDark))
        )
    }
}

@Composable
internal fun WidgetThemePickerSheet(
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
                RailSheetHeader(title = "小工具外觀風格")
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
