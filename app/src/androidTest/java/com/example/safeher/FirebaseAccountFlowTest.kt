package com.example.safeher

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FirebaseAccountFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun registerSaveProfileLogOutAndSignIn() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        assumeTrue(InstrumentationRegistry.getArguments().getString("firebaseEmulator") == "true")
        val context = instrumentation.targetContext
        check(FirebaseApp.getApps(context).none { it.name == FirebaseApp.DEFAULT_APP_NAME }) {
            "Run this test using the CI build without a production Firebase configuration."
        }

        val firebase = FirebaseApp.initializeApp(
            context,
            FirebaseOptions.Builder()
                .setApplicationId("1:123456789:android:0123456789abcdef")
                .setApiKey("fake-api-key")
                .setProjectId("demo-safeher")
                .build()
        )
        val auth = FirebaseAuth.getInstance(firebase)
        auth.useEmulator("10.0.2.2", 9099)
        FirebaseFirestore.getInstance(firebase).useEmulator("10.0.2.2", 8080)

        val email = "safeher-${System.currentTimeMillis()}@example.test"
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitForText("Get Started")
            compose.onNodeWithText("Get Started").performClick()
            compose.onNodeWithText("Don't have an account? Register").performScrollTo().performClick()

            enter("register-name", "Test Account")
            enter("register-email", email)
            enter("register-phone", "+12025550101")
            enter("register-password", "example-password-123")
            compose.onNodeWithText("Register").performScrollTo().performClick()
            waitForText("Home")

            val map = hasTestTag("journey-map-view")
            compose.onNodeWithTag("home-content").performScrollToNode(map)
            compose.onNode(map).assertIsDisplayed()
            compose.onNodeWithTag("home-content").performScrollToNode(hasText("Allow location access to show your position."))
            compose.onNodeWithText("Allow location access to show your position.").assertIsDisplayed()

            compose.onNodeWithText("Journey").performClick()
            compose.onNode(map).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Allow location access to show your position.").performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("Back").performClick()

            compose.onNodeWithText("Profile").performClick()
            waitForText("Test Account")
            compose.onNodeWithTag("profile-content").performScrollToNode(hasText("Edit profile"))
            compose.onNodeWithText("Edit profile").performClick()
            compose.onNodeWithTag("profile-name").performTextReplacement("Updated Account")
            compose.onNodeWithTag("profile-content").performScrollToNode(hasText("Save profile"))
            compose.onNodeWithText("Save profile").performClick()
            compose.waitUntil(15_000) {
                compose.onAllNodesWithText("Saving…").fetchSemanticsNodes().isEmpty() &&
                    compose.onAllNodesWithText("Save profile").fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithTag("profile-content").performScrollToNode(hasText("Updated Account"))

            compose.onNodeWithTag("profile-content").performScrollToNode(hasText("Edit medical details"))
            compose.onNodeWithText("Edit medical details").performClick()
            compose.onNodeWithTag("profile-blood-group").performTextInput("O+")
            scenario.onActivity { activity ->
                WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                    .hide(WindowInsetsCompat.Type.ime())
            }
            compose.onNodeWithText("Save medical details").performScrollTo().performClick()
            waitForText("Edit medical details")
            compose.onNodeWithTag("profile-content").performScrollToNode(hasText("O+"))
            compose.onNodeWithText("O+").assertIsDisplayed()

            compose.onNodeWithTag("profile-content").performScrollToNode(hasText("Manage trusted contacts"))
            compose.onNodeWithText("Manage trusted contacts").performClick()
            compose.onNodeWithText("Add contact").performClick()
            enter("contact-name", "Emergency Test")
            enter("contact-phone", "+12025550101")
            compose.onNodeWithText("Save Contact").performScrollTo().performClick()
            waitForText("Your safety circle")
            compose.onNodeWithTag("contacts-content").performScrollToNode(hasContentDescription("Options for Emergency Test"))
            compose.onNodeWithContentDescription("Options for Emergency Test").performClick()
            compose.onNodeWithText("Edit contact").performClick()
            compose.onNodeWithTag("contact-phone").assertTextContains("+12025550101")
            compose.onNodeWithTag("contact-phone").performTextReplacement("+12025550102")
            compose.onNodeWithText("Save Changes").performScrollTo().performClick()
            waitForText("Your safety circle")
            waitForText("+12025550102")
            compose.onNodeWithContentDescription("Back").performClick()

            compose.onNodeWithTag("profile-content").performScrollToNode(hasText("Log out"))
            compose.onNodeWithText("Log out").performClick()
            enter("login-email", email)
            enter("login-password", "example-password-123")
            compose.onNodeWithText("Login").performScrollTo().performClick()
            waitForText("Home")
            compose.onNodeWithText("Profile").performClick()
            waitForText("Updated Account")
            compose.onNodeWithTag("profile-content").performScrollToNode(hasText("O+"))
            compose.onNodeWithText("O+").assertIsDisplayed()
            compose.onNodeWithTag("profile-content").performScrollToNode(hasText("Manage trusted contacts"))
            compose.onNodeWithText("Manage trusted contacts").performClick()
            waitForText("+12025550102")
            compose.onNodeWithText("+12025550101").assertDoesNotExist()
        }
        auth.signOut()
    }

    private fun enter(tag: String, value: String) {
        compose.onNodeWithTag(tag).performScrollTo().performTextInput(value)
    }

    private fun waitForText(text: String) {
        try {
            compose.waitUntil(15_000) {
                compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: ComposeTimeoutException) {
            throw AssertionError("Expected '$text' on screen.\n${compose.onRoot().printToString()}", e)
        }
    }
}
