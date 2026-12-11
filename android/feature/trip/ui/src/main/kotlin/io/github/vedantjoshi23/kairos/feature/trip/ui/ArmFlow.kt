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
 * Arming one or more stops (FEAT-ERRAND-TRIP §3): R26 pre-flight over every alarm, then the R4
 * dialog for each stop already inside one of its radii, one stop at a time. "Arm anyway" arms
 * that stop's inside alarms as PENDING_ARRIVAL (DIV-009); "Change distance" arms nothing.
 */
@Stable
internal class ArmFlow(private val contextOf: () -> PlanContext) {
    private val context: PlanContext get() = contextOf()

    val gate = PreflightGate()
    var asking by mutableStateOf<InsideStop?>(null)
        private set
    private var queue: List<InsideStop> = emptyList()
    private var modes = mutableMapOf<Int, List<AlarmTriggerMode>>()
    private var pending: List<StopDraft> = emptyList()
    private var onArmed: (List<StopPlan>) -> Unit = {}

    fun press(stops: List<StopDraft>, mode: TravelMode, armed: (List<StopPlan>) -> Unit) {
        val radii = stops.flatMap { s -> s.alarms.map { it.meters } }
        if (radii.isEmpty()) return
        val result = Preflight.check(context.preflight(radii.min()).copy(unplayableToneAlarms = unplayable(stops)))
        if (!gate.pass(result)) return
        pending = stops
        onArmed = armed
        modes = mutableMapOf()
        queue = stops.mapIndexedNotNull { i, s ->
            val distance = context.distanceToM(s.lat, s.lon) ?: return@mapIndexedNotNull null
            val inside = ArrivalPolicy.radiiAlreadyInside(distance, s.alarms.map { it.meters })
            if (inside.isEmpty()) null else InsideStop(i, s.displayName(i + 1), s.alarms.map { it.meters }, inside.max(), distance, mode)
        }
        next()
    }

    fun armAnyway() {
        val ask = asking ?: return
        modes[ask.index] = ArrivalPolicy.triggerModesForArmAnyway(ask.distanceM, ask.radiiM)
        next()
    }

    fun changeDistance() {
        asking = null
        queue = emptyList()
    }

    private fun next() {
        asking = queue.firstOrNull()
        queue = queue.drop(1)
        if (asking == null) onArmed(pending.mapIndexed { i, s -> s.toPlan(context, modes[i].orEmpty()) })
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

/** The R4 dialog for one stop (FEAT-ARRIVAL-ALARM §3; UX-BRIEF §3.5 copy, with the stop's name). */
@Composable
internal fun InsideDialog(flow: ArmFlow) {
    val ask = flow.asking ?: return
    AlertDialog(
        onDismissRequest = { flow.changeDistance() },
        title = { Text("You're already within ${DistanceFormat.radius(ask.withinM)} of ${ask.name}") },
        text = {
            Text(
                "Change the distance, or arm anyway. It will then ring when you're about " +
                    "${DistanceFormat.radius(ArrivalPolicy.forRadii(ask.mode, ask.radiiM))} away.",
            )
        },
        confirmButton = { TextButton(onClick = { flow.armAnyway() }) { Text("Arm anyway") } },
        dismissButton = { TextButton(onClick = { flow.changeDistance() }) { Text("Change distance") } },
    )
}
