package com.imparo.notifier

import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

class TtsService : Service(), TextToSpeech.OnInitListener {
    companion object {
        const val ACT_STOP = "com.imparo.notifier.TTS_STOP"

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, TtsService::class.java))
            } catch (_: Exception) {}
        }
    }

    private var tts: TextToSpeech? = null
    private var ttsReady: Boolean = false
    private var mediaPlayer: MediaPlayer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioExecutor = Executors.newSingleThreadExecutor()
    private val playGen = AtomicLong(0L)
    private var delayedStepRunnable: Runnable? = null

    private var pendingText: String = ""
    private var pendingLevelId: String = ""
    private var pendingDocId: String = ""
    private var pendingAudioType: String = "sentences"
    private var speechRate: Float = 0.9f
    private var echoMode: Boolean = false
    private var pocketLoop: Boolean = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val gen = playGen.incrementAndGet()
        stopAllPlayback()

        if (intent?.action == ACT_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        pendingText = intent?.getStringExtra("text") ?: ""
        pendingLevelId = intent?.getStringExtra("level_id") ?: ""
        pendingDocId = intent?.getStringExtra("doc_id") ?: ""
        pendingAudioType = intent?.getStringExtra("audio_type") ?: "sentences"
        speechRate = intent?.getFloatExtra("rate", 0.9f) ?: 0.9f
        echoMode = intent?.getBooleanExtra("echo", false) ?: false
        pocketLoop = intent?.getBooleanExtra("pocket_loop", false) ?: false

        if (pendingText.isBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (pendingLevelId.isNotBlank() && pendingDocId.isNotBlank()) {
            val lvl = pendingLevelId
            val docId = pendingDocId
            val type = pendingAudioType
            audioExecutor.execute {
                val mp3 = try {
                    AudioAssetManager.resolveOrFetchMp3(applicationContext, lvl, docId, type)
                } catch (_: Exception) {
                    null
                }
                mainHandler.post {
                    if (playGen.get() != gen) return@post
                    if (mp3 != null) {
                        playMp3Sequence(mp3, gen)
                    } else {
                        startAndroidTtsFallback(gen)
                    }
                }
            }
        } else {
            startAndroidTtsFallback(gen)
        }
        return START_NOT_STICKY
    }

    private fun playMp3Sequence(file: File, gen: Long) {
        when {
            pocketLoop -> {
                playSingleMp3(file, 1.0f, gen) {
                    scheduleStep(3000L, gen) {
                        playSingleMp3(file, 0.72f, gen) {
                            if (playGen.get() == gen) stopSelf()
                        }
                    }
                }
            }
            echoMode -> {
                playSingleMp3(file, 1.0f, gen) {
                    scheduleStep(1100L, gen) {
                        playSingleMp3(file, 0.72f, gen) {
                            if (playGen.get() == gen) stopSelf()
                        }
                    }
                }
            }
            else -> {
                val speed = if (speechRate < 0.8f) 0.72f else 1.0f
                playSingleMp3(file, speed, gen) {
                    if (playGen.get() == gen) stopSelf()
                }
            }
        }
    }

    private fun scheduleStep(delayMs: Long, gen: Long, block: () -> Unit) {
        cancelDelayedStep()
        val r = Runnable {
            if (playGen.get() == gen) block()
        }
        delayedStepRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun cancelDelayedStep() {
        delayedStepRunnable?.let { mainHandler.removeCallbacks(it) }
        delayedStepRunnable = null
    }

    private fun playSingleMp3(file: File, speed: Float, gen: Long, onDone: () -> Unit) {
        releaseMediaPlayer()
        try {
            val mp = MediaPlayer()
            mediaPlayer = mp
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            mp.setDataSource(file.absolutePath)
            mp.setOnCompletionListener {
                releaseMediaPlayer()
                if (playGen.get() == gen) onDone()
            }
            mp.setOnErrorListener { _, what, extra ->
                releaseMediaPlayer()
                DiagnosticEngine.log(applicationContext, "WARN", "TTS", "MediaPlayer error ($what/$extra), falling back to Android TTS")
                if (playGen.get() == gen) startAndroidTtsFallback(gen)
                true
            }
            mp.prepare()
            try {
                if (speed != 1.0f) {
                    val params: PlaybackParams = mp.playbackParams
                    params.speed = speed
                    mp.playbackParams = params
                }
            } catch (_: Exception) {}
            if (playGen.get() != gen) {
                releaseMediaPlayer()
                return
            }
            mp.start()
        } catch (e: Exception) {
            releaseMediaPlayer()
            DiagnosticEngine.log(applicationContext, "WARN", "TTS", "MP3 playback failed: ${e.message}")
            if (playGen.get() == gen) startAndroidTtsFallback(gen)
        }
    }

    private fun releaseMediaPlayer() {
        val mp = mediaPlayer ?: return
        mediaPlayer = null
        try { if (mp.isPlaying) mp.stop() } catch (_: Exception) {}
        try { mp.reset() } catch (_: Exception) {}
        try { mp.release() } catch (_: Exception) {}
    }

    private fun stopAllPlayback() {
        cancelDelayedStep()
        releaseMediaPlayer()
        try { tts?.stop() } catch (_: Exception) {}
    }

    private fun startAndroidTtsFallback(gen: Long) {
        if (playGen.get() != gen) return
        if (tts == null) {
            ttsReady = false
            tts = TextToSpeech(this, this)
        } else if (ttsReady) {
            speakNow()
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            tts?.language = Locale.ITALIAN
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    if (utteranceId == "imparo_tts_echo_1" || utteranceId == "imparo_tts_pocket_pause") {
                        tts?.setSpeechRate(0.6f)
                        tts?.speak(pendingText, TextToSpeech.QUEUE_ADD, null, "imparo_tts_final")
                    } else if (utteranceId == "imparo_tts_final") {
                        stopSelf()
                    }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    DiagnosticEngine.log(applicationContext, "ERROR", "TTS", "Utterance error: $utteranceId")
                    stopSelf()
                }
            })
            if (mediaPlayer == null && pendingText.isNotBlank()) {
                speakNow()
            }
        } else {
            ttsReady = false
            DiagnosticEngine.log(applicationContext, "ERROR", "TTS", "TextToSpeech init failed (status=$status)")
            stopSelf()
        }
    }

    private fun speakNow() {
        when {
            pocketLoop -> {
                tts?.setSpeechRate(0.92f)
                tts?.speak(pendingText, TextToSpeech.QUEUE_FLUSH, null, "imparo_tts_pocket_1")
                tts?.playSilentUtterance(3000L, TextToSpeech.QUEUE_ADD, "imparo_tts_pocket_pause")
            }
            echoMode -> {
                tts?.setSpeechRate(0.92f)
                tts?.speak(pendingText, TextToSpeech.QUEUE_FLUSH, null, "imparo_tts_echo_1")
                tts?.playSilentUtterance(1100L, TextToSpeech.QUEUE_ADD, "imparo_tts_pause")
            }
            else -> {
                tts?.setSpeechRate(speechRate)
                tts?.speak(pendingText, TextToSpeech.QUEUE_FLUSH, null, "imparo_tts_final")
            }
        }
    }

    override fun onDestroy() {
        playGen.incrementAndGet()
        stopAllPlayback()
        try { tts?.shutdown() } catch (_: Exception) {}
        try { audioExecutor.shutdownNow() } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
