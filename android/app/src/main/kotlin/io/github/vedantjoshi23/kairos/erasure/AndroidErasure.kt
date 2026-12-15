package io.github.vedantjoshi23.kairos.erasure

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.UserManager
import android.util.Log
import androidx.core.content.ContextCompat
import io.github.vedantjoshi23.kairos.Bootstrap
import io.github.vedantjoshi23.kairos.CrashGuard
import io.github.vedantjoshi23.kairos.MapSettings
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentApi
import io.github.vedantjoshi23.kairos.feature.map.platform.MapCaches
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripLocalData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.coroutines.resume

/**
 * Where each [ErasurePart] lives on the phone (Law 6). Trip data stays behind BC1's platform
 * API, consent behind BC2's. Every part answers true only when it has confirmed it is empty.
 */
class AndroidErasureTargets(context: Context, private val consent: ConsentApi) : ErasureTargets {
    private val app = context.applicationContext

    override suspend fun tripArmed(): Boolean = TripLocalData.armed(app)

    override suspend fun erase(part: ErasurePart): Boolean = when (part) {
        ErasurePart.TRIPS -> TripLocalData.deleteEndedTrips(app)
        ErasurePart.SUMMARY -> TripLocalData.clearSummary(app)
        ErasurePart.BOOT_RECORD -> TripLocalData.clearBootRecord(app)
        ErasurePart.SETTINGS -> MapSettings(app).reset() && TripLocalData.resetSettings(app)
        ErasurePart.CONSENT -> consent.eraseAll()
        ErasurePart.CRASH_REPORT -> {
            CrashGuard.clear(app)
            CrashGuard.lastCrash(app) == null
        }
        ErasurePart.MAP_CACHE -> clearMapTiles()
        ErasurePart.APP_CACHE -> Bootstrap.clearCache(app) && clearCacheDirs()
    }

    private suspend fun clearMapTiles(): Boolean = withTimeoutOrNull(MAP_CACHE_TIMEOUT_MS) {
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine<Boolean> { done ->
                MapCaches.clearAmbient(app) { ok -> if (done.isActive) done.resume(ok) }
            }
        }
    } ?: false

    private suspend fun clearCacheDirs(): Boolean = withContext(Dispatchers.IO) {
        val dirs = listOfNotNull(app.cacheDir, app.externalCacheDir)
        dirs.forEach { dir -> dir.listFiles()?.forEach { it.deleteRecursively() } }
        dirs.all { it.listFiles().isNullOrEmpty() }
    }

    private companion object {
        const val MAP_CACHE_TIMEOUT_MS = 15_000L
    }
}

/** The app's erasure, wired to the device. One request at a time per process. */
object AppErasure {
    private const val PENDING_FILE = "erasure_pending"
    private const val TAG = "KairosErasure"

    @Volatile private var instance: LocalErasure? = null

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * Starts an erasure in the app's own scope, so leaving Settings never cancels it half way.
     * Cancelling the wait leaves the erasure running; a request that cannot finish stays pending.
     */
    @Suppress("TooGenericExceptionCaught") // any failure is reported as an incomplete erasure, never lost
    fun start(context: Context, consent: ConsentApi, scope: ErasureScope): Deferred<ErasureOutcome> =
        appScope.async {
            try {
                get(context, consent).run(scope)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "erasure of ${scope.name} failed", e)
                ErasureOutcome.Incomplete(scope.parts)
            }
        }

    fun get(context: Context, consent: ConsentApi): LocalErasure = instance ?: synchronized(this) {
        instance ?: create(context.applicationContext, consent).also { instance = it }
    }

    private fun create(app: Context, consent: ConsentApi) = LocalErasure(
        targets = AndroidErasureTargets(app, consent),
        pending = FilePendingErasure(File(app.noBackupFilesDir, PENDING_FILE)),
        onPartFailed = { part, e -> Log.w(TAG, "erasure part ${part.name} failed", e) },
    )

    /**
     * Retries a pending erasure when the app starts, once the user has unlocked the phone
     * (credential-encrypted storage is unreadable before then). Nothing happens when none is pending.
     */
    fun resumeWhenUnlocked(app: Context, consent: () -> ConsentApi) {
        val launchResume = { appScope.launch { get(app, consent()).resume() } }
        if (app.getSystemService(UserManager::class.java)?.isUserUnlocked != false) {
            launchResume()
            return
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                app.unregisterReceiver(this)
                launchResume()
            }
        }
        ContextCompat.registerReceiver(app, receiver, IntentFilter(Intent.ACTION_USER_UNLOCKED), ContextCompat.RECEIVER_NOT_EXPORTED)
    }
}
