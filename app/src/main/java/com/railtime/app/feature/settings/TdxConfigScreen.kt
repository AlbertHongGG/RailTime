package com.railtime.app.feature.settings

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.component.PremiumConfigHeader
import com.railtime.app.core.designsystem.component.SettingsDivider
import com.railtime.app.core.designsystem.component.SettingsSection
import com.railtime.app.core.designsystem.component.SettingsTextFieldTile
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme

/**
 * TDX 開放資料連線設定獨立頁（對齊 EquityTracker NotionConfigScreen 風格）：
 * 由使用者自行填入 TDX 會員中心申請之 Client ID 與 Client Secret，並即時驗證連線。
 */
@Composable
fun TdxConfigScreen(
    viewModel: TdxConfigViewModel,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val state by viewModel.uiState.collectAsState()
    val accentColor = AppColors.traAccent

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
                title = "TDX 憑證",
                subtitle = "OPEN DATA"
            )

            SettingsSection(title = "API 憑證") {
                SettingsTextFieldTile(
                    icon = Icons.Rounded.Badge,
                    iconColor = accentColor,
                    label = "Client ID",
                    value = state.clientId,
                    onValueChange = viewModel::updateClientId,
                    placeholder = "輸入 TDX Client ID",
                    enabled = !state.isVerifying,
                    imeAction = ImeAction.Next
                )
                SettingsDivider()
                SettingsTextFieldTile(
                    icon = Icons.Rounded.Key,
                    iconColor = accentColor,
                    label = "Client Secret",
                    value = state.clientSecret,
                    onValueChange = viewModel::updateClientSecret,
                    placeholder = "輸入 TDX Client Secret",
                    obscureText = true,
                    enabled = !state.isVerifying,
                    imeAction = ImeAction.Done
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = AppColors.textMuted(isDark),
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "請至交通部 TDX 運輸資料流通服務平臺（tdx.transportdata.tw）會員中心申請金鑰。憑證僅儲存在本機裝置，用於台鐵等 TDX 運具時刻表查詢，日誌系統將自動遮罩所有敏感資訊。",
                    style = AppTypography.caption.copy(
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = AppColors.textMuted(isDark)
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val buttonBg = when {
                state.isVerified -> AppColors.surfaceElevated(isDark)
                isDark -> Color.White
                else -> Color(0xFF1A1D2B)
            }
            val buttonFg = when {
                state.isVerified -> AppColors.success
                isDark -> Color(0xFF1A1D2B)
                else -> Color.White
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(buttonBg)
                    .clickable(enabled = !state.isVerifying) { viewModel.verifyAndSave() }
                    .padding(vertical = 15.dp),
                contentAlignment = Alignment.Center
            ) {
                if (state.isVerifying) {
                    CircularProgressIndicator(
                        color = buttonFg,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (state.isVerified) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircleOutline,
                                contentDescription = null,
                                tint = buttonFg,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = if (state.isVerified) "已驗證並儲存" else "驗證並儲存",
                            style = AppTypography.cardTitle.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = buttonFg
                            )
                        )
                    }
                }
            }

            if (state.hasStoredCredentials) {
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(AppColors.danger.copy(alpha = if (isDark) 0.14f else 0.08f))
                        .clickable(enabled = !state.isVerifying) { viewModel.clearCredentials() }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = AppColors.danger,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "清除憑證",
                            style = AppTypography.tileTitle.copy(
                                fontSize = 14.sp,
                                color = AppColors.danger
                            )
                        )
                    }
                }
            }
        }
    }
}
