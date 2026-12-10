package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.app.Notification
import android.content.Intent
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.feature.trip.domain.Heartbeat
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.context
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.eventually
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.AlertText
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.Channels
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.InterruptedNotifier
import io.github.vedantjoshi23.kairos.feature.trip.platform.boot.SafetyTiming
import io.github.vedantjoshi23.kairos.feature.trip.platform.boot.Watchdog
import io.github.vedantjoshi23.kairos.feature.trip.platform.boot.WatchdogReceiver
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * STD-TESTING rule 2(e) and 2(f): the R25 watchdog reschedules itself on every firing, and
 * a stale, missing or future heartbeat raises "Trip alarm interrupted"
 * (DISC-DATA-MODEL v1.2.0+).
 *
 * Each firing is a real broadcast to [WatchdogReceiver], delivered by the system exactly as
 * the AlarmManager alarm delivers it; the schedule is read back from `dumpsys alarm`. Not
 * automated: the 9-minute inexact alarm actually elapsing under Doze on a phone
 * (docs/spikes/DEVICE-CHECKLIST.md S3 #7), which CI cannot wait for.
 */
@RunWith(AndroidJUnit4::class)
class WatchdogTest {
    @Before
    fun setUp() {
        SafetyDevice.grantNotifications()
        Watchdog.cancel(context)
        InterruptedNotifier.clear(context)
        assertTrue("A watchdog alarm was left over", eventually { !SafetyDevice.watchdogPending() })
    }

    @After
    fun tearDown() {
        Watchdog.cancel(context)
        InterruptedNotifier.clear(context)
        SafetyDevice.clearRecord()
        SafetyDevice.finishAlarmActivities()
    }

    /** Fires the watchdog once and waits until the receiver has finished (it reschedules last). */
    private fun fireWatchdogAndAwaitReschedule(): Boolean {
        Watchdog.cancel(context)
        assertTrue(eventually { !SafetyDevice.watchdogPending() })
        context.sendBroadcast(Intent(context, WatchdogReceiver::class.java))
        return eventually { SafetyDevice.watchdogPending() }
    }

    private fun interrupted(): Notification? = SafetyDevice.activeNotification(InterruptedNotifier.ID)?.notification

    @Test
    fun scheduleRegistersAnAlarmAndCancelRemovesIt() {
        Watchdog.schedule(context)
        assertTrue("Watchdog.schedule left no pending alarm:\n" + SafetyDevice.alarmDiagnostics(), eventually { SafetyDevice.watchdogPending() })
        Watchdog.cancel(context)
        assertTrue("Watchdog.cancel left the alarm pending", eventually { !SafetyDevice.watchdogPending() })
    }

    @Test
    fun watchdogReschedulesItselfOnEveryFiring() {
        SafetyDevice.writeRecord(SafetyDevice.freshHeartbeat())
        repeat(3) { firing ->
            SafetyDevice.writeRecord(SafetyDevice.freshHeartbeat())
            assertTrue("Firing ${firing + 1} did not reschedule:\n" + SafetyDevice.pendingAlarmLines(), fireWatchdogAndAwaitReschedule())
        }
        // A firing that raises the alert reschedules too, so a missed dismissal is retried.
        SafetyDevice.writeRecord(null)
        assertTrue("A firing that alerts did not reschedule", fireWatchdogAndAwaitReschedule())
    }

    @Test
    fun watchdogStopsReschedulingWhenNoTripIsArmed() {
        SafetyDevice.writeRecord(SafetyDevice.freshHeartbeat(), armed = false)
        Watchdog.cancel(context)
        context.sendBroadcast(Intent(context, WatchdogReceiver::class.java))
        Thread.sleep(4_000)
        assertFalse("The watchdog rescheduled with no armed trip", SafetyDevice.watchdogPending())
        assertNull(interrupted())
    }

    @Test
    fun freshHeartbeatRaisesNothing() {
        SafetyDevice.writeRecord(SafetyDevice.freshHeartbeat())
        assertTrue(fireWatchdogAndAwaitReschedule())
        Thread.sleep(1_000)
        assertNull("A fresh heartbeat raised the interrupted alert", interrupted())
    }

    @Test
    fun staleHeartbeatRaisesR25() {
        val fresh = SafetyDevice.freshHeartbeat()
        val staleElapsed = SystemClock.elapsedRealtime() - SafetyTiming.STALE_THRESHOLD_MS - 60_000
        SafetyDevice.writeRecord(fresh.copy(elapsedMs = staleElapsed))
        assertRaisesInterrupted("stale")
    }

    @Test
    fun missingHeartbeatRaisesR25() {
        SafetyDevice.writeRecord(heartbeat = null)
        assertRaisesInterrupted("missing")
    }

    @Test
    fun futureHeartbeatRaisesR25() {
        val fresh = SafetyDevice.freshHeartbeat()
        SafetyDevice.writeRecord(fresh.copy(atWallMs = System.currentTimeMillis() + SafetyTiming.FUTURE_TOLERANCE_MS + 10 * 60_000))
        assertRaisesInterrupted("future")
    }

    @Test
    fun heartbeatFromAnotherBootRaisesR25() {
        val fresh = SafetyDevice.freshHeartbeat()
        assertNotNull("This device does not report Settings.Global.BOOT_COUNT", fresh.bootCount)
        SafetyDevice.writeRecord(Heartbeat(fresh.atWallMs, fresh.elapsedMs, fresh.bootCount!! - 1))
        assertRaisesInterrupted("previous boot")
    }

    private fun assertRaisesInterrupted(case: String) {
        assertTrue("The $case-heartbeat firing did not reschedule", fireWatchdogAndAwaitReschedule())
        assertTrue("A $case heartbeat did not raise R25", eventually { interrupted() != null })
        val n = interrupted()!!
        assertEquals(Channels.INTERRUPTED, n.channelId)
        assertEquals(AlertText.title(io.github.vedantjoshi23.kairos.feature.trip.domain.AlertKind.TRIP_INTERRUPTED), n.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertTrue(n.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("E0 test stop"))
    }
}
