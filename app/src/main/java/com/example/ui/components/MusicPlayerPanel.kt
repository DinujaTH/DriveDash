package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.media.DiscoveredStorageFolder
import com.example.model.AudioTrack
import com.example.model.MusicPlayerState
import com.example.model.RepeatMode
import com.example.ui.theme.LocalCockpitPalette
import java.util.Locale

/**
 * Widescreen 2-column Car Head-Unit Music Player:
 * Left: Large driver-safe Now Playing deck
 * Right: Add Folder (entire USB/SD directory), Add Files (batch multi-select), and Queue
 */
@Composable
fun MusicPlayerPanel(
    state: MusicPlayerState,
    discoveredFolders: List<DiscoveredStorageFolder>,
    onAddFolder: () -> Unit,
    onAddFiles: () -> Unit,
    onOpenFileManager: () -> Unit,
    onScanStorageFolders: () -> Unit,
    onSelectDiscoveredFolder: (DiscoveredStorageFolder) -> Unit,
    onRescanFolders: () -> Unit,
    onClearPlaylist: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSelectTrack: (Int) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val shape = RoundedCornerShape(22.dp)

    Row(
        modifier = modifier
            .fillMaxSize()
            .clip(shape)
            .background(palette.surface.copy(alpha = 0.94f))
            .border(1.dp, palette.border, shape)
            .padding(14.dp)
            .testTag("music_player_panel"),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Left Column: Now Playing Deck
        val currentTrack = state.currentTrack
        Column(
            modifier = Modifier
                .weight(0.45f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.surfaceElevated)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.border, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.LibraryMusic,
                        contentDescription = null,
                        tint = palette.accentCyan,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accentCyan
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = currentTrack?.title ?: "No Song Selected",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = currentTrack?.subtitle ?: "Add a music folder or files",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val duration = state.durationMs.coerceAtLeast(1L)
                val progress = (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                Slider(
                    value = if (currentTrack != null && state.durationMs > 0L) progress else 0f,
                    onValueChange = { frac ->
                        if (currentTrack != null && state.durationMs > 0L) {
                            onSeekTo((frac * state.durationMs).toLong())
                        }
                    },
                    enabled = currentTrack != null && state.durationMs > 0L,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accentCyan,
                        activeTrackColor = palette.accentCyan,
                        inactiveTrackColor = palette.border
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatMillis(state.positionMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Text(
                        text = formatMillis(state.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                }
            }

            // Large Driver-Friendly Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("shuffle_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (state.shuffleEnabled) palette.accentCyan else palette.textSecondary
                    )
                }
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier.size(52.dp).minimumInteractiveComponentSize().testTag("prev_track_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous_track),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(palette.accentCyan)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier.size(52.dp).minimumInteractiveComponentSize().testTag("next_track_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }
                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("repeat_button")
                ) {
                    Icon(
                        imageVector = if (state.repeatMode == RepeatMode.ONE) {
                            Icons.Filled.RepeatOne
                        } else {
                            Icons.Filled.Repeat
                        },
                        contentDescription = "Repeat mode",
                        tint = if (state.repeatMode == RepeatMode.OFF) palette.textSecondary else palette.accentCyan
                    )
                }
            }
        }

        // Right Column: Batch Folder / Multi-File Import + Track Queue
        Column(
            modifier = Modifier
                .weight(0.55f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Playlist (${state.tracks.size} songs)",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${state.folders.size} music folder(s) linked",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (state.folders.isNotEmpty()) {
                        IconButton(
                            onClick = onRescanFolders,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("rescan_folders_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Rescan folders", tint = palette.textSecondary)
                        }
                    }
                    if (state.tracks.isNotEmpty()) {
                        IconButton(
                            onClick = onClearPlaylist,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("clear_playlist_button")
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear playlist", tint = palette.textSecondary)
                        }
                    }
                }
            }

            // Prominent Add Folder + Add Files + File Manager + Scan USB / Media Library
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onAddFolder,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentCyan),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("add_music_folder_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CreateNewFolder,
                        contentDescription = stringResource(R.string.cd_add_folder),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Folder", color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = onAddFiles,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("add_music_files_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AudioFile,
                        contentDescription = stringResource(R.string.cd_add_files),
                        tint = palette.accentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Files", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = onOpenFileManager,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("open_file_manager_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Folder,
                        contentDescription = "Open File Manager",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("File Mgr", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = onScanStorageFolders,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("scan_storage_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Scan USB or media library",
                        tint = palette.accentAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Scan USB", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }

            if (discoveredFolders.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.accentCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Detected USB / Media Folders (Tap to Load)",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentCyan
                    )
                    discoveredFolders.take(5).forEach { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.surface)
                                .clickable { onSelectDiscoveredFolder(folder) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .minimumInteractiveComponentSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Folder, contentDescription = null, tint = palette.accentAmber, modifier = Modifier.size(18.dp))
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${folder.trackCount} songs • Load",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = palette.accentCyan
                            )
                        }
                    }
                }
            }

            if (state.isScanning) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = palette.accentCyan
                    )
                    Text(
                        text = state.statusNote ?: "Scanning folder...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                }
            } else if (!state.statusNote.isNullOrBlank()) {
                Text(
                    text = state.statusNote,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.accentCyan,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (state.tracks.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceElevated.copy(alpha = 0.6f))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Folder,
                        contentDescription = null,
                        tint = palette.accentCyan,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Load songs from USB, SD, or internal folder",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Use Add Music Folder to import an entire directory at once, or Add Multiple Files to select many songs together.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(
                        items = state.tracks,
                        key = { _, track -> track.uri }
                    ) { index, track ->
                        TrackRow(
                            track = track,
                            isSelected = index == state.currentIndex,
                            isPlaying = index == state.currentIndex && state.isPlaying,
                            onClick = { onSelectTrack(index) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackRow(
    track: AudioTrack,
    isSelected: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalCockpitPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) palette.accentCyan.copy(alpha = 0.16f) else palette.surfaceElevated.copy(alpha = 0.65f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .minimumInteractiveComponentSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Filled.GraphicEq else Icons.Filled.AudioFile,
            contentDescription = null,
            tint = if (isSelected) palette.accentCyan else palette.textSecondary,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isSelected) palette.accentCyan else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatMillis(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
