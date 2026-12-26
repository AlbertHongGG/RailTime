package com.railtime.app.feature.timetable.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.sheet.RailFixedSheet
import com.railtime.app.core.designsystem.sheet.RailSheetHandle
import com.railtime.app.core.designsystem.sheet.RailSheetHeader
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.data.provider.tra.TraStationCatalog
import com.railtime.app.domain.model.Station

private val SEARCH_BAR_SHAPE = RoundedCornerShape(14.dp)
private val REGION_PILL_SHAPE = RoundedCornerShape(12.dp)

/**
 * 網狀多站選站面板（台鐵 244 站專屬獨立元件）：
 * - 頂部即時搜尋列（自動正規化「臺」↔「台」，支援中／英站名、縣市與站碼）。
 * - 未搜尋時提供北→中→南→東縣市快選膠囊列，預設展開目前選中站所屬縣市，並依車站等級由大站往小站排序。
 * - 與高鐵 [LinearStationPickerSheet] 完全隔離，各司其職。
 */
@Composable
fun GroupedStationPickerSheet(
    title: String,
    stations: List<Station>,
    selectedStation: Station?,
    oppositeStation: Station?,
    accentColor: Color,
    onSelect: (Station) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current

    val regions = remember(stations) {
        stations.map { it.region }.filter { it.isNotBlank() }.distinct()
    }
    val stationsByRegion = remember(stations) {
        stations.groupBy { it.region }
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedRegion by remember(selectedStation, regions) {
        mutableStateOf(
            selectedStation?.region?.takeIf { it in regions }
                ?: regions.firstOrNull().orEmpty()
        )
    }

    val displayedStations = remember(searchQuery, selectedRegion, stations, stationsByRegion) {
        val normalized = TraStationCatalog.normalizeQuery(searchQuery)
        if (normalized.isEmpty()) {
            stationsByRegion[selectedRegion].orEmpty()
        } else {
            stations.filter { station ->
                TraStationCatalog.normalizeQuery(station.nameZh).contains(normalized) ||
                        station.nameEn.lowercase().contains(normalized) ||
                        TraStationCatalog.normalizeQuery(station.region).contains(normalized) ||
                        station.code.contains(normalized)
            }
        }
    }

    val isSearching = searchQuery.isNotBlank()

    RailFixedSheet(
        onDismissRequest = onDismiss,
        heightRatio = 0.84f,
        headerContent = { dragModifier ->
            Column(modifier = Modifier.fillMaxWidth().then(dragModifier)) {
                RailSheetHandle()
                RailSheetHeader(title = title)

                // 即時搜尋列
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .clip(SEARCH_BAR_SHAPE)
                        .background(AppColors.surfaceElevated(isDark))
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = AppColors.textMuted(isDark),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = AppTypography.body.copy(
                            fontSize = 15.sp,
                            color = AppColors.textPrimary(isDark)
                        ),
                        cursorBrush = SolidColor(accentColor),
                        decorationBox = { inner ->
                            Box {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "搜尋站名或縣市",
                                        style = AppTypography.body.copy(
                                            fontSize = 14.sp,
                                            color = AppColors.textMuted(isDark)
                                        )
                                    )
                                }
                                inner()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (isSearching) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .clickable { searchQuery = "" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "清除搜尋",
                                tint = AppColors.textMuted(isDark),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // 未搜尋時顯示橫向縣市快選列
                if (!isSearching && regions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        regions.forEach { region ->
                            val isActive = region == selectedRegion
                            Surface(
                                shape = REGION_PILL_SHAPE,
                                color = if (isActive) {
                                    accentColor.copy(alpha = if (isDark) 0.24f else 0.14f)
                                } else {
                                    AppColors.surfaceElevated(isDark)
                                },
                                border = if (isActive) BorderStroke(1.dp, accentColor) else null,
                                modifier = Modifier
                                    .clip(REGION_PILL_SHAPE)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedRegion = region
                                    }
                            ) {
                                Text(
                                    text = region,
                                    style = AppTypography.badge.copy(
                                        fontSize = 13.sp,
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isActive) accentColor else AppColors.textSecondary(isDark)
                                    ),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) {
        if (displayedStations.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "找不到符合「$searchQuery」的車站",
                    style = AppTypography.body.copy(color = AppColors.textMuted(isDark))
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(displayedStations, key = { it.id.raw }) { station ->
                    val isSelected = station.id == selectedStation?.id
                    val isOpposite = station.id == oppositeStation?.id

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSelected) accentColor.copy(alpha = 0.12f)
                                else Color.Transparent
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(station)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = station.nameZh,
                                    style = AppTypography.cardTitle.copy(
                                        fontSize = 16.sp,
                                        color = if (isSelected) accentColor else AppColors.textPrimary(isDark)
                                    )
                                )
                                if (isSearching && station.region.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .background(AppColors.surfaceElevated(isDark), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = station.region,
                                            style = AppTypography.caption.copy(
                                                fontSize = 11.sp,
                                                color = AppColors.textSecondary(isDark)
                                            )
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = station.nameEn,
                                style = AppTypography.caption.copy(color = AppColors.textSecondary(isDark))
                            )
                        }

                        if (isOpposite) {
                            Box(
                                modifier = Modifier
                                    .background(accentColor.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "點擊互換",
                                    style = AppTypography.badge.copy(color = accentColor)
                                )
                            }
                        } else if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "已選擇",
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
