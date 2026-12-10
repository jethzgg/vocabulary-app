package com.group10.vocabulary.dictionary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DictionarySeedValidatorTest {
    private val validator = DictionarySeedValidator()
    private val validFixture = """
        {
          "schemaVersion": 1,
          "topics": [{"id":1,"name":"Travel"},{"id":2,"name":"Education"},
                     {"id":3,"name":"Work"},{"id":4,"name":"Food"},{"id":5,"name":"Health"}],
          "words": [{
            "id": 1001, "headword": "Itinerary", "ipa": "/aɪˈtɪn.ər.ər.i/",
            "meanings": [{
              "id": 10011, "partOfSpeech": "noun", "glossVi": "lịch trình", "primary": true,
              "topicIds": [1], "equivalentGlossesVi": ["hành trình"],
              "examples": [{"id":100111,"sentenceEn":"We checked our itinerary."}]
            }]
          }]
        }
    """.trimIndent()

    @Test
    fun validFixtureRetainsDisplayValuesAndOptionalFields() {
        val catalog = validator.validate(validFixture, requireBundledCatalog = false)
        val word = catalog.words.single()
        val meaning = word.meanings.single()
        assertEquals("Itinerary", word.headword)
        assertEquals(listOf("hành trình"), meaning.equivalentGlossesVi)
        assertEquals(null, meaning.examples.single().translationVi)
    }

    @Test
    fun rejectsUnsupportedVersionAndMalformedJson() {
        rejects(validFixture.replace("Version\": 1", "Version\": 2"))
        rejects("{invalid JSON}")
    }

    @Test
    fun rejectsUnquotedJsonKeysAndTrailingJson() {
        rejects(validFixture.replaceFirst("\"schemaVersion\"", "schemaVersion"))
        rejects(validFixture + "{}")
    }

    @Test
    fun doesNotCoerceExternalStringIdsBooleansOrNumbers() {
        rejects(validFixture.replace("1001,", "\"1001\","))
        rejects(validFixture.replace("1001,", "1001.5,"))
        rejects(validFixture.replace("true,", "\"true\","))
    }

    @Test
    fun rejectsMissingPrimaryExampleAndUnknownOrRepeatedTopicReferences() {
        rejects(validFixture.replace("true,", "false,"))
        rejects(validFixture.replace("[1]", "[999]"))
        rejects(validFixture.replace("[1]", "[1,1]"))
        val examples = """[{"id":100111,"sentenceEn":"We checked our itinerary."}]"""
        rejects(validFixture.replace(examples, "[]"))
    }

    @Test
    fun rejectsDuplicateTopicNamesAndEmptyRequiredText() {
        rejects(validFixture.replace("Education", "Travel"))
        rejects(validFixture.replace("Itinerary", " "))
        rejects(validFixture.replace("We checked our itinerary.", " "))
    }

    @Test
    fun productionCatalogRequiresSixtyToEightyWords() {
        assertThrows(IllegalArgumentException::class.java) {
            validator.validate(validFixture)
        }
    }

    private fun rejects(json: String) {
        assertThrows(IllegalArgumentException::class.java) {
            validator.validate(json, requireBundledCatalog = false)
        }
    }
}
