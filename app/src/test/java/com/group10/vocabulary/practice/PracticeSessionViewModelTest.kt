package com.group10.vocabulary.practice

import kotlin.random.Random
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeSessionViewModelTest {
    @Test
    fun flashcardRequiresRevealBeforeGradingCommitsBeforeAdvanceAndSummarizes() {
        val gateway = FakePracticeGateway()
        val vm = PracticeSessionViewModel(gateway, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))

        vm.startFlashcards(listId = 1L)
        val initial = vm.uiState.value as PracticeSessionUiState.Active
        assertFalse(initial.isCardRevealed)
        assertEquals(0, initial.currentIndex)

        // Grading before reveal must be ignored.
        vm.gradeCard(SelfAssessment.REMEMBERED)
        assertEquals(0, gateway.recordedCalls.size)

        // Card 1: reveal + Remembered
        vm.revealCard()
        assertTrue((vm.uiState.value as PracticeSessionUiState.Active).isCardRevealed)
        vm.gradeCard(SelfAssessment.REMEMBERED)

        val card2 = vm.uiState.value as PracticeSessionUiState.Active
        assertEquals(1, card2.currentIndex)
        assertFalse(card2.isCardRevealed)

        // Card 2: reveal + Forgot
        vm.revealCard()
        vm.gradeCard(SelfAssessment.FORGOT)
        assertEquals(2, (vm.uiState.value as PracticeSessionUiState.Active).currentIndex)

        // Card 3: reveal + Remembered -> Summary 2 / 3
        vm.revealCard()
        vm.gradeCard(SelfAssessment.REMEMBERED)

        val summary = vm.uiState.value as PracticeSessionUiState.Summary
        assertEquals(PracticeType.FLASHCARD, summary.practiceType)
        assertEquals(2, summary.correctAnswers)
        assertEquals(3, summary.totalQuestions)
        assertEquals(67, summary.scorePercentage)
        assertEquals(3, gateway.recordedCalls.size)
    }

    @Test
    fun duplicateGradeTapWhileSubmittingIsIgnored() = runBlocking {
        val gateway = FakePracticeGateway()
        val pendingCommit = CompletableDeferred<Result<RecordAnswerResult>>()
        gateway.deferredCommit = pendingCommit
        val vm = PracticeSessionViewModel(gateway, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))

        vm.startFlashcards(1L)
        vm.revealCard()
        vm.gradeCard(SelfAssessment.REMEMBERED)
        assertTrue((vm.uiState.value as PracticeSessionUiState.Active).isSubmitting)

        // Second tap while commit is in flight must not enqueue another write.
        vm.gradeCard(SelfAssessment.REMEMBERED)
        assertEquals(1, gateway.recordedCalls.size)

        pendingCommit.complete(
            Result.success(
                RecordAnswerResult(
                    sessionId = 10L,
                    wordId = 1001L,
                    isCorrect = true,
                    correctAnswers = 1,
                    totalQuestions = 3,
                    scorePercentage = 33,
                    isSessionFinished = false,
                    wasDuplicate = false,
                    selfAssessment = SelfAssessment.REMEMBERED,
                ),
            ),
        )
        val after = vm.uiState.value as PracticeSessionUiState.Active
        assertEquals(1, after.currentIndex)
        assertFalse(after.isSubmitting)
    }

    @Test
    fun failedCommitStaysOnCurrentItemWithRetryAndSucceedsOnRetry() {
        val gateway = FakePracticeGateway()
        gateway.failNextRecord = true
        val vm = PracticeSessionViewModel(gateway, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))

        vm.startFlashcards(1L)
        vm.revealCard()
        vm.gradeCard(SelfAssessment.REMEMBERED)

        val failedState = vm.uiState.value as PracticeSessionUiState.Active
        assertEquals(0, failedState.currentIndex)
        assertFalse(failedState.isSubmitting)
        assertTrue(failedState.submitError != null)

        vm.retryLastAnswer()
        val recoveredState = vm.uiState.value as PracticeSessionUiState.Active
        assertEquals(1, recoveredState.currentIndex)
        assertNull(recoveredState.submitError)
    }

    @Test
    fun earlyExitShowsConfirmationAndAbandonsSessionWhilePreservingCommittedResults() {
        val gateway = FakePracticeGateway()
        val vm = PracticeSessionViewModel(gateway, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))

        vm.startFlashcards(1L)
        vm.revealCard()
        vm.gradeCard(SelfAssessment.REMEMBERED)

        vm.requestExit()
        assertTrue((vm.uiState.value as PracticeSessionUiState.Active).showExitConfirmation)

        vm.dismissExitConfirmation()
        assertFalse((vm.uiState.value as PracticeSessionUiState.Active).showExitConfirmation)

        vm.requestExit()
        vm.confirmExit()
        assertEquals(PracticeSessionUiState.Exited, vm.uiState.value)
        assertEquals(listOf(10L), gateway.abandonedSessionIds)
        assertEquals(1, gateway.recordedCalls.size)
    }

    @Test
    fun quizInsufficientMeaningsSurfacesRequiredMessageWithoutSession() {
        val gateway = FakePracticeGateway().apply {
            nextQuizStartResult = StartQuizResult.InsufficientDistinctMeanings
        }
        val vm = PracticeSessionViewModel(gateway, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))

        vm.startQuiz(1L, Random(1))

        val error = vm.uiState.value as PracticeSessionUiState.LaunchError
        assertEquals(INSUFFICIENT_QUIZ_MEANINGS_MESSAGE, error.message)
    }

    @Test
    fun quizCommitsBeforeShowingFeedbackLocksChoicesAndMarksFinalAnswerCommittedBeforeSeeResults() {
        val gateway = FakePracticeGateway()
        val vm = PracticeSessionViewModel(gateway, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))

        vm.startQuiz(1L, Random(1))

        // Question 1: pick wrong option
        vm.selectQuizOption("thẻ lên máy bay")
        val q1FeedbackState = vm.uiState.value as PracticeSessionUiState.Active
        val q1Feedback = q1FeedbackState.quizFeedback!!
        assertFalse(q1Feedback.isCorrect)
        assertEquals("lịch trình chuyến đi", q1Feedback.correctOptionText)
        assertFalse(q1Feedback.isLastQuestion)
        assertFalse(q1FeedbackState.isFinalAnswerCommitted)

        // Selecting another option while feedback is locked must be ignored
        vm.selectQuizOption("lịch trình chuyến đi")
        assertEquals(1, gateway.recordedCalls.size)

        vm.proceedFromQuizFeedback()
        assertEquals(1, (vm.uiState.value as PracticeSessionUiState.Active).currentIndex)

        // Question 2 (final): pick right option -> feedback shows See Results, session already committed
        vm.selectQuizOption("thẻ lên máy bay")
        val q2FeedbackState = vm.uiState.value as PracticeSessionUiState.Active
        assertTrue(q2FeedbackState.quizFeedback!!.isCorrect)
        assertTrue(q2FeedbackState.quizFeedback!!.isLastQuestion)
        assertTrue(q2FeedbackState.isFinalAnswerCommitted)

        // Exiting on final feedback must NOT call abandonSession because final answer already committed.
        vm.proceedFromQuizFeedback()
        val summary = vm.uiState.value as PracticeSessionUiState.Summary
        assertEquals(PracticeType.QUIZ, summary.practiceType)
        assertEquals("Travel", summary.listNameSnapshot)
        assertEquals(1, summary.correctAnswers)
        assertEquals(2, summary.totalQuestions)
        assertEquals(50, summary.scorePercentage)
        assertTrue(gateway.abandonedSessionIds.isEmpty())
    }

    @Test
    fun quizCommitFailureDoesNotRevealFeedbackUntilRetrySucceeds() {
        val gateway = FakePracticeGateway().apply { failNextRecord = true }
        val vm = PracticeSessionViewModel(gateway, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))

        vm.startQuiz(1L, Random(1))
        vm.selectQuizOption("lịch trình chuyến đi")

        val failed = vm.uiState.value as PracticeSessionUiState.Active
        assertNull(failed.quizFeedback)
        assertTrue(failed.submitError != null)

        vm.retryLastAnswer()
        val recovered = vm.uiState.value as PracticeSessionUiState.Active
        assertTrue(recovered.quizFeedback!!.isCorrect)
        assertNull(recovered.submitError)
    }

    @Test
    fun dailyReviewAndPracticeAgainWorkEndToEnd() {
        val gateway = FakePracticeGateway()
        val vm = PracticeSessionViewModel(gateway, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))

        vm.startDailyReview(listOf(1001L))
        vm.revealCard()
        vm.gradeCard(SelfAssessment.REMEMBERED)

        val summary = vm.uiState.value as PracticeSessionUiState.Summary
        assertEquals(PracticeType.DAILY_REVIEW, summary.practiceType)
        assertEquals(1, summary.correctAnswers)
        assertEquals(1, summary.totalQuestions)

        vm.practiceAgain()
        val restarted = vm.uiState.value as PracticeSessionUiState.Active
        assertEquals(PracticeType.DAILY_REVIEW, restarted.session.practiceType)
        assertEquals(0, restarted.currentIndex)
    }

    @Test
    fun attachPrestartedQuizActivatesSessionOnceAndSupportsPracticeAgain() = runBlocking {
        val gateway = FakePracticeGateway()
        val vm = PracticeSessionViewModel(gateway, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))
        val prestarted = (gateway.startQuizSession(7L, Random(1)) as StartQuizResult.Started).session
        val other = (gateway.startQuizSession(8L, Random(2)) as StartQuizResult.Started).session
        gateway.startedQuizListIds.clear()

        vm.attachPrestartedQuiz(prestarted)
        assertEquals(prestarted, (vm.uiState.value as PracticeSessionUiState.Active).session)

        // Subsequent attach while already active must be ignored.
        vm.attachPrestartedQuiz(other)
        assertEquals(prestarted, (vm.uiState.value as PracticeSessionUiState.Active).session)

        vm.practiceAgain()
        assertEquals(listOf(7L), gateway.startedQuizListIds)
        val restarted = vm.uiState.value as PracticeSessionUiState.Active
        assertEquals(PracticeType.QUIZ, restarted.session.practiceType)
        assertEquals(7L, restarted.session.listId)
    }

    @Test
    fun confirmExitAwaitsAbandonSessionBeforeTransitioningToExited() = runBlocking {
        val gateway = FakePracticeGateway()
        val pendingAbandon = CompletableDeferred<Unit>()
        gateway.deferredAbandon = pendingAbandon
        val vm = PracticeSessionViewModel(gateway, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))

        vm.startFlashcards(1L)
        vm.requestExit()
        assertTrue((vm.uiState.value as PracticeSessionUiState.Active).showExitConfirmation)

        vm.confirmExit()
        // State must remain Active (with dialog dismissed) until abandonSession finishes.
        val whileExiting = vm.uiState.value as PracticeSessionUiState.Active
        assertFalse(whileExiting.showExitConfirmation)

        // Duplicate confirmExit while exiting must not invoke abandonSession twice.
        vm.confirmExit()
        assertEquals(listOf(10L), gateway.abandonedSessionIds)

        pendingAbandon.complete(Unit)
        assertEquals(PracticeSessionUiState.Exited, vm.uiState.value)
    }

    @Test
    fun attachPrestartedDailyReviewActivatesSessionOnceAndCompletesToSummary() = runBlocking {
        val gateway = FakePracticeGateway()
        val vm = PracticeSessionViewModel(gateway, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))
        val prestarted = gateway.startDailyReviewSession(listOf(1001L, 1002L)).getOrThrow()
        val other = gateway.startDailyReviewSession(listOf(1003L)).getOrThrow()

        vm.attachPrestartedDailyReview(prestarted)
        assertEquals(prestarted, (vm.uiState.value as PracticeSessionUiState.Active).session)

        // Subsequent attach while already active must be ignored.
        vm.attachPrestartedDailyReview(other)
        assertEquals(prestarted, (vm.uiState.value as PracticeSessionUiState.Active).session)

        vm.revealCard()
        vm.gradeCard(SelfAssessment.REMEMBERED)
        vm.revealCard()
        vm.gradeCard(SelfAssessment.FORGOT)

        val summary = vm.uiState.value as PracticeSessionUiState.Summary
        assertEquals(PracticeType.DAILY_REVIEW, summary.practiceType)
        assertEquals(1, summary.correctAnswers)
        assertEquals(2, summary.totalQuestions)
        assertEquals(50, summary.scorePercentage)
    }

    private class FakePracticeGateway : PracticeSessionGateway {
        var nextQuizStartResult: StartQuizResult? = null
        var failNextRecord: Boolean = false
        var deferredCommit: CompletableDeferred<Result<RecordAnswerResult>>? = null
        var deferredAbandon: CompletableDeferred<Unit>? = null
        val recordedCalls = mutableListOf<Triple<Long, Long, PracticeAnswer>>()
        val abandonedSessionIds = mutableListOf<Long>()
        val startedQuizListIds = mutableListOf<Long>()
        private val correctBySession = mutableMapOf<Long, Int>()
        private val countBySession = mutableMapOf<Long, Int>()
        private val totalsBySession = mutableMapOf<Long, Int>()
        private var nextSessionId = 10L

        override suspend fun startFlashcardSession(listId: Long): Result<ActivePracticeSession> {
            val id = nextSessionId++
            totalsBySession[id] = 3
            return Result.success(
                ActivePracticeSession(
                    sessionId = id,
                    practiceType = PracticeType.FLASHCARD,
                    listId = listId,
                    listNameSnapshot = "Travel",
                    items = listOf(
                        flashcard(1001L, "itinerary", "lịch trình chuyến đi"),
                        flashcard(1002L, "boarding pass", "thẻ lên máy bay"),
                        flashcard(1003L, "luggage", "hành lý"),
                    ),
                ),
            )
        }

        override suspend fun startQuizSession(listId: Long, random: Random): StartQuizResult {
            startedQuizListIds += listId
            nextQuizStartResult?.let { return it }
            val id = nextSessionId++
            totalsBySession[id] = 2
            val options = listOf("lịch trình chuyến đi", "thẻ lên máy bay", "hành lý", "hộ chiếu")
            return StartQuizResult.Started(
                ActivePracticeSession(
                    sessionId = id,
                    practiceType = PracticeType.QUIZ,
                    listId = listId,
                    listNameSnapshot = "Travel",
                    items = listOf(
                        PracticeItemSnapshot.Quiz(
                            QuizQuestionSnapshot(1001L, "itinerary", "/aɪˈtɪn.ər.ər.i/", "lịch trình chuyến đi", options),
                        ),
                        PracticeItemSnapshot.Quiz(
                            QuizQuestionSnapshot(1002L, "boarding pass", "/ˈbɔː.dɪŋ pɑːs/", "thẻ lên máy bay", options),
                        ),
                    ),
                ),
            )
        }

        override suspend fun startDailyReviewSession(orderedDueWordIds: List<Long>): Result<ActivePracticeSession> {
            val id = nextSessionId++
            totalsBySession[id] = orderedDueWordIds.size
            return Result.success(
                ActivePracticeSession(
                    sessionId = id,
                    practiceType = PracticeType.DAILY_REVIEW,
                    listId = null,
                    listNameSnapshot = null,
                    items = orderedDueWordIds.map { wordId -> flashcard(wordId, "word-$wordId", "nghĩa-$wordId") },
                ),
            )
        }

        override suspend fun recordAnswer(
            sessionId: Long,
            wordId: Long,
            answer: PracticeAnswer,
        ): Result<RecordAnswerResult> {
            recordedCalls += Triple(sessionId, wordId, answer)
            deferredCommit?.let { deferred ->
                deferredCommit = null
                return deferred.await()
            }
            if (failNextRecord) {
                failNextRecord = false
                return Result.failure(IllegalStateException("Simulated write failure"))
            }
            val isCorrect = when (answer) {
                is PracticeAnswer.FlashcardGrade -> answer.assessment == SelfAssessment.REMEMBERED
                is PracticeAnswer.QuizChoice -> answer.isCorrect
            }
            val answeredCount = (countBySession[sessionId] ?: 0) + 1
            countBySession[sessionId] = answeredCount
            val correctCount = (correctBySession[sessionId] ?: 0) + if (isCorrect) 1 else 0
            correctBySession[sessionId] = correctCount
            val total = totalsBySession.getValue(sessionId)
            return Result.success(
                RecordAnswerResult(
                    sessionId = sessionId,
                    wordId = wordId,
                    isCorrect = isCorrect,
                    correctAnswers = correctCount,
                    totalQuestions = total,
                    scorePercentage = ScoreCalculator.calculatePercentage(correctCount, total),
                    isSessionFinished = answeredCount == total,
                    wasDuplicate = false,
                    selectedOptionText = (answer as? PracticeAnswer.QuizChoice)?.selectedOptionText,
                    correctOptionText = (answer as? PracticeAnswer.QuizChoice)?.correctOptionText,
                    selfAssessment = (answer as? PracticeAnswer.FlashcardGrade)?.assessment,
                ),
            )
        }

        override suspend fun abandonSession(sessionId: Long) {
            abandonedSessionIds += sessionId
            deferredAbandon?.let { deferred ->
                deferredAbandon = null
                deferred.await()
            }
        }

        private fun flashcard(wordId: Long, headword: String, glossVi: String) =
            PracticeItemSnapshot.Flashcard(
                FlashcardItemSnapshot(
                    wordId = wordId,
                    headword = headword,
                    ipa = "/ipa/",
                    primaryGlossVi = glossVi,
                    partOfSpeech = "noun",
                    exampleSentenceEn = "Example for $headword.",
                ),
            )
    }
}
