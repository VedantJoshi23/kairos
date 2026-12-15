package io.github.vedantjoshi23.kairos

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightItem
import io.github.vedantjoshi23.kairos.settings.ReadinessList
import io.github.vedantjoshi23.kairos.settings.ReadinessRow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** UX-20 through Compose semantics (Law 14): status as text, a named 48 dp "Fix" only where one is needed, 200% font. */
@RunWith(AndroidJUnit4::class)
class AlarmReadinessSemanticsTest {
    @get:Rule val rule = createComposeRule()

    private val rows = listOf(
        ReadinessRow(PreflightItem.NOTIFICATIONS, "Notifications", false, "Off. Alarms can't ring until notifications are on."),
        ReadinessRow(PreflightItem.FULL_SCREEN_INTENT, "Full-screen alarms", true, "On"),
        ReadinessRow(PreflightItem.ALARM_VOLUME, "Alarm volume", true, "On"),
        ReadinessRow(PreflightItem.PRECISION, "Precise location", false, "Approximate only. Short distances may not ring in time."),
    )

    private fun show(fontScale: Float = 1f, onFix: (ReadinessRow) -> Unit = {}) {
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                // A Column, as in Settings: loose children of the root would be stacked on top of each other.
                KairosTheme { Column { ReadinessList(rows, onFix) } }
            }
        }
    }

    @Test fun eachRowStatesItsStatusInWordsAndOnlyAWarningOffersFix() {
        val fixed = mutableListOf<PreflightItem>()
        show(onFix = { fixed += it.item })
        rule.onNodeWithText("Alarm readiness").assertExists()
        rule.onNodeWithText("Full-screen alarms").assertExists()
        rule.onNodeWithText("Off. Alarms can't ring until notifications are on.").assertExists()
        rule.onNodeWithContentDescription("Fix notifications").assertHasClickAction().assertTouchHeightIsEqualTo(48.dp).performClick()
        rule.onNodeWithContentDescription("Fix precise location").assertExists()
        rule.onNodeWithContentDescription("Fix alarm volume").assertDoesNotExist()
        rule.runOnIdle { assertEquals(listOf(PreflightItem.NOTIFICATIONS), fixed) }
    }

    @Test fun theFixesStayReachableAtTwoHundredPercentFont() {
        show(fontScale = 2f)
        rule.onNodeWithContentDescription("Fix notifications").assertHasClickAction()
        rule.onNodeWithContentDescription("Fix precise location").assertHasClickAction()
    }
}
