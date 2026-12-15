package io.github.vedantjoshi23.kairos.feature.trip.platform.alert

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmDefaults
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmScreenText
import io.github.vedantjoshi23.kairos.feature.trip.domain.Alert
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlertKind
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlertPort
import io.github.vedantjoshi23.kairos.feature.trip.domain.BundledTone
import io.github.vedantjoshi23.kairos.feature.trip.domain.RingSpec
import io.github.vedantjoshi23.kairos.feature.trip.domain.TonePolicy
import io.github.vedantjoshi23.kairos.feature.trip.domain.ToneRef
import io.github.vedantjoshi23.kairos.feature.trip.domain.VibrationPatternId
import io.github.vedantjoshi23.kairos.feature.trip.platform.AlarmActivity
import io.github.vedantjoshi23.kairos.feature.trip.platform.AppForeground
import io.github.vedantjoshi23.kairos.feature.trip.platform.R
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object Channels {
    const val ALARM = "kairos.alarm"
    const val INTERRUPTED = "kairos.interrupted"
    const val PROMPT = "kairos.prompt"
    const val TRIP = "kairos.trip"

    /** Safe to call in direct boot: notification channels need no CE storage. */
    fun ensure(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        // The R25 tone is fixed: the phone's default alarm, played by the system before unlock too (R28).
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        nm.createNotificationChannel(
            NotificationChannel(ALARM, "Arrival alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null) // the service plays a looping sound itself
                enableVibration(false)
                setBypassDnd(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(INTERRUPTED, "Interrupted trip alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(sound, alarmAudio)
                enableVibration(true)
                vibrationPattern = Vibration.PATTERN
                setBypassDnd(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        nm.createNotificationChannel(NotificationChannel(PROMPT, "Trip prompts", NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(TRIP, "Active trip", NotificationManager.IMPORTANCE_LOW))
    }
}

object Vibration {
    /** The default repeating pattern: the alarm is perceivable without sound (Law 14). */
    val PATTERN: LongArray = VibrationPatternId.DEFAULT.timingsMs.toLongArray()

    /**
     * Repeats from [VibrationPatternId.REPEAT_INDEX] until [stop]; there is no "off" (Law 14).
     * Played as an alarm (usage ALARM), so silent mode and DND with alarms allowed keep it, as
     * they keep the alarm-stream sound; with no usage it played as UNKNOWN (QA).
     */
    fun start(context: Context, pattern: VibrationPatternId = VibrationPatternId.DEFAULT) {
        val effect = VibrationEffect.createWaveform(pattern.timingsMs.toLongArray(), VibrationPatternId.REPEAT_INDEX)
        val vibrator = vibrator(context)
        if (Build.VERSION.SDK_INT >= 33) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, alarmAudio)
        }
    }

    /** One pass of [pattern], for the picker preview. */
    fun previewOnce(context: Context, pattern: VibrationPatternId) {
        vibrator(context).vibrate(VibrationEffect.createWaveform(pattern.timingsMs.toLongArray(), -1))
    }

    fun stop(context: Context) = vibrator(context).cancel()

    private fun vibrator(context: Context): Vibrator =
        if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
}

/** The bundled tones as raw resources (FEAT-ALARM-CUSTOMISATION §3; tools/gen_alarm_tones.py). */
object BundledTones {
    fun rawId(tone: BundledTone): Int = when (tone) {
        BundledTone.KAIROS -> R.raw.tone_kairos
        BundledTone.BEACON -> R.raw.tone_beacon
        BundledTone.CHIME -> R.raw.tone_chime
        BundledTone.LOCATION_LOST -> R.raw.tone_lost
    }
}

internal val alarmAudio: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_ALARM)
    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    .build()

/**
 * Looping sound on the alarm stream, until dismissed (ADR-0005; DOM-TRIP Invariants 8 and 16).
 *
 * R28 fallback chain: each [RingSpec] lists tones to try, ending with the bundled fallback.
 * A chosen tone that is silent, missing, unreadable, slow to prepare, or that errors or stops
 * after starting, is replaced by the next tone within [TonePolicy.SWITCH_BUDGET_MS] of the
 * fire decision. The bundled tone is read from the APK, so it needs no content provider.
 * If even that fails, the vibration and the visual continue and [soundFailed] turns true,
 * so the alarm screen can say so. It is never silent and dismissed.
 */
class AlarmSound(private val context: Context) {
    /** Internal (not private) only so the safety-path instrumented tests can inspect it. */
    internal var player: MediaPlayer? = null
        private set

    /** The tone being played (or prepared); for the instrumented tests. */
    internal var playing: ToneRef? = null
        private set

    /** True once the chain moved past the first tone for the current ring. */
    internal var fellBack: Boolean = false
        private set

    private var spec: RingSpec? = null
    private var generation = 0
    private val main = Handler(Looper.getMainLooper())

    /** Starts the default ring: the app's default tone chain is resolved by the caller when it has one. */
    fun start() = start(TonePolicy.ringFor(AlertKind.ARRIVAL, null, null, AlarmDefaults())!!)

    /** Plays [ring]. A different ring replaces the current one (the newest alert's tone plays). */
    @Synchronized
    fun start(ring: RingSpec) {
        if (player != null && spec == ring) return
        releasePlayer()
        val vibrationChanged = spec?.vibration != ring.vibration
        val wasRinging = spec != null
        spec = ring
        fellBack = false
        _soundFailed.value = false
        _ringing.value = true
        val gen = ++generation
        if (!wasRinging || vibrationChanged) Vibration.start(context, ring.vibration)
        tryTone(gen, 0)
    }

    /**
     * A fresh vibration burst for an alarm that joins while others ring (FEAT-ERRAND-TRIP §3):
     * the current pattern restarts from its first pulse. The sound loop is untouched.
     */
    @Synchronized
    fun burst() {
        val ring = spec ?: return
        Vibration.start(context, ring.vibration)
    }

    @Synchronized
    fun stop() {
        generation++
        releasePlayer()
        spec = null
        fellBack = false
        _soundFailed.value = false
        _ringing.value = false
        Vibration.stop(context)
    }

    /** Tries tone [index] of the current ring; on any failure moves to the next. */
    private fun tryTone(gen: Int, index: Int) {
        val tones = spec?.tones ?: return
        val tone = tones.getOrNull(index) ?: return soundFailed(gen)
        playing = tone
        val ok = when (tone) {
            is ToneRef.Bundled -> startBundled(gen, index, tone.tone)
            is ToneRef.System -> startSystem(gen, index, tone)
        }
        if (!ok) next(gen, index, "start")
    }

    /** The bundled tone, prepared synchronously from the APK: fast and provider-free. */
    private fun startBundled(gen: Int, index: Int, tone: BundledTone): Boolean {
        val mp = MediaPlayer()
        return try {
            context.resources.openRawResourceFd(BundledTones.rawId(tone)).use { afd ->
                mp.setAudioAttributes(alarmAudio)
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            mp.isLooping = true
            mp.setOnErrorListener { _, _, _ ->
                onPlayerError(gen, index, mp)
                true
            }
            mp.prepare()
            mp.start()
            player = mp
            watch(gen, index, mp)
            true
        } catch (e: Exception) {
            runCatching { mp.release() }
            false
        }
    }

    /** A system tone, prepared asynchronously with a deadline so a slow provider can't eat the budget. */
    private fun startSystem(gen: Int, index: Int, tone: ToneRef.System): Boolean {
        if (ToneCheck.isSilent(context, tone)) return false
        val mp = MediaPlayer()
        return try {
            mp.setAudioAttributes(alarmAudio)
            mp.setDataSource(context, Uri.parse(tone.uri))
            mp.isLooping = true
            mp.setOnErrorListener { _, _, _ ->
                onPlayerError(gen, index, mp)
                true
            }
            mp.setOnPreparedListener {
                synchronized(this) {
                    if (gen == generation && player === mp) {
                        runCatching { mp.start() }.onFailure { next(gen, index, "start") }
                        if (gen == generation && player === mp) watch(gen, index, mp)
                    }
                }
            }
            player = mp
            mp.prepareAsync()
            main.postDelayed({
                synchronized(this) {
                    if (gen == generation && player === mp && !isPlaying(mp)) next(gen, index, "prepare timeout")
                }
            }, TonePolicy.PREPARE_TIMEOUT_MS)
            true
        } catch (e: Exception) {
            if (player === mp) player = null
            runCatching { mp.release() }
            false
        }
    }

    /** A started tone that stops by itself (a looping tone never should) is treated as failed. */
    private fun watch(gen: Int, index: Int, mp: MediaPlayer) {
        main.postDelayed({
            synchronized(this) {
                if (gen == generation && player === mp && !isPlaying(mp)) next(gen, index, "not playing")
            }
        }, WATCH_MS)
    }

    private fun onPlayerError(gen: Int, index: Int, mp: MediaPlayer) {
        synchronized(this) {
            if (gen == generation && player === mp) next(gen, index, "player error")
        }
    }

    private fun next(gen: Int, index: Int, why: String) {
        if (gen != generation) return
        releasePlayer()
        val tones = spec?.tones ?: return
        // Safety log (STD-OBSERVABILITY rule 5): the kind of tone and the reason only; no URI, no name, no position.
        android.util.Log.w(TAG, "alarm tone ${index + 1}/${tones.size} (${tones[index]::class.simpleName}) unplayable: $why")
        if (index + 1 < tones.size) {
            fellBack = true
            tryTone(gen, index + 1)
        } else {
            soundFailed(gen)
        }
    }

    private fun soundFailed(gen: Int) {
        if (gen != generation) return
        android.util.Log.e(TAG, "every alarm tone failed; vibration and the visual continue")
        releasePlayer()
        _soundFailed.value = true
    }

    private fun releasePlayer() {
        val mp = player
        player = null
        playing = null
        if (mp != null) {
            runCatching { mp.stop() }
            runCatching { mp.release() }
        }
    }

    private fun isPlaying(mp: MediaPlayer): Boolean = runCatching { mp.isPlaying }.getOrDefault(false)

    companion object {
        private const val TAG = "KairosTrip"

        /** After a start, how long until the watchdog checks the tone is really playing. */
        internal const val WATCH_MS = 600L

        private val _soundFailed = MutableStateFlow(false)
        private val _ringing = MutableStateFlow(false)

        /** True while an alarm rings; previews stay silent then. */
        val ringing: StateFlow<Boolean> = _ringing

        /** True while an alarm rings with no playable tone at all ("Sound failed: alarm still active"). */
        val soundFailed: StateFlow<Boolean> = _soundFailed
    }
}

/** Tone checks shared by the player, pre-flight (R26) and the picker. */
object ToneCheck {
    /** A blank URI, or the phone's default alarm alias when the phone's default is "None". */
    fun isSilent(context: Context, tone: ToneRef.System): Boolean {
        if (tone.isSilent) return true
        if (tone.uri == ToneRef.SYSTEM_DEFAULT_ALARM_URI) {
            return runCatching { RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM) == null }.getOrDefault(false)
        }
        return false
    }

    /** Pre-flight (R26, R28): can the tone be opened right now? Bundled tones always can. */
    fun canOpen(context: Context, tone: ToneRef): Boolean = when (tone) {
        is ToneRef.Bundled -> true
        is ToneRef.System -> !isSilent(context, tone) &&
            runCatching {
                val uri = if (tone.uri == ToneRef.SYSTEM_DEFAULT_ALARM_URI) {
                    RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM) ?: Uri.parse(tone.uri)
                } else {
                    Uri.parse(tone.uri)
                }
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length != 0L } ?: false
            }.getOrDefault(false)
    }
}

/**
 * The phone's AlertPort adapter while the trip service runs: looping alarm-stream audio,
 * repeating vibration, and a full-screen or heads-up visual (ADR-0005; Law 14).
 * [defaults] gives the app's alarm defaults at fire time (FEAT-ALARM-CUSTOMISATION).
 */
class PhoneAlertAdapter(
    private val context: Context,
    private val sound: AlarmSound,
    private val defaults: () -> AlarmDefaults = { AlarmDefaults() },
) : AlertPort {
    /** Ringing alerts, oldest first, with what each plays: the newest one's ring is heard. */
    private val ringing = LinkedHashMap<Alert, RingSpec>()

    override fun raise(alert: Alert) {
        val ring = TonePolicy.ringFor(alert.kind, alert.ring, null, defaults())
        if (ring == null) {
            post(alert, Channels.PROMPT, fullScreen = false)
            return
        }
        // An alarm joining others that ring keeps them all ringing (Invariant 15) and gets a
        // fresh vibration burst, so it is felt as well as listed on the alarm screen.
        val joining = ringing.isNotEmpty() && alert !in ringing
        ringing.remove(alert)
        ringing[alert] = ring
        sound.start(ring)
        if (joining) sound.burst()
        post(alert, Channels.ALARM, fullScreen = true)
    }

    override fun clear(alert: Alert) {
        ringing.remove(alert)
        NotificationManagerCompat.from(context).cancel(notificationId(alert))
        val newest = ringing.values.lastOrNull()
        if (newest == null) sound.stop() else sound.start(newest)
    }

    fun clearAll() {
        ringing.keys.toList().forEach { clear(it) }
        sound.stop()
    }

    private fun post(alert: Alert, channel: String, fullScreen: Boolean) {
        val ring = alert.ring
        val open = AlarmActivity.intent(
            context,
            alert.kind,
            alert.alarmId?.value,
            radiusM = ring?.radiusM,
            title = ring?.title,
            description = ring?.description,
        )
        val pi = PendingIntent.getActivity(context, notificationId(alert), open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        // An arrival names its alarm and its stop: "<alarm name> · <stop name>", then the
        // description or "Within 300 m of <stop>" (FEAT-ERRAND-TRIP §3; FEAT-ALARM-CUSTOMISATION §3).
        val within = ring?.let { AlarmScreenText.within(it.radiusM, it.stopLabel) }
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_kairos)
            .setColor(Notifications.BRAND_AMBER)
            .setContentTitle(ring?.title ?: AlertText.title(alert.kind))
            .setContentText(ring?.description ?: within ?: AlertText.body(alert.kind))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(alert.kind != AlertKind.STALE_TRIP_PROMPT)
            .setContentIntent(pi)
        if (fullScreen) builder.setFullScreenIntent(pi, true)
        if (ring != null) {
            // The lock-screen version: the alarm and its stop only. It never shows the stop's
            // items or note (they are never in a notification), nor the description.
            builder.setPublicVersion(
                NotificationCompat.Builder(context, channel)
                    .setSmallIcon(R.drawable.ic_stat_kairos)
                    .setColor(Notifications.BRAND_AMBER)
                    .setContentTitle(ring.title)
                    .setContentText(within)
                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                    .build(),
            )
        }
        // A ringing alarm supersedes a "still travelling?" prompt, and keeping both would let
        // Android 16 group them and drop this alarm's full-screen intent (KC-275).
        if (channel == Channels.ALARM) Notifications.clearOthers(context, keepId = notificationId(alert), onlyChannel = Channels.PROMPT)
        NotificationManagerCompat.from(context).notifySafely(notificationId(alert)) { builder.build() }
        if (fullScreen) openOverTheApp(open)
    }

    /**
     * With Kairos itself in front (screen on, unlocked), Android shows the full-screen intent
     * only as a heads-up, so the alarm screen is opened directly: a visible app may start its
     * own activity. Locked or screen-off phones keep the full-screen intent path unchanged.
     * A failure here leaves the notification and the ring as they are (Law 1).
     */
    private fun openOverTheApp(open: Intent) {
        runCatching {
            if (AppForeground.isInFront(context) && AppForeground.claimAlarmScreenStart()) context.startActivity(open)
        }.onFailure { android.util.Log.w(TAG, "could not open the alarm screen over the app: ${it::class.java.simpleName}") }
    }

    companion object {
        private const val TAG = "KairosTrip"

        fun notificationId(alert: Alert): Int = (alert.kind.name + (alert.alarmId?.value ?: "")).hashCode()
    }
}

object AlertText {
    fun title(kind: AlertKind): String = when (kind) {
        AlertKind.ARRIVAL -> "You're nearly there"
        AlertKind.LOCATION_LOST -> "Location lost near your destination"
        AlertKind.TRIP_INTERRUPTED -> "Trip alarm interrupted"
        AlertKind.STALE_TRIP_PROMPT -> "Still travelling?"
    }

    fun body(kind: AlertKind): String = when (kind) {
        AlertKind.ARRIVAL -> "Your arrival alarm is ringing. Dismiss or snooze for 2 minutes."
        AlertKind.LOCATION_LOST -> "Kairos can't see your position and you may be close. Check where you are."
        AlertKind.TRIP_INTERRUPTED -> "Your phone restarted or Kairos was stopped. Open Kairos to resume the trip."
        AlertKind.STALE_TRIP_PROMPT -> "No progress toward your destination for 3 hours. End the trip?"
    }
}

/**
 * The no-service alert (R25): a FLAG_INSISTENT notification loops the channel sound with
 * no running service, before unlock too. Uses only direct-boot-safe APIs.
 */
object InterruptedNotifier {
    const val ID = 0x4B41

    /**
     * [stopLabels] and [stopCount] come from the TripBootRecord (labels only, Invariant 17):
     * an errand reads "2 stops still armed: Grocer A, Pharmacy" (FEAT-ERRAND-TRIP §3).
     */
    fun raise(context: Context, destinationLabel: String, stopLabels: List<String> = emptyList(), stopCount: Int = 0) {
        Channels.ensure(context)
        val stops = AlarmScreenText.interrupted(stopLabels, stopCount)
        val lead = if (stops != null) "$stops." else "Trip to $destinationLabel."
        // The alarm screen shows the same labels from the intent: it reads no storage before unlock.
        val open = AlarmActivity.intent(context, AlertKind.TRIP_INTERRUPTED, null, description = stops)
        val pi = PendingIntent.getActivity(context, ID, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, Channels.INTERRUPTED)
            .setSmallIcon(R.drawable.ic_stat_kairos)
            .setColor(Notifications.BRAND_AMBER)
            .setContentTitle(AlertText.title(AlertKind.TRIP_INTERRUPTED))
            .setContentText("$lead " + AlertText.body(AlertKind.TRIP_INTERRUPTED))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(pi, true)
            .setContentIntent(pi)
            .build()
        n.flags = n.flags or Notification.FLAG_INSISTENT
        // No service is running, so the prompt and any ring notification left behind are moot.
        Notifications.clearOthers(context, keepId = ID)
        NotificationManagerCompat.from(context).notifySafely(ID) { n }
    }

    fun clear(context: Context) = NotificationManagerCompat.from(context).cancel(ID)
}

/** Shared notification styling (UX-BRIEF §2.2): the brand small icon, tinted amber. */
internal object Notifications {
    val BRAND_AMBER: Int = 0xFFFFB547.toInt()

    /**
     * Cancels this app's other posted notifications, except [keepId] and any bound to a
     * foreground service (which the system will not cancel anyway). [onlyChannel] limits it to
     * one channel.
     *
     * Why (DIV-023, KC-275): the Android 16 emulator image groups an app's notifications into a
     * system "Aggregate_AlertingSection" group as soon as the app has two posted, and the
     * system then plays no sound, no vibration and starts no full-screen intent for the new
     * one. A leftover "still travelling?" prompt was enough to silence the R25 alert. An
     * alert that must be heard is therefore posted when it is the only one of ours.
     */
    private const val CANCEL_WAIT_MS = 1_500L
    private const val POLL_MS = 25L
    private const val SETTLE_MS = 200L

    fun clearOthers(context: Context, keepId: Int, onlyChannel: String? = null) {
        runCatching {
            val nm = context.getSystemService(NotificationManager::class.java)
            val others = nm.activeNotifications
                .filter { it.id != keepId && it.notification.flags and Notification.FLAG_FOREGROUND_SERVICE == 0 }
                .filter { onlyChannel == null || it.notification.channelId == onlyChannel }
            others.forEach { nm.cancel(it.tag, it.id) }
            // The cancel is asynchronous, and a post that races it is still grouped with the one
            // being cancelled: 3 of 15 alerts stayed silent when posted straight after the cancel.
            // Wait until they are gone (a receiver may take this long; the alert must be heard).
            val deadline = SystemClock.elapsedRealtime() + CANCEL_WAIT_MS
            while (SystemClock.elapsedRealtime() < deadline && nm.activeNotifications.any { a -> others.any { it.key == a.key } }) {
                Thread.sleep(POLL_MS)
            }
            if (others.isNotEmpty()) Thread.sleep(SETTLE_MS)
        }
    }
}

/**
 * Posts a notification and never throws, as the runCatching it replaces did (Law 1: the
 * alarm path must not crash here). A revoked POST_NOTIFICATIONS is handled explicitly, which
 * is what Android Lint's MissingPermission check asks for (STD-CICD rule 1).
 */
internal fun NotificationManagerCompat.notifySafely(id: Int, notification: () -> Notification) {
    runCatching {
        try {
            notify(id, notification())
        } catch (ignored: SecurityException) {
            // No notification permission: nothing can be posted, and the caller carries on.
        }
    }
}

internal fun Context.serviceIntent(action: String): Intent = Intent(this, TripService::class.java).setAction(action)
