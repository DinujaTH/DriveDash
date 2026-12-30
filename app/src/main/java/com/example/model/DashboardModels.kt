package com.example.model

enum class HeadlightMode {
    AUTO,
    ON,
    OFF
}

enum class SpeedUnit(val label: String) {
    KMH("km/h"),
    MPH("mph")
}

enum class DashboardThemeStyle(val title: String, val subtitle: String) {
    STUDIO_HERO("Studio Hero", "Side-profile Aqua & floating turn"),
    COCKPIT_CARDS("Cockpit Cards", "Radial speed gauge & 3-panel deck"),
    SPLIT_RAIL("Split Rail", "Side dock rail & stacked cards"),
    MAP_SPLIT("Map Split", "Half full map & half car details")
}

enum class ThemeAccent(val label: String, val nightHex: Long, val dayHex: Long) {
    ORANGE("Sunset Orange", 0xFFF97316, 0xFFEA580C),
    CYAN("Electric Cyan", 0xFF38BDF8, 0xFF0284C7),
    EMERALD("Eco Green", 0xFF22C55E, 0xFF16A34A),
    CRIMSON("Sport Red", 0xFFEF4444, 0xFFDC2626)
}

enum class RepeatMode {
    ALL,
    ONE,
    OFF
}

data class AudioTrack(
    val uri: String,
    val title: String,
    val subtitle: String,
    val durationMs: Long = 0L
)

data class SavedFolder(
    val uri: String,
    val name: String
)

data class MusicPlayerState(
    val tracks: List<AudioTrack> = emptyList(),
    val folders: List<SavedFolder> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val isScanning: Boolean = false,
    val statusNote: String? = null
) {
    val currentTrack: AudioTrack?
        get() = tracks.getOrNull(currentIndex)
}

enum class TurnDirection {
    STRAIGHT,
    SLIGHT_LEFT,
    LEFT,
    SHARP_LEFT,
    SLIGHT_RIGHT,
    RIGHT,
    SHARP_RIGHT,
    U_TURN,
    ROUNDABOUT,
    MERGE,
    DESTINATION
}

data class NavTurnState(
    val isActive: Boolean = false,
    val sourceApp: String = "",
    val distanceText: String = "",
    val instructionText: String = "",
    val direction: TurnDirection = TurnDirection.STRAIGHT,
    val updatedAtMs: Long = 0L
)

data class SpeedTripState(
    val hasPermission: Boolean = false,
    val isGpsFixActive: Boolean = false,
    val speedKmh: Float = 0f,
    val headingDegrees: Float = 0f,
    val hasBearing: Boolean = false,
    val tripDistanceMeters: Double = 0.0,
    val driveTimeSeconds: Long = 0L,
    val isTripPaused: Boolean = false,
    val speedUnit: SpeedUnit = SpeedUnit.KMH,
    val speedLimitDisplay: Int = 80,
    val speedCorrectionKmh: Int = 0,
    val chimeEnabled: Boolean = true,
    val isOverLimit: Boolean = false,
    val latitude: Double = 6.9271,
    val longitude: Double = 79.8612,
    val hasLocationFix: Boolean = false
)
