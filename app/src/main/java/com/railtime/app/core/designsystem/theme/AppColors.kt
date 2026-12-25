package com.railtime.app.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * RailTime 全域色彩代幣，延續 LensWise 與 EquityTracker 的深空藍／柔灰白極簡質感，
 * 並以克制的運具點綴色區分高鐵與未來台鐵。
 */
object AppColors {
    // Backgrounds
    val backgroundDark = Color(0xFF0F111A)   // Deep Void Blue
    val backgroundLight = Color(0xFFF5F7FA)  // Soft Grey-White

    // Surfaces (Cards & Sheets)
    val surfaceDark = Color(0xFF1E2130)
    val sheetDark = Color(0xFF181B28)
    val surfaceElevatedDark = Color(0xFF25293B)
    val surfaceLight = Color(0xFFFFFFFF)
    val surfaceElevatedLight = Color(0xFFF1F5F9)

    // Core Neutral Accents
    val primary = Color(0xFF475569)          // Muted Slate 600
    val primaryDark = Color(0xFF334155)      // Slate 700
    val secondary = Color(0xFF94A3B8)        // Slate 400

    // Rail Operator Accents (subtle, high-craft)
    val thsrAccent = Color(0xFFEA580C)       // Refined THSR Burnt Orange
    val thsrAccentSoft = Color(0xFFF97316)
    val traAccent = Color(0xFF2563EB)        // Refined TRA Rail Blue (reserved for Phase 6)

    // Semantic Accents
    val success = Color(0xFF10B981)          // Emerald
    val danger = Color(0xFFEF4444)           // Red Accent
    val warning = Color(0xFFF59E0B)          // Amber
    val info = Color(0xFF3B82F6)             // Blue

    // Text
    val textPrimaryDark = Color(0xFFFFFFFF)
    val textSecondaryDark = Color(0xFFAAB2C8)
    val textMutedDark = Color(0xFF6B738C)

    val textPrimaryLight = Color(0xFF1A1D2B)
    val textSecondaryLight = Color(0xFF6E768C)
    val textMutedLight = Color(0xFF94A3B8)

    // Borders & Dividers
    val borderLight = Color(0x0D000000)      // Black 5%
    val borderDark = Color(0x14FFFFFF)       // White 8%
    val dividerLight = Color(0x0F000000)     // Black 6%
    val dividerDark = Color(0x0DFFFFFF)      // White 5%

    fun background(isDark: Boolean): Color = if (isDark) backgroundDark else backgroundLight
    fun surface(isDark: Boolean): Color = if (isDark) surfaceDark else surfaceLight
    fun sheet(isDark: Boolean): Color = if (isDark) sheetDark else surfaceLight
    fun surfaceElevated(isDark: Boolean): Color = if (isDark) surfaceElevatedDark else surfaceElevatedLight
    fun textPrimary(isDark: Boolean): Color = if (isDark) textPrimaryDark else textPrimaryLight
    fun textSecondary(isDark: Boolean): Color = if (isDark) textSecondaryDark else textSecondaryLight
    fun textMuted(isDark: Boolean): Color = if (isDark) textMutedDark else textMutedLight
    fun border(isDark: Boolean): Color = if (isDark) borderDark else borderLight
    fun divider(isDark: Boolean): Color = if (isDark) dividerDark else dividerLight
}
