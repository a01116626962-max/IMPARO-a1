package com.imparo.notifier

import org.json.JSONObject

data class LevelConfig(
    val id: String,
    val label: String,
    val projectId: String,
    val apiKey: String,
    val userId: String
)

object AppLevels {
    val A1 = LevelConfig(
        id = "a1",
        label = "A1",
        projectId = "imparo-53eea",
        apiKey = "AIzaSyA0Ca2fqu7Pw80sKhXVuqaz5h3UIaau_LQ",
        userId = "ahmed_imparo_53eea_x7k9m2p4q8w3_admin"
    )
    val A2 = LevelConfig(
        id = "a2",
        label = "A2",
        projectId = "a222-912ce",
        apiKey = "AIzaSyAViYDMBtjyUz8OrqlYQ2JmLroYNacEsGw",
        userId = "ahmed_imparo_53eea_x7k9m2p4q8w3_admin"
    )
    fun byId(id: String): LevelConfig = if (id == "a1") A1 else A2
}

data class SyncMeta(
    val sentencesRev: String = "",
    val dictRev: String = "",
    val verbsRev: String = "",
    val lastWriter: String = "",
    val lastWriteAt: Long = 0L
)

data class Sentence(
    val id: String,
    val levelId: String,
    val italian: String,
    val arabic: String,
    val nextReview: Long = 0L,
    val easyStreak: Int = 0,
    val mediumStreak: Int = 0,
    val inMistakeBank: Boolean = false,
    val isFrozen: Boolean = false,
    val inRehab: Boolean = false,
    val isStarred: Boolean = false,
    val lastReviewed: Long = 0L,
    val createdAt: Long = 0L,
    val arNextReview: Long = 0L,
    val arEasyStreak: Int = 0,
    val arMediumStreak: Int = 0,
    val arInMistakeBank: Boolean = false,
    val arInRehab: Boolean = false,
    val arMultipliedThisCycle: Boolean = false
) {
    fun applyPatchLocally(patch: Map<String, Any?>): Sentence {
        return copy(
            nextReview = (patch["next_review"] as? Number)?.toLong() ?: nextReview,
            easyStreak = (patch["easy_streak"] as? Number)?.toInt() ?: easyStreak,
            mediumStreak = (patch["medium_streak"] as? Number)?.toInt() ?: mediumStreak,
            inMistakeBank = (patch["in_mistake_bank"] as? Boolean) ?: inMistakeBank,
            isFrozen = (patch["is_frozen"] as? Boolean) ?: isFrozen,
            inRehab = (patch["in_rehab"] as? Boolean) ?: inRehab,
            isStarred = (patch["is_starred"] as? Boolean) ?: isStarred,
            lastReviewed = (patch["last_reviewed"] as? Number)?.toLong() ?: lastReviewed,
            arNextReview = (patch["ar_next_review"] as? Number)?.toLong() ?: arNextReview,
            arEasyStreak = (patch["ar_easy_streak"] as? Number)?.toInt() ?: arEasyStreak,
            arMediumStreak = (patch["ar_medium_streak"] as? Number)?.toInt() ?: arMediumStreak,
            arInMistakeBank = (patch["ar_in_mistake_bank"] as? Boolean) ?: arInMistakeBank,
            arInRehab = (patch["ar_in_rehab"] as? Boolean) ?: arInRehab,
            arMultipliedThisCycle = (patch["ar_multiplied_this_cycle"] as? Boolean) ?: arMultipliedThisCycle
        )
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("levelId", levelId)
        put("italian", italian)
        put("arabic", arabic)
        put("nextReview", nextReview)
        put("easyStreak", easyStreak)
        put("mediumStreak", mediumStreak)
        put("inMistakeBank", inMistakeBank)
        put("isFrozen", isFrozen)
        put("inRehab", inRehab)
        put("isStarred", isStarred)
        put("lastReviewed", lastReviewed)
        put("createdAt", createdAt)
        put("arNextReview", arNextReview)
        put("arEasyStreak", arEasyStreak)
        put("arMediumStreak", arMediumStreak)
        put("arInMistakeBank", arInMistakeBank)
        put("arInRehab", arInRehab)
        put("arMultipliedThisCycle", arMultipliedThisCycle)
    }

    fun toRevertPatch(): Map<String, Any?> = mapOf(
        "next_review" to nextReview,
        "easy_streak" to easyStreak,
        "medium_streak" to mediumStreak,
        "in_mistake_bank" to inMistakeBank,
        "last_reviewed" to lastReviewed,
        "ar_next_review" to arNextReview,
        "ar_easy_streak" to arEasyStreak,
        "ar_medium_streak" to arMediumStreak,
        "ar_in_mistake_bank" to arInMistakeBank,
        "ar_multiplied_this_cycle" to arMultipliedThisCycle
    )

    companion object {
        fun fromJson(o: JSONObject): Sentence = Sentence(
            id = o.optString("id"),
            levelId = o.optString("levelId", "a2"),
            italian = o.optString("italian"),
            arabic = o.optString("arabic"),
            nextReview = o.optLong("nextReview", 0L),
            easyStreak = o.optInt("easyStreak", 0),
            mediumStreak = o.optInt("mediumStreak", 0),
            inMistakeBank = o.optBoolean("inMistakeBank", false),
            isFrozen = o.optBoolean("isFrozen", false),
            inRehab = o.optBoolean("inRehab", false),
            isStarred = o.optBoolean("isStarred", false),
            lastReviewed = o.optLong("lastReviewed", 0L),
            createdAt = o.optLong("createdAt", 0L),
            arNextReview = o.optLong("arNextReview", 0L),
            arEasyStreak = o.optInt("arEasyStreak", 0),
            arMediumStreak = o.optInt("arMediumStreak", 0),
            arInMistakeBank = o.optBoolean("arInMistakeBank", false),
            arInRehab = o.optBoolean("arInRehab", false),
            arMultipliedThisCycle = o.optBoolean("arMultipliedThisCycle", false)
        )
    }
}

