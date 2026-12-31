package com.example.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SpeechSessionStatus(
    val isAvailable: Boolean = true,
    val isListening: Boolean = false,
    val isPausedForTts: Boolean = false,
    val partialTranscript: String = "",
    val rmsLevel: Float = 0f,
    val statusNote: String? = null
)

/**
 * Continuous foreground SpeechRecognizer controller configured for Persian (fa-IR)
 * with ~1 second silence segmentation between spoken numbers.
 */
class ContinuousSpeechManager(
    context: Context,
    private val onFinalTranscript: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var speechRecognizer: SpeechRecognizer? = null
    private var shouldListen: Boolean = false
    private var isForeground: Boolean = false
    private var hasPermission: Boolean = false
    private var isPausedForTts: Boolean = false
    private var isListeningSessionActive: Boolean = false
    private var pendingRestartRunnable: Runnable? = null

    private val _status = MutableStateFlow(
        SpeechSessionStatus(
            isAvailable = SpeechRecognizer.isRecognitionAvailable(appContext)
        )
    )
    val status: StateFlow<SpeechSessionStatus> = _status.asStateFlow()

    fun updateEnvironment(
        hasMicPermission: Boolean,
        inForeground: Boolean,
        userEnabled: Boolean
    ) {
        mainHandler.post {
            hasPermission = hasMicPermission
            isForeground = inForeground
            shouldListen = userEnabled
            evaluateAndSync()
        }
    }

    fun setPausedForTts(paused: Boolean) {
        mainHandler.post {
            if (isPausedForTts == paused) return@post
            isPausedForTts = paused
            _status.value = _status.value.copy(isPausedForTts = paused)
            if (paused) {
                stopSessionInternal(clearPartial = false)
            } else {
                evaluateAndSync()
            }
        }
    }

    private fun evaluateAndSync() {
        val available = SpeechRecognizer.isRecognitionAvailable(appContext)
        if (!available) {
            stopSessionInternal(clearPartial = true)
            _status.value = _status.value.copy(
                isAvailable = false,
                isListening = false,
                statusNote = "سرویس تشخیص گفتار گوگل روی این دستگاه در دسترس نیست؛ می‌توانید از بخش آزمایش دستی استفاده کنید."
            )
            return
        }

        if (hasPermission && isForeground && shouldListen && !isPausedForTts) {
            if (!isListeningSessionActive && pendingRestartRunnable == null) {
                startListeningInternal()
            }
        } else {
            stopSessionInternal(clearPartial = !isPausedForTts)
            _status.value = _status.value.copy(
                isAvailable = true,
                isListening = false,
                rmsLevel = 0f,
                statusNote = null
            )
        }
    }

    private fun startListeningInternal() {
        cancelPendingRestart()
        if (!hasPermission || !isForeground || !shouldListen || isPausedForTts) return

        try {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(createListener())
                }
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                // ~1 second silence acts as separator between numbers
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 200L)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            isListeningSessionActive = true
            _status.value = _status.value.copy(
                isAvailable = true,
                isListening = true,
                statusNote = null
            )
            speechRecognizer?.startListening(intent)
        } catch (t: Throwable) {
            isListeningSessionActive = false
            recreateRecognizer()
            scheduleRestart(800L)
            _status.value = _status.value.copy(
                isListening = false,
                statusNote = "در حال راه‌اندازی مجدد میکروفون..."
            )
        }
    }

    private fun stopSessionInternal(clearPartial: Boolean) {
        cancelPendingRestart()
        isListeningSessionActive = false
        try {
            speechRecognizer?.cancel()
        } catch (_: Throwable) {
        }
        _status.value = _status.value.copy(
            isListening = false,
            rmsLevel = 0f,
            partialTranscript = if (clearPartial) "" else _status.value.partialTranscript
        )
    }

    private fun scheduleRestart(delayMs: Long) {
        cancelPendingRestart()
        if (!hasPermission || !isForeground || !shouldListen || isPausedForTts) return
        val runnable = Runnable {
            pendingRestartRunnable = null
            startListeningInternal()
        }
        pendingRestartRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun cancelPendingRestart() {
        pendingRestartRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingRestartRunnable = null
    }

    private fun recreateRecognizer() {
        try {
            speechRecognizer?.destroy()
        } catch (_: Throwable) {
        } finally {
            speechRecognizer = null
        }
    }

    private fun createListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _status.value = _status.value.copy(
                isListening = true,
                statusNote = null
            )
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            // Typical SpeechRecognizer RMS range is ~ -2 to +10 dB
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _status.value = _status.value.copy(rmsLevel = normalized)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _status.value = _status.value.copy(rmsLevel = 0f)
        }

        override fun onError(error: Int) {
            isListeningSessionActive = false
            _status.value = _status.value.copy(rmsLevel = 0f)

            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    _status.value = _status.value.copy(partialTranscript = "")
                    scheduleRestart(180L)
                }

                SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                SpeechRecognizer.ERROR_CLIENT -> {
                    recreateRecognizer()
                    scheduleRestart(450L)
                }

                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    shouldListen = false
                    _status.value = _status.value.copy(
                        isListening = false,
                        statusNote = "مجوز میکروفون تایید نشده است."
                    )
                }

                SpeechRecognizer.ERROR_AUDIO,
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                SpeechRecognizer.ERROR_SERVER -> {
                    _status.value = _status.value.copy(
                        statusNote = "اختلال موقت در سرویس تشخیص گفتار؛ تلاش مجدد..."
                    )
                    recreateRecognizer()
                    scheduleRestart(900L)
                }

                else -> {
                    recreateRecognizer()
                    scheduleRestart(600L)
                }
            }
        }

        override fun onResults(results: Bundle?) {
            isListeningSessionActive = false
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()

            _status.value = _status.value.copy(
                partialTranscript = "",
                rmsLevel = 0f
            )

            if (text.isNotEmpty()) {
                onFinalTranscript(text)
            }
            scheduleRestart(140L)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (partial.isNotEmpty()) {
                _status.value = _status.value.copy(partialTranscript = partial)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    fun release() {
        mainHandler.post {
            cancelPendingRestart()
            isListeningSessionActive = false
            recreateRecognizer()
        }
    }
}
