package com.railtime.app.domain.model

import com.railtime.app.core.designsystem.theme.ThemePreference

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
    val preferredFareCabin: FareCabin = FareCabin.STANDARD,
    val showNonStopStations: Boolean = true,
    val isSystemLogEnabled: Boolean = true,
    val isApiLogEnabled: Boolean = true
)

data class WidgetTimetableSnapshot(
    val config: WidgetConfig,
    val originStation: Station,
    val destinationStation: Station,
    val upcomingTrains: List<TrainService>,
    val errorMessage: String? = null
)
