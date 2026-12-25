package com.railtime.app.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.model.WidgetTimetableSnapshot
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.WidgetConfigRepository
import com.railtime.app.domain.usecase.GetUpcomingWidgetTrainsUseCase
import com.railtime.app.domain.usecase.SwapWidgetDirectionUseCase
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 多實例桌面小工具協調器：
 * 統一管理各 appWidgetId 的設定讀寫、一鍵反轉方向、班次載入與 Glance 重繪。
 */
class WidgetOrchestrator(
    private val appContext: Context,
    private val registry: TimetableProviderRegistry,
    private val widgetConfigRepository: WidgetConfigRepository,
    private val getUpcomingWidgetTrainsUseCase: GetUpcomingWidgetTrainsUseCase,
    private val swapWidgetDirectionUseCase: SwapWidgetDirectionUseCase,
    private val widgetScheduler: WidgetScheduler
) {
    suspend fun getOrCreateDefaultConfig(appWidgetId: Int): WidgetConfig {
        return widgetConfigRepository.getByWidgetId(appWidgetId) ?: run {
            val defaultProvider = registry.getProvider(RailOperator.THSR)
            WidgetConfig(
                appWidgetId = appWidgetId,
                operator = RailOperator.THSR,
                originStationId = defaultProvider.defaultOrigin().id,
                destinationStationId = defaultProvider.defaultDestination().id
            )
        }
    }

    suspend fun loadSnapshotForRender(appWidgetId: Int): WidgetTimetableSnapshot {
        val config = getOrCreateDefaultConfig(appWidgetId)
        val provider = registry.getProvider(config.operator)
        val origin = registry.findStation(config.originStationId) ?: provider.defaultOrigin()
        val dest = registry.findStation(config.destinationStationId) ?: provider.defaultDestination()

        return withTimeoutOrNull(10_000L) {
            getUpcomingWidgetTrainsUseCase(config = config)
        } ?: WidgetTimetableSnapshot(
            config = config,
            originStation = origin,
            destinationStation = dest,
            upcomingTrains = emptyList(),
            errorMessage = "暫時無法載入時刻表"
        )
    }

    suspend fun saveAndApplyConfig(config: WidgetConfig) {
        widgetConfigRepository.upsert(config)
        updateSingleGlanceWidget(config.appWidgetId)
        widgetScheduler.scheduleDefaultPeriodicUpdate()
    }

    suspend fun swapDirectionAndRefresh(appWidgetId: Int) {
        swapWidgetDirectionUseCase(appWidgetId) ?: return
        updateSingleGlanceWidget(appWidgetId)
    }

    suspend fun updateAllActiveWidgets() {
        val glanceManager = GlanceAppWidgetManager(appContext)
        val glanceIds = glanceManager.getGlanceIds(RailTimetableGlanceWidget::class.java)
        val activeIds = glanceIds.map { glanceManager.getAppWidgetId(it) }.toSet()
        widgetConfigRepository.deleteNotIn(activeIds)

        val widget = RailTimetableGlanceWidget()
        for (glanceId in glanceIds) {
            runCatching { widget.update(appContext, glanceId) }
        }
    }

    fun onWidgetsEnabled() {
        widgetScheduler.scheduleDefaultPeriodicUpdate()
    }

    suspend fun onWidgetsDeleted(appWidgetIds: IntArray) {
        appWidgetIds.forEach { widgetConfigRepository.deleteByWidgetId(it) }
    }

    fun onAllWidgetsDisabled() {
        widgetScheduler.cancelPeriodicUpdate()
    }

    private suspend fun updateSingleGlanceWidget(appWidgetId: Int) {
        val glanceManager = GlanceAppWidgetManager(appContext)
        runCatching {
            val glanceId = glanceManager.getGlanceIdBy(appWidgetId)
            RailTimetableGlanceWidget().update(appContext, glanceId)
        }
    }
}
