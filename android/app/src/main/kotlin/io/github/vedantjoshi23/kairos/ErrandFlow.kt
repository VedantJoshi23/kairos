package io.github.vedantjoshi23.kairos

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.map.platform.Overlay
import io.github.vedantjoshi23.kairos.feature.map.ui.SheetCover
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutingApi
import io.github.vedantjoshi23.kairos.feature.trip.domain.ChecklistItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.ItemId
import io.github.vedantjoshi23.kairos.feature.trip.domain.PlanRules
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopDetails
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopRules
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.ErrandIntents
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import io.github.vedantjoshi23.kairos.feature.trip.ui.AddStopHereDialog
import io.github.vedantjoshi23.kairos.feature.trip.ui.AddStopSheet
import io.github.vedantjoshi23.kairos.feature.trip.ui.AlarmDraft
import io.github.vedantjoshi23.kairos.feature.trip.ui.ItemDraft
import io.github.vedantjoshi23.kairos.feature.trip.ui.PathView
import io.github.vedantjoshi23.kairos.feature.trip.ui.PlanContext
import io.github.vedantjoshi23.kairos.feature.trip.ui.PlanSheet
import io.github.vedantjoshi23.kairos.feature.trip.ui.StopDraft
import io.github.vedantjoshi23.kairos.feature.trip.ui.StopEditor
import io.github.vedantjoshi23.kairos.feature.trip.ui.TripStopView
import io.github.vedantjoshi23.kairos.feature.trip.ui.TripStopsSheet
import kotlinx.coroutines.launch

/** Which errand sheet is open (FEAT-ERRAND-TRIP §3; slice E3). */
sealed interface ErrandSheet {
    /** The plan's stop list. */
    data object Plan : ErrandSheet

    /** A planned stop in the editor; [index] null is a new stop from a dropped pin. */
    data class EditPlanStop(val index: Int?, val draft: StopDraft) : ErrandSheet

    /** The running trip's stops. */
    data object TripStops : ErrandSheet

    /** A running trip's stop: name, note and checklist (its alarms are shown, not edited). */
    data class EditTripStop(val stopId: String) : ErrandSheet

    /** A stop added during the trip, after "Add stop here?". */
    data class AddTripStop(val draft: StopDraft) : ErrandSheet

    /** "Edit alarms" on the running trip (UX-15): distances changed, alarms added or removed. */
    data object EditAlarms : ErrandSheet
}

/**
 * The errand planning state in the composition root: the stops planned so far (not armed, so
 * nothing rings yet), the open sheet, and a pending "Add stop here?" during a trip.
 */
@Stable
class ErrandUiState {
    val plan = mutableStateListOf<StopDraft>()
    var sheet by mutableStateOf<ErrandSheet?>(null)
    var addHere by mutableStateOf<LatLng?>(null)

    /** A searched place picked during a trip, on its place card (slice S1). */
    var tripPlace by mutableStateOf<PickedPlace?>(null)

    /** A stop sent to the running trip and not yet seen in its status (Law 1; [StopAddCheck]). */
    var awaitingStop by mutableStateOf<AwaitedStop?>(null)

    /** The request id of an alarm save sent to the running trip and not yet answered in its status (Law 1; [AlarmEditCheck]). */
    var awaitingAlarms by mutableStateOf<String?>(null)

    /** Why the last alarm edit did not reach the trip, shown until the user closes it. */
    var alarmsFailure by mutableStateOf<String?>(null)

    /** Why the last stop sent to the trip did not arrive there, shown until the user closes it. */
    var addFailure by mutableStateOf<String?>(null)

    /** The suggested order the user last applied, by stop id; its label shows while the order still matches. */
    var applied by mutableStateOf<AppliedOrder?>(null)

    /** The label of the applied suggestion, if [ids] (the stops still to visit, in order) are still in it. */
    fun orderLabel(ids: List<String>): String? = applied?.takeIf { it.ids == ids }?.label

    /** "Suggest order" in the plan: the stops in [order] (indexes into the plan as it was asked about). */
    fun applyPlanOrder(order: List<Int>, label: String) {
        val stops = plan.toList()
        if (order.sorted() != stops.indices.toList()) return // the plan changed meanwhile: keep the user's order
        plan.clear()
        plan.addAll(order.map { stops[it] })
        applied = AppliedOrder(plan.map { it.id }, label)
    }

