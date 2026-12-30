package com.imparo.notifier

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ImparoWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACT_WIDGET_SYNC = "com.imparo.notifier.WIDGET_SYNC"

        fun refreshAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ImparoWidgetProvider::class.java))
            if (ids.isEmpty()) return
            for (id in ids) {
                updateWidget(context, mgr, id)
            }
        }

        private fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val prefs = Prefs(context)
            val now = System.currentTimeMillis()
            val a1Due = prefs.loadCachedSentences("a1").count { SrsEngine.isDueIt(it, now) }
            val a2Due = prefs.loadCachedSentences("a2").count { SrsEngine.isDueIt(it, now) }
            val ratedToday = prefs.getRatedTodayCount()

            val statusText = when {
                !prefs.enabled -> "⏸️ متوقف · قيّمت اليوم: $ratedToday"
                prefs.waitUntilRated && prefs.hasPendingUnrated -> "🔒 بانتظار تقييم الجملة المعلّقة"
                prefs.pauseUntilMs > now -> "💤 موقوف مؤقتاً · قيّمت اليوم: $ratedToday"
                prefs.nextAlarmMs > now -> {
                    val fmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
                    "⏰ القادم ${fmt.format(Date(prefs.nextAlarmMs))} · قيّمت: $ratedToday"
                }
                else -> "✅ نشط · قيّمت اليوم: $ratedToday"
            }

            val views = RemoteViews(context.packageName, R.layout.widget_imparo).apply {
                setTextViewText(R.id.tvWidgetStreak, "🔥 ${prefs.cachedStreak}")
                setTextViewText(R.id.tvWidgetCounts, "اليوم — A1: $a1Due  |  A2: $a2Due")
                setTextViewText(R.id.tvWidgetStatus, statusText)

                val openApp = PendingIntent.getActivity(
                    context, 201,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widgetRoot, openApp)

                val quickIntent = Intent(context, QuickReviewActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val quickPi = PendingIntent.getActivity(
                    context, 202, quickIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.btnWidgetReview, quickPi)

                val syncIntent = Intent(context, ImparoWidgetProvider::class.java).apply {
                    action = ACT_WIDGET_SYNC
                }
                val syncPi = PendingIntent.getBroadcast(
                    context, 203, syncIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.btnWidgetSync, syncPi)
            }

            mgr.updateAppWidget(widgetId, views)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        super.onReceive(context, intent)
        if (intent?.action == ACT_WIDGET_SYNC) {
            val pending = goAsync()
            Thread {
                try {
                    SentencePicker.syncIfNeeded(Prefs(context), force = true)
                    refreshAll(context)
                } finally {
                    pending.finish()
                }
            }.start()
        }
    }
}
