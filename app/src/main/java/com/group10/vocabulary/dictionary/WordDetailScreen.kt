package com.group10.vocabulary.dictionary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun WordDetailScreen(
    state: WordDetailState,
    highlightMeaningIds: Set<Long>,
    navigateBack: () -> Unit,
    onSaveToList: ((Long) -> Unit)? = null,
    leitnerBox: Int? = null,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = navigateBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Word Detail", style = MaterialTheme.typography.titleLarge)
        }
        when (state) {
            WordDetailState.Loading -> CircularProgressIndicator(Modifier.padding(20.dp))
            WordDetailState.Unavailable -> Text("Word not found", modifier = Modifier.padding(20.dp))
            WordDetailState.Failed -> Text(
                "Word details could not be loaded",
                modifier = Modifier.padding(20.dp),
                color = MaterialTheme.colorScheme.error,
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
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    word.headword,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() },
                )
                Text(word.ipa, style = MaterialTheme.typography.bodyLarge)
                leitnerBox?.let { Text("Box $it", style = MaterialTheme.typography.labelLarge) }
                Button(onClick = { onSaveToList?.invoke(word.wordId) }, enabled = onSaveToList != null) {
                    Text("Save to list")
                }
            }
        }
        items(word.meanings, key = { it.id }) { meaning ->
            MeaningCard(meaning, meaning.id in highlights)
        }
    }
}

@Composable
private fun MeaningCard(meaning: WordMeaning, highlighted: Boolean) {
    val colors = if (highlighted) {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    } else {
        CardDefaults.cardColors()
    }
    Card(modifier = Modifier.fillMaxWidth(), colors = colors) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(meaning.glossVi, style = MaterialTheme.typography.titleMedium)
            Text(meaning.partOfSpeech, style = MaterialTheme.typography.labelLarge)
            if (meaning.topics.isNotEmpty()) {
                Text(meaning.topics.joinToString(" · ") { it.name }, style = MaterialTheme.typography.labelMedium)
            }
            meaning.examples.forEach { example ->
                Column {
                    Text(example.sentenceEn, style = MaterialTheme.typography.bodyMedium)
                    example.translationVi?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}
