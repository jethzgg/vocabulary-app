package com.group10.vocabulary.progress

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.group10.vocabulary.data.AppDatabase
import com.group10.vocabulary.dictionary.DictionaryRepository
import com.group10.vocabulary.lists.WordListRepository
import com.group10.vocabulary.practice.PracticeAnswer
import com.group10.vocabulary.practice.PracticeItemSnapshot
import com.group10.vocabulary.practice.PracticeRepository
import com.group10.vocabulary.practice.PracticeResultEntity
import com.group10.vocabulary.practice.PracticeSessionEntity
import com.group10.vocabulary.practice.PracticeType
import com.group10.vocabulary.practice.SelfAssessment
import com.group10.vocabulary.practice.StartQuizResult
import com.group10.vocabulary.time.ClockProvider
import com.group10.vocabulary.time.ClockSnapshot
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProgressRepositoryTest {
    private lateinit var database: AppDatabase
    private lateinit var clock: MutableTestClock
    private lateinit var dictionary: DictionaryRepository
    private lateinit var wordLists: WordListRepository
    private lateinit var practice: PracticeRepository
    private lateinit var progress: ProgressRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        clock = MutableTestClock(LocalDate.of(2026, 4, 10))
        dictionary = DictionaryRepository(database) { clock.snapshot().epochMillis }
        wordLists = WordListRepository(database, clock)
        practice = PracticeRepository(database, dictionary, clock)
        progress = ProgressRepository(database, clock)

        runBlocking {
            seedEightWords()
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun distinctWordsReviewedTodayVsAttemptsAllTimeCountAndDayRolloverRebind() = runBlocking {
        val listId = wordLists.createList("Travel").getOrThrow()
        wordLists.addWordToList(listId, 1001L)
        wordLists.addWordToList(listId, 1002L)

        // Practice 1001 via Flashcards on day D (early attempt)
        val flashSession = practice.startFlashcardSession(listId, Random(1)).getOrThrow()
        practice.recordAnswer(
            flashSession.sessionId,
            1001L,
            PracticeAnswer.FlashcardGrade(SelfAssessment.REMEMBERED),
        ).getOrThrow()

        // Practice 1001 via Quick Quiz on the same day D (solo list -> 1 question)
        val soloListId = wordLists.createList("Solo").getOrThrow()
        wordLists.addWordToList(soloListId, 1001L)
        val quiz = (practice.startQuizSession(soloListId, Random(2)) as StartQuizResult.Started).session
        val question = (quiz.items.single() as PracticeItemSnapshot.Quiz).question
        practice.recordAnswer(
            quiz.sessionId,
            1001L,
            PracticeAnswer.QuizChoice(question.correctOptionText, question.correctOptionText, true),
        ).getOrThrow()

        val dayD = progress.observeHomeProgress().first()
        assertEquals(LocalDate.of(2026, 4, 10), dayD.effectiveDate)
        assertEquals(0, dayD.wordsDueToday)
        assertEquals(1, dayD.wordsReviewedToday)
        assertEquals(2, dayD.todayAttempts)
        assertEquals(1, dayD.totalWordsReviewed)

        // Rollover to D+1: both saved words become due, today's counters reset to 0, all-time stays 1
        clock.setLocalDate(LocalDate.of(2026, 4, 11))
        val dayDPlus1 = progress.observeHomeProgress()
            .first { it.effectiveDate == LocalDate.of(2026, 4, 11) }
        assertEquals(2, dayDPlus1.wordsDueToday)
        assertEquals(0, dayDPlus1.wordsReviewedToday)
        assertEquals(0, dayDPlus1.todayAttempts)
        assertEquals(1, dayDPlus1.totalWordsReviewed)

        // Review 1002 on D+1 -> due drops to 1, reviewed today becomes 1, total reviewed becomes 2
        val reviewSession = practice.startDailyReviewSession(listOf(1002L)).getOrThrow()
        practice.recordAnswer(
            reviewSession.sessionId,
            1002L,
            PracticeAnswer.FlashcardGrade(SelfAssessment.REMEMBERED),
        ).getOrThrow()

        val afterReview = progress.observeHomeProgress().first()
        assertEquals(1, afterReview.wordsDueToday)
        assertEquals(1, afterReview.wordsReviewedToday)
        assertEquals(1, afterReview.todayAttempts)
        assertEquals(2, afterReview.totalWordsReviewed)
    }

    @Test
    fun recentQuizScoresReturnsTopFiveOrderedByFinishedAtDescIdDescAndExcludesAbandonedAndNonQuiz() = runBlocking {
        val dao = database.practiceDao()
        val baseTime = clock.snapshot().startOfDayMillis + 10_000L

        // Completed Flashcard & Daily Review must be excluded
        dao.insertSession(
            PracticeSessionEntity(
                listId = null,
                listNameSnapshot = "Flash",
                practiceType = PracticeType.FLASHCARD.name,
                totalQuestions = 1,
                correctAnswers = 1,
                score = 100,
                startedAt = baseTime,
                finishedAt = baseTime + 90_000L,
            ),
        )
        dao.insertSession(
            PracticeSessionEntity(
                listId = null,
                listNameSnapshot = null,
                practiceType = PracticeType.DAILY_REVIEW.name,
                totalQuestions = 1,
                correctAnswers = 1,
                score = 100,
                startedAt = baseTime,
                finishedAt = baseTime + 95_000L,
            ),
        )
        // Abandoned Quiz (finishedAt == null) must be excluded
        dao.insertSession(
            PracticeSessionEntity(
                listId = null,
                listNameSnapshot = "Abandoned",
                practiceType = PracticeType.QUIZ.name,
                totalQuestions = 5,
                correctAnswers = 2,
                score = 40,
                startedAt = baseTime,
                finishedAt = null,
            ),
        )

        // Insert 6 completed Quizzes; q5 and q6 share the same finishedAt to verify id DESC tie-break
        val q1 = dao.insertSession(
            PracticeSessionEntity(
                listId = null,
                listNameSnapshot = "Q1-Oldest",
                practiceType = PracticeType.QUIZ.name,
                totalQuestions = 5,
                correctAnswers = 1,
                score = 20,
                startedAt = baseTime,
                finishedAt = baseTime + 1_000L,
            ),
        )
        val q2 = dao.insertSession(
            PracticeSessionEntity(
                listId = null,
                listNameSnapshot = "Q2",
                practiceType = PracticeType.QUIZ.name,
                totalQuestions = 5,
                correctAnswers = 2,
                score = 40,
                startedAt = baseTime,
                finishedAt = baseTime + 2_000L,
            ),
        )
        val q3 = dao.insertSession(
            PracticeSessionEntity(
                listId = null,
                listNameSnapshot = "Q3",
                practiceType = PracticeType.QUIZ.name,
                totalQuestions = 5,
                correctAnswers = 3,
                score = 60,
                startedAt = baseTime,
                finishedAt = baseTime + 3_000L,
            ),
        )
        val q4 = dao.insertSession(
            PracticeSessionEntity(
                listId = null,
                listNameSnapshot = "Q4",
                practiceType = PracticeType.QUIZ.name,
                totalQuestions = 5,
                correctAnswers = 4,
                score = 80,
                startedAt = baseTime,
                finishedAt = baseTime + 4_000L,
            ),
        )
        val q5 = dao.insertSession(
            PracticeSessionEntity(
                listId = null,
                listNameSnapshot = "Q5-TieLowerId",
                practiceType = PracticeType.QUIZ.name,
                totalQuestions = 5,
                correctAnswers = 5,
                score = 100,
                startedAt = baseTime,
                finishedAt = baseTime + 5_000L,
            ),
        )
        val q6 = dao.insertSession(
            PracticeSessionEntity(
                listId = null,
                listNameSnapshot = "Q6-TieHigherId",
                practiceType = PracticeType.QUIZ.name,
                totalQuestions = 5,
                correctAnswers = 4,
                score = 80,
                startedAt = baseTime,
                finishedAt = baseTime + 5_000L,
            ),
        )

        val recent = progress.observeHomeProgress().first().recentQuizScores
        assertEquals(5, recent.size)
        assertEquals(listOf(q6, q5, q4, q3, q2), recent.map { it.sessionId })
        assertTrue(recent.none { it.sessionId == q1 || it.listNameSnapshot == "Abandoned" })
    }

    @Test
    fun completedQuizRetainsListNameSnapshotAfterRenameAndDelete() = runBlocking {
        val listId = wordLists.createList("Travel").getOrThrow()
        (1001L..1005L).forEach { wordLists.addWordToList(listId, it) }

        val started = (practice.startQuizSession(listId, Random(7)) as StartQuizResult.Started).session
        started.items.forEachIndexed { index, item ->
            val q = (item as PracticeItemSnapshot.Quiz).question
            val chosen = if (index < 4) {
                q.correctOptionText
            } else {
                q.options.first { it != q.correctOptionText }
            }
            practice.recordAnswer(
                started.sessionId,
                q.wordId,
                PracticeAnswer.QuizChoice(chosen, q.correctOptionText, index < 4),
            ).getOrThrow()
        }

        wordLists.renameList(listId, "Travel Essentials").getOrThrow()
        wordLists.deleteList(listId)

        val recent = progress.observeHomeProgress().first().recentQuizScores
        assertEquals(1, recent.size)
        val score = recent.single()
        assertEquals("Travel", score.listNameSnapshot)
        assertEquals(4, score.correctAnswers)
        assertEquals(5, score.totalQuestions)
        assertEquals(80, score.scorePercentage)
    }

    @Test
    fun dayWindowIsInclusiveAtStartOfDayAndExclusiveAtNextDayStart() = runBlocking {
        val dao = database.practiceDao()
        val snapD = clock.snapshot()

        val sBefore = dao.insertSession(
            PracticeSessionEntity(
                listId = null,
                listNameSnapshot = null,
                practiceType = PracticeType.DAILY_REVIEW.name,
                totalQuestions = 1,
                correctAnswers = 1,
                score = 100,
                startedAt = snapD.startOfDayMillis - 1L,
                finishedAt = snapD.startOfDayMillis - 1L,
            ),
        )
        val sStart = dao.insertSession(
            PracticeSessionEntity(
                listId = null,
                listNameSnapshot = null,
                practiceType = PracticeType.DAILY_REVIEW.name,
                totalQuestions = 1,
                correctAnswers = 1,
                score = 100,
                startedAt = snapD.startOfDayMillis,
                finishedAt = snapD.startOfDayMillis,
            ),
        )
        val sNext = dao.insertSession(
            PracticeSessionEntity(
                listId = null,
                listNameSnapshot = null,
                practiceType = PracticeType.DAILY_REVIEW.name,
                totalQuestions = 1,
                correctAnswers = 1,
                score = 100,
                startedAt = snapD.nextDayStartMillis,
                finishedAt = snapD.nextDayStartMillis,
            ),
        )

        dao.insertResult(
            PracticeResultEntity(
                sessionId = sBefore,
                wordId = 1001L,
                selfAssessment = SelfAssessment.REMEMBERED.name,
                selectedOptionText = null,
                correctOptionText = null,
                isCorrect = true,
                answeredAt = snapD.startOfDayMillis - 1L,
            ),
        )
        dao.insertResult(
            PracticeResultEntity(
                sessionId = sStart,
                wordId = 1002L,
                selfAssessment = SelfAssessment.REMEMBERED.name,
                selectedOptionText = null,
                correctOptionText = null,
                isCorrect = true,
                answeredAt = snapD.startOfDayMillis,
            ),
        )
        dao.insertResult(
            PracticeResultEntity(
                sessionId = sNext,
                wordId = 1003L,
                selfAssessment = SelfAssessment.REMEMBERED.name,
                selectedOptionText = null,
                correctOptionText = null,
                isCorrect = true,
                answeredAt = snapD.nextDayStartMillis,
            ),
        )

        val dayD = progress.observeHomeProgress().first()
        assertEquals(1, dayD.wordsReviewedToday)
        assertEquals(1, dayD.todayAttempts)
        assertEquals(3, dayD.totalWordsReviewed)

        clock.setLocalDate(LocalDate.of(2026, 4, 11))
        val dayDPlus1 = progress.observeHomeProgress()
            .first { it.effectiveDate == LocalDate.of(2026, 4, 11) }
        assertEquals(1, dayDPlus1.wordsReviewedToday)
        assertEquals(1, dayDPlus1.todayAttempts)
        assertEquals(3, dayDPlus1.totalWordsReviewed)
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
}
