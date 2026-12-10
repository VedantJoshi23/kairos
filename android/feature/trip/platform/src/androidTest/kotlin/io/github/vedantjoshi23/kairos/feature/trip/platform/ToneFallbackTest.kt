package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.net.Uri
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import io.github.vedantjoshi23.kairos.feature.trip.domain.Alarm
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmContent
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmDefaults
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmRing
import io.github.vedantjoshi23.kairos.feature.trip.domain.Alert
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlertKind
import io.github.vedantjoshi23.kairos.feature.trip.domain.BundledTone
import io.github.vedantjoshi23.kairos.feature.trip.domain.RingSpec
import io.github.vedantjoshi23.kairos.feature.trip.domain.TonePolicy
import io.github.vedantjoshi23.kairos.feature.trip.domain.ToneRef
import io.github.vedantjoshi23.kairos.feature.trip.domain.VibrationPatternId
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.context
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.eventually
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.AlarmSound
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.Channels
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.PhoneAlertAdapter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * R28 and DOM-TRIP Invariant 16 (FEAT-ALARM-CUSTOMISATION §3, §8; STD-TESTING rules 2 and 6):
 * a chosen tone that is missing, unplayable or silent is replaced by the bundled fallback
 * tone within 2 s of the fire decision, on the alarm stream, looping. The alarm is never
 * silent.
 */
@RunWith(AndroidJUnit4::class)
class ToneFallbackTest {
    private lateinit var sound: AlarmSound
    private val garbage: File get() = File(context.filesDir, "not-a-tone.ogg")

    @Before
    fun setUp() {
        SafetyDevice.grantNotifications()
        Channels.ensure(context)
        sound = AlarmSound(context)
    }

    @After
    fun tearDown() {
        sound.stop()
        garbage.delete()
        SafetyDevice.finishAlarmActivities()
        assertTrue(eventually { !SafetyDevice.alarmPlaybackActive() })
    }

    private fun spec(first: ToneRef) = RingSpec(listOf(first, ToneRef.FALLBACK), VibrationPatternId.DEFAULT)

    /** Starts [ring] and returns how long it took until the bundled fallback was playing on the alarm stream. */
    private fun fallbackDelayMs(ring: RingSpec): Long {
        val decided = SystemClock.elapsedRealtime()
        sound.start(ring)
        val ok = eventually(timeoutMs = TonePolicy.SWITCH_BUDGET_MS + 3_000, stepMs = 20) {
            sound.playing == ToneRef.FALLBACK && sound.player?.isPlaying == true
        }
        val took = SystemClock.elapsedRealtime() - decided
        assertTrue("The bundled fallback never started (playing=${sound.playing})", ok)
        return took
    }

    private fun assertFellBackInBudget(ring: RingSpec) {
        val took = fallbackDelayMs(ring)
        assertTrue("The fallback took $took ms, over the ${TonePolicy.SWITCH_BUDGET_MS} ms budget", took <= TonePolicy.SWITCH_BUDGET_MS)
        assertTrue("The chain did not record a fallback", sound.fellBack)
        assertTrue("The fallback is not looping", sound.player!!.isLooping)
        assertTrue("The fallback is not on the alarm stream", eventually { SafetyDevice.alarmPlaybackActive() })
        assertFalse(AlarmSound.soundFailed.value)
        // It keeps ringing past the end of the short tone: it loops until dismissed.
        Thread.sleep(4_000)
        assertTrue("The fallback stopped by itself", sound.player!!.isPlaying)
        assertEquals(ToneRef.FALLBACK, sound.playing)
    }

    @Test
    fun aMissingToneUriFallsBackWithinTwoSeconds() {
        assertFellBackInBudget(spec(ToneRef.System("content://media/external/audio/media/987654321")))
    }

    @Test
    fun aRevokedProviderUriFallsBackWithinTwoSeconds() {
        assertFellBackInBudget(spec(ToneRef.System("content://io.github.vedantjoshi23.kairos.no.such.provider/tone/1")))
    }

    @Test
    fun anUnplayableFileFallsBackWithinTwoSeconds() {
        garbage.writeBytes(ByteArray(4_096) { (it * 31).toByte() })
        assertFellBackInBudget(spec(ToneRef.System(Uri.fromFile(garbage).toString())))
    }

