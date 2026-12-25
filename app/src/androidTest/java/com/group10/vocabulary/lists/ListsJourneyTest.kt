package com.group10.vocabulary.lists

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.group10.vocabulary.MainActivity
import com.group10.vocabulary.VocabularyApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ListsJourneyTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun cleanExistingListsAndWaitForSeed() {
        waitForText("Open Dictionary")
        val app = compose.activity.application as VocabularyApplication
        runBlocking {
            val existing = app.container.wordLists.observeLists().first()
            existing.forEach { app.container.wordLists.deleteList(it.id) }
        }
    }

    @Test
    fun createDuplicateValidationSaveFromWordDetailAndDeleteJourney() {
        // 1. Open My Lists tab -> empty state
        compose.onNodeWithTag("tab_lists").performClick()
        waitForText("Create List")
        compose.onNodeWithText("Create List").assertIsDisplayed().performClick()

        // 2. Create "Travel" list
        waitForText("List name")
        compose.onNodeWithText("List name").performTextReplacement("Travel")
        compose.onNodeWithText("Create").performClick()
        waitForText("Travel")
        compose.onNodeWithText("0 words").assertIsDisplayed()

        // 3. Duplicate normalized name shows inline error and keeps dialog open
        compose.onNodeWithContentDescription("Create List").performClick()
        waitForText("List name")
        compose.onNodeWithText("List name").performTextReplacement("  travel ")
        compose.onNodeWithText("Create").performClick()
        waitForText("already exists", substring = true)
        compose.onNodeWithText("Cancel").performClick()

        // 4. Open Travel -> empty detail disables Flashcards and Quick Quiz
        compose.onNodeWithText("Travel").performClick()
        waitForText("Flashcards")
        compose.onNodeWithText("Flashcards").assertIsNotEnabled()
        compose.onNodeWithText("Quick Quiz").assertIsNotEnabled()
        compose.onNodeWithText("Open Dictionary").performClick()

        // 5. Search "itiner" -> open Word Detail -> Save to list
        waitForText("Search words")
        compose.onNodeWithText("EN → VI", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithText("All topics", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithText("Search words").performScrollTo().performTextReplacement("itiner")
        waitForText("itinerary")
        compose.onNodeWithText("itinerary").performScrollTo().performClick()
        waitForText("Save to list")
        compose.onNodeWithText("Save to list").performScrollTo().performClick()

        // 6. Save to "Travel" and create inline "Exam Vocabulary"
        waitForText("Save \"itinerary\" to list")
        compose.onNode(hasText("Travel") and hasClickAction()).performClick()
        waitForText("Box 1, due tomorrow", substring = true)

        compose.onNodeWithText("New list", substring = true).performClick()
        waitForText("New list name")
        compose.onNodeWithText("New list name").performTextReplacement("Exam Vocabulary")
        compose.onNodeWithText("Create & Save").performClick()
        waitForText("Saved \"itinerary\" to \"Exam Vocabulary\"")
        compose.onNodeWithText("Done").performClick()

        // 7. Word Detail now displays Leitner Box 1 badge
        waitForText("Box 1")
        compose.onNodeWithText("Box 1").performScrollTo().assertIsDisplayed()

        // 8. Clear search history on Dictionary tab, then open itinerary from List Detail -> verify no search history created
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitForText("Search words")
        compose.onNodeWithText("Clear").performClick()
        waitForText("Clear history")
        compose.onNodeWithText("Clear history").performClick()
        waitForText("No recent searches yet")

        compose.onNodeWithTag("tab_lists").performClick()
        waitForText("Exam Vocabulary")
        compose.onNodeWithText("Exam Vocabulary").performClick()
        waitForText("itinerary")
        compose.onNodeWithText("Flashcards").assertIsEnabled()
        compose.onNodeWithText("Quick Quiz").assertIsEnabled()
        compose.onNodeWithText("itinerary").performClick()
        waitForText("Word Detail")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

        // Remove word from Exam Vocabulary -> back -> check Dictionary still has no recent searches
        waitForText("Exam Vocabulary")
        compose.onNodeWithContentDescription("Remove itinerary").performClick()
        waitForText("Add at least 1 word from the Dictionary", substring = true)
        compose.onNodeWithText("Flashcards").assertIsNotEnabled()
        compose.onNodeWithText("Open Dictionary").performClick()
        waitForText("No recent searches yet")
        compose.onAllNodesWithText("itinerary").assertCountEquals(0)

        // 9. Return to My Lists and delete Exam Vocabulary via confirmation dialog
        compose.onNodeWithTag("tab_lists").performClick()
        waitForText("Exam Vocabulary")
        compose.onNodeWithContentDescription("Delete Exam Vocabulary").performClick()
        waitForText("Delete \"Exam Vocabulary\"?")
        compose.onNodeWithText("Delete").performClick()
        compose.waitUntil(timeoutMillis = 8_000) {
            compose.onAllNodes(hasText("Exam Vocabulary")).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun waitForText(text: String, substring: Boolean = false) {
        compose.waitUntil(timeoutMillis = 8_000) {
            compose.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
