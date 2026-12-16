package com.group10.vocabulary.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ListDetailUiState {
    data object Loading : ListDetailUiState
    data object NotFound : ListDetailUiState
    data class Ready(val detail: WordListDetail) : ListDetailUiState
}

class ListDetailViewModel(
    private val listId: Long,
    private val wordLists: WordListRepository,
) : ViewModel() {

    val uiState: StateFlow<ListDetailUiState> = wordLists.observeListDetail(listId)
        .map { detail ->
            if (detail == null) ListDetailUiState.NotFound else ListDetailUiState.Ready(detail)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ListDetailUiState.Loading,
        )

    private val _renameOpen = MutableStateFlow(false)
    val renameOpen: StateFlow<Boolean> = _renameOpen.asStateFlow()

    private val _renameDraft = MutableStateFlow("")
    val renameDraft: StateFlow<String> = _renameDraft.asStateFlow()

    private val _renameError = MutableStateFlow<String?>(null)
    val renameError: StateFlow<String?> = _renameError.asStateFlow()

    private val _deleteConfirmOpen = MutableStateFlow(false)
    val deleteConfirmOpen: StateFlow<Boolean> = _deleteConfirmOpen.asStateFlow()

    private val _noticeMessage = MutableStateFlow<String?>(null)
    val noticeMessage: StateFlow<String?> = _noticeMessage.asStateFlow()

    fun openRenameDialog(currentName: String) {
        _renameDraft.value = currentName
        _renameError.value = null
        _renameOpen.value = true
    }

    fun updateRenameDraft(name: String) {
        _renameDraft.value = name
        _renameError.value = null
    }

    fun dismissRenameDialog() {
        _renameOpen.value = false
        _renameError.value = null
    }

    fun submitRename() {
        viewModelScope.launch {
            wordLists.renameList(listId, _renameDraft.value)
                .onSuccess {
                    _renameOpen.value = false
                    _renameError.value = null
                }
                .onFailure { error ->
                    _renameError.value = error.message ?: "Could not rename list."
                }
        }
    }

    fun openDeleteDialog() {
        _deleteConfirmOpen.value = true
    }

    fun dismissDeleteDialog() {
        _deleteConfirmOpen.value = false
    }

    fun confirmDelete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            wordLists.deleteList(listId)
            _deleteConfirmOpen.value = false
            onDeleted()
        }
    }

    fun removeWord(wordId: Long) {
        viewModelScope.launch {
            wordLists.removeWordFromList(listId, wordId)
        }
    }

    fun showNotice(message: String) {
        _noticeMessage.value = message
    }

    fun clearNotice() {
        _noticeMessage.value = null
    }

    companion object {
        fun factory(listId: Long, wordLists: WordListRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ListDetailViewModel(listId, wordLists) as T
                }
            }
    }
}
