package com.imparo.notifier

import java.text.Normalizer

data class SyncLevelOutcome(
    val ok: Boolean,
    val skippedBySentinel: Boolean = false,
    val skippedByCooldown: Boolean = false,
    val error: String? = null
)

object SentencePicker {

    private val ACCENT_SENSITIVE_BASE = setOf("e", "da", "la", "si", "ne", "se", "te", "di", "li")
    private const val QUOTA_COOLDOWN_MS = 20 * 60 * 1000L
    private const val DICT_SAFETY_MAX_AGE_MS = 72 * 3600 * 1000L

    /**
     * Smart Sync using users/{userId}/meta/sync (Sync Sentinel):
     * - Automatic sync (force = false): 1 read to check meta/sync. If sentences_rev matches our local rev
     *   and local cache is non-empty, skips downloading all sentences (0 extra reads!).
     * - Manual sync (force = true): always refreshes sentences, but only refreshes dictionary/verbs
     *   when dict_rev/verbs_rev changed, cache is empty, or >72h old.
     * - HTTP 429 shield: immediately sets 20-minute cooldown so we never hammer an exhausted quota.
     */
    fun syncLevelSmart(prefs: Prefs, lvl: LevelConfig, force: Boolean): SyncLevelOutcome {
        val now = System.currentTimeMillis()
        if (!force && now < prefs.getQuotaCooldownUntil(lvl.id)) {
            return SyncLevelOutcome(ok = true, skippedByCooldown = true)
        }

        val cachedSentences = prefs.loadCachedSentences(lvl.id)
        val cachedDict = prefs.loadCachedDictionary(lvl.id)
        val cachedVerbs = prefs.loadCachedVerbs(lvl.id)

        val remoteMeta: SyncMeta? = try {
            FirestoreClient.fetchSyncMeta(lvl)
        } catch (e: Exception) {
            if (FirestoreClient.isQuotaError(e)) {
                prefs.setQuotaCooldownUntil(lvl.id, now + QUOTA_COOLDOWN_MS)
            }
            return SyncLevelOutcome(ok = false, error = e.message?.take(55) ?: e.javaClass.simpleName)
        }

        val localSentRev = prefs.getLocalSentencesRev(lvl.id)
        val localDictRev = prefs.getLocalDictRev(lvl.id)
        val localVerbsRev = prefs.getLocalVerbsRev(lvl.id)

        val needSentences = force ||
            cachedSentences.isEmpty() ||
            remoteMeta == null ||
            remoteMeta.sentencesRev.isBlank() ||
            remoteMeta.sentencesRev != localSentRev

        val needDict = prefs.popupEnabled && (
            cachedDict.isEmpty() ||
                (remoteMeta != null && remoteMeta.dictRev.isNotBlank() && remoteMeta.dictRev != localDictRev) ||
                (force && prefs.getDictAgeMs(lvl.id) > DICT_SAFETY_MAX_AGE_MS)
            )

        val needVerbs = prefs.popupEnabled && (
            cachedVerbs.isEmpty() ||
                (remoteMeta != null && remoteMeta.verbsRev.isNotBlank() && remoteMeta.verbsRev != localVerbsRev) ||
                (force && prefs.getDictAgeMs(lvl.id) > DICT_SAFETY_MAX_AGE_MS)
            )

        if (!needSentences && !needDict && !needVerbs) {
            return SyncLevelOutcome(ok = true, skippedBySentinel = true)
        }

        var newSentRev: String? = null
        var newDictRev: String? = null
        var newVerbsRev: String? = null

        if (needSentences) {
            try {
                val fresh = FirestoreClient.fetchSentences(lvl)
                if (fresh.isNotEmpty() || cachedSentences.isEmpty()) {
                    prefs.saveCachedSentences(lvl.id, fresh)
                }
                val r = remoteMeta?.sentencesRev?.ifBlank { null }
                if (r != null) {
                    prefs.setLocalSentencesRev(lvl.id, r)
                } else {
                    val created = FirestoreClient.newRevToken("app")
                    prefs.setLocalSentencesRev(lvl.id, created)
                    newSentRev = created
                }
            } catch (e: Exception) {
                if (FirestoreClient.isQuotaError(e)) {
                    prefs.setQuotaCooldownUntil(lvl.id, now + QUOTA_COOLDOWN_MS)
                }
                return SyncLevelOutcome(ok = false, error = e.message?.take(55) ?: e.javaClass.simpleName)
            }
        }

        if (needDict) {
            try {
                val freshDict = FirestoreClient.fetchDictionary(lvl)
                if (freshDict.isNotEmpty() || cachedDict.isEmpty()) {
                    prefs.saveCachedDictionary(lvl.id, freshDict)
                }
                val r = remoteMeta?.dictRev?.ifBlank { null }
                if (r != null) {
                    prefs.setLocalDictRev(lvl.id, r)
                } else {
                    val created = FirestoreClient.newRevToken("app")
                    prefs.setLocalDictRev(lvl.id, created)
                    newDictRev = created
                }
            } catch (e: Exception) {
                if (FirestoreClient.isQuotaError(e)) {
                    prefs.setQuotaCooldownUntil(lvl.id, now + QUOTA_COOLDOWN_MS)
                    return SyncLevelOutcome(ok = false, error = "قاموس ${lvl.label}: HTTP 429")
                }
            }
        }

        if (needVerbs) {
            try {
                val freshVerbs = FirestoreClient.fetchVerbs(lvl)
                if (freshVerbs.isNotEmpty() || cachedVerbs.isEmpty()) {
                    prefs.saveCachedVerbs(lvl.id, freshVerbs)
                }
                val r = remoteMeta?.verbsRev?.ifBlank { null }
                if (r != null) {
                    prefs.setLocalVerbsRev(lvl.id, r)
                } else {
                    val created = FirestoreClient.newRevToken("app")
                    prefs.setLocalVerbsRev(lvl.id, created)
                    newVerbsRev = created
                }
            } catch (e: Exception) {
                if (FirestoreClient.isQuotaError(e)) {
                    prefs.setQuotaCooldownUntil(lvl.id, now + QUOTA_COOLDOWN_MS)
                }
            }
        }

        if (newSentRev != null || newDictRev != null || newVerbsRev != null) {
            FirestoreClient.touchSyncMeta(
                cfg = lvl,
                sentencesRev = newSentRev,
                dictRev = newDictRev,
                verbsRev = newVerbsRev,
                writer = "app"
            )
        }

        return SyncLevelOutcome(ok = true, skippedBySentinel = false)
    }

