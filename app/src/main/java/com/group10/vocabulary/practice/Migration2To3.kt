package com.group10.vocabulary.practice

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `practice_session` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `list_id` INTEGER,
                `list_name_snapshot` TEXT,
                `practice_type` TEXT NOT NULL,
                `total_questions` INTEGER NOT NULL,
                `correct_answers` INTEGER NOT NULL,
                `score` INTEGER NOT NULL,
                `started_at` INTEGER NOT NULL,
                `finished_at` INTEGER,
                FOREIGN KEY(`list_id`) REFERENCES `vocabulary_playlist`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_practice_session_list_id`
            ON `practice_session` (`list_id`)
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_practice_session_practice_type_finished_at`
            ON `practice_session` (`practice_type`, `finished_at`)
            """.trimIndent(),
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `practice_result` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `session_id` INTEGER NOT NULL,
                `word_id` INTEGER NOT NULL,
                `self_assessment` TEXT,
                `selected_option_text` TEXT,
                `correct_option_text` TEXT,
                `is_correct` INTEGER NOT NULL,
                `answered_at` INTEGER NOT NULL,
                FOREIGN KEY(`session_id`) REFERENCES `practice_session`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`word_id`) REFERENCES `word`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE UNIQUE INDEX IF NOT EXISTS `index_practice_result_session_id_word_id`
            ON `practice_result` (`session_id`, `word_id`)
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_practice_result_word_id`
            ON `practice_result` (`word_id`)
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_practice_result_answered_at`
            ON `practice_result` (`answered_at`)
            """.trimIndent(),
        )
    }
}
