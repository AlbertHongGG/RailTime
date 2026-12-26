package com.railtime.app.feature.search.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.core.designsystem.theme.TransitUiMeta
import com.railtime.app.domain.model.FavoriteRoute
import com.railtime.app.domain.model.StationId

private val FAVORITE_CARD_SHAPE = RoundedCornerShape(20.dp)

/**
 * 全寬分組卡片式常用路線清單：
 * 點擊將起訖站帶入上方搜尋表單（不覆蓋已選日期／時間），
 * 並以對應運具品牌色標示目前表單已套用之路線。
 */
@Composable
fun FavoriteRoutesSection(
    favorites: List<FavoriteRoute>,
    activeOriginId: StationId,
    activeDestinationId: StationId,
    resolveStationName: (StationId) -> String,
    onFavoriteClick: (FavoriteRoute) -> Unit,
    onRemoveClick: (FavoriteRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    if (favorites.isEmpty()) return
    val isDark = LocalIsDarkTheme.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "常用路線",
            style = AppTypography.sectionHeader.copy(
                color = if (isDark) Color.White.copy(alpha = 0.54f) else Color(0xFF64748B)
            ),
            modifier = Modifier.padding(start = 14.dp, bottom = 8.dp, top = 24.dp)
        )

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (isDark) 4.dp else 8.dp,
                    shape = FAVORITE_CARD_SHAPE,
                    spotColor = if (isDark) Color.Black.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.08f)
                ),
            shape = FAVORITE_CARD_SHAPE,
            color = AppColors.surface(isDark),
            border = BorderStroke(1.dp, AppColors.border(isDark))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                favorites.forEachIndexed { index, fav ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                            thickness = 1.dp,
                            color = AppColors.divider(isDark)
                        )
                    }
                    val isApplied = fav.originStationId == activeOriginId &&
                        fav.destinationStationId == activeDestinationId
                    val accent = TransitUiMeta.accentColorOf(fav.operator)
                    val icon = TransitUiMeta.iconOf(fav.operator)
                    FavoriteRouteRow(
                        routeText = "${resolveStationName(fav.originStationId)} → ${resolveStationName(fav.destinationStationId)}",
                        icon = icon,
                        accentColor = accent,
                        isApplied = isApplied,
                        onClick = { onFavoriteClick(fav) },
                        onRemove = { onRemoveClick(fav) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoriteRouteRow(
    routeText: String,
    icon: ImageVector,
    accentColor: Color,
    isApplied: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(
                    color = accentColor.copy(alpha = if (isDark) 0.18f else 0.12f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(19.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Text(
            text = routeText,
            style = AppTypography.tileTitle.copy(
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isApplied) accentColor else AppColors.textPrimary(isDark)
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "移除常用路線",
                tint = AppColors.textMuted(isDark),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
