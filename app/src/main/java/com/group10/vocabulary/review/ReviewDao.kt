package com.group10.vocabulary.review

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReviewDao {
    @Query(
        """
        SELECT s.word_id AS wordId,
               w.content AS headword,
               w.ipa AS ipa,
               (SELECT m.vietnamese_meaning FROM meaning m
                WHERE m.word_id = w.id AND m.is_primary = 1 LIMIT 1) AS primaryGlossVi,
               s.box_number AS boxNumber,
               s.next_review_date AS nextReviewDate,
               s.correct_streak AS correctStreak
        FROM space_repetition s
        JOIN word w ON w.id = s.word_id
        WHERE s.next_review_date <= :effectiveEpochDay
        ORDER BY s.next_review_date ASC, s.box_number ASC, s.word_id ASC
        """,
    )
    fun observeDueWords(effectiveEpochDay: Long): Flow<List<DueWordRow>>

    @Query(
        """
        SELECT word_id
        FROM space_repetition
        WHERE next_review_date <= :effectiveEpochDay
        ORDER BY next_review_date ASC, box_number ASC, word_id ASC
        """,
    )
    suspend fun snapshotDueWordIds(effectiveEpochDay: Long): List<Long>

    @Query("SELECT COUNT(*) FROM space_repetition")
    fun observeTotalSavedCount(): Flow<Int>

    @Query(
        """
        SELECT MIN(next_review_date)
        FROM space_repetition
        WHERE next_review_date > :effectiveEpochDay
        """,
    )
    fun observeNextUpcomingReviewDate(effectiveEpochDay: Long): Flow<Long?>
}

data class DueWordRow(
    val wordId: Long,
    val headword: String,
    val ipa: String,
    val primaryGlossVi: String?,
    val boxNumber: Int,
    val nextReviewDate: Long,
    val correctStreak: Int,
)
