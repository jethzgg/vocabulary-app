package com.group10.vocabulary.lists

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ListDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPlaylist(playlist: VocabularyPlaylistEntity): Long

    @Query("SELECT id FROM vocabulary_playlist WHERE name_key = :nameKey")
    suspend fun findPlaylistIdByKey(nameKey: String): Long?

    @Query("SELECT COUNT(*) FROM vocabulary_playlist WHERE id = :listId")
    suspend fun playlistExists(listId: Long): Int

    @Query("UPDATE vocabulary_playlist SET name = :name, name_key = :nameKey, updated_at = :updatedAt WHERE id = :listId")
    suspend fun updatePlaylistName(listId: Long, name: String, nameKey: String, updatedAt: Long): Int

    @Query("DELETE FROM vocabulary_playlist WHERE id = :listId")
    suspend fun deletePlaylist(listId: Long): Int

    @Query("SELECT word_id FROM vocabulary_list_item WHERE list_id = :listId")
    suspend fun wordIdsInList(listId: Long): List<Long>

    /** Returns the new row id, or -1 when the (list, word) pair already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertListItem(item: VocabularyListItemEntity): Long

    @Query("DELETE FROM vocabulary_list_item WHERE list_id = :listId AND word_id = :wordId")
    suspend fun deleteListItem(listId: Long, wordId: Long): Int

    @Query("SELECT COUNT(*) FROM vocabulary_list_item WHERE word_id = :wordId")
    suspend fun membershipCount(wordId: Long): Int

    @Query("SELECT * FROM space_repetition WHERE word_id = :wordId")
    suspend fun getSchedule(wordId: Long): SpaceRepetitionEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSchedule(schedule: SpaceRepetitionEntity): Long

    @Query("DELETE FROM space_repetition WHERE word_id = :wordId")
    suspend fun deleteSchedule(wordId: Long): Int

    @Query(
        """
        DELETE FROM space_repetition
        WHERE word_id IN (:wordIds)
          AND word_id NOT IN (SELECT word_id FROM vocabulary_list_item)
        """,
    )
    suspend fun deleteSchedulesWithoutMembership(wordIds: List<Long>): Int

    @Query(
        """
        SELECT p.id AS id, p.name AS name, p.updated_at AS updatedAt,
               (SELECT COUNT(*) FROM vocabulary_list_item i WHERE i.list_id = p.id) AS wordCount
        FROM vocabulary_playlist p
        ORDER BY p.name_key, p.id
        """,
    )
    fun observeLists(): Flow<List<WordListSummary>>

    @Query("SELECT id, name FROM vocabulary_playlist WHERE id = :listId")
    fun observeListHeader(listId: Long): Flow<ListHeader?>

    @Query(
        """
        SELECT w.id AS wordId, w.content AS headword, w.ipa AS ipa,
               (SELECT m.vietnamese_meaning FROM meaning m
                WHERE m.word_id = w.id AND m.is_primary = 1 LIMIT 1) AS primaryGlossVi,
               i.added_at AS addedAt
        FROM vocabulary_list_item i JOIN word w ON w.id = i.word_id
        WHERE i.list_id = :listId
        ORDER BY i.added_at, w.id
        """,
    )
    fun observeListWords(listId: Long): Flow<List<ListWordRow>>

    @Query(
        """
        SELECT p.id AS listId, p.name AS name,
               EXISTS (SELECT 1 FROM vocabulary_list_item i
                       WHERE i.list_id = p.id AND i.word_id = :wordId) AS containsWord
        FROM vocabulary_playlist p
        ORDER BY p.name_key, p.id
        """,
    )
    fun observeMembership(wordId: Long): Flow<List<ListMembershipToggle>>

    @Query("SELECT * FROM space_repetition WHERE word_id = :wordId")
    fun observeSchedule(wordId: Long): Flow<SpaceRepetitionEntity?>
}

data class ListHeader(val id: Long, val name: String)
