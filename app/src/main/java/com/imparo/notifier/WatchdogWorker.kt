package com.imparo.notifier

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class WatchdogWorker(appContext: Context, params: WorkerParameters) : Worker(appContext, params) {
    override fun doWork(): Result {
        val prefs = Prefs(applicationContext)
        if (!prefs.enabled || !prefs.watchdogEnabled) return Result.success()

        val now = System.currentTimeMillis()
        // If locked waiting for user rating, don't override lock—only ensure nudge if enabled
        if (prefs.waitUntilRated && prefs.hasPendingUnrated) {
            if (prefs.nudgeEnabled) {
                AlarmScheduler.scheduleNudge(applicationContext)
            }
        } else {
            // If alarm was killed by Xiaomi/HyperOS (missed by > 3 minutes or unset), re-arm!
            if (prefs.nextAlarmMs == 0L || prefs.nextAlarmMs < now - 3 * 60_000L) {
                AlarmScheduler.scheduleNext(applicationContext, useFutureInterval = false)
            }
        }
        AlarmScheduler.scheduleDailyEvents(applicationContext)
        ImparoWidgetProvider.refreshAll(applicationContext)
        return Result.success()
    }
}
