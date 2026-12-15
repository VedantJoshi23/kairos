package io.github.vedantjoshi23.kairos.feature.trip.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * One stop's alarm radii, to be drawn as circles around it while a form is open (UX-19). The
 * position is the stop's own, held only while the form is on screen and never logged (Law 8).
 */
data class PreviewRing(val lat: Double, val lon: Double, val radiiM: List<Double>) {
    override fun toString(): String = "PreviewRing(radii=${radiiM.size})"
}

/**
 * The radius preview's hand-off from a form to the map (UX-19). A form (the arm form, the edit
 * form) reports its rings while it is on screen with [ReportRadii]; app/ reads [rings] and passes
 * them to the map as overlays. The circles are straight-line radii (Law 2) and geometry only
 * (Law 12). Reports are cleared when the form leaves, so a closed form leaves no circles behind.
 */
object RadiusPreview {
    /** Every ring reported by every form now open, by reporter. Compose state: reading it in a composition follows it. */
    var rings: Map<String, List<PreviewRing>> by mutableStateOf(emptyMap())
        private set

    fun show(owner: String, rings: List<PreviewRing>) {
        this.rings = if (rings.isEmpty()) this.rings - owner else this.rings + (owner to rings)
    }

    fun clear(owner: String) {
        rings = rings - owner
    }
}

/** Keeps [RadiusPreview] showing [rings] for [owner] while this is composed, and clears it when it leaves. */
@Composable
fun ReportRadii(owner: String, rings: List<PreviewRing>) {
    DisposableEffect(owner, rings) {
        RadiusPreview.show(owner, rings)
        onDispose { }
    }
    DisposableEffect(owner) { onDispose { RadiusPreview.clear(owner) } }
}
