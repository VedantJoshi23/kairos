package io.github.vedantjoshi23.kairos

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.vedantjoshi23.kairos.feature.trip.data.bootrecord.BootRecordStore
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * STD-TESTING rule 2(g): a trip that ends cancels the watchdog. Runs the real TripService
 * (Hilt graph, foreground service of type location) in the real app: starting a trip
 * schedules the R25 watchdog and writes an armed TripBootRecord with a heartbeat; ending it
 * removes the alarm from AlarmManager (read back from `dumpsys alarm`) and clears the record.
 *
 * DIV-050: while the trip runs the watchdog's PendingIntent exists and each heartbeat write
 * pushes it forward (read back as `origWhen` in `dumpsys alarm`).
 *
 * Not automated here: killing the app process with a trip armed and timing R25. Instrumentation
 * runs inside the app process, so a kill takes the test runner with it and nothing can assert
 * afterwards, and a second-process harness is the isolation ADR's work (ADR-0015). It is a
 * QA-PLAN step (section 17) with a 3-minute target.
 *
 * Dismissing the last alarm ends a trip through the same TripService.finish() path; the
 * domain tests cover that dismissal produces the end (TripSessionTest).
 */
@RunWith(AndroidJUnit4::class)
class TripWatchdogLifecycleTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val pkg = context.packageName

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }

    private fun eventually(timeoutMs: Long = 15_000, condition: () -> Boolean): Boolean {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (condition()) return true
            Thread.sleep(250)
        }
        return condition()
    }

    /** This app's lines in the pending-alarm section of `dumpsys alarm`. */
    private fun pendingAlarmLines(): List<String> {
        // A pending alarm prints as "ELAPSED_WAKEUP #10: Alarm{ec8b47 type 2 origWhen 947876 whenElapsed 947876 <pkg>}";
        // the statistics sections never use the Alarm{...} form.
        val pending = Regex("Alarm\\{[0-9a-f]+ type \\d+ .*\\b" + Regex.escape(pkg) + "\\}")
        return shell("dumpsys alarm").lines().filter { pending.containsMatchIn(it) }
    }

    private fun watchdogPending() = pendingAlarmLines().isNotEmpty()

    /** The requested trigger time (elapsed ms) of the pending watchdog, or null. */
    private fun watchdogOrigWhen(): Long? =
        pendingAlarmLines().firstNotNullOfOrNull { Regex("origWhen (\\d+)").find(it)?.groupValues?.get(1)?.toLongOrNull() }

    @After
    fun tearDown() {
        if (TripService.active.value) context.startService(Intent(context, TripService::class.java).setAction(TripService.ACTION_END))
        eventually { !TripService.active.value }
    }

    @Test
    fun eachHeartbeatPushesTheWatchdogForward() {
        val ui = instrumentation.uiAutomation
        ui.grantRuntimePermission(pkg, Manifest.permission.ACCESS_FINE_LOCATION)
        ui.grantRuntimePermission(pkg, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) ui.grantRuntimePermission(pkg, Manifest.permission.POST_NOTIFICATIONS)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity {
                ContextCompat.startForegroundService(
                    it,
                    TripService.startIntent(it, 51.5007, -0.1246, "E0 test stop", "RAIL", doubleArrayOf(2_000.0)),
                )
            }
            assertTrue("The trip service did not start", eventually { TripService.active.value })
            assertTrue("No watchdog pending while the trip runs", eventually { watchdogOrigWhen() != null })
            val first = watchdogOrigWhen()!!
            // The heartbeat interval is 30 s: within 50 s the timer has written again and re-set the alarm.
            assertTrue(
                "The watchdog was not pushed forward by a heartbeat (first=$first, now=${watchdogOrigWhen()})",
                eventually(timeoutMs = 50_000, condition = { (watchdogOrigWhen() ?: 0L) > first }),
            )
            scenario.onActivity { it.startService(Intent(it, TripService::class.java).setAction(TripService.ACTION_END)) }
            assertTrue("The trip did not end", eventually { !TripService.active.value })
            assertTrue("Ending the trip left the watchdog scheduled", eventually { !watchdogPending() })
        }
    }

    @Test
    fun endingATripCancelsTheWatchdog() {
        val ui = instrumentation.uiAutomation
        ui.grantRuntimePermission(pkg, Manifest.permission.ACCESS_FINE_LOCATION)
        ui.grantRuntimePermission(pkg, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) ui.grantRuntimePermission(pkg, Manifest.permission.POST_NOTIFICATIONS)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            assertTrue("A watchdog alarm was pending before the trip:\n" + pendingAlarmLines(), !watchdogPending())

            // A user-started trip from the foreground UI, as the Start trip button does (R5).
            scenario.onActivity {
                ContextCompat.startForegroundService(
                    it,
                    TripService.startIntent(it, 51.5007, -0.1246, "E0 test stop", "RAIL", doubleArrayOf(2_000.0)),
                )
            }
            assertTrue("The trip service did not start", eventually { TripService.active.value })
            assertTrue(
                "Starting a trip scheduled no watchdog:\n" + shell("dumpsys alarm").lines().filter { it.contains(pkg) }.take(30).joinToString("\n"),
                eventually { watchdogPending() },
            )
            assertTrue(
                "Starting a trip wrote no armed boot record with a heartbeat",
                eventually { runBlocking { BootRecordStore.read(context) }?.let { it.armed && it.heartbeat != null } == true },
            )
            assertNotNull(TripService.status.value)

            scenario.onActivity { it.startService(Intent(it, TripService::class.java).setAction(TripService.ACTION_END)) }
            assertTrue("The trip did not end", eventually { !TripService.active.value })
            assertTrue("Ending the trip left the watchdog scheduled:\n" + pendingAlarmLines(), eventually { !watchdogPending() })
            assertTrue(
                "Ending the trip left the boot record armed",
                eventually { runBlocking { BootRecordStore.read(context) }.let { it == null || !it.armed } },
            )
        }
    }
}
