package com.example.location

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Generates a gentle, low-volume dual-note sine chime for speed alerts
 * without stealing audio focus from music, Maps voice, or 360° camera chimes.
 */
class SoftChimePlayer(private val scope: CoroutineScope) {

    @Volatile
    private var lastChimeMs: Long = 0L

    fun playGentleChime(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastChimeMs < COOLDOWN_MS) return
        lastChimeMs = now

        scope.launch(Dispatchers.IO) {
            runCatching {
                val sampleRate = 22050
                val samples = synthesizeDualChime(sampleRate)
                val bufferBytes = samples.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep(460L)
                track.stop()
                track.release()
            }
        }
    }

    fun resetCooldown() {
        lastChimeMs = 0L
    }

    private fun synthesizeDualChime(sampleRate: Int): ShortArray {
        val totalMs = 380
        val count = (sampleRate * totalMs) / 1000
        val out = ShortArray(count)
        val split = (count * 0.45f).toInt()

        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val isSecond = i >= split
            val freq = if (isSecond) 880.0 else 587.33
            val localProgress = if (isSecond) {
                (i - split).toDouble() / (count - split).coerceAtLeast(1)
            } else {
                i.toDouble() / split.coerceAtLeast(1)
            }
            // Smooth attack and exponential-like soft decay envelope
            val attack = (localProgress / 0.12).coerceAtMost(1.0)
            val decay = (1.0 - localProgress).coerceAtLeast(0.0)
            val env = attack * decay * decay
            val sample = sin(2.0 * PI * freq * t) * env * 0.30
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    companion object {
        private const val COOLDOWN_MS = 12_000L
    }
}
