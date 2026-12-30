package com.imparo.notifier

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat

object NotificationHelper {
    const val NOTIF_ID = 7701
    const val UNDO_NOTIF_ID = 7702
    const val SUMMARY_NOTIF_ID = 7703
    const val GUARD_NOTIF_ID = 7704

    private const val CH_SOUND = "imparo_sound_v1"
    private const val CH_QUIET_SHADE = "imparo_quiet_shade_v25"
    private const val CH_VIBRATE = "imparo_vibrate_v1"
    private const val CH_SILENT = "imparo_silent_v1"
    private const val CH_GUARD = "imparo_guard_v2"

    val BUTTON_KEYS = listOf(
        "reveal", "hint", "easy", "medium", "hard",
        "speak", "snooze", "next", "popup", "site", "star", "freeze", "none"
    )

    val BUTTON_LABELS = listOf(
        "👁️ كشف",
        "💡 تلميح",
        "😎 سهل",
        "🙂 متوسط",
        "😰 صعب",
        "🔊 نطق",
        "⏰ +10د",
        "⏭️ التالي",
        "⚡ بطاقة",
        "🌐 الموقع",
        "⭐ نجمة",
        "❄️ تجميد",
        "(بدون زر)"
    )

    fun buttonLabel(key: String, isStarred: Boolean = false): String {
        if (key == "star") return if (isStarred) "⭐ مُمَيّزة" else "☆ نجمة"
        val idx = BUTTON_KEYS.indexOf(key)
        return if (idx >= 0) BUTTON_LABELS[idx] else ""
    }

