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

@Database(
    entities = [
        WordEntity::class,
        MeaningEntity::class,
        ExampleEntity::class,
        TopicEntity::class,
        MeaningTopicEntity::class,
        SearchHistoryEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dictionaryDao(): DictionaryDao
}
