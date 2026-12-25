package com.group10.vocabulary.data

import android.content.Context
import androidx.room.Room
import com.group10.vocabulary.BuildConfig
import com.group10.vocabulary.dictionary.DictionaryRepository
import com.group10.vocabulary.dictionary.DictionarySeedImporter
import com.group10.vocabulary.dictionary.SeedSource
import com.group10.vocabulary.lists.MIGRATION_1_2
import com.group10.vocabulary.lists.WordListRepository
import com.group10.vocabulary.practice.MIGRATION_2_3
import com.group10.vocabulary.practice.PracticeRepository
import com.group10.vocabulary.progress.ProgressRepository
import com.group10.vocabulary.review.ReviewRepository
import com.group10.vocabulary.time.ClockProvider
import com.group10.vocabulary.time.DebugOffsetClockProvider
import com.group10.vocabulary.time.PreferencesDayOffsetStore
import com.group10.vocabulary.time.SystemClockProvider

class AppContainer(context: Context) {
    private val applicationContext = context.applicationContext
    private val database = Room.databaseBuilder(applicationContext, AppDatabase::class.java, "vocabulary.db")
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
        .build()

    val preferences = UserPreferencesStore(applicationContext)
    private val systemClock = SystemClockProvider()
    val debugClock: DebugOffsetClockProvider? = if (BuildConfig.DEBUG) {
        DebugOffsetClockProvider(
            store = PreferencesDayOffsetStore(preferences),
            isDebug = true,
        )
    } else {
        null
    }
    val clock: ClockProvider = debugClock ?: systemClock
    val dictionary = DictionaryRepository(database) { clock.snapshot().epochMillis }
    val wordLists = WordListRepository(database, clock)
    val review = ReviewRepository(database, clock)
    val practice = PracticeRepository(database, dictionary, clock)
    val progress = ProgressRepository(database, clock)
    val dictionaryInitializer = DictionarySeedImporter(
        database,
        SeedSource {
            applicationContext.assets.open("dictionary_seed.json").bufferedReader().use { it.readText() }
        },
    )

    suspend fun initializeClock() {
        debugClock?.ensureLoaded()
    }

    fun refreshClock() {
        debugClock?.refreshDayKey() ?: systemClock.refreshDayKey()
    }
}
