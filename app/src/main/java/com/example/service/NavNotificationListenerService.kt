package com.example.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.model.NavTurnState
import com.example.model.TurnDirection

class NavNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshFromActiveNotifications()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName !in SUPPORTED_PACKAGES) return
        val parsed = parseNavNotification(sbn)
        if (parsed != null) {
            NavTurnBus.update(parsed)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName !in SUPPORTED_PACKAGES) return
        refreshFromActiveNotifications()
    }

    private fun refreshFromActiveNotifications() {
        val active = runCatching { activeNotifications }.getOrNull() ?: emptyArray()
        val match = active
            .filter { it.packageName in SUPPORTED_PACKAGES }
            .firstNotNullOfOrNull { parseNavNotification(it) }
        if (match != null) {
            NavTurnBus.update(match)
        } else {
            NavTurnBus.clear()
        }
    }

    private fun parseNavNotification(sbn: StatusBarNotification): NavTurnState? {
        val extras = sbn.notification.extras ?: return null
        val sourceLabel = when (sbn.packageName) {
            PKG_MAPS -> "Google Maps"
            PKG_WAZE -> "Waze"
            else -> return null
        }

        // Ignore non-ongoing promo/download notifications when possible
        val isOngoing = (sbn.notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()

        val combined = listOf(title, bigText.ifEmpty { text }, subText)
            .filter { it.isNotEmpty() }
            .joinToString(" • ")

        if (combined.isBlank()) return null

        // If it isn't ongoing and doesn't look like a turn/distance prompt, ignore
        val distanceMatch = DISTANCE_REGEX.find(combined)
        if (!isOngoing && distanceMatch == null) return null

        val distanceText: String
        val instructionText: String

        if (title.isNotEmpty() && DISTANCE_REGEX.matches(title)) {
            distanceText = title
            instructionText = bigText.ifEmpty { text }.ifEmpty { subText }.ifEmpty { "Continue" }
        } else if (distanceMatch != null) {
            distanceText = distanceMatch.value.trim()
            val primary = if (title.isNotEmpty() && title != distanceText) title else bigText.ifEmpty { text }
            instructionText = primary
                .replace(distanceText, "")
                .trim(' ', '-', '•', ',')
                .ifEmpty { bigText.ifEmpty { text }.ifEmpty { "Continue ahead" } }
        } else {
            distanceText = subText.ifEmpty { "Ahead" }
            instructionText = title.ifEmpty { text }
        }

        val direction = inferTurnDirection("$title $text $bigText")
        return NavTurnState(
            isActive = true,
            sourceApp = sourceLabel,
            distanceText = distanceText,
            instructionText = instructionText,
            direction = direction,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    private fun inferTurnDirection(raw: String): TurnDirection {
        val s = raw.lowercase()
        return when {
            "u-turn" in s || "uturn" in s || "make a u" in s -> TurnDirection.U_TURN
            "roundabout" in s || "rotary" in s || "traffic circle" in s -> TurnDirection.ROUNDABOUT
            "arrive" in s || "destination" in s || "reached" in s -> TurnDirection.DESTINATION
            "sharp left" in s -> TurnDirection.SHARP_LEFT
            "sharp right" in s -> TurnDirection.SHARP_RIGHT
            "slight left" in s || "keep left" in s || "bear left" in s -> TurnDirection.SLIGHT_LEFT
            "slight right" in s || "keep right" in s || "bear right" in s -> TurnDirection.SLIGHT_RIGHT
            "left" in s -> TurnDirection.LEFT
            "right" in s -> TurnDirection.RIGHT
            "merge" in s -> TurnDirection.MERGE
            else -> TurnDirection.STRAIGHT
        }
    }

    companion object {
        private const val PKG_MAPS = "com.google.android.apps.maps"
        private const val PKG_WAZE = "com.waze"
        private val SUPPORTED_PACKAGES = setOf(PKG_MAPS, PKG_WAZE)
        private val DISTANCE_REGEX = Regex(
            """\b\d+(?:[.,]\d+)?\s*(?:km|m|mi|ft|yd|miles?|meters?|feet|yards?)\b""",
            RegexOption.IGNORE_CASE
        )
    }
}
