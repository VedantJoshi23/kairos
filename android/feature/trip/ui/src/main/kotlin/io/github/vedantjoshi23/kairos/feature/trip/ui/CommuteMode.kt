package io.github.vedantjoshi23.kairos.feature.trip.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vedantjoshi23.kairos.core.designsystem.ChromeSurface
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.feature.trip.domain.ModeHints
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightFinding
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode

/** The mode's icon (FEAT-COMMUTE-MODE §3); before the first choice, a neutral compass. */
internal fun modeIcon(m: TravelMode?): ImageVector = when (m) {
    TravelMode.WALK -> KairosIcons.DirectionsWalk
    TravelMode.CYCLE -> KairosIcons.DirectionsBike
    TravelMode.ROAD -> KairosIcons.DirectionsCar
    TravelMode.RAIL -> KairosIcons.Train
    null -> KairosIcons.Explore
}

/** The current mode's mark in the menu. */
private val ChosenMark: @Composable () -> Unit = { Icon(KairosIcons.CheckCircle, null) }

/** Chips reflow from one row to 2 x 2 at font scale 1.5 and above (UX-BRIEF §3.5; Law 14). */
internal const val REFLOW_FONT_SCALE = 1.5f

/**
 * The top-row mode button (FEAT-COMMUTE-MODE §3, amending UX-BRIEF §3.2): 48 dp, the mode's icon
 * with a 10 sp label, styled like the 2D/3D toggle. A tap opens an anchored menu of the four
 * modes; one tap selects. Placed on the home map by app/.
 */
@Composable
fun TravelModeButton(mode: TravelMode?, onSelect: (TravelMode) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val description = ModeHints.buttonDescription(mode)
    Box(modifier) {
        ChromeSurface(
            onClick = { open = true },
            modifier = Modifier.size(48.dp).semantics {
                contentDescription = description
                role = Role.Button
            },
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.clearAndSetSemantics { },
            ) {
                Icon(modeIcon(mode), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
                Text(mode?.let { ModeHints.label(it) } ?: "Mode", fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        ModeMenu(open, mode, onDismiss = { open = false }, onSelect = onSelect)
    }
}

/**
 * The mode as the icon button inside the search field (FEAT-COMMUTE-MODE §3, "once search
 * ships"): 48 dp, the mode's icon alone, the same TalkBack words and the same anchored menu as
 * [TravelModeButton]. Changing it re-ranks the open results in place (§7).
 */
@Composable
fun TravelModeIconButton(mode: TravelMode?, onSelect: (TravelMode) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val description = ModeHints.buttonDescription(mode)
    Box(modifier) {
        IconButton(onClick = { open = true }, modifier = Modifier.semantics { contentDescription = description }) {
            Icon(modeIcon(mode), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ModeMenu(open, mode, onDismiss = { open = false }, onSelect = onSelect)
    }
}

/** The anchored menu of the four modes; one tap selects (FEAT-COMMUTE-MODE §3). */
@Composable
private fun ModeMenu(open: Boolean, mode: TravelMode?, onDismiss: () -> Unit, onSelect: (TravelMode) -> Unit) {
    DropdownMenu(expanded = open, onDismissRequest = onDismiss) {
        TravelMode.entries.forEach { m ->
            val chosen = m == mode
            DropdownMenuItem(
                text = { Text(ModeHints.label(m)) },
                onClick = {
                    onDismiss()
                    onSelect(m)
                },
                leadingIcon = { Icon(modeIcon(m), null) },
                trailingIcon = if (chosen) ChosenMark else null,
                modifier = Modifier.heightIn(min = 48.dp).semantics { selected = chosen },
            )
        }
    }
}

/**
 * "How are you travelling?" (FEAT-COMMUTE-MODE §3): shown at the first planning action while
 * `commuteMode` was never chosen. Four 48 dp chips, nothing preselected; one tap chooses.
 */
@Composable
fun CommuteModeChooser(onSelect: (TravelMode) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "How are you travelling?",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )
        ModeChips(selected = null, onSelect = onSelect)
    }
}

/**
 * Four mode chips in one row, or 2 x 2 at large font or when one row would wrap a label
 * ("Cycl/e" in a narrow card). Labels never break inside a word. [selected] null means none
 * is chosen.
 */
@Composable
internal fun ModeChips(selected: TravelMode?, onSelect: (TravelMode) -> Unit) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelLarge
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // The widest label, plus the chip's icon, gap, padding and border (see ModeChip).
        val widest = TravelMode.entries.maxOf { measurer.measure(ModeHints.label(it), labelStyle, softWrap = false).size.width }
        val chipDp = with(density) { widest.toDp() } + CHIP_CHROME
        val oneRowFits = chipDp * TravelMode.entries.size + CHIP_GAP * (TravelMode.entries.size - 1) <= maxWidth
        val twoByTwo = density.fontScale >= REFLOW_FONT_SCALE || !oneRowFits
        val rows = if (twoByTwo) TravelMode.entries.chunked(2) else listOf(TravelMode.entries)
        Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(CHIP_GAP)) {
            rows.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CHIP_GAP)) {
                    row.forEach { m -> ModeChip(m, m == selected, { onSelect(m) }, Modifier.weight(1f), singleLine = !twoByTwo) }
                }
            }
        }
    }
}

private val CHIP_GAP = 8.dp

/** A chip's width besides its label: 6 dp padding each side, the 18 dp icon and the 4 dp gap. */
private val CHIP_CHROME = 34.dp

@Composable
private fun ModeChip(mode: TravelMode, selected: Boolean, onClick: () -> Unit, modifier: Modifier, singleLine: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (selected) colors.secondaryContainer else colors.surface,
        contentColor = if (selected) colors.onSecondaryContainer else colors.onSurface,
        border = BorderStroke(1.dp, if (selected) colors.secondaryContainer else colors.outline),
        modifier = modifier
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Row(
            Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(modeIcon(mode), null, Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                ModeHints.label(mode),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                softWrap = !singleLine,
                maxLines = if (singleLine) 1 else Int.MAX_VALUE,
            )
        }
    }
}

/**
 * The trip card's mode part during a trip (FEAT-COMMUTE-MODE §3; R29; DOM-TRIP Invariant 18).
 * [warnings] are the advisory pre-flight findings of the last mid-trip mode change: shown,
 * never acted on, because the change only makes alarms earlier and nothing found mid-trip
 * ends the trip (K1). On Rail it offers "Switch to walking" (FEAT-TURN-BY-TURN), which only
 * changes the trip's mode to Walk; guidance comes later.
 */
@Composable
fun TripModeSection(mode: TravelMode, warnings: List<PreflightFinding>, onChangeMode: (TravelMode) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        warnings.forEach { f ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(KairosIcons.WarningFilled, contentDescription = "Warning", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                Text(PreflightText.finding(f), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (mode == TravelMode.RAIL) {
            OutlinedButton(onClick = { onChangeMode(TravelMode.WALK) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(modeIcon(TravelMode.WALK), null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Switch to walking")
            }
        }
    }
}
