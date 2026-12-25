package com.railtime.app.feature.timetable.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.component.AppSwitch
import com.railtime.app.core.designsystem.sheet.RailAdjustableDrawer
import com.railtime.app.core.designsystem.sheet.RailFixedSheet
import com.railtime.app.core.designsystem.sheet.RailSheetHandle
import com.railtime.app.core.designsystem.sheet.RailSheetHeader
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.StopSegmentRole
import com.railtime.app.domain.model.TrainExtras
import com.railtime.app.domain.model.TrainService
import java.time.format.DateTimeFormatter

/**
 * 列車停靠站時間軸詳情（可自由拖拉高度之底部抽屜）。
 * 完整展示經過之所有站點與時間，並清楚區分上車站、途經停靠站、過站不停與下車站。
 */
@Composable
fun TrainStopsDrawer(
    train: TrainService,
    fares: List<FareOption>,
    showNonStopDefault: Boolean,
    onPinWidgetClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    var showNonStopping by remember(train.trainNumber) { mutableStateOf(showNonStopDefault) }
    val thsrExtras = train.extras as? TrainExtras.Thsr

    val displayedStops = remember(train.stops, showNonStopping) {
        if (showNonStopping) train.stops else train.stops.filter { it.isStopping }
    }

    val durationText = remember(train.duration) {
        val h = train.duration.toHours()
        val m = train.duration.toMinutes() % 60
        if (h > 0) "${h}時${m}分" else "${m}分"
    }

    RailAdjustableDrawer(
        onDismissRequest = onDismiss,
        defaultHeightRatio = 0.68f,
        maxHeightRatio = 0.92f,
        headerContent = { dragModifier ->
            Column(modifier = Modifier.fillMaxWidth().then(dragModifier)) {
                RailSheetHandle()
                RailSheetHeader(title = "高鐵 ${train.trainNumber} 停靠站")

                // Journey summary bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(AppColors.surfaceElevated(isDark))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "${train.originStation.nameZh} → ${train.destinationStation.nameZh}",
                            style = AppTypography.cardTitle.copy(color = AppColors.textPrimary(isDark))
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${train.departureDateTime.format(timeFormatter)} – ${train.arrivalDateTime.format(timeFormatter)} · $durationText",
                            style = AppTypography.caption.copy(
                                fontFeatureSettings = "tnum",
                                color = AppColors.textSecondary(isDark)
                            )
                        )
                    }

                    if (thsrExtras != null && thsrExtras.nonReservedCar.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(AppColors.thsrAccent.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "自由座 ${thsrExtras.nonReservedCar}",
                                style = AppTypography.badge.copy(color = AppColors.thsrAccent)
                            )
                        }
                    }
                }

                // Toggle non-stop stations
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "顯示過站不停車站",
                        style = AppTypography.caption.copy(
                            fontSize = 13.sp,
                            color = AppColors.textSecondary(isDark)
                        )
                    )
                    AppSwitch(
                        checked = showNonStopping,
                        onCheckedChange = { showNonStopping = it },
                        width = 44.dp,
                        height = 24.dp
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(top = 6.dp),
                    color = AppColors.divider(isDark)
                )
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp)
        ) {
            itemsIndexed(displayedStops, key = { _, stop -> stop.station.id.raw }) { index, stop ->
                val isFirst = index == 0
                val isLast = index == displayedStops.lastIndex
                val isJourneyEnd = stop.segmentRole == StopSegmentRole.BOARDING ||
                    stop.segmentRole == StopSegmentRole.ALIGHTING
                val isOutsideJourney = stop.segmentRole == StopSegmentRole.BEFORE_BOARDING ||
                    stop.segmentRole == StopSegmentRole.AFTER_ALIGHTING

                val lineAboveColor = when {
                    isFirst -> Color.Transparent
                    stop.segmentRole == StopSegmentRole.IN_JOURNEY || stop.segmentRole == StopSegmentRole.ALIGHTING ->
                        AppColors.thsrAccent
                    else -> AppColors.textMuted(isDark).copy(alpha = 0.25f)
                }
                val lineBelowColor = when {
                    isLast -> Color.Transparent
                    stop.segmentRole == StopSegmentRole.BOARDING || stop.segmentRole == StopSegmentRole.IN_JOURNEY ->
                        AppColors.thsrAccent
                    else -> AppColors.textMuted(isDark).copy(alpha = 0.25f)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (isOutsideJourney) 0.45f else 1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Departure time column (tabular)
                    Box(
                        modifier = Modifier.width(56.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = if (stop.isStopping && stop.departureTime != null) {
                                stop.departureTime.format(timeFormatter)
                            } else {
                                "──"
                            },
                            style = AppTypography.timeSecondary.copy(
                                fontSize = if (isJourneyEnd) 16.sp else 14.5.sp,
                                fontWeight = if (isJourneyEnd) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isJourneyEnd -> AppColors.thsrAccent
                                    stop.isStopping -> AppColors.textPrimary(isDark)
                                    else -> AppColors.textMuted(isDark)
                                }
                            )
                        )
                    }

                    // Timeline rail & dot
                    Column(
                        modifier = Modifier.width(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .height(18.dp)
                                .background(lineAboveColor)
                        )
                        if (isJourneyEnd) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(AppColors.thsrAccent.copy(alpha = 0.24f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(AppColors.thsrAccent)
                                )
                            }
                        } else if (stop.isStopping) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isOutsideJourney) AppColors.textMuted(isDark)
                                        else AppColors.thsrAccent
                                    )
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(AppColors.sheet(isDark))
                                    .border(
                                        1.5.dp,
                                        AppColors.textMuted(isDark).copy(alpha = 0.5f),
                                        CircleShape
                                    )
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .height(18.dp)
                                .background(lineBelowColor)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Station name & tags
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stop.station.nameZh,
                                style = AppTypography.cardTitle.copy(
                                    fontSize = if (isJourneyEnd) 16.sp else 15.sp,
                                    fontWeight = if (isJourneyEnd) FontWeight.Bold else if (stop.isStopping) FontWeight.Medium else FontWeight.Normal,
                                    color = if (stop.isStopping) AppColors.textPrimary(isDark) else AppColors.textMuted(isDark)
                                )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stop.station.nameEn,
                                style = AppTypography.caption.copy(color = AppColors.textMuted(isDark))
                            )
                        }

                        when {
                            stop.segmentRole == StopSegmentRole.BOARDING -> {
                                RolePill("上車", AppColors.thsrAccent)
                            }
                            stop.segmentRole == StopSegmentRole.ALIGHTING -> {
                                RolePill("下車", AppColors.success)
                            }
                            !stop.isStopping -> {
                                Text(
                                    text = "過站不停",
                                    style = AppTypography.caption.copy(
                                        fontSize = 11.sp,
                                        color = AppColors.textMuted(isDark)
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Fare summary + Pin Widget CTA inside drawer footer
            if (fares.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "本區間參考票價",
                        style = AppTypography.sectionHeader.copy(color = AppColors.textSecondary(isDark))
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        fares.forEach { fare ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(AppColors.surfaceElevated(isDark))
                                    .padding(vertical = 10.dp, horizontal = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = fare.cabinName,
                                    style = AppTypography.caption.copy(color = AppColors.textSecondary(isDark))
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "$${fare.fullPrice}",
                                    style = AppTypography.timeSecondary.copy(color = AppColors.textPrimary(isDark))
                                )
                                Text(
                                    text = "優待 $${fare.concessionPrice}",
                                    style = AppTypography.caption.copy(
                                        fontSize = 10.5.sp,
                                        fontFeatureSettings = "tnum",
                                        color = AppColors.textMuted(isDark)
                                    )
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(AppColors.thsrAccent.copy(alpha = 0.14f))
                        .border(
                            BorderStroke(1.dp, AppColors.thsrAccent.copy(alpha = 0.3f)),
                            RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            onDismiss()
                            onPinWidgetClick()
                        }
                        .padding(vertical = 13.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = null,
                        tint = AppColors.thsrAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "管理或新增此路線桌面小工具",
                        style = AppTypography.tileTitle.copy(
                            color = AppColors.thsrAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun RolePill(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = AppTypography.badge.copy(color = color)
        )
    }
}

/**
 * 票價詳情下拉面板。
 */
@Composable
fun FareDetailSheet(
    originName: String,
    destinationName: String,
    fares: List<FareOption>,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current

    RailFixedSheet(
        onDismissRequest = onDismiss,
        headerContent = { dragModifier ->
            Column(modifier = Modifier.fillMaxWidth().then(dragModifier)) {
                RailSheetHandle()
                RailSheetHeader(title = "$originName → $destinationName 票價")
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            fares.forEach { fare ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(AppColors.surfaceElevated(isDark))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = fare.cabinName,
                        style = AppTypography.cardTitle.copy(color = AppColors.textPrimary(isDark))
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "全票",
                                style = AppTypography.caption.copy(color = AppColors.textMuted(isDark))
                            )
                            Text(
                                text = "$${fare.fullPrice}",
                                style = AppTypography.timeSecondary.copy(color = AppColors.textPrimary(isDark))
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "優待票",
                                style = AppTypography.caption.copy(color = AppColors.textMuted(isDark))
                            )
                            Text(
                                text = "$${fare.concessionPrice}",
                                style = AppTypography.timeSecondary.copy(color = AppColors.thsrAccent)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
