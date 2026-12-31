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
            // STREAM_MUSIC avoids interrupting SpeechRecognizer / voice audio focus on Android devices
            ToneGenerator(AudioManager.STREAM_MUSIC, 45).also {
                toneGenerator = it
            }
        } catch (t: Throwable) {
            Log.w("SoundFeedbackManager", "ToneGenerator unavailable: ${t.message}")
            null
        }
    }

    fun playRuleStarted() {
        playTone(ToneGenerator.TONE_PROP_BEEP2, 110)
    }

    fun playNumberAdded() {
        playTone(ToneGenerator.TONE_PROP_BEEP, 65)
    }

    fun playResultExecuted() {
        playTone(ToneGenerator.TONE_PROP_PROMPT, 150)
    }

    fun playTimeoutOrCancel() {
        playTone(ToneGenerator.TONE_PROP_NACK, 120)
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
