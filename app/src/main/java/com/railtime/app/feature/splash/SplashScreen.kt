package com.railtime.app.feature.splash

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.railtime.app.R
import com.railtime.app.core.designsystem.theme.SplashTypography
import kotlinx.coroutines.delay

/**
 * RailTime 旗艦品牌啟動開屏動畫（1:1 對齊 LensWise）。
 * 開屏期間固定強制狀態列與導覽列為深色圖示，確保純白背景下的高可讀性。
 */
@Composable
fun SplashScreen(
    onAnimationFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = true
            controller.isAppearanceLightNavigationBars = true
        }
    }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = SplashTimeline.ANIMATION_DURATION_MS,
                easing = LinearEasing
            )
        )
        delay(SplashTimeline.HOLD_DURATION_MS)
        onAnimationFinished()
    }

    val frame = SplashTimeline.evaluate(progress.value)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SplashTypography.backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = R.drawable.app_logo),
                contentDescription = "RailTime Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(140.dp)
                    .scale(frame.logoScale)
                    .alpha(frame.logoAlpha)
            )

            Box(
                modifier = Modifier
                    .clipToBounds()
                    .alpha(frame.textAlpha)
                    .offset { IntOffset(0, frame.textSlideOffsetDp.dp.roundToPx()) }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 24.dp)
                ) {
                    Text(
                        text = "RailTime",
                        style = SplashTypography.titleStyle
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "RAIL TIMETABLE",
                        style = SplashTypography.subtitleStyle
                    )
                }
            }
        }
    }
}
