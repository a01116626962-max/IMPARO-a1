package com.imparo.notifier

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

object ReviewCoordinator {

    private val ratingLock = Any()
    @Volatile
    private var inFlightKey: String? = null

    private fun acquireRatingSlot(key: String): Boolean {
        synchronized(ratingLock) {
            if (inFlightKey == key) return false
            inFlightKey = key
            return true
        }
    }

    private fun releaseRatingSlot(key: String) {
        synchronized(ratingLock) {
            if (inFlightKey == key) inFlightKey = null
        }
    }

    fun performRating(context: Context, picked: PickedSentence, rating: String, fromPopup: Boolean = false) {
        val uniqueKey = "${picked.sentence.levelId}:${picked.sentence.id}"
        if (!acquireRatingSlot(uniqueKey)) {
            DiagnosticEngine.log(context, "CONFLICT", "RatingGuard", "Blocked duplicate rating tap on $uniqueKey")
            return
        }

        try {
            val prefs = Prefs(context)
            val cfg = AppLevels.byId(picked.sentence.levelId)
            val patch = SrsEngine.buildRatingPatch(picked.sentence, rating, picked.isArabicReview)

            // 1. Immediate optimistic local response (instant UI, zero double-tap, stop overlapping TTS)
            TtsService.stop(context)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(NotificationHelper.NOTIF_ID)

            if (prefs.undoEnabled) {
                prefs.saveUndoSnapshot(UndoSnapshot(picked, rating, System.currentTimeMillis()))
            }

            // Apply patch to local cache immediately (Offline-First & 0 Firestore reads!)
            prefs.updateCachedSentence(cfg.id, picked.sentence.id) { it.applyPatchLocally(patch) }

            prefs.recordTodayRating(rating)
            val ratingAr = when (rating) {
                "easy" -> "😎 سهل"
                "medium" -> "🙂 متوسط"
                else -> "😰 صعب"
            }
            prefs.appendHistory(
                HistoryEntry(
                    timestamp = System.currentTimeMillis(),
                    levelId = picked.sentence.levelId,
                    italian = picked.sentence.italian,
                    arabic = picked.sentence.arabic,
                    action = ratingAr
                )
            )

            // Micro-Rehearsal Loop: if rated Hard, schedule a 10-min short-term consolidation ping
            if (rating == "hard" && prefs.microRehearsalEnabled) {
                prefs.saveMicroRehearsal(picked)
                AlarmScheduler.scheduleMicroRehearsal(context, 10)
            }

            // Unlock Wait-Until-Rated queue
            prefs.hasPendingUnrated = false
            prefs.waitingForUnlock = false
            AlarmScheduler.cancelNudge(context)

            // 2. Decide next UI step immediately (seamless Burst/Flow transition without killing the Island!)
            val continueBurst = !fromPopup && prefs.burstRemaining > 0
            val willContinue = !fromPopup && (prefs.flowMode || continueBurst)
            var deliveredNext = false

            if (willContinue) {
                if (continueBurst) prefs.burstRemaining = (prefs.burstRemaining - 1).coerceAtLeast(0)
                val next = SentencePicker.pickNext(prefs)
                if (next != null) {
                    deliverSentence(context, next, isBurstContinuation = true)
                    deliveredNext = true
                }
            }

            if (!deliveredNext) {
                if (!fromPopup) prefs.burstRemaining = 0
                FloatingIslandService.hide(context)
                if (prefs.undoEnabled && !fromPopup) {
                    NotificationHelper.showUndoNotification(context, picked, ratingAr)
                }
                if (prefs.enabled) {
                    AlarmScheduler.scheduleNext(context, useFutureInterval = picked.isFuture)
                } else {
                    ImparoWidgetProvider.refreshAll(context)
                }
            }

            // 3. Persist to Firestore + update meta/sync Sentinel (0 full-list reads!)
            try {
                if (FirestoreClient.patchSentence(cfg, picked.sentence.id, patch)) {
                    val rev = FirestoreClient.newRevToken("app")
                    prefs.setLocalSentencesRev(cfg.id, rev)
                    FirestoreClient.touchSyncMeta(cfg, sentencesRev = rev, writer = "app")
                }
                if (prefs.syncUserStats) {
                    val newStreak = FirestoreClient.recordUserReview(cfg, rating, picked.isArabicReview)
                    if (newStreak != null) prefs.cachedStreak = newStreak
                }
            } catch (e: Exception) {
                DiagnosticEngine.log(context, "ERROR", "FirestoreRate", "${cfg.label}/${picked.sentence.id}: ${e.message ?: e.javaClass.simpleName}")
            }
        } finally {
            releaseRatingSlot(uniqueKey)
        }
    }

