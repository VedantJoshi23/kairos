package io.github.vedantjoshi23.kairos

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.Brand
import io.github.vedantjoshi23.kairos.core.designsystem.ChromeSurface
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.LocalReducedMotion
import io.github.vedantjoshi23.kairos.core.designsystem.tabular
import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.trip.domain.DistanceFormat
import io.github.vedantjoshi23.kairos.feature.trip.domain.ErrandText
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripCardText
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import io.github.vedantjoshi23.kairos.feature.trip.ui.TripStopView

/** The collapsed trip widget's two lines (layout rework): what it is, and how far, with the next alarm or stop. */
data class TripWidgetText(val title: String, val detail: String) {
    /** What TalkBack reads for the whole widget. */
    val description: String get() = "Trip active. $title. $detail"

    companion object {
        /** One destination: its label, then the straight-line distance (Law 2) and the next alarm, never an ETA. */
        fun single(label: String, distanceM: Double?, alarms: CardAlarms): TripWidgetText {
            val far = distanceM?.let { "${DistanceFormat.remaining(it)} to go" } ?: "Waiting for location…"
            val next = TripCardText.nextAlarm(distanceM, alarms.armedRadiiM, alarms.snoozed, alarms.ringsNearM)
            return TripWidgetText(label, "$far · $next")
        }

        /** An errand: the next stop and its straight-line distance, and where it is in the list. */
        fun errand(stops: List<TripStopView>): TripWidgetText {
            val index = stops.indexOfFirst { it.isNext }
            val next = stops.getOrNull(index) ?: return TripWidgetText("Errand trip", ErrandText.summary(stops.size))
            val far = next.distanceM?.let { "${DistanceFormat.remaining(it)} in a straight line" } ?: "Waiting for location…"
            return TripWidgetText("Next stop: ${next.name}", "$far · stop ${index + 1} of ${stops.size}")
        }
    }
}

/**
 * The running trip, collapsed (layout rework, owner request 2026-12-14): one small card in the
 * bottom slot instead of the full trip card, so the map stays visible, in landscape above all.
 * It keeps the amber border and the pulsing dot of the armed state (UX-BRIEF §3.6), the
 * destination or next stop and its straight-line distance with the next alarm, and two 48 dp
 * actions: "End trip" (the same confirm dialog) and "Show trip details". A tap anywhere else
 * expands it too. TalkBack reads the widget as one line, then each action (Law 14).
 */
@Composable
fun TripMiniCard(text: TripWidgetText, onExpand: () -> Unit, onEnd: () -> Unit) {
    var confirmEnd by remember { mutableStateOf(false) }
    ChromeSurface(shape = MaterialTheme.shapes.large, border = Brand.Amber, borderWidth = 1.5.dp, onClick = onExpand, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            PulsingDot()
            Spacer(Modifier.width(12.dp))
            Column(
                Modifier.weight(1f).clearAndSetSemantics { contentDescription = text.description },
            ) {
                Text(text.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text.detail,
                    style = MaterialTheme.typography.bodySmall.tabular,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = { confirmEnd = true }, modifier = Modifier.semantics { contentDescription = "End trip" }) {
                Icon(KairosIcons.Close, null, tint = MaterialTheme.colorScheme.error)
            }
            IconButton(onClick = onExpand, modifier = Modifier.semantics { contentDescription = "Show trip details" }) {
                Icon(KairosIcons.ExpandLess, null)
            }
        }
    }
    if (confirmEnd) {
        EndTripDialog(onDismiss = { confirmEnd = false }) {
            confirmEnd = false
            onEnd()
        }
    }
}

/** The armed state's amber dot (UX-BRIEF §1.8): it pulses, and holds still under reduced motion. */
@Composable
internal fun PulsingDot() {
    val reduced = LocalReducedMotion.current
    val pulse = rememberInfiniteTransition(label = "trip-dot")
    val scale by pulse.animateFloat(1f, if (reduced) 1f else 1.6f, infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse), label = "scale")
    Box(Modifier.size(12.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(8.dp).scale(scale).alpha(if (reduced) 1f else 2f - scale).background(Brand.Amber, CircleShape))
    }
}

/**
 * The bottom slot during a trip: the collapsed widget, or the full trip card with a "Hide trip
 * details" button. [expanded] is held by the caller across rotation; a new trip starts collapsed.
 */
@Composable
fun TripSlot(expanded: Boolean, onExpandedChange: (Boolean) -> Unit, collapsed: TripWidgetText, onEnd: () -> Unit, card: @Composable (onCollapse: () -> Unit) -> Unit) {
    if (expanded) {
        card { onExpandedChange(false) }
    } else {
        TripMiniCard(collapsed, onExpand = { onExpandedChange(true) }, onEnd = onEnd)
    }
}

/**
 * The running trip in the bottom slot (layout rework): collapsed to [TripMiniCard] unless
 * [expanded], when it is the full [TripCard] (stops, checklist entry, mode section, End trip,
 * developer simulate) with "Hide trip details".
 */
@Composable
internal fun RunningTripSlot(
    t: TripService.Companion.Status,
    me: LatLng?,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modeSection: (@Composable () -> Unit)?,
    errand: (@Composable () -> Unit)?,
    onEnd: () -> Unit,
    developer: (@Composable () -> Unit)?,
    onEditAlarms: (() -> Unit)? = null,
) {
    val distanceM = me?.let { Geo.distanceMeters(it, LatLng(t.lat, t.lon)) }
    val alarms = CardAlarms.of(t)
    val collapsed = if (t.errand) TripWidgetText.errand(tripStopViews(t, me)) else TripWidgetText.single(t.label, distanceM, alarms)
    TripSlot(expanded, onExpandedChange, collapsed, onEnd) { onCollapse ->
        TripCard(
            label = if (t.errand) "Errand trip" else t.label,
            distanceM = distanceM,
            alarms = alarms,
            modeSection = modeSection,
            errand = errand,
            onEnd = onEnd,
            developer = developer,
            onCollapse = onCollapse,
            onEditAlarms = onEditAlarms,
        )
    }
}

/** The full trip card on the map-error screen (it can't collapse there); null with no trip. */
internal fun unmappedTripCard(
    t: TripService.Companion.Status?,
    me: LatLng?,
    modeSection: (@Composable () -> Unit)?,
    errand: (@Composable () -> Unit)?,
    onEnd: () -> Unit,
): (@Composable () -> Unit)? = t?.let {
    {
        TripCard(
            label = if (it.errand) "Errand trip" else it.label,
            distanceM = me?.let { m -> Geo.distanceMeters(m, LatLng(it.lat, it.lon)) },
            alarms = CardAlarms.of(it),
            modeSection = modeSection,
            errand = errand,
            onEnd = onEnd,
            developer = null,
        )
    }
}
