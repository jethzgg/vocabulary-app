package com.group10.vocabulary.review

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate

@Composable
fun ReviewTodayScreen(
    viewModel: ReviewTodayViewModel,
    onOpenWord: (Long) -> Unit,
    onOpenDictionary: () -> Unit,
    onStartDailyReview: ((List<Long>) -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val noticeMessage by viewModel.noticeMessage.collectAsStateWithLifecycle()

    when (val state = uiState) {
        ReviewTodayUiState.Loading -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }

        is ReviewTodayUiState.Ready -> {
            val summary = state.summary
            val effectiveDate = LocalDate.ofEpochDay(summary.effectiveEpochDay)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Review Today",
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = "Date: $effectiveDate",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                when {
                    summary.totalSavedCount == 0 -> item {
                        NoSavedWordsCard(onOpenDictionary = onOpenDictionary)
                    }

                    summary.totalDueCount == 0 -> {
                        item {
                            BoxSummaryCard(summary = summary)
                        }
                        item {
                            CaughtUpCard(
                                nextUpcomingEpochDay = summary.nextUpcomingReviewDate,
                                onOpenDictionary = onOpenDictionary,
                            )
                        }
                    }

                    else -> {
                        item {
                            BoxSummaryCard(summary = summary)
                        }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.startDailyReview(onStartDailyReview) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Start Daily Review")
                                }
                                noticeMessage?.let { notice ->
                                    Text(
                                        text = notice,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                        items(summary.dueWords, key = { it.wordId }) { item ->
                            DueWordCard(
                                item = item,
                                onClick = { onOpenWord(item.wordId) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxSummaryCard(summary: DueReviewSummary) {
    val dueLabel = if (summary.totalDueCount == 1) "1 word due today" else "${summary.totalDueCount} words due today"
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(dueLabel, style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BoxBadge("Box 1: ${summary.box1DueCount}", Modifier.weight(1f))
                BoxBadge("Box 2: ${summary.box2DueCount}", Modifier.weight(1f))
                BoxBadge("Box 3: ${summary.box3DueCount}", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BoxBadge(label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        tonalElevation = 2.dp,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun NoSavedWordsCard(onOpenDictionary: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("No saved words yet", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Look up words in the Dictionary and save them to a personal list to start your Leitner review queue.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onOpenDictionary) {
                Text("Open Dictionary")
            }
        }
    }
}

@Composable
private fun CaughtUpCard(
    nextUpcomingEpochDay: Long?,
    onOpenDictionary: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("All caught up for today!", style = MaterialTheme.typography.titleMedium)
            nextUpcomingEpochDay?.let { epochDay ->
                val nextDate = LocalDate.ofEpochDay(epochDay)
                Text(
                    text = "Next review: $nextDate",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = onOpenDictionary) {
                Text("Open Dictionary")
            }
        }
    }
}

@Composable
private fun DueWordCard(
    item: DueWordItem,
    onClick: () -> Unit,
) {
    val dueStatus = if (item.isOverdue) {
        "Overdue · ${LocalDate.ofEpochDay(item.nextReviewDate)}"
    } else {
        "Due today"
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.headword, style = MaterialTheme.typography.titleMedium)
                if (item.ipa.isNotBlank()) {
                    Text(
                        text = item.ipa,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item.primaryGlossVi?.let { gloss ->
                    Text(gloss, style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    text = dueStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.isOverdue) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
            Surface(
                shape = MaterialTheme.shapes.small,
                tonalElevation = 2.dp,
            ) {
                Text(
                    text = "Box ${item.boxNumber}",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}
