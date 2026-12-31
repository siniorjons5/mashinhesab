package com.example.domain.parser

import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

object PersianNumberParser {

    private sealed interface NumberToken {
        data class Value(val amount: Double, val rank: Int) : NumberToken
        data class Scale(val multiplier: Double) : NumberToken
        data class NumericLiteral(val amount: Double) : NumberToken
        data object Connector : NumberToken // "و"
        data object DecimalPoint : NumberToken // "ممیز" / "نقطه"
        data object Half : NumberToken // "نیم"
        data object Negative : NumberToken // "منفی"
    }

    // Ranks: 0 = unit (0..9), 1 = teen (10..19), 2 = ten (20..90), 3 = hundred (100..900)
    private val wordValues: Map<String, NumberToken> = mapOf(
        "صفر" to NumberToken.Value(0.0, 0),
        "یک" to NumberToken.Value(1.0, 0),
        "یه" to NumberToken.Value(1.0, 0),
        "دو" to NumberToken.Value(2.0, 0),
        "سه" to NumberToken.Value(3.0, 0),
        "چهار" to NumberToken.Value(4.0, 0),
        "پنج" to NumberToken.Value(5.0, 0),
        "شش" to NumberToken.Value(6.0, 0),
        "شیش" to NumberToken.Value(6.0, 0),
        "هفت" to NumberToken.Value(7.0, 0),
        "هشت" to NumberToken.Value(8.0, 0),
        "نه" to NumberToken.Value(9.0, 0),

        "ده" to NumberToken.Value(10.0, 1),
        "یازده" to NumberToken.Value(11.0, 1),
        "دوازده" to NumberToken.Value(12.0, 1),
        "سیزده" to NumberToken.Value(13.0, 1),
        "چهارده" to NumberToken.Value(14.0, 1),
        "پانزده" to NumberToken.Value(15.0, 1),
        "پونزده" to NumberToken.Value(15.0, 1),
        "شانزده" to NumberToken.Value(16.0, 1),
        "شونزده" to NumberToken.Value(16.0, 1),
        "هفده" to NumberToken.Value(17.0, 1),
        "هیفده" to NumberToken.Value(17.0, 1),
        "هجده" to NumberToken.Value(18.0, 1),
        "هیجده" to NumberToken.Value(18.0, 1),
        "نوزده" to NumberToken.Value(19.0, 1),

        "بیست" to NumberToken.Value(20.0, 2),
        "سی" to NumberToken.Value(30.0, 2),
        "چهل" to NumberToken.Value(40.0, 2),
        "پنجاه" to NumberToken.Value(50.0, 2),
        "شصت" to NumberToken.Value(60.0, 2),
        "هفتاد" to NumberToken.Value(70.0, 2),
        "هشتاد" to NumberToken.Value(80.0, 2),
        "نود" to NumberToken.Value(90.0, 2),

        "صد" to NumberToken.Value(100.0, 3),
        "یکصد" to NumberToken.Value(100.0, 3),
        "دویست" to NumberToken.Value(200.0, 3),
        "سیصد" to NumberToken.Value(300.0, 3),
        "چهارصد" to NumberToken.Value(400.0, 3),
        "پانصد" to NumberToken.Value(500.0, 3),
        "پونصد" to NumberToken.Value(500.0, 3),
        "ششصد" to NumberToken.Value(600.0, 3),
        "شیشصد" to NumberToken.Value(600.0, 3),
        "هفتصد" to NumberToken.Value(700.0, 3),
        "هشتصد" to NumberToken.Value(800.0, 3),
        "نهصد" to NumberToken.Value(900.0, 3),

        "هزار" to NumberToken.Scale(1_000.0),
        "میلیون" to NumberToken.Scale(1_000_000.0),
        "ملیون" to NumberToken.Scale(1_000_000.0),
        "میلیارد" to NumberToken.Scale(1_000_000_000.0),
        "ملیارد" to NumberToken.Scale(1_000_000_000.0),
        "تریلیون" to NumberToken.Scale(1_000_000_000_000.0),

        "و" to NumberToken.Connector,
        "ممیز" to NumberToken.DecimalPoint,
        "نقطه" to NumberToken.DecimalPoint,
        "اعشار" to NumberToken.DecimalPoint,
        "نیم" to NumberToken.Half,
        "منفی" to NumberToken.Negative
    )

