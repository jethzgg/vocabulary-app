package com.group10.vocabulary.practice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun PracticeSessionScreen(
    viewModel: PracticeSessionViewModel,
    onReturnToOrigin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state) {
        if (state is PracticeSessionUiState.Exited) {
            onReturnToOrigin()
        }
    }

    PracticeSessionScreen(
        state = state,
        onRevealCard = viewModel::revealCard,
        onGradeCard = viewModel::gradeCard,
        onSelectQuizOption = viewModel::selectQuizOption,
        onProceedFromQuizFeedback = viewModel::proceedFromQuizFeedback,
        onRetryAnswer = viewModel::retryLastAnswer,
        onRequestExit = viewModel::requestExit,
        onDismissExit = viewModel::dismissExitConfirmation,
        onConfirmExit = viewModel::confirmExit,
        onPracticeAgain = viewModel::practiceAgain,
        onReturnToOrigin = onReturnToOrigin,
        modifier = modifier,
    )
}

@Composable
fun PracticeSessionScreen(
    state: PracticeSessionUiState,
    onRevealCard: () -> Unit,
    onGradeCard: (SelfAssessment) -> Unit,
    onSelectQuizOption: (String) -> Unit,
    onProceedFromQuizFeedback: () -> Unit,
    onRetryAnswer: () -> Unit,
    onRequestExit: () -> Unit,
    onDismissExit: () -> Unit,
    onConfirmExit: () -> Unit,
    onPracticeAgain: () -> Unit,
    onReturnToOrigin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state is PracticeSessionUiState.Active) {
        BackHandler(onBack = onRequestExit)
    }

    Column(modifier = modifier.fillMaxSize()) {
        when (state) {
            PracticeSessionUiState.Idle,
            PracticeSessionUiState.Loading,
            -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator()
                    Text("Preparing practice session")
                }
            }

            is PracticeSessionUiState.LaunchError -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(onClick = onReturnToOrigin) {
                        Text("Back")
                    }
                }
            }

            is PracticeSessionUiState.Active -> {
                PracticeTopBar(
                    practiceType = state.session.practiceType,
                    listNameSnapshot = state.session.listNameSnapshot,
                    onExitClick = onRequestExit,
                )
                when (val item = state.currentItem) {
                    is PracticeItemSnapshot.Flashcard -> {
                        FlashcardContent(
                            card = item.card,
                            currentIndex = state.currentIndex,
                            totalQuestions = state.totalQuestions,
                            isRevealed = state.isCardRevealed,
                            isSubmitting = state.isSubmitting,
                            submitError = state.submitError,
                            onReveal = onRevealCard,
                            onGrade = onGradeCard,
                            onRetry = onRetryAnswer,
                        )
                    }

                    is PracticeItemSnapshot.Quiz -> {
                        QuizContent(
                            question = item.question,
                            currentIndex = state.currentIndex,
                            totalQuestions = state.totalQuestions,
                            feedback = state.quizFeedback,
                            isSubmitting = state.isSubmitting,
                            submitError = state.submitError,
                            onSelectOption = onSelectQuizOption,
                            onProceed = onProceedFromQuizFeedback,
                            onRetry = onRetryAnswer,
                        )
                    }
                }

                if (state.showExitConfirmation) {
                    AlertDialog(
                        onDismissRequest = onDismissExit,
                        title = { Text("Exit practice session?") },
                        text = {
                            Text("Your committed answers are saved, and unfinished items will not be completed.")
                        },
                        confirmButton = {
                            Button(onClick = onConfirmExit) {
                                Text("Exit")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = onDismissExit) {
                                Text("Continue")
                            }
                        },
                    )
                }
            }

            is PracticeSessionUiState.Summary -> {
                PracticeTopBar(
                    practiceType = state.practiceType,
                    listNameSnapshot = state.listNameSnapshot,
                    onExitClick = onReturnToOrigin,
                )
                SessionSummaryContent(
                    state = state,
                    onPracticeAgain = onPracticeAgain,
                    onReturnToOrigin = onReturnToOrigin,
                )
            }

            PracticeSessionUiState.Exited -> Unit
        }
    }
}

@Composable
private fun PracticeTopBar(
    practiceType: PracticeType,
    listNameSnapshot: String?,
    onExitClick: () -> Unit,
) {
    val title = when (practiceType) {
        PracticeType.FLASHCARD -> "Flashcards"
        PracticeType.QUIZ -> "Quick Quiz"
        PracticeType.DAILY_REVIEW -> "Daily Review"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            listNameSnapshot?.let { listName ->
                Text(
                    text = listName,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        TextButton(onClick = onExitClick) {
            Text("Exit")
        }
    }
}

@Composable
fun SessionSummaryContent(
    state: PracticeSessionUiState.Summary,
    onPracticeAgain: () -> Unit,
    onReturnToOrigin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val headline = when (state.practiceType) {
        PracticeType.FLASHCARD,
        PracticeType.DAILY_REVIEW,
        -> "${state.correctAnswers} / ${state.totalQuestions} remembered"

        PracticeType.QUIZ -> {
            val prefix = state.listNameSnapshot ?: "Quick Quiz"
            "$prefix — ${state.correctAnswers} / ${state.totalQuestions} (${state.scorePercentage}%)"
        }
    }
    val returnLabel = when (state.practiceType) {
        PracticeType.DAILY_REVIEW -> "Back to Review Today"
        PracticeType.FLASHCARD,
        PracticeType.QUIZ,
        -> "Back to list"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Session Summary",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = headline,
            style = MaterialTheme.typography.titleLarge,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.practiceType != PracticeType.DAILY_REVIEW) {
                OutlinedButton(
                    onClick = onPracticeAgain,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Practice again")
                }
            }
            Button(
                onClick = onReturnToOrigin,
                modifier = Modifier.weight(1f),
            ) {
                Text(returnLabel)
            }
        }
    }
}
