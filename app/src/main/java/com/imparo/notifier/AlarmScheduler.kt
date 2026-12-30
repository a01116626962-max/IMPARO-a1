package com.imparo.notifier

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.TimeUnit

object AlarmScheduler {
    private const val REQ_MAIN = 4401
    private const val REQ_NUDGE = 4402
    private const val REQ_MORNING = 4403
    private const val REQ_STREAK = 4404
    private const val REQ_SNOOZE = 4405
    private const val REQ_MICRO = 4406
    private const val WATCHDOG_WORK_NAME = "imparo_watchdog_work"

    fun scheduleNext(context: Context, useFutureInterval: Boolean = false, allowStartFgs: Boolean = true) {
        val prefs = Prefs(context)
        if (!prefs.enabled) {
            cancelAll(context)
            return
        }

        if (prefs.waitUntilRated && prefs.hasPendingUnrated) {
            cancelMainAlarmOnly(context)
            if (prefs.nudgeEnabled) scheduleNudge(context) else cancelNudge(context)
            syncWatchdog(context)
            if (allowStartFgs) syncForegroundGuard(context)
            ImparoWidgetProvider.refreshAll(context)
            return
        }

        val now = System.currentTimeMillis()
        val intervalMin = computeIntervalMinutes(prefs, useFutureInterval, now)
        var triggerAt = now + intervalMin * 60_000L

        if (prefs.pauseUntilMs > triggerAt) triggerAt = prefs.pauseUntilMs
        if (prefs.quietEnabled) triggerAt = adjustForQuietHours(triggerAt, prefs.quietStartHour, prefs.quietEndHour)

        setExactAlarm(context, REQ_MAIN, ReminderReceiver.ACT_MAIN, triggerAt)
        prefs.nextAlarmMs = triggerAt
        cancelNudge(context)
        scheduleDailyEvents(context)
        syncWatchdog(context)
        if (allowStartFgs) syncForegroundGuard(context)
        ImparoWidgetProvider.refreshAll(context)
    }

    fun scheduleDefer(context: Context, minutes: Int) {
        val prefs = Prefs(context)
        if (!prefs.enabled) return
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        setExactAlarm(context, REQ_MAIN, ReminderReceiver.ACT_MAIN, triggerAt)
        prefs.nextAlarmMs = triggerAt
        ImparoWidgetProvider.refreshAll(context)
    }

    fun scheduleSnooze(context: Context, minutes: Int = 10) {
        val prefs = Prefs(context)
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        setExactAlarm(context, REQ_SNOOZE, ReminderReceiver.ACT_SNOOZE, triggerAt)
        prefs.nextAlarmMs = triggerAt
        ImparoWidgetProvider.refreshAll(context)
    }

    fun scheduleMicroRehearsal(context: Context, minutes: Int = 10) {
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        setExactAlarm(context, REQ_MICRO, ReminderReceiver.ACT_MICRO_REHEARSAL, triggerAt)
    }

    fun scheduleNudge(context: Context) {
        val prefs = Prefs(context)
        if (!prefs.enabled || !prefs.waitUntilRated || !prefs.nudgeEnabled || !prefs.hasPendingUnrated) {
            cancelNudge(context)
            return
        }
        var triggerAt = System.currentTimeMillis() + prefs.nudgeMinutes * 60_000L
        if (prefs.quietEnabled) triggerAt = adjustForQuietHours(triggerAt, prefs.quietStartHour, prefs.quietEndHour)
        setExactAlarm(context, REQ_NUDGE, ReminderReceiver.ACT_NUDGE, triggerAt)
    }

    fun cancelNudge(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(buildPendingIntent(context, REQ_NUDGE, ReminderReceiver.ACT_NUDGE))
    }

    fun scheduleDailyEvents(context: Context) {
        val prefs = Prefs(context)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        if (prefs.enabled && prefs.morningSummaryEnabled) {
            setExactAlarm(context, REQ_MORNING, ReminderReceiver.ACT_MORNING, nextOccurrenceOfHour(10, 0))
        } else {
            am.cancel(buildPendingIntent(context, REQ_MORNING, ReminderReceiver.ACT_MORNING))
        }

        if (prefs.enabled && prefs.streakSaverEnabled) {
            setExactAlarm(context, REQ_STREAK, ReminderReceiver.ACT_STREAK_SAVER, nextOccurrenceOfHour(21, 0))
        } else {
            am.cancel(buildPendingIntent(context, REQ_STREAK, ReminderReceiver.ACT_STREAK_SAVER))
        }
    }

