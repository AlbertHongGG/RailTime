package com.railtime.app.core.designsystem.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme

/**
 * 下拉式選項面板之資料項目（1:1 對齊 Mekuru `AppBottomSheetItemData`）。
 */
data class RailOptionItem<T>(
    val value: T,
    val title: String,
    val icon: ImageVector,
    val subtitle: String? = null
)

/**
 * 全 App 下拉式面板共用的單列動作元件（1:1 對齊 Mekuru `AppSheetActionTile`）。
 */
@Composable
fun RailSheetActionTile(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    isDestructive: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    val isDark = LocalIsDarkTheme.current
    val accentColor = if (isDestructive) AppColors.danger else AppColors.primary
    val titleColor = when {
        isDestructive -> AppColors.danger
        isDark -> Color.White
        else -> Color(0xDD000000)
    }
    val secondaryTextColor = if (isDark) Color.White.copy(alpha = 0.54f) else Color.Black.copy(alpha = 0.54f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(
                horizontal = 8.dp,
                vertical = if (subtitle != null) 14.dp else 10.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(accentColor.copy(alpha = 0.10f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppTypography.tileTitle.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor
                )
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = AppTypography.caption.copy(
                        fontSize = 13.sp,
                        color = secondaryTextColor
                    )
                )
            }
        }

        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * 全 App 統一單選下拉面板（1:1 對齊 Mekuru `AppBottomSheet` 視覺）：
 * - 置中緊湊標題（無底線、無冗餘確認鈕）
 * - 點擊即套用並關閉面板
 */
@Composable
fun <T> RailOptionBottomSheet(
    title: String,
    items: List<RailOptionItem<T>>,
    selectedValue: T,
    onItemSelected: (T) -> Unit,
    onDismissRequest: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current

    RailFixedSheet(
        onDismissRequest = onDismissRequest,
        headerContent = { dragModifier ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(dragModifier),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RailSheetHandle()
                Text(
                    text = title,
                    style = AppTypography.cardTitle.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                        color = if (isDark) Color.White.copy(alpha = 0.60f) else Color.Black.copy(alpha = 0.50f)
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 10.dp)
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            items.forEach { item ->
                val isSelected = item.value == selectedValue
                RailSheetActionTile(
                    icon = item.icon,
                    title = item.title,
                    subtitle = item.subtitle,
                    trailing = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "已選擇",
                                tint = AppColors.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        onItemSelected(item.value)
                        onDismissRequest()
                    }
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
