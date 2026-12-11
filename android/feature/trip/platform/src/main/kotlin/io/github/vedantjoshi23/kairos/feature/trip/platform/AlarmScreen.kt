package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.Brand
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmScreenText
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlertKind
import io.github.vedantjoshi23.kairos.feature.trip.domain.ChecklistItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.ErrandText
import io.github.vedantjoshi23.kairos.feature.trip.domain.RingingCard
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.AlertText

/** What the alarm screen was opened with: its intent extras, read in memory only. */
internal data class AlarmShown(
    val kind: AlertKind,
    val alarmId: String?,
    val radiusM: Double?,
    val distanceM: Double?,
    val title: String?,
    val description: String?,
) {
    override fun toString(): String = "AlarmShown(kind=$kind, alarm=$alarmId)"
}

/** Tags for the instrumented tests (UX-BRIEF §3.7). */
internal object AlarmTags {
    const val ACTIONS = "alarm-actions"
    const val CONTENT = "alarm-content"
    const val HEADLINE = "alarm-headline"
}

private const val TAP_GUARD_MS = 500L

/** The cards' surface on the always-dark alarm screen. */
private val CardBg = Color(0xFF151C26)

/**
 * The full-screen alarm (UX-BRIEF §3.7; FEAT-ERRAND-TRIP §3; Law 14). The content scrolls;
 * the action area is pinned to the bottom, so a long checklist or a 200% font never pushes
 * Dismiss and Snooze off the screen, and it comes first in TalkBack's focus order.
 *
 * Arrival: one card per ringing alarm, newest first, each with its own Dismiss and Snooze
 * (the newest card's are the pinned ones; older cards carry theirs above their checklist).
 * One ringing alarm looks as it did in slice 1, with its checklist added. Items are
 * checkboxes, ticked through the trip service, over the lock screen too. With "Show stop
 * details on the lock screen" off, the locked screen shows the stop and alarm only, plus
 * "Unlock to see 2 items".
 */
@Composable
internal fun AlarmScreen(
    shown: AlarmShown,
    cards: List<RingingCard>,
    legacyDetail: String,
    showDetailsOnLockScreen: Boolean,
    locked: Boolean,
    unlocked: Boolean,
    tapGuardOff: Boolean,
    soundFailed: Boolean,
    actions: AlarmActions,
) {
    val kind = shown.kind
    val newest = cards.firstOrNull()
    // Taps in the first 500 ms after the screen is drawn, or after a new alarm joins the top,
    // are ignored (pocket and wake-up mis-taps). TalkBack users are never delayed.
    var shownAt by remember(shown, newest?.alarmId) { mutableLongStateOf(0L) }
    LaunchedEffect(shown, newest?.alarmId) {
        withFrameNanos { }
        shownAt = SystemClock.uptimeMillis()
    }
    val guard: (() -> Unit) -> () -> Unit = { action ->
        { if (tapGuardOff || (shownAt != 0L && SystemClock.uptimeMillis() - shownAt >= TAP_GUARD_MS)) action() }
    }
    val details = AlarmScreenText.showDetails(showDetailsOnLockScreen, locked)
    val style = styleOf(kind)

    Surface(Modifier.fillMaxSize(), color = Brand.AlarmBg, contentColor = Brand.AlarmOn) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).semantics { isTraversalGroup = true }) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .testTag(AlarmTags.CONTENT)
                    .semantics { traversalIndex = 0f },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Clock()
                MomentRing(kind, style)
                AlarmBody(shown, cards, legacyDetail, details, guard, actions)
                if (soundFailed) {
                    // R28: even the bundled tone failed; vibration and this screen continue.
                    Text(
                        "Sound failed: alarm still active",
                        style = MaterialTheme.typography.titleMedium,
                        color = Brand.Coral,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
                    )
                }
                Spacer(Modifier.size(8.dp))
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp)
                    .testTag(AlarmTags.ACTIONS)
                    .semantics {
                        isTraversalGroup = true
                        traversalIndex = -1f
                    },
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PinnedActions(kind, newest, multiple = cards.size > 1, fallbackAlarmId = shown.alarmId, unlocked = unlocked, guard = guard, actions = actions)
            }
        }
    }
}

/** The title and what follows it: one card per ringing alarm, or the kind's own text. */
@Composable
private fun AlarmBody(
    shown: AlarmShown,
    cards: List<RingingCard>,
    legacyDetail: String,
    details: Boolean,
    guard: (() -> Unit) -> () -> Unit,
    actions: AlarmActions,
) {
    when {
        shown.kind != AlertKind.ARRIVAL -> {
            Headline(AlertText.title(shown.kind), null)
            Detail(legacyDetail)
        }
        cards.size <= 1 -> SingleArrival(shown, cards.firstOrNull(), legacyDetail, details, actions)
        else -> {
            Headline(AlarmScreenText.ringing(cards.size), AlarmScreenText.announcement(cards.first(), details))
            cards.forEachIndexed { i, card ->
                ArrivalCard(card, details, inlineActions = i > 0, guard = guard, actions = actions)
            }
        }
    }
}

