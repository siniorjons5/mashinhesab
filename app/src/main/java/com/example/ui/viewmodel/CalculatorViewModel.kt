package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.ContinuousSpeechManager
import com.example.audio.PersianTtsManager
import com.example.audio.SoundFeedbackManager
import com.example.audio.SpeechSessionStatus
import com.example.data.repository.SaveRuleResult
import com.example.data.repository.VoiceRuleRepository
import com.example.domain.model.RuleOperation
import com.example.domain.model.VoiceRule
import com.example.domain.parser.PersianNumberParser
import com.example.domain.parser.PersianTextNormalizer
import com.example.domain.statemachine.CalculatorEngineState
import com.example.domain.statemachine.CalculatorStateMachine
import com.example.domain.statemachine.EngineEvent
import com.example.domain.statemachine.EnginePhase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FeedbackKind {
    NONE,
    RULE_STARTED,
    NUMBER_ADDED,
    EXECUTED,
    TIMEOUT_OR_ERROR
}

data class CalculatorUiState(
    val engineState: CalculatorEngineState = CalculatorEngineState(),
    val rules: List<VoiceRule> = emptyList(),
    val speechStatus: SpeechSessionStatus = SpeechSessionStatus(),
    val hasMicPermission: Boolean = false,
    val isMicUserEnabled: Boolean = true,
    val isTtsEnabled: Boolean = true,
    val isSoundFeedbackEnabled: Boolean = true,
    val lastFinalTranscript: String = "",
    val lastNormalizedTranscript: String = "",
    val lastParsedNumbers: List<Double> = emptyList(),
    val manualTestInput: String = "",
    val timeoutRemainingSeconds: Int = 0,
    val statusBannerMessage: String? = null,
    val feedbackKind: FeedbackKind = FeedbackKind.NONE,
    val feedbackSequence: Long = 0L
)