    fun syncIfNeeded(prefs: Prefs, force: Boolean = false) {
        val levels = when (prefs.levelSource) {
            0 -> listOf(AppLevels.A2)
            1 -> listOf(AppLevels.A1)
            else -> listOf(AppLevels.A1, AppLevels.A2)
        }
        for (lvl in levels) {
            // Only check sentinel at most once every 3 minutes in background unless forced
            if (!force && prefs.getCacheAgeMs(lvl.id) < 3 * 60 * 1000L && prefs.loadCachedSentences(lvl.id).isNotEmpty()) {
                continue
            }
            syncLevelSmart(prefs, lvl, force = force)
        }
    }

    fun exactKey(raw: String): String {
        val cleaned = raw.trim().lowercase().replace(Regex("^[^\\p{L}']+"), "").replace(Regex("[^\\p{L}']+$"), "")
        if (cleaned.isEmpty()) return ""
        val stripped = Normalizer.normalize(cleaned, Normalizer.Form.NFD).replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return if (ACCENT_SENSITIVE_BASE.contains(stripped)) cleaned else stripped
    }

    fun lookupWord(prefs: Prefs, levelId: String, rawWord: String): Pair<DictEntry?, VerbEntry?> {
        val key = exactKey(rawWord)
        if (key.isEmpty()) return null to null

        val primaryDict = prefs.loadCachedDictionary(levelId)
        val otherLvl = if (levelId == "a1") "a2" else "a1"
        val secondaryDict = prefs.loadCachedDictionary(otherLvl)

        fun findIn(list: List<DictEntry>): DictEntry? {
            return list.firstOrNull { it.key.equals(key, ignoreCase = true) }
                ?: list.firstOrNull { exactKey(it.word) == key }
                ?: if (key.contains("'")) {
                    val afterApos = key.substringAfter("'")
                    list.firstOrNull { it.key.equals(afterApos, ignoreCase = true) || exactKey(it.word) == afterApos }
                } else null
        }

        val dict = findIn(primaryDict) ?: findIn(secondaryDict)
        val verbs = prefs.loadCachedVerbs(levelId) + prefs.loadCachedVerbs(otherLvl)
        val targetLemma = (dict?.lemma?.ifBlank { null } ?: key).lowercase()
        val verb = verbs.firstOrNull {
            it.infinitive.equals(targetLemma, ignoreCase = true) ||
                it.reflexiveInfinitive.equals(targetLemma, ignoreCase = true)
        }
        return dict to verb
    }

    private fun applyLengthFilter(pool: List<Sentence>, lengthFilter: Int): List<Sentence> {
        if (lengthFilter == 0 || pool.isEmpty()) return pool
        val filtered = pool.filter { s ->
            val words = s.italian.trim().split(Regex("\\s+")).count { it.isNotBlank() }
            when (lengthFilter) {
                1 -> words <= 6
                2 -> words in 7..12
                3 -> words >= 13
                else -> true
            }
        }
        return filtered.ifEmpty { pool }
    }

