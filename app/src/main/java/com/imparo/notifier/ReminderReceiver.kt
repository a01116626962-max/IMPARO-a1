package com.imparo.notifier

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.PowerManager

class ReminderReceiver : BroadcastReceiver() {
    companion object {
        const val ACT_MAIN = "com.imparo.notifier.ALARM_MAIN"
        const val ACT_UNLOCK_DELIVER = "com.imparo.notifier.ALARM_UNLOCK_DELIVER"
        const val ACT_SNOOZE = "com.imparo.notifier.ALARM_SNOOZE"
        const val ACT_MICRO_REHEARSAL = "com.imparo.notifier.ALARM_MICRO_REHEARSAL"
        const val ACT_NUDGE = "com.imparo.notifier.ALARM_NUDGE"
        const val ACT_MORNING = "com.imparo.notifier.ALARM_MORNING"
        const val ACT_STREAK_SAVER = "com.imparo.notifier.ALARM_STREAK_SAVER"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: ACT_MAIN
        val pending = goAsync()
        Thread {
            try {
                val prefs = Prefs(context)
                if (!prefs.enabled) return@Thread
                val now = System.currentTimeMillis()

                // Auto-Profile Scheduler: seamlessly switch active profile by time of day
                prefs.applyScheduledProfileIfNeeded(now)

                when (action) {
                    ACT_MORNING -> {
                        val todayKey = SrsEngine.reviewDayKey(now)
                        if (prefs.morningSummaryEnabled && prefs.lastMorningDayKey != todayKey) {
                            SentencePicker.syncIfNeeded(prefs, force = true)
                            val a1Due = prefs.loadCachedSentences("a1").count { SrsEngine.isDueIt(it, now) }
                            val a2Due = prefs.loadCachedSentences("a2").count { SrsEngine.isDueIt(it, now) }
                            if (a1Due + a2Due > 0) NotificationHelper.showMorningSummary(context, a1Due, a2Due)
                            prefs.lastMorningDayKey = todayKey
                        }
                        AlarmScheduler.scheduleDailyEvents(context)
                        ImparoWidgetProvider.refreshAll(context)
                        return@Thread
                    }

                    ACT_STREAK_SAVER -> {
                        val todayKey = SrsEngine.reviewDayKey(now)
                        if (prefs.streakSaverEnabled &&
                            prefs.lastStreakSaverDayKey != todayKey &&
                            prefs.getRatedTodayCount() == 0
                        ) {
                            NotificationHelper.showStreakSaver(context, prefs.cachedStreak)
                            prefs.lastStreakSaverDayKey = todayKey
                        }
                        AlarmScheduler.scheduleDailyEvents(context)
                        return@Thread
                    }

                    ACT_SNOOZE -> {
                        val active = prefs.loadActiveNotification()
                        if (active != null) {
                            ReviewCoordinator.deliverSentence(context, active.first, isNudge = false)
                        } else {
                            AlarmScheduler.scheduleNext(context, false)
                        }
                        return@Thread
                    }

                    ACT_MICRO_REHEARSAL -> {
                        val hardPicked = prefs.loadMicroRehearsal()
                        prefs.saveMicroRehearsal(null)
                        if (hardPicked != null && prefs.microRehearsalEnabled) {
                            if (!(prefs.waitUntilRated && prefs.hasPendingUnrated)) {
                                ReviewCoordinator.deliverSentence(context, hardPicked, isMicroRehearsal = true)
                            }
                        }
                        return@Thread
                    }

                    ACT_NUDGE -> {
                        if (prefs.waitUntilRated && prefs.nudgeEnabled && prefs.hasPendingUnrated) {
                            if (prefs.quietEnabled && AlarmScheduler.isInQuietHours(now, prefs.quietStartHour, prefs.quietEndHour)) {
                                AlarmScheduler.scheduleNudge(context)
                                return@Thread
                            }
                            val active = prefs.loadActiveNotification()
                            if (active != null) {
                                ReviewCoordinator.deliverSentence(context, active.first, isNudge = true)
                            }
                        }
                        return@Thread
                    }

                    else -> {
                        if (prefs.pauseUntilMs > now) {
                            AlarmScheduler.scheduleNext(context, false)
                            return@Thread
                        }
                        if (prefs.quietEnabled && AlarmScheduler.isInQuietHours(now, prefs.quietStartHour, prefs.quietEndHour)) {
                            AlarmScheduler.scheduleNext(context, false)
                            return@Thread
                        }

                        if (prefs.waitUntilRated && prefs.hasPendingUnrated) {
                            AlarmScheduler.cancelMainAlarmOnly(context)
                            if (prefs.nudgeEnabled) AlarmScheduler.scheduleNudge(context)
                            return@Thread
                        }

                        if (prefs.dailyCapEnabled && prefs.getRatedTodayCount() >= prefs.dailyCapCount) {
                            AlarmScheduler.scheduleNext(context, useFutureInterval = true)
                            return@Thread
                        }

                        if (prefs.audioAwareDefer && isUserInCallOrMedia(context)) {
                            AlarmScheduler.scheduleDefer(context, 10)
                            return@Thread
                        }

                        if (action != ACT_UNLOCK_DELIVER && prefs.screenUnlockOnly && !isDeviceUnlocked(context)) {
                            prefs.waitingForUnlock = true
                            AlarmScheduler.syncForegroundGuard(context)
                            AlarmScheduler.scheduleDefer(context, 5)
                            return@Thread
                        }

                        prefs.waitingForUnlock = false
                        SentencePicker.syncIfNeeded(prefs, force = false)
                        val picked = SentencePicker.pickNext(prefs)
                        if (picked != null) {
                            ReviewCoordinator.deliverSentence(context, picked, isNudge = false)
                        } else {
                            AlarmScheduler.scheduleNext(context, useFutureInterval = true)
                        }
                    }
                }
            } catch (e: Exception) {
                DiagnosticEngine.log(context, "ERROR", "Reminder:$action", "${e.javaClass.simpleName}: ${e.message}")
            } finally {
                pending.finish()
            }
        }.start()
    }

    private fun isUserInCallOrMedia(context: Context): Boolean {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.isMusicActive ||
                am.mode == AudioManager.MODE_IN_CALL ||
                am.mode == AudioManager.MODE_IN_COMMUNICATION ||
                am.mode == AudioManager.MODE_RINGTONE
        } catch (_: Exception) {
            false
        }
    }

    private fun isDeviceUnlocked(context: Context): Boolean {
        return try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            pm.isInteractive && !km.isKeyguardLocked
        } catch (_: Exception) {
            true
        }
    }
}
