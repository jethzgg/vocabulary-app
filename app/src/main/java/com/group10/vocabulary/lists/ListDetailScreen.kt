package com.group10.vocabulary.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.group10.vocabulary.ui.theme.BrutalBackButton
import com.group10.vocabulary.ui.theme.BrutalButton
import com.group10.vocabulary.ui.theme.BrutalCard
import com.group10.vocabulary.ui.theme.BrutalCardShape
import com.group10.vocabulary.ui.theme.BrutalPalette
import com.group10.vocabulary.ui.theme.BrutalSquareIconButton
import com.group10.vocabulary.ui.theme.BrutalWrapButton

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
        containerColor = BrutalPalette.MintCanvas,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BrutalBackButton(onClick = navigateBack)
                Text(
                    text = ready?.detail?.name ?: "List",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                ready?.let {
                    BrutalSquareIconButton(
                        icon = Icons.Default.Edit,
                        contentDescription = "Rename list",
                        onClick = { viewModel.openRenameDialog(it.detail.name) },
                        containerColor = BrutalPalette.White,
                        size = 38.dp,
                        shadowOffset = 2.dp,
                    )
                    BrutalSquareIconButton(
                        icon = Icons.Default.Delete,
                        contentDescription = "Delete list",
                        onClick = viewModel::openDeleteDialog,
                        containerColor = BrutalPalette.White,
                        size = 38.dp,
                        shadowOffset = 2.dp,
                    )
                }
            }
        },
    ) { padding ->
        when (val state = uiState) {
            ListDetailUiState.Loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = BrutalPalette.Ink)
            }

            ListDetailUiState.NotFound -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                Text("List not found", style = MaterialTheme.typography.titleLarge)
                BrutalWrapButton(onClick = navigateBack) {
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
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                BrutalButton(
                                    onClick = {
                                        viewModel.clearNotice()
                                        if (onStartFlashcards != null) {
                                            onStartFlashcards(detail.id)
                                        } else {
                                            viewModel.showNotice("Practice sessions will be enabled in the next milestone.")
                                        }
                                    },
                                    enabled = hasWords && !isLaunchingQuiz,
                                    containerColor = BrutalPalette.Orange,
                                    contentColor = BrutalPalette.Ink,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Flashcards")
                                }
                                BrutalButton(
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
                                    containerColor = BrutalPalette.Indigo,
                                    contentColor = BrutalPalette.White,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Quick Quiz")
                                }
                            }
                            noticeMessage?.let { message ->
                                BrutalCard(containerColor = BrutalPalette.DangerContainer) {
                                    Text(
                                        text = message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = BrutalPalette.Danger,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (!hasWords) {
                        item {
                            BrutalCard(
                                containerColor = BrutalPalette.White,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = "Add at least 1 word from the Dictionary to start Flashcards or Quick Quiz.",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = BrutalPalette.InkMuted,
                                    )
                                    BrutalWrapButton(onClick = onOpenDictionary) {
                                        Text("Open Dictionary")
                                    }
                                }
                            }
                        }
                    } else {
                        itemsIndexed(detail.words, key = { _, row -> row.wordId }) { index, row ->
                            ListWordCard(
                                row = row,
                                containerColor = BrutalPalette.pastelForIndex(index),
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
            containerColor = BrutalPalette.White,
            shape = BrutalCardShape,
            title = { Text("Delete \"${ready.detail.name}\"?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Words in this list that are not saved in any other list will also be removed from your daily review schedule.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrutalPalette.InkMuted,
                )
            },
            confirmButton = {
                BrutalWrapButton(
                    onClick = { viewModel.confirmDelete(navigateBack) },
                    containerColor = BrutalPalette.Orange,
                    contentColor = BrutalPalette.Ink,
                    shadowOffset = 2.dp,
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                BrutalWrapButton(
                    onClick = viewModel::dismissDeleteDialog,
                    containerColor = BrutalPalette.Indigo,
                    contentColor = BrutalPalette.White,
                    shadowOffset = 2.dp,
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun ListWordCard(
    row: ListWordRow,
    containerColor: Color,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    BrutalCard(
        containerColor = containerColor,
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(row.headword, style = MaterialTheme.typography.titleMedium)
                if (row.ipa.isNotBlank()) {
                    Text(
                        text = row.ipa,
                        style = MaterialTheme.typography.bodySmall,
                        color = BrutalPalette.InkMuted,
                    )
                }
                row.primaryGlossVi?.let { gloss ->
                    Text(gloss, style = MaterialTheme.typography.bodyMedium)
                }
            }
            BrutalSquareIconButton(
                icon = Icons.Default.Close,
                contentDescription = "Remove ${row.headword}",
                onClick = onRemove,
                containerColor = BrutalPalette.White,
                size = 36.dp,
                shadowOffset = 2.dp,
            )
        }
    }
}
