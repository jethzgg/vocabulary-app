package com.group10.vocabulary.dictionary

data class SeedCatalog(val topics: List<SeedTopic>, val words: List<SeedWord>)

data class SeedTopic(val id: Long, val name: String)

data class SeedWord(
    val id: Long,
    val headword: String,
    val ipa: String,
    val meanings: List<SeedMeaning>,
)

data class SeedMeaning(
    val id: Long,
    val partOfSpeech: String,
    val glossVi: String,
    val primary: Boolean,
    val topicIds: List<Long>,
    val equivalentGlossesVi: List<String>,
    val examples: List<SeedExample>,
)

data class SeedExample(val id: Long, val sentenceEn: String, val translationVi: String?)
