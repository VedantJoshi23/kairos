package io.github.vedantjoshi23.kairos.feature.trip.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.feature.trip.domain.ErrandText
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripSummary

/**
 * The end-of-trip summary card (FEAT-ERRAND-TRIP §3, "After the end"): each stop's state and
 * any unticked items, until the user closes it. Read-only, and it needs no location: the trip
 * has ended, and nothing here starts it again or keeps it alive (Law 3).
 */
@Composable
fun TripSummaryCard(summary: TripSummary, onClose: () -> Unit) {
    Column(
        Modifier.padding(16.dp).heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Trip ended", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text(TripSummary.lead(summary), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        summary.stops.forEachIndexed { i, stop ->
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text("${i + 1}. ${stop.name} · ${ErrandText.state(stop.state)}", style = MaterialTheme.typography.titleMedium)
                Text(TripSummary.line(stop), style = MaterialTheme.typography.bodyLarge)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(
                onClick = onClose,
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Close the trip summary" },
            ) {
                Icon(KairosIcons.Close, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Close")
            }
        }
    }
}
