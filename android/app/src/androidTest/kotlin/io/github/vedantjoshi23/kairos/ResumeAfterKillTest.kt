package io.github.vedantjoshi23.kairos

import android.Manifest
import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.trip.data.bootrecord.BootRecordStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmContent
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopId
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.AlarmActivity
import io.github.vedantjoshi23.kairos.feature.trip.platform.ErrandIntents
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import io.github.vedantjoshi23.kairos.feature.trip.platform.boot.Watchdog
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * R25 resume after the trip service died (QA F1; STD-TESTING rule 2, safety path). The app
 * process cannot kill itself under instrumentation, so the kill is the service being stopped
 * without ending its trip: trip.db keeps the active trip and the boot record stays armed, as a
 * killed process leaves them. "Open Kairos to resume" then opens MainActivity with
 * [AlarmActivity.EXTRA_RESUME], which starts the service with ACTION_RESUME through
 * startForegroundService. The service must reach the foreground at once (it used to stop
 * itself before startForeground and crash the app), restore the trip and keep running.
 */
@RunWith(AndroidJUnit4::class)
class ResumeAfterKillTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val pkg = context.packageName
    private val far = LatLng(-42.0, 172.0)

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

    @Suppress("DEPRECATION") // getRunningServices still lists the caller's own services
    private fun tripServiceForeground(): Boolean? =
        context.getSystemService(ActivityManager::class.java).getRunningServices(50)
            .firstOrNull { it.service.className == TripService::class.java.name }?.foreground

    private fun watchdogPending(): Boolean {
        val pending = Regex("Alarm\\{[0-9a-f]+ type \\d+ .*\\b" + Regex.escape(pkg) + "\\}")
        return shell("dumpsys alarm").lines().any { pending.containsMatchIn(it) }
    }

    private fun tripNotificationTitle(): String? =
        context.getSystemService(NotificationManager::class.java).activeNotifications
            .firstOrNull { it.notification.channelId == "kairos.trip" }
            ?.notification?.extras?.getCharSequence(NotificationCompat.EXTRA_TITLE)?.toString()

    private fun resumeIntent() = Intent(context, MainActivity::class.java).putExtra(AlarmActivity.EXTRA_RESUME, true)

    private fun stop(name: String, mNorth: Double) = StopPlan(
        id = StopId(name),
        name = name,
        position = LatLng(far.lat + mNorth / 111_195.0, far.lon),
        alarms = listOf(AlarmPlan(AlarmId("$name-alarm"), 300.0, AlarmContent())),
    )

    private fun endAnyTrip() {
        if (TripService.active.value) context.startService(Intent(context, TripService::class.java).setAction(TripService.ACTION_END))
        eventually { !TripService.active.value && tripServiceForeground() == null }
    }

    @Before
    fun setUp() {
        val ui = instrumentation.uiAutomation
        ui.grantRuntimePermission(pkg, Manifest.permission.ACCESS_FINE_LOCATION)
        ui.grantRuntimePermission(pkg, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) ui.grantRuntimePermission(pkg, Manifest.permission.POST_NOTIFICATIONS)
        shell("input keyevent KEYCODE_WAKEUP")
        shell("wm dismiss-keyguard")
        endAnyTrip()
    }

    @After
    fun tearDown() {
        endAnyTrip()
        Watchdog.cancel(context)
        runBlocking { BootRecordStore.clear(context) }
    }

    @Test
    fun resumeAfterTheServiceDiedRestoresTheTripInTheForegroundWithoutACrash() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity {
                ContextCompat.startForegroundService(it, ErrandIntents.startPlan(it, TravelMode.WALK, listOf(stop("A", 0.0), stop("B", 2_000.0))))
            }
            assertTrue("The trip did not start", eventually { TripService.status.value?.stops?.size == 2 })
            assertTrue(eventually { runBlocking { BootRecordStore.read(context) }?.armed == true })
        }

        // The "kill": the service goes without ending the trip.
        context.stopService(Intent(context, TripService::class.java))
        assertTrue("The service did not stop", eventually { tripServiceForeground() == null && !TripService.active.value })
        assertTrue("The boot record must stay armed for R25", runBlocking { BootRecordStore.read(context) }?.armed == true)

        // "Open Kairos to resume".
        ActivityScenario.launch<MainActivity>(resumeIntent()).use {
            assertTrue("The trip was not restored", eventually { TripService.active.value && TripService.status.value?.stops?.size == 2 })
            assertEquals("The service is not in the foreground", true, tripServiceForeground())
            assertTrue(eventually { tripNotificationTitle() == "Errand trip" })
            // Past Android's startForeground deadline: still running, the process alive.
            Thread.sleep(12_000)
            assertTrue("The resumed trip stopped", TripService.active.value)
            assertEquals(true, tripServiceForeground())
            assertEquals(2, TripService.status.value!!.armedRadiiM.size)
        }
    }

    @Test
    fun aResumeWithNothingStoredStopsCleanlyAndLeavesNoWatchdog() {
        // An interrupted trip whose alarms are gone: an armed record and a watchdog, but no active trip.
        Watchdog.schedule(context)
        assertTrue(eventually { watchdogPending() })
        ActivityScenario.launch<MainActivity>(resumeIntent()).use {
            assertTrue("The service did not stop", eventually { tripServiceForeground() == null })
            Thread.sleep(12_000) // past the startForeground deadline: no crash
            assertFalse(TripService.active.value)
            assertEquals(null, tripServiceForeground())
            assertTrue("A watchdog was left armed", eventually { !watchdogPending() })
            assertTrue("The boot record was left armed", runBlocking { BootRecordStore.read(context) }?.armed != true)
        }
    }
}
