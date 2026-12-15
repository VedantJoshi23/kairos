package io.github.vedantjoshi23.kairos.settings

import android.app.Activity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.erasure.AppErasure
import io.github.vedantjoshi23.kairos.erasure.ErasureOutcome
import io.github.vedantjoshi23.kairos.erasure.ErasureScope
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentApi
import kotlinx.coroutines.launch

internal const val DELETE_HISTORY = "Delete trip history"
internal const val ERASE_ALL = "Erase all data"
private const val END_TRIP_FIRST = "End your trip first"

/** What a confirmation says it will remove, by scope. Plain words; no claim beyond what is erased. */
internal fun confirmTitle(scope: ErasureScope): String = when (scope) {
    ErasureScope.TRIP_HISTORY -> "Delete trip history?"
    ErasureScope.ALL_DATA -> "Erase all data?"
}

internal fun confirmBody(scope: ErasureScope): String = when (scope) {
    ErasureScope.TRIP_HISTORY ->
        "This permanently removes your past trips from this phone: their stops, notes, checklists and alarms. " +
            "It can't be undone."
    ErasureScope.ALL_DATA ->
        "This permanently removes everything Kairos keeps on this phone: your trips and their history, settings, " +
            "your location consent, any crash report and the map tiles it saved. Kairos starts fresh and shows the " +
            "location notice again. It can't be undone.\n\nAndroid's location permission is not changed; you can turn it " +
            "off in system settings. Kairos's server holds nothing linked to you."
}

internal fun resultTitle(scope: ErasureScope, outcome: ErasureOutcome): String = when (outcome) {
    ErasureOutcome.Done -> if (scope == ErasureScope.ALL_DATA) "All data erased" else "Trip history deleted"
    ErasureOutcome.Blocked -> "A trip is running"
    is ErasureOutcome.Incomplete -> "Not finished yet"
}

internal fun resultBody(scope: ErasureScope, outcome: ErasureOutcome): String = when (outcome) {
    ErasureOutcome.Done ->
        if (scope == ErasureScope.ALL_DATA) {
            "Everything Kairos kept on this phone has been removed. The app now starts fresh."
        } else {
            "Your past trips have been removed from this phone."
        }
    ErasureOutcome.Blocked ->
        "Nothing was changed. End your trip first: Kairos never changes a trip that is armed or waiting to resume."
    is ErasureOutcome.Incomplete ->
        "Not removed yet: ${outcome.failed.joinToString(", ") { it.label }}. Kairos tries again the next time it starts."
}

/**
 * Settings › Privacy rows "Delete trip history" and "Erase all data" (FEAT-LOCAL-ERASURE; Law 6),
 * each behind a confirmation. Both are off while a trip runs or an erasure is in progress
 * (Law 1: an armed trip is never touched). Rows are at least 56 dp tall; dialog buttons 48 dp.
 */
@Composable
internal fun ErasureRows(tripActive: Boolean, busy: Boolean, onConfirmed: (ErasureScope) -> Unit) {
    var asking by remember { mutableStateOf<ErasureScope?>(null) }
    val off = tripActive || busy
    val note = when {
        tripActive -> END_TRIP_FIRST
        busy -> "Erasing…"
        else -> null
    }
    SettingRow(
        headline = DELETE_HISTORY,
        supporting = listOfNotNull("Removes your past trips, stops, notes and checklists from this phone.", note).joinToString("\n"),
        leading = KairosIcons.Delete,
        enabled = !off,
        modifier = Modifier.clickable(enabled = !off, role = Role.Button, onClickLabel = DELETE_HISTORY) { asking = ErasureScope.TRIP_HISTORY },
    )
    SettingRow(
        headline = ERASE_ALL,
        supporting = listOfNotNull("Removes everything Kairos keeps on this phone and starts the app fresh.", note).joinToString("\n"),
        leading = KairosIcons.RestartAlt,
        enabled = !off,
        modifier = Modifier.clickable(enabled = !off, role = Role.Button, onClickLabel = ERASE_ALL) { asking = ErasureScope.ALL_DATA },
    )
    asking?.let { scope ->
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text(confirmTitle(scope)) },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(confirmBody(scope)) } },
            confirmButton = {
                TextButton(
                    onClick = {
                        asking = null
                        onConfirmed(scope)
                    },
                    enabled = !off,
                ) { Text(if (scope == ErasureScope.ALL_DATA) "Erase" else "Delete") }
            },
            dismissButton = { TextButton(onClick = { asking = null }) { Text("Cancel") } },
        )
    }
}

/** The outcome. "Complete" is only ever shown for [ErasureOutcome.Done], after every part confirmed. */
@Composable
internal fun ErasureResultDialog(scope: ErasureScope, outcome: ErasureOutcome, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(resultTitle(scope, outcome)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(resultBody(scope, outcome)) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}

/** The stateful wrapper SettingsScreen shows in Privacy. Runs the erasure in the app's scope. */
@Composable
internal fun ErasureSettings(consent: ConsentApi, tripActive: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Pair<ErasureScope, ErasureOutcome>?>(null) }
    ErasureRows(tripActive, busy) { what ->
        busy = true
        scope.launch {
            val outcome = try {
                AppErasure.start(context, consent, what).await()
            } finally {
                busy = false
            }
            result = what to outcome
        }
    }
    result?.let { (what, outcome) ->
        ErasureResultDialog(what, outcome) {
            result = null
            // In-memory state (consent, welcome, theme) is read once per launch: a fresh activity reads it again.
            if (what == ErasureScope.ALL_DATA && outcome == ErasureOutcome.Done) (context as? Activity)?.recreate()
        }
    }
}
