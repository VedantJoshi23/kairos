package io.github.vedantjoshi23.kairos.feature.trip.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmTriggerMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.ArrivalPolicy
import io.github.vedantjoshi23.kairos.feature.trip.domain.ChecklistItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.DistanceFormat
import io.github.vedantjoshi23.kairos.feature.trip.domain.ItemId
import io.github.vedantjoshi23.kairos.feature.trip.domain.PlanRules
import io.github.vedantjoshi23.kairos.feature.trip.domain.Preflight
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopId
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.TonePolicy
import io.github.vedantjoshi23.kairos.feature.trip.domain.ToneRef
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import java.util.UUID

/** One checklist item being edited (FEAT-ERRAND-TRIP §3: 1-80 characters, in user order). */
data class ItemDraft(val id: String, val text: String, val checked: Boolean = false) {
    override fun toString(): String = "ItemDraft(id=$id, checked=$checked)"
}

/**
 * One stop being planned or edited (FEAT-ERRAND-TRIP §3, "Stop fields"): a name (blank means
 * "Stop N"), a note, a checklist and 1-3 alarms. The text is user data: never logged (Law 5).
 */
data class StopDraft(
    val id: String,
    val lat: Double,
    val lon: Double,
    val name: String = "",
    val note: String = "",
    val items: List<ItemDraft> = emptyList(),
    val alarms: List<AlarmDraft> = listOf(AlarmDraft(0, DEFAULT_RADIUS_M)),
) {
    /** The name shown and announced: the user's, or "Stop N". */
    fun displayName(number: Int): String = name.trim().ifBlank { PlanRules.defaultName(number) }

    /** The stop as the engine arms it; [triggerModes] line up with [alarms] (R4, DIV-009). */
    fun toPlan(context: PlanContext, triggerModes: List<AlarmTriggerMode> = emptyList()): StopPlan = StopPlan(
        id = StopId(id),
        name = name,
        position = LatLng(lat, lon),
        alarms = alarms.mapIndexed { i, a ->
            AlarmPlan(
                AlarmId(UUID.randomUUID().toString()),
                a.meters,
                a.content.toContent(context.alarmDefaults.vibration),
                triggerModes.getOrNull(i) ?: AlarmTriggerMode.RADIUS,
            )
        },
        note = note,
        items = items.map { ChecklistItem(ItemId(it.id), it.text, it.checked) },
    )

    override fun toString(): String = "StopDraft(id=$id, alarms=${alarms.size}, items=${items.size})"

    companion object {
        /** An errand stop's first alarm: 500 m, an easy walk (FEAT-ERRAND-TRIP §3 allows 0.2-50 km). */
        const val DEFAULT_RADIUS_M = 500.0

        /** A new stop at a dropped pin, with no name yet. */
        fun at(lat: Double, lon: Double): StopDraft = StopDraft(UUID.randomUUID().toString(), lat, lon)
    }
}

/** R4 for one stop: it is already within these alarms' radii. */
internal data class InsideStop(val index: Int, val name: String, val radiiM: List<Double>, val withinM: Double, val distanceM: Double, val mode: TravelMode)

/**
 * Arming one or more stops (FEAT-ERRAND-TRIP §3): R26 pre-flight over every alarm, then one R4
 * dialog listing every stop already inside one of its radii (the check stays per alarm, per
 * FEAT-ARRIVAL-ALARM; only the asking is merged, DIV-028). "Arm anyway" arms each listed stop's
 * inside alarms as PENDING_ARRIVAL (DIV-009); "Change distance" arms nothing.
 */
@Stable
internal class ArmFlow(private val contextOf: () -> PlanContext) {
    private val context: PlanContext get() = contextOf()

    val gate = PreflightGate()

    /** The stops the dialog is about; empty when it is not showing. */
    var asking by mutableStateOf<List<InsideStop>>(emptyList())
        private set
    private var pending: List<StopDraft> = emptyList()
    private var onArmed: (List<StopPlan>) -> Unit = {}

