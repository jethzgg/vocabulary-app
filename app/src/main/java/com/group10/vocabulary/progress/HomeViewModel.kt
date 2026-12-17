package com.group10.vocabulary.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Ready(val progress: HomeProgressState) : HomeUiState
}

class HomeViewModel(
    progressRepository: ProgressRepository,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = progressRepository.observeHomeProgress()
        .map<HomeProgressState, HomeUiState> { HomeUiState.Ready(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState.Loading,
        )

    companion object {
        fun factory(progressRepository: ProgressRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HomeViewModel(progressRepository) as T
                }
            }
    }
}
