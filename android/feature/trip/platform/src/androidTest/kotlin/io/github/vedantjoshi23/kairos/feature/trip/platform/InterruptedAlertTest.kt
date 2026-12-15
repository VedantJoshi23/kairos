package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.app.Notification
import android.app.NotificationManager
import android.media.AudioAttributes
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
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.Vibration
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * STD-TESTING rule 2(b) and 2(c), no-service path: with no trip service running, the R25
 * "Trip alarm interrupted" alert is a FLAG_INSISTENT notification whose alarm-stream sound
 * loops and whose Law 14 vibration repeats until it is cleared.
 *
 * The sound and vibration are played by the system (insistent notification), so the test
 * observes the device's active players and `dumpsys vibrator_manager`, not the app.
 */
@RunWith(AndroidJUnit4::class)
class InterruptedAlertTest {
    @Before
    fun setUp() {
        SafetyDevice.grantNotifications()
        InterruptedNotifier.clear(context)
        assertTrue(eventually { !SafetyDevice.alarmPlaybackActive() })
    }

    @After
    fun tearDown() {
        InterruptedNotifier.clear(context)
        SafetyDevice.finishAlarmActivities()
    }

    @Test
    fun theChannelRingsOnTheAlarmStreamAndVibratesWithTheLaw14Pattern() {
        Channels.ensure(context)
        val channel = context.getSystemService(NotificationManager::class.java).getNotificationChannel(Channels.INTERRUPTED)
        assertNotNull(channel)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
        assertNotNull("The interrupted channel has no sound", channel.sound)
        assertEquals(AudioAttributes.USAGE_ALARM, channel.audioAttributes.usage)
        assertTrue(channel.shouldVibrate())
        assertArrayEquals(Vibration.PATTERN, channel.vibrationPattern)
        // Channel lock-screen visibility is user-owned (apps cannot set it at creation); the
        // notification itself is VISIBILITY_PUBLIC, checked in noServiceAlertIsInsistentAndLoopsUntilCleared.
    }

    @Test
    fun noServiceAlertIsInsistentAndLoopsUntilCleared() {
        assertNotNull("The device has no default alarm sound", SafetyDevice.defaultAlarmToneMs())
        InterruptedNotifier.raise(context, "E0 test stop")

        // NotificationManager posts asynchronously: poll for the record.
        assertTrue("The interrupted alert was not posted", eventually { SafetyDevice.activeNotification(InterruptedNotifier.ID) != null })
        val posted = SafetyDevice.activeNotification(InterruptedNotifier.ID)
        val n = posted!!.notification
        assertTrue("FLAG_INSISTENT missing", n.flags and Notification.FLAG_INSISTENT != 0)
        assertEquals(Channels.INTERRUPTED, n.channelId)
        assertEquals(Notification.CATEGORY_ALARM, n.category)
        assertEquals(Notification.VISIBILITY_PUBLIC, n.visibility)
        assertNotNull("No full-screen intent", n.fullScreenIntent)
        assertTrue(n.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("E0 test stop"))

        assertTrue("The system did not start the alarm-stream sound", eventually { SafetyDevice.alarmPlaybackActive() })
        // Past the end of the tone at least once: a one-shot notification sound is released by now.
        Thread.sleep(SafetyDevice.pastOneLoopMs())
        assertTrue("The insistent sound stopped by itself", SafetyDevice.alarmPlaybackActive())

        InterruptedNotifier.clear(context)
        assertTrue("The sound kept playing after the alert was cleared", eventually { !SafetyDevice.alarmPlaybackActive() })
    }

    /**
     * KC-275, KC-282: on Android 16 a second posted notification from the app gets both of them
     * grouped by the system, which then plays no sound and vibration for the new one. The R25
     * alert clears the others (the stale prompt here) before it posts. This pins the mechanism,
     * which is deterministic: the prompt is gone and the alert is not in the system's aggregate
     * group. That the alert then sounds is pinned by the other tests in this class, which run
     * after AlarmRingTest's leaked prompt in the full suite (a sound check here was flaky in
     * the suite for a reason that is not grouping: run 49541939680 showed the alert posted
     * alone and ungrouped, and silent).
     */
    @Test
    fun noServiceAlertIsNotGroupedWithAStalePromptThatIsStillPosted() {
        val adapter = PhoneAlertAdapter(context, AlarmSound(context))
        val prompt = Alert(AlertKind.STALE_TRIP_PROMPT, TripId("e0-trip"))
        try {
            adapter.raise(prompt)
            assertTrue("The prompt was not posted", eventually { SafetyDevice.activeNotification(PhoneAlertAdapter.notificationId(prompt)) != null })
            InterruptedNotifier.raise(context, "E0 test stop")
            assertTrue("The interrupted alert was not posted", eventually { SafetyDevice.activeNotification(InterruptedNotifier.ID) != null })
            assertTrue(
                "The stale prompt was left posted beside the interrupted alert:\n" + SafetyDevice.postedSummary(),
                eventually { SafetyDevice.activeNotification(PhoneAlertAdapter.notificationId(prompt)) == null },
            )
            val group = SafetyDevice.activeNotification(InterruptedNotifier.ID)!!.groupKey
            assertTrue("The interrupted alert was grouped by the system: $group", !group.contains("Aggregate"))
        } finally {
            context.getSystemService(NotificationManager::class.java).cancelAll()
        }
    }

    @Test
    fun noServiceVibrationRepeatsWithTheSound() {
        InterruptedNotifier.raise(context, "E0 test stop")
        assertTrue("No vibration for the interrupted alert:\n" + SafetyDevice.currentVibration(), eventually { SafetyDevice.vibratingForUs() })
        Thread.sleep(Vibration.PATTERN.sum() + 1_500)
        assertTrue("The vibration stopped after one pattern:\n" + SafetyDevice.currentVibration(), SafetyDevice.vibratingForUs())
        InterruptedNotifier.clear(context)
        assertTrue("The vibration continued after clearing:\n" + SafetyDevice.currentVibration(), eventually { !SafetyDevice.vibratingForUs() })
    }
}
