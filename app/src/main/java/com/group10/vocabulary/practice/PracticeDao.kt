package com.group10.vocabulary.practice

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.group10.vocabulary.lists.SpaceRepetitionEntity

data class PracticeListHeader(
    val id: Long,
    val name: String,
)

data class FlashcardItemRow(
    val wordId: Long,
    val headword: String,
    val ipa: String,
    val primaryGlossVi: String,
    val partOfSpeech: String,
    val exampleSentenceEn: String,
    val exampleTranslationVi: String?,
)

@Dao
interface PracticeDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: PracticeSessionEntity): Long

    @Query("SELECT * FROM practice_session WHERE id = :sessionId")
    suspend fun getSession(sessionId: Long): PracticeSessionEntity?

    @Query(
        """
        UPDATE practice_session
        SET correct_answers = :correctAnswers, score = :score, finished_at = :finishedAt
        WHERE id = :sessionId
        """,
    )
    suspend fun updateSessionProgress(
        sessionId: Long,
        correctAnswers: Int,
        score: Int,
        finishedAt: Long?,
    ): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertResult(result: PracticeResultEntity): Long

    @Query("SELECT * FROM practice_result WHERE session_id = :sessionId AND word_id = :wordId")
    suspend fun getResult(sessionId: Long, wordId: Long): PracticeResultEntity?

    @Query("SELECT COUNT(*) FROM practice_result WHERE session_id = :sessionId")
    suspend fun countResultsForSession(sessionId: Long): Int

    @Query("SELECT COUNT(*) FROM practice_result WHERE session_id = :sessionId AND is_correct = 1")
    suspend fun countCorrectResultsForSession(sessionId: Long): Int

    @Query("SELECT * FROM practice_result WHERE session_id = :sessionId ORDER BY answered_at ASC, id ASC")
    suspend fun getResultsForSession(sessionId: Long): List<PracticeResultEntity>

    @Query("SELECT COUNT(*) FROM practice_session")
    suspend fun countSessions(): Int

    @Query("SELECT * FROM space_repetition WHERE word_id = :wordId")
    suspend fun getSchedule(wordId: Long): SpaceRepetitionEntity?

    @Query(
        """
        UPDATE space_repetition
        SET box_number = :boxNumber,
            next_review_date = :nextReviewDate,
            last_reviewed_at = :lastReviewedAt,
            correct_streak = :correctStreak
        WHERE word_id = :wordId
        """,
    )
    suspend fun updateSchedule(
        wordId: Long,
        boxNumber: Int,
        nextReviewDate: Long,
        lastReviewedAt: Long?,
        correctStreak: Int,
    ): Int

    @Query("SELECT id, name FROM vocabulary_playlist WHERE id = :listId")
    suspend fun getListHeader(listId: Long): PracticeListHeader?

    @Query("SELECT word_id FROM vocabulary_list_item WHERE list_id = :listId ORDER BY added_at ASC, word_id ASC")
    suspend fun getListWordIds(listId: Long): List<Long>

    @Query(
        """
        SELECT w.id AS wordId,
               w.content AS headword,
               w.ipa AS ipa,
               m.vietnamese_meaning AS primaryGlossVi,
               m.part_of_speech AS partOfSpeech,
               COALESCE(
                   (SELECT e.english_sentence FROM example e WHERE e.meaning_id = m.id ORDER BY e.id ASC LIMIT 1),
                   ''
               ) AS exampleSentenceEn,
               (SELECT e.vietnamese_translation FROM example e WHERE e.meaning_id = m.id ORDER BY e.id ASC LIMIT 1) AS exampleTranslationVi
        FROM word w
        JOIN meaning m ON m.word_id = w.id AND m.is_primary = 1
        WHERE w.id IN (:wordIds)
        """,
    )
    suspend fun getFlashcardItems(wordIds: List<Long>): List<FlashcardItemRow>
}
