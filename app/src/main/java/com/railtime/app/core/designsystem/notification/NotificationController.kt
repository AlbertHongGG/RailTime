package com.railtime.app.core.designsystem.notification

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 全域單槽通知控制器（對齊 LensWise_Android Single-Slot NotificationController）。
 *
 * - 單一槽位：同一時間螢幕至多僅顯示一則通知。
 * - 即時搶佔覆蓋：新通知到達時取消舊倒數並重新計時。
 * - 支援 [recordToLog] 開關：系統日誌頁自身刪除/清空時可不反向寫回日誌，杜絕自我寫入迴圈。
 */
class NotificationController(
    dispatcher: CoroutineDispatcher = defaultDispatcher()
) {
    fun interface NotificationListener {
        fun onNotificationPosted(type: NotificationType, message: String)
    }

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private var dismissJob: Job? = null
    private val listeners = mutableListOf<NotificationListener>()

    private val _currentNotification = MutableStateFlow<AppNotification?>(null)
    val currentNotification: StateFlow<AppNotification?> = _currentNotification.asStateFlow()

    fun addListener(listener: NotificationListener) {
        synchronized(listeners) {
            listeners.add(listener)
        }
    }

    private fun postNotification(
        notification: AppNotification,
        recordToLog: Boolean
    ) {
        dismissJob?.cancel()
        _currentNotification.value = notification

        if (recordToLog) {
            val snapshot = synchronized(listeners) { listeners.toList() }
            snapshot.forEach {
                runCatching { it.onNotificationPosted(notification.type, notification.message) }
            }
        }

        dismissJob = scope.launch {
            delay(notification.durationMs)
            if (_currentNotification.value?.id == notification.id) {
                _currentNotification.value = null
            }
        }
    }

    fun dismiss() {
        dismissJob?.cancel()
        _currentNotification.value = null
    }

    fun showSuccess(
        message: String,
        durationMs: Long = AppNotification.DEFAULT_DURATION_MS,
        recordToLog: Boolean = true
    ) {
        postNotification(
            AppNotification(
                type = NotificationType.SUCCESS,
                message = message,
                durationMs = durationMs
            ),
            recordToLog = recordToLog
        )
    }

    fun showError(
        message: String,
        durationMs: Long = AppNotification.ERROR_DURATION_MS,
        recordToLog: Boolean = true
    ) {
        postNotification(
            AppNotification(
                type = NotificationType.ERROR,
                message = message,
                durationMs = durationMs
            ),
            recordToLog = recordToLog
        )
    }

    fun showWarning(
        message: String,
        durationMs: Long = AppNotification.DEFAULT_DURATION_MS,
        recordToLog: Boolean = true
    ) {
        postNotification(
            AppNotification(
                type = NotificationType.WARNING,
                message = message,
                durationMs = durationMs
            ),
            recordToLog = recordToLog
        )
    }

    fun showInfo(
        message: String,
        durationMs: Long = AppNotification.DEFAULT_DURATION_MS,
        recordToLog: Boolean = true
    ) {
        postNotification(
            AppNotification(
                type = NotificationType.INFO,
                message = message,
                durationMs = durationMs
            ),
            recordToLog = recordToLog
        )
    }

    companion object {
        private fun defaultDispatcher(): CoroutineDispatcher = try {
            val d = Dispatchers.Main.immediate
            d.isDispatchNeeded(kotlin.coroutines.EmptyCoroutineContext)
            d
        } catch (_: Throwable) {
            Dispatchers.Default
        }
    }
}

val LocalNotificationController = staticCompositionLocalOf<NotificationController> {
    error("No NotificationController provided")
}
