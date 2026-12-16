package com.group10.vocabulary.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun FlashcardContent(
    card: FlashcardItemSnapshot,
    currentIndex: Int,
    totalQuestions: Int,
    isRevealed: Boolean,
    isSubmitting: Boolean,
    submitError: String?,
    onReveal: () -> Unit,
    onGrade: (SelfAssessment) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Card ${currentIndex + 1} of $totalQuestions",
            style = MaterialTheme.typography.labelLarge,
        )

        Card(
            onClick = { if (!isRevealed && !isSubmitting) onReveal() },
            enabled = !isRevealed && !isSubmitting,
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = card.headword,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() },
                )
                if (card.ipa.isNotBlank()) {
                    Text(
                        text = card.ipa,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }

                if (!isRevealed) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tap card to reveal meaning",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    HorizontalDivider()
                    Text(
                        text = card.primaryGlossVi,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = card.partOfSpeech,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = card.exampleSentenceEn,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    card.exampleTranslationVi?.let { translation ->
                        Text(
                            text = translation,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        if (submitError != null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = submitError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = onRetry, enabled = !isSubmitting) {
                    Text("Retry")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = { onGrade(SelfAssessment.FORGOT) },
                enabled = isRevealed && !isSubmitting,
                modifier = Modifier.weight(1f),
            ) {
                Text("Forgot")
            }
            Button(
                onClick = { onGrade(SelfAssessment.REMEMBERED) },
                enabled = isRevealed && !isSubmitting,
                modifier = Modifier.weight(1f),
            ) {
                Text("Remembered")
            }
        }
    }
}
