package com.group10.vocabulary.dictionary

import org.junit.Assert.assertEquals
import org.junit.Test

class DictionarySearchNormalizerTest {
    @Test
    fun englishNormalizesCaseWhitespaceAndCanonicalAccents() {
        assertEquals("café pass", DictionaryTextNormalizer.english(" CAFE\u0301\t  PASS "))
    }

    @Test
    fun vietnameseRemovesDiacriticsAndMapsDWithStroke() {
        assertEquals("da nang", DictionaryTextNormalizer.vietnamese("  ĐÀ\u00a0Nẵng  "))
        assertEquals("lich trinh", DictionaryTextNormalizer.vietnamese("LỊCH TRÌNH"))
    }

    @Test
    fun wildcardAndPunctuationCharactersStayLiteral() {
        assertEquals("%_???", DictionaryTextNormalizer.english(" %_??? "))
        assertEquals("%_???", DictionaryTextNormalizer.vietnamese(" %_??? "))
    }
}