    @Test
    fun aSilentSystemToneFallsBackWithinTwoSeconds() {
        assertFellBackInBudget(spec(ToneRef.System("")))
    }

    @Test
    fun aSilentPickIsNeverAChoiceSoTheChainRingsTheFallback() {
        // A "None" pick stores as "system:", which parses to no choice; resolution never yields silence.
        val choice = ToneRef.parse("system:")
        val ring = TonePolicy.ringFor(AlertKind.ARRIVAL, null, null, AlarmDefaults(tone = choice))!!
        assertEquals(listOf(ToneRef.FALLBACK), ring.tones)
        sound.start(ring)
        assertTrue(eventually(timeoutMs = TonePolicy.SWITCH_BUDGET_MS) { sound.player?.isPlaying == true })
        assertEquals(ToneRef.FALLBACK, sound.playing)
    }

    @Test
    fun everyBundledToneIsPresentAndLoopsOnTheAlarmStream() {
        for (tone in BundledTone.entries) {
            sound.start(spec(ToneRef.Bundled(tone)))
            assertTrue("${tone.id} did not start", eventually(timeoutMs = TonePolicy.SWITCH_BUDGET_MS) { sound.player?.isPlaying == true })
            assertEquals(ToneRef.Bundled(tone), sound.playing)
            assertFalse("${tone.id} fell back", sound.fellBack)
            assertTrue(sound.player!!.isLooping)
            assertTrue(eventually { SafetyDevice.alarmPlaybackActive() })
            sound.stop()
            assertTrue(eventually { !SafetyDevice.alarmPlaybackActive() })
        }
    }

    @Test
    fun theArrivalAlarmPlaysItsOwnToneAndLocationLostKeepsItsFixedTone() {
        val adapter = PhoneAlertAdapter(context, sound) { AlarmDefaults(tone = ToneRef.Bundled(BundledTone.BEACON)) }
        val trip = TripId("e1-trip")
        val alarm = Alarm(AlarmId("own"), 2_000.0, content = AlarmContent(tone = ToneRef.Bundled(BundledTone.CHIME)))
        val arrival = Alert(AlertKind.ARRIVAL, trip, alarm.id).withRing(AlarmRing.of(alarm, "Market"))
        try {
            adapter.raise(arrival)
            assertEquals(ToneRef.Bundled(BundledTone.CHIME), sound.playing)

            // The newest alert's tone plays; location-lost is fixed and ignores the user's choices (R3).
            val lost = Alert(AlertKind.LOCATION_LOST, trip)
            adapter.raise(lost)
            assertEquals(ToneRef.Bundled(BundledTone.LOCATION_LOST), sound.playing)
            adapter.clear(lost)
            assertEquals("The remaining arrival alarm's tone resumes", ToneRef.Bundled(BundledTone.CHIME), sound.playing)
            assertNotNull(sound.player)

            // An alarm with no tone of its own uses the app default.
            adapter.clear(arrival)
            val plain = Alert(AlertKind.ARRIVAL, trip, AlarmId("plain")).withRing(AlarmRing.of(Alarm(AlarmId("plain"), 2_000.0), "Market"))
            adapter.raise(plain)
            assertEquals(ToneRef.Bundled(BundledTone.BEACON), sound.playing)
        } finally {
            adapter.clearAll()
        }
    }

    @Test
    fun theChosenVibrationPatternRepeatsWithTheRing() {
        for (pattern in VibrationPatternId.entries) {
            sound.start(RingSpec(listOf(ToneRef.FALLBACK), pattern))
            assertTrue("No vibration for ${pattern.name}:\n" + SafetyDevice.currentVibration(), eventually { SafetyDevice.vibratingForUs() })
            Thread.sleep(pattern.timingsMs.sum() + 1_000)
            assertTrue("${pattern.name} stopped after one pass:\n" + SafetyDevice.currentVibration(), SafetyDevice.vibratingForUs())
            sound.stop()
            assertTrue(eventually { !SafetyDevice.vibratingForUs() })
        }
    }
}
