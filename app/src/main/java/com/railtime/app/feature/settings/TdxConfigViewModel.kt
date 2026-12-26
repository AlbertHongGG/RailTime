package com.railtime.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.railtime.app.core.designsystem.notification.NotificationController
import com.railtime.app.data.network.tdx.TdxAuthManager
import com.railtime.app.domain.model.toRailError
import com.railtime.app.domain.repository.TdxCredentialsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TdxConfigUiState(
    val clientId: String = "",
    val clientSecret: String = "",
    val isVerified: Boolean = false,
    val isVerifying: Boolean = false,
    val hasStoredCredentials: Boolean = false
)

class TdxConfigViewModel(
    private val credentialsRepository: TdxCredentialsRepository,
    private val authManager: TdxAuthManager,
    private val notificationController: NotificationController
) : ViewModel() {

    private val _uiState = MutableStateFlow(TdxConfigUiState())
    val uiState: StateFlow<TdxConfigUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = credentialsRepository.credentials.first()
            _uiState.update {
                it.copy(
                    clientId = saved.clientId,
                    clientSecret = saved.clientSecret,
                    isVerified = saved.isVerified,
                    hasStoredCredentials = saved.isConfigured
                )
            }
        }
    }

    fun updateClientId(value: String) {
        _uiState.update { it.copy(clientId = value, isVerified = false) }
    }

    fun updateClientSecret(value: String) {
        _uiState.update { it.copy(clientSecret = value, isVerified = false) }
    }

    fun verifyAndSave() {
        val current = _uiState.value
        if (current.isVerifying) return

        viewModelScope.launch {
            _uiState.update { it.copy(isVerifying = true) }
            val result = authManager.verifyAndSave(current.clientId, current.clientSecret)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            clientId = it.clientId.trim(),
                            clientSecret = it.clientSecret.trim(),
                            isVerifying = false,
                            isVerified = true,
                            hasStoredCredentials = true
                        )
                    }
                    notificationController.showSuccess("TDX 憑證驗證成功並已儲存")
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isVerifying = false, isVerified = false) }
                    notificationController.showError(error.toRailError().userMessage)
                }
            )
        }
    }

    fun clearCredentials() {
        viewModelScope.launch {
            credentialsRepository.clearCredentials()
            _uiState.value = TdxConfigUiState()
            notificationController.showInfo("已清除本機 TDX 憑證")
        }
    }
}
