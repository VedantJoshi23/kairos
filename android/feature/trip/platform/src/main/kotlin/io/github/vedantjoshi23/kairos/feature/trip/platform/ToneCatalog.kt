package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.IntentCompat
import io.github.vedantjoshi23.kairos.feature.trip.data.AlarmDefaultsStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmDefaults
import io.github.vedantjoshi23.kairos.feature.trip.domain.BundledTone
import io.github.vedantjoshi23.kairos.feature.trip.domain.ToneRef
import io.github.vedantjoshi23.kairos.feature.trip.domain.VibrationPatternId
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.AlarmSound
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.BundledTones
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.ToneCheck
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.Vibration
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.alarmAudio
import kotlinx.coroutines.flow.Flow

/**
 * Tone sources for the picker (FEAT-ALARM-CUSTOMISATION §3): the bundled tones and the
 * system alarm tones through RingtoneManager's picker, which never offers "Silent".
 */
object ToneCatalog {
    /** What the user sees for a tone; null is "no choice", which rings the bundled tone. */
    fun label(context: Context, tone: ToneRef?): String = when (tone) {
        null -> BundledTone.FALLBACK.label
        is ToneRef.Bundled -> tone.tone.label
        is ToneRef.System -> when {
            tone.isSilent -> BundledTone.FALLBACK.label
            tone.uri == ToneRef.SYSTEM_DEFAULT_ALARM_URI -> "Phone's default alarm"
            else -> runCatching { RingtoneManager.getRingtone(context, Uri.parse(tone.uri))?.getTitle(context) }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: "Phone alarm sound"
        }
    }

    /** The system alarm-tone picker, with no silent option (R28). No storage permission is needed. */
    fun pickerIntent(current: ToneRef?, title: String): Intent =
        Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, Settings.System.DEFAULT_ALARM_ALERT_URI)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, title)
            .apply {
                if (current is ToneRef.System && !current.isSilent) putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(current.uri))
            }

    /** The picked tone, or null for a cancel or a silent pick: a silent pick never becomes a choice. */
    fun fromPickerResult(data: Intent?): ToneRef? {
        val uri = data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
        return uri?.toString()?.takeIf { it.isNotBlank() }?.let { ToneRef.System(it) }
    }
}

/**
 * "Preview" in the picker: plays a tone at alarm volume for at most 5 s, and the vibration
 * pattern once. [stop] ends both; the picker calls it when it closes.
 */
class TonePreview(context: Context) {
    private val context = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var vibrating = false

    fun play(tone: ToneRef?) {
        stop()
        if (AlarmSound.ringing.value) return // a real alarm is ringing; never play over it
        val ref = tone?.takeUnless { it is ToneRef.System && ToneCheck.isSilent(context, it) } ?: ToneRef.FALLBACK
        val mp = MediaPlayer()
        val ok = runCatching {
            mp.setAudioAttributes(alarmAudio)
            when (ref) {
                is ToneRef.Bundled -> context.resources.openRawResourceFd(BundledTones.rawId(ref.tone)).use {
                    mp.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
                is ToneRef.System -> mp.setDataSource(context, Uri.parse(ref.uri))
            }
            mp.isLooping = true
            mp.setOnPreparedListener { if (player === mp) runCatching { it.start() } }
            mp.setOnErrorListener { _, _, _ ->
                if (player === mp) stop()
                true
            }
            player = mp
            mp.prepareAsync()
        }.isSuccess
        if (!ok) {
            player = null
            runCatching { mp.release() }
            return
        }
        main.postDelayed({ if (player === mp) stop() }, PREVIEW_MS)
    }

    fun vibrate(pattern: VibrationPatternId) {
        // Never over a ringing alarm: cancelling its vibration would break Law 14.
        if (AlarmSound.ringing.value) return
        vibrating = runCatching { Vibration.previewOnce(context, pattern) }.isSuccess
    }

    fun stop() {
        val mp = player
        player = null
        if (mp != null) {
            runCatching { mp.stop() }
            runCatching { mp.release() }
        }
        if (vibrating) {
            vibrating = false
            runCatching { Vibration.stop(context) }
        }
    }

    companion object {
        const val PREVIEW_MS = 5_000L
    }
}

/**
 * The app's alarm defaults, for Settings in app/ (FEAT-ALARM-CUSTOMISATION §4:
 * `setAlarmDefaults(tone, vibration)`). Storage stays inside BC1.
 */
object TripAlarmDefaults {
    fun flow(context: Context): Flow<AlarmDefaults> = AlarmDefaultsStore.flow(context)

    suspend fun setAlarmDefaults(context: Context, tone: ToneRef?, vibration: VibrationPatternId) =
        AlarmDefaultsStore.set(context, AlarmDefaults(tone, vibration))
}
