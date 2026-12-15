package io.github.vedantjoshi23.kairos

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.ChromeSurface
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.motionMs
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/** The pill's words (UX-BRIEF §3.10). Read aloud when it appears, so a screen-reader user knows the map may be incomplete. */
const val OFFLINE_PILL_TEXT = "Offline · showing saved map areas"

/** How long the pill stays after the network returns (UX-BRIEF §3.10). */
const val OFFLINE_HIDE_DELAY_MS = 1_000L

/** True when the device has a validated network now. */
internal fun hasValidatedNetwork(cm: ConnectivityManager): Boolean =
    cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

/**
 * Whether the default network is validated, as it changes (UX-18; DOM-MAP §8). Reads only the
 * connection's state, never what is sent over it. A device with no connectivity service reads as online,
 * so the pill never claims an outage it can't see.
 */
internal fun validatedNetwork(context: Context): Flow<Boolean> = callbackFlow {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    if (cm == null) {
        trySend(true)
        awaitClose { }
        return@callbackFlow
    }
    trySend(hasValidatedNetwork(cm))
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            trySend(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
        }

        override fun onLost(network: Network) {
            trySend(false)
        }
    }
    val registered = runCatching { cm.registerDefaultNetworkCallback(callback) }.isSuccess
    awaitClose { if (registered) runCatching { cm.unregisterNetworkCallback(callback) } }
}.distinctUntilChanged()

/**
 * The offline pill (UX-18), under the top row: shown at once while the device has no validated
 * network, and hidden [OFFLINE_HIDE_DELAY_MS] after it returns, so a flicker doesn't flash it.
 * The trip card is unaffected: this is a map hint, never an alarm surface (Law 1 is untouched).
 */
@Composable
fun OfflineIndicator(online: Flow<Boolean>? = null) {
    val context = LocalContext.current
    val source = remember(online) { online ?: validatedNetwork(context) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(source) {
        source.collectLatest { isOnline ->
            if (isOnline) {
                delay(OFFLINE_HIDE_DELAY_MS)
                visible = false
            } else {
                visible = true
            }
        }
    }
    OfflinePill(visible)
}

/** The pill itself, so it can be shown on its own. */
@Composable
internal fun OfflinePill(visible: Boolean) {
    AnimatedVisibility(visible = visible, enter = fadeIn(tween(motionMs(150))), exit = fadeOut(tween(motionMs(150)))) {
        ChromeSurface(modifier = Modifier.heightIn(min = 32.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(KairosIcons.CloudOff, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(OFFLINE_PILL_TEXT, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}
