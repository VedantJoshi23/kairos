package io.github.vedantjoshi23.kairos.feature.trip.domain

import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.TripId

/**
 * One trip session holding every armed alarm of every stop (R2; ADR-0011 point 3). Pure
 * state machine: callers feed fixes, ticks and user actions; it returns the effects to
 * perform. Times are monotonic elapsed milliseconds.
 *
 * Law 2 is read per stop (ADR-0011, R27). Every alarm fires on the straight-line distance to
 * its own stop, and every armed alarm of every live stop is evaluated on every fix. The
 * user's order of visit ([stops]) is a display aid: evaluation walks the stops in the order
 * they joined the trip, so reordering never changes what fires, or when (Invariant 14).
 * Alarms that fire together each raise their own alert; none merges or delays another
 * (Invariant 15). A one-stop trip is the single-destination trip of FEAT-ARRIVAL-ALARM,
 * effect for effect (ADR-0011 point 6).
 *
 * The mode may change mid-trip (R29; DOM-TRIP Invariant 18), and a change only ever makes
 * safety behaviour earlier: each stop keeps its own R17 default, only ever raised, and R3
 * uses [r3SpeedCapMps], the highest speed cap of any mode used in the trip.
 *
 * An alarm armed through R4's "Arm anyway" starts [AlarmTriggerMode.PENDING_ARRIVAL], and the
 * first fix resolves it: a qualifying fix confirms it as ARRIVAL, any other fix makes it RADIUS
 * on that fix (so it rings there if inside). With no fix, 120 s or a restart makes it RADIUS. A confirmed ARRIVAL
 * alarm fires at its stop's current R17 arrival distance, recomputed on every fix, so a raise by
 * a mode change applies on the next fix (K1), and a fix clearly outside its radius makes it a
 * radius alarm for good ([TriggerPolicy]; DIV-009 option (a) and the stale-fix ruling).
 * [clock] is the host's elapsed realtime, for the confirming fix's age.
 */