    fun revealActive(context: Context, fromIsland: Boolean) {
        val prefs = Prefs(context)
        val full = prefs.loadActiveNotificationFull() ?: return
        val picked = full.first
        prefs.saveActiveNotification(picked, revealed = true, hintShown = full.third)

        if (!fromIsland || prefs.deliveryMode == 2) {
            NotificationHelper.showSentenceNotification(
                context, picked,
                revealed = true,
                hintShown = full.third,
                forceQuietShade = (fromIsland && prefs.deliveryMode == 2)
            )
        }
        if (!fromIsland && FloatingIslandService.isShowingRealIsland) {
            FloatingIslandService.syncState(context)
        }
        if (prefs.autoSpeak || prefs.displayMode == 2) {
            speak(context, prefs, picked.sentence.italian, levelId = picked.sentence.levelId, docId = picked.sentence.id)
        }
    }

    fun showHintActive(context: Context, fromIsland: Boolean) {
        val prefs = Prefs(context)
        val full = prefs.loadActiveNotificationFull() ?: return
        val picked = full.first
        prefs.saveActiveNotification(picked, revealed = full.second, hintShown = true)

        if (!fromIsland || prefs.deliveryMode == 2) {
            NotificationHelper.showSentenceNotification(
                context, picked,
                revealed = full.second,
                hintShown = true,
                forceQuietShade = (fromIsland && prefs.deliveryMode == 2)
            )
        }
        if (!fromIsland && FloatingIslandService.isShowingRealIsland) {
            FloatingIslandService.syncState(context)
        }
    }

    fun toggleStar(context: Context, picked: PickedSentence): PickedSentence {
        val prefs = Prefs(context)
        val s = picked.sentence
        val newVal = !s.isStarred
        val cfg = AppLevels.byId(s.levelId)
        val updatedSentence = s.copy(isStarred = newVal)
        val updatedPicked = picked.copy(sentence = updatedSentence)

        // Update local cache immediately
        prefs.updateCachedSentence(s.levelId, s.id) { it.copy(isStarred = newVal) }

        // Keep active session state in sync so repeated taps truly toggle ON/OFF
        val activeFull = prefs.loadActiveNotificationFull()
        if (activeFull != null && activeFull.first.sentence.id == s.id && activeFull.first.sentence.levelId == s.levelId) {
            prefs.saveActiveNotification(updatedPicked, revealed = activeFull.second, hintShown = activeFull.third)
            if (prefs.deliveryMode != 1) {
                NotificationHelper.showSentenceNotification(
                    context, updatedPicked,
                    revealed = activeFull.second,
                    hintShown = activeFull.third,
                    forceQuietShade = (prefs.deliveryMode == 2)
                )
            }
            if (FloatingIslandService.isShowingRealIsland) {
                FloatingIslandService.syncState(context)
            }
        }

        prefs.appendHistory(
            HistoryEntry(
                timestamp = System.currentTimeMillis(),
                levelId = s.levelId,
                italian = s.italian,
                arabic = s.arabic,
                action = if (newVal) "⭐ تمييز" else "☆ إلغاء نجمة"
            )
        )

        try {
            if (FirestoreClient.setSentenceFlag(cfg, s.id, "is_starred", newVal)) {
                val rev = FirestoreClient.newRevToken("app")
                prefs.setLocalSentencesRev(cfg.id, rev)
                FirestoreClient.touchSyncMeta(cfg, sentencesRev = rev, writer = "app")
            }
        } catch (_: Exception) {}

        return updatedPicked
    }

    fun freezeSentence(context: Context, picked: PickedSentence) {
        val prefs = Prefs(context)
        val s = picked.sentence
        val cfg = AppLevels.byId(s.levelId)
        TtsService.stop(context)

        prefs.updateCachedSentence(s.levelId, s.id) { it.copy(isFrozen = true) }
        prefs.appendHistory(
            HistoryEntry(
                timestamp = System.currentTimeMillis(),
                levelId = s.levelId,
                italian = s.italian,
                arabic = s.arabic,
                action = "❄️ تجميد"
            )
        )
        unlockAndResume(context)

        try {
            if (FirestoreClient.setSentenceFlag(cfg, s.id, "is_frozen", true)) {
                val rev = FirestoreClient.newRevToken("app")
                prefs.setLocalSentencesRev(cfg.id, rev)
                FirestoreClient.touchSyncMeta(cfg, sentencesRev = rev, writer = "app")
            }
        } catch (_: Exception) {}
    }

