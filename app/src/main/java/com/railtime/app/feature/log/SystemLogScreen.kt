package com.railtime.app.feature.log

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.component.PremiumConfigHeader
import com.railtime.app.core.designsystem.component.PremiumEmptyState
import com.railtime.app.core.designsystem.notification.LocalNotificationController
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.core.logging.SystemLogManager
import com.railtime.app.domain.model.log.SystemLogEntry
import com.railtime.app.domain.model.log.SystemLogLevel
import com.railtime.app.domain.model.log.SystemLogSource
import com.railtime.app.feature.log.components.GenericLogViewerScaffold

/**
 * 系統通知日誌頁面（1:1 對齊 LensWise SystemNotificationLogScreen 排版與滑動抹除確認互動）。
 */
@Composable
fun SystemLogScreen(
    logManager: SystemLogManager,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val notificationController = LocalNotificationController.current
    val logs by logManager.logsFlow.collectAsState()

    GenericLogViewerScaffold(
        items = logs,
        onDeleteSingle = { entry ->
            logManager.delete(entry.id)
            notificationController.showInfo("已刪除該筆日誌", recordToLog = false)
        },
        onClearAll = {
            logManager.clearAll()
            notificationController.showSuccess("已清空系統通知日誌", recordToLog = false)
        },
        clearDrawerTitle = "CLEAR SYSTEM LOGS",
        modifier = modifier,
        header = {
            PremiumConfigHeader(
                title = "系統通知日誌",
                subtitle = "SYSTEM NOTIFICATION LOG"
            )
        },
        emptyState = {
            PremiumEmptyState(
                icon = Icons.Outlined.NotificationsNone,
                title = "尚無系統通知日誌",
                description = "應用程式通知與關鍵事件將自動紀錄於此"
            )
        },
        itemContent = { entry, isDragging, itemModifier ->
            SystemLogCard(
                entry = entry,
                isDark = isDark,
                modifier = itemModifier.alpha(if (isDragging) 0.3f else 1f)
            )
        }
    )
}

@Composable
private fun SystemLogCard(
    entry: SystemLogEntry,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val (levelColor, levelIcon) = when (entry.level) {
        SystemLogLevel.SUCCESS -> AppColors.success to Icons.Outlined.CheckCircleOutline
        SystemLogLevel.ERROR -> AppColors.danger to Icons.Outlined.ErrorOutline
        SystemLogLevel.WARNING -> AppColors.warning to Icons.Outlined.WarningAmber
        SystemLogLevel.INFO -> AppColors.info to Icons.Outlined.Info
    }

    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .shadow(
                elevation = if (isDark) 4.dp else 6.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.25f else 0.06f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.40f else 0.14f)
            )
            .clip(shape)
            .background(AppColors.surface(isDark))
            .border(width = 1.dp, color = AppColors.border(isDark), shape = shape)
            .padding(20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(levelColor.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = levelIcon,
                    contentDescription = entry.level.name,
                    tint = levelColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = entry.level.name,
                            style = AppTypography.sectionHeader.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = levelColor,
                                letterSpacing = 1.5.sp
                            )
                        )
                        if (entry.source != SystemLogSource.TOAST) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = entry.source.label,
                                style = AppTypography.caption.copy(
                                    fontSize = 11.sp,
                                    color = AppColors.textMuted(isDark)
                                )
                            )
                        }
                    }

                    Text(
                        text = entry.displayTime,
                        style = AppTypography.caption.copy(
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum",
                            color = if (isDark) Color.White.copy(alpha = 0.38f) else Color.Black.copy(alpha = 0.38f)
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = entry.message,
                    style = AppTypography.body.copy(
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        color = AppColors.textPrimary(isDark)
                    )
                )
            }
        }
    }
}
