package io.github.vedantjoshi23.kairos

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.Brand
import io.github.vedantjoshi23.kairos.core.designsystem.BrandRing
import io.github.vedantjoshi23.kairos.core.designsystem.ChromeSurface
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.tabular
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.map.platform.Overlay
import io.github.vedantjoshi23.kairos.feature.trip.domain.PlanRules
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopRules
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/*
 * Search stops (slice S1; FEAT-ERRAND-TRIP §2 and §3): during a trip the search bar works, and a
 * picked result opens this place card, whose main action is "Add as stop". It hands the place's
 * position and name to the stop editor (AddStopSheet), which reruns pre-flight and the R4 dialog
 * and arms the stop's 1-3 alarms in the running trip. 'Wake me here' is not offered: it would
 * start a new trip, and the 'Wake me' handoff adds a stop when a trip exists (§2).
 */

/** A searched place picked during a trip: its position and name, until it is added or closed. */
data class PickedPlace(val position: LatLng, val name: String) {
    override fun toString(): String = "PickedPlace" // a place the user chose: never logged (Law 5)
}

/** A stop sent to the running trip; its [alarms] must show up armed there, or the user is told (Law 1). */
data class AwaitedStop(val id: String, val name: String, val alarms: Int) {
    override fun toString(): String = "AwaitedStop(id=$id, alarms=$alarms)"
}

/** The words of the trip's place card and of the add check. */
object TripPlaceText {
    /** The stop's name from the place: its first 60 characters (FEAT-ERRAND-TRIP §3, "Stop fields"). */
    fun stopName(place: String): String = place.trim().take(StopRules.NAME_MAX)

    fun addLabel(number: Int): String = "Add as stop $number"

    fun addDescription(name: String, number: Int): String = "Add $name to this trip as stop $number"

    /** The stop did not reach the trip: nothing for it is armed, and the user must know (Law 1). */
    fun notAdded(name: String): String = "Couldn't add ${name.ifBlank { "the stop" }} to the trip. Its alarm is not set. Try again."

    /** True once [stops] hold the awaited stop with every one of its alarms. */
    fun landed(awaited: AwaitedStop, stops: List<TripService.Companion.StopStatus>): Boolean =
        stops.any { it.id == awaited.id && it.alarmCount >= awaited.alarms }
}

/** The picked place's marker during a trip, beside the trip's numbered stops (STD-ACCESSIBILITY rule 3: labelled). */
fun pickedPlaceOverlay(place: PickedPlace?): List<Overlay> =
    listOfNotNull(place?.let { Overlay("picked-place", Overlay.Kind.DESTINATION, it.position.lat, it.position.lon, it.name) })

/**
 * The place card during a trip (slice S1): the place's name, its straight-line distance (Law 2),
 * "Add as stop N" (off at 10 stops, saying why) and Close. Back closes it too.
 */
@Composable
fun TripPlaceCard(place: PickedPlace, distanceM: Double?, stops: Int, onAddStop: () -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val canAdd = PlanRules.canAddStop(stops)
    ChromeSurface(shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(32.dp).background(Brand.Ink, CircleShape), contentAlignment = Alignment.Center) { BrandRing(24.dp) }
                Spacer(Modifier.width(12.dp))
                Text(place.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = onClose, modifier = Modifier.semantics { contentDescription = "Close place" }) { Icon(KairosIcons.Close, null) }
            }
            Column(Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                distanceM?.let {
                    Text("${formatDistance(it)} away in a straight line", style = MaterialTheme.typography.bodyMedium.tabular, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    if (canAdd) "It joins this trip with its own alarm." else PlanRules.STOPS_CAP_TEXT,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                val number = stops + 1
                Button(
                    onClick = onAddStop,
                    enabled = canAdd,
                    modifier = Modifier.fillMaxWidth().height(56.dp).semantics { contentDescription = TripPlaceText.addDescription(place.name, number) },
                    shape = MaterialTheme.shapes.large,
                ) {
                    Icon(KairosIcons.AlarmAdd, null)
                    Spacer(Modifier.width(8.dp))
                    Text(TripPlaceText.addLabel(number), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/**
 * Law 1 for a stop added during a trip: the edit goes to the trip service as an intent, which
 * can be refused (a cap) or lost (the trip ended meanwhile). The stop's alarms are armed only if
 * the stop shows up in the trip's status within [ADD_CHECK_MS]; if not, a dialog says so. It is
 * a dialog, not a snackbar, so the stop list sheet can't hide it.
 */
@Composable
fun StopAddCheck(state: ErrandUiState) {
    state.addFailure?.let { text ->
        AlertDialog(
            onDismissRequest = { state.addFailure = null },
            title = { Text("Stop not added") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { state.addFailure = null }) { Text("OK") } },
        )
    }
    val awaited = state.awaitingStop ?: return
    LaunchedEffect(awaited) {
        val landed = withTimeoutOrNull(ADD_CHECK_MS) { TripService.status.first { s -> s != null && TripPlaceText.landed(awaited, s.stops) } } != null
        if (state.awaitingStop == awaited) state.awaitingStop = null
        if (!landed) state.addFailure = TripPlaceText.notAdded(awaited.name)
    }
}

private const val ADD_CHECK_MS = 5_000L
