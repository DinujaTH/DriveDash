package com.example

import android.Manifest
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.DashboardScreen
import com.example.ui.theme.DriveDashTheme
import com.example.viewmodel.DashboardViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: DashboardViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        updateSystemNightState(resources.configuration)

        setContent {
            val themeStyle by viewModel.themeStyle.collectAsStateWithLifecycle()
            val themeAccent by viewModel.themeAccent.collectAsStateWithLifecycle()
            val headlightsOn by viewModel.isHeadlightsOn.collectAsStateWithLifecycle()
            val headlightMode by viewModel.headlightMode.collectAsStateWithLifecycle()
            val musicState by viewModel.musicState.collectAsStateWithLifecycle()
            val speedState by viewModel.speedState.collectAsStateWithLifecycle()
            val navState by viewModel.navTurnState.collectAsStateWithLifecycle()
            val isNavSyncEnabled by viewModel.isNotificationAccessEnabled.collectAsStateWithLifecycle()

            val folderPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree()
            ) { uri: Uri? ->
                if (uri != null) {
                    viewModel.addMusicFolder(uri)
                }
            }

            val multiFilePickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenMultipleDocuments()
            ) { uris: List<Uri> ->
                if (uris.isNotEmpty()) {
                    viewModel.addMusicFiles(uris)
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
                    musicState = musicState,
                    speedState = speedState,
                    navState = navState,
                    isNotificationAccessEnabled = isNavSyncEnabled,
                    onSelectThemeStyle = viewModel::setThemeStyle,
                    onSelectThemeAccent = viewModel::setThemeAccent,
                    onCycleHeadlightMode = viewModel::cycleHeadlightMode,
                    onSetHeadlightMode = viewModel::setHeadlightMode,
                    onAddFolder = { folderPickerLauncher.launch(null) },
                    onAddFiles = { multiFilePickerLauncher.launch(arrayOf("audio/*")) },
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
                    onToggleChime = viewModel::toggleChime,
                    onSetChimeEnabled = viewModel::setChimeEnabled,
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
        updateSystemNightState(newConfig)
    }

    private fun updateSystemNightState(config: Configuration) {
        val nightMask = config.uiMode and Configuration.UI_MODE_NIGHT_MASK
        viewModel.setSystemNightMode(nightMask == Configuration.UI_MODE_NIGHT_YES)
    }

    private fun openNotificationListenerSettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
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
