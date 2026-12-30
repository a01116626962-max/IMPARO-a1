package com.imparo.notifier

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import kotlin.math.abs
import kotlin.math.roundToInt

class FloatingIslandService : Service() {

    companion object {
        const val ACT_SHOW = "com.imparo.notifier.ISLAND_SHOW"
        const val ACT_SYNC_STATE = "com.imparo.notifier.ISLAND_SYNC_STATE"
        const val ACT_LIVE_PREVIEW = "com.imparo.notifier.ISLAND_LIVE_PREVIEW"
        const val ACT_UPDATE_STYLE = "com.imparo.notifier.ISLAND_UPDATE_STYLE"
        const val ACT_HIDE = "com.imparo.notifier.ISLAND_HIDE"

        @Volatile
        var isRunningPreview: Boolean = false

        @Volatile
        var isShowingRealIsland: Boolean = false

        fun show(context: Context, isNudge: Boolean = false, isMicroRehearsal: Boolean = false) {
            val i = Intent(context, FloatingIslandService::class.java).apply {
                action = ACT_SHOW
                putExtra("is_nudge", isNudge)
                putExtra("is_micro", isMicroRehearsal)
            }
            try { context.startService(i) } catch (_: Exception) {}
        }

        fun syncState(context: Context) {
            if (!isShowingRealIsland) return
            val i = Intent(context, FloatingIslandService::class.java).apply {
                action = ACT_SYNC_STATE
            }
            try { context.startService(i) } catch (_: Exception) {}
        }

        fun showLivePreview(context: Context) {
            val i = Intent(context, FloatingIslandService::class.java).apply {
                action = ACT_LIVE_PREVIEW
            }
            try { context.startService(i) } catch (_: Exception) {}
        }

        fun updateLivePreviewIfVisible(context: Context) {
            if (!isRunningPreview) return
            val i = Intent(context, FloatingIslandService::class.java).apply {
                action = ACT_UPDATE_STYLE
            }
            try { context.startService(i) } catch (_: Exception) {}
        }

        fun hide(context: Context) {
            isRunningPreview = false
            isShowingRealIsland = false
            val i = Intent(context, FloatingIslandService::class.java).apply {
                action = ACT_HIDE
            }
            try { context.startService(i) } catch (_: Exception) {}
        }
    }

    private lateinit var prefs: Prefs
    private lateinit var wm: WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var rootView: IslandRootLayout? = null
    private var countdownBarView: View? = null
    private var windowLayoutParams: WindowManager.LayoutParams? = null

    private var currentPicked: PickedSentence? = null
    private var isPreview: Boolean = false
    private var isExpanded: Boolean = true
    private var isRevealed: Boolean = false
    private var isHintShown: Boolean = false
    private var isNudge: Boolean = false
    private var isMicroRehearsal: Boolean = false
    private var hasUserDragged: Boolean = false
    private var isClosingOrRating: Boolean = false

