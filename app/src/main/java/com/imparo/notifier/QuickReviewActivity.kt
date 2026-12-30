package com.imparo.notifier

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton

class QuickReviewActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private var currentPicked: PickedSentence? = null
    private var isStarredLocal: Boolean = false
    private var revealed: Boolean = false
    private var shownAtMs: Long = 0L
    private var usedHelp: Boolean = false

    private lateinit var tvPopupMeta: TextView
    private lateinit var btnPopupStar: MaterialButton
    private lateinit var btnPopupClose: MaterialButton
    private lateinit var tvPopupPrimary: TextView
    private lateinit var tvPopupWordHint: TextView
    private lateinit var tvPopupHintText: TextView
    private lateinit var boxDictResult: LinearLayout
    private lateinit var tvDictWord: TextView
    private lateinit var tvDictMeaning: TextView
    private lateinit var tvDictExtra: TextView
    private lateinit var btnPopupSpeak: MaterialButton
    private lateinit var btnPopupSlow: MaterialButton
    private lateinit var btnPopupSnooze: MaterialButton
    private lateinit var btnPopupSkip: MaterialButton
    private lateinit var boxRevealRow: LinearLayout
    private lateinit var btnPopupReveal: MaterialButton
    private lateinit var btnPopupHint: MaterialButton
    private lateinit var tvPopupSecondary: TextView
    private lateinit var tvPopupCoach: TextView
    private lateinit var boxPopupRating: LinearLayout
    private lateinit var btnPopupEasy: MaterialButton
    private lateinit var btnPopupMed: MaterialButton
    private lateinit var btnPopupHard: MaterialButton
    private lateinit var btnPopupRehab: MaterialButton
    private lateinit var btnPopupFreeze: MaterialButton
    private lateinit var btnPopupOpenSite: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quick_review)
        prefs = Prefs(this)

        // Never let the Floating Island overlap on top of QuickReviewActivity
        FloatingIslandService.hide(this)

        bindViews()
        loadInitialSentence()
        bindActions()
    }

    override fun onDestroy() {
        TtsService.stop(this)
        super.onDestroy()
    }

    private fun bindViews() {
        findViewById<FrameLayout>(R.id.popupBackdrop).setOnClickListener { finish() }
        tvPopupMeta = findViewById(R.id.tvPopupMeta)
        btnPopupStar = findViewById(R.id.btnPopupStar)
        btnPopupClose = findViewById(R.id.btnPopupClose)
        tvPopupPrimary = findViewById(R.id.tvPopupPrimary)
        tvPopupWordHint = findViewById(R.id.tvPopupWordHint)
        tvPopupHintText = findViewById(R.id.tvPopupHintText)
        boxDictResult = findViewById(R.id.boxDictResult)
        tvDictWord = findViewById(R.id.tvDictWord)
        tvDictMeaning = findViewById(R.id.tvDictMeaning)
        tvDictExtra = findViewById(R.id.tvDictExtra)
        btnPopupSpeak = findViewById(R.id.btnPopupSpeak)
        btnPopupSlow = findViewById(R.id.btnPopupSlow)
        btnPopupSnooze = findViewById(R.id.btnPopupSnooze)
        btnPopupSkip = findViewById(R.id.btnPopupSkip)
        boxRevealRow = findViewById(R.id.boxRevealRow)
        btnPopupReveal = findViewById(R.id.btnPopupReveal)
        btnPopupHint = findViewById(R.id.btnPopupHint)
        tvPopupSecondary = findViewById(R.id.tvPopupSecondary)
        tvPopupCoach = findViewById(R.id.tvPopupCoach)
        boxPopupRating = findViewById(R.id.boxPopupRating)
        btnPopupEasy = findViewById(R.id.btnPopupEasy)
        btnPopupMed = findViewById(R.id.btnPopupMed)
        btnPopupHard = findViewById(R.id.btnPopupHard)
        btnPopupRehab = findViewById(R.id.btnPopupRehab)
        btnPopupFreeze = findViewById(R.id.btnPopupFreeze)
        btnPopupOpenSite = findViewById(R.id.btnPopupOpenSite)
    }

    private fun loadInitialSentence() {
        val activeFull = prefs.loadActiveNotificationFull()
        val picked = if (prefs.hasPendingUnrated && activeFull != null) {
            activeFull.first
        } else {
            activeFull?.first ?: SentencePicker.pickNext(prefs)
        }
        if (picked == null) {
            Toast.makeText(this, "لا توجد جمل مستحقة حالياً — اضغط تحديث السحابة", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        showSentence(picked, initialRevealed = activeFull?.second == true)
    }

    private fun showSentence(picked: PickedSentence, initialRevealed: Boolean = false) {
        currentPicked = picked
        val s = picked.sentence
        isStarredLocal = s.isStarred
        revealed = initialRevealed || (prefs.displayMode == 1)
        shownAtMs = System.currentTimeMillis()
        usedHelp = false

        val lvl = AppLevels.byId(s.levelId).label
        val dayTag = when {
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
        tvPopupMeta.text = "Imparo $lvl · $dayTag (متبقي ${picked.remainingInBucket})$streakTag"
        btnPopupStar.text = if (isStarredLocal) "⭐" else "☆"
        boxDictResult.visibility = View.GONE
        tvPopupHintText.visibility = View.GONE
        tvPopupCoach.visibility = View.GONE
        btnPopupEasy.text = "😎 سهل"
        btnPopupMed.text = "🙂 متوسط"
        btnPopupHard.text = "😰 صعب"

        if (prefs.clozeMode && !revealed) {
            tvPopupPrimary.text = NotificationHelper.makeClozeText(s.italian, s.id)
            tvPopupWordHint.text = "وضع الفراغ: تذكّر الكلمة الناقصة ثم اضغط «كشف»"
            tvPopupWordHint.visibility = View.VISIBLE
            tvPopupHintText.text = s.arabic
            tvPopupHintText.visibility = View.VISIBLE
            setClickableItalian(tvPopupSecondary, s.italian, s.levelId)
        } else if (prefs.displayMode == 2) {
            tvPopupPrimary.text = s.arabic
            tvPopupWordHint.visibility = View.GONE
            setClickableItalian(tvPopupSecondary, s.italian, s.levelId)
        } else {
            setClickableItalian(tvPopupPrimary, s.italian, s.levelId)
            tvPopupWordHint.text = "اضغط على أي كلمة إيطالية لعرض معناها من القاموس 📖"
            tvPopupWordHint.visibility = View.VISIBLE
            tvPopupSecondary.text = s.arabic
        }

        updateRevealUi()
        if (prefs.autoSpeak) {
            ReviewCoordinator.speak(this, prefs, s.italian, levelId = s.levelId, docId = s.id)
        }
    }

    private fun setClickableItalian(tv: TextView, text: String, levelId: String) {
        val sp = SpannableString(text)
        val regex = Regex("[\\p{L}’']+")
        val primaryColor = ContextCompat.getColor(this, R.color.text)
        regex.findAll(text).forEach { match ->
            val word = match.value
            val span = object : ClickableSpan() {
                override fun onClick(widget: View) {
                    usedHelp = true
                    showWordLookup(levelId, word)
                }
                override fun updateDrawState(ds: TextPaint) {
                    ds.color = primaryColor
                    ds.isUnderlineText = false
                }
            }
            sp.setSpan(span, match.range.first, match.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        tv.text = sp
        tv.movementMethod = LinkMovementMethod.getInstance()
    }

    private fun showWordLookup(levelId: String, word: String) {
        val (dict, verb) = SentencePicker.lookupWord(prefs, levelId, word)
        boxDictResult.visibility = View.VISIBLE
        if (dict == null && verb == null) {
            tvDictWord.text = "📖 $word"
            tvDictMeaning.text = "غير موجودة في القاموس المحلي بعد — جرّب «تحديث السحابة»"
            tvDictExtra.visibility = View.GONE
            return
        }
        val titleParts = mutableListOf<String>()
        titleParts.add(dict?.word?.ifBlank { word } ?: word)
        if (!dict?.lemma.isNullOrBlank() && !dict!!.lemma.equals(word, ignoreCase = true)) {
            titleParts.add("(${dict.lemma})")
        }
        if (!dict?.type.isNullOrBlank()) {
            titleParts.add("[${dict!!.type}]")
        }
        tvDictWord.text = "📖 ${titleParts.joinToString(" ")}"
        tvDictMeaning.text = dict?.meaning?.ifBlank { verb?.meaning ?: "" } ?: (verb?.meaning ?: "")

        val extras = mutableListOf<String>()
        if (!dict?.summary.isNullOrBlank()) extras.add(dict!!.summary)
        if (verb != null) {
            if (verb.present.isNotBlank()) extras.add("المضارع: ${verb.present}")
            if (verb.reflexiveInfinitive.isNotBlank()) {
                extras.add("المنعكس: ${verb.reflexiveInfinitive} (${verb.reflexiveMeaning})")
            }
        }
        if (extras.isNotEmpty()) {
            tvDictExtra.text = extras.joinToString("\n")
            tvDictExtra.visibility = View.VISIBLE
        } else {
            tvDictExtra.visibility = View.GONE
        }
    }

    private fun updateRevealUi() {
        if (revealed) {
            boxRevealRow.visibility = View.GONE
            tvPopupSecondary.visibility = View.VISIBLE
            boxPopupRating.visibility = View.VISIBLE
            if (prefs.displayMode == 2 || prefs.clozeMode) {
                tvPopupWordHint.text = "اضغط على أي كلمة إيطالية لعرض معناها من القاموس 📖"
                tvPopupWordHint.visibility = View.VISIBLE
            }
            if (prefs.responseCoachEnabled && prefs.displayMode != 1) {
                val sec = ((System.currentTimeMillis() - shownAtMs) / 1000L).coerceAtLeast(1L)
                val coachMsg = when {
                    usedHelp -> {
                        btnPopupHard.text = "😰 صعب 💡"
                        "📖 استخدمت المساعدة (${sec}ث) — المقترح: صعب أو متوسط"
                    }
                    sec <= 3 -> {
                        btnPopupEasy.text = "😎 سهل 💡"
                        "⚡ استجابة سريعة (${sec}ث) — المقترح: سهل"
                    }
                    sec <= 9 -> {
                        btnPopupMed.text = "🙂 متوسط 💡"
                        "⏱️ استغرقت ${sec}ث — المقترح: متوسط"
                    }
                    else -> {
                        btnPopupHard.text = "😰 صعب 💡"
                        "⏱️ استغرقت ${sec}ث — المقترح: صعب أو متوسط"
                    }
                }
                tvPopupCoach.text = coachMsg
                tvPopupCoach.visibility = View.VISIBLE
            }
        } else {
            boxRevealRow.visibility = View.VISIBLE
            tvPopupSecondary.visibility = View.GONE
            boxPopupRating.visibility = View.GONE
        }
    }

    private fun bindActions() {
        btnPopupClose.setOnClickListener { finish() }

        btnPopupSpeak.setOnClickListener {
            currentPicked?.let { ReviewCoordinator.speak(this, prefs, it.sentence.italian, forceSlow = false, levelId = it.sentence.levelId, docId = it.sentence.id) }
        }

        btnPopupSlow.setOnClickListener {
            currentPicked?.let { ReviewCoordinator.speak(this, prefs, it.sentence.italian, forceSlow = true, levelId = it.sentence.levelId, docId = it.sentence.id) }
        }

        btnPopupSnooze.setOnClickListener {
            ReviewCoordinator.snoozeActive(this, 10)
            Toast.makeText(this, "تم تأجيل الجملة 10 دقائق ⏰", Toast.LENGTH_SHORT).show()
            finish()
        }

        btnPopupHint.setOnClickListener {
            val s = currentPicked?.sentence ?: return@setOnClickListener
            usedHelp = true
            val hintStr = when {
                prefs.clozeMode -> NotificationHelper.makeClozeHintText(s.italian, s.id)
                prefs.displayMode == 2 -> NotificationHelper.makeHintText(s.italian)
                else -> NotificationHelper.makeHintText(s.arabic)
            }
            tvPopupHintText.text = "💡 تلميح: $hintStr"
            tvPopupHintText.visibility = View.VISIBLE
        }

        btnPopupReveal.setOnClickListener {
            revealed = true
            updateRevealUi()
            currentPicked?.let { p ->
                prefs.saveActiveNotification(p, revealed = true, hintShown = usedHelp)
                if (prefs.displayMode == 2 || prefs.autoSpeak) {
                    ReviewCoordinator.speak(this, prefs, p.sentence.italian, levelId = p.sentence.levelId, docId = p.sentence.id)
                }
            }
        }

        btnPopupStar.setOnClickListener {
            val p = currentPicked ?: return@setOnClickListener
            Thread {
                val updated = ReviewCoordinator.toggleStar(applicationContext, p)
                runOnUiThread {
                    currentPicked = updated
                    isStarredLocal = updated.sentence.isStarred
                    btnPopupStar.text = if (isStarredLocal) "⭐" else "☆"
                    Toast.makeText(this, if (isStarredLocal) "تم تمييز الجملة ⭐" else "تم إلغاء التمييز ☆", Toast.LENGTH_SHORT).show()
                }
            }.start()
        }

        btnPopupFreeze.setOnClickListener {
            val p = currentPicked ?: return@setOnClickListener
            Thread {
                ReviewCoordinator.freezeSentence(applicationContext, p)
                runOnUiThread {
                    Toast.makeText(this, "تم تجميد الجملة ❄️", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }.start()
        }

        btnPopupRehab.setOnClickListener {
            val p = currentPicked ?: return@setOnClickListener
            Thread {
                ReviewCoordinator.rehabSentence(applicationContext, p)
                runOnUiThread {
                    Toast.makeText(this, "تم نقل الجملة للتأهيل 🎯", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }.start()
        }

        btnPopupSkip.setOnClickListener {
            TtsService.stop(this)
            prefs.hasPendingUnrated = false
            val next = SentencePicker.pickNext(prefs)
            if (next != null) {
                prefs.markSeenToday("${next.sentence.levelId}:${next.sentence.id}")
                prefs.saveActiveNotification(next, revealed = false, hintShown = false)
                if (prefs.deliveryMode != 1) {
                    NotificationHelper.showSentenceNotification(this, next, revealed = false, forceQuietShade = (prefs.deliveryMode == 2))
                }
                showSentence(next)
            } else {
                ReviewCoordinator.unlockAndResume(this)
                Toast.makeText(this, "لا توجد جمل أخرى حالياً", Toast.LENGTH_SHORT).show()
                finish()
            }
        }

        fun submitRating(rating: String, label: String) {
            val p = currentPicked ?: return
            setRatingButtonsEnabled(false)
            Thread {
                ReviewCoordinator.performRating(applicationContext, p, rating, fromPopup = true)
                runOnUiThread {
                    Toast.makeText(this, "تم التقييم: $label ✓", Toast.LENGTH_SHORT).show()
                    val continueBurst = prefs.burstRemaining > 0
                    if (prefs.flowMode || continueBurst) {
                        if (continueBurst) prefs.burstRemaining = (prefs.burstRemaining - 1).coerceAtLeast(0)
                        val next = SentencePicker.pickNext(prefs)
                        if (next != null) {
                            setRatingButtonsEnabled(true)
                            prefs.markSeenToday("${next.sentence.levelId}:${next.sentence.id}")
                            if (prefs.waitUntilRated) prefs.hasPendingUnrated = true
                            prefs.saveActiveNotification(next, revealed = false, hintShown = false)
                            showSentence(next)
                            return@runOnUiThread
                        }
                    }
                    prefs.burstRemaining = 0
                    finish()
                }
            }.start()
        }

        btnPopupEasy.setOnClickListener { submitRating("easy", "😎 سهل") }
        btnPopupMed.setOnClickListener { submitRating("medium", "🙂 متوسط") }
        btnPopupHard.setOnClickListener { submitRating("hard", "😰 صعب") }

        btnPopupOpenSite.setOnClickListener {
            val p = currentPicked ?: return@setOnClickListener
            val url = if (p.sentence.levelId == "a1") prefs.urlA1 else prefs.urlA2
            if (url.startsWith("http://") || url.startsWith("https://")) {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } else {
                startActivity(Intent(this, MainActivity::class.java))
            }
            finish()
        }
    }

    private fun setRatingButtonsEnabled(enabled: Boolean) {
        btnPopupEasy.isEnabled = enabled
        btnPopupMed.isEnabled = enabled
        btnPopupHard.isEnabled = enabled
    }
}
