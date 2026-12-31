package com.example.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale
import java.util.UUID

class PersianTtsManager(
    context: Context,
    private val onSpeakingChanged: (Boolean) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var isReady: Boolean = false
    private var isPersianSupported: Boolean = false
    private var releaseFallbackRunnable: Runnable? = null

    @Volatile
    var isEnabled: Boolean = true

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val faLocale = Locale.forLanguageTag("fa-IR")
                    val res = tts?.setLanguage(faLocale) ?: TextToSpeech.LANG_NOT_SUPPORTED
                    isPersianSupported =
                        res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
                    if (!isPersianSupported) {
                        Log.i("PersianTtsManager", "fa-IR TTS voice not installed; fallback to default")
                    }
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            mainHandler.post { onSpeakingChanged(true) }
                        }

                        override fun onDone(utteranceId: String?) {
                            mainHandler.post {
                                cancelFallback()
                                onSpeakingChanged(false)
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            mainHandler.post {
                                cancelFallback()
                                onSpeakingChanged(false)
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            mainHandler.post {
                                cancelFallback()
                                onSpeakingChanged(false)
                            }
                        }
                    })
                    isReady = true
                } else {
                    Log.w("PersianTtsManager", "TTS init failed with status $status")
                }
            }
        } catch (t: Throwable) {
            Log.w("PersianTtsManager", "TTS unavailable: ${t.message}")
        }
    }

    fun speak(text: String) {
        if (!isEnabled || !isReady || !isPersianSupported || text.isBlank()) return
        val engine = tts ?: return
        val utteranceId = UUID.randomUUID().toString()
        cancelFallback()

        try {
            val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (result == TextToSpeech.SUCCESS) {
                onSpeakingChanged(true)
                val fallback = Runnable { onSpeakingChanged(false) }
                releaseFallbackRunnable = fallback
                mainHandler.postDelayed(fallback, 2800L)
            } else {
                onSpeakingChanged(false)
            }
        } catch (t: Throwable) {
            Log.w("PersianTtsManager", "speak error: ${t.message}")
            cancelFallback()
            onSpeakingChanged(false)
        }
    }

    fun stop() {
        cancelFallback()
        onSpeakingChanged(false)
        try {
            tts?.stop()
        } catch (_: Throwable) {
        }
    }

    fun release() {
        cancelFallback()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {
        } finally {
            tts = null
            isReady = false
        }
    }

    private fun cancelFallback() {
        releaseFallbackRunnable?.let { mainHandler.removeCallbacks(it) }
        releaseFallbackRunnable = null
    }
}
