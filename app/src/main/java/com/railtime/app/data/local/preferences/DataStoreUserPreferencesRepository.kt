package com.railtime.app.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.railtime.app.core.designsystem.theme.ThemePreference
import com.railtime.app.domain.model.FareCabin
import com.railtime.app.domain.model.UserPreferences
import com.railtime.app.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "railtime_user_prefs"
)

class DataStoreUserPreferencesRepository(
    private val context: Context
) : UserPreferencesRepository {

    private object Keys {
        val THEME = stringPreferencesKey("theme_preference")
        val PREFERRED_FARE_CABIN = stringPreferencesKey("preferred_fare_cabin")
        val SHOW_NON_STOP = booleanPreferencesKey("show_non_stop_stations")
        val SYSTEM_LOG_ENABLED = booleanPreferencesKey("system_log_enabled")
        val API_LOG_ENABLED = booleanPreferencesKey("api_log_enabled")
    }

    override val preferences: Flow<UserPreferences> = context.userPreferencesDataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME] ?: ThemePreference.SYSTEM.name
        val theme = ThemePreference.entries.firstOrNull { it.name == themeName } ?: ThemePreference.SYSTEM
        val cabin = FareCabin.fromName(prefs[Keys.PREFERRED_FARE_CABIN] ?: FareCabin.STANDARD.name)
        UserPreferences(
            themePreference = theme,
            preferredFareCabin = cabin,
            showNonStopStations = prefs[Keys.SHOW_NON_STOP] ?: true,
            isSystemLogEnabled = prefs[Keys.SYSTEM_LOG_ENABLED] ?: true,
            isApiLogEnabled = prefs[Keys.API_LOG_ENABLED] ?: true
        )
    }

    override suspend fun getCurrentPreferences(): UserPreferences = preferences.first()

    override suspend fun setThemePreference(theme: ThemePreference) {
        context.userPreferencesDataStore.edit { it[Keys.THEME] = theme.name }
    }

    override suspend fun setPreferredFareCabin(cabin: FareCabin) {
        context.userPreferencesDataStore.edit { it[Keys.PREFERRED_FARE_CABIN] = cabin.name }
    }

    override suspend fun setShowNonStopStations(enabled: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.SHOW_NON_STOP] = enabled }
    }

    override suspend fun setSystemLogEnabled(enabled: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.SYSTEM_LOG_ENABLED] = enabled }
    }

    override suspend fun setApiLogEnabled(enabled: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.API_LOG_ENABLED] = enabled }
    }
}
