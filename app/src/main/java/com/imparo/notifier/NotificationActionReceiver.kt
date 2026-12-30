package com.imparo.notifier

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class NotificationActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACT_REVEAL = "com.imparo.notifier.ACT_REVEAL"
        const val ACT_HINT = "com.imparo.notifier.ACT_HINT"
        const val ACT_SPEAK = "com.imparo.notifier.ACT_SPEAK"
        const val ACT_SNOOZE = "com.imparo.notifier.ACT_SNOOZE"
        const val ACT_NEXT = "com.imparo.notifier.ACT_NEXT"
        const val ACT_RATE_EASY = "com.imparo.notifier.ACT_RATE_EASY"
        const val ACT_RATE_MED = "com.imparo.notifier.ACT_RATE_MED"
        const val ACT_RATE_HARD = "com.imparo.notifier.ACT_RATE_HARD"
        const val ACT_STAR = "com.imparo.notifier.ACT_STAR"
        const val ACT_FREEZE = "com.imparo.notifier.ACT_FREEZE"
        const val ACT_UNDO = "com.imparo.notifier.ACT_UNDO"
        const val ACT_DISMISSED = "com.imparo.notifier.ACT_DISMISSED"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val pending = goAsync()
        Thread {
            try {
                val prefs = Prefs(context)
                val active = prefs.loadActiveNotification()
                when (action) {
                    ACT_REVEAL -> {
                        ReviewCoordinator.revealActive(context, fromIsland = false)
                    }
                    ACT_HINT -> {
                        ReviewCoordinator.showHintActive(context, fromIsland = false)
                    }
                    ACT_SPEAK -> {
                        if (active != null) {
                            ReviewCoordinator.speak(context, prefs, active.first.sentence.italian, levelId = active.first.sentence.levelId, docId = active.first.sentence.id)
                        }
                    }
                    ACT_SNOOZE -> {
                        ReviewCoordinator.snoozeActive(context, 10)
                    }
                    ACT_STAR -> {
                        if (active != null) {
                            ReviewCoordinator.toggleStar(context, active.first)
                        }
                    }
                    ACT_FREEZE -> {
                        if (active != null) {
                            ReviewCoordinator.freezeSentence(context, active.first)
                        }
                    }
                    ACT_NEXT -> {
                        ReviewCoordinator.skipActive(context, preserveBurst = true)
                    }
                    ACT_RATE_EASY, ACT_RATE_MED, ACT_RATE_HARD -> {
                        if (active != null) {
                            val rating = when (action) {
                                ACT_RATE_EASY -> "easy"
                                ACT_RATE_MED -> "medium"
                                else -> "hard"
                            }
                            ReviewCoordinator.performRating(context, active.first, rating, fromPopup = false)
                        }
                    }
                    ACT_UNDO -> {
                        ReviewCoordinator.performUndo(context)
                    }
                    ACT_DISMISSED -> {
                        // In Dual Mode, swiping away the quiet shade notification while the Island is active on screen
                        // must NOT kill the active Island or unlock the queue prematurely.
                        if (FloatingIslandService.isShowingRealIsland) return@Thread
                        if (prefs.waitUntilRated && prefs.unlockOnDismiss && prefs.hasPendingUnrated) {
                            ReviewCoordinator.unlockAndResume(context)
                        }
                    }
                }
            } catch (e: Exception) {
                DiagnosticEngine.log(context, "ERROR", "NotifAction:$action", "${e.javaClass.simpleName}: ${e.message}")
            } finally {
                pending.finish()
            }
        }.start()
    }
}
