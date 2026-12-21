package io.github.watsonagenda.moonbell

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.watsonagenda.moonbell.ui.screens.DayScreen
import io.github.watsonagenda.moonbell.ui.theme.MoonbellTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DayScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun switchExposesItsLabelAndPermissionEntryOpensSettings() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val title = context.getString(R.string.day_screen_toggle_title)
        val description = context.getString(R.string.day_screen_toggle_desc)
        val openSettings = context.getString(R.string.day_screen_open_settings)
        var changes = 0
        var openedSettings = 0

        composeRule.setContent {
            MoonbellTheme {
                DayScreen(
                    enabled = false,
                    usageGranted = false,
                    onEnabledChange = { changes++ },
                    onOpenUsageSettings = { openedSettings++ },
                )
            }
        }

        composeRule
            .onNodeWithContentDescription("$title. $description")
            .assertIsOff()
            .performClick()
        composeRule.onNodeWithText(openSettings).performClick()
        composeRule.runOnIdle {
            assertEquals(1, changes)
            assertEquals(1, openedSettings)
        }
    }
}