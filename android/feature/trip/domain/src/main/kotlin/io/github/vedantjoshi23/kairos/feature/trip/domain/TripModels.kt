package io.github.vedantjoshi23.kairos.feature.trip.domain

import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.core.kernel.TripId

/** R22: chosen when arming; drives the R3 speed cap and the R17 arrival distance. */
enum class TravelMode(val arrivalDefaultM: Double, val maxSpeedMps: Double) {
    WALK(arrivalDefaultM = 100.0, maxSpeedMps = 2.5),
    CYCLE(arrivalDefaultM = 100.0, maxSpeedMps = 9.0),
    ROAD(arrivalDefaultM = 500.0, maxSpeedMps = 36.0),
    RAIL(arrivalDefaultM = 500.0, maxSpeedMps = 50.0),
}

data class Destination(val position: LatLng, val label: String)

/** A snoozed or fired-but-undismissed alarm is still active (DOM-TRIP Invariant 12). */
enum class AlarmState {
    ARMED,
    SNOOZED,
    FIRED,
    DISMISSED,
    ;

    val isActive: Boolean get() = this != DISMISSED
}

/**
 * What makes an armed alarm fire (FEAT-ARRIVAL-ALARM §3, R4; DIV-009; DISC-DATA-MODEL v1.5.2).
 * - [RADIUS]: the first fix within its radius.
 * - [PENDING_ARRIVAL]: armed through the R4 dialog's "Arm anyway"; the first fix after arming
 *   always resolves it. A qualifying fix ([TriggerPolicy.confirms]) makes it [ARRIVAL]; any
 *   other fix makes it [RADIUS] on that fix. With no fix, the 120 s timeout or a restart makes
 *   it [RADIUS].
 * - [ARRIVAL]: confirmed inside its radius; it fires at its stop's current R17 arrival distance,
 *   and becomes [RADIUS] for good once a fix puts the user clearly outside the radius
 *   ([TriggerPolicy.revertsToRadius]).
 * Every change to [RADIUS] is one-way and only ever earlier (Law 2).
 */
enum class AlarmTriggerMode { RADIUS, ARRIVAL, PENDING_ARRIVAL }

/**
 * The host's monotonic clock (elapsed realtime, ms), injected so the R4 confirmation's fix-age
 * bound can be tested with a fake. Without one, no fix can confirm a pending R4 alarm.
 */
fun interface ElapsedClock {
    fun nowMs(): Long
}

data class Alarm(
    val id: AlarmId,
    val radiusM: Double,
    val state: AlarmState = AlarmState.ARMED,
    val firedAtElapsedMs: Long? = null,
    val snoozeUntilElapsedMs: Long? = null,
    /** Name, description, tone and vibration (FEAT-ALARM-CUSTOMISATION); device-only. */
    val content: AlarmContent = AlarmContent(),
    /** R4: [AlarmTriggerMode.PENDING_ARRIVAL] when armed through "Arm anyway"; see [AlarmTriggerMode]. */
    val triggerMode: AlarmTriggerMode = AlarmTriggerMode.RADIUS,
)

enum class FixSource { GPS, NETWORK }

/** A location fix as the trip engine sees it. Never logged with coordinates. */
data class Fix(
    val position: LatLng,
    val accuracyM: Double,
    val elapsedMs: Long,
    val source: FixSource,
)

/** What rings, and why. Alerts differ by kind so the user can tell them apart (R3, R25). */
enum class AlertKind { ARRIVAL, LOCATION_LOST, TRIP_INTERRUPTED, STALE_TRIP_PROMPT }

data class Alert(val kind: AlertKind, val tripId: TripId, val alarmId: AlarmId? = null) {
    /**
     * The ringing alarm's content, on arrival alerts (FEAT-ALARM-CUSTOMISATION §4). It is not
     * part of the alert's identity, so a Clear matches its Raise without carrying it.
     */
    var ring: AlarmRing? = null
        private set

    /**
     * The stop the alert is about (FEAT-ERRAND-TRIP §4): the ringing alarm's own stop, or the
     * nearest armed stop for R3. Not part of identity either: an alarm id is unique in a trip,
     * so two stops' alerts are always two distinct alerts (Invariant 15).
     */
    var stopId: StopId? = null
        private set

    fun withRing(ring: AlarmRing?): Alert = copy().also {
        it.ring = ring
        it.stopId = stopId
    }

    fun atStop(stopId: StopId?): Alert = copy().also {
        it.ring = ring
        it.stopId = stopId
    }
}

/**
 * BC1's alerting contract (DOM-TRIP §4). Adapters decide how an alert is rendered,
 * but every adapter must loop audio until cleared and provide a repeating non-audio
 * channel (ADR-0005, Law 14).
 */
interface AlertPort {
    fun raise(alert: Alert)
    fun clear(alert: Alert)
}

/**
 * Domain events published by BC1 (DISC-DOMAIN-DISCOVERY event catalogue). The alarm and
 * arrival events carry their stop as `stopId` (DOM-TRIP v1.2.0 §5). It is set
 * with `at(stopId)` and kept out of equality, like [Alert.ring], so a one-stop trip's events
 * compare equal to the single-destination events they replace (ADR-0011 point 6).
 */
sealed interface TripEvent {
    val tripId: TripId

    data class TripStarted(override val tripId: TripId) : TripEvent
    data class TripEnded(override val tripId: TripId) : TripEvent
    data class TripResumed(override val tripId: TripId) : TripEvent

    data class AlarmFired(override val tripId: TripId, val alarmId: AlarmId) : TripEvent {
        var stopId: StopId? = null
            private set

        fun at(stop: StopId?): AlarmFired = copy().also { it.stopId = stop }
    }

    data class AlarmDismissed(override val tripId: TripId, val alarmId: AlarmId) : TripEvent {
        var stopId: StopId? = null
            private set

        fun at(stop: StopId?): AlarmDismissed = copy().also { it.stopId = stop }
    }

    data class AlarmSnoozed(override val tripId: TripId, val alarmId: AlarmId, val untilElapsedMs: Long) : TripEvent {
        var stopId: StopId? = null
            private set

        fun at(stop: StopId?): AlarmSnoozed = copy().also { it.stopId = stop }
    }

    data class ArrivalReached(override val tripId: TripId) : TripEvent {
        var stopId: StopId? = null
            private set

        fun at(stop: StopId?): ArrivalReached = copy().also { it.stopId = stop }
    }

    /** `stopId` names the nearest stop with an armed alarm, or null with no fix yet (R27). */
    data class LocationLostNearDestination(override val tripId: TripId) : TripEvent {
        var stopId: StopId? = null
            private set

        fun at(stop: StopId?): LocationLostNearDestination = copy().also { it.stopId = stop }
    }

    data class StaleTripDetected(override val tripId: TripId) : TripEvent
    data class TripInterrupted(override val tripId: TripId) : TripEvent

    /** A stop added to a running trip (DOM-TRIP v1.2.0). The stops of the starting plan publish TripStarted only. */
    data class StopAdded(override val tripId: TripId, val stopId: StopId) : TripEvent
    data class StopRemoved(override val tripId: TripId, val stopId: StopId) : TripEvent
    data class StopDone(override val tripId: TripId, val stopId: StopId) : TripEvent
}

/** Side effects the engine asks its host to perform, in order. */
sealed interface TripEffect {
    data class Raise(val alert: Alert) : TripEffect
    data class Clear(val alert: Alert) : TripEffect
    data class Publish(val event: TripEvent) : TripEffect
}
