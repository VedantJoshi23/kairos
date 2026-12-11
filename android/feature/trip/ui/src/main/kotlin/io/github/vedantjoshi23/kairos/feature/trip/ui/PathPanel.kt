package io.github.vedantjoshi23.kairos.feature.trip.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.tabular
import io.github.vedantjoshi23.kairos.feature.trip.domain.DistanceFormat

/** One straight leg of the errand path: "You → Grocer A · 1.2 km". */
data class PathLegView(val from: String, val to: String, val distanceM: Double)

/**
 * The errand path as `app/` hands it over (ADR-0012 point 3): the line's [label], its legs in
 * the planned order and their total, all straight-line, with no ETA (Law 2). The trip UI knows
 * nothing of routing; it only shows what it is given (ARCH-SYSTEM §4: BC1 never depends on BC7).
 */
data class PathView(val label: String, val legs: List<PathLegView>) {
    val totalM: Double get() = legs.sumOf { it.distanceM }
}

/**
 * "Order and path" in the plan sheet and the trip's stop list (FEAT-ERRAND-TRIP §3, "Order and
 * line"): "Suggest order" with 2 or more stops to order, the suggestion's label while the order
 * is the suggested one ([orderLabel]), then the path's legs and total. Suggest order is the tap
 * that replaces the user's order; nothing else does.
 */
@Composable
internal fun PathPanel(path: PathView?, orderLabel: String?, canSuggest: Boolean, onSuggestOrder: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionHeading("Order and path")
        OutlinedButton(onClick = onSuggestOrder, enabled = canSuggest, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("Suggest order")
        }
        when {
            !canSuggest -> Text("Add a second stop to get a suggested order.", style = MaterialTheme.typography.bodySmall)
            orderLabel != null -> Text(orderLabel, style = MaterialTheme.typography.bodySmall)
        }
        if (path != null && path.legs.isNotEmpty()) {
            val total = DistanceFormat.remaining(path.totalM)
            Text(
                "${path.label} · $total",
                style = MaterialTheme.typography.labelLarge.tabular,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clearAndSetSemantics { contentDescription = "${path.label}, $total in total" },
            )
            path.legs.forEach { leg ->
                val d = DistanceFormat.remaining(leg.distanceM)
                Text(
                    "${leg.from} → ${leg.to} · $d",
                    style = MaterialTheme.typography.bodySmall.tabular,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = "From ${leg.from} to ${leg.to}, $d" },
                )
            }
        }
    }
}
