package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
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
import com.example.system.HeadlightSyncStatus
import com.example.ui.components.AquaVoicePanel
import com.example.ui.components.CarAppsGrid
import com.example.ui.components.CarHeadlightStage
import com.example.ui.components.CockpitCardsContent
import com.example.ui.components.LiveMapPane
import com.example.ui.components.MapSplitContent
import com.example.ui.components.MusicPlayerPanel
import com.example.ui.components.NextTurnCard
import com.example.ui.components.SettingsMenuPanel
import com.example.ui.components.SpeedTripCard
import com.example.ui.components.SplitRailContent
import com.example.ui.theme.GaugeMonoFontFamily
import com.example.ui.theme.LocalCockpitPalette
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CarScreenTab {
    COCKPIT,
    MAP,
    MUSIC,
    VOICE,
    APPS,
    SETTINGS
}

@Composable
fun DashboardScreen(
    themeStyle: DashboardThemeStyle,
    themeAccent: ThemeAccent,
    headlightsOn: Boolean,
    headlightMode: HeadlightMode,
    headlightSyncStatus: HeadlightSyncStatus,
    musicState: MusicPlayerState,
    discoveredFolders: List<DiscoveredStorageFolder>,
    musicFallbackTrigger: Int,
    speedState: SpeedTripState,
    navState: NavTurnState,
    voiceState: AquaVoiceState,
    isNotificationAccessEnabled: Boolean,
    isDefaultLauncher: Boolean,
    onSelectThemeStyle: (DashboardThemeStyle) -> Unit,
    onSelectThemeAccent: (ThemeAccent) -> Unit,
    onCycleHeadlightMode: () -> Unit,
    onSetHeadlightMode: (HeadlightMode) -> Unit,
    onSetBrightnessHeadlightSync: (Boolean) -> Unit,
    onSetDuskScheduleSync: (Boolean) -> Unit,
    onOpenLauncherSettings: () -> Unit,
    onAddFolder: () -> Unit,
    onAddFiles: () -> Unit,
    onOpenFileManager: () -> Unit,
    onScanStorageFolders: () -> Unit,
    onSelectDiscoveredFolder: (DiscoveredStorageFolder) -> Unit,
    onRescanFolders: () -> Unit,
    onClearPlaylist: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSelectTrack: (Int) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onTogglePauseTrip: () -> Unit,
    onResetTrip: () -> Unit,
    onSetSpeedUnit: (SpeedUnit) -> Unit,
    onAdjustSpeedLimit: (Int) -> Unit,
    onAdjustSpeedCorrection: (Int) -> Unit,
    onSetSpeedCorrection: (Int) -> Unit,
    onToggleChime: () -> Unit,
    onSetChimeEnabled: (Boolean) -> Unit,
    onReplayWelcomeVoice: () -> Unit,
    onSpeakVoiceCue: (AquaVoiceCue) -> Unit,
    onStopVoiceSpeaking: () -> Unit,
    onSetVoiceEnabled: (Boolean) -> Unit,
    onSetOwnerName: (String) -> Unit,
    onSetGreetingMode: (WelcomeGreetingMode) -> Unit,
    onSetAutoWelcomeOnStart: (Boolean) -> Unit,
    onSetSeatbeltReminder: (Boolean) -> Unit,
    onSetHourlyReminders: (Boolean) -> Unit,
    onSetPersonalityLines: (Boolean) -> Unit,
    onSetVoiceSpeechRate: (Float) -> Unit,
    onSetVoiceSpeechPitch: (Float) -> Unit,
    onSelectAiVoicePersona: (String) -> Unit,
    onPrepareAllAiVoices: () -> Unit,
    onSelectVoice: (String) -> Unit,
    onResetNaturalTone: () -> Unit,
    onOpenSystemTtsSettings: () -> Unit,
    onAttachVoiceAudio: (AquaVoiceCue) -> Unit,
    onRemoveVoiceAudio: (AquaVoiceCue) -> Unit,
    onImportVoiceFolder: () -> Unit,
    onUpdateVoiceScript: (AquaVoiceCue, String) -> Unit,
    onResetVoiceScript: (AquaVoiceCue) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onLaunchMaps: () -> Unit,
    onLaunchWaze: () -> Unit,
    onSearchDestination: (String) -> Unit,
    onLaunchPhone: () -> Unit,
    onLaunchRadio: () -> Unit,
    onLaunchVideo: () -> Unit,
    onLaunchCamera: () -> Unit,
    onLaunchPackage: (String) -> Unit
) {
    val palette = LocalCockpitPalette.current
    var activeTab by rememberSaveable { mutableStateOf(CarScreenTab.COCKPIT) }
    var hasPlayedStartupAnim by rememberSaveable { mutableStateOf(false) }
    val startupAnim = remember { Animatable(if (hasPlayedStartupAnim) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (!hasPlayedStartupAnim) {
            startupAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
            )
            hasPlayedStartupAnim = true
        }
    }

    LaunchedEffect(musicFallbackTrigger) {
        if (musicFallbackTrigger > 0) {
            activeTab = CarScreenTab.MUSIC
        }
    }

    val p = startupAnim.value
    val topBarAlpha = (p * 1.8f).coerceIn(0f, 1f)
    val stageProgress = ((p - 0.08f) / 0.72f).coerceIn(0f, 1f)
    val dockProgress = ((p - 0.16f) / 0.74f).coerceIn(0f, 1f)

    BackHandler(enabled = activeTab != CarScreenTab.COCKPIT) {
        activeTab = CarScreenTab.COCKPIT
    }
    BackHandler(enabled = activeTab == CarScreenTab.COCKPIT) {
        // Consume back press when DriveDash acts as the Car Home Launcher
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Clean Top Bar (Home + Date | Centered Clock | Night/Day + Apps + Settings)
            CarTopStatusBar(
                headlightsOn = headlightsOn,
                headlightMode = headlightMode,
                voiceEnabled = voiceState.enabled,
                isVoiceSpeaking = voiceState.isSpeaking,
                isOnHome = activeTab == CarScreenTab.COCKPIT,
                isOnVoice = activeTab == CarScreenTab.VOICE,
                isOnSettings = activeTab == CarScreenTab.SETTINGS,
                onHomeClick = { activeTab = CarScreenTab.COCKPIT },
                onCycleHeadlightMode = onCycleHeadlightMode,
                onOpenVoice = {
                    activeTab = if (activeTab == CarScreenTab.VOICE) CarScreenTab.COCKPIT else CarScreenTab.VOICE
                },
                onOpenApps = {
                    activeTab = if (activeTab == CarScreenTab.APPS) CarScreenTab.COCKPIT else CarScreenTab.APPS
                },
                onOpenSettings = {
                    activeTab = if (activeTab == CarScreenTab.SETTINGS) CarScreenTab.COCKPIT else CarScreenTab.SETTINGS
                },
                modifier = Modifier.graphicsLayer {
                    alpha = topBarAlpha
                    translationY = (1f - topBarAlpha) * -14f
                }
            )

            // 2. Main Widescreen Car Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .graphicsLayer {
                        alpha = stageProgress
                        val scale = 0.975f + (0.025f * stageProgress)
                        scaleX = scale
                        scaleY = scale
                    }
            ) {
                when (activeTab) {
                    CarScreenTab.COCKPIT -> {
                        Crossfade(
                            targetState = themeStyle,
                            animationSpec = tween(220),
                            label = "themeStyleTransition"
                        ) { style ->
                            when (style) {
                                DashboardThemeStyle.STUDIO_HERO -> {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        CarHeadlightStage(
                                            headlightsOn = headlightsOn,
                                            onCycleHeadlightMode = onCycleHeadlightMode,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        SpeedTripCard(
                                            state = speedState,
                                            headlightsOn = headlightsOn,
                                            onRequestLocationPermission = onRequestLocationPermission,
                                            onResetTrip = onResetTrip,
                                            onAdjustSpeedLimit = onAdjustSpeedLimit,
                                            onToggleChime = onToggleChime,
                                            onCycleHeadlightMode = onCycleHeadlightMode,
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .fillMaxWidth(0.36f)
                                                .padding(start = 6.dp)
                                                .clip(RoundedCornerShape(24.dp))
                                                .background(palette.surface.copy(alpha = 0.86f))
                                                .border(1.dp, palette.border, RoundedCornerShape(24.dp))
                                                .padding(16.dp)
                                        )
                                        NextTurnCard(
                                            navState = navState,
                                            isNotificationAccessEnabled = isNotificationAccessEnabled,
                                            onOpenNotificationSettings = onOpenNotificationSettings,
                                            onLaunchMaps = onLaunchMaps,
                                            onLaunchWaze = onLaunchWaze,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 6.dp, end = 6.dp)
                                        )
                                    }
                                }

                                DashboardThemeStyle.COCKPIT_CARDS -> {
                                    CockpitCardsContent(
                                        headlightsOn = headlightsOn,
                                        musicState = musicState,
                                        speedState = speedState,
                                        navState = navState,
                                        isNotificationAccessEnabled = isNotificationAccessEnabled,
                                        onCycleHeadlightMode = onCycleHeadlightMode,
                                        onRequestLocationPermission = onRequestLocationPermission,
                                        onResetTrip = onResetTrip,
                                        onAdjustSpeedLimit = onAdjustSpeedLimit,
                                        onOpenNotificationSettings = onOpenNotificationSettings,
                                        onLaunchMaps = onLaunchMaps,
                                        onLaunchWaze = onLaunchWaze,
                                        onOpenMusic = { activeTab = CarScreenTab.MUSIC },
                                        onAddFolder = onAddFolder,
                                        onAddFiles = onAddFiles,
                                        onTogglePlayPause = onTogglePlayPause,
                                        onPreviousTrack = onPreviousTrack,
                                        onNextTrack = onNextTrack,
                                        onSeekTo = onSeekTo
                                    )
                                }

                                DashboardThemeStyle.SPLIT_RAIL -> {
                                    SplitRailContent(
                                        headlightsOn = headlightsOn,
                                        musicState = musicState,
                                        speedState = speedState,
                                        navState = navState,
                                        isNotificationAccessEnabled = isNotificationAccessEnabled,
                                        onCycleHeadlightMode = onCycleHeadlightMode,
                                        onRequestLocationPermission = onRequestLocationPermission,
                                        onResetTrip = onResetTrip,
                                        onAdjustSpeedLimit = onAdjustSpeedLimit,
                                        onOpenNotificationSettings = onOpenNotificationSettings,
                                        onLaunchMaps = onLaunchMaps,
                                        onLaunchWaze = onLaunchWaze,
                                        onOpenMap = { activeTab = CarScreenTab.MAP },
                                        onOpenMusic = { activeTab = CarScreenTab.MUSIC },
                                        onAddFolder = onAddFolder,
                                        onAddFiles = onAddFiles,
                                        onTogglePlayPause = onTogglePlayPause,
                                        onPreviousTrack = onPreviousTrack,
                                        onNextTrack = onNextTrack,
                                        onSeekTo = onSeekTo,
                                        onLaunchPhone = onLaunchPhone,
                                        onLaunchRadio = onLaunchRadio,
                                        onLaunchVideo = onLaunchVideo,
                                        onOpenApps = { activeTab = CarScreenTab.APPS },
                                        onOpenSettings = { activeTab = CarScreenTab.SETTINGS }
                                    )
                                }

                                DashboardThemeStyle.MAP_SPLIT -> {
                                    MapSplitContent(
                                        headlightsOn = headlightsOn,
                                        musicState = musicState,
                                        speedState = speedState,
                                        navState = navState,
                                        isNotificationAccessEnabled = isNotificationAccessEnabled,
                                        onCycleHeadlightMode = onCycleHeadlightMode,
                                        onRequestLocationPermission = onRequestLocationPermission,
                                        onResetTrip = onResetTrip,
                                        onAdjustSpeedLimit = onAdjustSpeedLimit,
                                        onOpenNotificationSettings = onOpenNotificationSettings,
                                        onLaunchMaps = onLaunchMaps,
                                        onLaunchWaze = onLaunchWaze,
                                        onOpenMap = { activeTab = CarScreenTab.MAP },
                                        onSearchDestination = onSearchDestination,
                                        onOpenMusic = { activeTab = CarScreenTab.MUSIC },
                                        onAddFolder = onAddFolder,
                                        onTogglePlayPause = onTogglePlayPause,
                                        onPreviousTrack = onPreviousTrack,
                                        onNextTrack = onNextTrack,
                                        onSeekTo = onSeekTo,
                                        onLaunchRadio = onLaunchRadio,
                                        onLaunchPhone = onLaunchPhone,
                                        onLaunchCamera = onLaunchCamera,
                                        onOpenApps = { activeTab = CarScreenTab.APPS },
                                        onOpenSettings = { activeTab = CarScreenTab.SETTINGS }
                                    )
                                }
                            }
                        }
                    }

                    CarScreenTab.MAP -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                                .border(1.dp, palette.border, RoundedCornerShape(24.dp))
                        ) {
                            LiveMapPane(
                                latitude = speedState.latitude,
                                longitude = speedState.longitude,
                                headingDegrees = speedState.headingDegrees,
                                hasBearing = speedState.hasBearing,
                                hasLocationFix = speedState.hasLocationFix,
                                headlightsOn = headlightsOn,
                                onSearchDestination = onSearchDestination,
                                onOpenFullMaps = onLaunchMaps,
                                hasLocationPermission = speedState.hasPermission,
                                onRequestLocationPermission = onRequestLocationPermission,
                                modifier = Modifier.fillMaxSize()
                            )

                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.surface.copy(alpha = 0.94f))
                                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                                        .clickable { activeTab = CarScreenTab.COCKPIT }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                        .testTag("map_back_cockpit_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back to Cockpit",
                                        tint = palette.accentCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Cockpit",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    CarScreenTab.MUSIC -> {
                        MusicPlayerPanel(
                            state = musicState,
                            discoveredFolders = discoveredFolders,
                            onAddFolder = onAddFolder,
                            onAddFiles = onAddFiles,
                            onOpenFileManager = onOpenFileManager,
                            onScanStorageFolders = onScanStorageFolders,
                            onSelectDiscoveredFolder = onSelectDiscoveredFolder,
                            onRescanFolders = onRescanFolders,
                            onClearPlaylist = onClearPlaylist,
                            onTogglePlayPause = onTogglePlayPause,
                            onPrevious = onPreviousTrack,
                            onNext = onNextTrack,
                            onSeekTo = onSeekTo,
                            onSelectTrack = onSelectTrack,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    CarScreenTab.VOICE -> {
                        AquaVoicePanel(
                            state = voiceState,
                            onClose = { activeTab = CarScreenTab.COCKPIT },
                            onReplayWelcome = onReplayWelcomeVoice,
                            onSpeakCue = onSpeakVoiceCue,
                            onStopSpeaking = onStopVoiceSpeaking,
                            onSetEnabled = onSetVoiceEnabled,
                            onSetOwnerName = onSetOwnerName,
                            onSetGreetingMode = onSetGreetingMode,
                            onSetAutoWelcomeOnStart = onSetAutoWelcomeOnStart,
                            onSetSeatbeltReminder = onSetSeatbeltReminder,
                            onSetHourlyReminders = onSetHourlyReminders,
                            onSetPersonalityLines = onSetPersonalityLines,
                            onSetSpeechRate = onSetVoiceSpeechRate,
                            onSetSpeechPitch = onSetVoiceSpeechPitch,
                            onSelectAiVoicePersona = onSelectAiVoicePersona,
                            onPrepareAllAiVoices = onPrepareAllAiVoices,
                            onSelectVoice = onSelectVoice,
                            onResetNaturalTone = onResetNaturalTone,
                            onOpenSystemTtsSettings = onOpenSystemTtsSettings,
                            onAttachAudio = onAttachVoiceAudio,
                            onRemoveAudio = onRemoveVoiceAudio,
                            onImportVoiceFolder = onImportVoiceFolder,
                            onUpdateScript = onUpdateVoiceScript,
                            onResetScript = onResetVoiceScript,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    CarScreenTab.APPS -> {
                        CarAppsGrid(
                            onLaunchPackage = onLaunchPackage,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    CarScreenTab.SETTINGS -> {
                        SettingsMenuPanel(
                            themeStyle = themeStyle,
                            themeAccent = themeAccent,
                            headlightMode = headlightMode,
                            headlightSyncStatus = headlightSyncStatus,
                            speedUnit = speedState.speedUnit,
                            speedLimitDisplay = speedState.speedLimitDisplay,
                            speedCorrectionKmh = speedState.speedCorrectionKmh,
                            chimeEnabled = speedState.chimeEnabled,
                            isNavSyncEnabled = isNotificationAccessEnabled,
                            isDefaultLauncher = isDefaultLauncher,
                            voiceEnabled = voiceState.enabled,
                            voiceOwnerName = voiceState.ownerName,
                            onClose = { activeTab = CarScreenTab.COCKPIT },
                            onSelectThemeStyle = onSelectThemeStyle,
                            onSelectThemeAccent = onSelectThemeAccent,
                            onSelectHeadlightMode = onSetHeadlightMode,
                            onSetBrightnessHeadlightSync = onSetBrightnessHeadlightSync,
                            onSetDuskScheduleSync = onSetDuskScheduleSync,
                            onOpenLauncherSettings = onOpenLauncherSettings,
                            onSelectSpeedUnit = onSetSpeedUnit,
                            onAdjustSpeedLimit = onAdjustSpeedLimit,
                            onAdjustSpeedCorrection = onAdjustSpeedCorrection,
                            onSetSpeedCorrection = onSetSpeedCorrection,
                            onToggleChime = onSetChimeEnabled,
                            onToggleVoice = onSetVoiceEnabled,
                            onOpenVoiceStudio = { activeTab = CarScreenTab.VOICE },
                            onOpenNotificationSettings = onOpenNotificationSettings,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // 3. Bottom Car Head-Unit Dock (hidden on Split Rail & Map Split cockpit home which use side rail)
            val usesSideRail = themeStyle == DashboardThemeStyle.SPLIT_RAIL ||
                themeStyle == DashboardThemeStyle.MAP_SPLIT
            if (activeTab != CarScreenTab.COCKPIT || !usesSideRail) {
                CarBottomDock(
                    musicState = musicState,
                    activeTab = activeTab,
                    onOpenMusic = {
                        activeTab = if (activeTab == CarScreenTab.MUSIC) CarScreenTab.COCKPIT else CarScreenTab.MUSIC
                    },
                    onAddFolder = onAddFolder,
                    onAddFiles = onAddFiles,
                    onTogglePlayPause = onTogglePlayPause,
                    onPreviousTrack = onPreviousTrack,
                    onNextTrack = onNextTrack,
                    onLaunchNavigation = {
                        activeTab = if (activeTab == CarScreenTab.MAP) CarScreenTab.COCKPIT else CarScreenTab.MAP
                    },
                    onLaunchVideo = onLaunchVideo,
                    onLaunchPhone = onLaunchPhone,
                    onLaunchRadio = onLaunchRadio,
                    onOpenSettings = {
                        activeTab = if (activeTab == CarScreenTab.SETTINGS) CarScreenTab.COCKPIT else CarScreenTab.SETTINGS
                    },
                    onOpenApps = {
                        activeTab = if (activeTab == CarScreenTab.APPS) CarScreenTab.COCKPIT else CarScreenTab.APPS
                    },
                    modifier = Modifier.graphicsLayer {
                        alpha = dockProgress
                        translationY = (1f - dockProgress) * 18f
                    }
                )
            }
        }

        // Non-blocking cockpit ignition horizon light sweep (unmounts cleanly after 560ms)
        if (!hasPlayedStartupAnim && p < 1f) {
            val sweepAlpha = kotlin.math.sin(p * kotlin.math.PI.toFloat()).coerceIn(0f, 1f) * 0.55f
            val accentColor = palette.accentCyan
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width > 1f) {
                    val centerX = size.width * p
                    val bandWidth = size.width * 0.42f
                    val y = size.height * 0.08f
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, accentColor.copy(alpha = sweepAlpha), Color.Transparent),
                            startX = centerX - bandWidth / 2f,
                            endX = centerX + bandWidth / 2f
                        ),
                        start = Offset((centerX - bandWidth / 2f).coerceAtLeast(0f), y),
                        end = Offset((centerX + bandWidth / 2f).coerceAtMost(size.width), y),
                        strokeWidth = 3.dp.toPx()
                    )
                }
            }
        }
    }
}

