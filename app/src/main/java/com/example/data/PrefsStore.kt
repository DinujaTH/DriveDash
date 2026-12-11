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

    companion object {
        private const val PREFS_NAME = "drivedash_prefs"
        private const val KEY_HEADLIGHT_MODE = "headlight_mode"
        private const val KEY_THEME_STYLE = "theme_style"
        private const val KEY_THEME_ACCENT = "theme_accent"
        private const val KEY_SPEED_UNIT = "speed_unit"
        private const val KEY_SPEED_LIMIT = "speed_limit"
        private const val KEY_CHIME_ENABLED = "chime_enabled"
        private const val KEY_SHUFFLE = "shuffle"
        private const val KEY_REPEAT_MODE = "repeat_mode"
        private const val KEY_LAST_TRACK_URI = "last_track_uri"
        private const val KEY_FOLDERS = "saved_folders"
        private const val KEY_TRACKS = "saved_tracks"
    }
}
