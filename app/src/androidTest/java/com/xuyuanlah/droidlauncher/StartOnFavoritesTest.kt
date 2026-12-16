package com.xuyuanlah.droidlauncher

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xuyuanlah.droidlauncher.ui.home.HomeViewModel
import com.xuyuanlah.droidlauncher.ui.home.ListMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The launcher's starting view is the favorites: pressing Home and coming back to the launcher
 * land there, not on the A-Z list, search or settings.
 */
@RunWith(AndroidJUnit4::class)
class StartOnFavoritesTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun vm(): HomeViewModel {
        var vm: HomeViewModel? = null
        rule.runOnUiThread { vm = ViewModelProvider(rule.activity)[HomeViewModel::class.java] }
        return vm!!
    }

    private fun waitForHome() {
        rule.waitUntil(15_000) {
            rule.onAllNodes(hasContentDescription("Settings")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun openAllApps() {
        rule.onNodeWithText("A").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals(ListMode.AllApps, vm().mode.value)
    }

    /**
     * What the system does when Home is pressed with the launcher already running: the home
     * intent goes to the existing activity's onNewIntent. Starting the intent from the test can
     * open a second copy of the activity instead, so it is delivered directly.
     */
    private fun pressHome() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        instrumentation.runOnMainSync { instrumentation.callActivityOnNewIntent(rule.activity, home) }
    }

    private fun waitForFavorites() {
        val vm = vm()
        rule.waitUntil(10_000) { vm.mode.value == ListMode.Favorites && !vm.settingsOpen.value }
        rule.waitForIdle()
        assertEquals(0, rule.onAllNodes(hasText("Settings") and isHeading()).fetchSemanticsNodes().size)
    }

    @Test
    fun startsOnFavorites() {
        waitForHome()
        assertEquals(ListMode.Favorites, vm().mode.value)
    }

    @Test
    fun home_fromAllApps_showsFavorites() {
        waitForHome()
        openAllApps()
        pressHome()
        waitForFavorites()
    }

    @Test
    fun home_fromSettings_showsFavorites() {
        waitForHome()
        rule.onNodeWithContentDescription("Settings").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(5_000) { rule.onAllNodes(hasText("Settings") and isHeading()).fetchSemanticsNodes().isNotEmpty() }
        pressHome()
        waitForFavorites()
    }

    @Test
    fun closingSettings_showsFavorites() {
        waitForHome()
        openAllApps()
        rule.onNodeWithContentDescription("Settings").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(5_000) { rule.onAllNodes(hasText("Settings") and isHeading()).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Done").performSemanticsAction(SemanticsActions.OnClick)
        waitForFavorites()
    }

    @Test
    fun comingBack_afterLeaving_showsFavorites() {
        waitForHome()
        openAllApps()
        // Another app on top (or the screen off) stops the launcher; then it comes back.
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitForFavorites()
    }
}
