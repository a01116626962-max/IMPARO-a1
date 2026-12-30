package com.imparo.notifier

import android.Manifest
import android.app.AlarmManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.switchmaterial.SwitchMaterial
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private var isBindingUi = false
    private var previewPostReveal = false
    private var helpModeEnabled = false

    // Root & Header
    private lateinit var rootMainLayout: LinearLayout
    private lateinit var topHeaderContainer: LinearLayout
    private lateinit var btnHelpMode: MaterialButton
    private lateinit var tvHelpModeBanner: TextView
    private lateinit var switchMaster: SwitchMaterial
    private lateinit var cardLivePreview: MaterialCardView
    private lateinit var boxLivePreviewInner: LinearLayout
    private lateinit var viewPreviewDot: View
    private lateinit var tvPreviewTitle: TextView
    private lateinit var tvPreviewBody: TextView
    private lateinit var pbPreviewProgress: ProgressBar
    private lateinit var tvPreviewButtons: TextView
    private lateinit var btnTogglePreviewPhase: MaterialButton

    // 3 Customizable User Profiles
    private lateinit var btnProfile1: MaterialButton
    private lateinit var btnProfile2: MaterialButton
    private lateinit var btnProfile3: MaterialButton
    private lateinit var btnRenameProfile: MaterialButton

    // Status & Daily Dashboard
    private lateinit var tvStatusMain: TextView
    private lateinit var tvCounts: TextView
    private lateinit var tvNextAlarm: TextView
    private lateinit var tvCloudStatus: TextView
    private lateinit var btnUnlockPending: MaterialButton
    private lateinit var btnResumePause: MaterialButton
    private lateinit var tvDailyGoalLabel: TextView
    private lateinit var pbDailyGoal: ProgressBar
    private lateinit var tvDailyBreakdown: TextView

    // Floating Dynamic Island Studio Pro
    private lateinit var spDeliveryMode: Spinner
    private lateinit var btnIslandBgOled: MaterialButton
    private lateinit var btnIslandBgSlate: MaterialButton
    private lateinit var btnIslandBgTint: MaterialButton
    private lateinit var btnIslandBgLight: MaterialButton
    private lateinit var tvIslandScaleVal: TextView
    private lateinit var sbIslandScale: SeekBar
    private lateinit var tvIslandFontVal: TextView
    private lateinit var sbIslandFont: SeekBar
    private lateinit var tvIslandTopPortVal: TextView
    private lateinit var sbIslandTopPort: SeekBar
    private lateinit var tvIslandTopLandVal: TextView
    private lateinit var sbIslandTopLand: SeekBar
    private lateinit var tvIslandOpacityVal: TextView
    private lateinit var sbIslandOpacity: SeekBar
    private lateinit var tvIslandCornerVal: TextView
    private lateinit var sbIslandCorner: SeekBar
    private lateinit var tvIslandAutoHideVal: TextView
    private lateinit var sbIslandAutoHide: SeekBar
    private lateinit var switchIslandStartCompact: SwitchMaterial
    private lateinit var switchIslandCountdownBar: SwitchMaterial
    private lateinit var switchIslandHaptics: SwitchMaterial
    private lateinit var switchIslandDraggable: SwitchMaterial
    private lateinit var spIslandAnimStyle: Spinner
    private lateinit var spIslandLongPress: Spinner
    private lateinit var spIslandLandscapeBehavior: Spinner
    private lateinit var spIslandPre1: Spinner
    private lateinit var spIslandPre2: Spinner
    private lateinit var spIslandPre3: Spinner
    private lateinit var spIslandPost1: Spinner
    private lateinit var spIslandPost2: Spinner
    private lateinit var spIslandPost3: Spinner

    // Notification Designer Studio & App Theme
    private lateinit var spAppTheme: Spinner
    private lateinit var switchNotifColorized: SwitchMaterial
    private lateinit var switchHeadsUp: SwitchMaterial
    private lateinit var switchShowProgressBar: SwitchMaterial
    private lateinit var switchOngoing: SwitchMaterial
    private lateinit var switchShowMeta: SwitchMaterial
    private lateinit var spPreBtn1: Spinner
    private lateinit var spPreBtn2: Spinner
    private lateinit var spPreBtn3: Spinner
    private lateinit var spPostBtn1: Spinner
    private lateinit var spPostBtn2: Spinner
    private lateinit var spPostBtn3: Spinner
    private lateinit var spDisplayMode: Spinner
    private lateinit var spAlertStyle: Spinner
    private lateinit var spTapAction: Spinner

    // Queue Lock
    private lateinit var switchWaitUntilRated: SwitchMaterial
    private lateinit var switchUnlockOnDismiss: SwitchMaterial
    private lateinit var switchNudgeEnabled: SwitchMaterial
    private lateinit var etNudgeMinutes: EditText

    // Context-Aware & Active Recall
    private lateinit var spBurstCount: Spinner
    private lateinit var switchScreenUnlockOnly: SwitchMaterial
    private lateinit var switchAudioAwareDefer: SwitchMaterial
    private lateinit var switchClozeMode: SwitchMaterial
    private lateinit var switchResponseCoach: SwitchMaterial
    private lateinit var switchMicroRehearsal: SwitchMaterial
    private lateinit var switchEchoTts: SwitchMaterial
    private lateinit var switchPocketAudioLoop: SwitchMaterial
    private lateinit var switchAutoProfileSchedule: SwitchMaterial
    private lateinit var etProf1Hour: EditText
    private lateinit var etProf2Hour: EditText
    private lateinit var etProf3Hour: EditText

    // Timing & Scheduling
    private lateinit var etTodayInterval: EditText
    private lateinit var etFutureInterval: EditText
    private lateinit var switchSplitDay: SwitchMaterial
    private lateinit var etMorningInterval: EditText
    private lateinit var etEveningInterval: EditText
    private lateinit var switchWeekendSchedule: SwitchMaterial
    private lateinit var etWeekendInterval: EditText
    private lateinit var switchDailyCap: SwitchMaterial
    private lateinit var etDailyCapCount: EditText
    private lateinit var switchMorningSummary: SwitchMaterial
    private lateinit var switchStreakSaver: SwitchMaterial
    private lateinit var switchQuietHours: SwitchMaterial
    private lateinit var etQuietStart: EditText
    private lateinit var etQuietEnd: EditText

    // Source & Filters
    private lateinit var spLevelSource: Spinner
    private lateinit var spListFilter: Spinner
    private lateinit var spLengthFilter: Spinner
    private lateinit var spLookahead: Spinner
    private lateinit var spOrderMode: Spinner
    private lateinit var switchNoRepeat: SwitchMaterial

    // Smart features & Audio
    private lateinit var switchSyncUserStats: SwitchMaterial
    private lateinit var switchUndoEnabled: SwitchMaterial
    private lateinit var switchFlowMode: SwitchMaterial
    private lateinit var switchPopupEnabled: SwitchMaterial
    private lateinit var switchAutoSpeak: SwitchMaterial
    private lateinit var switchSlowSpeech: SwitchMaterial
    private lateinit var switchAutoSave: SwitchMaterial
    private lateinit var etUrlA1: EditText
    private lateinit var etUrlA2: EditText

    // Xiaomi Health
    private lateinit var tvHealthStatus: TextView
    private lateinit var switchWatchdog: SwitchMaterial
    private lateinit var switchForegroundGuard: SwitchMaterial

    override fun onCreate(savedInstanceState: Bundle?) {
        DiagnosticEngine.installCrashHandler(this)
        prefs = Prefs(this)
        applyAppThemeMode(prefs.appThemeMode, recreateIfNeeded = false)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        NotificationHelper.ensureChannels(this)
        bindViews()
        var titleTapCount = 0
        var lastTitleTapMs = 0L
        findViewById<TextView>(R.id.tvAppTitle).setOnClickListener {
            val now = System.currentTimeMillis()
            if (now - lastTitleTapMs > 1200L) titleTapCount = 1 else titleTapCount++
            lastTitleTapMs = now
            if (titleTapCount >= 3) {
                titleTapCount = 0
                DiagnosticEngine.showSecretMenu(this)
            }
        }
        applyAmoledBackgroundIfNeeded()
        setupSpinners()
        loadPrefsToUi()
        bindActions()
        bindFeatureHelpGuides()
        updateProfileButtonsUi()
        updateIslandBgButtonsUi()
        updateStatusCard()
        updateLivePreview()
        updateHealthCheck()
        syncFromCloud(silent = true)
    }

    override fun onResume() {
        super.onResume()
        updateStatusCard()
        updateHealthCheck()
    }

    override fun onDestroy() {
        if (FloatingIslandService.isRunningPreview) {
            FloatingIslandService.hide(this)
        }
        super.onDestroy()
    }

    private fun applyAppThemeMode(mode: Int, recreateIfNeeded: Boolean) {
        val target = if (mode == 0) AppCompatDelegate.MODE_NIGHT_NO else AppCompatDelegate.MODE_NIGHT_YES
        if (AppCompatDelegate.getDefaultNightMode() != target) {
            AppCompatDelegate.setDefaultNightMode(target)
        } else if (recreateIfNeeded) {
            applyAmoledBackgroundIfNeeded()
        }
    }

    private fun applyAmoledBackgroundIfNeeded() {
        if (!::rootMainLayout.isInitialized) return
        if (prefs.appThemeMode == 2) {
            rootMainLayout.setBackgroundColor(Color.BLACK)
            topHeaderContainer.setBackgroundColor(Color.parseColor("#0A0C10"))
        } else {
            rootMainLayout.setBackgroundColor(ContextCompat.getColor(this, R.color.bg))
            topHeaderContainer.setBackgroundColor(ContextCompat.getColor(this, R.color.surface))
        }
    }

    private fun bindViews() {
        rootMainLayout = findViewById(R.id.rootMainLayout)
        topHeaderContainer = findViewById(R.id.topHeaderContainer)
        btnHelpMode = findViewById(R.id.btnHelpMode)
        tvHelpModeBanner = findViewById(R.id.tvHelpModeBanner)
        switchMaster = findViewById(R.id.switchMaster)
        cardLivePreview = findViewById(R.id.cardLivePreview)
        boxLivePreviewInner = findViewById(R.id.boxLivePreviewInner)
        viewPreviewDot = findViewById(R.id.viewPreviewDot)
        tvPreviewTitle = findViewById(R.id.tvPreviewTitle)
        tvPreviewBody = findViewById(R.id.tvPreviewBody)
        pbPreviewProgress = findViewById(R.id.pbPreviewProgress)
        tvPreviewButtons = findViewById(R.id.tvPreviewButtons)
        btnTogglePreviewPhase = findViewById(R.id.btnTogglePreviewPhase)

        btnProfile1 = findViewById(R.id.btnProfile1)
        btnProfile2 = findViewById(R.id.btnProfile2)
        btnProfile3 = findViewById(R.id.btnProfile3)
        btnRenameProfile = findViewById(R.id.btnRenameProfile)

        tvStatusMain = findViewById(R.id.tvStatusMain)
        tvCounts = findViewById(R.id.tvCounts)
        tvNextAlarm = findViewById(R.id.tvNextAlarm)
        tvCloudStatus = findViewById(R.id.tvCloudStatus)
        btnUnlockPending = findViewById(R.id.btnUnlockPending)
        btnResumePause = findViewById(R.id.btnResumePause)
        tvDailyGoalLabel = findViewById(R.id.tvDailyGoalLabel)
        pbDailyGoal = findViewById(R.id.pbDailyGoal)
        tvDailyBreakdown = findViewById(R.id.tvDailyBreakdown)

        spDeliveryMode = findViewById(R.id.spDeliveryMode)
        btnIslandBgOled = findViewById(R.id.btnIslandBgOled)
        btnIslandBgSlate = findViewById(R.id.btnIslandBgSlate)
        btnIslandBgTint = findViewById(R.id.btnIslandBgTint)
        btnIslandBgLight = findViewById(R.id.btnIslandBgLight)
        tvIslandScaleVal = findViewById(R.id.tvIslandScaleVal)
        sbIslandScale = findViewById(R.id.sbIslandScale)
        tvIslandFontVal = findViewById(R.id.tvIslandFontVal)
        sbIslandFont = findViewById(R.id.sbIslandFont)
        tvIslandTopPortVal = findViewById(R.id.tvIslandTopPortVal)
        sbIslandTopPort = findViewById(R.id.sbIslandTopPort)
        tvIslandTopLandVal = findViewById(R.id.tvIslandTopLandVal)
        sbIslandTopLand = findViewById(R.id.sbIslandTopLand)
        tvIslandOpacityVal = findViewById(R.id.tvIslandOpacityVal)
        sbIslandOpacity = findViewById(R.id.sbIslandOpacity)
        tvIslandCornerVal = findViewById(R.id.tvIslandCornerVal)
        sbIslandCorner = findViewById(R.id.sbIslandCorner)
        tvIslandAutoHideVal = findViewById(R.id.tvIslandAutoHideVal)
        sbIslandAutoHide = findViewById(R.id.sbIslandAutoHide)
        switchIslandStartCompact = findViewById(R.id.switchIslandStartCompact)
        switchIslandCountdownBar = findViewById(R.id.switchIslandCountdownBar)
        switchIslandHaptics = findViewById(R.id.switchIslandHaptics)
        switchIslandDraggable = findViewById(R.id.switchIslandDraggable)
        spIslandAnimStyle = findViewById(R.id.spIslandAnimStyle)
        spIslandLongPress = findViewById(R.id.spIslandLongPress)
        spIslandLandscapeBehavior = findViewById(R.id.spIslandLandscapeBehavior)
        spIslandPre1 = findViewById(R.id.spIslandPre1)
        spIslandPre2 = findViewById(R.id.spIslandPre2)
        spIslandPre3 = findViewById(R.id.spIslandPre3)
        spIslandPost1 = findViewById(R.id.spIslandPost1)
        spIslandPost2 = findViewById(R.id.spIslandPost2)
        spIslandPost3 = findViewById(R.id.spIslandPost3)

        spAppTheme = findViewById(R.id.spAppTheme)
        switchNotifColorized = findViewById(R.id.switchNotifColorized)
        switchHeadsUp = findViewById(R.id.switchHeadsUp)
        switchShowProgressBar = findViewById(R.id.switchShowProgressBar)
        switchOngoing = findViewById(R.id.switchOngoing)
        switchShowMeta = findViewById(R.id.switchShowMeta)
        spPreBtn1 = findViewById(R.id.spPreBtn1)
        spPreBtn2 = findViewById(R.id.spPreBtn2)
        spPreBtn3 = findViewById(R.id.spPreBtn3)
        spPostBtn1 = findViewById(R.id.spPostBtn1)
        spPostBtn2 = findViewById(R.id.spPostBtn2)
        spPostBtn3 = findViewById(R.id.spPostBtn3)
        spDisplayMode = findViewById(R.id.spDisplayMode)
        spAlertStyle = findViewById(R.id.spAlertStyle)
        spTapAction = findViewById(R.id.spTapAction)

        switchWaitUntilRated = findViewById(R.id.switchWaitUntilRated)
        switchUnlockOnDismiss = findViewById(R.id.switchUnlockOnDismiss)
        switchNudgeEnabled = findViewById(R.id.switchNudgeEnabled)
        etNudgeMinutes = findViewById(R.id.etNudgeMinutes)

        spBurstCount = findViewById(R.id.spBurstCount)
        switchScreenUnlockOnly = findViewById(R.id.switchScreenUnlockOnly)
        switchAudioAwareDefer = findViewById(R.id.switchAudioAwareDefer)
        switchClozeMode = findViewById(R.id.switchClozeMode)
        switchResponseCoach = findViewById(R.id.switchResponseCoach)
        switchMicroRehearsal = findViewById(R.id.switchMicroRehearsal)
        switchEchoTts = findViewById(R.id.switchEchoTts)
        switchPocketAudioLoop = findViewById(R.id.switchPocketAudioLoop)
        switchAutoProfileSchedule = findViewById(R.id.switchAutoProfileSchedule)
        etProf1Hour = findViewById(R.id.etProf1Hour)
        etProf2Hour = findViewById(R.id.etProf2Hour)
        etProf3Hour = findViewById(R.id.etProf3Hour)

        etTodayInterval = findViewById(R.id.etTodayInterval)
        etFutureInterval = findViewById(R.id.etFutureInterval)
        switchSplitDay = findViewById(R.id.switchSplitDay)
        etMorningInterval = findViewById(R.id.etMorningInterval)
        etEveningInterval = findViewById(R.id.etEveningInterval)
        switchWeekendSchedule = findViewById(R.id.switchWeekendSchedule)
        etWeekendInterval = findViewById(R.id.etWeekendInterval)
        switchDailyCap = findViewById(R.id.switchDailyCap)
        etDailyCapCount = findViewById(R.id.etDailyCapCount)
        switchMorningSummary = findViewById(R.id.switchMorningSummary)
        switchStreakSaver = findViewById(R.id.switchStreakSaver)
        switchQuietHours = findViewById(R.id.switchQuietHours)
        etQuietStart = findViewById(R.id.etQuietStart)
        etQuietEnd = findViewById(R.id.etQuietEnd)

        spLevelSource = findViewById(R.id.spLevelSource)
        spListFilter = findViewById(R.id.spListFilter)
        spLengthFilter = findViewById(R.id.spLengthFilter)
        spLookahead = findViewById(R.id.spLookahead)
        spOrderMode = findViewById(R.id.spOrderMode)
        switchNoRepeat = findViewById(R.id.switchNoRepeat)

        switchSyncUserStats = findViewById(R.id.switchSyncUserStats)
        switchUndoEnabled = findViewById(R.id.switchUndoEnabled)
        switchFlowMode = findViewById(R.id.switchFlowMode)
        switchPopupEnabled = findViewById(R.id.switchPopupEnabled)
        switchAutoSpeak = findViewById(R.id.switchAutoSpeak)
        switchSlowSpeech = findViewById(R.id.switchSlowSpeech)
        switchAutoSave = findViewById(R.id.switchAutoSave)
        etUrlA1 = findViewById(R.id.etUrlA1)
        etUrlA2 = findViewById(R.id.etUrlA2)

        tvHealthStatus = findViewById(R.id.tvHealthStatus)
        switchWatchdog = findViewById(R.id.switchWatchdog)
        switchForegroundGuard = findViewById(R.id.switchForegroundGuard)
    }

    private fun setupSpinners() {
        fun setItems(sp: Spinner, items: List<String>) {
            sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)
        }
        setItems(spAppTheme, listOf(
            "☀️ فاتح أنيق (Light)",
            "🌙 داكن ليلي (Dark)",
            "🖤 أسود خالص (AMOLED)"
        ))
        setItems(spDeliveryMode, listOf(
            "🔔 إشعار أندرويد العادي فقط",
            "🏝️ الجزيرة العائمة فقط (Dynamic Island)",
            "🏝️+🔔 الجزيرة العائمة + إشعار هادئ بالستارة"
        ))
        setItems(spIslandAnimStyle, listOf(
            "✨ نبضة مرنة (Spring Pop)",
            "⬇️ انزلاق ناعم من الأعلى (Slide Down)",
            "🌫️ تلاشي هادئ (Smooth Fade)"
        ))
        setItems(spIslandLongPress, listOf(
            "🐢 نطق بطيء واضح (0.6x)",
            "⚡ فتح البطاقة السريعة والقاموس",
            "⏭️ الانتقال للجملة التالية فوراً",
            "⭐ تمييز الجملة بنجمة في السحابة"
        ))
        setItems(spIslandLandscapeBehavior, listOf(
            "مصغّرة تلقائياً بالوضع الأفقي (موصى به)",
            "طبيعية في الوضع الأفقي",
            "إشعار هادئ فقط في الوضع الأفقي (لا تحجب الفيديو)"
        ))
        setItems(spBurstCount, listOf(
            "جملة واحدة في كل تذكير (عادي)",
            "دفعة سريعة: 2 جمل متتالية ⚡",
            "دفعة مكثفة: 3 جمل متتالية 🔥"
        ))
        listOf(
            spIslandPre1, spIslandPre2, spIslandPre3, spIslandPost1, spIslandPost2, spIslandPost3,
            spPreBtn1, spPreBtn2, spPreBtn3, spPostBtn1, spPostBtn2, spPostBtn3
        ).forEach { setItems(it, NotificationHelper.BUTTON_LABELS) }

        setItems(spLevelSource, listOf(
            "A2 فقط",
            "A1 فقط",
            "الاثنين معاً (تناوب A1 ↔ A2)",
            "تسلسلي: A1 أولاً ثم A2 بعد انتهائه",
            "تسلسلي: A2 أولاً ثم A1 بعد انتهائه"
        ))
        setItems(spListFilter, listOf(
            "المراجعة اليومية (إيطالي)",
            "المراجعة العربية اليوم",
            "الجمل الصعبة فقط ⚠️",
            "الجمل المميزة فقط ⭐",
            "قائمة التأهيل الإيطالي 🎯",
            "قائمة التأهيل العربي 🎯",
            "خلط ذكي Smart Mix (إيطالي + عربي + صعبة) 🧠",
            "كل الجمل (غير المجمّدة)"
        ))
        setItems(spLengthFilter, listOf(
            "كل أطوال الجمل",
            "جمل قصيرة فقط (حتى 6 كلمات — سريعة)",
            "جمل متوسطة (7 إلى 12 كلمة)",
            "جمل طويلة فقط (13 كلمة فأكثر)"
        ))
        setItems(spLookahead, listOf(
            "توقف حتى الغد (لا تنتقل للأيام القادمة)",
            "انتقل لجمل الغد (+1 يوم) بالفاصل المنفصل",
            "انتقل حتى بعد الغد (+2 يوم) بالفاصل المنفصل",
            "انتقل حتى 7 أيام قادمة بالفاصل المنفصل"
        ))
        setItems(spOrderMode, listOf("عشوائي", "الأقرب موعداً (الأقدم استحقاقاً)", "الأحدث إضافة"))
        setItems(spDisplayMode, listOf(
            "إيطالي فقط (اضغط كشف لإظهار العربي)",
            "إيطالي + عربي معاً مباشرة",
            "عربي فقط (اضغط كشف لإظهار الإيطالي)"
        ))
        setItems(spAlertStyle, listOf("صوت + اهتزاز", "اهتزاز فقط", "صامت تماماً"))
        setItems(spTapAction, listOf(
            "فتح البطاقة السريعة العائمة (Popup)",
            "فتح موقع المراجعة",
            "كشف الترجمة داخل الإشعار",
            "فتح إعدادات التطبيق"
        ))
    }

    private fun btnIdx(key: String): Int = NotificationHelper.BUTTON_KEYS.indexOf(key).coerceAtLeast(0)
    private fun btnKey(sp: Spinner): String = NotificationHelper.BUTTON_KEYS.getOrElse(sp.selectedItemPosition) { "none" }

    private fun loadPrefsToUi() {
        isBindingUi = true
        switchMaster.isChecked = prefs.enabled
        spAppTheme.setSelection(prefs.appThemeMode.coerceIn(0, 2))

        // Floating Island Studio Pro
        spDeliveryMode.setSelection(prefs.deliveryMode.coerceIn(0, 2))
        sbIslandScale.progress = (prefs.islandScalePct - 75).coerceIn(0, 55)
        sbIslandFont.progress = (prefs.islandFontSp - 12).coerceIn(0, 8)
        sbIslandTopPort.progress = prefs.islandTopPortraitDp.coerceIn(0, 120)
        sbIslandTopLand.progress = prefs.islandTopLandscapeDp.coerceIn(0, 80)
        sbIslandOpacity.progress = (prefs.islandOpacityPct - 70).coerceIn(0, 30)
        sbIslandCorner.progress = (prefs.islandCornerDp - 12).coerceIn(0, 22)
        sbIslandAutoHide.progress = prefs.islandAutoHideSec.coerceIn(0, 120)
        switchIslandStartCompact.isChecked = prefs.islandStartCompact
        switchIslandCountdownBar.isChecked = prefs.islandShowCountdownBar
        switchIslandHaptics.isChecked = prefs.islandHaptics
        switchIslandDraggable.isChecked = prefs.islandDraggable
        spIslandAnimStyle.setSelection(prefs.islandAnimStyle.coerceIn(0, 2))
        spIslandLongPress.setSelection(prefs.islandLongPressAction.coerceIn(0, 3))
        spIslandLandscapeBehavior.setSelection(prefs.islandLandscapeBehavior.coerceIn(0, 2))
        spIslandPre1.setSelection(btnIdx(prefs.islandPreBtn1))
        spIslandPre2.setSelection(btnIdx(prefs.islandPreBtn2))
        spIslandPre3.setSelection(btnIdx(prefs.islandPreBtn3))
        spIslandPost1.setSelection(btnIdx(prefs.islandPostBtn1))
        spIslandPost2.setSelection(btnIdx(prefs.islandPostBtn2))
        spIslandPost3.setSelection(btnIdx(prefs.islandPostBtn3))
        refreshIslandSeekBarLabels()
        updateIslandBgButtonsUi()

        // Notification Designer
        switchNotifColorized.isChecked = prefs.notifColorized
        switchHeadsUp.isChecked = prefs.headsUpEnabled
        switchShowProgressBar.isChecked = prefs.showProgressBar
        switchOngoing.isChecked = prefs.ongoing
        switchShowMeta.isChecked = prefs.showMeta
        spPreBtn1.setSelection(btnIdx(prefs.preBtn1))
        spPreBtn2.setSelection(btnIdx(prefs.preBtn2))
        spPreBtn3.setSelection(btnIdx(prefs.preBtn3))
        spPostBtn1.setSelection(btnIdx(prefs.postBtn1))
        spPostBtn2.setSelection(btnIdx(prefs.postBtn2))
        spPostBtn3.setSelection(btnIdx(prefs.postBtn3))
        spDisplayMode.setSelection(prefs.displayMode.coerceIn(0, 2))
        spAlertStyle.setSelection(prefs.alertStyle.coerceIn(0, 2))
        spTapAction.setSelection(prefs.tapAction.coerceIn(0, 3))

        switchWaitUntilRated.isChecked = prefs.waitUntilRated
        switchUnlockOnDismiss.isChecked = prefs.unlockOnDismiss
        switchNudgeEnabled.isChecked = prefs.nudgeEnabled
        etNudgeMinutes.setText(prefs.nudgeMinutes.toString())

        spBurstCount.setSelection((prefs.burstCount - 1).coerceIn(0, 2))
        switchScreenUnlockOnly.isChecked = prefs.screenUnlockOnly
        switchAudioAwareDefer.isChecked = prefs.audioAwareDefer
        switchClozeMode.isChecked = prefs.clozeMode
        switchResponseCoach.isChecked = prefs.responseCoachEnabled
        switchMicroRehearsal.isChecked = prefs.microRehearsalEnabled
        switchEchoTts.isChecked = prefs.echoTtsEnabled
        switchPocketAudioLoop.isChecked = prefs.pocketAudioLoop
        switchAutoProfileSchedule.isChecked = prefs.autoProfileScheduleEnabled
        etProf1Hour.setText(prefs.profile1StartHour.toString())
        etProf2Hour.setText(prefs.profile2StartHour.toString())
        etProf3Hour.setText(prefs.profile3StartHour.toString())

        etTodayInterval.setText(prefs.todayIntervalMin.toString())
        etFutureInterval.setText(prefs.futureIntervalMin.toString())
        switchSplitDay.isChecked = prefs.splitDaySchedule
        etMorningInterval.setText(prefs.morningIntervalMin.toString())
        etEveningInterval.setText(prefs.eveningIntervalMin.toString())
        switchWeekendSchedule.isChecked = prefs.weekendScheduleEnabled
        etWeekendInterval.setText(prefs.weekendIntervalMin.toString())
        switchDailyCap.isChecked = prefs.dailyCapEnabled
        etDailyCapCount.setText(prefs.dailyCapCount.toString())
        switchMorningSummary.isChecked = prefs.morningSummaryEnabled
        switchStreakSaver.isChecked = prefs.streakSaverEnabled
        switchQuietHours.isChecked = prefs.quietEnabled
        etQuietStart.setText(prefs.quietStartHour.toString())
        etQuietEnd.setText(prefs.quietEndHour.toString())

        spLevelSource.setSelection(prefs.levelSource.coerceIn(0, 4))
        spListFilter.setSelection(prefs.listFilter.coerceIn(0, 7))
        spLengthFilter.setSelection(prefs.lengthFilter.coerceIn(0, 3))
        spLookahead.setSelection(prefs.lookaheadMode.coerceIn(0, 3))
        spOrderMode.setSelection(prefs.orderMode.coerceIn(0, 2))
        switchNoRepeat.isChecked = prefs.noRepeatSameDay

        switchSyncUserStats.isChecked = prefs.syncUserStats
        switchUndoEnabled.isChecked = prefs.undoEnabled
        switchFlowMode.isChecked = prefs.flowMode
        switchPopupEnabled.isChecked = prefs.popupEnabled
        switchAutoSpeak.isChecked = prefs.autoSpeak
        switchSlowSpeech.isChecked = prefs.slowSpeech
        switchAutoSave.isChecked = prefs.autoSaveEnabled
        etUrlA1.setText(prefs.urlA1)
        etUrlA2.setText(prefs.urlA2)

        switchWatchdog.isChecked = prefs.watchdogEnabled
        switchForegroundGuard.isChecked = prefs.foregroundGuardEnabled
        isBindingUi = false
    }

    private fun saveUiToPrefs() {
        prefs.enabled = switchMaster.isChecked
        prefs.appThemeMode = spAppTheme.selectedItemPosition

        prefs.deliveryMode = spDeliveryMode.selectedItemPosition
        prefs.islandScalePct = (sbIslandScale.progress + 75).coerceIn(75, 130)
        prefs.islandFontSp = (sbIslandFont.progress + 12).coerceIn(12, 20)
        prefs.islandTopPortraitDp = sbIslandTopPort.progress.coerceIn(0, 120)
        prefs.islandTopLandscapeDp = sbIslandTopLand.progress.coerceIn(0, 80)
        prefs.islandOpacityPct = (sbIslandOpacity.progress + 70).coerceIn(70, 100)
        prefs.islandCornerDp = (sbIslandCorner.progress + 12).coerceIn(12, 34)
        prefs.islandAutoHideSec = sbIslandAutoHide.progress.coerceIn(0, 120)
        prefs.islandStartCompact = switchIslandStartCompact.isChecked
        prefs.islandShowCountdownBar = switchIslandCountdownBar.isChecked
        prefs.islandHaptics = switchIslandHaptics.isChecked
        prefs.islandDraggable = switchIslandDraggable.isChecked
        prefs.islandAnimStyle = spIslandAnimStyle.selectedItemPosition
        prefs.islandLongPressAction = spIslandLongPress.selectedItemPosition
        prefs.islandLandscapeBehavior = spIslandLandscapeBehavior.selectedItemPosition
        prefs.islandPreBtn1 = btnKey(spIslandPre1)
        prefs.islandPreBtn2 = btnKey(spIslandPre2)
        prefs.islandPreBtn3 = btnKey(spIslandPre3)
        prefs.islandPostBtn1 = btnKey(spIslandPost1)
        prefs.islandPostBtn2 = btnKey(spIslandPost2)
        prefs.islandPostBtn3 = btnKey(spIslandPost3)

        prefs.notifColorized = switchNotifColorized.isChecked
        prefs.headsUpEnabled = switchHeadsUp.isChecked
        prefs.showProgressBar = switchShowProgressBar.isChecked
        prefs.ongoing = switchOngoing.isChecked
        prefs.showMeta = switchShowMeta.isChecked
        prefs.preBtn1 = btnKey(spPreBtn1)
        prefs.preBtn2 = btnKey(spPreBtn2)
        prefs.preBtn3 = btnKey(spPreBtn3)
        prefs.postBtn1 = btnKey(spPostBtn1)
        prefs.postBtn2 = btnKey(spPostBtn2)
        prefs.postBtn3 = btnKey(spPostBtn3)
        prefs.displayMode = spDisplayMode.selectedItemPosition
        prefs.alertStyle = spAlertStyle.selectedItemPosition
        prefs.tapAction = spTapAction.selectedItemPosition

        prefs.waitUntilRated = switchWaitUntilRated.isChecked
        prefs.unlockOnDismiss = switchUnlockOnDismiss.isChecked
        prefs.nudgeEnabled = switchNudgeEnabled.isChecked
        prefs.nudgeMinutes = etNudgeMinutes.text.toString().toIntOrNull()?.coerceAtLeast(5) ?: 30

        prefs.burstCount = (spBurstCount.selectedItemPosition + 1).coerceIn(1, 3)
        prefs.screenUnlockOnly = switchScreenUnlockOnly.isChecked
        prefs.audioAwareDefer = switchAudioAwareDefer.isChecked
        prefs.clozeMode = switchClozeMode.isChecked
        prefs.responseCoachEnabled = switchResponseCoach.isChecked
        prefs.microRehearsalEnabled = switchMicroRehearsal.isChecked
        prefs.echoTtsEnabled = switchEchoTts.isChecked
        prefs.pocketAudioLoop = switchPocketAudioLoop.isChecked
        prefs.autoProfileScheduleEnabled = switchAutoProfileSchedule.isChecked
        prefs.profile1StartHour = etProf1Hour.text.toString().toIntOrNull()?.coerceIn(0, 23) ?: 8
        prefs.profile2StartHour = etProf2Hour.text.toString().toIntOrNull()?.coerceIn(0, 23) ?: 16
        prefs.profile3StartHour = etProf3Hour.text.toString().toIntOrNull()?.coerceIn(0, 23) ?: 22

        prefs.todayIntervalMin = etTodayInterval.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 15
        prefs.futureIntervalMin = etFutureInterval.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 60
        prefs.splitDaySchedule = switchSplitDay.isChecked
        prefs.morningIntervalMin = etMorningInterval.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 15
        prefs.eveningIntervalMin = etEveningInterval.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 45
        prefs.weekendScheduleEnabled = switchWeekendSchedule.isChecked
        prefs.weekendIntervalMin = etWeekendInterval.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 45
        prefs.dailyCapEnabled = switchDailyCap.isChecked
        prefs.dailyCapCount = etDailyCapCount.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 20
        prefs.morningSummaryEnabled = switchMorningSummary.isChecked
        prefs.streakSaverEnabled = switchStreakSaver.isChecked
        prefs.quietEnabled = switchQuietHours.isChecked
        prefs.quietStartHour = etQuietStart.text.toString().toIntOrNull()?.coerceIn(0, 23) ?: 23
        prefs.quietEndHour = etQuietEnd.text.toString().toIntOrNull()?.coerceIn(0, 23) ?: 10

        prefs.levelSource = spLevelSource.selectedItemPosition
        prefs.listFilter = spListFilter.selectedItemPosition
        prefs.lengthFilter = spLengthFilter.selectedItemPosition
        prefs.lookaheadMode = spLookahead.selectedItemPosition
        prefs.orderMode = spOrderMode.selectedItemPosition
        prefs.noRepeatSameDay = switchNoRepeat.isChecked

        prefs.syncUserStats = switchSyncUserStats.isChecked
        prefs.undoEnabled = switchUndoEnabled.isChecked
        prefs.flowMode = switchFlowMode.isChecked
        prefs.popupEnabled = switchPopupEnabled.isChecked
        prefs.autoSpeak = switchAutoSpeak.isChecked
        prefs.slowSpeech = switchSlowSpeech.isChecked
        prefs.autoSaveEnabled = switchAutoSave.isChecked
        prefs.urlA1 = etUrlA1.text.toString()
        prefs.urlA2 = etUrlA2.text.toString()

        prefs.watchdogEnabled = switchWatchdog.isChecked
        prefs.foregroundGuardEnabled = switchForegroundGuard.isChecked

        prefs.saveCurrentToSlot(prefs.activeProfileSlot)
    }

    private fun onAutoSaveTrigger() {
        if (isBindingUi) return
        updateLivePreview()
        if (!switchAutoSave.isChecked) return
        saveUiToPrefs()
        if (!prefs.waitUntilRated) prefs.hasPendingUnrated = false
        if (prefs.enabled) AlarmScheduler.scheduleNext(this, false) else AlarmScheduler.cancelAll(this)
        updateStatusCard()
        FloatingIslandService.updateLivePreviewIfVisible(this)
    }

    private fun bindFeatureHelpGuides() {
        // Section titles: always open explanation on tap
        val titleMap = mapOf(
            R.id.tvHelpIslandStudio to "delivery_mode",
            R.id.tvHelpIslandAnim to "island_anim",
            R.id.tvHelpIslandLongPress to "island_long_press",
            R.id.tvHelpIslandLandscape to "island_landscape",
            R.id.tvHelpIslandButtons to "island_buttons",
            R.id.tvHelpAppTheme to "app_theme",
            R.id.tvHelpQueueLock to "wait_until_rated",
            R.id.tvHelpBurstMode to "burst_mode",
            R.id.tvHelpLengthFilter to "length_filter",
            R.id.tvHelpBackup to "backup"
        )
        titleMap.forEach { (viewId, key) ->
            findViewById<View>(viewId)?.setOnClickListener {
                FeatureGuide.show(this, key)
            }
        }

        // Long-press on any switch opens its detailed Arabic explanation anytime!
        val switchHelpMap = mapOf(
            switchIslandStartCompact to "island_start_compact",
            switchIslandCountdownBar to "island_countdown",
            switchIslandHaptics to "island_haptics",
            switchIslandDraggable to "island_draggable",
            switchWaitUntilRated to "wait_until_rated",
            switchScreenUnlockOnly to "screen_unlock",
            switchAudioAwareDefer to "audio_defer",
            switchClozeMode to "cloze_mode",
            switchResponseCoach to "response_coach",
            switchMicroRehearsal to "micro_rehearsal",
            switchEchoTts to "echo_tts",
            switchPocketAudioLoop to "pocket_audio",
            switchAutoProfileSchedule to "auto_profile",
            switchSplitDay to "split_day",
            switchDailyCap to "daily_cap",
            switchSyncUserStats to "sync_stats",
            switchFlowMode to "flow_mode"
        )
        switchHelpMap.forEach { (sw, key) ->
            sw.setOnLongClickListener {
                FeatureGuide.show(this, key)
                true
            }
            sw.setOnCheckedChangeListener { _, isChecked ->
                if (isBindingUi) return@setOnCheckedChangeListener
                if (helpModeEnabled) {
                    isBindingUi = true
                    sw.isChecked = !isChecked
                    isBindingUi = false
                    FeatureGuide.show(this, key)
                } else {
                    onAutoSaveTrigger()
                }
            }
        }
    }

    private fun refreshIslandSeekBarLabels() {
        val scale = sbIslandScale.progress + 75
        val font = sbIslandFont.progress + 12
        val topP = sbIslandTopPort.progress
        val topL = sbIslandTopLand.progress
        val opac = sbIslandOpacity.progress + 70
        val corner = sbIslandCorner.progress + 12
        val autoHide = sbIslandAutoHide.progress

        tvIslandScaleVal.text = "حجم الجزيرة: $scale%"
        tvIslandFontVal.text = "حجم الخط داخل الجزيرة: ${font}sp"
        tvIslandTopPortVal.text = "ارتفاع الجزيرة بالوضع الرأسي: ${topP}dp"
        tvIslandTopLandVal.text = "ارتفاع الجزيرة بالوضع الأفقي: ${topL}dp"
        tvIslandOpacityVal.text = "الشفافية: $opac%"
        tvIslandCornerVal.text = "استدارة الحواف: ${corner}dp"
        tvIslandAutoHideVal.text = if (autoHide == 0) {
            "الإخفاء التلقائي: يدوي (تبقى حتى تغلقها)"
        } else {
            "الإخفاء التلقائي: $autoHide ثانية (0 = يدوي)"
        }
    }

    private fun updateProfileButtonsUi() {
        val active = prefs.activeProfileSlot
        val primary = ContextCompat.getColor(this, R.color.primary)
        val surface = ContextCompat.getColor(this, R.color.surface)
        val textDark = ContextCompat.getColor(this, R.color.primary_dark)
        val list = listOf(btnProfile1, btnProfile2, btnProfile3)
        list.forEachIndexed { idx, btn ->
            btn.text = prefs.getProfileName(idx)
            if (idx == active) {
                btn.backgroundTintList = ColorStateList.valueOf(primary)
                btn.setTextColor(Color.WHITE)
            } else {
                btn.backgroundTintList = ColorStateList.valueOf(surface)
                btn.setTextColor(textDark)
            }
        }
    }

    private fun updateIslandBgButtonsUi() {
        val cur = prefs.islandBgStyle
        val activeBg = Color.parseColor("#0E7490")
        val idleBg = ContextCompat.getColor(this, R.color.surface)
        val idleText = Color.parseColor("#0E7490")
        listOf(btnIslandBgOled, btnIslandBgSlate, btnIslandBgTint, btnIslandBgLight).forEachIndexed { idx, btn ->
            if (idx == cur) {
                btn.backgroundTintList = ColorStateList.valueOf(activeBg)
                btn.setTextColor(Color.WHITE)
            } else {
                btn.backgroundTintList = ColorStateList.valueOf(idleBg)
                btn.setTextColor(idleText)
            }
        }
    }

    private fun switchToProfile(slot: Int) {
        if (helpModeEnabled) { FeatureGuide.show(this, "profiles"); return }
        if (slot == prefs.activeProfileSlot) return
        saveUiToPrefs()
        prefs.switchProfileSlot(slot)
        loadPrefsToUi()
        updateProfileButtonsUi()
        updateLivePreview()
        updateStatusCard()
        if (prefs.enabled) AlarmScheduler.scheduleNext(this, false) else AlarmScheduler.cancelAll(this)
        FloatingIslandService.updateLivePreviewIfVisible(this)
        toast("تم التبديل إلى: ${prefs.getProfileName(slot)} ✓")
    }

    private fun showRenameProfileDialog() {
        val slot = prefs.activeProfileSlot
        val input = EditText(this).apply {
            setText(prefs.getProfileName(slot))
            setSelection(text.length)
            hint = "مثلاً: وضع العمل، المواصلات، قبل النوم"
        }
        AlertDialog.Builder(this)
            .setTitle("✏️ تسمية الوضع الحالي")
            .setView(input)
            .setPositiveButton("حفظ") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    prefs.setProfileName(slot, name)
                    updateProfileButtonsUi()
                    toast("تمت التسمية: $name ✓")
                }
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun showCustomColorPickerDialog(title: String, initialHex: String, onChosen: (String) -> Unit) {
        val initColor = try { Color.parseColor(initialHex) } catch (_: Exception) { Color.parseColor("#2D7A68") }
        var r = Color.red(initColor)
        var g = Color.green(initColor)
        var b = Color.blue(initColor)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 28, 44, 16)
        }
        val previewBox = View(this).apply {
            setBackgroundColor(initColor)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 110)
        }
        val etHex = EditText(this).apply {
            setText(String.format("#%02X%02X%02X", r, g, b))
            hint = "#2D7A68"
        }
        fun makeChannel(label: String, initial: Int, onChange: (Int) -> Unit): SeekBar {
            val tv = TextView(this).apply { text = "$label: $initial" }
            val sb = SeekBar(this).apply {
                max = 255
                progress = initial
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                        tv.text = "$label: $p"
                        onChange(p)
                        val c = Color.rgb(r, g, b)
                        previewBox.setBackgroundColor(c)
                        etHex.setText(String.format("#%02X%02X%02X", r, g, b))
                    }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            }
            root.addView(tv)
            root.addView(sb)
            return sb
        }
        root.addView(previewBox)
        root.addView(etHex)
        makeChannel("أحمر (R)", r) { r = it }
        makeChannel("أخضر (G)", g) { g = it }
        makeChannel("أزرق (B)", b) { b = it }

        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(root)
            .setPositiveButton("تطبيق اللون") { _, _ ->
                val raw = etHex.text.toString().trim()
                val valid = try { Color.parseColor(raw); raw } catch (_: Exception) { String.format("#%02X%02X%02X", r, g, b) }
                onChosen(valid)
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun runCloudDoctor() {
        if (helpModeEnabled) { FeatureGuide.show(this, "cloud_doctor"); return }
        toast("🩺 جارٍ فحص اتصال A1 و A2 بالتفصيل…")
        Thread {
            val report = buildString {
                append(FirestoreClient.diagnoseLevel(AppLevels.A1))
                append("\n")
                append(FirestoreClient.diagnoseLevel(AppLevels.A2))
            }
            runOnUiThread {
                AlertDialog.Builder(this)
                    .setTitle("🩺 تقرير فحص السحابة التفصيلي")
                    .setMessage(report)
                    .setNeutralButton("📋 نسخ التقرير") { _, _ ->
                        copyToClipboard("Imparo Cloud Report", report)
                        toast("تم نسخ تقرير الفحص ✓")
                    }
                    .setPositiveButton("إغلاق", null)
                    .show()
            }
        }.start()
    }

    private fun bindActions() {
        btnHelpMode.setOnClickListener {
            helpModeEnabled = !helpModeEnabled
            tvHelpModeBanner.visibility = if (helpModeEnabled) View.VISIBLE else View.GONE
            if (helpModeEnabled) {
                btnHelpMode.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#D97706"))
                btnHelpMode.setTextColor(Color.WHITE)
                btnHelpMode.text = "✕ إنهاء الشرح"
            } else {
                btnHelpMode.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.surface))
                btnHelpMode.setTextColor(ContextCompat.getColor(this, R.color.primary_dark))
                btnHelpMode.text = "؟ شرح"
            }
        }

        btnTogglePreviewPhase.setOnClickListener {
            previewPostReveal = !previewPostReveal
            btnTogglePreviewPhase.text = if (previewPostReveal) "بعد الكشف ⇄" else "قبل الكشف ⇄"
            updateLivePreview()
        }

        // 3 Customizable Profiles
        btnProfile1.setOnClickListener { switchToProfile(0) }
        btnProfile2.setOnClickListener { switchToProfile(1) }
        btnProfile3.setOnClickListener { switchToProfile(2) }
        btnRenameProfile.setOnClickListener {
            if (helpModeEnabled) FeatureGuide.show(this, "profiles") else showRenameProfileDialog()
        }

        // Floating Island Studio Actions
        findViewById<MaterialButton>(R.id.btnPreviewIsland).setOnClickListener {
            if (helpModeEnabled) { FeatureGuide.show(this, "delivery_mode"); return@setOnClickListener }
            saveUiToPrefs()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                toast("فعّل إذن الظهور فوق التطبيقات أولاً لتجربة الجزيرة")
                openOverlayPermissionSettings()
            } else {
                FloatingIslandService.showLivePreview(this)
            }
        }
        findViewById<MaterialButton>(R.id.btnHideIsland).setOnClickListener {
            FloatingIslandService.hide(this)
        }
        findViewById<MaterialButton>(R.id.btnIslandColorCustom).setOnClickListener {
            showCustomColorPickerDialog("🎨 لون تمييز مخصص للجزيرة", prefs.islandAccentHex) { hex ->
                prefs.islandAccentHex = hex
                prefs.saveCurrentToSlot(prefs.activeProfileSlot)
                FloatingIslandService.updateLivePreviewIfVisible(this)
                toast("تم تطبيق لون الجزيرة: $hex ✓")
            }
        }

        fun bindIslandColor(id: Int, hex: String, name: String) {
            findViewById<MaterialButton>(id).setOnClickListener {
                prefs.islandAccentHex = hex
                prefs.saveCurrentToSlot(prefs.activeProfileSlot)
                FloatingIslandService.updateLivePreviewIfVisible(this)
                toast("لون الجزيرة: $name ✓")
            }
        }
        bindIslandColor(R.id.btnIslandColorTeal, "#2D7A68", "الأخضر")
        bindIslandColor(R.id.btnIslandColorCyan, "#0891B2", "السماوي")
        bindIslandColor(R.id.btnIslandColorIndigo, "#4F46E5", "النيلي")
        bindIslandColor(R.id.btnIslandColorViolet, "#7C3AED", "البنفسجي")
        bindIslandColor(R.id.btnIslandColorAmber, "#D97706", "الذهبي")
        bindIslandColor(R.id.btnIslandColorRose, "#E11D48", "الوردي")

        fun bindIslandBg(btn: MaterialButton, styleIdx: Int) {
            btn.setOnClickListener {
                prefs.islandBgStyle = styleIdx
                prefs.saveCurrentToSlot(prefs.activeProfileSlot)
                updateIslandBgButtonsUi()
                FloatingIslandService.updateLivePreviewIfVisible(this)
            }
        }
        bindIslandBg(btnIslandBgOled, 0)
        bindIslandBg(btnIslandBgSlate, 1)
        bindIslandBg(btnIslandBgTint, 2)
        bindIslandBg(btnIslandBgLight, 3)

        val seekListener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (isBindingUi) return
                refreshIslandSeekBarLabels()
                prefs.islandScalePct = (sbIslandScale.progress + 75).coerceIn(75, 130)
                prefs.islandFontSp = (sbIslandFont.progress + 12).coerceIn(12, 20)
                prefs.islandTopPortraitDp = sbIslandTopPort.progress.coerceIn(0, 120)
                prefs.islandTopLandscapeDp = sbIslandTopLand.progress.coerceIn(0, 80)
                prefs.islandOpacityPct = (sbIslandOpacity.progress + 70).coerceIn(70, 100)
                prefs.islandCornerDp = (sbIslandCorner.progress + 12).coerceIn(12, 34)
                prefs.islandAutoHideSec = sbIslandAutoHide.progress.coerceIn(0, 120)
                FloatingIslandService.updateLivePreviewIfVisible(this@MainActivity)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                prefs.saveCurrentToSlot(prefs.activeProfileSlot)
            }
        }
        listOf(
            sbIslandScale, sbIslandFont, sbIslandTopPort, sbIslandTopLand,
            sbIslandOpacity, sbIslandCorner, sbIslandAutoHide
        ).forEach { it.setOnSeekBarChangeListener(seekListener) }

        // Notification Color pickers
        findViewById<MaterialButton>(R.id.btnNotifColorCustom).setOnClickListener {
            showCustomColorPickerDialog("🎨 لون مخصص للإشعار", prefs.notifColorHex) { hex ->
                prefs.notifColorHex = hex
                prefs.saveCurrentToSlot(prefs.activeProfileSlot)
                updateLivePreview()
                toast("تم تطبيق لون الإشعار: $hex ✓")
            }
        }
        fun bindColor(id: Int, hex: String, name: String) {
            findViewById<MaterialButton>(id).setOnClickListener {
                prefs.notifColorHex = hex
                prefs.saveCurrentToSlot(prefs.activeProfileSlot)
                updateLivePreview()
                toast("تم اختيار اللون: $name")
            }
        }
        bindColor(R.id.btnColorTeal, "#2D7A68", "الأخضر")
        bindColor(R.id.btnColorIndigo, "#4F46E5", "النيلي")
        bindColor(R.id.btnColorAmber, "#D97706", "الذهبي")
        bindColor(R.id.btnColorRose, "#E11D48", "الوردي")
        bindColor(R.id.btnColorSlate, "#1E293B", "الداكن")

        // Quick button presets
        findViewById<MaterialButton>(R.id.btnQuickBtns1Tap).setOnClickListener {
            spPreBtn1.setSelection(btnIdx("easy"))
            spPreBtn2.setSelection(btnIdx("reveal"))
            spPreBtn3.setSelection(btnIdx("snooze"))
            spPostBtn1.setSelection(btnIdx("easy"))
            spPostBtn2.setSelection(btnIdx("medium"))
            spPostBtn3.setSelection(btnIdx("hard"))
            toast("تم ضبط أزرار 1-Tap السريعة ✓")
        }
        findViewById<MaterialButton>(R.id.btnQuickBtnsHint).setOnClickListener {
            spPreBtn1.setSelection(btnIdx("reveal"))
            spPreBtn2.setSelection(btnIdx("hint"))
            spPreBtn3.setSelection(btnIdx("snooze"))
            spPostBtn1.setSelection(btnIdx("easy"))
            spPostBtn2.setSelection(btnIdx("medium"))
            spPostBtn3.setSelection(btnIdx("hard"))
            toast("تم ضبط أزرار التلميح والغفوة ✓")
        }

        findViewById<MaterialButton>(R.id.btnInt15).setOnClickListener { etTodayInterval.setText("15") }
        findViewById<MaterialButton>(R.id.btnInt30).setOnClickListener { etTodayInterval.setText("30") }
        findViewById<MaterialButton>(R.id.btnInt60).setOnClickListener { etTodayInterval.setText("60") }
        findViewById<MaterialButton>(R.id.btnInt120).setOnClickListener { etTodayInterval.setText("120") }

        // Switches that don't have custom help listener in bindFeatureHelpGuides
        val otherSwitches = listOf(
            switchNotifColorized, switchHeadsUp, switchShowProgressBar, switchOngoing, switchShowMeta,
            switchUnlockOnDismiss, switchNudgeEnabled, switchWeekendSchedule, switchMorningSummary,
            switchStreakSaver, switchQuietHours, switchNoRepeat, switchUndoEnabled, switchPopupEnabled,
            switchAutoSpeak, switchSlowSpeech, switchAutoSave, switchWatchdog, switchForegroundGuard
        )
        otherSwitches.forEach { sw -> sw.setOnCheckedChangeListener { _, _ -> onAutoSaveTrigger() } }

        val spinnerListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (isBindingUi) return
                if (parent == spAppTheme) {
                    prefs.appThemeMode = position
                    prefs.saveCurrentToSlot(prefs.activeProfileSlot)
                    applyAppThemeMode(position, recreateIfNeeded = true)
                    return
                }
                onAutoSaveTrigger()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        listOf(
            spAppTheme, spDeliveryMode, spIslandAnimStyle, spIslandLongPress, spIslandLandscapeBehavior,
            spIslandPre1, spIslandPre2, spIslandPre3, spIslandPost1, spIslandPost2, spIslandPost3,
            spBurstCount, spPreBtn1, spPreBtn2, spPreBtn3, spPostBtn1, spPostBtn2, spPostBtn3,
            spLevelSource, spListFilter, spLengthFilter, spLookahead, spOrderMode, spDisplayMode, spAlertStyle, spTapAction
        ).forEach { it.onItemSelectedListener = spinnerListener }

        switchMaster.setOnCheckedChangeListener { _, checked ->
            if (isBindingUi) return@setOnCheckedChangeListener
            saveUiToPrefs()
            if (checked) {
                prefs.pauseUntilMs = 0L
                AlarmScheduler.scheduleNext(this, false)
                toast("تم تفعيل الإشعارات ✓")
            } else {
                AlarmScheduler.cancelAll(this)
                toast("تم إيقاف الإشعارات")
            }
            updateStatusCard()
        }

        findViewById<MaterialButton>(R.id.btnSaveSettings).setOnClickListener {
            saveUiToPrefs()
            if (!prefs.waitUntilRated) prefs.hasPendingUnrated = false
            if (prefs.enabled) AlarmScheduler.scheduleNext(this, false) else AlarmScheduler.cancelAll(this)
            updateStatusCard()
            updateLivePreview()
            toast("تم حفظ الإعدادات وتحديث الجدولة ✓")
        }

        btnUnlockPending.setOnClickListener {
            ReviewCoordinator.unlockAndResume(this)
            updateStatusCard()
            toast("تم فك القفل واستئناف العداد ✓")
        }

        findViewById<MaterialButton>(R.id.btnSyncNow).setOnClickListener { syncFromCloud(silent = false) }
        findViewById<MaterialButton>(R.id.btnCloudDoctor).setOnClickListener { runCloudDoctor() }
        findViewById<MaterialButton>(R.id.btnShowHistory).setOnClickListener { showHistoryDialog() }
        findViewById<MaterialButton>(R.id.btnOpenPopupNow).setOnClickListener {
            saveUiToPrefs()
            startActivity(Intent(this, QuickReviewActivity::class.java))
        }

        findViewById<MaterialButton>(R.id.btnTestNow).setOnClickListener {
            saveUiToPrefs()
            Thread {
                SentencePicker.syncIfNeeded(prefs, force = false)
                val picked = SentencePicker.pickNext(prefs)
                runOnUiThread {
                    if (picked != null) {
                        ReviewCoordinator.deliverSentence(this, picked, isNudge = false)
                        toast(if (prefs.deliveryMode in 1..2) "تم إرسال الجملة عبر الجزيرة العائمة 🏝️" else "تم إرسال إشعار تجريبي 🔔")
                    } else {
                        toast("لا توجد جمل مطابقة حالياً — اضغط تحديث السحابة")
                    }
                    updateStatusCard()
                }
            }.start()
        }

        findViewById<MaterialButton>(R.id.btnPause1h).setOnClickListener { setPause(System.currentTimeMillis() + 3600_000L, "ساعة") }
        findViewById<MaterialButton>(R.id.btnPause2h).setOnClickListener { setPause(System.currentTimeMillis() + 7200_000L, "ساعتين") }
        findViewById<MaterialButton>(R.id.btnPauseTomorrow).setOnClickListener { setPause(SrsEngine.scheduleIn(1), "حتى الغد 10ص") }
        btnResumePause.setOnClickListener {
            prefs.pauseUntilMs = 0L
            if (prefs.enabled) AlarmScheduler.scheduleNext(this, false)
            updateStatusCard()
            toast("تم الاستئناف ✓")
        }

        // Backup & Restore Actions
        findViewById<MaterialButton>(R.id.btnCopyCurrentProfile).setOnClickListener {
            if (helpModeEnabled) { FeatureGuide.show(this, "backup"); return@setOnClickListener }
            saveUiToPrefs()
            copyToClipboard("Imparo Profile", prefs.exportCurrentProfileJson())
            toast("تم نسخ إعدادات «${prefs.getProfileName(prefs.activeProfileSlot)}» للحافظة ✓")
        }

        findViewById<MaterialButton>(R.id.btnCopyAllProfiles).setOnClickListener {
            if (helpModeEnabled) { FeatureGuide.show(this, "backup"); return@setOnClickListener }
            saveUiToPrefs()
            copyToClipboard("Imparo All Profiles", prefs.exportAllProfilesJson())
            toast("تم نسخ الأوضاع الثلاثة كاملة للحافظة ✓")
        }

        findViewById<MaterialButton>(R.id.btnImportBackup).setOnClickListener {
            if (helpModeEnabled) { FeatureGuide.show(this, "backup"); return@setOnClickListener }
            showImportBackupDialog()
        }

        findViewById<MaterialButton>(R.id.btnCloudBackupSave).setOnClickListener {
            if (helpModeEnabled) { FeatureGuide.show(this, "backup"); return@setOnClickListener }
            saveUiToPrefs()
            val payload = prefs.exportAllProfilesJson()
            toast("جارٍ حفظ الأوضاع بالسحابة…")
            Thread {
                val ok = try {
                    FirestoreClient.saveProfilesToCloud(AppLevels.A1, payload) ||
                        FirestoreClient.saveProfilesToCloud(AppLevels.A2, payload)
                } catch (_: Exception) { false }
                runOnUiThread {
                    toast(if (ok) "تم حفظ الأوضاع الثلاثة بالسحابة بنجاح ☁️✓" else "تعذّر حفظ الأوضاع بالسحابة")
                }
            }.start()
        }

        findViewById<MaterialButton>(R.id.btnCloudBackupLoad).setOnClickListener {
            if (helpModeEnabled) { FeatureGuide.show(this, "backup"); return@setOnClickListener }
            toast("جارٍ استعادة الأوضاع من السحابة…")
            Thread {
                val json = try {
                    FirestoreClient.loadProfilesFromCloud(AppLevels.A1)
                        ?: FirestoreClient.loadProfilesFromCloud(AppLevels.A2)
                } catch (_: Exception) { null }
                runOnUiThread {
                    if (json.isNullOrBlank()) {
                        toast("لا توجد نسخة محفوظة بالسحابة بعد")
                    } else {
                        try {
                            val msg = prefs.importBackupJson(json)
                            loadPrefsToUi()
                            updateProfileButtonsUi()
                            updateLivePreview()
                            updateStatusCard()
                            if (prefs.enabled) AlarmScheduler.scheduleNext(this, false)
                            toast(msg)
                        } catch (_: Exception) {
                            toast("النسخة السحابية غير صالحة")
                        }
                    }
                }
            }.start()
        }

        // Permissions & Xiaomi Health
        findViewById<MaterialButton>(R.id.btnPermOverlay).setOnClickListener {
            openOverlayPermissionSettings()
        }

        findViewById<MaterialButton>(R.id.btnPermXiaomiPopup).setOnClickListener {
            val intent = Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
                putExtra("extra_pkgname", packageName)
            }
            try {
                startActivity(intent)
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
        }

        findViewById<MaterialButton>(R.id.btnPermNotif).setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
                } else toast("إذن الإشعارات مفعّل بالفعل ✓")
            } else toast("لا يحتاج إذن خاص على هذا الإصدار ✓")
        }

        findViewById<MaterialButton>(R.id.btnPermAlarm).setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
                if (!am.canScheduleExactAlarms()) {
                    startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                } else toast("المنبّه الدقيق مفعّل بالفعل ✓")
            } else toast("المنبّه الدقيق مفعّل افتراضياً ✓")
        }

        findViewById<MaterialButton>(R.id.btnPermBattery).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
        }

        findViewById<MaterialButton>(R.id.btnPermXiaomiAutostart).setOnClickListener {
            val xiaomiIntents = listOf(
                Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
                Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.powercenter.PowerSettings"))
            )
            var opened = false
            for (i in xiaomiIntents) {
                try { startActivity(i); opened = true; break } catch (_: Exception) {}
            }
            if (!opened) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
        }
    }

    private fun openOverlayPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (Settings.canDrawOverlays(this)) {
                toast("إذن الظهور فوق التطبيقات مفعّل بالفعل ✓")
            } else {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                } catch (_: Exception) {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                }
            }
        } else {
            toast("مفعّل افتراضياً على هذا الإصدار ✓")
        }
    }

    private fun copyToClipboard(label: String, text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun showImportBackupDialog() {
        val input = EditText(this).apply {
            hint = "الصق نص الإعدادات المنسوخ (JSON) هنا…"
            minLines = 4
            maxLines = 8
            textSize = 12f
        }
        AlertDialog.Builder(this)
            .setTitle("📥 استيراد إعدادات")
            .setMessage("يدعم استيراد وضع واحد أو الأوضاع الثلاثة معاً، ويتوافق تلقائياً مع التحديثات الجديدة.")
            .setView(input)
            .setNeutralButton("لصق من الحافظة", null)
            .setPositiveButton("استيراد") { _, _ ->
                val raw = input.text.toString().trim()
                if (raw.isEmpty()) {
                    toast("لم تقم بلصق أي نص")
                    return@setPositiveButton
                }
                try {
                    val msg = prefs.importBackupJson(raw)
                    loadPrefsToUi()
                    updateProfileButtonsUi()
                    updateLivePreview()
                    updateStatusCard()
                    if (prefs.enabled) AlarmScheduler.scheduleNext(this, false)
                    FloatingIslandService.updateLivePreviewIfVisible(this)
                    toast(msg)
                } catch (_: Exception) {
                    toast("نص الإعدادات غير صالح — تأكد من نسخه كاملاً")
                }
            }
            .setNegativeButton("إلغاء", null)
            .create().apply {
                show()
                getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = cm.primaryClip?.getItemAt(0)?.text?.toString()
                    if (!clip.isNullOrBlank()) input.setText(clip)
                    else toast("الحافظة فارغة")
                }
            }
    }

    private fun updateLivePreview() {
        val accent = try { Color.parseColor(prefs.notifColorHex) } catch (_: Exception) { Color.parseColor("#2D7A68") }
        val colorized = switchNotifColorized.isChecked
        val surfaceColor = ContextCompat.getColor(this, R.color.surface)

        cardLivePreview.strokeColor = accent
        viewPreviewDot.setBackgroundColor(if (colorized) Color.WHITE else accent)
        boxLivePreviewInner.setBackgroundColor(if (colorized) accent else surfaceColor)

        val titleColor = if (colorized) Color.WHITE else accent
        val bodyColor = if (colorized) Color.WHITE else ContextCompat.getColor(this, R.color.text)
        val btnColor = if (colorized) Color.parseColor("#FFFDE7") else accent

        tvPreviewTitle.setTextColor(titleColor)
        tvPreviewBody.setTextColor(bodyColor)
        tvPreviewButtons.setTextColor(btnColor)
        btnTogglePreviewPhase.setTextColor(titleColor)

        pbPreviewProgress.visibility = if (switchShowProgressBar.isChecked) View.VISIBLE else View.GONE
        pbPreviewProgress.progressTintList = ColorStateList.valueOf(if (colorized) Color.WHITE else accent)

        val lockIcon = if (switchWaitUntilRated.isChecked) "🔒 " else ""
        tvPreviewTitle.text = if (switchShowMeta.isChecked) {
            "${lockIcon}Imparo A2 · اليوم (متبقي 14) · س×3"
        } else {
            "${lockIcon}Imparo A2"
        }

        val showBoth = previewPostReveal || spDisplayMode.selectedItemPosition == 1
        val sampleIt = "Vorrei un caffè, per favore."
        val sampleAr = "أريد قهوة من فضلك."
        tvPreviewBody.text = when {
            showBoth -> "$sampleIt\n$sampleAr"
            switchClozeMode.isChecked -> "${NotificationHelper.makeClozeText(sampleIt, "demo")}\n$sampleAr"
            spDisplayMode.selectedItemPosition == 2 -> "$sampleAr\n(اضغط «كشف» لإظهار الإيطالية)"
            else -> "$sampleIt\n(اضغط «كشف» لإظهار الترجمة)"
        }

        val keys = if (showBoth) {
            listOf(btnKey(spPostBtn1), btnKey(spPostBtn2), btnKey(spPostBtn3))
        } else {
            listOf(btnKey(spPreBtn1), btnKey(spPreBtn2), btnKey(spPreBtn3))
        }
        val labels = keys.filter { it != "none" }.map { "[ ${NotificationHelper.buttonLabel(it)} ]" }
        tvPreviewButtons.text = if (labels.isEmpty()) "(بدون أزرار)" else labels.joinToString("   ")
    }

    private fun showHistoryDialog() {
        val list = prefs.loadHistory()
        if (list.isEmpty()) { toast("السجل فارغ حالياً"); return }
        val fmt = SimpleDateFormat("hh:mm a · dd/MM", Locale.getDefault())
        val items = list.map { h ->
            "${h.action} [${h.levelId.uppercase()}] (${fmt.format(Date(h.timestamp))})\n${h.italian}\n${h.arabic}"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("📜 سجل آخر ${list.size} إشعار وتقييم")
            .setItems(items, null)
            .setPositiveButton("إغلاق", null)
            .show()
    }

    private fun updateHealthCheck() {
        val overlayOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
        val notifOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
        val alarmOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
        } else true
        val batteryOk = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .isIgnoringBatteryOptimizations(packageName)

        tvHealthStatus.text = buildString {
            append(if (overlayOk) "✅ إذن الجزيرة العائمة (الظهور فوق التطبيقات) مفعّل\n" else "⚠️ إذن الظهور فوق التطبيقات غير مفعّل (مطلوب للجزيرة)\n")
            append(if (notifOk) "✅ إذن الإشعارات مفعّل\n" else "⚠️ إذن الإشعارات غير مفعّل\n")
            append(if (alarmOk) "✅ المنبّه الدقيق مفعّل\n" else "⚠️ المنبّه الدقيق غير مفعّل\n")
            append(if (batteryOk) "✅ مستثنى من قيود البطارية" else "⚠️ يُنصح باستثناء التطبيق من قيود بطارية شاومي")
        }
    }

    private fun setPause(untilMs: Long, label: String) {
        prefs.pauseUntilMs = untilMs
        if (prefs.enabled) AlarmScheduler.scheduleNext(this, false)
        updateStatusCard()
        toast("تم الإيقاف المؤقت ($label)")
    }

    private fun syncFromCloud(silent: Boolean) {
        if (!silent) toast("جارٍ التحديث الذكي من Firestore…")
        Thread {
            val failures = mutableListOf<String>()
            var okCount = 0
            var sentinelSavedCount = 0

            if (!silent) AudioAssetManager.refreshManifestAsync(applicationContext, force = true)
            val resA1 = SentencePicker.syncLevelSmart(prefs, AppLevels.A1, force = !silent)
            if (resA1.ok) {
                okCount++
                if (resA1.skippedBySentinel) sentinelSavedCount++
            } else {
                val errA1 = resA1.error ?: "خطأ"
                failures.add("A1: $errA1")
                DiagnosticEngine.log(applicationContext, "ERROR", "SyncA1", errA1)
            }

            val resA2 = SentencePicker.syncLevelSmart(prefs, AppLevels.A2, force = !silent)
            if (resA2.ok) {
                okCount++
                if (resA2.skippedBySentinel) sentinelSavedCount++
            } else {
                val errA2 = resA2.error ?: "خطأ"
                failures.add("A2: $errA2")
                DiagnosticEngine.log(applicationContext, "ERROR", "SyncA2", errA2)
            }

            // Only fetch streak from cloud if manual sync or not yet cached
            if (!silent || prefs.cachedStreak == 0) {
                try {
                    val st = FirestoreClient.fetchUserStreak(AppLevels.A2) ?: FirestoreClient.fetchUserStreak(AppLevels.A1)
                    if (st != null) prefs.cachedStreak = st
                } catch (_: Exception) {}
            }

            val fmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
            val timeStr = fmt.format(Date())
            prefs.lastSyncAtMs = System.currentTimeMillis()
            when {
                okCount == 2 && failures.isEmpty() -> {
                    prefs.lastSyncState = 1
                    prefs.lastSyncSummary = if (sentinelSavedCount == 2) {
                        "متصل ومحدّث · بصمة المزامنة وفّرت القراءات ($timeStr)"
                    } else {
                        "متصل بالسحابة ($timeStr)"
                    }
                }
                okCount > 0 -> {
                    prefs.lastSyncState = 2
                    prefs.lastSyncSummary = "متصل جزئياً ($timeStr) — ${failures.first()}"
                }
                else -> {
                    prefs.lastSyncState = 3
                    prefs.lastSyncSummary = "تعذّر الاتصال — ${failures.firstOrNull() ?: "لا يوجد إنترنت"}"
                }
            }

            runOnUiThread {
                updateStatusCard()
                ImparoWidgetProvider.refreshAll(this)
                if (!silent) {
                    val msg = when (prefs.lastSyncState) {
                        1 -> "🟢 تم التحديث بنجاح ✓"
                        2 -> "🟡 متصل جزئياً — اضغط 🩺 فحص السحابة للتفاصيل"
                        else -> "🔴 تعذّر الاتصال — اضغط 🩺 فحص السحابة"
                    }
                    toast(msg)
                }
            }
        }.start()
    }

    private fun updateStatusCard() {
        val now = System.currentTimeMillis()
        val paused = prefs.pauseUntilMs > now
        val locked = prefs.waitUntilRated && prefs.hasPendingUnrated

        tvStatusMain.text = when {
            !prefs.enabled -> "الحالة: ⏸️ متوقف"
            locked -> "الحالة: 🔒 بانتظار تقييم الجملة المعلّقة"
            prefs.waitingForUnlock -> "الحالة: 🔓 جملة جاهزة عند فتح الشاشة"
            paused -> "الحالة: 💤 موقوف مؤقتاً"
            else -> "الحالة: ✅ نشط (اليوم: ${prefs.todayIntervalMin}د · القادم: ${prefs.futureIntervalMin}د)"
        }
        btnUnlockPending.visibility = if (locked) View.VISIBLE else View.GONE
        btnResumePause.visibility = if (paused) View.VISIBLE else View.GONE

        val a1Due = prefs.loadCachedSentences("a1").count { SrsEngine.isDueIt(it, now) }
        val a2Due = prefs.loadCachedSentences("a2").count { SrsEngine.isDueIt(it, now) }
        val ratedToday = prefs.getRatedTodayCount()
        tvCounts.text = "مستحق اليوم — A1: $a1Due | A2: $a2Due  ·  قيّمت اليوم: $ratedToday  ·  🔥 ${prefs.cachedStreak}"

        // Daily Mini Dashboard
        val goal = prefs.dailyCapCount.coerceAtLeast(1)
        pbDailyGoal.max = goal
        pbDailyGoal.progress = ratedToday.coerceAtMost(goal)
        tvDailyGoalLabel.text = "$ratedToday / $goal"
        tvDailyBreakdown.text = "😎 سهل: ${prefs.getTodayEasyCount()}   |   🙂 متوسط: ${prefs.getTodayMedCount()}   |   😰 صعب: ${prefs.getTodayHardCount()}"

        val next = prefs.nextAlarmMs
        tvNextAlarm.text = when {
            locked -> "العداد متوقف حتى تقييم الجملة الحالية (ثم يبدأ العد من جديد)"
            prefs.waitingForUnlock -> "سيظهر الإشعار فور فتح قفل الهاتف"
            prefs.enabled && next > now -> {
                val fmt = SimpleDateFormat("hh:mm a · dd/MM", Locale.getDefault())
                "الإشعار القادم: ${fmt.format(Date(next))}"
            }
            else -> "الإشعار القادم: غير مجدول"
        }

        val cloudDot = when (prefs.lastSyncState) {
            1 -> "🟢"
            2 -> "🟡"
            3 -> "🔴"
            else -> "⚪"
        }
        tvCloudStatus.text = "$cloudDot السحابة: ${prefs.lastSyncSummary}"
        tvCloudStatus.setTextColor(
            when (prefs.lastSyncState) {
                1 -> Color.parseColor("#15803D")
                2 -> Color.parseColor("#B45309")
                3 -> Color.parseColor("#DC2626")
                else -> ContextCompat.getColor(this, R.color.text_soft)
            }
        )
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
