package com.railtime.app.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.railtime.app.domain.repository.WidgetConfigRepository
import com.railtime.app.domain.usecase.GetUpcomingWidgetTrainsUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@HiltWorker
class WidgetSyncWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val widgetConfigRepository: WidgetConfigRepository,
    private val getUpcomingWidgetTrainsUseCase: GetUpcomingWidgetTrainsUseCase
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val manager = GlanceAppWidgetManager(appContext)
        val glanceIds = manager.getGlanceIds(RailTimetableGlanceWidget::class.java)
        val activeIds = glanceIds.map { manager.getAppWidgetId(it) }.toSet()

        // Reconcile orphaned configs if widgets were removed while app was killed
        widgetConfigRepository.deleteNotIn(activeIds)

        val widget = RailTimetableGlanceWidget()
        for (glanceId in glanceIds) {
            val appWidgetId = manager.getAppWidgetId(glanceId)
            val config = widgetConfigRepository.getByWidgetId(appWidgetId)
            if (config != null) {
                getUpcomingWidgetTrainsUseCase(config = config, forceRefresh = false)
            }
            widget.update(appContext, glanceId)
        }

        return Result.success()
    }
}

@Singleton
class WidgetScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val PERIODIC_WORK_NAME = "railtime_widget_periodic_sync"
        private const val IMMEDIATE_WORK_NAME = "railtime_widget_immediate_sync"
    }

    fun schedulePeriodicSync(intervalMinutes: Int) {
        val clamped = intervalMinutes.coerceAtLeast(15).toLong()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<WidgetSyncWorker>(clamped, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun triggerImmediateSync() {
        val request = OneTimeWorkRequestBuilder<WidgetSyncWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelPeriodicSync() {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK_NAME)
    }
}
