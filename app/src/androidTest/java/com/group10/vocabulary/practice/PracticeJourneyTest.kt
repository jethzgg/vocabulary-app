package com.group10.vocabulary.practice

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.group10.vocabulary.MainActivity
import com.group10.vocabulary.VocabularyApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PracticeJourneyTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun cleanListsAndWaitForSeed() {
        waitForText("Open Dictionary")
        val container = (compose.activity.application as VocabularyApplication).container
        runBlocking {
            container.debugClock?.resetOffset()
            container.wordLists.observeLists().first().forEach { container.wordLists.deleteList(it.id) }
        }
    }

    @After
    fun cleanUpAfterTest() {
        val container = (compose.activity.application as VocabularyApplication).container
        runBlocking {
            container.debugClock?.resetOffset()
            container.wordLists.observeLists().first().forEach { container.wordLists.deleteList(it.id) }
        }
    }

    @Test
    fun flashcardAndQuickQuizFlowsOnFiveWordTravelListLeaveSameDaySchedulesUnchanged() {
        val container = (compose.activity.application as VocabularyApplication).container
        val travelIds = listOf(1001L, 1002L, 1003L, 1004L, 1005L)
        val travelGlosses = listOf(
            "lịch trình chuyến đi",
            "thẻ lên máy bay",
            "hành lý",
            "chỗ ở",
            "hộ chiếu",
        )
        runBlocking {
            val listId = container.wordLists.createList("Travel").getOrThrow()
            travelIds.forEach { container.wordLists.addWordToList(listId, it) }
        }

        // Open My Lists -> Travel
        compose.onNodeWithTag("tab_lists").performClick()
        waitForText("Travel")
        compose.onNodeWithText("Travel").performClick()
        waitForText("Flashcards")

        // 1. Flashcards early exit after 1 card
        compose.onNodeWithText("Flashcards").performClick()
        waitForText("Card 1 of 5")
        compose.onNodeWithText("Forgot").assertIsNotEnabled()
        compose.onNodeWithText("Remembered").assertIsNotEnabled()

        compose.onNodeWithText("Tap card to reveal meaning").performScrollTo().performClick()
        waitForText("Forgot")
        compose.onNodeWithText("Forgot").assertIsEnabled()
        compose.onNodeWithText("Remembered").assertIsEnabled()
        compose.onNodeWithText("Remembered").performScrollTo().performClick()
        waitForText("Card 2 of 5")

        compose.onNodeWithText("Exit").performClick()
        waitForText("Exit practice session?")
        val exitButtons = compose.onAllNodes(hasText("Exit") and hasClickAction())
        val lastExitIndex = exitButtons.fetchSemanticsNodes().lastIndex
        exitButtons[lastExitIndex].performClick()
        waitForText("Flashcards")

        // 2. Complete full 5-card Flashcards session
        compose.onNodeWithText("Flashcards").performClick()
        for (cardNumber in 1..5) {
            waitForText("Card $cardNumber of 5")
            compose.onNodeWithText("Tap card to reveal meaning").performScrollTo().performClick()
            val gradeLabel = if (cardNumber == 2) "Forgot" else "Remembered"
            compose.onNodeWithText(gradeLabel).performScrollTo().performClick()
        }
        waitForText("Session Summary")
        compose.onNodeWithText("4 / 5 remembered").assertIsDisplayed()
        compose.onNodeWithText("Back to list").performClick()
        waitForText("Quick Quiz")

        // 3. Complete full 5-question Quick Quiz
        compose.onNodeWithText("Quick Quiz").performClick()
        for (questionNumber in 1..5) {
            waitForText("Question $questionNumber of 5")
            val optionText = travelGlosses.first { gloss ->
                compose.onAllNodes(hasText(gloss) and hasClickAction())
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNode(hasText(optionText) and hasClickAction()).performScrollTo().performClick()
            compose.waitUntil(timeoutMillis = 8_000) {
                compose.onAllNodes(hasText("Correct meaning:", substring = true))
                    .fetchSemanticsNodes().isNotEmpty()
            }
            val nextLabel = if (questionNumber == 5) "See Results" else "Next"
            compose.onNodeWithText(nextLabel).performScrollTo().performClick()
        }
        waitForText("Session Summary")
        compose.onNodeWithText("Travel — ", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Back to list").performClick()
        waitForText("Quick Quiz")

        // 4. Verify same-day practice left all 5 schedules in Box 1 with lastReviewedAt == null
        val today = container.clock.snapshot().epochDay
        runBlocking {
            travelIds.forEach { wordId ->
                val schedule = container.wordLists.observeSchedule(wordId).first()
                assertEquals(1, schedule?.boxNumber)
                assertEquals(today + 1L, schedule?.nextReviewDate)
                assertNull(schedule?.lastReviewedAt)
                assertEquals(0, schedule?.correctStreak)
            }
        }
    }

    @Test
    fun oneWordListQuickQuizDrawsDictionaryDistractorsAndCompletesAt100Percent() {
        val container = (compose.activity.application as VocabularyApplication).container
        runBlocking {
            val listId = container.wordLists.createList("Solo").getOrThrow()
            container.wordLists.addWordToList(listId, 1001L)
        }

        compose.onNodeWithTag("tab_lists").performClick()
        waitForText("Solo")
        compose.onNodeWithText("Solo").performClick()
        waitForText("Quick Quiz")

        compose.onNodeWithText("Quick Quiz").performClick()
        waitForText("Question 1 of 1")
        compose.onNode(hasText("lịch trình chuyến đi") and hasClickAction()).performScrollTo().performClick()
        waitForText("Correct meaning: lịch trình chuyến đi")
        compose.onNodeWithText("Correct").assertIsDisplayed()
        compose.onNodeWithText("See Results").performScrollTo().performClick()

        waitForText("Session Summary")
        compose.onNodeWithText("Solo — 1 / 1 (100%)").assertIsDisplayed()
    }

    private fun waitForText(text: String, substring: Boolean = false) {
        compose.waitUntil(timeoutMillis = 8_000) {
            compose.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
