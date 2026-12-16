package com.group10.vocabulary.lists

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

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
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        text = "My Lists",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                items(lists, key = { it.id }) { item ->
                    WordListCard(
                        item = item,
                        onOpen = { onOpenList(item.id) },
                        onRename = { viewModel.openRenameDialog(item) },
                        onDelete = { viewModel.openDeleteDialog(item) },
                    )
                }
            }
            FloatingActionButton(
                onClick = viewModel::openCreateDialog,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create List")
            }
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
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = "My Lists",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "You haven't created any word lists yet. Create a list or browse the dictionary to start saving words.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onCreateList) {
                Text("Create List")
            }
            OutlinedButton(onClick = onOpenDictionary) {
                Text("Open Dictionary")
            }
        }
    }
}

@Composable
private fun WordListCard(
    item: WordListSummary,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val countLabel = if (item.wordCount == 1) "1 word" else "${item.wordCount} words"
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
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onRename) {
                Icon(Icons.Default.Edit, contentDescription = "Rename ${item.name}")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete ${item.name}")
            }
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
            title = { Text("Delete \"${state.listName}\"?") },
            text = {
                Text(
                    "Words in this list that are not saved in any other list will also be removed from your daily review schedule.",
                )
            },
            confirmButton = {
                Button(onClick = onConfirmDelete) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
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
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = draftName,
                onValueChange = onDraftChange,
                label = { Text("List name") },
                singleLine = true,
                isError = errorMessage != null,
                supportingText = errorMessage?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
