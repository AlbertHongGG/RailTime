package com.railtime.app.feature.result.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.domain.model.FareOption

private val FARE_TAG_SHAPE = RoundedCornerShape(10.dp)

/**
 * 結果頁固定看板用獨立票價 Tag 列：
 * 依序呈現標準、商務、自由等獨立膠囊標籤，點擊任一 Tag 開啟全票／優待票完整明細。
 */
@Composable
fun FareTagRow(
    fares: List<FareOption>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (fares.isEmpty()) return
    val isDark = LocalIsDarkTheme.current
    val surfaceColor = AppColors.surface(isDark)
    val borderColor = AppColors.border(isDark)
    val labelColor = AppColors.textPrimary(isDark)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        fares.forEachIndexed { index, fare ->
            Row(
                modifier = Modifier
                    .clip(FARE_TAG_SHAPE)
                    .background(surfaceColor)
                    .border(BorderStroke(1.dp, borderColor), FARE_TAG_SHAPE)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (index == 0) {
                    Icon(
                        imageVector = Icons.Rounded.ConfirmationNumber,
                        contentDescription = null,
                        tint = AppColors.thsrAccent,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                }
                Text(
                    text = "${fare.cabin.shortName} \$${fare.fullPrice}",
                    style = AppTypography.caption.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                        color = labelColor
                    ),
                    maxLines = 1
                )
            }
        }
    }
}
