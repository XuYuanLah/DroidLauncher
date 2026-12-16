package com.xuyuanlah.droidlauncher

import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xuyuanlah.droidlauncher.TestSupport.assertEveryActionIsLabelled
import com.xuyuanlah.droidlauncher.data.FontRepository
import com.xuyuanlah.droidlauncher.data.Style
import com.xuyuanlah.droidlauncher.data.ThemeMode
import com.xuyuanlah.droidlauncher.ui.home.Nudge
import com.xuyuanlah.droidlauncher.ui.home.NudgeScreen
import com.xuyuanlah.droidlauncher.ui.theme.DroidLauncherTheme
import com.xuyuanlah.droidlauncher.ui.theme.rememberLook
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The pause before a distracting app: Go back works at once, Open only after the countdown. */
@RunWith(AndroidJUnit4::class)
class NudgeScreenTest {

    @get:Rule
    val rule = createComposeRule()

    @Before
    fun enableChecks() {
        rule.enableAccessibilityChecks(TestSupport.validator())
    }

    @Test
    fun countdownThenOpen() {
        var opened = 0
        var back = 0
        // Step the clock by hand to see the countdown; the breathing circles never settle.
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val context = LocalContext.current
            val fonts = remember { FontRepository(context) }
            DroidLauncherTheme(rememberLook(Style(themeMode = ThemeMode.Dark), fonts)) {
                NudgeScreen(
                    nudge = Nudge(TestSupport.app("Videos"), usage = null, usageLoaded = true),
                    seconds = 3,
                    onOpen = { opened++ },
                    onBack = { back++ },
                )
            }
        }
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Open in 3").assertIsNotEnabled()
        rule.onNodeWithText("Allow Usage access", substring = true).assertExists()
        TestSupport.screenshot("nudge_waiting")
        rule.assertEveryActionIsLabelled()
        rule.onRoot().tryPerformAccessibilityChecks()

        rule.onNodeWithText("Go back").performClick()
        assertEquals(1, back)

        rule.mainClock.advanceTimeBy(3_000)
        rule.onNodeWithText("Open Videos").assertIsEnabled().performClick()
        assertEquals(1, opened)
        TestSupport.screenshot("nudge_ready")
    }
}
