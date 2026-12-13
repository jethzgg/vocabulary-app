package com.group10.vocabulary.lists

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `vocabulary_playlist` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `name_key` TEXT NOT NULL,
                `created_at` INTEGER NOT NULL,
                `updated_at` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE UNIQUE INDEX IF NOT EXISTS `index_vocabulary_playlist_name_key`
            ON `vocabulary_playlist` (`name_key`)
            """.trimIndent(),
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `vocabulary_list_item` (
                `list_id` INTEGER NOT NULL,
                `word_id` INTEGER NOT NULL,
                `added_at` INTEGER NOT NULL,
                PRIMARY KEY(`list_id`, `word_id`),
                FOREIGN KEY(`list_id`) REFERENCES `vocabulary_playlist`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`word_id`) REFERENCES `word`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_vocabulary_list_item_word_id`
            ON `vocabulary_list_item` (`word_id`)
            """.trimIndent(),
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `space_repetition` (
                `word_id` INTEGER NOT NULL,
                `box_number` INTEGER NOT NULL,
                `next_review_date` INTEGER NOT NULL,
                `last_reviewed_at` INTEGER,
                `correct_streak` INTEGER NOT NULL,
                PRIMARY KEY(`word_id`),
                FOREIGN KEY(`word_id`) REFERENCES `word`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_space_repetition_next_review_date`
            ON `space_repetition` (`next_review_date`)
            """.trimIndent(),
        )
    }
}
