package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.app.Notification
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.feature.trip.data.bootrecord.BootRecordStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripBootRecord
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.context
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.eventually
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.InterruptedNotifier
import io.github.vedantjoshi23.kairos.feature.trip.platform.boot.BootReceiver
import io.github.vedantjoshi23.kairos.feature.trip.platform.boot.Watchdog
import io.github.vedantjoshi23.kairos.feature.trip.platform.boot.WatchdogReceiver
import io.github.vedantjoshi23.kairos.feature.trip.platform.boot.evaluateAndAlert
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * STD-TESTING rule 2(i): the direct-boot receiver uses device-protected (DP) storage only,
 * and the test asserts there is no credential-encrypted (CE) access.
 *
 * CI cannot reboot the emulator into the locked state, and LOCKED_BOOT_COMPLETED is a
 * protected broadcast an app cannot send. So the test (1) checks the manifest makes the boot
 * path direct-boot aware for LOCKED_BOOT_COMPLETED, (2) delivers a real broadcast to
 * [BootReceiver] (it does not read the action, so the after-boot path runs as at boot), (3)
 * runs the same evaluation with a context that records every CE access (it covers the record
 * store's file resolution only when the store is first opened in that test, so (4) checks
 * the TripBootRecord file itself is in DP storage and not in CE). Not automated: a real restart before first unlock
 * (docs/spikes/DEVICE-CHECKLIST.md S3 #6).
 */
@RunWith(AndroidJUnit4::class)
class DirectBootTest {
    private val dpContext = context.createDeviceProtectedStorageContext()
    private val dpRecord = File(dpContext.filesDir, "datastore/trip_boot.pb")
    private val ceRecord = File(context.filesDir, "datastore/trip_boot.pb")

    @Before
    fun setUp() {
        SafetyDevice.grantNotifications()
        Watchdog.cancel(context)
        InterruptedNotifier.clear(context)
    }

    @After
    fun tearDown() {
        Watchdog.cancel(context)
        InterruptedNotifier.clear(context)
        SafetyDevice.clearRecord()
        SafetyDevice.finishAlarmActivities()
    }

    @Test
    fun bootPathComponentsAreDirectBootAware() {
        val pm = context.packageManager
        val receivers = pm.queryBroadcastReceivers(
            Intent(Intent.ACTION_LOCKED_BOOT_COMPLETED).setPackage(context.packageName),
            PackageManager.MATCH_DIRECT_BOOT_AWARE,
        )
        assertTrue(
            "BootReceiver is not registered direct-boot aware for LOCKED_BOOT_COMPLETED",
            receivers.any { it.activityInfo.name == BootReceiver::class.java.name && it.activityInfo.directBootAware },
        )
        assertTrue(pm.getReceiverInfo(ComponentName(context, WatchdogReceiver::class.java), 0).directBootAware)
        assertTrue(pm.getActivityInfo(ComponentName(context, AlarmActivity::class.java), 0).directBootAware)
    }

    @Test
    fun tripBootRecordLivesInDeviceProtectedStorageOnly() {
        SafetyDevice.writeRecord(SafetyDevice.freshHeartbeat())
        assertNotNull(runBlocking { BootRecordStore.read(context) })
        assertTrue(
            "TripBootRecord is not in device-protected storage ($dpRecord); found in CE: ${ceRecord.exists()} ($ceRecord)",
            dpRecord.exists(),
        )
        assertFalse("TripBootRecord was written to credential-encrypted storage: $ceRecord", ceRecord.exists())
    }

    @Test
    fun bootReceiverRaisesTheInterruptedAlertForAnArmedTrip() {
        // A fresh heartbeat from this boot still counts as interrupted on the boot path.
        SafetyDevice.writeRecord(SafetyDevice.freshHeartbeat())
        context.sendBroadcast(Intent(context, BootReceiver::class.java))
        assertTrue("BootReceiver raised no R25 alert", eventually { SafetyDevice.activeNotification(InterruptedNotifier.ID) != null })
        assertTrue("BootReceiver did not start the watchdog", eventually { SafetyDevice.watchdogPending() })
    }

    @Test
    fun bootReceiverDoesNothingWithoutAnArmedTrip() {
        SafetyDevice.writeRecord(SafetyDevice.freshHeartbeat(), armed = false)
        context.sendBroadcast(Intent(context, BootReceiver::class.java))
        Thread.sleep(4_000)
        assertNull(SafetyDevice.activeNotification(InterruptedNotifier.ID))
        assertFalse(SafetyDevice.watchdogPending())
    }

    @Test
    fun bootEvaluationMakesNoCredentialEncryptedAccess() {
        SafetyDevice.writeRecord(SafetyDevice.freshHeartbeat())
        val recording = CeRecordingContext(context)
        val done = CountDownLatch(1)
        evaluateAndAlert(recording, afterBoot = true) { done.countDown() }
        assertTrue("The boot evaluation did not finish", done.await(15, TimeUnit.SECONDS))
        assertEquals("CE access on the direct-boot path:\n" + recording.ceAccess.joinToString("\n"), emptyList<String>(), recording.ceAccess.toList())
        assertTrue("The boot evaluation raised no R25 alert", eventually { SafetyDevice.activeNotification(InterruptedNotifier.ID) != null })
    }

    /**
     * FEAT-ERRAND-TRIP §3 (slice E4): before unlock, the R25 alert of an errand names its armed
     * stops from the TripBootRecord labels, and from nothing else: no CE access, so no notes,
     * items or alarm names can reach it (Invariant 17).
     */
    @Test
    fun beforeUnlockTheInterruptedAlertListsOnlyTheStopLabels() {
        runBlocking {
            BootRecordStore.write(
                context,
                TripBootRecord(
                    tripId = "e4-trip",
                    armed = true,
                    destinationLabel = "Grocer A",
                    alarmStates = listOf("ARMED", "ARMED"),
                    heartbeat = SafetyDevice.freshHeartbeat(),
                    armedStopLabels = listOf("Grocer A", "Pharmacy"),
                    armedStopCount = 2,
                ),
            )
        }
        val recording = CeRecordingContext(context)
        val done = CountDownLatch(1)
        evaluateAndAlert(recording, afterBoot = true) { done.countDown() }
        assertTrue("The boot evaluation did not finish", done.await(15, TimeUnit.SECONDS))
        assertEquals("CE access on the direct-boot path:\n" + recording.ceAccess.joinToString("\n"), emptyList<String>(), recording.ceAccess.toList())
        assertTrue("No R25 alert", eventually { SafetyDevice.activeNotification(InterruptedNotifier.ID) != null })
        val n = SafetyDevice.activeNotification(InterruptedNotifier.ID)!!.notification
        assertEquals("Trip alarm interrupted", n.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        val text = n.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
        assertTrue("R25 text was: $text", text.startsWith("2 stops still armed: Grocer A, Pharmacy."))
        assertTrue((n.flags and Notification.FLAG_INSISTENT) != 0)
    }
}
