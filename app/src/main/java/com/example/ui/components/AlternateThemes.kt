package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MusicPlayerState
import com.example.model.NavTurnState
import com.example.model.SpeedTripState
import com.example.model.SpeedUnit
import com.example.ui.theme.GaugeMonoFontFamily
import com.example.ui.theme.LocalCockpitPalette
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Theme 2: Cockpit Cards — 3-panel automotive layout with radial segmented tick gauge,
 * centered Orange Toyota Aqua + Next Turn card, and featured Music Player card.
 */
@Composable
fun CockpitCardsContent(
    headlightsOn: Boolean,
    musicState: MusicPlayerState,
    speedState: SpeedTripState,
    navState: NavTurnState,
    isNotificationAccessEnabled: Boolean,
    onCycleHeadlightMode: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onResetTrip: () -> Unit,
    onAdjustSpeedLimit: (Int) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onLaunchMaps: () -> Unit,
    onLaunchWaze: () -> Unit,
    onOpenMusic: () -> Unit,
    onAddFolder: () -> Unit,
    onAddFiles: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left Card: Radial Tick Speedometer + Trip / Drive / Heading
        Column(
            modifier = Modifier
                .weight(0.32f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(22.dp))
                .background(palette.surface.copy(alpha = 0.94f))
                .border(1.dp, palette.border, RoundedCornerShape(22.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SPEED", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(3.dp, Color(0xFFDC2626), CircleShape)
                        .clickable { onAdjustSpeedLimit(10) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${speedState.speedLimitDisplay}",
                        fontFamily = GaugeMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color(0xFF0F172A)
                    )
                }
            }

            if (!speedState.hasPermission) {
                Button(
                    onClick = onRequestLocationPermission,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentCyan),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.GpsFixed, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Enable GPS", color = Color.White)
                }
            } else {
                RadialTickGauge(
                    speedState = speedState,
                    modifier = Modifier.size(164.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(color = palette.border.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CompactStat("TRIP", fmtDist(speedState.tripDistanceMeters, speedState.speedUnit), Modifier.clickable(onClick = onResetTrip))
                    CompactStat("DRIVE", fmtTime(speedState.driveTimeSeconds))
                    CompactStat("HEADING", if (speedState.hasBearing) fmtHead(speedState.headingDegrees) else "--")
                }
            }
        }

        // Center Column: Next Turn Banner + Orange Toyota Aqua Spotlight Card
        Column(
            modifier = Modifier
                .weight(0.36f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NextTurnCard(
                navState = navState,
                isNotificationAccessEnabled = isNotificationAccessEnabled,
                onOpenNotificationSettings = onOpenNotificationSettings,
                onLaunchMaps = onLaunchMaps,
                onLaunchWaze = onLaunchWaze,
                modifier = Modifier.fillMaxWidth()
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.surface.copy(alpha = 0.94f))
                    .border(1.dp, palette.border, RoundedCornerShape(22.dp))
            ) {
                CarHeadlightStage(
                    headlightsOn = headlightsOn,
                    onCycleHeadlightMode = onCycleHeadlightMode,
                    compactCentered = true,
                    modifier = Modifier.fillMaxSize()
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (headlightsOn) Icons.Filled.Highlight else Icons.Outlined.WbSunny,
                        contentDescription = null,
                        tint = if (headlightsOn) palette.speedSafe else palette.accentAmber,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (headlightsOn) "Toyota Aqua • Lights On" else "Toyota Aqua • Daylight",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textPrimary
                    )
                }
            }
        }

        // Right Card: Featured Music Player Card
        FeaturedMusicCard(
            musicState = musicState,
            onOpenMusic = onOpenMusic,
            onAddFolder = onAddFolder,
            onAddFiles = onAddFiles,
            onTogglePlayPause = onTogglePlayPause,
            onPreviousTrack = onPreviousTrack,
            onNextTrack = onNextTrack,
            onSeekTo = onSeekTo,
            modifier = Modifier
                .weight(0.32f)
                .fillMaxHeight()
        )
    }
}

/**
 * Theme 3: Split Rail — Left vertical car launcher rail + 2-column Aqua/Speed + Turn/Music cards.
 */
