package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Intent
import android.util.Log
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
import org.junit.Test
import org.junit.runner.RunWith

/** SCRATCH (D1 follow-up): does the foreground-service notification make the system group the alert? */
@RunWith(AndroidJUnit4::class)
class EDiagTest {
    private val nm = context.getSystemService(NotificationManager::class.java)
    private fun log(tag: String, text: String) = Log.i("D1DIAG", "[$tag] $text")

    private fun active(tag: String) {
        val list = nm.activeNotifications
        log(tag, "active=${list.size}")
        list.forEach { log(tag, "  id=${it.id} ch=${it.notification.channelId} flags=0x${Integer.toHexString(it.notification.flags)} gKey=${it.groupKey.substringAfterLast('|')}") }
    }

    private fun fgsUp() {
        var ok = false
        for (attempt in 1..3) {
            runCatching { context.startForegroundService(Intent(context, FgsStub::class.java)) }.onFailure { log("fgs", "start failed: $it") }
            ok = eventually(15_000) { SafetyDevice.activeNotification(4242) != null }
            log("fgs", "attempt=$attempt posted=$ok")
            if (ok) break
        }
    }

    private fun fgsDown() {
        context.stopService(Intent(context, FgsStub::class.java))
        eventually(5_000) { SafetyDevice.activeNotification(4242) == null }
        nm.cancelAll()
        eventually(5_000) { nm.activeNotifications.isEmpty() }
    }

    @Test
    fun experiment() {
        SafetyDevice.grantNotifications()
        Channels.ensure(context)
        shell("appops set $pkg USE_FULL_SCREEN_INTENT allow")
        shell("cmd notification allow_dnd $pkg")

        // F1: R25 beside the FGS notification.
        fgsUp()
        active("F1-before")
        InterruptedNotifier.raise(context, "F1")
        val s = eventually(6_000) { SafetyDevice.alarmPlaybackActive() }
        val v = eventually(2_000) { SafetyDevice.vibratingForUs() }
        log("F1-R25-beside-FGS", "sound=$s vib=$v")
        active("F1-after")
        InterruptedNotifier.clear(context)
        eventually(5_000) { !SafetyDevice.alarmPlaybackActive() }
        fgsDown()

        // F2: R25 alone (control).
        InterruptedNotifier.raise(context, "F2")
        val s2 = eventually(6_000) { SafetyDevice.alarmPlaybackActive() }
        val v2 = eventually(2_000) { SafetyDevice.vibratingForUs() }
        log("F2-R25-alone", "sound=$s2 vib=$v2")
        InterruptedNotifier.clear(context)
        eventually(5_000) { !SafetyDevice.alarmPlaybackActive() }
        nm.cancelAll()

        // F3: arrival alarm beside the FGS notification, locked: does AlarmActivity show?
        fgsUp()
        val sound = AlarmSound(context)
        val adapter = PhoneAlertAdapter(context, sound)
        shell("locksettings set-disabled false")
        shell("input keyevent KEYCODE_SLEEP")
        val locked = eventually { context.getSystemService(KeyguardManager::class.java).isKeyguardLocked }
        val alert = Alert(AlertKind.ARRIVAL, TripId("e0-trip"), AlarmId("a1"))
        adapter.raise(alert)
        val shown = eventually(15_000) { SafetyDevice.resumedActivities().any { it is AlarmActivity } }
        log("F3-arrival-beside-FGS-locked", "locked=$locked alarmActivityResumed=$shown")
        active("F3-after")
        adapter.clear(alert)
        adapter.clearAll()
        sound.stop()
        SafetyDevice.finishAlarmActivities()
        SafetyDevice.wakeAndUnlock()
        fgsDown()

        // F4: the same arrival alarm alone, locked (control).
        shell("input keyevent KEYCODE_SLEEP")
        eventually { context.getSystemService(KeyguardManager::class.java).isKeyguardLocked }
        adapter.raise(alert)
        val shown4 = eventually(15_000) { SafetyDevice.resumedActivities().any { it is AlarmActivity } }
        log("F4-arrival-alone-locked", "alarmActivityResumed=$shown4")
        adapter.clear(alert)
        adapter.clearAll()
        sound.stop()
        SafetyDevice.finishAlarmActivities()
        SafetyDevice.wakeAndUnlock()
        shell("cmd notification disallow_dnd $pkg")
        nm.cancelAll()
    }
}
