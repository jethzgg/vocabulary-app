package com.group10.vocabulary.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QuizFeedbackState(
    val selectedOptionText: String,
    val correctOptionText: String,
    val isCorrect: Boolean,
    val isLastQuestion: Boolean,
)

sealed interface PracticeSessionUiState {
    data object Idle : PracticeSessionUiState
    data object Loading : PracticeSessionUiState
    data class LaunchError(val message: String) : PracticeSessionUiState
    data class Active(
        val session: ActivePracticeSession,
        val currentIndex: Int = 0,
        val isCardRevealed: Boolean = false,
        val quizFeedback: QuizFeedbackState? = null,
        val isSubmitting: Boolean = false,
        val submitError: String? = null,
        val pendingRetryAnswer: PracticeAnswer? = null,
        val showExitConfirmation: Boolean = false,
        val isFinalAnswerCommitted: Boolean = false,
        val correctAnswers: Int = 0,
        val scorePercentage: Int = 0,
    ) : PracticeSessionUiState {
        val currentItem: PracticeItemSnapshot get() = session.items[currentIndex]
        val totalQuestions: Int get() = session.items.size
        val isLastItem: Boolean get() = currentIndex == session.items.lastIndex
    }

    data class Summary(
        val practiceType: PracticeType,
        val listNameSnapshot: String?,
        val correctAnswers: Int,
        val totalQuestions: Int,
        val scorePercentage: Int,
    ) : PracticeSessionUiState

    data object Exited : PracticeSessionUiState
}

private sealed interface LaunchRequest {
    data class Flashcards(val listId: Long) : LaunchRequest
    data class Quiz(val listId: Long, val random: Random) : LaunchRequest
    data class DailyReview(val orderedDueWordIds: List<Long>) : LaunchRequest
}

