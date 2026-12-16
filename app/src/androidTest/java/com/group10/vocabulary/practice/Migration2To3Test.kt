package com.group10.vocabulary.practice

import android.database.sqlite.SQLiteConstraintException
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.group10.vocabulary.data.AppDatabase
import com.group10.vocabulary.lists.MIGRATION_1_2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Migration2To3Test {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
    )

    @Test
    fun migrate2To3PreservesV1AndV2RowsAndCreatesV3TablesWithConstraints() {
        helper.createDatabase(DB_NAME_2_TO_3, 2).use { v2Db ->
            seedV1Rows(v2Db)
            v2Db.execSQL(
                """
                INSERT INTO vocabulary_playlist (id, name, name_key, created_at, updated_at)
                VALUES (1, 'Travel', 'travel', 1000, 1000)
                """.trimIndent(),
            )
            v2Db.execSQL(
                """
                INSERT INTO vocabulary_list_item (list_id, word_id, added_at)
                VALUES (1, 42, 1000)
                """.trimIndent(),
            )
            v2Db.execSQL(
                """
                INSERT INTO space_repetition (word_id, box_number, next_review_date, last_reviewed_at, correct_streak)
                VALUES (42, 1, 20501, NULL, 0)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(DB_NAME_2_TO_3, 3, true, MIGRATION_2_3).use { v3Db ->
            v3Db.execSQL("PRAGMA foreign_keys = ON")

            v3Db.query("SELECT id, content, ipa FROM word WHERE id = 42").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(42L, cursor.getLong(0))
                assertEquals("itinerary", cursor.getString(1))
                assertEquals("/aɪˈtɪnəreri/", cursor.getString(2))
            }
            v3Db.query("SELECT id, query_text, word_id FROM search_history WHERE id = 7").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(7L, cursor.getLong(0))
                assertEquals("itiner", cursor.getString(1))
                assertEquals(42L, cursor.getLong(2))
            }
            v3Db.query("SELECT id, name, name_key FROM vocabulary_playlist WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1L, cursor.getLong(0))
                assertEquals("Travel", cursor.getString(1))
                assertEquals("travel", cursor.getString(2))
            }
            v3Db.query("SELECT box_number, next_review_date, correct_streak FROM space_repetition WHERE word_id = 42").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
                assertEquals(20501L, cursor.getLong(1))
                assertEquals(0, cursor.getInt(2))
            }

            v3Db.execSQL(
                """
                INSERT INTO practice_session (id, list_id, list_name_snapshot, practice_type, total_questions, correct_answers, score, started_at, finished_at)
                VALUES (10, 1, 'Travel', 'QUIZ', 1, 1, 100, 1700000001000, 1700000002000)
                """.trimIndent(),
            )
            v3Db.execSQL(
                """
                INSERT INTO practice_result (id, session_id, word_id, self_assessment, selected_option_text, correct_option_text, is_correct, answered_at)
                VALUES (100, 10, 42, NULL, 'lịch trình', 'lịch trình', 1, 1700000002000)
                """.trimIndent(),
            )

            // Unique (session_id, word_id) constraint
            assertThrows(SQLiteConstraintException::class.java) {
                v3Db.execSQL(
                    """
                    INSERT INTO practice_result (session_id, word_id, self_assessment, selected_option_text, correct_option_text, is_correct, answered_at)
                    VALUES (10, 42, NULL, 'lịch trình', 'lịch trình', 1, 1700000003000)
                    """.trimIndent(),
                )
            }

            // Deleting playlist sets list_id to NULL while preserving snapshot & results
            v3Db.execSQL("DELETE FROM vocabulary_playlist WHERE id = 1")
            v3Db.query("SELECT list_id, list_name_snapshot FROM practice_session WHERE id = 10").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertTrue(cursor.isNull(0))
                assertEquals("Travel", cursor.getString(1))
            }
            v3Db.query("SELECT COUNT(*) FROM practice_result WHERE session_id = 10").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }

            // Deleting session cascades to practice_result
            v3Db.execSQL("DELETE FROM practice_session WHERE id = 10")
            v3Db.query("SELECT COUNT(*) FROM practice_result WHERE session_id = 10").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrate1To3ChainedPreservesV1RowsAndAllowsV2AndV3Operations() {
        helper.createDatabase(DB_NAME_1_TO_3, 1).use { v1Db ->
            seedV1Rows(v1Db)
        }

        helper.runMigrationsAndValidate(
            DB_NAME_1_TO_3,
            3,
            true,
            MIGRATION_1_2,
            MIGRATION_2_3,
        ).use { v3Db ->
            v3Db.execSQL("PRAGMA foreign_keys = ON")

            v3Db.query("SELECT id, content FROM word WHERE id = 42").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(42L, cursor.getLong(0))
                assertEquals("itinerary", cursor.getString(1))
            }
            v3Db.query("SELECT id, query_text FROM search_history WHERE id = 7").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(7L, cursor.getLong(0))
                assertEquals("itiner", cursor.getString(1))
            }

            v3Db.execSQL(
                """
                INSERT INTO vocabulary_playlist (id, name, name_key, created_at, updated_at)
                VALUES (2, 'Exam', 'exam', 1000, 1000)
                """.trimIndent(),
            )
            v3Db.execSQL(
                """
                INSERT INTO practice_session (id, list_id, list_name_snapshot, practice_type, total_questions, correct_answers, score, started_at, finished_at)
                VALUES (20, 2, 'Exam', 'FLASHCARD', 1, 0, 0, 1700000001000, NULL)
                """.trimIndent(),
            )
            v3Db.execSQL(
                """
                INSERT INTO practice_result (session_id, word_id, self_assessment, selected_option_text, correct_option_text, is_correct, answered_at)
                VALUES (20, 42, 'REMEMBERED', NULL, NULL, 1, 1700000002000)
                """.trimIndent(),
            )

            v3Db.query("SELECT finished_at FROM practice_session WHERE id = 20").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertNull(if (cursor.isNull(0)) null else cursor.getLong(0))
            }
            v3Db.query("SELECT self_assessment, is_correct FROM practice_result WHERE session_id = 20 AND word_id = 42").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("REMEMBERED", cursor.getString(0))
                assertEquals(1, cursor.getInt(1))
            }
        }
    }

    private fun seedV1Rows(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL(
            """
            INSERT INTO word (id, content, headword_key, ipa)
            VALUES (42, 'itinerary', 'itinerary', '/aɪˈtɪnəreri/')
            """.trimIndent(),
        )
        db.execSQL(
            """
            INSERT INTO meaning (id, word_id, part_of_speech, vietnamese_meaning, normalized_vi_meaning, is_primary, equivalent_glosses_json)
            VALUES (100, 42, 'noun', 'lịch trình', 'lich trinh', 1, '[]')
            """.trimIndent(),
        )
        db.execSQL("INSERT INTO topic (id, name) VALUES (1, 'Travel')")
        db.execSQL("INSERT INTO meaning_topic (meaning_id, topic_id) VALUES (100, 1)")
        db.execSQL(
            """
            INSERT INTO example (id, meaning_id, english_sentence, vietnamese_translation)
            VALUES (200, 100, 'We checked our travel itinerary.', 'Chúng tôi đã xem lại lịch trình.')
            """.trimIndent(),
        )
        db.execSQL(
            """
            INSERT INTO search_history (id, word_id, query_text, direction, searched_at)
            VALUES (7, 42, 'itiner', 'EN_TO_VI', 1700000000000)
            """.trimIndent(),
        )
    }

    private companion object {
        const val DB_NAME_2_TO_3 = "migration-2-to-3-test.db"
        const val DB_NAME_1_TO_3 = "migration-1-to-3-test.db"
    }
}
