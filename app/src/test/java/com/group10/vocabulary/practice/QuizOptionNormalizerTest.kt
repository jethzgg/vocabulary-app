package com.group10.vocabulary.practice

import java.text.Normalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizOptionNormalizerTest {
    @Test
    fun normalizeFoldsNfdAndNfcToSameKey() {
        val nfc = "lịch trình chuyến đi"
        val nfd = Normalizer.normalize(nfc, Normalizer.Form.NFD)
        assertNotEquals(nfc, nfd)
        assertEquals(QuizOptionNormalizer.normalize(nfc), QuizOptionNormalizer.normalize(nfd))
        assertTrue(QuizOptionNormalizer.areEquivalent(nfc, nfd))
    }

    @Test
    fun normalizeUsesLocaleRootLowercasingIncludingVietnamese() {
        assertEquals("đà nẵng", QuizOptionNormalizer.normalize("Đà Nẵng"))
        assertEquals("thẻ lên máy bay", QuizOptionNormalizer.normalize("THẺ LÊN MÁY BAY"))
    }

    @Test
    fun normalizeTrimsAndCollapsesWhitespace() {
        val messy = "  lịch \t trình\n  chuyến\u00A0đi   "
        assertEquals("lịch trình chuyến đi", QuizOptionNormalizer.normalize(messy))
    }

    @Test
    fun normalizeStripsTrailingPunctuation() {
        assertEquals("bàn", QuizOptionNormalizer.normalize("bàn."))
        assertEquals("bàn", QuizOptionNormalizer.normalize("bàn!"))
        assertEquals("bàn", QuizOptionNormalizer.normalize("bàn?"))
        assertEquals("bàn", QuizOptionNormalizer.normalize("bàn..."))
        assertEquals("bàn", QuizOptionNormalizer.normalize("bàn !? "))
        assertTrue(QuizOptionNormalizer.areEquivalent("bàn", "  BÀN... "))
    }

    @Test
    fun normalizePreservesVietnameseDiacritics() {
        val ta = QuizOptionNormalizer.normalize("tá")
        val taHuyen = QuizOptionNormalizer.normalize("tà")
        val taNang = QuizOptionNormalizer.normalize("tạ")
        assertEquals(3, setOf(ta, taHuyen, taNang).size)

        assertFalse(QuizOptionNormalizer.areEquivalent("lịch trình", "lich trinh"))
    }

    @Test
    fun scoreCalculatorRoundsHalfUp() {
        assertEquals(0, ScoreCalculator.calculatePercentage(0, 5))
        assertEquals(100, ScoreCalculator.calculatePercentage(1, 1))
        assertEquals(50, ScoreCalculator.calculatePercentage(1, 2))
        assertEquals(33, ScoreCalculator.calculatePercentage(1, 3))
        assertEquals(67, ScoreCalculator.calculatePercentage(2, 3))
        assertEquals(80, ScoreCalculator.calculatePercentage(4, 5))
        // Exact .5 cases must round half-up: 12.5 -> 13, 37.5 -> 38, 62.5 -> 63, 87.5 -> 88
        assertEquals(13, ScoreCalculator.calculatePercentage(1, 8))
        assertEquals(38, ScoreCalculator.calculatePercentage(3, 8))
        assertEquals(63, ScoreCalculator.calculatePercentage(5, 8))
        assertEquals(88, ScoreCalculator.calculatePercentage(7, 8))
    }

    @Test
    fun scoreCalculatorRejectsInvalidInputs() {
        assertThrows(IllegalArgumentException::class.java) {
            ScoreCalculator.calculatePercentage(0, 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ScoreCalculator.calculatePercentage(-1, 3)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ScoreCalculator.calculatePercentage(4, 3)
        }
    }
}
