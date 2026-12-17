package io.github.vedantjoshi23.kairos

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmScreenText
import io.github.vedantjoshi23.kairos.feature.trip.domain.ResumeOffer
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripBootRecord

/**
 * The launch offer to resume an interrupted trip (bug 14; R25). It is held by the activity, like the
 * crash report, and is shown before it, so the report sheet can never be the only thing a user sees
 * after a crash. Resume is the user's tap: nothing starts by itself (R5).
 */
internal class ResumeOfferState {
    val record: MutableState<TripBootRecord?> = mutableStateOf(null)

    /** Offers when an armed trip has no service in this process; clears the offer otherwise. [stored] is already filtered by [InterruptedTrip.pending] to a trip a resume would restore. */
    fun update(stored: TripBootRecord?, serviceRunning: Boolean) {
        record.value = stored?.takeIf { ResumeOffer.shouldOffer(it, serviceRunning, resumable = true) }
    }

    fun clear() {
        record.value = null
    }
}

internal const val RESUME_OFFER_TAG = "resumeOffer"
internal const val RESUME_OFFER_RESUME_TAG = "resumeOfferResume"

@Composable
internal fun ResumeOfferDialog(record: TripBootRecord, onResume: () -> Unit, onLater: () -> Unit) {
    val what = AlarmScreenText.interrupted(record.armedStopLabels, record.armedStopCount) ?: "Trip to ${record.destinationLabel}"
    AlertDialog(
        onDismissRequest = onLater,
        modifier = Modifier.testTag(RESUME_OFFER_TAG),
        title = { Text("Resume your trip?") },
        text = { Text("Kairos stopped while your trip was running, so its alarms are off until you resume. $what.") },
        confirmButton = { TextButton(onClick = onResume, modifier = Modifier.testTag(RESUME_OFFER_RESUME_TAG)) { Text("Resume trip") } },
        dismissButton = { TextButton(onClick = onLater) { Text("Not now") } },
    )
}

/** Shows the offer while there is one, and drops it once a trip is running (a resume, or a trip started by hand). */
@Composable
internal fun ResumeOfferHost(state: ResumeOfferState, tripActive: Boolean, onResume: () -> Unit) {
    LaunchedEffect(tripActive) { if (tripActive) state.clear() }
    state.record.value?.let { ResumeOfferDialog(it, onResume = onResume, onLater = state::clear) }
}
