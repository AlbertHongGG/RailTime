package com.railtime.app.feature.log

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.component.PremiumEmptyState
import com.railtime.app.core.designsystem.component.RailPillTabBar
import com.railtime.app.core.designsystem.notification.LocalNotificationController
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.core.logging.ApiLogManager
import com.railtime.app.domain.model.log.ApiLogCategory
import com.railtime.app.domain.model.log.ApiLogSummary
import com.railtime.app.feature.log.components.GenericLogViewerScaffold

/**
 * API 網路日誌檢視頁（1:1 對齊 LensWise AiLogViewerScreen / Mekuru ApiLogListPage）：
 * - 無頂部大標題區塊，最上方直接呈現固定膠囊分頁列。
 * - 列表卡片單行精簡標題 + 單行時間與耗時，僅於錯誤時顯示紅色 ERROR 標籤。
 */
@Composable
fun ApiLogViewerScreen(
    apiLogManager: ApiLogManager,
    onNavigateToDetail: (logId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val notificationController = LocalNotificationController.current
    val allLogs by apiLogManager.logsFlow.collectAsState()
    val categories = remember { ApiLogCategory.entries }
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val currentCategory = categories[selectedTabIndex.coerceIn(0, categories.lastIndex)]

    val filteredLogs = remember(allLogs, currentCategory) {
        if (currentCategory == ApiLogCategory.ALL) allLogs
        else allLogs.filter { it.category == currentCategory }
    }

    val clearTitle = if (currentCategory == ApiLogCategory.ALL) {
        "CLEAR ALL API LOGS"
    } else {
        "CLEAR ${currentCategory.tabName} LOGS"
    }

    GenericLogViewerScaffold(
        items = filteredLogs,
        onDeleteSingle = { entry ->
            apiLogManager.delete(entry.id)
            notificationController.showInfo("已刪除 API 日誌")
        },
        onClearAll = {
            apiLogManager.clearByCategory(currentCategory)
            val msg = if (currentCategory == ApiLogCategory.ALL) {
                "已清空全部 API 日誌"
            } else {
                "已清空${currentCategory.tabName} API 日誌"
            }
            notificationController.showSuccess(msg)
        },
        clearDrawerTitle = clearTitle,
        modifier = modifier,
        header = {
            RailPillTabBar(
                items = categories,
                selectedIndex = selectedTabIndex,
                onItemSelected = { selectedTabIndex = it },
                itemTitle = { it.tabName },
                itemIcon = { category ->
                    when (category) {
                        ApiLogCategory.ALL -> Icons.Rounded.Apps
                        ApiLogCategory.THSR -> Icons.Rounded.DirectionsTransit
                        ApiLogCategory.TRA -> Icons.Rounded.Train
                        ApiLogCategory.TDX_AUTH -> Icons.Rounded.Key
                        ApiLogCategory.OTHER -> Icons.Rounded.Public
                    }
                },
                modifier = Modifier.padding(top = 6.dp)
            )
        },
        emptyState = {
            PremiumEmptyState(
                icon = when (currentCategory) {
                    ApiLogCategory.THSR -> Icons.Rounded.DirectionsTransit
                    ApiLogCategory.TRA -> Icons.Rounded.Train
                    ApiLogCategory.TDX_AUTH -> Icons.Rounded.Key
                    ApiLogCategory.OTHER -> Icons.Rounded.Public
                    ApiLogCategory.ALL -> Icons.Outlined.DataObject
                },
                title = currentCategory.emptyTitle,
                description = currentCategory.emptyDescription,
                accentColor = when (currentCategory) {
                    ApiLogCategory.THSR -> AppColors.thsrAccent
                    ApiLogCategory.TRA, ApiLogCategory.TDX_AUTH -> AppColors.traAccent
                    else -> AppColors.primary
                }
            )
        },
        itemContent = { entry, isDragging, itemModifier ->
            ApiLogCard(
                entry = entry,
                isDark = isDark,
                onClick = { onNavigateToDetail(entry.id) },
                modifier = itemModifier.alpha(if (isDragging) 0.3f else 1f)
            )
        }
    )
}

@Composable
private fun ApiLogCard(
    entry: ApiLogSummary,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isError = !entry.isSuccess
    val icon = when {
        isError -> Icons.Outlined.ErrorOutline
        entry.category == ApiLogCategory.THSR -> Icons.Rounded.DirectionsTransit
        entry.category == ApiLogCategory.TRA -> Icons.Rounded.Train
        entry.category == ApiLogCategory.TDX_AUTH -> Icons.Rounded.Key
        else -> Icons.Rounded.Public
    }
    val accent = when {
        isError -> AppColors.danger
        entry.category == ApiLogCategory.THSR -> AppColors.thsrAccent
        entry.category == ApiLogCategory.TRA || entry.category == ApiLogCategory.TDX_AUTH -> AppColors.traAccent
        else -> AppColors.primary
    }
    val shape = RoundedCornerShape(20.dp)
    val borderColor = if (isError) {
        AppColors.danger.copy(alpha = 0.35f)
    } else {
        AppColors.border(isDark)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .shadow(
                elevation = if (isDark) 4.dp else 6.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.25f else 0.06f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.40f else 0.12f)
            )
            .clip(shape)
            .background(AppColors.surface(isDark))
            .border(width = 1.dp, color = borderColor, shape = shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = entry.title,
                        style = AppTypography.cardTitle.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.textPrimary(isDark)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isError) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(AppColors.danger.copy(alpha = 0.15f))
                                .border(
                                    width = 1.dp,
                                    color = AppColors.danger.copy(alpha = 0.30f),
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "ERROR",
                                style = AppTypography.badge.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = AppColors.danger
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "${entry.displayTime} · ${entry.durationMs} ms",
                    style = AppTypography.caption.copy(
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum",
                        color = if (isDark) Color.White.copy(alpha = 0.54f) else Color.Black.copy(alpha = 0.45f)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = if (isDark) Color.White.copy(alpha = 0.30f) else Color.Black.copy(alpha = 0.26f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