@Composable
private fun CarTopStatusBar(
    headlightsOn: Boolean,
    headlightMode: HeadlightMode,
    voiceEnabled: Boolean,
    isVoiceSpeaking: Boolean,
    isOnHome: Boolean,
    isOnVoice: Boolean,
    isOnSettings: Boolean,
    onHomeClick: () -> Unit,
    onCycleHeadlightMode: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    var clockStr by remember { mutableStateOf(formatCarClock()) }
    var dateStr by remember { mutableStateOf(formatCarDate()) }

    LaunchedEffect(Unit) {
        while (true) {
            clockStr = formatCarClock()
            dateStr = formatCarDate()
            delay(15_000L)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
    ) {
        // Left: Large Home Pill + Date
        Row(
            modifier = Modifier.align(Alignment.CenterStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (isOnHome) palette.accentCyan.copy(alpha = 0.2f) else palette.surfaceElevated)
                    .border(
                        width = if (isOnHome) 1.5.dp else 1.dp,
                        color = if (isOnHome) palette.accentCyan else palette.border,
                        shape = CircleShape
                    )
                    .clickable(onClick = onHomeClick)
                    .testTag("home_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Home,
                    contentDescription = "Cockpit Home",
                    tint = if (isOnHome) palette.accentCyan else palette.textPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = dateStr,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                color = palette.textSecondary
            )
        }

        // Center: Prominent Digital Car Clock
        Text(
            text = clockStr,
            fontFamily = GaugeMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 27.sp,
            color = palette.textPrimary,
            modifier = Modifier.align(Alignment.Center)
        )

        // Right: Larger 9-inch friendly Aqua Voice Pill + Night/Day Pill + Apps + Settings
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        if (isVoiceSpeaking || isOnVoice) palette.accentCyan.copy(alpha = 0.24f)
                        else palette.surfaceElevated
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (isVoiceSpeaking || isOnVoice) palette.accentCyan else palette.border,
                        shape = RoundedCornerShape(24.dp)
                    )
                    .clickable(onClick = onOpenVoice)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("aqua_voice_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isVoiceSpeaking) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(palette.speedSafe)
                    )
                }
                Icon(
                    imageVector = Icons.Filled.RecordVoiceOver,
                    contentDescription = stringResource(R.string.cd_aqua_voice),
                    tint = if (voiceEnabled) palette.accentCyan else palette.textSecondary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = if (isVoiceSpeaking) "AQUA • SPEAKING" else "AQUA",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isVoiceSpeaking || isOnVoice) palette.accentCyan else palette.textPrimary
                )
            }

            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        if (headlightsOn) palette.accentCyan.copy(alpha = 0.16f)
                        else palette.surfaceElevated
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (headlightsOn) palette.accentCyan.copy(alpha = 0.65f) else palette.accentAmber.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(24.dp)
                    )
                    .clickable(onClick = onCycleHeadlightMode)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("headlights_toggle_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (headlightsOn) Icons.Filled.DarkMode else Icons.Outlined.WbSunny,
                    contentDescription = stringResource(R.string.cd_headlights_toggle),
                    tint = if (headlightsOn) palette.accentCyan else palette.accentAmber,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = when (headlightMode) {
                        HeadlightMode.AUTO -> if (headlightsOn) "NIGHT" else "DAY"
                        HeadlightMode.ON -> "NIGHT"
                        HeadlightMode.OFF -> "DAY"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.textPrimary
                )
                if (headlightMode == HeadlightMode.AUTO) {
                    Text(
                        text = "AUTO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (headlightsOn) palette.accentCyan else palette.accentAmber,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.background.copy(alpha = 0.65f))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenApps)
                    .testTag("apps_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Apps,
                    contentDescription = "Apps",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isOnSettings) palette.accentCyan.copy(alpha = 0.2f) else palette.surfaceElevated)
                    .border(
                        width = if (isOnSettings) 1.5.dp else 1.dp,
                        color = if (isOnSettings) palette.accentCyan else palette.border,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable(onClick = onOpenSettings)
                    .testTag("settings_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    tint = if (isOnSettings) palette.accentCyan else palette.textPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun CarBottomDock(
    musicState: MusicPlayerState,
    activeTab: CarScreenTab,
    onOpenMusic: () -> Unit,
    onAddFolder: () -> Unit,
    onAddFiles: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onLaunchNavigation: () -> Unit,
    onLaunchVideo: () -> Unit,
    onLaunchPhone: () -> Unit,
    onLaunchRadio: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val shape = RoundedCornerShape(20.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(76.dp)
            .clip(shape)
            .background(palette.surface.copy(alpha = 0.94f))
            .border(1.dp, palette.border, shape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(0.41f)
                .fillMaxHeight()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceElevated)
                    .clickable(onClick = onOpenMusic),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.LibraryMusic,
                    contentDescription = "Open Music Player",
                    tint = palette.accentCyan
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenMusic)
            ) {
                Text(
                    text = "NOW PLAYING",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accentCyan
                )
                Text(
                    text = musicState.currentTrack?.title ?: "Add folder or songs",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = musicState.currentTrack?.subtitle ?: "${musicState.tracks.size} tracks",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (musicState.tracks.isEmpty()) {
                IconButton(
                    onClick = onAddFolder,
                    modifier = Modifier.size(48.dp).minimumInteractiveComponentSize().testTag("dock_add_folder")
                ) {
                    Icon(Icons.Filled.CreateNewFolder, contentDescription = "Add Folder", tint = palette.accentCyan, modifier = Modifier.size(24.dp))
                }
                IconButton(
                    onClick = onAddFiles,
                    modifier = Modifier.size(48.dp).minimumInteractiveComponentSize().testTag("dock_add_files")
                ) {
                    Icon(Icons.Filled.AudioFile, contentDescription = "Add Files", tint = palette.textPrimary, modifier = Modifier.size(24.dp))
                }
            } else {
                IconButton(
                    onClick = onPreviousTrack,
                    modifier = Modifier.size(48.dp).minimumInteractiveComponentSize().testTag("dock_prev")
                ) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(R.string.cd_previous_track), tint = palette.textPrimary, modifier = Modifier.size(26.dp))
                }
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(palette.accentCyan)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("dock_play_pause"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (musicState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                IconButton(
                    onClick = onNextTrack,
                    modifier = Modifier.size(48.dp).minimumInteractiveComponentSize().testTag("dock_next")
                ) {
                    Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.cd_next_track), tint = palette.textPrimary, modifier = Modifier.size(26.dp))
                }
            }
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight(0.7f)
                .background(palette.border)
        )

        Row(
            modifier = Modifier
                .weight(0.59f)
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            DockNavItem(
                label = "Map",
                icon = Icons.Filled.Navigation,
                selected = activeTab == CarScreenTab.MAP,
                onClick = onLaunchNavigation,
                testTag = "dock_navigation"
            )
            DockNavItem(
                label = "Music",
                icon = Icons.Filled.LibraryMusic,
                selected = activeTab == CarScreenTab.MUSIC,
                onClick = onOpenMusic,
                testTag = "dock_music"
            )
            DockNavItem(
                label = "Video",
                icon = Icons.Filled.PlayCircleOutline,
                selected = false,
                onClick = onLaunchVideo,
                testTag = "dock_video"
            )
            DockNavItem(
                label = "Phone",
                icon = Icons.Filled.Phone,
                selected = false,
                onClick = onLaunchPhone,
                testTag = "dock_phone"
            )
            DockNavItem(
                label = "Radio",
                icon = Icons.Filled.Radio,
                selected = false,
                onClick = onLaunchRadio,
                testTag = "dock_radio"
            )
            DockNavItem(
                label = "Settings",
                icon = Icons.Filled.Settings,
                selected = activeTab == CarScreenTab.SETTINGS,
                onClick = onOpenSettings,
                testTag = "dock_settings"
            )
            DockNavItem(
                label = "Apps",
                icon = Icons.Filled.Apps,
                selected = activeTab == CarScreenTab.APPS,
                onClick = onOpenApps,
                testTag = "dock_apps"
            )
        }
    }
}

@Composable
private fun DockNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalCockpitPalette.current
    Column(
        modifier = Modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) palette.accentCyan.copy(alpha = 0.2f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) palette.accentCyan else palette.textPrimary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) palette.accentCyan else palette.textSecondary,
            maxLines = 1
        )
    }
}

private fun formatCarClock(): String {
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
}

private fun formatCarDate(): String {
    return SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
}
