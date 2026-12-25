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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.component.GlassIconButton
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme

/**
 * API 日誌詳情頂部看板（無返回按鈕，右滑返回；右側提供一鍵複製完整 JSON）。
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
    val metaColor = AppColors.textSecondary(isDark)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = AppTypography.cardTitle.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.textPrimary(isDark)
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
                    tint = metaColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "$durationMs ms",
                    style = AppTypography.caption.copy(
                        fontFeatureSettings = "tnum",
                        color = metaColor
                    )
                )

                if (formattedTimestamp.isNotBlank()) {
                    Spacer(modifier = Modifier.width(14.dp))
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = metaColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = formattedTimestamp,
                        style = AppTypography.caption.copy(
                            fontFeatureSettings = "tnum",
                            color = metaColor
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        GlassIconButton(
            icon = Icons.Outlined.ContentCopy,
            contentDescription = "複製完整日誌",
            onClick = onCopyLog
        )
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
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (status > 0) "$status" else "ERR",
            style = AppTypography.badge.copy(color = fg)
        )
    }
}
