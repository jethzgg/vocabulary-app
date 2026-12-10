package com.group10.vocabulary.dictionary

import androidx.room.withTransaction
import com.group10.vocabulary.data.AppDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray

sealed interface DictionarySeedState {
    data object Loading : DictionarySeedState
    data object Ready : DictionarySeedState
    data class Error(val message: String) : DictionarySeedState
}

fun interface SeedSource {
    fun read(): String
}

interface DictionaryInitializer {
    val state: StateFlow<DictionarySeedState>
    suspend fun ensureLoaded()
    suspend fun retry()
}

class DictionarySeedImporter(
    private val database: AppDatabase,
    private val source: SeedSource,
) : DictionaryInitializer {
    private val lock = Mutex()
    private val mutableState = MutableStateFlow<DictionarySeedState>(DictionarySeedState.Loading)
    override val state = mutableState.asStateFlow()

    override suspend fun ensureLoaded() = lock.withLock {
        if (mutableState.value == DictionarySeedState.Ready) return
        mutableState.value = DictionarySeedState.Loading
        try {
            val dao = database.dictionaryDao()
            if (dao.wordCount() == 0) {
                val catalog = withContext(Dispatchers.IO) {
                    DictionarySeedValidator().validate(source.read())
                }
                database.withTransaction {
                    if (dao.wordCount() == 0) dao.insertCatalog(catalog)
                }
            }
            mutableState.value = DictionarySeedState.Ready
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            mutableState.value = DictionarySeedState.Error("Dictionary could not be loaded")
        }
    }

    override suspend fun retry() = ensureLoaded()
}

private suspend fun DictionaryDao.insertCatalog(catalog: SeedCatalog) {
    val meanings = catalog.words.flatMap { it.meanings }
    insertTopics(catalog.topics.map { TopicEntity(it.id, it.name) })
    insertWords(catalog.words.map {
        WordEntity(it.id, it.headword, DictionaryTextNormalizer.english(it.headword), it.ipa)
    })
    insertMeanings(catalog.words.flatMap { word -> word.meanings.map { it.toEntity(word.id) } })
    insertTopicsForMeanings(meanings.flatMap { meaning ->
        meaning.topicIds.map { topicId -> MeaningTopicEntity(meaning.id, topicId) }
    })
    insertExamples(meanings.flatMap { meaning ->
        meaning.examples.map { ExampleEntity(it.id, meaning.id, it.sentenceEn, it.translationVi) }
    })
}

private fun SeedMeaning.toEntity(wordId: Long): MeaningEntity = MeaningEntity(
    id = id,
    wordId = wordId,
    partOfSpeech = partOfSpeech,
    glossVi = glossVi,
    normalizedViMeaning = DictionaryTextNormalizer.vietnamese(glossVi),
    isPrimary = primary,
    equivalentGlossesJson = JSONArray(equivalentGlossesVi).toString(),
)
