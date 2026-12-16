package io.github.vedantjoshi23.kairos.feature.trip.platform.boot

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.Log
import io.github.vedantjoshi23.kairos.feature.trip.data.bootrecord.BootRecordStore

/**
 * Logs how earlier processes of this app ended (DIV-030, STD-OBSERVABILITY v1.0.1 rule 5), for
 * R25 diagnosis. API 30+ only. It reads `ApplicationExitInfo` entries newer than the last one
 * recorded and logs reason, signal or status, time and whether a trip is armed. No coordinates,
 * no tombstone (the trace stream is never opened), and nothing is uploaded. There is no
 * persisted safety log yet, so the entry goes to logcat only; when SafetyLogEntry is persisted
 * it gains kind `exit`.
 *
 * Credential-encrypted storage: call it only once the user has unlocked the phone (the
 * last-seen marker lives in the app's default, credential-encrypted preferences). The direct-boot
 * receiver never calls it.
 */
object ProcessExitLog {
    private const val TAG = "KairosExit"
    private const val PREFS = "kairos_exit_log"
    private const val KEY_LAST_SEEN = "last_seen_ms"

    /** One exit, as logged. Coordinates and the trace are not part of it. */
    internal data class Exit(val reason: String, val status: Int, val atMs: Long)

    internal fun describe(e: Exit, tripArmed: Boolean): String =
        "process exit: reason=${e.reason} status=${e.status} at=${e.atMs} tripArmed=$tripArmed"

    /** Names the reason; kept apart so a JVM test can check the mapping is total. */
    internal fun reasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_CRASH -> "CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
        ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
        ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INITIALIZATION_FAILURE"
        ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
        else -> "OTHER($reason)"
    }

    /** Logs exits newer than the last seen one and records the newest. Never throws. */
    suspend fun logNewExits(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        runCatching {
            val app = context.applicationContext
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val lastSeen = prefs.getLong(KEY_LAST_SEEN, 0L)
            val exits = app.getSystemService(ActivityManager::class.java)
                .getHistoricalProcessExitReasons(app.packageName, 0, 0)
                .filter { it.timestamp > lastSeen }
                .sortedBy { it.timestamp }
            if (exits.isEmpty()) return
            val armed = BootRecordStore.read(app)?.armed == true
            exits.forEach { Log.i(TAG, describe(Exit(reasonName(it.reason), it.status, it.timestamp), armed)) }
            prefs.edit().putLong(KEY_LAST_SEEN, exits.last().timestamp).apply()
        }.onFailure { Log.w(TAG, "exit log failed: ${it::class.java.simpleName}") }
    }
}
