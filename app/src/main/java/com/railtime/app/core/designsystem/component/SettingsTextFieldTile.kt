package com.railtime.app.core.designsystem.component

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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme

/**
 * 設定頁卡片專用輸入列（對齊 EquityTracker SettingsTextFieldTile）：
 * 內嵌於 [SettingsSection] 中，支援圖示、標題、遮罩與明文切換。
 */
@Composable
fun SettingsTextFieldTile(
    icon: ImageVector,
    iconColor: Color,
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    obscureText: Boolean = false,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Next
) {
    val isDark = LocalIsDarkTheme.current
    var isHidden by remember(obscureText) { mutableStateOf(obscureText) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(
                    color = iconColor.copy(alpha = if (isDark) 0.18f else 0.12f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = AppTypography.caption.copy(
                    fontSize = 11.5.sp,
                    color = AppColors.textMuted(isDark)
                )
            )
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                singleLine = true,
                textStyle = AppTypography.body.copy(
                    fontSize = 15.sp,
                    color = AppColors.textPrimary(isDark)
                ),
                cursorBrush = SolidColor(iconColor),
                visualTransformation = if (isHidden) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (obscureText) KeyboardType.Password else KeyboardType.Ascii,
                    imeAction = imeAction
                ),
                decorationBox = { innerTextField ->
                    Box(modifier = Modifier.padding(top = 3.dp)) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = AppTypography.body.copy(
                                    fontSize = 15.sp,
                                    color = AppColors.textMuted(isDark).copy(alpha = 0.65f)
                                )
                            )
                        }
                        innerTextField()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (obscureText) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(enabled = enabled) { isHidden = !isHidden },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (isHidden) "顯示金鑰" else "隱藏金鑰",
                    tint = AppColors.textMuted(isDark),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
