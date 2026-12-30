package com.example.media

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import com.example.data.PrefsStore
import com.example.model.AudioTrack
import com.example.model.MusicPlayerState
import com.example.model.RepeatMode
import com.example.model.SavedFolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Lightweight MediaPlayer controller tuned for 2 GB RAM car head units.
 * Respects transient audio focus (360° camera parking chimes, Maps/Waze voice prompts)
 * by ducking or temporarily pausing without stealing focus back from system apps.
 */
class CarMusicController(
    private val context: Context,
    private val prefsStore: PrefsStore,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _state = MutableStateFlow(
        MusicPlayerState(
            tracks = prefsStore.getSavedTracks(),
            folders = prefsStore.getSavedFolders(),
            shuffleEnabled = prefsStore.isShuffleEnabled(),
            repeatMode = prefsStore.getRepeatMode()
        )
    )
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    private val _discoveredFolders = MutableStateFlow<List<DiscoveredStorageFolder>>(emptyList())
    val discoveredFolders: StateFlow<List<DiscoveredStorageFolder>> = _discoveredFolders.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var pausedByTransientFocus = false
    private var hasAudioFocus = false
    private var focusRequest: AudioFocusRequest? = null
    private var noisyReceiverRegistered = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                pause()
            }
        }
    }

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                mediaPlayer?.setVolume(1.0f, 1.0f)
                if (pausedByTransientFocus) {
                    pausedByTransientFocus = false
                    resumeInternal()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                // Smoothly duck music when Google Maps/Waze announces a turn or 360 camera chimes
                mediaPlayer?.setVolume(0.22f, 0.22f)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (_state.value.isPlaying) {
                    pausedByTransientFocus = true
                    pauseInternal(abandonFocus = false)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                pausedByTransientFocus = false
                pauseInternal(abandonFocus = true)
            }
        }
    }

    init {
        val tracks = _state.value.tracks
        val lastUri = prefsStore.getLastTrackUri()
        if (tracks.isNotEmpty()) {
            val idx = tracks.indexOfFirst { it.uri == lastUri }.takeIf { it >= 0 } ?: 0
            _state.update { it.copy(currentIndex = idx) }
        }
        registerNoisyReceiver()
    }

    fun addMusicFolder(treeUri: Uri) {
        if (_state.value.isScanning) return
        scope.launch {
            _state.update { it.copy(isScanning = true, statusNote = "Scanning folder...") }
            val (folder, scannedTracks) = MusicScanner.scanFolderTree(appContext, treeUri)
            if (scannedTracks.isEmpty()) {
                _state.update {
                    it.copy(
                        isScanning = false,
                        statusNote = "No songs found in ${folder.name} — try Add Multiple Files or Scan USB"
                    )
                }
                return@launch
            }
            val updatedFolders = (_state.value.folders.filterNot { it.uri == folder.uri } + folder)
            val existingUris = _state.value.tracks.mapTo(HashSet()) { it.uri }
            val newTracks = scannedTracks.filterNot { it.uri in existingUris }
            val merged = _state.value.tracks + newTracks

            prefsStore.saveFolders(updatedFolders)
            prefsStore.saveTracks(merged)

            val shouldAutoSelect = _state.value.currentIndex < 0 && merged.isNotEmpty()
            _state.update {
                it.copy(
                    folders = updatedFolders,
                    tracks = merged,
                    currentIndex = if (shouldAutoSelect) 0 else it.currentIndex,
                    isScanning = false,
                    statusNote = "Added ${newTracks.size} songs from ${folder.name}"
                )
            }
            if (shouldAutoSelect) {
                playTrackAt(0)
            }
        }
    }

    fun scanReadableStorageFolders(fromFallbackPicker: Boolean = false) {
        if (_state.value.isScanning) return
        scope.launch {
            _state.update {
                it.copy(
                    isScanning = true,
                    statusNote = if (fromFallbackPicker) {
                        "System folder picker unavailable — scanning USB & media library..."
                    } else {
                        "Scanning USB, SD card & media library..."
                    }
                )
            }
            val found = MusicScanner.discoverReadableMusicFolders(appContext)
            _discoveredFolders.value = found
            _state.update {
                it.copy(
                    isScanning = false,
                    statusNote = if (found.isNotEmpty()) {
                        "Found ${found.size} music folder(s) — tap a folder below to load"
                    } else {
                        "No open folders visible — tap File Mgr or Add Files to pick songs"
                    }
                )
            }
        }
    }

    fun addDiscoveredFolder(folder: DiscoveredStorageFolder) {
        if (folder.preloadedTracks.isNotEmpty()) {
            if (_state.value.isScanning) return
            scope.launch {
                val saved = SavedFolder(uri = folder.path, name = folder.name)
                val updatedFolders = (_state.value.folders.filterNot { it.uri == saved.uri } + saved)
                val existingUris = _state.value.tracks.mapTo(HashSet()) { it.uri }
                val newTracks = folder.preloadedTracks.filterNot { it.uri in existingUris }
                val merged = _state.value.tracks + newTracks

                prefsStore.saveFolders(updatedFolders)
                prefsStore.saveTracks(merged)

                val shouldAutoSelect = _state.value.currentIndex < 0 && merged.isNotEmpty()
                _state.update {
                    it.copy(
                        folders = updatedFolders,
                        tracks = merged,
                        currentIndex = if (shouldAutoSelect) 0 else it.currentIndex,
                        isScanning = false,
                        statusNote = if (newTracks.isNotEmpty()) {
                            "Loaded ${newTracks.size} songs from ${folder.name}"
                        } else {
                            "All songs from ${folder.name} already in playlist"
                        }
                    )
                }
                if (shouldAutoSelect) {
                    playTrackAt(0)
                }
            }
        } else {
            addLocalMusicFolder(folder.path)
        }
    }

    fun addLocalMusicFolder(dirPath: String) {
        if (_state.value.isScanning) return
        scope.launch {
            _state.update { it.copy(isScanning = true, statusNote = "Loading songs from folder...") }
            val (folder, scannedTracks) = MusicScanner.scanLocalDirectory(dirPath)
            val updatedFolders = (_state.value.folders.filterNot { it.uri == folder.uri } + folder)
            val existingUris = _state.value.tracks.mapTo(HashSet()) { it.uri }
            val newTracks = scannedTracks.filterNot { it.uri in existingUris }
            val merged = _state.value.tracks + newTracks

            prefsStore.saveFolders(updatedFolders)
            prefsStore.saveTracks(merged)

            val shouldAutoSelect = _state.value.currentIndex < 0 && merged.isNotEmpty()
            _state.update {
                it.copy(
                    folders = updatedFolders,
                    tracks = merged,
                    currentIndex = if (shouldAutoSelect) 0 else it.currentIndex,
                    isScanning = false,
                    statusNote = "Added ${newTracks.size} songs from ${folder.name}"
                )
            }
            if (shouldAutoSelect) {
                playTrackAt(0)
            }
        }
    }

    fun reportPickerNote(note: String) {
        _state.update { it.copy(statusNote = note) }
    }

    fun addMusicFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            _state.update { it.copy(isScanning = true, statusNote = "Adding ${uris.size} files...") }
            val picked = MusicScanner.resolvePickedFiles(appContext, uris)
            val existingUris = _state.value.tracks.mapTo(HashSet()) { it.uri }
            val newTracks = picked.filterNot { it.uri in existingUris }
            val merged = _state.value.tracks + newTracks

            prefsStore.saveTracks(merged)

            val shouldAutoSelect = _state.value.currentIndex < 0 && merged.isNotEmpty()
            _state.update {
                it.copy(
                    tracks = merged,
                    currentIndex = if (shouldAutoSelect) 0 else it.currentIndex,
                    isScanning = false,
                    statusNote = if (newTracks.isNotEmpty()) "Added ${newTracks.size} songs" else "Songs already in playlist"
                )
            }
            if (shouldAutoSelect) {
                playTrackAt(0)
            }
        }
    }

    fun rescanSavedFolders() {
        val folders = _state.value.folders
        if (folders.isEmpty() || _state.value.isScanning) return
        scope.launch {
            _state.update { it.copy(isScanning = true, statusNote = "Refreshing folders...") }
            val existingUris = _state.value.tracks.mapTo(HashSet()) { it.uri }
            val discovered = ArrayList<AudioTrack>()
            folders.forEach { folder ->
                runCatching {
                    val (_, tracks) = MusicScanner.scanFolderTree(appContext, Uri.parse(folder.uri))
                    tracks.forEach { t ->
                        if (existingUris.add(t.uri)) {
                            discovered.add(t)
                        }
                    }
                }
            }
            val merged = _state.value.tracks + discovered
            prefsStore.saveTracks(merged)
            _state.update {
                it.copy(
                    tracks = merged,
                    isScanning = false,
                    statusNote = if (discovered.isNotEmpty()) "Found ${discovered.size} new songs" else "Library up to date"
                )
            }
        }
    }

    fun clearPlaylist() {
        stopPlayback()
        prefsStore.saveFolders(emptyList())
        prefsStore.saveTracks(emptyList())
        prefsStore.setLastTrackUri(null)
        _state.update {
            it.copy(
                tracks = emptyList(),
                folders = emptyList(),
                currentIndex = -1,
                isPlaying = false,
                positionMs = 0L,
                durationMs = 0L,
                statusNote = null
            )
        }
    }

    fun playTrackAt(index: Int) {
        val tracks = _state.value.tracks
        if (index !in tracks.indices) return
        val track = tracks[index]
        prefsStore.setLastTrackUri(track.uri)
        pausedByTransientFocus = false

        // Request audio focus best-effort; never abort playback on car head units whose MCU delays/denies focus.
        requestAudioFocus()

        releaseMediaPlayer()
        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            setOnCompletionListener {
                handleTrackCompleted()
            }
            setOnErrorListener { _, _, _ ->
                _state.update { it.copy(isPlaying = false, statusNote = "Skipped unreadable file") }
                true
            }
        }

        val parsed = Uri.parse(track.uri)
        val prepared = runCatching {
            if (parsed.scheme == "file" && !parsed.path.isNullOrBlank()) {
                player.setDataSource(parsed.path!!)
            } else {
                try {
                    player.setDataSource(appContext, parsed)
                } catch (_: Exception) {
                    appContext.contentResolver.openFileDescriptor(parsed, "r")?.use { pfd ->
                        player.setDataSource(pfd.fileDescriptor)
                    } ?: throw IllegalStateException("Cannot open descriptor")
                }
            }
            player.prepare()
        }.isSuccess

        if (!prepared) {
            player.release()
            _state.update {
                it.copy(
                    currentIndex = index,
                    isPlaying = false,
                    statusNote = "Cannot open ${track.title}"
                )
            }
            return
        }

        mediaPlayer = player
        val dur = player.duration.coerceAtLeast(0).toLong()
        player.start()
        _state.update {
            it.copy(
                currentIndex = index,
                isPlaying = true,
                positionMs = 0L,
                durationMs = dur,
                statusNote = null
            )
        }
        startProgressTicker()
        enrichTrackMetadataAsync(index, track)
    }

    fun togglePlayPause() {
        val current = _state.value
        if (current.tracks.isEmpty()) return
        if (current.isPlaying) {
            pause()
        } else {
            if (mediaPlayer != null && current.currentIndex in current.tracks.indices) {
                requestAudioFocus()
                resumeInternal()
            } else {
                val targetIndex = if (current.currentIndex in current.tracks.indices) current.currentIndex else 0
                playTrackAt(targetIndex)
            }
        }
    }

    fun pause() {
        pausedByTransientFocus = false
        pauseInternal(abandonFocus = true)
    }

    fun nextTrack() {
        val tracks = _state.value.tracks
        if (tracks.isEmpty()) return
        val nextIdx = if (_state.value.shuffleEnabled && tracks.size > 1) {
            var candidate = Random.nextInt(tracks.size)
            if (candidate == _state.value.currentIndex) {
                candidate = (candidate + 1) % tracks.size
            }
            candidate
        } else {
            (_state.value.currentIndex + 1) % tracks.size
        }
        playTrackAt(nextIdx)
    }

    fun previousTrack() {
        val tracks = _state.value.tracks
        if (tracks.isEmpty()) return
        if (_state.value.positionMs > 4000L) {
            seekTo(0L)
            return
        }
        val prevIdx = if (_state.value.currentIndex <= 0) tracks.lastIndex else _state.value.currentIndex - 1
        playTrackAt(prevIdx)
    }

    fun seekTo(positionMs: Long) {
        val player = mediaPlayer ?: return
        val safePos = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        runCatching {
            player.seekTo(safePos.toInt())
            _state.update { it.copy(positionMs = safePos) }
        }
    }

    fun toggleShuffle() {
        val next = !_state.value.shuffleEnabled
        prefsStore.setShuffleEnabled(next)
        _state.update { it.copy(shuffleEnabled = next) }
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
            RepeatMode.OFF -> RepeatMode.ALL
        }
        prefsStore.setRepeatMode(next)
        _state.update { it.copy(repeatMode = next) }
    }

    fun dismissStatusNote() {
        _state.update { it.copy(statusNote = null) }
    }

    private fun handleTrackCompleted() {
        val current = _state.value
        if (current.tracks.isEmpty()) return
        when (current.repeatMode) {
            RepeatMode.ONE -> playTrackAt(current.currentIndex)
            RepeatMode.ALL -> nextTrack()
            RepeatMode.OFF -> {
                if (current.currentIndex < current.tracks.lastIndex || current.shuffleEnabled) {
                    nextTrack()
                } else {
                    _state.update { it.copy(isPlaying = false, positionMs = 0L) }
                    progressJob?.cancel()
                }
            }
        }
    }

    private fun resumeInternal() {
        val player = mediaPlayer ?: return
        runCatching {
            player.setVolume(1.0f, 1.0f)
            player.start()
            _state.update { it.copy(isPlaying = true) }
            startProgressTicker()
        }
    }

    private fun pauseInternal(abandonFocus: Boolean) {
        progressJob?.cancel()
        runCatching {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        }
        if (abandonFocus) {
            abandonAudioFocus()
        }
        _state.update { it.copy(isPlaying = false) }
    }

    private fun stopPlayback() {
        progressJob?.cancel()
        releaseMediaPlayer()
        abandonAudioFocus()
    }

    private fun releaseMediaPlayer() {
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer
                if (player != null && _state.value.isPlaying) {
                    val pos = runCatching { player.currentPosition.toLong() }.getOrDefault(_state.value.positionMs)
                    val dur = runCatching { player.duration.toLong() }.getOrDefault(_state.value.durationMs)
                    _state.update {
                        it.copy(
                            positionMs = pos.coerceAtLeast(0L),
                            durationMs = dur.coerceAtLeast(0L)
                        )
                    }
                }
                delay(450L)
            }
        }
    }

    private fun enrichTrackMetadataAsync(index: Int, track: AudioTrack) {
        scope.launch {
            val metadata = withContext(Dispatchers.IO) {
                val mmr = MediaMetadataRetriever()
                try {
                    val parsed = Uri.parse(track.uri)
                    if (parsed.scheme == "file" && !parsed.path.isNullOrBlank()) {
                        mmr.setDataSource(parsed.path!!)
                    } else {
                        try {
                            mmr.setDataSource(appContext, parsed)
                        } catch (_: Exception) {
                            appContext.contentResolver.openFileDescriptor(parsed, "r")?.use { pfd ->
                                mmr.setDataSource(pfd.fileDescriptor)
                            }
                        }
                    }
                    val title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    val artist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    val dur = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    Triple(title?.trim(), artist?.trim(), dur)
                } catch (_: Exception) {
                    Triple(null, null, 0L)
                } finally {
                    runCatching { mmr.release() }
                }
            }
            val newTitle = metadata.first?.takeIf { it.isNotEmpty() } ?: track.title
            val newSub = metadata.second?.takeIf { it.isNotEmpty() } ?: track.subtitle
            val newDur = if (metadata.third > 0L) metadata.third else track.durationMs
            if (newTitle != track.title || newSub != track.subtitle || newDur != track.durationMs) {
                _state.update { current ->
                    val list = current.tracks.toMutableList()
                    if (index in list.indices && list[index].uri == track.uri) {
                        list[index] = track.copy(title = newTitle, subtitle = newSub, durationMs = newDur)
                        prefsStore.saveTracks(list)
                        current.copy(tracks = list)
                    } else {
                        current
                    }
                }
            }
        }
    }

    private fun requestAudioFocus(): Boolean {
        if (hasAudioFocus) return true
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAcceptsDelayedFocusGain(true)
                .setWillPauseWhenDucked(false)
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
            focusRequest = req
            audioManager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                focusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
        hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED ||
            result == AudioManager.AUDIOFOCUS_REQUEST_DELAYED
        return hasAudioFocus
    }

    private fun abandonAudioFocus() {
        if (!hasAudioFocus) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(focusChangeListener)
        }
        hasAudioFocus = false
    }

    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        runCatching {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(noisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                appContext.registerReceiver(noisyReceiver, filter)
            }
            noisyReceiverRegistered = true
        }
    }

    fun release() {
        stopPlayback()
        if (noisyReceiverRegistered) {
            runCatching { appContext.unregisterReceiver(noisyReceiver) }
            noisyReceiverRegistered = false
        }
    }
}
