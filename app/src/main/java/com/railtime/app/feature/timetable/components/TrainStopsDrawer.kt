package com.railtime.app.feature.timetable.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.sheet.RailAdjustableDrawer
import com.railtime.app.core.designsystem.sheet.RailFixedSheet
import com.railtime.app.core.designsystem.sheet.RailSheetHandle
import com.railtime.app.core.designsystem.sheet.RailSheetHeader
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.StopSegmentRole
import com.railtime.app.domain.model.TrainDetail
import java.time.format.DateTimeFormatter

/**
 * 純淨列車停靠站時間軸抽屜：
 * 全面依運具 [accentColor] 與 [TrainDetail] 呈現，支援到站／離站時間與多型附加徽章。
 */
@Composable
fun TrainStopsDrawer(
    detail: TrainDetail,
    showNonStopping: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit,
    isLoadingStops: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val train = detail.service
    val secondaryBadge = train.extras.secondaryBadge

    val displayedStops = remember(detail.stops, showNonStopping) {
        if (showNonStopping) detail.stops else detail.stops.filter { it.isStopping }
    }
    val boardingIndex = remember(displayedStops) {
        displayedStops.indexOfFirst { it.segmentRole == StopSegmentRole.BOARDING }
    }
    val hasOuterStops = remember(displayedStops) {
        displayedStops.any {
            it.segmentRole == StopSegmentRole.BEFORE_BOARDING ||
                it.segmentRole == StopSegmentRole.AFTER_ALIGHTING
        }
    }
    val fullRangeText = remember(displayedStops, hasOuterStops) {
        if (hasOuterStops && displayedStops.size >= 2) {
            "全程 ${displayedStops.first().station.nameZh} → ${displayedStops.last().station.nameZh}"
        } else {
            null
        }
    }

    val durationText = remember(train.duration) {
        val h = train.duration.toHours()
        val m = train.duration.toMinutes() % 60
        if (h > 0) "${h}時${m}分" else "${m}分"
    }

    RailAdjustableDrawer(
        onDismissRequest = onDismiss,
        defaultHeightRatio = 0.64f,
        maxHeightRatio = 0.90f,
        headerContent = { dragModifier ->
            Column(modifier = Modifier.fillMaxWidth().then(dragModifier)) {
                RailSheetHandle()
                RailSheetHeader(title = train.extras.primaryBadge(train.operator, train.trainNumber))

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
                        if (fullRangeText != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = fullRangeText,
                                style = AppTypography.caption.copy(
                                    fontSize = 11.5.sp,
                                    color = AppColors.textMuted(isDark)
                                )
                            )
                        }
                    }

                    if (!secondaryBadge.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(accentColor.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = secondaryBadge,
                                style = AppTypography.badge.copy(color = accentColor)
                            )
                        }
                    }
                }

                HorizontalDivider(color = AppColors.divider(isDark))
            }
        }
    ) {
        if (isLoadingStops) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = accentColor,
                    strokeWidth = 2.4.dp,
                    modifier = Modifier.size(28.dp)
                )
            }
        } else {
            // 首幀直接定位於上車站（保留上方 1 站前導灰站提示列車來向）
            key(train.trainNumber, displayedStops.size) {
                val initialIndex = if (boardingIndex > 0) boardingIndex - 1 else 0
                val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp)
                ) {
                    itemsIndexed(displayedStops, key = { index, stop -> "${stop.station.id.raw}_$index" }) { index, stop ->
                val isFirst = index == 0
                val isLast = index == displayedStops.lastIndex
                val isJourneyEnd = stop.segmentRole == StopSegmentRole.BOARDING ||
                    stop.segmentRole == StopSegmentRole.ALIGHTING
                val isOutsideJourney = stop.segmentRole == StopSegmentRole.BEFORE_BOARDING ||
                    stop.segmentRole == StopSegmentRole.AFTER_ALIGHTING

                val lineAboveColor = when {
                    isFirst -> Color.Transparent
                    stop.segmentRole == StopSegmentRole.IN_JOURNEY || stop.segmentRole == StopSegmentRole.ALIGHTING ->
                        accentColor
                    else -> AppColors.textMuted(isDark).copy(alpha = 0.25f)
                }
                val lineBelowColor = when {
                    isLast -> Color.Transparent
                    stop.segmentRole == StopSegmentRole.BOARDING || stop.segmentRole == StopSegmentRole.IN_JOURNEY ->
                        accentColor
                    else -> AppColors.textMuted(isDark).copy(alpha = 0.25f)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (isOutsideJourney) 0.45f else 1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.width(56.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = if (stop.isStopping && stop.displayTime != null) {
                                stop.displayTime!!.format(timeFormatter)
                            } else {
                                "──"
                            },
                            style = AppTypography.timeSecondary.copy(
                                fontSize = if (isJourneyEnd) 16.sp else 14.5.sp,
                                fontWeight = if (isJourneyEnd) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isJourneyEnd -> accentColor
                                    stop.isStopping -> AppColors.textPrimary(isDark)
                                    else -> AppColors.textMuted(isDark)
                                }
                            )
                        )
                    }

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
                                    .background(accentColor.copy(alpha = 0.24f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(accentColor)
                                )
                            }
                        } else if (stop.isStopping) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isOutsideJourney) AppColors.textMuted(isDark)
                                        else accentColor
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
                            stop.segmentRole == StopSegmentRole.BOARDING -> RolePill("上車", accentColor)
                            stop.segmentRole == StopSegmentRole.ALIGHTING -> RolePill("下車", accentColor)
                            !stop.isStopping -> Text(
                                text = "不停靠",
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
        }
        }
    }
}

@Composable
private fun RolePill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = AppTypography.badge.copy(color = color)
        )
    }
}

@Composable
fun FareDetailSheet(
    originName: String,
    destinationName: String,
    fares: List<FareOption>,
    accentColor: Color,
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
                .padding(horizontal = 24.dp, vertical = 6.dp)
        ) {
            fares.forEachIndexed { index, fare ->
                if (index > 0) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = AppColors.divider(isDark)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = fare.displayName,
                        style = AppTypography.cardTitle.copy(color = AppColors.textPrimary(isDark))
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "全票",
                                style = AppTypography.caption.copy(color = AppColors.textMuted(isDark))
                            )
                            Text(
                                text = "\$${fare.fullPrice}",
                                style = AppTypography.timeSecondary.copy(color = accentColor)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "優待",
                                style = AppTypography.caption.copy(color = AppColors.textMuted(isDark))
                            )
                            Text(
                                text = "\$${fare.concessionPrice}",
                                style = AppTypography.timeSecondary.copy(color = AppColors.textSecondary(isDark))
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
