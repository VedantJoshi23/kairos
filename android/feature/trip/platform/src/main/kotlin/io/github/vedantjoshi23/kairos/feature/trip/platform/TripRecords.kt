package io.github.vedantjoshi23.kairos.feature.trip.platform

import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import io.github.vedantjoshi23.kairos.feature.trip.data.AlarmEntity
import io.github.vedantjoshi23.kairos.feature.trip.data.ChecklistItemEntity
import io.github.vedantjoshi23.kairos.feature.trip.data.StopEntity
import io.github.vedantjoshi23.kairos.feature.trip.data.StoredTrip
import io.github.vedantjoshi23.kairos.feature.trip.data.TripEntity
import io.github.vedantjoshi23.kairos.feature.trip.domain.Alarm
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmContent
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmState
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmTriggerMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.ChecklistItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.ItemId
import io.github.vedantjoshi23.kairos.feature.trip.domain.Stop
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopId
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.ToneRef
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripSession
import io.github.vedantjoshi23.kairos.feature.trip.domain.VibrationPatternId

/**
 * Maps a trip session to its trip.db rows (CE) and back (FEAT-ERRAND-TRIP §6). Stop times
 * are monotonic elapsed milliseconds in the domain and wall-clock milliseconds on disk, so
 * they survive a restart.
 */
internal object TripRecords {
    fun toStored(s: TripSession, nowWallMs: Long, nowElapsedMs: Long): StoredTrip {
        fun wall(elapsed: Long?): Long? = elapsed?.let { nowWallMs - (nowElapsedMs - it) }
        val trip = s.tripId.value
        val next = s.destination
        return StoredTrip(
            trip = TripEntity(trip, next.position.lat, next.position.lon, next.label, s.mode.name, active = !s.ended, r3SpeedCapMps = s.r3SpeedCapMps),
            stops = s.stops.mapIndexed { i, st ->
                StopEntity(
                    st.id.value, trip, i, st.name, st.position.lat, st.position.lon, st.note, st.state.name,
                    wall(st.arrivedAtElapsedMs), wall(st.doneAtElapsedMs), arrivalDefaultM = st.arrivalDefaultM,
                )
            },
            items = s.stops.flatMap { st -> st.items.mapIndexed { i, it -> ChecklistItemEntity(it.id.value, st.id.value, i, it.text, it.checked) } },
            alarms = s.stops.flatMap { st ->
                st.alarms.map {
                    AlarmEntity(
                        it.id.value, trip, it.radiusM, it.state.name,
                        name = it.content.name, description = it.content.description,
                        toneRef = it.content.tone?.encoded, vibrationPattern = it.content.vibration.name,
                        stopId = st.id.value, triggerMode = it.triggerMode.name,
                    )
                }
            },
        )
    }

    /**
     * The stored stops, in the user's order, each with its alarms and items. An alarm whose
     * stop is missing joins the first stop rather than being dropped, so it still rings
     * (Law 1). A trip with no stop rows (never written since v3) is one stop.
     */
    fun toStops(stored: StoredTrip, nowWallMs: Long, nowElapsedMs: Long): List<Stop> {
        fun elapsed(wall: Long?): Long? = wall?.let { nowElapsedMs - (nowWallMs - it) }
        val rows = stored.stops.sortedBy { it.ordinal }
        if (rows.isEmpty()) {
            val t = stored.trip
            return listOf(Stop(TripSession.singleStopId(TripId(t.id)), t.label, LatLng(t.lat, t.lon), stored.alarms.map { alarm(it) }))
        }
        val known = rows.map { it.id }.toSet()
        val alarmsByStop = stored.alarms.groupBy { a -> a.stopId?.takeIf { it in known } ?: rows.first().id }
        val itemsByStop = stored.items.groupBy { it.stopId }
        return rows.map { e ->
            Stop(
                id = StopId(e.id),
                name = e.name,
                position = LatLng(e.lat, e.lon),
                alarms = alarmsByStop[e.id].orEmpty().map { alarm(it) },
                note = e.note,
                items = itemsByStop[e.id].orEmpty().sortedBy { it.ordinal }.map { ChecklistItem(ItemId(it.id), it.text, it.checked) },
                state = StopState.entries.firstOrNull { it.name == e.state } ?: StopState.PENDING,
                arrivedAtElapsedMs = elapsed(e.arrivedAt),
                doneAtElapsedMs = elapsed(e.doneAt),
                arrivalDefaultM = e.arrivalDefaultM,
            )
        }
    }

    private fun alarm(it: AlarmEntity): Alarm = Alarm(
        AlarmId(it.id),
        it.radiusM,
        AlarmState.valueOf(it.state),
        // Tones re-resolve here, at resume after unlock (FEAT-ALARM-CUSTOMISATION §7).
        content = AlarmContent.of(it.name, it.description, ToneRef.parse(it.toneRef), VibrationPatternId.parse(it.vibrationPattern)),
        triggerMode = triggerMode(it.triggerMode),
    )

    /** A stored trigger mode (DISC-DATA-MODEL v1.5.1): null or unknown reads as RADIUS, never later than the radius (Law 2). */
    fun triggerMode(stored: String?): AlarmTriggerMode =
        AlarmTriggerMode.entries.firstOrNull { it.name == stored } ?: AlarmTriggerMode.RADIUS
}
