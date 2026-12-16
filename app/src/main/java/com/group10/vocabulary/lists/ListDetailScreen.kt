package com.group10.vocabulary.lists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListDetailScreen(
    viewModel: ListDetailViewModel,
    navigateBack: () -> Unit,
    onOpenWord: (Long) -> Unit,
    onOpenDictionary: () -> Unit,
    onStartFlashcards: ((Long) -> Unit)? = null,
    onStartQuickQuiz: ((Long) -> Unit)? = null,
    onQuizSessionStarted: ((Long, Long) -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val renameOpen by viewModel.renameOpen.collectAsStateWithLifecycle()
    val renameDraft by viewModel.renameDraft.collectAsStateWithLifecycle()
    val renameError by viewModel.renameError.collectAsStateWithLifecycle()
    val deleteConfirmOpen by viewModel.deleteConfirmOpen.collectAsStateWithLifecycle()
    val noticeMessage by viewModel.noticeMessage.collectAsStateWithLifecycle()
    val isLaunchingQuiz by viewModel.isLaunchingQuiz.collectAsStateWithLifecycle()

    val ready = uiState as? ListDetailUiState.Ready

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ready?.detail?.name ?: "List") },
                navigationIcon = {
                    IconButton(onClick = navigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    ready?.let {
                        IconButton(onClick = { viewModel.openRenameDialog(it.detail.name) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename list")
                        }
                        IconButton(onClick = viewModel::openDeleteDialog) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete list")
                        }
                    }
                },
            )
        },
    ) { padding ->
        when (val state = uiState) {
            ListDetailUiState.Loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            ListDetailUiState.NotFound -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                Text("List not found", style = MaterialTheme.typography.titleLarge)
                Button(onClick = navigateBack) {
                    Text("Back to My Lists")
                }
            }

            is ListDetailUiState.Ready -> {
                val detail = state.detail
                val hasWords = detail.words.isNotEmpty()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.clearNotice()
                                        if (onStartFlashcards != null) {
                                            onStartFlashcards(detail.id)
                                        } else {
                                            viewModel.showNotice("Practice sessions will be enabled in the next milestone.")
                                        }
                                    },
                                    enabled = hasWords && !isLaunchingQuiz,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Flashcards")
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.clearNotice()
                                        when {
                                            onQuizSessionStarted != null -> {
                                                viewModel.launchQuickQuiz { session ->
                                                    onQuizSessionStarted(detail.id, session.sessionId)
                                                }
                                            }
                                            onStartQuickQuiz != null -> onStartQuickQuiz(detail.id)
                                            else -> {
                                                viewModel.showNotice("Quick Quiz will be enabled in the next milestone.")
                                            }
                                        }
                                    },
                                    enabled = hasWords && !isLaunchingQuiz,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Quick Quiz")
                                }
                            }
                            noticeMessage?.let { message ->
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }

                    if (!hasWords) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "Add at least 1 word from the Dictionary to start Flashcards or Quick Quiz.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Button(onClick = onOpenDictionary) {
                                    Text("Open Dictionary")
                                }
                            }
                        }
                    } else {
                        items(detail.words, key = { it.wordId }) { row ->
                            ListWordCard(
                                row = row,
                                onOpen = { onOpenWord(row.wordId) },
                                onRemove = { viewModel.removeWord(row.wordId) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (renameOpen) {
        ListNameDialog(
            title = "Rename list",
            confirmLabel = "Save",
            draftName = renameDraft,
            errorMessage = renameError,
            onDraftChange = viewModel::updateRenameDraft,
            onConfirm = viewModel::submitRename,
            onDismiss = viewModel::dismissRenameDialog,
        )
    }

    if (deleteConfirmOpen && ready != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteDialog,
            title = { Text("Delete \"${ready.detail.name}\"?") },
            text = {
                Text(
                    "Words in this list that are not saved in any other list will also be removed from your daily review schedule.",
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.confirmDelete(navigateBack) }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDeleteDialog) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun ListWordCard(
    row: ListWordRow,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(row.headword, style = MaterialTheme.typography.titleMedium)
                if (row.ipa.isNotBlank()) {
                    Text(
                        text = row.ipa,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                row.primaryGlossVi?.let { gloss ->
                    Text(gloss, style = MaterialTheme.typography.bodyMedium)
                }
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Close, contentDescription = "Remove ${row.headword}")
            }
        }
    }
}
