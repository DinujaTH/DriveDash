package com.example.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DashboardThemeStyle
import com.example.model.HeadlightMode
import com.example.model.SpeedUnit
import com.example.model.ThemeAccent
import com.example.system.HeadlightSyncStatus
import com.example.ui.theme.LocalCockpitPalette

/**
 * Full widescreen Settings menu built specifically for car Android head units,
 * featuring a dedicated "Theme" section with all layout themes, accent colors,
 * headlight night sync controls, and Car Home Launcher setup.
 */
@Composable
fun SettingsMenuPanel(
    themeStyle: DashboardThemeStyle,
    themeAccent: ThemeAccent,
    headlightMode: HeadlightMode,
    headlightSyncStatus: HeadlightSyncStatus,
    speedUnit: SpeedUnit,
    speedLimitDisplay: Int,
    speedCorrectionKmh: Int,
    chimeEnabled: Boolean,
    isNavSyncEnabled: Boolean,
    isDefaultLauncher: Boolean,
    voiceEnabled: Boolean,
    voiceOwnerName: String,
    onClose: () -> Unit,
    onSelectThemeStyle: (DashboardThemeStyle) -> Unit,
    onSelectThemeAccent: (ThemeAccent) -> Unit,
    onSelectHeadlightMode: (HeadlightMode) -> Unit,
    onSetBrightnessHeadlightSync: (Boolean) -> Unit,
    onSetDuskScheduleSync: (Boolean) -> Unit,
    onOpenLauncherSettings: () -> Unit,
    onSelectSpeedUnit: (SpeedUnit) -> Unit,
    onAdjustSpeedLimit: (Int) -> Unit,
    onAdjustSpeedCorrection: (Int) -> Unit,
    onSetSpeedCorrection: (Int) -> Unit,
    onToggleChime: (Boolean) -> Unit,
    onToggleVoice: (Boolean) -> Unit,
    onOpenVoiceStudio: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val panelShape = RoundedCornerShape(22.dp)

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(panelShape)
            .background(palette.surface.copy(alpha = 0.96f))
            .border(1.dp, palette.border, panelShape)
            .padding(16.dp)
            .testTag("settings_menu_panel"),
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
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(palette.surfaceElevated)
                        .minimumInteractiveComponentSize()
                        .testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to dashboard",
                        tint = palette.textPrimary
                    )
                }
                Column {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Customize themes, headlights, speed alert & navigation sync",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }
        }

        // Two-column Widescreen Settings Content
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // LEFT COLUMN: Dedicated "Theme" Section (All Interface Themes + Accent Colors + Headlights)
            Column(
                modifier = Modifier
                    .weight(0.56f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surfaceElevated.copy(alpha = 0.65f))
                    .border(1.dp, palette.border.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
                    .testTag("settings_theme_section"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Palette, contentDescription = null, tint = palette.accentCyan)
                    Text(
                        text = "Theme",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                }

                // 2x2 Grid of ALL 4 Car Interface Themes with visual mini-wireframes
                val styles = DashboardThemeStyle.entries
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemePreviewCard(
                            style = styles[0],
                            selected = themeStyle == styles[0],
                            onClick = { onSelectThemeStyle(styles[0]) },
                            modifier = Modifier.weight(1f)
                        )
                        ThemePreviewCard(
                            style = styles[1],
                            selected = themeStyle == styles[1],
                            onClick = { onSelectThemeStyle(styles[1]) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemePreviewCard(
                            style = styles[2],
                            selected = themeStyle == styles[2],
                            onClick = { onSelectThemeStyle(styles[2]) },
                            modifier = Modifier.weight(1f)
                        )
                        ThemePreviewCard(
                            style = styles[3],
                            selected = themeStyle == styles[3],
                            onClick = { onSelectThemeStyle(styles[3]) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Accent Color Swatches
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Accent Color",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeAccent.entries.forEach { accent ->
                            val selected = themeAccent == accent
                            val swatchColor = Color(if (palette.isHeadlightsOn) accent.nightHex else accent.dayHex)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) swatchColor.copy(alpha = 0.2f) else palette.surface)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) swatchColor else palette.border,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onSelectThemeAccent(accent) }
                                    .padding(horizontal = 8.dp, vertical = 9.dp)
                                    .testTag("accent_option_${accent.name.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(10.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = accent.label.substringBefore(' '),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Headlight Day/Night Mode + Live Car Sync Diagnostics & Options
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Headlights & Night Glare-Free",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textSecondary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.surface)
                                .border(
                                    1.dp,
                                    if (headlightSyncStatus.isCarNightActive) palette.accentCyan.copy(alpha = 0.6f)
                                    else palette.border,
                                    RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (headlightSyncStatus.isCarNightActive) palette.accentCyan
                                        else palette.accentAmber
                                    )
                            )
                            Text(
                                text = "Sync: ${headlightSyncStatus.activeSourceLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SettingsOptionChip(
                            label = "Auto Sync",
                            selected = headlightMode == HeadlightMode.AUTO,
                            onClick = { onSelectHeadlightMode(HeadlightMode.AUTO) },
                            modifier = Modifier.weight(1f)
                        )
                        SettingsOptionChip(
                            label = "Lights On",
                            selected = headlightMode == HeadlightMode.ON,
                            onClick = { onSelectHeadlightMode(HeadlightMode.ON) },
                            modifier = Modifier.weight(1f)
                        )
                        SettingsOptionChip(
                            label = "Daylight",
                            selected = headlightMode == HeadlightMode.OFF,
                            onClick = { onSelectHeadlightMode(HeadlightMode.OFF) },
                            modifier = Modifier.weight(1f)
                        )
                    }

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
                            Text("Car Brightness / ILL Sync", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text("Follow car screen dimming & MCU headlight signal", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        }
                        Switch(
                            checked = headlightSyncStatus.brightnessSyncEnabled,
                            onCheckedChange = onSetBrightnessHeadlightSync,
                            modifier = Modifier.testTag("settings_brightness_sync_switch")
                        )
                    }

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
                            Text("Evening Schedule (6:30 PM – 6:00 AM)", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text("Auto-switch to night mode after sunset", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        }
                        Switch(
                            checked = headlightSyncStatus.duskScheduleEnabled,
                            onCheckedChange = onSetDuskScheduleSync,
                            modifier = Modifier.testTag("settings_dusk_sync_switch")
                        )
                    }
                }
            }

            // RIGHT COLUMN: Speedometer, Speed Alert, Maps Sync & 360° Camera Safe
            Column(
                modifier = Modifier
                    .weight(0.44f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Speed Units
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceElevated.copy(alpha = 0.65f))
                        .border(1.dp, palette.border.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Speedometer & Alert",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SettingsOptionChip(
                            label = "km/h",
                            selected = speedUnit == SpeedUnit.KMH,
                            onClick = { onSelectSpeedUnit(SpeedUnit.KMH) },
                            modifier = Modifier.weight(1f)
                        )
                        SettingsOptionChip(
                            label = "mph",
                            selected = speedUnit == SpeedUnit.MPH,
                            onClick = { onSelectSpeedUnit(SpeedUnit.MPH) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surface)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Speed Limit", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text(
                                text = "$speedLimitDisplay ${speedUnit.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accentCyan
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onAdjustSpeedLimit(-5) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease limit", tint = palette.textPrimary)
                            }
                            IconButton(
                                onClick = { onAdjustSpeedLimit(5) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase limit", tint = palette.textPrimary)
                            }
                        }
                    }

                    // Speed Calibration / Correction vs Car Cluster
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surface)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Speed Correction", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                val offsetLabel = when {
                                    speedCorrectionKmh > 0 -> "+$speedCorrectionKmh km/h (Added when moving)"
                                    speedCorrectionKmh < 0 -> "$speedCorrectionKmh km/h (Subtracted when moving)"
                                    else -> "0 km/h (Exact GPS speed)"
                                }
                                Text(
                                    text = offsetLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (speedCorrectionKmh != 0) palette.accentCyan else palette.textSecondary
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onAdjustSpeedCorrection(-1) },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("speed_correction_minus")
                                ) {
                                    Icon(Icons.Filled.Remove, contentDescription = "Decrease speed correction", tint = palette.textPrimary)
                                }
                                IconButton(
                                    onClick = { onAdjustSpeedCorrection(1) },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("speed_correction_plus")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Increase speed correction", tint = palette.textPrimary)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0 to "Exact 0", 4 to "+4 km/h", 5 to "+5 km/h").forEach { (preset, label) ->
                                SettingsOptionChip(
                                    label = label,
                                    selected = speedCorrectionKmh == preset,
                                    onClick = { onSetSpeedCorrection(preset) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("speed_correction_preset_$preset")
                                )
                            }
                        }
                    }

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
                            Text("Gentle Speed Chime", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text("Soft alert above speed limit", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        }
                        Switch(checked = chimeEnabled, onCheckedChange = onToggleChime)
                    }
                }

                // Google Maps & Waze Turn Listener
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceElevated.copy(alpha = 0.65f))
                        .border(1.dp, palette.border.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Maps / Waze Next Turn", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Text(
                            text = if (isNavSyncEnabled) "Connected and active" else "Needs notification access",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isNavSyncEnabled) palette.speedSafe else palette.textSecondary
                        )
                    }
                    if (isNavSyncEnabled) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = "Connected", tint = palette.speedSafe)
                    } else {
                        Button(
                            onClick = onOpenNotificationSettings,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accentCyan),
                            modifier = Modifier.testTag("settings_nav_access_button")
                        ) {
                            Text("Enable", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Aqua Personal Assistant Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceElevated.copy(alpha = 0.65f))
                        .border(1.dp, palette.border.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                            Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = palette.accentCyan)
                            Column {
                                Text("Aqua Personal Assistant", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                Text(
                                    text = "Owner: $voiceOwnerName • Startup & driving voice",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Switch(checked = voiceEnabled, onCheckedChange = onToggleVoice)
                    }
                    Button(
                        onClick = onOpenVoiceStudio,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentCyan),
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_open_voice_studio")
                    ) {
                        Text("Customize Voice & Scripts", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Car Home Launcher Setup Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceElevated.copy(alpha = 0.65f))
                        .border(
                            width = 1.dp,
                            color = if (isDefaultLauncher) palette.speedSafe.copy(alpha = 0.55f) else palette.accentCyan.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Home,
                            contentDescription = null,
                            tint = if (isDefaultLauncher) palette.speedSafe else palette.accentCyan
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Car Launcher (Default Home)", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text(
                                text = if (isDefaultLauncher) "Active Default Home • Pressing Home returns here"
                                else "Not default yet — set DriveDash as Home app",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isDefaultLauncher) palette.speedSafe else palette.textSecondary
                            )
                        }
                    }
                    Button(
                        onClick = onOpenLauncherSettings,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDefaultLauncher) palette.surface else palette.accentCyan
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("settings_set_launcher_button")
                    ) {
                        Text(
                            text = if (isDefaultLauncher) "Change Default Home App" else "Set as Car Launcher",
                            color = if (isDefaultLauncher) palette.textPrimary else Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // 360° Camera & System Coexistence Info
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceElevated.copy(alpha = 0.65f))
                        .border(1.dp, palette.border.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = palette.accentCyan)
                    Column {
                        Text("360° Camera Safe", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Text(
                            text = "No overlays or camera locks; audio ducks cleanly for reverse & 360° camera chimes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePreviewCard(
    style: DashboardThemeStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val borderColor = if (selected) palette.accentCyan else palette.border
    val bgColor = if (selected) palette.accentCyan.copy(alpha = 0.14f) else palette.surface

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(10.dp)
            .testTag("theme_option_${style.name.lowercase()}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Mini wireframe preview illustrating each theme's structure
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.background)
                .border(1.dp, palette.border.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                .padding(5.dp)
        ) {
            when (style) {
                DashboardThemeStyle.STUDIO_HERO -> {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
                            Box(Modifier.width(26.dp).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(palette.textSecondary.copy(alpha = 0.35f)))
                            Box(Modifier.width(34.dp).height(14.dp).clip(RoundedCornerShape(4.dp)).background(palette.accentCyan.copy(alpha = 0.85f)))
                        }
                        Spacer(Modifier.height(3.dp))
                        Box(Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(3.dp)).background(palette.surfaceElevated))
                    }
                }
                DashboardThemeStyle.COCKPIT_CARDS -> {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(palette.surfaceElevated))
                            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(palette.accentCyan.copy(alpha = 0.35f)))
                            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(palette.surfaceElevated))
                        }
                        Spacer(Modifier.height(3.dp))
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(3.dp)).background(palette.surfaceElevated))
                    }
                }
                DashboardThemeStyle.SPLIT_RAIL -> {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.width(12.dp).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(palette.accentCyan.copy(alpha = 0.45f)))
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(palette.surfaceElevated))
                            Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(palette.surfaceElevated))
                        }
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(Modifier.height(12.dp).fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(palette.accentCyan.copy(alpha = 0.7f)))
                            Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(palette.surfaceElevated))
                        }
                    }
                }
                DashboardThemeStyle.MAP_SPLIT -> {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.width(9.dp).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(palette.surfaceElevated))
                        Box(Modifier.weight(0.95f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(palette.surfaceElevated))
                        Box(Modifier.weight(1.15f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(palette.accentCyan.copy(alpha = 0.45f)))
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = style.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) palette.accentCyan else palette.textPrimary,
                    maxLines = 1
                )
                Text(
                    text = style.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected",
                    tint = palette.accentCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) palette.accentCyan.copy(alpha = 0.2f) else palette.surface)
            .border(
                width = 1.dp,
                color = if (selected) palette.accentCyan else palette.border,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) palette.accentCyan else palette.textPrimary
        )
    }
}
