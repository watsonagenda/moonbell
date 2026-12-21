package io.github.watsonagenda.moonbell

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DayCareRestScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<DayCareRestActivity>()

    @Test
    fun doneStaysAvailableBeforeAndDuringBreathing() {
        val activity = composeRule.activity
        val done = activity.getString(R.string.day_rest_done)
        val firstBreath = activity.getString(R.string.day_rest_breath_count, 1)

        composeRule.onNodeWithText(done).assertIsDisplayed()
        composeRule.onNodeWithTag("day-rest-breathe").performClick()
        composeRule.onNodeWithText(done).assertIsDisplayed()
        composeRule.onNodeWithText(firstBreath).assertIsDisplayed()
    }

    @Test
    fun doneClosesTheRestActivity() {
        composeRule.onNodeWithTag("day-rest-done").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.activity.isFinishing)
    }
}