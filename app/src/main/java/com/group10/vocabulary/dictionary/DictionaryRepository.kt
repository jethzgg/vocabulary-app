package com.group10.vocabulary.dictionary

import androidx.room.withTransaction
import com.group10.vocabulary.data.AppDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private const val MAX_HISTORY_ITEMS = 15
private const val MAX_WORD_IDS_PER_QUERY = 900

class DictionaryRepository(
    private val database: AppDatabase,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val dao = database.dictionaryDao()

    fun observeTopics(): Flow<List<TopicItem>> = dao.observeTopics()

    fun search(query: String, direction: SearchDirection, topicId: Long?): Flow<List<DictionarySearchResult>> {
        val vietnamese = direction == SearchDirection.VI_TO_EN
        val key = if (vietnamese) {
            DictionaryTextNormalizer.vietnamese(query)
        } else {
            DictionaryTextNormalizer.english(query)
        }
        if (key.isEmpty() && query.isNotBlank()) return flowOf(emptyList())
        return dao.search(key, vietnamese, topicId).map { rows ->
            rows.groupBy { it.wordId }.values.map { senses ->
                val word = senses.first()
                DictionarySearchResult(
                    wordId = word.wordId,
                    headword = word.headword,
                    ipa = word.ipa,
                    matchingMeaningIds = senses.map { it.meaningId },
                    matchingGlossesVi = senses.map { it.glossVi },
                )
            }
        }
    }

    fun getWordDetail(wordId: Long): Flow<WordDetail?> =
        dao.observeWord(wordId).map { it?.toDomain() }

    suspend fun recordWordOpened(wordId: Long, direction: SearchDirection, queryText: String?) {
        val item = SearchHistoryEntity(
            wordId = wordId,
            queryText = queryText?.takeUnless { it.isBlank() },
            direction = direction.name,
            searchedAt = nowMillis(),
        )
        database.withTransaction {
            dao.insertSearchHistory(item)
            dao.pruneSearchHistory(MAX_HISTORY_ITEMS)
        }
    }

    fun observeRecentSearches(): Flow<List<SearchHistoryItem>> =
        dao.observeRecentSearches(MAX_HISTORY_ITEMS).map { history ->
            history.map {
                SearchHistoryItem(
                    it.id,
                    it.wordId,
                    it.headword,
                    it.queryText,
                    SearchDirection.valueOf(it.direction),
                    it.searchedAt,
                )
            }
        }

    suspend fun clearSearchHistory() = dao.clearSearchHistory()

    suspend fun getQuizWordData(wordIds: List<Long>): List<QuizWordSeed> {
        val orderedIds = wordIds.distinct()
        val words = orderedIds.chunked(MAX_WORD_IDS_PER_QUERY)
            .flatMap { ids -> dao.getWords(ids) }
            .associate { it.word.id to it.toDomain() }
        return orderedIds.mapNotNull { id -> words[id]?.toQuizSeed() }
    }

    suspend fun getAllPrimaryMeanings(): List<PrimaryMeaningCandidate> =
        dao.getPrimaryMeanings().map { (meaning, topics) ->
            PrimaryMeaningCandidate(meaning.wordId, meaning.glossVi, topics.map { it.id }.sorted())
        }
}

private fun WordDetail.toQuizSeed(): QuizWordSeed {
    val primary = meanings.single { it.isPrimary }
    return QuizWordSeed(
        wordId = wordId,
        headword = headword,
        primaryGlossVi = primary.glossVi,
        secondaryGlossesVi = meanings.filterNot { it.isPrimary }.map { it.glossVi },
        equivalentGlossesVi = meanings.flatMap { it.equivalentGlossesVi }.distinct(),
        primaryTopicIds = primary.topics.map { it.id },
        ipa = ipa,
    )
}

private fun WordWithMeanings.toDomain(): WordDetail = WordDetail(
    wordId = word.id,
    headword = word.content,
    ipa = word.ipa,
    meanings = meanings.sortedWith(compareByDescending<MeaningWithDetails> { it.sense.meaning.isPrimary }
        .thenBy { it.sense.meaning.id }).map { it.toDomain() },
)

private fun MeaningWithDetails.toDomain(): WordMeaning {
    val meaning = sense.meaning
    val glosses = JSONArray(meaning.equivalentGlossesJson)
    return WordMeaning(
        id = meaning.id,
        partOfSpeech = meaning.partOfSpeech,
        glossVi = meaning.glossVi,
        topics = sense.topics.sortedBy { it.id }.map { TopicItem(it.id, it.name) },
        examples = examples.sortedBy { it.id }.map { WordExample(it.sentenceEn, it.translationVi) },
        isPrimary = meaning.isPrimary,
        equivalentGlossesVi = List(glosses.length()) { glosses.getString(it) },
    )
}
