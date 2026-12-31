package com.example.data.repository

import android.content.Context
import com.example.data.local.VoiceRuleDao
import com.example.data.local.VoiceRuleEntity
import com.example.domain.model.RuleOperation
import com.example.domain.model.VoiceRule
import com.example.domain.parser.PersianTextNormalizer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface SaveRuleResult {
    data object Success : SaveRuleResult
    data object EmptyWords : SaveRuleResult
    data object DuplicateStartWord : SaveRuleResult
}

class VoiceRuleRepository(
    private val dao: VoiceRuleDao,
    context: Context
) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "voice_calc_prefs",
        Context.MODE_PRIVATE
    )
    private val seedMutex = Mutex()

    val rulesFlow: Flow<List<VoiceRule>> = dao.observeAllRules().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun ensureDefaultRuleSeeded() {
        seedMutex.withLock {
            val alreadySeeded = prefs.getBoolean(KEY_DEFAULT_RULE_SEEDED, false)
            if (!alreadySeeded && dao.getRuleCount() == 0) {
                dao.insertRule(
                    VoiceRuleEntity(
                        startWord = "جمع",
                        operationKey = RuleOperation.ADD.name,
                        endWord = "جمع",
                        isDefault = true
                    )
                )
            }
            if (!alreadySeeded) {
                prefs.edit().putBoolean(KEY_DEFAULT_RULE_SEEDED, true).apply()
            }
        }
    }

    suspend fun saveRule(
        existingId: Long?,
        rawStartWord: String,
        operation: RuleOperation,
        rawEndWord: String,
        isDefault: Boolean = false
    ): SaveRuleResult {
        val startVariants = VoiceRule.parseVariants(rawStartWord)
        val endVariants = VoiceRule.parseVariants(rawEndWord)
        if (startVariants.isEmpty() || endVariants.isEmpty()) {
            return SaveRuleResult.EmptyWords
        }

        val cleanStart = startVariants.joinToString("، ")
        val cleanEnd = endVariants.joinToString("، ")

        val normalizedStartKeys = startVariants
            .map { PersianTextNormalizer.normalizeKeyword(it) }
            .toSet()
        val existingRules = dao.getAllRulesOnce()
        val conflict = existingRules.any { other ->
            if (other.id == (existingId ?: 0L)) return@any false
            VoiceRule.parseVariants(other.startWord).any { existingVariant ->
                PersianTextNormalizer.normalizeKeyword(existingVariant) in normalizedStartKeys
            }
        }
        if (conflict) {
            return SaveRuleResult.DuplicateStartWord
        }

        if (existingId != null && existingId > 0L) {
            val old = existingRules.firstOrNull { it.id == existingId }
            dao.updateRule(
                VoiceRuleEntity(
                    id = existingId,
                    startWord = cleanStart,
                    operationKey = operation.name,
                    endWord = cleanEnd,
                    isDefault = old?.isDefault ?: isDefault,
                    createdAt = old?.createdAt ?: System.currentTimeMillis()
                )
            )
        } else {
            dao.insertRule(
                VoiceRuleEntity(
                    startWord = cleanStart,
                    operationKey = operation.name,
                    endWord = cleanEnd,
                    isDefault = isDefault
                )
            )
        }
        return SaveRuleResult.Success
    }

    suspend fun deleteRule(ruleId: Long) {
        dao.deleteRuleById(ruleId)
    }

    companion object {
        private const val KEY_DEFAULT_RULE_SEEDED = "default_rule_seeded_v1"
    }
}
