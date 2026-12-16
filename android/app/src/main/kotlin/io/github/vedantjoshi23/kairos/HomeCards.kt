package io.github.vedantjoshi23.kairos

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.Brand
import io.github.vedantjoshi23.kairos.core.designsystem.BrandRing
import io.github.vedantjoshi23.kairos.core.designsystem.ChromeSurface
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.LocalReducedMotion
import io.github.vedantjoshi23.kairos.core.designsystem.tabular
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.trip.domain.DistanceFormat
import kotlin.math.abs

/** "850 m", "4.3 km", "24 km" (UX-BRIEF §3.6). */
fun formatDistance(m: Double): String = DistanceFormat.remaining(m)

/** Alarm radii read as distances: "10 km", "2.5 km", "800 m". */
fun formatRadius(m: Double): String = DistanceFormat.radius(m)

fun formatCoordinates(p: LatLng): String =
    "%.5f° %s, %.5f° %s".format(abs(p.lat), if (p.lat >= 0) "N" else "S", abs(p.lon), if (p.lon >= 0) "E" else "W")

private val cardShape @Composable get() = MaterialTheme.shapes.large

/** First run only: one line of what Kairos does, over the live map, never a wall (J1; §3.1). */
@Composable
fun WelcomeCard(onDismiss: () -> Unit, onTour: () -> Unit = {}) {
    ChromeSurface(shape = cardShape, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) { BrandRing(30.dp) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Never miss your stop", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Drop a pin, choose a distance, and rest. Kairos rings when you're close, whatever the route or delays.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            // Got it, then Show me around (UX-BRIEF §3.1; FEAT-GUIDED-TOUR §3). The tour is opt-in, never a wall (J1).
            Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text("Got it") }
                FilledTonalButton(onClick = onTour) { Text("Show me around") }
            }
        }
    }
}

