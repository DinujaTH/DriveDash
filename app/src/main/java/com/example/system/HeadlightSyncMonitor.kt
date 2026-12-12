package com.example.system

import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.data.PrefsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.roundToInt

data class HeadlightSyncStatus(
    val isCarNightActive: Boolean = false,
    val activeSourceLabel: String = "Daylight",
    val brightnessPercent: Int = 100,
    val brightnessSyncEnabled: Boolean = true,
    val duskScheduleEnabled: Boolean = true
)

/**
 * Multi-source car head-unit illumination / headlight detector for Android aftermarket players.
 * Combines:
 * 1. Android UI Night Mode + UiModeManager car/night mode + configuration broadcasts
 * 2. Car head-unit MCU illumination settings keys (Settings.System / Settings.Global)
 * 3. Head-unit MCU illumination broadcast intents (FYT, Microntek, Topway, XYAuto, TS10, etc.)
 * 4. Optional Car Brightness Dim Sync (detects sudden ILL wire backlight drop or dim night brightness)
 * 5. Optional Evening Dusk Schedule (6:30 PM – 6:00 AM) fallback
 */
class HeadlightSyncMonitor(
    context: Context,
    private val prefsStore: PrefsStore,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val uiModeManager = appContext.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager

    private var lastConfigNight = false
    private var mcuBroadcastNight: Boolean? = null
    private var baselineBrightness: Int? = null
    private var brightnessNightActive = false
    private var scheduleJob: Job? = null

    private val _status = MutableStateFlow(
        HeadlightSyncStatus(
            brightnessSyncEnabled = prefsStore.isBrightnessHeadlightSyncEnabled(),
            duskScheduleEnabled = prefsStore.isDuskScheduleSyncEnabled()
        )
    )
    val status: StateFlow<HeadlightSyncStatus> = _status.asStateFlow()

    private val settingsObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            evaluateAllSources()
        }
    }

    private val headUnitReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action != Intent.ACTION_CONFIGURATION_CHANGED &&
                action != UiModeManager.ACTION_ENTER_CAR_MODE &&
                action != UiModeManager.ACTION_EXIT_CAR_MODE
            ) {
                parseMcuIlluminationIntent(intent)?.let { illOn ->
                    mcuBroadcastNight = illOn
                }
            }
            evaluateAllSources()
        }
    }

    init {
        runCatching {
            appContext.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                settingsObserver
            )
            appContext.contentResolver.registerContentObserver(
                Settings.Global.CONTENT_URI,
                true,
                settingsObserver
            )
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
            addAction(UiModeManager.ACTION_ENTER_CAR_MODE)
            addAction(UiModeManager.ACTION_EXIT_CAR_MODE)
            MCU_ILL_BROADCAST_ACTIONS.forEach { addAction(it) }
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                headUnitReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
        }

        scheduleJob = scope.launch {
            while (isActive) {
                evaluateAllSources()
                delay(30_000L)
            }
        }
        evaluateAllSources()
    }

    fun onConfigurationChanged(config: Configuration) {
        val nightMask = config.uiMode and Configuration.UI_MODE_NIGHT_MASK
        lastConfigNight = (nightMask == Configuration.UI_MODE_NIGHT_YES)
        evaluateAllSources()
    }

    fun refresh() {
        evaluateAllSources()
    }

    fun setBrightnessSyncEnabled(enabled: Boolean) {
        prefsStore.setBrightnessHeadlightSyncEnabled(enabled)
        if (!enabled) {
            brightnessNightActive = false
        }
        _status.update { it.copy(brightnessSyncEnabled = enabled) }
        evaluateAllSources()
    }

    fun setDuskScheduleEnabled(enabled: Boolean) {
        prefsStore.setDuskScheduleSyncEnabled(enabled)
        _status.update { it.copy(duskScheduleEnabled = enabled) }
        evaluateAllSources()
    }

    private fun evaluateAllSources() {
        val sysResNight = (appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val uiMgrNight = runCatching {
            uiModeManager?.nightMode == UiModeManager.MODE_NIGHT_YES
        }.getOrDefault(false)
        val systemNight = lastConfigNight || sysResNight || uiMgrNight

        val mcuSettingsNight = readMcuSettingsIllumination()
        val mcuNight = mcuBroadcastNight ?: mcuSettingsNight

        val rawBrightness = readScreenBrightness()
        val brightnessPct = if (rawBrightness != null) ((rawBrightness / 255f) * 100f).roundToInt().coerceIn(0, 100) else 100

        val brightnessSync = prefsStore.isBrightnessHeadlightSyncEnabled()
        if (brightnessSync && rawBrightness != null) {
            val prev = baselineBrightness
            if (prev == null) {
                baselineBrightness = rawBrightness
                // Very dim screen (<26%, e.g. <= 66/255) when app opens indicates car headlights already on
                if (rawBrightness <= 66) {
                    brightnessNightActive = true
                }
            } else {
                // Detect ILL wire dimming drop (headlights turned ON) or brightening rise (turned OFF)
                if (!brightnessNightActive && ((prev - rawBrightness >= 28 && rawBrightness <= 105) || rawBrightness <= 60)) {
                    brightnessNightActive = true
                } else if (brightnessNightActive && ((rawBrightness - prev >= 28 && rawBrightness >= 115) || rawBrightness >= 145)) {
                    brightnessNightActive = false
                }
                baselineBrightness = rawBrightness
            }
        } else {
            brightnessNightActive = false
        }

        val duskSync = prefsStore.isDuskScheduleSyncEnabled()
        val duskActive = duskSync && isEveningOrNightClock()

        val (nightActive, sourceLabel) = when {
            mcuNight == true -> true to "Car ILL Signal"
            systemNight -> true to "System Night Mode"
            brightnessSync && brightnessNightActive -> true to "Screen Dim Sync ($brightnessPct%)"
            duskActive -> true to "Evening Schedule"
            else -> false to "Daylight ($brightnessPct%)"
        }

        _status.value = HeadlightSyncStatus(
            isCarNightActive = nightActive,
            activeSourceLabel = sourceLabel,
            brightnessPercent = brightnessPct,
            brightnessSyncEnabled = brightnessSync,
            duskScheduleEnabled = duskSync
        )
    }

    private fun readScreenBrightness(): Int? {
        return runCatching {
            Settings.System.getInt(appContext.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrNull()?.coerceIn(0, 255)
    }

    private fun readMcuSettingsIllumination(): Boolean? {
        for (key in MCU_SETTINGS_KEYS) {
            val sysVal = runCatching { Settings.System.getInt(appContext.contentResolver, key) }.getOrNull()
            if (sysVal != null) return sysVal > 0
            val globalVal = runCatching { Settings.Global.getInt(appContext.contentResolver, key) }.getOrNull()
            if (globalVal != null) return globalVal > 0
        }
        return null
    }

    private fun parseMcuIlluminationIntent(intent: Intent): Boolean? {
        val extras = intent.extras ?: return null
        for (key in listOf("ill", "state", "status", "on", "night", "value", "headlight", "ill_state")) {
            if (!extras.containsKey(key)) continue
            @Suppress("DEPRECATION")
            val raw = extras.get(key)
            when (raw) {
                is Boolean -> return raw
                is Int -> return raw > 0
                is String -> {
                    val lower = raw.trim().lowercase()
                    if (lower in listOf("1", "true", "on", "night", "yes")) return true
                    if (lower in listOf("0", "false", "off", "day", "no")) return false
                }
            }
        }
        return null
    }

    private fun isEveningOrNightClock(): Boolean {
        val cal = Calendar.getInstance()
        val minutesOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        // 18:30 (1110) through 05:59 (359)
        return minutesOfDay >= 18 * 60 + 30 || minutesOfDay < 6 * 60
    }

    fun release() {
        scheduleJob?.cancel()
        runCatching { appContext.contentResolver.unregisterContentObserver(settingsObserver) }
        runCatching { appContext.unregisterReceiver(headUnitReceiver) }
    }

    companion object {
        private val MCU_SETTINGS_KEYS = listOf(
            "ill_state",
            "illumination_state",
            "car_ill_state",
            "headlight_state",
            "car_headlight",
            "backlight_night",
            "tw_night_mode",
            "xy_ill_state",
            "fyt_ill_state",
            "car_night_mode"
        )

        private val MCU_ILL_BROADCAST_ACTIONS = listOf(
            "com.microntek.ill",
            "com.tw.ill",
            "com.xyauto.broadcast.ill",
            "com.ts.MainUI.ill",
            "com.syu.ill",
            "com.fyt.ill",
            "com.car.illumination",
            "android.intent.action.HEADLIGHT_STATE_CHANGED"
        )
    }
}
