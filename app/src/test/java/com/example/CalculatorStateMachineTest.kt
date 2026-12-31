package com.example

import com.example.domain.model.RuleOperation
import com.example.domain.model.VoiceRule
import com.example.domain.statemachine.CalculatorEngineState
import com.example.domain.statemachine.CalculatorStateMachine
import com.example.domain.statemachine.EngineEvent
import com.example.domain.statemachine.EnginePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorStateMachineTest {

    private val stateMachine = CalculatorStateMachine()
    private val defaultSumRule = VoiceRule(id = 1L, startWord = "جمع", operation = RuleOperation.ADD, endWord = "جمع", isDefault = true)
    private val multiplyRule = VoiceRule(id = 2L, startWord = "ضرب", operation = RuleOperation.MULTIPLY, endWord = "مساوی")
    private val divideRule = VoiceRule(id = 3L, startWord = "تقسیم", operation = RuleOperation.DIVIDE, endWord = "تمام")
    private val rules = listOf(defaultSumRule, multiplyRule, divideRule)

    @Test
    fun `idle ignores unrelated words and activates on startWord`() {
        var state = CalculatorEngineState()

        // Filler words in IDLE must be ignored
        val r1 = stateMachine.processUtterance(state, "سلام صد و پنجاه تومان", rules)
        state = r1.newState
        assertEquals(EnginePhase.IDLE, state.phase)
        assertTrue(state.collectedNumbers.isEmpty())

        // Start word activates COLLECTING
        val r2 = stateMachine.processUtterance(state, "جمع", rules)
        state = r2.newState
        assertEquals(EnginePhase.COLLECTING, state.phase)
        assertEquals(defaultSumRule, state.activeRule)
        assertTrue(r2.events.any { it is EngineEvent.RuleStarted })
    }

    @Test
    fun `full pause-separated voice calculation flow with default sum rule`() {
        var state = CalculatorEngineState()

        state = stateMachine.processUtterance(state, "جمع", rules).newState
        state = stateMachine.processUtterance(state, "پانصد و بیست هزار", rules).newState
        state = stateMachine.processUtterance(state, "امروز هوا خوبه", rules).newState // filler ignored
        state = stateMachine.processUtterance(state, "دو میلیون و سیصد هزار", rules).newState

        assertEquals(EnginePhase.COLLECTING, state.phase)
        assertEquals(listOf(520_000.0, 2_300_000.0), state.collectedNumbers)

        val finalTransition = stateMachine.processUtterance(state, "جمع", rules)
        state = finalTransition.newState

        assertEquals(EnginePhase.EXECUTED, state.phase)
        assertTrue(state.collectedNumbers.isEmpty())
        assertNull(state.activeRule)
        assertNotNull(state.lastCalculation)
        assertEquals(2_820_000.0, state.lastCalculation!!.result!!, 0.001)
    }

    @Test
    fun `single utterance containing startWord numbers and endWord computes correctly`() {
        val state = CalculatorEngineState()
        val res = stateMachine.processUtterance(
            state,
            "ضرب صد و پنجاه، دو مساوی",
            rules
        )
        assertEquals(EnginePhase.EXECUTED, res.newState.phase)
        assertEquals(300.0, res.newState.lastCalculation!!.result!!, 0.001)
    }

    @Test
    fun `division by zero produces error state without crashing`() {
        var state = CalculatorEngineState()
        state = stateMachine.processUtterance(state, "تقسیم", rules).newState
        state = stateMachine.processUtterance(state, "۱۰۰", rules).newState
        state = stateMachine.processUtterance(state, "صفر", rules).newState
        val res = stateMachine.processUtterance(state, "تمام", rules)

        assertEquals(EnginePhase.ERROR, res.newState.phase)
        assertNull(res.newState.lastCalculation?.result)
        assertNotNull(res.newState.lastCalculation?.errorMessage)
    }

    @Test
    fun `timeout during collecting returns cleanly to idle`() {
        var state = CalculatorEngineState()
        state = stateMachine.processUtterance(state, "جمع", rules).newState
        state = stateMachine.processUtterance(state, "۵۲۰ هزار", rules).newState

        val timeoutRes = stateMachine.onTimeout(state)
        assertEquals(EnginePhase.IDLE, timeoutRes.newState.phase)
        assertTrue(timeoutRes.newState.collectedNumbers.isEmpty())
        assertNull(timeoutRes.newState.activeRule)
        assertTrue(timeoutRes.events.contains(EngineEvent.TimedOut))
    }
}