@Composable
private fun Headline(text: String, announcement: String?) {
    Text(
        text,
        style = MaterialTheme.typography.headlineLarge,
        color = Brand.AlarmOn,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().testTag(AlarmTags.HEADLINE).semantics {
            heading()
            liveRegion = LiveRegionMode.Polite
            // The arrival announcement: "Arriving at Grocer A. 2 items: x, y" (FEAT-ERRAND-TRIP §3).
            if (announcement != null) contentDescription = "$text. $announcement"
        },
    )
}

@Composable
private fun Detail(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = Brand.AlarmMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

/** One ringing alarm, as slice 1 showed it: title, description, detail, then the stop's note and checklist. */
@Composable
private fun SingleArrival(shown: AlarmShown, card: RingingCard?, legacyDetail: String, details: Boolean, actions: AlarmActions) {
    val announce = card?.takeIf { it.items.isNotEmpty() }?.let { AlarmScreenText.announcement(it, details) }
    Headline(card?.title ?: shown.title ?: AlertText.title(AlertKind.ARRIVAL), announce)
    // The alarm's description sits right under its name (FEAT-ALARM-CUSTOMISATION §3).
    (card?.description ?: shown.description?.takeIf { card == null })?.takeIf { details }?.let { description ->
        Text(description, style = MaterialTheme.typography.titleMedium, color = Brand.AlarmOn, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    Detail(card?.let { AlarmScreenText.detail(it, shown.distanceM) } ?: legacyDetail)
    if (card != null) StopDetails(card, details, actions)
}

/** One card of several ringing at once (FEAT-ERRAND-TRIP §3, "Stops close together"). */
@Composable
private fun ArrivalCard(card: RingingCard, details: Boolean, inlineActions: Boolean, guard: (() -> Unit) -> () -> Unit, actions: AlarmActions) {
    Surface(color = CardBg, contentColor = Brand.AlarmOn, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(card.stopName, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Text(card.alarmName, style = MaterialTheme.typography.titleMedium)
            card.description?.takeIf { details }?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            Text(AlarmScreenText.detail(card, null), style = MaterialTheme.typography.bodyLarge, color = Brand.AlarmMuted)
            if (inlineActions) {
                // Above the checklist, so a long list never hides this card's buttons either.
                ArrivalButtons(card, multiple = true, guard = guard, actions = actions)
            }
            StopDetails(card, details, actions)
        }
    }
}

/** The stop's note (3 lines, expandable) and checklist, or "Unlock to see 2 items" over the lock screen. */
@Composable
private fun StopDetails(card: RingingCard, details: Boolean, actions: AlarmActions) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!details) {
            AlarmScreenText.unlockHint(card)?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = Brand.AlarmMuted) }
            return@Column
        }
        card.note?.let { Note(it) }
        if (card.items.isNotEmpty()) {
            Text("Checklist", style = MaterialTheme.typography.labelLarge, color = Brand.AlarmMuted, modifier = Modifier.semantics { heading() })
            card.items.forEach { item -> AlarmItemRow(item) { checked -> actions.onTick(card, item, checked) } }
            if (AlarmScreenText.allTicked(card)) {
                // Ticking the last item offers "Done here"; it never applies it (FEAT-ERRAND-TRIP §3).
                Text("Everything here is ticked.", style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    var expanded by remember(text) { mutableStateOf(false) }
    var overflows by remember(text) { mutableStateOf(false) }
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = Brand.AlarmMuted,
        maxLines = if (expanded) Int.MAX_VALUE else 3,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
        modifier = Modifier.fillMaxWidth(),
    )
    if (overflows || expanded) {
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(if (expanded) "Show less" else "Show the whole note", color = Brand.Amber)
        }
    }
}

/** A checklist item as a checkbox: role, state and the label "x, not got"; ≥48 dp; wraps, never truncated. */
@Composable
private fun AlarmItemRow(item: ChecklistItem, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = item.checked, role = Role.Checkbox, onValueChange = onChecked)
            .semantics { contentDescription = ErrandText.item(item.text, item.checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = item.checked,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(checkedColor = Brand.Amber, uncheckedColor = Brand.AlarmOn, checkmarkColor = Brand.Ink),
        )
        Spacer(Modifier.width(12.dp))
        Text(item.text, style = MaterialTheme.typography.bodyLarge, color = Brand.AlarmOn, modifier = Modifier.weight(1f))
    }
}
