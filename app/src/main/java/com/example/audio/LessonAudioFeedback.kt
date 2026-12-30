package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesizes lightweight in-memory PCM audio for:
 * 1. Short reward chime when the learner hits a phrase.
 * 2. Soft ambient background loop during the lesson wrap-up waiting screen.
 *
 * Uses zero external assets or dependencies.
 */
class LessonAudioFeedback {
    private val ambientRunning = AtomicBoolean(false)
    @Volatile
    private var ambientThread: Thread? = null
    @Volatile
    private var ambientTrack: AudioTrack? = null

    fun playRewardChime() {
        Thread {
            var track: AudioTrack? = null
            try {
                val sampleRate = 24_000
                val durationSec = 0.42
                val totalSamples = (sampleRate * durationSec).toInt()
                val pcm = ShortArray(totalSamples)

                // Bright ascending major triad chime: C5 -> E5 -> G5 -> C6
                val notes = listOf(
                    Triple(523.25, 0.00, 0.24),
                    Triple(659.25, 0.08, 0.24),
                    Triple(783.99, 0.16, 0.26),
                    Triple(1046.50, 0.22, 0.20),
                )

                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate
                    var sample = 0.0
                    for ((freq, start, len) in notes) {
                        val dt = t - start
                        if (dt in 0.0..len) {
                            val attack = (dt / 0.012).coerceIn(0.0, 1.0)
                            val decay = exp(-dt * 9.0)
                            val fundamental = sin(2.0 * PI * freq * dt)
                            val overtone = 0.25 * sin(2.0 * PI * (freq * 2.0) * dt)
                            sample += (fundamental + overtone) * attack * decay
                        }
                    }
                    val scaled = (sample * 0.26 * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    pcm[i] = scaled.toShort()
                }

                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep((durationSec * 1000).toLong() + 120L)
            } catch (e: Exception) {
                Log.w(TAG, "Reward chime skipped: ${e.message}")
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
            }
        }.apply {
            name = "chispa-reward-chime"
            isDaemon = true
            start()
        }
    }

    fun startAmbientMusic() {
        if (!ambientRunning.compareAndSet(false, true)) return
        val worker = Thread {
            val sampleRate = 22_050
            val chordSec = 4.0
            // Soft lo-fi ambient progression: Fmaj7 -> G6 -> Em7 -> Am7
            val chords = listOf(
                doubleArrayOf(174.61, 220.00, 261.63, 329.63),
                doubleArrayOf(196.00, 246.94, 293.66, 329.63),
                doubleArrayOf(164.81, 196.00, 246.94, 293.66),
                doubleArrayOf(220.00, 261.63, 329.63, 392.00),
            )
            val totalSamples = (sampleRate * chordSec * chords.size).toInt()
            val pcm = ShortArray(totalSamples)

            for (cIdx in chords.indices) {
                val freqs = chords[cIdx]
                val chordOffset = (cIdx * chordSec * sampleRate).toInt()
                val chordLen = (chordSec * sampleRate).toInt()
                for (i in 0 until chordLen) {
                    val t = i.toDouble() / sampleRate
                    val envIn = (t / 0.85).coerceIn(0.0, 1.0)
                    val envOut = ((chordSec - t) / 0.95).coerceIn(0.0, 1.0)
                    val smoothEnv = sin(envIn * PI * 0.5) * sin(envOut * PI * 0.5)
                    var sum = 0.0
                    for (f in freqs) {
                        val gentleVibrato = 1.0 + 0.0018 * sin(2.0 * PI * 0.35 * t)
                        sum += sin(2.0 * PI * f * gentleVibrato * t)
                    }
                    // Very gentle low-volume background pad
                    val value = (sum / freqs.size) * smoothEnv * 0.11
                    val outIdx = chordOffset + i
                    if (outIdx in pcm.indices) {
                        pcm[outIdx] = (value * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort()
                    }
                }
            }

            var track: AudioTrack? = null
            try {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val format = AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(4096)
                track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBuf * 2)
                    .build()
                ambientTrack = track
                track.play()

                val chunkSize = 2048
                var offset = 0
                while (ambientRunning.get()) {
                    val remaining = pcm.size - offset
                    val toWrite = minOf(chunkSize, remaining)
                    val written = track.write(pcm, offset, toWrite)
                    if (written < 0) break
                    offset += written
                    if (offset >= pcm.size) offset = 0
                }
            } catch (e: Exception) {
                Log.w(TAG, "Ambient music stopped: ${e.message}")
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
                if (ambientTrack === track) ambientTrack = null
                ambientRunning.set(false)
            }
        }.apply {
            name = "chispa-lesson-ambient"
            isDaemon = true
        }
        ambientThread = worker
        worker.start()
    }

    fun stopAmbientMusic() {
        ambientRunning.set(false)
        val t = ambientTrack
        ambientTrack = null
        runCatching { t?.pause() }
        runCatching { t?.flush() }
        runCatching { t?.stop() }
        ambientThread?.interrupt()
        ambientThread = null
    }

    companion object {
        private const val TAG = "LessonAudioFeedback"
    }
}
