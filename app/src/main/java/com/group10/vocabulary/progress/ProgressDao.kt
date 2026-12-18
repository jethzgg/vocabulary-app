package com.group10.vocabulary.progress

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class CompletedQuizRow(
    val sessionId: Long,
    val listNameSnapshot: String,
    val correctAnswers: Int,
    val totalQuestions: Int,
    val scorePercentage: Int,
    val finishedAt: Long,
)

@Dao
interface ProgressDao {
    @Query("SELECT COUNT(*) FROM space_repetition WHERE next_review_date <= :effectiveEpochDay")
    fun observeWordsDueCount(effectiveEpochDay: Long): Flow<Int>

    @Query(
        """
        SELECT COUNT(DISTINCT word_id)
        FROM practice_result
        WHERE answered_at >= :startOfDayMillis AND answered_at < :nextDayStartMillis
        """,
    )
    fun observeWordsReviewedToday(startOfDayMillis: Long, nextDayStartMillis: Long): Flow<Int>

    @Query(
        """
        SELECT COUNT(*)
        FROM practice_result
        WHERE answered_at >= :startOfDayMillis AND answered_at < :nextDayStartMillis
        """,
    )
    fun observeTodayAttempts(startOfDayMillis: Long, nextDayStartMillis: Long): Flow<Int>

    @Query("SELECT COUNT(DISTINCT word_id) FROM practice_result")
    fun observeTotalWordsReviewed(): Flow<Int>

    @Query(
        """
        SELECT id AS sessionId,
               COALESCE(list_name_snapshot, 'Quick Quiz') AS listNameSnapshot,
               correct_answers AS correctAnswers,
               total_questions AS totalQuestions,
               score AS scorePercentage,
               finished_at AS finishedAt
        FROM practice_session
        WHERE practice_type = 'QUIZ' AND finished_at IS NOT NULL
        ORDER BY finished_at DESC, id DESC
        LIMIT :limit
        """,
    )
    fun observeRecentCompletedQuizzes(limit: Int = 5): Flow<List<CompletedQuizRow>>
}
