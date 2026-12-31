package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.RuleOperation
import com.example.domain.model.VoiceRule

@Entity(tableName = "voice_rules")
data class VoiceRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startWord: String,
    val operationKey: String,
    val endWord: String,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): VoiceRule = VoiceRule(
        id = id,
        startWord = startWord,
        operation = RuleOperation.fromStorageKey(operationKey),
        endWord = endWord,
        isDefault = isDefault
    )

    companion object {
        fun fromDomain(rule: VoiceRule): VoiceRuleEntity = VoiceRuleEntity(
            id = rule.id,
            startWord = rule.startWord,
            operationKey = rule.operation.name,
            endWord = rule.endWord,
            isDefault = rule.isDefault
        )
    }
}
