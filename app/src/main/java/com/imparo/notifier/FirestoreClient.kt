package com.imparo.notifier

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object FirestoreClient {

    fun newRevToken(prefix: String = "app"): String {
        val rand = (100..999).random()
        return "${prefix}_${System.currentTimeMillis()}_$rand"
    }

    /**
     * Reads users/{userId}/meta/sync (1 single read).
     * Returns null if document doesn't exist yet (HTTP 404).
     * Throws on network / HTTP 429 / permission errors so caller can handle cooldown.
     */
    fun fetchSyncMeta(cfg: LevelConfig): SyncMeta? {
        val url = "https://firestore.googleapis.com/v1/projects/${cfg.projectId}/databases/(default)/documents/users/${cfg.userId}/meta/sync?key=${cfg.apiKey}"
        return try {
            val doc = httpGetJsonWithRetry(url)
            val f = doc.optJSONObject("fields") ?: return SyncMeta()
            SyncMeta(
                sentencesRev = readString(f, "sentences_rev"),
                dictRev = readString(f, "dict_rev"),
                verbsRev = readString(f, "verbs_rev"),
                lastWriter = readString(f, "last_writer"),
                lastWriteAt = readLong(f, "last_write_at")
            )
        } catch (e: Exception) {
            val msg = e.message ?: ""
            if (msg.startsWith("HTTP 404")) null else throw e
        }
    }

    /**
     * Updates only the specified revision tokens in users/{userId}/meta/sync (1 write; auto-creates doc).
     */
    fun touchSyncMeta(
        cfg: LevelConfig,
        sentencesRev: String? = null,
        dictRev: String? = null,
        verbsRev: String? = null,
        writer: String = "app"
    ): Boolean {
        val fieldsObj = JSONObject()
        val maskKeys = mutableListOf<String>()
        if (sentencesRev != null) {
            fieldsObj.put("sentences_rev", toFsValue(sentencesRev))
            maskKeys.add("sentences_rev")
        }
        if (dictRev != null) {
            fieldsObj.put("dict_rev", toFsValue(dictRev))
            maskKeys.add("dict_rev")
        }
        if (verbsRev != null) {
            fieldsObj.put("verbs_rev", toFsValue(verbsRev))
            maskKeys.add("verbs_rev")
        }
        fieldsObj.put("last_writer", toFsValue(writer))
        fieldsObj.put("last_write_at", toFsValue(System.currentTimeMillis()))
        maskKeys.add("last_writer")
        maskKeys.add("last_write_at")

        val maskParams = maskKeys.joinToString("&") { "updateMask.fieldPaths=${URLEncoder.encode(it, "UTF-8")}" }
        val urlStr = "https://firestore.googleapis.com/v1/projects/${cfg.projectId}/databases/(default)/documents/users/${cfg.userId}/meta/sync?$maskParams&key=${cfg.apiKey}"
        return try {
            httpPatchJson(urlStr, JSONObject().put("fields", fieldsObj))
        } catch (_: Exception) {
            false
        }
    }

    fun fetchSentences(cfg: LevelConfig): List<Sentence> {
        val results = mutableListOf<Sentence>()
        var pageToken: String? = null
        do {
            val base = "https://firestore.googleapis.com/v1/projects/${cfg.projectId}/databases/(default)/documents/users/${cfg.userId}/sentences?pageSize=300&key=${cfg.apiKey}"
            val fullUrl = if (!pageToken.isNullOrEmpty()) "$base&pageToken=${URLEncoder.encode(pageToken, "UTF-8")}" else base
            val root = httpGetJsonWithRetry(fullUrl)
            val docs = root.optJSONArray("documents") ?: JSONArray()
            for (i in 0 until docs.length()) {
                val doc = docs.getJSONObject(i)
                val id = doc.optString("name", "").substringAfterLast("/")
                val f = doc.optJSONObject("fields") ?: continue
                results.add(
                    Sentence(
                        id = id,
                        levelId = cfg.id,
                        italian = readString(f, "italian"),
                        arabic = readString(f, "arabic"),
                        nextReview = readLong(f, "next_review"),
                        easyStreak = readLong(f, "easy_streak").toInt(),
                        mediumStreak = readLong(f, "medium_streak").toInt(),
                        inMistakeBank = readBool(f, "in_mistake_bank"),
                        isFrozen = readBool(f, "is_frozen"),
                        inRehab = readBool(f, "in_rehab"),
                        isStarred = readBool(f, "is_starred"),
                        lastReviewed = readLong(f, "last_reviewed"),
                        createdAt = readLong(f, "created_at"),
                        arNextReview = readLong(f, "ar_next_review"),
                        arEasyStreak = readLong(f, "ar_easy_streak").toInt(),
                        arMediumStreak = readLong(f, "ar_medium_streak").toInt(),
                        arInMistakeBank = readBool(f, "ar_in_mistake_bank"),
                        arInRehab = readBool(f, "ar_in_rehab"),
                        arMultipliedThisCycle = readBool(f, "ar_multiplied_this_cycle")
                    )
                )
            }
            pageToken = root.optString("nextPageToken", "").ifBlank { null }
        } while (pageToken != null)
        return results
    }

    fun fetchDictionary(cfg: LevelConfig): List<DictEntry> {
        val results = mutableListOf<DictEntry>()
        var pageToken: String? = null
        do {
            val base = "https://firestore.googleapis.com/v1/projects/${cfg.projectId}/databases/(default)/documents/users/${cfg.userId}/dictionary?pageSize=300&key=${cfg.apiKey}"
            val fullUrl = if (!pageToken.isNullOrEmpty()) "$base&pageToken=${URLEncoder.encode(pageToken, "UTF-8")}" else base
            val root = httpGetJsonWithRetry(fullUrl)
            val docs = root.optJSONArray("documents") ?: JSONArray()
            for (i in 0 until docs.length()) {
                val doc = docs.getJSONObject(i)
                val key = doc.optString("name", "").substringAfterLast("/")
                val f = doc.optJSONObject("fields") ?: continue
                results.add(
                    DictEntry(
                        key = key,
                        word = readString(f, "word"),
                        lemma = readString(f, "lemma"),
                        type = readString(f, "type"),
                        meaning = readString(f, "meaning"),
                        summary = readString(f, "summary")
                    )
                )
            }
            pageToken = root.optString("nextPageToken", "").ifBlank { null }
        } while (pageToken != null)
        return results
    }

    fun fetchVerbs(cfg: LevelConfig): List<VerbEntry> {
        val results = mutableListOf<VerbEntry>()
        var pageToken: String? = null
        do {
            val base = "https://firestore.googleapis.com/v1/projects/${cfg.projectId}/databases/(default)/documents/users/${cfg.userId}/verbs?pageSize=300&key=${cfg.apiKey}"
            val fullUrl = if (!pageToken.isNullOrEmpty()) "$base&pageToken=${URLEncoder.encode(pageToken, "UTF-8")}" else base
            val root = httpGetJsonWithRetry(fullUrl)
            val docs = root.optJSONArray("documents") ?: JSONArray()
            for (i in 0 until docs.length()) {
                val doc = docs.getJSONObject(i)
                val f = doc.optJSONObject("fields") ?: continue
                results.add(
                    VerbEntry(
                        infinitive = readString(f, "infinitive"),
                        meaning = readString(f, "meaning"),
                        present = readString(f, "present"),
                        reflexiveInfinitive = readString(f, "reflexive_infinitive"),
                        reflexiveMeaning = readString(f, "reflexive_meaning"),
                        presentReflexive = readString(f, "present_reflexive")
                    )
                )
            }
            pageToken = root.optString("nextPageToken", "").ifBlank { null }
        } while (pageToken != null)
        return results
    }

    fun fetchUserStreak(cfg: LevelConfig): Int? {
        return try {
            val docUrl = "https://firestore.googleapis.com/v1/projects/${cfg.projectId}/databases/(default)/documents/users/${cfg.userId}?key=${cfg.apiKey}"
            val doc = httpGetJsonWithRetry(docUrl)
            val f = doc.optJSONObject("fields") ?: return null
            readLong(f, "streak").toInt()
        } catch (_: Exception) { null }
    }

    fun saveProfilesToCloud(cfg: LevelConfig, backupJson: String): Boolean {
        val urlStr = "https://firestore.googleapis.com/v1/projects/${cfg.projectId}/databases/(default)/documents/users/${cfg.userId}?updateMask.fieldPaths=notifier_profiles_json&key=${cfg.apiKey}"
        val fields = JSONObject().put("notifier_profiles_json", toFsValue(backupJson))
        return httpPatchJson(urlStr, JSONObject().put("fields", fields))
    }

    fun loadProfilesFromCloud(cfg: LevelConfig): String? {
        val docUrl = "https://firestore.googleapis.com/v1/projects/${cfg.projectId}/databases/(default)/documents/users/${cfg.userId}?key=${cfg.apiKey}"
        val doc = httpGetJsonWithRetry(docUrl)
        val f = doc.optJSONObject("fields") ?: return null
        val s = readString(f, "notifier_profiles_json")
        return s.ifBlank { null }
    }

    fun setSentenceFlag(cfg: LevelConfig, sentenceId: String, field: String, value: Boolean): Boolean {
        return patchSentence(cfg, sentenceId, mapOf(field to value))
    }

    fun patchSentence(cfg: LevelConfig, sentenceId: String, patch: Map<String, Any?>): Boolean {
        val maskParams = patch.keys.joinToString("&") { "updateMask.fieldPaths=${URLEncoder.encode(it, "UTF-8")}" }
        val urlStr = "https://firestore.googleapis.com/v1/projects/${cfg.projectId}/databases/(default)/documents/users/${cfg.userId}/sentences/$sentenceId?$maskParams&key=${cfg.apiKey}"
        val fieldsObj = JSONObject()
        patch.forEach { (k, v) -> fieldsObj.put(k, toFsValue(v)) }
        return httpPatchJson(urlStr, JSONObject().put("fields", fieldsObj))
    }

    fun diagnoseLevel(cfg: LevelConfig): String {
        val sb = StringBuilder()
        sb.append("━━━ ${cfg.label} (${cfg.projectId}) ━━━\n")
        val tMeta = System.currentTimeMillis()
        try {
            val meta = fetchSyncMeta(cfg)
            val dt = System.currentTimeMillis() - tMeta
            if (meta == null) {
                sb.append("ℹ️ بصمة المزامنة (meta/sync): غير منشأة بعد (${dt}ms) — ستُنشأ تلقائياً مع أول تحديث\n")
            } else {
                sb.append("✅ بصمة المزامنة (meta/sync): متصل (${dt}ms) · آخر كاتب: ${meta.lastWriter.ifBlank { "—" }}\n")
            }
        } catch (e: Exception) {
            val dt = System.currentTimeMillis() - tMeta
            sb.append("❌ بصمة المزامنة (${dt}ms):\n   ${e.message ?: e.javaClass.simpleName}\n")
        }

        val endpoints = listOf(
            "الجمل (sentences)" to "https://firestore.googleapis.com/v1/projects/${cfg.projectId}/databases/(default)/documents/users/${cfg.userId}/sentences?pageSize=2&key=${cfg.apiKey}",
            "القاموس (dictionary)" to "https://firestore.googleapis.com/v1/projects/${cfg.projectId}/databases/(default)/documents/users/${cfg.userId}/dictionary?pageSize=2&key=${cfg.apiKey}",
            "مستند المستخدم" to "https://firestore.googleapis.com/v1/projects/${cfg.projectId}/databases/(default)/documents/users/${cfg.userId}?key=${cfg.apiKey}"
        )
        for ((name, url) in endpoints) {
            val t0 = System.currentTimeMillis()
            try {
                val res = httpGetJson(url)
                val dt = System.currentTimeMillis() - t0
                val docs = res.optJSONArray("documents")?.length()
                val suffix = if (docs != null) " ($docs+ عنصر)" else " (موجود)"
                sb.append("✅ $name: متصل (${dt}ms)$suffix\n")
            } catch (e: Exception) {
                val dt = System.currentTimeMillis() - t0
                sb.append("❌ $name (${dt}ms):\n   ${e.message ?: e.javaClass.simpleName}\n")
            }
        }
        return sb.toString()
    }

    fun recordUserReview(cfg: LevelConfig, rating: String, isAr: Boolean): Int? {
        return try {
            val docUrl = "https://firestore.googleapis.com/v1/projects/${cfg.projectId}/databases/(default)/documents/users/${cfg.userId}?key=${cfg.apiKey}"
            val doc = httpGetJsonWithRetry(docUrl)
            val f = doc.optJSONObject("fields") ?: JSONObject()

            val todayKey = SrsEngine.reviewDayKey()
            val yesterdayKey = SrsEngine.reviewDayKey(System.currentTimeMillis() - 86_400_000L)

            val prevStreak = readLong(f, "streak").toInt()
            val lastDay = readString(f, "last_review_day")
            val prevReviewedDay = readString(f, "reviewed_day_key")
            val prevReviewedToday = if (prevReviewedDay == todayKey) readLong(f, "reviewed_today").toInt() else 0
            val bestStreak = readLong(f, "best_streak").toInt()
            val totalReviews = readLong(f, "total_reviews").toInt()

            val newStreak = when {
                lastDay == todayKey -> prevStreak.coerceAtLeast(1)
                lastDay == yesterdayKey -> prevStreak + 1
                else -> 1
            }
            val newBest = maxOf(bestStreak, newStreak)
            val newReviewedToday = prevReviewedToday + 1
            val newTotal = totalReviews + 1

            val actMap = f.optJSONObject("activity_log")
                ?.optJSONObject("mapValue")
                ?.optJSONObject("fields") ?: JSONObject()
            actMap.put(todayKey, JSONObject().put("stringValue", "done"))

            val statsMap = f.optJSONObject("daily_stats")
                ?.optJSONObject("mapValue")
                ?.optJSONObject("fields") ?: JSONObject()
            val todayStatFields = statsMap.optJSONObject(todayKey)
                ?.optJSONObject("mapValue")
                ?.optJSONObject("fields") ?: JSONObject()

            val curIt = readLong(todayStatFields, "it").toInt() + if (!isAr) 1 else 0
            val curAr = readLong(todayStatFields, "ar").toInt() + if (isAr) 1 else 0
            val curEasy = readLong(todayStatFields, "easy").toInt() + if (rating == "easy") 1 else 0
            val curMed = readLong(todayStatFields, "medium").toInt() + if (rating == "medium") 1 else 0
            val curHard = readLong(todayStatFields, "hard").toInt() + if (rating == "hard") 1 else 0

            val updatedTodayStat = JSONObject().apply {
                put("it", toFsValue(curIt))
                put("ar", toFsValue(curAr))
                put("easy", toFsValue(curEasy))
                put("medium", toFsValue(curMed))
                put("hard", toFsValue(curHard))
            }
            statsMap.put(todayKey, JSONObject().put("mapValue", JSONObject().put("fields", updatedTodayStat)))

            val patchFields = JSONObject().apply {
                put("streak", toFsValue(newStreak))
                put("last_review_day", toFsValue(todayKey))
                put("reviewed_today", toFsValue(newReviewedToday))
                put("reviewed_day_key", toFsValue(todayKey))
                put("best_streak", toFsValue(newBest))
                put("total_reviews", toFsValue(newTotal))
                put("activity_log", JSONObject().put("mapValue", JSONObject().put("fields", actMap)))
                put("daily_stats", JSONObject().put("mapValue", JSONObject().put("fields", statsMap)))
            }

            val keys = listOf("streak", "last_review_day", "reviewed_today", "reviewed_day_key", "best_streak", "total_reviews", "activity_log", "daily_stats")
            val maskParams = keys.joinToString("&") { "updateMask.fieldPaths=$it" }
            val patchUrl = "https://firestore.googleapis.com/v1/projects/${cfg.projectId}/databases/(default)/documents/users/${cfg.userId}?$maskParams&key=${cfg.apiKey}"
            httpPatchJson(patchUrl, JSONObject().put("fields", patchFields))
            newStreak
        } catch (_: Exception) {
            null
        }
    }

    fun isQuotaError(e: Exception): Boolean {
        val msg = e.message ?: ""
        return msg.startsWith("HTTP 429") || msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true)
    }

    private fun toFsValue(v: Any?): JSONObject = JSONObject().apply {
        when (v) {
            is Boolean -> put("booleanValue", v)
            is Int -> put("integerValue", v.toString())
            is Long -> put("integerValue", v.toString())
            is String -> put("stringValue", v)
            null -> put("nullValue", JSONObject.NULL)
            else -> put("stringValue", v.toString())
        }
    }

    private fun httpGetJsonWithRetry(urlStr: String): JSONObject {
        var lastErr: Exception? = null
        for (attempt in 0..1) {
            try {
                return httpGetJson(urlStr)
            } catch (e: Exception) {
                lastErr = e
                val msg = e.message ?: ""
                // Never retry deterministic 4xx client, permission, or HTTP 429 quota errors
                if (msg.startsWith("HTTP 400") || msg.startsWith("HTTP 403") || msg.startsWith("HTTP 404") || msg.startsWith("HTTP 429")) {
                    throw e
                }
                if (attempt == 0) {
                    try { Thread.sleep(700L) } catch (_: Exception) {}
                }
            }
        }
        throw lastErr ?: RuntimeException("Network error")
    }

    private fun httpGetJson(urlStr: String): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 25000
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = if (stream != null) BufferedReader(InputStreamReader(stream)).use { it.readText() } else ""
        conn.disconnect()
        if (code !in 200..299) {
            val detail = parseFirestoreError(body)
            throw RuntimeException("HTTP $code${if (detail.isNotBlank()) " ($detail)" else ""}")
        }
        return JSONObject(body)
    }

    private fun parseFirestoreError(body: String): String {
        if (body.isBlank()) return ""
        return try {
            val err = JSONObject(body).optJSONObject("error") ?: return body.take(90)
            val status = err.optString("status", "")
            val msg = err.optString("message", "")
            listOf(status, msg).filter { it.isNotBlank() }.joinToString(": ").take(110)
        } catch (_: Exception) {
            body.take(90)
        }
    }

    private fun httpPatchJson(urlStr: String, payload: JSONObject): Boolean {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("X-HTTP-Method-Override", "PATCH")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            doOutput = true
            connectTimeout = 15000
            readTimeout = 25000
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
        val code = conn.responseCode
        conn.disconnect()
        return code in 200..299
    }

    private fun readString(f: JSONObject, key: String): String {
        val o = f.optJSONObject(key) ?: return ""
        return o.optString("stringValue", "")
    }

    private fun readBool(f: JSONObject, key: String): Boolean {
        val o = f.optJSONObject(key) ?: return false
        return o.optBoolean("booleanValue", false)
    }

    private fun readLong(f: JSONObject, key: String): Long {
        val o = f.optJSONObject(key) ?: return 0L
        if (o.has("integerValue")) return o.optString("integerValue", "0").toLongOrNull() ?: 0L
        if (o.has("doubleValue")) return o.optDouble("doubleValue", 0.0).toLong()
        return 0L
    }
}
