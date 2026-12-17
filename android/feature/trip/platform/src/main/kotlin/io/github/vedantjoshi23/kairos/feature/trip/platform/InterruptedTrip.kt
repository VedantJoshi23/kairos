package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.content.Context
import android.os.SystemClock
import io.github.vedantjoshi23.kairos.feature.trip.data.bootrecord.BootRecordStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.ResumeOffer
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripBootRecord

/**
 * For the app's launch: the armed trip record, if any, and only when a resume would restore a trip
 * ([ResumableTrip]; DIV-031 C3). Never throws. Outside the boot package, which may not read the trip store.
 */
object InterruptedTrip {
    suspend fun pending(context: Context): TripBootRecord? = runCatching {
        val record = BootRecordStore.read(context)?.takeIf { it.armed } ?: return@runCatching null
        val resumable = ResumableTrip.load(context, System.currentTimeMillis(), SystemClock.elapsedRealtime()) != null
        record.takeIf { ResumeOffer.shouldOffer(it, serviceRunning = false, resumable = resumable) }
    }.getOrNull()
}
