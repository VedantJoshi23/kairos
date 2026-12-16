package io.github.vedantjoshi23.kairos.feature.trip.platform.boot

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import io.github.vedantjoshi23.kairos.feature.trip.data.bootrecord.BootRecordStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.BootVerdict
import io.github.vedantjoshi23.kairos.feature.trip.domain.HeartbeatPolicy
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.InterruptedNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Thresholds are provisional until spike S3 measures them (ADR-0005 v1.1.0, DISC-DATA-MODEL
 * v1.5.3, DIV-050).
 */
object SafetyTiming {
    const val HEARTBEAT_INTERVAL_MS = 30_000L

    /** Stale when no trip service is running in the receiving process: 3x the heartbeat interval. */
    const val STALE_THRESHOLD_MS = 90_000L

    /** Stale when the service is running (a wedged service): it lets a slow write or Doze pause pass. */
    const val WEDGED_THRESHOLD_MS = 5 * 60_000L
    const val FUTURE_TOLERANCE_MS = 2 * 60_000L

    /** Each heartbeat pushes the watchdog this far out, so it fires only after the service died. */
    const val WATCHDOG_ARMED_DELAY_MS = 90_000L

    /**
     * Used only after R25 has been raised, so the alert repeats without frequent wake-ups. For apps
     * targeting API 31+ allow-while-idle alarms have a quota of 72 per hour (the old once per 9
     * minutes rule applies only below API 31), so 9 minutes is a choice, not a platform floor.
     */
    const val WATCHDOG_PERIOD_MS = 9 * 60_000L
}

/**
 * Whether the trip service is running in this process. TripService sets it; the receiver reads it
 * without importing the service (module rule R4: the boot path stays small). In memory, so a
 * receiver in a process without the service sees false, which is the 90 s reading.
 */
object ServiceLiveness {
    @Volatile
    var running: Boolean = false
}

object BootCount {
    fun read(context: Context): Int? =
        runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT) }.getOrNull()
}

/** Self-rescheduling inexact watchdog (R25): no exact-alarm permission. */
object Watchdog {
    private const val REQUEST = 0x5744

    fun schedule(context: Context, delayMs: Long = SafetyTiming.WATCHDOG_PERIOD_MS) {
        val am = context.getSystemService(AlarmManager::class.java)
        am.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + delayMs,
            pending(context),
        )
    }

    fun cancel(context: Context) = context.getSystemService(AlarmManager::class.java).cancel(pending(context))

    private fun pending(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST,
        Intent(context, WatchdogReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/**
 * Reads only the DP TripBootRecord, never CE storage, the bus or the network (direct-boot constraint).
 * Internal (not private) only so the direct-boot instrumented test can call it with a context
 * that records CE access (STD-TESTING rule 2(i)).
 */
internal fun evaluateAndAlert(context: Context, afterBoot: Boolean, done: () -> Unit) {
    val appContext = context.applicationContext ?: context
    receiverScope.launch {
        try {
            val record = BootRecordStore.read(appContext)
            // This process's view of the service: true or false when the app process is the one that
            // holds TripService.active; unknown is treated as "no service" (the 90 s reading).
            val serviceRunning: Boolean? = ServiceLiveness.running
            val verdict = if (afterBoot && record?.armed == true) {
                BootVerdict.DIFFERENT_BOOT
            } else {
                HeartbeatPolicy.evaluate(
                    record,
                    System.currentTimeMillis(),
                    SystemClock.elapsedRealtime(),
                    BootCount.read(appContext),
                    serviceRunning,
                    SafetyTiming.STALE_THRESHOLD_MS,
                    SafetyTiming.WEDGED_THRESHOLD_MS,
                    SafetyTiming.FUTURE_TOLERANCE_MS,
                )
            }
            val raised = HeartbeatPolicy.shouldRaiseInterrupted(verdict) && record != null
            if (raised) {
                InterruptedNotifier.raise(appContext, record!!.destinationLabel, record.armedStopLabels, record.armedStopCount)
            }
            // After R25 the alert repeats at the 9-minute period; otherwise the watchdog stays close (90 s).
            if (verdict != BootVerdict.NOT_ARMED) {
                Watchdog.schedule(appContext, if (raised) SafetyTiming.WATCHDOG_PERIOD_MS else SafetyTiming.WATCHDOG_ARMED_DELAY_MS)
            }
        } catch (e: Exception) {
            // Never crash the receiver; keep the watchdog alive so it can try again.
            android.util.Log.e("KairosWatchdog", "evaluation failed: ${e::class.java.simpleName}", e)
            runCatching { Watchdog.schedule(appContext) }
        } finally {
            done()
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        evaluateAndAlert(context, afterBoot = true) { pending.finish() }
    }
}

class WatchdogReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        evaluateAndAlert(context, afterBoot = false) { pending.finish() }
    }
}