    /** "Add stop" on a dropped pin: the stop editor for a new stop at it, named after a searched place. */
    fun addPin(p: LatLng, name: String = "") {
        sheet = ErrandSheet.EditPlanStop(null, StopDraft.at(p.lat, p.lon).copy(name = TripPlaceText.stopName(name)))
    }

    /** "Add as stop" on the trip's place card (slice S1): the new-stop editor at the place, named after it. */
    fun addTripPlace() {
        val place = tripPlace ?: return
        tripPlace = null
        sheet = ErrandSheet.AddTripStop(StopDraft.at(place.position.lat, place.position.lon).copy(name = TripPlaceText.stopName(place.name)))
    }

    fun save(index: Int?, draft: StopDraft) {
        if (index == null) {
            plan.add(draft)
        } else if (index in plan.indices) {
            plan[index] = draft
        }
        sheet = ErrandSheet.Plan
    }

    fun move(from: Int, to: Int) {
        val moved = PlanRules.moved(plan.toList(), from, to)
        plan.clear()
        plan.addAll(moved)
    }

    fun clear() {
        plan.clear()
        sheet = null
        applied = null
    }
}

/** A stop on the errand path: its id, the name the sheets show, and its position. */
data class PathStop(val id: String, val name: String, val position: LatLng)

/** A suggested order as applied: the stop ids in it and its label ("Straight-line order (offline)"). */
data class AppliedOrder(val ids: List<String>, val label: String)

/** The running errand's stops for the trip card and the stop list; distances are straight-line from [me] (Law 2). */
fun tripStopViews(t: TripService.Companion.Status, me: LatLng?): List<TripStopView> = t.stops.map { s ->
    TripStopView(
        id = s.id,
        name = s.name,
        state = s.state,
        note = s.note,
        items = s.items,
        distanceM = me?.let { Geo.distanceMeters(it, LatLng(s.lat, s.lon)) },
        armedRadiiM = s.armedRadiiM,
        prompt = s.prompt,
        isNext = s.id == t.nextStopId,
    )
}

/** Numbered stop markers in the visit order (FEAT-ERRAND-TRIP §3; STD-ACCESSIBILITY rule 3: shape and label). */
fun planOverlays(plan: List<StopDraft>): List<Overlay> = plan.mapIndexed { i, s ->
    Overlay("plan-" + s.id, Overlay.Kind.DESTINATION, s.lat, s.lon, "${i + 1} · ${s.displayName(i + 1)}")
}

fun tripOverlays(t: TripService.Companion.Status): List<Overlay> = t.stops.mapIndexed { i, s ->
    val done = if (s.state == StopState.DONE) " (done)" else ""
    Overlay("stop-" + s.id, Overlay.Kind.DESTINATION, s.lat, s.lon, "${i + 1} · ${s.name}$done")
}

/**
 * Everything drawn on the map: "You", then the running trip's stops (or its one destination) and
 * a place picked during it (slice S1), or, with no trip, the plan's numbered stops and the pin.
 */
fun mapOverlays(
    me: LatLng?,
    running: TripService.Companion.Status?,
    errand: ErrandUiState,
    pin: PickedPlace?,
    /** The accuracy halo and the alarm circles ([MapCircles.all]; P1-10, UX-19), drawn under everything else. */
    circles: List<Overlay> = emptyList(),
): List<Overlay> = buildList {
    addAll(circles)
    me?.let { add(Overlay("me", Overlay.Kind.ME, it.lat, it.lon, "You")) }
    when {
        running == null -> {
            addAll(planOverlays(errand.plan))
            pin?.let { add(Overlay("destination", Overlay.Kind.DESTINATION, it.position.lat, it.position.lon, it.name)) }
        }
        running.errand -> addAll(tripOverlays(running))
        else -> add(Overlay("destination", Overlay.Kind.DESTINATION, running.lat, running.lon, running.label))
    }
    if (running != null) addAll(pickedPlaceOverlay(errand.tripPlace))
}

/** Sends a stop edit to the running trip; a failure is recorded, never a crash (the trip runs on). */
internal fun sendToTrip(ctx: Context, intent: Intent) {
    runCatching { ctx.startService(intent) }.onFailure { CrashGuard.record(ctx, "errandEdit", it) }
}

/** The stop editor's [AwaitedStop] for [stop]: its id, the name it will show, and its alarms. */
private fun awaited(stop: StopPlan, number: Int): AwaitedStop = AwaitedStop(stop.id.value, StopRules.name(stop.name, number), stop.alarms.size)

