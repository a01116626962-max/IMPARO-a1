package com.imparo.notifier

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = Prefs(context)
        if (prefs.enabled) {
            // Do not call startForegroundService from BOOT_COMPLETED (Android 15 dataSync restriction);
            // AlarmManager + WorkManager safely restore scheduling without FGS crashes.
            AlarmScheduler.scheduleNext(context, useFutureInterval = false, allowStartFgs = false)
            AlarmScheduler.scheduleDailyEvents(context)
            AlarmScheduler.syncWatchdog(context)
        }
        ImparoWidgetProvider.refreshAll(context)
    }
}
