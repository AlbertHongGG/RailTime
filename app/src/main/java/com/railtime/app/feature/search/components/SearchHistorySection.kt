package com.railtime.app.feature.search.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.domain.model.SearchHistoryEntry
import com.railtime.app.domain.model.StationId

private val HISTORY_CHIP_SHAPE = RoundedCornerShape(14.dp)

/**
 * 輕量最近查詢橫向膠囊列（依當前運具過濾）：
 * 點擊即可快速帶入該組起訖站，右上角提供一鍵清除。
 */
@Composable
fun SearchHistorySection(
    history: List<SearchHistoryEntry>,
    accentColor: Color,
    resolveStationName: (StationId) -> String,
    onHistoryClick: (SearchHistoryEntry) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (history.isEmpty()) return
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current

    androidx.compose.foundation.layout.Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 30.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "最近查詢",
                style = AppTypography.sectionHeader.copy(
                    color = if (isDark) Color.White.copy(alpha = 0.54f) else Color(0xFF64748B)
                )
            )
            Text(
                text = "清除",
                style = AppTypography.caption.copy(
                    color = AppColors.textMuted(isDark),
                    fontWeight = FontWeight.Medium
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClearAll)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            history.forEach { entry ->
                val label = "${resolveStationName(entry.originStationId)} → ${resolveStationName(entry.destinationStationId)}"
                Surface(
                    shape = HISTORY_CHIP_SHAPE,
                    color = AppColors.surface(isDark),
                    border = BorderStroke(1.dp, AppColors.border(isDark)),
                    modifier = Modifier
                        .clip(HISTORY_CHIP_SHAPE)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onHistoryClick(entry)
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .background(Color.Transparent)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = AppTypography.body.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = AppColors.textPrimary(isDark)
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
