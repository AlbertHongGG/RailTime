package com.railtime.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.railtime.app.core.designsystem.notification.NotificationController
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
    private val notificationController: NotificationController
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    fun setThemePreference(theme: ThemePreference) {
        if (preferences.value.themePreference == theme) return
        viewModelScope.launch {
            preferencesRepository.setThemePreference(theme)
            notificationController.showInfo("外觀主題已設為「${theme.displayName}」")
        }
    }

    fun setPreferredFareCabin(cabin: FareCabin) {
        if (preferences.value.preferredFareCabin == cabin) return
        viewModelScope.launch {
            preferencesRepository.setPreferredFareCabin(cabin)
            notificationController.showInfo("預設車廂已設為「${cabin.displayName}」")
        }
    }

    fun setShowNonStopStations(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowNonStopStations(enabled)
            notificationController.showInfo(if (enabled) "已開啟顯示過站不停" else "已關閉顯示過站不停")
        }
    }

    fun setSystemLogEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSystemLogEnabled(enabled)
            notificationController.showInfo(if (enabled) "已開啟系統通知日誌" else "已關閉系統通知日誌")
        }
    }

    fun setApiLogEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setApiLogEnabled(enabled)
            notificationController.showInfo(if (enabled) "已開啟 API 請求日誌" else "已關閉 API 請求日誌")
        }
    }
}
