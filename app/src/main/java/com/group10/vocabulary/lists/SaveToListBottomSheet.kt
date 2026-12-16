package com.group10.vocabulary.lists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveToListBottomSheet(
    wordId: Long,
    wordLists: WordListRepository,
    onDismiss: () -> Unit,
    wordLabel: String = "",
) {
    val memberships by wordLists.observeListMembershipForWord(wordId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()

    var showCreateField by remember { mutableStateOf(false) }
    var newListName by remember { mutableStateOf("") }
    var createError by remember { mutableStateOf<String?>(null) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (wordLabel.isBlank()) "Save to list" else "Save \"$wordLabel\" to list",
                style = MaterialTheme.typography.titleLarge,
            )

            feedbackMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (showCreateField) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newListName,
                        onValueChange = {
                            newListName = it
                            createError = null
                        },
                        label = { Text("New list name") },
                        singleLine = true,
                        isError = createError != null,
                        supportingText = createError?.let { error -> { Text(error) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = {
                                showCreateField = false
                                newListName = ""
                                createError = null
                            },
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    wordLists.createList(newListName)
                                        .onSuccess { listId ->
                                            val outcome = wordLists.addWordToList(listId, wordId)
                                            feedbackMessage = saveOutcomeMessage(
                                                outcome = outcome,
                                                wordLabel = wordLabel,
                                                listName = newListName.trim(),
                                            )
                                            newListName = ""
                                            createError = null
                                            showCreateField = false
                                        }
                                        .onFailure { error ->
                                            createError = error.message ?: "Invalid list name."
                                        }
                                }
                            },
                        ) {
                            Text("Create & Save")
                        }
                    }
                }
            } else {
                TextButton(onClick = { showCreateField = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(" New list")
                }
            }

            if (memberships.isEmpty()) {
                Text(
                    text = "No lists yet. Tap New list to create one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(memberships, key = { it.listId }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        if (item.containsWord) {
                                            wordLists.removeWordFromList(item.listId, wordId)
                                            feedbackMessage = "Removed from \"${item.name}\""
                                        } else {
                                            val outcome = wordLists.addWordToList(item.listId, wordId)
                                            feedbackMessage = saveOutcomeMessage(
                                                outcome = outcome,
                                                wordLabel = wordLabel,
                                                listName = item.name,
                                            )
                                        }
                                    }
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = item.containsWord,
                                onCheckedChange = { shouldSave ->
                                    scope.launch {
                                        if (shouldSave) {
                                            val outcome = wordLists.addWordToList(item.listId, wordId)
                                            feedbackMessage = saveOutcomeMessage(
                                                outcome = outcome,
                                                wordLabel = wordLabel,
                                                listName = item.name,
                                            )
                                        } else {
                                            wordLists.removeWordFromList(item.listId, wordId)
                                            feedbackMessage = "Removed from \"${item.name}\""
                                        }
                                    }
                                },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.bodyLarge)
                                if (item.containsWord) {
                                    Text(
                                        text = "Saved",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Done")
                }
            }
        }
    }
}

private fun saveOutcomeMessage(
    outcome: SaveWordOutcome,
    wordLabel: String,
    listName: String,
): String {
    val label = wordLabel.ifBlank { "Word" }
    return when (outcome) {
        SaveWordOutcome.ADDED_NEW_SCHEDULE -> "Saved \"$label\" to \"$listName\" (Box 1, due tomorrow)"
        SaveWordOutcome.ADDED_EXISTING_SCHEDULE -> "Saved \"$label\" to \"$listName\""
        SaveWordOutcome.ALREADY_IN_LIST -> "$label is already in $listName"
    }
}
