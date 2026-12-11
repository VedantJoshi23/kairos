package io.github.vedantjoshi23.kairos

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import android.os.SystemClock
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
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopId
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.AlarmActivity
import io.github.vedantjoshi23.kairos.feature.trip.platform.ErrandIntents
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * With Kairos's own map in front (screen on, unlocked), Android shows a full-screen intent
 * only as a heads-up. The alert adapter then opens the alarm screen itself (UX-BRIEF §3.7;
 * FEAT-ARRIVAL-ALARM §3). The full-screen intent is denied here, so only that direct start
 * can bring the alarm screen up. The locked and screen-off paths stay on the full-screen
 * intent, covered by DndAndLockScreenTest and ErrandAlarmScreenTest.
 */
@RunWith(AndroidJUnit4::class)
class ForegroundAlarmTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val pkg = context.packageName

    private val base = LatLng(-44.0, 169.0)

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

    private fun resumed(): Collection<Activity> {
        var out: Collection<Activity> = emptyList()
        instrumentation.runOnMainSync { out = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).toList() }
        return out
    }

    private fun finishAlarmScreens() = instrumentation.runOnMainSync {
        for (stage in listOf(Stage.RESUMED, Stage.PAUSED, Stage.STARTED, Stage.CREATED, Stage.STOPPED)) {
            ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(stage).filterIsInstance<AlarmActivity>().forEach { it.finish() }
        }
    }

    @Before
    fun setUp() {
        val ui = instrumentation.uiAutomation
        ui.grantRuntimePermission(pkg, Manifest.permission.ACCESS_FINE_LOCATION)
        ui.grantRuntimePermission(pkg, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) ui.grantRuntimePermission(pkg, Manifest.permission.POST_NOTIFICATIONS)
        shell("input keyevent KEYCODE_WAKEUP")
        shell("wm dismiss-keyguard")
        // Only the adapter's own start can open the alarm screen in this test.
        if (Build.VERSION.SDK_INT >= 34) shell("appops set $pkg USE_FULL_SCREEN_INTENT deny")
    }

    @After
    fun tearDown() {
        if (TripService.active.value) context.startService(Intent(context, TripService::class.java).setAction(TripService.ACTION_END))
        eventually { !TripService.active.value }
        finishAlarmScreens()
        if (Build.VERSION.SDK_INT >= 34) shell("appops set $pkg USE_FULL_SCREEN_INTENT allow")
    }

    @Test
    fun anArrivalWithTheMapInFrontBringsTheAlarmScreenToTheFront() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            assertTrue("The screen is off", eventually { context.getSystemService(PowerManager::class.java).isInteractive })
            assertTrue("The phone is locked", eventually { !context.getSystemService(KeyguardManager::class.java).isKeyguardLocked })
            val stop = StopPlan(
                id = StopId("Home"),
                name = "Home",
                position = base,
                alarms = listOf(AlarmPlan(AlarmId("home-alarm"), 300.0, AlarmContent(name = "Wake up"))),
            )
            lateinit var simulator: DevMovementSimulator
            scenario.onActivity { activity ->
                simulator = activity.simulator
                ContextCompat.startForegroundService(activity, ErrandIntents.startPlan(activity, TravelMode.WALK, listOf(stop)))
            }
            assertTrue("The trip did not start", eventually { TripService.status.value?.stops?.size == 1 })
            assertTrue("The map is not in front", eventually { resumed().any { it is MainActivity } })

            // The debug simulator puts the traveller at the stop, as on the trip card.
            simulator.start(base, base, 1.0)
            assertTrue("The alarm did not ring", eventually { TripService.status.value?.ringing?.size == 1 })
            assertTrue(
                "The alarm screen did not come to the front over the app",
                eventually { resumed().any { it is AlarmActivity } },
            )
            assertFalse("The map is still in front", resumed().any { it is MainActivity })
            simulator.stop()
        }
    }
}