class CalculatorViewModel(
    application: Application,
    private val ruleRepository: VoiceRuleRepository
) : AndroidViewModel(application) {

    private val stateMachine = CalculatorStateMachine()
    private val soundFeedbackManager = SoundFeedbackManager()
    private val ttsManager: PersianTtsManager
    private val speechManager: ContinuousSpeechManager

    private val engineStateFlow = MutableStateFlow(CalculatorEngineState())
    private val hasMicPermissionFlow = MutableStateFlow(false)
    private val isForegroundFlow = MutableStateFlow(false)
    private val isMicUserEnabledFlow = MutableStateFlow(true)
    private val isTtsEnabledFlow = MutableStateFlow(true)
    private val isSoundFeedbackEnabledFlow = MutableStateFlow(true)
    private val lastFinalTranscriptFlow = MutableStateFlow("")
    private val lastNormalizedTranscriptFlow = MutableStateFlow("")
    private val lastParsedNumbersFlow = MutableStateFlow<List<Double>>(emptyList())
    private val manualTestInputFlow = MutableStateFlow("")
    private val timeoutRemainingSecondsFlow = MutableStateFlow(0)
    private val statusBannerMessageFlow = MutableStateFlow<String?>(null)
    private val feedbackFlow = MutableStateFlow(FeedbackKind.NONE to 0L)

    private var timeoutJob: Job? = null

    val rulesFlow: StateFlow<List<VoiceRule>> = ruleRepository.rulesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    init {
        lateinit var localSpeechManager: ContinuousSpeechManager
        ttsManager = PersianTtsManager(application) { speaking ->
            localSpeechManager.setPausedForTts(speaking)
        }
        localSpeechManager = ContinuousSpeechManager(application) { transcript ->
            handleIncomingUtterance(transcript)
        }
        speechManager = localSpeechManager

        viewModelScope.launch {
            ruleRepository.ensureDefaultRuleSeeded()
        }
    }

    private val coreUiPart = combine(
        engineStateFlow,
        rulesFlow,
        speechManager.status,
        hasMicPermissionFlow,
        isMicUserEnabledFlow
    ) { engine, rules, speech, hasPerm, micEnabled ->
        CoreBundle(engine, rules, speech, hasPerm, micEnabled)
    }

    private val transcriptUiPart = combine(
        isTtsEnabledFlow,
        isSoundFeedbackEnabledFlow,
        lastFinalTranscriptFlow,
        lastNormalizedTranscriptFlow,
        lastParsedNumbersFlow
    ) { tts, sound, finalTr, normTr, parsed ->
        TranscriptBundle(tts, sound, finalTr, normTr, parsed)
    }

    private val metaUiPart = combine(
        manualTestInputFlow,
        timeoutRemainingSecondsFlow,
        statusBannerMessageFlow,
        feedbackFlow
    ) { manual, timeoutSec, banner, feedback ->
        MetaBundle(manual, timeoutSec, banner, feedback)
    }

    val uiState: StateFlow<CalculatorUiState> = combine(
        coreUiPart,
        transcriptUiPart,
        metaUiPart
    ) { core, tr, meta ->
        CalculatorUiState(
            engineState = core.engine,
            rules = core.rules,
            speechStatus = core.speech,
            hasMicPermission = core.hasPerm,
            isMicUserEnabled = core.micEnabled,
            isTtsEnabled = tr.ttsEnabled,
            isSoundFeedbackEnabled = tr.soundEnabled,
            lastFinalTranscript = tr.lastFinal,
            lastNormalizedTranscript = tr.lastNormalized,
            lastParsedNumbers = tr.lastParsed,
            manualTestInput = meta.manualInput,
            timeoutRemainingSeconds = meta.timeoutSec,
            statusBannerMessage = meta.banner,
            feedbackKind = meta.feedback.first,
            feedbackSequence = meta.feedback.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalculatorUiState()
    )

    fun onPermissionChanged(granted: Boolean) {
        hasMicPermissionFlow.value = granted
        syncSpeechEnvironment()
    }

    fun onForegroundChanged(inForeground: Boolean) {
        isForegroundFlow.value = inForeground
        syncSpeechEnvironment()
    }

    fun toggleMicListening() {
        isMicUserEnabledFlow.value = !isMicUserEnabledFlow.value
        syncSpeechEnvironment()
    }

    fun toggleTts() {
        val next = !isTtsEnabledFlow.value
        isTtsEnabledFlow.value = next
        ttsManager.isEnabled = next
        if (!next) ttsManager.stop()
    }

    fun toggleSoundFeedback() {
        val next = !isSoundFeedbackEnabledFlow.value
        isSoundFeedbackEnabledFlow.value = next
        soundFeedbackManager.isEnabled = next
    }

    fun updateManualTestInput(value: String) {
        manualTestInputFlow.value = value
    }

    fun submitManualTestInput() {
        val text = manualTestInputFlow.value.trim()
        if (text.isEmpty()) return
        handleIncomingUtterance(text)
        manualTestInputFlow.value = ""
    }

    fun sendQuickSampleText(sample: String) {
        handleIncomingUtterance(sample)
    }

    fun cancelCollecting() {
        val transition = stateMachine.onCancelCollecting(engineStateFlow.value)
        engineStateFlow.value = transition.newState
        stopTimeoutTimer()
        if (transition.events.isNotEmpty()) {
            soundFeedbackManager.playTimeoutOrCancel()
            triggerFeedback(FeedbackKind.TIMEOUT_OR_ERROR)
            statusBannerMessageFlow.value = "عملیات لغو شد و به حالت آماده برگشت."
        }
    }

    fun clearResult() {
        engineStateFlow.value = stateMachine.onClearResult(engineStateFlow.value)
        statusBannerMessageFlow.value = null
    }

    suspend fun saveRule(
        existingId: Long?,
        startWord: String,
        operation: RuleOperation,
        endWord: String
    ): SaveRuleResult {
        return ruleRepository.saveRule(
            existingId = existingId,
            rawStartWord = startWord,
            operation = operation,
            rawEndWord = endWord
        )
    }

    fun deleteRule(ruleId: Long) {
        viewModelScope.launch {
            ruleRepository.deleteRule(ruleId)
        }
    }

    private fun handleIncomingUtterance(rawText: String) {
        val normalized = PersianTextNormalizer.normalize(rawText)
        lastFinalTranscriptFlow.value = rawText
        lastNormalizedTranscriptFlow.value = normalized
        lastParsedNumbersFlow.value = PersianNumberParser.extractNumbers(rawText)
        statusBannerMessageFlow.value = null

        val rules = rulesFlow.value
        val transition = stateMachine.processUtterance(
            currentState = engineStateFlow.value,
            rawText = rawText,
            rules = rules
        )
        engineStateFlow.value = transition.newState

        var shouldResetTimeout = false
        var shouldStopTimeout = false

        for (event in transition.events) {
            when (event) {
                is EngineEvent.RuleStarted -> {
                    soundFeedbackManager.playRuleStarted()
                    triggerFeedback(FeedbackKind.RULE_STARTED)
                    shouldResetTimeout = true
                    shouldStopTimeout = false
                    statusBannerMessageFlow.value =
                        "قانون «${event.rule.primaryStartWord()}» (${event.rule.operation.persianName}) فعال شد. اعداد را بگویید..."
                }

                is EngineEvent.NumbersAdded -> {
                    soundFeedbackManager.playNumberAdded()
                    triggerFeedback(FeedbackKind.NUMBER_ADDED)
                    shouldResetTimeout = true
                }

                is EngineEvent.CalculationExecuted -> {
                    shouldStopTimeout = true
                    shouldResetTimeout = false
                    val summary = event.summary
                    if (summary.errorMessage != null) {
                        soundFeedbackManager.playTimeoutOrCancel()
                        triggerFeedback(FeedbackKind.TIMEOUT_OR_ERROR)
                        statusBannerMessageFlow.value = summary.errorMessage
                    } else if (summary.result != null) {
                        soundFeedbackManager.playResultExecuted()
                        triggerFeedback(FeedbackKind.EXECUTED)
                        val spokenResult = PersianNumberParser.formatForSpeech(summary.result)
                        ttsManager.speak("نتیجه برابر است با $spokenResult")
                    }
                }

                EngineEvent.TimedOut, EngineEvent.Cancelled -> {
                    shouldStopTimeout = true
                }
            }
        }

        if (transition.newState.phase != EnginePhase.COLLECTING || shouldStopTimeout) {
            stopTimeoutTimer()
        } else if (shouldResetTimeout) {
            startOrResetTimeoutTimer()
        }
    }

    private fun startOrResetTimeoutTimer() {
        timeoutJob?.cancel()
        timeoutRemainingSecondsFlow.value = INACTIVITY_TIMEOUT_SECONDS
        timeoutJob = viewModelScope.launch {
            for (remaining in (INACTIVITY_TIMEOUT_SECONDS - 1) downTo 0) {
                delay(1_000L)
                if (engineStateFlow.value.phase != EnginePhase.COLLECTING) {
                    timeoutRemainingSecondsFlow.value = 0
                    return@launch
                }
                timeoutRemainingSecondsFlow.value = remaining
            }
            val result = stateMachine.onTimeout(engineStateFlow.value)
            engineStateFlow.value = result.newState
            if (result.events.contains(EngineEvent.TimedOut)) {
                soundFeedbackManager.playTimeoutOrCancel()
                triggerFeedback(FeedbackKind.TIMEOUT_OR_ERROR)
                statusBannerMessageFlow.value =
                    "به دلیل ۱۵ ثانیه سکوت، عملیات متوقف شد و اپ به حالت انتظار برگشت."
            }
        }
    }

    private fun stopTimeoutTimer() {
        timeoutJob?.cancel()
        timeoutJob = null
        timeoutRemainingSecondsFlow.value = 0
    }

    private fun triggerFeedback(kind: FeedbackKind) {
        feedbackFlow.value = kind to (feedbackFlow.value.second + 1L)
    }

    private fun syncSpeechEnvironment() {
        speechManager.updateEnvironment(
            hasMicPermission = hasMicPermissionFlow.value,
            inForeground = isForegroundFlow.value,
            userEnabled = isMicUserEnabledFlow.value
        )
    }

    override fun onCleared() {
        super.onCleared()
        timeoutJob?.cancel()
        speechManager.release()
        ttsManager.release()
        soundFeedbackManager.release()
    }

    private data class CoreBundle(
        val engine: CalculatorEngineState,
        val rules: List<VoiceRule>,
        val speech: SpeechSessionStatus,
        val hasPerm: Boolean,
        val micEnabled: Boolean
    )

    private data class TranscriptBundle(
        val ttsEnabled: Boolean,
        val soundEnabled: Boolean,
        val lastFinal: String,
        val lastNormalized: String,
        val lastParsed: List<Double>
    )

    private data class MetaBundle(
        val manualInput: String,
        val timeoutSec: Int,
        val banner: String?,
        val feedback: Pair<FeedbackKind, Long>
    )

    companion object {
        const val INACTIVITY_TIMEOUT_SECONDS = 15

        fun factory(
            application: Application,
            ruleRepository: VoiceRuleRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CalculatorViewModel(application, ruleRepository) as T
            }
        }
    }
}
