package com.railtime.app.domain.repository

import com.railtime.app.domain.model.CachedAuthToken
import com.railtime.app.domain.model.DailyTimetable
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.FavoriteRoute
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.SearchHistoryEntry
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.TdxCredentials
import com.railtime.app.domain.model.TrainDetail
import com.railtime.app.domain.model.TrainService
import com.railtime.app.domain.model.UserPreferences
import com.railtime.app.domain.model.WidgetConfig
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface TimetableRepository {
    suspend fun getDailyTimetable(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId,
        date: LocalDate,
        forceRefresh: Boolean = false
    ): Result<DailyTimetable>

    suspend fun getTrainDetail(
        service: TrainService
    ): Result<TrainDetail>

    suspend fun getFares(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId,
        date: LocalDate,
        forceRefresh: Boolean = false
    ): Result<List<FareOption>>
}

interface FavoriteRouteRepository {
    fun observeFavorites(): Flow<List<FavoriteRoute>>
    fun observeByOperator(operator: RailOperator): Flow<List<FavoriteRoute>>
    suspend fun addFavorite(operator: RailOperator, originId: StationId, destinationId: StationId)
    suspend fun removeFavorite(operator: RailOperator, originId: StationId, destinationId: StationId)
    suspend fun removeFavoriteById(id: Long)
}

interface SearchHistoryRepository {
    fun observeByOperator(operator: RailOperator, limit: Int = 6): Flow<List<SearchHistoryEntry>>
    suspend fun recordSearch(operator: RailOperator, originId: StationId, destinationId: StationId)
    suspend fun removeById(id: Long)
    suspend fun clearByOperator(operator: RailOperator)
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
    suspend fun setDarkMode(enabled: Boolean)
    suspend fun setPreferredFareTierId(tierId: String)
    suspend fun setShowNonStopStations(enabled: Boolean)
    suspend fun setSystemLogEnabled(enabled: Boolean)
    suspend fun setApiLogEnabled(enabled: Boolean)
}

interface TdxCredentialsRepository {
    val credentials: Flow<TdxCredentials>
    suspend fun getCurrentCredentials(): TdxCredentials
    suspend fun getCachedToken(): CachedAuthToken?
    suspend fun saveCredentials(clientId: String, clientSecret: String, isVerified: Boolean)
    suspend fun saveToken(token: String, expiresAtEpochMillis: Long)
    suspend fun clearToken()
    suspend fun clearCredentials()
}
