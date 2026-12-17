package io.github.vedantjoshi23.kairos

import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.vedantjoshi23.kairos.feature.trip.platform.boot.CrashAlert
import io.github.vedantjoshi23.kairos.settings.CrashReportSheetContent
import io.github.vedantjoshi23.kairos.settings.shareText
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Records an uncaught crash to app-private CE storage so the next launch can show it
 * (no silent crashes). The report holds the stack trace and build info only: no
 * coordinates, no user data (Law 8; STD-CODE rule 5 keeps messages coordinate-free).
 * Interim until ACRA-to-backend ships (ADR-0009, slice 3).
 */
object CrashGuard {
    private const val FILE = "last_crash.txt"

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error -> onUncaught(app, thread, error, previous) }
    }

    /**
     * Order matters (bug 14; Law 1): the trip's R25 alert first, because the process is about to end
     * and the trip service ends with it; then the report for the next launch; then the platform's
     * handler. Each step is isolated, so a failure in one never skips the others.
     */
    internal fun onUncaught(
        app: Context,
        thread: Thread,
        error: Throwable,
        previous: Thread.UncaughtExceptionHandler?,
        alert: (Context) -> Unit = { CrashAlert.onProcessCrash(it) },
    ) {
        runCatching { alert(app) }
        runCatching { write(app, thread.name, error) }
        previous?.uncaughtException(thread, error)
    }

    fun record(context: Context, where: String, error: Throwable) {
        runCatching { write(context.applicationContext, where, error) }
    }

    /** Before the first unlock CE storage is unavailable; then nothing is written. */
    private fun write(context: Context, where: String, error: Throwable) {
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
        val text = buildString {
            appendLine("Kairos $version, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Where: $where")
            appendLine(trace.take(12_000))
        }
        File(context.noBackupFilesDir, FILE).writeText(text)
    }

    fun lastCrash(context: Context): String? =
        runCatching { File(context.noBackupFilesDir, FILE).takeIf { it.exists() }?.readText() }.getOrNull()

    fun clear(context: Context) {
        runCatching { File(context.noBackupFilesDir, FILE).delete() }
    }
}

/**
 * The "Kairos closed unexpectedly" sheet's report, held by the activity rather than the map
 * destination, so a Dismiss holds when Settings returns to the map (QA F3). Null: closed.
 */
internal class CrashSheetState {
    var report by mutableStateOf<String?>(null)

    /** At launch, the recorded report; after a recreation, closed if it was closed (QA F3). */
    fun load(context: Context, saved: Bundle?) {
        report = if (saved?.getBoolean(KEY_CLOSED) == true) null else CrashGuard.lastCrash(context)
    }

    /** The report to show: none while an interrupted trip's resume offer is up (bug 14). */
    fun shown(offerPending: Boolean): String? = if (offerPending) null else report

    fun save(out: Bundle) = out.putBoolean(KEY_CLOSED, report == null)

    /** After Settings › Crash reports › Delete the report is gone: so is the sheet. */
    fun dropIfDeleted(context: Context) {
        if (report != null && CrashGuard.lastCrash(context) == null) report = null
    }

    private companion object {
        const val KEY_CLOSED = "kairos.crashSheetClosed"
    }
}

/** The launch sheet after a recorded crash (UX-BRIEF §3.10). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CrashSheet(report: String, onView: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    // Still never silent (KC-175): the report stays under Settings until it is deleted.
    // Fully expanded, so Share, View and Dismiss are all in view without a drag (QA).
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        CrashReportSheetContent(report = report, onShare = { shareText(ctx, report) }, onView = onView, onDismiss = onDismiss)
    }
}
