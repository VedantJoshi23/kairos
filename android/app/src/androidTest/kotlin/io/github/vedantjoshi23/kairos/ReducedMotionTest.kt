package io.github.vedantjoshi23.kairos

import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.core.designsystem.motionMs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Reduced motion (Law 14; STD-ACCESSIBILITY rule 4) at the release gate: the in-app toggle and the
 * system animator scale of 0 each take every themed duration to 0, and with both off a duration is
 * its own value. The scale is set through the shell and restored after.
 */
@RunWith(AndroidJUnit4::class)
class ReducedMotionTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var originalScale = "1"

    @Before fun rememberTheAnimatorScale() {
        originalScale = shell("settings get global animator_duration_scale").trim().takeIf { it.toFloatOrNull() != null } ?: "1"
    }

    @After fun restoreTheAnimatorScale() {
        shell("settings put global animator_duration_scale $originalScale")
    }

    @Test fun theInAppToggleTakesDurationsToZero() {
        shell("settings put global animator_duration_scale 1")
        assertEquals(0, themedDuration(inAppToggle = true))
    }

    @Test fun aSystemAnimatorScaleOfZeroTakesDurationsToZero() {
        shell("settings put global animator_duration_scale 0")
        assertEquals(0, themedDuration(inAppToggle = false))
    }

    @Test fun withMotionOnADurationIsItsOwnValue() {
        shell("settings put global animator_duration_scale 1")
        assertEquals(300, themedDuration(inAppToggle = false))
    }

    private fun themedDuration(inAppToggle: Boolean): Int {
        var ms = -1
        rule.setContent { KairosTheme(reduceMotion = inAppToggle) { ms = motionMs(300) } }
        rule.waitForIdle()
        return ms
    }

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }
}
