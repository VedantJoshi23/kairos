package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Intent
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * KC-281: the trip service's own foreground notification is on screen for every normal arrival
 * and for the hung-service watchdog case. Android 16 groups an app's second notification and
 * silences it (KC-275); this pins that the foreground notification does not do that to the R25
 * alert (sound and vibration) or to the arrival alarm's full-screen intent over the keyguard.
 * A stub service posts the notification (same channel, flags and category as TripService).
 */
@RunWith(AndroidJUnit4::class)
class BesideForegroundNotificationTest {
    private val nm = context.getSystemService(NotificationManager::class.java)
    private lateinit var sound: AlarmSound
    private lateinit var adapter: PhoneAlertAdapter

    @Before
    fun setUp() {
        SafetyDevice.grantNotifications()
        shell("appops set $pkg USE_FULL_SCREEN_INTENT allow")
        shell("cmd notification allow_dnd $pkg")
        Channels.ensure(context)
        nm.cancelAll()
        sound = AlarmSound(context)
        adapter = PhoneAlertAdapter(context, sound)
        var posted = false
        var attempts = 0
        while (!posted && attempts < 3) {
            attempts++
            context.startForegroundService(Intent(context, FgsStub::class.java))
            posted = eventually(15_000) { SafetyDevice.activeNotification(FGS_ID) != null }
        }
        assertTrue("The foreground notification was not posted", posted)
    }

    @After
    fun tearDown() {
        adapter.clearAll()
        sound.stop()
        InterruptedNotifier.clear(context)
        context.stopService(Intent(context, FgsStub::class.java))
        eventually(5_000) { SafetyDevice.activeNotification(FGS_ID) == null }
        nm.cancelAll()
        shell("cmd notification disallow_dnd $pkg")
        SafetyDevice.finishAlarmActivities()
        SafetyDevice.wakeAndUnlock()
    }

    @Test
    fun noServiceAlertRingsAndVibratesBesideTheForegroundNotification() {
        InterruptedNotifier.raise(context, "E0 test stop")
        assertTrue("No sound for the interrupted alert beside the foreground notification", eventually(6_000) { SafetyDevice.alarmPlaybackActive() })
        assertTrue(
            "No vibration for the interrupted alert beside the foreground notification:\n" + SafetyDevice.currentVibration(),
            eventually { SafetyDevice.vibratingForUs() },
        )
    }

    @Test
    fun arrivalAlarmScreenShowsOverTheKeyguardBesideTheForegroundNotification() {
        shell("locksettings set-disabled false")
        shell("input keyevent KEYCODE_SLEEP")
        assertTrue("The keyguard did not lock", eventually { context.getSystemService(KeyguardManager::class.java).isKeyguardLocked })
        adapter.raise(Alert(AlertKind.ARRIVAL, TripId("e0-trip"), AlarmId("a1")))
        assertTrue(
            "The alarm screen did not show over the keyguard beside the foreground notification",
            eventually(15_000) { SafetyDevice.resumedActivities().any { it is AlarmActivity } },
        )
    }

    private companion object {
        const val FGS_ID = 4242
    }
}