data class PickedSentence(
    val sentence: Sentence,
    val isFuture: Boolean,
    val dayOffset: Int,
    val remainingInBucket: Int,
    val isArabicReview: Boolean
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("sentence", sentence.toJson())
        put("isFuture", isFuture)
        put("dayOffset", dayOffset)
        put("remainingInBucket", remainingInBucket)
        put("isArabicReview", isArabicReview)
    }

    companion object {
        fun fromJson(o: JSONObject): PickedSentence = PickedSentence(
            sentence = Sentence.fromJson(o.getJSONObject("sentence")),
            isFuture = o.optBoolean("isFuture", false),
            dayOffset = o.optInt("dayOffset", 0),
            remainingInBucket = o.optInt("remainingInBucket", 0),
            isArabicReview = o.optBoolean("isArabicReview", false)
        )
    }
}

data class DictEntry(
    val key: String,
    val word: String,
    val lemma: String,
    val type: String,
    val meaning: String,
    val summary: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("key", key)
        put("word", word)
        put("lemma", lemma)
        put("type", type)
        put("meaning", meaning)
        put("summary", summary)
    }

    companion object {
        fun fromJson(o: JSONObject): DictEntry = DictEntry(
            key = o.optString("key"),
            word = o.optString("word"),
            lemma = o.optString("lemma"),
            type = o.optString("type"),
            meaning = o.optString("meaning"),
            summary = o.optString("summary")
        )
    }
}

data class VerbEntry(
    val infinitive: String,
    val meaning: String,
    val present: String,
    val reflexiveInfinitive: String,
    val reflexiveMeaning: String,
    val presentReflexive: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("infinitive", infinitive)
        put("meaning", meaning)
        put("present", present)
        put("reflexiveInfinitive", reflexiveInfinitive)
        put("reflexiveMeaning", reflexiveMeaning)
        put("presentReflexive", presentReflexive)
    }

    companion object {
        fun fromJson(o: JSONObject): VerbEntry = VerbEntry(
            infinitive = o.optString("infinitive"),
            meaning = o.optString("meaning"),
            present = o.optString("present"),
            reflexiveInfinitive = o.optString("reflexiveInfinitive"),
            reflexiveMeaning = o.optString("reflexiveMeaning"),
            presentReflexive = o.optString("presentReflexive")
        )
    }
}

data class HistoryEntry(
    val timestamp: Long,
    val levelId: String,
    val italian: String,
    val arabic: String,
    val action: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("timestamp", timestamp)
        put("levelId", levelId)
        put("italian", italian)
        put("arabic", arabic)
        put("action", action)
    }

    companion object {
        fun fromJson(o: JSONObject): HistoryEntry = HistoryEntry(
            timestamp = o.optLong("timestamp", 0L),
            levelId = o.optString("levelId", "a2"),
            italian = o.optString("italian", ""),
            arabic = o.optString("arabic", ""),
            action = o.optString("action", "")
        )
    }
}

data class UndoSnapshot(
    val picked: PickedSentence,
    val rating: String,
    val savedAtMs: Long
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("picked", picked.toJson())
        put("rating", rating)
        put("savedAtMs", savedAtMs)
    }

    companion object {
        fun fromJson(o: JSONObject): UndoSnapshot = UndoSnapshot(
            picked = PickedSentence.fromJson(o.getJSONObject("picked")),
            rating = o.optString("rating", ""),
            savedAtMs = o.optLong("savedAtMs", 0L)
        )
    }
}