    fun cancelAll(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(buildPendingIntent(context, REQ_MAIN, ReminderReceiver.ACT_MAIN))
        am.cancel(buildPendingIntent(context, REQ_NUDGE, ReminderReceiver.ACT_NUDGE))
        am.cancel(buildPendingIntent(context, REQ_MORNING, ReminderReceiver.ACT_MORNING))
        am.cancel(buildPendingIntent(context, REQ_STREAK, ReminderReceiver.ACT_STREAK_SAVER))
        am.cancel(buildPendingIntent(context, REQ_SNOOZE, ReminderReceiver.ACT_SNOOZE))
        am.cancel(buildPendingIntent(context, REQ_MICRO, ReminderReceiver.ACT_MICRO_REHEARSAL))
        Prefs(context).nextAlarmMs = 0L
        WorkManager.getInstance(context).cancelUniqueWork(WATCHDOG_WORK_NAME)
        stopForegroundGuard(context)
        ImparoWidgetProvider.refreshAll(context)
    }

    fun cancelMainAlarmOnly(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(buildPendingIntent(context, REQ_MAIN, ReminderReceiver.ACT_MAIN))
        Prefs(context).nextAlarmMs = 0L
    }

    fun syncWatchdog(context: Context) {
        val prefs = Prefs(context)
        val wm = WorkManager.getInstance(context)
        if (prefs.enabled && prefs.watchdogEnabled) {
            val req = PeriodicWorkRequestBuilder<WatchdogWorker>(30, TimeUnit.MINUTES).build()
            wm.enqueueUniquePeriodicWork(WATCHDOG_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        } else {
            wm.cancelUniqueWork(WATCHDOG_WORK_NAME)
        }
    }

    fun syncForegroundGuard(context: Context) {
        val prefs = Prefs(context)
        if (prefs.enabled && (prefs.foregroundGuardEnabled || prefs.screenUnlockOnly)) {
            val i = Intent(context, ForegroundGuardService::class.java)
            try { ContextCompat.startForegroundService(context, i) } catch (_: Exception) {}
        } else {
            stopForegroundGuard(context)
        }
    }

    private fun stopForegroundGuard(context: Context) {
        try { context.stopService(Intent(context, ForegroundGuardService::class.java)) } catch (_: Exception) {}
    }

    private fun computeIntervalMinutes(prefs: Prefs, useFutureInterval: Boolean, nowMs: Long): Int {
        if (useFutureInterval) return prefs.futureIntervalMin
        val c = Calendar.getInstance().apply { timeInMillis = nowMs }
        if (prefs.weekendScheduleEnabled) {
            val dow = c.get(Calendar.DAY_OF_WEEK)
            if (dow == Calendar.FRIDAY || dow == Calendar.SATURDAY) return prefs.weekendIntervalMin
        }
        if (prefs.splitDaySchedule) {
            val h = c.get(Calendar.HOUR_OF_DAY)
            return if (h in 10..15) prefs.morningIntervalMin else prefs.eveningIntervalMin
        }
        return prefs.todayIntervalMin
    }

    private fun nextOccurrenceOfHour(hour: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= now.timeInMillis + 10_000L) target.add(Calendar.DAY_OF_YEAR, 1)
        return target.timeInMillis
    }

    private fun setExactAlarm(context: Context, reqCode: Int, action: String, triggerAt: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = buildPendingIntent(context, reqCode, action)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    fun isInQuietHours(nowMs: Long, startH: Int, endH: Int): Boolean {
        val c = Calendar.getInstance().apply { timeInMillis = nowMs }
        val h = c.get(Calendar.HOUR_OF_DAY)
        return if (startH < endH) h in startH until endH else (h >= startH || h < endH)
    }

    fun adjustForQuietHours(targetMs: Long, startH: Int, endH: Int): Long {
        if (startH == endH) return targetMs
        if (!isInQuietHours(targetMs, startH, endH)) return targetMs
        val c = Calendar.getInstance().apply { timeInMillis = targetMs }
        val h = c.get(Calendar.HOUR_OF_DAY)
        if (startH > endH && h >= startH) c.add(Calendar.DAY_OF_YEAR, 1)
        c.set(Calendar.HOUR_OF_DAY, endH)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    private fun buildPendingIntent(context: Context, reqCode: Int, action: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply { this.action = action }
        return PendingIntent.getBroadcast(
            context, reqCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
