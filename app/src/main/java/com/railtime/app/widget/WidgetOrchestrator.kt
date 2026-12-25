package com.railtime.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.model.WidgetTimetableSnapshot
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.UserPreferencesRepository
import com.railtime.app.domain.repository.WidgetConfigRepository
import com.railtime.app.domain.usecase.GetUpcomingWidgetTrainsUseCase
import com.railtime.app.domain.usecase.SwapWidgetDirectionUseCase
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 桌面小工具單一協調中心 (Single Source of Truth)：
 * 統一收斂 WidgetConfigActivity、WidgetManagerViewModel、Glance ActionCallback、
 * BroadcastReceiver 與 WorkManager 的所有小工具讀寫、同步、反轉與 Glance 刷新邏輯。
 */
class WidgetOrchestrator(
    private val appContext: Context,
    private val registry: TimetableProviderRegistry,
    private val widgetConfigRepository: WidgetConfigRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val getUpcomingWidgetTrainsUseCase: GetUpcomingWidgetTrainsUseCase,
    private val swapWidgetDirectionUseCase: SwapWidgetDirectionUseCase,
    private val widgetScheduler: WidgetScheduler
) {
    fun getActiveAppWidgetIds(): Set<Int> {
        val manager = AppWidgetManager.getInstance(appContext)
        val component = ComponentName(appContext, RailTimetableWidgetReceiver::class.java)
        return manager.getAppWidgetIds(component).toSet()
    }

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

    /**
     * Glance 渲染專用快取優先讀取：
     * 1. 若本地 Room 已有當日快取，立即毫秒級回傳，避免阻塞 Glance Session。
     * 2. 若尚無快取，執行具 8 秒逾時保護的遠端抓取，失敗則優雅回傳錯誤快照供點擊重試。
     */
    suspend fun loadSnapshotForRender(appWidgetId: Int): WidgetTimetableSnapshot {
        val config = getOrCreateDefaultConfig(appWidgetId)
        val cachedSnapshot = getUpcomingWidgetTrainsUseCase(
            config = config,
            forceRefresh = false,
            cacheOnly = true
        )
        if (cachedSnapshot.upcomingTrains.isNotEmpty() || cachedSnapshot.isFromCache) {
            return cachedSnapshot
        }

        return withTimeoutOrNull(8_000L) {
            getUpcomingWidgetTrainsUseCase(config = config, forceRefresh = false, cacheOnly = false)
        } ?: cachedSnapshot.copy(errorMessage = "連線逾時，點擊重試")
    }

    suspend fun saveAndApplyConfig(config: WidgetConfig) {
        widgetConfigRepository.upsert(config)
        withTimeoutOrNull(10_000L) {
            getUpcomingWidgetTrainsUseCase(config = config, forceRefresh = false)
        }
        updateSingleGlanceWidget(config.appWidgetId)
        ensurePeriodicSyncScheduled()
    }

    suspend fun swapDirectionAndRefresh(appWidgetId: Int): WidgetConfig? {
        val swapped = swapWidgetDirectionUseCase(appWidgetId) ?: return null
        withTimeoutOrNull(10_000L) {
            getUpcomingWidgetTrainsUseCase(config = swapped, forceRefresh = false)
        }
        updateSingleGlanceWidget(appWidgetId)
        return swapped
    }

    suspend fun refreshSingleWidget(appWidgetId: Int, forceRefresh: Boolean) {
        val config = getOrCreateDefaultConfig(appWidgetId)
        withTimeoutOrNull(12_000L) {
            getUpcomingWidgetTrainsUseCase(config = config, forceRefresh = forceRefresh)
        }
        updateSingleGlanceWidget(appWidgetId)
    }

    suspend fun reconcileActiveWidgets() {
        val activeIds = getActiveAppWidgetIds()
        widgetConfigRepository.deleteNotIn(activeIds)
    }

    suspend fun syncAllActiveWidgets(forceRefresh: Boolean) {
        val glanceManager = GlanceAppWidgetManager(appContext)
        val glanceIds = glanceManager.getGlanceIds(RailTimetableGlanceWidget::class.java)
        val activeIds = glanceIds.map { glanceManager.getAppWidgetId(it) }.toSet()
        widgetConfigRepository.deleteNotIn(activeIds)

        val widget = RailTimetableGlanceWidget()
        for (glanceId in glanceIds) {
            val appWidgetId = glanceManager.getAppWidgetId(glanceId)
            val config = widgetConfigRepository.getByWidgetId(appWidgetId)
            if (config != null) {
                withTimeoutOrNull(12_000L) {
                    getUpcomingWidgetTrainsUseCase(config = config, forceRefresh = forceRefresh)
                }
            }
            widget.update(appContext, glanceId)
        }
    }

    /**
     * 零網路耗電快取刷新（於 App 回到前景時呼叫，讓桌面小工具自動推進已過點班次）。
     */
    suspend fun refreshAllWidgetsFromCacheOnly() {
        val glanceManager = GlanceAppWidgetManager(appContext)
        val glanceIds = glanceManager.getGlanceIds(RailTimetableGlanceWidget::class.java)
        if (glanceIds.isEmpty()) return
        val widget = RailTimetableGlanceWidget()
        for (glanceId in glanceIds) {
            runCatching { widget.update(appContext, glanceId) }
        }
    }

    suspend fun onWidgetsEnabled() {
        ensurePeriodicSyncScheduled()
    }

    suspend fun onWidgetsDeleted(appWidgetIds: IntArray) {
        appWidgetIds.forEach { widgetConfigRepository.deleteByWidgetId(it) }
    }

    fun onAllWidgetsDisabled() {
        widgetScheduler.cancelPeriodicSync()
    }

    suspend fun ensurePeriodicSyncScheduled() {
        val interval = userPreferencesRepository.getCurrentPreferences().widgetSyncIntervalMinutes
        widgetScheduler.schedulePeriodicSync(interval)
    }

    fun requestPinNewWidget(): Boolean {
        val manager = AppWidgetManager.getInstance(appContext)
        val provider = ComponentName(appContext, RailTimetableWidgetReceiver::class.java)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
            manager.requestPinAppWidget(provider, null, null)
        } else {
            false
        }
    }

    private suspend fun updateSingleGlanceWidget(appWidgetId: Int) {
        val glanceManager = GlanceAppWidgetManager(appContext)
        runCatching {
            val glanceId = glanceManager.getGlanceIdBy(appWidgetId)
            RailTimetableGlanceWidget().update(appContext, glanceId)
        }
    }
}
