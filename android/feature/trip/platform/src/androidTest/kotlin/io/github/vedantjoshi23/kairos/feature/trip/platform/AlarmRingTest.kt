package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.app.Notification
import android.os.Vibrator
import android.os.VibratorManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import io.github.vedantjoshi23.kairos.feature.trip.domain.Alert
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlertKind
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.context
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.eventually
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.AlarmSound
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.Channels
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.PhoneAlertAdapter
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.Vibration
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
 * STD-TESTING rule 2(a) and 2(c), service path: the ring the trip foreground service
 * raises through [PhoneAlertAdapter] and [AlarmSound] loops on USAGE_ALARM until dismissed,
 * and the Law 14 vibration repeats with it.
 *
 * The adapter and sound are the exact objects TripService uses (TripService.onCreate); the
 * service itself needs the Hilt graph and is exercised end to end in the app module
 * (TripWatchdogLifecycleTest). Not automated: hearing it on a real phone
 * (docs/spikes/DEVICE-CHECKLIST.md S3 #2).
 */
@RunWith(AndroidJUnit4::class)
class AlarmRingTest {
    private val trip = TripId("e0-trip")
    private lateinit var sound: AlarmSound
    private lateinit var adapter: PhoneAlertAdapter

    @Before
    fun setUp() {
        SafetyDevice.grantNotifications()
        Channels.ensure(context)
        sound = AlarmSound(context)
        adapter = PhoneAlertAdapter(context, sound)
    }

    @After
    fun tearDown() {
        adapter.clearAll()
        sound.stop()
        SafetyDevice.finishAlarmActivities()
    }

    @Test
    fun ringLoopsOnTheAlarmStreamUntilDismissed() {
        assertNotNull("The device has no default alarm sound", SafetyDevice.defaultAlarmToneMs())
        val arrival = Alert(AlertKind.ARRIVAL, trip, AlarmId("a1"))
        adapter.raise(arrival)

        val player = sound.player
        assertNotNull("Raising an arrival alert must start the ring", player)
        assertTrue("The ring must loop", player!!.isLooping)
        assertTrue("The ring must play on the alarm stream", eventually { SafetyDevice.alarmPlaybackActive() })

        // Past the end of the tone at least once: a non-looping player would have stopped.
        Thread.sleep(SafetyDevice.pastOneLoopMs())
        assertTrue("The ring stopped by itself", player.isPlaying)
        assertTrue(SafetyDevice.alarmPlaybackActive())

        // The visual: an ongoing alarm notification with a full-screen intent (Law 14).
        assertTrue("No alarm notification", eventually { SafetyDevice.activeNotification(PhoneAlertAdapter.notificationId(arrival)) != null })
        val posted = SafetyDevice.activeNotification(PhoneAlertAdapter.notificationId(arrival))
        val n = posted!!.notification
        assertEquals(Channels.ALARM, n.channelId)
        assertEquals(Notification.CATEGORY_ALARM, n.category)
        assertNotNull("No full-screen intent", n.fullScreenIntent)
        assertTrue("The alarm notification must be ongoing", n.flags and Notification.FLAG_ONGOING_EVENT != 0)

        // Dismiss: the ring and the notification stop.
        adapter.clear(arrival)
        assertNull(sound.player)
        assertTrue("The ring kept playing after dismiss", eventually { !SafetyDevice.alarmPlaybackActive() })
        assertTrue(eventually { SafetyDevice.activeNotification(PhoneAlertAdapter.notificationId(arrival)) == null })
    }

    @Test
    fun ringContinuesUntilTheLastRingingAlertIsDismissed() {
        val outer = Alert(AlertKind.ARRIVAL, trip, AlarmId("outer"))
        val lost = Alert(AlertKind.LOCATION_LOST, trip)
        adapter.raise(outer)
        adapter.raise(lost)
        assertTrue(eventually { SafetyDevice.alarmPlaybackActive() })

        adapter.clear(outer)
        assertNotNull("Dismissing one alert silenced another that is still ringing", sound.player)
        Thread.sleep(1_000)
        assertTrue(SafetyDevice.alarmPlaybackActive())

        adapter.clear(lost)
        assertNull(sound.player)
        assertTrue(eventually { !SafetyDevice.alarmPlaybackActive() })
    }

    @Test
    fun theStalePromptDoesNotRing() {
        adapter.raise(Alert(AlertKind.STALE_TRIP_PROMPT, trip))
        assertNull(sound.player)
        Thread.sleep(1_000)
        assertFalse(SafetyDevice.alarmPlaybackActive())
    }

    @Test
    fun vibrationRepeatsWithTheRing() {
        assertTrue("The device reports no vibrator", vibrator().hasVibrator())
        assertTrue("The Law 14 pattern must repeat (repeat index inside the pattern)", 1 in Vibration.PATTERN.indices)
        val cycleMs = Vibration.PATTERN.sum()

        sound.start()
        assertTrue("No vibration while ringing:\n" + SafetyDevice.currentVibration(), eventually { SafetyDevice.vibratingForUs() })
        // Played as an alarm, so silent mode and DND (alarms allowed) keep it (Law 14; QA saw usage UNKNOWN).
        val current = SafetyDevice.currentVibration()
        assertTrue("The vibration is not an alarm vibration:\n$current", Regex("usage\\W*(usage_)?alarm", RegexOption.IGNORE_CASE).containsMatchIn(current))
        // After more than one full pattern a one-shot waveform would have ended.
        Thread.sleep(cycleMs + 1_500)
        assertTrue("The vibration stopped after one pattern:\n" + SafetyDevice.currentVibration(), SafetyDevice.vibratingForUs())
        assertTrue("The vibration must accompany a playing ring", sound.player!!.isPlaying)

        sound.stop()
        assertTrue("The vibration continued after dismiss:\n" + SafetyDevice.currentVibration(), eventually { !SafetyDevice.vibratingForUs() })
    }

    private fun vibrator(): Vibrator =
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as Vibrator
        }
}
