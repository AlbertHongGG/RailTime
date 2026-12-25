package com.railtime.app.feature.log.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme

/**
 * API 日誌詳情頂部隨動看板（1:1 對齊 Mekuru LogInspectorHeader / LensWise ApiLogDetailHeader）：
 * - 無外框卡片、無上一頁按鈕（全站右滑返回）。
 * - 第一行：精簡標題 (20sp Bold) + 狀態碼徽章。
 * - 第二行：耗時 (ms) + 格式化時間戳記 (`yyyy/MM/dd HH:mm:ss`)。
 * - 右側：無背景、無邊框之輕量複製 `IconButton` (20dp 圖示)。
 */
@Composable
fun ApiLogDetailHeader(
    title: String,
    status: Int,
    isSuccess: Boolean,
    durationMs: Long,
    formattedTimestamp: String,
    onCopyLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val metaIconColor = if (isDark) Color.White.copy(alpha = 0.54f) else Color.Black.copy(alpha = 0.54f)
    val metaTextColor = if (isDark) Color.White.copy(alpha = 0.70f) else Color.Black.copy(alpha = 0.87f)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 20.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = AppTypography.cardTitle.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) Color.White else Color(0xFF1E293B)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(8.dp))
                ApiLogStatusBadge(status = status, isSuccess = isSuccess)
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = metaIconColor,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "$durationMs ms",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = metaTextColor
                )

                if (formattedTimestamp.isNotBlank()) {
                    Spacer(modifier = Modifier.width(16.dp))
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = metaIconColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = formattedTimestamp,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = metaTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        IconButton(onClick = onCopyLog) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = "複製完整日誌",
                tint = if (isDark) Color.White.copy(alpha = 0.70f) else AppColors.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun ApiLogStatusBadge(
    status: Int,
    isSuccess: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val (bg, fg) = if (isSuccess) {
        AppColors.success.copy(alpha = if (isDark) 0.20f else 0.14f) to
            if (isDark) Color(0xFF34D399) else Color(0xFF059669)
    } else {
        AppColors.danger.copy(alpha = if (isDark) 0.22f else 0.14f) to AppColors.danger
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (status > 0) "$status" else if (isSuccess) "OK" else "ERR",
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}
