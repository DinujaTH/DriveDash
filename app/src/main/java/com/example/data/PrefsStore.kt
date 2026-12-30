package com.example.data

import android.content.Context
import com.example.model.AudioTrack
import com.example.model.DashboardThemeStyle
import com.example.model.HeadlightMode
import com.example.model.RepeatMode
import com.example.model.SavedFolder
import com.example.model.SpeedUnit
import com.example.model.ThemeAccent
import org.json.JSONArray
import org.json.JSONObject

class PrefsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getHeadlightMode(): HeadlightMode {
        val raw = prefs.getString(KEY_HEADLIGHT_MODE, HeadlightMode.AUTO.name)
        return runCatching { HeadlightMode.valueOf(raw ?: HeadlightMode.AUTO.name) }
            .getOrDefault(HeadlightMode.AUTO)
    }

    fun setHeadlightMode(mode: HeadlightMode) {
        prefs.edit().putString(KEY_HEADLIGHT_MODE, mode.name).apply()
    }

    fun isBrightnessHeadlightSyncEnabled(): Boolean = prefs.getBoolean(KEY_BRIGHTNESS_HEADLIGHT_SYNC, true)
    fun setBrightnessHeadlightSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BRIGHTNESS_HEADLIGHT_SYNC, enabled).apply()
    }

    fun isDuskScheduleSyncEnabled(): Boolean = prefs.getBoolean(KEY_DUSK_SCHEDULE_SYNC, true)
    fun setDuskScheduleSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DUSK_SCHEDULE_SYNC, enabled).apply()
    }

    fun getThemeStyle(): DashboardThemeStyle {
        val raw = prefs.getString(KEY_THEME_STYLE, DashboardThemeStyle.MAP_SPLIT.name)
        return runCatching { DashboardThemeStyle.valueOf(raw ?: DashboardThemeStyle.MAP_SPLIT.name) }
            .getOrDefault(DashboardThemeStyle.MAP_SPLIT)
    }

    fun setThemeStyle(style: DashboardThemeStyle) {
        prefs.edit().putString(KEY_THEME_STYLE, style.name).apply()
    }

    fun getThemeAccent(): ThemeAccent {
        val raw = prefs.getString(KEY_THEME_ACCENT, ThemeAccent.ORANGE.name)
        return runCatching { ThemeAccent.valueOf(raw ?: ThemeAccent.ORANGE.name) }
            .getOrDefault(ThemeAccent.ORANGE)
    }

    fun setThemeAccent(accent: ThemeAccent) {
        prefs.edit().putString(KEY_THEME_ACCENT, accent.name).apply()
    }

    fun getSpeedUnit(): SpeedUnit {
        val raw = prefs.getString(KEY_SPEED_UNIT, SpeedUnit.KMH.name)
        return runCatching { SpeedUnit.valueOf(raw ?: SpeedUnit.KMH.name) }
            .getOrDefault(SpeedUnit.KMH)
    }

    fun setSpeedUnit(unit: SpeedUnit) {
        prefs.edit().putString(KEY_SPEED_UNIT, unit.name).apply()
    }

    fun getSpeedLimitDisplay(): Int = prefs.getInt(KEY_SPEED_LIMIT, 80)

    fun setSpeedLimitDisplay(limit: Int) {
        prefs.edit().putInt(KEY_SPEED_LIMIT, limit.coerceIn(20, 220)).apply()
    }

    fun getSpeedCorrectionKmh(): Int = prefs.getInt(KEY_SPEED_CORRECTION_KMH, 0).coerceIn(-15, 15)

    fun setSpeedCorrectionKmh(offsetKmh: Int) {
        prefs.edit().putInt(KEY_SPEED_CORRECTION_KMH, offsetKmh.coerceIn(-15, 15)).apply()
    }

    fun isSpeedChimeEnabled(): Boolean = prefs.getBoolean(KEY_CHIME_ENABLED, true)

    fun setSpeedChimeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CHIME_ENABLED, enabled).apply()
    }

    fun isShuffleEnabled(): Boolean = prefs.getBoolean(KEY_SHUFFLE, false)

    fun setShuffleEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHUFFLE, enabled).apply()
    }

    fun getRepeatMode(): RepeatMode {
        val raw = prefs.getString(KEY_REPEAT_MODE, RepeatMode.ALL.name)
        return runCatching { RepeatMode.valueOf(raw ?: RepeatMode.ALL.name) }
            .getOrDefault(RepeatMode.ALL)
    }

    fun setRepeatMode(mode: RepeatMode) {
        prefs.edit().putString(KEY_REPEAT_MODE, mode.name).apply()
    }

    fun getLastTrackUri(): String? = prefs.getString(KEY_LAST_TRACK_URI, null)

    fun setLastTrackUri(uri: String?) {
        prefs.edit().putString(KEY_LAST_TRACK_URI, uri).apply()
    }

    fun getLastLatitude(): Double? = prefs.getString(KEY_LAST_LAT, null)?.toDoubleOrNull()

    fun getLastLongitude(): Double? = prefs.getString(KEY_LAST_LON, null)?.toDoubleOrNull()

    fun setLastLatLon(lat: Double, lon: Double) {
        if (lat.isNaN() || lon.isNaN() || (lat == 0.0 && lon == 0.0)) return
        prefs.edit()
            .putString(KEY_LAST_LAT, lat.toString())
            .putString(KEY_LAST_LON, lon.toString())
            .apply()
    }

    fun getSavedFolders(): List<SavedFolder> {
        val jsonStr = prefs.getString(KEY_FOLDERS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(jsonStr)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val uri = obj.optString("uri")
                    val name = obj.optString("name")
                    if (uri.isNotEmpty()) {
                        add(SavedFolder(uri = uri, name = name.ifEmpty { "Music Folder" }))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveFolders(folders: List<SavedFolder>) {
        val arr = JSONArray()
        folders.forEach { folder ->
            arr.put(JSONObject().apply {
                put("uri", folder.uri)
                put("name", folder.name)
            })
        }
        prefs.edit().putString(KEY_FOLDERS, arr.toString()).apply()
    }

    fun getSavedTracks(): List<AudioTrack> {
        val jsonStr = prefs.getString(KEY_TRACKS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(jsonStr)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val uri = obj.optString("uri")
                    if (uri.isNotEmpty()) {
                        add(
                            AudioTrack(
                                uri = uri,
                                title = obj.optString("title", "Audio Track"),
                                subtitle = obj.optString("subtitle", "Car Media"),
                                durationMs = obj.optLong("durationMs", 0L)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveTracks(tracks: List<AudioTrack>) {
        val arr = JSONArray()
        tracks.forEach { track ->
            arr.put(JSONObject().apply {
                put("uri", track.uri)
                put("title", track.title)
                put("subtitle", track.subtitle)
                put("durationMs", track.durationMs)
            })
        }
        prefs.edit().putString(KEY_TRACKS, arr.toString()).apply()
    }

    // Aqua Personal Voice Assistant preferences
    fun isVoiceEnabled(): Boolean = prefs.getBoolean(KEY_VOICE_ENABLED, true)
    fun setVoiceEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_VOICE_ENABLED, enabled).apply()

    fun getOwnerName(): String = prefs.getString(KEY_OWNER_NAME, "Dinuja")?.ifBlank { "Dinuja" } ?: "Dinuja"
    fun setOwnerName(name: String) = prefs.edit().putString(KEY_OWNER_NAME, name.trim().ifBlank { "Dinuja" }).apply()

    fun getWelcomeGreetingMode(): com.example.model.WelcomeGreetingMode {
        val raw = prefs.getString(KEY_GREETING_MODE, com.example.model.WelcomeGreetingMode.AUTO.name)
        return runCatching {
            com.example.model.WelcomeGreetingMode.valueOf(raw ?: com.example.model.WelcomeGreetingMode.AUTO.name)
        }.getOrDefault(com.example.model.WelcomeGreetingMode.AUTO)
    }

    fun setWelcomeGreetingMode(mode: com.example.model.WelcomeGreetingMode) {
        prefs.edit().putString(KEY_GREETING_MODE, mode.name).apply()
    }

    fun isAutoWelcomeOnStart(): Boolean = prefs.getBoolean(KEY_AUTO_WELCOME_START, true)
    fun setAutoWelcomeOnStart(enabled: Boolean) = prefs.edit().putBoolean(KEY_AUTO_WELCOME_START, enabled).apply()

    fun isSeatbeltReminderEnabled(): Boolean = prefs.getBoolean(KEY_SEATBELT_REMINDER, true)
    fun setSeatbeltReminderEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_SEATBELT_REMINDER, enabled).apply()

    fun isHourlyRemindersEnabled(): Boolean = prefs.getBoolean(KEY_HOURLY_REMINDERS, true)
    fun setHourlyRemindersEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_HOURLY_REMINDERS, enabled).apply()

    fun isPersonalityLinesEnabled(): Boolean = prefs.getBoolean(KEY_PERSONALITY_LINES, true)
    fun setPersonalityLinesEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_PERSONALITY_LINES, enabled).apply()

    fun getVoiceSpeechRate(): Float {
        if (!prefs.getBoolean(KEY_VOICE_COMPANION_V4, false)) {
            prefs.edit()
                .putFloat(KEY_VOICE_RATE, 0.94f)
                .putFloat(KEY_VOICE_PITCH, 1.00f)
                .remove(KEY_SELECTED_VOICE_NAME)
                .putBoolean(KEY_VOICE_COMPANION_V4, true)
                .apply()
            return 0.94f
        }
        return prefs.getFloat(KEY_VOICE_RATE, 0.94f).coerceIn(0.80f, 1.15f)
    }

    fun setVoiceSpeechRate(rate: Float) =
        prefs.edit().putFloat(KEY_VOICE_RATE, rate.coerceIn(0.80f, 1.15f)).putBoolean(KEY_VOICE_COMPANION_V4, true).apply()

    fun getVoiceSpeechPitch(): Float {
        if (!prefs.getBoolean(KEY_VOICE_COMPANION_V4, false)) {
            return 1.00f
        }
        return prefs.getFloat(KEY_VOICE_PITCH, 1.00f).coerceIn(0.88f, 1.12f)
    }

    fun setVoiceSpeechPitch(pitch: Float) =
        prefs.edit().putFloat(KEY_VOICE_PITCH, pitch.coerceIn(0.88f, 1.12f)).putBoolean(KEY_VOICE_COMPANION_V4, true).apply()

    fun getSelectedAiVoiceId(): String =
        prefs.getString(KEY_SELECTED_AI_VOICE_ID, com.example.model.AquaAiVoicePersona.SULAFAT.voiceId)
            ?: com.example.model.AquaAiVoicePersona.SULAFAT.voiceId

    fun setSelectedAiVoiceId(voiceId: String) {
        prefs.edit().putString(KEY_SELECTED_AI_VOICE_ID, voiceId).apply()
    }

    fun getSelectedVoiceName(): String? = prefs.getString(KEY_SELECTED_VOICE_NAME, null)
    fun setSelectedVoiceName(name: String?) {
        prefs.edit().putString(KEY_SELECTED_VOICE_NAME, name).apply()
    }

    fun getLastStartupEpochMs(): Long = prefs.getLong(KEY_LAST_STARTUP_MS, 0L)
    fun setLastStartupEpochMs(ms: Long) = prefs.edit().putLong(KEY_LAST_STARTUP_MS, ms).apply()

    fun getCustomCueAudioMap(): Map<com.example.model.AquaVoiceCue, com.example.model.CustomCueMedia> {
        val raw = prefs.getString(KEY_CUSTOM_CUE_AUDIO, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                com.example.model.AquaVoiceCue.entries.forEach { cue ->
                    val entry = obj.optJSONObject(cue.id)
                    if (entry != null) {
                        val uri = entry.optString("uri")
                        val name = entry.optString("name", "Custom Audio")
                        if (uri.isNotBlank()) {
                            put(cue, com.example.model.CustomCueMedia(uri = uri, displayName = name))
                        }
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun saveCustomCueAudioMap(map: Map<com.example.model.AquaVoiceCue, com.example.model.CustomCueMedia>) {
        val obj = JSONObject()
        map.forEach { (cue, media) ->
            obj.put(cue.id, JSONObject().apply {
                put("uri", media.uri)
                put("name", media.displayName)
            })
        }
        prefs.edit().putString(KEY_CUSTOM_CUE_AUDIO, obj.toString()).apply()
    }

    fun getCustomCueScripts(): Map<com.example.model.AquaVoiceCue, String> {
        val raw = prefs.getString(KEY_CUSTOM_CUE_SCRIPTS, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                com.example.model.AquaVoiceCue.entries.forEach { cue ->
                    val text = obj.optString(cue.id)
                    if (text.isNotBlank()) {
                        put(cue, text)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun saveCustomCueScripts(map: Map<com.example.model.AquaVoiceCue, String>) {
        val obj = JSONObject()
        map.forEach { (cue, text) ->
            if (text.isNotBlank()) {
                obj.put(cue.id, text)
            }
        }
        prefs.edit().putString(KEY_CUSTOM_CUE_SCRIPTS, obj.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "drivedash_prefs"
        private const val KEY_HEADLIGHT_MODE = "headlight_mode"
        private const val KEY_BRIGHTNESS_HEADLIGHT_SYNC = "brightness_headlight_sync"
        private const val KEY_DUSK_SCHEDULE_SYNC = "dusk_schedule_sync"
        private const val KEY_THEME_STYLE = "theme_style"
        private const val KEY_THEME_ACCENT = "theme_accent"
        private const val KEY_SPEED_UNIT = "speed_unit"
        private const val KEY_SPEED_LIMIT = "speed_limit"
        private const val KEY_SPEED_CORRECTION_KMH = "speed_correction_kmh"
        private const val KEY_CHIME_ENABLED = "chime_enabled"
        private const val KEY_SHUFFLE = "shuffle"
        private const val KEY_REPEAT_MODE = "repeat_mode"
        private const val KEY_LAST_TRACK_URI = "last_track_uri"
        private const val KEY_LAST_LAT = "last_gps_lat"
        private const val KEY_LAST_LON = "last_gps_lon"
        private const val KEY_FOLDERS = "saved_folders"
        private const val KEY_TRACKS = "saved_tracks"
        private const val KEY_VOICE_ENABLED = "aqua_voice_enabled"
        private const val KEY_OWNER_NAME = "aqua_owner_name"
        private const val KEY_GREETING_MODE = "aqua_greeting_mode"
        private const val KEY_AUTO_WELCOME_START = "aqua_auto_welcome_start"
        private const val KEY_SEATBELT_REMINDER = "aqua_seatbelt_reminder"
        private const val KEY_HOURLY_REMINDERS = "aqua_hourly_reminders"
        private const val KEY_PERSONALITY_LINES = "aqua_personality_lines"
        private const val KEY_VOICE_RATE = "aqua_voice_rate"
        private const val KEY_VOICE_PITCH = "aqua_voice_pitch"
        private const val KEY_VOICE_COMPANION_V4 = "aqua_voice_companion_v4"
        private const val KEY_SELECTED_AI_VOICE_ID = "aqua_selected_ai_voice_id"
        private const val KEY_SELECTED_VOICE_NAME = "aqua_selected_voice_name"
        private const val KEY_LAST_STARTUP_MS = "aqua_last_startup_ms"
        private const val KEY_CUSTOM_CUE_AUDIO = "aqua_custom_cue_audio"
        private const val KEY_CUSTOM_CUE_SCRIPTS = "aqua_custom_cue_scripts"
    }
}
