package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import io.github.vedantjoshi23.kairos.feature.trip.data.bootrecord.BootRecordStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.Heartbeat
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripBootRecord
import io.github.vedantjoshi23.kairos.feature.trip.platform.boot.BootCount
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Collections

/**
 * Device helpers for the safety-path instrumented tests (STD-TESTING rule 2). They observe
 * the system, not the app: audio playback configurations, `dumpsys alarm`,
 * `dumpsys vibrator_manager` and the posted notifications.
 */
internal object SafetyDevice {
    val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    val context: Context get() = instrumentation.targetContext
    val pkg: String get() = context.packageName

    fun shell(command: String): String {
        val pfd = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().use { it.readText() }
    }

    fun grantNotifications() {
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(pkg, Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** Polls [condition] until it holds or [timeoutMs] passes; returns the last result. */
    fun eventually(timeoutMs: Long = 10_000, stepMs: Long = 200, condition: () -> Boolean): Boolean {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (condition()) return true
            Thread.sleep(stepMs)
        }
        return condition()
    }

    /**
     * Whether any player on the device is playing with USAGE_ALARM. Apps see every active
     * player, anonymised, so this also observes the system's notification sound.
     */
    fun alarmPlaybackActive(): Boolean =
        context.getSystemService(AudioManager::class.java).activePlaybackConfigurations
            .any { it.audioAttributes.usage == AudioAttributes.USAGE_ALARM }

    /** Length of the default alarm sound, or null when the device has none. */
    fun defaultAlarmToneMs(): Int? {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: return null
        val player = runCatching { MediaPlayer.create(context, uri) }.getOrNull() ?: return null
        return try {
            player.duration.takeIf { it > 0 }
        } finally {
            player.release()
        }
    }

    /** Long enough to pass the end of the alarm tone at least once, capped for CI time. */
    fun pastOneLoopMs(): Long = ((defaultAlarmToneMs() ?: 0) + 2_000L).coerceIn(5_000L, 30_000L)

    fun activeNotification(id: Int): StatusBarNotification? =
        context.getSystemService(NotificationManager::class.java).activeNotifications.firstOrNull { it.id == id }

    /** For failure messages: this app's posted notifications with their ids, channels and group keys. */
    fun postedSummary(): String =
        context.getSystemService(NotificationManager::class.java).activeNotifications.joinToString("\n") {
            "id=${it.id} tag=${it.tag} ch=${it.notification.channelId} flags=0x${Integer.toHexString(it.notification.flags)} group=${it.groupKey.substringAfterLast('|')}"
        }

    /** Lines of the pending-alarm section of `dumpsys alarm` that belong to this package. */
    fun pendingAlarmLines(): List<String> {
        // A pending alarm prints as "ELAPSED_WAKEUP #10: Alarm{ec8b47 type 2 origWhen 947876 whenElapsed 947876 <pkg>}";
        // the statistics sections never use the Alarm{...} form.
        val pending = Regex("Alarm\\{[0-9a-f]+ type \\d+ .*\\b" + Regex.escape(pkg) + "\\}")
        return shell("dumpsys alarm").lines().filter { pending.containsMatchIn(it) }
    }

    fun watchdogPending(): Boolean = pendingAlarmLines().isNotEmpty()

    /** For failure messages: section headings of `dumpsys alarm` and every line naming this package. */
    fun alarmDiagnostics(): String {
        val dump = shell("dumpsys alarm")
        val headings = dump.lines().filter { it.isNotBlank() && !it.startsWith("    ") }.take(60)
        val ours = dump.lines().filter { it.contains(pkg) }.take(30)
        return "headings:\n" + headings.joinToString("\n") + "\nlines naming $pkg:\n" + ours.joinToString("\n")
    }

    /** The `CurrentVibration` part of `dumpsys vibrator_manager`. */
    fun currentVibration(): String {
        val dump = shell("dumpsys vibrator_manager")
        val start = dump.indexOf("urrentVibration")
        check(start >= 0) { "dumpsys vibrator_manager has no current vibration:\n" + dump.take(3_000) }
        val end = listOf("NextVibration", "CurrentExternalVibration", "Recent", "Vibrations:")
            .map { dump.indexOf(it, start + 16) }.filter { it > start }.minOrNull() ?: (start + 2_000).coerceAtMost(dump.length)
        return dump.substring(start, end)
    }

    fun vibratingForUs(): Boolean = currentVibration().contains(pkg)

    fun writeRecord(heartbeat: Heartbeat?, armed: Boolean = true, label: String = "E0 test stop") = runBlocking {
        BootRecordStore.write(context, TripBootRecord("e0-trip", armed, label, listOf("ARMED"), heartbeat))
    }

    fun clearRecord() = runBlocking { BootRecordStore.clear(context) }

    fun freshHeartbeat() = Heartbeat(System.currentTimeMillis(), SystemClock.elapsedRealtime(), BootCount.read(context))

    fun resumedActivities(): Collection<Activity> {
        var resumed: Collection<Activity> = emptyList()
        instrumentation.runOnMainSync {
            resumed = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).toList()
        }
        return resumed
    }

