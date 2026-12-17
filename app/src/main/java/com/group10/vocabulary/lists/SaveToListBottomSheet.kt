package com.group10.vocabulary.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import com.group10.vocabulary.ui.theme.BrutalBadge
import com.group10.vocabulary.ui.theme.BrutalCard
import com.group10.vocabulary.ui.theme.BrutalPalette
import com.group10.vocabulary.ui.theme.BrutalTextField
import com.group10.vocabulary.ui.theme.BrutalWrapButton
import kotlinx.coroutines.Dispatchers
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BrutalPalette.MintCanvas,
        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
    ) {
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
                BrutalCard(containerColor = BrutalPalette.Cream, shadowOffset = 2.dp) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            if (showCreateField) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BrutalTextField(
                        value = newListName,
                        onValueChange = {
                            newListName = it
                            createError = null
                        },
                        label = "New list name",
                        singleLine = true,
                        isError = createError != null,
                        supportingText = createError,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    ) {
                        BrutalWrapButton(
                            onClick = {
                                showCreateField = false
                                newListName = ""
                                createError = null
                            },
                            containerColor = BrutalPalette.Indigo,
                            contentColor = BrutalPalette.White,
                            shadowOffset = 2.dp,
                        ) {
                            Text("Cancel")
                        }
                        BrutalWrapButton(
                            onClick = {
                                scope.launch(Dispatchers.Main.immediate) {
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
                            containerColor = BrutalPalette.Orange,
                            contentColor = BrutalPalette.Ink,
                            shadowOffset = 2.dp,
                        ) {
                            Text("Create & Save")
                        }
                    }
                }
            } else {
                BrutalWrapButton(
                    onClick = { showCreateField = true },
                    containerColor = BrutalPalette.White,
                    contentColor = BrutalPalette.Ink,
                    shadowOffset = 2.dp,
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(" New list")
                }
            }

            if (memberships.isEmpty()) {
                BrutalCard(containerColor = BrutalPalette.White, shadowOffset = 2.dp) {
                    Text(
                        text = "No lists yet. Tap New list to create one.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrutalPalette.InkMuted,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(memberships, key = { _, item -> item.listId }) { index, item ->
                        BrutalCard(
                            containerColor = if (item.containsWord) {
                                BrutalPalette.pastelForIndex(index)
                            } else {
                                BrutalPalette.White
                            },
                            shadowOffset = 2.dp,
                            onClick = {
                                scope.launch(Dispatchers.Main.immediate) {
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
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Checkbox(
                                    checked = item.containsWord,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = BrutalPalette.Orange,
                                        checkmarkColor = BrutalPalette.Ink,
                                        uncheckedColor = BrutalPalette.Ink,
                                    ),
                                    onCheckedChange = { shouldSave ->
                                        scope.launch(Dispatchers.Main.immediate) {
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
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                )
                                if (item.containsWord) {
                                    BrutalBadge(text = "Saved")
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
                BrutalWrapButton(
                    onClick = onDismiss,
                    containerColor = BrutalPalette.White,
                    contentColor = BrutalPalette.Ink,
                    shadowOffset = 2.dp,
                ) {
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