/**
 * The errand sheets (FEAT-ERRAND-TRIP §3): the plan, the stop editor, and during a trip the
 * stop list, a stop's editor and a new stop. The plan and the stop editors open half-height,
 * with the map and its credit in view, and expand to full height, like the arm form (UX-BRIEF
 * §3.5; DIV-029); the trip's stop list stays full height. [trip] is the running trip, if any.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ErrandSheets(
    state: ErrandUiState,
    trip: TripService.Companion.Status?,
    me: LatLng?,
    context: PlanContext,
    commuteMode: TravelMode?,
    onModeChange: (TravelMode) -> Unit,
    onStartPlan: (TravelMode, List<StopPlan>) -> Unit,
    onFix: (PreflightItem) -> Unit,
    sheetBars: @Composable (overMap: Boolean) -> Unit,
    routing: RoutingApi,
    path: PathView?,
    cover: SheetCover,
) {
    StopAddCheck(state)
    AlarmEditCheck(state)
    // A place picked during a trip belongs to that trip: it goes when the trip ends.
    if (trip == null && state.tripPlace != null) LaunchedEffect(Unit) { state.tripPlace = null }
    state.addHere?.let { at ->
        AddStopHereDialog(
            canAdd = trip != null && PlanRules.canAddStop(trip.stops.size),
            onAdd = {
                state.addHere = null
                state.sheet = ErrandSheet.AddTripStop(StopDraft.at(at.lat, at.lon))
            },
            onDismiss = { state.addHere = null },
        )
    }
    val sheet = state.sheet ?: return
    // A trip sheet needs a running trip and a plan sheet needs none: a trip that ends, or one
    // that starts, closes the other kind.
    val forTrip = sheet is ErrandSheet.TripStops || sheet is ErrandSheet.EditTripStop || sheet is ErrandSheet.AddTripStop || sheet is ErrandSheet.EditAlarms
    if (forTrip != (trip != null)) {
        LaunchedEffect(sheet) { state.sheet = null }
        return
    }
    // The forms that draw alarm circles sit at half height over a clear map (UX-19); the lists keep full height.
    val showsCircles = sheet.showsCircles()
    val expansion = rememberFormSheetExpansion()
    // The plan opens half-height with the map above it and expands on a drag up (bug-bash item 12); the forms are
    // already half-height on their own, and the trip lists keep full height.
    ModalBottomSheet(
        onDismissRequest = { state.sheet = null },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = sheet !is ErrandSheet.Plan),
        scrimColor = if (showsCircles) Color.Transparent else BottomSheetDefaults.ScrimColor,
        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(top = 24.dp),
        sheetMaxWidth = sheetMaxWidth(),
        dragHandle = { SheetHandle(cover, expansion.takeIf { showsCircles }) },
    ) {
        sheetBars(showsCircles)
        val body: @Composable () -> Unit = {
            if (trip == null) {
                PlanSheets(sheet, state, context, commuteMode, onModeChange, onStartPlan, onFix, PathInput(routing, me, path))
            } else {
                TripSheets(sheet, state, trip, me, context, onFix, PathInput(routing, me, path))
            }
        }
        if (showsCircles) FormSheetBody(expansion, body) else body()
    }
}

/** What the sheets need for "Suggest order" and the path panel. */
private class PathInput(val routing: RoutingApi, val me: LatLng?, val path: PathView?)

@Composable
private fun PlanSheets(
    sheet: ErrandSheet,
    state: ErrandUiState,
    context: PlanContext,
    commuteMode: TravelMode?,
    onModeChange: (TravelMode) -> Unit,
    onStartPlan: (TravelMode, List<StopPlan>) -> Unit,
    onFix: (PreflightItem) -> Unit,
    order: PathInput,
) {
    val scope = rememberCoroutineScope()
    when (sheet) {
        is ErrandSheet.EditPlanStop -> StopEditor(
            number = sheet.index?.let { it + 1 } ?: (state.plan.size + 1),
            initial = sheet.draft,
            context = context,
            saveLabel = "Save stop",
            onSave = { state.save(sheet.index, it) },
            onCancel = { state.sheet = if (state.plan.isEmpty()) null else ErrandSheet.Plan },
        )
        else -> PlanSheet(
            stops = state.plan,
            context = context,
            initialMode = commuteMode,
            onModeChange = onModeChange,
            onEdit = { i -> state.plan.getOrNull(i)?.let { state.sheet = ErrandSheet.EditPlanStop(i, it) } },
            onMove = { from, to -> state.move(from, to) },
            onRemove = { i ->
                if (i in state.plan.indices) state.plan.removeAt(i)
                if (state.plan.isEmpty()) state.sheet = null
            },
            onAddStop = { state.sheet = null },
            onStart = onStartPlan,
            onFix = onFix,
            onBack = { state.sheet = null },
            path = order.path,
            orderLabel = state.orderLabel(state.plan.map { it.id }),
            onSuggestOrder = {
                scope.launch { suggestPlanOrder(state, order.routing, order.me, (commuteMode ?: TravelMode.WALK).routeMode()) }
            },
        )
    }
}

