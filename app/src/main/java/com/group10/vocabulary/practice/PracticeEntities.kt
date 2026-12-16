package com.group10.vocabulary.practice

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.group10.vocabulary.dictionary.WordEntity
import com.group10.vocabulary.lists.VocabularyPlaylistEntity

@Entity(
    tableName = "practice_session",
    foreignKeys = [
        ForeignKey(
            entity = VocabularyPlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["list_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["list_id"]),
        Index(value = ["practice_type", "finished_at"]),
    ],
)
data class PracticeSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "list_id") val listId: Long?,
    @ColumnInfo(name = "list_name_snapshot") val listNameSnapshot: String?,
    @ColumnInfo(name = "practice_type") val practiceType: String,
    @ColumnInfo(name = "total_questions") val totalQuestions: Int,
    @ColumnInfo(name = "correct_answers") val correctAnswers: Int,
    val score: Int,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "finished_at") val finishedAt: Long?,
)

@Entity(
    tableName = "practice_result",
    foreignKeys = [
        ForeignKey(
            entity = PracticeSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = WordEntity::class,
            parentColumns = ["id"],
            childColumns = ["word_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["session_id", "word_id"], unique = true),
        Index(value = ["word_id"]),
        Index(value = ["answered_at"]),
    ],
)
data class PracticeResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "session_id") val sessionId: Long,
    @ColumnInfo(name = "word_id") val wordId: Long,
    @ColumnInfo(name = "self_assessment") val selfAssessment: String?,
    @ColumnInfo(name = "selected_option_text") val selectedOptionText: String?,
    @ColumnInfo(name = "correct_option_text") val correctOptionText: String?,
    @ColumnInfo(name = "is_correct") val isCorrect: Boolean,
    @ColumnInfo(name = "answered_at") val answeredAt: Long,
)