    fun rehabSentence(context: Context, picked: PickedSentence) {
        val prefs = Prefs(context)
        val s = picked.sentence
        val cfg = AppLevels.byId(s.levelId)
        val field = if (picked.isArabicReview) "ar_in_rehab" else "in_rehab"
        TtsService.stop(context)

        prefs.updateCachedSentence(s.levelId, s.id) {
            if (picked.isArabicReview) it.copy(arInRehab = true) else it.copy(inRehab = true)
        }
        prefs.appendHistory(
            HistoryEntry(
                timestamp = System.currentTimeMillis(),
                levelId = s.levelId,
                italian = s.italian,
                arabic = s.arabic,
                action = "🎯 تأهيل"
            )
        )
        unlockAndResume(context)

        try {
            if (FirestoreClient.setSentenceFlag(cfg, s.id, field, true)) {
                val rev = FirestoreClient.newRevToken("app")
                prefs.setLocalSentencesRev(cfg.id, rev)
                FirestoreClient.touchSyncMeta(cfg, sentencesRev = rev, writer = "app")
            }
        } catch (_: Exception) {}
    }

    fun skipActive(context: Context, preserveBurst: Boolean = true) {
        val prefs = Prefs(context)
        TtsService.stop(context)
        prefs.hasPendingUnrated = false
        val next = SentencePicker.pickNext(prefs)
        if (next != null) {
            deliverSentence(context, next, isNudge = false, isBurstContinuation = preserveBurst)
        } else {
            unlockAndResume(context)
        }
    }

    fun snoozeActive(context: Context, minutes: Int = 10) {
        TtsService.stop(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NotificationHelper.NOTIF_ID)
        FloatingIslandService.hide(context)
        AlarmScheduler.cancelNudge(context)
        AlarmScheduler.scheduleSnooze(context, minutes)
    }

    fun handleIslandDismissed(context: Context, isAutoHide: Boolean) {
        val prefs = Prefs(context)
        TtsService.stop(context)
        // Safety net for Island-Only mode when Wait-Until-Rated is active:
        // never leave the queue deadlocked with no way for the user to finish rating!
        if (prefs.deliveryMode == 1 && prefs.waitUntilRated && prefs.hasPendingUnrated) {
            if (!isAutoHide && prefs.unlockOnDismiss) {
                unlockAndResume(context)
            } else {
                val activeFull = prefs.loadActiveNotificationFull()
                if (activeFull != null) {
                    DiagnosticEngine.log(context, "CONFLICT", "IslandSafetyNet", "Dropped quiet shade fallback (isAutoHide=$isAutoHide) to prevent waitUntilRated deadlock")
                    NotificationHelper.showSentenceNotification(
                        context, activeFull.first,
                        revealed = activeFull.second,
                        hintShown = activeFull.third,
                        forceQuietShade = true
                    )
                }
            }
        }
    }

    fun performUndo(context: Context): Boolean {
        val prefs = Prefs(context)
        val snap = prefs.loadUndoSnapshot() ?: return false
        val s = snap.picked.sentence
        val cfg = AppLevels.byId(s.levelId)
        TtsService.stop(context)

        val revertPatch = s.toRevertPatch()
        prefs.updateCachedSentence(cfg.id, s.id) { it.applyPatchLocally(revertPatch) }
        prefs.decrementRatedToday(snap.rating)
        prefs.saveUndoSnapshot(null)
        prefs.appendHistory(
            HistoryEntry(
                timestamp = System.currentTimeMillis(),
                levelId = s.levelId,
                italian = s.italian,
                arabic = s.arabic,
                action = "↩️ تراجع"
            )
        )
        if (prefs.waitUntilRated) {
            prefs.hasPendingUnrated = true
            prefs.pendingSentAtMs = System.currentTimeMillis()
            AlarmScheduler.cancelMainAlarmOnly(context)
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NotificationHelper.UNDO_NOTIF_ID)

        // Restore sentence respecting the user's deliveryMode (Island or Notification)
        prefs.saveActiveNotification(snap.picked, revealed = true, hintShown = false)
        if (shouldUseIslandNow(context, prefs)) {
            FloatingIslandService.show(context, isNudge = false, isMicroRehearsal = false)
            if (prefs.deliveryMode == 2) {
                NotificationHelper.showSentenceNotification(context, snap.picked, revealed = true, forceQuietShade = true)
            }
        } else {
            NotificationHelper.showSentenceNotification(context, snap.picked, revealed = true)
        }
        ImparoWidgetProvider.refreshAll(context)

        return try {
            val ok = FirestoreClient.patchSentence(cfg, s.id, revertPatch)
            if (ok) {
                val rev = FirestoreClient.newRevToken("app")
                prefs.setLocalSentencesRev(cfg.id, rev)
                FirestoreClient.touchSyncMeta(cfg, sentencesRev = rev, writer = "app")
            }
            ok
        } catch (_: Exception) {
            false
        }
    }

