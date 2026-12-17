package com.group10.vocabulary.dictionary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.group10.vocabulary.ui.theme.BrutalBadge
import com.group10.vocabulary.ui.theme.BrutalCard
import com.group10.vocabulary.ui.theme.BrutalFilterChip
import com.group10.vocabulary.ui.theme.BrutalIconBox
import com.group10.vocabulary.ui.theme.BrutalPalette
import com.group10.vocabulary.ui.theme.BrutalTextField
import com.group10.vocabulary.ui.theme.BrutalWrapButton

@Composable
fun DictionaryScreen(viewModel: DictionaryViewModel) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val direction by viewModel.direction.collectAsStateWithLifecycle()
    val topicId by viewModel.topicId.collectAsStateWithLifecycle()
    val topics by viewModel.topics.collectAsStateWithLifecycle()
    val recent by viewModel.recentSearches.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    val wordOpen by viewModel.wordOpen.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
    ) {
        item {
            SearchControls(
                query = query,
                onQueryChange = viewModel::setQuery,
                direction = direction,
                onDirectionChange = viewModel::setDirection,
                topics = topics,
                topicId = topicId,
                onTopicChange = viewModel::setTopic,
            )
        }
        if (wordOpen == DictionaryWordOpen.Saving) {
            item { Text("Saving recent search…", style = MaterialTheme.typography.bodyMedium) }
        }
        when (val state = search) {
            DictionarySearchState.Idle -> {
                item { HistoryHeader(recent.isNotEmpty() && wordOpen == DictionaryWordOpen.Idle, viewModel::clearHistory) }
                if (recent.isEmpty()) {
                    item {
                        BrutalCard(containerColor = BrutalPalette.White) {
                            Text(
                                text = "No recent searches yet",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BrutalPalette.InkMuted,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }
                itemsIndexed(recent, key = { _, item -> item.id }) { index, history ->
                    HistoryRow(
                        item = history,
                        containerColor = BrutalPalette.pastelForIndex(index),
                    ) {
                        focus.clearFocus()
                        viewModel.openRecent(history)
                    }
                }
            }
            DictionarySearchState.Loading -> item { CircularProgressIndicator(color = BrutalPalette.Ink) }
            DictionarySearchState.Failed -> item {
                BrutalCard(containerColor = BrutalPalette.Blush) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Search could not be completed", color = BrutalPalette.Danger, style = MaterialTheme.typography.titleSmall)
                        BrutalWrapButton(onClick = viewModel::retrySearch) { Text("Retry") }
                    }
                }
            }
            is DictionarySearchState.Results -> {
                if (state.words.isEmpty()) {
                    item {
                        EmptyResults(
                            clear = { viewModel.setQuery("") },
                            switch = { viewModel.setDirection(direction.opposite()) },
                        )
                    }
                }
                itemsIndexed(state.words, key = { _, word -> word.wordId }) { index, word ->
                    SearchResultRow(
                        word = word,
                        containerColor = BrutalPalette.pastelForIndex(index),
                    ) {
                        focus.clearFocus()
                        viewModel.openResult(word, state)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchControls(
    query: String,
    onQueryChange: (String) -> Unit,
    direction: SearchDirection,
    onDirectionChange: (SearchDirection) -> Unit,
    topics: List<TopicItem>,
    topicId: Long?,
    onTopicChange: (Long?) -> Unit,
) {
    val focus = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Dictionary",
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.semantics { heading() },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SearchDirection.entries.forEach { option ->
                BrutalFilterChip(
                    selected = option == direction,
                    onClick = { onDirectionChange(option) },
                    label = option.label,
                    selectedColor = BrutalPalette.Orange,
                )
            }
        }
        BrutalTextField(
            value = query,
            onValueChange = onQueryChange,
            label = "Search words",
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            trailingIcon = if (query.isEmpty()) null else {
                { TextButton(onClick = { onQueryChange("") }) { Text("Clear", color = BrutalPalette.Ink) } }
            },
        )
        if (topics.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BrutalFilterChip(
                    selected = topicId == null,
                    onClick = { onTopicChange(null) },
                    label = "All topics",
                    selectedColor = BrutalPalette.Cream,
                )
                topics.forEach { topic ->
                    BrutalFilterChip(
                        selected = topicId == topic.id,
                        onClick = { onTopicChange(topic.id) },
                        label = topic.name,
                        selectedColor = BrutalPalette.Cream,
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryHeader(canClear: Boolean, clear: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Recent Searches", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        TextButton(onClick = clear, enabled = canClear) {
            Text(
                "Clear history",
                color = if (canClear) BrutalPalette.Indigo else BrutalPalette.DisabledContent,
            )
        }
    }
}

@Composable
private fun HistoryRow(
    item: SearchHistoryItem,
    containerColor: Color,
    open: () -> Unit,
) {
    BrutalCard(
        containerColor = containerColor,
        onClick = open,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrutalIconBox(icon = Icons.Default.Search)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.headword, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = listOfNotNull(item.direction.label, item.queryText).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = BrutalPalette.InkMuted,
                )
            }
        }
    }
}

@Composable
private fun EmptyResults(clear: () -> Unit, switch: () -> Unit) {
    BrutalCard(containerColor = BrutalPalette.White, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("No matching words", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BrutalWrapButton(
                    onClick = clear,
                    containerColor = BrutalPalette.Cream,
                    contentColor = BrutalPalette.Ink,
                    shadowOffset = 2.dp,
                ) { Text("Clear search") }
                BrutalWrapButton(
                    onClick = switch,
                    containerColor = BrutalPalette.Indigo,
                    contentColor = BrutalPalette.White,
                    shadowOffset = 2.dp,
                ) { Text("Switch direction") }
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    word: DictionarySearchResult,
    containerColor: Color,
    open: () -> Unit,
) {
    BrutalCard(
        containerColor = containerColor,
        onClick = open,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrutalIconBox(icon = Icons.Default.Search)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = word.headword,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )
                    if (word.ipa.isNotBlank()) {
                        BrutalBadge(text = word.ipa)
                    }
                }
                Text(
                    text = word.matchingGlossesVi.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrutalPalette.InkMuted,
                )
            }
        }
    }
}
