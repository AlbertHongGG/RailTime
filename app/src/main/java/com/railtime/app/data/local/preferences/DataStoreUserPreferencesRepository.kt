package com.railtime.app.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.railtime.app.core.designsystem.theme.ThemePreference
import com.railtime.app.domain.model.UserPreferences
import com.railtime.app.domain.repository.UserPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "railtime_user_prefs"
)

@Singleton
class DataStoreUserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : UserPreferencesRepository {

    private object Keys {
        val THEME = stringPreferencesKey("theme_preference")
        val AUTO_SCROLL = booleanPreferencesKey("auto_scroll_next_train")
        val SHOW_NON_STOP = booleanPreferencesKey("show_non_stop_stations")
        val WIDGET_SYNC_INTERVAL = intPreferencesKey("widget_sync_interval_minutes")
        val API_LOG_ENABLED = booleanPreferencesKey("api_log_enabled")
    }

    override val preferences: Flow<UserPreferences> = context.userPreferencesDataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME] ?: ThemePreference.SYSTEM.name
        val theme = ThemePreference.entries.firstOrNull { it.name == themeName } ?: ThemePreference.SYSTEM
        UserPreferences(
            themePreference = theme,
            autoScrollToNextTrain = prefs[Keys.AUTO_SCROLL] ?: true,
            showNonStopStationsByDefault = prefs[Keys.SHOW_NON_STOP] ?: true,
            widgetSyncIntervalMinutes = prefs[Keys.WIDGET_SYNC_INTERVAL] ?: 60,
            isApiLogEnabled = prefs[Keys.API_LOG_ENABLED] ?: false
        )
    }

    override suspend fun getCurrentPreferences(): UserPreferences = preferences.first()

    override suspend fun setThemePreference(theme: ThemePreference) {
        context.userPreferencesDataStore.edit { it[Keys.THEME] = theme.name }
    }

    override suspend fun setAutoScrollToNextTrain(enabled: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.AUTO_SCROLL] = enabled }
    }

    override suspend fun setShowNonStopStationsByDefault(enabled: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.SHOW_NON_STOP] = enabled }
    }

    override suspend fun setWidgetSyncIntervalMinutes(minutes: Int) {
        context.userPreferencesDataStore.edit { it[Keys.WIDGET_SYNC_INTERVAL] = minutes }
    }

    override suspend fun setApiLogEnabled(enabled: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.API_LOG_ENABLED] = enabled }
    }
}
