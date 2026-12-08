package com.memorialo.app.feature.timer

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Plays a synthesized 3-second victory fanfare when the stopwatch reaches the habit's
 * estimated target duration, without interrupting the running stopwatch.
 */
class VictorySoundPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playJob: Job? = null

    @Volatile
    private var activeTrack: AudioTrack? = null

    fun playVictoryFanfare() {
        stop()
        playJob = scope.launch {
            val pcm = generateVictoryFanfarePcm(
                sampleRate = SAMPLE_RATE_HZ,
                durationMs = VICTORY_DURATION_MS,
            )
            val byteSize = pcm.size * 2
            val minBuffer = AudioTrack.getMinBufferSize(
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(byteSize)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE_HZ)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuffer)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull() ?: return@launch

            activeTrack = track
            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                val startMs = System.currentTimeMillis()
                while (isActive && System.currentTimeMillis() - startMs < VICTORY_DURATION_MS + 120L) {
                    kotlinx.coroutines.delay(100L)
                }
            } catch (_: Throwable) {
                // Ignore audio hardware failures gracefully.
            } finally {
                runCatching {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.stop()
                    }
                    track.release()
                }
                if (activeTrack === track) {
                    activeTrack = null
                }
            }
        }
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
        val track = activeTrack
        activeTrack = null
        if (track != null) {
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.release()
            }
        }
    }

    companion object {
        const val SAMPLE_RATE_HZ = 44_100
        const val VICTORY_DURATION_MS = 3_000

        private data class FanfareNote(
            val startSec: Double,
            val durationSec: Double,
            val freqsHz: DoubleArray,
            val amplitude: Double = 0.45,
        )

        /**
         * Generates a warm, uplifting 3-second victory fanfare (C major ascending arpeggio
         * resolving into a triumphant C major chord with soft harmonics and smooth envelopes).
         */
        fun generateVictoryFanfarePcm(
            sampleRate: Int = SAMPLE_RATE_HZ,
            durationMs: Int = VICTORY_DURATION_MS,
        ): ShortArray {
            val totalSamples = ((sampleRate.toLong() * durationMs.toLong()) / 1000L).toInt().coerceAtLeast(1)
            val mix = DoubleArray(totalSamples)

            val notes = listOf(
                // Quick triumphant pickup: C5 -> E5 -> G5
                FanfareNote(0.00, 0.24, doubleArrayOf(523.25), 0.42),
                FanfareNote(0.22, 0.24, doubleArrayOf(659.25), 0.44),
                FanfareNote(0.44, 0.28, doubleArrayOf(783.99), 0.46),
                // Bright peak: C6
                FanfareNote(0.70, 0.42, doubleArrayOf(1046.50, 523.25), 0.48),
                // Second celebratory flourish: G5 -> A5 -> B5
                FanfareNote(1.12, 0.20, doubleArrayOf(783.99), 0.40),
                FanfareNote(1.30, 0.20, doubleArrayOf(880.00), 0.42),
                FanfareNote(1.48, 0.22, doubleArrayOf(987.77), 0.44),
                // Grand resolving C major chord (C5 + E5 + G5 + C6) fading smoothly to 3.0s
                FanfareNote(1.68, 1.32, doubleArrayOf(523.25, 659.25, 783.99, 1046.50), 0.50),
            )

            val twoPi = 2.0 * PI
            for (note in notes) {
                val startIdx = (note.startSec * sampleRate).toInt().coerceIn(0, totalSamples - 1)
                val noteSamples = (note.durationSec * sampleRate).toInt().coerceAtLeast(1)
                val endIdx = min(totalSamples, startIdx + noteSamples)
                val attackSamples = (0.018 * sampleRate).toInt().coerceAtLeast(1)
                val releaseSamples = (note.durationSec * 0.45 * sampleRate).toInt().coerceAtLeast(1)
                val perVoiceAmp = note.amplitude / note.freqsHz.size.toDouble()

                for (i in startIdx until endIdx) {
                    val localIdx = i - startIdx
                    val t = localIdx.toDouble() / sampleRate.toDouble()
                    val attackEnv = if (localIdx < attackSamples) {
                        localIdx.toDouble() / attackSamples.toDouble()
                    } else {
                        1.0
                    }
                    val remaining = endIdx - i
                    val releaseEnv = if (remaining < releaseSamples) {
                        remaining.toDouble() / releaseSamples.toDouble()
                    } else {
                        1.0
                    }
                    val env = attackEnv * releaseEnv

                    var sample = 0.0
                    for (freq in note.freqsHz) {
                        // Fundamental + soft 2nd & 3rd harmonics for a bright bell/brass tone
                        sample += sin(twoPi * freq * t) * 0.72 +
                            sin(twoPi * freq * 2.0 * t) * 0.20 +
                            sin(twoPi * freq * 3.0 * t) * 0.08
                    }
                    mix[i] += sample * perVoiceAmp * env
                }
            }

            val output = ShortArray(totalSamples)
            for (i in 0 until totalSamples) {
                val clamped = mix[i].coerceIn(-0.95, 0.95)
                output[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
            }
            return output
        }
    }
}
