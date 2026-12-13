package com.group10.vocabulary.lists

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.group10.vocabulary.dictionary.WordEntity

@Entity(
    tableName = "vocabulary_playlist",
    indices = [Index(value = ["name_key"], unique = true)],
)
data class VocabularyPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "name_key") val nameKey: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "vocabulary_list_item",
    primaryKeys = ["list_id", "word_id"],
    foreignKeys = [
        ForeignKey(
            entity = VocabularyPlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["list_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = WordEntity::class,
            parentColumns = ["id"],
            childColumns = ["word_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("word_id")],
)
data class VocabularyListItemEntity(
    @ColumnInfo(name = "list_id") val listId: Long,
    @ColumnInfo(name = "word_id") val wordId: Long,
    @ColumnInfo(name = "added_at") val addedAt: Long,
)

/**
 * One Leitner schedule per saved word, shared by every list that contains the word.
 * Box range (1..3) and non-negative streak are enforced by [LeitnerScheduleState] in the domain layer.
 */
@Entity(
    tableName = "space_repetition",
    foreignKeys = [ForeignKey(
        entity = WordEntity::class,
        parentColumns = ["id"],
        childColumns = ["word_id"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("next_review_date")],
)
data class SpaceRepetitionEntity(
    @PrimaryKey @ColumnInfo(name = "word_id") val wordId: Long,
    @ColumnInfo(name = "box_number") val boxNumber: Int,
    @ColumnInfo(name = "next_review_date") val nextReviewDate: Long,
    @ColumnInfo(name = "last_reviewed_at") val lastReviewedAt: Long?,
    @ColumnInfo(name = "correct_streak") val correctStreak: Int,
)
