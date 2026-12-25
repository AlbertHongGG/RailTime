package com.railtime.app.core.designsystem.picker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.sheet.RailFixedSheet
import com.railtime.app.core.designsystem.sheet.RailSheetHandle
import com.railtime.app.core.designsystem.sheet.RailSheetHeader
import com.railtime.app.core.designsystem.sheet.SheetHeaderAction
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/**
 * 對齊 EquityTracker / LensWise 風格的平滑吸附滾輪選擇器。
 */
@Composable
fun <T> WheelPicker(
    items: List<T>,
    selectedIndex: Int,
    onSelectedIndexChanged: (Int) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    itemHeight: Dp = 44.dp,
    visibleCount: Int = 5
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val safeIndex = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val paddingItems = visibleCount / 2

    val centeredIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
            layoutInfo.visibleItemsInfo
                .minByOrNull { abs((it.offset + it.size / 2) - viewportCenter) }
                ?.index ?: safeIndex
        }
    }

    LaunchedEffect(centeredIndex) {
        if (centeredIndex in items.indices && centeredIndex != selectedIndex) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSelectedIndexChanged(centeredIndex)
        }
    }

    val sheetBg = AppColors.sheet(isDark)

    Box(
        modifier = modifier.height(itemHeight * visibleCount),
        contentAlignment = Alignment.Center
    ) {
        // Center highlight bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (isDark) Color.White.copy(alpha = 0.08f)
                    else Color.Black.copy(alpha = 0.05f)
                )
        )

        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = itemHeight * paddingItems),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(items.size) { index ->
                val isSelected = index == centeredIndex
                val distance = abs(index - centeredIndex)
                val alpha = when (distance) {
                    0 -> 1f
                    1 -> 0.55f
                    else -> 0.25f
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label(items[index]),
                        style = if (isSelected) {
                            AppTypography.wheelSelected.copy(color = AppColors.textPrimary(isDark))
                        } else {
                            AppTypography.wheelUnselected.copy(color = AppColors.textSecondary(isDark))
                        },
                        modifier = Modifier.alpha(alpha)
                    )
                }
            }
        }

        // Top & Bottom gradient fade mask
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight * 1.4f)
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(sheetBg, Color.Transparent)))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight * 1.4f)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, sheetBg)))
        )
    }
}

/**
 * 出發時間選擇下拉面板（時／分雙滾輪 + 左側一鍵重置「現在」）。
 */
@Composable
fun TimePickerSheet(
    initialTime: LocalTime,
    nowTime: LocalTime,
    onConfirm: (LocalTime) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val hours = remember { (0..23).toList() }
    val minutes = remember { (0..55 step 5).toList() }

    var selectedHour by remember { mutableIntStateOf(initialTime.hour) }
    var selectedMinuteIndex by remember {
        mutableIntStateOf((initialTime.minute / 5).coerceIn(0, minutes.lastIndex))
    }

    RailFixedSheet(
        onDismissRequest = onDismiss,
        headerContent = { dragModifier ->
            Column(modifier = Modifier.fillMaxWidth().then(dragModifier)) {
                RailSheetHandle()
                RailSheetHeader(
                    title = "選擇出發時間",
                    leadingAction = SheetHeaderAction(
                        icon = Icons.Rounded.Schedule,
                        contentDescription = "設為現在時間",
                        onClick = {
                            onConfirm(nowTime)
                        }
                    ),
                    onConfirm = {
                        onConfirm(LocalTime.of(selectedHour, minutes[selectedMinuteIndex]))
                    },
                    confirmColor = AppColors.thsrAccent
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                WheelPicker(
                    items = hours,
                    selectedIndex = selectedHour,
                    onSelectedIndexChanged = { selectedHour = it },
                    label = { "%02d".format(it) },
                    modifier = Modifier.width(104.dp)
                )
                Text(
                    text = ":",
                    style = AppTypography.wheelSelected.copy(color = AppColors.textSecondary(isDark)),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                WheelPicker(
                    items = minutes,
                    selectedIndex = selectedMinuteIndex,
                    onSelectedIndexChanged = { selectedMinuteIndex = it },
                    label = { "%02d".format(it) },
                    modifier = Modifier.width(104.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * 日期月曆選擇下拉面板（對齊 EquityTracker PremiumCalendarPicker 風格）。
 */
@Composable
fun CalendarPickerSheet(
    initialDate: LocalDate,
    today: LocalDate,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    var selectedDate by remember { mutableStateOf(initialDate) }
    var displayedMonth by remember { mutableStateOf(YearMonth.from(initialDate)) }
    val monthFormatter = remember { DateTimeFormatter.ofPattern("yyyy 年 MM 月") }
    val weekdays = remember { listOf("日", "一", "二", "三", "四", "五", "六") }

    RailFixedSheet(
        onDismissRequest = onDismiss,
        headerContent = { dragModifier ->
            Column(modifier = Modifier.fillMaxWidth().then(dragModifier)) {
                RailSheetHandle()
                RailSheetHeader(
                    title = "選擇乘車日期",
                    leadingAction = SheetHeaderAction(
                        icon = Icons.Rounded.Today,
                        contentDescription = "回到今天",
                        onClick = {
                            selectedDate = today
                            displayedMonth = YearMonth.from(today)
                        }
                    ),
                    onConfirm = { onConfirm(selectedDate) },
                    confirmColor = AppColors.thsrAccent
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Month switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(AppColors.surfaceElevated(isDark))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            displayedMonth = displayedMonth.minusMonths(1)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "上個月",
                        tint = AppColors.textPrimary(isDark)
                    )
                }

                Text(
                    text = displayedMonth.format(monthFormatter),
                    style = AppTypography.cardTitle.copy(color = AppColors.textPrimary(isDark))
                )

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(AppColors.surfaceElevated(isDark))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            displayedMonth = displayedMonth.plusMonths(1)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "下個月",
                        tint = AppColors.textPrimary(isDark)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Weekday headers
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdays.forEach { day ->
                    Text(
                        text = day,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = AppTypography.caption.copy(
                            color = AppColors.textMuted(isDark),
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Days grid
            val firstDayOfMonth = displayedMonth.atDay(1)
            val startOffset = firstDayOfMonth.dayOfWeek.value % 7 // Sunday = 0
            val totalDays = displayedMonth.lengthOfMonth()
            val totalCells = ((startOffset + totalDays + 6) / 7) * 7
            val rows = totalCells / 7

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (row in 0 until rows) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (col in 0 until 7) {
                            val cellIndex = row * 7 + col
                            val dayNum = cellIndex - startOffset + 1
                            if (dayNum in 1..totalDays) {
                                val cellDate = displayedMonth.atDay(dayNum)
                                val isSelected = cellDate == selectedDate
                                val isToday = cellDate == today
                                val isPast = cellDate.isBefore(today)

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1.15f)
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            when {
                                                isSelected -> AppColors.thsrAccent
                                                isToday -> AppColors.thsrAccent.copy(alpha = 0.14f)
                                                else -> Color.Transparent
                                            }
                                        )
                                        .clickable(enabled = !isPast) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedDate = cellDate
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = dayNum.toString(),
                                        style = AppTypography.body.copy(
                                            fontSize = 14.sp,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                            fontFeatureSettings = "tnum",
                                            color = when {
                                                isSelected -> Color.White
                                                isPast -> AppColors.textMuted(isDark).copy(alpha = 0.35f)
                                                isToday -> AppColors.thsrAccent
                                                else -> AppColors.textPrimary(isDark)
                                            }
                                        )
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
