package com.imparo.notifier

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("imparo_notifier_prefs", Context.MODE_PRIVATE)

    companion object {
        const val SCHEMA_VERSION = 4
    }

    var enabled: Boolean
        get() = sp.getBoolean("enabled", false)
        set(v) = sp.edit().putBoolean("enabled", v).apply()

    // --- App Theme (v3.5): 0 = Light, 1 = Dark, 2 = AMOLED Pure Black ---
    var appThemeMode: Int
        get() = sp.getInt("app_theme_mode", 0).coerceIn(0, 2)
        set(v) = sp.edit().putInt("app_theme_mode", v.coerceIn(0, 2)).apply()

    // --- Intervals & Timing ---
    var todayIntervalMin: Int
        get() = sp.getInt("today_interval", 15).coerceAtLeast(1)
        set(v) = sp.edit().putInt("today_interval", v.coerceAtLeast(1)).apply()

    var futureIntervalMin: Int
        get() = sp.getInt("future_interval", 60).coerceAtLeast(1)
        set(v) = sp.edit().putInt("future_interval", v.coerceAtLeast(1)).apply()

    var splitDaySchedule: Boolean
        get() = sp.getBoolean("split_day_schedule", false)
        set(v) = sp.edit().putBoolean("split_day_schedule", v).apply()

    var morningIntervalMin: Int
        get() = sp.getInt("morning_interval", 15).coerceAtLeast(1)
        set(v) = sp.edit().putInt("morning_interval", v.coerceAtLeast(1)).apply()

    var eveningIntervalMin: Int
        get() = sp.getInt("evening_interval", 45).coerceAtLeast(1)
        set(v) = sp.edit().putInt("evening_interval", v.coerceAtLeast(1)).apply()

    var weekendScheduleEnabled: Boolean
        get() = sp.getBoolean("weekend_schedule_enabled", false)
        set(v) = sp.edit().putBoolean("weekend_schedule_enabled", v).apply()

    var weekendIntervalMin: Int
        get() = sp.getInt("weekend_interval", 45).coerceAtLeast(1)
        set(v) = sp.edit().putInt("weekend_interval", v.coerceAtLeast(1)).apply()

    var quietEnabled: Boolean
        get() = sp.getBoolean("quiet_enabled", true)
        set(v) = sp.edit().putBoolean("quiet_enabled", v).apply()

    var quietStartHour: Int
        get() = sp.getInt("quiet_start", 23).coerceIn(0, 23)
        set(v) = sp.edit().putInt("quiet_start", v.coerceIn(0, 23)).apply()

    var quietEndHour: Int
        get() = sp.getInt("quiet_end", 10).coerceIn(0, 23)
        set(v) = sp.edit().putInt("quiet_end", v.coerceIn(0, 23)).apply()

    var pauseUntilMs: Long
        get() = sp.getLong("pause_until", 0L)
        set(v) = sp.edit().putLong("pause_until", v).apply()

    // --- Queue Lock (Wait Until Rated) ---
    var waitUntilRated: Boolean
        get() = sp.getBoolean("wait_until_rated", true)
        set(v) = sp.edit().putBoolean("wait_until_rated", v).apply()

    var unlockOnDismiss: Boolean
        get() = sp.getBoolean("unlock_on_dismiss", false)
        set(v) = sp.edit().putBoolean("unlock_on_dismiss", v).apply()

    var nudgeEnabled: Boolean
        get() = sp.getBoolean("nudge_enabled", false)
        set(v) = sp.edit().putBoolean("nudge_enabled", v).apply()

    var nudgeMinutes: Int
        get() = sp.getInt("nudge_minutes", 30).coerceAtLeast(5)
        set(v) = sp.edit().putInt("nudge_minutes", v.coerceAtLeast(5)).apply()

    var hasPendingUnrated: Boolean
        get() = sp.getBoolean("has_pending_unrated", false)
        set(v) = sp.edit().putBoolean("has_pending_unrated", v).apply()

    var pendingSentAtMs: Long
        get() = sp.getLong("pending_sent_at", 0L)
        set(v) = sp.edit().putLong("pending_sent_at", v).apply()

    // --- Floating Dynamic Island Pro (v3.0 + v3.5) ---
    // 0: Standard notification only, 1: Floating Island only, 2: Floating Island + Quiet Shade notification
    var deliveryMode: Int
        get() = sp.getInt("delivery_mode", 0).coerceIn(0, 2)
        set(v) = sp.edit().putInt("delivery_mode", v.coerceIn(0, 2)).apply()

    var islandScalePct: Int
        get() = sp.getInt("island_scale_pct", 100).coerceIn(75, 130)
        set(v) = sp.edit().putInt("island_scale_pct", v.coerceIn(75, 130)).apply()

    var islandFontSp: Int
        get() = sp.getInt("island_font_sp", 15).coerceIn(12, 20)
        set(v) = sp.edit().putInt("island_font_sp", v.coerceIn(12, 20)).apply()

    var islandTopPortraitDp: Int
        get() = sp.getInt("island_top_portrait_dp", 10).coerceIn(0, 120)
        set(v) = sp.edit().putInt("island_top_portrait_dp", v.coerceIn(0, 120)).apply()

    var islandTopLandscapeDp: Int
        get() = sp.getInt("island_top_landscape_dp", 6).coerceIn(0, 80)
        set(v) = sp.edit().putInt("island_top_landscape_dp", v.coerceIn(0, 80)).apply()

    var islandOpacityPct: Int
        get() = sp.getInt("island_opacity_pct", 96).coerceIn(70, 100)
        set(v) = sp.edit().putInt("island_opacity_pct", v.coerceIn(70, 100)).apply()

    var islandCornerDp: Int
        get() = sp.getInt("island_corner_dp", 26).coerceIn(12, 34)
        set(v) = sp.edit().putInt("island_corner_dp", v.coerceIn(12, 34)).apply()

    // 0: OLED Pure Dark, 1: Frosted Slate, 2: Accent Dark Tint, 3: Pearl Light
    var islandBgStyle: Int
        get() = sp.getInt("island_bg_style", 0).coerceIn(0, 3)
        set(v) = sp.edit().putInt("island_bg_style", v.coerceIn(0, 3)).apply()

    var islandAccentHex: String
        get() = sp.getString("island_accent_hex", "#2D7A68") ?: "#2D7A68"
        set(v) = sp.edit().putString("island_accent_hex", v).apply()

    var islandAutoHideSec: Int
        get() = sp.getInt("island_auto_hide_sec", 25).coerceIn(0, 120)
        set(v) = sp.edit().putInt("island_auto_hide_sec", v.coerceIn(0, 120)).apply()

    // 0: Auto-Compact pill in landscape, 1: Normal in landscape, 2: Quiet notification only in landscape
    var islandLandscapeBehavior: Int
        get() = sp.getInt("island_landscape_behavior", 0).coerceIn(0, 2)
        set(v) = sp.edit().putInt("island_landscape_behavior", v.coerceIn(0, 2)).apply()

    var islandDraggable: Boolean
        get() = sp.getBoolean("island_draggable", true)
        set(v) = sp.edit().putBoolean("island_draggable", v).apply()

    // New v3.5 Island Pro controls
    var islandStartCompact: Boolean
        get() = sp.getBoolean("island_start_compact", false)
        set(v) = sp.edit().putBoolean("island_start_compact", v).apply()

    var islandShowCountdownBar: Boolean
        get() = sp.getBoolean("island_show_countdown_bar", true)
        set(v) = sp.edit().putBoolean("island_show_countdown_bar", v).apply()

    // 0: Spring Pop, 1: Slide Down, 2: Smooth Fade
    var islandAnimStyle: Int
        get() = sp.getInt("island_anim_style", 0).coerceIn(0, 2)
        set(v) = sp.edit().putInt("island_anim_style", v.coerceIn(0, 2)).apply()

    var islandHaptics: Boolean
        get() = sp.getBoolean("island_haptics", true)
        set(v) = sp.edit().putBoolean("island_haptics", v).apply()

    // 0: Slow TTS 0.6x, 1: Open Quick Popup, 2: Next Sentence, 3: Star Sentence
    var islandLongPressAction: Int
        get() = sp.getInt("island_long_press_action", 0).coerceIn(0, 3)
        set(v) = sp.edit().putInt("island_long_press_action", v.coerceIn(0, 3)).apply()

    var islandPreBtn1: String
        get() = sp.getString("island_pre_btn_1", "reveal") ?: "reveal"
        set(v) = sp.edit().putString("island_pre_btn_1", v).apply()

    var islandPreBtn2: String
        get() = sp.getString("island_pre_btn_2", "hint") ?: "hint"
        set(v) = sp.edit().putString("island_pre_btn_2", v).apply()

    var islandPreBtn3: String
        get() = sp.getString("island_pre_btn_3", "snooze") ?: "snooze"
        set(v) = sp.edit().putString("island_pre_btn_3", v).apply()

    var islandPostBtn1: String
        get() = sp.getString("island_post_btn_1", "easy") ?: "easy"
        set(v) = sp.edit().putString("island_post_btn_1", v).apply()

    var islandPostBtn2: String
        get() = sp.getString("island_post_btn_2", "medium") ?: "medium"
        set(v) = sp.edit().putString("island_post_btn_2", v).apply()

    var islandPostBtn3: String
        get() = sp.getString("island_post_btn_3", "hard") ?: "hard"
        set(v) = sp.edit().putString("island_post_btn_3", v).apply()

    // --- Context-Aware, Cognitive & Deep Focus (v2.5 + v3.5) ---
    var screenUnlockOnly: Boolean
        get() = sp.getBoolean("screen_unlock_only", false)
        set(v) = sp.edit().putBoolean("screen_unlock_only", v).apply()

    var waitingForUnlock: Boolean
        get() = sp.getBoolean("waiting_for_unlock", false)
        set(v) = sp.edit().putBoolean("waiting_for_unlock", v).apply()

    var audioAwareDefer: Boolean
        get() = sp.getBoolean("audio_aware_defer", true)
        set(v) = sp.edit().putBoolean("audio_aware_defer", v).apply()

    var clozeMode: Boolean
        get() = sp.getBoolean("cloze_mode", false)
        set(v) = sp.edit().putBoolean("cloze_mode", v).apply()

    var responseCoachEnabled: Boolean
        get() = sp.getBoolean("response_coach_enabled", true)
        set(v) = sp.edit().putBoolean("response_coach_enabled", v).apply()

    var microRehearsalEnabled: Boolean
        get() = sp.getBoolean("micro_rehearsal_enabled", true)
        set(v) = sp.edit().putBoolean("micro_rehearsal_enabled", v).apply()

    var echoTtsEnabled: Boolean
        get() = sp.getBoolean("echo_tts_enabled", false)
        set(v) = sp.edit().putBoolean("echo_tts_enabled", v).apply()

    var pocketAudioLoop: Boolean
        get() = sp.getBoolean("pocket_audio_loop", false)
        set(v) = sp.edit().putBoolean("pocket_audio_loop", v).apply()

    // Mini-Burst Mode: 1, 2, or 3 consecutive sentences per delivery
    var burstCount: Int
        get() = sp.getInt("burst_count", 1).coerceIn(1, 3)
        set(v) = sp.edit().putInt("burst_count", v.coerceIn(1, 3)).apply()

    var burstRemaining: Int
        get() = sp.getInt("burst_remaining", 0).coerceAtLeast(0)
        set(v) = sp.edit().putInt("burst_remaining", v.coerceAtLeast(0)).apply()

    // Auto-Profile Scheduler by time of day
    var autoProfileScheduleEnabled: Boolean
        get() = sp.getBoolean("auto_profile_schedule_enabled", false)
        set(v) = sp.edit().putBoolean("auto_profile_schedule_enabled", v).apply()

    var profile1StartHour: Int
        get() = sp.getInt("profile1_start_hour", 8).coerceIn(0, 23)
        set(v) = sp.edit().putInt("profile1_start_hour", v.coerceIn(0, 23)).apply()

    var profile2StartHour: Int
        get() = sp.getInt("profile2_start_hour", 16).coerceIn(0, 23)
        set(v) = sp.edit().putInt("profile2_start_hour", v.coerceIn(0, 23)).apply()

    var profile3StartHour: Int
        get() = sp.getInt("profile3_start_hour", 22).coerceIn(0, 23)
        set(v) = sp.edit().putInt("profile3_start_hour", v.coerceIn(0, 23)).apply()

    // --- Notification Designer ---
    var notifColorHex: String
        get() = sp.getString("notif_color_hex", "#2D7A68") ?: "#2D7A68"
        set(v) = sp.edit().putString("notif_color_hex", v).apply()

    var notifColorized: Boolean
        get() = sp.getBoolean("notif_colorized", false)
        set(v) = sp.edit().putBoolean("notif_colorized", v).apply()

    var headsUpEnabled: Boolean
        get() = sp.getBoolean("heads_up_enabled", true)
        set(v) = sp.edit().putBoolean("heads_up_enabled", v).apply()

    var showProgressBar: Boolean
        get() = sp.getBoolean("show_progress_bar", true)
        set(v) = sp.edit().putBoolean("show_progress_bar", v).apply()

    var preBtn1: String
        get() = sp.getString("pre_btn_1", "reveal") ?: "reveal"
        set(v) = sp.edit().putString("pre_btn_1", v).apply()

    var preBtn2: String
        get() = sp.getString("pre_btn_2", "hint") ?: "hint"
        set(v) = sp.edit().putString("pre_btn_2", v).apply()

    var preBtn3: String
        get() = sp.getString("pre_btn_3", "snooze") ?: "snooze"
        set(v) = sp.edit().putString("pre_btn_3", v).apply()

    var postBtn1: String
        get() = sp.getString("post_btn_1", "easy") ?: "easy"
        set(v) = sp.edit().putString("post_btn_1", v).apply()

    var postBtn2: String
        get() = sp.getString("post_btn_2", "medium") ?: "medium"
        set(v) = sp.edit().putString("post_btn_2", v).apply()

    var postBtn3: String
        get() = sp.getString("post_btn_3", "hard") ?: "hard"
        set(v) = sp.edit().putString("post_btn_3", v).apply()

    // --- Content Source & Filters ---
    var levelSource: Int
        get() = sp.getInt("level_source", 0)
        set(v) = sp.edit().putInt("level_source", v).apply()

    var listFilter: Int
        get() = sp.getInt("list_filter", 0)
        set(v) = sp.edit().putInt("list_filter", v).apply()

    // 0: All lengths, 1: Short (<=6 words), 2: Medium (7-12 words), 3: Long (>=13 words)
    var lengthFilter: Int
        get() = sp.getInt("length_filter", 0).coerceIn(0, 3)
        set(v) = sp.edit().putInt("length_filter", v.coerceIn(0, 3)).apply()

    var lookaheadMode: Int
        get() = sp.getInt("lookahead_mode", 1)
        set(v) = sp.edit().putInt("lookahead_mode", v).apply()

    var orderMode: Int
        get() = sp.getInt("order_mode", 0)
        set(v) = sp.edit().putInt("order_mode", v).apply()

    var noRepeatSameDay: Boolean
        get() = sp.getBoolean("no_repeat", true)
        set(v) = sp.edit().putBoolean("no_repeat", v).apply()

    // --- Smart Features ---
    var syncUserStats: Boolean
        get() = sp.getBoolean("sync_user_stats", true)
        set(v) = sp.edit().putBoolean("sync_user_stats", v).apply()

    var undoEnabled: Boolean
        get() = sp.getBoolean("undo_enabled", true)
        set(v) = sp.edit().putBoolean("undo_enabled", v).apply()

    var flowMode: Boolean
        get() = sp.getBoolean("flow_mode", false)
        set(v) = sp.edit().putBoolean("flow_mode", v).apply()

    var popupEnabled: Boolean
        get() = sp.getBoolean("popup_enabled", true)
        set(v) = sp.edit().putBoolean("popup_enabled", v).apply()

    var morningSummaryEnabled: Boolean
        get() = sp.getBoolean("morning_summary_enabled", true)
        set(v) = sp.edit().putBoolean("morning_summary_enabled", v).apply()

    var streakSaverEnabled: Boolean
        get() = sp.getBoolean("streak_saver_enabled", true)
        set(v) = sp.edit().putBoolean("streak_saver_enabled", v).apply()

    var dailyCapEnabled: Boolean
        get() = sp.getBoolean("daily_cap_enabled", false)
        set(v) = sp.edit().putBoolean("daily_cap_enabled", v).apply()

    var dailyCapCount: Int
        get() = sp.getInt("daily_cap_count", 20).coerceAtLeast(1)
        set(v) = sp.edit().putInt("daily_cap_count", v.coerceAtLeast(1)).apply()

    var watchdogEnabled: Boolean
        get() = sp.getBoolean("watchdog_enabled", true)
        set(v) = sp.edit().putBoolean("watchdog_enabled", v).apply()

    var foregroundGuardEnabled: Boolean
        get() = sp.getBoolean("foreground_guard_enabled", false)
        set(v) = sp.edit().putBoolean("foreground_guard_enabled", v).apply()

    var autoSaveEnabled: Boolean
        get() = sp.getBoolean("auto_save_enabled", true)
        set(v) = sp.edit().putBoolean("auto_save_enabled", v).apply()

    // --- Notification Display & Controls ---
    var displayMode: Int
        get() = sp.getInt("display_mode", 0)
        set(v) = sp.edit().putInt("display_mode", v).apply()

    var alertStyle: Int
        get() = sp.getInt("alert_style", 0)
        set(v) = sp.edit().putInt("alert_style", v).apply()

    var tapAction: Int
        get() = sp.getInt("tap_action", 0)
        set(v) = sp.edit().putInt("tap_action", v).apply()

    var ongoing: Boolean
        get() = sp.getBoolean("ongoing", false)
        set(v) = sp.edit().putBoolean("ongoing", v).apply()

    var showMeta: Boolean
        get() = sp.getBoolean("show_meta", true)
        set(v) = sp.edit().putBoolean("show_meta", v).apply()

    var autoSpeak: Boolean
        get() = sp.getBoolean("auto_speak", false)
        set(v) = sp.edit().putBoolean("auto_speak", v).apply()

    var slowSpeech: Boolean
        get() = sp.getBoolean("slow_speech", false)
        set(v) = sp.edit().putBoolean("slow_speech", v).apply()

    var urlA1: String
        get() = sp.getString("url_a1", "") ?: ""
        set(v) = sp.edit().putString("url_a1", v.trim()).apply()

    var urlA2: String
        get() = sp.getString("url_a2", "") ?: ""
        set(v) = sp.edit().putString("url_a2", v.trim()).apply()

    // --- Cloud Sync Status ---
    var lastSyncAtMs: Long
        get() = sp.getLong("last_sync_at_ms", 0L)
        set(v) = sp.edit().putLong("last_sync_at_ms", v).apply()

    var lastSyncSummary: String
        get() = sp.getString("last_sync_summary", "لم تتم المزامنة بعد") ?: "لم تتم المزامنة بعد"
        set(v) = sp.edit().putString("last_sync_summary", v).apply()

    // 0: unknown, 1: full ok, 2: partial ok, 3: failed
    var lastSyncState: Int
        get() = sp.getInt("last_sync_state", 0)
        set(v) = sp.edit().putInt("last_sync_state", v).apply()

    // --- 3 Customizable User Profiles + Versioned Forward-Compatible Backup ---
    var activeProfileSlot: Int
        get() = sp.getInt("active_profile_slot", 0).coerceIn(0, 2)
        set(v) = sp.edit().putInt("active_profile_slot", v.coerceIn(0, 2)).apply()

    fun getProfileName(slot: Int): String {
        val def = when (slot) {
            0 -> "الوضع 1"
            1 -> "الوضع 2"
            else -> "الوضع 3"
        }
        return sp.getString("profile_name_$slot", def)?.ifBlank { def } ?: def
    }

    fun setProfileName(slot: Int, name: String) {
        val clean = name.trim().take(20)
        if (clean.isNotEmpty()) sp.edit().putString("profile_name_$slot", clean).apply()
    }

    fun applyScheduledProfileIfNeeded(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!autoProfileScheduleEnabled) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val schedule = listOf(0 to profile1StartHour, 1 to profile2StartHour, 2 to profile3StartHour)
            .sortedBy { it.second }
        val targetSlot = schedule.lastOrNull { it.second <= hour }?.first ?: schedule.last().first
        if (targetSlot != activeProfileSlot) {
            switchProfileSlot(targetSlot)
            return true
        }
        return false
    }

    fun snapshotCurrentSettings(): JSONObject = JSONObject().apply {
        put("appThemeMode", appThemeMode)
        put("todayIntervalMin", todayIntervalMin)
        put("futureIntervalMin", futureIntervalMin)
        put("splitDaySchedule", splitDaySchedule)
        put("morningIntervalMin", morningIntervalMin)
        put("eveningIntervalMin", eveningIntervalMin)
        put("weekendScheduleEnabled", weekendScheduleEnabled)
        put("weekendIntervalMin", weekendIntervalMin)
        put("quietEnabled", quietEnabled)
        put("quietStartHour", quietStartHour)
        put("quietEndHour", quietEndHour)
        put("waitUntilRated", waitUntilRated)
        put("unlockOnDismiss", unlockOnDismiss)
        put("nudgeEnabled", nudgeEnabled)
        put("nudgeMinutes", nudgeMinutes)
        put("deliveryMode", deliveryMode)
        put("islandScalePct", islandScalePct)
        put("islandFontSp", islandFontSp)
        put("islandTopPortraitDp", islandTopPortraitDp)
        put("islandTopLandscapeDp", islandTopLandscapeDp)
        put("islandOpacityPct", islandOpacityPct)
        put("islandCornerDp", islandCornerDp)
        put("islandBgStyle", islandBgStyle)
        put("islandAccentHex", islandAccentHex)
        put("islandAutoHideSec", islandAutoHideSec)
        put("islandLandscapeBehavior", islandLandscapeBehavior)
        put("islandDraggable", islandDraggable)
        put("islandStartCompact", islandStartCompact)
        put("islandShowCountdownBar", islandShowCountdownBar)
        put("islandAnimStyle", islandAnimStyle)
        put("islandHaptics", islandHaptics)
        put("islandLongPressAction", islandLongPressAction)
        put("islandPreBtn1", islandPreBtn1)
        put("islandPreBtn2", islandPreBtn2)
        put("islandPreBtn3", islandPreBtn3)
        put("islandPostBtn1", islandPostBtn1)
        put("islandPostBtn2", islandPostBtn2)
        put("islandPostBtn3", islandPostBtn3)
        put("screenUnlockOnly", screenUnlockOnly)
        put("audioAwareDefer", audioAwareDefer)
        put("clozeMode", clozeMode)
        put("responseCoachEnabled", responseCoachEnabled)
        put("microRehearsalEnabled", microRehearsalEnabled)
        put("echoTtsEnabled", echoTtsEnabled)
        put("pocketAudioLoop", pocketAudioLoop)
        put("burstCount", burstCount)
        put("autoProfileScheduleEnabled", autoProfileScheduleEnabled)
        put("profile1StartHour", profile1StartHour)
        put("profile2StartHour", profile2StartHour)
        put("profile3StartHour", profile3StartHour)
        put("notifColorHex", notifColorHex)
        put("notifColorized", notifColorized)
        put("headsUpEnabled", headsUpEnabled)
        put("showProgressBar", showProgressBar)
        put("preBtn1", preBtn1)
        put("preBtn2", preBtn2)
        put("preBtn3", preBtn3)
        put("postBtn1", postBtn1)
        put("postBtn2", postBtn2)
        put("postBtn3", postBtn3)
        put("levelSource", levelSource)
        put("listFilter", listFilter)
        put("lengthFilter", lengthFilter)
        put("lookaheadMode", lookaheadMode)
        put("orderMode", orderMode)
        put("noRepeatSameDay", noRepeatSameDay)
        put("syncUserStats", syncUserStats)
        put("undoEnabled", undoEnabled)
        put("flowMode", flowMode)
        put("popupEnabled", popupEnabled)
        put("morningSummaryEnabled", morningSummaryEnabled)
        put("streakSaverEnabled", streakSaverEnabled)
        put("dailyCapEnabled", dailyCapEnabled)
        put("dailyCapCount", dailyCapCount)
        put("watchdogEnabled", watchdogEnabled)
        put("foregroundGuardEnabled", foregroundGuardEnabled)
        put("autoSaveEnabled", autoSaveEnabled)
        put("displayMode", displayMode)
        put("alertStyle", alertStyle)
        put("tapAction", tapAction)
        put("ongoing", ongoing)
        put("showMeta", showMeta)
        put("autoSpeak", autoSpeak)
        put("slowSpeech", slowSpeech)
        put("urlA1", urlA1)
        put("urlA2", urlA2)
    }

    /**
     * Forward & backward compatible merge:
     * Only applies keys present in [o]; any newly added keys in future app versions keep their defaults,
     * and any unknown keys from newer versions are safely ignored.
     */
    fun applySettingsSnapshot(o: JSONObject) {
        if (o.has("appThemeMode")) appThemeMode = o.optInt("appThemeMode", appThemeMode)
        if (o.has("todayIntervalMin")) todayIntervalMin = o.optInt("todayIntervalMin", todayIntervalMin)
        if (o.has("futureIntervalMin")) futureIntervalMin = o.optInt("futureIntervalMin", futureIntervalMin)
        if (o.has("splitDaySchedule")) splitDaySchedule = o.optBoolean("splitDaySchedule", splitDaySchedule)
        if (o.has("morningIntervalMin")) morningIntervalMin = o.optInt("morningIntervalMin", morningIntervalMin)
        if (o.has("eveningIntervalMin")) eveningIntervalMin = o.optInt("eveningIntervalMin", eveningIntervalMin)
        if (o.has("weekendScheduleEnabled")) weekendScheduleEnabled = o.optBoolean("weekendScheduleEnabled", weekendScheduleEnabled)
        if (o.has("weekendIntervalMin")) weekendIntervalMin = o.optInt("weekendIntervalMin", weekendIntervalMin)
        if (o.has("quietEnabled")) quietEnabled = o.optBoolean("quietEnabled", quietEnabled)
        if (o.has("quietStartHour")) quietStartHour = o.optInt("quietStartHour", quietStartHour)
        if (o.has("quietEndHour")) quietEndHour = o.optInt("quietEndHour", quietEndHour)
        if (o.has("waitUntilRated")) waitUntilRated = o.optBoolean("waitUntilRated", waitUntilRated)
        if (o.has("unlockOnDismiss")) unlockOnDismiss = o.optBoolean("unlockOnDismiss", unlockOnDismiss)
        if (o.has("nudgeEnabled")) nudgeEnabled = o.optBoolean("nudgeEnabled", nudgeEnabled)
        if (o.has("nudgeMinutes")) nudgeMinutes = o.optInt("nudgeMinutes", nudgeMinutes)
        if (o.has("deliveryMode")) deliveryMode = o.optInt("deliveryMode", deliveryMode)
        if (o.has("islandScalePct")) islandScalePct = o.optInt("islandScalePct", islandScalePct)
        if (o.has("islandFontSp")) islandFontSp = o.optInt("islandFontSp", islandFontSp)
        if (o.has("islandTopPortraitDp")) islandTopPortraitDp = o.optInt("islandTopPortraitDp", islandTopPortraitDp)
        if (o.has("islandTopLandscapeDp")) islandTopLandscapeDp = o.optInt("islandTopLandscapeDp", islandTopLandscapeDp)
        if (o.has("islandOpacityPct")) islandOpacityPct = o.optInt("islandOpacityPct", islandOpacityPct)
        if (o.has("islandCornerDp")) islandCornerDp = o.optInt("islandCornerDp", islandCornerDp)
        if (o.has("islandBgStyle")) islandBgStyle = o.optInt("islandBgStyle", islandBgStyle)
        if (o.has("islandAccentHex")) islandAccentHex = o.optString("islandAccentHex", islandAccentHex)
        if (o.has("islandAutoHideSec")) islandAutoHideSec = o.optInt("islandAutoHideSec", islandAutoHideSec)
        if (o.has("islandLandscapeBehavior")) islandLandscapeBehavior = o.optInt("islandLandscapeBehavior", islandLandscapeBehavior)
        if (o.has("islandDraggable")) islandDraggable = o.optBoolean("islandDraggable", islandDraggable)
        if (o.has("islandStartCompact")) islandStartCompact = o.optBoolean("islandStartCompact", islandStartCompact)
        if (o.has("islandShowCountdownBar")) islandShowCountdownBar = o.optBoolean("islandShowCountdownBar", islandShowCountdownBar)
        if (o.has("islandAnimStyle")) islandAnimStyle = o.optInt("islandAnimStyle", islandAnimStyle)
        if (o.has("islandHaptics")) islandHaptics = o.optBoolean("islandHaptics", islandHaptics)
        if (o.has("islandLongPressAction")) islandLongPressAction = o.optInt("islandLongPressAction", islandLongPressAction)
        if (o.has("islandPreBtn1")) islandPreBtn1 = o.optString("islandPreBtn1", islandPreBtn1)
        if (o.has("islandPreBtn2")) islandPreBtn2 = o.optString("islandPreBtn2", islandPreBtn2)
        if (o.has("islandPreBtn3")) islandPreBtn3 = o.optString("islandPreBtn3", islandPreBtn3)
        if (o.has("islandPostBtn1")) islandPostBtn1 = o.optString("islandPostBtn1", islandPostBtn1)
        if (o.has("islandPostBtn2")) islandPostBtn2 = o.optString("islandPostBtn2", islandPostBtn2)
        if (o.has("islandPostBtn3")) islandPostBtn3 = o.optString("islandPostBtn3", islandPostBtn3)
        if (o.has("screenUnlockOnly")) screenUnlockOnly = o.optBoolean("screenUnlockOnly", screenUnlockOnly)
        if (o.has("audioAwareDefer")) audioAwareDefer = o.optBoolean("audioAwareDefer", audioAwareDefer)
        if (o.has("clozeMode")) clozeMode = o.optBoolean("clozeMode", clozeMode)
        if (o.has("responseCoachEnabled")) responseCoachEnabled = o.optBoolean("responseCoachEnabled", responseCoachEnabled)
        if (o.has("microRehearsalEnabled")) microRehearsalEnabled = o.optBoolean("microRehearsalEnabled", microRehearsalEnabled)
        if (o.has("echoTtsEnabled")) echoTtsEnabled = o.optBoolean("echoTtsEnabled", echoTtsEnabled)
        if (o.has("pocketAudioLoop")) pocketAudioLoop = o.optBoolean("pocketAudioLoop", pocketAudioLoop)
        if (o.has("burstCount")) burstCount = o.optInt("burstCount", burstCount)
        if (o.has("autoProfileScheduleEnabled")) autoProfileScheduleEnabled = o.optBoolean("autoProfileScheduleEnabled", autoProfileScheduleEnabled)
        if (o.has("profile1StartHour")) profile1StartHour = o.optInt("profile1StartHour", profile1StartHour)
        if (o.has("profile2StartHour")) profile2StartHour = o.optInt("profile2StartHour", profile2StartHour)
        if (o.has("profile3StartHour")) profile3StartHour = o.optInt("profile3StartHour", profile3StartHour)
        if (o.has("notifColorHex")) notifColorHex = o.optString("notifColorHex", notifColorHex)
        if (o.has("notifColorized")) notifColorized = o.optBoolean("notifColorized", notifColorized)
        if (o.has("headsUpEnabled")) headsUpEnabled = o.optBoolean("headsUpEnabled", headsUpEnabled)
        if (o.has("showProgressBar")) showProgressBar = o.optBoolean("showProgressBar", showProgressBar)
        if (o.has("preBtn1")) preBtn1 = o.optString("preBtn1", preBtn1)
        if (o.has("preBtn2")) preBtn2 = o.optString("preBtn2", preBtn2)
        if (o.has("preBtn3")) preBtn3 = o.optString("preBtn3", preBtn3)
        if (o.has("postBtn1")) postBtn1 = o.optString("postBtn1", postBtn1)
        if (o.has("postBtn2")) postBtn2 = o.optString("postBtn2", postBtn2)
        if (o.has("postBtn3")) postBtn3 = o.optString("postBtn3", postBtn3)
        if (o.has("levelSource")) levelSource = o.optInt("levelSource", levelSource)
        if (o.has("listFilter")) listFilter = o.optInt("listFilter", listFilter)
        if (o.has("lengthFilter")) lengthFilter = o.optInt("lengthFilter", lengthFilter)
        if (o.has("lookaheadMode")) lookaheadMode = o.optInt("lookaheadMode", lookaheadMode)
        if (o.has("orderMode")) orderMode = o.optInt("orderMode", orderMode)
        if (o.has("noRepeatSameDay")) noRepeatSameDay = o.optBoolean("noRepeatSameDay", noRepeatSameDay)
        if (o.has("syncUserStats")) syncUserStats = o.optBoolean("syncUserStats", syncUserStats)
        if (o.has("undoEnabled")) undoEnabled = o.optBoolean("undoEnabled", undoEnabled)
        if (o.has("flowMode")) flowMode = o.optBoolean("flowMode", flowMode)
        if (o.has("popupEnabled")) popupEnabled = o.optBoolean("popupEnabled", popupEnabled)
        if (o.has("morningSummaryEnabled")) morningSummaryEnabled = o.optBoolean("morningSummaryEnabled", morningSummaryEnabled)
        if (o.has("streakSaverEnabled")) streakSaverEnabled = o.optBoolean("streakSaverEnabled", streakSaverEnabled)
        if (o.has("dailyCapEnabled")) dailyCapEnabled = o.optBoolean("dailyCapEnabled", dailyCapEnabled)
        if (o.has("dailyCapCount")) dailyCapCount = o.optInt("dailyCapCount", dailyCapCount)
        if (o.has("watchdogEnabled")) watchdogEnabled = o.optBoolean("watchdogEnabled", watchdogEnabled)
        if (o.has("foregroundGuardEnabled")) foregroundGuardEnabled = o.optBoolean("foregroundGuardEnabled", foregroundGuardEnabled)
        if (o.has("autoSaveEnabled")) autoSaveEnabled = o.optBoolean("autoSaveEnabled", autoSaveEnabled)
        if (o.has("displayMode")) displayMode = o.optInt("displayMode", displayMode)
        if (o.has("alertStyle")) alertStyle = o.optInt("alertStyle", alertStyle)
        if (o.has("tapAction")) tapAction = o.optInt("tapAction", tapAction)
        if (o.has("ongoing")) ongoing = o.optBoolean("ongoing", ongoing)
        if (o.has("showMeta")) showMeta = o.optBoolean("showMeta", showMeta)
        if (o.has("autoSpeak")) autoSpeak = o.optBoolean("autoSpeak", autoSpeak)
        if (o.has("slowSpeech")) slowSpeech = o.optBoolean("slowSpeech", slowSpeech)
        if (o.has("urlA1")) urlA1 = o.optString("urlA1", urlA1)
        if (o.has("urlA2")) urlA2 = o.optString("urlA2", urlA2)
    }

    fun saveCurrentToSlot(slot: Int) {
        val s = slot.coerceIn(0, 2)
        sp.edit().putString("profile_data_$s", snapshotCurrentSettings().toString()).apply()
    }

    fun switchProfileSlot(targetSlot: Int) {
        val target = targetSlot.coerceIn(0, 2)
        val cur = activeProfileSlot
        saveCurrentToSlot(cur)
        activeProfileSlot = target
        val raw = sp.getString("profile_data_$target", null)
        if (!raw.isNullOrBlank()) {
            try { applySettingsSnapshot(JSONObject(raw)) } catch (_: Exception) {}
        } else {
            saveCurrentToSlot(target)
        }
    }

    fun exportCurrentProfileJson(): String {
        val slot = activeProfileSlot
        saveCurrentToSlot(slot)
        return JSONObject().apply {
            put("app", "imparo_notifier")
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "single_profile")
            put("name", getProfileName(slot))
            put("settings", snapshotCurrentSettings())
        }.toString()
    }

    fun exportAllProfilesJson(): String {
        saveCurrentToSlot(activeProfileSlot)
        val arr = JSONArray()
        for (i in 0..2) {
            val raw = sp.getString("profile_data_$i", null)
            val settingsObj = if (!raw.isNullOrBlank()) {
                try { JSONObject(raw) } catch (_: Exception) { snapshotCurrentSettings() }
            } else snapshotCurrentSettings()
            arr.put(JSONObject().apply {
                put("slot", i)
                put("name", getProfileName(i))
                put("settings", settingsObj)
            })
        }
        return JSONObject().apply {
            put("app", "imparo_notifier")
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "all_profiles")
            put("activeSlot", activeProfileSlot)
            put("profiles", arr)
        }.toString()
    }

    fun importBackupJson(rawText: String): String {
        val trimmed = rawText.trim()
        val obj = JSONObject(trimmed)
        val type = obj.optString("type", "")
        return when (type) {
            "all_profiles" -> {
                val arr = obj.getJSONArray("profiles")
                var count = 0
                for (i in 0 until minOf(arr.length(), 3)) {
                    val p = arr.getJSONObject(i)
                    val name = p.optString("name", "")
                    if (name.isNotBlank()) setProfileName(i, name)
                    val s = p.optJSONObject("settings")
                    if (s != null) {
                        sp.edit().putString("profile_data_$i", s.toString()).apply()
                        count++
                    }
                }
                val newActive = obj.optInt("activeSlot", activeProfileSlot).coerceIn(0, 2)
                activeProfileSlot = newActive
                val activeRaw = sp.getString("profile_data_$newActive", null)
                if (!activeRaw.isNullOrBlank()) applySettingsSnapshot(JSONObject(activeRaw))
                "تم استيراد $count أوضاع بنجاح ✓"
            }
            "single_profile" -> {
                val s = obj.getJSONObject("settings")
                applySettingsSnapshot(s)
                val name = obj.optString("name", "")
                if (name.isNotBlank()) setProfileName(activeProfileSlot, name)
                saveCurrentToSlot(activeProfileSlot)
                "تم استيراد إعدادات «${getProfileName(activeProfileSlot)}» بنجاح ✓"
            }
            else -> {
                applySettingsSnapshot(obj)
                saveCurrentToSlot(activeProfileSlot)
                "تم استيراد الإعدادات للوضع الحالي بنجاح ✓"
            }
        }
    }

    // --- Runtime State & Daily Dashboard Counters ---
    var nextAlarmMs: Long
        get() = sp.getLong("next_alarm_ms", 0L)
        set(v) = sp.edit().putLong("next_alarm_ms", v).apply()

    var lastAlternateToggle: Boolean
        get() = sp.getBoolean("alt_toggle", false)
        set(v) = sp.edit().putBoolean("alt_toggle", v).apply()

    var lastMorningDayKey: String
        get() = sp.getString("last_morning_day", "") ?: ""
        set(v) = sp.edit().putString("last_morning_day", v).apply()

    var lastStreakSaverDayKey: String
        get() = sp.getString("last_streak_saver_day", "") ?: ""
        set(v) = sp.edit().putString("last_streak_saver_day", v).apply()

    var cachedStreak: Int
        get() = sp.getInt("cached_streak", 0)
        set(v) = sp.edit().putInt("cached_streak", v).apply()

    private fun ensureTodayCountersFresh() {
        val key = SrsEngine.reviewDayKey()
        if (sp.getString("rated_day_key", "") != key) {
            sp.edit()
                .putString("rated_day_key", key)
                .putInt("rated_today_count", 0)
                .putInt("rated_today_easy", 0)
                .putInt("rated_today_med", 0)
                .putInt("rated_today_hard", 0)
                .apply()
        }
    }

    fun getRatedTodayCount(): Int {
        ensureTodayCountersFresh()
        return sp.getInt("rated_today_count", 0)
    }

    fun getTodayEasyCount(): Int {
        ensureTodayCountersFresh()
        return sp.getInt("rated_today_easy", 0)
    }

    fun getTodayMedCount(): Int {
        ensureTodayCountersFresh()
        return sp.getInt("rated_today_med", 0)
    }

    fun getTodayHardCount(): Int {
        ensureTodayCountersFresh()
        return sp.getInt("rated_today_hard", 0)
    }

    fun recordTodayRating(rating: String): Int {
        ensureTodayCountersFresh()
        val next = sp.getInt("rated_today_count", 0) + 1
        val ed = sp.edit().putInt("rated_today_count", next)
        when (rating) {
            "easy" -> ed.putInt("rated_today_easy", sp.getInt("rated_today_easy", 0) + 1)
            "medium" -> ed.putInt("rated_today_med", sp.getInt("rated_today_med", 0) + 1)
            "hard" -> ed.putInt("rated_today_hard", sp.getInt("rated_today_hard", 0) + 1)
        }
        ed.apply()
        return next
    }

    fun incrementRatedToday(): Int {
        ensureTodayCountersFresh()
        val next = sp.getInt("rated_today_count", 0) + 1
        sp.edit().putInt("rated_today_count", next).apply()
        return next
    }

    fun decrementRatedToday(rating: String = "") {
        ensureTodayCountersFresh()
        val cur = sp.getInt("rated_today_count", 0)
        val ed = sp.edit()
        if (cur > 0) ed.putInt("rated_today_count", cur - 1)
        when (rating) {
            "easy" -> {
                val v = sp.getInt("rated_today_easy", 0)
                if (v > 0) ed.putInt("rated_today_easy", v - 1)
            }
            "medium" -> {
                val v = sp.getInt("rated_today_med", 0)
                if (v > 0) ed.putInt("rated_today_med", v - 1)
            }
            "hard" -> {
                val v = sp.getInt("rated_today_hard", 0)
                if (v > 0) ed.putInt("rated_today_hard", v - 1)
            }
        }
        ed.apply()
    }

    fun saveMicroRehearsal(picked: PickedSentence?) {
        if (picked == null) sp.edit().remove("micro_rehearsal").apply()
        else sp.edit().putString("micro_rehearsal", picked.toJson().toString()).apply()
    }

    fun loadMicroRehearsal(): PickedSentence? {
        val raw = sp.getString("micro_rehearsal", null) ?: return null
        return try { PickedSentence.fromJson(JSONObject(raw)) } catch (_: Exception) { null }
    }

    fun saveCachedSentences(levelId: String, list: List<Sentence>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        sp.edit()
            .putString("cache_$levelId", arr.toString())
            .putLong("cache_ts_$levelId", System.currentTimeMillis())
            .apply()
    }

    fun loadCachedSentences(levelId: String): List<Sentence> {
        val raw = sp.getString("cache_$levelId", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { Sentence.fromJson(arr.getJSONObject(it)) }
        } catch (_: Exception) { emptyList() }
    }

    fun getCacheAgeMs(levelId: String): Long {
        val ts = sp.getLong("cache_ts_$levelId", 0L)
        return if (ts == 0L) Long.MAX_VALUE else (System.currentTimeMillis() - ts)
    }

    fun updateCachedSentence(levelId: String, sentenceId: String, transform: (Sentence) -> Sentence): Sentence? {
        val list = loadCachedSentences(levelId)
        if (list.isEmpty()) return null
        var updated: Sentence? = null
        val newList = list.map { s ->
            if (s.id == sentenceId) {
                val u = transform(s)
                updated = u
                u
            } else s
        }
        if (updated != null) {
            val arr = JSONArray()
            newList.forEach { arr.put(it.toJson()) }
            sp.edit().putString("cache_$levelId", arr.toString()).apply()
        }
        return updated
    }

    // --- Sync Sentinel (meta/sync) local revisions & HTTP 429 cooldown ---
    fun getLocalSentencesRev(levelId: String): String = sp.getString("sync_rev_sent_$levelId", "") ?: ""
    fun setLocalSentencesRev(levelId: String, rev: String) = sp.edit().putString("sync_rev_sent_$levelId", rev).apply()

    fun getLocalDictRev(levelId: String): String = sp.getString("sync_rev_dict_$levelId", "") ?: ""
    fun setLocalDictRev(levelId: String, rev: String) = sp.edit().putString("sync_rev_dict_$levelId", rev).apply()

    fun getLocalVerbsRev(levelId: String): String = sp.getString("sync_rev_verbs_$levelId", "") ?: ""
    fun setLocalVerbsRev(levelId: String, rev: String) = sp.edit().putString("sync_rev_verbs_$levelId", rev).apply()

    fun getQuotaCooldownUntil(levelId: String): Long = sp.getLong("quota_cooldown_$levelId", 0L)
    fun setQuotaCooldownUntil(levelId: String, untilMs: Long) = sp.edit().putLong("quota_cooldown_$levelId", untilMs).apply()

    fun saveCachedDictionary(levelId: String, list: List<DictEntry>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        sp.edit()
            .putString("dict_$levelId", arr.toString())
            .putLong("dict_ts_$levelId", System.currentTimeMillis())
            .apply()
    }

    fun loadCachedDictionary(levelId: String): List<DictEntry> {
        val raw = sp.getString("dict_$levelId", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { DictEntry.fromJson(arr.getJSONObject(it)) }
        } catch (_: Exception) { emptyList() }
    }

    fun getDictAgeMs(levelId: String): Long {
        val ts = sp.getLong("dict_ts_$levelId", 0L)
        return if (ts == 0L) Long.MAX_VALUE else (System.currentTimeMillis() - ts)
    }

    fun saveCachedVerbs(levelId: String, list: List<VerbEntry>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        sp.edit().putString("verbs_$levelId", arr.toString()).apply()
    }

    fun loadCachedVerbs(levelId: String): List<VerbEntry> {
        val raw = sp.getString("verbs_$levelId", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { VerbEntry.fromJson(arr.getJSONObject(it)) }
        } catch (_: Exception) { emptyList() }
    }

    fun saveActiveNotification(picked: PickedSentence, revealed: Boolean, hintShown: Boolean = false) {
        val obj = JSONObject().apply {
            put("picked", picked.toJson())
            put("revealed", revealed)
            put("hintShown", hintShown)
        }
        sp.edit().putString("active_notif", obj.toString()).apply()
    }

    fun loadActiveNotificationFull(): Triple<PickedSentence, Boolean, Boolean>? {
        val raw = sp.getString("active_notif", null) ?: return null
        return try {
            val o = JSONObject(raw)
            val p = if (o.has("picked")) {
                PickedSentence.fromJson(o.getJSONObject("picked"))
            } else {
                val s = Sentence.fromJson(o.getJSONObject("sentence"))
                PickedSentence(
                    sentence = s,
                    isFuture = o.optBoolean("isFuture", false),
                    dayOffset = o.optInt("dayOffset", 0),
                    remainingInBucket = o.optInt("remainingInBucket", 0),
                    isArabicReview = o.optBoolean("isArabicReview", false)
                )
            }
            Triple(p, o.optBoolean("revealed", false), o.optBoolean("hintShown", false))
        } catch (_: Exception) { null }
    }

    fun loadActiveNotification(): Pair<PickedSentence, Boolean>? {
        val full = loadActiveNotificationFull() ?: return null
        return full.first to full.second
    }

    fun saveUndoSnapshot(snapshot: UndoSnapshot?) {
        if (snapshot == null) sp.edit().remove("undo_snapshot").apply()
        else sp.edit().putString("undo_snapshot", snapshot.toJson().toString()).apply()
    }

    fun loadUndoSnapshot(): UndoSnapshot? {
        val raw = sp.getString("undo_snapshot", null) ?: return null
        return try { UndoSnapshot.fromJson(JSONObject(raw)) } catch (_: Exception) { null }
    }

    fun appendHistory(entry: HistoryEntry) {
        val list = loadHistory().toMutableList()
        list.add(0, entry)
        val trimmed = list.take(25)
        val arr = JSONArray()
        trimmed.forEach { arr.put(it.toJson()) }
        sp.edit().putString("notif_history", arr.toString()).apply()
    }

    fun loadHistory(): List<HistoryEntry> {
        val raw = sp.getString("notif_history", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { HistoryEntry.fromJson(arr.getJSONObject(it)) }
        } catch (_: Exception) { emptyList() }
    }

    fun getSeenToday(): MutableSet<String> {
        val key = SrsEngine.reviewDayKey()
        if (sp.getString("seen_day_key", "") != key) {
            sp.edit().putString("seen_day_key", key).remove("seen_ids").apply()
            return mutableSetOf()
        }
        return (sp.getStringSet("seen_ids", emptySet()) ?: emptySet()).toMutableSet()
    }

    fun markSeenToday(uniqueKey: String) {
        val set = getSeenToday()
        set.add(uniqueKey)
        sp.edit().putStringSet("seen_ids", set).apply()
    }
}
