package com.group10.vocabulary.lists

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.group10.vocabulary.data.AppDatabase
import com.group10.vocabulary.review.LeitnerEngine
import com.group10.vocabulary.time.ClockProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Manages personal vocabulary playlists, membership toggles, and synchronized
 * initial Leitner schedule lifecycle across atomic Room transactions.
 */
class WordListRepository(
    private val database: AppDatabase,
    private val clock: ClockProvider,
) {
    private val dao = database.listDao()

    fun observeLists(): Flow<List<WordListSummary>> = dao.observeLists()

    fun observeListDetail(listId: Long): Flow<WordListDetail?> =
        combine(dao.observeListHeader(listId), dao.observeListWords(listId)) { header, words ->
            header?.let {
                WordListDetail(
                    id = it.id,
                    name = it.name,
                    words = words,
                )
            }
        }

    fun observeListMembershipForWord(wordId: Long): Flow<List<ListMembershipToggle>> =
        dao.observeMembership(wordId)

    fun observeSchedule(wordId: Long): Flow<SpaceRepetitionEntity?> =
        dao.observeSchedule(wordId)

    suspend fun createList(rawName: String): Result<Long> {
        val valid = validateName(rawName).getOrElse { return Result.failure(it) }
        return try {
            val id = database.withTransaction {
                if (dao.findPlaylistIdByKey(valid.nameKey) != null) {
                    throw ListNameException(
                        ListNameProblem.DUPLICATE,
                        "A list named \"${valid.displayName}\" already exists.",
                    )
                }
                val now = clock.snapshot().epochMillis
                dao.insertPlaylist(
                    VocabularyPlaylistEntity(
                        name = valid.displayName,
                        nameKey = valid.nameKey,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
            }
            Result.success(id)
        } catch (error: ListNameException) {
            Result.failure(error)
        } catch (_: SQLiteConstraintException) {
            Result.failure(
                ListNameException(
                    ListNameProblem.DUPLICATE,
                    "A list named \"${valid.displayName}\" already exists.",
                ),
            )
        }
    }

    suspend fun renameList(listId: Long, rawName: String): Result<Unit> {
        val valid = validateName(rawName).getOrElse { return Result.failure(it) }
        return try {
            database.withTransaction {
                if (dao.playlistExists(listId) == 0) {
                    throw ListNotFoundException(listId)
                }
                val existingId = dao.findPlaylistIdByKey(valid.nameKey)
                if (existingId != null && existingId != listId) {
                    throw ListNameException(
                        ListNameProblem.DUPLICATE,
                        "A list named \"${valid.displayName}\" already exists.",
                    )
                }
                val now = clock.snapshot().epochMillis
                dao.updatePlaylistName(
                    listId = listId,
                    name = valid.displayName,
                    nameKey = valid.nameKey,
                    updatedAt = now,
                )
            }
            Result.success(Unit)
        } catch (error: ListNameException) {
            Result.failure(error)
        } catch (error: ListNotFoundException) {
            Result.failure(error)
        } catch (_: SQLiteConstraintException) {
            Result.failure(
                ListNameException(
                    ListNameProblem.DUPLICATE,
                    "A list named \"${valid.displayName}\" already exists.",
                ),
            )
        }
    }

    suspend fun addWordToList(listId: Long, wordId: Long): SaveWordOutcome =
        database.withTransaction {
            if (dao.playlistExists(listId) == 0) {
                throw ListNotFoundException(listId)
            }
            val nowSnapshot = clock.snapshot()
            val insertedRowId = dao.insertListItem(
                VocabularyListItemEntity(
                    listId = listId,
                    wordId = wordId,
                    addedAt = nowSnapshot.epochMillis,
                ),
            )
            if (insertedRowId == -1L) {
                return@withTransaction SaveWordOutcome.ALREADY_IN_LIST
            }

            if (dao.getSchedule(wordId) != null) {
                return@withTransaction SaveWordOutcome.ADDED_EXISTING_SCHEDULE
            }

            val initial = LeitnerEngine.initialSchedule(nowSnapshot)
            dao.insertSchedule(
                SpaceRepetitionEntity(
                    wordId = wordId,
                    boxNumber = initial.boxNumber,
                    nextReviewDate = initial.nextReviewDate,
                    lastReviewedAt = initial.lastReviewedAt,
                    correctStreak = initial.correctStreak,
                ),
            )
            SaveWordOutcome.ADDED_NEW_SCHEDULE
        }

    suspend fun removeWordFromList(listId: Long, wordId: Long) {
        database.withTransaction {
            val deleted = dao.deleteListItem(listId, wordId)
            if (deleted > 0 && dao.membershipCount(wordId) == 0) {
                dao.deleteSchedule(wordId)
            }
        }
    }

    suspend fun deleteList(listId: Long) {
        database.withTransaction {
            val affectedWordIds = dao.wordIdsInList(listId)
            dao.deletePlaylist(listId)
            if (affectedWordIds.isNotEmpty()) {
                affectedWordIds.chunked(SQLITE_BIND_PARAM_LIMIT).forEach { chunk ->
                    dao.deleteSchedulesWithoutMembership(chunk)
                }
            }
        }
    }

    private fun validateName(rawName: String): Result<ListNameResult.Valid> =
        when (val result = ListNameNormalizer.normalize(rawName)) {
            is ListNameResult.Valid -> Result.success(result)
            ListNameResult.Empty -> Result.failure(
                ListNameException(
                    ListNameProblem.EMPTY,
                    "List name cannot be empty.",
                ),
            )
            is ListNameResult.TooLong -> Result.failure(
                ListNameException(
                    ListNameProblem.TOO_LONG,
                    "List name must be at most ${result.maxCodePoints} characters.",
                ),
            )
        }

    private companion object {
        const val SQLITE_BIND_PARAM_LIMIT = 900
    }
}