    fun makeHintText(fullText: String): String {
        val words = fullText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size <= 2) return words.firstOrNull()?.take(3)?.plus("...") ?: "..."
        return "${words[0]} ${words[1]} ..."
    }

    fun makeClozeText(italian: String, seed: String): String {
        val matches = Regex("[\\p{L}’']{4,}").findAll(italian).toList()
        if (matches.isEmpty()) return italian
        val chosen = matches[kotlin.math.abs(seed.hashCode()) % matches.size]
        return italian.replaceRange(chosen.range, "_____")
    }

    fun makeClozeHintText(italian: String, seed: String): String {
        val matches = Regex("[\\p{L}’']{4,}").findAll(italian).toList()
        if (matches.isEmpty()) return makeHintText(italian)
        val chosen = matches[kotlin.math.abs(seed.hashCode()) % matches.size].value
        val showLen = if (chosen.length >= 6) 3 else 2
        return "${chosen.take(showLen)}... (${chosen.length} أحرف)"
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val chSound = NotificationChannel(CH_SOUND, "تذكيرات Imparo (نافذة منبثقة + صوت)", NotificationManager.IMPORTANCE_HIGH).apply {
            enableVibration(true)
        }
        val chQuietShade = NotificationChannel(CH_QUIET_SHADE, "تذكيرات Imparo (هادئ في شريط الإشعارات)", NotificationManager.IMPORTANCE_DEFAULT).apply {
            enableVibration(true)
        }
        val chVib = NotificationChannel(CH_VIBRATE, "تذكيرات Imparo (اهتزاز فقط)", NotificationManager.IMPORTANCE_DEFAULT).apply {
            setSound(null, null)
            enableVibration(true)
        }
        val chSilent = NotificationChannel(CH_SILENT, "تذكيرات Imparo (صامت)", NotificationManager.IMPORTANCE_LOW).apply {
            setSound(null, null)
            enableVibration(false)
        }
        val chGuard = NotificationChannel(CH_GUARD, "شريط الحماية الخلفي (شاومي)", NotificationManager.IMPORTANCE_MIN).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        nm.createNotificationChannels(listOf(chSound, chQuietShade, chVib, chSilent, chGuard))
    }

    fun showSentenceNotification(
        context: Context,
        picked: PickedSentence,
        revealed: Boolean,
        isNudge: Boolean = false,
        hintShown: Boolean = false,
        isMicroRehearsal: Boolean = false,
        forceQuietShade: Boolean = false
    ) {
        ensureChannels(context)
        val prefs = Prefs(context)
        prefs.saveActiveNotification(picked, revealed, hintShown)
        val s = picked.sentence

        val channelId = if (forceQuietShade) {
            if (prefs.alertStyle == 2) CH_SILENT else CH_QUIET_SHADE
        } else {
            when (prefs.alertStyle) {
                1 -> CH_VIBRATE
                2 -> CH_SILENT
                else -> if (prefs.headsUpEnabled) CH_SOUND else CH_QUIET_SHADE
            }
        }

        val lvlLabel = AppLevels.byId(s.levelId).label
        val dayTag = when {
            isMicroRehearsal -> "تثبيت سريع 🔁"
            !picked.isFuture -> "اليوم"
            picked.dayOffset == 1 -> "الغد (+1)"
            picked.dayOffset == 2 -> "بعد الغد (+2)"
            else -> "+${picked.dayOffset} أيام"
        }
        val streakTag = if (picked.isArabicReview) {
            if (s.arEasyStreak > 0) " · ع س×${s.arEasyStreak}" else ""
        } else {
            if (s.easyStreak > 0) " · س×${s.easyStreak}" else ""
        }
        val burstTag = if (prefs.burstCount > 1) {
            val curIdx = (prefs.burstCount - prefs.burstRemaining).coerceIn(1, prefs.burstCount)
            " · $curIdx/${prefs.burstCount}"
        } else ""
        val lockIcon = if (prefs.waitUntilRated && !isMicroRehearsal) "🔒 " else ""
        val prefix = when {
            isMicroRehearsal -> "🔁 "
            isNudge -> "⏳ تذكير: "
            else -> lockIcon
        }

        val title = if (prefs.showMeta) {
            "${prefix}Imparo $lvlLabel · $dayTag (متبقي ${picked.remainingInBucket})$streakTag$burstTag"
        } else {
            "${prefix}Imparo $lvlLabel$burstTag"
        }

        val showBothNow = revealed || prefs.displayMode == 1
        val displayItalian = if (prefs.clozeMode && !showBothNow) makeClozeText(s.italian, s.id) else s.italian
        val bodyText = when {
            showBothNow -> "${s.italian}\n${s.arabic}"
            prefs.clozeMode -> {
                if (hintShown) "$displayItalian\n${s.arabic}\n💡 ${makeClozeHintText(s.italian, s.id)}"
                else "$displayItalian\n${s.arabic}\n(أكمل الكلمة الناقصة ثم اضغط «كشف»)"
            }
            prefs.displayMode == 2 -> {
                if (hintShown) "${s.arabic}\n💡 ${makeHintText(s.italian)}"
                else "${s.arabic}\n(اضغط «كشف» لإظهار الإيطالية)"
            }
            else -> {
                if (hintShown) "${s.italian}\n💡 ${makeHintText(s.arabic)}"
                else "${s.italian}\n(اضغط «كشف» لإظهار الترجمة)"
            }
        }

        val accentColor = try { Color.parseColor(prefs.notifColorHex) } catch (_: Exception) { Color.parseColor("#2D7A68") }
        val contentIntent = buildTapPendingIntent(context, prefs, s)
        val deleteIntent = actionPi(context, NotificationActionReceiver.ACT_DISMISSED, 130)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(accentColor)
            .setColorized(prefs.notifColorized)
            .setContentTitle(title)
            .setContentText(if (prefs.displayMode == 2 && !showBothNow && !prefs.clozeMode) s.arabic else displayItalian)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setContentIntent(contentIntent)
            .setDeleteIntent(deleteIntent)
            .setOngoing(prefs.ongoing)
            .setOnlyAlertOnce(forceQuietShade || ((revealed || hintShown) && !isNudge))
            .setAutoCancel(false)

        if (prefs.showProgressBar) {
            val done = prefs.getRatedTodayCount()
            val total = (done + picked.remainingInBucket).coerceAtLeast(1)
            builder.setProgress(total, done.coerceAtMost(total), false)
        }

        val slots = if (showBothNow) {
            listOf(prefs.postBtn1, prefs.postBtn2, prefs.postBtn3)
        } else {
            listOf(prefs.preBtn1, prefs.preBtn2, prefs.preBtn3)
        }
        slots.forEach { key ->
            addButtonByKey(context, builder, prefs, s, key)
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, builder.build())
    }

    private fun addButtonByKey(
        context: Context,
        builder: NotificationCompat.Builder,
        prefs: Prefs,
        s: Sentence,
        key: String
    ) {
        when (key) {
            "reveal" -> builder.addAction(0, "👁️ كشف", actionPi(context, NotificationActionReceiver.ACT_REVEAL, 104))
            "hint" -> builder.addAction(0, "💡 تلميح", actionPi(context, NotificationActionReceiver.ACT_HINT, 107))
            "easy" -> builder.addAction(0, "😎 سهل", actionPi(context, NotificationActionReceiver.ACT_RATE_EASY, 101))
            "medium" -> builder.addAction(0, "🙂 متوسط", actionPi(context, NotificationActionReceiver.ACT_RATE_MED, 102))
            "hard" -> builder.addAction(0, "😰 صعب", actionPi(context, NotificationActionReceiver.ACT_RATE_HARD, 103))
            "speak" -> builder.addAction(0, "🔊 نطق", actionPi(context, NotificationActionReceiver.ACT_SPEAK, 106))
            "snooze" -> builder.addAction(0, "⏰ +10د", actionPi(context, NotificationActionReceiver.ACT_SNOOZE, 108))
            "next" -> builder.addAction(0, "⏭️ التالي", actionPi(context, NotificationActionReceiver.ACT_NEXT, 105))
            "popup" -> builder.addAction(0, "⚡ بطاقة", popupPi(context))
            "site" -> builder.addAction(0, "🌐 الموقع", openSitePi(context, prefs, s))
            "star" -> builder.addAction(0, if (s.isStarred) "⭐ مُمَيّزة" else "☆ نجمة", actionPi(context, NotificationActionReceiver.ACT_STAR, 109))
            "freeze" -> builder.addAction(0, "❄️ تجميد", actionPi(context, NotificationActionReceiver.ACT_FREEZE, 110))
        }
    }

    fun showUndoNotification(context: Context, picked: PickedSentence, ratingLabel: String) {
        ensureChannels(context)
        val accentColor = try { Color.parseColor(Prefs(context).notifColorHex) } catch (_: Exception) { Color.parseColor("#2D7A68") }
        val builder = NotificationCompat.Builder(context, CH_SILENT)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(accentColor)
            .setContentTitle("✅ تم التقييم: $ratingLabel")
            .setContentText(picked.sentence.italian)
            .setTimeoutAfter(12_000L)
            .setAutoCancel(true)
            .addAction(0, "↩️ تراجع عن التقييم", actionPi(context, NotificationActionReceiver.ACT_UNDO, 140))

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(UNDO_NOTIF_ID, builder.build())
    }

    fun showMorningSummary(context: Context, a1Due: Int, a2Due: Int) {
        ensureChannels(context)
        val openApp = PendingIntent.getActivity(
            context, 150, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, CH_SOUND)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("🌅 صباح الخير! ملخص يومك في Imparo")
            .setContentText("مستحق اليوم — A1: $a1Due جملة | A2: $a2Due جملة")
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .addAction(0, "⚡ ابدأ المراجعة السريعة", popupPi(context))

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(SUMMARY_NOTIF_ID, builder.build())
    }

    fun showStreakSaver(context: Context, streak: Int) {
        ensureChannels(context)
        val builder = NotificationCompat.Builder(context, CH_SOUND)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("🔥 احمِ سلسلتك اليوم (${streak} يوم)!")
            .setContentText("لم تراجع أي جملة اليوم بعد — اضغط لمراجعة جملة واحدة سريعاً.")
            .setContentIntent(popupPi(context))
            .setAutoCancel(true)
            .addAction(0, "⚡ راجع جملة الآن", popupPi(context))

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(SUMMARY_NOTIF_ID, builder.build())
    }

    fun buildGuardNotification(context: Context, statusText: String): Notification {
        ensureChannels(context)
        val openApp = PendingIntent.getActivity(
            context, 160, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CH_GUARD)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Imparo Notifier نشط")
            .setContentText(statusText)
            .setContentIntent(openApp)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun popupPi(context: Context): PendingIntent {
        return PendingIntent.getActivity(
            context, 119,
            Intent(context, QuickReviewActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildTapPendingIntent(context: Context, prefs: Prefs, s: Sentence): PendingIntent {
        return when (prefs.tapAction) {
            0 -> if (prefs.popupEnabled) popupPi(context) else openSitePi(context, prefs, s)
            1 -> openSitePi(context, prefs, s)
            2 -> actionPi(context, NotificationActionReceiver.ACT_REVEAL, 120)
            else -> PendingIntent.getActivity(
                context, 121, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }

    private fun openSitePi(context: Context, prefs: Prefs, s: Sentence): PendingIntent {
        val url = if (s.levelId == "a1") prefs.urlA1 else prefs.urlA2
        val intent = if (url.startsWith("http://") || url.startsWith("https://")) {
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
        } else {
            Intent(context, MainActivity::class.java)
        }
        return PendingIntent.getActivity(
            context, 122, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun actionPi(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply { this.action = action }
        return PendingIntent.getBroadcast(
            context, reqCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
