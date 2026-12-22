package com.example.safeher

import android.Manifest
import android.graphics.Bitmap
import java.io.File
import android.view.View
import android.view.ViewGroup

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
import org.junit.Assert.assertTrue
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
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
            waitForText("Login")
            capture("01-sign-in")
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

            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.ACCESS_COARSE_LOCATION)
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.ACCESS_FINE_LOCATION)
            compose.onNodeWithContentDescription("Back").performClick()
            compose.onNodeWithTag("home-content").performScrollToNode(map)
            waitForText("Lat: 31.5204, Lng: 74.3587")
            assertPin(scenario)
            capture("02-home-live-map")

            compose.onNodeWithText("Journey").performClick()
            compose.onNode(map).performScrollTo().assertIsDisplayed()
            waitForText("Lat: 31.5204, Lng: 74.3587")
            assertPin(scenario)
            capture("03-safe-journey")
            compose.onNodeWithContentDescription("Back").performClick()

            compose.onNodeWithText("Profile").performClick()
            waitForText("Test Account")
            capture("04-profile")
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
            capture("05-medical-details-edit")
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
            capture("06-edit-trusted-contact")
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
            capture("07-trusted-contacts")

            compose.onNodeWithText("Home").performClick()
            val sos = hasText("SOS")
            compose.onNodeWithTag("home-content").performScrollToNode(sos)
            compose.onNode(sos).performClick()
            waitForText("Emergency SOS")
            capture("08-emergency-sos")
        }
        auth.signOut()
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val directory = requireNotNull(InstrumentationRegistry.getArguments().getString("additionalTestOutputDir"))
        val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            val file = File(directory, "slides-$name.png")
            file.parentFile?.mkdirs()
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally {
            bitmap.recycle()
        }
    }

    private fun assertPin(scenario: ActivityScenario<MainActivity>) {
        scenario.onActivity { activity ->
            val marker = findMap(activity.window.decorView)?.overlays?.filterIsInstance<Marker>()?.firstOrNull()
            val point = marker?.position
            assertTrue("The journey map has a marker at the injected coordinates",
                point != null && kotlin.math.abs(point.latitude - 31.5204) < 0.0001 &&
                    kotlin.math.abs(point.longitude - 74.3587) < 0.0001
            )
        }
    }

    private fun findMap(view: View): MapView? {
        if (view is MapView) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                findMap(view.getChildAt(index))?.let { return it }
            }
        }
        return null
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
