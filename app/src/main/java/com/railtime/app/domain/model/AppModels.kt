package com.railtime.app.domain.model

import com.railtime.app.core.designsystem.theme.ThemePreference
import java.time.Instant

data class FavoriteRoute(
    val id: Long = 0L,
    val operator: RailOperator,
    val originStationId: StationId,
    val destinationStationId: StationId,
    val createdAtEpochMillis: Long
)

enum class WidgetThemeStyle(val displayName: String) {
    SYSTEM("跟隨系統"),
    DARK("深色質感"),
    LIGHT("淺色純白"),
    FROSTED_DARK("半透明深色"),
    FROSTED_LIGHT("半透明淺色");

    companion object {
        fun fromName(name: String): WidgetThemeStyle =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

/**
 * 單一桌面小工具實例之獨立設定，以 Android 系統配發之 [appWidgetId] 作為唯一主鍵。
 */
data class WidgetConfig(
    val appWidgetId: Int,
    val operator: RailOperator = RailOperator.THSR,
    val originStationId: StationId,
    val destinationStationId: StationId,
    val displayCount: Int = 4,
    val themeStyle: WidgetThemeStyle = WidgetThemeStyle.SYSTEM,
    val showNonReservedCar: Boolean = true,
    val customTitle: String? = null
)

data class UserPreferences(
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val autoScrollToNextTrain: Boolean = true,
    val showNonStopStationsByDefault: Boolean = true,
    val widgetSyncIntervalMinutes: Int = 60,
    val isApiLogEnabled: Boolean = false
)

data class ApiLogEntry(
    val id: Long = 0L,
    val timestampMillis: Long,
    val method: String,
    val url: String,
    val statusCode: Int,
    val durationMs: Long,
    val requestSummary: String,
    val responseSummary: String,
    val isSuccess: Boolean
)

/**
 * 桌面小工具渲染快照資料模型。
 */
data class WidgetTimetableSnapshot(
    val config: WidgetConfig,
    val originStation: Station,
    val destinationStation: Station,
    val upcomingTrains: List<TrainService>,
    val updatedAt: Instant,
    val isFromCache: Boolean,
    val errorMessage: String? = null
)
