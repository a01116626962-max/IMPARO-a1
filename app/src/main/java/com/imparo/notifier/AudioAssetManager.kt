package com.imparo.notifier

import android.content.Context
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object AudioAssetManager {
    private const val AUDIO_CDN_BASE = "https://raw.githubusercontent.com/a01116626962-max/imparo-audio/main"
    private const val MANIFEST_REFRESH_INTERVAL_MS = 6L * 60L * 60L * 1000L // 6 hours
    private const val CONNECT_TIMEOUT_MS = 5000
    private const val READ_TIMEOUT_MS = 7000

    @Volatile
    private var cachedManifest: JSONObject? = null
    @Volatile
    private var lastFetchAttemptMs: Long = 0L

    private fun audioCacheDir(context: Context): File {
        val dir = File(context.cacheDir, "imparo_audio")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun manifestFile(context: Context): File = File(audioCacheDir(context), "audio_manifest.json")

    fun refreshManifestAsync(context: Context, force: Boolean = false) {
        val appCtx = context.applicationContext
        Thread {
            try {
                getOrLoadManifest(appCtx, forceRefresh = force)
            } catch (_: Exception) {}
        }.start()
    }

    @Synchronized
    private fun getOrLoadManifest(context: Context, forceRefresh: Boolean = false): JSONObject? {
        val now = System.currentTimeMillis()
        if (!forceRefresh && cachedManifest != null && (now - lastFetchAttemptMs) < MANIFEST_REFRESH_INTERVAL_MS) {
            return cachedManifest
        }
        if (cachedManifest == null) {
            val f = manifestFile(context)
            if (f.exists() && f.length() > 2L) {
                try {
                    cachedManifest = JSONObject(f.readText(Charsets.UTF_8))
                } catch (_: Exception) {}
            }
        }
        if (!forceRefresh && cachedManifest != null && (now - lastFetchAttemptMs) < MANIFEST_REFRESH_INTERVAL_MS) {
            return cachedManifest
        }
        if (!forceRefresh && (now - lastFetchAttemptMs) < 120_000L) {
            return cachedManifest
        }
        lastFetchAttemptMs = now
        val ts = if (forceRefresh) now else (now / 300_000L)
        val fetched = downloadText("$AUDIO_CDN_BASE/audio_manifest.json?t=$ts")
        if (fetched != null) {
            try {
                val parsed = JSONObject(fetched)
                cachedManifest = parsed
                manifestFile(context).writeText(fetched, Charsets.UTF_8)
            } catch (_: Exception) {}
        }
        return cachedManifest
    }

    /**
     * Resolves a locally cached Gemini 3.8 TTS MP3 or downloads it from jsDelivr CDN.
     * Returns null if not yet generated in manifest or if offline/network fails (so caller falls back to Android TTS).
     */
    fun resolveOrFetchMp3(
        context: Context,
        levelId: String,
        docId: String,
        type: String = "sentences"
    ): File? {
        if (levelId.isBlank() || docId.isBlank()) return null
        val lvl = levelId.lowercase()
        val col = if (type == "dictionary") "dictionary" else "sentences"

        val manifest = getOrLoadManifest(context, forceRefresh = false) ?: return null
        val lvlObj = manifest.optJSONObject(lvl) ?: return null
        val colObj = lvlObj.optJSONObject(col) ?: return null
        val entry = colObj.optJSONObject(docId) ?: return null
        val fileName = entry.optString("file", "").trim()
        val hash = entry.optString("hash", "").trim()
        if (fileName.isBlank()) return null

        val dir = audioCacheDir(context)
        val safeBase = "${lvl}_${col}_${fileName.removeSuffix(".mp3")}"
        val targetName = if (hash.isNotBlank()) "${safeBase}_${hash}.mp3" else "${safeBase}.mp3"
        val targetFile = File(dir, targetName)
        if (targetFile.exists() && targetFile.length() > 100L) {
            return targetFile
        }

        val query = if (hash.isNotBlank()) "?v=${URLEncoder.encode(hash, "UTF-8")}" else ""
        val urlStr = "$AUDIO_CDN_BASE/$lvl/$col/$fileName$query"
        val tmpFile = File(dir, "${targetName}.tmp")
        val ok = downloadBinary(urlStr, tmpFile)
        if (!ok || !tmpFile.exists() || tmpFile.length() < 100L) {
            try { tmpFile.delete() } catch (_: Exception) {}
            return null
        }

        // Remove stale older hash versions of the same item to keep cache clean
        try {
            dir.listFiles()?.forEach { f ->
                if (f.name.startsWith("${safeBase}_") && f.name != targetName && f.name != tmpFile.name) {
                    f.delete()
                }
            }
        } catch (_: Exception) {}

        if (targetFile.exists()) targetFile.delete()
        if (!tmpFile.renameTo(targetFile)) {
            try {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            } catch (_: Exception) {
                return null
            }
        }
        return if (targetFile.exists() && targetFile.length() > 100L) targetFile else null
    }

    private fun downloadText(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                useCaches = false
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else null
        } catch (_: Exception) {
            null
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }

    private fun downloadBinary(urlStr: String, dest: File): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
            }
            if (conn.responseCode !in 200..299) return false
            BufferedInputStream(conn.inputStream).use { input ->
                FileOutputStream(dest).use { out ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                    }
                    out.flush()
                }
            }
            true
        } catch (_: Exception) {
            false
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }
}
