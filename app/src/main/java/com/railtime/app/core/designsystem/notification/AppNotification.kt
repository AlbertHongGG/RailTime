package com.railtime.app.core.designsystem.notification

import java.util.UUID

enum class NotificationType {
    SUCCESS,
    ERROR,
    INFO,
    WARNING
}

data class AppNotification(
    val id: String = UUID.randomUUID().toString(),
    val type: NotificationType,
    val message: String,
    val durationMs: Long = DEFAULT_DURATION_MS
) {
    companion object {
        const val DEFAULT_DURATION_MS = 3500L
        const val ERROR_DURATION_MS = 4500L
    }
}
