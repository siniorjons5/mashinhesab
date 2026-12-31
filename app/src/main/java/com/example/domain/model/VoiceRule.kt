package com.example.domain.model

data class VoiceRule(
    val id: Long = 0L,
    val startWord: String,
    val operation: RuleOperation,
    val endWord: String,
    val isDefault: Boolean = false
)
