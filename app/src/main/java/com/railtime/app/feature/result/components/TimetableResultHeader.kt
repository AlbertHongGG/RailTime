package com.railtime.app.feature.result.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.railtime.app.core.designsystem.component.GlassIconButton
import com.railtime.app.core.designsystem.component.PremiumConfigHeader
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.domain.model.FareOption

/**
 * 查詢結果頁固定頂部看板（不隨下方班次列表捲動）：
 * 呈現起訖站、日期與班次摘要、收藏／篩選按鈕與「標準｜商務｜自由」完整票價條。
 */
@Composable
fun TimetableResultHeader(
    routeTitle: String,
    subtitle: String,
    isFavorite: Boolean,
    hasActiveFilter: Boolean,
    orderedFares: List<FareOption>,
    onToggleFavorite: () -> Unit,
    onOpenFilter: () -> Unit,
    onOpenFareDetail: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(AppColors.background(isDark))
    ) {
        PremiumConfigHeader(
            title = routeTitle,
            subtitle = subtitle,
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassIconButton(
                        icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "收藏路線",
                        tint = if (isFavorite) AppColors.danger else null,
                        onClick = onToggleFavorite
                    )
                    Box {
                        GlassIconButton(
                            icon = Icons.Rounded.Tune,
                            contentDescription = "篩選",
                            tint = if (hasActiveFilter) AppColors.thsrAccent else null,
                            onClick = onOpenFilter
                        )
                        if (hasActiveFilter) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 2.dp, end = 2.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(AppColors.thsrAccent)
                            )
                        }
                    }
                }
            }
        )

        if (orderedFares.isNotEmpty()) {
            FareSummaryBar(
                fares = orderedFares,
                onClick = onOpenFareDetail,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
            )
        }

        HorizontalDivider(
            thickness = 1.dp,
            color = AppColors.border(isDark)
        )
    }
}
