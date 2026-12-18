package com.group10.vocabulary.data

import androidx.room.Database
import androidx.room.RoomDatabase
import com.group10.vocabulary.dictionary.DictionaryDao
import com.group10.vocabulary.dictionary.ExampleEntity
import com.group10.vocabulary.dictionary.MeaningEntity
import com.group10.vocabulary.dictionary.MeaningTopicEntity
import com.group10.vocabulary.dictionary.SearchHistoryEntity
import com.group10.vocabulary.dictionary.TopicEntity
import com.group10.vocabulary.dictionary.WordEntity
import com.group10.vocabulary.lists.ListDao
import com.group10.vocabulary.lists.SpaceRepetitionEntity
import com.group10.vocabulary.lists.VocabularyListItemEntity
import com.group10.vocabulary.lists.VocabularyPlaylistEntity
import com.group10.vocabulary.practice.PracticeDao
import com.group10.vocabulary.practice.PracticeResultEntity
import com.group10.vocabulary.practice.PracticeSessionEntity
import com.group10.vocabulary.progress.ProgressDao
import com.group10.vocabulary.review.ReviewDao

@Database(
    entities = [
        WordEntity::class,
        MeaningEntity::class,
        ExampleEntity::class,
        TopicEntity::class,
        MeaningTopicEntity::class,
        SearchHistoryEntity::class,
        VocabularyPlaylistEntity::class,
        VocabularyListItemEntity::class,
        SpaceRepetitionEntity::class,
        PracticeSessionEntity::class,
        PracticeResultEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dictionaryDao(): DictionaryDao
    abstract fun listDao(): ListDao
    abstract fun reviewDao(): ReviewDao
    abstract fun practiceDao(): PracticeDao
    abstract fun progressDao(): ProgressDao
}
