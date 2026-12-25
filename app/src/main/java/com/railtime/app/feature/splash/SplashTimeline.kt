package com.railtime.app.feature.splash

import kotlin.math.abs

/**
 * 單一動畫幀之不可變渲染狀態快照。
 */
data class SplashFrameState(
    val logoAlpha: Float,
    val logoScale: Float,
    val textAlpha: Float,
    val textSlideOffsetDp: Float
)

/**
 * 純 Kotlin 啟動開屏時間軸計算器（零 Android / Compose 依賴，支援 100% JVM 單元測試）。
 * 1:1 還原 LensWise 旗艦開屏曲線與節奏：
 * - Logo：0.0~0.4 淡入、0.0~0.5 縮放 (0.9 → 1.0)
 * - 品牌字樣：0.4~0.9 Cinematic Unfold 自 -24dp 展開、0.5~0.9 淡入
 */
object SplashTimeline {
    const val ANIMATION_DURATION_MS = 2000
    const val HOLD_DURATION_MS = 400L
    const val EXIT_FADE_DURATION_MS = 400

    private const val LOGO_FADE_END = 0.4f
    private const val LOGO_SCALE_END = 0.5f
    private const val TEXT_UNFOLD_START = 0.4f
    private const val TEXT_UNFOLD_END = 0.9f
    private const val TEXT_FADE_START = 0.5f
    private const val TEXT_FADE_END = 0.9f
    private const val MAX_SLIDE_OFFSET_DP = -24f

    fun evaluate(rawProgress: Float): SplashFrameState {
        val t = rawProgress.coerceIn(0f, 1f)

        val logoAlpha = when {
            t >= LOGO_FADE_END -> 1f
            else -> easeOut(t / LOGO_FADE_END)
        }

        val logoScale = when {
            t >= LOGO_SCALE_END -> 1f
            else -> 0.9f + 0.1f * easeOutCubic(t / LOGO_SCALE_END)
        }

        val textUnfold = when {
            t <= TEXT_UNFOLD_START -> 0f
            t >= TEXT_UNFOLD_END -> 1f
            else -> easeOutCubic((t - TEXT_UNFOLD_START) / (TEXT_UNFOLD_END - TEXT_UNFOLD_START))
        }

        val textAlpha = when {
            t <= TEXT_FADE_START -> 0f
            t >= TEXT_FADE_END -> 1f
            else -> easeOut((t - TEXT_FADE_START) / (TEXT_FADE_END - TEXT_FADE_START))
        }

        return SplashFrameState(
            logoAlpha = logoAlpha,
            logoScale = logoScale,
            textAlpha = textAlpha,
            textSlideOffsetDp = MAX_SLIDE_OFFSET_DP * (1f - textUnfold)
        )
    }

    /** CubicBezier(0.215, 0.61, 0.355, 1.0) — 對應 LensWise / Flutter Curves.easeOutCubic */
    internal fun easeOutCubic(fraction: Float): Float =
        cubicBezierY(fraction.coerceIn(0f, 1f), 0.215f, 0.61f, 0.355f, 1.0f)

    /** CubicBezier(0.4, 0.0, 0.2, 1.0) — 對應 Compose FastOutSlowInEasing */
    internal fun easeOut(fraction: Float): Float =
        cubicBezierY(fraction.coerceIn(0f, 1f), 0.4f, 0.0f, 0.2f, 1.0f)

    private fun cubicBezierY(x: Float, p1x: Float, p1y: Float, p2x: Float, p2y: Float): Float {
        if (x <= 0f) return 0f
        if (x >= 1f) return 1f
        var low = 0f
        var high = 1f
        var mid = x
        repeat(16) {
            mid = (low + high) * 0.5f
            val bx = bezierCoord(mid, p1x, p2x)
            if (abs(bx - x) < 1e-5f) return@repeat
            if (bx < x) low = mid else high = mid
        }
        return bezierCoord(mid, p1y, p2y)
    }

    private fun bezierCoord(u: Float, p1: Float, p2: Float): Float {
        val inv = 1f - u
        return 3f * inv * inv * u * p1 + 3f * inv * u * u * p2 + u * u * u
    }
}
