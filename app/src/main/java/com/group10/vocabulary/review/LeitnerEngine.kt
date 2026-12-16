package com.group10.vocabulary.review

import com.group10.vocabulary.time.ClockSnapshot

data class LeitnerScheduleState(
    val boxNumber: Int,
    val nextReviewDate: Long,
    val lastReviewedAt: Long?,
    val correctStreak: Int,
) {
    init {
        require(boxNumber in LeitnerEngine.MIN_BOX..LeitnerEngine.MAX_BOX) {
            "boxNumber must be in ${LeitnerEngine.MIN_BOX}..${LeitnerEngine.MAX_BOX}, was $boxNumber"
        }
        require(correctStreak >= 0) {
            "correctStreak must be >= 0, was $correctStreak"
        }
    }
}

data class ScheduleTransition(
    val updated: Boolean,
    val boxNumber: Int,
    val correctStreak: Int,
    val nextReviewDate: Long,
    val lastReviewedAt: Long?,
) {
    fun toScheduleState(): LeitnerScheduleState = LeitnerScheduleState(
        boxNumber = boxNumber,
        nextReviewDate = nextReviewDate,
        lastReviewedAt = lastReviewedAt,
        correctStreak = correctStreak,
    )
}

object LeitnerEngine {
    const val MIN_BOX: Int = 1
    const val MAX_BOX: Int = 3

    fun intervalDaysForBox(boxNumber: Int): Long = when (boxNumber) {
        1 -> 1L
        2 -> 3L
        3 -> 7L
        else -> throw IllegalArgumentException("boxNumber must be in $MIN_BOX..$MAX_BOX, was $boxNumber")
    }

    fun initialSchedule(snapshot: ClockSnapshot): LeitnerScheduleState = LeitnerScheduleState(
        boxNumber = MIN_BOX,
        nextReviewDate = snapshot.epochDay + intervalDaysForBox(MIN_BOX),
        lastReviewedAt = null,
        correctStreak = 0,
    )

    fun isDue(schedule: LeitnerScheduleState, effectiveEpochDay: Long): Boolean {
        return schedule.nextReviewDate <= effectiveEpochDay
    }

    fun evaluate(
        current: LeitnerScheduleState,
        snapshot: ClockSnapshot,
        isCorrect: Boolean,
    ): ScheduleTransition {
        if (!isDue(current, snapshot.epochDay)) {
            return ScheduleTransition(
                updated = false,
                boxNumber = current.boxNumber,
                correctStreak = current.correctStreak,
                nextReviewDate = current.nextReviewDate,
                lastReviewedAt = current.lastReviewedAt,
            )
        }

        val newBox = if (isCorrect) minOf(current.boxNumber + 1, MAX_BOX) else MIN_BOX
        val newStreak = if (isCorrect) current.correctStreak + 1 else 0
        val nextReviewDate = snapshot.epochDay + intervalDaysForBox(newBox)

        return ScheduleTransition(
            updated = true,
            boxNumber = newBox,
            correctStreak = newStreak,
            nextReviewDate = nextReviewDate,
            lastReviewedAt = snapshot.epochMillis,
        )
    }
}
