package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

class SoundFeedbackManager {
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    var isEnabled: Boolean = true

    fun playRuleStarted() {
        playSequence(
            listOf(
                ToneStep(freqHz = 660.0, durationMs = 75),
                ToneStep(freqHz = 990.0, durationMs = 95)
            )
        )
    }

    fun playNumberAdded() {
        playSequence(
            listOf(
                ToneStep(freqHz = 1046.5, durationMs = 110)
            )
        )
    }

    fun playResultExecuted() {
        playSequence(
            listOf(
                ToneStep(freqHz = 784.0, durationMs = 75),
                ToneStep(freqHz = 987.77, durationMs = 75),
                ToneStep(freqHz = 1318.5, durationMs = 130)
            )
        )
    }

    fun playTimeoutOrCancel() {
        playSequence(
            listOf(
                ToneStep(freqHz = 523.25, durationMs = 90),
                ToneStep(freqHz = 392.0, durationMs = 130)
            )
        )
    }

    private fun playSequence(steps: List<ToneStep>) {
        if (!isEnabled) return
        executor.execute {
            try {
                playPcmSteps(steps)
            } catch (t: Throwable) {
                Log.w("SoundFeedbackManager", "AudioTrack playback failed: ${t.message}")
            }
        }
    }

    private fun playPcmSteps(steps: List<ToneStep>) {
        val sampleRate = 22050
        val gapSamples = (sampleRate * 0.015).toInt()
        val totalSamples = steps.sumOf { (sampleRate * it.durationMs / 1000) } +
            gapSamples * (steps.size - 1).coerceAtLeast(0)
        if (totalSamples <= 0) return

        val pcm = ShortArray(totalSamples)
        var offset = 0
        steps.forEachIndexed { index, step ->
            val count = sampleRate * step.durationMs / 1000
            val fadeSamples = min(count / 5, (sampleRate * 0.01).toInt().coerceAtLeast(1))
            for (i in 0 until count) {
                val env = when {
                    i < fadeSamples -> i.toDouble() / fadeSamples.toDouble()
                    i >= count - fadeSamples -> (count - 1 - i).toDouble() / fadeSamples.toDouble()
                    else -> 1.0
                }
                val angle = 2.0 * PI * step.freqHz * i / sampleRate
                pcm[offset + i] = (sin(angle) * env * Short.MAX_VALUE * 0.55).toInt().toShort()
            }
            offset += count
            if (index < steps.lastIndex) {
                offset += gapSamples
            }
        }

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
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            val totalMs = steps.sumOf { it.durationMs.toLong() } + 40L
            Thread.sleep(totalMs)
        } finally {
            try {
                track.stop()
            } catch (_: Throwable) {
            }
            track.release()
        }
    }

    fun release() {
        executor.shutdownNow()
    }

    private data class ToneStep(val freqHz: Double, val durationMs: Int)
}
