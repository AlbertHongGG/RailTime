package com.railtime.app.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

enum class ToastType { INFO, SUCCESS, WARNING, ERROR }

data class ToastMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val type: ToastType = ToastType.INFO,
    val durationMillis: Long = 2600L
)

class ToastController {
    private val _current = MutableStateFlow<ToastMessage?>(null)
    val current: StateFlow<ToastMessage?> = _current.asStateFlow()

    private val listeners = mutableListOf<(ToastType, String) -> Unit>()

    fun addListener(listener: (ToastType, String) -> Unit) {
        synchronized(listeners) {
            listeners.add(listener)
        }
    }

    fun show(text: String, type: ToastType = ToastType.INFO) {
        _current.value = ToastMessage(text = text, type = type)
        val snapshot = synchronized(listeners) { listeners.toList() }
        snapshot.forEach { it(type, text) }
    }

    fun showSuccess(text: String) = show(text, ToastType.SUCCESS)
    fun showWarning(text: String) = show(text, ToastType.WARNING)
    fun showError(text: String) = show(text, ToastType.ERROR)
    fun showInfo(text: String) = show(text, ToastType.INFO)

    fun dismiss(id: String) {
        if (_current.value?.id == id) {
            _current.value = null
        }
    }
}

val LocalToastController = staticCompositionLocalOf<ToastController> {
    error("No ToastController provided")
}

@Composable
fun GlobalToastOverlay(
    toastController: ToastController,
    content: @Composable () -> Unit
) {
    val toast by toastController.current.collectAsState()
    val isDark = LocalIsDarkTheme.current

    LaunchedEffect(toast?.id) {
        val active = toast ?: return@LaunchedEffect
        delay(active.durationMillis)
        toastController.dismiss(active.id)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        content()

        AnimatedVisibility(
            visible = toast != null,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp, start = 20.dp, end = 20.dp)
        ) {
            toast?.let { message ->
                val accent = when (message.type) {
                    ToastType.SUCCESS -> AppColors.success
                    ToastType.WARNING -> AppColors.warning
                    ToastType.ERROR -> AppColors.danger
                    ToastType.INFO -> AppColors.info
                }
                val icon = when (message.type) {
                    ToastType.SUCCESS -> Icons.Rounded.CheckCircle
                    ToastType.WARNING -> Icons.Rounded.Warning
                    ToastType.ERROR -> Icons.Rounded.Error
                    ToastType.INFO -> Icons.Rounded.Info
                }
                val shape = RoundedCornerShape(24.dp)

                Row(
                    modifier = Modifier
                        .shadow(
                            elevation = 16.dp,
                            shape = shape,
                            spotColor = Color.Black.copy(alpha = 0.28f)
                        )
                        .clip(shape)
                        .background(if (isDark) AppColors.surfaceElevatedDark else Color.White)
                        .border(BorderStroke(1.dp, AppColors.border(isDark)), shape)
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = message.text,
                        style = AppTypography.toastMessage.copy(color = AppColors.textPrimary(isDark))
                    )
                }
            }
        }
    }
}
