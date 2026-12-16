package com.xuyuanlah.droidlauncher

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xuyuanlah.droidlauncher.TestSupport.assertEveryActionIsLabelled
import com.xuyuanlah.droidlauncher.data.BackgroundKind
import com.xuyuanlah.droidlauncher.data.ContrastLogic
import com.xuyuanlah.droidlauncher.data.EventInfo
import com.xuyuanlah.droidlauncher.data.Folder
import com.xuyuanlah.droidlauncher.data.FolderLogic
import com.xuyuanlah.droidlauncher.data.FontRepository
import com.xuyuanlah.droidlauncher.data.Gesture
import com.xuyuanlah.droidlauncher.data.HomeElement
import com.xuyuanlah.droidlauncher.data.HomeSettings
import com.xuyuanlah.droidlauncher.data.InfoLines
import com.xuyuanlah.droidlauncher.data.MusicInfo
import com.xuyuanlah.droidlauncher.data.NotificationInfo
import com.xuyuanlah.droidlauncher.data.Style
import com.xuyuanlah.droidlauncher.data.ThemeMode
import com.xuyuanlah.droidlauncher.data.WeatherInfo
import com.xuyuanlah.droidlauncher.ui.home.FolderActions
import com.xuyuanlah.droidlauncher.ui.home.HomeScreen
import com.xuyuanlah.droidlauncher.ui.home.ListMode
import com.xuyuanlah.droidlauncher.ui.home.MusicControls
import com.xuyuanlah.droidlauncher.ui.theme.DroidLauncherTheme
import com.xuyuanlah.droidlauncher.ui.theme.rememberLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The home screen with made-up apps on a known background: favorites, the A-Z list and rail,
 * search, folders, the info header, gestures, large text and a light theme. Every test also runs
 * the Accessibility Test Framework over the screen and saves a screenshot.
 */