    private val clauseSeparators = setOf(',', '،', ';', '؛', '\n', '\r')
    private val digitWithScaleRegex = Regex("^(\\d+(?:\\.\\d+)?)([\\p{L}]+)$")
    private val scaleWithDigitRegex = Regex("^([\\p{L}]+)(\\d+(?:\\.\\d+)?)$")
    private val pureNumberRegex = Regex("^\\d+(?:\\.\\d+)?$")

    /**
     * Parses a single Persian number expression (words, digits, or mixed like "520 هزار") into Double.
     * Returns null if no valid number can be parsed.
     */
    fun parseSingle(rawInput: String): Double? {
        return extractNumbers(rawInput).firstOrNull()
    }

    /**
     * Extracts all mathematical numbers from a normalized or raw Persian sentence.
     * Non-number filler words are ignored; contiguous number phrases (such as
     * "پانصد و بیست هزار" or "دو میلیون و سیصد هزار" or "۵۲۰ هزار") are combined accurately.
     */
    fun extractNumbers(rawInput: String): List<Double> {
        val normalized = normalizeInputPreservingClauses(rawInput)
        if (normalized.isBlank()) return emptyList()

        val clauses = splitByClauses(normalized)
        val results = mutableListOf<Double>()
        for (clause in clauses) {
            val tokens = tokenizeClause(clause)
            results.addAll(parseTokensToNumbers(tokens))
        }
        return results
    }

