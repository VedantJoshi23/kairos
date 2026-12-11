package io.github.vedantjoshi23.kairos

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.location.api.DevMovementSimulator
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmContent
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.ChecklistItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.ItemId
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopId
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.AlarmActivity
import io.github.vedantjoshi23.kairos.feature.trip.platform.ErrandIntents
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripLockScreen
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripSummaries
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The errand alarm screen with the real trip service in the real app (FEAT-ERRAND-TRIP §3;
 * slice E4). The debug movement simulator drives the trip's fixes, as on the trip card.
 *
 * - Two stops 150 m apart with 300 m alarms ring together: two cards, newest first; both keep
 *   ringing until each is dismissed; a tick on the alarm screen reaches the trip; the arrival
 *   notification names the alarm and the stop; when the trip ends with items unticked, the
 *   summary card lists them, and closing it starts nothing (Law 3).
 * - Over the keyguard (the DndAndLockScreenTest pattern): the full-screen alarm shows the
 *   checklist as checkboxes that tick without unlocking; with "Show stop details on the lock
 *   screen" off it shows "Unlock to see 2 items", and Dismiss still works.
 *
 * Not automated: a PIN or biometric keyguard, and TalkBack itself (the Law 14 manual pass).
 */
@RunWith(AndroidJUnit4::class)
class ErrandAlarmScreenTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val pkg = context.packageName
    private val keyguard = context.getSystemService(KeyguardManager::class.java)

    // Far from wherever the emulator says it is; the simulator puts the user at the stops.
    private val base = LatLng(-45.0, 170.0)

    private fun at(mNorth: Double) = LatLng(base.lat + mNorth / 111_195.0, base.lon)

    private fun stop(name: String, mNorth: Double, vararg items: String) = StopPlan(
        id = StopId(name),
        name = name,
        position = at(mNorth),
        alarms = listOf(AlarmPlan(AlarmId("$name-alarm"), 300.0, AlarmContent(name = "Shop bell"))),
        items = items.map { ChecklistItem(ItemId("$name-$it"), it) },
    )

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

    private fun status() = TripService.status.value

    private fun alarmPlaying(): Boolean = context.getSystemService(AudioManager::class.java).activePlaybackConfigurations
        .any { it.audioAttributes.usage == AudioAttributes.USAGE_ALARM }

    private fun resumed(): Collection<Activity> {
        var out: Collection<Activity> = emptyList()
        instrumentation.runOnMainSync { out = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).toList() }
        return out
    }

    private fun alarmScreens(): Int {
        var n = 0
        instrumentation.runOnMainSync {
            n = listOf(Stage.RESUMED, Stage.PAUSED, Stage.STARTED, Stage.CREATED, Stage.STOPPED)
                .sumOf { ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(it).count { a -> a is AlarmActivity } }
        }
        return n
    }

    private fun finishAlarmScreens() = instrumentation.runOnMainSync {
        for (stage in listOf(Stage.RESUMED, Stage.PAUSED, Stage.STARTED, Stage.CREATED, Stage.STOPPED)) {
            ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(stage).filterIsInstance<AlarmActivity>().forEach { it.finish() }
        }
    }

    private fun waitFor(matcher: SemanticsMatcher, timeoutMs: Long = 15_000) =
        compose.waitUntil(timeoutMs) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun checkbox(label: String) = compose.onNode(hasContentDescription(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))

    /** Past the 500 ms tap guard (UX-BRIEF §3.7), which TalkBack users never wait for. */
    private fun pastTapGuard() = Thread.sleep(800)

    @Before
    fun setUp() {
        val ui = instrumentation.uiAutomation
        ui.grantRuntimePermission(pkg, Manifest.permission.ACCESS_FINE_LOCATION)
        ui.grantRuntimePermission(pkg, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) ui.grantRuntimePermission(pkg, Manifest.permission.POST_NOTIFICATIONS)
        shell("appops set $pkg USE_FULL_SCREEN_INTENT allow")
        runBlocking {
            TripLockScreen.set(context, true)
            TripSummaries.close(context)
        }
    }

    @After
    fun tearDown() {
        if (TripService.active.value) context.startService(Intent(context, TripService::class.java).setAction(TripService.ACTION_END))
        eventually { !TripService.active.value }
        finishAlarmScreens()
        shell("input keyevent KEYCODE_WAKEUP")
        shell("wm dismiss-keyguard")
        runBlocking {
            TripLockScreen.set(context, true)
            TripSummaries.close(context)
        }
    }

    /** Starts [plan] from the foreground, as the plan sheet's Start does (R5), and returns the simulator. */
    private fun start(scenario: ActivityScenario<MainActivity>, plan: List<StopPlan>): DevMovementSimulator {
        lateinit var simulator: DevMovementSimulator
        scenario.onActivity {
            simulator = it.simulator
            ContextCompat.startForegroundService(it, ErrandIntents.startPlan(it, TravelMode.WALK, plan))
        }
        assertTrue("The errand did not start", eventually { status()?.stops?.size == plan.size })
        assertTrue("The debug simulator is not available", simulator.available)
        return simulator
    }

    @Test
    fun twoCloseStopsRingAsTwoCardsATickReachesTheTripAndTheSummaryListsWhatIsLeft() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val simulator = start(scenario, listOf(stop("A", 0.0, "x", "y"), stop("B", 150.0, "z")))
            // Between the stops: 75 m from each, inside both 300 m alarms.
            simulator.start(at(75.0), at(75.0), 1.0)
            assertTrue("Both alarms should ring", eventually { status()?.ringing?.size == 2 })
            assertTrue("No alarm sound", eventually { alarmPlaying() })
            val ringing = status()!!.ringing
            assertEquals("newest first", listOf("B", "A"), ringing.map { it.stopName })

            // The arrival notification names the alarm and the stop; its public version shows no items.
            val nm = context.getSystemService(NotificationManager::class.java)
            val arrival = nm.activeNotifications.map { it.notification }
                .firstOrNull { it.extras.getCharSequence(NotificationCompat.EXTRA_TITLE)?.toString() == "Shop bell · B" }
            assertTrue("No arrival notification titled 'Shop bell · B'", arrival != null)
            assertEquals("Within 300 m of B", arrival!!.extras.getCharSequence(NotificationCompat.EXTRA_TEXT).toString())
            val public = arrival.publicVersion!!.extras
            assertEquals("Shop bell · B", public.getCharSequence(NotificationCompat.EXTRA_TITLE).toString())
            assertTrue(!public.getCharSequence(NotificationCompat.EXTRA_TEXT).toString().contains("z"))

            // The alarm screen: with the map in front, the alert adapter opens it itself, once
            // for both alarms (one screen lists every ringing alarm).
            assertTrue("The alarm screen did not open over the app", eventually { resumed().any { it is AlarmActivity } })
            waitFor(hasText("2 alarms ringing"))
            assertEquals("one alarm screen", 1, alarmScreens())
            compose.onNode(hasContentDescription("Dismiss arrival alarm at B")).assertExists()
            compose.onNode(hasContentDescription("Dismiss arrival alarm at A")).assertExists()

            // A tick on the alarm screen goes through the trip service's tick action.
            checkbox("x, not got").performScrollTo().assertIsOff().performClick()
            assertTrue("The tick did not reach the trip", eventually { status()!!.stops.first { it.id == "A" }.items.first { it.text == "x" }.checked })
            waitFor(hasContentDescription("x, got"))

            // Dismissing B leaves A ringing, on screen and in the speaker (Invariant 15).
            pastTapGuard()
            compose.onNode(hasContentDescription("Dismiss arrival alarm at B")).performClick()
            assertTrue(eventually { status()?.ringing?.map { it.stopName } == listOf("A") })
            assertTrue("A stopped ringing when B was dismissed", alarmPlaying())
            assertTrue(resumed().any { it is AlarmActivity })
            waitFor(hasText("Shop bell · A"))

            // Dismissing A, the last alarm, ends the trip though items are unticked (R2; Law 3).
            pastTapGuard()
            compose.onNode(hasContentDescription("Dismiss arrival alarm")).performClick()
            simulator.stop()
            assertTrue("The trip did not end", eventually { !TripService.active.value })
            assertTrue("The ring did not stop", eventually { !alarmPlaying() })

            // The summary card lists the unticked items per stop, until it is closed.
            assertTrue("No summary was written", eventually { runBlocking { TripSummaries.flow(context).first() } != null })
            val summary = runBlocking { TripSummaries.flow(context).first() }!!
            assertEquals(listOf("A", "B"), summary.stops.map { it.name })
            assertEquals(listOf(listOf("y"), listOf("z")), summary.stops.map { it.unticked })
            assertTrue(eventually { resumed().any { it is MainActivity } })
            waitFor(hasText("Trip ended"))
            compose.onNode(hasText("Still to get: y")).assertExists()
            compose.onNode(hasText("Still to get: z")).assertExists()
            compose.onNode(hasContentDescription("Close the trip summary")).performScrollTo().performClick()
            assertTrue(eventually { runBlocking { TripSummaries.flow(context).first() } == null })
            assertTrue("Closing the summary started something", !TripService.active.value)
        }
    }

    @Test
    fun overTheKeyguardItemsTickAndHiddenDetailsSayUnlockToSee() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val simulator = start(scenario, listOf(stop("A", 0.0, "x", "y")))
            shell("locksettings set-disabled false")
            shell("input keyevent KEYCODE_SLEEP")
            assertTrue("The keyguard did not lock", eventually { keyguard.isKeyguardLocked })

            simulator.start(at(0.0), at(0.0), 1.0)
            assertTrue("The alarm did not ring", eventually { status()?.ringing?.size == 1 })
            assertTrue(
                "The alarm screen did not show over the keyguard",
                eventually(20_000) { resumed().any { it is AlarmActivity } },
            )
            assertTrue(keyguard.isKeyguardLocked)

            // Each item is a checkbox, ticked without unlocking; trip.db gets the tick through the service.
            waitFor(hasContentDescription("x, not got"))
            checkbox("x, not got").performScrollTo().assertIsOff().performClick()
            assertTrue(eventually { status()!!.stops.single().items.first { it.text == "x" }.checked })
            assertTrue("Ticking unlocked the phone", keyguard.isKeyguardLocked)

            // "Show stop details on the lock screen" off: the stop and alarm only, plus the hint.
            runBlocking { TripLockScreen.set(context, false) }
            waitFor(hasText("Unlock to see 2 items"))
            compose.onNode(hasText("Shop bell · A")).assertExists()
            assertEquals(0, compose.onAllNodes(hasContentDescription("y, not got")).fetchSemanticsNodes().size)

            // Dismiss works either way.
            pastTapGuard()
            compose.onNode(hasContentDescription("Dismiss arrival alarm")).performClick()
            simulator.stop()
            assertTrue("Dismiss over the keyguard did not end the trip", eventually { !TripService.active.value })
            assertTrue(eventually { !alarmPlaying() })
        }
    }
}