    fun pickNext(prefs: Prefs): PickedSentence? {
        val now = System.currentTimeMillis()
        val seen = if (prefs.noRepeatSameDay) prefs.getSeenToday() else emptySet()
        val a1 = prefs.loadCachedSentences("a1")
        val a2 = prefs.loadCachedSentences("a2")

        if (prefs.listFilter == 6) {
            return pickSmartMix(prefs, a1, a2, seen, now)
        }

        val isAr = prefs.listFilter == 1 || prefs.listFilter == 5

        fun filterToday(list: List<Sentence>): List<Sentence> = when (prefs.listFilter) {
            0 -> list.filter { SrsEngine.isDueIt(it, now) }
            1 -> list.filter { SrsEngine.isDueAr(it, now) }
            2 -> list.filter { it.inMistakeBank && !it.isFrozen && !it.inRehab }
            3 -> list.filter { it.isStarred && !it.isFrozen }
            4 -> list.filter { it.inRehab && !it.isFrozen }
            5 -> list.filter { it.arInRehab && !it.isFrozen }
            else -> list.filter { !it.isFrozen }
        }

        fun pickFromPool(rawPool: List<Sentence>, isFuture: Boolean, dayOffset: Int): PickedSentence? {
            if (rawPool.isEmpty()) return null
            val pool = applyLengthFilter(rawPool, prefs.lengthFilter)
            val unseen = pool.filter { !seen.contains("${it.levelId}:${it.id}") }
            val candidates = if (unseen.isNotEmpty()) unseen else pool
            val chosen = when (prefs.orderMode) {
                1 -> candidates.minByOrNull { if (isAr) it.arNextReview else it.nextReview }
                2 -> candidates.maxByOrNull { it.createdAt }
                else -> candidates.random()
            } ?: return null
            return PickedSentence(chosen, isFuture, dayOffset, rawPool.size, isAr)
        }

        val todayPool: List<Sentence> = when (prefs.levelSource) {
            0 -> filterToday(a2)
            1 -> filterToday(a1)
            2 -> {
                val p1 = filterToday(a1)
                val p2 = filterToday(a2)
                if (p1.isNotEmpty() && p2.isNotEmpty()) {
                    val useA1 = !prefs.lastAlternateToggle
                    prefs.lastAlternateToggle = useA1
                    if (useA1) p1 else p2
                } else if (p1.isNotEmpty()) p1 else p2
            }
            3 -> filterToday(a1).ifEmpty { filterToday(a2) }
            4 -> filterToday(a2).ifEmpty { filterToday(a1) }
            else -> filterToday(a2)
        }

        pickFromPool(todayPool, isFuture = false, dayOffset = 0)?.let { return it }

        val maxOffset = when (prefs.lookaheadMode) {
            1 -> 1
            2 -> 2
            3 -> 7
            else -> 0
        }
        if (maxOffset > 0 && (prefs.listFilter == 0 || prefs.listFilter == 1)) {
            val allSource = when (prefs.levelSource) {
                0 -> a2
                1 -> a1
                3 -> a1 + a2
                4 -> a2 + a1
                else -> a1 + a2
            }
            for (offset in 1..maxOffset) {
                val futurePool = allSource.filter {
                    if (isAr) SrsEngine.isFutureDayAr(it, offset, now)
                    else SrsEngine.isFutureDayIt(it, offset, now)
                }
                pickFromPool(futurePool, isFuture = true, dayOffset = offset)?.let { return it }
            }
        }
        return null
    }

    private fun pickSmartMix(
        prefs: Prefs,
        a1: List<Sentence>,
        a2: List<Sentence>,
        seen: Set<String>,
        now: Long
    ): PickedSentence? {
        val source = when (prefs.levelSource) {
            0 -> a2
            1 -> a1
            else -> a1 + a2
        }
        val dueIt = source.filter { SrsEngine.isDueIt(it, now) }
        val dueAr = source.filter { SrsEngine.isDueAr(it, now) }
        val mistakes = source.filter { it.inMistakeBank && !it.isFrozen && !it.inRehab }

        val buckets = mutableListOf<Pair<List<Sentence>, Boolean>>()
        if (dueIt.isNotEmpty()) buckets.add(dueIt to false)
        if (dueAr.isNotEmpty()) buckets.add(dueAr to true)
        if (mistakes.isNotEmpty()) buckets.add(mistakes to false)

        if (buckets.isNotEmpty()) {
            val (rawPool, isAr) = buckets.random()
            val pool = applyLengthFilter(rawPool, prefs.lengthFilter)
            val unseen = pool.filter { !seen.contains("${it.levelId}:${it.id}") }
            val candidates = if (unseen.isNotEmpty()) unseen else pool
            val chosen = candidates.random()
            return PickedSentence(chosen, false, 0, dueIt.size + dueAr.size + mistakes.size, isAr)
        }
        return null
    }
}
