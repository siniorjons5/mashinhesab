package com.example.audio

import android.content.Context
import android.content.Intent
import android.os.Build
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
 * Resilient continuous foreground SpeechRecognizer controller for Persian (fa-IR):
 * - Uses EXTRA_SEGMENTED_SESSION on Android 13+ (API 33+) when supported so the microphone stays
 *   open continuously across ~1.2s pauses without reconnecting gaps.
 * - Falls back automatically to warm zero-delay restarts on older devices or services that don't
 *   support segmented sessions.
 * - Rescues in-flight partial transcripts if a recognition session drops mid-utterance.
 * - Includes an end-of-speech watchdog so a hung recognition service never leaves the mic stuck.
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
    private var endOfSpeechWatchdogRunnable: Runnable? = null

    private var useSegmentedSession: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    private var segmentedSessionSucceededOnce: Boolean = false
    private var consecutiveErrors: Int = 0

    // Tracks in-flight partial text for the current utterance so mid-speech drops don't lose numbers
    private var currentSessionPartial: String = ""
    private var deliveredFinalInCurrentSegment: Boolean = false
    private var speechStartedInSession: Boolean = false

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
        cancelEndOfSpeechWatchdog()
        if (!hasPermission || !isForeground || !shouldListen || isPausedForTts) return

        try {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(createListener())
                }
            }

            currentSessionPartial = ""
            deliveredFinalInCurrentSegment = false
            speechStartedInSession = false

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
                // Finalize promptly after ~0.85s pause so each number commits and beeps before the next
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 300L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 850L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 750L)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                if (useSegmentedSession && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    putExtra(
                        RecognizerIntent.EXTRA_SEGMENTED_SESSION,
                        RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS
                    )
                }
            }

            isListeningSessionActive = true
            _status.value = _status.value.copy(
                isAvailable = true,
                isListening = true,
                statusNote = null
            )
            speechRecognizer?.startListening(intent)
        } catch (_: Throwable) {
            isListeningSessionActive = false
            recreateRecognizer()
            scheduleRestart(250L)
        }
    }

    private fun stopSessionInternal(clearPartial: Boolean) {
        cancelPendingRestart()
        cancelEndOfSpeechWatchdog()
        isListeningSessionActive = false
        currentSessionPartial = ""
        deliveredFinalInCurrentSegment = false
        speechStartedInSession = false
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
        if (delayMs <= 0L) {
            mainHandler.post(runnable)
        } else {
            mainHandler.postDelayed(runnable, delayMs)
        }
    }

    private fun cancelPendingRestart() {
        pendingRestartRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingRestartRunnable = null
    }

    private fun scheduleEndOfSpeechWatchdog() {
        cancelEndOfSpeechWatchdog()
        val runnable = Runnable {
            endOfSpeechWatchdogRunnable = null
            if (isListeningSessionActive && hasPermission && isForeground && shouldListen && !isPausedForTts) {
                rescuePartialIfPending()
                isListeningSessionActive = false
                try {
                    speechRecognizer?.cancel()
                } catch (_: Throwable) {
                }
                scheduleRestart(30L)
            }
        }
        endOfSpeechWatchdogRunnable = runnable
        mainHandler.postDelayed(runnable, 2800L)
    }

    private fun cancelEndOfSpeechWatchdog() {
        endOfSpeechWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        endOfSpeechWatchdogRunnable = null
    }

    private fun rescuePartialIfPending() {
        val rescued = currentSessionPartial.trim()
        if (!deliveredFinalInCurrentSegment && speechStartedInSession && rescued.isNotEmpty()) {
            deliveredFinalInCurrentSegment = true
            currentSessionPartial = ""
            _status.value = _status.value.copy(partialTranscript = "")
            onFinalTranscript(rescued)
        }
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
            consecutiveErrors = 0
            _status.value = _status.value.copy(
                isListening = true,
                statusNote = null
            )
        }

        override fun onBeginningOfSpeech() {
            speechStartedInSession = true
            deliveredFinalInCurrentSegment = false
            cancelEndOfSpeechWatchdog()
        }

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _status.value = _status.value.copy(rmsLevel = normalized)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _status.value = _status.value.copy(rmsLevel = 0f)
            scheduleEndOfSpeechWatchdog()
        }

        override fun onSegmentResults(segmentResults: Bundle) {
            cancelEndOfSpeechWatchdog()
            segmentedSessionSucceededOnce = true
            consecutiveErrors = 0

            val text = segmentResults
                .getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()

            currentSessionPartial = ""
            deliveredFinalInCurrentSegment = false
            speechStartedInSession = false
            _status.value = _status.value.copy(
                partialTranscript = "",
                isListening = true
            )

            if (text.isNotEmpty()) {
                onFinalTranscript(text)
            }
        }

        override fun onEndOfSegmentedSession() {
            cancelEndOfSpeechWatchdog()
            rescuePartialIfPending()
            isListeningSessionActive = false
            _status.value = _status.value.copy(
                partialTranscript = "",
                rmsLevel = 0f
            )
            scheduleRestart(30L)
        }

        override fun onError(error: Int) {
            cancelEndOfSpeechWatchdog()
            isListeningSessionActive = false
            _status.value = _status.value.copy(rmsLevel = 0f)

            // Rescue partial text if the recognizer dropped while the user was speaking
            if (error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                rescuePartialIfPending()
            }
            currentSessionPartial = ""
            speechStartedInSession = false

            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    consecutiveErrors = 0
                    _status.value = _status.value.copy(partialTranscript = "")
                    scheduleRestart(20L)
                }

                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    consecutiveErrors++
                    try {
                        speechRecognizer?.cancel()
                    } catch (_: Throwable) {
                    }
                    if (consecutiveErrors >= 2) {
                        recreateRecognizer()
                    }
                    scheduleRestart(150L)
                }

                SpeechRecognizer.ERROR_CLIENT -> {
                    consecutiveErrors++
                    if (useSegmentedSession && !segmentedSessionSucceededOnce) {
                        useSegmentedSession = false
                    }
                    recreateRecognizer()
                    scheduleRestart(120L)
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
                    consecutiveErrors++
                    if (useSegmentedSession && !segmentedSessionSucceededOnce && consecutiveErrors >= 2) {
                        useSegmentedSession = false
                    }
                    _status.value = _status.value.copy(
                        statusNote = "در حال اتصال مجدد میکروفون..."
                    )
                    if (consecutiveErrors >= 2) {
                        recreateRecognizer()
                    }
                    scheduleRestart(300L)
                }

                else -> {
                    consecutiveErrors++
                    recreateRecognizer()
                    scheduleRestart(200L)
                }
            }
        }

        override fun onResults(results: Bundle?) {
            cancelEndOfSpeechWatchdog()
            consecutiveErrors = 0
            isListeningSessionActive = false

            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()

            val fallback = if (text.isEmpty() && !deliveredFinalInCurrentSegment && speechStartedInSession) {
                currentSessionPartial.trim()
            } else {
                text
            }

            currentSessionPartial = ""
            deliveredFinalInCurrentSegment = true
            speechStartedInSession = false

            _status.value = _status.value.copy(
                partialTranscript = "",
                rmsLevel = 0f
            )

            if (fallback.isNotEmpty()) {
                onFinalTranscript(fallback)
            }
            // Restart immediately on the same warm recognizer instance to eliminate dead gaps
            scheduleRestart(30L)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (partial.isNotEmpty()) {
                speechStartedInSession = true
                currentSessionPartial = partial
                _status.value = _status.value.copy(partialTranscript = partial)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    fun release() {
        mainHandler.post {
            cancelPendingRestart()
            cancelEndOfSpeechWatchdog()
            isListeningSessionActive = false
            recreateRecognizer()
        }
    }
}
