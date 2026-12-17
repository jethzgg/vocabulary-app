package com.group10.vocabulary.integration

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.group10.vocabulary.data.AppDatabase
import com.group10.vocabulary.dictionary.DictionaryRepository
import com.group10.vocabulary.lists.MIGRATION_1_2
import com.group10.vocabulary.lists.WordListRepository
import com.group10.vocabulary.practice.MIGRATION_2_3
import com.group10.vocabulary.practice.PracticeAnswer
import com.group10.vocabulary.practice.PracticeItemSnapshot
import com.group10.vocabulary.practice.PracticeRepository
import com.group10.vocabulary.practice.PracticeSessionUiState
import com.group10.vocabulary.practice.PracticeSessionViewModel
import com.group10.vocabulary.practice.SelfAssessment
import com.group10.vocabulary.practice.StartQuizResult
import com.group10.vocabulary.progress.ProgressRepository
import com.group10.vocabulary.review.ReviewRepository
import com.group10.vocabulary.time.ClockProvider
import com.group10.vocabulary.time.ClockSnapshot
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PersistenceAndInterruptionTest {
    private lateinit var context: Context
    private lateinit var clock: MutableTestClock
    private var activeDb: AppDatabase? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(TEST_DB_NAME)
        clock = MutableTestClock(LocalDate.of(2026, 4, 10))
        val db = openDatabase()
        seedEightWords(db)
    }

    @After
    fun tearDown() {
        activeDb?.close()
        activeDb = null
        context.deleteDatabase(TEST_DB_NAME)
    }

    @Test
    fun midSessionTwoOfFiveForceStopRetainsTwoResultsLeavesThreeSchedulesUntouchedAndHidesPartialQuiz() = runBlocking {
        val db1 = requireNotNull(activeDb)
        val wordLists1 = WordListRepository(db1, clock)
        val practice1 = PracticeRepository(db1, DictionaryRepository(db1) { clock.snapshot().epochMillis }, clock)

        val listId = wordLists1.createList("Travel").getOrThrow()
        val travelIds = (1001L..1005L).toList()
        travelIds.forEach { wordLists1.addWordToList(listId, it) }

        // Advance to D+1 so all 5 words are due
        clock.setLocalDate(LocalDate.of(2026, 4, 11))
        val started = (practice1.startQuizSession(listId, Random(3)) as StartQuizResult.Started).session
        assertEquals(5, started.items.size)

        val answeredIds = mutableSetOf<Long>()
        started.items.take(2).forEachIndexed { idx, item ->
            val q = (item as PracticeItemSnapshot.Quiz).question
            val chosen = if (idx == 0) q.correctOptionText else q.options.first { it != q.correctOptionText }
            practice1.recordAnswer(
                started.sessionId,
                q.wordId,
                PracticeAnswer.QuizChoice(chosen, q.correctOptionText, idx == 0),
            ).getOrThrow()
            answeredIds += q.wordId
        }
        val thirdQuestion = (started.items[2] as PracticeItemSnapshot.Quiz).question

        // Simulate Force Stop by closing DB and discarding all in-memory repositories
        db1.close()
        activeDb = null

        val db2 = openDatabase()
        val practice2 = PracticeRepository(db2, DictionaryRepository(db2) { clock.snapshot().epochMillis }, clock)
        val progress2 = ProgressRepository(db2, clock)

        // 2 results persisted, 3 unanswered schedules still Box 1 due D+1, partial session absent from Recent quiz scores
        assertEquals(2, db2.practiceDao().countResultsForSession(started.sessionId))
        val persistedSession = db2.practiceDao().getSession(started.sessionId)!!
        assertNull(persistedSession.finishedAt)
        assertEquals(1, persistedSession.correctAnswers)

        val day1Due = LocalDate.of(2026, 4, 11).toEpochDay()
        travelIds.filter { it !in answeredIds }.forEach { wordId ->
            val schedule = db2.practiceDao().getSchedule(wordId)!!
            assertEquals(1, schedule.boxNumber)
            assertEquals(day1Due, schedule.nextReviewDate)
            assertNull(schedule.lastReviewedAt)
        }

        val homeState = progress2.observeHomeProgress().first()
        assertEquals(3, homeState.wordsDueToday)
        assertEquals(2, homeState.wordsReviewedToday)
        assertEquals(2, homeState.todayAttempts)
        assertTrue(homeState.recentQuizScores.isEmpty())

        // Old session snapshot is gone after Force Stop; attempting answer 3 is rejected
        assertTrue(
            practice2.recordAnswer(
                started.sessionId,
                thirdQuestion.wordId,
                PracticeAnswer.QuizChoice(
                    thirdQuestion.correctOptionText,
                    thirdQuestion.correctOptionText,
                    true,
                ),
            ).isFailure,
        )
    }

    @Test
    fun finalFiveOfFiveFeedbackForceStopBeforeSeeResultsPreservesCompletedScoreAcrossRelaunch() = runBlocking {
        val db1 = requireNotNull(activeDb)
        val wordLists1 = WordListRepository(db1, clock)
        val practice1 = PracticeRepository(db1, DictionaryRepository(db1) { clock.snapshot().epochMillis }, clock)

        val listId = wordLists1.createList("Travel").getOrThrow()
        (1001L..1005L).forEach { wordLists1.addWordToList(listId, it) }

        val vm = PracticeSessionViewModel(
            gateway = practice1,
            scopeOverride = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )
        vm.startQuiz(listId, Random(7))

        for (index in 0 until 5) {
            // Await the Active state: startQuiz/submitAnswer complete asynchronously.
            val active = vm.uiState.filterIsInstance<PracticeSessionUiState.Active>()
                .first { it.quizFeedback == null }
            val q = (active.currentItem as PracticeItemSnapshot.Quiz).question
            val chosen = if (index < 4) q.correctOptionText else q.options.first { it != q.correctOptionText }
            vm.selectQuizOption(chosen)
            // Wait for the answer commit before advancing, otherwise Next is a no-op.
            vm.uiState.filterIsInstance<PracticeSessionUiState.Active>()
                .first { it.quizFeedback != null }
            if (index < 4) {
                vm.proceedFromQuizFeedback()
            }
        }

        // Stopped right on final 5/5 feedback before tapping See Results
        val onFinalFeedback = vm.uiState.filterIsInstance<PracticeSessionUiState.Active>().first()
        assertTrue(onFinalFeedback.isFinalAnswerCommitted)
        assertTrue(onFinalFeedback.quizFeedback!!.isLastQuestion)

        // Simulate Force Stop and relaunch
        db1.close()
        activeDb = null

        val db2 = openDatabase()
        val progress2 = ProgressRepository(db2, clock)
        val recent = progress2.observeHomeProgress().first().recentQuizScores
        assertEquals(1, recent.size)
        val completed = recent.single()
        assertEquals("Travel", completed.listNameSnapshot)
        assertEquals(4, completed.correctAnswers)
        assertEquals(5, completed.totalQuestions)
        assertEquals(80, completed.scorePercentage)
    }

    @Test
    fun fullDailyReviewAndDemoClockCyclePersistsAcrossSimulatedForceStop() = runBlocking {
        val db1 = requireNotNull(activeDb)
        val wordLists1 = WordListRepository(db1, clock)
        val practice1 = PracticeRepository(db1, DictionaryRepository(db1) { clock.snapshot().epochMillis }, clock)
        val review1 = ReviewRepository(db1, clock)
        val progress1 = ProgressRepository(db1, clock)

        val listId = wordLists1.createList("Travel").getOrThrow()
        val ids = listOf(1001L, 1002L, 1003L)
        ids.forEach { wordLists1.addWordToList(listId, it) }

        // Day D: Flashcards + Quiz on same day -> 3 distinct words reviewed, 6 attempts, 0 due, Box 1 due D+1
        val flash = practice1.startFlashcardSession(listId, Random(1)).getOrThrow()
        flash.items.forEach { item ->
            practice1.recordAnswer(
                flash.sessionId,
                item.wordId,
                PracticeAnswer.FlashcardGrade(SelfAssessment.REMEMBERED),
            ).getOrThrow()
        }
        val quiz = (practice1.startQuizSession(listId, Random(2)) as StartQuizResult.Started).session
        quiz.items.forEach { item ->
            val q = (item as PracticeItemSnapshot.Quiz).question
            val isCorrect = q.wordId != 1002L
            val option = if (isCorrect) q.correctOptionText else q.options.first { it != q.correctOptionText }
            practice1.recordAnswer(
                quiz.sessionId,
                q.wordId,
                PracticeAnswer.QuizChoice(option, q.correctOptionText, isCorrect),
            ).getOrThrow()
        }

        val dayDProgress = progress1.observeHomeProgress().first()
        assertEquals(0, dayDProgress.wordsDueToday)
        assertEquals(3, dayDProgress.wordsReviewedToday)
        assertEquals(6, dayDProgress.todayAttempts)

        // Advance +1 day (D+1): due queue is 1001 -> 1002 -> 1003
        clock.setLocalDate(LocalDate.of(2026, 4, 11))
        val dueIds = review1.snapshotDueWordIds()
        assertEquals(listOf(1001L, 1002L, 1003L), dueIds)

        val dailySession = practice1.startDailyReviewSession(dueIds).getOrThrow()
        practice1.recordAnswer(dailySession.sessionId, 1001L, PracticeAnswer.FlashcardGrade(SelfAssessment.REMEMBERED)).getOrThrow()
        practice1.recordAnswer(dailySession.sessionId, 1002L, PracticeAnswer.FlashcardGrade(SelfAssessment.FORGOT)).getOrThrow()
        practice1.recordAnswer(dailySession.sessionId, 1003L, PracticeAnswer.FlashcardGrade(SelfAssessment.REMEMBERED)).getOrThrow()

        // Simulate Force Stop and reopen on D+1
        db1.close()
        activeDb = null

        val db2 = openDatabase()
        val progress2 = ProgressRepository(db2, clock)
        val afterRelaunch = progress2.observeHomeProgress().first()
        assertEquals(0, afterRelaunch.wordsDueToday)
        assertEquals(3, afterRelaunch.wordsReviewedToday)
        assertEquals(1, afterRelaunch.recentQuizScores.size)
        assertEquals(67, afterRelaunch.recentQuizScores.single().scorePercentage)

        val dayPlus4 = LocalDate.of(2026, 4, 14).toEpochDay()
        val dayPlus2 = LocalDate.of(2026, 4, 12).toEpochDay()
        assertEquals(2, db2.practiceDao().getSchedule(1001L)?.boxNumber)
        assertEquals(dayPlus4, db2.practiceDao().getSchedule(1001L)?.nextReviewDate)
        assertEquals(1, db2.practiceDao().getSchedule(1002L)?.boxNumber)
        assertEquals(dayPlus2, db2.practiceDao().getSchedule(1002L)?.nextReviewDate)
        assertEquals(2, db2.practiceDao().getSchedule(1003L)?.boxNumber)
        assertEquals(dayPlus4, db2.practiceDao().getSchedule(1003L)?.nextReviewDate)
    }

    private fun openDatabase(): AppDatabase {
        val db = Room.databaseBuilder(context, AppDatabase::class.java, TEST_DB_NAME)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        activeDb = db
        return db
    }

    private fun seedEightWords(db: AppDatabase) {
        val sqlite = db.openHelper.writableDatabase
        sqlite.execSQL("INSERT INTO topic (id, name) VALUES (1, 'Travel'), (2, 'Work')")
        val words = listOf(
            Triple(1001L, "itinerary", "lịch trình chuyến đi"),
            Triple(1002L, "boarding pass", "thẻ lên máy bay"),
            Triple(1003L, "luggage", "hành lý"),
            Triple(1004L, "accommodation", "chỗ ở"),
            Triple(1005L, "passport", "hộ chiếu"),
            Triple(1006L, "departure", "sự khởi hành"),
            Triple(1007L, "customs", "hải quan"),
            Triple(1008L, "deadline", "hạn chót"),
        )
        words.forEachIndexed { idx, (id, headword, glossVi) ->
            sqlite.execSQL(
                "INSERT INTO word (id, content, headword_key, ipa) VALUES ($id, '$headword', '$headword', '/$headword/')",
            )
            val meaningId = id * 10 + 1
            sqlite.execSQL(
                """
                INSERT INTO meaning (id, word_id, part_of_speech, vietnamese_meaning, normalized_vi_meaning, is_primary, equivalent_glosses_json)
                VALUES ($meaningId, $id, 'noun', '$glossVi', '$glossVi', 1, '[]')
                """.trimIndent(),
            )
            val topicId = if (idx < 7) 1L else 2L
            sqlite.execSQL("INSERT INTO meaning_topic (meaning_id, topic_id) VALUES ($meaningId, $topicId)")
            val exampleId = meaningId * 10 + 1
            sqlite.execSQL(
                """
                INSERT INTO example (id, meaning_id, english_sentence, vietnamese_translation)
                VALUES ($exampleId, $meaningId, 'Example sentence for $headword.', 'Ví dụ cho $headword.')
                """.trimIndent(),
            )
        }
    }

    private class MutableTestClock(
        private var date: LocalDate,
        private val zoneId: ZoneId = ZoneId.of("UTC"),
    ) : ClockProvider {
        private val dayKey = MutableStateFlow(date.toEpochDay())

        fun setLocalDate(newDate: LocalDate) {
            date = newDate
            dayKey.value = newDate.toEpochDay()
        }

        override fun snapshot(): ClockSnapshot {
            val instant = date.atTime(LocalTime.of(9, 0)).atZone(zoneId).toInstant()
            val startOfDay = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val nextDayStart = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            return ClockSnapshot(
                epochMillis = instant.toEpochMilli(),
                zoneId = zoneId,
                localDate = date,
                epochDay = date.toEpochDay(),
                startOfDayMillis = startOfDay,
                nextDayStartMillis = nextDayStart,
            )
        }

        override fun observeDayKey(): Flow<Long> = dayKey.asStateFlow()
    }

    private companion object {
        const val TEST_DB_NAME = "persistence-interruption-test.db"
    }
}
