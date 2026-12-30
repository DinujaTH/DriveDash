package com.example.media

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.data.PrefsStore
import com.example.model.AquaAiVoicePersona
import com.example.model.AquaVoiceCue
import com.example.model.AquaVoiceOption
import com.example.model.AquaVoiceState
import com.example.model.CustomCueMedia
import com.example.model.WelcomeGreetingMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.Calendar
import java.util.Locale

private const val TAG = "AquaVoiceEngine"
private const val PRIMARY_TTS_MODEL = "gemini-3.1-flash-tts-preview"
private const val FALLBACK_TTS_MODEL = "gemini-3.1-flash-tts-preview"
private const val LIVE_SPEAK_TIMEOUT_MS = 4_500L
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private const val COMPANION_SPEECH_STYLE =
    "soft, warm, mature female companion in a car talking naturally in everyday English, relaxed conversational tone, medium-slow unhurried pace, smooth connected phrasing, genuine gentle warmth, not an announcement"

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

/**
 * Toyota Aqua Personal Voice Companion engine powered by Gemini 3.8 Flash TTS via Firebase AI Logic.
 * - Synthesizes natural, human-sounding female companion WAV recordings cached locally per cue
 *   using a consistent selected AI voice persona (default: Sulafat) and conversational style.
 * - Plays cached recordings instantaneously offline with transient car audio focus ducking.
 * - Falls back gracefully to tuned on-device Android TTS only when offline before cache population,
 *   or plays user-attached .mp3/.wav audio clips per cue.
 */
