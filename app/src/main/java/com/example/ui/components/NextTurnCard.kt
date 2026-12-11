package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.RoundaboutLeft
import androidx.compose.material.icons.filled.Straight
import androidx.compose.material.icons.filled.TurnLeft
import androidx.compose.material.icons.filled.TurnRight
import androidx.compose.material.icons.filled.TurnSharpLeft
import androidx.compose.material.icons.filled.TurnSharpRight
import androidx.compose.material.icons.filled.TurnSlightLeft
import androidx.compose.material.icons.filled.TurnSlightRight
import androidx.compose.material.icons.filled.UTurnLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.NavTurnState
import com.example.model.TurnDirection
import com.example.ui.theme.GaugeMonoFontFamily
import com.example.ui.theme.LocalCockpitPalette

/**
 * Floating top-right burnt-orange navigation turn banner modeled after Screenshot 1.
 */
@Composable
fun NextTurnCard(
    navState: NavTurnState,
    isNotificationAccessEnabled: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onLaunchMaps: () -> Unit,
    onLaunchWaze: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val shape = RoundedCornerShape(18.dp)

    if (navState.isActive) {
        Row(
            modifier = modifier
                .widthIn(min = 250.dp, max = 350.dp)
                .clip(shape)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xFFD96414), Color(0xFFEA7A26))
                    )
                )
                .border(1.dp, Color(0xFFFDBA74).copy(alpha = 0.45f), shape)
                .padding(12.dp)
                .testTag("next_turn_card"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF9A3412).copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = directionIcon(navState.direction),
                    contentDescription = navState.instructionText,
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = navState.distanceText.ifEmpty { "Ahead" },
                        fontFamily = GaugeMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = Color.White
                    )
                    Text(
                        text = navState.sourceApp,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
                Text(
                    text = navState.instructionText,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    } else {
        Row(
            modifier = modifier
                .widthIn(min = 240.dp, max = 340.dp)
                .clip(shape)
                .background(palette.surface.copy(alpha = 0.88f))
                .border(1.dp, palette.border, shape)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("next_turn_card"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accentCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Navigation,
                        contentDescription = null,
                        tint = palette.accentCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNotificationAccessEnabled) "Maps / Waze Ready" else "Next Turn Sync",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = if (isNotificationAccessEnabled) "Start route to show turns" else "Allow notification access",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (!isNotificationAccessEnabled) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accentCyan)
                        .clickable(onClick = onOpenNotificationSettings)
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("connect_maps_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Connect", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NavLaunchChip("Maps", onLaunchMaps, "launch_maps_button")
                    NavLaunchChip("Waze", onLaunchWaze, "launch_waze_button")
                }
            }
        }
    }
}

@Composable
private fun NavLaunchChip(
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalCockpitPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(testTag)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
    }
}

private fun directionIcon(direction: TurnDirection): ImageVector {
    return when (direction) {
        TurnDirection.STRAIGHT -> Icons.Filled.Straight
        TurnDirection.SLIGHT_LEFT -> Icons.Filled.TurnSlightLeft
        TurnDirection.LEFT -> Icons.Filled.TurnLeft
        TurnDirection.SHARP_LEFT -> Icons.Filled.TurnSharpLeft
        TurnDirection.SLIGHT_RIGHT -> Icons.Filled.TurnSlightRight
        TurnDirection.RIGHT -> Icons.Filled.TurnRight
        TurnDirection.SHARP_RIGHT -> Icons.Filled.TurnSharpRight
        TurnDirection.U_TURN -> Icons.Filled.UTurnLeft
        TurnDirection.ROUNDABOUT -> Icons.Filled.RoundaboutLeft
        TurnDirection.MERGE -> Icons.AutoMirrored.Filled.MergeType
        TurnDirection.DESTINATION -> Icons.Filled.Flag
    }
}
