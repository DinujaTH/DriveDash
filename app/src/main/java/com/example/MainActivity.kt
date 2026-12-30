package com.example

import android.Manifest
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.animation.doOnEnd
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.model.AquaVoiceCue
import com.example.ui.DashboardScreen
import com.example.ui.theme.DriveDashTheme
import com.example.viewmodel.DashboardViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: DashboardViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                val fadeOut = ObjectAnimator.ofFloat(splashScreenView, View.ALPHA, 1f, 0f)
                val targetView = splashScreenView.iconView ?: splashScreenView
                val scaleX = ObjectAnimator.ofFloat(targetView, View.SCALE_X, 1f, 1.16f)
                val scaleY = ObjectAnimator.ofFloat(targetView, View.SCALE_Y, 1f, 1.16f)
                AnimatorSet().apply {
                    playTogether(fadeOut, scaleX, scaleY)
                    duration = 260L
                    interpolator = AccelerateDecelerateInterpolator()
                    doOnEnd { splashScreenView.remove() }
                    start()
                }
            }
        }
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        viewModel.onConfigurationChanged(resources.configuration)

        setContent {
            val themeStyle by viewModel.themeStyle.collectAsStateWithLifecycle()
            val themeAccent by viewModel.themeAccent.collectAsStateWithLifecycle()
            val headlightsOn by viewModel.isHeadlightsOn.collectAsStateWithLifecycle()
            val headlightMode by viewModel.headlightMode.collectAsStateWithLifecycle()
            val headlightSyncStatus by viewModel.headlightSyncStatus.collectAsStateWithLifecycle()
            val musicState by viewModel.musicState.collectAsStateWithLifecycle()
            val discoveredFolders by viewModel.discoveredFolders.collectAsStateWithLifecycle()
            val speedState by viewModel.speedState.collectAsStateWithLifecycle()
            val navState by viewModel.navTurnState.collectAsStateWithLifecycle()
            val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
            val isNavSyncEnabled by viewModel.isNotificationAccessEnabled.collectAsStateWithLifecycle()
            val isDefaultLauncher by viewModel.isDefaultLauncher.collectAsStateWithLifecycle()

            var pendingVoiceCueTarget by remember { mutableStateOf<AquaVoiceCue?>(null) }
            var musicFallbackTrigger by remember { mutableIntStateOf(0) }

            LaunchedEffect(Unit) {
                viewModel.notifyDashboardStarted()
                viewModel.scanUsbAndInternalFolders(fromFallbackPicker = false)
            }

            val folderPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree()
            ) { uri: Uri? ->
                if (uri != null) {
                    viewModel.addMusicFolder(uri)
                } else {
                    viewModel.scanUsbAndInternalFolders(fromFallbackPicker = true)
                    musicFallbackTrigger++
                }
            }

            val multiFilePickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenMultipleDocuments()
            ) { uris: List<Uri> ->
                if (uris.isNotEmpty()) {
                    viewModel.addMusicFiles(uris)
                }
            }

            val legacyAudioFilesLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { result ->
                val data = result.data ?: return@rememberLauncherForActivityResult
                val collected = mutableListOf<Uri>()
                val clipData = data.clipData
                if (clipData != null) {
                    for (i in 0 until clipData.itemCount) {
                        clipData.getItemAt(i)?.uri?.let { collected.add(it) }
                    }
                } else {
                    data.data?.let { collected.add(it) }
                }
                if (collected.isNotEmpty()) {
                    viewModel.addMusicFiles(collected)
                }
            }

            val voiceCueAudioPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                val cue = pendingVoiceCueTarget
                pendingVoiceCueTarget = null
                if (uri != null && cue != null) {
                    viewModel.attachVoiceAudio(cue, uri)
                }
            }

            val voiceFolderPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree()
            ) { uri: Uri? ->
                if (uri != null) {
                    viewModel.importVoiceFolder(uri)
                }
            }

            val locationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { _ ->
                viewModel.refreshSystemPermissions()
            }

            DriveDashTheme(headlightsOn = headlightsOn, themeAccent = themeAccent) {
                DashboardScreen(
                    themeStyle = themeStyle,
                    themeAccent = themeAccent,
                    headlightsOn = headlightsOn,
                    headlightMode = headlightMode,
                    headlightSyncStatus = headlightSyncStatus,
                    musicState = musicState,
                    discoveredFolders = discoveredFolders,
                    musicFallbackTrigger = musicFallbackTrigger,
                    speedState = speedState,
                    navState = navState,
                    voiceState = voiceState,
                    isNotificationAccessEnabled = isNavSyncEnabled,
                    isDefaultLauncher = isDefaultLauncher,
                    onSelectThemeStyle = viewModel::setThemeStyle,
                    onSelectThemeAccent = viewModel::setThemeAccent,
                    onCycleHeadlightMode = viewModel::cycleHeadlightMode,
                    onSetHeadlightMode = viewModel::setHeadlightMode,
                    onSetBrightnessHeadlightSync = viewModel::setBrightnessHeadlightSync,
                    onSetDuskScheduleSync = viewModel::setDuskScheduleSync,
                    onOpenLauncherSettings = { openDefaultLauncherSettings() },
                    onAddFolder = {
                        val launched = runCatching { folderPickerLauncher.launch(null) }.isSuccess
                        if (!launched) {
                            viewModel.scanUsbAndInternalFolders(fromFallbackPicker = true)
                            musicFallbackTrigger++
                        }
                    },
                    onAddFiles = {
                        val safLaunched = runCatching {
                            multiFilePickerLauncher.launch(
                                arrayOf("audio/*", "application/ogg", "application/octet-stream")
                            )
                        }.isSuccess
                        if (!safLaunched) {
                            val legacyAny = Intent(Intent.ACTION_GET_CONTENT).apply {
                                type = "*/*"
                                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                                addCategory(Intent.CATEGORY_OPENABLE)
                            }
                            if (runCatching { legacyAudioFilesLauncher.launch(legacyAny) }.isFailure) {
                                viewModel.scanUsbAndInternalFolders(fromFallbackPicker = true)
                                viewModel.reportMusicPickerNote(
                                    "File picker unavailable on this car player — tap a detected USB/Media folder below."
                                )
                                musicFallbackTrigger++
                            }
                        }
                    },
                    onOpenFileManager = {
                        val legacyAny = Intent(Intent.ACTION_GET_CONTENT).apply {
                            type = "*/*"
                            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                            addCategory(Intent.CATEGORY_OPENABLE)
                        }
                        if (runCatching { legacyAudioFilesLauncher.launch(legacyAny) }.isFailure) {
                            viewModel.scanUsbAndInternalFolders(fromFallbackPicker = true)
                            viewModel.reportMusicPickerNote(
                                "File manager unavailable — tap a detected USB/Media folder below."
                            )
                            musicFallbackTrigger++
                        }
                    },
                    onScanStorageFolders = { viewModel.scanUsbAndInternalFolders(fromFallbackPicker = false) },
                    onSelectDiscoveredFolder = viewModel::addDiscoveredFolder,
                    onRescanFolders = viewModel::rescanFolders,
                    onClearPlaylist = viewModel::clearPlaylist,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onPreviousTrack = viewModel::previousTrack,
                    onNextTrack = viewModel::nextTrack,
                    onSeekTo = viewModel::seekTo,
                    onSelectTrack = viewModel::playTrackAt,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onRequestLocationPermission = {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    },
                    onTogglePauseTrip = viewModel::togglePauseTrip,
                    onResetTrip = viewModel::resetTrip,
                    onSetSpeedUnit = viewModel::setSpeedUnit,
                    onAdjustSpeedLimit = viewModel::adjustSpeedLimit,
                    onAdjustSpeedCorrection = viewModel::adjustSpeedCorrectionKmh,
                    onSetSpeedCorrection = viewModel::setSpeedCorrectionKmh,
                    onToggleChime = viewModel::toggleChime,
                    onSetChimeEnabled = viewModel::setChimeEnabled,
                    onReplayWelcomeVoice = viewModel::replayWelcomeVoice,
                    onSpeakVoiceCue = viewModel::speakVoiceCue,
                    onStopVoiceSpeaking = viewModel::stopVoiceSpeaking,
                    onSetVoiceEnabled = viewModel::setVoiceEnabled,
                    onSetOwnerName = viewModel::setOwnerName,
                    onSetGreetingMode = viewModel::setWelcomeGreetingMode,
                    onSetAutoWelcomeOnStart = viewModel::setAutoWelcomeOnStart,
                    onSetSeatbeltReminder = viewModel::setSeatbeltReminderEnabled,
                    onSetHourlyReminders = viewModel::setHourlyRemindersEnabled,
                    onSetPersonalityLines = viewModel::setPersonalityLinesEnabled,
                    onSetVoiceSpeechRate = viewModel::setVoiceSpeechRate,
                    onSetVoiceSpeechPitch = viewModel::setVoiceSpeechPitch,
                    onSelectAiVoicePersona = viewModel::selectAiVoicePersona,
                    onPrepareAllAiVoices = viewModel::prepareAllAiVoices,
                    onSelectVoice = viewModel::selectVoice,
                    onResetNaturalTone = viewModel::resetNaturalTone,
                    onOpenSystemTtsSettings = { openSystemTtsSettings() },
                    onAttachVoiceAudio = { cue ->
                        pendingVoiceCueTarget = cue
                        if (runCatching { voiceCueAudioPickerLauncher.launch(arrayOf("audio/*")) }.isFailure) {
                            viewModel.reportMusicPickerNote("System audio picker not available on this car unit.")
                        }
                    },
                    onRemoveVoiceAudio = viewModel::removeVoiceAudio,
                    onImportVoiceFolder = {
                        if (runCatching { voiceFolderPickerLauncher.launch(null) }.isFailure) {
                            viewModel.reportMusicPickerNote("Folder picker not available on this car unit.")
                        }
                    },
                    onUpdateVoiceScript = viewModel::updateVoiceScript,
                    onResetVoiceScript = viewModel::resetVoiceScript,
                    onOpenNotificationSettings = { openNotificationListenerSettings() },
                    onLaunchMaps = { launchNavigationApp("com.google.android.apps.maps") },
                    onLaunchWaze = { launchNavigationApp("com.waze") },
                    onSearchDestination = { query -> launchNavigationQuery(query) },
                    onLaunchPhone = { launchPhoneDialer() },
                    onLaunchRadio = { launchMatchingHeadUnitApp("radio", "fm") },
                    onLaunchVideo = { launchMatchingHeadUnitApp("video", "player", "youtube") },
                    onLaunchCamera = { launchMatchingHeadUnitApp("avm", "360", "camera", "car") },
                    onLaunchPackage = { pkg -> launchPackage(pkg) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemPermissions()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        viewModel.onConfigurationChanged(newConfig)
    }

    private fun openDefaultLauncherSettings() {
        val homeSettingsIntent = Intent(Settings.ACTION_HOME_SETTINGS)
        if (runCatching { startActivity(homeSettingsIntent) }.isSuccess) return

        val defaultAppsIntent = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
        if (runCatching { startActivity(defaultAppsIntent) }.isSuccess) return

        val homePicker = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        runCatching {
            startActivity(Intent.createChooser(homePicker, "Set DriveDash as Default Car Launcher"))
        }
    }

    private fun openNotificationListenerSettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
    }

    private fun openSystemTtsSettings() {
        val ttsIntent = Intent("com.android.settings.TTS_SETTINGS")
        if (runCatching { startActivity(ttsIntent) }.isFailure) {
            runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
    }

    private fun launchNavigationApp(packageName: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            runCatching { startActivity(launchIntent) }
        } else {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")))
            }
        }
    }

    private fun launchNavigationQuery(query: String) {
        val encoded = Uri.encode(query)
        val navIntent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$encoded"))
            .setPackage("com.google.android.apps.maps")
        val started = runCatching { startActivity(navIntent) }.isSuccess
        if (!started) {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")))
            }
        }
    }

    private fun launchPhoneDialer() {
        runCatching {
            startActivity(Intent(Intent.ACTION_DIAL))
        }
    }

    private fun launchMatchingHeadUnitApp(vararg keywords: String) {
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = runCatching { packageManager.queryIntentActivities(mainIntent, 0) }.getOrNull().orEmpty()
        val match = apps.firstOrNull { info ->
            val pkg = info.activityInfo.packageName.lowercase()
            val lbl = info.loadLabel(packageManager).toString().lowercase()
            keywords.any { kw -> kw in pkg || kw in lbl }
        }
        if (match != null) {
            launchPackage(match.activityInfo.packageName)
        }
    }

    private fun launchPackage(packageName: String) {
        packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
            runCatching { startActivity(intent) }
        }
    }
}
