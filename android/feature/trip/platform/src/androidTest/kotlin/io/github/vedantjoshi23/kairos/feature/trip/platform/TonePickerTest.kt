package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.core.content.IntentCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmContent
import io.github.vedantjoshi23.kairos.feature.trip.domain.BundledTone
import io.github.vedantjoshi23.kairos.feature.trip.domain.ToneRef
import io.github.vedantjoshi23.kairos.feature.trip.domain.VibrationPatternId
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.context
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.ToneCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * FEAT-ALARM-CUSTOMISATION §3 and §8 (STD-TESTING rule 6): the no-silent-option test, the
 * pre-flight tone check, and the alarm content carried by a start intent.
 */
@RunWith(AndroidJUnit4::class)
class TonePickerTest {
    @Test
    fun theSystemPickerOffersAlarmTonesAndNoSilentOption() {
        val intent = ToneCatalog.pickerIntent(ToneRef.System("content://media/internal/audio/media/7"), "Alarm sound")
        assertEquals(RingtoneManager.ACTION_RINGTONE_PICKER, intent.action)
        assertEquals(RingtoneManager.TYPE_ALARM, intent.getIntExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, -1))
        assertFalse("The picker must not offer Silent", intent.getBooleanExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true))
        assertEquals(
            Uri.parse("content://media/internal/audio/media/7"),
            IntentCompat.getParcelableExtra(intent, RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri::class.java),
        )
    }

    @Test
    fun aSilentOrCancelledPickNeverBecomesAChoice() {
        assertNull(ToneCatalog.fromPickerResult(null))
        assertNull(ToneCatalog.fromPickerResult(Intent()))
        val silent = Intent().putExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, null as Uri?)
        assertNull(ToneCatalog.fromPickerResult(silent))
        val picked = Intent().putExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri.parse("content://media/internal/audio/media/9"))
        assertEquals(ToneRef.System("content://media/internal/audio/media/9"), ToneCatalog.fromPickerResult(picked))
    }

    @Test
    fun preflightCanOpenBundledTonesButNotMissingOrSilentOnes() {
        BundledTone.entries.forEach { assertTrue(ToneCheck.canOpen(context, ToneRef.Bundled(it))) }
        assertFalse(ToneCheck.canOpen(context, ToneRef.System("content://media/external/audio/media/987654321")))
        assertFalse(ToneCheck.canOpen(context, ToneRef.System("")))
        assertTrue(ToneCheck.isSilent(context, ToneRef.System("  ")))
    }

    @Test
    fun everyToneHasALabel() {
        assertEquals("Kairos rise", ToneCatalog.label(context, null))
        BundledTone.entries.forEach { assertEquals(it.label, ToneCatalog.label(context, ToneRef.Bundled(it))) }
        assertEquals("Kairos rise", ToneCatalog.label(context, ToneRef.System("")))
        assertTrue(ToneCatalog.label(context, ToneRef.System("content://media/external/audio/media/987654321")).isNotBlank())
    }

    @Test
    fun aStartIntentCarriesEachAlarmsContentAndDefaultsTheRest() {
        val contents = listOf(
            AlarmContent.of("Grocer A", "Buy milk", ToneRef.Bundled(BundledTone.CHIME), VibrationPatternId.HEARTBEAT),
            AlarmContent(),
        )
        val intent = TripService.startIntent(context, 51.5, -0.12, "Market", "WALK", doubleArrayOf(2_000.0, 500.0, 200.0), contents)
        assertEquals(contents[0], TripService.contentExtra(intent, 0))
        assertEquals(AlarmContent(), TripService.contentExtra(intent, 1))
        assertEquals("No entry means the defaults", AlarmContent(), TripService.contentExtra(intent, 2))
        // An old-style intent with no content at all still arms with the defaults.
        val bare = TripService.startIntent(context, 51.5, -0.12, "Market", "WALK", doubleArrayOf(2_000.0))
        assertEquals(AlarmContent(), TripService.contentExtra(bare, 0))
    }
}
