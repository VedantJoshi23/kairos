package io.github.vedantjoshi23.kairos.feature.trip.domain

import io.github.vedantjoshi23.kairos.core.kernel.AlarmId

/**
 * One ringing arrival alarm as the alarm screen shows it (FEAT-ERRAND-TRIP §3, "Checklist on
 * the alarm screen and lock screen"): its stop, its own name and description, its radius, the
 * stop's note and checklist, and the stop's other alarms that can still ring. Device-only and
 * in memory (Law 5); [toString] hides the user's text (STD-CODE rule 5).
 */
data class RingingCard(
    val alarmId: AlarmId,
    val stopId: StopId,
    val stopName: String,
    val alarmName: String,
    val description: String?,
    val radiusM: Double,
    val note: String?,
    val items: List<ChecklistItem>,
    /** The radii of the stop's other alarms that are still armed (R2: "1 more alarm armed (2 km)"). */
    val otherArmedRadiiM: List<Double> = emptyList(),
) {
    /** "<alarm name> · <stop name>" (FEAT-ALARM-CUSTOMISATION §3). */
    val title: String get() = "$alarmName · $stopName"

    val uncheckedItems: List<ChecklistItem> get() = items.filter { !it.checked }

    override fun toString(): String = "RingingCard(alarm=${alarmId.value}, stop=${stopId.value}, items=${items.size})"

    companion object {
        fun of(stop: Stop, alarm: Alarm): RingingCard {
            val ring = AlarmRing.of(alarm, stop.name)
            return RingingCard(
                alarmId = alarm.id,
                stopId = stop.id,
                stopName = stop.name,
                alarmName = ring.name,
                description = ring.description,
                radiusM = alarm.radiusM,
                note = stop.note,
                items = stop.items,
                otherArmedRadiiM = stop.alarms.filter { it.id != alarm.id && it.state == AlarmState.ARMED }.map { it.radiusM },
            )
        }
    }
}

/**
 * The words and rules of the alarm screen, the lock screen and the R25 text (FEAT-ERRAND-TRIP
 * §3; UX-BRIEF §3.7). Pure, so every branch is a JVM test.
 */
object AlarmScreenText {
    /** The headline when more than one alarm rings: "2 alarms ringing". One alarm keeps its own title. */
    fun ringing(count: Int): String = if (count == 1) "1 alarm ringing" else "$count alarms ringing"

    /** "Within 300 m of Grocer A". */
    fun within(radiusM: Double, stopName: String): String = "Within ${DistanceFormat.radius(radiusM)} of $stopName"

    /**
     * The detail lines under a card's title: the within line, "Now 9.6 km away" when known, and
     * the stop's other alarms still armed (R2), largest first.
     */
    fun detail(card: RingingCard, distanceM: Double?): String {
        val lines = mutableListOf(within(card.radiusM, card.stopName))
        distanceM?.let { lines += "Now ${DistanceFormat.remaining(it)} away" }
        val armed = card.otherArmedRadiiM
        if (armed.isNotEmpty()) {
            val list = armed.sortedDescending().joinToString(", ") { DistanceFormat.radius(it) }
            lines += if (armed.size == 1) "1 more alarm armed ($list)" else "${armed.size} more alarms armed ($list)"
        }
        return lines.joinToString("\n")
    }

    /**
     * The TalkBack arrival announcement: "Arriving at Grocer A. 2 items: x, y", listing the
     * items not yet got. [showItems] is false over the lock screen with stop details hidden.
     */
    fun announcement(card: RingingCard, showItems: Boolean): String {
        val open = card.uncheckedItems
        if (!showItems || open.isEmpty()) return "Arriving at ${card.stopName}."
        return "Arriving at ${card.stopName}. ${count(open.size)}: ${open.joinToString(", ") { it.text }}"
    }

    /** "Unlock to see 2 items", or null when the stop has no checklist or note to hide. */
    fun unlockHint(card: RingingCard): String? = when {
        card.items.isNotEmpty() -> "Unlock to see ${count(card.items.size)}"
        card.note != null -> "Unlock to see the note"
        else -> null
    }

    /**
     * Whether the stop's details (description, note, checklist) show. They always do once
     * unlocked; over the lock screen only with "Show stop details on the lock screen" on.
     */
    fun showDetails(showOnLockScreen: Boolean, locked: Boolean): Boolean = showOnLockScreen || !locked

    /** "Everything here is ticked." once every item is (Done here is offered, never applied). */
    fun allTicked(card: RingingCard): Boolean = card.items.isNotEmpty() && card.uncheckedItems.isEmpty()

    /**
     * The R25 text before unlock, from the TripBootRecord labels only (Invariant 17):
     * "2 stops still armed: Grocer A, Pharmacy". Null for a one-stop trip, which keeps
     * "Trip to <label>.". Past the five stored labels it adds "and N more".
     */
    fun interrupted(labels: List<String>, count: Int): String? {
        if (labels.isEmpty() || count < 2) return null
        val more = count - labels.size
        val names = labels.joinToString(", ") + if (more > 0) " and $more more" else ""
        return "$count stops still armed: $names"
    }

    private fun count(n: Int): String = if (n == 1) "1 item" else "$n items"
}

/** One stop on the end-of-trip summary card: its last state and what was not ticked. */
data class SummaryStop(val name: String, val state: StopState, val unticked: List<String>) {
    override fun toString(): String = "SummaryStop(state=$state, unticked=${unticked.size})"
}

/**
 * The end-of-trip summary (FEAT-ERRAND-TRIP §3, "After the end"): each stop's state and any
 * unticked items, read-only, until the user closes it. It is a record of a trip that has
 * ended: it never keeps a session, its service or its location alive (Law 3).
 */
data class TripSummary(val tripId: String, val stops: List<SummaryStop>) {
    val untickedCount: Int get() = stops.sumOf { it.unticked.size }

    override fun toString(): String = "TripSummary(stops=${stops.size}, unticked=$untickedCount)"

    companion object {
        /**
         * The summary of an ended trip, from its stops in visit order (removed stops left out).
         * Null for a one-stop trip without items, which ends as FEAT-ARRIVAL-ALARM does.
         */
        fun of(tripId: String, stops: List<Stop>, errand: Boolean): TripSummary? {
            val live = stops.filter { it.isLive }
            if (!errand && live.all { it.items.isEmpty() }) return null
            return TripSummary(tripId, live.map { s -> SummaryStop(s.name, s.state, s.uncheckedItems.map { it.text }) })
        }

        /** "Still to get: y, z", or "Nothing left to get". */
        fun line(stop: SummaryStop): String =
            if (stop.unticked.isEmpty()) "Nothing left to get" else "Still to get: " + stop.unticked.joinToString(", ")

        /** The card's lead line: "2 items not ticked" or "Everything was ticked". */
        fun lead(summary: TripSummary): String = when (val n = summary.untickedCount) {
            0 -> "Everything was ticked"
            1 -> "1 item not ticked"
            else -> "$n items not ticked"
        }
    }
}

/** The alarms ringing now, newest first (Invariant 15): every one is listed, none merged. */
internal fun ringingCards(stops: List<Stop>, raisedSeq: Map<AlarmId, Long>): List<RingingCard> =
    stops.filter { it.isLive }
        .flatMap { stop -> stop.alarms.filter { it.state == AlarmState.FIRED }.map { stop to it } }
        .sortedByDescending { (_, alarm) -> raisedSeq[alarm.id] ?: 0L }
        .map { (stop, alarm) -> RingingCard.of(stop, alarm) }
