package com.group10.vocabulary.review

import com.group10.vocabulary.time.FixedClockProvider
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LeitnerEngineTest {

    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")

    @Test
    fun initialSchedule_startsInBox1DueTomorrowWithNullLastReviewed() {
        val clock = FixedClockProvider(LocalDate.of(2026, 4, 10), LocalTime.of(10, 0), zone)

        val initial = LeitnerEngine.initialSchedule(clock.snapshot())

        assertEquals(1, initial.boxNumber)
        assertEquals(0, initial.correctStreak)
        assertNull(initial.lastReviewedAt)
        assertEquals(LocalDate.of(2026, 4, 11).toEpochDay(), initial.nextReviewDate)
        assertFalse(LeitnerEngine.isDue(initial, LocalDate.of(2026, 4, 10).toEpochDay()))
        assertTrue(LeitnerEngine.isDue(initial, LocalDate.of(2026, 4, 11).toEpochDay()))
    }

    @Test
    fun evaluate_earlyPracticeCorrectOrIncorrectLeavesScheduleUnchanged() {
        val saveClock = FixedClockProvider(LocalDate.of(2026, 4, 10), LocalTime.of(9, 0), zone)
        val saved = LeitnerEngine.initialSchedule(saveClock.snapshot())

        // Same-day Flashcard success before due date (2026-04-11)
        saveClock.setLocalDate(LocalDate.of(2026, 4, 10), LocalTime.of(14, 0))
        val earlySuccess = LeitnerEngine.evaluate(saved, saveClock.snapshot(), isCorrect = true)
        assertFalse(earlySuccess.updated)
        assertEquals(1, earlySuccess.boxNumber)
        assertEquals(0, earlySuccess.correctStreak)
        assertEquals(LocalDate.of(2026, 4, 11).toEpochDay(), earlySuccess.nextReviewDate)
        assertNull(earlySuccess.lastReviewedAt)

        // Same-day Quiz failure before due date
        saveClock.setLocalDate(LocalDate.of(2026, 4, 10), LocalTime.of(15, 0))
        val earlyFailure = LeitnerEngine.evaluate(saved, saveClock.snapshot(), isCorrect = false)
        assertFalse(earlyFailure.updated)
        assertEquals(1, earlyFailure.boxNumber)
        assertEquals(0, earlyFailure.correctStreak)
        assertEquals(LocalDate.of(2026, 4, 11).toEpochDay(), earlyFailure.nextReviewDate)
        assertNull(earlyFailure.lastReviewedAt)
    }

    @Test
    fun evaluate_followsFullWorkedCalendarExampleForItinerary() {
        // Step 1: 2026-04-10 save
        val clock = FixedClockProvider(LocalDate.of(2026, 4, 10), LocalTime.of(8, 0), zone)
        var state = LeitnerEngine.initialSchedule(clock.snapshot())
        assertEquals(LocalDate.of(2026, 4, 11).toEpochDay(), state.nextReviewDate)

        // Step 2: 2026-04-11 due Box 1 -> Remembered -> Box 2, streak 1, due 2026-04-14
        clock.setLocalDate(LocalDate.of(2026, 4, 11), LocalTime.of(9, 0))
        val snap2 = clock.snapshot()
        val t2 = LeitnerEngine.evaluate(state, snap2, isCorrect = true)
        assertTrue(t2.updated)
        assertEquals(2, t2.boxNumber)
        assertEquals(1, t2.correctStreak)
        assertEquals(LocalDate.of(2026, 4, 14).toEpochDay(), t2.nextReviewDate)
        assertEquals(snap2.epochMillis, t2.lastReviewedAt)
        state = t2.toScheduleState()

        // Early failure on 2026-04-12 must not change Box 2 schedule
        clock.setLocalDate(LocalDate.of(2026, 4, 12), LocalTime.of(20, 0))
        val earlyFail = LeitnerEngine.evaluate(state, clock.snapshot(), isCorrect = false)
        assertFalse(earlyFail.updated)
        assertEquals(2, earlyFail.boxNumber)
        assertEquals(1, earlyFail.correctStreak)
        assertEquals(LocalDate.of(2026, 4, 14).toEpochDay(), earlyFail.nextReviewDate)
        assertEquals(snap2.epochMillis, earlyFail.lastReviewedAt)

        // Step 3: 2026-04-14 due Box 2 -> Remembered -> Box 3, streak 2, due 2026-04-21
        clock.setLocalDate(LocalDate.of(2026, 4, 14), LocalTime.of(9, 0))
        val snap3 = clock.snapshot()
        val t3 = LeitnerEngine.evaluate(state, snap3, isCorrect = true)
        assertTrue(t3.updated)
        assertEquals(3, t3.boxNumber)
        assertEquals(2, t3.correctStreak)
        assertEquals(LocalDate.of(2026, 4, 21).toEpochDay(), t3.nextReviewDate)
        assertEquals(snap3.epochMillis, t3.lastReviewedAt)
        state = t3.toScheduleState()

        // Step 4: 2026-04-21 due Box 3 -> Remembered -> Box 3 (capped), streak 3, due 2026-04-28
        clock.setLocalDate(LocalDate.of(2026, 4, 21), LocalTime.of(9, 0))
        val snap4 = clock.snapshot()
        val t4 = LeitnerEngine.evaluate(state, snap4, isCorrect = true)
        assertTrue(t4.updated)
        assertEquals(3, t4.boxNumber)
        assertEquals(3, t4.correctStreak)
        assertEquals(LocalDate.of(2026, 4, 28).toEpochDay(), t4.nextReviewDate)
        assertEquals(snap4.epochMillis, t4.lastReviewedAt)
        state = t4.toScheduleState()

        // Step 5: 2026-04-28 due Box 3 -> Forgot -> Box 1, streak 0, due 2026-04-29
        clock.setLocalDate(LocalDate.of(2026, 4, 28), LocalTime.of(9, 0))
        val snap5 = clock.snapshot()
        val t5 = LeitnerEngine.evaluate(state, snap5, isCorrect = false)
        assertTrue(t5.updated)
        assertEquals(1, t5.boxNumber)
        assertEquals(0, t5.correctStreak)
        assertEquals(LocalDate.of(2026, 4, 29).toEpochDay(), t5.nextReviewDate)
        assertEquals(snap5.epochMillis, t5.lastReviewedAt)
        state = t5.toScheduleState()

        // Step 6: 2026-05-01 overdue (due 2026-04-29) -> Remembered -> Box 2, streak 1, due 2026-05-04
        clock.setLocalDate(LocalDate.of(2026, 5, 1), LocalTime.of(10, 0))
        val snap6 = clock.snapshot()
        val t6 = LeitnerEngine.evaluate(state, snap6, isCorrect = true)
        assertTrue(t6.updated)
        assertEquals(2, t6.boxNumber)
        assertEquals(1, t6.correctStreak)
        assertEquals(LocalDate.of(2026, 5, 4).toEpochDay(), t6.nextReviewDate)
        assertEquals(snap6.epochMillis, t6.lastReviewedAt)
    }

    @Test
    fun evaluate_dueBox1AndBox2FailureResetsToBox1DueTomorrow() {
        val clock = FixedClockProvider(LocalDate.of(2026, 4, 15), LocalTime.of(11, 0), zone)
        val snap = clock.snapshot()

        val box1Due = LeitnerScheduleState(
            boxNumber = 1,
            nextReviewDate = LocalDate.of(2026, 4, 15).toEpochDay(),
            lastReviewedAt = null,
            correctStreak = 0,
        )
        val box1Fail = LeitnerEngine.evaluate(box1Due, snap, isCorrect = false)
        assertTrue(box1Fail.updated)
        assertEquals(1, box1Fail.boxNumber)
        assertEquals(0, box1Fail.correctStreak)
        assertEquals(LocalDate.of(2026, 4, 16).toEpochDay(), box1Fail.nextReviewDate)
        assertEquals(snap.epochMillis, box1Fail.lastReviewedAt)

        val box2Due = LeitnerScheduleState(
            boxNumber = 2,
            nextReviewDate = LocalDate.of(2026, 4, 14).toEpochDay(),
            lastReviewedAt = 1_000L,
            correctStreak = 1,
        )
        val box2Fail = LeitnerEngine.evaluate(box2Due, snap, isCorrect = false)
        assertTrue(box2Fail.updated)
        assertEquals(1, box2Fail.boxNumber)
        assertEquals(0, box2Fail.correctStreak)
        assertEquals(LocalDate.of(2026, 4, 16).toEpochDay(), box2Fail.nextReviewDate)
        assertEquals(snap.epochMillis, box2Fail.lastReviewedAt)
    }

    @Test(expected = IllegalArgumentException::class)
    fun scheduleState_rejectsOutOfRangeBoxNumber() {
        LeitnerScheduleState(
            boxNumber = 4,
            nextReviewDate = LocalDate.of(2026, 4, 15).toEpochDay(),
            lastReviewedAt = null,
            correctStreak = 0,
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun scheduleState_rejectsNegativeStreak() {
        LeitnerScheduleState(
            boxNumber = 1,
            nextReviewDate = LocalDate.of(2026, 4, 15).toEpochDay(),
            lastReviewedAt = null,
            correctStreak = -1,
        )
    }
}
