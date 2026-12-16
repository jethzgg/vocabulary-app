package com.group10.vocabulary.lists

import java.text.Normalizer
import java.util.Locale

sealed interface ListNameResult {
    data class Valid(
        val displayName: String,
        val nameKey: String,
    ) : ListNameResult

    data object Empty : ListNameResult

    data class TooLong(
        val actualCodePoints: Int,
        val maxCodePoints: Int = ListNameNormalizer.MAX_CODE_POINTS,
    ) : ListNameResult
}

object ListNameNormalizer {
    const val MAX_CODE_POINTS: Int = 40

    fun normalize(rawName: String): ListNameResult {
        val displayName = rawName.trim()
        if (displayName.isEmpty()) {
            return ListNameResult.Empty
        }

        val codePointCount = displayName.codePointCount(0, displayName.length)
        if (codePointCount > MAX_CODE_POINTS) {
            return ListNameResult.TooLong(
                actualCodePoints = codePointCount,
                maxCodePoints = MAX_CODE_POINTS,
            )
        }

        val nameKey = computeKey(displayName)
        return ListNameResult.Valid(
            displayName = displayName,
            nameKey = nameKey,
        )
    }

    fun computeKey(trimmedName: String): String {
        val nfc = Normalizer.normalize(trimmedName, Normalizer.Form.NFC)
        val lowered = nfc.lowercase(Locale.ROOT)
        return Normalizer.normalize(lowered, Normalizer.Form.NFC)
    }
}
