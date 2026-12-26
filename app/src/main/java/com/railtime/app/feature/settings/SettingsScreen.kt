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
import androidx.compose.material.icons.rounded.Key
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
import com.railtime.app.data.provider.thsr.ThsrFareTier

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateToTdxConfig: () -> Unit,
    onNavigateToSystemLogs: () -> Unit,
    onNavigateToApiLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val prefs by viewModel.preferences.collectAsState()
    val tdxCreds by viewModel.tdxCredentials.collectAsState()
    var showFareTierSheet by remember { mutableStateOf(false) }

    val selectedThsrTier = remember(prefs.preferredFareTierId) {
        ThsrFareTier.fromTierId(prefs.preferredFareTierId)
    }

    val fareTierOptions = remember {
        listOf(
            RailOptionItem(
                value = ThsrFareTier.STANDARD,
                title = ThsrFareTier.STANDARD.displayName,
                icon = Icons.Rounded.AirlineSeatReclineNormal
            ),
            RailOptionItem(
                value = ThsrFareTier.BUSINESS,
                title = ThsrFareTier.BUSINESS.displayName,
                icon = Icons.Rounded.WorkspacePremium
            ),
            RailOptionItem(
                value = ThsrFareTier.UNRESERVED,
                title = ThsrFareTier.UNRESERVED.displayName,
                icon = Icons.Rounded.Train
            )
        )
    }

    val tdxSubtitle = when {
        tdxCreds.isVerified -> "已驗證"
        tdxCreds.isConfigured -> "已填寫（尚未驗證）"
        else -> "未設定"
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

            SettingsSection(title = "資料來源") {
                SettingsTile(
                    icon = Icons.Rounded.Key,
                    iconColor = if (tdxCreds.isVerified) AppColors.success else AppColors.traAccent,
                    title = "TDX 開放資料憑證",
                    subtitle = tdxSubtitle,
                    onTap = onNavigateToTdxConfig
                )
            }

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
                    title = "高鐵預設票種",
                    subtitle = selectedThsrTier.displayName,
                    onTap = { showFareTierSheet = true }
                )
                SettingsDivider()
                SettingsTile(
                    icon = Icons.Rounded.LinearScale,
                    iconColor = AppColors.primary,
                    title = "高鐵顯示過站不停",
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

        if (showFareTierSheet) {
            RailOptionBottomSheet(
                title = "選擇高鐵預設票種",
                items = fareTierOptions,
                selectedValue = selectedThsrTier,
                onItemSelected = viewModel::setPreferredFareTier,
                onDismissRequest = { showFareTierSheet = false }
            )
        }
    }
}
