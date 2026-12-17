package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.content.Context
import io.github.vedantjoshi23.kairos.feature.trip.data.StoredTrip
import io.github.vedantjoshi23.kairos.feature.trip.data.TripStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.Stop

/**
 * The one answer to "would a resume restore a trip?": the stored active trip has a stop that is live and holds an
 * active alarm. [TripService]'s restore and the launch offer ([io.github.vedantjoshi23.kairos.feature.trip.platform.boot.InterruptedTrip])
 * both use it, so the app never offers a resume that would find nothing (DIV-031 C3).
 */
internal object ResumableTrip {
    /** The stored trip and its stops when a resume would restore it, else null. */
    suspend fun load(context: Context, nowWallMs: Long, nowElapsedMs: Long): Pair<StoredTrip, List<Stop>>? {
        val stored = TripStore.activeTrip(context) ?: return null
        val stops = TripRecords.toStops(stored, nowWallMs, nowElapsedMs)
        return stops.takeIf { all -> all.any { it.isLive && it.hasActiveAlarm } }?.let { stored to it }
    }
}
