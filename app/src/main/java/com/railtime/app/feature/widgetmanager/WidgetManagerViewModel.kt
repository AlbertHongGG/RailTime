package com.railtime.app.feature.widgetmanager

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.railtime.app.core.designsystem.component.ToastController
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.WidgetConfigRepository
import com.railtime.app.widget.WidgetOrchestrator
import com.railtime.app.widget.WidgetScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WidgetManagerUiState(
    val configs: List<WidgetConfig> = emptyList(),
    val editingConfig: WidgetConfig? = null,
    val isSyncing: Boolean = false
)

class WidgetManagerViewModel(
    private val widgetConfigRepository: WidgetConfigRepository,
    private val registry: TimetableProviderRegistry,
    private val widgetOrchestrator: WidgetOrchestrator,
    private val widgetScheduler: WidgetScheduler,
    private val toastController: ToastController
) : ViewModel() {

    private val _uiState = MutableStateFlow(WidgetManagerUiState())
    val uiState: StateFlow<WidgetManagerUiState> = _uiState.asStateFlow()

    init {
        reconcileActiveWidgets()
        viewModelScope.launch {
            widgetConfigRepository.observeAll().collect { configs ->
                _uiState.update { it.copy(configs = configs) }
            }
        }
    }

    fun reconcileActiveWidgets() {
        viewModelScope.launch {
            widgetOrchestrator.reconcileActiveWidgets()
        }
    }

    fun resolveStation(stationId: StationId): Station? = registry.findStation(stationId)

    fun getStations(operator: RailOperator): List<Station> = registry.getStations(operator)

    fun startEditing(config: WidgetConfig) {
        _uiState.update { it.copy(editingConfig = config) }
    }

    fun dismissEditing() {
        _uiState.update { it.copy(editingConfig = null) }
    }

    fun saveEditedConfig(updated: WidgetConfig) {
        viewModelScope.launch {
            widgetOrchestrator.saveAndApplyConfig(updated)
            _uiState.update { it.copy(editingConfig = null) }
            toastController.showSuccess("已更新桌面小工具設定")
        }
    }

    fun swapWidgetDirection(appWidgetId: Int) {
        viewModelScope.launch {
            val swapped = widgetOrchestrator.swapDirectionAndRefresh(appWidgetId) ?: return@launch
            val originName = registry.findStation(swapped.originStationId)?.nameZh.orEmpty()
            val destName = registry.findStation(swapped.destinationStationId)?.nameZh.orEmpty()
            toastController.showInfo("已切換為 $originName → $destName")
        }
    }

    fun syncAllWidgets() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            widgetScheduler.triggerImmediateSync()
            widgetOrchestrator.syncAllActiveWidgets(forceRefresh = true)
            _uiState.update { it.copy(isSyncing = false) }
            toastController.showSuccess("所有桌面小工具已同步最新時刻表")
        }
    }

    fun requestPinNewWidget() {
        if (!widgetOrchestrator.requestPinNewWidget()) {
            toastController.showInfo("請長按手機桌面空白處新增 RailTime 小工具")
        }
    }
}
