package com.imparo.notifier

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ForegroundGuardService : Service() {

    private var unlockReceiverRegistered = false
    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            if (intent?.action == Intent.ACTION_USER_PRESENT) {
                val prefs = Prefs(context)
                if (prefs.enabled && prefs.screenUnlockOnly && prefs.waitingForUnlock) {
                    prefs.waitingForUnlock = false
                    val deliverIntent = Intent(context, ReminderReceiver::class.java).apply {
                        action = ReminderReceiver.ACT_UNLOCK_DELIVER
                    }
                    context.sendBroadcast(deliverIntent)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        try {
            val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(unlockReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(unlockReceiver, filter)
            }
            unlockReceiverRegistered = true
        } catch (_: Exception) {}
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = Prefs(this)
        if (!prefs.enabled || (!prefs.foregroundGuardEnabled && !prefs.screenUnlockOnly)) {
            stopSelf()
            return START_NOT_STICKY
        }
        NotificationHelper.ensureChannels(this)
        val statusText = when {
            prefs.waitingForUnlock -> "🔓 جملة جاهزة عند فتح الشاشة"
            prefs.waitUntilRated && prefs.hasPendingUnrated -> "🔒 بانتظار تقييم الجملة الحالية"
            prefs.pauseUntilMs > System.currentTimeMillis() -> "💤 موقوف مؤقتاً"
            prefs.nextAlarmMs > System.currentTimeMillis() -> {
                val fmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
                "⏰ الإشعار القادم الساعة ${fmt.format(Date(prefs.nextAlarmMs))}"
            }
            else -> "✅ الخدمة نشطة في الخلفية"
        }
        val notif = NotificationHelper.buildGuardNotification(this, statusText)
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else 0
        try {
            ServiceCompat.startForeground(this, NotificationHelper.GUARD_NOTIF_ID, notif, serviceType)
        } catch (_: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    // Android 15 dataSync timeout safety: stop cleanly instead of triggering ANR
    override fun onTimeout(startId: Int) {
        stopSelf()
    }

    override fun onDestroy() {
        if (unlockReceiverRegistered) {
            try { unregisterReceiver(unlockReceiver) } catch (_: Exception) {}
            unlockReceiverRegistered = false
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
