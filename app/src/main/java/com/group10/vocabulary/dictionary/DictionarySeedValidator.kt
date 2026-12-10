package com.group10.vocabulary.dictionary

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonPrimitive
import com.google.gson.Strictness

private const val SCHEMA_VERSION = 1L
private const val MIN_TOPICS = 5
private const val MIN_DEMO_DISTRACTORS = 3
private val BUNDLED_WORD_COUNT = 60..80
private val strictJson = GsonBuilder().setStrictness(Strictness.STRICT).create()
private data class DemoWord(
    val id: Long,
    val headword: String,
    val ipa: String,
    val primaryGloss: String,
    val requiredExample: String? = null,
)

private val demoWords = listOf(
    DemoWord(
        id = 1001L,
        headword = "itinerary",
        ipa = "/aɪˈtɪn.ər.ər.i/",
        primaryGloss = "lịch trình chuyến đi",
        requiredExample = "We checked our travel itinerary before leaving for the airport.",
    ),
    DemoWord(1002L, "boarding pass", "/ˈbɔː.dɪŋ pɑːs/", "thẻ lên máy bay"),
    DemoWord(1003L, "luggage", "/ˈlʌɡ.ɪdʒ/", "hành lý"),
    DemoWord(1004L, "accommodation", "/əˌkɒm.əˈdeɪ.ʃən/", "chỗ ở"),
    DemoWord(1005L, "passport", "/ˈpɑːs.pɔːt/", "hộ chiếu"),
)

class DictionarySeedValidator {
    fun validate(json: String, requireBundledCatalog: Boolean = true): SeedCatalog {
        val catalog = try {
            val root = requireNotNull(strictJson.fromJson(json, JsonObject::class.java)) {
                "Seed root must be an object"
            }
            require(readInteger(root.field("schemaVersion")) == SCHEMA_VERSION) { "Unsupported seed schema" }
            SeedCatalog(root.array("topics").objects(::readTopic), root.array("words").objects(::readWord))
        } catch (error: JsonParseException) {
            throw IllegalArgumentException("Malformed dictionary seed", error)
        }

        require(catalog.topics.size >= MIN_TOPICS) { "At least five topics are required" }
        require(catalog.words.isNotEmpty()) { "At least one word is required" }
        checkIdentities(catalog)
        checkMeanings(catalog)
        if (requireBundledCatalog) {
            require(catalog.words.size in BUNDLED_WORD_COUNT) { "Bundled seed must have 60–80 words" }
            checkDemoWords(catalog)
        }
        return catalog
    }

    private fun checkIdentities(catalog: SeedCatalog) {
        val meanings = catalog.words.flatMap { it.meanings }
        requireUnique(catalog.topics.map { it.id }, "topic ID")
        requireUnique(catalog.topics.map { it.name }, "topic name")
        requireUnique(catalog.words.map { it.id }, "word ID")
        requireUnique(catalog.words.map { DictionaryTextNormalizer.english(it.headword) }, "headword key")
        requireUnique(meanings.map { it.id }, "meaning ID")
        requireUnique(meanings.flatMap { meaning -> meaning.examples.map { it.id } }, "example ID")
    }

    private fun checkMeanings(catalog: SeedCatalog) {
        val topics = catalog.topics.mapTo(mutableSetOf()) { it.id }
        for (word in catalog.words) {
            val primary = word.meanings.singleOrNull { it.primary }
                ?: throw IllegalArgumentException("Each word requires exactly one primary meaning")
            require(primary.examples.isNotEmpty()) { "Primary meaning requires an example" }
            for (meaning in word.meanings) {
                requireUnique(meaning.topicIds, "topic reference on a meaning")
                require(meaning.topicIds.all { it in topics }) { "Unknown topic reference" }
            }
        }
    }

    private fun checkDemoWords(catalog: SeedCatalog) {
        val words = catalog.words.associateBy { it.id }
        require(catalog.topics.any { it.name == "Exam Vocabulary" }) { "Missing Exam Vocabulary topic" }
        val travel = requireNotNull(catalog.topics.find { it.name == "Travel" }) { "Missing Travel topic" }
        val education = requireNotNull(catalog.topics.find { it.name == "Education" }) { "Missing Education topic" }
        require(catalog.words.any { word ->
            word.meanings.any { travel.id in it.topicIds && education.id !in it.topicIds } &&
                word.meanings.any { education.id in it.topicIds && travel.id !in it.topicIds }
        }) { "Missing word with separate Travel and Education senses" }

        val primaryGlosses = catalog.words.associate { word ->
            word.id to quizOptionKey(word.meanings.single { it.primary }.glossVi)
        }
        for (fixture in demoWords) {
            val word = requireNotNull(words[fixture.id]) { "Missing fixed demo ID" }
            checkDemoMetadata(word, fixture, travel.id)
            checkDemoDistractors(word, primaryGlosses)
        }
    }