@Composable
fun SplitRailContent(
    headlightsOn: Boolean,
    musicState: MusicPlayerState,
    speedState: SpeedTripState,
    navState: NavTurnState,
    isNotificationAccessEnabled: Boolean,
    onCycleHeadlightMode: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onResetTrip: () -> Unit,
    onAdjustSpeedLimit: (Int) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onLaunchMaps: () -> Unit,
    onLaunchWaze: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenMusic: () -> Unit,
    onAddFolder: () -> Unit,
    onAddFiles: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onLaunchPhone: () -> Unit,
    onLaunchRadio: () -> Unit,
    onLaunchVideo: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Vertical Side Launcher Rail (9-inch car screen friendly)
        Column(
            modifier = Modifier
                .width(80.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(22.dp))
                .background(palette.surface.copy(alpha = 0.96f))
                .border(1.dp, palette.border, RoundedCornerShape(22.dp))
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RailIconBtn(Icons.Filled.Home, "Home", true, Modifier.weight(1f).fillMaxWidth()) {}
            RailIconBtn(Icons.Filled.Navigation, "Map", false, Modifier.weight(1f).fillMaxWidth(), onOpenMap)
            RailIconBtn(Icons.Filled.LibraryMusic, "Music", false, Modifier.weight(1f).fillMaxWidth(), onOpenMusic)
            RailIconBtn(Icons.Filled.Phone, "Phone", false, Modifier.weight(1f).fillMaxWidth(), onLaunchPhone)
            RailIconBtn(Icons.Filled.Radio, "Radio", false, Modifier.weight(1f).fillMaxWidth(), onLaunchRadio)
            RailIconBtn(Icons.Filled.PlayCircleOutline, "Video", false, Modifier.weight(1f).fillMaxWidth(), onLaunchVideo)
            RailIconBtn(Icons.Filled.Apps, "Apps", false, Modifier.weight(1f).fillMaxWidth(), onOpenApps)
            RailIconBtn(Icons.Filled.Settings, "Settings", false, Modifier.weight(1f).fillMaxWidth(), onOpenSettings)
        }

        // Left-Center Column: Aqua Spotlight + Speed/Trip Card
        Column(
            modifier = Modifier
                .weight(0.47f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.55f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.surface.copy(alpha = 0.94f))
                    .border(1.dp, palette.border, RoundedCornerShape(22.dp))
            ) {
                CarHeadlightStage(
                    headlightsOn = headlightsOn,
                    onCycleHeadlightMode = onCycleHeadlightMode,
                    compactCentered = true,
                    modifier = Modifier.fillMaxSize()
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (headlightsOn) Icons.Filled.Highlight else Icons.Outlined.WbSunny,
                        contentDescription = null,
                        tint = if (headlightsOn) palette.speedSafe else palette.accentAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (headlightsOn) "Headlights on" else "Daylight",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (headlightsOn) palette.speedSafe else palette.textPrimary
                    )
                }
            }

            // Speed & Trip Telemetry Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.45f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.surface.copy(alpha = 0.94f))
                    .border(1.dp, palette.border, RoundedCornerShape(22.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (!speedState.hasPermission) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("GPS Speed & Trip", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Button(
                            onClick = onRequestLocationPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accentCyan)
                        ) {
                            Text("Enable GPS", color = Color.White)
                        }
                    }
                } else {
                    val disp = if (speedState.speedUnit == SpeedUnit.MPH) speedState.speedKmh * 0.621371f else speedState.speedKmh
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column {
                            Text(
                                text = disp.roundToInt().toString(),
                                fontFamily = GaugeMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 54.sp,
                                color = if (speedState.isOverLimit) palette.speedAlert else palette.textPrimary
                            )
                            Text(speedState.speedUnit.label, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(3.5.dp, Color(0xFFDC2626), CircleShape)
                                .clickable { onAdjustSpeedLimit(10) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${speedState.speedLimitDisplay}",
                                fontFamily = GaugeMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color(0xFF0F172A)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.End) {
                        CompactStat("TRIP", fmtDist(speedState.tripDistanceMeters, speedState.speedUnit), Modifier.clickable(onClick = onResetTrip))
                        CompactStat("DRIVE", fmtTime(speedState.driveTimeSeconds))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable(onClick = onResetTrip)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Reset trip", tint = palette.textSecondary, modifier = Modifier.size(13.dp))
                            Text("Reset", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                    }
                }
            }
        }

        // Right Column: Next Turn Banner + Full Music Deck
        Column(
            modifier = Modifier
                .weight(0.53f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NextTurnCard(
                navState = navState,
                isNotificationAccessEnabled = isNotificationAccessEnabled,
                onOpenNotificationSettings = onOpenNotificationSettings,
                onLaunchMaps = onLaunchMaps,
                onLaunchWaze = onLaunchWaze,
                modifier = Modifier.fillMaxWidth()
            )

            FeaturedMusicCard(
                musicState = musicState,
                onOpenMusic = onOpenMusic,
                onAddFolder = onAddFolder,
                onAddFiles = onAddFiles,
                onTogglePlayPause = onTogglePlayPause,
                onPreviousTrack = onPreviousTrack,
                onNextTrack = onNextTrack,
                onSeekTo = onSeekTo,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

@Composable
private fun RadialTickGauge(
    speedState: SpeedTripState,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val disp = if (speedState.speedUnit == SpeedUnit.MPH) speedState.speedKmh * 0.621371f else speedState.speedKmh
    val maxScale = if (speedState.speedUnit == SpeedUnit.MPH) 120f else 180f
    val fraction = (disp / maxScale).coerceIn(0f, 1f)
    val totalTicks = 32
    val litTicks = (fraction * totalTicks).roundToInt()

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension * 0.46f
            val innerR = size.minDimension * 0.36f
            val startDeg = 135f
            val sweepDeg = 270f

            for (i in 0 until totalTicks) {
                val t = i.toFloat() / (totalTicks - 1)
                val angleRad = ((startDeg + sweepDeg * t) * PI / 180.0)
                val sx = cx + (innerR * cos(angleRad)).toFloat()
                val sy = cy + (innerR * sin(angleRad)).toFloat()
                val ex = cx + (outerR * cos(angleRad)).toFloat()
                val ey = cy + (outerR * sin(angleRad)).toFloat()
                val color = when {
                    i >= litTicks -> palette.border.copy(alpha = 0.7f)
                    speedState.isOverLimit -> palette.speedAlert
                    else -> palette.accentCyan
                }
                drawLine(
                    color = color,
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = disp.roundToInt().toString(),
                fontFamily = GaugeMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 42.sp,
                color = if (speedState.isOverLimit) palette.speedAlert else palette.textPrimary
            )
            Text(
                text = speedState.speedUnit.label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun FeaturedMusicCard(
    musicState: MusicPlayerState,
    onOpenMusic: () -> Unit,
    onAddFolder: () -> Unit,
    onAddFiles: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val currentTrack = musicState.currentTrack

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(palette.surface.copy(alpha = 0.94f))
            .border(1.dp, palette.border, RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenMusic),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.LibraryMusic, contentDescription = null, tint = palette.accentCyan, modifier = Modifier.size(28.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("NOW PLAYING", style = MaterialTheme.typography.labelSmall, color = palette.accentCyan)
                Text(
                    text = currentTrack?.title ?: "No Track Selected",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = currentTrack?.subtitle ?: "${musicState.tracks.size} songs • Tap for queue",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column {
            val dur = musicState.durationMs.coerceAtLeast(1L)
            val frac = (musicState.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            Slider(
                value = if (currentTrack != null && musicState.durationMs > 0L) frac else 0f,
                onValueChange = { if (currentTrack != null && musicState.durationMs > 0L) onSeekTo((it * musicState.durationMs).toLong()) },
                enabled = currentTrack != null && musicState.durationMs > 0L,
                colors = SliderDefaults.colors(
                    thumbColor = palette.accentCyan,
                    activeTrackColor = palette.accentCyan,
                    inactiveTrackColor = palette.border
                ),
                modifier = Modifier.fillMaxWidth().height(26.dp)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(fmtMs(musicState.positionMs), style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Text(fmtMs(musicState.durationMs), style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(onClick = onPreviousTrack, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", tint = palette.textPrimary, modifier = Modifier.size(30.dp))
            }
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(palette.accentCyan)
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (musicState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = "Play or pause",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
            IconButton(onClick = onNextTrack, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = palette.textPrimary, modifier = Modifier.size(30.dp))
            }
        }

        // Quick Add Folder / Add Multiple Files row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceElevated)
                    .clickable(onClick = onAddFolder)
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.CreateNewFolder, contentDescription = null, tint = palette.accentCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Folder", style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceElevated)
                    .clickable(onClick = onAddFiles)
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.AudioFile, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Files", style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
            }
        }
    }
}

@Composable
private fun RailIconBtn(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalCockpitPalette.current
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) palette.accentCyan.copy(alpha = 0.22f) else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) palette.accentCyan.copy(alpha = 0.55f) else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) palette.accentCyan else palette.textPrimary,
            modifier = Modifier.size(23.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) palette.accentCyan else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
private fun CompactStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontFamily = GaugeMonoFontFamily), color = palette.textPrimary)
    }
}

private fun fmtDist(meters: Double, unit: SpeedUnit): String {
    return if (unit == SpeedUnit.MPH) String.format(Locale.US, "%.1f mi", meters / 1609.344)
    else String.format(Locale.US, "%.1f km", meters / 1000.0)
}

private fun fmtTime(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return if (h > 0) String.format(Locale.US, "%d:%02d h", h, m) else "$m min"
}

private fun fmtHead(deg: Float): String {
    val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val idx = (((deg + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)
    return "${dirs[idx]} ${deg.roundToInt()}°"
}

private fun fmtMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val s = ms / 1000L
    return String.format(Locale.US, "%d:%02d", s / 60L, s % 60L)
}

/**
 * Theme 4: Map Split — Exact layout from the user's reference screenshot:
 * Left vertical icon rail + Left half System/Car/Speed/Trip details + Right half Full Live Map
 * with floating bottom Music mini-player and Next Turn card.
 */
@Composable
fun MapSplitContent(
    headlightsOn: Boolean,
    musicState: MusicPlayerState,
    speedState: SpeedTripState,
    navState: NavTurnState,
    isNotificationAccessEnabled: Boolean,
    onCycleHeadlightMode: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onResetTrip: () -> Unit,
    onAdjustSpeedLimit: (Int) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onLaunchMaps: () -> Unit,
    onLaunchWaze: () -> Unit,
    onOpenMap: () -> Unit,
    onSearchDestination: (String) -> Unit,
    onOpenMusic: () -> Unit,
    onAddFolder: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onLaunchRadio: () -> Unit,
    onLaunchPhone: () -> Unit,
    onLaunchCamera: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Left Vertical System Launcher Rail (9-inch car screen friendly)
        Column(
            modifier = Modifier
                .width(80.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(22.dp))
                .background(palette.surface.copy(alpha = 0.96f))
                .border(1.dp, palette.border, RoundedCornerShape(22.dp))
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RailIconBtn(Icons.Filled.Home, "Home", true, Modifier.weight(1f).fillMaxWidth()) {}
            RailIconBtn(Icons.Filled.Navigation, "Map", false, Modifier.weight(1f).fillMaxWidth(), onOpenMap)
            RailIconBtn(Icons.Filled.LibraryMusic, "Music", false, Modifier.weight(1f).fillMaxWidth(), onOpenMusic)
            RailIconBtn(Icons.Filled.Phone, "Phone", false, Modifier.weight(1f).fillMaxWidth(), onLaunchPhone)
            RailIconBtn(Icons.Filled.Radio, "Radio", false, Modifier.weight(1f).fillMaxWidth(), onLaunchRadio)
            RailIconBtn(Icons.Filled.CameraAlt, "Camera", false, Modifier.weight(1f).fillMaxWidth(), onLaunchCamera)
            RailIconBtn(Icons.Filled.Apps, "Apps", false, Modifier.weight(1f).fillMaxWidth(), onOpenApps)
        }

        // 2. Center Telemetry Deck: Car Showcase + Digital Speed & LED Bar + Trip/Headlight Tiles
        Column(
            modifier = Modifier
                .weight(0.41f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.surface.copy(alpha = 0.96f))
                .border(1.dp, palette.border, RoundedCornerShape(24.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Orange Toyota Aqua showcase with status pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.background.copy(alpha = 0.55f))
                    .border(1.dp, palette.border.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            ) {
                CarHeadlightStage(
                    headlightsOn = headlightsOn,
                    onCycleHeadlightMode = onCycleHeadlightMode,
                    compactCentered = true,
                    modifier = Modifier.fillMaxSize()
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surface.copy(alpha = 0.85f))
                        .border(1.dp, palette.border.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        .clickable(onClick = onCycleHeadlightMode)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (headlightsOn) palette.speedSafe else palette.accentAmber)
                    )
                    Text(
                        text = if (headlightsOn) "AQUA • LIGHTS ON" else "AQUA • DAYLIGHT",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                }
            }

            // Speed + Circular Speed Limit + Segmented LED Speed Bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (!speedState.hasPermission) {
                        Column {
                            Text("Speed • GPS Off", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            Text("-- ${speedState.speedUnit.label}", style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary)
                        }
                        Button(
                            onClick = onRequestLocationPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accentCyan),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Enable GPS", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        val disp = if (speedState.speedUnit == SpeedUnit.MPH) speedState.speedKmh * 0.621371f else speedState.speedKmh
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (speedState.isGpsFixActive) palette.speedSafe else palette.accentAmber)
                                )
                                Text(
                                    text = if (speedState.isGpsFixActive) "GPS LOCKED" else "ACQUIRING GPS",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = palette.textSecondary
                                )
                            }
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = disp.roundToInt().toString(),
                                    fontFamily = GaugeMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 50.sp,
                                    lineHeight = 52.sp,
                                    color = if (speedState.isOverLimit) palette.speedAlert else palette.textPrimary
                                )
                                Text(
                                    text = speedState.speedUnit.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                            }
                        }

                        // Circular Speed Limit Sign
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(4.dp, Color(0xFFDC2626), CircleShape)
                                .clickable { onAdjustSpeedLimit(10) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${speedState.speedLimitDisplay}",
                                fontFamily = GaugeMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color(0xFF0F172A)
                            )
                        }
                    }
                }

                // Segmented LED speed indicator strip
                val disp = if (speedState.speedUnit == SpeedUnit.MPH) speedState.speedKmh * 0.621371f else speedState.speedKmh
                val maxScale = if (speedState.speedUnit == SpeedUnit.MPH) 120f else 180f
                val activeSegments = if (speedState.hasPermission) {
                    ((disp / maxScale).coerceIn(0f, 1f) * 18).roundToInt()
                } else 0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    for (i in 0 until 18) {
                        val lit = i < activeSegments
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    when {
                                        !lit -> palette.border.copy(alpha = 0.5f)
                                        speedState.isOverLimit -> palette.speedAlert
                                        else -> palette.accentCyan
                                    }
                                )
                        )
                    }
                }
            }

            // Bottom 2 System Detail Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.border.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                        .clickable(onClick = onResetTrip)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("TRIP & DRIVE", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = palette.textSecondary)
                        Icon(Icons.Filled.Refresh, contentDescription = "Reset trip", tint = palette.accentCyan, modifier = Modifier.size(14.dp))
                    }
                    Text(
                        text = fmtDist(speedState.tripDistanceMeters, speedState.speedUnit),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = GaugeMonoFontFamily),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${fmtTime(speedState.driveTimeSeconds)} • Tap reset",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.accentAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.border.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                        .clickable(onClick = onCycleHeadlightMode)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("HEADLIGHTS", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = palette.textSecondary)
                        Icon(
                            imageVector = if (headlightsOn) Icons.Filled.Highlight else Icons.Outlined.WbSunny,
                            contentDescription = null,
                            tint = if (headlightsOn) palette.speedSafe else palette.accentAmber,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = if (headlightsOn) "Lights On" else "Daylight",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (headlightsOn) palette.speedSafe else palette.textPrimary
                    )
                    Text(
                        text = if (speedState.hasBearing) "Heading ${fmtHead(speedState.headingDegrees)}" else "Limit ${speedState.speedLimitDisplay} ${speedState.speedUnit.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 3. Right Interactive Live Map with Sleek Compact Floating Music & Turn HUD
        Box(
            modifier = Modifier
                .weight(0.59f)
                .fillMaxHeight()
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

            // Sleek Compact Bottom HUD Row so >80% of map remains open & readable
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                val currentTrack = musicState.currentTrack
                Row(
                    modifier = Modifier
                        .weight(0.56f)
                        .heightIn(min = 64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.surface.copy(alpha = 0.94f))
                        .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(palette.accentCyan)
                            .clickable(onClick = onOpenMusic),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.LibraryMusic, contentDescription = "Open Music", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenMusic)
                    ) {
                        Text(
                            text = currentTrack?.title ?: "Car Audio",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentTrack?.subtitle ?: if (musicState.tracks.isEmpty()) "Tap to scan USB / add" else "${musicState.tracks.size} songs",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (musicState.tracks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.surfaceElevated)
                                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenMusic)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Music", style = MaterialTheme.typography.labelSmall, color = palette.accentCyan)
                        }
                    } else {
                        IconButton(
                            onClick = onPreviousTrack,
                            modifier = Modifier.size(40.dp).minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(palette.accentCyan)
                                .clickable(onClick = onTogglePlayPause),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (musicState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = "Play or pause",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        IconButton(
                            onClick = onNextTrack,
                            modifier = Modifier.size(40.dp).minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                        }
                    }
                }

                NextTurnCard(
                    navState = navState,
                    isNotificationAccessEnabled = isNotificationAccessEnabled,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onLaunchMaps = onLaunchMaps,
                    onLaunchWaze = onLaunchWaze,
                    modifier = Modifier.weight(0.44f)
                )
            }
        }
    }
}