class PracticeSessionViewModel(
    private val gateway: PracticeSessionGateway,
    private val scopeOverride: CoroutineScope? = null,
) : ViewModel() {
    private val workScope: CoroutineScope get() = scopeOverride ?: viewModelScope
    private val _uiState = MutableStateFlow<PracticeSessionUiState>(PracticeSessionUiState.Idle)
    val uiState: StateFlow<PracticeSessionUiState> = _uiState.asStateFlow()

    private var lastLaunchRequest: LaunchRequest? = null
    private var isExiting: Boolean = false

    fun startFlashcards(listId: Long) {
        val request = LaunchRequest.Flashcards(listId)
        lastLaunchRequest = request
        launchSession(request)
    }

    fun startQuiz(listId: Long, random: Random = Random.Default) {
        val request = LaunchRequest.Quiz(listId, random)
        lastLaunchRequest = request
        launchSession(request)
    }

    fun startDailyReview(orderedDueWordIds: List<Long>) {
        val request = LaunchRequest.DailyReview(orderedDueWordIds.toList())
        lastLaunchRequest = request
        launchSession(request)
    }

    fun attachPrestartedQuiz(session: ActivePracticeSession) {
        if (_uiState.value !is PracticeSessionUiState.Idle) return
        isExiting = false
        lastLaunchRequest = session.listId?.let { LaunchRequest.Quiz(it, Random.Default) }
        _uiState.value = PracticeSessionUiState.Active(session)
    }

    fun attachPrestartedDailyReview(session: ActivePracticeSession) {
        if (_uiState.value !is PracticeSessionUiState.Idle) return
        isExiting = false
        lastLaunchRequest = LaunchRequest.DailyReview(session.items.map { it.wordId })
        _uiState.value = PracticeSessionUiState.Active(session)
    }

    fun practiceAgain() {
        val request = lastLaunchRequest ?: return
        val nextRequest = when (request) {
            is LaunchRequest.Flashcards -> request
            is LaunchRequest.Quiz -> LaunchRequest.Quiz(request.listId, Random.Default)
            is LaunchRequest.DailyReview -> request
        }
        launchSession(nextRequest)
    }

    fun revealCard() {
        _uiState.update { state ->
            if (state !is PracticeSessionUiState.Active) return@update state
            if (state.currentItem !is PracticeItemSnapshot.Flashcard) return@update state
            if (state.isSubmitting || state.isCardRevealed) return@update state
            state.copy(isCardRevealed = true)
        }
    }

    fun gradeCard(assessment: SelfAssessment) {
        val current = _uiState.value as? PracticeSessionUiState.Active ?: return
        if (current.currentItem !is PracticeItemSnapshot.Flashcard) return
        if (!current.isCardRevealed || current.isSubmitting) return
        submitAnswer(current, PracticeAnswer.FlashcardGrade(assessment))
    }

    fun selectQuizOption(optionText: String) {
        val current = _uiState.value as? PracticeSessionUiState.Active ?: return
        val quizItem = current.currentItem as? PracticeItemSnapshot.Quiz ?: return
        if (current.isSubmitting || current.quizFeedback != null) return
        if (optionText !in quizItem.question.options) return

        val isCorrect = QuizOptionNormalizer.areEquivalent(optionText, quizItem.question.correctOptionText)
        val answer = PracticeAnswer.QuizChoice(
            selectedOptionText = optionText,
            correctOptionText = quizItem.question.correctOptionText,
            isCorrect = isCorrect,
        )
        submitAnswer(current, answer)
    }

    fun proceedFromQuizFeedback() {
        _uiState.update { state ->
            if (state !is PracticeSessionUiState.Active) return@update state
            val feedback = state.quizFeedback ?: return@update state
            if (feedback.isLastQuestion || state.isLastItem) {
                PracticeSessionUiState.Summary(
                    practiceType = state.session.practiceType,
                    listNameSnapshot = state.session.listNameSnapshot,
                    correctAnswers = state.correctAnswers,
                    totalQuestions = state.totalQuestions,
                    scorePercentage = state.scorePercentage,
                )
            } else {
                state.copy(
                    currentIndex = state.currentIndex + 1,
                    quizFeedback = null,
                    submitError = null,
                    pendingRetryAnswer = null,
                )
            }
        }
    }

    fun retryLastAnswer() {
        val current = _uiState.value as? PracticeSessionUiState.Active ?: return
        val retryAnswer = current.pendingRetryAnswer ?: return
        if (current.submitError == null || current.isSubmitting) return
        submitAnswer(current, retryAnswer)
    }

    fun requestExit() {
        val current = _uiState.value
        if (current !is PracticeSessionUiState.Active) {
            _uiState.value = PracticeSessionUiState.Exited
            return
        }
        if (current.isFinalAnswerCommitted) {
            _uiState.value = PracticeSessionUiState.Exited
            return
        }
        _uiState.update { state ->
            if (state is PracticeSessionUiState.Active && !state.isFinalAnswerCommitted) {
                state.copy(showExitConfirmation = true)
            } else {
                state
            }
        }
    }

    fun dismissExitConfirmation() {
        _uiState.update { state ->
            if (state is PracticeSessionUiState.Active) {
                state.copy(showExitConfirmation = false)
            } else {
                state
            }
        }
    }

    fun confirmExit() {
        val current = _uiState.value
        if (current !is PracticeSessionUiState.Active) {
            _uiState.value = PracticeSessionUiState.Exited
            return
        }
        if (current.isFinalAnswerCommitted) {
            _uiState.value = PracticeSessionUiState.Exited
            return
        }
        if (isExiting) return
        isExiting = true
        val sessionId = current.session.sessionId
        _uiState.update { state ->
            if (state is PracticeSessionUiState.Active) state.copy(showExitConfirmation = false) else state
        }
        workScope.launch {
            try {
                gateway.abandonSession(sessionId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Best-effort cleanup; leaving finished_at null keeps the session abandoned.
            } finally {
                isExiting = false
                _uiState.value = PracticeSessionUiState.Exited
            }
        }
    }

    private fun launchSession(request: LaunchRequest) {
        isExiting = false
        _uiState.value = PracticeSessionUiState.Loading
        workScope.launch {
            try {
                when (request) {
                    is LaunchRequest.Flashcards -> handleSessionResult(gateway.startFlashcardSession(request.listId))
                    is LaunchRequest.DailyReview -> handleSessionResult(
                        gateway.startDailyReviewSession(request.orderedDueWordIds),
                    )
                    is LaunchRequest.Quiz -> {
                        when (val result = gateway.startQuizSession(request.listId, request.random)) {
                            is StartQuizResult.Started -> _uiState.value = PracticeSessionUiState.Active(result.session)
                            StartQuizResult.EmptyList -> {
                                _uiState.value = PracticeSessionUiState.LaunchError(
                                    "Add at least one word to start a quiz",
                                )
                            }
                            StartQuizResult.InsufficientDistinctMeanings -> {
                                _uiState.value = PracticeSessionUiState.LaunchError(INSUFFICIENT_QUIZ_MEANINGS_MESSAGE)
                            }
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.value = PracticeSessionUiState.LaunchError(
                    error.message ?: "Practice session could not be started",
                )
            }
        }
    }

    private fun handleSessionResult(result: Result<ActivePracticeSession>) {
        result.fold(
            onSuccess = { session -> _uiState.value = PracticeSessionUiState.Active(session) },
            onFailure = { error ->
                _uiState.value = PracticeSessionUiState.LaunchError(
                    error.message ?: "Practice session could not be started",
                )
            },
        )
    }

    private fun submitAnswer(snapshot: PracticeSessionUiState.Active, answer: PracticeAnswer) {
        val sessionId = snapshot.session.sessionId
        val wordId = snapshot.currentItem.wordId
        _uiState.update { state ->
            if (state !is PracticeSessionUiState.Active ||
                state.session.sessionId != sessionId ||
                state.currentItem.wordId != wordId ||
                state.isSubmitting
            ) {
                return@update state
            }
            state.copy(isSubmitting = true, submitError = null)
        }

        workScope.launch {
            val result = try {
                gateway.recordAnswer(sessionId, wordId, answer)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }

            _uiState.update { latest ->
                if (latest !is PracticeSessionUiState.Active ||
                    latest.session.sessionId != sessionId ||
                    latest.currentItem.wordId != wordId
                ) {
                    return@update latest
                }

                result.fold(
                    onSuccess = { committed ->
                        applyCommittedAnswer(latest, answer, committed)
                    },
                    onFailure = { error ->
                        latest.copy(
                            isSubmitting = false,
                            submitError = error.message ?: "Could not save your answer. Please retry.",
                            pendingRetryAnswer = answer,
                        )
                    },
                )
            }
        }
    }

    private fun applyCommittedAnswer(
        state: PracticeSessionUiState.Active,
        answer: PracticeAnswer,
        committed: RecordAnswerResult,
    ): PracticeSessionUiState {
        val isLast = committed.isSessionFinished || state.isLastItem
        return when (answer) {
            is PracticeAnswer.FlashcardGrade -> {
                if (isLast) {
                    PracticeSessionUiState.Summary(
                        practiceType = state.session.practiceType,
                        listNameSnapshot = state.session.listNameSnapshot,
                        correctAnswers = committed.correctAnswers,
                        totalQuestions = committed.totalQuestions,
                        scorePercentage = committed.scorePercentage,
                    )
                } else {
                    state.copy(
                        currentIndex = state.currentIndex + 1,
                        isCardRevealed = false,
                        isSubmitting = false,
                        submitError = null,
                        pendingRetryAnswer = null,
                        correctAnswers = committed.correctAnswers,
                        scorePercentage = committed.scorePercentage,
                    )
                }
            }

            is PracticeAnswer.QuizChoice -> {
                state.copy(
                    quizFeedback = QuizFeedbackState(
                        selectedOptionText = committed.selectedOptionText ?: answer.selectedOptionText,
                        correctOptionText = committed.correctOptionText ?: answer.correctOptionText,
                        isCorrect = committed.isCorrect,
                        isLastQuestion = isLast,
                    ),
                    isSubmitting = false,
                    submitError = null,
                    pendingRetryAnswer = null,
                    isFinalAnswerCommitted = isLast,
                    correctAnswers = committed.correctAnswers,
                    scorePercentage = committed.scorePercentage,
                )
            }
        }
    }

    companion object {
        fun factory(gateway: PracticeSessionGateway): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PracticeSessionViewModel(gateway) as T
                }
            }
    }
}