@RunWith(AndroidJUnit4::class)
class HomeScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val now = System.currentTimeMillis()
    private val fullInfo = InfoLines(
        weather = WeatherInfo("28°", "Clear", "☀︎"),
        nextEvent = EventInfo(1, "Movie night", now + 3_600_000, now + 7_200_000),
        notification = NotificationInfo("note", "org.example.messages", "Messages", now - 300_000, "Alex", "See you at eight"),
        music = MusicInfo(
            title = "Blue in Green",
            artist = "Miles Davis",
            playing = false,
            packageName = "org.example.music",
            album = "Kind of Blue",
            durationMs = 337_000,
            positionMs = 60_000,
            canSeek = true,
        ),
    )

    /** Dark text-on-color look, so contrast checks don't depend on the emulator's wallpaper. */
    private val darkStyle = Style(themeMode = ThemeMode.Dark, background = BackgroundKind.Solid, backgroundColor = 0xFF101418)

    private fun key(label: String) = TestSupport.apps.first { it.label == label }.key

    /** HomeScreen with its state held here, recording what it asks for. */
    private inner class Harness(
        favorites: List<String> = listOf(key("Mail"), key("Maps"), key("Music")),
        style: Style = darkStyle,
        mode: ListMode = ListMode.Favorites,
        val info: InfoLines = InfoLines(),
        visible: Set<HomeElement> = HomeSettings().visible,
        folders: List<Folder> = emptyList(),
    ) {
        var mode by mutableStateOf(mode)
        var query by mutableStateOf("")
        var settings by mutableStateOf(
            HomeSettings(favorites = favorites, style = style, visible = visible, folders = folders),
        )
        val recorder = TestSupport.RecordingActions()
        val gestures = mutableListOf<Gesture>()
        var settingsOpened = 0
        val music = mutableListOf<String>()
        val dismissed = mutableListOf<String>()

        @Composable
        fun Content() {
            val context = LocalContext.current
            val fonts = remember { FontRepository(context) }
            DroidLauncherTheme(rememberLook(settings.style, fonts)) {
                HomeScreen(
                    apps = TestSupport.apps,
                    searchableApps = TestSupport.apps,
                    folderActions = FolderActions(),
                    settings = settings,
                    info = info,
                    mode = mode,
                    query = query,
                    actions = recorder.actions,
                    onGesture = { gestures += it },
                    backgroundImage = null,
                    showWelcome = false,
                    isDefaultHome = true,
                    onRequestDefaultHome = {},
                    onDismissWelcome = {},
                    onModeChange = { mode = it },
                    onQueryChange = { query = it },
                    onOpenSettings = { settingsOpened++ },
                    onOpenWeather = {},
                    onOpenEvent = {},
                    onOpenNotification = {},
                    onDismissNotification = { dismissed += it.key },
                    musicControls = MusicControls(
                        onPlayPause = { music += "play" },
                        onNext = { music += "next" },
                        onPrevious = { music += "previous" },
                        onSeek = { music += "seek" },
                    ),
                )
            }
        }
    }

    private fun show(harness: Harness): Harness {
        rule.setContent { harness.Content() }
        rule.waitForIdle()
        return harness
    }

    /** Screen reader labels on everything tappable, plus the framework's checks over the whole screen. */
    private fun checkAccessibility() {
        rule.assertEveryActionIsLabelled()
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    @Before
    fun enableChecks() {
        // Info header lines are small text links; see TestSupport.validator.
        rule.enableAccessibilityChecks(TestSupport.validator("Clear, 28°", "Movie night"))
    }

    @Test
    fun favorites_showAndOpen() {
        val home = show(Harness())
        rule.onNodeWithText("Mail").assertIsDisplayed()
        rule.onNodeWithText("Maps").assertIsDisplayed()
        TestSupport.screenshot("home_favorites")
        checkAccessibility()

        rule.onNodeWithText("Mail").performClick()
        assertEquals(listOf("Mail"), home.recorder.launched)
    }

    @Test
    fun favorites_emptyExplainsHowToAdd() {
        show(Harness(favorites = emptyList()))
        rule.onNodeWithText("long press an app to add it here", substring = true).assertIsDisplayed()
        TestSupport.screenshot("home_no_favorites")
        checkAccessibility()
    }

    @Test
    fun rail_lettersOpenTheListAndGearOpensSettings() {
        val home = show(Harness())
        // Screen readers press the letters directly; fingers drag along the rail.
        rule.onNodeWithText("M").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals(ListMode.AllApps, home.mode)
        rule.onNodeWithText("Maps").assertIsDisplayed()
        rule.onNodeWithText("M").assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        TestSupport.screenshot("home_all_apps")
        checkAccessibility()

        rule.onNodeWithContentDescription("Favorites").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals(ListMode.Favorites, home.mode)

        rule.onNodeWithContentDescription("Settings").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(1, home.settingsOpened)
    }

    @Test
    fun allApps_longPressMenuAddsAFavorite() {
        val home = show(Harness(mode = ListMode.AllApps))
        rule.onNodeWithText("Camera").performSemanticsAction(SemanticsActions.OnLongClick)
        rule.onNodeWithText("Add to favorites").assertIsDisplayed()
        TestSupport.screenshot("home_app_menu")
        rule.onNodeWithText("Add to favorites").performClick()
        assertEquals(listOf("Camera"), home.recorder.favoritesToggled)
    }

    @Test
    fun favorites_screenReaderCanStillOpenTheMenu() {
        // Favorites use hold-and-drag to reorder, so the menu must stay reachable as an action.
        show(Harness())
        rule.onNodeWithText("Mail")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick))
            .performSemanticsAction(SemanticsActions.OnLongClick)
        rule.onNodeWithText("Move down").assertIsDisplayed()
    }

    @Test
    fun search_findsAppsAndSaysWhenNothingMatches() {
        val home = show(Harness(mode = ListMode.Search, style = darkStyle.copy(quickActions = false)))
        rule.onNode(hasSetTextAction()).performTextInput("ma")
        rule.waitForIdle()
        assertEquals("ma", home.query)
        rule.onNodeWithText("Mail").assertIsDisplayed()
        rule.onNodeWithText("Maps").assertIsDisplayed()
        TestSupport.screenshot("home_search")
        checkAccessibility()

        home.query = "zzzz"
        rule.onNodeWithText("No apps match.").assertIsDisplayed()
    }

    @Test
    fun search_quickActionsAreLabelled() {
        val home = show(Harness(mode = ListMode.Search))
        home.query = "12*4"
        rule.onNodeWithText("48", substring = true).assertIsDisplayed()
        TestSupport.screenshot("home_search_quick_actions")
        checkAccessibility()
    }

    @Test
    fun folder_opensAsAPopup() {
        val folder = Folder("work", "Work", listOf(key("Mail"), key("Calendar"), key("Notes")))
        show(Harness(favorites = listOf(FolderLogic.favoriteKey("work"), key("Maps")), folders = listOf(folder)))
        rule.onNodeWithText("Work").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Folder, 3 apps"))
        checkAccessibility()
        rule.onNodeWithText("Work").performClick()
        rule.onNodeWithText("Calendar").assertIsDisplayed()
        TestSupport.screenshot("home_folder_open")
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun infoHeader_everyPartIsReadableAndUsable() {
        val home = show(Harness(info = fullInfo, visible = HomeSettings().visible + HomeElement.Music))
        rule.onNodeWithContentDescription("Clear, 28°").assertHasClickAction()
        rule.onNodeWithText("Movie night", substring = true).assertHasClickAction()
        TestSupport.screenshot("home_info_header")
        checkAccessibility()

        // Swipe-to-dismiss has a named action for screen readers.
        rule.onNode(hasText("See you at eight", substring = true)).performCustomAccessibilityActionWithLabel("Dismiss")
        assertEquals(listOf("note"), home.dismissed)

        rule.onNodeWithContentDescription("Play").performClick()
        rule.onNodeWithContentDescription("Next").performClick()
        rule.onNodeWithContentDescription("Previous").performClick()
        assertEquals(listOf("play", "next", "previous"), home.music)

        rule.onNodeWithContentDescription("Song position")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1:00 of 5:37"))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.5f) }
        assertTrue("seek" in home.music)
    }

    @Test
    fun emptySpace_doubleTapAndLongPress() {
        val home = show(Harness(favorites = listOf(key("Mail"))))
        // Well below the one favorite and left of the rail.
        rule.onRoot().performTouchInput { doubleClick(Offset(width * 0.4f, height - 120f)) }
        rule.waitForIdle()
        assertEquals(listOf(Gesture.DoubleTap), home.gestures)

        rule.onRoot().performTouchInput { longClick(Offset(width * 0.4f, height - 120f)) }
        rule.waitForIdle()
        assertEquals(1, home.settingsOpened)
    }

    @Test
    fun largeText_railStillFitsAndListsStayReadable() {
        val harness = Harness(mode = ListMode.AllApps)
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) { harness.Content() }
        }
        rule.waitForIdle()
        TestSupport.screenshot("large_text_home_all_apps")
        val root = rule.onRoot().getBoundsInRoot()
        val gear = rule.onNodeWithContentDescription("Settings").getBoundsInRoot()
        val a = rule.onNodeWithText("A").getBoundsInRoot()
        val b = rule.onNodeWithText("B").getBoundsInRoot()
        val where = "screen $root, A $a, B $b, gear $gear"
        assertTrue("The rail's gear runs off the screen at 200% text ($where)", gear.bottom <= root.bottom)
        assertTrue("Rail letters overlap at 200% text ($where)", b.top >= a.bottom - 1.dp)
        rule.onNodeWithContentDescription("Settings").assertIsDisplayed()
        rule.onNodeWithText("Calendar").assertIsDisplayed()
        checkAccessibility()
    }

    @Test
    fun largeText_infoHeaderAndFavorites() {
        val harness = Harness(info = fullInfo)
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) { harness.Content() }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Mail").assertIsDisplayed()
        TestSupport.screenshot("large_text_home")
        checkAccessibility()
    }

    @Test
    fun lightTheme_passesChecks() {
        val light = Style(themeMode = ThemeMode.Light, background = BackgroundKind.Solid, backgroundColor = ContrastLogic.LIGHT_SURFACE)
        show(Harness(style = light, info = fullInfo.copy(music = null)))
        rule.onNodeWithText("Mail").assertIsDisplayed()
        TestSupport.screenshot("home_light_theme")
        checkAccessibility()
    }
}
