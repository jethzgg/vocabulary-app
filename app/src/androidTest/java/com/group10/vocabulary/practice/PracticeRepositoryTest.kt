package com.group10.vocabulary.practice

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.group10.vocabulary.data.AppDatabase
import com.group10.vocabulary.dictionary.DictionaryRepository
import com.group10.vocabulary.lists.WordListRepository
import com.group10.vocabulary.time.ClockProvider
import com.group10.vocabulary.time.ClockSnapshot
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PracticeRepositoryTest {
    private lateinit var database: AppDatabase
    private lateinit var clock: CountingTestClock
    private lateinit var dictionary: DictionaryRepository
    private lateinit var wordLists: WordListRepository
    private lateinit var repository: PracticeRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        clock = CountingTestClock(LocalDate.of(2026, 4, 10))
        dictionary = DictionaryRepository(database) { clock.snapshot().epochMillis }
        wordLists = WordListRepository(database, clock)
        repository = PracticeRepository(database, dictionary, clock)

        runBlocking {
            seedEightWords()
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun recordAnswerIsIdempotentForDuplicateSessionAndWordWithoutExtraWritesOrClockSample() = runBlocking {
        val listId = wordLists.createList("Travel").getOrThrow()
        wordLists.addWordToList(listId, 1001L)
        wordLists.addWordToList(listId, 1002L)

        // Advance to D+1 so the first word is due
        clock.setLocalDate(LocalDate.of(2026, 4, 11))
        val session = repository.startFlashcardSession(listId, Random(1)).getOrThrow()
        val firstWordId = session.items[0].wordId

        clock.resetSnapshotCallCount()
        val first = repository.recordAnswer(
            session.sessionId,
            firstWordId,
            PracticeAnswer.FlashcardGrade(SelfAssessment.REMEMBERED),
        ).getOrThrow()

        assertFalse(first.wasDuplicate)
        assertEquals(1, clock.snapshotCallCount)
        assertEquals(1, first.correctAnswers)
        assertEquals(50, first.scorePercentage)

        val scheduleAfterFirst = database.practiceDao().getSchedule(firstWordId)
        assertEquals(2, scheduleAfterFirst?.boxNumber)
        assertEquals(1, scheduleAfterFirst?.correctStreak)

        // Duplicate tap on same (sessionId, wordId) must not sample clock or mutate DB
        val duplicate = repository.recordAnswer(
            session.sessionId,
            firstWordId,
            PracticeAnswer.FlashcardGrade(SelfAssessment.FORGOT),
        ).getOrThrow()

        assertTrue(duplicate.wasDuplicate)
        assertTrue(duplicate.isCorrect)
        assertEquals(SelfAssessment.REMEMBERED, duplicate.selfAssessment)
        assertEquals(1, duplicate.correctAnswers)
        assertEquals(50, duplicate.scorePercentage)
        assertEquals(1, clock.snapshotCallCount)
        assertEquals(1, database.practiceDao().countResultsForSession(session.sessionId))
        assertEquals(2, database.practiceDao().getSchedule(firstWordId)?.boxNumber)
    }

    @Test
    fun recordAnswerRejectsUnknownSessionUnknownWordFinishedSessionAbandonedSessionAndInvalidOption() = runBlocking {
        val listId = wordLists.createList("Travel").getOrThrow()
        wordLists.addWordToList(listId, 1001L)

        assertTrue(
            repository.recordAnswer(
                sessionId = 9999L,
                wordId = 1001L,
                answer = PracticeAnswer.FlashcardGrade(SelfAssessment.REMEMBERED),
            ).isFailure,
        )

        val quizSession = (repository.startQuizSession(listId, Random(3)) as StartQuizResult.Started).session
        assertTrue(
            repository.recordAnswer(
                sessionId = quizSession.sessionId,
                wordId = 1002L,
                answer = PracticeAnswer.QuizChoice("thẻ lên máy bay", "lịch trình chuyến đi", false),
            ).isFailure,
        )
        assertTrue(
            repository.recordAnswer(
                sessionId = quizSession.sessionId,
                wordId = 1001L,
                answer = PracticeAnswer.QuizChoice("không nằm trong lựa chọn", "lịch trình chuyến đi", false),
            ).isFailure,
        )

        assertTrue(
            repository.recordAnswer(
                sessionId = quizSession.sessionId,
                wordId = 1001L,
                answer = PracticeAnswer.FlashcardGrade(SelfAssessment.REMEMBERED),
            ).isFailure,
        )

        // Complete the 1-word quiz; duplicate works, while a new word on the finished session is rejected
        val question = (quizSession.items.single() as PracticeItemSnapshot.Quiz).question
        val finished = repository.recordAnswer(
            quizSession.sessionId,
            1001L,
            PracticeAnswer.QuizChoice(question.correctOptionText, question.correctOptionText, true),
        ).getOrThrow()
        assertTrue(finished.isSessionFinished)
        assertTrue(
            repository.recordAnswer(
                quizSession.sessionId,
                1001L,
                PracticeAnswer.QuizChoice(question.correctOptionText, question.correctOptionText, true),
            ).getOrThrow().wasDuplicate,
        )
        assertTrue(
            repository.recordAnswer(
                quizSession.sessionId,
                1002L,
                PracticeAnswer.QuizChoice(question.correctOptionText, question.correctOptionText, false),
            ).isFailure,
        )

        // Abandoned session rejects new answers
        val flashSession = repository.startFlashcardSession(listId, Random(5)).getOrThrow()
        repository.abandonSession(flashSession.sessionId)
        assertTrue(
            repository.recordAnswer(
                flashSession.sessionId,
                1001L,
                PracticeAnswer.FlashcardGrade(SelfAssessment.REMEMBERED),
            ).isFailure,
        )
        val persistedAbandoned = database.practiceDao().getSession(flashSession.sessionId)
        assertNull(persistedAbandoned?.finishedAt)
        assertEquals(0, database.practiceDao().countResultsForSession(flashSession.sessionId))
    }

    @Test
    fun recordAnswerSamplesClockOnceComputesHalfUpScoreAndSetsFinishedAtOnFinalAnswer() = runBlocking {
        // 3-word session: 2 / 3 -> 67% (HALF_UP)
        val threeList = wordLists.createList("Three").getOrThrow()
        listOf(1001L, 1002L, 1003L).forEach { wordLists.addWordToList(threeList, it) }

        clock.setLocalDate(LocalDate.of(2026, 4, 11))
        val threeSession = repository.startFlashcardSession(threeList, Random(2)).getOrThrow()

        clock.resetSnapshotCallCount()
        threeSession.items.forEachIndexed { index, item ->
            val grade = if (index < 2) SelfAssessment.REMEMBERED else SelfAssessment.FORGOT
            val res = repository.recordAnswer(
                threeSession.sessionId,
                item.wordId,
                PracticeAnswer.FlashcardGrade(grade),
            ).getOrThrow()
            assertEquals(index == 2, res.isSessionFinished)
        }
        assertEquals(3, clock.snapshotCallCount)

        val persistedThree = database.practiceDao().getSession(threeSession.sessionId)!!
        assertEquals(2, persistedThree.correctAnswers)
        assertEquals(67, persistedThree.score)
        assertEquals(clock.snapshot().epochMillis, persistedThree.finishedAt)
        val lastResult = database.practiceDao().getResultsForSession(threeSession.sessionId).last()
        assertEquals(persistedThree.finishedAt, lastResult.answeredAt)
        assertEquals(persistedThree.finishedAt, database.practiceDao().getSchedule(lastResult.wordId)?.lastReviewedAt)

        // 8-word session: 3 / 8 = 37.5% -> 38% (HALF_UP)
        val eightList = wordLists.createList("Eight").getOrThrow()
        (1001L..1008L).forEach { wordLists.addWordToList(eightList, it) }
        val eightSession = repository.startFlashcardSession(eightList, Random(4)).getOrThrow()
        eightSession.items.forEachIndexed { index, item ->
            val grade = if (index < 3) SelfAssessment.REMEMBERED else SelfAssessment.FORGOT
            repository.recordAnswer(
                eightSession.sessionId,
                item.wordId,
                PracticeAnswer.FlashcardGrade(grade),
            ).getOrThrow()
        }
        val persistedEight = database.practiceDao().getSession(eightSession.sessionId)!!
        assertEquals(3, persistedEight.correctAnswers)
        assertEquals(38, persistedEight.score)
    }

    @Test
    fun recordAnswerUpdatesDueScheduleViaLeitnerAndLeavesEarlyOrUnsavedWordUnchanged() = runBlocking {
        // Save on 2026-04-10 -> Box 1 due 2026-04-11
        val listId = wordLists.createList("Travel").getOrThrow()
        wordLists.addWordToList(listId, 1001L)
        val day0Due = LocalDate.of(2026, 4, 11).toEpochDay()

        // Same-day practice (2026-04-10) leaves schedule untouched
        val earlySession = repository.startFlashcardSession(listId, Random(1)).getOrThrow()
        repository.recordAnswer(
            earlySession.sessionId,
            1001L,
            PracticeAnswer.FlashcardGrade(SelfAssessment.FORGOT),
        ).getOrThrow()
        val afterEarly = database.practiceDao().getSchedule(1001L)!!
        assertEquals(1, afterEarly.boxNumber)
        assertEquals(0, afterEarly.correctStreak)
        assertEquals(day0Due, afterEarly.nextReviewDate)
        assertNull(afterEarly.lastReviewedAt)

        // Due on 2026-04-11, Remembered -> Box 2 due 2026-04-14
        clock.setLocalDate(LocalDate.of(2026, 4, 11))
        val day1Session = repository.startDailyReviewSession(listOf(1001L)).getOrThrow()
        repository.recordAnswer(
            day1Session.sessionId,
            1001L,
            PracticeAnswer.FlashcardGrade(SelfAssessment.REMEMBERED),
        ).getOrThrow()
        val afterDay1 = database.practiceDao().getSchedule(1001L)!!
        assertEquals(2, afterDay1.boxNumber)
        assertEquals(1, afterDay1.correctStreak)
        assertEquals(LocalDate.of(2026, 4, 14).toEpochDay(), afterDay1.nextReviewDate)

        // Due on 2026-04-14, Remembered -> Box 3 due 2026-04-21
        clock.setLocalDate(LocalDate.of(2026, 4, 14))
        val day4Session = repository.startDailyReviewSession(listOf(1001L)).getOrThrow()
        repository.recordAnswer(
            day4Session.sessionId,
            1001L,
            PracticeAnswer.FlashcardGrade(SelfAssessment.REMEMBERED),
        ).getOrThrow()
        val afterDay4 = database.practiceDao().getSchedule(1001L)!!
        assertEquals(3, afterDay4.boxNumber)
        assertEquals(2, afterDay4.correctStreak)
        assertEquals(LocalDate.of(2026, 4, 21).toEpochDay(), afterDay4.nextReviewDate)

        // Due on 2026-04-21, Remembered -> stays Box 3 due 2026-04-28
        clock.setLocalDate(LocalDate.of(2026, 4, 21))
        val day11Session = repository.startDailyReviewSession(listOf(1001L)).getOrThrow()
        repository.recordAnswer(
            day11Session.sessionId,
            1001L,
            PracticeAnswer.FlashcardGrade(SelfAssessment.REMEMBERED),
        ).getOrThrow()
        val afterDay11 = database.practiceDao().getSchedule(1001L)!!
        assertEquals(3, afterDay11.boxNumber)
        assertEquals(3, afterDay11.correctStreak)
        assertEquals(LocalDate.of(2026, 4, 28).toEpochDay(), afterDay11.nextReviewDate)

        // Due on 2026-04-28, Forgot -> reset Box 1 due 2026-04-29
        clock.setLocalDate(LocalDate.of(2026, 4, 28))
        val day18Session = repository.startDailyReviewSession(listOf(1001L)).getOrThrow()
        repository.recordAnswer(
            day18Session.sessionId,
            1001L,
            PracticeAnswer.FlashcardGrade(SelfAssessment.FORGOT),
        ).getOrThrow()
        val afterForgot = database.practiceDao().getSchedule(1001L)!!
        assertEquals(1, afterForgot.boxNumber)
        assertEquals(0, afterForgot.correctStreak)
        assertEquals(LocalDate.of(2026, 4, 29).toEpochDay(), afterForgot.nextReviewDate)

        // Unsaved word graded in Daily Review creates no schedule
        val unsavedSession = repository.startDailyReviewSession(listOf(1002L)).getOrThrow()
        repository.recordAnswer(
            unsavedSession.sessionId,
            1002L,
            PracticeAnswer.FlashcardGrade(SelfAssessment.REMEMBERED),
        ).getOrThrow()
        assertNull(database.practiceDao().getSchedule(1002L))
    }

    @Test
    fun recordAnswerRollsBackResultSessionAndScheduleOnWriteFailureAndAllowsRetry() = runBlocking {
        val listId = wordLists.createList("Travel").getOrThrow()
        wordLists.addWordToList(listId, 1001L)
        clock.setLocalDate(LocalDate.of(2026, 4, 11))

        val session = repository.startFlashcardSession(listId, Random(1)).getOrThrow()
        val db = database.openHelper.writableDatabase
        db.execSQL(
            """
            CREATE TRIGGER fail_schedule_update
            BEFORE UPDATE ON space_repetition
            BEGIN
                SELECT RAISE(ABORT, 'simulated schedule failure');
            END
            """.trimIndent(),
        )

        val failed = repository.recordAnswer(
            session.sessionId,
            1001L,
            PracticeAnswer.FlashcardGrade(SelfAssessment.REMEMBERED),
        )
        assertTrue(failed.isFailure)

        // Entire transaction rolled back: no result, session unfinished at 0/0, schedule still Box 1
        assertEquals(0, database.practiceDao().countResultsForSession(session.sessionId))
        val sessionAfterRollback = database.practiceDao().getSession(session.sessionId)!!
        assertEquals(0, sessionAfterRollback.correctAnswers)
        assertEquals(0, sessionAfterRollback.score)
        assertNull(sessionAfterRollback.finishedAt)
        assertEquals(1, database.practiceDao().getSchedule(1001L)?.boxNumber)

        // Remove failure trigger and verify retry commits cleanly (including final answer)
        db.execSQL("DROP TRIGGER fail_schedule_update")
        val retried = repository.recordAnswer(
            session.sessionId,
            1001L,
            PracticeAnswer.FlashcardGrade(SelfAssessment.REMEMBERED),
        ).getOrThrow()

        assertTrue(retried.isSessionFinished)
        assertEquals(1, retried.correctAnswers)
        assertEquals(100, retried.scorePercentage)
        assertEquals(2, database.practiceDao().getSchedule(1001L)?.boxNumber)
    }

    @Test
    fun startQuizSessionValidatesAllTargetsBeforeCreatingSessionAndSurvivesListRenameAndDelete() = runBlocking {
        // Verify empty list, 1-word dictionary fallback, 5-word rename/delete snapshot survival, and <2 meanings abort.
        val emptyListId = wordLists.createList("Empty").getOrThrow()
        assertEquals(StartQuizResult.EmptyList, repository.startQuizSession(emptyListId, Random(1)))
        assertEquals(0, database.practiceDao().countSessions())

        val soloListId = wordLists.createList("Solo").getOrThrow()
        wordLists.addWordToList(soloListId, 1001L)
        val soloStarted = repository.startQuizSession(soloListId, Random(7)) as StartQuizResult.Started
        val soloQuestion = (soloStarted.session.items.single() as PracticeItemSnapshot.Quiz).question
        assertEquals(4, soloQuestion.options.size)
        val soloResult = repository.recordAnswer(
            soloStarted.session.sessionId,
            1001L,
            PracticeAnswer.QuizChoice(soloQuestion.correctOptionText, soloQuestion.correctOptionText, true),
        ).getOrThrow()
        assertEquals(1, soloResult.correctAnswers)
        assertEquals(100, soloResult.scorePercentage)

        val travelListId = wordLists.createList("Travel").getOrThrow()
        (1001L..1005L).forEach { wordLists.addWordToList(travelListId, it) }
        val travelStarted = repository.startQuizSession(travelListId, Random(11)) as StartQuizResult.Started
        travelStarted.session.items.forEach { item ->
            val q = (item as PracticeItemSnapshot.Quiz).question
            repository.recordAnswer(
                travelStarted.session.sessionId,
                q.wordId,
                PracticeAnswer.QuizChoice(q.correctOptionText, q.correctOptionText, true),
            ).getOrThrow()
        }

        wordLists.renameList(travelListId, "Travel Renamed").getOrThrow()
        wordLists.deleteList(travelListId)

        val persistedTravel = database.practiceDao().getSession(travelStarted.session.sessionId)!!
        assertNull(persistedTravel.listId)
        assertEquals("Travel", persistedTravel.listNameSnapshot)
        assertEquals(100, persistedTravel.score)
        assertEquals(5, database.practiceDao().countResultsForSession(travelStarted.session.sessionId))

        // Delete all other words except 1001 so <2 distinct choices remain -> must create 0 new sessions
        val sessionsBeforeAbort = database.practiceDao().countSessions()
        database.openHelper.writableDatabase.execSQL("DELETE FROM word WHERE id != 1001")
        val aborted = repository.startQuizSession(soloListId, Random(1))
        assertEquals(StartQuizResult.InsufficientDistinctMeanings, aborted)
        assertEquals(sessionsBeforeAbort, database.practiceDao().countSessions())
    }

    @Test
    fun startDailyReviewSessionPreservesExactDueOrderAndHasNullList() = runBlocking {
        val orderedIds = listOf(1005L, 1001L, 1003L, 1001L)
        val session = repository.startDailyReviewSession(orderedIds).getOrThrow()

        assertEquals(PracticeType.DAILY_REVIEW, session.practiceType)
        assertNull(session.listId)
        assertNull(session.listNameSnapshot)
        assertEquals(listOf(1005L, 1001L, 1003L), session.items.map { it.wordId })

        val persisted = database.practiceDao().getSession(session.sessionId)!!
        assertNull(persisted.listId)
        assertNull(persisted.listNameSnapshot)
        assertEquals("DAILY_REVIEW", persisted.practiceType)
        assertEquals(3, persisted.totalQuestions)
    }

    private fun seedEightWords() {
        val db = database.openHelper.writableDatabase
        db.execSQL("INSERT INTO topic (id, name) VALUES (1, 'Travel'), (2, 'Work')")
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
            db.execSQL(
                "INSERT INTO word (id, content, headword_key, ipa) VALUES ($id, '$headword', '$headword', '/$headword/')",
            )
            val meaningId = id * 10 + 1
            db.execSQL(
                """
                INSERT INTO meaning (id, word_id, part_of_speech, vietnamese_meaning, normalized_vi_meaning, is_primary, equivalent_glosses_json)
                VALUES ($meaningId, $id, 'noun', '$glossVi', '$glossVi', 1, '[]')
                """.trimIndent(),
            )
            val topicId = if (idx < 7) 1L else 2L
            db.execSQL("INSERT INTO meaning_topic (meaning_id, topic_id) VALUES ($meaningId, $topicId)")
            val exampleId = meaningId * 10 + 1
            db.execSQL(
                """
                INSERT INTO example (id, meaning_id, english_sentence, vietnamese_translation)
                VALUES ($exampleId, $meaningId, 'Example sentence for $headword.', 'Ví dụ cho $headword.')
                """.trimIndent(),
            )
        }
    }

    private class CountingTestClock(
        private var date: LocalDate,
        private val zoneId: ZoneId = ZoneId.of("UTC"),
    ) : ClockProvider {
        private val dayKey = MutableStateFlow(date.toEpochDay())
        var snapshotCallCount: Int = 0
            private set

        fun setLocalDate(newDate: LocalDate) {
            date = newDate
            dayKey.value = newDate.toEpochDay()
        }

        fun resetSnapshotCallCount() {
            snapshotCallCount = 0
        }

        override fun snapshot(): ClockSnapshot {
            snapshotCallCount++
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
}
