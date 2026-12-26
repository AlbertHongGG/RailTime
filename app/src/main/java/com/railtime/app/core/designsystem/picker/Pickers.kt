package com.railtime.app.core.designsystem.picker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import com.railtime.app.core.designsystem.theme.LocalAccentColor
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs

private const val CALENDAR_INITIAL_PAGE = 500
private const val CALENDAR_TOTAL_PAGES = 1000
private const val CALENDAR_FIXED_ROWS = 6
private const val CALENDAR_CELLS_PER_MONTH = CALENDAR_FIXED_ROWS * 7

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
                        onClick = { onConfirm(nowTime) }
                    ),
                    onConfirm = {
                        onConfirm(LocalTime.of(selectedHour, minutes[selectedMinuteIndex]))
                    },
                    confirmColor = LocalAccentColor.current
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

private data class CalendarDayCell(
    val date: LocalDate,
    val isCurrentMonth: Boolean
)

/**
 * 日期月曆選擇下拉面板（1:1 對齊 EquityTracker PremiumCalendarPicker）：
 * - 上下月切換鈕為無背景純淨 IconButton。
 * - 固定 6 行 × 7 欄（42 格，含前後月淡色補位日期）與固定高度，跨月切換絕不造成版面收縮跳動。
 * - 支援左右滑動換月及點擊前後月日期自動切頁。
 */
@Composable
fun CalendarPickerSheet(
    initialDate: LocalDate,
    today: LocalDate,
    maxDaysAhead: Int = 29,
    accentColor: Color = LocalAccentColor.current,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val maxDate = remember(today, maxDaysAhead) { today.plusDays(maxDaysAhead.toLong()) }

    val baseMonth = remember(initialDate) { YearMonth.from(initialDate) }
    var selectedDate by remember(initialDate) { mutableStateOf(initialDate) }
    val pagerState = rememberPagerState(
        initialPage = CALENDAR_INITIAL_PAGE,
        pageCount = { CALENDAR_TOTAL_PAGES }
    )

    val displayedMonth by remember {
        derivedStateOf {
            baseMonth.plusMonths((pagerState.currentPage - CALENDAR_INITIAL_PAGE).toLong())
        }
    }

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
                            val monthDiff = ChronoUnit.MONTHS.between(baseMonth, YearMonth.from(today)).toInt()
                            val targetPage = (CALENDAR_INITIAL_PAGE + monthDiff)
                                .coerceIn(0, CALENDAR_TOTAL_PAGES - 1)
                            scope.launch { pagerState.animateScrollToPage(targetPage) }
                        }
                    ),
                    onConfirm = { onConfirm(selectedDate) },
                    confirmColor = accentColor
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // 無背景純淨上下月切換列（對齊 EquityTracker）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "上個月",
                        tint = AppColors.textPrimary(isDark)
                    )
                }

                Text(
                    text = displayedMonth.format(monthFormatter),
                    style = AppTypography.cardTitle.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp,
                        color = AppColors.textPrimary(isDark)
                    )
                )

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            pagerState.animateScrollToPage(
                                (pagerState.currentPage + 1).coerceAtMost(CALENDAR_TOTAL_PAGES - 1)
                            )
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "下個月",
                        tint = AppColors.textPrimary(isDark)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 星期標頭
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdays.forEach { day ->
                    Text(
                        text = day,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = AppTypography.caption.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) Color.White.copy(alpha = 0.54f) else Color.Black.copy(alpha = 0.50f)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 固定 6 行高度之 HorizontalPager，確保跨月切換零高度收縮抖動
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(288.dp)
            ) { page ->
                val pageMonth = baseMonth.plusMonths((page - CALENDAR_INITIAL_PAGE).toLong())
                val cells = remember(pageMonth) { buildFixedSixRowCells(pageMonth) }

                Column(modifier = Modifier.fillMaxSize()) {
                    for (row in 0 until CALENDAR_FIXED_ROWS) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            for (col in 0 until 7) {
                                val cell = cells[row * 7 + col]
                                val isDisabled = cell.date.isBefore(today) || cell.date.isAfter(maxDate)
                                CalendarDayItem(
                                    cell = cell,
                                    isSelected = cell.date == selectedDate,
                                    isToday = cell.date == today,
                                    isDisabled = isDisabled,
                                    isDark = isDark,
                                    accentColor = accentColor,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedDate = cell.date
                                        if (!cell.isCurrentMonth) {
                                            val delta = if (cell.date.isBefore(pageMonth.atDay(1))) -1 else 1
                                            val nextPage = (page + delta).coerceIn(0, CALENDAR_TOTAL_PAGES - 1)
                                            scope.launch { pagerState.animateScrollToPage(nextPage) }
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

private fun buildFixedSixRowCells(month: YearMonth): List<CalendarDayCell> {
    val firstDay = month.atDay(1)
    val startOffset = firstDay.dayOfWeek.value % 7 // Sunday = 0
    val daysInMonth = month.lengthOfMonth()
    val prevMonth = month.minusMonths(1)
    val prevMonthDays = prevMonth.lengthOfMonth()
    val nextMonth = month.plusMonths(1)

    val cells = ArrayList<CalendarDayCell>(CALENDAR_CELLS_PER_MONTH)
    for (i in 0 until startOffset) {
        val day = prevMonthDays - startOffset + i + 1
        cells.add(CalendarDayCell(date = prevMonth.atDay(day), isCurrentMonth = false))
    }
    for (day in 1..daysInMonth) {
        cells.add(CalendarDayCell(date = month.atDay(day), isCurrentMonth = true))
    }
    val remaining = CALENDAR_CELLS_PER_MONTH - cells.size
    for (day in 1..remaining) {
        cells.add(CalendarDayCell(date = nextMonth.atDay(day), isCurrentMonth = false))
    }
    return cells
}

@Composable
private fun CalendarDayItem(
    cell: CalendarDayCell,
    isSelected: Boolean,
    isToday: Boolean,
    isDisabled: Boolean,
    isDark: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    val textColor = when {
        isSelected -> Color.White
        isDisabled -> AppColors.textMuted(isDark).copy(alpha = 0.28f)
        !cell.isCurrentMonth -> if (isDark) Color.White.copy(alpha = 0.26f) else Color.Black.copy(alpha = 0.26f)
        isToday -> accentColor
        else -> AppColors.textPrimary(isDark)
    }

    val cellModifier = modifier
        .padding(3.dp)
        .then(
            if (isSelected) {
                Modifier.shadow(
                    elevation = 4.dp,
                    shape = shape,
                    ambientColor = accentColor.copy(alpha = 0.25f),
                    spotColor = accentColor.copy(alpha = 0.35f)
                )
            } else {
                Modifier
            }
        )
        .clip(shape)
        .background(if (isSelected) accentColor else Color.Transparent)
        .then(
            if (!isSelected && isToday) {
                Modifier.border(
                    BorderStroke(1.5.dp, accentColor.copy(alpha = 0.55f)),
                    shape
                )
            } else {
                Modifier
            }
        )
        .clickable(enabled = !isDisabled, onClick = onClick)

    Box(
        modifier = cellModifier,
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = cell.date.dayOfMonth.toString(),
            style = AppTypography.body.copy(
                fontSize = 15.sp,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                fontFeatureSettings = "tnum",
                color = textColor
            )
        )
    }
}
