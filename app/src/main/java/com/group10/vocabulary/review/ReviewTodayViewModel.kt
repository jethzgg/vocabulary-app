package com.group10.vocabulary.review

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

sealed interface ReviewTodayUiState {
    data object Loading : ReviewTodayUiState
    data class Ready(val summary: DueReviewSummary) : ReviewTodayUiState
}

class ReviewTodayViewModel(
    private val reviewRepository: ReviewRepository,
) : ViewModel() {

    val uiState: StateFlow<ReviewTodayUiState> = reviewRepository.observeDueSummary()
        .map<DueReviewSummary, ReviewTodayUiState> { ReviewTodayUiState.Ready(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ReviewTodayUiState.Loading,
        )

    private val _noticeMessage = MutableStateFlow<String?>(null)
    val noticeMessage: StateFlow<String?> = _noticeMessage.asStateFlow()

    fun startDailyReview(onLaunch: ((List<Long>) -> Unit)?) {
        viewModelScope.launch {
            val dueWordIds = reviewRepository.snapshotDueWordIds()
            if (dueWordIds.isEmpty()) {
                _noticeMessage.value = null
                return@launch
            }
            if (onLaunch != null) {
                _noticeMessage.value = null
                onLaunch(dueWordIds)
            } else {
                _noticeMessage.value = "Daily Review session will open once Practice is connected (${dueWordIds.size} due)."
            }
        }
    }

    fun clearNotice() {
        _noticeMessage.value = null
    }

    companion object {
        fun factory(reviewRepository: ReviewRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ReviewTodayViewModel(reviewRepository) as T
                }
            }
    }
}
