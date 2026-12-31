package com.example.audio

import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log

class SoundFeedbackManager {
    private var toneGenerator: ToneGenerator? = null

    @Volatile
    var isEnabled: Boolean = true

    private fun getOrCreateToneGenerator(): ToneGenerator? {
        if (toneGenerator != null) return toneGenerator
        return try {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75).also {
                toneGenerator = it
            }
        } catch (t: Throwable) {
            Log.w("SoundFeedbackManager", "ToneGenerator unavailable: ${t.message}")
            null
        }
    }

    fun playRuleStarted() {
        playTone(ToneGenerator.TONE_PROP_BEEP2, 160)
    }

    fun playNumberAdded() {
        playTone(ToneGenerator.TONE_PROP_BEEP, 90)
    }

    fun playResultExecuted() {
        playTone(ToneGenerator.TONE_PROP_PROMPT, 220)
    }

    fun playTimeoutOrCancel() {
        playTone(ToneGenerator.TONE_PROP_NACK, 180)
    }

    private fun playTone(toneType: Int, durationMs: Int) {
        if (!isEnabled) return
        try {
            getOrCreateToneGenerator()?.startTone(toneType, durationMs)
        } catch (t: Throwable) {
            Log.w("SoundFeedbackManager", "Failed to play tone: ${t.message}")
        }
    }

    fun release() {
        try {
            toneGenerator?.release()
        } catch (_: Throwable) {
        } finally {
            toneGenerator = null
        }
    }
}
