package com.railtime.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.railtime.app.core.designsystem.component.ToastController
import com.railtime.app.core.designsystem.theme.ThemePreference
import com.railtime.app.domain.model.ApiLogEntry
import com.railtime.app.domain.model.UserPreferences
import com.railtime.app.domain.repository.ApiLogRepository
import com.railtime.app.domain.repository.TimetableRepository
import com.railtime.app.domain.repository.UserPreferencesRepository
import com.railtime.app.widget.WidgetScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val cacheEntryCount: Int = 0
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val timetableRepository: TimetableRepository,
    private val apiLogRepository: ApiLogRepository,
    private val widgetScheduler: WidgetScheduler,
    private val toastController: ToastController
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    val apiLogs: StateFlow<List<ApiLogEntry>> = apiLogRepository.observeLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
            }
        }
        refreshCacheStats()
    }

    fun refreshCacheStats() {
        viewModelScope.launch {
            val stats = timetableRepository.getCacheStats()
            _uiState.update { it.copy(cacheEntryCount = stats.entryCount) }
        }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch {
            preferencesRepository.setThemePreference(theme)
        }
    }

    fun setAutoScrollToNextTrain(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoScrollToNextTrain(enabled)
        }
    }

    fun setShowNonStopStationsByDefault(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowNonStopStationsByDefault(enabled)
        }
    }

    fun setWidgetSyncIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setWidgetSyncIntervalMinutes(minutes)
            widgetScheduler.schedulePeriodicSync(minutes)
            toastController.showSuccess("小工具同步頻率已調整為每 $minutes 分鐘")
        }
    }

    fun syncWidgetsNow() {
        widgetScheduler.triggerImmediateSync()
        toastController.showInfo("已排程同步所有桌面小工具")
    }

    fun setApiLogEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setApiLogEnabled(enabled)
            toastController.showInfo(if (enabled) "已啟用 API 除錯日誌" else "已關閉 API 除錯日誌")
        }
    }

    fun clearTimetableCache() {
        viewModelScope.launch {
            timetableRepository.clearCache()
            refreshCacheStats()
            toastController.showSuccess("已清除全部時刻表快取")
        }
    }

    fun clearApiLogs() {
        viewModelScope.launch {
            apiLogRepository.clearAll()
            toastController.showInfo("已清除 API 紀錄")
        }
    }
}
