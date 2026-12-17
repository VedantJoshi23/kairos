package io.github.vedantjoshi23.kairos

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import io.github.vedantjoshi23.kairos.core.kernel.LatLng

/**
 * The selected pin survives a configuration change (bug 15): folding, unfolding or resizing the
 * window recreates the activity, and the pin, its name and the open arm form must come back. Only
 * the place the user chose is kept (a Bundle in memory), never the user's own location.
 */
internal val PinSaver: Saver<LatLng?, ArrayList<Double>> = Saver(
    save = { pin -> if (pin == null) arrayListOf() else arrayListOf(pin.lat, pin.lon) },
    restore = { saved -> if (saved.size == 2) LatLng(saved[0], saved[1]) else null },
)

@Composable
internal fun rememberSavedPin(): MutableState<LatLng?> = rememberSaveable(stateSaver = PinSaver) { mutableStateOf<LatLng?>(null) }
