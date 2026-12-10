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
import io.github.vedantjoshi23.kairos.feature.trip.data.BootRecordStore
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
        val dump = shell("dumpsys alarm")
        val start = dump.indexOf("Pending alarm")
        check(start >= 0) { "dumpsys alarm has no pending-alarm section:\n" + dump.take(3_000) }
        val end = listOf("Pending user blocked", "Pending non-wakeup", "Past-due non-wakeup", "Broadcast ref count", "Top Alarms", "Alarm Stats")
            .map { dump.indexOf(it, start + 1) }.filter { it > start }.minOrNull() ?: dump.length
        val ours = Regex(Regex.escape(pkg) + "(?![\\w.])")
        return dump.substring(start, end).lines().filter { ours.containsMatchIn(it) }
    }

    private fun watchdogPending() = pendingAlarmLines().any { it.contains("WatchdogReceiver") || it.contains("Alarm{") }

    @After
    fun tearDown() {
        if (TripService.active.value) context.startService(Intent(context, TripService::class.java).setAction(TripService.ACTION_END))
        eventually { !TripService.active.value }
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
                    it, TripService.startIntent(it, 51.5007, -0.1246, "E0 test stop", "RAIL", doubleArrayOf(2_000.0)),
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
