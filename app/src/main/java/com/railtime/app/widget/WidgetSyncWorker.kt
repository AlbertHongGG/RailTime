package com.railtime.app.widget

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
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
            widgetOrchestrator.updateAllActiveWidgets()
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}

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
        private const val PERIODIC_WORK_NAME = "railtime_widget_update"
    }

    fun scheduleDefaultPeriodicUpdate() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<WidgetSyncWorker>(30, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelPeriodicUpdate() {
        WorkManager.getInstance(appContext).cancelUniqueWork(PERIODIC_WORK_NAME)
    }
}
