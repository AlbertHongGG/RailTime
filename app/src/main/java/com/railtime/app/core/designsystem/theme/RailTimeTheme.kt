package com.railtime.app.core.designsystem.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * 統一深淺色模式來源，避免元件直接呼叫 isSystemInDarkTheme() 導致使用者手動切換主題失效。
 */
val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val DarkColorScheme = darkColorScheme(
    primary = AppColors.primary,
    secondary = AppColors.secondary,
    background = AppColors.backgroundDark,
    surface = AppColors.surfaceDark,
    error = AppColors.danger,
    onPrimary = AppColors.textPrimaryDark,
    onBackground = AppColors.textPrimaryDark,
    onSurface = AppColors.textPrimaryDark
)

private val LightColorScheme = lightColorScheme(
    primary = AppColors.primary,
    secondary = AppColors.secondary,
    background = AppColors.backgroundLight,
    surface = AppColors.surfaceLight,
    error = AppColors.danger,
    onPrimary = AppColors.textPrimaryDark,
    onBackground = AppColors.textPrimaryLight,
    onSurface = AppColors.textPrimaryLight
)

@Composable
fun RailTimeTheme(
    isDark: Boolean = false,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
        MaterialTheme(
            colorScheme = if (isDark) DarkColorScheme else LightColorScheme,
            typography = RailTimeMaterialTypography,
            content = content
        )
    }
}
