package com.railtime.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.railtime.app.core.designsystem.component.ToastController
import com.railtime.app.core.designsystem.theme.ThemePreference
import com.railtime.app.domain.model.FareCabin
import com.railtime.app.domain.model.UserPreferences
import com.railtime.app.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val toastController: ToastController
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch { preferencesRepository.setThemePreference(theme) }
    }

    fun setPreferredFareCabin(cabin: FareCabin) {
        viewModelScope.launch { preferencesRepository.setPreferredFareCabin(cabin) }
    }

    fun setShowNonStopStations(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowNonStopStations(enabled) }
    }

    fun setSystemLogEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSystemLogEnabled(enabled)
            toastController.showInfo(if (enabled) "已開啟系統日誌" else "已關閉系統日誌")
        }
    }

    fun setApiLogEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setApiLogEnabled(enabled)
            toastController.showInfo(if (enabled) "已開啟 API 日誌" else "已關閉 API 日誌")
        }
    }
}
