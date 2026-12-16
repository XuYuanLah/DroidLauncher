package com.xuyuanlah.droidlauncher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xuyuanlah.droidlauncher.TestSupport.assertEveryActionIsLabelled
import com.xuyuanlah.droidlauncher.data.BackgroundKind
import com.xuyuanlah.droidlauncher.data.FontRepository
import com.xuyuanlah.droidlauncher.data.Style
import com.xuyuanlah.droidlauncher.data.ThemeMode
import com.xuyuanlah.droidlauncher.ui.settings.CheckRow
import com.xuyuanlah.droidlauncher.ui.settings.ChoiceRows
import com.xuyuanlah.droidlauncher.ui.settings.ColorRow
import com.xuyuanlah.droidlauncher.ui.settings.ContrastNote
import com.xuyuanlah.droidlauncher.ui.settings.PickRow
import com.xuyuanlah.droidlauncher.ui.settings.SectionTitle
import com.xuyuanlah.droidlauncher.ui.settings.SliderRow
import com.xuyuanlah.droidlauncher.ui.settings.SwitchRow
import com.xuyuanlah.droidlauncher.ui.theme.DroidLauncherTheme
import com.xuyuanlah.droidlauncher.ui.theme.rememberLook
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The settings building blocks, as a screen reader sees them: each row is one control with the
 * right role and state, color dots have names, and the contrast note warns about unreadable text.
 */
@RunWith(AndroidJUnit4::class)
class SettingsWidgetsTest {

    @get:Rule
    val rule = createComposeRule()

    private var seconds by mutableStateOf(false)
    private var theme by mutableStateOf("Dark")
    private var color by mutableStateOf<Long?>(null)
    private var size by mutableIntStateOf(40)
    private var picked by mutableStateOf("Sans")
    private var checked by mutableStateOf(false)

    @Before
    fun setUp() {
        rule.enableAccessibilityChecks(TestSupport.validator())
        rule.setContent {
            val context = LocalContext.current
            val fonts = remember { FontRepository(context) }
            DroidLauncherTheme(rememberLook(Style(themeMode = ThemeMode.Dark), fonts)) {
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SectionTitle("Clock")
                        SwitchRow("Show seconds", seconds, subtitle = "Ticks every second") { seconds = it }
                        ChoiceRows(listOf("Dark", "Light"), theme, { it }) { theme = it }
                        SliderRow("Icon size", size, 24..64, step = 4, suffix = " dp") { size = it }
                        PickRow("Sans", selected = picked == "Sans") { picked = "Sans" }
                        PickRow("Serif", selected = picked == "Serif") { picked = "Serif" }
                        CheckRow("Distracting", checked) { checked = it }
                        // White text on a white background: the note must say it is hard to read.
                        ContrastNote(Style(background = BackgroundKind.Solid, backgroundColor = 0xFFFFFFFF))
                        ColorRow("Text color", color, allowAuto = true) { color = it }
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun screenshotAndChecks() {
        TestSupport.screenshot("settings_controls")
        rule.assertEveryActionIsLabelled()
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun switchRow_isOneSwitch() {
        // The row and its Switch are a single stop, so the state is read with the label.
        rule.onAllNodes(isToggleable()).assertCountEquals(2) // the switch row and the check row
        rule.onNodeWithText("Show seconds")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assertIsOff()
            .performClick()
            .assertIsOn()
        assertEquals(true, seconds)
    }

    @Test
    fun checkRow_isOneCheckbox() {
        rule.onNodeWithText("Distracting")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
            .assertIsOff()
            .performClick()
            .assertIsOn()
        assertEquals(true, checked)
    }

    @Test
    fun choices_areRadioButtons() {
        rule.onNodeWithText("Dark").assertIsSelected()
        rule.onNodeWithText("Light")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsNotSelected()
            .performClick()
            .assertIsSelected()
        assertEquals("Light", theme)
    }

    @Test
    fun pickRows_sayWhichIsChosen() {
        rule.onNodeWithText("Sans").assertIsSelected()
        rule.onNodeWithText("Serif").assertIsNotSelected().performClick()
        assertEquals("Serif", picked)
    }

    @Test
    fun slider_readsItsLabelAndValue() {
        rule.onNodeWithContentDescription("Icon size")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "40 dp"))
    }

    @Test
    fun colorDots_haveNamesAndSelection() {
        rule.onNodeWithContentDescription("Coral").performScrollTo().assertIsNotSelected().performClick()
        assertEquals(0xFFF08A7E, color)
        rule.onNodeWithContentDescription("Coral").assertIsSelected()
    }

    @Test
    fun contrastNote_warnsAboutUnreadableText() {
        rule.onAllNodesWithText("hard to read", substring = true).assertCountEquals(1)
        rule.onNodeWithText("1:1", substring = true).assertExists()
    }
}
