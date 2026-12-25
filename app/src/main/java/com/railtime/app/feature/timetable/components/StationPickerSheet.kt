package com.railtime.app.feature.timetable.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.railtime.app.domain.model.Station

/**
 * 車站選擇下拉面板：以高鐵南北軸線視覺呈現全線 12 站，
 * 標示起站／迄站，點擊對端車站會自動智慧互換。
 */
@Composable
fun StationPickerSheet(
    title: String,
    stations: List<Station>,
    selectedStation: Station?,
    oppositeStation: Station?,
    onSelect: (Station) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current

    RailFixedSheet(
        onDismissRequest = onDismiss,
        heightRatio = 0.78f,
        headerContent = { dragModifier ->
            Column(modifier = Modifier.fillMaxWidth().then(dragModifier)) {
                RailSheetHandle()
                RailSheetHeader(title = title)
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
        ) {
            itemsIndexed(stations, key = { _, s -> s.id.raw }) { index, station ->
                val isSelected = station.id == selectedStation?.id
                val isOpposite = station.id == oppositeStation?.id
                val isFirst = index == 0
                val isLast = index == stations.lastIndex

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) AppColors.thsrAccent.copy(alpha = 0.12f)
                            else Color.Transparent
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(station)
                            onDismiss()
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Vertical rail line indicator
                    Column(
                        modifier = Modifier.width(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(20.dp)
                                .background(
                                    if (isFirst) Color.Transparent
                                    else AppColors.thsrAccent.copy(alpha = 0.35f)
                                )
                        )
                        Box(
                            modifier = Modifier
                                .size(if (isSelected) 12.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isSelected -> AppColors.thsrAccent
                                        isOpposite -> AppColors.info
                                        else -> AppColors.textMuted(isDark).copy(alpha = 0.55f)
                                    }
                                )
                        )
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(20.dp)
                                .background(
                                    if (isLast) Color.Transparent
                                    else AppColors.thsrAccent.copy(alpha = 0.35f)
                                )
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Station No pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(AppColors.surfaceElevated(isDark))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = station.stationNo,
                            style = AppTypography.badge.copy(
                                color = if (isSelected) AppColors.thsrAccent else AppColors.textSecondary(isDark)
                            )
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = station.nameZh,
                            style = AppTypography.cardTitle.copy(
                                fontSize = 16.sp,
                                color = if (isSelected) AppColors.thsrAccent else AppColors.textPrimary(isDark)
                            )
                        )
                        Text(
                            text = station.nameEn,
                            style = AppTypography.caption.copy(color = AppColors.textSecondary(isDark))
                        )
                    }

                    if (isOpposite) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppColors.info.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "點擊互換",
                                style = AppTypography.badge.copy(color = AppColors.info)
                            )
                        }
                    } else if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "已選擇",
                            tint = AppColors.thsrAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
