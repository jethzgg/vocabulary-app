package com.group10.vocabulary.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface MyListsDialogState {
    data object Hidden : MyListsDialogState

    data class Create(
        val draftName: String = "",
        val errorMessage: String? = null,
    ) : MyListsDialogState

    data class Rename(
        val listId: Long,
        val originalName: String,
        val draftName: String,
        val errorMessage: String? = null,
    ) : MyListsDialogState

    data class ConfirmDelete(
        val listId: Long,
        val listName: String,
        val wordCount: Int,
    ) : MyListsDialogState
}

class MyListsViewModel(
    private val wordLists: WordListRepository,
) : ViewModel() {

    val lists: StateFlow<List<WordListSummary>> = wordLists.observeLists()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val _dialogState = MutableStateFlow<MyListsDialogState>(MyListsDialogState.Hidden)
    val dialogState: StateFlow<MyListsDialogState> = _dialogState.asStateFlow()

    fun openCreateDialog() {
        _dialogState.value = MyListsDialogState.Create()
    }

    fun openRenameDialog(list: WordListSummary) {
        _dialogState.value = MyListsDialogState.Rename(
            listId = list.id,
            originalName = list.name,
            draftName = list.name,
        )
    }

    fun openDeleteDialog(list: WordListSummary) {
        _dialogState.value = MyListsDialogState.ConfirmDelete(
            listId = list.id,
            listName = list.name,
            wordCount = list.wordCount,
        )
    }

    fun dismissDialog() {
        _dialogState.value = MyListsDialogState.Hidden
    }

    fun updateDraftName(name: String) {
        _dialogState.update { current ->
            when (current) {
                is MyListsDialogState.Create -> current.copy(draftName = name, errorMessage = null)
                is MyListsDialogState.Rename -> current.copy(draftName = name, errorMessage = null)
                else -> current
            }
        }
    }

    fun submitCreateList() {
        val current = _dialogState.value as? MyListsDialogState.Create ?: return
        viewModelScope.launch {
            wordLists.createList(current.draftName)
                .onSuccess { _dialogState.value = MyListsDialogState.Hidden }
                .onFailure { error ->
                    _dialogState.value = current.copy(
                        errorMessage = error.message ?: "Could not create list.",
                    )
                }
        }
    }

    fun submitRenameList() {
        val current = _dialogState.value as? MyListsDialogState.Rename ?: return
        viewModelScope.launch {
            wordLists.renameList(current.listId, current.draftName)
                .onSuccess { _dialogState.value = MyListsDialogState.Hidden }
                .onFailure { error ->
                    _dialogState.value = current.copy(
                        errorMessage = error.message ?: "Could not rename list.",
                    )
                }
        }
    }

    fun confirmDeleteList() {
        val current = _dialogState.value as? MyListsDialogState.ConfirmDelete ?: return
        viewModelScope.launch {
            wordLists.deleteList(current.listId)
            _dialogState.value = MyListsDialogState.Hidden
        }
    }

    companion object {
        fun factory(wordLists: WordListRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MyListsViewModel(wordLists) as T
                }
            }
    }
}
