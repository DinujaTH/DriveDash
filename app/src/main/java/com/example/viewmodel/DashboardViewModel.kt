package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PrefsStore
import com.example.location.GpsSpeedTripTracker
import com.example.media.CarMusicController
import com.example.model.DashboardThemeStyle
import com.example.model.HeadlightMode
import com.example.model.MusicPlayerState
import com.example.model.NavTurnState
import com.example.model.SpeedTripState
import com.example.model.SpeedUnit
import com.example.model.ThemeAccent
import com.example.service.NavTurnBus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsStore = PrefsStore(application)
    private val musicController = CarMusicController(application, prefsStore, viewModelScope)
    private val speedTracker = GpsSpeedTripTracker(application, prefsStore, viewModelScope)

    private val _systemNightMode = MutableStateFlow(false)
    private val _headlightMode = MutableStateFlow(prefsStore.getHeadlightMode())
    val headlightMode: StateFlow<HeadlightMode> = _headlightMode.asStateFlow()

    private val _themeStyle = MutableStateFlow(prefsStore.getThemeStyle())
    val themeStyle: StateFlow<DashboardThemeStyle> = _themeStyle.asStateFlow()

    private val _themeAccent = MutableStateFlow(prefsStore.getThemeAccent())
    val themeAccent: StateFlow<ThemeAccent> = _themeAccent.asStateFlow()

    val isHeadlightsOn: StateFlow<Boolean> = combine(
        _systemNightMode,
        _headlightMode
    ) { sysNight, mode ->
        when (mode) {
            HeadlightMode.AUTO -> sysNight
            HeadlightMode.ON -> true
            HeadlightMode.OFF -> false
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _isNotificationAccessEnabled = MutableStateFlow(
        NavTurnBus.isNotificationAccessEnabled(application)
    )
    val isNotificationAccessEnabled: StateFlow<Boolean> = _isNotificationAccessEnabled.asStateFlow()

    val musicState: StateFlow<MusicPlayerState> = musicController.state
    val speedState: StateFlow<SpeedTripState> = speedTracker.state
    val navTurnState: StateFlow<NavTurnState> = NavTurnBus.turnState

    fun setSystemNightMode(isNight: Boolean) {
        _systemNightMode.value = isNight
    }

    fun refreshSystemPermissions() {
        speedTracker.refreshPermissionAndStart()
        _isNotificationAccessEnabled.value = NavTurnBus.isNotificationAccessEnabled(getApplication())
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
    fun setChimeEnabled(enabled: Boolean) = speedTracker.setChimeEnabled(enabled)
    fun toggleChime() = speedTracker.setChimeEnabled(!speedState.value.chimeEnabled)

    override fun onCleared() {
        super.onCleared()
        musicController.release()
        speedTracker.stopTracking()
    }
}
