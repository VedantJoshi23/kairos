package io.github.vedantjoshi23.kairos

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import io.github.vedantjoshi23.kairos.core.designsystem.Spotlight
import io.github.vedantjoshi23.kairos.core.designsystem.TourKeys
import io.github.vedantjoshi23.kairos.core.designsystem.TourStep
import io.github.vedantjoshi23.kairos.core.designsystem.TourTargets
import io.github.vedantjoshi23.kairos.core.designsystem.visibleTourSteps
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The guided tour's steps and copy (FEAT-GUIDED-TOUR §3, final as amended by the owner proxy).
 * The tour only draws and explains: it calls no consent, location, search or trip code (Law 3).
 */
internal object TourCopy {
    val steps = listOf(
        TourStep(TourKeys.SEARCH, "Find where you're going", "Search for a station, stop or address."),
        TourStep(null, "Or drop a pin", "Long-press anywhere on the map to set where Kairos should wake you."),
        TourStep(TourKeys.STYLE, "Make the map yours", "Tap for map styles, or swipe the pill to flick through them."),
        TourStep(TourKeys.MODE, "How are you travelling?", "Your mode tunes search and the suggested alarm distance."),
        TourStep(TourKeys.LOCATE, "Find yourself", "Tap to see where you are. Kairos asks before it uses your location."),
        TourStep(TourKeys.SETTINGS, "Alarm sounds and privacy", "Check alarm readiness, sounds and your data here."),
    )
}

/** The tour's state on the map: its targets, the step (null when it is not running; survives rotation), and what starts and ends it. */
@Stable
internal class TourState(val targets: TourTargets, private val saved: MutableState<Int?>) {
    var index: Int?
        get() = saved.value
        set(value) {
            saved.value = value
        }

    /** True while the overlay shows: a run is on and the map's controls have been laid out. */
    val showing: Boolean get() = index != null && targets.bounds.isNotEmpty()

    @Composable
    fun Overlay() {
        index?.let { GuidedTour(it, targets) { next -> index = next } }
    }
}

/**
 * Opt-in only (J1): [blocked] (a trip, search, a pin or a dialog) ends a run at once; a request from
 * Settings closes search and starts one, unless a trip is running.
 */
@Composable
internal fun rememberTourState(blocked: Boolean, tripActive: Boolean, requests: MutableStateFlow<Boolean>, closeSearch: () -> Unit): TourState {
    val saved = rememberSaveable { mutableStateOf<Int?>(null) }
    val state = remember { TourState(TourTargets(), saved) }
    LaunchedEffect(blocked, saved.value) { if (blocked) saved.value = null }
    val requested by requests.collectAsState()
    LaunchedEffect(requested) {
        if (!requested) return@LaunchedEffect
        requests.value = false
        closeSearch()
        if (!tripActive) saved.value = 0
    }
    return state
}

/**
 * The tour overlay at step [index] (null [onIndex] result ends it). M, the step count, is worked out
 * from the controls laid out right now, so it follows a control that goes away. System back goes to
 * the previous step, and on the first step ends the tour; this handler is composed only while the
 * tour runs, so it is registered after, and wins over, every other back handler.
 */
@Composable
internal fun GuidedTour(index: Int, targets: TourTargets, onIndex: (Int?) -> Unit) {
    if (targets.bounds.isEmpty()) return
    val steps = visibleTourSteps(TourCopy.steps, targets.bounds.keys)
    LaunchedEffect(index, steps.size) { if (index >= steps.size) onIndex(null) }
    if (index >= steps.size) return
    BackHandler { onIndex(if (index == 0) null else index - 1) }
    Spotlight(
        steps = steps,
        index = index,
        onNext = { onIndex(if (index + 1 >= steps.size) null else index + 1) },
        onBack = { if (index > 0) onIndex(index - 1) },
        onSkip = { onIndex(null) },
        targets = targets,
    )
}
