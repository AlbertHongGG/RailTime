package com.railtime.app.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirlineSeatReclineNormal
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.railtime.app.core.designsystem.component.AppSwitch
import com.railtime.app.core.designsystem.component.PremiumConfigHeader
import com.railtime.app.core.designsystem.component.SettingsDivider
import com.railtime.app.core.designsystem.component.SettingsSection
import com.railtime.app.core.designsystem.component.SettingsTile
import com.railtime.app.core.designsystem.sheet.RailOptionBottomSheet
import com.railtime.app.core.designsystem.sheet.RailOptionItem
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.domain.model.FareCabin

/**
 * 極簡偏好設定頁：
 * - 深色模式預設關閉（淺色），改採一鍵 Toggle 開關切換。
 * - 預設票種採用統一的 [RailOptionBottomSheet]（對齊 Mekuru 風格）。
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
    var showFareCabinSheet by remember { mutableStateOf(false) }

    val fareCabinOptions = remember {
        listOf(
            RailOptionItem(
                value = FareCabin.STANDARD,
                title = FareCabin.STANDARD.displayName,
                icon = Icons.Rounded.AirlineSeatReclineNormal
            ),
            RailOptionItem(
                value = FareCabin.BUSINESS,
                title = FareCabin.BUSINESS.displayName,
                icon = Icons.Rounded.WorkspacePremium
            ),
            RailOptionItem(
                value = FareCabin.UNRESERVED,
                title = FareCabin.UNRESERVED.displayName,
                icon = Icons.Rounded.Train
            )
        )
    }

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
                    title = "深色模式",
                    trailing = {
                        AppSwitch(
                            checked = prefs.isDarkMode,
                            onCheckedChange = viewModel::setDarkMode
                        )
                    }
                )
                SettingsDivider()
                SettingsTile(
                    icon = Icons.Rounded.ConfirmationNumber,
                    iconColor = AppColors.thsrAccent,
                    title = "預設票種",
                    subtitle = prefs.preferredFareCabin.displayName,
                    onTap = { showFareCabinSheet = true }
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

        if (showFareCabinSheet) {
            RailOptionBottomSheet(
                title = "選擇預設票種",
                items = fareCabinOptions,
                selectedValue = prefs.preferredFareCabin,
                onItemSelected = viewModel::setPreferredFareCabin,
                onDismissRequest = { showFareCabinSheet = false }
            )
        }
    }
}
