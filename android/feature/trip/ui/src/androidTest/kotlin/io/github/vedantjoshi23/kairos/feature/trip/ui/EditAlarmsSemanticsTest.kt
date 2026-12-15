package io.github.vedantjoshi23.kairos.feature.trip.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmTriggerMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightInput
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UX-15, "Edit alarms" during a trip (FEAT-ARRIVAL-ALARM §3; Law 1; Law 14): the sheet's rows are
 * labelled and at least 48 dp, the last alarm of a stop cannot be removed, nothing is saved
 * until something changed, and the edit that is sent holds the stop's whole alarm list.
 */
@RunWith(AndroidJUnit4::class)
class EditAlarmsSemanticsTest {
    @get:Rule val rule = createComposeRule()

    private val ready = PreflightInput(
        disclosureRecorded = true, locationPermissionGranted = true, systemLocationOn = true,
        fixSourceAvailable = true, preciseGranted = true, reportedAccuracyM = null,
        notificationsGranted = true, alarmVolume = 16, alarmVolumeMax = 16, fullScreenIntentAvailable = true,
        smallestRadiusM = 500.0,
    )

    private fun context(distanceM: Double? = null) = PlanContext(
        distanceToM = { _, _ -> distanceM },
        preflight = { smallest -> ready.copy(smallestRadiusM = smallest) },
    )

    private fun stop(vararg radii: Double) = EditableStop(
        id = "s1",
        name = "Chemist",
        lat = 19.0,
        lon = 72.8,
        alarms = radii.mapIndexed { i, r -> EditableAlarm("a$i", r, r) },
    )

    private fun show(stops: List<EditableStop>, ctx: PlanContext = context(), fontScale: Float = 1f, onSave: (List<StopAlarmEdit>) -> Unit = {}) =
        rule.setContent {
            Host(fontScale) { EditAlarmsSheet(stops, ctx, TravelMode.WALK, onSave = onSave, onFix = {}, onBack = {}) }
        }

    @Composable
    private fun Host(fontScale: Float, content: @Composable () -> Unit) {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) { KairosTheme { content() } }
    }

    @Test
    fun theRowsAreLabelledAndBigEnough() {
        show(listOf(stop(2_000.0, 500.0)))
        rule.onNodeWithText("Edit alarms").assertExists()
        rule.onNodeWithText("Rings within 2 km").assertExists()
        rule.onNodeWithContentDescription("Change distance for alarm 1 at Chemist, now 2 km").assertHeightIsAtLeast(48.dp)
        rule.onNodeWithContentDescription("Remove alarm 2 at Chemist").assertIsEnabled().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun theLastAlarmOfAStopCannotBeRemoved() {
        show(listOf(stop(1_000.0)))
        rule.onNodeWithContentDescription("Remove alarm 1 at Chemist").assertIsNotEnabled()
        rule.onNodeWithText("A stop keeps at least one alarm. To stop alarms for it, end the trip or mark it done.").assertExists()
    }

    @Test
    fun saveWaitsForAChange() {
        show(listOf(stop(1_000.0, 300.0)))
        rule.onNodeWithContentDescription("Save alarms for this trip").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Remove alarm 2 at Chemist").performClick()
        rule.onNodeWithContentDescription("Save alarms for this trip").assertIsEnabled()
    }

    @Test
    fun removingOneAlarmSendsTheOthersAndKeepsThemRadiusAlarms() {
        var sent: List<StopAlarmEdit> = emptyList()
        show(listOf(stop(1_000.0, 300.0)), onSave = { sent = it })
        rule.onNodeWithContentDescription("Remove alarm 2 at Chemist").performClick()
        rule.onNodeWithContentDescription("Save alarms for this trip").performClick()
        assertEquals(listOf(StopAlarmEdit("s1", listOf("a0"), listOf(1_000.0), listOf(AlarmTriggerMode.RADIUS))), sent)
    }

    @Test
    fun addingAnAlarmIsCappedAtThree() {
        show(listOf(stop(5_000.0, 2_000.0, 500.0)))
        rule.onNodeWithText("Add another alarm").assertIsNotEnabled()
    }

    @Test
    fun beingInsideANewDistanceAsksFirst() {
        var sent: List<StopAlarmEdit> = emptyList()
        // 150 m away; the new alarm (200 m) is already inside.
        show(listOf(stop(300.0)), context(150.0), onSave = { sent = it })
        rule.onNodeWithText("Add another alarm").performClick()
        rule.onNodeWithContentDescription("Save alarms for this trip").performClick()
        assertTrue(sent.isEmpty())
        rule.onNodeWithText("Save anyway").performClick()
        val edit = sent.single()
        assertEquals(listOf(AlarmTriggerMode.RADIUS, AlarmTriggerMode.PENDING_ARRIVAL), edit.triggerModes)
    }

    @Test
    fun theRulesRefuseAnUnarmedStopAndAnInvalidDistance() {
        val s = stop(1_000.0)
        assertTrue(AlarmEditRules.valid(listOf(s), mapOf("s1" to s.alarms)))
        assertFalse(AlarmEditRules.valid(listOf(s), mapOf("s1" to emptyList())))
        assertFalse(AlarmEditRules.valid(listOf(s), mapOf("s1" to listOf(EditableAlarm("a0", 10.0, 1_000.0)))))
        assertFalse(AlarmEditRules.dirty(listOf(s), mapOf("s1" to s.alarms)))
    }

    @Test
    fun theSheetFitsAt200PercentFont() {
        show(listOf(stop(2_000.0, 500.0)), fontScale = 2f)
        rule.onNodeWithContentDescription("Remove alarm 1 at Chemist").assertExists()
        rule.onNodeWithContentDescription("Save alarms for this trip").assertExists()
    }
}
