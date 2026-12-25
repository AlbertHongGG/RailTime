package com.railtime.app.widget.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.railtime.app.core.designsystem.component.AppSwitch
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
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.WidgetThemeStyle

/**
 * WidgetConfigActivity 與 WidgetManagerScreen 共用之小工具表單元件，消除重複 UI 實作。
 */
@Composable
fun WidgetConfigFormContent(
    origin: Station,
    destination: Station,
    displayCount: Int,
    themeStyle: WidgetThemeStyle,
    showNonReservedCar: Boolean,
    onOriginClick: () -> Unit,
    onDestinationClick: () -> Unit,
    onSwapStations: () -> Unit,
    onThemeClick: () -> Unit,
    onDisplayCountChange: (Int) -> Unit,
    onShowNonReservedCarChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current

    Column(modifier = modifier.fillMaxWidth()) {
        // Route card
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
                    onClick = onOriginClick,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .padding(horizontal = 10.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(AppColors.thsrAccent.copy(alpha = 0.16f))
                        .clickable { onSwapStations() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "互換起訖站",
                        tint = AppColors.thsrAccent
                    )
                }

                WidgetStationButton(
                    label = "抵達站",
                    station = destination,
                    onClick = onDestinationClick,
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
                onTap = onThemeClick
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
                    onItemSelected = { onDisplayCountChange(countOptions[it]) },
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
                        onCheckedChange = onShowNonReservedCarChange
                    )
                }
            )
        }
    }
}

@Composable
fun WidgetStationButton(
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
fun WidgetThemePickerSheet(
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
