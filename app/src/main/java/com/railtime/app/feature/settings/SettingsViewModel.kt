package com.railtime.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.railtime.app.core.designsystem.notification.NotificationController
import com.railtime.app.data.provider.thsr.ThsrFareTier
import com.railtime.app.domain.model.TdxCredentials
import com.railtime.app.domain.model.UserPreferences
import com.railtime.app.domain.repository.TdxCredentialsRepository
import com.railtime.app.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    tdxCredentialsRepository: TdxCredentialsRepository,
    private val notificationController: NotificationController
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    val tdxCredentials: StateFlow<TdxCredentials> = tdxCredentialsRepository.credentials
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TdxCredentials())

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDarkMode(enabled)
            notificationController.showInfo(if (enabled) "已切換為深色模式" else "已切換為淺色模式")
        }
    }

    fun setPreferredFareTier(tier: ThsrFareTier) {
        if (preferences.value.preferredFareTierId == tier.tierId) return
        viewModelScope.launch {
            preferencesRepository.setPreferredFareTierId(tier.tierId)
            notificationController.showInfo("高鐵預設票種已設為「${tier.displayName}」")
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
