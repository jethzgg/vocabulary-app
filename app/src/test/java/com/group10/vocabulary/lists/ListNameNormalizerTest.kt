package com.group10.vocabulary.lists

import java.text.Normalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListNameNormalizerTest {

    @Test
    fun normalize_trimsOuterWhitespaceAndPreservesDisplaySpelling() {
        val result = ListNameNormalizer.normalize("   Travel Essentials  ")

        assertTrue(result is ListNameResult.Valid)
        val valid = result as ListNameResult.Valid
        assertEquals("Travel Essentials", valid.displayName)
        assertEquals("travel essentials", valid.nameKey)
    }

    @Test
    fun normalize_rejectsEmptyAndWhitespaceOnlyNames() {
        assertEquals(ListNameResult.Empty, ListNameNormalizer.normalize(""))
        assertEquals(ListNameResult.Empty, ListNameNormalizer.normalize("    "))
        assertEquals(ListNameResult.Empty, ListNameNormalizer.normalize("\t\n "))
    }

    @Test
    fun normalize_accepts40CodePointsAndRejects41CodePoints() {
        val fortyAscii = "a".repeat(40)
        val fortyOneAscii = "a".repeat(41)

        assertTrue(ListNameNormalizer.normalize(fortyAscii) is ListNameResult.Valid)
        val tooLong = ListNameNormalizer.normalize(fortyOneAscii)
        assertTrue(tooLong is ListNameResult.TooLong)
        assertEquals(41, (tooLong as ListNameResult.TooLong).actualCodePoints)
        assertEquals(40, tooLong.maxCodePoints)
    }

    @Test
    fun normalize_countsSupplementaryUnicodeCodePointsNotUtf16Units() {
        // Each U+1F680 (🚀) is 2 UTF-16 code units but 1 Unicode code point
        val fortyRockets = "\uD83D\uDE80".repeat(40)
        val fortyOneRockets = "\uD83D\uDE80".repeat(41)

        assertEquals(80, fortyRockets.length)
        assertTrue(ListNameNormalizer.normalize(fortyRockets) is ListNameResult.Valid)
        assertTrue(ListNameNormalizer.normalize(fortyOneRockets) is ListNameResult.TooLong)
    }

    @Test
    fun normalize_matchesVietnameseCaseAndNfcNfdEquivalenceForDaNang() {
        val upper = ListNameNormalizer.normalize("Đà Nẵng") as ListNameResult.Valid
        val lower = ListNameNormalizer.normalize("đà nẵng") as ListNameResult.Valid
        val nfdInput = Normalizer.normalize("Đà Nẵng", Normalizer.Form.NFD)
        val fromNfd = ListNameNormalizer.normalize(nfdInput) as ListNameResult.Valid

        assertEquals("Đà Nẵng", upper.displayName)
        assertEquals("đà nẵng", lower.displayName)
        assertEquals(upper.nameKey, lower.nameKey)
        assertEquals(upper.nameKey, fromNfd.nameKey)
    }

    @Test
    fun normalize_keepsDistinctVietnameseDiacriticsDistinct() {
        val plain = ListNameNormalizer.normalize("ban") as ListNameResult.Valid
        val grave = ListNameNormalizer.normalize("bàn") as ListNameResult.Valid
        val dotBelow = ListNameNormalizer.normalize("bạn") as ListNameResult.Valid

        assertNotEquals(plain.nameKey, grave.nameKey)
        assertNotEquals(plain.nameKey, dotBelow.nameKey)
        assertNotEquals(grave.nameKey, dotBelow.nameKey)
    }
}