    fun finishAlarmActivities() {
        instrumentation.runOnMainSync {
            for (stage in listOf(Stage.RESUMED, Stage.PAUSED, Stage.STARTED, Stage.CREATED, Stage.STOPPED)) {
                ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(stage)
                    .filterIsInstance<AlarmActivity>().forEach { it.finish() }
            }
        }
    }

    fun wakeAndUnlock() {
        shell("input keyevent KEYCODE_WAKEUP")
        shell("wm dismiss-keyguard")
    }
}

/**
 * A context that records every reach into credential-encrypted (CE) storage. Its device-
 * protected view answers `applicationContext` with this CE context, as Android does, so a
 * path resolved through the application context is caught too (STD-TESTING rule 2(i)).
 */
internal class CeRecordingContext(base: Context) : ContextWrapper(base) {
    val ceAccess: MutableList<String> = Collections.synchronizedList(mutableListOf())

    private fun ce(what: String) {
        ceAccess += what + " from " + Throwable().stackTrace.drop(2).take(8).joinToString(" < ") { "${it.className}.${it.methodName}" }
    }

    override fun getApplicationContext(): Context = this
    override fun isDeviceProtectedStorage(): Boolean = false
    override fun createDeviceProtectedStorageContext(): Context = DeviceProtectedView(baseContext.createDeviceProtectedStorageContext(), this)

    override fun getFilesDir(): File {
        ce("getFilesDir")
        return super.getFilesDir()
    }
    override fun getCacheDir(): File {
        ce("getCacheDir")
        return super.getCacheDir()
    }
    override fun getCodeCacheDir(): File {
        ce("getCodeCacheDir")
        return super.getCodeCacheDir()
    }
    override fun getDataDir(): File {
        ce("getDataDir")
        return super.getDataDir()
    }
    override fun getNoBackupFilesDir(): File {
        ce("getNoBackupFilesDir")
        return super.getNoBackupFilesDir()
    }
    override fun getDatabasePath(name: String?): File {
        ce("getDatabasePath")
        return super.getDatabasePath(name)
    }
    override fun getDir(name: String?, mode: Int): File {
        ce("getDir")
        return super.getDir(name, mode)
    }
    override fun getFileStreamPath(name: String?): File {
        ce("getFileStreamPath")
        return super.getFileStreamPath(name)
    }
    override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences {
        ce("getSharedPreferences")
        return super.getSharedPreferences(name, mode)
    }
    override fun openFileInput(name: String?): FileInputStream {
        ce("openFileInput")
        return super.openFileInput(name)
    }
    override fun openFileOutput(name: String?, mode: Int): FileOutputStream {
        ce("openFileOutput")
        return super.openFileOutput(name, mode)
    }
}

private class DeviceProtectedView(dp: Context, private val ceOwner: Context) : ContextWrapper(dp) {
    override fun getApplicationContext(): Context = ceOwner
}
