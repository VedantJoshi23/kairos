package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.content.Context
import io.github.vedantjoshi23.kairos.feature.trip.data.CommuteModeStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import kotlinx.coroutines.flow.Flow

/**
 * The remembered commute mode for app/ (FEAT-COMMUTE-MODE §4: `commuteMode`, `setCommuteMode`).
 * Storage stays inside BC1. A demo trip must never call [set] (§7).
 */
object TripCommuteMode {
    /** Null until the user first chooses (R22: no hidden default). */
    fun flow(context: Context): Flow<TravelMode?> = CommuteModeStore.flow(context)

    suspend fun set(context: Context, mode: TravelMode) = CommuteModeStore.set(context, mode)
}
