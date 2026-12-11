package io.github.vedantjoshi23.kairos.feature.trip.domain

/**
 * The caps and order edits the plan and stop editors apply (FEAT-ERRAND-TRIP §3, "Stop
 * fields" and "Adding stops"). The editors disable an action at its cap, so the engine's own
 * checks ([StopRules], [TripSession]) never turn a user's edit into a failed start (Law 1).
 */
object PlanRules {
    const val STOPS_CAP_TEXT = "Up to 10 stops per trip"
    const val ALARMS_CAP_TEXT = "Up to 3 alarms per stop"
    const val ITEMS_CAP_TEXT = "Up to 30 items per stop"

    fun canAddStop(liveStops: Int): Boolean = liveStops < StopRules.MAX_STOPS

    fun canAddAlarm(alarms: Int): Boolean = alarms < StopRules.MAX_ALARMS

    /** A stop keeps at least one alarm. */
    fun canRemoveAlarm(alarms: Int): Boolean = alarms > StopRules.MIN_ALARMS

    fun canAddItem(items: Int): Boolean = items < StopRules.MAX_ITEMS

    /** The name a stop gets when the user leaves it blank: "Stop N", N being its place in the order. */
    fun defaultName(number: Int): String = StopRules.name(null, number)

    /**
     * [list] with the entry at [from] moved to [to] (Move up, Move down and drag). An index
     * out of range leaves the list as it is, so a stale tap never reorders the wrong stop.
     */
    fun <T> moved(list: List<T>, from: Int, to: Int): List<T> {
        if (from !in list.indices || to !in list.indices || from == to) return list
        val out = list.toMutableList()
        out.add(to, out.removeAt(from))
        return out
    }
}

/**
 * What "Remove" and "Done here" ask before they act (FEAT-ERRAND-TRIP §3): nothing, a confirm
 * dialog, or, when removing the last stop with an active alarm, the "End trip" dialog.
 */
enum class StopPrompt { NONE, CONFIRM, END_TRIP }

/** The words of the errand UI and the trip notification (FEAT-ERRAND-TRIP §3, "Platform"). */
object ErrandText {
    /** "Errand · 3 stops". */
    fun summary(liveStops: Int): String = "Errand · $liveStops ${if (liveStops == 1) "stop" else "stops"}"

    /** The trip notification: "Errand · 3 stops · next: Grocer A, 1.2 km" (straight-line, Law 2). */
    fun notification(liveStops: Int, nextName: String, distanceM: Double?): String {
        val next = if (distanceM == null) nextName else "$nextName, ${DistanceFormat.remaining(distanceM)}"
        return "${summary(liveStops)} · next: $next"
    }

    fun state(state: StopState): String = when (state) {
        StopState.PENDING -> "Not yet"
        StopState.ARRIVED -> "Arrived"
        StopState.DONE -> "Done"
        StopState.REMOVED -> "Removed"
    }

    /** "2 of 3 items", or "No items". */
    fun ticked(checked: Int, total: Int): String = if (total == 0) "No items" else "$checked of $total ${if (total == 1) "item" else "items"}"

    /** A checklist item for TalkBack: "x, got" or "x, not got" (FEAT-ERRAND-TRIP §3). */
    fun item(text: String, checked: Boolean): String = "$text, ${if (checked) "got" else "not got"}"

    fun removeTitle(name: String): String = "Remove $name?"

    const val REMOVE_TEXT = "Its alarms will be turned off."

    fun doneTitle(name: String): String = "Done at $name?"

    /** "Done here" with an alarm still active, and whether that ends the trip (R2). */
    fun doneText(endsTrip: Boolean): String =
        if (endsTrip) "Its alarms will be turned off, and this ends the trip." else "Its alarms will be turned off."
}