    fun press(stops: List<StopDraft>, mode: TravelMode, armed: (List<StopPlan>) -> Unit) {
        val radii = stops.flatMap { s -> s.alarms.map { it.meters } }
        if (radii.isEmpty()) return
        val result = Preflight.check(context.preflight(radii.min()).copy(unplayableToneAlarms = unplayable(stops)))
        if (!gate.pass(result)) return
        pending = stops
        onArmed = armed
        val inside = stops.mapIndexedNotNull { i, s ->
            val distance = context.distanceToM(s.lat, s.lon) ?: return@mapIndexedNotNull null
            val within = ArrivalPolicy.radiiAlreadyInside(distance, s.alarms.map { it.meters })
            if (within.isEmpty()) null else InsideStop(i, s.displayName(i + 1), s.alarms.map { it.meters }, within.max(), distance, mode)
        }
        if (inside.isEmpty()) arm(emptyMap()) else asking = inside
    }

    fun armAnyway() {
        val ask = asking
        if (ask.isEmpty()) return
        asking = emptyList()
        arm(ask.associate { it.index to ArrivalPolicy.triggerModesForArmAnyway(it.distanceM, it.radiiM) })
    }

    fun changeDistance() {
        asking = emptyList()
    }

    private fun arm(modes: Map<Int, List<AlarmTriggerMode>>) {
        onArmed(pending.mapIndexed { i, s -> s.toPlan(context, modes[i].orEmpty()) })
    }

    /** R26 with R28: names of alarms whose resolved tone can't be opened now (a warning, never a block). */
    private fun unplayable(stops: List<StopDraft>): List<String> {
        val tones = context.tones ?: return emptyList()
        return stops.flatMap { it.alarms }.filter { d ->
            val tone = TonePolicy.resolve(d.content.tone, null, context.alarmDefaults.tone)
            tone !is ToneRef.Bundled && !tones.canPlay(tone)
        }.map { it.content.displayName(it.meters) }
    }
}

/** What an InsideStop shows: "Stop N" alone for a default name, else "Stop N · name". */
private fun InsideStop.heading(): String =
    "Stop ${index + 1}".let { if (name == PlanRules.defaultName(index + 1)) it else "$it \u00b7 $name" }

/**
 * The dialog body (DIV-028 R3). One stop reads as before; two or more get one line per stop with
 * that stop's own arrival distance, so the single shared value is gone.
 */
internal fun insideDialogText(asks: List<InsideStop>): String {
    val one = asks.singleOrNull()
    if (one != null) {
        val arrival = DistanceFormat.radius(ArrivalPolicy.forRadii(one.mode, one.radiiM))
        return "Change the distance, or arm anyway. It will then ring when you're about $arrival away."
    }
    val lines = asks.joinToString("\n") {
        "${it.heading()}: within ${DistanceFormat.radius(it.withinM)}, rings at about ${DistanceFormat.radius(ArrivalPolicy.forRadii(it.mode, it.radiiM))}"
    }
    return "$lines\n\nChange the distance, or arm anyway. Each stop will then ring at the distance shown."
}

/** The one R4 dialog (FEAT-ARRIVAL-ALARM §3; UX-BRIEF §3.5 copy, with each stop's name). */
@Composable
internal fun InsideDialog(flow: ArmFlow) {
    val asks = flow.asking
    val first = asks.maxByOrNull { it.withinM } ?: return
    AlertDialog(
        onDismissRequest = { flow.changeDistance() },
        title = {
            val title = when (asks.size) {
                1 -> "You're already within ${DistanceFormat.radius(first.withinM)} of ${first.name}"
                else -> "You're already within range of ${asks.size} stops"
            }
            Text(title)
        },
        text = { Text(insideDialogText(asks)) },
        confirmButton = { TextButton(onClick = { flow.armAnyway() }) { Text("Arm anyway") } },
        dismissButton = { TextButton(onClick = { flow.changeDistance() }) { Text("Change distance") } },
    )
}
