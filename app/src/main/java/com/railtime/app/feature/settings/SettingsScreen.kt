package com.railtime.app.feature.settings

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LinearScale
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
import com.railtime.app.core.designsystem.component.AppSwitch
import com.railtime.app.core.designsystem.component.PremiumConfigHeader
import com.railtime.app.core.designsystem.component.SettingsDivider
import com.railtime.app.core.designsystem.component.SettingsSection
import com.railtime.app.core.designsystem.component.SettingsTile
import com.railtime.app.core.designsystem.sheet.RailFixedSheet
import com.railtime.app.core.designsystem.sheet.RailSheetHandle
import com.railtime.app.core.designsystem.sheet.RailSheetHeader
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.core.designsystem.theme.ThemePreference
import com.railtime.app.domain.model.FareCabin

private enum class SettingsSheet { NONE, THEME, FARE_CABIN }

/**
 * 極簡偏好設定頁（對齊 LensWise 風格：開關列無副標、選擇列僅顯示當前數值）。
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateToSystemLogs: () -> Unit,
    onNavigateToApiLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val prefs by viewModel.preferences.collectAsState()
    var activeSheet by remember { mutableStateOf(SettingsSheet.NONE) }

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
            PremiumConfigHeader(
                title = "設定",
                subtitle = "SETTINGS"
            )

            SettingsSection(title = "顯示") {
                SettingsTile(
                    icon = Icons.Rounded.DarkMode,
                    iconColor = AppColors.primary,
                    title = "外觀主題",
                    subtitle = prefs.themePreference.displayName,
                    onTap = { activeSheet = SettingsSheet.THEME }
                )
                SettingsDivider()
                SettingsTile(
                    icon = Icons.Rounded.ConfirmationNumber,
                    iconColor = AppColors.thsrAccent,
                    title = "預設車廂",
                    subtitle = prefs.preferredFareCabin.displayName,
                    onTap = { activeSheet = SettingsSheet.FARE_CABIN }
                )
                SettingsDivider()
                SettingsTile(
                    icon = Icons.Rounded.LinearScale,
                    iconColor = AppColors.primary,
                    title = "顯示過站不停",
                    trailing = {
                        AppSwitch(
                            checked = prefs.showNonStopStations,
                            onCheckedChange = viewModel::setShowNonStopStations
                        )
                    }
                )
            }

            SettingsSection(title = "系統") {
                SettingsTile(
                    icon = Icons.Rounded.History,
                    iconColor = AppColors.primary,
                    title = "系統通知日誌",
                    onTap = onNavigateToSystemLogs,
                    trailing = {
                        AppSwitch(
                            checked = prefs.isSystemLogEnabled,
                            onCheckedChange = viewModel::setSystemLogEnabled
                        )
                    }
                )
                SettingsDivider()
                SettingsTile(
                    icon = Icons.Rounded.DataObject,
                    iconColor = AppColors.primary,
                    title = "API 請求日誌",
                    onTap = onNavigateToApiLogs,
                    trailing = {
                        AppSwitch(
                            checked = prefs.isApiLogEnabled,
                            onCheckedChange = viewModel::setApiLogEnabled
                        )
                    }
                )
            }
        }

        when (activeSheet) {
            SettingsSheet.THEME -> {
                OptionPickerSheet(
                    title = "外觀主題",
                    options = ThemePreference.entries,
                    selected = prefs.themePreference,
                    label = { it.displayName },
                    onSelect = {
                        viewModel.setThemePreference(it)
                        activeSheet = SettingsSheet.NONE
                    },
                    onDismiss = { activeSheet = SettingsSheet.NONE }
                )
            }

            SettingsSheet.FARE_CABIN -> {
                OptionPickerSheet(
                    title = "預設車廂",
                    options = FareCabin.entries,
                    selected = prefs.preferredFareCabin,
                    label = { it.displayName },
                    onSelect = {
                        viewModel.setPreferredFareCabin(it)
                        activeSheet = SettingsSheet.NONE
                    },
                    onDismiss = { activeSheet = SettingsSheet.NONE }
                )
            }

            SettingsSheet.NONE -> Unit
        }
    }
}

@Composable
private fun <T> OptionPickerSheet(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    RailFixedSheet(
        onDismissRequest = onDismiss,
        headerContent = { dragModifier ->
            Column(modifier = Modifier.fillMaxWidth().then(dragModifier)) {
                RailSheetHandle()
                RailSheetHeader(title = title)
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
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
                        .clickable { onSelect(option) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = label(option),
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
