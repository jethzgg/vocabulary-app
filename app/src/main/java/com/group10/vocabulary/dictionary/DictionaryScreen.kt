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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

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
        if (wordOpen == DictionaryWordOpen.Saving) item { Text("Saving recent search…") }
        when (val state = search) {
            DictionarySearchState.Idle -> {
                item { HistoryHeader(recent.isNotEmpty() && wordOpen == DictionaryWordOpen.Idle, viewModel::clearHistory) }
                if (recent.isEmpty()) item { Text("No recent searches yet") }
                items(recent, key = { it.id }) { history ->
                    HistoryRow(history) {
                        focus.clearFocus()
                        viewModel.openRecent(history)
                    }
                }
            }
            DictionarySearchState.Loading -> item { CircularProgressIndicator() }
            DictionarySearchState.Failed -> item {
                Text("Search could not be completed", color = MaterialTheme.colorScheme.error)
                TextButton(onClick = viewModel::retrySearch) { Text("Retry") }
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
                items(state.words, key = { it.wordId }) { word ->
                    SearchResultRow(word) {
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Dictionary",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SearchDirection.entries.forEach { option ->
                FilterChip(
                    selected = option == direction,
                    onClick = { onDirectionChange(option) },
                    label = { Text(option.label) },
                )
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Search words") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            trailingIcon = if (query.isEmpty()) null else {
                { TextButton(onClick = { onQueryChange("") }) { Text("Clear") } }
            },
        )
        if (topics.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = topicId == null, onClick = { onTopicChange(null) }, label = { Text("All topics") })
                topics.forEach { topic ->
                    FilterChip(
                        selected = topic.id == topicId,
                        onClick = { onTopicChange(topic.id) },
                        label = { Text(topic.name) },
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
        Text("Recent Searches", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        TextButton(onClick = clear, enabled = canClear) { Text("Clear history") }
    }
}

@Composable
private fun HistoryRow(item: SearchHistoryItem, open: () -> Unit) {
    Card(onClick = open, modifier = Modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = { Text(item.headword) },
            supportingContent = { Text(listOfNotNull(item.direction.label, item.queryText).joinToString(" · ")) },
        )
    }
}

@Composable
private fun EmptyResults(clear: () -> Unit, switch: () -> Unit) {
    Column {
        Text("No matching words", style = MaterialTheme.typography.titleMedium)
        Row {
            TextButton(onClick = clear) { Text("Clear search") }
            TextButton(onClick = switch) { Text("Switch direction") }
        }
    }
}

@Composable
private fun SearchResultRow(word: DictionarySearchResult, open: () -> Unit) {
    Card(onClick = open, modifier = Modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = { Text(word.headword) },
            supportingContent = { Text(word.matchingGlossesVi.joinToString(" · ")) },
        )
    }
}
