package com.group10.vocabulary.dictionary

enum class SearchDirection(val label: String) {
    EN_TO_VI("EN → VI"),
    VI_TO_EN("VI → EN");

    fun opposite(): SearchDirection = if (this == EN_TO_VI) VI_TO_EN else EN_TO_VI
}

data class TopicItem(val id: Long, val name: String)

data class DictionarySearchResult(
    val wordId: Long,
    val headword: String,
    val ipa: String,
    val matchingMeaningIds: List<Long>,
    val matchingGlossesVi: List<String>,
)

data class WordDetail(val wordId: Long, val headword: String, val ipa: String, val meanings: List<WordMeaning>)

data class WordMeaning(
    val id: Long,
    val partOfSpeech: String,
    val glossVi: String,
    val topics: List<TopicItem>,
    val examples: List<WordExample>,
    val isPrimary: Boolean,
    val equivalentGlossesVi: List<String>,
)

data class WordExample(val sentenceEn: String, val translationVi: String?)

data class SearchHistoryItem(
    val id: Long,
    val wordId: Long,
    val headword: String,
    val queryText: String?,
    val direction: SearchDirection,
    val searchedAt: Long,
)

data class QuizWordSeed(
    val wordId: Long,
    val headword: String,
    val primaryGlossVi: String,
    val secondaryGlossesVi: List<String>,
    val equivalentGlossesVi: List<String>,
    val primaryTopicIds: List<Long>,
    val ipa: String = "",
)

data class PrimaryMeaningCandidate(val wordId: Long, val glossVi: String, val topicIds: List<Long>)
