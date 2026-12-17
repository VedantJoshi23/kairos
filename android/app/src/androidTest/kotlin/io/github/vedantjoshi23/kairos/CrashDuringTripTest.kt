package io.github.vedantjoshi23.kairos

import android.Manifest
import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performClick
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
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripBootRecord
import io.github.vedantjoshi23.kairos.feature.trip.platform.ErrandIntents
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import io.github.vedantjoshi23.kairos.feature.trip.platform.boot.CrashAlert
import io.github.vedantjoshi23.kairos.feature.trip.platform.boot.Watchdog
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Bug 14 (QA, foldable): an uncaught exception during an armed trip lost the trip, raised no
 * "Trip alarm interrupted" and offered no resume after the crash report appeared. The process cannot
 * be killed under instrumentation, so the crash is the handler run by hand and the death is the service
 * being stopped without ending its trip (as in ResumeAfterKillTest). STD-TESTING rule 2, safety path.
 */
@RunWith(AndroidJUnit4::class)
class CrashDuringTripTest {
    @get:Rule val compose = createEmptyComposeRule()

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

    @Suppress("DEPRECATION")
    private fun serviceForeground(): Boolean? =
        context.getSystemService(ActivityManager::class.java).getRunningServices(50)
            .firstOrNull { it.service.className == TripService::class.java.name }?.foreground

    private fun interruptedPosted() = context.getSystemService(NotificationManager::class.java).activeNotifications
        .any { it.notification.channelId == "kairos.interrupted" }

    private fun watchdogPending(): Boolean {
        val pending = Regex("Alarm\\{[0-9a-f]+ type \\d+ .*\\b" + Regex.escape(pkg) + "\\}")
        return shell("dumpsys alarm").lines().any { pending.containsMatchIn(it) }
    }

    private fun stop(name: String, mNorth: Double) = StopPlan(
        id = StopId(name),
        name = name,
        position = LatLng(far.lat + mNorth / 111_195.0, far.lon),
        alarms = listOf(AlarmPlan(AlarmId("$name-alarm"), 300.0, AlarmContent())),
    )

    private fun endAnyTrip() {
        if (TripService.active.value) context.startService(Intent(context, TripService::class.java).setAction(TripService.ACTION_END))
        eventually { !TripService.active.value && serviceForeground() == null }
    }

    @Before
    fun setUp() {
        val ui = instrumentation.uiAutomation
        ui.grantRuntimePermission(pkg, Manifest.permission.ACCESS_FINE_LOCATION)
        ui.grantRuntimePermission(pkg, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) ui.grantRuntimePermission(pkg, Manifest.permission.POST_NOTIFICATIONS)
        shell("input keyevent KEYCODE_WAKEUP")
        shell("wm dismiss-keyguard")
        CrashAlert.resetForTest()
        endAnyTrip()
    }

    @After
    fun tearDown() {
        endAnyTrip()
        Watchdog.cancel(context)
        context.getSystemService(NotificationManager::class.java).cancelAll()
        CrashGuard.clear(context)
        runBlocking { BootRecordStore.clear(context) }
    }

    /** DIV-031 C1: two threads crashing together raise R25 once; the second call touches nothing. */
    @Test
    fun theCrashAlertRunsOncePerProcess() {
        var raised = 0
        var reads = 0
        val record = TripBootRecord("t", armed = true, destinationLabel = "Home", alarmStates = listOf("ARMED"), heartbeat = null)
        val read: suspend () -> TripBootRecord? = {
            reads++
            record
        }
        val raise: (TripBootRecord) -> Unit = { raised++ }
        val first = CrashAlert.onProcessCrash(context, serviceRunning = true, readRecord = read, raise = raise)
        val second = CrashAlert.onProcessCrash(context, serviceRunning = true, readRecord = read, raise = raise)
        assertTrue(first)
        assertEquals(false, second)
        assertEquals("raise ran once", 1, raised)
        assertEquals("the record was read once", 1, reads)
    }

    @Test
    fun anUncaughtExceptionDuringATripRaisesR25AtOnceKeepsTheTripResumableAndTheOfferComesBeforeTheReport() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity {
                ContextCompat.startForegroundService(it, ErrandIntents.startPlan(it, TravelMode.WALK, listOf(stop("A", 0.0), stop("B", 2_000.0))))
            }
            assertTrue("The trip did not start", eventually { TripService.status.value?.stops?.size == 2 })
            assertTrue(eventually { runBlocking { BootRecordStore.read(context) }?.armed == true })
        }

        // The crash: the real handler body, with the platform's handler replaced by a recorder.
        var passedOn: Throwable? = null
        CrashGuard.onUncaught(context, Thread.currentThread(), IllegalStateException("Calling getLayer when a newer style is loading"), { _, e -> passedOn = e })
        assertEquals("The platform's handler must still run", "Calling getLayer when a newer style is loading", passedOn?.message)
        assertTrue("R25 must be raised at once, not after the heartbeat goes stale", eventually(5_000) { interruptedPosted() })
        assertTrue("The report was not recorded", CrashGuard.lastCrash(context) != null)
        assertTrue("The boot record must stay armed", runBlocking { BootRecordStore.read(context) }?.armed == true)
        assertTrue("The watchdog must stay scheduled", eventually { watchdogPending() })

        // The process dies: the service goes without ending the trip.
        context.stopService(Intent(context, TripService::class.java))
        assertTrue(eventually { serviceForeground() == null && !TripService.active.value })

        // Reopen the app by its icon (no resume extra), with the crash report waiting: the offer comes first.
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(15_000) { compose.onAllNodes(hasTestTag(RESUME_OFFER_TAG)).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(hasText("Kairos closed unexpectedly last time")).assertDoesNotExist()
            compose.onNode(hasTestTag(RESUME_OFFER_RESUME_TAG)).performClick()
            assertTrue("The trip was not restored", eventually { TripService.active.value && TripService.status.value?.stops?.size == 2 })
            assertEquals(true, serviceForeground())
            assertTrue("R25 was not cleared by the resume", eventually { !interruptedPosted() })
        }
    }

    @Test
    fun anUncaughtExceptionWithNoTripRaisesNothing() {
        CrashGuard.onUncaught(context, Thread.currentThread(), IllegalStateException("no trip"), null)
        Thread.sleep(500)
        assertTrue(!interruptedPosted())
        assertTrue(CrashGuard.lastCrash(context) != null)
    }
}
