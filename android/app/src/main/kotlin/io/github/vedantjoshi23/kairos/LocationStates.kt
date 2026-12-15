package io.github.vedantjoshi23.kairos

import android.os.SystemClock
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.vedantjoshi23.kairos.core.designsystem.ChromeSurface
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.feature.location.api.LocationAccess
import io.github.vedantjoshi23.kairos.feature.location.api.LocationAccessProvider
import io.github.vedantjoshi23.kairos.feature.location.api.LocationFixDto
import kotlinx.coroutines.delay

/**
 * What the map can say about location right now (UX-17; DISC-USER-JOURNEYS J1 step 3,
 * FEAT-LOCATION-CONSENT §7). [OK] says nothing: it is also the state before location was ever asked for,
 * so a first-time user is never nagged.
 */
enum class LocationState { OK, NO_PERMISSION, APPROXIMATE_ONLY, WAITING, STALE }

/** The rule that picks the state; pure, so it is tested without a device. */
object LocationStates {
    /** A fix older than this, during a trip, is out of date: fixes arrive every few seconds. */
    const val STALE_ON_TRIP_MS = 60_000L

    /** Off a trip a fix is only taken when asked for, so it stays good much longer. */
    const val STALE_IDLE_MS = 10 * 60_000L

    /**
     * No permission wins (it is the one thing the user can fix in a tap), then approximate-only, then
     * waiting for a first fix, then a stale one. [asked] is true once location was asked for or declined.
     * [fixAgeMs] is null before any fix. A user who was asked and has no consent in force (declined or
     * withdrawn) is NO_PERMISSION even with the Android permission still granted: locating needs both
     * (FEAT-LOCATION-CONSENT; DIV-027). One who was never asked stays OK.
     */
    fun of(
        access: LocationAccess,
        asked: Boolean,
        locating: Boolean,
        fixAgeMs: Long?,
        onTrip: Boolean,
        consentInForce: Boolean,
    ): LocationState = when {
        asked && !consentInForce -> LocationState.NO_PERMISSION
        !access.permissionGranted -> if (asked) LocationState.NO_PERMISSION else LocationState.OK
        !access.precise -> LocationState.APPROXIMATE_ONLY
        locating || (onTrip && fixAgeMs == null) -> LocationState.WAITING
        fixAgeMs != null && fixAgeMs > (if (onTrip) STALE_ON_TRIP_MS else STALE_IDLE_MS) -> LocationState.STALE
        else -> LocationState.OK
    }
}

/**
 * The map's location state, kept current: access is read again whenever the app resumes (the user may
 * have changed it in system settings), and the fix's age is re-read every 10 s while a fix is held. It starts
 * no location request: it only reads what is already known (Law 3).
 */
@Composable
internal fun rememberLocationState(
    access: LocationAccessProvider,
    asked: Boolean,
    consentInForce: Boolean,
    locating: Boolean,
    me: LocationFixDto?,
    onTrip: Boolean,
): LocationState {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var current by remember { mutableStateOf(access.current()) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) current = access.current() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(me != null) {
        while (me != null) {
            now = SystemClock.elapsedRealtime()
            delay(10_000)
        }
    }
    return LocationStates.of(current, asked, locating, me?.let { (now - it.elapsedMs).coerceAtLeast(0L) }, onTrip, consentInForce)
}

/**
 * The chip above the bottom slot for each state (UX-17). A decline stays quiet: browsing, skins and the
 * pin all keep working, and the chip is the way back in. During a trip it only informs; a stale or missing
 * fix there is the trip's own business (R3 raises the loud alert), never this chip's.
 */
@Composable
internal fun LocationStateChip(
    state: LocationState,
    onEnable: () -> Unit,
    onMakePrecise: () -> Unit,
    onUpdate: (() -> Unit)?,
    onNotNow: () -> Unit = {},
) {
    when (state) {
        LocationState.OK -> Unit
        LocationState.NO_PERMISSION -> LocationOffChip(onEnable)
        LocationState.APPROXIMATE_ONLY -> Row(verticalAlignment = Alignment.CenterVertically) {
            ActionChip("Approximate location · Make precise", KairosIcons.LocationSearching, onMakePrecise)
            TextButton(onClick = onNotNow, modifier = Modifier.padding(bottom = 8.dp).heightIn(min = 48.dp)) { Text("Not now", maxLines = 1, softWrap = false) }
        }
        LocationState.STALE ->
            if (onUpdate != null) {
                ActionChip("Location is out of date · Update", KairosIcons.Schedule, onUpdate)
            } else {
                InfoChip("Location is out of date") { Icon(KairosIcons.Schedule, null, Modifier.size(18.dp)) }
            }
        LocationState.WAITING -> InfoChip("Finding your location…") { CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp) }
    }
}

@Composable
private fun ActionChip(text: String, icon: ImageVector, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(text) },
        leadingIcon = { Icon(icon, null, Modifier.size(AssistChipDefaults.IconSize)) },
        colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

/** A chip with nothing to tap: its words are announced politely when they appear. */
@Composable
private fun InfoChip(text: String, leading: @Composable () -> Unit) {
    ChromeSurface(modifier = Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            leading()
            Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
        }
    }
}
