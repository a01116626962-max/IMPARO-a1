package com.imparo.notifier

import java.util.Calendar

object SrsEngine {
    const val REVIEW_HOUR = 10

    fun startOfReviewDay(nowMs: Long = System.currentTimeMillis()): Calendar {
        val c = Calendar.getInstance().apply { timeInMillis = nowMs }
        if (c.get(Calendar.HOUR_OF_DAY) < REVIEW_HOUR) {
            c.add(Calendar.DAY_OF_YEAR, -1)
        }
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c
    }

    fun reviewDayKey(nowMs: Long = System.currentTimeMillis()): String {
        val c = startOfReviewDay(nowMs)
        return "%04d-%02d-%02d".format(
            c.get(Calendar.YEAR),
            c.get(Calendar.MONTH) + 1,
            c.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun scheduleIn(daysAhead: Int, baseMs: Long = System.currentTimeMillis()): Long {
        val c = startOfReviewDay(baseMs)
        c.add(Calendar.DAY_OF_YEAR, daysAhead)
        c.set(Calendar.HOUR_OF_DAY, REVIEW_HOUR)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun itDaysForStreak(streak: Int): Int = when {
        streak <= 4 -> 7
        streak == 5 -> 30
        streak < 16 -> 60
        streak < 32 -> 120
        streak < 64 -> 240
        else -> 365
    }

    fun arDaysForStreak(streak: Int): Int = when {
        streak <= 4 -> 7
        streak == 5 -> 60
        streak == 6 -> 120
        streak == 7 -> 240
        else -> 365
    }

    fun isDueIt(s: Sentence, now: Long = System.currentTimeMillis()): Boolean {
        if (s.isFrozen || s.inMistakeBank || s.inRehab) return false
        return s.nextReview <= now
    }

    fun isArabicEligible(s: Sentence): Boolean {
        if (s.isFrozen || s.inMistakeBank || s.inRehab) return false
        return s.easyStreak >= 4
    }

    fun isCaptive(s: Sentence, now: Long = System.currentTimeMillis()): Boolean {
        return isArabicEligible(s) && s.nextReview <= now
    }

    fun isDueAr(s: Sentence, now: Long = System.currentTimeMillis()): Boolean {
        return isArabicEligible(s) && !isCaptive(s, now) && !s.arInMistakeBank && !s.arInRehab && s.arNextReview <= now
    }

    fun isFutureDayIt(s: Sentence, offsetDays: Int, now: Long = System.currentTimeMillis()): Boolean {
        if (s.isFrozen || s.inMistakeBank || s.inRehab) return false
        val start = startOfReviewDay(now).apply { add(Calendar.DAY_OF_YEAR, offsetDays) }
        val end = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        return s.nextReview in start.timeInMillis until end.timeInMillis
    }

    fun isFutureDayAr(s: Sentence, offsetDays: Int, now: Long = System.currentTimeMillis()): Boolean {
        if (!isArabicEligible(s) || s.arInMistakeBank || s.arInRehab || isCaptive(s, now)) return false
        val start = startOfReviewDay(now).apply { add(Calendar.DAY_OF_YEAR, offsetDays) }
        val end = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        return s.arNextReview in start.timeInMillis until end.timeInMillis
    }

    fun buildRatingPatch(s: Sentence, rating: String, isAr: Boolean, now: Long = System.currentTimeMillis()): Map<String, Any?> {
        return if (!isAr) {
            when (rating) {
                "easy" -> {
                    val streak = if (s.easyStreak >= 5) s.easyStreak else s.easyStreak + 1
                    mapOf(
                        "next_review" to scheduleIn(itDaysForStreak(streak), now),
                        "easy_streak" to streak,
                        "medium_streak" to 0,
                        "in_mistake_bank" to false,
                        "last_reviewed" to now,
                        "ar_multiplied_this_cycle" to false
                    )
                }
                "medium" -> mapOf(
                    "next_review" to scheduleIn(2, now),
                    "medium_streak" to minOf(s.mediumStreak + 1, 4),
                    "easy_streak" to 0,
                    "in_mistake_bank" to false,
                    "last_reviewed" to now,
                    "ar_easy_streak" to 0,
                    "ar_medium_streak" to 0,
                    "ar_in_mistake_bank" to false,
                    "ar_multiplied_this_cycle" to false,
                    "ar_next_review" to 0L
                )
                else -> mapOf(
                    "next_review" to scheduleIn(1, now),
                    "easy_streak" to 0,
                    "medium_streak" to 0,
                    "in_mistake_bank" to true,
                    "last_reviewed" to now,
                    "ar_easy_streak" to 0,
                    "ar_medium_streak" to 0,
                    "ar_in_mistake_bank" to false,
                    "ar_multiplied_this_cycle" to false,
                    "ar_next_review" to 0L
                )
            }
        } else {
            when (rating) {
                "easy" -> {
                    val streak = s.arEasyStreak + 1
                    val m = mutableMapOf<String, Any?>(
                        "ar_next_review" to scheduleIn(arDaysForStreak(streak), now),
                        "ar_easy_streak" to streak,
                        "ar_medium_streak" to 0,
                        "ar_in_mistake_bank" to false,
                        "ar_last_reviewed" to now
                    )
                    if (!s.arMultipliedThisCycle) {
                        val curIt = if (s.easyStreak > 0) s.easyStreak else 4
                        val newIt = minOf(curIt * 2, 64)
                        val base = if (s.lastReviewed > 0) s.lastReviewed else now
                        m["easy_streak"] = newIt
                        m["next_review"] = scheduleIn(itDaysForStreak(newIt), base)
                        m["ar_multiplied_this_cycle"] = true
                    }
                    m
                }
                "medium" -> mapOf(
                    "ar_next_review" to scheduleIn(2, now),
                    "ar_medium_streak" to minOf(s.arMediumStreak + 1, 4),
                    "ar_easy_streak" to 0,
                    "ar_in_mistake_bank" to false,
                    "ar_last_reviewed" to now
                )
                else -> mapOf(
                    "ar_next_review" to scheduleIn(1, now),
                    "ar_easy_streak" to 0,
                    "ar_medium_streak" to 0,
                    "ar_in_mistake_bank" to true,
                    "ar_last_reviewed" to now
                )
            }
        }
    }
}
