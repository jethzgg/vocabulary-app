package com.group10.vocabulary.review

import com.group10.vocabulary.data.AppDatabase
import com.group10.vocabulary.time.ClockProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest

data class DueWordItem(
    val wordId: Long,
    val headword: String,
    val ipa: String,
    val primaryGlossVi: String?,
    val boxNumber: Int,
    val nextReviewDate: Long,
    val correctStreak: Int,
    val isOverdue: Boolean,
)

data class DueReviewSummary(
    val effectiveEpochDay: Long,
    val totalDueCount: Int,
    val box1DueCount: Int,
    val box2DueCount: Int,
    val box3DueCount: Int,
    val totalSavedCount: Int,
    val nextUpcomingReviewDate: Long?,
    val dueWords: List<DueWordItem>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewRepository(
    database: AppDatabase,
    private val clock: ClockProvider,
) {
    private val dao = database.reviewDao()

    fun observeDueSummary(): Flow<DueReviewSummary> =
        clock.observeDayKey()
            .distinctUntilChanged()
            .flatMapLatest { effectiveEpochDay ->
                combine(
                    dao.observeDueWords(effectiveEpochDay),
                    dao.observeTotalSavedCount(),
                    dao.observeNextUpcomingReviewDate(effectiveEpochDay),
                ) { dueRows, totalSaved, nextUpcoming ->
                    val items = dueRows.map { row ->
                        DueWordItem(
                            wordId = row.wordId,
                            headword = row.headword,
                            ipa = row.ipa,
                            primaryGlossVi = row.primaryGlossVi,
                            boxNumber = row.boxNumber,
                            nextReviewDate = row.nextReviewDate,
                            correctStreak = row.correctStreak,
                            isOverdue = row.nextReviewDate < effectiveEpochDay,
                        )
                    }
                    DueReviewSummary(
                        effectiveEpochDay = effectiveEpochDay,
                        totalDueCount = items.size,
                        box1DueCount = items.count { it.boxNumber == 1 },
                        box2DueCount = items.count { it.boxNumber == 2 },
                        box3DueCount = items.count { it.boxNumber == 3 },
                        totalSavedCount = totalSaved,
                        nextUpcomingReviewDate = nextUpcoming,
                        dueWords = items,
                    )
                }
            }

    suspend fun snapshotDueWordIds(): List<Long> {
        val today = clock.snapshot().epochDay
        return dao.snapshotDueWordIds(today)
    }
}