    private fun shouldUseIslandNow(context: Context, prefs: Prefs): Boolean {
        val canOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isLocked = km?.isKeyguardLocked == true
        val isInteractive = pm?.isInteractive ?: true
        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val landscapeQuietOnly = isLandscape && prefs.islandLandscapeBehavior == 2
        return prefs.deliveryMode in 1..2 && canOverlay && !isLocked && isInteractive && !landscapeQuietOnly
    }

    fun deliverSentence(
        context: Context,
        picked: PickedSentence,
        isNudge: Boolean = false,
        isMicroRehearsal: Boolean = false,
        isBurstContinuation: Boolean = false
    ) {
        val prefs = Prefs(context)
        prefs.saveActiveNotification(picked, revealed = false, hintShown = false)

        if (!isNudge && !isMicroRehearsal && !isBurstContinuation) {
            prefs.burstRemaining = (prefs.burstCount - 1).coerceAtLeast(0)
        }

        if (!isNudge && !isMicroRehearsal) {
            prefs.markSeenToday("${picked.sentence.levelId}:${picked.sentence.id}")
            prefs.appendHistory(
                HistoryEntry(
                    timestamp = System.currentTimeMillis(),
                    levelId = picked.sentence.levelId,
                    italian = picked.sentence.italian,
                    arabic = picked.sentence.arabic,
                    action = if (prefs.deliveryMode in 1..2) "🏝️ جزيرة" else "🔔 إشعار"
                )
            )
            if (prefs.waitUntilRated) {
                prefs.hasPendingUnrated = true
                prefs.pendingSentAtMs = System.currentTimeMillis()
            }
        }

        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val landscapeQuietOnly = isLandscape && prefs.islandLandscapeBehavior == 2
        val useIslandNow = shouldUseIslandNow(context, prefs)

        if (useIslandNow) {
            FloatingIslandService.show(context, isNudge = isNudge, isMicroRehearsal = isMicroRehearsal)
            if (prefs.deliveryMode == 2) {
                NotificationHelper.showSentenceNotification(
                    context, picked,
                    revealed = false,
                    isNudge = isNudge,
                    isMicroRehearsal = isMicroRehearsal,
                    forceQuietShade = true
                )
            }
        } else {
            FloatingIslandService.hide(context)
            NotificationHelper.showSentenceNotification(
                context, picked,
                revealed = false,
                isNudge = isNudge,
                isMicroRehearsal = isMicroRehearsal,
                forceQuietShade = landscapeQuietOnly
            )
        }

        // Only auto-speak immediately if not starting in collapsed compact pill
        if (prefs.autoSpeak && !isNudge && !(useIslandNow && prefs.islandStartCompact)) {
            speak(context, prefs, picked.sentence.italian, levelId = picked.sentence.levelId, docId = picked.sentence.id)
        }

        if (prefs.enabled && !isMicroRehearsal) {
            if (prefs.waitUntilRated && prefs.hasPendingUnrated) {
                AlarmScheduler.cancelMainAlarmOnly(context)
                if (prefs.nudgeEnabled) AlarmScheduler.scheduleNudge(context)
                AlarmScheduler.syncForegroundGuard(context)
            } else {
                AlarmScheduler.scheduleNext(context, useFutureInterval = picked.isFuture)
            }
        }
        ImparoWidgetProvider.refreshAll(context)
    }

    fun unlockAndResume(context: Context) {
        val prefs = Prefs(context)
        TtsService.stop(context)
        prefs.hasPendingUnrated = false
        prefs.waitingForUnlock = false
        prefs.burstRemaining = 0
        AlarmScheduler.cancelNudge(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NotificationHelper.NOTIF_ID)
        FloatingIslandService.hide(context)
        if (prefs.enabled) {
            AlarmScheduler.scheduleNext(context, useFutureInterval = false)
        } else {
            ImparoWidgetProvider.refreshAll(context)
        }
    }

    fun speak(
        context: Context,
        prefs: Prefs,
        text: String,
        forceSlow: Boolean = false,
        levelId: String = "",
        docId: String = "",
        audioType: String = "sentences"
    ) {
        val i = Intent(context, TtsService::class.java).apply {
            putExtra("text", text)
            putExtra("level_id", levelId)
            putExtra("doc_id", docId)
            putExtra("audio_type", audioType)
            putExtra("rate", if (forceSlow || prefs.slowSpeech) 0.6f else 0.9f)
            putExtra("echo", !forceSlow && prefs.echoTtsEnabled)
            putExtra("pocket_loop", !forceSlow && prefs.pocketAudioLoop)
        }
        try { context.startService(i) } catch (_: Exception) {}
    }
}
