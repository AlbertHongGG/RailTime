package com.railtime.app.widget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.railtime.app.core.designsystem.notification.NotificationController
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.model.WidgetThemeStyle
import com.railtime.app.domain.model.log.RailLogger
import com.railtime.app.domain.model.log.SystemLogSource
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.WidgetConfigRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WidgetConfigUiState(
    val appWidgetId: Int,
    val operator: RailOperator,
    val stations: List<Station>,
    val origin: Station,
    val destination: Station,
    val displayCount: Int = 4,
    val themeStyle: WidgetThemeStyle = WidgetThemeStyle.SYSTEM,
    val showNonReservedCar: Boolean = true,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false
)

class WidgetConfigViewModel(
    private val appWidgetId: Int,
    private val registry: TimetableProviderRegistry,
    private val widgetConfigRepository: WidgetConfigRepository,
    private val widgetOrchestrator: WidgetOrchestrator,
    private val notificationController: NotificationController,
    private val railLogger: RailLogger
) : ViewModel() {

    private val _uiState = MutableStateFlow(buildDefaultState())
    val uiState: StateFlow<WidgetConfigUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val existing = widgetConfigRepository.getByWidgetId(appWidgetId) ?: return@launch
            val provider = registry.getProvider(existing.operator)
            _uiState.update { state ->
                state.copy(
                    operator = existing.operator,
                    stations = provider.getStations(),
                    origin = registry.findStation(existing.originStationId) ?: provider.defaultOrigin(),
                    destination = registry.findStation(existing.destinationStationId) ?: provider.defaultDestination(),
                    displayCount = existing.displayCount,
                    themeStyle = existing.themeStyle,
                    showNonReservedCar = existing.showNonReservedCar
                )
            }
        }
    }

    private fun buildDefaultState(): WidgetConfigUiState {
        val provider = registry.getProvider(RailOperator.THSR)
        return WidgetConfigUiState(
            appWidgetId = appWidgetId,
            operator = RailOperator.THSR,
            stations = provider.getStations(),
            origin = provider.defaultOrigin(),
            destination = provider.defaultDestination()
        )
    }

    fun selectOrigin(station: Station) {
        _uiState.update { state ->
            val newDest = if (state.destination.id == station.id) state.origin else state.destination
            state.copy(origin = station, destination = newDest)
        }
    }

    fun selectDestination(station: Station) {
        _uiState.update { state ->
            val newOrigin = if (state.origin.id == station.id) state.destination else state.origin
            state.copy(origin = newOrigin, destination = station)
        }
    }

    fun swapStations() {
        _uiState.update { state ->
            state.copy(origin = state.destination, destination = state.origin)
        }
    }

    fun setThemeStyle(style: WidgetThemeStyle) {
        _uiState.update { it.copy(themeStyle = style) }
    }

    fun setDisplayCount(count: Int) {
        _uiState.update { it.copy(displayCount = count) }
    }

    fun setShowNonReservedCar(show: Boolean) {
        _uiState.update { it.copy(showNonReservedCar = show) }
    }

    fun save() {
        val current = _uiState.value
        if (current.isSaving || current.isSaved) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val config = WidgetConfig(
                appWidgetId = current.appWidgetId,
                operator = current.operator,
                originStationId = current.origin.id,
                destinationStationId = current.destination.id,
                displayCount = current.displayCount,
                themeStyle = current.themeStyle,
                showNonReservedCar = current.showNonReservedCar
            )
            runCatching {
                widgetOrchestrator.saveAndApplyConfig(config)
            }.onSuccess {
                railLogger.success(
                    SystemLogSource.WIDGET,
                    "已更新小工具（${current.origin.nameZh} → ${current.destination.nameZh}）"
                )
                _uiState.update { it.copy(isSaving = false, isSaved = true) }
            }.onFailure {
                notificationController.showError("小工具設定儲存失敗")
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }
}
