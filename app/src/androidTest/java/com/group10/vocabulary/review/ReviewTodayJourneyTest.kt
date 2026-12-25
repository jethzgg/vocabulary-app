package com.group10.vocabulary.review

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.group10.vocabulary.MainActivity
import com.group10.vocabulary.VocabularyApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewTodayJourneyTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun resetStateAndWaitForSeed() {
        waitForText("Open Dictionary")
        val container = (compose.activity.application as VocabularyApplication).container
        runBlocking {
            container.debugClock?.resetOffset()
            container.wordLists.observeLists().first().forEach { container.wordLists.deleteList(it.id) }
            container.dictionary.clearSearchHistory()
        }
    }

    @After
    fun restoreClockOffset() {
        val container = (compose.activity.application as VocabularyApplication).container
        runBlocking {
            container.debugClock?.resetOffset()
            container.wordLists.observeLists().first().forEach { container.wordLists.deleteList(it.id) }
        }
    }

    @Test
    fun demoClockAdvancesToDueQueueAndOpeningFromReviewCreatesNoSearchHistory() {
        val container = (compose.activity.application as VocabularyApplication).container

        // 1. Empty Review Today when no words are saved
        compose.onNodeWithTag("tab_review").performClick()
        waitForText("No saved words yet")
        compose.onNodeWithText("No saved words yet").assertIsDisplayed()

        // 2. Save itinerary (1001) on effective day D -> caught up today with next review D+1
        runBlocking {
            val listId = container.wordLists.createList("Travel").getOrThrow()
            container.wordLists.addWordToList(listId, 1001L)
        }
        waitForText("All caught up for today!")
        compose.onNodeWithText("Next review:", substring = true).assertIsDisplayed()

        // 3. Home -> Demo Clock -> +1 day -> 1 due on Home
        compose.onNodeWithTag("tab_home").performClick()
        waitForText("Demo Clock")
        compose.onNodeWithText("Demo Clock").performClick()
        waitForText("+1 day")
        compose.onNodeWithText("+1 day").performClick()
        compose.onNodeWithText("Done").performClick()
        waitForText("1 due ·", substring = true)

        // 4. Review Today shows 1 due word in Box 1, opens Word Detail without search history
        compose.onNodeWithTag("tab_review").performClick()
        waitForText("1 word due today")
        compose.onNodeWithText("Box 1: 1").assertIsDisplayed()
        compose.onNodeWithText("Start Daily Review").assertIsDisplayed()
        compose.onNodeWithText("itinerary").performClick()
        waitForText("Word Detail")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

        // Verify Dictionary still has no recent searches
        compose.onNodeWithTag("tab_dictionary").performClick()
        waitForText("No recent searches yet")
        compose.onAllNodesWithText("itinerary").assertCountEquals(0)

        // 5. Reset clock -> returns to caught up while preserving saved list and schedule
        compose.onNodeWithTag("tab_home").performClick()
        waitForText("Demo Clock")
        compose.onNodeWithText("Demo Clock").performClick()
        waitForText("Reset clock")
        compose.onNodeWithText("Reset clock").performClick()
        compose.onNodeWithText("Done").performClick()
        waitForText("0 due ·", substring = true)

        compose.onNodeWithTag("tab_review").performClick()
        waitForText("All caught up for today!")
    }

    private fun waitForText(text: String, substring: Boolean = false) {
        compose.waitUntil(timeoutMillis = 8_000) {
            compose.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