    // Synchronized countdown state (preserved across collapse, expand, rotate, touch)
    private var totalAutoHideMs: Long = 0L
    private var remainingAutoHideMs: Long = 0L
    private var countdownStartRealtimeMs: Long = 0L

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF && rootView != null && !isPreview) {
                cancelAutoHide()
                isShowingRealIsland = false
                removeOverlay()
                Thread { ReviewCoordinator.handleIslandDismissed(applicationContext, isAutoHide = true) }.start()
                stopSelf()
            }
        }
    }

    private val autoHideRunnable = Runnable {
        if (!isPreview) {
            isShowingRealIsland = false
            removeOverlay()
            Thread { ReviewCoordinator.handleIslandDismissed(applicationContext, isAutoHide = true) }.start()
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        try {
            ContextCompat.registerReceiver(this, screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
        } catch (_: Exception) {}
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACT_HIDE -> {
                isRunningPreview = false
                isShowingRealIsland = false
                cancelAutoHide()
                removeOverlay()
                stopSelf()
                return START_NOT_STICKY
            }
            ACT_UPDATE_STYLE -> {
                if (rootView != null && isPreview) {
                    rebuildContentAndLayout()
                } else {
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACT_SYNC_STATE -> {
                if (rootView != null && !isPreview) {
                    val full = prefs.loadActiveNotificationFull()
                    if (full != null) {
                        currentPicked = full.first
                        isRevealed = full.second || prefs.displayMode == 1
                        isHintShown = full.third
                        rebuildContentAndLayout()
                        resumeAutoHide(resetFull = true)
                    }
                }
                return START_NOT_STICKY
            }
            ACT_LIVE_PREVIEW -> {
                if (!canDrawOverlay()) {
                    Toast.makeText(this, "فعّل إذن الظهور فوق التطبيقات أولاً من فحص الصحة", Toast.LENGTH_LONG).show()
                    stopSelf()
                    return START_NOT_STICKY
                }
                isPreview = true
                isRunningPreview = true
                isShowingRealIsland = false
                isNudge = false
                isMicroRehearsal = false
                hasUserDragged = false
                isClosingOrRating = false
                currentPicked = makeSamplePicked()
                if (rootView == null) {
                    isExpanded = !prefs.islandStartCompact
                    isRevealed = false
                    isHintShown = false
                    attachOverlayOrFallback()
                } else {
                    rebuildContentAndLayout()
                }
                cancelAutoHide()
                return START_NOT_STICKY
            }
            ACT_SHOW, null -> {
                val activeFull = prefs.loadActiveNotificationFull()
                if (activeFull == null) {
                    isShowingRealIsland = false
                    stopSelf()
                    return START_NOT_STICKY
                }
                isPreview = false
                isRunningPreview = false
                currentPicked = activeFull.first
                isRevealed = activeFull.second || prefs.displayMode == 1
                isHintShown = activeFull.third
                isNudge = intent?.getBooleanExtra("is_nudge", false) ?: false
                isMicroRehearsal = intent?.getBooleanExtra("is_micro", false) ?: false
                hasUserDragged = false

                val landscape = isLandscape()
                if (landscape && prefs.islandLandscapeBehavior == 2) {
                    NotificationHelper.showSentenceNotification(
                        this, activeFull.first, revealed = isRevealed,
                        hintShown = isHintShown,
                        isNudge = isNudge, isMicroRehearsal = isMicroRehearsal,
                        forceQuietShade = true
                    )
                    isShowingRealIsland = false
                    removeOverlay()
                    stopSelf()
                    return START_NOT_STICKY
                }
                isClosingOrRating = false
                val alreadyExpandedReal = rootView != null && !isPreview && isExpanded
                isExpanded = (alreadyExpandedReal || !prefs.islandStartCompact) && !(landscape && prefs.islandLandscapeBehavior == 0)

                if (!canDrawOverlay()) {
                    DiagnosticEngine.log(applicationContext, "CONFLICT", "IslandOverlay", "Overlay permission missing — fell back to standard notification")
                    fallbackToStandardNotification()
                    return START_NOT_STICKY
                }
                isShowingRealIsland = true
                attachOverlayOrFallback()
                resumeAutoHide(resetFull = true)
                return START_NOT_STICKY
            }
        }
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (rootView == null) return
        pauseAutoHide()
        val landscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (landscape && !isPreview && prefs.islandLandscapeBehavior == 2) {
            currentPicked?.let {
                NotificationHelper.showSentenceNotification(
                    this, it, revealed = isRevealed,
                    hintShown = isHintShown,
                    isNudge = isNudge, isMicroRehearsal = isMicroRehearsal,
                    forceQuietShade = true
                )
            }
            isShowingRealIsland = false
            removeOverlay()
            stopSelf()
            return
        }
        if (landscape && prefs.islandLandscapeBehavior == 0 && !isPreview) {
            isExpanded = false
        }
        hasUserDragged = false
        rebuildContentAndLayout()
        resumeAutoHide(resetFull = false)
    }

    override fun onDestroy() {
        try { unregisterReceiver(screenOffReceiver) } catch (_: Exception) {}
        cancelAutoHide()
        isRunningPreview = false
        isShowingRealIsland = false
        removeOverlay()
        super.onDestroy()
    }

    private fun canDrawOverlay(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
    }

    private fun isLandscape(): Boolean {
        return resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    }

    private fun makeSamplePicked(): PickedSentence {
        val sample = Sentence(
            id = "preview_sample",
            levelId = "a2",
            italian = "Vorrei un caffè, per favore.",
            arabic = "أريد قهوة من فضلك.",
            easyStreak = 3
        )
        return PickedSentence(sample, isFuture = false, dayOffset = 0, remainingInBucket = 14, isArabicReview = false)
    }

    private fun fallbackToStandardNotification() {
        currentPicked?.let {
            if (!isPreview) {
                NotificationHelper.showSentenceNotification(
                    this, it, revealed = isRevealed,
                    hintShown = isHintShown,
                    isNudge = isNudge, isMicroRehearsal = isMicroRehearsal
                )
            }
        }
        isShowingRealIsland = false
        removeOverlay()
        stopSelf()
    }

    private fun dismissIslandByUser() {
        cancelAutoHide()
        isRunningPreview = false
        val wasReal = !isPreview
        isShowingRealIsland = false
        removeOverlay()
        if (wasReal) {
            Thread { ReviewCoordinator.handleIslandDismissed(applicationContext, isAutoHide = false) }.start()
        }
        stopSelf()
    }

    private fun attachOverlayOrFallback() {
        if (rootView != null) {
            rebuildContentAndLayout()
            return
        }
        val container = IslandRootLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val params = buildLayoutParams()
        rootView = container
        windowLayoutParams = params
        populateContainer(container)

        try {
            wm.addView(container, params)
            runEntryAnimation(container)
        } catch (e: Exception) {
            DiagnosticEngine.log(applicationContext, "ERROR", "IslandAddView", "${e.javaClass.simpleName}: ${e.message}")
            rootView = null
            windowLayoutParams = null
            fallbackToStandardNotification()
        }
    }

    private fun runEntryAnimation(container: View) {
        val targetAlpha = prefs.islandOpacityPct / 100f
        when (prefs.islandAnimStyle) {
            1 -> { // Slide Down
                container.alpha = 0f
                container.translationY = -dp(44f).toFloat()
                container.animate()
                    .alpha(targetAlpha)
                    .translationY(0f)
                    .setDuration(220L)
                    .start()
            }
            2 -> { // Smooth Fade
                container.alpha = 0f
                container.animate()
                    .alpha(targetAlpha)
                    .setDuration(240L)
                    .start()
            }
            else -> { // Spring Pop
                container.alpha = 0f
                container.scaleX = 0.88f
                container.scaleY = 0.88f
                container.animate()
                    .alpha(targetAlpha)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(200L)
                    .start()
            }
        }
    }

    private fun buildLayoutParams(): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

        val widthPx = computeTargetWidthPx()
        val topOffsetPx = dp(if (isLandscape()) prefs.islandTopLandscapeDp else prefs.islandTopPortraitDp)

        return WindowManager.LayoutParams(
            widthPx,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = topOffsetPx
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun computeTargetWidthPx(): Int {
        val dm = resources.displayMetrics
        val screenW = dm.widthPixels
        val scale = prefs.islandScalePct / 100f
        val landscape = isLandscape()
        return if (isExpanded) {
            val baseDp = if (landscape) 330f else 344f
            val desired = (dp(baseDp) * scale).roundToInt()
            val maxAllowed = (screenW * (if (landscape) 0.62f else 0.94f)).roundToInt()
            desired.coerceIn(dp(230f), maxAllowed.coerceAtLeast(dp(230f)))
        } else {
            val baseDp = if (landscape) 230f else 248f
            val desired = (dp(baseDp) * scale).roundToInt()
            val maxAllowed = (screenW * (if (landscape) 0.48f else 0.84f)).roundToInt()
            desired.coerceIn(dp(170f), maxAllowed.coerceAtLeast(dp(170f)))
        }
    }

    private fun rebuildContentAndLayout() {
        val container = rootView ?: return
        val params = windowLayoutParams ?: return
        populateContainer(container)
        container.alpha = prefs.islandOpacityPct / 100f
        params.width = computeTargetWidthPx()
        if (!hasUserDragged) {
            params.x = 0
            params.y = dp(if (isLandscape()) prefs.islandTopLandscapeDp else prefs.islandTopPortraitDp)
        }
        try {
            wm.updateViewLayout(container, params)
        } catch (_: Exception) {}
    }

    private fun populateContainer(container: LinearLayout) {
        container.removeAllViews()
        countdownBarView = null
        val picked = currentPicked ?: return
        val s = picked.sentence
        val scale = prefs.islandScalePct / 100f
        val fontSp = prefs.islandFontSp.toFloat()

        val accent = parseColorSafe(prefs.islandAccentHex, "#2D7A68")
        val isLight = prefs.islandBgStyle == 3
        val bgColor = when (prefs.islandBgStyle) {
            1 -> Color.parseColor("#1B2230")
            2 -> blendColors(Color.parseColor("#0D1117"), accent, 0.24f)
            3 -> Color.parseColor("#F8FAFC")
            else -> Color.parseColor("#0A0C10")
        }
        val textPrimary = if (isLight) Color.parseColor("#0F172A") else Color.parseColor("#F8FAFC")
        val textSecondary = if (isLight) Color.parseColor("#475569") else Color.parseColor("#CBD5E1")
        val dividerColor = if (isLight) Color.parseColor("#E2E8F0") else Color.parseColor("#263042")
        val borderColor = if (isLight) applyAlpha(accent, 0.45f) else applyAlpha(accent, 0.65f)

        val cornerPx = dp(prefs.islandCornerDp.toFloat()).toFloat()
        container.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerPx
            setColor(bgColor)
            setStroke(dp(1.2f).coerceAtLeast(1), borderColor)
        }
        container.elevation = dp(12f).toFloat()

        val padH = (dp(14f) * scale).roundToInt().coerceAtLeast(dp(10f))
        val padV = (dp(if (isExpanded) 12f else 9f) * scale).roundToInt().coerceAtLeast(dp(7f))
        container.setPadding(padH, padV, padH, padV)

        val showBoth = isRevealed || prefs.displayMode == 1
        val displayIt = if (prefs.clozeMode && !showBoth) NotificationHelper.makeClozeText(s.italian, s.id) else s.italian
        val mainPromptText = when {
            prefs.displayMode == 2 && !showBoth && !prefs.clozeMode -> s.arabic
            else -> displayIt
        }

        if (!isExpanded) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val badge = TextView(this).apply {
                text = AppLevels.byId(s.levelId).label
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, (fontSp - 4f).coerceAtLeast(10f))
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(7f), dp(2f), dp(7f), dp(2f))
                background = pillDrawable(accent, dp(10f).toFloat())
            }
            row.addView(badge)

            val tvCompact = TextView(this).apply {
                text = mainPromptText
                setTextColor(textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, (fontSp - 1.5f).coerceAtLeast(11f))
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(8f)
                    marginEnd = dp(6f)
                }
            }
            row.addView(tvCompact)

            val tvExpand = TextView(this).apply {
                text = "▾"
                setTextColor(accent)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSp)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(4f), 0, dp(2f), 0)
            }
            row.addView(tvExpand)

            row.setOnClickListener {
                vibrateLight(10L)
                isExpanded = true
                rebuildContentAndLayout()
                resumeAutoHide(resetFull = true)
                if (!isPreview && prefs.autoSpeak && !isNudge) {
                    ReviewCoordinator.speak(this, prefs, s.italian, levelId = s.levelId, docId = s.id)
                }
            }
            container.addView(row)
            addCountdownBarIfEnabled(container, accent)
            return
        }

        // --- EXPANDED CARD VIEW ---
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val lvlLabel = AppLevels.byId(s.levelId).label
        val burstBadge = if (!isPreview && prefs.burstCount > 1) {
            val curIdx = (prefs.burstCount - prefs.burstRemaining).coerceIn(1, prefs.burstCount)
            " · $curIdx/${prefs.burstCount}"
        } else ""
        val tagText = when {
            isPreview -> "🏝️ معاينة حية · $lvlLabel"
            isMicroRehearsal -> "🔁 تثبيت سريع · $lvlLabel"
            isNudge -> "⏳ تذكير · $lvlLabel"
            !picked.isFuture -> "Imparo $lvlLabel · اليوم (${picked.remainingInBucket})$burstBadge"
            picked.dayOffset == 1 -> "Imparo $lvlLabel · الغد$burstBadge"
            else -> "Imparo $lvlLabel · +${picked.dayOffset}ي$burstBadge"
        }

        val pillTag = TextView(this).apply {
            text = tagText
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, (fontSp - 4f).coerceAtLeast(10f))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8f), dp(3f), dp(8f), dp(3f))
            background = pillDrawable(accent, dp(12f).toFloat())
        }
        header.addView(pillTag)

        val spacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        }
        header.addView(spacer)

        header.addView(makeIconChip("🔊", textPrimary, dividerColor, fontSp - 2f) {
            ReviewCoordinator.speak(this, prefs, s.italian, levelId = s.levelId, docId = s.id)
            resumeAutoHide(resetFull = true)
        })

        if (!isPreview && prefs.popupEnabled) {
            header.addView(makeIconChip("⚡", textPrimary, dividerColor, fontSp - 2f) {
                openQuickPopupFromIsland()
            })
        }

        header.addView(makeIconChip("▴", textSecondary, dividerColor, fontSp - 2f) {
            pauseAutoHide()
            isExpanded = false
            rebuildContentAndLayout()
            resumeAutoHide(resetFull = false)
        })

        header.addView(makeIconChip("✕", textSecondary, dividerColor, fontSp - 2f) {
            dismissIslandByUser()
        })
        container.addView(header)

        // Main sentence
        val tvMain = TextView(this).apply {
            text = mainPromptText
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSp)
            typeface = Typeface.DEFAULT_BOLD
            setLineSpacing(dp(2f).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (dp(8f) * scale).roundToInt() }
        }
        container.addView(tvMain)

        // Translation / Cloze / Hint
        when {
            showBoth -> {
                val div = View(this).apply {
                    setBackgroundColor(dividerColor)
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1f).coerceAtLeast(1)).apply {
                        topMargin = dp(7f)
                        bottomMargin = dp(6f)
                    }
                }
                container.addView(div)
                container.addView(TextView(this).apply {
                    text = s.arabic
                    setTextColor(textSecondary)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, (fontSp - 1f).coerceAtLeast(11f))
                })
            }
            prefs.clozeMode -> {
                container.addView(TextView(this).apply {
                    text = s.arabic
                    setTextColor(textSecondary)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, (fontSp - 1.5f).coerceAtLeast(11f))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(4f) }
                })
                if (isHintShown) {
                    container.addView(TextView(this).apply {
                        text = "💡 ${NotificationHelper.makeClozeHintText(s.italian, s.id)}"
                        setTextColor(accent)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, (fontSp - 1.5f).coerceAtLeast(11f))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(4f) }
                    })
                }
            }
            isHintShown -> {
                val hintStr = if (prefs.displayMode == 2) NotificationHelper.makeHintText(s.italian) else NotificationHelper.makeHintText(s.arabic)
                container.addView(TextView(this).apply {
                    text = "💡 $hintStr"
                    setTextColor(accent)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, (fontSp - 1.5f).coerceAtLeast(11f))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(4f) }
                })
            }
        }

        // User-Customizable Action Buttons Row
        val keys = (if (showBoth) {
            listOf(prefs.islandPostBtn1, prefs.islandPostBtn2, prefs.islandPostBtn3)
        } else {
            listOf(prefs.islandPreBtn1, prefs.islandPreBtn2, prefs.islandPreBtn3)
        }).filter { it != "none" }

        if (keys.isNotEmpty()) {
            val btnRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = (dp(10f) * scale).roundToInt() }
            }
            keys.forEachIndexed { idx, key ->
                val isLast = idx == keys.lastIndex
                val (bg, fg) = buttonColorsForKey(key, accent, dividerColor, textPrimary)
                val label = NotificationHelper.buttonLabel(key, isStarred = s.isStarred)
                btnRow.addView(makeActionButton(label, bg, fg, fontSp - 2f, isLast) {
                    handleIslandAction(key)
                })
            }
            container.addView(btnRow)
        }

        addCountdownBarIfEnabled(container, accent)
    }

    private fun openQuickPopupFromIsland() {
        cancelAutoHide()
        isShowingRealIsland = false
        removeOverlay()
        val i = Intent(this, QuickReviewActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        startActivity(i)
        stopSelf()
    }

    private fun buttonColorsForKey(key: String, accent: Int, neutralBg: Int, neutralText: Int): Pair<Int, Int> {
        return when (key) {
            "reveal" -> accent to Color.WHITE
            "easy" -> Color.parseColor("#16A34A") to Color.WHITE
            "medium" -> Color.parseColor("#D97706") to Color.WHITE
            "hard" -> Color.parseColor("#E11D48") to Color.WHITE
            "star" -> Color.parseColor("#CA8A04") to Color.WHITE
            "freeze" -> Color.parseColor("#0284C7") to Color.WHITE
            else -> neutralBg to neutralText
        }
    }

    private fun handleIslandAction(key: String) {
        val picked = currentPicked ?: return
        val s = picked.sentence
        when (key) {
            "reveal" -> {
                vibrateLight(14L)
                isRevealed = true
                rebuildContentAndLayout()
                resumeAutoHide(resetFull = true)
                if (!isPreview) {
                    Thread { ReviewCoordinator.revealActive(applicationContext, fromIsland = true) }.start()
                }
            }
            "hint" -> {
                vibrateLight(12L)
                isHintShown = true
                rebuildContentAndLayout()
                resumeAutoHide(resetFull = true)
                if (!isPreview) {
                    Thread { ReviewCoordinator.showHintActive(applicationContext, fromIsland = true) }.start()
                }
            }
            "easy" -> { vibrateForRating("easy"); handleRateClick("easy") }
            "medium" -> { vibrateForRating("medium"); handleRateClick("medium") }
            "hard" -> { vibrateForRating("hard"); handleRateClick("hard") }
            "speak" -> {
                ReviewCoordinator.speak(this, prefs, s.italian, levelId = s.levelId, docId = s.id)
                resumeAutoHide(resetFull = true)
            }
            "snooze" -> {
                vibrateLight(15L)
                if (isPreview) Toast.makeText(this, "معاينة: تأجيل 10 دقائق", Toast.LENGTH_SHORT).show()
                else {
                    cancelAutoHide()
                    isShowingRealIsland = false
                    removeOverlay()
                    ReviewCoordinator.snoozeActive(this, 10)
                    stopSelf()
                }
            }
            "next" -> {
                vibrateLight(15L)
                if (isPreview) Toast.makeText(this, "معاينة: الانتقال للجملة التالية", Toast.LENGTH_SHORT).show()
                else {
                    isClosingOrRating = true
                    cancelAutoHide()
                    // Do NOT call stopSelf() here — ReviewCoordinator will deliver the next sentence into this Island
                    // or call FloatingIslandService.hide(context) if no sentences remain!
                    Thread {
                        ReviewCoordinator.skipActive(applicationContext, preserveBurst = true)
                    }.start()
                }
            }
            "popup" -> {
                if (isPreview) Toast.makeText(this, "معاينة: فتح البطاقة السريعة ⚡", Toast.LENGTH_SHORT).show()
                else openQuickPopupFromIsland()
            }
            "site" -> {
                if (isPreview) {
                    Toast.makeText(this, "معاينة: فتح الموقع 🌐", Toast.LENGTH_SHORT).show()
                } else {
                    val url = if (s.levelId == "a1") prefs.urlA1 else prefs.urlA2
                    if (url.startsWith("http://") || url.startsWith("https://")) {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                    }
                    dismissIslandByUser()
                }
            }
            "star" -> {
                vibrateLight(20L)
                if (isPreview) {
                    val nextStar = !s.isStarred
                    currentPicked = picked.copy(sentence = s.copy(isStarred = nextStar))
                    rebuildContentAndLayout()
                    Toast.makeText(this, if (nextStar) "معاينة: تمييز بنجمة ⭐" else "معاينة: إلغاء النجمة ☆", Toast.LENGTH_SHORT).show()
                } else {
                    Thread {
                        val updated = ReviewCoordinator.toggleStar(applicationContext, picked)
                        mainHandler.post {
                            currentPicked = updated
                            rebuildContentAndLayout()
                            resumeAutoHide(resetFull = true)
                            Toast.makeText(this, if (updated.sentence.isStarred) "تم تمييز الجملة بنجمة ⭐" else "تمت إزالة النجمة ☆", Toast.LENGTH_SHORT).show()
                        }
                    }.start()
                }
            }
            "freeze" -> {
                vibrateLight(25L)
                if (isPreview) Toast.makeText(this, "معاينة: تجميد الجملة ❄️", Toast.LENGTH_SHORT).show()
                else {
                    cancelAutoHide()
                    isShowingRealIsland = false
                    removeOverlay()
                    Thread {
                        ReviewCoordinator.freezeSentence(applicationContext, picked)
                        mainHandler.post {
                            Toast.makeText(this, "تم تجميد الجملة ❄️", Toast.LENGTH_SHORT).show()
                            stopSelf()
                        }
                    }.start()
                }
            }
        }
    }

    private fun triggerLongPressShortcut() {
        val picked = currentPicked ?: return
        vibrateLight(28L)
        when (prefs.islandLongPressAction) {
            0 -> {
                ReviewCoordinator.speak(this, prefs, picked.sentence.italian, forceSlow = true, levelId = picked.sentence.levelId, docId = picked.sentence.id)
                Toast.makeText(this, "🐢 نطق بطيء 0.6x", Toast.LENGTH_SHORT).show()
                resumeAutoHide(resetFull = true)
            }
            1 -> handleIslandAction("popup")
            2 -> handleIslandAction("next")
            3 -> handleIslandAction("star")
        }
    }

    private fun addCountdownBarIfEnabled(container: LinearLayout, accent: Int) {
        if (!prefs.islandShowCountdownBar) return
        if (!isPreview && prefs.islandAutoHideSec <= 0) return
        val bar = View(this).apply {
            background = pillDrawable(applyAlpha(accent, 0.85f), dp(2f).toFloat())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(3f).coerceAtLeast(2)
            ).apply { topMargin = dp(8f) }
        }
        container.addView(bar)
        countdownBarView = bar
    }

    private fun startCountdownBarAnimation(durationMs: Long, startFraction: Float) {
        val bar = countdownBarView ?: return
        bar.animate().cancel()
        val frac = startFraction.coerceIn(0f, 1f)
        bar.scaleX = frac
        if (!isPreview && durationMs > 0L) {
            bar.post {
                bar.pivotX = 0f
                bar.scaleX = frac
                bar.animate()
                    .scaleX(0f)
                    .setDuration(durationMs)
                    .setInterpolator(LinearInterpolator())
                    .start()
            }
        }
    }

    private fun handleRateClick(rating: String) {
        if (isPreview) {
            Toast.makeText(this, "معاينة التقييم ($rating) ✓", Toast.LENGTH_SHORT).show()
            isRevealed = false
            isHintShown = false
            rebuildContentAndLayout()
            return
        }
        val picked = currentPicked ?: return
        isClosingOrRating = true
        cancelAutoHide()
        // Do NOT call stopSelf() here — ReviewCoordinator handles Burst/Flow continuation into this Island
        // or calls FloatingIslandService.hide(context) when the session finishes!
        Thread {
            ReviewCoordinator.performRating(applicationContext, picked, rating, fromPopup = false)
        }.start()
    }

    private fun vibrateLight(ms: Long) {
        if (!prefs.islandHaptics) return
        try {
            @Suppress("DEPRECATION")
            val vib = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(ms)
            }
        } catch (_: Exception) {}
    }

    private fun vibrateForRating(rating: String) {
        if (!prefs.islandHaptics) return
        try {
            @Suppress("DEPRECATION")
            val vib = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val eff = when (rating) {
                    "easy" -> VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE)
                    "medium" -> VibrationEffect.createOneShot(32L, VibrationEffect.DEFAULT_AMPLITUDE)
                    else -> VibrationEffect.createWaveform(longArrayOf(0, 22, 45, 28), -1)
                }
                vib.vibrate(eff)
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(if (rating == "hard") 45L else 20L)
            }
        } catch (_: Exception) {}
    }

    private fun makeIconChip(
        label: String,
        textColor: Int,
        bgColor: Int,
        textSp: Float,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp.coerceAtLeast(11f))
            gravity = Gravity.CENTER
            setPadding(dp(7f), dp(3f), dp(7f), dp(3f))
            background = pillDrawable(bgColor, dp(10f).toFloat())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(5f) }
            setOnClickListener { onClick() }
        }
    }

    private fun makeActionButton(
        label: String,
        bgColor: Int,
        textColor: Int,
        textSp: Float,
        isLast: Boolean,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp.coerceAtLeast(11f))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(5f), dp(7f), dp(5f), dp(7f))
            background = pillDrawable(bgColor, dp(12f).toFloat())
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (!isLast) marginEnd = dp(6f)
            }
            setOnClickListener { onClick() }
        }
    }

    /**
     * Custom root layout that intercepts touch at dispatch level so:
     * - Long-press (550ms) works reliably from ANY area of the Island (expanded or compact pill)
     * - Dragging works reliably even on the compact pill
     * - Swipe-up dismisses cleanly
     * - Child button taps never double-fire after a drag or long-press!
     */
    private inner class IslandRootLayout(context: Context) : LinearLayout(context) {
        private var initialX = 0
        private var initialY = 0
        private var downRawX = 0f
        private var downRawY = 0f
        private var dragging = false
        private var longPressTriggered = false

        private val lpRunnable = Runnable {
            if (!dragging) {
                longPressTriggered = true
                // Cancel any pressed state on child views so release never triggers a stray click
                val cancelEv = MotionEvent.obtain(
                    SystemClock.uptimeMillis(), SystemClock.uptimeMillis(),
                    MotionEvent.ACTION_CANCEL, 0f, 0f, 0
                )
                super.dispatchTouchEvent(cancelEv)
                cancelEv.recycle()
                triggerLongPressShortcut()
            }
        }

        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            val params = windowLayoutParams ?: return super.dispatchTouchEvent(ev)
            when (ev.actionMasked) {
                MotionEvent.ACTION_OUTSIDE -> {
                    if (isExpanded && !isPreview) {
                        pauseAutoHide()
                        isExpanded = false
                        rebuildContentAndLayout()
                        resumeAutoHide(resetFull = false)
                    }
                    return false
                }
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    dragging = false
                    longPressTriggered = false
                    pauseAutoHide()
                    mainHandler.removeCallbacks(lpRunnable)
                    mainHandler.postDelayed(lpRunnable, 550L)
                    super.dispatchTouchEvent(ev)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (longPressTriggered) return true
                    val dx = (ev.rawX - downRawX).roundToInt()
                    val dy = (ev.rawY - downRawY).roundToInt()
                    if (!dragging && (abs(dx) > dp(8f) || abs(dy) > dp(8f))) {
                        dragging = true
                        mainHandler.removeCallbacks(lpRunnable)
                        val cancelEv = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
                        super.dispatchTouchEvent(cancelEv)
                        cancelEv.recycle()
                    }
                    if (dragging && prefs.islandDraggable) {
                        hasUserDragged = true
                        params.x = initialX + dx
                        params.y = (initialY + dy).coerceAtLeast(0)
                        try { wm.updateViewLayout(this, params) } catch (_: Exception) {}
                        return true
                    }
                    return if (dragging) true else super.dispatchTouchEvent(ev)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(lpRunnable)
                    if (longPressTriggered) {
                        longPressTriggered = false
                        return true
                    }
                    val dy = ev.rawY - downRawY
                    if (ev.actionMasked == MotionEvent.ACTION_UP && dy < -dp(42f)) {
                        dismissIslandByUser()
                        return true
                    }
                    if (dragging) {
                        dragging = false
                        resumeAutoHide(resetFull = false)
                        return true
                    }
                    val handled = super.dispatchTouchEvent(ev)
                    if (rootView != null && !isPreview && !isClosingOrRating && countdownStartRealtimeMs == 0L) {
                        resumeAutoHide(resetFull = false)
                    }
                    return handled
                }
            }
            return super.dispatchTouchEvent(ev)
        }
    }

    private fun pauseAutoHide() {
        mainHandler.removeCallbacks(autoHideRunnable)
        countdownBarView?.animate()?.cancel()
        if (!isPreview && countdownStartRealtimeMs > 0L) {
            val elapsed = SystemClock.elapsedRealtime() - countdownStartRealtimeMs
            remainingAutoHideMs = (remainingAutoHideMs - elapsed).coerceAtLeast(500L)
            countdownStartRealtimeMs = 0L
        }
    }

    private fun resumeAutoHide(resetFull: Boolean) {
        mainHandler.removeCallbacks(autoHideRunnable)
        val sec = prefs.islandAutoHideSec
        if (isPreview || sec <= 0) {
            totalAutoHideMs = 0L
            remainingAutoHideMs = 0L
            countdownStartRealtimeMs = 0L
            return
        }
        totalAutoHideMs = sec * 1000L
        if (resetFull || remainingAutoHideMs <= 0L || remainingAutoHideMs > totalAutoHideMs) {
            remainingAutoHideMs = totalAutoHideMs
        }
        countdownStartRealtimeMs = SystemClock.elapsedRealtime()
        mainHandler.postDelayed(autoHideRunnable, remainingAutoHideMs)
        val frac = if (totalAutoHideMs > 0L) remainingAutoHideMs.toFloat() / totalAutoHideMs.toFloat() else 1f
        startCountdownBarAnimation(remainingAutoHideMs, frac)
    }

    private fun cancelAutoHide() {
        mainHandler.removeCallbacks(autoHideRunnable)
        countdownBarView?.animate()?.cancel()
        countdownStartRealtimeMs = 0L
        remainingAutoHideMs = 0L
    }

    private fun removeOverlay() {
        rootView?.let { v ->
            try { wm.removeViewImmediate(v) } catch (_: Exception) {
                try { wm.removeView(v) } catch (_: Exception) {}
            }
        }
        rootView = null
        countdownBarView = null
        windowLayoutParams = null
    }

    private fun pillDrawable(color: Int, radiusPx: Float): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radiusPx
        setColor(color)
    }

    private fun parseColorSafe(hex: String, fallback: String): Int {
        return try { Color.parseColor(hex) } catch (_: Exception) { Color.parseColor(fallback) }
    }

    private fun applyAlpha(color: Int, ratio: Float): Int {
        val a = (255 * ratio.coerceIn(0f, 1f)).roundToInt()
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun blendColors(base: Int, tint: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(base) * inv + Color.red(tint) * ratio).roundToInt()
        val g = (Color.green(base) * inv + Color.green(tint) * ratio).roundToInt()
        val b = (Color.blue(base) * inv + Color.blue(tint) * ratio).roundToInt()
        return Color.rgb(r, g, b)
    }

    private fun dp(value: Float): Int {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).roundToInt()
    }

    private fun dp(value: Int): Int = dp(value.toFloat())
}
