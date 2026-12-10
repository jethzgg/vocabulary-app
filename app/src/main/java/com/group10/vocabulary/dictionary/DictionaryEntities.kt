package com.group10.vocabulary.dictionary

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "word", indices = [Index(value = ["headword_key"], unique = true)])
data class WordEntity(
    @PrimaryKey val id: Long,
    val content: String,
    @ColumnInfo(name = "headword_key") val headwordKey: String,
    val ipa: String,
)

@Entity(
    tableName = "meaning",
    foreignKeys = [ForeignKey(
        entity = WordEntity::class,
        parentColumns = ["id"],
        childColumns = ["word_id"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("word_id"), Index("normalized_vi_meaning")],
)
data class MeaningEntity(
    @PrimaryKey val id: Long,
    @ColumnInfo(name = "word_id") val wordId: Long,
    @ColumnInfo(name = "part_of_speech") val partOfSpeech: String,
    @ColumnInfo(name = "vietnamese_meaning") val glossVi: String,
    @ColumnInfo(name = "normalized_vi_meaning") val normalizedViMeaning: String,
    @ColumnInfo(name = "is_primary") val isPrimary: Boolean,
    @ColumnInfo(name = "equivalent_glosses_json") val equivalentGlossesJson: String,
)

@Entity(
    tableName = "example",
    foreignKeys = [ForeignKey(
        entity = MeaningEntity::class,
        parentColumns = ["id"],
        childColumns = ["meaning_id"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("meaning_id")],
)
data class ExampleEntity(
    @PrimaryKey val id: Long,
    @ColumnInfo(name = "meaning_id") val meaningId: Long,
    @ColumnInfo(name = "english_sentence") val sentenceEn: String,
    @ColumnInfo(name = "vietnamese_translation") val translationVi: String?,
)

@Entity(tableName = "topic", indices = [Index(value = ["name"], unique = true)])
data class TopicEntity(@PrimaryKey val id: Long, val name: String)

@Entity(
    tableName = "meaning_topic",
    primaryKeys = ["meaning_id", "topic_id"],
    foreignKeys = [
        ForeignKey(
            entity = MeaningEntity::class,
            parentColumns = ["id"],
            childColumns = ["meaning_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TopicEntity::class,
            parentColumns = ["id"],
            childColumns = ["topic_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("topic_id")],
)
data class MeaningTopicEntity(
    @ColumnInfo(name = "meaning_id") val meaningId: Long,
    @ColumnInfo(name = "topic_id") val topicId: Long,
)

@Entity(
    tableName = "search_history",
    foreignKeys = [ForeignKey(
        entity = WordEntity::class,
        parentColumns = ["id"],
        childColumns = ["word_id"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("searched_at"), Index("word_id")],
)
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "word_id") val wordId: Long,
    @ColumnInfo(name = "query_text") val queryText: String?,
    val direction: String,
    @ColumnInfo(name = "searched_at") val searchedAt: Long,
)
