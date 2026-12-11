package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.SpeedTripState
import com.example.model.SpeedUnit
import com.example.ui.theme.GaugeMonoFontFamily
import com.example.ui.theme.LocalCockpitPalette
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Clean left-side car cockpit telemetry cluster modeled after automotive head-unit launchers:
 * Large tabular speed, circular red-ringed speed limit sign, segmented LED bar,
 * Trip / Drive / Heading columns, and green Headlights status indicator.
 */
@Composable
fun SpeedTripCard(
    state: SpeedTripState,
    headlightsOn: Boolean,
    onRequestLocationPermission: () -> Unit,
    onResetTrip: () -> Unit,
    onAdjustSpeedLimit: (Int) -> Unit,
    onToggleChime: () -> Unit,
    onCycleHeadlightMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    var showLimitAdjust by remember { mutableStateOf(false) }

    val displaySpeed = if (state.speedUnit == SpeedUnit.MPH) {
        state.speedKmh * 0.621371f
    } else {
        state.speedKmh
    }
    val speedInt = displaySpeed.roundToInt()
    val maxScale = if (state.speedUnit == SpeedUnit.MPH) 120f else 180f
    val activeSegments = ((displaySpeed / maxScale).coerceIn(0f, 1f) * SEGMENT_COUNT).roundToInt()

    val speedTextColor by animateColorAsState(
        targetValue = if (state.isOverLimit) palette.speedAlert else palette.textPrimary,
        animationSpec = tween(220),
        label = "speedText"
    )

    Column(
        modifier = modifier
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag("speed_trip_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Giant Speed + Red-ringed Circular Speed Limit Sign
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (state.hasPermission) speedInt.toString() else "--",
                fontFamily = GaugeMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 72.sp,
                lineHeight = 74.sp,
                letterSpacing = (-2).sp,
                color = speedTextColor
            )

            // Authentic Circular Speed Limit Sign (tap to show quick -5 / +5 / chime bar)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(4.dp, Color(0xFFDC2626), CircleShape)
                    .clickable { showLimitAdjust = !showLimitAdjust }
                    .testTag("speed_limit_sign"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = state.speedLimitDisplay.toString(),
                    fontFamily = GaugeMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color(0xFF0F172A)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = state.speedUnit.label,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textSecondary
            )
            if (state.isOverLimit) {
                Text(
                    text = "OVER LIMIT",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.speedAlert
                )
            }
        }

        // Segmented LED Speed Bar (matching Screenshot 1)
        Row(
            modifier = Modifier.fillMaxWidth(0.92f),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (i in 0 until SEGMENT_COUNT) {
                val isLit = i < activeSegments
                val segColor = when {
                    !isLit -> palette.border.copy(alpha = 0.65f)
                    state.isOverLimit -> palette.speedAlert
                    else -> palette.accentCyan
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(segColor)
                )
            }
        }

        // Optional quick Speed Limit & Chime Bar when tapping the speed sign
        if (showLimitAdjust) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surface.copy(alpha = 0.9f))
                    .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Limit:",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                IconButton(
                    onClick = { onAdjustSpeedLimit(-5) },
                    modifier = Modifier.size(38.dp).minimumInteractiveComponentSize().testTag("speed_limit_minus")
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Decrease limit", tint = palette.textPrimary)
                }
                Text(
                    text = "${state.speedLimitDisplay}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accentCyan
                )
                IconButton(
                    onClick = { onAdjustSpeedLimit(5) },
                    modifier = Modifier.size(38.dp).minimumInteractiveComponentSize().testTag("speed_limit_plus")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Increase limit", tint = palette.textPrimary)
                }
                IconButton(
                    onClick = onToggleChime,
                    modifier = Modifier.size(38.dp).minimumInteractiveComponentSize().testTag("speed_chime_toggle")
                ) {
                    Icon(
                        imageVector = if (state.chimeEnabled) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                        contentDescription = "Toggle speed chime",
                        tint = if (state.chimeEnabled) palette.accentAmber else palette.textSecondary
                    )
                }
            }
        }

        HorizontalDivider(
            modifier = Modifier.fillMaxWidth(0.92f),
            color = palette.border.copy(alpha = 0.7f)
        )

        if (!state.hasPermission) {
            Button(
                onClick = onRequestLocationPermission,
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentCyan),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("enable_gps_button")
            ) {
                Icon(Icons.Filled.GpsFixed, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Enable GPS Speed", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        } else {
            // 3 Telemetry Columns: Trip | Drive | Heading
            Row(
                modifier = Modifier.fillMaxWidth(0.95f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TelemetryColumn(
                    value = formatDistance(state.tripDistanceMeters, state.speedUnit),
                    label = "Trip",
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onResetTrip)
                        .testTag("trip_reset_button")
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(30.dp)
                        .background(palette.border.copy(alpha = 0.6f))
                )
                TelemetryColumn(
                    value = formatDriveTime(state.driveTimeSeconds),
                    label = "Drive",
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(30.dp)
                        .background(palette.border.copy(alpha = 0.6f))
                )
                TelemetryColumn(
                    value = if (state.hasBearing) formatHeading(state.headingDegrees) else "--",
                    label = "Heading",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Bottom Status Row: Headlights on (green) + Reset Trip chip
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onCycleHeadlightMode)
                    .padding(vertical = 4.dp),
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
                    style = MaterialTheme.typography.titleSmall,
                    color = if (headlightsOn) palette.speedSafe else palette.textSecondary
                )
            }

            if (state.hasPermission) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onResetTrip)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.cd_reset_trip),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Reset Trip",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryColumn(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = GaugeMonoFontFamily,
                fontSize = 18.sp
            ),
            color = palette.textPrimary,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            maxLines = 1
        )
    }
}

private const val SEGMENT_COUNT = 28

private fun formatDistance(meters: Double, unit: SpeedUnit): String {
    return if (unit == SpeedUnit.MPH) {
        String.format(Locale.US, "%.1f mi", meters / 1609.344)
    } else {
        String.format(Locale.US, "%.1f km", meters / 1000.0)
    }
}

private fun formatDriveTime(seconds: Long): String {
    val hrs = seconds / 3600
    val mins = (seconds % 3600) / 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d h", hrs, mins)
    } else {
        "$mins min"
    }
}

private fun formatHeading(deg: Float): String {
    val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val index = (((deg + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)
    return "${deg.roundToInt()}° ${dirs[index]}"
}
