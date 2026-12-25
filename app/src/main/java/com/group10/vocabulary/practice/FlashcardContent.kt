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
import androidx.compose.material3.HorizontalDivider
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
        BrutalBadge(text = "Card ${currentIndex + 1} of $totalQuestions")

        BrutalCard(
            onClick = { if (!isRevealed && !isSubmitting) onReveal() },
            enabled = !isRevealed && !isSubmitting,
            containerColor = if (isRevealed) BrutalPalette.Cream else BrutalPalette.White,
            disabledContainerColor = BrutalPalette.Cream,
            disabledContentColor = BrutalPalette.Ink,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = card.headword,
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics { heading() },
                )
                if (card.ipa.isNotBlank()) {
                    Text(
                        text = card.ipa,
                        style = MaterialTheme.typography.bodyLarge,
                        color = BrutalPalette.InkMuted,
                    )
                }

                if (!isRevealed) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tap card to reveal meaning",
                        style = MaterialTheme.typography.titleSmall,
                        color = BrutalPalette.Indigo,
                    )
                } else {
                    HorizontalDivider(thickness = 1.5.dp, color = BrutalPalette.Ink)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = card.primaryGlossVi,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        BrutalBadge(text = card.partOfSpeech)
                    }
                    Text(
                        text = card.exampleSentenceEn,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    card.exampleTranslationVi?.let { translation ->
                        Text(
                            text = translation,
                            style = MaterialTheme.typography.bodySmall,
                            color = BrutalPalette.InkMuted,
                        )
                    }
                }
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BrutalButton(
                onClick = { onGrade(SelfAssessment.FORGOT) },
                enabled = isRevealed && !isSubmitting,
                containerColor = BrutalPalette.Indigo,
                contentColor = BrutalPalette.White,
                modifier = Modifier.weight(1f),
            ) {
                Text("Forgot")
            }
            BrutalButton(
                onClick = { onGrade(SelfAssessment.REMEMBERED) },
                enabled = isRevealed && !isSubmitting,
                containerColor = BrutalPalette.Orange,
                contentColor = BrutalPalette.Ink,
                modifier = Modifier.weight(1f),
            ) {
                Text("Remembered")
            }
        }
    }
}
