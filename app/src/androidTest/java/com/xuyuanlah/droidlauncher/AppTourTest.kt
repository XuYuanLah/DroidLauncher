package com.xuyuanlah.droidlauncher

import android.os.ParcelFileDescriptor
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.apps.common.testing.accessibility.framework.integrations.AccessibilityViewCheckException
import com.xuyuanlah.droidlauncher.TestSupport.assertEveryActionIsLabelled
import com.xuyuanlah.droidlauncher.ui.settings.SettingsPage
import org.junit.AfterClass
import org.junit.Assert.fail
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The real app on the emulator, with its real apps and settings: the home screen, the A-Z list,
 * search, then every settings page. Each screen is saved as a screenshot and checked with the
 * Accessibility Test Framework; problems from all pages are reported together at the end.
 * [LargeTextTourTest] repeats the tour with the system font at 200%.
 */
@RunWith(AndroidJUnit4::class)
open class AppTourTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    /** Screenshot names start with this, so both tours can share the artifact folder. */
    protected open val prefix = "app"

    private val problems = mutableListOf<String>()

    private fun waitForHome() {
        rule.waitUntil(15_000) {
            rule.onAllNodes(hasContentDescription("Settings")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Screenshot, labels and the framework's checks for what is on screen now; failures are collected. */
    private fun capture(name: String) {
        rule.waitForIdle()
        TestSupport.screenshot("${prefix}_$name")
        runCatching { rule.assertEveryActionIsLabelled() }.onFailure { problems += "$name: ${it.message}" }
        val validator = TestSupport.validator()
        var error: Throwable? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            try {
                validator.check(rule.activity.window.decorView)
            } catch (e: AccessibilityViewCheckException) {
                error = e
            }
        }
        error?.let { problems += "$name: ${it.message}" }
    }

    private fun reportProblems() {
        if (problems.isNotEmpty()) fail("Accessibility problems on ${problems.size} screens:\n\n" + problems.joinToString("\n\n"))
    }

    @Test
    fun home_list_and_search() {
        waitForHome()
        TestSupport.screenshot("${prefix}_home")

        rule.onNodeWithText("A").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        TestSupport.screenshot("${prefix}_all_apps")

        // Back to favorites, then swipe up for search (the default swipe-up action).
        rule.onNodeWithContentDescription("Favorites").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        rule.onRoot().performTouchInput { swipeUp() }
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).performTextInput("set")
        rule.waitForIdle()
        // The emulator's own Settings app comes up.
        rule.onNode(hasText("Settings") and hasClickAction()).assertIsDisplayed()
        TestSupport.screenshot("${prefix}_search")
    }

    @Test
    fun settings_everyPage() {
        waitForHome()
        rule.onNodeWithContentDescription("Settings").performSemanticsAction(SemanticsActions.OnClick)
        rule.onNode(hasText("Settings") and isHeading()).assertIsDisplayed()
        capture("settings")

        SettingsPage.entries.forEach { page ->
            rule.onAllNodes(hasText(page.title) and hasClickAction()).onFirst().performScrollTo().performClick()
            rule.waitForIdle()
            rule.onNode(hasText(page.title) and isHeading()).assertIsDisplayed()
            capture("settings_${page.name.lowercase()}")
            rule.onNodeWithContentDescription("Back").performClick()
            rule.waitForIdle()
        }
        reportProblems()
    }
}

/** The same tour with the system font size at 200%, the largest Android offers. */
class LargeTextTourTest : AppTourTest() {
    override val prefix = "large_text"

    companion object {
        private fun setFontScale(scale: String) {
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            // Reading the output to the end waits for the command to finish.
            ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand("settings put system font_scale $scale"))
                .use { it.readBytes() }
            // Give the configuration change a moment to reach new activities.
            Thread.sleep(1_000)
        }

        @JvmStatic
        @BeforeClass
        fun largeText() = setFontScale("2.0")

        @JvmStatic
        @AfterClass
        fun normalText() = setFontScale("1.0")
    }
}
