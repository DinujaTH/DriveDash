package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.model.ThemeAccent

@Immutable
data class CockpitPalette(
    val isHeadlightsOn: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentCyan: Color,
    val accentAmber: Color,
    val speedSafe: Color,
    val speedWarn: Color,
    val speedAlert: Color,
    val navGreen: Color
)

val LocalCockpitPalette = staticCompositionLocalOf {
    CockpitPalette(
        isHeadlightsOn = true,
        background = NightBackground,
        surface = NightSurface,
        surfaceElevated = NightSurfaceElevated,
        border = NightBorder,
        textPrimary = NightTextPrimary,
        textSecondary = NightTextSecondary,
        accentCyan = NightAccentOrange,
        accentAmber = NightBeamWarm,
        speedSafe = SpeedSafeGreen,
        speedWarn = SpeedWarnAmber,
        speedAlert = SpeedAlertRed,
        navGreen = NavOrange
    )
}

@Composable
fun DriveDashTheme(
    headlightsOn: Boolean,
    themeAccent: ThemeAccent = ThemeAccent.ORANGE,
    content: @Composable () -> Unit
) {
    val animSpec = tween<Color>(durationMillis = 420)

    val targetAccent = Color(if (headlightsOn) themeAccent.nightHex else themeAccent.dayHex)
    val bg by animateColorAsState(if (headlightsOn) NightBackground else DayBackground, animSpec, label = "bg")
    val surface by animateColorAsState(if (headlightsOn) NightSurface else DaySurface, animSpec, label = "surface")
    val elevated by animateColorAsState(if (headlightsOn) NightSurfaceElevated else DaySurfaceElevated, animSpec, label = "elevated")
    val border by animateColorAsState(if (headlightsOn) NightBorder else DayBorder, animSpec, label = "border")
    val textPrimary by animateColorAsState(if (headlightsOn) NightTextPrimary else DayTextPrimary, animSpec, label = "textPrimary")
    val textSecondary by animateColorAsState(if (headlightsOn) NightTextSecondary else DayTextSecondary, animSpec, label = "textSecondary")
    val accentPrimary by animateColorAsState(targetAccent, animSpec, label = "accentPrimary")
    val accentAmber by animateColorAsState(if (headlightsOn) NightBeamWarm else DayBeamWarm, animSpec, label = "accentAmber")

    val palette = CockpitPalette(
        isHeadlightsOn = headlightsOn,
        background = bg,
        surface = surface,
        surfaceElevated = elevated,
        border = border,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        accentCyan = accentPrimary,
        accentAmber = accentAmber,
        speedSafe = SpeedSafeGreen,
        speedWarn = SpeedWarnAmber,
        speedAlert = SpeedAlertRed,
        navGreen = NavOrange
    )

    val colorScheme = if (headlightsOn) {
        darkColorScheme(
            primary = accentPrimary,
            onPrimary = Color.White,
            secondary = accentAmber,
            background = bg,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = elevated,
            onSurfaceVariant = textSecondary,
            outline = border,
            error = SpeedAlertRed
        )
    } else {
        lightColorScheme(
            primary = accentPrimary,
            onPrimary = Color.White,
            secondary = accentAmber,
            background = bg,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = elevated,
            onSurfaceVariant = textSecondary,
            outline = border,
            error = SpeedAlertRed
        )
    }

    CompositionLocalProvider(LocalCockpitPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DriveDashTypography,
            content = content
        )
    }
}
