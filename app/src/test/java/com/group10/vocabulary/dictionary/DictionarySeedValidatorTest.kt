package com.group10.vocabulary.dictionary

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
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

    @Test
    fun productionSeedRejectsMissingExamVocabularyAndChangedDemoMetadata() {
        assertInvalidBundled { root ->
            root.getAsJsonArray("topics").first { it.asJsonObject["name"].asString == "Exam Vocabulary" }
                .asJsonObject.addProperty("name", "Other topic")
        }
        for (index in 0..4) {
            assertInvalidBundled { root -> demoWord(root, index).addProperty("ipa", "/changed/") }
            assertInvalidBundled { root -> primary(demoWord(root, index)).addProperty("glossVi", "nghĩa đã đổi") }
        }
        assertInvalidBundled { root ->
            primary(demoWord(root, 0)).getAsJsonArray("examples")[0].asJsonObject
                .addProperty("sentenceEn", "We changed the example.")
        }
    }

    @Test
    fun punctuationVariantsDoNotCountAsThreeDemoDistractors() {
        val catalog = bundledWithItineraryOptions("bàn", "bàn!", "bàn?")
        assertThrows(IllegalArgumentException::class.java) { validator.validate(catalog) }
    }

    @Test
    fun distinctAccentedOptionsCountSeparatelyAsDemoDistractors() {
        val catalog = bundledWithItineraryOptions("tá", "tà", "tạ")
        assertEquals(60, validator.validate(catalog).words.size)
    }

    private fun assertInvalidBundled(change: (JsonObject) -> Unit) {
        val seed = bundled()
        change(seed)
        assertThrows(IllegalArgumentException::class.java) { validator.validate(seed.toString()) }
    }

    private fun bundledWithItineraryOptions(vararg glosses: String): String {
        val seed = bundled()
        val words = seed.getAsJsonArray("words").map { it.asJsonObject }
        val itinerary = primary(demoWord(seed, 0))
        val answer = itinerary["glossVi"].asString
        val excluded = JsonArray()
        (1..4).forEach { excluded.add(primary(demoWord(seed, it))["glossVi"].asString) }
        itinerary.add("equivalentGlossesVi", excluded)
        words.filterNot { it["id"].asLong in 1001L..1005L }.forEachIndexed { index, word ->
            primary(word).addProperty("glossVi", glosses.getOrElse(index) { answer })
        }
        return seed.toString()
    }

    private fun bundled(): JsonObject =
        File("src/main/assets/dictionary_seed.json").reader().use { JsonParser.parseReader(it).asJsonObject }

    private fun demoWord(root: JsonObject, index: Int): JsonObject =
        root.getAsJsonArray("words").map { it.asJsonObject }.single { it["id"].asLong == 1001L + index }

    private fun primary(word: JsonObject): JsonObject =
        word.getAsJsonArray("meanings").map { it.asJsonObject }.single { it["primary"].asBoolean }

    private fun rejects(json: String) {
        assertThrows(IllegalArgumentException::class.java) {
            validator.validate(json, requireBundledCatalog = false)
        }
    }
}
