package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.app.KeyguardManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.Brand
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmScreenText
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlertKind
import io.github.vedantjoshi23.kairos.feature.trip.domain.ChecklistItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.RingingCard
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopId
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.AlertText
import kotlinx.coroutines.delay

/** Whether the keyguard is showing, re-read twice a second, so unlocking reveals hidden details. */
@Composable
internal fun rememberKeyguardLocked(): Boolean {
    val keyguard = LocalContext.current.getSystemService(KeyguardManager::class.java)
    val locked by produceState(keyguard?.isKeyguardLocked ?: false) {
        while (true) {
            value = keyguard?.isKeyguardLocked ?: false
            delay(500)
        }
    }
    return locked
}

/**
 * The arrival text when the screen has no card for the alarm: the ringing alarm's own card from
 * the trip status if it has one, so the lines name the stop that rings, not the trip's next stop
 * (QA F2). Otherwise a one-stop trip reads "Within 10 km of <label>", as slice 1 had it, and an
 * errand, whose next stop may not be the one ringing, names no stop.
 */
internal fun legacyDetail(shown: AlarmShown, status: TripService.Companion.Status?): String {
    val body = AlertText.body(shown.kind)
    val own = status?.ringing?.firstOrNull { it.alarmId.value == shown.alarmId }
    val ringing = status?.let { st ->
        shown.radiusM ?: st.allRadiiM.toMutableList().apply { st.armedRadiiM.forEach { remove(it) } }.minOrNull()
    }
    return when {
        // R25 before unlock: the stop labels came in the intent (FEAT-ERRAND-TRIP §3).
        shown.kind == AlertKind.TRIP_INTERRUPTED -> listOfNotNull(shown.description, body).joinToString("\n")
        shown.kind != AlertKind.ARRIVAL || status == null -> body
        own != null -> AlarmScreenText.detail(own, shown.distanceM)
        status.errand || ringing == null -> body
        else -> AlarmScreenText.detail(
            RingingCard(
                alarmId = AlarmId(shown.alarmId.orEmpty()),
                stopId = StopId(""),
                stopName = status.label,
                alarmName = "",
                description = null,
                radiusM = ringing,
                note = null,
                items = emptyList(),
                otherArmedRadiiM = status.armedRadiiM,
            ),
            shown.distanceM,
        )
    }
}

/** The alarm screen's actions. Dismiss and snooze take the alarm they act on. */
internal class AlarmActions(
    val onDismiss: (alarmId: String?) -> Unit,
    val onSnooze: (alarmId: String?) -> Unit,
    val onTick: (card: RingingCard, item: ChecklistItem, checked: Boolean) -> Unit,
    val onAck: () -> Unit,
    val onResume: () -> Unit,
    val onEndTrip: () -> Unit,
)

@Composable
internal fun ArrivalButtons(card: RingingCard?, multiple: Boolean, guard: (() -> Unit) -> () -> Unit, actions: AlarmActions, fallbackAlarmId: String? = null) {
    val id = card?.alarmId?.value ?: fallbackAlarmId
    val at = card?.stopName?.takeIf { multiple }
    AlarmButton(
        text = if (at != null) "Dismiss $at" else "Dismiss",
        icon = KairosIcons.AlarmOff,
        description = if (at != null) "Dismiss arrival alarm at $at" else "Dismiss arrival alarm",
        container = Brand.Amber,
        content = Brand.Ink,
        minHeight = 64.dp,
        onClick = guard { actions.onDismiss(id) },
    )
    AlarmButton(
        text = if (at != null) "Snooze $at 2 min" else "Snooze 2 min",
        icon = KairosIcons.Snooze,
        description = if (at != null) "Snooze arrival alarm at $at for 2 minutes" else "Snooze arrival alarm for 2 minutes",
        container = Brand.AlarmTonal,
        content = Brand.AlarmOn,
        minHeight = 72.dp,
        onClick = guard { actions.onSnooze(id) },
    )
}

@Composable
internal fun PinnedActions(
    kind: AlertKind,
    newest: RingingCard?,
    multiple: Boolean,
    fallbackAlarmId: String?,
    unlocked: Boolean,
    guard: (() -> Unit) -> () -> Unit,
    actions: AlarmActions,
) {
    when (kind) {
        AlertKind.ARRIVAL -> ArrivalButtons(newest, multiple, guard, actions, fallbackAlarmId)
        AlertKind.LOCATION_LOST -> AlarmButton(
            text = "I'm awake",
            icon = null,
            description = null,
            container = Brand.Coral,
            content = Brand.OnCoral,
            minHeight = 72.dp,
            onClick = guard(actions.onAck),
        )
        AlertKind.TRIP_INTERRUPTED -> AlarmButton(
            text = if (unlocked) "Open Kairos to resume" else "Unlock to resume",
            icon = null,
            description = null,
            container = Brand.Coral,
            content = Brand.OnCoral,
            minHeight = 72.dp,
            onClick = guard(actions.onResume),
        )
        AlertKind.STALE_TRIP_PROMPT -> {
            AlarmButton(
                text = "End trip",
                icon = null,
                description = null,
                container = Color.Transparent,
                content = Brand.AlarmOn,
                minHeight = 64.dp,
                outlined = true,
                onClick = guard(actions.onEndTrip),
            )
            AlarmButton(
                text = "Keep trip",
                icon = null,
                description = null,
                container = Brand.TealLight,
                content = Brand.Ink,
                minHeight = 72.dp,
                onClick = guard(actions.onAck),
            )
        }
    }
}
