package com.group10.vocabulary.lists

import android.database.sqlite.SQLiteConstraintException
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.group10.vocabulary.data.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Migration1To2Test {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
    )

    @Test
    fun migrate1To2PreservesV1RowsAndCreatesV2TablesWithConstraints() {
        helper.createDatabase(DB_NAME, 1).use { v1Db ->
            v1Db.execSQL(
                """
                INSERT INTO word (id, content, headword_key, ipa)
                VALUES (42, 'itinerary', 'itinerary', '/aɪˈtɪnəreri/')
                """.trimIndent(),
            )
            v1Db.execSQL(
                """
                INSERT INTO meaning (id, word_id, part_of_speech, vietnamese_meaning, normalized_vi_meaning, is_primary, equivalent_glosses_json)
                VALUES (100, 42, 'noun', 'lịch trình', 'lich trinh', 1, '[]')
                """.trimIndent(),
            )
            v1Db.execSQL("INSERT INTO topic (id, name) VALUES (1, 'Travel')")
            v1Db.execSQL("INSERT INTO meaning_topic (meaning_id, topic_id) VALUES (100, 1)")
            v1Db.execSQL(
                """
                INSERT INTO example (id, meaning_id, english_sentence, vietnamese_translation)
                VALUES (200, 100, 'We checked our travel itinerary.', 'Chúng tôi đã xem lại lịch trình.')
                """.trimIndent(),
            )
            v1Db.execSQL(
                """
                INSERT INTO search_history (id, word_id, query_text, direction, searched_at)
                VALUES (7, 42, 'itiner', 'EN_TO_VI', 1700000000000)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(DB_NAME, 2, true, MIGRATION_1_2).use { v2Db ->
            v2Db.execSQL("PRAGMA foreign_keys = ON")

            v2Db.query("SELECT id, content, ipa FROM word WHERE id = 42").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(42L, cursor.getLong(0))
                assertEquals("itinerary", cursor.getString(1))
                assertEquals("/aɪˈtɪnəreri/", cursor.getString(2))
            }

            v2Db.query("SELECT id, query_text, word_id FROM search_history WHERE id = 7").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(7L, cursor.getLong(0))
                assertEquals("itiner", cursor.getString(1))
                assertEquals(42L, cursor.getLong(2))
            }

            v2Db.execSQL(
                """
                INSERT INTO vocabulary_playlist (id, name, name_key, created_at, updated_at)
                VALUES (1, 'Travel', 'travel', 1000, 1000)
                """.trimIndent(),
            )
            assertThrows(SQLiteConstraintException::class.java) {
                v2Db.execSQL(
                    """
                    INSERT INTO vocabulary_playlist (name, name_key, created_at, updated_at)
                    VALUES ('TRAVEL', 'travel', 2000, 2000)
                    """.trimIndent(),
                )
            }

            v2Db.execSQL(
                """
                INSERT INTO vocabulary_list_item (list_id, word_id, added_at)
                VALUES (1, 42, 1000)
                """.trimIndent(),
            )
            assertThrows(SQLiteConstraintException::class.java) {
                v2Db.execSQL(
                    """
                    INSERT INTO vocabulary_list_item (list_id, word_id, added_at)
                    VALUES (1, 42, 2000)
                    """.trimIndent(),
                )
            }

            v2Db.execSQL(
                """
                INSERT INTO space_repetition (word_id, box_number, next_review_date, last_reviewed_at, correct_streak)
                VALUES (42, 1, 20501, NULL, 0)
                """.trimIndent(),
            )

            // Deleting playlist cascades to vocabulary_list_item
            v2Db.execSQL("DELETE FROM vocabulary_playlist WHERE id = 1")
            v2Db.query("SELECT COUNT(*) FROM vocabulary_list_item").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    private companion object {
        const val DB_NAME = "migration-1-to-2-test.db"
    }
}

