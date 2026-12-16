package com.group10.vocabulary.practice

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.group10.vocabulary.data.AppDatabase
import com.group10.vocabulary.dictionary.DictionaryRepository
import com.group10.vocabulary.review.LeitnerEngine
import com.group10.vocabulary.review.LeitnerScheduleState
import com.group10.vocabulary.time.ClockProvider
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random

/**
 * Manages practice session creation, in-memory active session snapshots, and atomic,
 * idempotent answer recording across Flashcards, Quick Quiz, and Daily Review.
 */
class PracticeRepository(
    private val database: AppDatabase,
    private val dictionaryRepository: DictionaryRepository,
    private val clock: ClockProvider,
    private val quizGenerator: QuizGenerator = QuizGenerator(),
    private val defaultRandom: Random = Random.Default,
) : PracticeSessionGateway {

    private val dao = database.practiceDao()
    private val activeSessions = ConcurrentHashMap<Long, ActivePracticeSession>()

    fun getActiveSession(sessionId: Long): ActivePracticeSession? = activeSessions[sessionId]

    override suspend fun startFlashcardSession(listId: Long): Result<ActivePracticeSession> =
        startFlashcardSession(listId, defaultRandom)

    suspend fun startFlashcardSession(listId: Long, random: Random): Result<ActivePracticeSession> {
        return try {
            val header = dao.getListHeader(listId)
                ?: return Result.failure(IllegalArgumentException("List $listId was not found"))
            val wordIds = dao.getListWordIds(listId).distinct()
            if (wordIds.isEmpty()) {
                return Result.failure(IllegalArgumentException("Add at least one word to start Flashcards"))
            }

            val items = loadFlashcardItems(wordIds.shuffled(random))
            val session = createAndRegisterSession(
                listId = listId,
                listNameSnapshot = header.name,
                practiceType = PracticeType.FLASHCARD,
                items = items,
            )
            Result.success(session)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    override suspend fun startQuizSession(listId: Long, random: Random): StartQuizResult {
        val header = dao.getListHeader(listId) ?: return StartQuizResult.EmptyList
        val wordIds = dao.getListWordIds(listId).distinct()
        if (wordIds.isEmpty()) return StartQuizResult.EmptyList

        return when (val generated = quizGenerator.generate(wordIds, dictionaryRepository, random)) {
            QuizGenerationResult.InsufficientDistinctMeanings -> StartQuizResult.InsufficientDistinctMeanings
            is QuizGenerationResult.Success -> {
                val items = generated.questions.map { PracticeItemSnapshot.Quiz(it) }
                try {
                    val session = createAndRegisterSession(
                        listId = listId,
                        listNameSnapshot = header.name,
                        practiceType = PracticeType.QUIZ,
                        items = items,
                    )
                    StartQuizResult.Started(session)
                } catch (constraintError: SQLiteConstraintException) {
                    if (dao.getListHeader(listId) == null) {
                        StartQuizResult.EmptyList
                    } else {
                        throw constraintError
                    }
                }
            }
        }
    }

    override suspend fun startDailyReviewSession(orderedDueWordIds: List<Long>): Result<ActivePracticeSession> {
        return try {
            val distinctIds = orderedDueWordIds.distinct()
            if (distinctIds.isEmpty()) {
                return Result.failure(IllegalArgumentException("No due words to review"))
            }

            val items = loadFlashcardItems(distinctIds)
            val session = createAndRegisterSession(
                listId = null,
                listNameSnapshot = null,
                practiceType = PracticeType.DAILY_REVIEW,
                items = items,
            )
            Result.success(session)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    override suspend fun recordAnswer(
        sessionId: Long,
        wordId: Long,
        answer: PracticeAnswer,
    ): Result<RecordAnswerResult> {
        return try {
            val committed = database.withTransaction {
                val session = dao.getSession(sessionId)
                    ?: throw IllegalArgumentException("Practice session $sessionId not found")

                val existing = dao.getResult(sessionId, wordId)
                if (existing != null) {
                    return@withTransaction RecordAnswerResult(
                        sessionId = sessionId,
                        wordId = wordId,
                        isCorrect = existing.isCorrect,
                        correctAnswers = session.correctAnswers,
                        totalQuestions = session.totalQuestions,
                        scorePercentage = session.score,
                        isSessionFinished = session.finishedAt != null,
                        wasDuplicate = true,
                        selectedOptionText = existing.selectedOptionText,
                        correctOptionText = existing.correctOptionText,
                        selfAssessment = existing.selfAssessment?.let(SelfAssessment::valueOf),
                    )
                }

                if (session.finishedAt != null) {
                    throw IllegalStateException("Practice session $sessionId is already finished")
                }

                val activeSession = activeSessions[sessionId]
                    ?: throw IllegalStateException("Practice session $sessionId is no longer active")

                val item = activeSession.items.firstOrNull { it.wordId == wordId }
                    ?: throw IllegalArgumentException("Word $wordId is not in session $sessionId")

                val validated = validateAnswer(item, answer)
                val now = clock.snapshot()

                dao.insertResult(
                    PracticeResultEntity(
                        sessionId = sessionId,
                        wordId = wordId,
                        selfAssessment = validated.selfAssessment?.name,
                        selectedOptionText = validated.selectedOptionText,
                        correctOptionText = validated.correctOptionText,
                        isCorrect = validated.isCorrect,
                        answeredAt = now.epochMillis,
                    ),
                )

                val answeredCount = dao.countResultsForSession(sessionId)
                val correctCount = dao.countCorrectResultsForSession(sessionId)
                val score = ScoreCalculator.calculatePercentage(correctCount, session.totalQuestions)
                val isFinished = answeredCount >= session.totalQuestions
                val finishedAt = if (isFinished) now.epochMillis else null

                dao.updateSessionProgress(
                    sessionId = sessionId,
                    correctAnswers = correctCount,
                    score = score,
                    finishedAt = finishedAt,
                )

                val schedule = dao.getSchedule(wordId)
                if (schedule != null) {
                    val transition = LeitnerEngine.evaluate(
                        current = LeitnerScheduleState(
                            boxNumber = schedule.boxNumber,
                            nextReviewDate = schedule.nextReviewDate,
                            lastReviewedAt = schedule.lastReviewedAt,
                            correctStreak = schedule.correctStreak,
                        ),
                        snapshot = now,
                        isCorrect = validated.isCorrect,
                    )
                    if (transition.updated) {
                        dao.updateSchedule(
                            wordId = wordId,
                            boxNumber = transition.boxNumber,
                            nextReviewDate = transition.nextReviewDate,
                            lastReviewedAt = transition.lastReviewedAt,
                            correctStreak = transition.correctStreak,
                        )
                    }
                }

                RecordAnswerResult(
                    sessionId = sessionId,
                    wordId = wordId,
                    isCorrect = validated.isCorrect,
                    correctAnswers = correctCount,
                    totalQuestions = session.totalQuestions,
                    scorePercentage = score,
                    isSessionFinished = isFinished,
                    wasDuplicate = false,
                    selectedOptionText = validated.selectedOptionText,
                    correctOptionText = validated.correctOptionText,
                    selfAssessment = validated.selfAssessment,
                )
            }

            if (committed.isSessionFinished) {
                activeSessions.remove(sessionId)
            }
            Result.success(committed)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    override suspend fun abandonSession(sessionId: Long) {
        activeSessions.remove(sessionId)
    }

    private suspend fun loadFlashcardItems(orderedWordIds: List<Long>): List<PracticeItemSnapshot.Flashcard> {
        val rowsById = orderedWordIds.chunked(SQLITE_BIND_PARAM_LIMIT)
            .flatMap { chunk -> dao.getFlashcardItems(chunk) }
            .associateBy { it.wordId }

        return orderedWordIds.map { wordId ->
            val row = rowsById[wordId]
                ?: throw IllegalStateException("Word $wordId is missing dictionary primary meaning")
            PracticeItemSnapshot.Flashcard(
                FlashcardItemSnapshot(
                    wordId = row.wordId,
                    headword = row.headword,
                    ipa = row.ipa,
                    primaryGlossVi = row.primaryGlossVi,
                    partOfSpeech = row.partOfSpeech,
                    exampleSentenceEn = row.exampleSentenceEn,
                    exampleTranslationVi = row.exampleTranslationVi,
                ),
            )
        }
    }

    private suspend fun createAndRegisterSession(
        listId: Long?,
        listNameSnapshot: String?,
        practiceType: PracticeType,
        items: List<PracticeItemSnapshot>,
    ): ActivePracticeSession {
        val startedAt = clock.snapshot().epochMillis
        val sessionId = database.withTransaction {
            dao.insertSession(
                PracticeSessionEntity(
                    listId = listId,
                    listNameSnapshot = listNameSnapshot,
                    practiceType = practiceType.name,
                    totalQuestions = items.size,
                    correctAnswers = 0,
                    score = 0,
                    startedAt = startedAt,
                    finishedAt = null,
                ),
            )
        }
        val activeSession = ActivePracticeSession(
            sessionId = sessionId,
            practiceType = practiceType,
            listId = listId,
            listNameSnapshot = listNameSnapshot,
            items = items,
        )
        activeSessions[sessionId] = activeSession
        return activeSession
    }

    private fun validateAnswer(item: PracticeItemSnapshot, answer: PracticeAnswer): ValidatedAnswer =
        when (item) {
            is PracticeItemSnapshot.Flashcard -> {
                val grade = answer as? PracticeAnswer.FlashcardGrade
                    ?: throw IllegalArgumentException("Expected flashcard grade for word ${item.wordId}")
                ValidatedAnswer(
                    isCorrect = grade.assessment == SelfAssessment.REMEMBERED,
                    selfAssessment = grade.assessment,
                    selectedOptionText = null,
                    correctOptionText = null,
                )
            }

            is PracticeItemSnapshot.Quiz -> {
                val choice = answer as? PracticeAnswer.QuizChoice
                    ?: throw IllegalArgumentException("Expected quiz choice for word ${item.wordId}")
                require(choice.selectedOptionText in item.question.options) {
                    "Selected option is not offered for word ${item.wordId}"
                }
                require(choice.correctOptionText == item.question.correctOptionText) {
                    "Mismatched correct option text for word ${item.wordId}"
                }
                val isCorrect = QuizOptionNormalizer.areEquivalent(
                    choice.selectedOptionText,
                    item.question.correctOptionText,
                )
                ValidatedAnswer(
                    isCorrect = isCorrect,
                    selfAssessment = null,
                    selectedOptionText = choice.selectedOptionText,
                    correctOptionText = item.question.correctOptionText,
                )
            }
        }

    private data class ValidatedAnswer(
        val isCorrect: Boolean,
        val selfAssessment: SelfAssessment?,
        val selectedOptionText: String?,
        val correctOptionText: String?,
    )

    private companion object {
        const val SQLITE_BIND_PARAM_LIMIT = 900
    }
}
