package com.group10.vocabulary.dictionary

import java.text.Normalizer
import java.util.Locale

object DictionaryTextNormalizer {
    private val whitespace = Regex("[\\s\\p{Z}]+")
    private val combiningMarks = Regex("\\p{Mn}+")

    fun english(value: String): String =
        Normalizer.normalize(collapseWhitespace(value), Normalizer.Form.NFC).lowercase(Locale.ROOT)

    fun vietnamese(value: String): String {
        val lower = collapseWhitespace(value).lowercase(Locale.ROOT).replace('đ', 'd')
        return Normalizer.normalize(lower, Normalizer.Form.NFD).replace(combiningMarks, "")
    }

    private fun collapseWhitespace(value: String): String = value.trim().replace(whitespace, " ")
}
