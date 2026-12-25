package com.group10.vocabulary.dictionary

import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.group10.vocabulary.MainActivity
import com.group10.vocabulary.data.AppDatabase
import com.group10.vocabulary.data.UserPreferencesStore
import com.group10.vocabulary.navigation.AppNavHost
import com.group10.vocabulary.ui.theme.VocabularyTheme
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DictionaryRecoveryTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: AppDatabase
    private lateinit var repository: DictionaryRepository
    private lateinit var validSeed: String
    private val models = ViewModelStore()

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = DictionaryRepository(database)
        validSeed = context.assets.open("dictionary_seed.json").bufferedReader().use { it.readText() }
    }

    @After
    fun tearDown() {
        compose.runOnUiThread { models.clear() }
        database.close()
    }

    @Test
    fun wordDetailWaitsForHistoryCommitAndIgnoresRepeatTapsAndNavigation() = runBlocking {
        showDictionaryApp()
        openDictionary()
        enterQuery("itiner")
        waitForText("itinerary")

        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val transaction = launch(Dispatchers.IO) {
            database.withTransaction {
                started.complete(Unit)
                release.await()
            }
        }
        try {
            withTimeout(5_000) { started.await() }
            compose.onNodeWithText("itinerary").performScrollTo().performClick()
            compose.onAllNodesWithText("Word Detail").assertCountEquals(0)
            compose.onNodeWithText("itinerary").performClick()
            compose.onNodeWithTag("tab_home").assertIsNotEnabled().performTouchInput { click() }
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.onAllNodesWithText("Word Detail").assertCountEquals(0)
            compose.onNode(hasText("Dictionary") and isSelected()).assertExists()
        } finally {
            release.complete(Unit)
            transaction.join()
        }

        waitForText("Word Detail")
        val event = repository.observeRecentSearches().first().single()
        assertEquals(1001L, event.wordId)
        assertEquals("itiner", event.queryText)
    }

    @Test
    fun backInSameUiTurnAsResultSelectionWaitsForHistoryCommit(): Unit = runBlocking {
        showDictionaryApp()
        openDictionary()
        enterQuery("itiner")
        waitForText("itinerary")

        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val transaction = launch(Dispatchers.IO) {
            database.withTransaction {
                started.complete(Unit)
                release.await()
            }
        }
        try {
            withTimeout(5_000) { started.await() }
            compose.onNodeWithText("itinerary").performScrollTo()
            val title = hasText("itinerary")
            val result = compose.onNode(
                hasClickAction() and (title or hasAnyDescendant(title)),
                useUnmergedTree = true,
            ).fetchSemanticsNode()
            val select = requireNotNull(result.config[SemanticsActions.OnClick].action)
            compose.runOnUiThread {
                assertTrue(select())
                compose.activity.onBackPressedDispatcher.onBackPressed()
            }
            compose.onNode(hasText("Dictionary") and isSelected()).assertExists()
            compose.onAllNodesWithText("Word Detail").assertCountEquals(0)
        } finally {
            release.complete(Unit)
            transaction.join()
        }

        waitForText("Word Detail")
        assertEquals(1001L, repository.observeRecentSearches().first().single().wordId)
        pressBack()
        compose.waitUntil(timeoutMillis = 8_000) {
            compose.onAllNodes(hasText("Dictionary") and isSelected()).fetchSemanticsNodes().isNotEmpty()
        }
        pressBack()
        waitForText("Open Dictionary")
        openDictionary()
        compose.onNode(hasText("Dictionary") and isSelected()).assertExists()
    }

    @Test
    fun completedOpenOutsideDictionaryDoesNotLockHomeNavigation(): Unit = runBlocking {
        val model = showDictionaryApp()
        waitForText("Open Dictionary")
        val direction = SearchDirection.EN_TO_VI
        val matches = repository.search("itiner", direction, null).first()

        compose.runOnUiThread {
            model.openResult(matches.single(), DictionarySearchState.Results(matches, "itiner", direction))
        }

        withTimeout(5_000) { repository.observeRecentSearches().first { it.isNotEmpty() } }
        compose.waitUntil(timeoutMillis = 5_000) { model.wordOpen.value == DictionaryWordOpen.Idle }
        compose.onAllNodesWithText("Word Detail").assertCountEquals(0)
        openDictionary()
        compose.onNode(hasText("Dictionary") and isSelected()).assertExists()
    }

    @Test
    fun failedHistoryWriteKeepsDictionaryOpenAndAllowsAnotherAttempt() = runBlocking {
        val model = showDictionaryApp()
        openDictionary()
        enterQuery("itiner")
        waitForText("itinerary")
        val sqlite = database.openHelper.writableDatabase
        sqlite.execSQL(
            "CREATE TRIGGER reject_history BEFORE INSERT ON search_history " +
                "BEGIN SELECT RAISE(ABORT, 'test history failure'); END",
        )

        compose.onNodeWithText("itinerary").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 8_000) { model.message.value == "Recent search could not be saved" }
        compose.onNode(hasText("Dictionary") and isSelected()).assertIsDisplayed()
        compose.onAllNodesWithText("Word Detail").assertCountEquals(0)
        assertEquals(0, repository.observeRecentSearches().first().size)

        sqlite.execSQL("DROP TRIGGER reject_history")
        compose.onNodeWithText("itinerary").performScrollTo().performClick()
        waitForText("Word Detail")
        assertEquals(1, repository.observeRecentSearches().first().size)
    }

    @Test
    fun selectingDirectionRecoversAfterFirstDataStoreReadFails() {
        val preferences = TestPreferences(failFirstRead = true)
        showDictionaryApp(preferences = preferences)
        openDictionary()
        compose.onNodeWithText("VI → EN", useUnmergedTree = true).performScrollTo().performClick()

        enterQuery("lich trinh")
        waitForText("itinerary")
        compose.onNodeWithText("itinerary").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun retryButtonLoadsCorrectedSeedAndUnlocksDictionary() {
        val seed = AtomicReference("{}")
        showDictionaryApp(source = SeedSource { seed.get() })
        waitForText("Dictionary could not be loaded")
        compose.onAllNodesWithText("Open Dictionary").assertCountEquals(0)
        seed.set(validSeed)
        compose.onNodeWithText("Retry").performClick()

        openDictionary()
        enterQuery("itiner")
        waitForText("itinerary")
    }

    private fun showDictionaryApp(
        preferences: DataStore<Preferences> = TestPreferences(),
        source: SeedSource = SeedSource { validSeed },
    ): DictionaryViewModel {
        val factory = viewModelFactory {
            initializer {
                DictionaryViewModel(repository, DictionarySeedImporter(database, source), UserPreferencesStore(preferences))
            }
        }
        return compose.runOnUiThread {
            val model = ViewModelProvider.create(models, factory)[DictionaryViewModel::class]
            compose.activity.setContent {
                VocabularyTheme { AppNavHost(model) }
            }
            model
        }
    }

    private fun pressBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
    }

    private fun openDictionary() {
        waitForText("Open Dictionary")
        compose.onNodeWithText("Open Dictionary").performClick()
    }

    private fun enterQuery(query: String) {
        waitForText("Search words")
        compose.onNodeWithText("Search words").performScrollTo().performTextReplacement(query)
    }

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 8_000) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }
}

private class TestPreferences(failFirstRead: Boolean = false) : DataStore<Preferences> {
    private val failRead = AtomicBoolean(failFirstRead)
    private val values = MutableStateFlow(emptyPreferences())

    override val data: Flow<Preferences> = flow {
        if (failRead.getAndSet(false)) throw IOException("Injected preferences read failure")
        emitAll(values)
    }

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
        transform(values.value).also { values.value = it }
}
