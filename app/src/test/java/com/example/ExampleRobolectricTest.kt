package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.repository.SaveRuleResult
import com.example.data.repository.VoiceRuleRepository
import com.example.domain.model.RuleOperation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read persian app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("حساب صوتی", appName)
    }

    @Test
    fun `repository seeds default rule and supports CRUD`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = VoiceRuleRepository(db.voiceRuleDao(), context)
            repo.ensureDefaultRuleSeeded()

            val initialRules = repo.rulesFlow.first()
            assertEquals(1, initialRules.size)
            assertEquals("جمع", initialRules.first().startWord)
            assertEquals(RuleOperation.ADD, initialRules.first().operation)
            assertEquals("جمع", initialRules.first().endWord)

            val duplicateRes = repo.saveRule(null, "جمع", RuleOperation.MULTIPLY, "مساوی")
            assertEquals(SaveRuleResult.DuplicateStartWord, duplicateRes)

            val addRes = repo.saveRule(null, "ضرب", RuleOperation.MULTIPLY, "مساوی")
            assertEquals(SaveRuleResult.Success, addRes)
            assertEquals(2, repo.rulesFlow.first().size)

            val addedRule = repo.rulesFlow.first().first { it.startWord == "ضرب" }
            repo.deleteRule(addedRule.id)
            assertEquals(1, repo.rulesFlow.first().size)
            assertTrue(repo.rulesFlow.first().all { it.startWord == "جمع" })

            val multiRes = repo.saveRule(null, "تفریق ،کم،منها", RuleOperation.SUBTRACT, "مساوی, تمام")
            assertEquals(SaveRuleResult.Success, multiRes)
            val savedMulti = repo.rulesFlow.first().first { it.operation == RuleOperation.SUBTRACT }
            assertEquals(listOf("تفریق", "کم", "منها"), savedMulti.startVariants())
            assertEquals(listOf("مساوی", "تمام"), savedMulti.endVariants())

            val overlapConflict = repo.saveRule(null, "کم", RuleOperation.DIVIDE, "تمام")
            assertEquals(SaveRuleResult.DuplicateStartWord, overlapConflict)
        } finally {
            db.close()
        }
    }
}
