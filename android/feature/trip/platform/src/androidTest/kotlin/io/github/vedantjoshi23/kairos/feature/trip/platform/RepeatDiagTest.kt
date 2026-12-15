package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.app.NotificationManager
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import io.github.vedantjoshi23.kairos.feature.trip.domain.Alert
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlertKind
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.context
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.eventually
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.AlarmSound
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.Channels
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.InterruptedNotifier
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.PhoneAlertAdapter
import org.junit.Test
import org.junit.runner.RunWith

/** SCRATCH: how often does R25 beside a stale prompt stay silent (race of cancel then post)? */
@RunWith(AndroidJUnit4::class)
class RepeatDiagTest {
    @Test
    fun repeat() {
        val nm = context.getSystemService(NotificationManager::class.java)
        SafetyDevice.grantNotifications()
        Channels.ensure(context)
        val adapter = PhoneAlertAdapter(context, AlarmSound(context))
        var silent = 0
        val n = 15
        repeat(n) { i ->
            nm.cancelAll()
            eventually(5_000) { nm.activeNotifications.isEmpty() }
            Thread.sleep(1_500)
            adapter.raise(Alert(AlertKind.STALE_TRIP_PROMPT, TripId("e0-trip")))
            eventually(3_000) { nm.activeNotifications.isNotEmpty() }
            InterruptedNotifier.raise(context, "R$i")
            val s = eventually(5_000) { SafetyDevice.alarmPlaybackActive() }
            val v = eventually(1_500) { SafetyDevice.vibratingForUs() }
            if (!s || !v) silent++
            Log.i("D1DIAG", "[rep] i=$i sound=$s vib=$v")
            InterruptedNotifier.clear(context)
            eventually(5_000) { !SafetyDevice.alarmPlaybackActive() }
        }
        Log.i("D1DIAG", "[rep] silent=$silent of $n")
        nm.cancelAll()
    }
}
