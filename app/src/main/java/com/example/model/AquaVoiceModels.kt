package com.example.model

enum class AquaCueCategory(val title: String) {
    STARTUP("Startup & Welcome"),
    DRIVING("Driving Notifications"),
    PERSONALITY("Companion Lines")
}

enum class AquaAiVoicePersona(
    val voiceId: String,
    val displayName: String,
    val traitLabel: String
) {
    SULAFAT("Sulafat", "Sulafat", "Warm & Genuine"),
    GACRUX("Gacrux", "Gacrux", "Soft & Mature"),
    ACHERNAR("Achernar", "Achernar", "Gentle & Soft"),
    VINDEMIATRIX("Vindemiatrix", "Vindemiatrix", "Calm & Caring"),
    DESPINA("Despina", "Despina", "Smooth & Pleasant"),
    CALLIRRHOE("Callirrhoe", "Callirrhoe", "Relaxed & Natural")
}

enum class AquaVoiceCue(
    val id: String,
    val title: String,
    val category: AquaCueCategory,
    val subtitle: String,
    val filenameKeywords: List<String>,
    val defaultSegments: List<String>,
    val defaultPausesAfterMs: List<Long>
) {
    PRIMARY_WELCOME(
        id = "primary_welcome",
        title = "Primary Welcome",
        category = AquaCueCategory.STARTUP,
        subtitle = "Afternoon or general startup greeting",
        filenameKeywords = listOf("primary", "welcome_back", "01"),
        defaultSegments = listOf(
            "Hey {owner}, welcome back.",
            "It's really nice having you back in the Aqua.",
            "Everything's set whenever you're ready, so let's have a smooth, safe drive today."
        ),
        defaultPausesAfterMs = listOf(220L, 180L, 260L)
    ),
    MORNING_WELCOME(
        id = "morning_welcome",
        title = "Morning Startup",
        category = AquaCueCategory.STARTUP,
        subtitle = "Auto plays 5:00 AM – 11:59 AM",
        filenameKeywords = listOf("morning", "02"),
        defaultSegments = listOf(
            "Morning, {owner}. Hope you slept well.",
            "Fresh day ahead, and your Aqua's ready to go whenever you are.",
            "Let's take it easy and have a lovely day."
        ),
        defaultPausesAfterMs = listOf(220L, 180L, 260L)
    ),
    EVENING_WELCOME(
        id = "evening_welcome",
        title = "Evening Startup",
        category = AquaCueCategory.STARTUP,
        subtitle = "Auto plays 5:00 PM – 11:59 PM",
        filenameKeywords = listOf("evening", "03"),
        defaultSegments = listOf(
            "Evening, {owner}. Welcome back, hope your day went well.",
            "Just get comfy, buckle up when you're ready, and let's head home nice and safely."
        ),
        defaultPausesAfterMs = listOf(220L, 260L)
    ),
    SEATBELT_REMINDER(
        id = "seatbelt_reminder",
        title = "Seatbelt Reminder",
        category = AquaCueCategory.DRIVING,
        subtitle = "Gentle reminder shortly after startup",
        filenameKeywords = listOf("seatbelt", "belt"),
        defaultSegments = listOf(
            "Hey {owner}, just before we roll out, don't forget your seatbelt, okay?"
        ),
        defaultPausesAfterMs = listOf(240L)
    ),
    LOW_FUEL_WARNING(
        id = "low_fuel_warning",
        title = "Low Fuel Warning",
        category = AquaCueCategory.DRIVING,
        subtitle = "Friendly heads-up to stop for fuel",
        filenameKeywords = listOf("fuel", "low_fuel", "petrol"),
        defaultSegments = listOf(
            "Hey {owner}, just a quick heads-up, the fuel's getting a bit low.",
            "We should probably swing by a fuel station soon."
        ),
        defaultPausesAfterMs = listOf(200L, 240L)
    ),
    LONG_JOURNEY(
        id = "long_journey",
        title = "Long Journey (1 Hour)",
        category = AquaCueCategory.DRIVING,
        subtitle = "Auto plays once every 1 hour of driving",
        filenameKeywords = listOf("long_journey", "hour", "1h"),
        defaultSegments = listOf(
            "Looks like we've got a pretty long drive today, {owner}.",
            "Just settle in, stay comfortable, and take your time on the road."
        ),
        defaultPausesAfterMs = listOf(200L, 240L)
    ),
    DRIVING_REMINDER(
        id = "driving_reminder",
        title = "Driving Reminder (1.5 Hours)",
        category = AquaCueCategory.DRIVING,
        subtitle = "Auto plays once every 1 hour 30 minutes",
        filenameKeywords = listOf("driving_reminder", "90min", "1_5"),
        defaultSegments = listOf(
            "Hey, we've been on the road for a while now, {owner}.",
            "No rush at all, stretch or grab a quick breather whenever you feel like it."
        ),
        defaultPausesAfterMs = listOf(200L, 240L)
    ),
    REPEATED_STARTUP(
        id = "repeated_startup",
        title = "Repeated Startup",
        category = AquaCueCategory.PERSONALITY,
        subtitle = "When restarting within 2 hours",
        filenameKeywords = listOf("repeated", "again"),
        defaultSegments = listOf(
            "Back again already, {owner}? Nice, I'm ready whenever you are."
        ),
        defaultPausesAfterMs = listOf(240L)
    ),
    WEEKEND(
        id = "weekend",
        title = "Weekend Mode",
        category = AquaCueCategory.PERSONALITY,
        subtitle = "Saturday & Sunday startup vibe",
        filenameKeywords = listOf("weekend"),
        defaultSegments = listOf(
            "Happy weekend, {owner}.",
            "Always feels good getting out on a weekend, got anywhere fun planned today?"
        ),
        defaultPausesAfterMs = listOf(200L, 240L)
    ),
    MUSIC_STARTS(
        id = "music_starts",
        title = "Music Starts",
        category = AquaCueCategory.PERSONALITY,
        subtitle = "When playback begins",
        filenameKeywords = listOf("music", "song"),
        defaultSegments = listOf(
            "Oh, I like this one. Nice pick, {owner}."
        ),
        defaultPausesAfterMs = listOf(220L)
    ),
    RAINY_DAY(
        id = "rainy_day",
        title = "Rainy Day",
        category = AquaCueCategory.PERSONALITY,
        subtitle = "Quick trigger or wet-road reminder",
        filenameKeywords = listOf("rain", "rainy"),
        defaultSegments = listOf(
            "Looks like it's raining out there today, {owner}.",
            "Let's keep things nice and smooth on the wet roads."
        ),
        defaultPausesAfterMs = listOf(200L, 240L)
    ),
    NIGHT_DRIVE(
        id = "night_drive",
        title = "Night Drive",
        category = AquaCueCategory.PERSONALITY,
        subtitle = "When headlights turn on late at night",
        filenameKeywords = listOf("night", "late"),
        defaultSegments = listOf(
            "Getting pretty late out there, {owner}.",
            "Headlights are on, so let's take it easy and get there safely."
        ),
        defaultPausesAfterMs = listOf(200L, 240L)
    ),
    LONG_TIME_PARKED(
        id = "long_time_parked",
        title = "Long Time Parked",
        category = AquaCueCategory.PERSONALITY,
        subtitle = "After 24+ hours away from the car",
        filenameKeywords = listOf("parked", "waiting"),
        defaultSegments = listOf(
            "Well hello again, {owner}.",
            "It's been a little while, good to be back on the road with you."
        ),
        defaultPausesAfterMs = listOf(200L, 240L)
    );

    fun resolveSegments(ownerName: String, customText: String?): List<String> {
        val cleanOwner = ownerName.trim().ifEmpty { "Dinuja" }
        val source = customText?.trim()?.takeIf { it.isNotEmpty() }
        if (source != null) {
            return source.split("\n")
                .map { it.replace("{owner}", cleanOwner).trim() }
                .filter { it.isNotEmpty() }
        }
        return defaultSegments.map { it.replace("{owner}", cleanOwner) }
    }
}

