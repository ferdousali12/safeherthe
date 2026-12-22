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

        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("Open Android settings").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()

        val map = hasTestTag("journey-map-view")
        compose.onNodeWithTag("home-content").performScrollToNode(map)
        compose.onNode(map).assertIsDisplayed()

        compose.onNodeWithText("Journey").performClick()
        compose.onNode(map).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("journey-destination").performScrollTo().performTextInput("Test destination")
        compose.onNodeWithText("Start Journey").performScrollTo().performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Journey in Progress").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(map).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("I'm Safe (End)").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Back").performClick()

        compose.onNodeWithText("Contacts").performClick()
        compose.onNodeWithText("Your safety circle").assertIsDisplayed()
        compose.onNodeWithText("Add contact").performClick()
        compose.onNodeWithTag("contact-name").performTextInput("Test Contact")
        compose.onNodeWithTag("contact-phone").performTextInput("+12025550101")
        compose.onNodeWithText("Save Contact").performScrollTo().performClick()
        compose.onNodeWithTag("contacts-content").performScrollToNode(hasText("Test Contact"))
        compose.onNodeWithText("Test Contact").assertIsDisplayed()
        compose.onNodeWithContentDescription("Options for Test Contact").performClick()
        compose.onNodeWithText("Edit contact").performClick()
        compose.onNodeWithTag("contact-name").assertTextContains("Test Contact")
        compose.onNodeWithTag("contact-name").performTextReplacement("Edited Contact")
        compose.onNodeWithText("Save Changes").performScrollTo().performClick()
        compose.onNodeWithTag("contacts-content").performScrollToNode(hasText("Edited Contact"))
        compose.onNodeWithText("Test Contact").assertDoesNotExist()
        compose.onNodeWithContentDescription("Options for Edited Contact").performClick()
        compose.onNodeWithText("Remove contact").performClick()
        compose.onNodeWithText("Remove").performClick()
        compose.onNodeWithText("Edited Contact").assertDoesNotExist()

        compose.onNodeWithText("Profile").performClick()
        compose.onNodeWithTag("profile-content").performScrollToNode(hasText("Edit profile"))
        compose.onNodeWithText("Edit profile").performClick()
        compose.onNodeWithTag("profile-name").performTextReplacement("Test Profile")
        compose.onNodeWithTag("profile-content").performScrollToNode(hasText("Save profile"))
        compose.onNodeWithText("Save profile").performClick()
        compose.onNodeWithTag("profile-content").performScrollToNode(hasText("Test Profile"))
        compose.onNodeWithText("Test Profile").assertIsDisplayed()
        compose.onNodeWithTag("profile-content").performScrollToNode(hasText("Edit medical details"))
        compose.onNodeWithText("Edit medical details").performClick()
        compose.onNodeWithTag("profile-blood-group").performTextInput("A+")
        compose.onNodeWithTag("profile-content").performScrollToNode(hasText("Save medical details"))
        compose.onNodeWithText("Save medical details").performClick()
        compose.onNodeWithTag("profile-content").performScrollToNode(hasText("A+"))
        compose.onNodeWithText("A+").assertIsDisplayed()
        compose.onNodeWithTag("profile-content").performScrollToNode(hasText("Exit Demo Mode"))
        compose.onNodeWithText("Exit Demo Mode").performClick()
        compose.onNodeWithText("Continue as Demo User").assertIsDisplayed()
    }
}
