package com.group10.vocabulary.dictionary

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.group10.vocabulary.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DictionaryJourneyTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun englishAndBothVietnameseSpellingsFindItineraryAndItsExample() {
        openDictionary()
        selectDirection("EN → VI")
        query("itiner")
        waitForText("itinerary")
        compose.onNodeWithText("itinerary").performScrollTo().performClick()
        waitForText("We checked our travel itinerary before leaving for the airport.")
        compose.onNodeWithText("We checked our travel itinerary before leaving for the airport.")
            .performScrollTo().assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

        selectDirection("VI → EN")
        for (spelling in listOf("lịch trình", "lich trinh")) {
            query(spelling)
            waitForText("itinerary")
            compose.onNodeWithText("itinerary").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun travelShowsOneClassSenseAndDetailShowsBothTopics() {
        openDictionary()
        selectDirection("EN → VI")
        compose.onNodeWithText("Travel", useUnmergedTree = true).performScrollTo().performClick()
        query("class")
        waitForText("hạng ghế")
        compose.onAllNodesWithText("lớp học").assertCountEquals(0)
        compose.onNodeWithText("hạng ghế").performScrollTo().performClick()
        waitForText("lớp học")
        compose.onNodeWithText("lớp học").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Education").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun literalNoMatchOffersRecoveryAndClearingShowsRecentSearches() {
        openDictionary()
        selectDirection("EN → VI")
        for (text in listOf("zzzznotaword", "???", "%")) {
            query(text)
            waitForText("No matching words")
            compose.onNodeWithText("Switch direction").performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("Clear search").performScrollTo().performClick()
        waitForText("Recent Searches")
        compose.onNodeWithText("Recent Searches").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun topicAndHistoryEachRecordOneOpenAndClearHistoryRemovesThem() {
        openDictionary()
        compose.onNodeWithText("Clear history").performScrollTo().performClick()
        waitForText("No recent searches yet")
        compose.onNodeWithText("Travel", useUnmergedTree = true).performScrollTo().performClick()
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToNode(hasText("itinerary"))
        compose.onNodeWithText("itinerary").performClick()
        waitForText("Word Detail")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

        list.performScrollToIndex(0)
        compose.onNodeWithText("All topics", useUnmergedTree = true).performScrollTo().performClick()
        waitForText("Recent Searches")
        waitForText("itinerary")
        compose.onAllNodesWithText("itinerary").assertCountEquals(1)
        compose.onNodeWithText("itinerary").performScrollTo().performClick()
        waitForText("Word Detail")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

        compose.waitUntil(timeoutMillis = 8_000) {
            compose.onAllNodesWithText("itinerary").fetchSemanticsNodes().size == 2
        }
        compose.onNodeWithText("Clear history").performScrollTo().performClick()
        waitForText("No recent searches yet")
        compose.onAllNodesWithText("itinerary").assertCountEquals(0)
    }

    private fun openDictionary() {
        waitForText("Open Dictionary")
        compose.onNodeWithText("Open Dictionary").performClick()
        waitForText("Search words")
    }

    private fun selectDirection(label: String) {
        compose.onNodeWithText(label, useUnmergedTree = true).performScrollTo().performClick()
    }

    private fun query(text: String) {
        compose.onNodeWithText("Search words").performScrollTo().performTextReplacement(text)
    }

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 8_000) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
