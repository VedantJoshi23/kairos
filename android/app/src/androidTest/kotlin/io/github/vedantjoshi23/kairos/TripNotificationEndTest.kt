package io.github.vedantjoshi23.kairos

import android.Manifest
import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmContent
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopId
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.ErrandIntents
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * "End trip" in the trip notification (UX-BRIEF §3.6; R2; Law 1): while an alarm is armed it
 * opens the app to the same "End this trip?" dialog as the trip card, rather than ending the
 * trip from the shade. "Keep trip" keeps it; "End trip" ends it.
 */
@RunWith(AndroidJUnit4::class)
class TripNotificationEndTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val pkg = context.packageName

    // Far from wherever the emulator says it is: the alarms stay armed.
    private val far = LatLng(-43.0, 171.0)

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }

    private fun eventually(timeoutMs: Long = 15_000, condition: () -> Boolean): Boolean {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (runCatching(condition).getOrDefault(false)) return true
            Thread.sleep(200)
        }
        return runCatching(condition).getOrDefault(false)
    }

    private fun endAction(): Notification.Action? =
        context.getSystemService(NotificationManager::class.java).activeNotifications
            .map { it.notification }
            .firstOrNull { it.extras.getCharSequence(NotificationCompat.EXTRA_TITLE)?.toString() == "Errand trip" }
            ?.actions?.firstOrNull { it.title.toString() == "End trip" }

    private fun waitFor(text: String, present: Boolean = true) =
        compose.waitUntil(15_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() == present }

    @Before
    fun setUp() {
        val ui = instrumentation.uiAutomation
        ui.grantRuntimePermission(pkg, Manifest.permission.ACCESS_FINE_LOCATION)
        ui.grantRuntimePermission(pkg, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) ui.grantRuntimePermission(pkg, Manifest.permission.POST_NOTIFICATIONS)
        shell("input keyevent KEYCODE_WAKEUP")
        shell("wm dismiss-keyguard")
    }

    @After
    fun tearDown() {
        if (TripService.active.value) context.startService(Intent(context, TripService::class.java).setAction(TripService.ACTION_END))
        eventually { !TripService.active.value }
    }

    private fun stop(name: String, mNorth: Double) = StopPlan(
        id = StopId(name),
        name = name,
        position = LatLng(far.lat + mNorth / 111_195.0, far.lon),
        alarms = listOf(AlarmPlan(AlarmId("$name-alarm"), 300.0, AlarmContent())),
    )

    @Test
    fun endTripInTheNotificationAsksFirstWhileAlarmsAreArmed() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity {
                ContextCompat.startForegroundService(it, ErrandIntents.startPlan(it, TravelMode.WALK, listOf(stop("A", 0.0), stop("B", 2_000.0))))
            }
            assertTrue("The trip did not start", eventually { TripService.status.value?.stops?.size == 2 })
            assertTrue("No 'End trip' action in the trip notification", eventually { endAction() != null })
            val action = endAction()!!
            if (Build.VERSION.SDK_INT >= 31) assertTrue("'End trip' must open the app, not end the trip", action.actionIntent.isActivity)

            // Keep trip: the dialog closes and every alarm stays armed.
            tap(action.actionIntent)
            waitFor("End this trip?")
            compose.onNode(hasText("Your armed alarms will be turned off.")).assertExists()
            assertTrue("The notification ended the trip without asking", TripService.active.value)
            compose.onNode(hasText("Keep trip")).performClick()
            waitFor("End this trip?", present = false)
            Thread.sleep(500)
            assertTrue(TripService.active.value)
            assertEquals(2, TripService.status.value!!.armedRadiiM.size)

            // End trip: the same dialog's confirm ends it.
            assertNotNull(endAction())
            tap(endAction()!!.actionIntent)
            waitFor("End this trip?")
            compose.onNode(hasText("End trip") and hasAnyAncestor(isDialog())).performClick()
            assertTrue("The trip did not end", eventually { !TripService.active.value })
        }
    }

    /** Sends [pi] as the shade does on a tap, allowed to bring the app's activity forward. */
    private fun tap(pi: android.app.PendingIntent) {
        val options = if (Build.VERSION.SDK_INT >= 34) {
            ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle()
        } else {
            null
        }
        pi.send(context, 0, null, null, null, null, options)
    }
}
