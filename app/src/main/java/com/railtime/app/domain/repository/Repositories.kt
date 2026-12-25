package com.railtime.app.domain.repository

import com.railtime.app.core.designsystem.theme.ThemePreference
import com.railtime.app.domain.model.ApiLogEntry
import com.railtime.app.domain.model.DailyTimetableData
import com.railtime.app.domain.model.FavoriteRoute
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.UserPreferences
import com.railtime.app.domain.model.WidgetConfig
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class CacheStats(
    val entryCount: Int,
    val totalBytes: Long
)

interface TimetableRepository {
    suspend fun getDailyTimetable(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId,
        date: LocalDate,
        forceRefresh: Boolean = false,
        cacheOnly: Boolean = false
    ): Result<DailyTimetableData>

    suspend fun getCacheStats(): CacheStats
    suspend fun clearCache()
}

interface FavoriteRouteRepository {
    fun observeFavorites(): Flow<List<FavoriteRoute>>
    suspend fun addFavorite(operator: RailOperator, originId: StationId, destinationId: StationId)
    suspend fun removeFavorite(operator: RailOperator, originId: StationId, destinationId: StationId)
    suspend fun removeFavoriteById(id: Long)
}

interface WidgetConfigRepository {
    fun observeAll(): Flow<List<WidgetConfig>>
    suspend fun getAll(): List<WidgetConfig>
    suspend fun getByWidgetId(appWidgetId: Int): WidgetConfig?
    suspend fun upsert(config: WidgetConfig)
    suspend fun deleteByWidgetId(appWidgetId: Int)
    suspend fun deleteNotIn(activeIds: Set<Int>)
}

interface UserPreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun getCurrentPreferences(): UserPreferences
    suspend fun setThemePreference(theme: ThemePreference)
    suspend fun setAutoScrollToNextTrain(enabled: Boolean)
    suspend fun setShowNonStopStationsByDefault(enabled: Boolean)
    suspend fun setWidgetSyncIntervalMinutes(minutes: Int)
    suspend fun setApiLogEnabled(enabled: Boolean)
}

interface ApiLogRepository {
    fun observeLogs(): Flow<List<ApiLogEntry>>
    suspend fun record(entry: ApiLogEntry)
    suspend fun clearAll()
}
