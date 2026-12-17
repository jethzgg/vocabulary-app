package com.group10.vocabulary.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.group10.vocabulary.BuildConfig
import com.group10.vocabulary.review.DemoClockBanner
import com.group10.vocabulary.review.DemoClockDialog
import com.group10.vocabulary.time.DebugOffsetClockProvider

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenDictionary: () -> Unit,
    onOpenLists: () -> Unit,
    onOpenReview: () -> Unit,
    debugClock: DebugOffsetClockProvider? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showDemoClock by rememberSaveable { mutableStateOf(false) }

    when (val state = uiState) {
        HomeUiState.Loading -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }

        is HomeUiState.Ready -> {
            val progress = state.progress
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Home",
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = "Date: ${progress.effectiveDate}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${progress.wordsDueToday} due · ${progress.wordsReviewedToday} reviewed",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }

                if (BuildConfig.DEBUG && debugClock != null) {
                    item {
                        DemoClockBanner(
                            clock = debugClock,
                            onOpenDialog = { showDemoClock = true },
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        DueTodayCard(
                            dueCount = progress.wordsDueToday,
                            onReviewNow = onOpenReview,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        ReviewedTodayCard(
                            reviewedToday = progress.wordsReviewedToday,
                            todayAttempts = progress.todayAttempts,
                            totalWordsReviewed = progress.totalWordsReviewed,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = onOpenDictionary,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Open Dictionary")
                        }
                        OutlinedButton(
                            onClick = onOpenLists,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("My Lists")
                        }
                    }
                }

                item {
                    Text(
                        text = "Recent quiz scores",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .semantics { heading() },
                    )
                }

                if (progress.recentQuizScores.isEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "No completed quizzes yet. Finish a Quick Quiz to see your recent scores here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                } else {
                    items(progress.recentQuizScores, key = { it.sessionId }) { quiz ->
                        RecentQuizCard(quiz = quiz)
                    }
                }
            }
        }
    }

    if (showDemoClock && BuildConfig.DEBUG && debugClock != null) {
        DemoClockDialog(
            clock = debugClock,
            onDismiss = { showDemoClock = false },
        )
    }
}

@Composable
private fun DueTodayCard(
    dueCount: Int,
    onReviewNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Words due today", style = MaterialTheme.typography.titleSmall)
                Text("$dueCount", style = MaterialTheme.typography.headlineMedium)
            }
            OutlinedButton(
                onClick = onReviewNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                Text("Review now")
            }
        }
    }
}

@Composable
private fun ReviewedTodayCard(
    reviewedToday: Int,
    todayAttempts: Int,
    totalWordsReviewed: Int,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Words reviewed today", style = MaterialTheme.typography.titleSmall)
                Text("$reviewedToday", style = MaterialTheme.typography.headlineMedium)
            }
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Today's attempts: $todayAttempts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Total words reviewed: $totalWordsReviewed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RecentQuizCard(quiz: CompletedQuizScore) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "${quiz.listNameSnapshot} — ${quiz.correctAnswers}/${quiz.totalQuestions} (${quiz.scorePercentage}%)",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Completed: ${quiz.completedDate}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