    private fun checkDemoMetadata(word: SeedWord, fixture: DemoWord, travelId: Long) {
        val primary = word.meanings.single { it.primary }
        require(DictionaryTextNormalizer.english(word.headword) == fixture.headword) { "Incorrect fixed demo word" }
        require(word.ipa == fixture.ipa) { "Incorrect IPA for fixed demo word" }
        require(primary.glossVi == fixture.primaryGloss) { "Incorrect primary gloss for fixed demo word" }
        require(travelId in primary.topicIds) { "Demo word must be tagged Travel" }
        fixture.requiredExample?.let { expected ->
            require(primary.examples.any { it.sentenceEn == expected }) { "Missing required demo example" }
        }
    }

    private fun checkDemoDistractors(word: SeedWord, primaryGlosses: Map<Long, String>) {
        val blocked = word.meanings.flatMap { listOf(it.glossVi) + it.equivalentGlossesVi }
            .mapTo(mutableSetOf(), ::quizOptionKey)
        val distractors = primaryGlosses.asSequence()
            .filter { (id, gloss) -> id != word.id && gloss.isNotEmpty() && gloss !in blocked }
            .map { it.value }
            .distinct()
            .count()
        require(distractors >= MIN_DEMO_DISTRACTORS) { "Demo word has too few distinct distractors" }
    }

    private fun readTopic(value: JsonObject): SeedTopic = SeedTopic(value.id(), value.text("name"))

    private fun readWord(value: JsonObject): SeedWord = SeedWord(
        value.id(),
        value.text("headword"),
        value.text("ipa"),
        value.array("meanings").objects(::readMeaning),
    )

    private fun readMeaning(value: JsonObject): SeedMeaning = SeedMeaning(
        id = value.id(),
        partOfSpeech = value.text("partOfSpeech"),
        glossVi = value.text("glossVi"),
        primary = (value.field("primary") as? JsonPrimitive)?.takeIf { it.isBoolean }?.asBoolean
            ?: throw IllegalArgumentException("primary must be a boolean"),
        topicIds = value.array("topicIds").items(::positiveId),
        equivalentGlossesVi = if (value.has("equivalentGlossesVi")) {
            value.array("equivalentGlossesVi").items { requiredText(it, "equivalent gloss") }
        } else {
            emptyList()
        },
        examples = value.array("examples").objects(::readExample),
    )

    private fun readExample(value: JsonObject): SeedExample = SeedExample(
        id = value.id(),
        sentenceEn = value.text("sentenceEn"),
        translationVi = value.get("translationVi")?.takeUnless { it.isJsonNull }
            ?.let { stringValue(it, "translationVi").trim() },
    )
}

private fun JsonObject.field(key: String): JsonElement =
    requireNotNull(get(key)) { "Missing $key" }

private fun JsonObject.id(): Long = positiveId(field("id"))

private fun JsonObject.text(key: String): String = requiredText(field(key), key)

private fun JsonObject.array(key: String): JsonArray =
    field(key) as? JsonArray ?: throw IllegalArgumentException("$key must be an array")

private fun stringValue(value: JsonElement, label: String): String =
    (value as? JsonPrimitive)?.takeIf { it.isString }?.asString
        ?: throw IllegalArgumentException("$label must be a string")

private fun requiredText(value: JsonElement, label: String): String =
    stringValue(value, label).trim().also { require(it.isNotEmpty()) { "$label must not be blank" } }

private fun readInteger(value: JsonElement): Long =
    (value as? JsonPrimitive)?.takeIf { it.isNumber }?.asString?.toLongOrNull()
        ?: throw IllegalArgumentException("Expected integer")

private fun positiveId(value: JsonElement): Long =
    readInteger(value).also { require(it > 0) { "IDs must be positive" } }

private fun <T> JsonArray.items(parse: (JsonElement) -> T): List<T> = map(parse)

private fun <T> JsonArray.objects(parse: (JsonObject) -> T): List<T> = items {
    parse(it as? JsonObject ?: throw IllegalArgumentException("Expected object in array"))
}

private fun <T> requireUnique(values: List<T>, label: String) {
    require(values.toSet().size == values.size) { "Duplicate $label" }
}