    private fun normalizeInputPreservingClauses(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                '\u064A', '\u0649', '\u06D2' -> sb.append('\u06CC')
                '\u0643', '\u06AA' -> sb.append('\u06A9')
                '\u0629' -> sb.append('\u0647')
                '\u200C', '\u200D', '\u200B', '\uFEFF', '\u00A0' -> sb.append(' ')
                in '\u064B'..'\u065F', '\u0670' -> Unit
                in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
                in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - '\u0660'.code)).toChar())
                '\u066B' -> sb.append('.')
                '\u066C' -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString().trim()
    }

    private fun splitByClauses(text: String): List<String> {
        val clauses = mutableListOf<String>()
        val current = StringBuilder()
        for (i in text.indices) {
            val ch = text[i]
            val isThousandsComma = (ch == ',' || ch == '،') &&
                i > 0 && i + 1 < text.length &&
                text[i - 1].isDigit() && text[i + 1].isDigit() &&
                isThousandsGroup(text, i)
            if (isThousandsComma) {
                continue
            } else if (ch in clauseSeparators) {
                if (current.isNotBlank()) {
                    clauses.add(current.toString().trim())
                    current.clear()
                }
            } else {
                current.append(ch)
            }
        }
        if (current.isNotBlank()) {
            clauses.add(current.toString().trim())
        }
        return clauses
    }

    private fun isThousandsGroup(text: String, commaIndex: Int): Boolean {
        // Check if after comma there are exactly 3 digits not followed by another digit
        if (commaIndex + 3 >= text.length) return false
        val d1 = text[commaIndex + 1].isDigit()
        val d2 = text[commaIndex + 2].isDigit()
        val d3 = text[commaIndex + 3].isDigit()
        val after = commaIndex + 4 >= text.length || !text[commaIndex + 4].isDigit()
        return d1 && d2 && d3 && after
    }

    private fun tokenizeClause(clause: String): List<NumberToken?> {
        val rawWords = clause.split(Regex("\\s+")).filter { it.isNotBlank() }
        val tokens = mutableListOf<NumberToken?>()

        for (rawWord in rawWords) {
            val cleaned = trimPunctuation(rawWord)
            if (cleaned.isEmpty()) {
                tokens.add(null)
                continue
            }
            expandWordToTokens(cleaned, tokens)
        }
        return tokens
    }

    private fun trimPunctuation(word: String): String {
        return word.trim { ch ->
            !ch.isLetterOrDigit() && ch != '.' && ch != '-'
        }
    }

    private fun expandWordToTokens(word: String, out: MutableList<NumberToken?>) {
        // Direct dictionary match
        wordValues[word]?.let {
            out.add(it)
            return
        }

        // Handle leading minus sign on numeric literals like "-150"
        if (word.startsWith("-") && word.length > 1) {
            val rest = word.substring(1)
            if (pureNumberRegex.matches(rest)) {
                out.add(NumberToken.Negative)
                out.add(NumberToken.NumericLiteral(rest.toDouble()))
                return
            }
        }

        // Pure numeric literal
        if (pureNumberRegex.matches(word)) {
            out.add(NumberToken.NumericLiteral(word.toDouble()))
            return
        }

        // Digit attached to Persian word e.g. "520هزار" or "2میلیون"
        digitWithScaleRegex.matchEntire(word)?.let { match ->
            val num = match.groupValues[1].toDoubleOrNull()
            val rest = match.groupValues[2]
            if (num != null && wordValues[rest] != null) {
                out.add(NumberToken.NumericLiteral(num))
                out.add(wordValues[rest])
                return
            }
        }

        // Word attached to digit e.g. "و500"
        scaleWithDigitRegex.matchEntire(word)?.let { match ->
            val prefix = match.groupValues[1]
            val num = match.groupValues[2].toDoubleOrNull()
            if (num != null && wordValues[prefix] != null) {
                out.add(wordValues[prefix])
                out.add(NumberToken.NumericLiteral(num))
                return
            }
        }

        // Attached connector 'و' inside compound word (e.g. "پانصدوبیست" or "بیستویک")
        val splitCompound = trySplitCompoundWithConnector(word)
        if (splitCompound != null) {
            out.addAll(splitCompound)
            return
        }

        // Filler / non-number word
        out.add(null)
    }

    private fun trySplitCompoundWithConnector(word: String): List<NumberToken>? {
        if (word.length < 3) return null
        for (i in 1 until word.length - 1) {
            if (word[i] == 'و') {
                val left = word.substring(0, i)
                val right = word.substring(i + 1)
                val leftTokens = resolveStrictNumberWord(left) ?: continue
                val rightTokens = resolveStrictNumberWord(right) ?: continue
                return leftTokens + NumberToken.Connector + rightTokens
            }
        }
        return null
    }

    private fun resolveStrictNumberWord(word: String): List<NumberToken>? {
        wordValues[word]?.let { token ->
            if (token is NumberToken.Value || token is NumberToken.Scale || token is NumberToken.Half) {
                return listOf(token)
            }
        }
        return trySplitCompoundWithConnector(word)
    }

    private fun parseTokensToNumbers(tokens: List<NumberToken?>): List<Double> {
        val result = mutableListOf<Double>()
        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            if (token == null || token is NumberToken.Connector || token is NumberToken.DecimalPoint) {
                i++
                continue
            }
            if (token is NumberToken.Negative) {
                // Only treat "منفی" as negative sign if followed by an actual numeric token
                val next = tokens.getOrNull(i + 1)
                if (next == null || next is NumberToken.Connector || next is NumberToken.Negative || next is NumberToken.DecimalPoint) {
                    i++
                    continue
                }
            }

            val parsed = parsePhraseStartingAt(tokens, i)
            if (parsed != null) {
                result.add(parsed.first)
                i = parsed.second
            } else {
                i++
            }
        }
        return result
    }

    /**
     * Parses one maximal contiguous Persian number phrase starting at [startIndex].
     * Returns (value, nextTokenIndex) or null if invalid.
     */
    private fun parsePhraseStartingAt(tokens: List<NumberToken?>, startIndex: Int): Pair<Double, Int>? {
        var idx = startIndex
        var isNegative = false
        if (tokens[idx] is NumberToken.Negative) {
            isNegative = true
            idx++
        }

        var total = 0.0
        var currentGroup = 0.0
        var hasValueInGroup = false
        var hasAnyToken = false
        var lastRankInGroup = Int.MAX_VALUE
        var lastScale = Double.MAX_VALUE
        var hasNumericLiteralInGroup = false

        while (idx < tokens.size) {
            when (val tok = tokens[idx]) {
                null, is NumberToken.Negative -> break

                is NumberToken.Connector -> {
                    // Connector "و" only continues the phrase if followed by a valid number part
                    val next = tokens.getOrNull(idx + 1)
                    val canContinue = when (next) {
                        is NumberToken.Value -> {
                            // After a scale, rank resets so any Value is valid;
                            // inside a group, rank must descend (e.g. 500 -> 20 -> 5).
                            !hasValueInGroup || (!hasNumericLiteralInGroup && next.rank < lastRankInGroup)
                        }
                        is NumberToken.NumericLiteral -> !hasValueInGroup
                        is NumberToken.Half -> true
                        else -> false
                    }
                    if (!canContinue) break
                    idx++
                }

                is NumberToken.DecimalPoint -> {
                    // Parse fractional part until a scale or end of phrase
                    val fracStart = idx + 1
                    var fracGroup = 0.0
                    var fracRank = Int.MAX_VALUE
                    var fracNumeric = false
                    var fracIdx = fracStart
                    var fracHasToken = false

                    while (fracIdx < tokens.size) {
                        when (val fTok = tokens[fracIdx]) {
                            is NumberToken.Value -> {
                                if (fracNumeric || (fracHasToken && fTok.rank >= fracRank)) break
                                fracGroup += fTok.amount
                                fracRank = fTok.rank
                                fracHasToken = true
                                fracIdx++
                            }
                            is NumberToken.NumericLiteral -> {
                                if (fracHasToken) break
                                fracGroup += fTok.amount
                                fracNumeric = true
                                fracHasToken = true
                                fracIdx++
                            }
                            is NumberToken.Connector -> {
                                val after = tokens.getOrNull(fracIdx + 1)
                                if (after is NumberToken.Value && !fracNumeric && after.rank < fracRank) {
                                    fracIdx++
                                } else {
                                    break
                                }
                            }
                            else -> break
                        }
                    }

                    if (!fracHasToken) break
                    val digits = if (fracGroup == 0.0) 1 else fracGroup.toLong().toString().length
                    val fraction = fracGroup / 10.0.pow(digits.toDouble())
                    currentGroup += fraction
                    hasValueInGroup = true
                    hasAnyToken = true
                    idx = fracIdx
                }

                is NumberToken.Half -> {
                    currentGroup += 0.5
                    hasValueInGroup = true
                    hasAnyToken = true
                    lastRankInGroup = -1
                    idx++
                }

                is NumberToken.NumericLiteral -> {
                    if (hasValueInGroup) {
                        // Two separate numeric literals without scale -> separate numbers
                        break
                    }
                    if (lastScale < Double.MAX_VALUE && tokens.getOrNull(idx - 1) !is NumberToken.Connector) {
                        // e.g. "520 هزار 924" without "و" -> two separate spoken numbers
                        break
                    }
                    currentGroup = tok.amount
                    hasValueInGroup = true
                    hasNumericLiteralInGroup = true
                    hasAnyToken = true
                    idx++
                }

                is NumberToken.Value -> {
                    if (hasNumericLiteralInGroup) {
                        break
                    }
                    if (hasValueInGroup && tok.rank >= lastRankInGroup) {
                        // e.g. "پنجاه دویست" or "بیست سی" -> separate numbers
                        break
                    }
                    currentGroup += tok.amount
                    lastRankInGroup = tok.rank
                    hasValueInGroup = true
                    hasAnyToken = true
                    idx++
                }

                is NumberToken.Scale -> {
                    val scaleVal = tok.multiplier
                    if (scaleVal >= lastScale) {
                        // e.g. "هزار میلیون" or non-descending scales -> end current number
                        break
                    }
                    val factor = if (hasValueInGroup) currentGroup else 1.0
                    total += factor * scaleVal
                    currentGroup = 0.0
                    hasValueInGroup = false
                    hasNumericLiteralInGroup = false
                    lastRankInGroup = Int.MAX_VALUE
                    lastScale = scaleVal
                    hasAnyToken = true
                    idx++
                }
            }
        }

        if (!hasAnyToken) return null
        val finalVal = total + currentGroup
        val signedVal = if (isNegative) -finalVal else finalVal
        return signedVal to idx
    }

    /**
     * Formats a calculation number clearly for UI display without trailing ".0".
     */
    fun formatNumber(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "0"
        val rounded = value.roundToLong()
        return if (abs(value - rounded.toDouble()) < 1e-9 && abs(value) <= Long.MAX_VALUE / 2.0) {
            val symbols = DecimalFormatSymbols(Locale.US)
            DecimalFormat("#,###", symbols).format(rounded)
        } else {
            val bd = BigDecimal.valueOf(value).stripTrailingZeros()
            val symbols = DecimalFormatSymbols(Locale.US)
            val df = DecimalFormat("#,##0.######", symbols)
            df.format(bd)
        }
    }

    /**
     * Converts a number into a clean Persian-friendly string for TTS pronunciation.
     */
    fun formatForSpeech(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "نامعتبر"
        val rounded = value.roundToLong()
        return if (abs(value - rounded.toDouble()) < 1e-9) {
            rounded.toString()
        } else {
            BigDecimal.valueOf(value).stripTrailingZeros().toPlainString().replace(".", " ممیز ")
        }
    }
}
