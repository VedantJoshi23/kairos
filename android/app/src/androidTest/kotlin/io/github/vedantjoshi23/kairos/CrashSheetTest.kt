package io.github.vedantjoshi23.kairos

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * QA F3: the "Kairos closed unexpectedly" sheet came back on every return from Settings, even
 * after Dismiss or Settings › Crash reports › Delete. Its state now belongs to the activity.
 */
@RunWith(AndroidJUnit4::class)
class CrashSheetTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val title = "Kairos closed unexpectedly last time"

    @Before
    fun setUp() = CrashGuard.record(context, "CrashSheetTest", IllegalStateException("test crash"))

    @After
    fun tearDown() = CrashGuard.clear(context)

    private fun waitFor(text: String, present: Boolean = true) =
        compose.waitUntil(15_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() == present }

    private fun toSettingsAndBack(scenario: ActivityScenario<MainActivity>, whileThere: () -> Unit = {}) {
        compose.onNode(hasContentDescription("Settings")).performClick()
        compose.waitForIdle()
        Thread.sleep(1_500)
        whileThere()
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(15_000) { compose.onAllNodes(hasContentDescription("Settings")).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        Thread.sleep(1_000)
    }

    @Test
    fun aDismissedSheetStaysDismissedAfterSettings() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitFor(title)
            compose.onNode(hasText("Dismiss")).performClick()
            waitFor(title, present = false)
            toSettingsAndBack(scenario)
            compose.onNode(hasText(title)).assertDoesNotExist()
        }
    }
}
