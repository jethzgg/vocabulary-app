package com.group10.vocabulary.lists

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.group10.vocabulary.data.AppDatabase
import com.group10.vocabulary.practice.ActivePracticeSession
import com.group10.vocabulary.practice.INSUFFICIENT_QUIZ_MEANINGS_MESSAGE
import com.group10.vocabulary.practice.PracticeAnswer
import com.group10.vocabulary.practice.PracticeSessionGateway
import com.group10.vocabulary.practice.RecordAnswerResult
import com.group10.vocabulary.practice.StartQuizResult
import com.group10.vocabulary.time.SystemClockProvider
import com.group10.vocabulary.ui.theme.VocabularyTheme
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ListDetailQuickQuizGuardTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var database: AppDatabase
    private lateinit var wordLists: WordListRepository
    private var listId: Long = 0L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        wordLists = WordListRepository(database, SystemClockProvider())

        runBlocking {
            val db = database.openHelper.writableDatabase
            db.execSQL(
                "INSERT INTO word (id, content, headword_key, ipa) VALUES (1001, 'itinerary', 'itinerary', '/aɪˈtɪn.ər.ər.i/')",
            )
            db.execSQL(
                """
                INSERT INTO meaning (id, word_id, part_of_speech, vietnamese_meaning, normalized_vi_meaning, is_primary, equivalent_glosses_json)
                VALUES (10011, 1001, 'noun', 'lịch trình chuyến đi', 'lich trinh chuyen di', 1, '[]')
                """.trimIndent(),
            )
            listId = wordLists.createList("Travel").getOrThrow()
            wordLists.addWordToList(listId, 1001L)
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun quickQuizInsufficientMeaningsShowsRequiredErrorAndDoesNotNavigate() {
        val gateway = FakeQuizGateway(nextQuizResult = StartQuizResult.InsufficientDistinctMeanings)
        val viewModel = ListDetailViewModel(listId, wordLists, gateway)
        val navigatedSessions = mutableListOf<Pair<Long, Long>>()

        compose.setContent {
            VocabularyTheme {
                ListDetailScreen(
                    viewModel = viewModel,
                    navigateBack = {},
                    onOpenWord = {},
                    onOpenDictionary = {},
                    onQuizSessionStarted = { id, sessionId -> navigatedSessions += id to sessionId },
                )
            }
        }

        waitForText("Quick Quiz")
        compose.onNodeWithText("Quick Quiz").performClick()

        waitForText(INSUFFICIENT_QUIZ_MEANINGS_MESSAGE)
        compose.onNodeWithText(INSUFFICIENT_QUIZ_MEANINGS_MESSAGE).assertIsDisplayed()
        assertTrue(navigatedSessions.isEmpty())
    }

    @Test
    fun quickQuizLaunchFailureShowsErrorNoticeWithoutCrashing() {
        val gateway = FakeQuizGateway(throwOnQuizStart = IllegalStateException("Quiz generation failed"))
        val viewModel = ListDetailViewModel(listId, wordLists, gateway)
        val navigatedSessions = mutableListOf<Pair<Long, Long>>()

        compose.setContent {
            VocabularyTheme {
                ListDetailScreen(
                    viewModel = viewModel,
                    navigateBack = {},
                    onOpenWord = {},
                    onOpenDictionary = {},
                    onQuizSessionStarted = { id, sessionId -> navigatedSessions += id to sessionId },
                )
            }
        }

        waitForText("Quick Quiz")
        compose.onNodeWithText("Quick Quiz").performClick()

        waitForText("Quiz generation failed")
        compose.onNodeWithText("Quiz generation failed").assertIsDisplayed()
        compose.onNodeWithText("Quick Quiz").assertIsEnabled()
        assertTrue(navigatedSessions.isEmpty())
    }

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 8_000) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private class FakeQuizGateway(
        private val nextQuizResult: StartQuizResult = StartQuizResult.InsufficientDistinctMeanings,
        private val throwOnQuizStart: Throwable? = null,
    ) : PracticeSessionGateway {
        override suspend fun startFlashcardSession(listId: Long): Result<ActivePracticeSession> =
            Result.failure(UnsupportedOperationException())

        override suspend fun startQuizSession(listId: Long, random: Random): StartQuizResult {
            throwOnQuizStart?.let { throw it }
            return nextQuizResult
        }

        override suspend fun startDailyReviewSession(orderedDueWordIds: List<Long>): Result<ActivePracticeSession> =
            Result.failure(UnsupportedOperationException())

        override suspend fun recordAnswer(
            sessionId: Long,
            wordId: Long,
            answer: PracticeAnswer,
        ): Result<RecordAnswerResult> = Result.failure(UnsupportedOperationException())

        override suspend fun abandonSession(sessionId: Long) = Unit
    }
}
