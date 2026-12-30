package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PrefsStore
import com.example.location.GpsSpeedTripTracker
import com.example.media.AquaVoiceEngine
import com.example.media.CarMusicController
import com.example.media.DiscoveredStorageFolder
import com.example.model.AquaVoiceCue
import com.example.model.AquaVoiceState
import com.example.model.DashboardThemeStyle
import com.example.model.HeadlightMode
import com.example.model.MusicPlayerState
import com.example.model.NavTurnState
import com.example.model.SpeedTripState
import com.example.model.SpeedUnit
import com.example.model.ThemeAccent
import com.example.model.WelcomeGreetingMode
import com.example.service.NavTurnBus
import com.example.system.HeadlightSyncMonitor
import com.example.system.HeadlightSyncStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsStore = PrefsStore(application)
    private val musicController = CarMusicController(application, prefsStore, viewModelScope)
    private val speedTracker = GpsSpeedTripTracker(application, prefsStore, viewModelScope)
    private val voiceEngine = AquaVoiceEngine(application, prefsStore, viewModelScope)
    private val headlightSyncMonitor = HeadlightSyncMonitor(application, prefsStore, viewModelScope)

    private val _headlightMode = MutableStateFlow(prefsStore.getHeadlightMode())
    val headlightMode: StateFlow<HeadlightMode> = _headlightMode.asStateFlow()

    val headlightSyncStatus: StateFlow<HeadlightSyncStatus> = headlightSyncMonitor.status

    private val _themeStyle = MutableStateFlow(prefsStore.getThemeStyle())
    val themeStyle: StateFlow<DashboardThemeStyle> = _themeStyle.asStateFlow()

    private val _themeAccent = MutableStateFlow(prefsStore.getThemeAccent())
    val themeAccent: StateFlow<ThemeAccent> = _themeAccent.asStateFlow()

    val isHeadlightsOn: StateFlow<Boolean> = combine(
        headlightSyncMonitor.status,
        _headlightMode
    ) { sync, mode ->
        when (mode) {
            HeadlightMode.AUTO -> sync.isCarNightActive
            HeadlightMode.ON -> true
            HeadlightMode.OFF -> false
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _isNotificationAccessEnabled = MutableStateFlow(
        NavTurnBus.isNotificationAccessEnabled(application)
    )
    val isNotificationAccessEnabled: StateFlow<Boolean> = _isNotificationAccessEnabled.asStateFlow()

    private val _isDefaultLauncher = MutableStateFlow(checkIsDefaultLauncher(application))
    val isDefaultLauncher: StateFlow<Boolean> = _isDefaultLauncher.asStateFlow()

    val musicState: StateFlow<MusicPlayerState> = musicController.state
    val discoveredFolders: StateFlow<List<DiscoveredStorageFolder>> = musicController.discoveredFolders
    val speedState: StateFlow<SpeedTripState> = speedTracker.state
    val navTurnState: StateFlow<NavTurnState> = NavTurnBus.turnState
    val voiceState: StateFlow<AquaVoiceState> = voiceEngine.state

    init {
        viewModelScope.launch {
            speedTracker.state
                .map { it.driveTimeSeconds }
                .distinctUntilChanged()
                .collect { seconds ->
                    voiceEngine.onDriveTimeUpdated(seconds)
                }
        }
        viewModelScope.launch {
            var wasPlaying = false
            musicController.state
                .map { it.isPlaying }
                .distinctUntilChanged()
                .collect { playing ->
                    if (playing && !wasPlaying) {
                        voiceEngine.onMusicPlaybackStarted()
                    }
                    wasPlaying = playing
                }
        }
        viewModelScope.launch {
            isHeadlightsOn
                .drop(1)
                .distinctUntilChanged()
                .collect { on ->
                    voiceEngine.onHeadlightsChanged(on)
                }
        }
    }

    fun notifyDashboardStarted() {
        voiceEngine.onDashboardStarted()
    }

    fun onConfigurationChanged(config: Configuration) {
        headlightSyncMonitor.onConfigurationChanged(config)
    }

    fun refreshSystemPermissions() {
        speedTracker.refreshPermissionAndStart()
        headlightSyncMonitor.refresh()
        _isNotificationAccessEnabled.value = NavTurnBus.isNotificationAccessEnabled(getApplication())
        _isDefaultLauncher.value = checkIsDefaultLauncher(getApplication())
    }

    fun setBrightnessHeadlightSync(enabled: Boolean) = headlightSyncMonitor.setBrightnessSyncEnabled(enabled)
    fun setDuskScheduleSync(enabled: Boolean) = headlightSyncMonitor.setDuskScheduleEnabled(enabled)

    private fun checkIsDefaultLauncher(app: Application): Boolean {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = runCatching {
            app.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrNull()
        return resolved?.activityInfo?.packageName == app.packageName
    }

    fun cycleHeadlightMode() {
        val next = when (_headlightMode.value) {
            HeadlightMode.AUTO -> HeadlightMode.ON
            HeadlightMode.ON -> HeadlightMode.OFF
            HeadlightMode.OFF -> HeadlightMode.AUTO
        }
        setHeadlightMode(next)
    }

    fun setHeadlightMode(mode: HeadlightMode) {
        prefsStore.setHeadlightMode(mode)
        _headlightMode.value = mode
    }

    fun setThemeStyle(style: DashboardThemeStyle) {
        prefsStore.setThemeStyle(style)
        _themeStyle.value = style
    }

    fun setThemeAccent(accent: ThemeAccent) {
        prefsStore.setThemeAccent(accent)
        _themeAccent.value = accent
    }

    fun cycleThemeStyle() {
        val values = DashboardThemeStyle.entries
        val next = values[(_themeStyle.value.ordinal + 1) % values.size]
        setThemeStyle(next)
    }

    // Music actions
    fun addMusicFolder(treeUri: Uri) = musicController.addMusicFolder(treeUri)
    fun addMusicFiles(uris: List<Uri>) = musicController.addMusicFiles(uris)
    fun scanUsbAndInternalFolders(fromFallbackPicker: Boolean = false) =
        musicController.scanReadableStorageFolders(fromFallbackPicker)
    fun addDiscoveredFolder(folder: DiscoveredStorageFolder) = musicController.addDiscoveredFolder(folder)
    fun addLocalMusicFolder(dirPath: String) = musicController.addLocalMusicFolder(dirPath)
    fun reportMusicPickerNote(note: String) = musicController.reportPickerNote(note)
    fun rescanFolders() = musicController.rescanSavedFolders()
    fun clearPlaylist() = musicController.clearPlaylist()
    fun togglePlayPause() = musicController.togglePlayPause()
    fun previousTrack() = musicController.previousTrack()
    fun nextTrack() = musicController.nextTrack()
    fun seekTo(ms: Long) = musicController.seekTo(ms)
    fun playTrackAt(index: Int) = musicController.playTrackAt(index)
    fun toggleShuffle() = musicController.toggleShuffle()
    fun cycleRepeatMode() = musicController.cycleRepeatMode()

    // GPS Speed & Trip actions
    fun togglePauseTrip() = speedTracker.togglePauseTrip()
    fun resetTrip() = speedTracker.resetTrip()
    fun setSpeedUnit(unit: SpeedUnit) = speedTracker.setSpeedUnit(unit)
    fun adjustSpeedLimit(delta: Int) = speedTracker.adjustSpeedLimit(delta)
    fun adjustSpeedCorrectionKmh(delta: Int) = speedTracker.adjustSpeedCorrectionKmh(delta)
    fun setSpeedCorrectionKmh(offsetKmh: Int) = speedTracker.setSpeedCorrectionKmh(offsetKmh)
    fun setChimeEnabled(enabled: Boolean) = speedTracker.setChimeEnabled(enabled)
    fun toggleChime() = speedTracker.setChimeEnabled(!speedState.value.chimeEnabled)

    // Aqua Personal Voice Assistant actions
    fun replayWelcomeVoice() = voiceEngine.replayWelcome()
    fun speakVoiceCue(cue: AquaVoiceCue) = voiceEngine.speakCue(cue, ignoreMasterDisable = true)
    fun stopVoiceSpeaking() = voiceEngine.stopSpeaking()
    fun setVoiceEnabled(enabled: Boolean) = voiceEngine.setEnabled(enabled)
    fun setOwnerName(name: String) = voiceEngine.setOwnerName(name)
    fun setWelcomeGreetingMode(mode: WelcomeGreetingMode) = voiceEngine.setGreetingMode(mode)
    fun setAutoWelcomeOnStart(enabled: Boolean) = voiceEngine.setAutoWelcomeOnStart(enabled)
    fun setSeatbeltReminderEnabled(enabled: Boolean) = voiceEngine.setSeatbeltReminderEnabled(enabled)
    fun setHourlyRemindersEnabled(enabled: Boolean) = voiceEngine.setHourlyRemindersEnabled(enabled)
    fun setPersonalityLinesEnabled(enabled: Boolean) = voiceEngine.setPersonalityLinesEnabled(enabled)
    fun setVoiceSpeechRate(rate: Float) = voiceEngine.setSpeechRate(rate)
    fun setVoiceSpeechPitch(pitch: Float) = voiceEngine.setSpeechPitch(pitch)
    fun selectAiVoicePersona(voiceId: String) = voiceEngine.selectAiVoicePersona(voiceId)
    fun prepareAllAiVoices() = voiceEngine.prepareAllAiVoices()
    fun selectVoice(voiceName: String) = voiceEngine.selectAndPreviewVoice(voiceName)
    fun resetNaturalTone() = voiceEngine.resetNaturalHumanTone()
    fun attachVoiceAudio(cue: AquaVoiceCue, uri: Uri) = voiceEngine.attachCustomAudio(cue, uri)
    fun removeVoiceAudio(cue: AquaVoiceCue) = voiceEngine.removeCustomAudio(cue)
    fun importVoiceFolder(treeUri: Uri) = voiceEngine.importVoicePackFolder(treeUri)
    fun updateVoiceScript(cue: AquaVoiceCue, customText: String) = voiceEngine.updateCustomScript(cue, customText)
    fun resetVoiceScript(cue: AquaVoiceCue) = voiceEngine.resetCueScript(cue)

    override fun onCleared() {
        super.onCleared()
        headlightSyncMonitor.release()
        voiceEngine.release()
        musicController.release()
        speedTracker.stopTracking()
    }
}
