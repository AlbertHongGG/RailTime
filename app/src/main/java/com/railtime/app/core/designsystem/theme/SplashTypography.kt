package com.railtime.app.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 啟動開屏專屬品牌排版規範（對齊 LensWise）。
 * 採用系統原生 Sans-Serif，確保第 0 毫秒即時確定渲染，避免 Google Fonts 非同步載入造成閃爍跳動。
 */
object SplashTypography {
    val backgroundColor = Color.White

    val titleStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 36.sp,
        fontWeight = FontWeight.Bold,
        color = Color(0xFF1D1D1F),
        letterSpacing = 2.0.sp
    )

    val subtitleStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = Color(0xFF86868B),
        letterSpacing = 6.0.sp
    )
}
