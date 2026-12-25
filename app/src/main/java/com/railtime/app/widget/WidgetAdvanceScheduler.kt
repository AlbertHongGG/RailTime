package com.railtime.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.railtime.app.core.di.requireAppGraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 非喚醒型 AlarmManager.RTC 單次推進排程器：
 * - 使用 [AlarmManager.RTC]（非 `RTC_WAKEUP`）：鎖屏休眠期間 0% 喚醒 CPU、0 流量。
 * - 使用者一旦點亮螢幕／解鎖手機，系統立即派發已到期的推進事件，零網路讀取本地班表並遞補下一班。
 * - 無需 `SCHEDULE_EXACT_ALARM` 敏感權限。
 */
class WidgetAdvanceScheduler(
    private val appContext: Context
) {
    companion object {
        const val ACTION_ADVANCE_WIDGET = "com.railtime.app.action.ADVANCE_WIDGET"
        const val EXTRA_APP_WIDGET_ID = "extra_app_widget_id"
    }

    private val alarmManager: AlarmManager?
        get() = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun scheduleAdvance(appWidgetId: Int, triggerAtEpochMillis: Long) {
        val manager = alarmManager ?: return
        val pendingIntent = buildPendingIntent(appWidgetId, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        runCatching {
            manager.set(AlarmManager.RTC, triggerAtEpochMillis, pendingIntent)
        }
    }

    fun cancel(appWidgetId: Int) {
        val manager = alarmManager ?: return
        val pendingIntent = buildPendingIntent(appWidgetId, PendingIntent.FLAG_NO_CREATE) ?: return
        runCatching {
            manager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun buildPendingIntent(appWidgetId: Int, flags: Int): PendingIntent? {
        val intent = Intent(appContext, WidgetAdvanceReceiver::class.java).apply {
            action = ACTION_ADVANCE_WIDGET
            putExtra(EXTRA_APP_WIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            appContext,
            appWidgetId,
            intent,
            flags or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class WidgetAdvanceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val action = intent.action
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val orchestrator = context.requireAppGraph().widgetOrchestrator
                when (action) {
                    WidgetAdvanceScheduler.ACTION_ADVANCE_WIDGET -> {
                        val widgetId = intent.getIntExtra(WidgetAdvanceScheduler.EXTRA_APP_WIDGET_ID, -1)
                        if (widgetId != -1) {
                            orchestrator.advanceWidgetLocally(widgetId)
                        }
                    }
                    Intent.ACTION_BOOT_COMPLETED -> {
                        orchestrator.advanceAllLocallyIfNeeded()
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