class TripSession private constructor(
    val tripId: TripId,
    initialMode: TravelMode,
    initialStops: List<Stop>,
    startedElapsedMs: Long,
    storedR3SpeedCapMps: Double?,
    private val clock: ElapsedClock?,
) {
    /** The trip's current mode (R22); [changeTripMode] changes it. TripState carries it, so no event does. */
    var mode: TravelMode = initialMode
        private set

    /** R3's speed cap: the highest of every mode used in the trip, never lowered (Invariant 18). */
    var r3SpeedCapMps: Double = maxOf(storedR3SpeedCapMps ?: initialMode.maxSpeedMps, initialMode.maxSpeedMps)
        private set

    /** Evaluation order: the order the stops joined the trip. Never the visit order. */
    private val byId = LinkedHashMap<StopId, Stop>().apply {
        initialStops.forEach { put(it.id, it.copy(arrivalDefaultM = it.arrivalDefaultM ?: initialMode.arrivalDefaultM)) }
    }

    /** The user's order of visit: live stops first, then removed ones. */
    private var order: List<StopId> = initialStops.filter { it.isLive }.map { it.id } + initialStops.filter { !it.isLive }.map { it.id }

    var ended: Boolean = false
        private set
    var lastFix: Fix? = null
        private set
    var lastProgressElapsedMs: Long = startedElapsedMs
        private set

    /** When each alarm last rang, as a raise count, so the alarm screen lists the newest first. */
    private val raisedSeq = HashMap<AlarmId, Long>()
    private var raises = 0L

    private val startedElapsedMs = startedElapsedMs
    private val lastDistanceM = HashMap<StopId, Double>()
    private val progressDistanceM = HashMap<StopId, Double>()
    private val arrivalReported = initialStops.filter { it.state == StopState.ARRIVED || it.state == StopState.DONE }.map { it.id }.toHashSet()

    /** When each pending R4 alarm was armed, for its 120 s timeout. */
    private val pendingSince = HashMap<AlarmId, Long>().apply {
        initialStops.flatMap { it.alarms }.filter { it.triggerMode == AlarmTriggerMode.PENDING_ARRIVAL }.forEach { put(it.id, startedElapsedMs) }
    }
    private var locationLostAlerted = false
    private var staleAlerted = false

    /** Every stop in the user's order of visit, removed stops last. */
    val stops: List<Stop> get() = order.map { byId.getValue(it) }

    /** Every alarm of every stop, in evaluation order. */
    val alarms: List<Alarm> get() = byId.values.flatMap { it.alarms }

    val hasActiveAlarm: Boolean get() = alarms.any { it.state.isActive }

    /** The trip holds, or held, more than one stop, so R27's per-stop reading of R24 applies. */
    val isErrand: Boolean get() = byId.size > 1

    /** The first stop in the visit order that is not done or removed; else the first stop. */
    val nextStop: Stop get() = stops.firstOrNull { it.state == StopState.PENDING || it.state == StopState.ARRIVED } ?: stops.first()

    /** The single-destination view of the trip: the next stop (FEAT-ARRIVAL-ALARM callers). */
    val destination: Destination get() = nextStop.let { Destination(it.position, it.name) }

    /** R1: the straight-line distance to the next stop at the last fix. */
    val lastKnownDistanceM: Double? get() = lastDistanceM[nextStop.id]

    /** R17 for the next stop. */
    val arrivalDistanceM: Double get() = arrivalDistanceM(nextStop.id)

    fun stop(stopId: StopId): Stop? = byId[stopId]

    /**
     * R17 per stop (R27): min(the stop's default; the smallest active radius at that stop). The
     * stop's default is the mode's at arming, raised by any later mode change (R29).
     */
    fun arrivalDistanceM(stopId: StopId): Double =
        byId[stopId]?.let { ArrivalPolicy.arrivalDistanceM(defaultOf(it), it.alarms) } ?: mode.arrivalDefaultM

    private fun defaultOf(stop: Stop): Double = stop.arrivalDefaultM ?: mode.arrivalDefaultM

    /** The straight-line distance to [stopId] at the last fix, if it has had one. */
    fun distanceToM(stopId: StopId): Double? = lastDistanceM[stopId]

    companion object {
        const val SNOOZE_MS = 2 * 60_000L // DOM-TRIP Invariant 12: fixed, not user-extendable in the MVP
        const val LOCATION_LOSS_GRACE_MS = 90_000L
        const val STALE_AFTER_MS = 3 * 60 * 60_000L // R24
        const val PROGRESS_EPSILON_M = 100.0

        /** The stop a single-destination trip is stored as; the v2→v3 migration uses the same id. */
        fun singleStopId(tripId: TripId): StopId = StopId("stop-" + tripId.value)

        /** The one-stop shorthand (FEAT-ERRAND-TRIP §4): `arm(destination, mode, alarms)`. */
        fun start(
            tripId: TripId,
            destination: Destination,
            mode: TravelMode,
            alarms: List<Pair<AlarmId, Double>>,
            nowElapsedMs: Long,
            contents: Map<AlarmId, AlarmContent> = emptyMap(),
            triggerModes: Map<AlarmId, AlarmTriggerMode> = emptyMap(),
            clock: ElapsedClock? = null,
        ): Pair<TripSession, List<TripEffect>> {
            require(alarms.isNotEmpty()) { "a trip needs at least one alarm" }
            require(alarms.all { RadiusPolicy.isValid(it.second) }) { "radius out of range" }
            require(alarms.map { it.first }.toSet().size == alarms.size) { "duplicate alarm id" }
            val armed = alarms.map { (id, radius) ->
                Alarm(id, radius, content = contents[id] ?: AlarmContent(), triggerMode = triggerModes[id] ?: AlarmTriggerMode.RADIUS)
            }
            val stop = Stop(singleStopId(tripId), destination.label, destination.position, armed)
            val session = TripSession(tripId, mode, listOf(stop), nowElapsedMs, null, clock)
            return session to listOf(TripEffect.Publish(TripEvent.TripStarted(tripId)))
        }

        /**
         * Arms a plan of 1–10 stops, each with 1–3 alarms (FEAT-ERRAND-TRIP §4 `arm(plan)`).
         * Every alarm of every stop is armed at once (ADR-0011 point 2). The caller has run
         * pre-flight and the R4 dialog per alarm.
         */
        fun start(
            tripId: TripId,
            mode: TravelMode,
            plan: List<StopPlan>,
            nowElapsedMs: Long,
            clock: ElapsedClock? = null,
        ): Pair<TripSession, List<TripEffect>> {
            require(plan.size in 1..StopRules.MAX_STOPS) { "a trip holds 1 to ${StopRules.MAX_STOPS} stops" }
            require(plan.map { it.id }.toSet().size == plan.size) { "duplicate stop id" }
            val stops = plan.mapIndexed { i, p -> armStop(p, i + 1) }
            val ids = stops.flatMap { s -> s.alarms.map { it.id } }
            require(ids.toSet().size == ids.size) { "duplicate alarm id" }
            val session = TripSession(tripId, mode, stops, nowElapsedMs, null, clock)
            return session to listOf(TripEffect.Publish(TripEvent.TripStarted(tripId)))
        }

        private fun armStop(p: StopPlan, position: Int): Stop {
            require(p.alarms.size in StopRules.MIN_ALARMS..StopRules.MAX_ALARMS) { "a stop has 1 to ${StopRules.MAX_ALARMS} alarms" }
            require(p.alarms.all { RadiusPolicy.isValid(it.radiusM) }) { "radius out of range" }
            return Stop(
                id = p.id,
                name = StopRules.name(p.name, position),
                position = p.position,
                alarms = p.alarms.map { Alarm(it.id, it.radiusM, content = it.content, triggerMode = it.triggerMode) },
                note = StopRules.note(p.note),
                items = StopRules.items(p.items),
            )
        }

        /** The one-stop shorthand of [restore]: a single-destination trip as it was stored before E2. */
        fun restore(
            tripId: TripId,
            destination: Destination,
            mode: TravelMode,
            alarms: List<Alarm>,
            nowElapsedMs: Long,
            clock: ElapsedClock? = null,
        ): Pair<TripSession, List<TripEffect>> =
            restore(tripId, mode, listOf(Stop(singleStopId(tripId), destination.label, destination.position, alarms)), nowElapsedMs, clock = clock)

        /**
         * Resumes a persisted trip after an interruption (R25). Only a foreground user
         * action may call this; there is no automatic restart (R5). Snoozes are reset to
         * fired, because elapsed time from an earlier boot is meaningless. [stops] are in
         * the user's order of visit; their items and ticks come back as they were, with
         * their arrival defaults. [r3SpeedCapMps] is the stored cap (R29); it is never
         * lower than [mode]'s. A pending R4 alarm comes back as RADIUS: its arming fix is from
         * before the interruption, so it can no longer be confirmed. A confirmed ARRIVAL alarm
         * stays ARRIVAL.
         */
        fun restore(
            tripId: TripId,
            mode: TravelMode,
            stops: List<Stop>,
            nowElapsedMs: Long,
            r3SpeedCapMps: Double? = null,
            clock: ElapsedClock? = null,
        ): Pair<TripSession, List<TripEffect>> {
            require(stops.any { it.isLive && it.hasActiveAlarm }) { "nothing to resume" }
            val normalised = stops.map { stop ->
                stop.copy(
                    alarms = stop.alarms.map {
                        val alarm = if (it.triggerMode == AlarmTriggerMode.PENDING_ARRIVAL) it.copy(triggerMode = AlarmTriggerMode.RADIUS) else it
                        if (alarm.state == AlarmState.SNOOZED) alarm.copy(state = AlarmState.FIRED, snoozeUntilElapsedMs = null) else alarm
                    },
                )
            }
            val session = TripSession(tripId, mode, normalised, nowElapsedMs, r3SpeedCapMps, clock)
            val reRing = normalised.flatMap { stop ->
                stop.alarms.filter { it.state == AlarmState.FIRED }.map { TripEffect.Raise(session.arrivalAlert(stop, it)) }
            }
            return session to (listOf<TripEffect>(TripEffect.Publish(TripEvent.TripResumed(tripId))) + reRing)
        }
    }

    /** R1 per stop: the straight-line distance to each alarm's own stop, never the route. */
    fun onFix(fix: Fix): List<TripEffect> {
        if (ended) return emptyList()
        val effects = mutableListOf<TripEffect>()
        lastFix = fix
        // A real fix ends the loss episode; the user still dismisses the alert itself.
        locationLostAlerted = false
        var progressed = false
        var stateChanged = false
        val nowElapsedMs = clock?.nowMs()
        for (stop in byId.values.toList()) {
            if (!stop.isLive) continue
            val distance = Geo.distanceMeters(fix.position, stop.position)
            lastDistanceM[stop.id] = distance
            if (stop.hasActiveAlarm) {
                // R24, per stop (R27): at least 100 m closer to any stop with an active alarm.
                val previous = progressDistanceM[stop.id]
                if (previous == null || previous - distance >= PROGRESS_EPSILON_M) {
                    progressDistanceM[stop.id] = distance
                    progressed = true
                }
            }
            var fired = false
            // R17 at this fix, from the stop's current default: firing changes no alarm's activeness.
            val arrivalM = ArrivalPolicy.arrivalDistanceM(defaultOf(stop), stop.alarms)
            val alarms = stop.alarms.map { alarm ->
                // R4: a pending alarm is resolved by this fix (confirmed or RADIUS), and its new
                // mode applies from this fix; then, clearly outside the radius, an ARRIVAL alarm
                // becomes a radius alarm for good.
                val current = if (alarm.state == AlarmState.ARMED) settle(alarm, fix, distance, nowElapsedMs) else alarm
                if (current.state == AlarmState.ARMED && distance <= TriggerPolicy.triggerDistanceM(current, arrivalM)) {
                    effects += TripEffect.Publish(TripEvent.AlarmFired(tripId, current.id).at(stop.id))
                    effects += TripEffect.Raise(arrivalAlert(stop, current))
                    fired = true
                    current.copy(state = AlarmState.FIRED, firedAtElapsedMs = fix.elapsedMs)
                } else {
                    current
                }
            }
            // Arrival never ends a session with an active alarm (R2, R17); it is reported once per stop.
            val reached = stop.id !in arrivalReported && distance <= arrivalM
            if (reached) {
                arrivalReported += stop.id
                effects += TripEffect.Publish(TripEvent.ArrivalReached(tripId).at(stop.id))
            }
            var updated = stop.copy(alarms = alarms)
            if ((fired || reached) && updated.state == StopState.PENDING) {
                updated = updated.copy(state = StopState.ARRIVED, arrivedAtElapsedMs = fix.elapsedMs)
                stateChanged = true
            }
            byId[stop.id] = updated
        }
        if (progressed || (stateChanged && isErrand)) {
            lastProgressElapsedMs = fix.elapsedMs
            staleAlerted = false
        }
        return effects
    }

    /** The R4 trigger-mode transitions of an armed alarm at one fix. */
    private fun settle(alarm: Alarm, fix: Fix, distance: Double, nowElapsedMs: Long?): Alarm {
        var mode = alarm.triggerMode
        if (mode == AlarmTriggerMode.PENDING_ARRIVAL) {
            mode = TriggerPolicy.resolvePending(alarm, fix, distance, nowElapsedMs, pendingSinceOf(alarm.id))
            pendingSince.remove(alarm.id)
        }
        if (mode == AlarmTriggerMode.ARRIVAL && TriggerPolicy.revertsToRadius(alarm.copy(triggerMode = mode), distance)) {
            mode = AlarmTriggerMode.RADIUS
        }
        return if (mode == alarm.triggerMode) alarm else alarm.copy(triggerMode = mode)
    }

    private fun pendingSinceOf(alarmId: AlarmId): Long = pendingSince[alarmId] ?: startedElapsedMs

    /** Records when a newly armed alarm became pending, for its 120 s timeout. */
    private fun notePending(alarm: Alarm, nowElapsedMs: Long?) {
        if (alarm.triggerMode == AlarmTriggerMode.PENDING_ARRIVAL) {
            pendingSince[alarm.id] = nowElapsedMs ?: clock?.nowMs() ?: lastFix?.elapsedMs ?: startedElapsedMs
        }
    }

    /** Called periodically by the trip service: snooze expiry, location loss (R3), stale trip (R24). */
    fun onTick(nowElapsedMs: Long): List<TripEffect> {
        if (ended) return emptyList()
        val effects = mutableListOf<TripEffect>()

        for (stop in byId.values.toList()) {
            val alarms = stop.alarms.map { pending ->
                // R4: unconfirmed for 120 s, a pending alarm becomes RADIUS and rings on the next fix inside.
                val alarm = if (pending.triggerMode == AlarmTriggerMode.PENDING_ARRIVAL &&
                    TriggerPolicy.timedOut(pendingSinceOf(pending.id), nowElapsedMs)
                ) {
                    pendingSince.remove(pending.id)
                    pending.copy(triggerMode = AlarmTriggerMode.RADIUS)
                } else {
                    pending
                }
                val until = alarm.snoozeUntilElapsedMs
                if (alarm.state == AlarmState.SNOOZED && until != null && nowElapsedMs >= until) {
                    // Re-ring the same alert regardless of distance (Invariant 12).
                    effects += TripEffect.Publish(TripEvent.AlarmFired(tripId, alarm.id).at(stop.id))
                    effects += TripEffect.Raise(arrivalAlert(stop, alarm))
                    alarm.copy(state = AlarmState.FIRED, snoozeUntilElapsedMs = null)
                } else {
                    alarm
                }
            }
            byId[stop.id] = stop.copy(alarms = alarms)
        }

        if (!locationLostAlerted && alarms.any { it.state == AlarmState.ARMED }) {
            val sinceFix = nowElapsedMs - (lastFix?.elapsedMs ?: startedElapsedMs)
            val near = if (sinceFix >= LOCATION_LOSS_GRACE_MS) locationLostNear(nowElapsedMs) else null
            if (near != null) {
                locationLostAlerted = true
                effects += TripEffect.Publish(TripEvent.LocationLostNearDestination(tripId).at(near.stopId))
                effects += TripEffect.Raise(Alert(AlertKind.LOCATION_LOST, tripId).atStop(near.stopId))
            }
        }

        if (!staleAlerted && hasActiveAlarm && nowElapsedMs - lastProgressElapsedMs >= STALE_AFTER_MS) {
            staleAlerted = true
            effects += TripEffect.Publish(TripEvent.StaleTripDetected(tripId))
            effects += TripEffect.Raise(Alert(AlertKind.STALE_TRIP_PROMPT, tripId))
        }
        return effects
    }

    /** Which stop an R3 alert names; [stopId] is null when there has been no fix at all. */
    private class Near(val stopId: StopId?)

    /**
     * R3 dead reckoning against every stop with an armed alarm (R27): the last known
     * distance minus [r3SpeedCapMps] times the time since that fix, compared with
     * the stop's outermost armed trigger distance: an alarm's radius, or for an 'Arm anyway'
     * alarm the stop's arrival distance, which is where it would fire (DIV-009). The nearest
     * stop inside is named. With no fix at
     * all, or none since a stop was added, the position is unknown, and an uncertain alert
     * beats silence.
     */
    private fun locationLostNear(nowElapsedMs: Long): Near? {
        val fix = lastFix ?: return Near(null)
        var nearest: StopId? = null
        var nearestEstimate = Double.MAX_VALUE
        var unknown: StopId? = null
        for (stop in byId.values) {
            val arrivalM = ArrivalPolicy.arrivalDistanceM(defaultOf(stop), stop.alarms)
            val outermostArmed = stop.alarms.filter { it.state == AlarmState.ARMED }
                .maxOfOrNull { TriggerPolicy.triggerDistanceM(it, arrivalM) } ?: continue
            val last = lastDistanceM[stop.id]
            if (last == null) {
                if (unknown == null) unknown = stop.id
                continue
            }
            val estimate = last - r3SpeedCapMps * (nowElapsedMs - fix.elapsedMs) / 1000.0
            if (estimate <= outermostArmed && estimate < nearestEstimate) {
                nearest = stop.id
                nearestEstimate = estimate
            }
        }
        return (nearest ?: unknown)?.let { Near(it) }
    }

    fun snooze(alarmId: AlarmId, nowElapsedMs: Long): List<TripEffect> {
        val (stop, alarm) = find(alarmId) ?: return emptyList()
        if (ended || alarm.state != AlarmState.FIRED) return emptyList()
        val until = nowElapsedMs + SNOOZE_MS
        replaceAlarm(stop.id, alarm.copy(state = AlarmState.SNOOZED, snoozeUntilElapsedMs = until))
        touch(nowElapsedMs)
        return listOf(
            TripEffect.Clear(arrivalClear(stop.id, alarmId)),
            TripEffect.Publish(TripEvent.AlarmSnoozed(tripId, alarmId, until).at(stop.id)),
        )
    }

    /**
     * Dismissing one alarm disarms only that alarm; the session ends with the last one (R2).
     * The stop becomes done when its last active alarm goes while it has no unticked items
     * (FEAT-ERRAND-TRIP §3). Unticked items never keep the session alive (Law 3).
     */
    fun dismiss(alarmId: AlarmId, nowElapsedMs: Long? = null): List<TripEffect> {
        val (stop, alarm) = find(alarmId) ?: return emptyList()
        if (ended || !alarm.state.isActive) return emptyList()
        replaceAlarm(stop.id, alarm.copy(state = AlarmState.DISMISSED, snoozeUntilElapsedMs = null))
        touch(nowElapsedMs)
        val effects = mutableListOf<TripEffect>(
            TripEffect.Clear(arrivalClear(stop.id, alarmId)),
            TripEffect.Publish(TripEvent.AlarmDismissed(tripId, alarmId).at(stop.id)),
        )
        val after = byId.getValue(stop.id)
        if (!after.hasActiveAlarm && after.uncheckedItems.isEmpty() && after.state != StopState.DONE) {
            effects += markDone(after, nowElapsedMs)
        }
        if (!hasActiveAlarm) effects += endEffects()
        return effects
    }

    /** Adds an alarm to the first stop of a running trip (J3 step 7). The caller re-runs pre-flight. */
    fun addAlarm(
        alarmId: AlarmId,
        radiusM: Double,
        content: AlarmContent = AlarmContent(),
        triggerMode: AlarmTriggerMode = AlarmTriggerMode.RADIUS,
    ): List<TripEffect> {
        require(RadiusPolicy.isValid(radiusM)) { "radius out of range" }
        require(alarms.none { it.id == alarmId }) { "duplicate alarm id" }
        if (ended) return emptyList()
        val stop = byId.values.first()
        val alarm = Alarm(alarmId, radiusM, content = content, triggerMode = triggerMode)
        notePending(alarm, null)
        byId[stop.id] = stop.copy(alarms = stop.alarms + alarm)
        return emptyList()
    }

    /**
     * Adds an alarm to one stop (FEAT-ERRAND-TRIP `editAlarms`). A stop has at most three.
     * The caller has rerun pre-flight and the R4 dialog for it.
     */
    fun addAlarm(
        stopId: StopId,
        alarmId: AlarmId,
        radiusM: Double,
        content: AlarmContent,
        nowElapsedMs: Long,
        triggerMode: AlarmTriggerMode = AlarmTriggerMode.RADIUS,
    ): List<TripEffect> {
        require(RadiusPolicy.isValid(radiusM)) { "radius out of range" }
        require(alarms.none { it.id == alarmId }) { "duplicate alarm id" }
        if (ended) return emptyList()
        val stop = requireNotNull(liveStop(stopId)) { "no such stop" }
        require(stop.alarms.size < StopRules.MAX_ALARMS) { "a stop has at most ${StopRules.MAX_ALARMS} alarms" }
        val alarm = Alarm(alarmId, radiusM, content = content, triggerMode = triggerMode)
        notePending(alarm, nowElapsedMs)
        byId[stopId] = stop.copy(alarms = stop.alarms + alarm)
        touch(nowElapsedMs)
        return emptyList()
    }

    /**
     * "Edit alarms" on a running trip (FEAT-ARRIVAL-ALARM §3; UX-15; `TripApi.editAlarms`): sets the
     * armed alarms of one stop to exactly [edits]. An edit that names an armed alarm of this stop keeps
     * it and changes its radius (and, with a new radius, its R4 trigger mode); one that names no
     * existing alarm adds it; an armed alarm left out is removed. Alarms that are ringing, snoozed or
     * already dismissed are not editable and stay as they are. The caller has rerun pre-flight and the R4
     * dialog for what is new or moved.
     *
     * It is atomic and never leaves the trip unarmed (Law 1): the stop must keep 1 to
     * [StopRules.MAX_ALARMS] active alarms, so removing the last one is refused (that is "End trip"), and
     * any refusal throws before anything changes. Dismissed alarms do not count against the cap.
     */
    fun editAlarms(stopId: StopId, edits: List<AlarmEdit>, nowElapsedMs: Long): List<TripEffect> {
        if (ended) return emptyList()
        val stop = requireNotNull(liveStop(stopId)) { "no such stop" }
        require(stop.state != StopState.DONE) { "the stop is done" }
        require(edits.map { it.id }.toSet().size == edits.size) { "duplicate alarm id" }
        require(edits.all { RadiusPolicy.isValid(it.radiusM) }) { "radius out of range" }
        val armed = stop.alarms.filter { it.state == AlarmState.ARMED }.associateBy { it.id }
        val taken = alarms.map { it.id }.toSet()
        require(edits.all { it.id in armed || it.id !in taken }) { "only an armed alarm of this stop can be edited" }
        val activeAfter = stop.alarms.count { it.state.isActive && it.state != AlarmState.ARMED } + edits.size
        require(activeAfter in 1..StopRules.MAX_ALARMS) { "a stop keeps 1 to ${StopRules.MAX_ALARMS} alarms" }
        val byAlarm = edits.associateBy { it.id }
        val kept = stop.alarms.mapNotNull { a ->
            if (a.state != AlarmState.ARMED) a else byAlarm[a.id]?.let { e -> if (e.radiusM == a.radiusM) a else a.copy(radiusM = e.radiusM, triggerMode = e.triggerMode) }
        }
        val added = edits.filter { it.id !in armed }.map { Alarm(it.id, it.radiusM, content = it.content, triggerMode = it.triggerMode) }
        armed.keys.filter { it !in byAlarm }.forEach { pendingSince.remove(it) }
        (kept + added).filter { it.triggerMode == AlarmTriggerMode.PENDING_ARRIVAL && armed[it.id]?.triggerMode != AlarmTriggerMode.PENDING_ARRIVAL }
            .forEach { notePending(it, nowElapsedMs) }
        byId[stopId] = stop.copy(alarms = kept + added)
        touch(nowElapsedMs)
        return emptyList()
    }

    /**
     * One "Edit alarms" save across several stops, all or none (DIV-025 item 4): [changes] lists each stop's
     * new armed-alarm list, as [editAlarms] takes it. If any stop's list is refused the whole save is
     * refused with the same [IllegalArgumentException] and the trip is exactly as it was, so a save that
     * spans stops never lands half way (Law 1). An alarm id may appear once across all the stops.
     */
    fun editAlarms(changes: List<Pair<StopId, List<AlarmEdit>>>, nowElapsedMs: Long): List<TripEffect> {
        if (ended) return emptyList()
        require(changes.isNotEmpty()) { "nothing to edit" }
        require(changes.map { it.first }.toSet().size == changes.size) { "a stop appears once" }
        require(changes.flatMap { c -> c.second.map { it.id } }.let { it.size == it.toSet().size }) { "duplicate alarm id" }
        val stops = LinkedHashMap(byId)
        val pending = HashMap(pendingSince)
        val progress = lastProgressElapsedMs
        val alerted = staleAlerted
        try {
            changes.forEach { (stopId, edits) -> editAlarms(stopId, edits, nowElapsedMs) }
        } catch (e: IllegalArgumentException) {
            byId.clear()
            byId.putAll(stops)
            pendingSince.clear()
            pendingSince.putAll(pending)
            lastProgressElapsedMs = progress
            staleAlerted = alerted
            throw e
        }
        return emptyList()
    }

    /**
     * Adds a stop to a running trip (FEAT-ERRAND-TRIP §3). Its alarms are armed at once and
     * evaluated from the next fix. The caller has rerun pre-flight and the R4 dialog.
     */
    fun addStop(plan: StopPlan, nowElapsedMs: Long): List<TripEffect> {
        require(plan.id !in byId) { "duplicate stop id" }
        // A stop added mid-trip is armed under the trip's current mode (R22).
        val stop = armStop(plan, order.count { byId.getValue(it).isLive } + 1).copy(arrivalDefaultM = mode.arrivalDefaultM)
        require(stop.alarms.none { a -> alarms.any { it.id == a.id } } && stop.alarms.map { it.id }.toSet().size == stop.alarms.size) {
            "duplicate alarm id"
        }
        if (ended) return emptyList()
        require(byId.values.count { it.isLive } < StopRules.MAX_STOPS) { "up to ${StopRules.MAX_STOPS} stops per trip" }
        byId[stop.id] = stop
        stop.alarms.forEach { notePending(it, nowElapsedMs) }
        order = order.filter { byId.getValue(it).isLive } + stop.id + order.filter { !byId.getValue(it).isLive }
        touch(nowElapsedMs)
        return listOf(TripEffect.Publish(TripEvent.StopAdded(tripId, stop.id)))
    }

    /** Edits a stop's name, note and checklist. Its alarms and position are unchanged. */
    fun editStop(stopId: StopId, details: StopDetails, nowElapsedMs: Long): List<TripEffect> {
        val stop = liveStop(stopId) ?: return emptyList()
        if (ended) return emptyList()
        byId[stopId] = stop.copy(
            name = StopRules.name(details.name, order.indexOf(stopId) + 1),
            note = StopRules.note(details.note),
            items = StopRules.items(details.items),
        )
        touch(nowElapsedMs)
        return emptyList()
    }

    /**
     * Ticks or unticks an item, including from the alarm screen over the lock screen
     * (FEAT-ERRAND-TRIP §3). Ticking the last item never marks the stop done by itself.
     */
    fun setItemChecked(stopId: StopId, itemId: ItemId, checked: Boolean, nowElapsedMs: Long): List<TripEffect> {
        val stop = liveStop(stopId) ?: return emptyList()
        if (ended || stop.items.none { it.id == itemId }) return emptyList()
        byId[stopId] = stop.copy(items = stop.items.map { if (it.id == itemId) it.copy(checked = checked) else it })
        touch(nowElapsedMs)
        return emptyList()
    }

    /**
     * Sets the order of visit (FEAT-ERRAND-TRIP §3; ADR-0012). [newOrder] lists every live
     * stop once. It is a display aid and never reaches alarm evaluation (Invariant 14).
     */
    fun reorderStops(newOrder: List<StopId>, nowElapsedMs: Long): List<TripEffect> {
        if (ended) return emptyList()
        val live = order.filter { byId.getValue(it).isLive }
        require(newOrder.size == live.size && newOrder.toSet() == live.toSet()) { "the order lists every stop once" }
        order = newOrder + order.filter { !byId.getValue(it).isLive }
        touch(nowElapsedMs)
        return emptyList()
    }

    /**
     * "Done here" (FEAT-ERRAND-TRIP §3). With an alarm still active the UI has asked for
     * confirmation; the stop's alarms are then dismissed, as a user edit of them (ADR-0011
     * point 3). The trip ends if no other alarm is active (R2).
     */
    fun markStopDone(stopId: StopId, nowElapsedMs: Long): List<TripEffect> {
        val stop = liveStop(stopId) ?: return emptyList()
        if (ended || stop.state == StopState.DONE) return emptyList()
        val effects = dismissAll(stop)
        effects += markDone(byId.getValue(stopId), nowElapsedMs)
        if (!hasActiveAlarm) effects += endEffects()
        return effects
    }

    /**
     * Removes a stop (FEAT-ERRAND-TRIP §3). With an alarm still active the UI has asked for
     * confirmation. Its ringing alerts clear and the others keep ringing (§7). Removing the
     * last stop with an active alarm ends the trip, as "End trip" does (R2).
     */
    fun removeStop(stopId: StopId, nowElapsedMs: Long): List<TripEffect> {
        val stop = liveStop(stopId) ?: return emptyList()
        if (ended) return emptyList()
        val effects = dismissAll(stop)
        byId[stopId] = byId.getValue(stopId).copy(state = StopState.REMOVED)
        order = order.filter { it != stopId } + stopId
        touch(nowElapsedMs)
        effects += TripEffect.Publish(TripEvent.StopRemoved(tripId, stopId))
        if (!hasActiveAlarm) effects += endEffects()
        return effects
    }

    /**
     * Changes a running trip's mode (FEAT-COMMUTE-MODE §3; R29; DOM-TRIP Invariant 18). It only
     * ever makes safety behaviour earlier:
     * - each stop with an active alarm keeps the larger of its old and new arrival defaults,
     *   so an R4 arrival can only come sooner; one raised above the current distance is
     *   reached on the next fix (§7, K1);
     * - the R3 speed cap becomes the highest of every mode used in the trip, so a
     *   location-loss alert can only come sooner;
     * - radius alarms are unchanged and evaluated as before.
     * Nothing is disarmed, cleared or ended, and nothing is published: TripState carries the
     * mode. The caller reruns pre-flight as advisory only ([Preflight.midTrip]). Neither
     * this nor its pre-flight touches the R24 timer, so the stale prompt is never delayed.
     */
    fun changeTripMode(newMode: TravelMode): List<TripEffect> {
        if (ended || newMode == mode) return emptyList()
        mode = newMode
        r3SpeedCapMps = maxOf(r3SpeedCapMps, newMode.maxSpeedMps)
        for (stop in byId.values.toList()) {
            if (stop.isLive && stop.hasActiveAlarm) {
                byId[stop.id] = stop.copy(arrivalDefaultM = maxOf(defaultOf(stop), newMode.arrivalDefaultM))
            }
        }
        return emptyList()
    }

    /**
     * Whether "End trip" asks first (UX-BRIEF §3.6), from the trip card or the trip notification:
     * some stop still has an armed or ringing alarm. With none left it may end at once (R2).
     */
    val endNeedsConfirmation: Boolean get() = !ended && stops.any { it.isLive && it.hasActiveAlarm }

    /** Whether "Done here" or "Remove" needs a confirmation: the stop still has an active alarm. */
    fun needsConfirmation(stopId: StopId): Boolean = liveStop(stopId)?.hasActiveAlarm == true

    /**
     * What "Remove" or "Done here" on [stopId] asks first (FEAT-ERRAND-TRIP §3): nothing
     * without an active alarm; otherwise a confirmation, or [StopPrompt.END_TRIP] when it is
     * the last live stop with an active alarm, because acting on it ends the trip (R2).
     */
    fun promptFor(stopId: StopId): StopPrompt = when {
        !needsConfirmation(stopId) -> StopPrompt.NONE
        byId.values.count { it.isLive && it.hasActiveAlarm } == 1 -> StopPrompt.END_TRIP
        else -> StopPrompt.CONFIRM
    }

    /** An arrival alert carrying the alarm's resolved content and its stop (FEAT-ALARM-CUSTOMISATION §4). */
    private fun arrivalAlert(stop: Stop, alarm: Alarm): Alert {
        raisedSeq[alarm.id] = ++raises
        return Alert(AlertKind.ARRIVAL, tripId, alarm.id).withRing(AlarmRing.of(alarm, stop.name)).atStop(stop.id)
    }

    /**
     * Every arrival alarm ringing now, one card each, newest first (FEAT-ERRAND-TRIP §3;
     * Invariant 15): none is merged into another or left out. Snoozed alarms are not ringing.
     */
    fun ringing(): List<RingingCard> = if (ended) emptyList() else ringingCards(stops, raisedSeq)

    /** The end-of-trip summary card's content, or null for a one-stop trip without items. */
    fun summary(): TripSummary? = TripSummary.of(tripId.value, stops, isErrand)

    private fun arrivalClear(stopId: StopId, alarmId: AlarmId): Alert = Alert(AlertKind.ARRIVAL, tripId, alarmId).atStop(stopId)

    private fun liveStop(stopId: StopId): Stop? = byId[stopId]?.takeIf { it.isLive }

    private fun find(alarmId: AlarmId): Pair<Stop, Alarm>? =
        byId.values.firstNotNullOfOrNull { stop -> stop.alarms.firstOrNull { it.id == alarmId }?.let { stop to it } }

    private fun replaceAlarm(stopId: StopId, alarm: Alarm) {
        val stop = byId.getValue(stopId)
        byId[stopId] = stop.copy(alarms = stop.alarms.map { if (it.id == alarm.id) alarm else it })
    }

    /** Dismisses every active alarm of [stop]: one Clear and one AlarmDismissed each. */
    private fun dismissAll(stop: Stop): MutableList<TripEffect> {
        val effects = mutableListOf<TripEffect>()
        for (alarm in stop.alarms.filter { it.state.isActive }) {
            replaceAlarm(stop.id, alarm.copy(state = AlarmState.DISMISSED, snoozeUntilElapsedMs = null))
            effects += TripEffect.Clear(arrivalClear(stop.id, alarm.id))
            effects += TripEffect.Publish(TripEvent.AlarmDismissed(tripId, alarm.id).at(stop.id))
        }
        return effects
    }

    private fun markDone(stop: Stop, nowElapsedMs: Long?): TripEffect {
        byId[stop.id] = stop.copy(state = StopState.DONE, doneAtElapsedMs = nowElapsedMs)
        touch(nowElapsedMs)
        return TripEffect.Publish(TripEvent.StopDone(tripId, stop.id))
    }

    /** R27: in an errand, a stop changing state or any user edit (dismiss and snooze included) resets the R24 timer. */
    private fun touch(nowElapsedMs: Long?) {
        if (isErrand && nowElapsedMs != null) {
            lastProgressElapsedMs = nowElapsedMs
            staleAlerted = false
        }
    }

    fun acknowledge(kind: AlertKind): List<TripEffect> =
        if (kind == AlertKind.ARRIVAL) emptyList() else listOf(TripEffect.Clear(Alert(kind, tripId)))

    fun end(): List<TripEffect> = if (ended) emptyList() else endEffects()

    private fun endEffects(): List<TripEffect> {
        ended = true
        val clears = byId.values.flatMap { stop ->
            stop.alarms.filter { it.state == AlarmState.FIRED }.map { TripEffect.Clear(arrivalClear(stop.id, it.id)) }
        }
        return clears + TripEffect.Publish(TripEvent.TripEnded(tripId))
    }

    /**
     * The minimal record kept in device-protected storage for the before-unlock alert (R25).
     * An errand adds the labels of its stops with an active alarm, at most five, and their
     * count: names only, never notes, items or alarm names (Invariant 17). The alarms' trigger
     * modes are listed only when one is an 'Arm anyway' alarm, so every other record is unchanged.
     */
    fun bootRecord(heartbeat: Heartbeat?): TripBootRecord {
        val armed = !ended && hasActiveAlarm
        val armedStops = stops.filter { it.isLive && it.hasActiveAlarm }
        val listed = armed && isErrand
        return TripBootRecord(
            tripId = tripId.value,
            armed = armed,
            destinationLabel = armedStops.firstOrNull()?.name ?: destination.label,
            alarmStates = alarms.map { it.state.name },
            alarmTriggerModes = if (alarms.any { it.triggerMode != AlarmTriggerMode.RADIUS }) alarms.map { it.triggerMode.name } else emptyList(),
            heartbeat = heartbeat,
            armedStopLabels = if (listed) armedStops.take(TripBootRecord.MAX_STOP_LABELS).map { it.name } else emptyList(),
            armedStopCount = if (listed) armedStops.size else 0,
        )
    }
}
