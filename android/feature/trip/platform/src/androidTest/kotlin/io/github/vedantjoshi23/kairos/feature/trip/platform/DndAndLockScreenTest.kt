package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.app.KeyguardManager
import android.app.NotificationManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import io.github.vedantjoshi23.kairos.feature.trip.domain.Alert
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlertKind
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.context
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.eventually
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.pkg
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.shell
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.AlarmSound
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.Channels
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.InterruptedNotifier
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.PhoneAlertAdapter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * STD-TESTING rule 2(d): the service ring (a) and the no-service alert (b) both work with Do
 * Not Disturb set to "alarms allowed" (priority mode, whose default policy allows alarms)
 * and on the lock screen, where the full-screen intent shows [AlarmActivity] over the
 * keyguard.
 *
 * The emulator's keyguard is the swipe lock. Not automated: a PIN or biometric lock, and an
 * OEM's own DND (docs/spikes/DEVICE-CHECKLIST.md S3 #5).
 */
@RunWith(AndroidJUnit4::class)
class DndAndLockScreenTest {
    private val nm = context.getSystemService(NotificationManager::class.java)
    private val keyguard = context.getSystemService(KeyguardManager::class.java)
    private lateinit var sound: AlarmSound
    private lateinit var adapter: PhoneAlertAdapter

    @Before
    fun setUp() {
        SafetyDevice.grantNotifications()
        // Android 14 grants full-screen intents only to alarm and calling apps; the user can allow it.
        shell("appops set $pkg USE_FULL_SCREEN_INTENT allow")
        shell("cmd notification allow_dnd $pkg")
        Channels.ensure(context)
        sound = AlarmSound(context)
        adapter = PhoneAlertAdapter(context, sound)
    }

    @After
    fun tearDown() {
        adapter.clearAll()
        sound.stop()
        InterruptedNotifier.clear(context)
        shell("cmd notification set_dnd off")
        shell("cmd notification disallow_dnd $pkg")
        SafetyDevice.finishAlarmActivities()
        SafetyDevice.wakeAndUnlock()
    }

    private fun enterDndAlarmsAllowed() {
        shell("cmd notification set_dnd priority")
        assertTrue("DND did not turn on", eventually { nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY })
        val policy = nm.notificationPolicy
        assertTrue(
            "The DND policy must allow alarms",
            policy.priorityCategories and NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS != 0,
        )
    }

    private fun lockScreen() {
        shell("locksettings set-disabled false")
        shell("input keyevent KEYCODE_SLEEP")
        assertTrue("The keyguard did not lock", eventually { keyguard.isKeyguardLocked })
    }

    @Test
    fun serviceRingWorksUnderDndAlarmsAllowed() {
        enterDndAlarmsAllowed()
        val alert = Alert(AlertKind.ARRIVAL, TripId("e0-trip"), AlarmId("a1"))
        adapter.raise(alert)
        assertTrue("DND muted the service ring", eventually { SafetyDevice.alarmPlaybackActive() })
        Thread.sleep(3_000)
        assertTrue(sound.player!!.isPlaying)
        adapter.clear(alert)
        assertTrue(eventually { !SafetyDevice.alarmPlaybackActive() })
    }

    @Test
    fun noServiceAlertWorksUnderDndAlarmsAllowed() {
        enterDndAlarmsAllowed()
        InterruptedNotifier.raise(context, "E0 test stop")
        assertTrue("The interrupted alert was not posted under DND", eventually { SafetyDevice.activeNotification(InterruptedNotifier.ID) != null })
        assertTrue("DND muted the no-service alert", eventually { SafetyDevice.alarmPlaybackActive() })
        Thread.sleep(3_000)
        assertTrue(SafetyDevice.alarmPlaybackActive())
        InterruptedNotifier.clear(context)
        assertTrue(eventually { !SafetyDevice.alarmPlaybackActive() })
    }

    @Test
    fun serviceRingWorksOnTheLockScreen() {
        lockScreen()
        val alert = Alert(AlertKind.ARRIVAL, TripId("e0-trip"), AlarmId("a1"))
        adapter.raise(alert)
        assertTrue("No ring on the lock screen", eventually { SafetyDevice.alarmPlaybackActive() })
        assertTrue(
            "The alarm screen did not show over the keyguard",
            eventually(15_000) { SafetyDevice.resumedActivities().any { it is AlarmActivity } },
        )
        assertTrue(keyguard.isKeyguardLocked)
        Thread.sleep(3_000)
        assertTrue(sound.player!!.isPlaying)
        adapter.clear(alert)
        assertTrue(eventually { !SafetyDevice.alarmPlaybackActive() })
    }

    @Test
    fun noServiceAlertWorksOnTheLockScreenUnderDnd() {
        enterDndAlarmsAllowed()
        lockScreen()
        InterruptedNotifier.raise(context, "E0 test stop")
        assertTrue("No interrupted alert sound on the lock screen", eventually { SafetyDevice.alarmPlaybackActive() })
        val shown = eventually(15_000) { SafetyDevice.resumedActivities().any { it is AlarmActivity } }
        assertTrue("The interrupted alert did not show over the keyguard", shown)
        assertEquals(
            AlertKind.TRIP_INTERRUPTED.name,
            SafetyDevice.resumedActivities().filterIsInstance<AlarmActivity>().first().intent.getStringExtra(AlarmActivity.EXTRA_KIND),
        )
        Thread.sleep(3_000)
        assertTrue(SafetyDevice.alarmPlaybackActive())
        InterruptedNotifier.clear(context)
        assertTrue(eventually { !SafetyDevice.alarmPlaybackActive() })
    }
}
