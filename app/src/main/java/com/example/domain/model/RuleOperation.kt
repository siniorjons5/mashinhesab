package com.example.domain.model

enum class RuleOperation(
    val symbol: String,
    val persianName: String,
    val spokenName: String
) {
    ADD(symbol = "+", persianName = "جمع", spokenName = "جمع"),
    SUBTRACT(symbol = "-", persianName = "تفریق", spokenName = "تفریق"),
    MULTIPLY(symbol = "×", persianName = "ضرب", spokenName = "ضرب"),
    DIVIDE(symbol = "÷", persianName = "تقسیم", spokenName = "تقسیم");

    companion object {
        fun fromStorageKey(key: String): RuleOperation {
            return entries.firstOrNull { it.name == key } ?: ADD
        }
    }
}