enum class WelcomeGreetingMode(val label: String) {
    AUTO("Auto (Time of Day)"),
    PRIMARY("Primary Welcome"),
    MORNING("Morning Startup"),
    EVENING("Evening Startup")
}

data class CustomCueMedia(
    val uri: String,
    val displayName: String
)

data class AquaVoiceOption(
    val name: String,
    val displayLabel: String,
    val localeLabel: String,
    val qualityTag: String,
    val requiresNetwork: Boolean
)

data class AquaVoiceState(
    val enabled: Boolean = true,
    val ownerName: String = "Dinuja",
    val greetingMode: WelcomeGreetingMode = WelcomeGreetingMode.AUTO,
    val autoWelcomeOnStart: Boolean = true,
    val seatbeltReminderEnabled: Boolean = true,
    val hourlyRemindersEnabled: Boolean = true,
    val personalityLinesEnabled: Boolean = true,
    val speechRate: Float = 0.94f,
    val speechPitch: Float = 1.00f,
    val selectedAiVoiceId: String = AquaAiVoicePersona.SULAFAT.voiceId,
    val cachedAiCues: Set<AquaVoiceCue> = emptySet(),
    val isGeneratingVoicePack: Boolean = false,
    val generatingCue: AquaVoiceCue? = null,
    val ttsReady: Boolean = false,
    val activeVoiceLabel: String = "Sulafat • Warm Female Companion (AI)",
    val selectedVoiceName: String? = null,
    val availableVoices: List<AquaVoiceOption> = emptyList(),
    val isSpeaking: Boolean = false,
    val activeCue: AquaVoiceCue? = null,
    val spokenPreviewText: String? = null,
    val customAudioMap: Map<AquaVoiceCue, CustomCueMedia> = emptyMap(),
    val customScriptMap: Map<AquaVoiceCue, String> = emptyMap(),
    val statusNote: String? = null
)
