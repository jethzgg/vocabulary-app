package com.group10.vocabulary.data

import android.content.Context
import androidx.room.Room
import com.group10.vocabulary.dictionary.DictionaryRepository
import com.group10.vocabulary.dictionary.DictionarySeedImporter
import com.group10.vocabulary.dictionary.SeedSource
import com.group10.vocabulary.lists.MIGRATION_1_2
import com.group10.vocabulary.lists.WordListRepository
import com.group10.vocabulary.time.ClockProvider
import com.group10.vocabulary.time.SystemClockProvider

class AppContainer(context: Context) {
    private val applicationContext = context.applicationContext
    private val database = Room.databaseBuilder(applicationContext, AppDatabase::class.java, "vocabulary.db")
        .addMigrations(MIGRATION_1_2)
        .build()

    val preferences = UserPreferencesStore(applicationContext)
    val clock: ClockProvider = SystemClockProvider()
    val dictionary = DictionaryRepository(database) { clock.snapshot().epochMillis }
    val wordLists = WordListRepository(database, clock)
    val dictionaryInitializer = DictionarySeedImporter(
        database,
        SeedSource {
            applicationContext.assets.open("dictionary_seed.json").bufferedReader().use { it.readText() }
        },
    )
}
