package com.imparo.notifier

import android.Manifest
import android.app.AlarmManager
import android.app.AlertDialog
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DiagnosticEngine {

    private const val PREF_NAME = "imparo_diag_logs"
    private const val KEY_LOGS = "entries_json"
    private const val MAX_ENTRIES = 120
    private val lock = Any()

    @Volatile
    private var crashHandlerInstalled = false

    fun installCrashHandler(context: Context) {
        if (crashHandlerInstalled) return
        crashHandlerInstalled = true
        val appCtx = context.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val trace = throwable.stackTraceToString().take(900)
                log(appCtx, "CRASH", "Uncaught:${thread.name}", "${throwable.javaClass.simpleName}: ${throwable.message}\n$trace")
            } catch (_: Exception) {}
            prev?.uncaughtException(thread, throwable)
        }
    }

    fun log(context: Context, level: String, tag: String, message: String) {
        synchronized(lock) {
            try {
                val sp = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                val raw = sp.getString(KEY_LOGS, "[]") ?: "[]"
                val arr = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
                val entry = JSONObject().apply {
                    put("ts", System.currentTimeMillis())
                    put("lvl", level)
                    put("tag", tag)
                    put("msg", message.take(1000))
                }
                val next = JSONArray()
                next.put(entry)
                val limit = minOf(arr.length(), MAX_ENTRIES - 1)
                for (i in 0 until limit) {
                    next.put(arr.getJSONObject(i))
                }
                sp.edit().putString(KEY_LOGS, next.toString()).commit()
            } catch (_: Exception) {}
        }
    }

    fun getLogCount(context: Context): Int {
        synchronized(lock) {
            return try {
                val sp = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                JSONArray(sp.getString(KEY_LOGS, "[]") ?: "[]").length()
            } catch (_: Exception) { 0 }
        }
    }

    fun clearLogs(context: Context) {
        synchronized(lock) {
            try {
                context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .edit().putString(KEY_LOGS, "[]").apply()
            } catch (_: Exception) {}
        }
    }

    fun formatLogsForCopy(context: Context): String {
        val prefs = Prefs(context)
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder()
        sb.append("=== IMPARO NOTIFIER v3.7 DIAGNOSTIC LOG ===\n")
        sb.append("Generated: ${fmt.format(Date())}\n")
        sb.append("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT})\n")
        sb.append("State: enabled=${prefs.enabled}, deliveryMode=${prefs.deliveryMode}, profile=${prefs.activeProfileSlot + 1}(${prefs.getProfileName(prefs.activeProfileSlot)}), waitUntilRated=${prefs.waitUntilRated}, pending=${prefs.hasPendingUnrated}, burst=${prefs.burstCount}/${prefs.burstRemaining}\n")
        sb.append("Cache: A1=${prefs.loadCachedSentences("a1").size} (dict=${prefs.loadCachedDictionary("a1").size}), A2=${prefs.loadCachedSentences("a2").size} (dict=${prefs.loadCachedDictionary("a2").size})\n")
        sb.append("LastSync: state=${prefs.lastSyncState} | ${prefs.lastSyncSummary}\n")
        sb.append("-------------------------------------------\n")

        val arr = synchronized(lock) {
            try {
                val sp = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                JSONArray(sp.getString(KEY_LOGS, "[]") ?: "[]")
            } catch (_: Exception) { JSONArray() }
        }

        if (arr.length() == 0) {
            sb.append("✅ لا توجد أخطاء أو تعارضات مسجّلة حتى الآن.\n")
        } else {
            sb.append("Total Entries: ${arr.length()}\n\n")
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val ts = fmt.format(Date(o.optLong("ts", 0L)))
                val lvl = o.optString("lvl", "INFO")
                val tag = o.optString("tag", "")
                val msg = o.optString("msg", "")
                sb.append("[$ts] [$lvl] [$tag] $msg\n")
            }
        }
        return sb.toString()
    }

    fun runFullSelfTest(context: Context): String {
        val prefs = Prefs(context)
        val now = System.currentTimeMillis()
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder()
        var failCount = 0
        var warnCount = 0

        fun ok(msg: String) = sb.append("✅ $msg\n")
        fun warn(msg: String) { warnCount++; sb.append("⚠️ $msg\n") }
        fun fail(msg: String) { failCount++; sb.append("❌ $msg\n") }
        fun info(msg: String) = sb.append("ℹ️ $msg\n")

        sb.append("🧪 تقرير الفحص الشامل — Imparo Notifier v3.7\n")
        sb.append("الوقت: ${fmt.format(Date(now))}\n")
        sb.append("الجهاز: ${Build.MANUFACTURER} ${Build.MODEL} (API ${Build.VERSION.SDK_INT})\n\n")

        // 1. Permissions & System
        sb.append("━━ 1. الصلاحيات والنظام ━━\n")
        val notifPermOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (notifPermOk) ok("إذن الإشعارات: ممنوح") else fail("إذن الإشعارات مرفوض! لن تظهر أي إشعارات.")

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.areNotificationsEnabled()) ok("إشعارات التطبيق في النظام: مفعّلة") else fail("إشعارات التطبيق مغلقة من إعدادات النظام!")

        val overlayOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
        if (overlayOk) ok("إذن الظهور فوق التطبيقات (الجزيرة): ممنوح")
        else if (prefs.deliveryMode in 1..2) fail("تعارض: الجزيرة العائمة مفعّلة لكن إذن الظهور فوق التطبيقات غير ممنوح!")
        else info("إذن الظهور فوق التطبيقات غير ممنوح (مطلوب فقط للجزيرة العائمة)")

        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val exactAlarmOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (exactAlarmOk) ok("المنبّه الدقيق (Exact Alarms): مسموح") else warn("المنبّه الدقيق غير مسموح — قد تتأخر التذكيرات على شاومي.")

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val batteryOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || pm.isIgnoringBatteryOptimizations(context.packageName)
        if (batteryOk) ok("استثناء توفير البطارية: مفعّل") else warn("توفير البطارية قد يوقف التذكيرات في الخلفية — يُنصح بالاستثناء.")

        // 2. Settings & Logic Conflict Detection
        sb.append("\n━━ 2. رصد تعارضات الإعدادات ━━\n")
        var conflictsFound = 0
        if (prefs.enabled && prefs.nextAlarmMs <= now && !(prefs.waitUntilRated && prefs.hasPendingUnrated)) {
            warn("اشتباه: التطبيق مفعّل لكن لا يوجد منبّه مستقبلي مجدول — أعد حفظ الإعدادات.")
            conflictsFound++
        }
        if (prefs.waitUntilRated && prefs.hasPendingUnrated && prefs.pendingSentAtMs > 0L) {
            val ageHours = (now - prefs.pendingSentAtMs) / 3_600_000L
            if (ageHours >= 24) {
                warn("اشتباه: توجد جملة معلّقة منذ ${ageHours} ساعة قد تكون أوقفت التذكيرات (يمكنك إرسال إشعار تجريبي أو تقييمها).")
                conflictsFound++
            }
        }
        if (prefs.screenUnlockOnly && !prefs.foregroundGuardEnabled) {
            warn("ميزة «عند فتح الشاشة فقط» تحتاج تفعيل «شريط الحماية الخلفي» على شاومي لتعمل بثبات.")
            conflictsFound++
        }
        if (prefs.quietEnabled && prefs.quietStartHour == prefs.quietEndHour) {
            warn("تعارض ساعات الهدوء: ساعة البداية تساوي ساعة النهاية (${prefs.quietStartHour}:00).")
            conflictsFound++
        }
        if (prefs.autoProfileScheduleEnabled) {
            val hours = listOf(prefs.profile1StartHour, prefs.profile2StartHour, prefs.profile3StartHour)
            if (hours.distinct().size < 3) {
                warn("تعارض جدول الأوضاع التلقائي: توجد ساعتان متطابقتان ($hours).")
                conflictsFound++
            }
        }
        if (prefs.deliveryMode == 1 && prefs.waitUntilRated && prefs.islandAutoHideSec > 0) {
            info("وضع الجزيرة فقط + انتظار التقييم: شبكة الأمان مفعّلة (ستنزل الجملة كإشعار صامت عند اختفاء الجزيرة).")
        }
        if (prefs.pauseUntilMs > now) {
            val minsLeft = ((prefs.pauseUntilMs - now) / 60_000L).coerceAtLeast(1L)
            info("التطبيق في وضع إيقاف مؤقت حالياً (متبقي $minsLeft دقيقة).")
        }
        if (prefs.dailyCapEnabled && prefs.getRatedTodayCount() >= prefs.dailyCapCount) {
            info("تم بلوغ الحد اليومي اليوم (${prefs.getRatedTodayCount()}/${prefs.dailyCapCount}) — ستتباطأ التذكيرات حتى غداً.")
        }
        if (conflictsFound == 0) ok("لا توجد تعارضات في إعدادات الوضع الحالي (${prefs.getProfileName(prefs.activeProfileSlot)})")

        // 3. Local Cache, SRS & Backup Integrity
        sb.append("\n━━ 3. سلامة الكاش ومحرك الـ SRS ━━\n")
        val a1 = prefs.loadCachedSentences("a1")
        val a2 = prefs.loadCachedSentences("a2")
        val a1Due = a1.count { SrsEngine.isDueIt(it, now) }
        val a2Due = a2.count { SrsEngine.isDueIt(it, now) }
        val a1Dict = prefs.loadCachedDictionary("a1").size
        val a2Dict = prefs.loadCachedDictionary("a2").size

        if (a1.isNotEmpty()) ok("كاش A1: ${a1.size} جملة (مستحق اليوم: $a1Due) · قاموس: $a1Dict")
        else warn("كاش A1 فارغ — اضغط «تحديث».")
        if (a2.isNotEmpty()) ok("كاش A2: ${a2.size} جملة (مستحق اليوم: $a2Due) · قاموس: $a2Dict")
        else warn("كاش A2 فارغ — اضغط «تحديث».")

        val testPick = SentencePicker.pickNext(prefs)
        if (testPick != null) {
            val clozeOk = NotificationHelper.makeClozeText(testPick.sentence.italian, testPick.sentence.id).isNotBlank()
            val hintOk = NotificationHelper.makeClozeHintText(testPick.sentence.italian, testPick.sentence.id).isNotBlank()
            if (clozeOk && hintOk) ok("اختبار اختيار الجملة وتوليد الفراغ/التلميح: سليم (${testPick.sentence.levelId.uppercase()})")
            else fail("خلل في توليد نص الفراغ أو التلميح!")
        } else {
            warn("لم يجد المحرك جملة متاحة وفق الفلتر الحالي (levelSource=${prefs.levelSource}, listFilter=${prefs.listFilter}).")
        }

        try {
            val backup = JSONObject(prefs.exportAllProfilesJson())
            val schema = backup.optInt("schemaVersion", 0)
            val pCount = backup.optJSONArray("profiles")?.length() ?: 0
            if (schema == Prefs.SCHEMA_VERSION && pCount == 3) ok("سلامة النسخ الاحتياطي (schema v$schema · $pCount أوضاع): سليم")
            else warn("بنية النسخ الاحتياطي غير مكتملة (schema=$schema, profiles=$pCount)")
        } catch (e: Exception) {
            fail("فشل اختبار تصدير النسخ الاحتياطي: ${e.message}")
        }

        // 4. Cloud & Sync Sentinel (1 read per level!)
        sb.append("\n━━ 4. السحابة وبصمة المزامنة (meta/sync) ━━\n")
        for (lvl in listOf(AppLevels.A1, AppLevels.A2)) {
            val cooldownUntil = prefs.getQuotaCooldownUntil(lvl.id)
            if (cooldownUntil > now) {
                val mins = ((cooldownUntil - now) / 60_000L).coerceAtLeast(1L)
                warn("${lvl.label}: في فترة تهدئة HTTP 429 (متبقي $mins د)")
            }
            val t0 = System.currentTimeMillis()
            try {
                val meta = FirestoreClient.fetchSyncMeta(lvl)
                val dt = System.currentTimeMillis() - t0
                val localRev = prefs.getLocalSentencesRev(lvl.id)
                if (meta == null) {
                    info("${lvl.label}: meta/sync غير منشأ بعد (${dt}ms) — سيُنشأ مع أول تحديث")
                } else {
                    val synced = meta.sentencesRev.isNotBlank() && meta.sentencesRev == localRev
                    ok("${lvl.label}: متصل (${dt}ms) · كاتب: ${meta.lastWriter.ifBlank { "—" }} · ${if (synced) "متطابق (0 قراءات إضافية)" else "يوجد تحديث جديد"}")
                }
            } catch (e: Exception) {
                val dt = System.currentTimeMillis() - t0
                fail("${lvl.label} (${dt}ms): ${e.message ?: e.javaClass.simpleName}")
            }
        }

        // 5. Runtime Summary & Black-Box Log Count
        sb.append("\n━━ 5. الحالة الحية وسجل الأخطاء ━━\n")
        val nextAlarmText = if (prefs.nextAlarmMs > now) {
            val mins = ((prefs.nextAlarmMs - now) / 60_000L).coerceAtLeast(1L)
            "${fmt.format(Date(prefs.nextAlarmMs))} (بعد $mins د)"
        } else "غير مجدول"
        info("التفعيل: ${if (prefs.enabled) "نشط" else "متوقف"} · المنبّه القادم: $nextAlarmText")
        info("الجزيرة النشطة حالياً: ${if (FloatingIslandService.isShowingRealIsland) "نعم" else "لا"} · جملة معلّقة: ${if (prefs.hasPendingUnrated) "نعم" else "لا"}")
        info("عدد الأخطاء/الأحداث المسجّلة في السجل: ${getLogCount(context)}")

        sb.append("\n━━━━━━━━━━━━━━━━━━━━━━\n")
        sb.append("النتيجة النهائية: ")
        when {
            failCount > 0 -> sb.append("❌ يوجد $failCount خطأ و $warnCount تنبيه يحتاج مراجعة.")
            warnCount > 0 -> sb.append("⚠️ البرنامج سليم مع $warnCount تنبيه لتحسين الأداء.")
            else -> sb.append("✅ ممتاز! كل أنظمة البرنامج تعمل بكفاءة 100%.")
        }
        return sb.toString()
    }

    fun showSecretMenu(context: Context) {
        val logCount = getLogCount(context)
        val items = arrayOf(
            "🧪 اختبار شامل لكل البرنامج ورصد التعارضات",
            "🐞 سجل الأخطاء والتعارضات ($logCount حدث)"
        )
        AlertDialog.Builder(context)
            .setTitle("🛠️ مركز التشخيص المتقدم (v3.7)")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> showSelfTestDialog(context)
                    1 -> showLogsDialog(context)
                }
            }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun showSelfTestDialog(context: Context) {
        Toast.makeText(context, "جارٍ تشغيل الفحص الشامل للبرنامج…", Toast.LENGTH_SHORT).show()
        Thread {
            val report = runFullSelfTest(context)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                val tv = TextView(context).apply {
                    text = report
                    textSize = 13f
                    setPadding(44, 32, 44, 24)
                    setTextIsSelectable(true)
                }
                val scroll = ScrollView(context).apply { addView(tv) }
                AlertDialog.Builder(context)
                    .setTitle("🧪 نتيجة الفحص الشامل")
                    .setView(scroll)
                    .setPositiveButton("📋 نسخ التقرير") { _, _ ->
                        copyToClipboard(context, "Imparo Self-Test", report)
                        Toast.makeText(context, "تم نسخ تقرير الفحص الشامل ✓", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("إغلاق", null)
                    .show()
            }
        }.start()
    }

    private fun showLogsDialog(context: Context) {
        val text = formatLogsForCopy(context)
        val tv = TextView(context).apply {
            this.text = text
            textSize = 12f
            setPadding(44, 32, 44, 24)
            setTextIsSelectable(true)
        }
        val scroll = ScrollView(context).apply { addView(tv) }
        AlertDialog.Builder(context)
            .setTitle("🐞 سجل الأخطاء والتعارضات")
            .setView(scroll)
            .setPositiveButton("📋 نسخ السجل بالكامل") { _, _ ->
                copyToClipboard(context, "Imparo Error Log", text)
                Toast.makeText(context, "تم نسخ السجل بنجاح — يمكنك لصقه لي مباشرة ✓", Toast.LENGTH_LONG).show()
            }
            .setNeutralButton("🗑️ مسح السجل") { _, _ ->
                clearLogs(context)
                Toast.makeText(context, "تم مسح سجل الأخطاء", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}
