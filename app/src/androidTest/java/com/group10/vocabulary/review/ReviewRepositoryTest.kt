package com.group10.vocabulary.review

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.group10.vocabulary.data.AppDatabase
import com.group10.vocabulary.lists.SpaceRepetitionEntity
import com.group10.vocabulary.lists.WordListRepository
import com.group10.vocabulary.time.ClockProvider
import com.group10.vocabulary.time.ClockSnapshot
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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
class ReviewRepositoryTest {
    private lateinit var database: AppDatabase
    private lateinit var clock: MutableReviewClock
    private lateinit var wordLists: WordListRepository
    private lateinit var reviewRepository: ReviewRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        clock = MutableReviewClock(LocalDate.of(2026, 4, 15))
        wordLists = WordListRepository(database, clock)
        reviewRepository = ReviewRepository(database, clock)
        seedWords()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun emptyDatabaseReportsZeroSavedAndNullNextUpcomingDate() = runBlocking {
        val summary = reviewRepository.observeDueSummary().first()
        assertEquals(0, summary.totalSavedCount)
        assertEquals(0, summary.totalDueCount)
        assertEquals(0, summary.box1DueCount)
        assertEquals(0, summary.box2DueCount)
        assertEquals(0, summary.box3DueCount)
        assertTrue(summary.dueWords.isEmpty())
        assertNull(summary.nextUpcomingReviewDate)
        assertTrue(reviewRepository.snapshotDueWordIds().isEmpty())
    }

    @Test
    fun ordersQueueByDueDateBoxAndWordIdAndCountsBoxesAccurately() = runBlocking {
        val today = clock.snapshot().epochDay
        val dao = database.listDao()

        // Overdue Box 2 (due today - 2) -> #1
        dao.insertSchedule(SpaceRepetitionEntity(wordId = 1004L, boxNumber = 2, nextReviewDate = today - 2, lastReviewedAt = 1L, correctStreak = 1))
        // Overdue Box 1 (due today - 1) -> #2
        dao.insertSchedule(SpaceRepetitionEntity(wordId = 1003L, boxNumber = 1, nextReviewDate = today - 1, lastReviewedAt = 1L, correctStreak = 0))
        // Due today Box 1, wordId 1002 -> #4 (after 1001)
        dao.insertSchedule(SpaceRepetitionEntity(wordId = 1002L, boxNumber = 1, nextReviewDate = today, lastReviewedAt = null, correctStreak = 0))
        // Due today Box 1, wordId 1001 -> #3
        dao.insertSchedule(SpaceRepetitionEntity(wordId = 1001L, boxNumber = 1, nextReviewDate = today, lastReviewedAt = null, correctStreak = 0))
        // Due today Box 3 -> #5
        dao.insertSchedule(SpaceRepetitionEntity(wordId = 1005L, boxNumber = 3, nextReviewDate = today, lastReviewedAt = 1L, correctStreak = 2))
        // Future word (due today + 3) -> excluded from due queue, provides nextUpcomingReviewDate
        dao.insertSchedule(SpaceRepetitionEntity(wordId = 1006L, boxNumber = 2, nextReviewDate = today + 3, lastReviewedAt = 1L, correctStreak = 1))

        val summary = reviewRepository.observeDueSummary().first()
        val expectedOrder = listOf(1004L, 1003L, 1001L, 1002L, 1005L)

        assertEquals(6, summary.totalSavedCount)
        assertEquals(5, summary.totalDueCount)
        assertEquals(3, summary.box1DueCount)
        assertEquals(1, summary.box2DueCount)
        assertEquals(1, summary.box3DueCount)
        assertEquals(expectedOrder, summary.dueWords.map { it.wordId })
        assertEquals(expectedOrder, reviewRepository.snapshotDueWordIds())
        assertEquals(today + 3, summary.nextUpcomingReviewDate)
        assertTrue(summary.dueWords[0].isOverdue)
        assertTrue(summary.dueWords[1].isOverdue)
        assertEquals(false, summary.dueWords[2].isOverdue)
    }

    @Test
    fun deduplicatesWordSavedInMultipleListsAndRebindsWhenDayAdvances() = runBlocking {
        val travel = wordLists.createList("Travel").getOrThrow()
        val exam = wordLists.createList("Exam Vocabulary").getOrThrow()

        wordLists.addWordToList(travel, 1001L)
        wordLists.addWordToList(exam, 1001L)

        // Same day D: 1 saved word, 0 due, next upcoming = D + 1
        val dayD = clock.snapshot().epochDay
        val onSaveDay = reviewRepository.observeDueSummary().first()
        assertEquals(1, onSaveDay.totalSavedCount)
        assertEquals(0, onSaveDay.totalDueCount)
        assertEquals(dayD + 1L, onSaveDay.nextUpcomingReviewDate)

        // Advance day to D + 1: word 1001 appears exactly once even though it belongs to 2 lists
        clock.setLocalDate(LocalDate.of(2026, 4, 16))
        val nextDay = reviewRepository.observeDueSummary().first { it.effectiveEpochDay == dayD + 1L }
        assertEquals(1, nextDay.totalDueCount)
        assertEquals(1, nextDay.box1DueCount)
        assertEquals(listOf(1001L), nextDay.dueWords.map { it.wordId })
        assertEquals(listOf(1001L), reviewRepository.snapshotDueWordIds())
        assertNull(nextDay.nextUpcomingReviewDate)
    }

    private fun seedWords() {
        val db = database.openHelper.writableDatabase
        val entries = listOf(
            Triple(1001L, "itinerary", "lịch trình"),
            Triple(1002L, "boarding pass", "thẻ lên máy bay"),
            Triple(1003L, "luggage", "hành lý"),
            Triple(1004L, "accommodation", "chỗ ở"),
            Triple(1005L, "passport", "hộ chiếu"),
            Triple(1006L, "departure", "sự khởi hành"),
        )
        entries.forEachIndexed { index, (id, en, vi) ->
            db.execSQL(
                "INSERT INTO word (id, content, headword_key, ipa) VALUES ($id, '$en', '$en', '/ipa$index/')",
            )
            val meaningId = 2000L + index
            db.execSQL(
                """
                INSERT INTO meaning (id, word_id, part_of_speech, vietnamese_meaning, normalized_vi_meaning, is_primary, equivalent_glosses_json)
                VALUES ($meaningId, $id, 'noun', '$vi', '$vi', 1, '[]')
                """.trimIndent(),
            )
        }
    }

    private class MutableReviewClock(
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
            return ClockSnapshot.from(instant, zoneId, 0L)
        }

        override fun observeDayKey(): Flow<Long> = dayKey.asStateFlow()
    }
}
