package com.group10.vocabulary.integration

import androidx.compose.ui.test.assertIsDisplayed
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DailyReviewAndHomeJourneyTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun cleanListsAndResetClock() {
        waitForText("Open Dictionary")
        val container = (compose.activity.application as VocabularyApplication).container
        runBlocking {
            container.debugClock?.resetOffset()
            container.wordLists.observeLists().first().forEach { container.wordLists.deleteList(it.id) }
        }
    }

    @After
    fun restoreState() {
        val container = (compose.activity.application as VocabularyApplication).container
        runBlocking {
            container.debugClock?.resetOffset()
            container.wordLists.observeLists().first().forEach { container.wordLists.deleteList(it.id) }
        }
    }

    @Test
    fun homeProgressAndDailyReviewFlowEndToEnd() {
        val container = (compose.activity.application as VocabularyApplication).container
        val baseline = runBlocking { container.progress.observeHomeProgress().first() }

        runBlocking {
            val listId = container.wordLists.createList("Travel").getOrThrow()
            container.wordLists.addWordToList(listId, 1001L)
        }

        // 1. Complete a 1-question Quick Quiz on Travel -> 1 / 1 (100%)
        compose.onNodeWithTag("tab_lists").performClick()
        waitForText("Travel")
        compose.onNodeWithText("Travel").performClick()
        waitForText("Quick Quiz")
        compose.onNodeWithText("Quick Quiz").performClick()

        waitForText("Question 1 of 1")
        compose.onNode(hasText("lịch trình chuyến đi") and hasClickAction()).performScrollTo().performClick()
        waitForText("Correct meaning: lịch trình chuyến đi")
        compose.onNodeWithText("See Results").performScrollTo().performClick()
        waitForText("Travel — 1 / 1 (100%)")
        compose.onNodeWithText("Back to list").performClick()
        waitForText("Quick Quiz")

        val afterQuiz = runBlocking { container.progress.observeHomeProgress().first() }
        assertEquals(baseline.todayAttempts + 1, afterQuiz.todayAttempts)

        // 2. Open Home and verify reactive metrics + Recent quiz score
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("tab_home").performClick()
        waitForText("0 due · ${afterQuiz.wordsReviewedToday} reviewed")
        compose.onNodeWithText("Today's attempts: ${afterQuiz.todayAttempts}").assertIsDisplayed()
        compose.onNodeWithText("Total words reviewed: ${afterQuiz.totalWordsReviewed}").assertIsDisplayed()
        compose.onNodeWithText("Travel — 1/1 (100%)").performScrollTo().assertIsDisplayed()

        // 3. Advance Demo Clock +1 day -> 1 due · 0 reviewed -> Review now -> Start Daily Review
        compose.onNodeWithText("Demo Clock").performScrollTo().performClick()
        waitForText("+1 day")
        compose.onNodeWithText("+1 day").performClick()
        compose.onNodeWithText("Done").performClick()
        waitForText("1 due · 0 reviewed")

        compose.onNodeWithText("Review now").performScrollTo().performClick()
        waitForText("1 word due today")
        compose.onNodeWithText("Start Daily Review").performClick()

        // 4. Complete Daily Review session and return to Review Today
        waitForText("Daily Review")
        waitForText("Card 1 of 1")
        compose.onNodeWithText("Tap card to reveal meaning").performScrollTo().performClick()
        compose.onNodeWithText("Remembered").performScrollTo().performClick()

        waitForText("Session Summary")
        compose.onNodeWithText("1 / 1 remembered").assertIsDisplayed()
        compose.onNodeWithText("Back to Review Today").performClick()
        waitForText("All caught up for today!")

        // 5. Return to Home and verify updated metrics on simulated day D+1
        compose.onNodeWithTag("tab_home").performClick()
        waitForText("0 due · 1 reviewed")
        compose.onNodeWithText("Travel — 1/1 (100%)").performScrollTo().assertIsDisplayed()
    }

    private fun waitForText(text: String, substring: Boolean = false) {
        compose.waitUntil(timeoutMillis = 8_000) {
            compose.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
