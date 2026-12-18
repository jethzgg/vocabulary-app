package com.group10.vocabulary.practice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.group10.vocabulary.ui.theme.BrutalButton
import com.group10.vocabulary.ui.theme.BrutalCard
import com.group10.vocabulary.ui.theme.BrutalCardShape
import com.group10.vocabulary.ui.theme.BrutalPalette
import com.group10.vocabulary.ui.theme.BrutalWrapButton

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
                    CircularProgressIndicator(color = BrutalPalette.Ink)
                    Text("Preparing practice session", style = MaterialTheme.typography.titleMedium)
                }
            }

            is PracticeSessionUiState.LaunchError -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                ) {
                    BrutalCard(containerColor = BrutalPalette.DangerContainer) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.titleMedium,
                                color = BrutalPalette.Danger,
                            )
                            BrutalWrapButton(onClick = onReturnToOrigin) {
                                Text("Back")
                            }
                        }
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
                        containerColor = BrutalPalette.White,
                        shape = BrutalCardShape,
                        title = { Text("Exit practice session?", style = MaterialTheme.typography.titleLarge) },
                        text = {
                            Text(
                                "Your committed answers are saved, and unfinished items will not be completed.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BrutalPalette.InkMuted,
                            )
                        },
                        confirmButton = {
                            BrutalWrapButton(
                                onClick = onConfirmExit,
                                containerColor = BrutalPalette.Orange,
                                contentColor = BrutalPalette.Ink,
                                shadowOffset = 2.dp,
                            ) {
                                Text("Exit")
                            }
                        },
                        dismissButton = {
                            BrutalWrapButton(
                                onClick = onDismissExit,
                                containerColor = BrutalPalette.Indigo,
                                contentColor = BrutalPalette.White,
                                shadowOffset = 2.dp,
                            ) {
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
            .padding(horizontal = 20.dp, vertical = 14.dp),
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
                    color = BrutalPalette.InkMuted,
                )
            }
        }
        BrutalWrapButton(
            onClick = onExitClick,
            containerColor = BrutalPalette.White,
            contentColor = BrutalPalette.Ink,
            shadowOffset = 2.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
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
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BrutalCard(
            containerColor = BrutalPalette.Cream,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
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
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.practiceType != PracticeType.DAILY_REVIEW) {
                BrutalButton(
                    onClick = onPracticeAgain,
                    containerColor = BrutalPalette.Indigo,
                    contentColor = BrutalPalette.White,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Practice again")
                }
            }
            BrutalButton(
                onClick = onReturnToOrigin,
                containerColor = BrutalPalette.Orange,
                contentColor = BrutalPalette.Ink,
                modifier = Modifier.weight(1f),
            ) {
                Text(returnLabel)
            }
        }
    }
}
