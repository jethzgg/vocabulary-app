package com.group10.vocabulary.dictionary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.group10.vocabulary.ui.theme.BrutalBackButton
import com.group10.vocabulary.ui.theme.BrutalBadge
import com.group10.vocabulary.ui.theme.BrutalCard
import com.group10.vocabulary.ui.theme.BrutalPalette
import com.group10.vocabulary.ui.theme.BrutalWrapButton

@Composable
fun WordDetailScreen(
    state: WordDetailState,
    highlightMeaningIds: Set<Long>,
    navigateBack: () -> Unit,
    onSaveToList: ((Long) -> Unit)? = null,
    leitnerBox: Int? = null,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BrutalBackButton(onClick = navigateBack)
            Text("Word Detail", style = MaterialTheme.typography.titleLarge)
        }
        when (state) {
            WordDetailState.Loading -> CircularProgressIndicator(
                color = BrutalPalette.Ink,
                modifier = Modifier.padding(20.dp),
            )
            WordDetailState.Unavailable -> Text("Word not found", modifier = Modifier.padding(20.dp))
            WordDetailState.Failed -> Text(
                "Word details could not be loaded",
                modifier = Modifier.padding(20.dp),
                color = BrutalPalette.Danger,
            )
            is WordDetailState.Ready -> WordContent(state.word, highlightMeaningIds, onSaveToList, leitnerBox)
        }
    }
}

@Composable
private fun WordContent(
    word: WordDetail,
    highlights: Set<Long>,
    onSaveToList: ((Long) -> Unit)?,
    leitnerBox: Int?,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            BrutalCard(
                containerColor = BrutalPalette.Cream,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            word.headword,
                            style = MaterialTheme.typography.headlineLarge,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        leitnerBox?.let {
                            BrutalBadge(text = "Box $it", containerColor = BrutalPalette.White)
                        }
                    }
                    Text(word.ipa, style = MaterialTheme.typography.bodyLarge, color = BrutalPalette.InkMuted)
                    BrutalWrapButton(
                        onClick = { onSaveToList?.invoke(word.wordId) },
                        enabled = onSaveToList != null,
                        containerColor = BrutalPalette.Orange,
                        contentColor = BrutalPalette.Ink,
                    ) {
                        Text("Save to list")
                    }
                }
            }
        }
        itemsIndexed(word.meanings, key = { _, m -> m.id }) { index, meaning ->
            val highlighted = meaning.id in highlights
            val cardColor = if (highlighted) {
                BrutalPalette.Sky
            } else {
                BrutalPalette.pastelForIndex(index + 1)
            }
            MeaningCard(meaning = meaning, containerColor = cardColor)
        }
    }
}

@Composable
private fun MeaningCard(meaning: WordMeaning, containerColor: Color) {
    BrutalCard(
        containerColor = containerColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = meaning.glossVi,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                BrutalBadge(text = meaning.partOfSpeech)
            }
            if (meaning.topics.isNotEmpty()) {
                Text(
                    text = meaning.topics.joinToString(" · ") { it.name },
                    style = MaterialTheme.typography.labelMedium,
                    color = BrutalPalette.InkMuted,
                )
            }
            meaning.examples.forEach { example ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(example.sentenceEn, style = MaterialTheme.typography.bodyMedium)
                    example.translationVi?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = BrutalPalette.InkMuted)
                    }
                }
            }
        }
    }
}
