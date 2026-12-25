package com.railtime.app.core.designsystem.notification

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 全域單槽通知覆蓋層（1:1 對齊 LensWise_Android GlobalNotificationOverlay）。
 */
@Composable
fun GlobalNotificationOverlay(
    notificationController: NotificationController,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val currentNotification by notificationController.currentNotification.collectAsState()
    val easeOutQuart = remember { CubicBezierEasing(0.25f, 1.0f, 0.5f, 1.0f) }

    Box(modifier = modifier.fillMaxSize()) {
        content()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 8.dp)
                .align(Alignment.TopCenter)
        ) {
            AnimatedContent(
                targetState = currentNotification,
                transitionSpec = {
                    if (initialState == null && targetState != null) {
                        (slideInVertically(
                            initialOffsetY = { -it },
                            animationSpec = tween(durationMillis = 280, easing = easeOutQuart)
                        ) + fadeIn(animationSpec = tween(280))) togetherWith fadeOut(animationSpec = tween(150))
                    } else if (initialState != null && targetState == null) {
                        fadeIn(animationSpec = tween(150)) togetherWith (slideOutVertically(
                            targetOffsetY = { -it },
                            animationSpec = tween(durationMillis = 220, easing = easeOutQuart)
                        ) + fadeOut(animationSpec = tween(220)))
                    } else {
                        (slideInVertically(
                            initialOffsetY = { -it / 3 },
                            animationSpec = tween(durationMillis = 240, easing = easeOutQuart)
                        ) + fadeIn(animationSpec = tween(240))) togetherWith (slideOutVertically(
                            targetOffsetY = { -it / 3 },
                            animationSpec = tween(durationMillis = 200, easing = easeOutQuart)
                        ) + fadeOut(animationSpec = tween(200)))
                    }
                },
                contentKey = { it?.id },
                label = "singleNotificationTransition"
            ) { notification ->
                if (notification != null) {
                    NotificationToast(
                        notification = notification,
                        onDismiss = { notificationController.dismiss() }
                    )
                }
            }
        }
    }
}
