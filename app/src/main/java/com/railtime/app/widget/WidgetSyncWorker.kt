package com.railtime.app.widget

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.railtime.app.core.di.RailTimeAppGraph
import java.util.concurrent.TimeUnit

class WidgetSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters,
    private val widgetOrchestrator: WidgetOrchestrator
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return runCatching {
            widgetOrchestrator.syncAllActiveWidgets(forceRefresh = false)
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}

/**
 * 純 Kotlin 編譯期安全之 WorkManager 工廠，完全取代 HiltWorkerFactory。
 */
class RailTimeWorkerFactory(
    private val appGraph: RailTimeAppGraph
) : WorkerFactory() {

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? = when (workerClassName) {
        WidgetSyncWorker::class.java.name -> WidgetSyncWorker(
            appContext = appContext,
            workerParams = workerParameters,
            widgetOrchestrator = appGraph.widgetOrchestrator
        )
        else -> null
    }
}

class WidgetScheduler(
    private val appContext: Context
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
        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun triggerImmediateSync() {
        val request = OneTimeWorkRequestBuilder<WidgetSyncWorker>().build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelPeriodicSync() {
        WorkManager.getInstance(appContext).cancelUniqueWork(PERIODIC_WORK_NAME)
    }
}
