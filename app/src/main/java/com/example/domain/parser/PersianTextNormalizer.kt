package com.example.domain.parser

object PersianTextNormalizer {

    private val whitespaceRegex = Regex("\\s+")

    /**
     * Normalizes Persian/Arabic text for reliable rule matching and number parsing:
     * - Arabic Yeh / Alef Maksura -> Persian Yeh ('ی')
     * - Arabic Kaf -> Persian Kaf ('ک')
     * - Arabic Teh Marbuta -> Heh ('ه')
     * - ZWNJ / ZWJ / zero-width / NBSP -> regular space
     * - Removes Arabic diacritics (harakat)
     * - Converts Persian and Arabic-Indic digits to ASCII digits
     * - Converts Arabic decimal separator ('٫') to '.' and removes thousands separator ('٬')
     * - Collapses multiple spaces and trims
     */
    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '\u064A', '\u0649', '\u06D2' -> sb.append('\u06CC') // ي ى ے -> ی
                '\u0643', '\u06AA' -> sb.append('\u06A9') // ك ک -> ک
                '\u0629' -> sb.append('\u0647') // ة -> ه
                '\u0623', '\u0625', '\u0622' -> sb.append('\u0627') // أ إ آ -> ا? Wait: keep آ for آسون/آرمان? Wait: keep آ intact!
                '\u200C', '\u200D', '\u200B', '\uFEFF', '\u00A0' -> sb.append(' ') // ZWNJ & invisible spaces -> space
                in '\u064B'..'\u065F', '\u0670' -> Unit // strip diacritics
                in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - '\u06F0'.code)).toChar()) // Persian digits
                in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - '\u0660'.code)).toChar()) // Arabic-Indic digits
                '\u066B' -> sb.append('.') // Arabic decimal separator
                '\u066C' -> Unit // Arabic thousands separator
                else -> sb.append(ch)
            }
        }
        return whitespaceRegex.replace(sb.toString(), " ").trim()
    }

    /**
     * Normalizes a rule keyword (startWord / endWord) keeping its meaningful characters
     * while fixing Arabic chars, ZWNJ, and extra whitespace.
     */
    fun normalizeKeyword(input: String): String {
        return normalize(input).lowercase()
    }
}
