package com.group10.vocabulary.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.group10.vocabulary.ui.theme.BrutalBadge
import com.group10.vocabulary.ui.theme.BrutalButton
import com.group10.vocabulary.ui.theme.BrutalCard
import com.group10.vocabulary.ui.theme.BrutalPalette
import com.group10.vocabulary.ui.theme.BrutalWrapButton

@Composable
fun QuizContent(
    question: QuizQuestionSnapshot,
    currentIndex: Int,
    totalQuestions: Int,
    feedback: QuizFeedbackState?,
    isSubmitting: Boolean,
    submitError: String?,
    onSelectOption: (String) -> Unit,
    onProceed: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BrutalBadge(text = "Question ${currentIndex + 1} of $totalQuestions")

        BrutalCard(
            containerColor = BrutalPalette.Cream,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = question.headword,
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics { heading() },
                )
                if (question.ipa.isNotBlank()) {
                    Text(
                        text = question.ipa,
                        style = MaterialTheme.typography.bodyLarge,
                        color = BrutalPalette.InkMuted,
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            question.options.forEach { option ->
                val optionContainer = when {
                    feedback == null -> BrutalPalette.White
                    option == feedback.correctOptionText -> BrutalPalette.SuccessContainer
                    !feedback.isCorrect && option == feedback.selectedOptionText -> BrutalPalette.DangerContainer
                    else -> BrutalPalette.White
                }

                BrutalCard(
                    onClick = { onSelectOption(option) },
                    enabled = feedback == null && !isSubmitting,
                    containerColor = optionContainer,
                    disabledContainerColor = optionContainer,
                    disabledContentColor = BrutalPalette.Ink,
                    shadowOffset = 3.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                }
            }
        }

        if (feedback != null) {
            val bannerColor = if (feedback.isCorrect) {
                BrutalPalette.SuccessContainer
            } else {
                BrutalPalette.DangerContainer
            }
            BrutalCard(
                containerColor = bannerColor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (feedback.isCorrect) "Correct" else "Incorrect",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Correct meaning: ${feedback.correctOptionText}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            BrutalButton(
                onClick = onProceed,
                containerColor = BrutalPalette.Orange,
                contentColor = BrutalPalette.Ink,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (feedback.isLastQuestion) "See Results" else "Next")
            }
        }

        if (submitError != null) {
            BrutalCard(containerColor = BrutalPalette.DangerContainer) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = submitError,
                        color = BrutalPalette.Danger,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    BrutalWrapButton(
                        onClick = onRetry,
                        enabled = !isSubmitting,
                        containerColor = BrutalPalette.White,
                        contentColor = BrutalPalette.Ink,
                        shadowOffset = 2.dp,
                    ) {
                        Text("Retry")
                    }
                }
            }
        }
    }
}
