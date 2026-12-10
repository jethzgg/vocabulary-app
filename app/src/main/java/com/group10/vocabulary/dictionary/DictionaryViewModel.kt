package com.group10.vocabulary.dictionary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.group10.vocabulary.data.UserPreferencesStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface DictionarySearchState {
    data object Idle : DictionarySearchState
    data object Loading : DictionarySearchState
    data object Failed : DictionarySearchState
    data class Results(
        val words: List<DictionarySearchResult>,
        val query: String,
        val direction: SearchDirection,
    ) : DictionarySearchState
}

sealed interface DictionaryWordOpen {
    data object Idle : DictionaryWordOpen
    data object Saving : DictionaryWordOpen
    data class Ready(val wordId: Long, val highlights: List<Long>) : DictionaryWordOpen
}

sealed interface WordDetailState {
    data object Loading : WordDetailState
    data object Unavailable : WordDetailState
    data object Failed : WordDetailState
    data class Ready(val word: WordDetail) : WordDetailState
}

private data class SearchCriteria(val query: String, val direction: SearchDirection, val topicId: Long?)

@OptIn(ExperimentalCoroutinesApi::class)
class DictionaryViewModel(
    private val repository: DictionaryRepository,
    private val initializer: DictionaryInitializer,
    private val preferences: UserPreferencesStore,
) : ViewModel() {
    private val currentQuery = MutableStateFlow("")
    private val currentTopicId = MutableStateFlow<Long?>(null)
    private val actionMessage = MutableStateFlow<String?>(null)
    private val searchRetries = MutableStateFlow(0)
    private val directionRefresh = MutableStateFlow(0)
    private val pendingWordOpen = MutableStateFlow<DictionaryWordOpen>(DictionaryWordOpen.Idle)

    val seedState = initializer.state
    val query = currentQuery.asStateFlow()
    val topicId = currentTopicId.asStateFlow()
    val message = actionMessage.asStateFlow()
    val wordOpen = pendingWordOpen.asStateFlow()
    val direction = directionRefresh.flatMapLatest {
        preferences.searchDirection.catch { actionMessage.value = "Search direction could not be loaded" }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SearchDirection.EN_TO_VI)
    val topics = repository.observeTopics()
        .catch { actionMessage.value = "Topics could not be loaded" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())
    val recentSearches = repository.observeRecentSearches()
        .catch { actionMessage.value = "Recent searches could not be loaded" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())
    val search = combine(query, direction, topicId, searchRetries) { text, selectedDirection, topic, _ ->
        SearchCriteria(text, selectedDirection, topic)
    }.flatMapLatest(::findWords)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), DictionarySearchState.Idle)

    init {
        viewModelScope.launch { initializer.ensureLoaded() }
    }

    fun retrySeed() {
        viewModelScope.launch { initializer.retry() }
    }

    fun setQuery(query: String) {
        currentQuery.value = query
    }

    fun setTopic(topicId: Long?) {
        currentTopicId.value = topicId
    }

    fun retrySearch() {
        searchRetries.update { it + 1 }
    }

    fun setDirection(direction: SearchDirection) {
        viewModelScope.launch {
            val saved = runAction("Search direction could not be saved") { preferences.setSearchDirection(direction) }
            if (saved) directionRefresh.update { it + 1 }
        }
    }

    fun openResult(
        result: DictionarySearchResult,
        from: DictionarySearchState.Results,
    ) = openDictionaryWord(result.wordId, from.direction, from.query, result.matchingMeaningIds)

    fun openRecent(item: SearchHistoryItem) =
        openDictionaryWord(item.wordId, direction.value, null, emptyList())

    fun completeWordOpen(request: DictionaryWordOpen.Ready) {
        pendingWordOpen.compareAndSet(request, DictionaryWordOpen.Idle)
    }

    fun clearHistory() {
        if (pendingWordOpen.value != DictionaryWordOpen.Idle) return
        viewModelScope.launch {
            runAction("Recent searches could not be cleared") { repository.clearSearchHistory() }
        }
    }

    fun wordDetail(wordId: Long): Flow<WordDetailState> =
        repository.getWordDetail(wordId)
            .map<WordDetail?, WordDetailState> { word ->
                if (word == null) WordDetailState.Unavailable else WordDetailState.Ready(word)
            }
            .catch { emit(WordDetailState.Failed) }

    private fun findWords(criteria: SearchCriteria): Flow<DictionarySearchState> {
        if (criteria.query.isBlank() && criteria.topicId == null) return flowOf(DictionarySearchState.Idle)
        return repository.search(criteria.query, criteria.direction, criteria.topicId)
            .map<List<DictionarySearchResult>, DictionarySearchState> {
                DictionarySearchState.Results(it, criteria.query, criteria.direction)
            }
            .onStart { emit(DictionarySearchState.Loading) }
            .catch { emit(DictionarySearchState.Failed) }
    }

    private fun openDictionaryWord(
        wordId: Long,
        direction: SearchDirection,
        query: String?,
        highlights: List<Long>,
    ) {
        if (!pendingWordOpen.compareAndSet(DictionaryWordOpen.Idle, DictionaryWordOpen.Saving)) return
        viewModelScope.launch {
            val saved = runAction("Recent search could not be saved") {
                repository.recordWordOpened(wordId, direction, query)
            }
            pendingWordOpen.value = if (saved) DictionaryWordOpen.Ready(wordId, highlights) else DictionaryWordOpen.Idle
        }
    }

    private suspend fun runAction(errorText: String, action: suspend () -> Unit): Boolean {
        actionMessage.value = null
        return try {
            action()
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            actionMessage.value = errorText
            false
        }
    }
}
