package com.example.domain.statemachine

import com.example.domain.model.RuleOperation
import com.example.domain.model.VoiceRule
import com.example.domain.parser.PersianNumberParser
import com.example.domain.parser.PersianTextNormalizer

enum class EnginePhase {
    IDLE,
    COLLECTING,
    EXECUTED,
    ERROR
}

data class CalculationSummary(
    val rule: VoiceRule,
    val operands: List<Double>,
    val result: Double?,
    val errorMessage: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class CalculatorEngineState(
    val phase: EnginePhase = EnginePhase.IDLE,
    val activeRule: VoiceRule? = null,
    val collectedNumbers: List<Double> = emptyList(),
    val lastCalculation: CalculationSummary? = null
)

sealed interface EngineEvent {
    data class RuleStarted(val rule: VoiceRule) : EngineEvent
    data class NumbersAdded(val numbers: List<Double>) : EngineEvent
    data class CalculationExecuted(val summary: CalculationSummary) : EngineEvent
    data object TimedOut : EngineEvent
    data object Cancelled : EngineEvent
}

data class EngineTransitionResult(
    val newState: CalculatorEngineState,
    val events: List<EngineEvent>
)

/**
 * Pure deterministic state machine for rule-driven voice calculation:
 * - IDLE: ignores filler words, listens only for any rule's normalized startWord.
 * - COLLECTING: extracts mathematical numbers from utterances until activeRule.endWord is heard.
 * - EXECUTE: performs operation on collected numbers, emits result, clears list, returns to IDLE
 *   (represented visually as EXECUTED phase showing result while ready for the next startWord!).
 */
class CalculatorStateMachine {

    fun processUtterance(
        currentState: CalculatorEngineState,
        rawText: String,
        rules: List<VoiceRule>
    ): EngineTransitionResult {
        val normalized = PersianTextNormalizer.normalizeKeyword(rawText)
        if (normalized.isBlank()) {
            return EngineTransitionResult(currentState, emptyList())
        }

        val words = splitWords(normalized)
        if (words.isEmpty()) {
            return EngineTransitionResult(currentState, emptyList())
        }

        var workingState = currentState
        val events = mutableListOf<EngineEvent>()
        val normalizedRules = rules.map { rule ->
            Triple(
                rule,
                splitWords(PersianTextNormalizer.normalizeKeyword(rule.startWord)).map { it.clean },
                splitWords(PersianTextNormalizer.normalizeKeyword(rule.endWord)).map { it.clean }
            )
        }.filter { (_, startTokens, endTokens) ->
            startTokens.isNotEmpty() && endTokens.isNotEmpty()
        }

        var idx = 0
        val collectingBuffer = mutableListOf<String>()

        fun flushCollectingBuffer() {
            if (collectingBuffer.isEmpty()) return
            val chunk = collectingBuffer.joinToString(" ")
            collectingBuffer.clear()
            val extracted = PersianNumberParser.extractNumbers(chunk)
            if (extracted.isNotEmpty()) {
                workingState = workingState.copy(
                    collectedNumbers = workingState.collectedNumbers + extracted
                )
                events.add(EngineEvent.NumbersAdded(extracted))
            }
        }

        while (idx < words.size) {
            if (workingState.phase != EnginePhase.COLLECTING) {
                // IDLE / EXECUTED / ERROR -> listen for startWord of any defined rule (longest match first)
                val matchedStart = normalizedRules
                    .filter { (_, startTokens, _) -> matchesAt(words, idx, startTokens) }
                    .maxByOrNull { (_, startTokens, _) -> startTokens.size }

                if (matchedStart != null) {
                    val (rule, startTokens, _) = matchedStart
                    workingState = workingState.copy(
                        phase = EnginePhase.COLLECTING,
                        activeRule = rule,
                        collectedNumbers = emptyList()
                    )
                    events.add(EngineEvent.RuleStarted(rule))
                    idx += startTokens.size
                } else {
                    idx++
                }
            } else {
                val activeRule = workingState.activeRule
                val activeEndTokens = activeRule?.let {
                    splitWords(PersianTextNormalizer.normalizeKeyword(it.endWord)).map { tok -> tok.clean }
                }.orEmpty()

                if (activeRule != null && activeEndTokens.isNotEmpty() && matchesAt(words, idx, activeEndTokens)) {
                    // Flush any numbers spoken before the endWord in the same utterance
                    flushCollectingBuffer()
                    val summary = executeRule(activeRule, workingState.collectedNumbers)
                    workingState = CalculatorEngineState(
                        phase = if (summary.errorMessage != null) EnginePhase.ERROR else EnginePhase.EXECUTED,
                        activeRule = null,
                        collectedNumbers = emptyList(),
                        lastCalculation = summary
                    )
                    events.add(EngineEvent.CalculationExecuted(summary))
                    idx += activeEndTokens.size
                } else {
                    collectingBuffer.add(words[idx].raw)
                    idx++
                }
            }
        }

        if (workingState.phase == EnginePhase.COLLECTING) {
            flushCollectingBuffer()
        }

        return EngineTransitionResult(workingState, events)
    }

    fun onTimeout(currentState: CalculatorEngineState): EngineTransitionResult {
        if (currentState.phase != EnginePhase.COLLECTING) {
            return EngineTransitionResult(currentState, emptyList())
        }
        val next = currentState.copy(
            phase = EnginePhase.IDLE,
            activeRule = null,
            collectedNumbers = emptyList()
        )
        return EngineTransitionResult(next, listOf(EngineEvent.TimedOut))
    }

    fun onCancelCollecting(currentState: CalculatorEngineState): EngineTransitionResult {
        if (currentState.phase != EnginePhase.COLLECTING) {
            return EngineTransitionResult(currentState, emptyList())
        }
        val next = currentState.copy(
            phase = EnginePhase.IDLE,
            activeRule = null,
            collectedNumbers = emptyList()
        )
        return EngineTransitionResult(next, listOf(EngineEvent.Cancelled))
    }

    fun onClearResult(currentState: CalculatorEngineState): CalculatorEngineState {
        return currentState.copy(
            phase = if (currentState.phase == EnginePhase.COLLECTING) EnginePhase.COLLECTING else EnginePhase.IDLE,
            lastCalculation = null
        )
    }

    private fun executeRule(rule: VoiceRule, numbers: List<Double>): CalculationSummary {
        if (numbers.isEmpty()) {
            return CalculationSummary(
                rule = rule,
                operands = emptyList(),
                result = null,
                errorMessage = "عددی برای محاسبه ثبت نشد"
            )
        }

        var acc = numbers.first()
        for (i in 1 until numbers.size) {
            val operand = numbers[i]
            when (rule.operation) {
                RuleOperation.ADD -> acc += operand
                RuleOperation.SUBTRACT -> acc -= operand
                RuleOperation.MULTIPLY -> acc *= operand
                RuleOperation.DIVIDE -> {
                    if (operand == 0.0) {
                        return CalculationSummary(
                            rule = rule,
                            operands = numbers,
                            result = null,
                            errorMessage = "خطا: تقسیم بر صفر امکان‌پذیر نیست"
                        )
                    }
                    acc /= operand
                }
            }
        }

        return CalculationSummary(
            rule = rule,
            operands = numbers,
            result = acc,
            errorMessage = null
        )
    }

    private data class WordToken(val raw: String, val clean: String)

    private fun splitWords(normalizedText: String): List<WordToken> {
        return normalizedText
            .split(" ")
            .mapNotNull { raw ->
                val clean = raw.trim { ch ->
                    !ch.isLetterOrDigit() && ch != '.' && ch != '-'
                }
                if (clean.isEmpty()) null else WordToken(raw = raw, clean = clean)
            }
    }

    private fun matchesAt(words: List<WordToken>, index: Int, pattern: List<String>): Boolean {
        if (index + pattern.size > words.size) return false
        for (j in pattern.indices) {
            if (words[index + j].clean != pattern[j]) return false
        }
        return true
    }
}