@Composable
private fun TripSheets(
    sheet: ErrandSheet,
    state: ErrandUiState,
    trip: TripService.Companion.Status,
    me: LatLng?,
    context: PlanContext,
    onFix: (PreflightItem) -> Unit,
    order: PathInput,
) {
    val ctx = LocalContext.current
    when (sheet) {
        is ErrandSheet.AddTripStop -> AddStopSheet(
            number = trip.stops.size + 1,
            initial = sheet.draft,
            context = context,
            mode = trip.mode,
            onAdd = { stop ->
                state.awaitingStop = awaited(stop, trip.stops.size + 1)
                sendToTrip(ctx, ErrandIntents.addStop(ctx, stop))
                state.sheet = ErrandSheet.TripStops
            },
            onFix = onFix,
            onCancel = { state.sheet = null },
        )
        is ErrandSheet.EditAlarms -> EditAlarmsHost(state, trip, context, onFix)
        is ErrandSheet.EditTripStop -> {
            val i = trip.stops.indexOfFirst { it.id == sheet.stopId }
            val s = trip.stops.getOrNull(i)
            if (s == null) {
                // The stop was removed meanwhile: back to the list.
                LaunchedEffect(sheet) { state.sheet = ErrandSheet.TripStops }
            } else {
                StopEditor(
                    number = i + 1,
                    initial = StopDraft(
                        s.id,
                        s.lat,
                        s.lon,
                        s.name,
                        s.note.orEmpty(),
                        s.items.map { ItemDraft(it.id.value, it.text, it.checked) },
                        s.armedRadiiM.mapIndexed { n, r -> AlarmDraft(n, r) },
                    ),
                    context = context,
                    saveLabel = "Save stop",
                    alarmsEditable = false,
                    onSave = { d ->
                        val items = d.items.map { ChecklistItem(ItemId(it.id), it.text, it.checked) }
                        sendToTrip(ctx, ErrandIntents.editStop(ctx, s.id, StopDetails(d.name, d.note, items)))
                        state.sheet = ErrandSheet.TripStops
                    },
                    onCancel = { state.sheet = ErrandSheet.TripStops },
                )
            }
        }
        else -> TripStopList(state, trip, me, order)
    }
}

/** The running trip's stop list, with "Suggest order" and the path still to go (slice E5). */
@Composable
private fun TripStopList(state: ErrandUiState, trip: TripService.Companion.Status, me: LatLng?, order: PathInput) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    TripStopsSheet(
        stops = tripStopViews(trip, me),
        onTick = { stop, item, checked -> sendToTrip(ctx, ErrandIntents.tick(ctx, stop, item, checked)) },
        onMove = { from, to -> sendToTrip(ctx, ErrandIntents.reorder(ctx, PlanRules.moved(trip.stops.map { it.id }, from, to))) },
        onEdit = { id -> state.sheet = ErrandSheet.EditTripStop(id) },
        onDone = { id -> sendToTrip(ctx, ErrandIntents.stopDone(ctx, id)) },
        onRemove = { id -> sendToTrip(ctx, ErrandIntents.removeStop(ctx, id)) },
        onBack = { state.sheet = null },
        path = order.path,
        orderLabel = state.orderLabel(tripPathStops(trip).map { it.id }),
        onSuggestOrder = {
            scope.launch {
                suggestTripOrder(trip, order.routing, order.me)?.let { (ids, applied) ->
                    sendToTrip(ctx, ErrandIntents.reorder(ctx, ids))
                    state.applied = applied
                }
            }
        },
    )
}
