package com.railtime.app.feature.widgetmanager

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.railtime.app.core.designsystem.component.ToastController
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.WidgetConfigRepository
import com.railtime.app.domain.usecase.GetUpcomingWidgetTrainsUseCase
import com.railtime.app.domain.usecase.SwapWidgetDirectionUseCase
import com.railtime.app.widget.RailTimetableGlanceWidget
import com.railtime.app.widget.RailTimetableWidgetReceiver
import com.railtime.app.widget.WidgetScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WidgetManagerUiState(
    val configs: List<WidgetConfig> = emptyList(),
    val editingConfig: WidgetConfig? = null,
    val isSyncing: Boolean = false
)

@HiltViewModel
class WidgetManagerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val widgetConfigRepository: WidgetConfigRepository,
    private val registry: TimetableProviderRegistry,
    private val getUpcomingWidgetTrainsUseCase: GetUpcomingWidgetTrainsUseCase,
    private val swapWidgetDirectionUseCase: SwapWidgetDirectionUseCase,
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
            val activeIds = RailTimetableWidgetReceiver.getActiveAppWidgetIds(context).toSet()
            widgetConfigRepository.deleteNotIn(activeIds)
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
            widgetConfigRepository.upsert(updated)
            getUpcomingWidgetTrainsUseCase(config = updated, forceRefresh = false)
            updateSingleGlanceWidget(updated.appWidgetId)
            _uiState.update { it.copy(editingConfig = null) }
            toastController.showSuccess("已更新桌面小工具設定")
        }
    }

    fun swapWidgetDirection(appWidgetId: Int) {
        viewModelScope.launch {
            val swapped = swapWidgetDirectionUseCase(appWidgetId) ?: return@launch
            getUpcomingWidgetTrainsUseCase(config = swapped, forceRefresh = false)
            updateSingleGlanceWidget(appWidgetId)
            toastController.showInfo("已反轉小工具方向")
        }
    }

    fun syncAllWidgets() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            widgetScheduler.triggerImmediateSync()
            val glanceManager = GlanceAppWidgetManager(context)
            val glanceIds = glanceManager.getGlanceIds(RailTimetableGlanceWidget::class.java)
            val widget = RailTimetableGlanceWidget()
            for (glanceId in glanceIds) {
                val id = glanceManager.getAppWidgetId(glanceId)
                val config = widgetConfigRepository.getByWidgetId(id)
                if (config != null) {
                    getUpcomingWidgetTrainsUseCase(config = config, forceRefresh = true)
                }
                widget.update(context, glanceId)
            }
            _uiState.update { it.copy(isSyncing = false) }
            toastController.showSuccess("所有桌面小工具已同步最新時刻表")
        }
    }

    fun requestPinNewWidget() {
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, RailTimetableWidgetReceiver::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
            val requested = manager.requestPinAppWidget(provider, null, null)
            if (!requested) {
                toastController.showInfo("請長按手機桌面空白處新增 RailTime 小工具")
            }
        } else {
            toastController.showInfo("請長按手機桌面空白處新增 RailTime 小工具")
        }
    }

    private suspend fun updateSingleGlanceWidget(appWidgetId: Int) {
        val glanceManager = GlanceAppWidgetManager(context)
        runCatching {
            val glanceId = glanceManager.getGlanceIdBy(appWidgetId)
            RailTimetableGlanceWidget().update(context, glanceId)
        }
    }
}
