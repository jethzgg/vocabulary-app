package com.group10.vocabulary.practice

import kotlin.random.Random

const val INSUFFICIENT_QUIZ_MEANINGS_MESSAGE = "Not enough distinct meanings to start this quiz"

enum class PracticeType {
    FLASHCARD,
    QUIZ,
    DAILY_REVIEW,
}

enum class SelfAssessment {
    REMEMBERED,
    FORGOT,
}

sealed interface PracticeAnswer {
    data class FlashcardGrade(val assessment: SelfAssessment) : PracticeAnswer

    data class QuizChoice(
        val selectedOptionText: String,
        val correctOptionText: String,
        val isCorrect: Boolean,
    ) : PracticeAnswer
}

data class FlashcardItemSnapshot(
    val wordId: Long,
    val headword: String,
    val ipa: String,
    val primaryGlossVi: String,
    val partOfSpeech: String,
    val exampleSentenceEn: String,
    val exampleTranslationVi: String? = null,
)

data class QuizQuestionSnapshot(
    val wordId: Long,
    val headword: String,
    val ipa: String,
    val correctOptionText: String,
    val options: List<String>,
) {
    init {
        require(options.size in 2..4) { "Quiz question must have 2..4 options, had ${options.size}" }
        require(correctOptionText in options) { "Correct option must appear in options" }
    }
}

sealed interface PracticeItemSnapshot {
    val wordId: Long
    val headword: String
    val ipa: String

    data class Flashcard(val card: FlashcardItemSnapshot) : PracticeItemSnapshot {
        override val wordId: Long get() = card.wordId
        override val headword: String get() = card.headword
        override val ipa: String get() = card.ipa
    }

    data class Quiz(val question: QuizQuestionSnapshot) : PracticeItemSnapshot {
        override val wordId: Long get() = question.wordId
        override val headword: String get() = question.headword
        override val ipa: String get() = question.ipa
    }
}

data class ActivePracticeSession(
    val sessionId: Long,
    val practiceType: PracticeType,
    val listId: Long?,
    val listNameSnapshot: String?,
    val items: List<PracticeItemSnapshot>,
) {
    init {
        require(items.isNotEmpty()) { "ActivePracticeSession must have at least one item" }
        require(items.map { it.wordId }.distinct().size == items.size) {
            "ActivePracticeSession must contain each wordId at most once"
        }
    }
}

sealed interface QuizGenerationResult {
    data class Success(val questions: List<QuizQuestionSnapshot>) : QuizGenerationResult
    data object InsufficientDistinctMeanings : QuizGenerationResult
}

sealed interface StartQuizResult {
    data class Started(val session: ActivePracticeSession) : StartQuizResult
    data object EmptyList : StartQuizResult
    data object InsufficientDistinctMeanings : StartQuizResult
}

data class RecordAnswerResult(
    val sessionId: Long,
    val wordId: Long,
    val isCorrect: Boolean,
    val correctAnswers: Int,
    val totalQuestions: Int,
    val scorePercentage: Int,
    val isSessionFinished: Boolean,
    val wasDuplicate: Boolean,
    val selectedOptionText: String? = null,
    val correctOptionText: String? = null,
    val selfAssessment: SelfAssessment? = null,
)

/**
 * Contract used by [PracticeSessionViewModel] so practice UI and state flow can run against
 * either the Room-backed repository (M3) or fake implementations in parallel Sprint 1-2 tests.
 */
interface PracticeSessionGateway {
    suspend fun startFlashcardSession(listId: Long): Result<ActivePracticeSession>
    suspend fun startQuizSession(listId: Long, random: Random = Random.Default): StartQuizResult
    suspend fun startDailyReviewSession(orderedDueWordIds: List<Long>): Result<ActivePracticeSession>
    suspend fun recordAnswer(sessionId: Long, wordId: Long, answer: PracticeAnswer): Result<RecordAnswerResult>
    suspend fun abandonSession(sessionId: Long)
}
