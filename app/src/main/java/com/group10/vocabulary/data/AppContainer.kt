package com.group10.vocabulary.data

import android.content.Context
import androidx.room.Room
import com.group10.vocabulary.dictionary.DictionaryRepository
import com.group10.vocabulary.dictionary.DictionarySeedImporter
import com.group10.vocabulary.dictionary.SeedSource

class AppContainer(context: Context) {
    private val applicationContext = context.applicationContext
    private val database = Room.databaseBuilder(applicationContext, AppDatabase::class.java, "vocabulary.db").build()

    val preferences = UserPreferencesStore(applicationContext)
    val dictionary = DictionaryRepository(database)
    val dictionaryInitializer = DictionarySeedImporter(
        database,
        SeedSource {
            applicationContext.assets.open("dictionary_seed.json").bufferedReader().use { it.readText() }
        },
    )
}
