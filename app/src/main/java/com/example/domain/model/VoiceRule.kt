package com.example.domain.model

import com.example.domain.parser.PersianTextNormalizer

data class VoiceRule(
    val id: Long = 0L,
    val startWord: String,
    val operation: RuleOperation,
    val endWord: String,
    val isDefault: Boolean = false
) {
    fun startVariants(): List<String> = parseVariants(startWord)

    fun endVariants(): List<String> = parseVariants(endWord)

    fun primaryStartWord(): String = startVariants().firstOrNull() ?: startWord

    fun primaryEndWord(): String = endVariants().firstOrNull() ?: endWord

    companion object {
        private val variantDelimiters = charArrayOf(',', '،', ';', '؛', '\n', '\r')

        fun parseVariants(raw: String): List<String> {
            return raw.split(*variantDelimiters)
                .map { PersianTextNormalizer.normalize(it) }
                .filter { it.isNotBlank() }
                .distinctBy { PersianTextNormalizer.normalizeKeyword(it) }
        }

        fun formatVariants(raw: String): String {
            return parseVariants(raw).joinToString("، ")
        }
    }
}
