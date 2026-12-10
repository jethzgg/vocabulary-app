package com.group10.vocabulary.dictionary

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Junction
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface DictionaryDao {
    @Query("SELECT COUNT(*) FROM word")
    suspend fun wordCount(): Int

    @Insert
    suspend fun insertTopics(topics: List<TopicEntity>)

    @Insert
    suspend fun insertWords(words: List<WordEntity>)

    @Insert
    suspend fun insertMeanings(meanings: List<MeaningEntity>)

    @Insert
    suspend fun insertTopicsForMeanings(links: List<MeaningTopicEntity>)

    @Insert
    suspend fun insertExamples(examples: List<ExampleEntity>)

    @Query("SELECT id, name FROM topic ORDER BY name COLLATE NOCASE, id")
    fun observeTopics(): Flow<List<TopicItem>>

    @Query(
        """
        SELECT w.id AS wordId, w.content AS headword, w.ipa, m.id AS meaningId,
               m.vietnamese_meaning AS glossVi
        FROM word w JOIN meaning m ON w.id = m.word_id
        WHERE (:topicId IS NULL OR EXISTS (
            SELECT 1 FROM meaning_topic mt WHERE mt.meaning_id = m.id AND mt.topic_id = :topicId
        ))
        AND (:query = '' OR
             (:vietnamese = 0 AND instr(w.headword_key, :query) > 0) OR
             (:vietnamese = 1 AND instr(m.normalized_vi_meaning, :query) > 0))
        ORDER BY CASE
            WHEN :query = '' THEN 0
            WHEN :vietnamese = 0 AND w.headword_key = :query THEN 0
            WHEN :vietnamese = 0 AND instr(w.headword_key, :query) = 1 THEN 1
            WHEN :vietnamese = 1 AND m.normalized_vi_meaning = :query THEN 0
            ELSE 2
        END, w.headword_key, w.id, m.is_primary DESC, m.id
        """,
    )
    fun search(query: String, vietnamese: Boolean, topicId: Long?): Flow<List<SearchSenseRow>>

    @Transaction
    @Query("SELECT * FROM word WHERE id = :wordId")
    fun observeWord(wordId: Long): Flow<WordWithMeanings?>

    @Transaction
    @Query("SELECT * FROM word WHERE id IN (:wordIds)")
    suspend fun getWords(wordIds: List<Long>): List<WordWithMeanings>

    @Transaction
    @Query("SELECT * FROM meaning WHERE is_primary = 1 ORDER BY word_id")
    suspend fun getPrimaryMeanings(): List<MeaningWithTopics>

    @Insert
    suspend fun insertSearchHistory(history: SearchHistoryEntity)

    @Query(
        """
        DELETE FROM search_history WHERE id NOT IN (
            SELECT id FROM search_history ORDER BY searched_at DESC, id DESC LIMIT :limit
        )
        """,
    )
    suspend fun pruneSearchHistory(limit: Int)

    @Query(
        """
        SELECT h.id, h.word_id AS wordId, w.content AS headword, h.query_text AS queryText,
               h.direction, h.searched_at AS searchedAt
        FROM search_history h JOIN word w ON w.id = h.word_id
        ORDER BY h.searched_at DESC, h.id DESC LIMIT :limit
        """,
    )
    fun observeRecentSearches(limit: Int): Flow<List<SearchHistoryRow>>

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()
}

data class SearchSenseRow(
    val wordId: Long,
    val headword: String,
    val ipa: String,
    val meaningId: Long,
    val glossVi: String,
)

data class SearchHistoryRow(
    val id: Long,
    val wordId: Long,
    val headword: String,
    val queryText: String?,
    val direction: String,
    val searchedAt: Long,
)

data class WordWithMeanings(
    @Embedded val word: WordEntity,
    @Relation(entity = MeaningEntity::class, parentColumn = "id", entityColumn = "word_id")
    val meanings: List<MeaningWithDetails>,
)

data class MeaningWithTopics(
    @Embedded val meaning: MeaningEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(MeaningTopicEntity::class, parentColumn = "meaning_id", entityColumn = "topic_id"),
    )
    val topics: List<TopicEntity>,
)

data class MeaningWithDetails(
    @Embedded val sense: MeaningWithTopics,
    @Relation(parentColumn = "id", entityColumn = "meaning_id")
    val examples: List<ExampleEntity>,
)