/** Until the first trip is armed: where to start (§3.2). */
@Composable
fun PinHintCard(onClose: () -> Unit) {
    ChromeSurface(shape = cardShape, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Icon(KairosIcons.AlarmAdd, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text("Long-press the map where you want to be woken.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose, modifier = Modifier.semantics { contentDescription = "Hide tip" }) { Icon(KairosIcons.Close, null) }
        }
    }
}

/**
 * The pinned destination, before arming (§3.4). [modeChooser] is the "How are you travelling?"
 * row, shown at the top while the commute mode was never chosen (FEAT-COMMUTE-MODE §3).
 */
@Composable
fun DestinationCard(
    label: String,
    position: LatLng,
    distanceM: Double?,
    onShowDistance: () -> Unit,
    onWakeMe: () -> Unit,
    onRemove: () -> Unit,
    modeChooser: (@Composable () -> Unit)? = null,
    /** Stops planned so far (FEAT-ERRAND-TRIP §3); with a plan, the pin's main action adds it as the next stop. */
    planCount: Int = 0,
    onAddStop: (() -> Unit)? = null,
    /** The route preview (FEAT-ROUTE-PREVIEW, slice 3), above the pin's actions. */
    route: (@Composable () -> Unit)? = null,
) {
    ChromeSurface(shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(32.dp).background(Brand.Ink, CircleShape), contentAlignment = Alignment.Center) { BrandRing(24.dp) }
                Spacer(Modifier.width(12.dp))
                Text(label, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = onRemove, modifier = Modifier.semantics { contentDescription = "Remove pin" }) { Icon(KairosIcons.Close, null) }
            }
            if (modeChooser != null) {
                Box(Modifier.padding(end = 12.dp, top = 4.dp, bottom = 8.dp)) { modeChooser() }
            }
            Column(Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (distanceM != null) {
                    Text("${formatDistance(distanceM)} away in a straight line", style = MaterialTheme.typography.bodyMedium.tabular, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    TextButton(onClick = onShowDistance, contentPadding = androidx.compose.foundation.layout.PaddingValues(end = 12.dp)) {
                        Icon(KairosIcons.MyLocation, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Show distance from me")
                    }
                }
                Text(formatCoordinates(position), style = MaterialTheme.typography.bodySmall.tabular, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                route?.invoke()
                PinActions(label, planCount, onWakeMe, onAddStop)
            }
        }
    }
}

/** The armed trip (§3.6): straight-line distance (Law 2), the next alarm, no ETA. */
@Composable
fun TripCard(
    label: String,
    distanceM: Double?,
    alarms: CardAlarms,
    onEnd: () -> Unit,
    developer: (@Composable () -> Unit)?,
    /** The trip's mode controls: advisory pre-flight warnings and, on Rail, "Switch to walking" (FEAT-COMMUTE-MODE). */
    modeSection: (@Composable () -> Unit)? = null,
    /** An errand's next stop and stops (FEAT-ERRAND-TRIP §3), in place of the one-destination rows. */
    errand: (@Composable () -> Unit)? = null,
    /** Collapses the card back to the trip widget (layout rework); null where it can't collapse. */
    onCollapse: (() -> Unit)? = null,
    /** "Edit alarms" on the expanded trip (UX-15); null where the trip can't be edited. */
    onEditAlarms: (() -> Unit)? = null,
) {
    var confirmEnd by remember { mutableStateOf(false) }
    ChromeSurface(shape = cardShape, border = Brand.Amber, borderWidth = 1.5.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TripActivePill()
                Spacer(Modifier.width(12.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (onCollapse != null) {
                    IconButton(onClick = onCollapse, modifier = Modifier.semantics { contentDescription = "Hide trip details" }) {
                        Icon(KairosIcons.ExpandMore, null)
                    }
                }
            }
            if (errand != null) {
                errand()
            } else {
                DestinationRows(distanceM, alarms)
            }
            modeSection?.invoke()
            Spacer(Modifier.height(4.dp))
            if (onEditAlarms != null) {
                FilledTonalButton(onClick = onEditAlarms, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(KairosIcons.Edit, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Edit alarms")
                }
            }
            OutlinedButton(
                onClick = { confirmEnd = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(KairosIcons.Close, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("End trip")
            }
            developer?.invoke()
        }
    }
    if (confirmEnd) {
        EndTripDialog(onDismiss = { confirmEnd = false }) {
            confirmEnd = false
            onEnd()
        }
    }
}

@Composable
private fun TripActivePill() {
    val reduced = LocalReducedMotion.current
    val pulse = rememberInfiniteTransition(label = "trip-dot")
    val scale by pulse.animateFloat(1f, if (reduced) 1f else 1.6f, infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse), label = "scale")
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).scale(scale).alpha(if (reduced) 1f else 2f - scale).background(Brand.Amber, CircleShape))
            Text("Trip active", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

/** Debug builds only: the KC-176 movement simulator, folded away by default. */
@Composable
fun DeveloperSimulatorRow(simulating: Boolean, onSimulate: (Double) -> Unit, onStop: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column {
        TextButton(onClick = { open = !open }, modifier = Modifier.height(32.dp), contentPadding = ButtonDefaults.TextButtonContentPadding) {
            Text(if (simulating) "Developer · simulating" else "Developer · simulate", style = MaterialTheme.typography.labelMedium)
        }
        if (open) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30.0, 100.0, 300.0).forEach { kmh -> AssistChip(onClick = { onSimulate(kmh) }, label = { Text("${kmh.toInt()} km/h") }) }
                if (simulating) AssistChip(onClick = onStop, label = { Text("Stop") })
            }
        }
    }
}

/** After a decline: a quiet way back in, never a nag (J1 step 3; §3.10). */
@Composable
fun LocationOffChip(onEnable: () -> Unit) {
    AssistChip(
        onClick = onEnable,
        label = { Text("Location off · Enable") },
        leadingIcon = { Icon(KairosIcons.LocationDisabled, null, Modifier.size(AssistChipDefaults.IconSize)) },
        colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.padding(bottom = 8.dp),
    )
}
