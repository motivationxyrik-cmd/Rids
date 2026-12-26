package com.example

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `launch MainActivity and navigate all tabs without crashing`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_list").assertExists()

        composeTestRule.onNodeWithTag("nav_jobs").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_resume").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_interview").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_hub").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_dashboard").performClick()
        composeTestRule.waitForIdle()

        assertTrue(true)
    }
}
