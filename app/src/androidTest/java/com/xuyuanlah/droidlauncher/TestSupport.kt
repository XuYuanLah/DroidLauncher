package com.xuyuanlah.droidlauncher

import android.content.ComponentName
import android.graphics.Bitmap
import android.os.Process
import android.util.Log
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.services.storage.TestStorage
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.checks.TouchTargetSizeCheck
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityViewCheckResult
import com.xuyuanlah.droidlauncher.data.AppEntry
import com.xuyuanlah.droidlauncher.ui.home.AppActions
import org.hamcrest.Description
import org.hamcrest.Matcher
import org.hamcrest.CoreMatchers.anyOf
import org.hamcrest.TypeSafeMatcher
import org.junit.Assert.assertTrue

/** Shared by the UI tests: screenshots, accessibility checks and a few fake apps. */
object TestSupport {

    private const val TAG = "DroidLauncherTest"

    /**
     * Saves the whole screen (dialogs and menus included) as screenshots/[name].png. CI uploads the
     * folder as the "ui-test-screenshots" artifact. A failed capture is logged, never a test failure.
     */
    fun screenshot(name: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        val bitmap = runCatching { instrumentation.uiAutomation.takeScreenshot() }.getOrNull()
        if (bitmap == null) {
            Log.w(TAG, "No screenshot for $name")
            return
        }
        runCatching {
            TestStorage().openOutputFile("screenshots/$name.png").use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }.onFailure { Log.w(TAG, "Could not save screenshot $name", it) }
        bitmap.recycle()
    }

    /** Labels of the A-Z rail's letters, which screen readers press one by one. */
    private val railLabels: Set<String> =
        (('A'..'Z').map { it.toString() } + listOf("Favorites", "Settings", "Numbers and symbols")).toSet()

    /**
     * Accessibility Test Framework checks (labels, touch targets, contrast and more), failing a test
     * on any error. Deliberate exceptions, each kept as narrow as possible:
     * - The rail's letters are small: fingers drag along the whole rail, and each letter is a target
     *   only for screen readers, which press it without touching it.
     * - Lines of the home screen's info header (weather, next event) keep their text spacing; Compose
     *   still widens their touch area to 48 dp, which the framework can't see. Pass their labels in
     *   [inlineLinks].
     */
    fun validator(vararg inlineLinks: String): AccessibilityValidator =
        AccessibilityValidator()
            .setRunChecksFromRootView(true)
            .setThrowExceptionFor(AccessibilityCheckResultType.ERROR)
            .setSuppressingResultMatcher(
                anyOf(
                    touchTargetOf { it in railLabels },
                    touchTargetOf { label -> inlineLinks.any { label.contains(it) } },
                ),
            )

    private fun touchTargetOf(label: (String) -> Boolean): Matcher<AccessibilityViewCheckResult> =
        object : TypeSafeMatcher<AccessibilityViewCheckResult>() {
            override fun describeTo(description: Description) {
                description.appendText("touch target size result for a deliberately small element")
            }

            override fun matchesSafely(result: AccessibilityViewCheckResult): Boolean {
                if (result.accessibilityHierarchyCheck != TouchTargetSizeCheck::class.java) return false
                val element = result.element ?: return false
                val text = listOfNotNull(element.contentDescription?.toString(), element.text?.toString())
                return text.any { it.isNotBlank() && label(it.trim()) }
            }
        }

    /**
     * Every node a finger or screen reader can activate has something to read: its own text or a
     * content description (merged from its children, as TalkBack reads it).
     */
    fun ComposeTestRule.assertEveryActionIsLabelled() {
        val nodes = onAllNodes(hasClickAction()).fetchSemanticsNodes()
        nodes.forEach { node ->
            val config = node.config
            val text = config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text } +
                config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()
            val description = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()
            val hidden = config.getOrNull(SemanticsProperties.HideFromAccessibility) != null
            assertTrue(
                "A clickable element at ${node.boundsInRoot} has no text or description for screen readers: $config",
                hidden || text.isNotBlank() || description.isNotBlank(),
            )
        }
    }

    fun app(label: String, pkg: String = "org.example.${label.lowercase().filter { it.isLetter() }}"): AppEntry =
        AppEntry(
            key = "$pkg/.Main#0",
            label = label,
            component = ComponentName(pkg, "$pkg.Main"),
            user = Process.myUserHandle(),
        )

    val apps: List<AppEntry> = listOf(
        "Calendar", "Camera", "Clock", "Files", "Mail", "Maps", "Messages", "Music", "Notes", "Photos",
        "Settings", "Weather", "Zoom", "2048",
    ).map { app(it) }

    private val iconColors = listOf(
        Color(0xFF7FB2F0), Color(0xFFF08A7E), Color(0xFF9AD0C2), Color(0xFFF4C27A), Color(0xFFC9A7E8),
    )

    /** A plain round icon, so screenshots look like a real list without real apps. */
    fun icon(app: AppEntry): ImageBitmap {
        val size = 96
        val image = ImageBitmap(size, size)
        val paint = Paint().apply { color = iconColors[(app.label.hashCode() and 0x7FFFFFFF) % iconColors.size] }
        Canvas(image).drawCircle(Offset(size / 2f, size / 2f), size / 2f, paint)
        return image
    }

    /** App actions that record what was asked instead of starting apps. */
    class RecordingActions {
        val launched = mutableListOf<String>()
        val favoritesToggled = mutableListOf<String>()

        val actions = AppActions(
            loadIcon = { icon(it) },
            isMainProfile = { true },
            launch = { launched += it.label },
            toggleFavorite = { favoritesToggled += it.label },
            moveFavorite = { _, _ -> },
            rename = { _, _ -> },
            hide = {},
            appInfo = {},
            changeIcon = {},
            resetIcon = {},
            hasCustomIcon = { false },
        )
    }
}
