package com.railtime.app.feature.result.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.railtime.app.core.designsystem.component.GlassIconButton
import com.railtime.app.core.designsystem.component.PremiumConfigHeader
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.domain.model.FareOption

/**
 * 查詢結果頁固定頂部看板（無底部分隔線、不隨下方班次列表捲動）：
 * 提供收藏、強制重整（繞過當日快取）與動態篩選入口，全面使用運具品牌色 [accentColor]。
 */
@Composable
fun TimetableResultHeader(
    routeTitle: String,
    subtitle: String,
    accentColor: Color,
    isFavorite: Boolean,
    hasActiveFilter: Boolean,
    hasFilterSpecs: Boolean,
    displayFare: FareOption?,
    onRefresh: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenFilter: () -> Unit,
    onOpenFareDetail: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current

    PremiumConfigHeader(
        title = routeTitle,
        subtitle = subtitle,
        subtitleTrailing = if (displayFare != null) {
            {
                FareTagPill(
                    fare = displayFare,
                    accentColor = accentColor,
                    onClick = onOpenFareDetail
                )
            }
        } else {
            null
        },
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "重新整理",
                    onClick = onRefresh
                )
                GlassIconButton(
                    icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "收藏路線",
                    tint = if (isFavorite) AppColors.danger else null,
                    onClick = onToggleFavorite
                )
                if (hasFilterSpecs) {
                    Box {
                        GlassIconButton(
                            icon = Icons.Rounded.Tune,
                            contentDescription = "篩選",
                            tint = if (hasActiveFilter) accentColor else null,
                            onClick = onOpenFilter
                        )
                        if (hasActiveFilter) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 2.dp, end = 2.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                        }
                    }
                }
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .background(AppColors.background(isDark))
    )
}
