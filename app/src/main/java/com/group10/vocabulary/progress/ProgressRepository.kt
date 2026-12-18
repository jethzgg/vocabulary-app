package com.group10.vocabulary.progress

import com.group10.vocabulary.data.AppDatabase
import com.group10.vocabulary.time.ClockProvider
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest

data class CompletedQuizScore(
    val sessionId: Long,
    val listNameSnapshot: String,
    val correctAnswers: Int,
    val totalQuestions: Int,
    val scorePercentage: Int,
    val finishedAt: Long,
    val completedDate: LocalDate,
)

data class HomeProgressState(
    val effectiveDate: LocalDate,
    val wordsDueToday: Int,
    val wordsReviewedToday: Int,
    val todayAttempts: Int,
    val totalWordsReviewed: Int,
    val recentQuizScores: List<CompletedQuizScore>,
)

/**
 * Provides reactive Home/Progress dashboard metrics rebound automatically on [ClockProvider.observeDayKey].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProgressRepository(
    database: AppDatabase,
    private val clock: ClockProvider,
) {
    private val dao = database.progressDao()

    fun observeHomeProgress(): Flow<HomeProgressState> =
        clock.observeDayKey()
            .distinctUntilChanged()
            .flatMapLatest {
                val snapshot = clock.snapshot()
                combine(
                    dao.observeWordsDueCount(snapshot.epochDay),
                    dao.observeWordsReviewedToday(snapshot.startOfDayMillis, snapshot.nextDayStartMillis),
                    dao.observeTodayAttempts(snapshot.startOfDayMillis, snapshot.nextDayStartMillis),
                    dao.observeTotalWordsReviewed(),
                    dao.observeRecentCompletedQuizzes(RECENT_QUIZ_LIMIT),
                ) { dueCount, reviewedToday, todayAttempts, totalReviewed, recentQuizzes ->
                    HomeProgressState(
                        effectiveDate = snapshot.localDate,
                        wordsDueToday = dueCount,
                        wordsReviewedToday = reviewedToday,
                        todayAttempts = todayAttempts,
                        totalWordsReviewed = totalReviewed,
                        recentQuizScores = recentQuizzes.map { row ->
                            CompletedQuizScore(
                                sessionId = row.sessionId,
                                listNameSnapshot = row.listNameSnapshot,
                                correctAnswers = row.correctAnswers,
                                totalQuestions = row.totalQuestions,
                                scorePercentage = row.scorePercentage,
                                finishedAt = row.finishedAt,
                                completedDate = Instant.ofEpochMilli(row.finishedAt)
                                    .atZone(snapshot.zoneId)
                                    .toLocalDate(),
                            )
                        },
                    )
                }
            }

    private companion object {
        const val RECENT_QUIZ_LIMIT = 5
    }
}
