package com.group10.vocabulary.dictionary

import java.text.Normalizer
import java.util.Locale

private val quizWhitespace = Regex("[\\s\\p{Z}]+")
private val trailingPunctuation = Regex("(?:[\\p{P}]| )+$")

internal fun quizOptionKey(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFC)
        .lowercase(Locale.ROOT)
        .trim()
        .replace(quizWhitespace, " ")
        .replace(trailingPunctuation, "")
