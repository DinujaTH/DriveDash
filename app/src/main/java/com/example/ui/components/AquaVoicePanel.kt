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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AquaAiVoicePersona
import com.example.model.AquaCueCategory
import com.example.model.AquaVoiceCue
import com.example.model.AquaVoiceState
import com.example.model.WelcomeGreetingMode
import com.example.ui.theme.LocalCockpitPalette
import java.util.Locale

@Composable
fun AquaVoicePanel(
    state: AquaVoiceState,
    onClose: () -> Unit,
    onReplayWelcome: () -> Unit,
    onSpeakCue: (AquaVoiceCue) -> Unit,
    onStopSpeaking: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onSetOwnerName: (String) -> Unit,
    onSetGreetingMode: (WelcomeGreetingMode) -> Unit,
    onSetAutoWelcomeOnStart: (Boolean) -> Unit,
    onSetSeatbeltReminder: (Boolean) -> Unit,
    onSetHourlyReminders: (Boolean) -> Unit,
    onSetPersonalityLines: (Boolean) -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetSpeechPitch: (Float) -> Unit,
    onSelectAiVoicePersona: (String) -> Unit,
    onPrepareAllAiVoices: () -> Unit,
    onSelectVoice: (String) -> Unit,
    onResetNaturalTone: () -> Unit,
    onOpenSystemTtsSettings: () -> Unit,
    onAttachAudio: (AquaVoiceCue) -> Unit,
    onRemoveAudio: (AquaVoiceCue) -> Unit,
    onImportVoiceFolder: () -> Unit,
    onUpdateScript: (AquaVoiceCue, String) -> Unit,
    onResetScript: (AquaVoiceCue) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val panelShape = RoundedCornerShape(22.dp)
    var selectedCategory by remember { mutableStateOf<AquaCueCategory?>(null) }
    var editingCue by remember { mutableStateOf<AquaVoiceCue?>(null) }
    var ownerDraft by remember(state.ownerName) { mutableStateOf(state.ownerName) }

    val filteredCues = remember(selectedCategory) {
        if (selectedCategory == null) AquaVoiceCue.entries
        else AquaVoiceCue.entries.filter { it.category == selectedCategory }
    }
    val cachedCount = state.cachedAiCues.size
    val totalCues = AquaVoiceCue.entries.size

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(panelShape)
            .background(palette.surface.copy(alpha = 0.96f))
            .border(1.dp, palette.border, panelShape)
            .padding(16.dp)
            .testTag("aqua_voice_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(palette.surfaceElevated)
                        .minimumInteractiveComponentSize()
                        .testTag("voice_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to dashboard",
                        tint = palette.textPrimary
                    )
                }
                Column {
                    Text(
                        text = "Aqua Personal Companion • Toyota Aqua S Limited",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${state.activeVoiceLabel} • $cachedCount/$totalCues cached offline • Pace ${String.format(Locale.US, "%.2fx", state.speechRate)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.isSpeaking) {
                    Button(
                        onClick = onStopSpeaking,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.speedAlert),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("voice_stop_button")
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Stop", color = Color.White)
                    }
                }
                Button(
                    onClick = onReplayWelcome,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentCyan),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("voice_replay_welcome_button")
                ) {
                    Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Test Welcome", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Two-Column Widescreen Layout
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // LEFT COLUMN: Companion Voice Selection, Cache Prep, Tone & Triggers
            Column(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surfaceElevated.copy(alpha = 0.7f))
                    .border(1.dp, palette.border.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Aqua Voice Companion", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Text("Warm, relaxed, mature female everyday voice", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    }
                    Switch(checked = state.enabled, onCheckedChange = onSetEnabled)
                }

                // Driver personalization + quick save
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = ownerDraft,
                        onValueChange = { ownerDraft = it },
                        label = { Text("Driver Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onSetOwnerName(ownerDraft) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentCyan),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Save", color = Color.White)
                    }
                }

                // Consistent Human AI Female Companion Persona Selector
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surface)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Companion Voice Personality", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Text(
                            text = "$cachedCount/$totalCues Ready",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accentCyan
                        )
                    }

                    AquaAiVoicePersona.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pair.forEach { persona ->
                                val selected = state.selectedAiVoiceId.equals(persona.voiceId, ignoreCase = true)
                                ModeChip(
                                    label = "${persona.displayName} • ${persona.traitLabel.substringBefore(" &")}",
                                    selected = selected,
                                    onClick = { onSelectAiVoicePersona(persona.voiceId) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onPrepareAllAiVoices,
                        enabled = !state.isGeneratingVoicePack,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentCyan),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("prepare_all_voices_button")
                    ) {
                        if (state.isGeneratingVoicePack) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Preparing Offline Voices...", color = Color.White)
                        } else {
                            Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Prepare All $totalCues Voices Offline", color = Color.White)
                        }
                    }
                }

                // Startup Greeting Mode
                Text("Startup Greeting Mode", style = MaterialTheme.typography.titleSmall, color = palette.textSecondary)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val modes = WelcomeGreetingMode.entries
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        ModeChip(modes[0].label, state.greetingMode == modes[0], { onSetGreetingMode(modes[0]) }, Modifier.weight(1f))
                        ModeChip(modes[1].label, state.greetingMode == modes[1], { onSetGreetingMode(modes[1]) }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        ModeChip(modes[2].label, state.greetingMode == modes[2], { onSetGreetingMode(modes[2]) }, Modifier.weight(1f))
                        ModeChip(modes[3].label, state.greetingMode == modes[3], { onSetGreetingMode(modes[3]) }, Modifier.weight(1f))
                    }
                }

                // Natural Conversational Pace & Offline Fallback Tuning
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surface)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Conversational Pacing", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Text(
                            text = "Natural Reset",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accentCyan,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.accentCyan.copy(alpha = 0.16f))
                                .clickable(onClick = onResetNaturalTone)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Medium-Slow Pace (0.94x default)", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Text(String.format(Locale.US, "%.2fx", state.speechRate), style = MaterialTheme.typography.labelMedium, color = palette.accentCyan)
                    }
                    Slider(
                        value = state.speechRate,
                        onValueChange = onSetSpeechRate,
                        valueRange = 0.80f..1.15f,
                        colors = SliderDefaults.colors(thumbColor = palette.accentCyan, activeTrackColor = palette.accentCyan)
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Offline Backup Pitch (1.00 = natural)", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Text(String.format(Locale.US, "%.2f", state.speechPitch), style = MaterialTheme.typography.labelMedium, color = palette.accentCyan)
                    }
                    Slider(
                        value = state.speechPitch,
                        onValueChange = onSetSpeechPitch,
                        valueRange = 0.88f..1.12f,
                        colors = SliderDefaults.colors(thumbColor = palette.accentCyan, activeTrackColor = palette.accentCyan)
                    )
                }

                // Trigger toggles
                VoiceToggleRow("Welcome on car boot", "Greet driver automatically on startup", state.autoWelcomeOnStart, onSetAutoWelcomeOnStart)
                VoiceToggleRow("Seatbelt reminder", "Friendly reminder ~12s after startup", state.seatbeltReminderEnabled, onSetSeatbeltReminder)
                VoiceToggleRow("1h & 1.5h drive reminders", "Long journey & breather check-ins", state.hourlyRemindersEnabled, onSetHourlyReminders)
                VoiceToggleRow("Companion chat lines", "Weekend, music, night drive & parked", state.personalityLinesEnabled, onSetPersonalityLines)

                // Offline Backup Voice Picker
                if (state.availableVoices.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surface)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Offline Backup Voice", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text(
                                text = "TTS Settings",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.surfaceElevated)
                                    .clickable(onClick = onOpenSystemTtsSettings)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        state.availableVoices.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                pair.forEach { voiceOpt ->
                                    val isChosen = state.selectedVoiceName == voiceOpt.name
                                    ModeChip(
                                        label = voiceOpt.displayLabel,
                                        selected = isChosen,
                                        onClick = { onSelectVoice(voiceOpt.name) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onImportVoiceFolder,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("voice_import_folder_button")
                ) {
                    Icon(Icons.Filled.CreateNewFolder, contentDescription = null, tint = palette.accentCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Import Custom Audio Folder", color = palette.textPrimary)
                }
            }

            // RIGHT COLUMN: All Companion Voice Lines + Generate/Play + Custom Audio + Script Edit
            Column(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModeChip("All ($totalCues)", selectedCategory == null, { selectedCategory = null }, Modifier.weight(0.75f))
                    AquaCueCategory.entries.forEach { cat ->
                        ModeChip(
                            label = cat.title.substringBefore(" "),
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (!state.statusNote.isNullOrBlank()) {
                    Text(
                        text = state.statusNote,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.accentCyan,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredCues, key = { it.id }) { cue ->
                        val isPlayingThis = state.isSpeaking && state.activeCue == cue
                        val isGeneratingThis = state.generatingCue == cue
                        val isCachedAi = cue in state.cachedAiCues
                        val customMedia = state.customAudioMap[cue]
                        val customScript = state.customScriptMap[cue]
                        val previewLines = cue.resolveSegments(state.ownerName, customScript).joinToString(" ")

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isPlayingThis || isGeneratingThis) palette.accentCyan.copy(alpha = 0.14f)
                                    else palette.surfaceElevated.copy(alpha = 0.72f)
                                )
                                .border(
                                    width = if (isPlayingThis || isGeneratingThis) 1.5.dp else 1.dp,
                                    color = if (isPlayingThis || isGeneratingThis) palette.accentCyan else palette.border.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = cue.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isPlayingThis || isGeneratingThis) palette.accentCyan else palette.textPrimary
                                        )
                                        Text(
                                            text = when {
                                                customMedia != null -> "• Custom: ${customMedia.displayName}"
                                                isGeneratingThis -> "• Recording..."
                                                isCachedAi -> "• ${state.selectedAiVoiceId} (Saved)"
                                                else -> "• ${state.selectedAiVoiceId} AI"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (customMedia != null || isCachedAi) palette.speedSafe else palette.accentCyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = cue.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = { editingCue = cue },
                                        modifier = Modifier.size(38.dp).minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit line", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onAttachAudio(cue) },
                                        modifier = Modifier.size(38.dp).minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AudioFile,
                                            contentDescription = "Attach custom audio",
                                            tint = if (customMedia != null) palette.speedSafe else palette.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (customMedia != null) {
                                        IconButton(
                                            onClick = { onRemoveAudio(cue) },
                                            modifier = Modifier.size(38.dp).minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Remove custom audio", tint = palette.speedAlert, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(palette.accentCyan)
                                            .clickable(enabled = !isGeneratingThis) {
                                                if (isPlayingThis) onStopSpeaking() else onSpeakCue(cue)
                                            }
                                            .testTag("play_cue_${cue.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isGeneratingThis) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.White
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (isPlayingThis) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                                contentDescription = "Play ${cue.title}",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = "\"$previewLines\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }
        }
    }

    // Script Editor Dialog
    editingCue?.let { cue ->
        var textDraft by remember(cue) {
            mutableStateOf(
                state.customScriptMap[cue] ?: cue.defaultSegments.joinToString("\n")
            )
        }
        AlertDialog(
            onDismissRequest = { editingCue = null },
            title = { Text("Edit \"${cue.title}\" Line") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Write naturally as if chatting in the car. Use {owner} for driver name.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = textDraft,
                        onValueChange = { textDraft = it },
                        minLines = 4,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateScript(cue, textDraft)
                    editingCue = null
                }) {
                    Text("Save Line")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        onResetScript(cue)
                        editingCue = null
                    }) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset Default")
                    }
                    TextButton(onClick = { editingCue = null }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) palette.accentCyan.copy(alpha = 0.2f) else palette.surface)
            .border(1.dp, if (selected) palette.accentCyan else palette.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.accentCyan else palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun VoiceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalCockpitPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surface)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
