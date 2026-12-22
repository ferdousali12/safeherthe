package com.example.safeher

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DemoFlowTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun demoCanReachBothMapsContactsProfileAndLogout() {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Get Started").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Get Started").performClick()
        compose.onNodeWithText("Continue as Demo User").performClick()

        val map = hasTestTag("journey-map-view")
        compose.onNodeWithTag("home-content").performScrollToNode(map)
        compose.onNode(map).assertIsDisplayed()

        compose.onNodeWithText("Journey").performClick()
        compose.onNodeWithText("Start Journey").assertExists()
        compose.onNode(map).performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()

        compose.onNodeWithText("Contacts").performClick()
        compose.onNodeWithText("Your safety circle").assertIsDisplayed()
        compose.onNodeWithText("Add contact").performClick()
        compose.onNodeWithText("Save Contact").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()

        compose.onNodeWithText("Profile").performClick()
        compose.onNodeWithTag("profile-content").performScrollToNode(hasText("Edit profile"))
        compose.onNodeWithText("Edit profile").performClick()
        compose.onNodeWithText("Full name").assertExists()
        compose.onNodeWithTag("profile-content").performScrollToNode(hasText("Exit Demo Mode"))
        compose.onNodeWithText("Exit Demo Mode").performClick()
        compose.onNodeWithText("Continue as Demo User").assertIsDisplayed()
    }
}
