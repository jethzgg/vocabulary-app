package com.group10.vocabulary.dictionary

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.group10.vocabulary.data.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DictionaryDatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: AppDatabase
    private lateinit var repository: DictionaryRepository
    private lateinit var validJson: String

    @Before
    fun createDatabase() {
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = DictionaryRepository(database, nowMillis = { 42L })
        validJson = context.assets.open("dictionary_seed.json").bufferedReader().use { it.readText() }
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun invalidJsonMakesNoWritesAndRetryImportsOnlyOnce() = runBlocking {
        var json = validJson.replaceFirst("\"schemaVersion\"", "schemaVersion")
        val initializer = DictionarySeedImporter(database, SeedSource { json })

        initializer.ensureLoaded()
        assertTrue(initializer.state.value is DictionarySeedState.Error)
        assertEquals(0, database.dictionaryDao().wordCount())
        assertTrue(repository.observeTopics().first().isEmpty())

        json = validJson
        initializer.retry()
        initializer.ensureLoaded()
        assertEquals(DictionarySeedState.Ready, initializer.state.value)
        assertTrue(database.dictionaryDao().wordCount() in 60..80)
    }

    @Test
    fun databaseFailureAfterParentInsertRollsBackAndCanBeRetried() = runBlocking {
        val sqlite = database.openHelper.writableDatabase
        sqlite.execSQL(
            "CREATE TRIGGER fail_meaning BEFORE INSERT ON meaning " +
                "BEGIN SELECT RAISE(ABORT, 'test insert failure'); END",
        )
        val initializer = DictionarySeedImporter(database, SeedSource { validJson })

        initializer.ensureLoaded()
        assertTrue(initializer.state.value is DictionarySeedState.Error)
        assertEquals(0, database.dictionaryDao().wordCount())
        assertTrue(repository.observeTopics().first().isEmpty())

        sqlite.execSQL("DROP TRIGGER fail_meaning")
        initializer.retry()
        assertEquals(DictionarySeedState.Ready, initializer.state.value)
    }

    @Test
    fun searchFindsItineraryBothWaysAndTreatsWildcardsLiterally() = runBlocking {
        seed()
        assertEquals(1001L, repository.search("itiner", SearchDirection.EN_TO_VI, null).first().first().wordId)
        for (query in listOf("lịch trình", "lich trinh")) {
            assertEquals(1001L, repository.search(query, SearchDirection.VI_TO_EN, null).first().first().wordId)
        }
        for (direction in SearchDirection.entries) {
            for (query in listOf("zzzznotaword", "???", "%", "_")) {
                assertTrue(repository.search(query, direction, null).first().isEmpty())
            }
        }
    }

    @Test
    fun searchOrdersExactPrefixAndSubstringMatchesBeforeBreakingTiesByHeadword() = runBlocking {
        val entries = listOf(
            "bookmark" to "đánh dấu mốc",
            "marker" to "mốc",
            "mark" to "dấu mốc",
            "market" to "mốc",
            "a mark" to "mốc tham chiếu",
        )
        val dao = database.dictionaryDao()
        dao.insertWords(entries.mapIndexed { index, (word, _) ->
            WordEntity(index.toLong() + 1, word, word, "/test/")
        })
        dao.insertMeanings(entries.mapIndexed { index, (_, gloss) ->
            val id = index.toLong() + 1
            MeaningEntity(id, id, "noun", gloss, DictionaryTextNormalizer.vietnamese(gloss), true, "[]")
        })

        val english = repository.search("mark", SearchDirection.EN_TO_VI, null).first()
        val vietnamese = repository.search("mốc", SearchDirection.VI_TO_EN, null).first()

        assertEquals(listOf("mark", "marker", "market", "a mark", "bookmark"), english.map { it.headword })
        assertEquals(listOf("marker", "market", "a mark", "bookmark", "mark"), vietnamese.map { it.headword })
    }

    @Test
    fun aNonBlankQueryThatNormalizesToEmptyDoesNotBrowseTheCatalog() = runBlocking {
        seed()
        val results = repository.search("\u0301", SearchDirection.VI_TO_EN, null).first()
        assertTrue(results.isEmpty())
    }

    @Test
    fun topicFiltersMatchedSensesWhileDetailKeepsEverySense() = runBlocking {
        seed()
        val topics = repository.observeTopics().first()
        val travel = topics.single { it.name == "Travel" }
        val education = topics.single { it.name == "Education" }
        val result = repository.search("class", SearchDirection.EN_TO_VI, travel.id).first().single()
        val detail = checkNotNull(repository.getWordDetail(result.wordId).first())

        val travelSense = detail.meanings.single { travel in it.topics }
        assertEquals(listOf(travelSense.id), result.matchingMeaningIds)
        assertEquals(listOf(travelSense.glossVi), result.matchingGlossesVi)
        assertTrue(detail.meanings.any { education in it.topics })
    }

    @Test
    fun quizDataReturnsMainAndSecondarySensesAndRetainsCallerOrder() = runBlocking {
        seed()
        val classId = repository.search("class", SearchDirection.EN_TO_VI, null).first().single().wordId
        val words = repository.getQuizWordData(listOf(classId, 1001L, classId, Long.MAX_VALUE))

        assertEquals(listOf(classId, 1001L), words.map { it.wordId })
        assertEquals("hạng ghế", words.first().primaryGlossVi)
        assertEquals(listOf("lớp học"), words.first().secondaryGlossesVi)
        assertEquals(listOf("kế hoạch hành trình"), words.last().equivalentGlossesVi)
        val options = repository.getAllPrimaryMeanings()
        assertEquals(60, options.size)
        assertEquals(words.first().primaryTopicIds, options.single { it.wordId == classId }.topicIds)
    }

    @Test
    fun historyKeepsNewestFifteenEventsAtEqualTimestampsAndClearsOnlyHistory() = runBlocking {
        seed()
        assertTrue(repository.observeRecentSearches().first().isEmpty())
        repository.recordWordOpened(1001L, SearchDirection.EN_TO_VI, null)
        assertEquals(null, repository.observeRecentSearches().first().single().queryText)
        repeat(15) { repository.recordWordOpened(1001L, SearchDirection.VI_TO_EN, "query $it") }

        val history = repository.observeRecentSearches().first()
        assertEquals((14 downTo 0).map { "query $it" }, history.map { it.queryText })
        assertFalse(history.any { it.direction != SearchDirection.VI_TO_EN })
        repository.clearSearchHistory()
        assertTrue(repository.observeRecentSearches().first().isEmpty())
        assertNotNull(repository.getWordDetail(1001L).first())
    }

    @Test
    fun recordWordOpenedUsesInjectedClock() = runBlocking {
        val fixedRepository = DictionaryRepository(database, nowMillis = { 123_456L })
        seed()
        fixedRepository.recordWordOpened(1001L, SearchDirection.EN_TO_VI, null)

        // Fails if recordWordOpened falls back to System.currentTimeMillis instead of ClockProvider.
        assertEquals(123_456L, fixedRepository.observeRecentSearches().first().single().searchedAt)
    }

    private suspend fun seed() {
        val initializer = DictionarySeedImporter(database, SeedSource { validJson })
        initializer.ensureLoaded()
        assertEquals(DictionarySeedState.Ready, initializer.state.value)
    }
}
