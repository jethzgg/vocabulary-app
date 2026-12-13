package com.group10.vocabulary.lists

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.group10.vocabulary.data.AppDatabase
import com.group10.vocabulary.time.ClockProvider
import com.group10.vocabulary.time.ClockSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class WordListRepositoryTest {
    private lateinit var database: AppDatabase
    private lateinit var clock: MutableTestClock
    private lateinit var repository: WordListRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        clock = MutableTestClock(LocalDate.of(2026, 4, 15))
        repository = WordListRepository(database, clock)

        runBlocking {
            seedWords()
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun createListValidatesEmptyTooLongAndNormalizedDuplicates() = runBlocking {
        val emptyError = repository.createList("   ").exceptionOrNull() as? ListNameException
        assertEquals(ListNameProblem.EMPTY, emptyError?.problem)

        val tooLongError = repository.createList("a".repeat(41)).exceptionOrNull() as? ListNameException
        assertEquals(ListNameProblem.TOO_LONG, tooLongError?.problem)

        val createdId = repository.createList("  Đà Nẵng  ").getOrThrow()
        assertTrue(createdId > 0)
        assertEquals("Đà Nẵng", repository.observeListDetail(createdId).first()?.name)

        val duplicateError = repository.createList("đà nẵng").exceptionOrNull() as? ListNameException
        assertEquals(ListNameProblem.DUPLICATE, duplicateError?.problem)
    }

    @Test
    fun renameListUpdatesDisplaySpellingAndRejectsOtherListDuplicate() = runBlocking {
        val travelId = repository.createList("travel").getOrThrow()
        repository.createList("Exam Vocabulary").getOrThrow()

        // Same key with refined casing succeeds
        assertTrue(repository.renameList(travelId, "Travel").isSuccess)
        val detail = repository.observeListDetail(travelId).first()
        assertEquals("Travel", detail?.name)

        // Colliding with another list fails
        val duplicateError = repository.renameList(travelId, "  exam vocabulary ").exceptionOrNull() as? ListNameException
        assertEquals(ListNameProblem.DUPLICATE, duplicateError?.problem)
    }

    @Test
    fun addWordToListManagesBox1ScheduleAndDuplicateSavesIdempotently() = runBlocking {
        val travelId = repository.createList("Travel").getOrThrow()
        val examId = repository.createList("Exam Vocabulary").getOrThrow()

        val firstSave = repository.addWordToList(travelId, WORD_ITINERARY)
        assertEquals(SaveWordOutcome.ADDED_NEW_SCHEDULE, firstSave)
        val initialSchedule = database.listDao().getSchedule(WORD_ITINERARY)
        assertNotNull(initialSchedule)
        assertEquals(1, initialSchedule?.boxNumber)
        assertEquals(clock.snapshot().epochDay + 1L, initialSchedule?.nextReviewDate)
        assertEquals(0, initialSchedule?.correctStreak)
        assertNull(initialSchedule?.lastReviewedAt)

        // Duplicate save to same list is non-destructive
        val duplicateSave = repository.addWordToList(travelId, WORD_ITINERARY)
        assertEquals(SaveWordOutcome.ALREADY_IN_LIST, duplicateSave)

        // Simulate word promoted to Box 2 before adding to second list
        val promotedDue = clock.snapshot().epochDay + 5L
        database.listDao().deleteSchedule(WORD_ITINERARY)
        database.listDao().insertSchedule(
            SpaceRepetitionEntity(
                wordId = WORD_ITINERARY,
                boxNumber = 2,
                nextReviewDate = promotedDue,
                lastReviewedAt = clock.snapshot().epochMillis,
                correctStreak = 1,
            ),
        )

        val secondListSave = repository.addWordToList(examId, WORD_ITINERARY)
        assertEquals(SaveWordOutcome.ADDED_EXISTING_SCHEDULE, secondListSave)

        val persistedSchedule = database.listDao().getSchedule(WORD_ITINERARY)
        assertNotNull(persistedSchedule)
        assertEquals(2, persistedSchedule?.boxNumber)
        assertEquals(promotedDue, persistedSchedule?.nextReviewDate)
    }

    @Test
    fun removeWordAndDeleteListPreserveSharedSchedulesAndClearExclusiveOnes() = runBlocking {
        val listA = repository.createList("Travel").getOrThrow()
        val listB = repository.createList("Exam Vocabulary").getOrThrow()

        repository.addWordToList(listA, WORD_ITINERARY)
        repository.addWordToList(listB, WORD_ITINERARY)
        repository.addWordToList(listA, WORD_DEPARTURE)

        // Remove shared word from listA -> keeps schedule because listB still contains it
        repository.removeWordFromList(listA, WORD_ITINERARY)
        assertNotNull(database.listDao().getSchedule(WORD_ITINERARY))

        // Delete listB -> WORD_ITINERARY has no remaining lists -> schedule deleted
        repository.deleteList(listB)
        assertNull(database.listDao().getSchedule(WORD_ITINERARY))

        // Delete listA with exclusive WORD_DEPARTURE (while WORD_ITINERARY is also in listC)
        val listC = repository.createList("Favorites").getOrThrow()
        repository.addWordToList(listA, WORD_ITINERARY)
        repository.addWordToList(listC, WORD_ITINERARY)
        repository.deleteList(listA)

        assertNotNull(database.listDao().getSchedule(WORD_ITINERARY))
        assertNull(database.listDao().getSchedule(WORD_DEPARTURE))

        // Re-saving unscheduled word on a later day creates fresh Box 1 schedule at D' + 1
        clock.setLocalDate(LocalDate.of(2026, 4, 20))
        val resaved = repository.addWordToList(listC, WORD_DEPARTURE)
        assertEquals(SaveWordOutcome.ADDED_NEW_SCHEDULE, resaved)
        val freshSchedule = database.listDao().getSchedule(WORD_DEPARTURE)
        assertEquals(1, freshSchedule?.boxNumber)
        assertEquals(clock.snapshot().epochDay + 1L, freshSchedule?.nextReviewDate)
    }

    private fun seedWords() {
        val db = database.openHelper.writableDatabase
        db.execSQL(
            """
            INSERT INTO word (id, content, headword_key, ipa) VALUES
            ($WORD_ITINERARY, 'itinerary', 'itinerary', '/aɪˈtɪnəreri/'),
            ($WORD_DEPARTURE, 'departure', 'departure', '/dɪˈpɑːrtʃər/')
            """.trimIndent(),
        )
        db.execSQL(
            """
            INSERT INTO meaning (id, word_id, part_of_speech, vietnamese_meaning, normalized_vi_meaning, is_primary, equivalent_glosses_json) VALUES
            (10, $WORD_ITINERARY, 'noun', 'lịch trình', 'lich trinh', 1, '[]'),
            (11, $WORD_DEPARTURE, 'noun', 'sự khởi hành', 'su khoi hanh', 1, '[]')
            """.trimIndent(),
        )
        db.execSQL(
            """
            INSERT INTO example (id, meaning_id, english_sentence, vietnamese_translation) VALUES
            (20, 10, 'We checked our travel itinerary.', 'Chúng tôi đã xem lại lịch trình.'),
            (21, 11, 'Check your departure gate.', 'Hãy kiểm tra cổng khởi hành.')
            """.trimIndent(),
        )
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
        const val WORD_ITINERARY = 1L
        const val WORD_DEPARTURE = 2L
    }
}
