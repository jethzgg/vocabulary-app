package com.group10.vocabulary.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.group10.vocabulary.ui.theme.BrutalBadge
import com.group10.vocabulary.ui.theme.BrutalCard
import com.group10.vocabulary.ui.theme.BrutalCardShape
import com.group10.vocabulary.ui.theme.BrutalFab
import com.group10.vocabulary.ui.theme.BrutalIconBox
import com.group10.vocabulary.ui.theme.BrutalPalette
import com.group10.vocabulary.ui.theme.BrutalSquareIconButton
import com.group10.vocabulary.ui.theme.BrutalTextField
import com.group10.vocabulary.ui.theme.BrutalWrapButton

@Composable
fun MyListsScreen(
    viewModel: MyListsViewModel,
    onOpenList: (Long) -> Unit,
    onOpenDictionary: () -> Unit,
) {
    val lists by viewModel.lists.collectAsStateWithLifecycle()
    val dialogState by viewModel.dialogState.collectAsStateWithLifecycle()

    Box(modifier = Modifier.fillMaxSize()) {
        if (lists.isEmpty()) {
            EmptyListsState(
                onCreateList = viewModel::openCreateDialog,
                onOpenDictionary = onOpenDictionary,
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        text = "My Lists",
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                itemsIndexed(lists, key = { _, item -> item.id }) { index, item ->
                    WordListCard(
                        item = item,
                        containerColor = BrutalPalette.pastelForIndex(index),
                        onOpen = { onOpenList(item.id) },
                        onRename = { viewModel.openRenameDialog(item) },
                        onDelete = { viewModel.openDeleteDialog(item) },
                    )
                }
            }
            BrutalFab(
                onClick = viewModel::openCreateDialog,
                contentDescription = "Create List",
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
            )
        }
    }

    MyListsDialogs(
        state = dialogState,
        onDraftChange = viewModel::updateDraftName,
        onSubmitCreate = viewModel::submitCreateList,
        onSubmitRename = viewModel::submitRenameList,
        onConfirmDelete = viewModel::confirmDeleteList,
        onDismiss = viewModel::dismissDialog,
    )
}

@Composable
private fun EmptyListsState(
    onCreateList: () -> Unit,
    onOpenDictionary: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = "My Lists",
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.semantics { heading() },
        )
        BrutalCard(containerColor = BrutalPalette.Cream) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "You haven't created any word lists yet. Create a list or browse the dictionary to start saving words.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = BrutalPalette.InkMuted,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BrutalWrapButton(
                        onClick = onCreateList,
                        containerColor = BrutalPalette.Orange,
                        contentColor = BrutalPalette.Ink,
                    ) {
                        Text("Create List")
                    }
                    BrutalWrapButton(
                        onClick = onOpenDictionary,
                        containerColor = BrutalPalette.Indigo,
                        contentColor = BrutalPalette.White,
                    ) {
                        Text("Open Dictionary")
                    }
                }
            }
        }
    }
}

@Composable
private fun WordListCard(
    item: WordListSummary,
    containerColor: Color,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val countLabel = if (item.wordCount == 1) "1 word" else "${item.wordCount} words"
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
            BrutalIconBox(icon = Icons.AutoMirrored.Filled.List)
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                BrutalBadge(text = countLabel)
            }
            BrutalSquareIconButton(
                icon = Icons.Default.Edit,
                contentDescription = "Rename ${item.name}",
                onClick = onRename,
                containerColor = BrutalPalette.White,
                size = 36.dp,
                shadowOffset = 2.dp,
            )
            BrutalSquareIconButton(
                icon = Icons.Default.Delete,
                contentDescription = "Delete ${item.name}",
                onClick = onDelete,
                containerColor = BrutalPalette.White,
                size = 36.dp,
                shadowOffset = 2.dp,
            )
        }
    }
}

@Composable
private fun MyListsDialogs(
    state: MyListsDialogState,
    onDraftChange: (String) -> Unit,
    onSubmitCreate: () -> Unit,
    onSubmitRename: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    when (state) {
        MyListsDialogState.Hidden -> Unit
        is MyListsDialogState.Create -> ListNameDialog(
            title = "Create list",
            confirmLabel = "Create",
            draftName = state.draftName,
            errorMessage = state.errorMessage,
            onDraftChange = onDraftChange,
            onConfirm = onSubmitCreate,
            onDismiss = onDismiss,
        )
        is MyListsDialogState.Rename -> ListNameDialog(
            title = "Rename list",
            confirmLabel = "Save",
            draftName = state.draftName,
            errorMessage = state.errorMessage,
            onDraftChange = onDraftChange,
            onConfirm = onSubmitRename,
            onDismiss = onDismiss,
        )
        is MyListsDialogState.ConfirmDelete -> AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = BrutalPalette.White,
            shape = BrutalCardShape,
            title = { Text("Delete \"${state.listName}\"?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Words in this list that are not saved in any other list will also be removed from your daily review schedule.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrutalPalette.InkMuted,
                )
            },
            confirmButton = {
                BrutalWrapButton(
                    onClick = onConfirmDelete,
                    containerColor = BrutalPalette.Orange,
                    contentColor = BrutalPalette.Ink,
                    shadowOffset = 2.dp,
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                BrutalWrapButton(
                    onClick = onDismiss,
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
internal fun ListNameDialog(
    title: String,
    confirmLabel: String,
    draftName: String,
    errorMessage: String?,
    onDraftChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BrutalPalette.White,
        shape = BrutalCardShape,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            BrutalTextField(
                value = draftName,
                onValueChange = onDraftChange,
                label = "List name",
                singleLine = true,
                isError = errorMessage != null,
                supportingText = errorMessage,
            )
        },
        confirmButton = {
            BrutalWrapButton(
                onClick = onConfirm,
                containerColor = BrutalPalette.Orange,
                contentColor = BrutalPalette.Ink,
                shadowOffset = 2.dp,
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            BrutalWrapButton(
                onClick = onDismiss,
                containerColor = BrutalPalette.Indigo,
                contentColor = BrutalPalette.White,
                shadowOffset = 2.dp,
            ) {
                Text("Cancel")
            }
        },
    )
}
