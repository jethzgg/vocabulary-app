package com.group10.vocabulary.practice

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.util.Locale

object QuizOptionNormalizer {
    private val whitespaceRegex = Regex("[\\s\\p{Z}]+")
    private val trailingPunctuationRegex = Regex("(?:[\\p{P}]| )+$")

    /**
     * Normalizes quiz options for comparison while preserving Vietnamese diacritics.
     * Pipeline: NFC -> lowercase(Locale.ROOT) -> trim -> collapse whitespace -> strip trailing punctuation.
     */
    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFC)
            .lowercase(Locale.ROOT)
            .trim()
            .replace(whitespaceRegex, " ")
            .replace(trailingPunctuationRegex, "")

    fun areEquivalent(first: String, second: String): Boolean = normalize(first) == normalize(second)
}

object ScoreCalculator {
    /**
     * Computes integer percentage rounded half-up from [correctAnswers] / [totalQuestions].
     */
    fun calculatePercentage(correctAnswers: Int, totalQuestions: Int): Int {
        require(totalQuestions > 0) { "totalQuestions must be positive, was $totalQuestions" }
        require(correctAnswers in 0..totalQuestions) {
            "correctAnswers must be in 0..$totalQuestions, was $correctAnswers"
        }
        return BigDecimal(correctAnswers * 100)
            .divide(BigDecimal(totalQuestions), 0, RoundingMode.HALF_UP)
            .toInt()
    }
}