class AquaVoiceEngine(
    context: Context,
    private val prefsStore: PrefsStore,
    private val scope: CoroutineScope
) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val voiceCacheDir = File(appContext.filesDir, "aqua_voices").apply { mkdirs() }

    private val initialAiVoiceId = prefsStore.getSelectedAiVoiceId()
    private val initialPersona = findPersona(initialAiVoiceId)

    private val _state = MutableStateFlow(
        AquaVoiceState(
            enabled = prefsStore.isVoiceEnabled(),
            ownerName = prefsStore.getOwnerName(),
            greetingMode = prefsStore.getWelcomeGreetingMode(),
            autoWelcomeOnStart = prefsStore.isAutoWelcomeOnStart(),
            seatbeltReminderEnabled = prefsStore.isSeatbeltReminderEnabled(),
            hourlyRemindersEnabled = prefsStore.isHourlyRemindersEnabled(),
            personalityLinesEnabled = prefsStore.isPersonalityLinesEnabled(),
            speechRate = prefsStore.getVoiceSpeechRate(),
            speechPitch = prefsStore.getVoiceSpeechPitch(),
            selectedAiVoiceId = initialPersona.voiceId,
            activeVoiceLabel = "${initialPersona.displayName} • ${initialPersona.traitLabel} (AI)",
            selectedVoiceName = prefsStore.getSelectedVoiceName(),
            customAudioMap = prefsStore.getCustomCueAudioMap(),
            customScriptMap = prefsStore.getCustomCueScripts()
        )
    )
    val state: StateFlow<AquaVoiceState> = _state.asStateFlow()

    private val aiModelCache = mutableMapOf<Pair<String, String>, GenerativeModel>()

    private var tts: TextToSpeech? = null
    private var mediaPlayer: MediaPlayer? = null
    private var focusRequest: AudioFocusRequest? = null
    private var hasTransientFocus = false
    private var startupTriggered = false
    private var seatbeltJob: Job? = null
    private var activeSpeakJob: Job? = null
    private var packGenerateJob: Job? = null
    private var pendingStartupGreeting = false
    private var currentFinalUtteranceId: String? = null
    private var voiceMap: Map<String, Voice> = emptyMap()

    private var sessionMusicLinePlayed = false
    private var sessionNightLinePlayed = false
    private var lastLongJourneyMarkSec = 0L
    private var lastDrivingReminderMarkSec = 0L
    private var geminiUnavailableThisSession = false
    private var triedGoogleTtsFallback = false
    private var pendingSpeechCue: Pair<AquaVoiceCue, Boolean>? = null
    private var ttsTimeoutJob: Job? = null
    private var lastRetriedOfflineSpeak = false
    private var activeOfflineRetryAction: (() -> Unit)? = null

    // Use USAGE_MEDIA + CONTENT_TYPE_SPEECH because many Android car players route
    // navigation-usage streams to a separate muted MCU mixer channel.
    private val ttsAudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    init {
        refreshCachedAiCues()
        initTtsEngine()
    }

    private fun initTtsEngine() {
        runCatching {
            tts = TextToSpeech(appContext, this)
        }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            if (!triedGoogleTtsFallback) {
                triedGoogleTtsFallback = true
                runCatching { tts?.shutdown() }
                val googleAttempt = runCatching {
                    tts = TextToSpeech(appContext, this, "com.google.android.tts")
                }.isSuccess
                if (googleAttempt) return
            }
            _state.update {
                it.copy(
                    ttsReady = false,
                    statusNote = "Device TTS unavailable — tap Attach Audio to add custom voice clips"
                )
            }
            pendingSpeechCue = null
            if (pendingStartupGreeting) {
                pendingStartupGreeting = false
            }
            return
        }

        val engine = tts ?: return
        runCatching { engine.setAudioAttributes(ttsAudioAttributes) }

        val optionsAndMap = buildFemaleVoiceOptions(engine)
        voiceMap = optionsAndMap.second
        val options = optionsAndMap.first

        val savedVoiceName = _state.value.selectedVoiceName
        val savedVoice = savedVoiceName?.let { voiceMap[it] }
        val chosenVoice = if (savedVoice != null && !savedVoice.isNetworkConnectionRequired) {
            savedVoice
        } else {
            selectBestNaturalFemaleVoice(engine)
        }

        if (chosenVoice != null) {
            runCatching { engine.voice = chosenVoice }
            prefsStore.setSelectedVoiceName(chosenVoice.name)
        } else {
            applyDefaultLocalLanguage(engine)
        }

        engine.setSpeechRate(_state.value.speechRate)
        engine.setPitch(_state.value.speechPitch)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                if (utteranceId != null && utteranceId == currentFinalUtteranceId) {
                    activeOfflineRetryAction = null
                    finishSpeechSession()
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId != null && utteranceId == currentFinalUtteranceId) {
                    handleTtsUtteranceError()
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId != null && utteranceId == currentFinalUtteranceId) {
                    handleTtsUtteranceError()
                }
            }
        })

        _state.update {
            it.copy(
                ttsReady = true,
                selectedVoiceName = chosenVoice?.name,
                availableVoices = options
            )
        }

        val queuedCue = pendingSpeechCue
        pendingSpeechCue = null
        if (queuedCue != null) {
            speakCue(queuedCue.first, ignoreMasterDisable = queuedCue.second)
        } else if (pendingStartupGreeting) {
            pendingStartupGreeting = false
            triggerStartupSequence()
        }
    }

    private fun handleTtsUtteranceError() {
        val retry = activeOfflineRetryAction
        if (!lastRetriedOfflineSpeak && retry != null) {
            lastRetriedOfflineSpeak = true
            activeOfflineRetryAction = null
            scope.launch(Dispatchers.Main) {
                retry()
            }
        } else {
            activeOfflineRetryAction = null
            finishSpeechSession()
        }
    }

    private fun applyDefaultLocalLanguage(engine: TextToSpeech) {
        val res = runCatching { engine.setLanguage(Locale.US) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            val uk = runCatching { engine.setLanguage(Locale.UK) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (uk == TextToSpeech.LANG_MISSING_DATA || uk == TextToSpeech.LANG_NOT_SUPPORTED) {
                runCatching { engine.setLanguage(Locale.getDefault()) }
            }
        }
    }

    fun selectAiVoicePersona(voiceId: String) {
        val persona = findPersona(voiceId)
        geminiUnavailableThisSession = false
        prefsStore.setSelectedAiVoiceId(persona.voiceId)
        _state.update {
            it.copy(
                selectedAiVoiceId = persona.voiceId,
                activeVoiceLabel = "${persona.displayName} • ${persona.traitLabel} (AI)",
                statusNote = "Companion voice set to ${persona.displayName} (${persona.traitLabel})"
            )
        }
        refreshCachedAiCues()
        speakCue(AquaVoiceCue.PRIMARY_WELCOME, ignoreMasterDisable = true)
    }

    fun selectAndPreviewVoice(voiceName: String) {
        val engine = tts ?: return
        val voice = voiceMap[voiceName] ?: return
        engine.voice = voice
        prefsStore.setSelectedVoiceName(voiceName)
        val label = formatFriendlyVoiceLabel(voice)
        _state.update {
            it.copy(
                selectedVoiceName = voiceName,
                statusNote = "Offline fallback voice: $label"
            )
        }
        val owner = _state.value.ownerName.ifBlank { "Dinuja" }
        speakOfflineTtsText(
            segments = listOf(
                "Hey $owner, offline backup voice is ready whenever you need it."
            ),
            pausesMs = listOf(220L),
            cueForUi = null,
            previewLabel = "Hey $owner, offline backup voice is ready whenever you need it."
        )
    }

    fun resetNaturalHumanTone() {
        setSpeechRate(0.94f)
        setSpeechPitch(1.00f)
        _state.update {
            it.copy(statusNote = "Restored relaxed conversational pace (0.94x • natural pitch)")
        }
    }

    fun prepareAllAiVoices() {
        if (_state.value.isGeneratingVoicePack) return
        geminiUnavailableThisSession = false
        if (!isInternetAvailable()) {
            _state.update {
                it.copy(statusNote = "Connect to Wi-Fi or mobile data to generate AI companion voice clips.")
            }
            return
        }

        packGenerateJob?.cancel()
        packGenerateJob = scope.launch {
            _state.update {
                it.copy(
                    isGeneratingVoicePack = true,
                    statusNote = "Preparing natural companion voices..."
                )
            }
            var created = 0
            var alreadyCached = 0
            var lastError: String? = null

            try {
                val cues = AquaVoiceCue.entries
                for (cue in cues) {
                    currentCoroutineContext().ensureActive()
                    val current = _state.value
                    val spoken = buildSpokenTranscript(cue, current)
                    val cacheFile = getCacheFile(current.selectedAiVoiceId, cue, spoken)
                    if (cacheFile.exists() && cacheFile.length() > 44L) {
                        alreadyCached++
                        continue
                    }

                    _state.update {
                        it.copy(
                            generatingCue = cue,
                            statusNote = "Recording ${cue.title} (${created + alreadyCached + 1}/${cues.size})..."
                        )
                    }

                    try {
                        val wavBytes = synthesizeSpeechWav(current.selectedAiVoiceId, spoken)
                        withContext(Dispatchers.IO) {
                            cacheFile.writeBytes(wavBytes)
                        }
                        created++
                        refreshCachedAiCues()
                    } catch (e: TimeoutCancellationException) {
                        Log.e(TAG, "Timed out generating voice pack cue ${cue.id}", e)
                        lastError = "Timed out generating ${cue.title}. Try again on a steady connection."
                        break
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed generating voice pack cue ${cue.id}", e)
                        lastError = e.localizedMessage ?: "Failed generating ${cue.title}."
                        break
                    }
                }
            } finally {
                _state.update {
                    it.copy(
                        isGeneratingVoicePack = false,
                        generatingCue = null,
                        statusNote = lastError ?: if (created > 0) {
                            "Saved $created AI voice clips offline (${_state.value.selectedAiVoiceId})."
                        } else {
                            "All ${AquaVoiceCue.entries.size} companion voice clips are already cached offline."
                        }
                    )
                }
            }
        }
    }

    fun onDashboardStarted() {
        if (startupTriggered) return
        startupTriggered = true
        if (!_state.value.enabled || !_state.value.autoWelcomeOnStart) return

        scope.launch {
            delay(1000L)
            triggerStartupSequence()
        }
    }

    fun replayWelcome() {
        val cue = chooseWelcomeCueForNow(respectSpecialGaps = false)
        speakCue(cue, ignoreMasterDisable = true)
    }

    fun triggerStartupSequence() {
        if (!_state.value.enabled) return
        val cue = chooseWelcomeCueForNow(respectSpecialGaps = true)
        prefsStore.setLastStartupEpochMs(System.currentTimeMillis())
        speakCue(cue)

        if (_state.value.seatbeltReminderEnabled) {
            seatbeltJob?.cancel()
            seatbeltJob = scope.launch {
                delay(12_000L)
                if (_state.value.enabled && _state.value.seatbeltReminderEnabled && !_state.value.isSpeaking) {
                    speakCue(AquaVoiceCue.SEATBELT_REMINDER)
                }
            }
        }
    }

    fun onDriveTimeUpdated(driveSeconds: Long) {
        val current = _state.value
        if (!current.enabled || !current.hourlyRemindersEnabled) return
        if (driveSeconds <= 0L) {
            lastLongJourneyMarkSec = 0L
            lastDrivingReminderMarkSec = 0L
            return
        }

        val oneHourBucket = driveSeconds / 3600L
        if (oneHourBucket >= 1L && oneHourBucket > lastLongJourneyMarkSec) {
            lastLongJourneyMarkSec = oneHourBucket
            if (!current.isSpeaking) {
                speakCue(AquaVoiceCue.LONG_JOURNEY)
            }
            return
        }

        val ninetyMinBucket = driveSeconds / 5400L
        if (ninetyMinBucket >= 1L && ninetyMinBucket > lastDrivingReminderMarkSec) {
            lastDrivingReminderMarkSec = ninetyMinBucket
            if (!current.isSpeaking) {
                speakCue(AquaVoiceCue.DRIVING_REMINDER)
            }
        }
    }

    fun onMusicPlaybackStarted() {
        val current = _state.value
        if (!current.enabled || !current.personalityLinesEnabled || sessionMusicLinePlayed) return
        sessionMusicLinePlayed = true
        if (current.isSpeaking) return
        scope.launch {
            delay(450L)
            if (_state.value.enabled && !_state.value.isSpeaking) {
                speakCue(AquaVoiceCue.MUSIC_STARTS)
            }
        }
    }

    fun onHeadlightsChanged(headlightsOn: Boolean) {
        val current = _state.value
        if (!headlightsOn || !current.enabled || !current.personalityLinesEnabled || sessionNightLinePlayed) return
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hour >= 19 || hour < 5) {
            sessionNightLinePlayed = true
            if (!current.isSpeaking) {
                speakCue(AquaVoiceCue.NIGHT_DRIVE)
            }
        }
    }

    fun speakCue(cue: AquaVoiceCue, ignoreMasterDisable: Boolean = false) {
        val current = _state.value
        if (!ignoreMasterDisable && !current.enabled) return

        stopSpeaking(abandonFocus = false)

        val segments = cue.resolveSegments(
            ownerName = current.ownerName,
            customText = current.customScriptMap[cue]
        )
        val preview = segments.joinToString(" ")

        // 1. User-attached custom audio file always takes top priority
        val customMedia = current.customAudioMap[cue]
        if (customMedia != null) {
            requestTransientFocus()
            if (playAudioUri(cue, Uri.parse(customMedia.uri), preview, "Playing custom audio: ${customMedia.displayName}")) {
                return
            }
        }

        // 2. Cached Gemini AI WAV audio plays instantaneously offline
        val voiceId = current.selectedAiVoiceId
        val cacheFile = getCacheFile(voiceId, cue, preview)
        if (cacheFile.exists() && cacheFile.length() > 44L) {
            requestTransientFocus()
            if (playAudioFile(cue, cacheFile, preview, "$voiceId • Natural AI Companion")) {
                return
            }
        }

        // 3. Offline, blocked, OR automatic background/startup cue:
        //    Speak immediately with local device TTS so car greetings never hang or stay silent!
        if (!isInternetAvailable() || geminiUnavailableThisSession || !ignoreMasterDisable) {
            fallbackToDeviceTtsOrQueue(cue, ignoreMasterDisable, segments, preview, reasonNote = null)
            if (isInternetAvailable() && !geminiUnavailableThisSession) {
                warmCueCacheInBackground(voiceId, cue, preview, cacheFile)
            }
            return
        }

        // 4. Interactive tap while online: short 4.5s Gemini attempt, then immediate device TTS fallback
        activeSpeakJob = scope.launch {
            _state.update {
                it.copy(
                    generatingCue = cue,
                    statusNote = "Preparing companion voice for ${cue.title}..."
                )
            }
            try {
                val wavBytes = withTimeout(LIVE_SPEAK_TIMEOUT_MS) {
                    synthesizeSpeechWav(voiceId, preview)
                }
                withContext(Dispatchers.IO) {
                    cacheFile.writeBytes(wavBytes)
                }
                refreshCachedAiCues()
                requestTransientFocus()
                _state.update { it.copy(generatingCue = null) }
                if (!playAudioFile(cue, cacheFile, preview, "$voiceId • Natural AI Companion")) {
                    fallbackToDeviceTtsOrQueue(cue, ignoreMasterDisable, segments, preview, reasonNote = null)
                }
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Gemini TTS exceeded ${LIVE_SPEAK_TIMEOUT_MS}ms for ${cue.id}; speaking locally", e)
                _state.update { it.copy(generatingCue = null) }
                fallbackToDeviceTtsOrQueue(
                    cue,
                    ignoreMasterDisable,
                    segments,
                    preview,
                    reasonNote = "Using device companion voice"
                )
            } catch (e: CancellationException) {
                _state.update { it.copy(generatingCue = null) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini TTS failed for ${cue.id}", e)
                val msg = e.message.orEmpty().lowercase()
                if ("403" in msg || "app check" in msg || "forbidden" in msg || "attestation" in msg || "not found" in msg || "404" in msg) {
                    geminiUnavailableThisSession = true
                }
                _state.update { it.copy(generatingCue = null) }
                fallbackToDeviceTtsOrQueue(
                    cue,
                    ignoreMasterDisable,
                    segments,
                    preview,
                    reasonNote = "Using device companion voice"
                )
            }
        }
    }

    private fun warmCueCacheInBackground(
        voiceId: String,
        cue: AquaVoiceCue,
        transcript: String,
        cacheFile: File
    ) {
        scope.launch {
            runCatching {
                val wavBytes = withTimeout(12_000L) { synthesizeSpeechWav(voiceId, transcript) }
                withContext(Dispatchers.IO) { cacheFile.writeBytes(wavBytes) }
                refreshCachedAiCues()
            }.onFailure { err ->
                val msg = err.message.orEmpty().lowercase()
                if ("403" in msg || "app check" in msg || "forbidden" in msg || "attestation" in msg) {
                    geminiUnavailableThisSession = true
                }
            }
        }
    }

    private fun fallbackToDeviceTtsOrQueue(
        cue: AquaVoiceCue,
        ignoreMasterDisable: Boolean,
        segments: List<String>,
        preview: String,
        reasonNote: String?
    ) {
        if (_state.value.ttsReady && tts != null) {
            speakOfflineTtsText(
                segments = segments,
                pausesMs = cue.defaultPausesAfterMs,
                cueForUi = cue,
                previewLabel = preview,
                overrideStatusNote = reasonNote
            )
        } else {
            pendingSpeechCue = cue to ignoreMasterDisable
            if (tts == null) {
                initTtsEngine()
            }
            _state.update {
                it.copy(
                    isSpeaking = false,
                    activeCue = null,
                    statusNote = reasonNote ?: "Initializing car voice engine..."
                )
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun synthesizeSpeechWav(voiceId: String, spokenTranscript: String): ByteArray {
        val primary = getOrCreateTtsModel(PRIMARY_TTS_MODEL, voiceId)
        val fallback = getOrCreateTtsModel(FALLBACK_TTS_MODEL, voiceId)

        val prompt = content {
            text(
                text = spokenTranscript,
                speechMetadata = SpeechMetadata(style = COMPANION_SPEECH_STYLE)
            )
        }

        val response = runWithFallback(primary, fallback) { model ->
            model.generateContent(prompt)
        }

        val parts = response.candidates.firstOrNull()?.content?.parts.orEmpty()
        val audioPart = parts.filterIsInstance<InlineDataPart>().firstOrNull()
            ?: throw IllegalStateException("AI voice model returned no audio data.")

        val wavBytes = audioPart.inlineData
        if (wavBytes.size <= 44) {
            throw IllegalStateException("AI voice model returned empty audio.")
        }
        return wavBytes
    }

    @OptIn(PublicPreviewAPI::class)
    private fun getOrCreateTtsModel(modelName: String, voiceId: String): GenerativeModel {
        val key = modelName to voiceId
        return aiModelCache.getOrPut(key) {
            val config = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(
                    voice = com.google.firebase.ai.type.Voice(voiceId),
                    languageCode = "en-US"
                )
            }
            Firebase.ai(backend = GenerativeBackend.googleAI())
                .generativeModel(
                    modelName = modelName,
                    generationConfig = config
                )
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary TTS model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary TTS model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun speakOfflineTtsText(
        segments: List<String>,
        pausesMs: List<Long>,
        cueForUi: AquaVoiceCue?,
        previewLabel: String,
        overrideStatusNote: String? = null
    ) {
        val current = _state.value
        val engine = tts
        if (engine == null || !current.ttsReady) {
            abandonTransientFocus()
            _state.update {
                it.copy(
                    isSpeaking = false,
                    activeCue = null,
                    statusNote = "Offline voice engine unavailable — attach custom audio or check TTS."
                )
            }
            return
        }

        // Best-effort ducking; never abort speech if car head-unit MCU denies focus
        requestTransientFocus()

        val mediaVol = runCatching { audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(1)
        val effectiveNote = if (mediaVol == 0) {
            "Car media volume is 0 — turn up volume to hear Aqua"
        } else {
            overrideStatusNote ?: "Companion device voice active"
        }

        engine.setSpeechRate(current.speechRate)
        engine.setPitch(current.speechPitch)
        runCatching { engine.setAudioAttributes(ttsAudioAttributes) }

        _state.update {
            it.copy(
                isSpeaking = true,
                activeCue = cueForUi,
                spokenPreviewText = previewLabel,
                statusNote = effectiveNote
            )
        }

        val uttId = "aqua_${cueForUi?.id ?: "preview"}_${System.currentTimeMillis()}"
        currentFinalUtteranceId = uttId

        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }

        val cohesiveTranscript = segments.joinToString(" ")
        lastRetriedOfflineSpeak = false
        activeOfflineRetryAction = {
            val safeEngine = tts
            if (safeEngine != null) {
                applyDefaultLocalLanguage(safeEngine)
                val fallbackLocal = runCatching { safeEngine.voices }
                    .getOrNull()
                    ?.firstOrNull { !it.isNetworkConnectionRequired && it.locale.language.equals("en", true) }
                if (fallbackLocal != null) {
                    runCatching { safeEngine.voice = fallbackLocal }
                }
                val retryId = "aqua_retry_${System.currentTimeMillis()}"
                currentFinalUtteranceId = retryId
                val retryRes = runCatching {
                    safeEngine.speak(cohesiveTranscript, TextToSpeech.QUEUE_FLUSH, params, retryId)
                }.getOrDefault(TextToSpeech.ERROR)
                if (retryRes == TextToSpeech.ERROR) {
                    finishSpeechSession()
                }
            } else {
                finishSpeechSession()
            }
        }

        val speakRes = runCatching {
            engine.speak(cohesiveTranscript, TextToSpeech.QUEUE_FLUSH, params, uttId)
        }.getOrDefault(TextToSpeech.ERROR)

        if (speakRes == TextToSpeech.ERROR) {
            val retryNow = activeOfflineRetryAction
            lastRetriedOfflineSpeak = true
            activeOfflineRetryAction = null
            if (retryNow != null) {
                retryNow()
            } else {
                finishSpeechSession()
                _state.update { it.copy(statusNote = "Device TTS playback error — check TTS settings") }
            }
            return
        }

        // Guard against car head-unit TTS engines that omit UtteranceProgressListener callbacks
        ttsTimeoutJob?.cancel()
        ttsTimeoutJob = scope.launch {
            delay(14_000L)
            if (_state.value.isSpeaking && currentFinalUtteranceId == uttId) {
                activeOfflineRetryAction = null
                finishSpeechSession()
            }
        }
    }

    fun stopSpeaking(abandonFocus: Boolean = true) {
        activeSpeakJob?.cancel()
        activeSpeakJob = null
        ttsTimeoutJob?.cancel()
        ttsTimeoutJob = null
        activeOfflineRetryAction = null
        currentFinalUtteranceId = null
        runCatching { tts?.stop() }
        releaseMediaPlayer()
        if (abandonFocus) {
            abandonTransientFocus()
        }
        _state.update {
            it.copy(
                isSpeaking = false,
                activeCue = null,
                generatingCue = null,
                spokenPreviewText = null
            )
        }
    }

    private fun playAudioFile(
        cue: AquaVoiceCue,
        file: File,
        previewText: String,
        statusLabel: String
    ): Boolean {
        val player = MediaPlayer().apply {
            setAudioAttributes(ttsAudioAttributes)
            setOnCompletionListener {
                scope.launch {
                    delay(250L)
                    finishSpeechSession()
                }
            }
            setOnErrorListener { _, _, _ ->
                finishSpeechSession()
                true
            }
        }
        val ok = runCatching {
            player.setDataSource(file.absolutePath)
            player.prepare()
            applySubtlePaceIfAdjusted(player)
            player.start()
        }.isSuccess

        return if (ok) {
            mediaPlayer = player
            _state.update {
                it.copy(
                    isSpeaking = true,
                    activeCue = cue,
                    spokenPreviewText = previewText,
                    statusNote = statusLabel
                )
            }
            true
        } else {
            runCatching { player.release() }
            false
        }
    }

    private fun playAudioUri(
        cue: AquaVoiceCue,
        uri: Uri,
        previewText: String,
        statusLabel: String
    ): Boolean {
        val player = MediaPlayer().apply {
            setAudioAttributes(ttsAudioAttributes)
            setOnCompletionListener {
                scope.launch {
                    delay(300L)
                    finishSpeechSession()
                }
            }
            setOnErrorListener { _, _, _ ->
                finishSpeechSession()
                true
            }
        }
        val ok = runCatching {
            player.setDataSource(appContext, uri)
            player.prepare()
            player.start()
        }.isSuccess

        return if (ok) {
            mediaPlayer = player
            _state.update {
                it.copy(
                    isSpeaking = true,
                    activeCue = cue,
                    spokenPreviewText = previewText,
                    statusNote = statusLabel
                )
            }
            true
        } else {
            runCatching { player.release() }
            false
        }
    }

    private fun applySubtlePaceIfAdjusted(player: MediaPlayer) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val rate = _state.value.speechRate
        // Keep native 1.00x studio fidelity when slider is near the default 0.94x setting
        val playbackSpeed = if (kotlin.math.abs(rate - 0.94f) < 0.02f) {
            1.0f
        } else {
            (rate / 0.94f).coerceIn(0.85f, 1.15f)
        }
        if (kotlin.math.abs(playbackSpeed - 1.0f) >= 0.02f) {
            runCatching {
                player.playbackParams = player.playbackParams.setSpeed(playbackSpeed)
            }
        }
    }

    private fun finishSpeechSession() {
        ttsTimeoutJob?.cancel()
        ttsTimeoutJob = null
        currentFinalUtteranceId = null
        releaseMediaPlayer()
        abandonTransientFocus()
        _state.update {
            it.copy(
                isSpeaking = false,
                activeCue = null,
                spokenPreviewText = null
            )
        }
    }

    private fun chooseWelcomeCueForNow(respectSpecialGaps: Boolean): AquaVoiceCue {
        val current = _state.value
        when (current.greetingMode) {
            WelcomeGreetingMode.PRIMARY -> return AquaVoiceCue.PRIMARY_WELCOME
            WelcomeGreetingMode.MORNING -> return AquaVoiceCue.MORNING_WELCOME
            WelcomeGreetingMode.EVENING -> return AquaVoiceCue.EVENING_WELCOME
            WelcomeGreetingMode.AUTO -> Unit
        }

        val now = System.currentTimeMillis()
        val lastStart = prefsStore.getLastStartupEpochMs()
        if (respectSpecialGaps && current.personalityLinesEnabled && lastStart > 0L) {
            val gapMs = now - lastStart
            if (gapMs in 60_000L..7_200_000L) {
                return AquaVoiceCue.REPEATED_STARTUP
            }
            if (gapMs >= 86_400_000L) {
                return AquaVoiceCue.LONG_TIME_PARKED
            }
        }

        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)

        return when {
            hour in 5..11 -> AquaVoiceCue.MORNING_WELCOME
            hour in 17..23 -> AquaVoiceCue.EVENING_WELCOME
            respectSpecialGaps && current.personalityLinesEnabled &&
                (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY) -> AquaVoiceCue.WEEKEND
            else -> AquaVoiceCue.PRIMARY_WELCOME
        }
    }

    // Configuration & Custom Media Mutations
    fun setEnabled(enabled: Boolean) {
        prefsStore.setVoiceEnabled(enabled)
        _state.update { it.copy(enabled = enabled) }
        if (!enabled) {
            stopSpeaking()
        }
    }

    fun setOwnerName(name: String) {
        val clean = name.trim().ifBlank { "Dinuja" }
        prefsStore.setOwnerName(clean)
        _state.update {
            it.copy(
                ownerName = clean,
                statusNote = "Driver name updated to $clean"
            )
        }
        refreshCachedAiCues()
    }

    fun setGreetingMode(mode: WelcomeGreetingMode) {
        prefsStore.setWelcomeGreetingMode(mode)
        _state.update { it.copy(greetingMode = mode) }
    }

    fun setAutoWelcomeOnStart(enabled: Boolean) {
        prefsStore.setAutoWelcomeOnStart(enabled)
        _state.update { it.copy(autoWelcomeOnStart = enabled) }
    }

    fun setSeatbeltReminderEnabled(enabled: Boolean) {
        prefsStore.setSeatbeltReminderEnabled(enabled)
        _state.update { it.copy(seatbeltReminderEnabled = enabled) }
    }

    fun setHourlyRemindersEnabled(enabled: Boolean) {
        prefsStore.setHourlyRemindersEnabled(enabled)
        _state.update { it.copy(hourlyRemindersEnabled = enabled) }
    }

    fun setPersonalityLinesEnabled(enabled: Boolean) {
        prefsStore.setPersonalityLinesEnabled(enabled)
        _state.update { it.copy(personalityLinesEnabled = enabled) }
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.80f, 1.15f)
        prefsStore.setVoiceSpeechRate(clamped)
        _state.update { it.copy(speechRate = clamped) }
        tts?.setSpeechRate(clamped)
    }

    fun setSpeechPitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.88f, 1.12f)
        prefsStore.setVoiceSpeechPitch(clamped)
        _state.update { it.copy(speechPitch = clamped) }
        tts?.setPitch(clamped)
    }

    fun attachCustomAudio(cue: AquaVoiceCue, uri: Uri) {
        scope.launch {
            val media = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val name = resolveDisplayName(uri)
                CustomCueMedia(uri = uri.toString(), displayName = name)
            }
            val updated = _state.value.customAudioMap.toMutableMap().apply {
                put(cue, media)
            }
            prefsStore.saveCustomCueAudioMap(updated)
            _state.update {
                it.copy(
                    customAudioMap = updated,
                    statusNote = "Attached \"${media.displayName}\" to ${cue.title}"
                )
            }
        }
    }

    fun removeCustomAudio(cue: AquaVoiceCue) {
        val updated = _state.value.customAudioMap.toMutableMap().apply {
            remove(cue)
        }
        prefsStore.saveCustomCueAudioMap(updated)
        _state.update {
            it.copy(
                customAudioMap = updated,
                statusNote = "Switched ${cue.title} back to ${_state.value.activeVoiceLabel}"
            )
        }
    }

    fun importVoicePackFolder(treeUri: Uri) {
        scope.launch {
            _state.update { it.copy(statusNote = "Matching custom voice clips in folder...") }
            val (folder, tracks) = MusicScanner.scanFolderTree(appContext, treeUri)
            val matched = _state.value.customAudioMap.toMutableMap()
            var matchCount = 0

            tracks.forEach { track ->
                val normalized = track.title.lowercase().replace('-', '_')
                val matchedCue = AquaVoiceCue.entries.firstOrNull { cue ->
                    cue.filenameKeywords.any { kw -> kw in normalized }
                }
                if (matchedCue != null) {
                    matched[matchedCue] = CustomCueMedia(uri = track.uri, displayName = track.title)
                    matchCount++
                }
            }

            prefsStore.saveCustomCueAudioMap(matched)
            _state.update {
                it.copy(
                    customAudioMap = matched,
                    statusNote = if (matchCount > 0) {
                        "Matched $matchCount voice files from ${folder.name}"
                    } else {
                        "No cue filenames matched in ${folder.name} (e.g. morning, evening, seatbelt, fuel)"
                    }
                )
            }
        }
    }

    fun updateCustomScript(cue: AquaVoiceCue, customText: String) {
        val updated = _state.value.customScriptMap.toMutableMap()
        if (customText.isBlank()) {
            updated.remove(cue)
        } else {
            updated[cue] = customText.trim()
        }
        prefsStore.saveCustomCueScripts(updated)
        _state.update { it.copy(customScriptMap = updated) }
        refreshCachedAiCues()
    }

    fun resetCueScript(cue: AquaVoiceCue) {
        val updated = _state.value.customScriptMap.toMutableMap().apply { remove(cue) }
        prefsStore.saveCustomCueScripts(updated)
        _state.update { it.copy(customScriptMap = updated) }
        refreshCachedAiCues()
    }

    private fun refreshCachedAiCues() {
        val current = _state.value
        val cached = AquaVoiceCue.entries.filter { cue ->
            val spoken = buildSpokenTranscript(cue, current)
            val file = getCacheFile(current.selectedAiVoiceId, cue, spoken)
            file.exists() && file.length() > 44L
        }.toSet()
        _state.update { it.copy(cachedAiCues = cached) }
    }

    private fun buildSpokenTranscript(cue: AquaVoiceCue, state: AquaVoiceState): String {
        return cue.resolveSegments(
            ownerName = state.ownerName,
            customText = state.customScriptMap[cue]
        ).joinToString(" ")
    }

    private fun getCacheFile(voiceId: String, cue: AquaVoiceCue, spokenTranscript: String): File {
        val hash = spokenTranscript.hashCode().toUInt().toString(16)
        val safeVoice = voiceId.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
        return File(voiceCacheDir, "${safeVoice}_${cue.id}_$hash.wav")
    }

    private fun findPersona(voiceId: String): AquaAiVoicePersona {
        return AquaAiVoicePersona.entries.firstOrNull {
            it.voiceId.equals(voiceId, ignoreCase = true)
        } ?: AquaAiVoicePersona.SULAFAT
    }

    private fun resolveDisplayName(uri: Uri): String {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val raw = cursor.getString(idx)
                        if (!raw.isNullOrBlank()) return raw.substringBeforeLast('.')
                    }
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Custom Voice"
    }

    private fun buildFemaleVoiceOptions(engine: TextToSpeech): Pair<List<AquaVoiceOption>, Map<String, Voice>> {
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        val isOnline = isInternetAvailable()
        val englishVoices = voices
            .filter { it.locale.language.equals("en", ignoreCase = true) }
            .filter { !it.isNetworkConnectionRequired || isOnline }
            .sortedByDescending { scoreVoiceNaturalness(it, isOnline) }

        val nonMale = englishVoices.filterNot { isKnownMaleVoice(it) }
        val finalPool = (if (nonMale.isNotEmpty()) nonMale else englishVoices).take(8)

        val options = finalPool.map { v ->
            AquaVoiceOption(
                name = v.name,
                displayLabel = formatFriendlyVoiceLabel(v),
                localeLabel = v.locale.country.ifBlank { "EN" },
                qualityTag = when {
                    v.isNetworkConnectionRequired -> "HD Neural"
                    v.quality >= Voice.QUALITY_VERY_HIGH -> "HD Local"
                    v.quality >= Voice.QUALITY_HIGH -> "Natural"
                    else -> "Standard"
                },
                requiresNetwork = v.isNetworkConnectionRequired
            )
        }
        val map = finalPool.associateBy { it.name }
        return options to map
    }

    private fun selectBestNaturalFemaleVoice(engine: TextToSpeech): Voice? {
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        val isOnline = isInternetAvailable()
        val localEnglish = voices.filter { v ->
            v.locale.language.equals("en", ignoreCase = true) && !v.isNetworkConnectionRequired
        }
        val pool = if (localEnglish.isNotEmpty()) {
            localEnglish
        } else {
            voices.filter { v ->
                v.locale.language.equals("en", ignoreCase = true) && (!v.isNetworkConnectionRequired || isOnline)
            }
        }
        if (pool.isEmpty()) return null
        val nonMale = pool.filterNot { isKnownMaleVoice(it) }
        return (if (nonMale.isNotEmpty()) nonMale else pool).maxByOrNull { scoreVoiceNaturalness(it, isOnline) }
    }

    private fun scoreVoiceNaturalness(voice: Voice, isOnline: Boolean): Int {
        var score = 0
        val name = voice.name.lowercase()
        val features = voice.features.joinToString(" ").lowercase()

        if (isKnownMaleVoice(voice)) score -= 180
        if ("legacy" in name || "pico" in name || "espeak" in name) score -= 40

        // Strongly prefer offline-capable local voices so car TTS works reliably even with poor signal
        if (!voice.isNetworkConnectionRequired) {
            score += 120
        } else {
            score += if (isOnline) -10 else -200
        }

        when {
            voice.quality >= Voice.QUALITY_VERY_HIGH -> score += 70
            voice.quality >= Voice.QUALITY_HIGH -> score += 45
            voice.quality >= Voice.QUALITY_NORMAL -> score += 10
            else -> score -= 30
        }

        if ("neural" in name || "wavenet" in name || "studio" in name || "hd" in name) {
            score += 35
        }

        val warmFemale = listOf("-tpf-", "-iog-", "-iob-", "-sfg-", "-gba-", "-gbc-", "aria", "jenny", "ava", "emma", "clara", "sophia")
        if (warmFemale.any { it in name || it in features }) score += 65

        when (voice.locale.country.uppercase()) {
            "US" -> score += 28
            "GB" -> score += 22
            "AU" -> score += 16
            "IN", "SG" -> score += 10
        }
        return score
    }

    private fun isKnownMaleVoice(voice: Voice): Boolean {
        val name = voice.name.lowercase()
        val features = voice.features.joinToString(" ").lowercase()
        val maleIds = listOf(
            "-iol-", "-iom-", "-tpd-", "-tpm-", "-rjs-",
            "-gbb-", "-gbd-", "-afb-", "-afd-", "-enb-", "-end-",
            "male", "daniel", "oliver", "ryan", "guy", "matthew", "brian", "arthur"
        )
        if ("female" in name || "female" in features) return false
        return maleIds.any { it in name || it in features }
    }

    private fun formatFriendlyVoiceLabel(voice: Voice): String {
        val name = voice.name.lowercase()
        val country = when (voice.locale.country.uppercase()) {
            "GB" -> "UK"
            "AU" -> "AU"
            "IN" -> "Intl"
            "US" -> "US"
            else -> "EN"
        }
        val persona = when {
            "-tpf-" in name -> "Clara (Warm US)"
            "-iog-" in name -> "Sophia (Soft US)"
            "-iob-" in name -> "Emma (Gentle US)"
            "-gba-" in name -> "Amelia (Warm UK)"
            "-gbc-" in name -> "Olivia (Soft UK)"
            "-fis-" in name -> "Charlotte (UK)"
            "-tpc-" in name -> "Aria (Studio)"
            "-afa-" in name -> "Chloe (AU)"
            "-afc-" in name -> "Isla (AU)"
            "-ena-" in name || "-enc-" in name || "-ene-" in name -> "Maya (Intl)"
            "-sfg-" in name -> "Grace (Classic)"
            else -> "Device Female ($country)"
        }
        val tag = if (voice.isNetworkConnectionRequired) "HD" else if (voice.quality >= Voice.QUALITY_HIGH) "Natural" else "Local"
        return "$persona • $tag"
    }

    private fun isInternetAvailable(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun requestTransientFocus(): Boolean {
        if (hasTransientFocus) return true
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(ttsAudioAttributes)
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener { }
                .build()
            focusRequest = req
            audioManager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                null,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
        }
        hasTransientFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasTransientFocus
    }

    private fun abandonTransientFocus() {
        if (!hasTransientFocus) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
        }
        hasTransientFocus = false
    }

    private fun releaseMediaPlayer() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
    }

    fun release() {
        seatbeltJob?.cancel()
        packGenerateJob?.cancel()
        stopSpeaking()
        runCatching { tts?.shutdown() }
        tts = null
    }
}
