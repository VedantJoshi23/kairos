package io.github.vedantjoshi23.kairos.feature.trip.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.room.Dao
import androidx.room.Query
import androidx.room.withTransaction
import io.github.vedantjoshi23.kairos.feature.trip.data.bootrecord.BootRecordStore
import io.github.vedantjoshi23.kairos.feature.trip.data.bootrecord.TripBootRecordProto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Local erasure queries (Law 6). Every statement names the armed trip's rows to keep, so an armed
 * trip is never touched (Law 1). Kept apart from [TripDao], which stays within its size limit.
 */
@Dao
internal interface TripErasureDao {
    @Query("SELECT COUNT(*) FROM trip WHERE active = 1")
    suspend fun armedCount(): Int

    @Query(
        "DELETE FROM checklist_item WHERE stopId NOT IN " +
            "(SELECT s.id FROM stop s WHERE s.tripId IN (SELECT id FROM trip WHERE active = 1))",
    )
    suspend fun deleteEndedItems()

    @Query("DELETE FROM alarm WHERE tripId NOT IN (SELECT id FROM trip WHERE active = 1)")
    suspend fun deleteEndedAlarms()

    @Query("DELETE FROM stop WHERE tripId NOT IN (SELECT id FROM trip WHERE active = 1)")
    suspend fun deleteEndedStops()

    @Query("DELETE FROM trip WHERE active = 0")
    suspend fun deleteEndedTrips()

    /** Rows left that belong to no armed trip; zero confirms the erasure. */
    @Query(
        "SELECT (SELECT COUNT(*) FROM trip WHERE active = 0) + " +
            "(SELECT COUNT(*) FROM stop WHERE tripId NOT IN (SELECT id FROM trip WHERE active = 1)) + " +
            "(SELECT COUNT(*) FROM alarm WHERE tripId NOT IN (SELECT id FROM trip WHERE active = 1)) + " +
            "(SELECT COUNT(*) FROM checklist_item WHERE stopId NOT IN " +
            "(SELECT s.id FROM stop s WHERE s.tripId IN (SELECT id FROM trip WHERE active = 1)))",
    )
    suspend fun endedRows(): Int
}

/**
 * Local erasure of BC1's data (Law 6; FEAT-LOCAL-ERASURE). Every operation is idempotent and
 * returns true only when it has confirmed that its part is empty. None of them can touch an
 * armed trip (Law 1): each statement and each update names what it keeps, so a trip armed
 * while an erasure runs is left whole and the part reports "not confirmed".
 */
object TripErasure {
    /** True while a trip is armed: an active trip row, or an armed boot record (an interrupted trip). */
    suspend fun tripArmed(context: Context): Boolean =
        TripDatabase.get(context).erasureDao().armedCount() > 0 || BootRecordStore.read(context)?.armed == true

    /** Deletes every ended trip with its stops, notes, checklists and alarms, then compacts the file. */
    suspend fun deleteEndedTrips(context: Context): Boolean {
        val db = TripDatabase.get(context)
        val dao = db.erasureDao()
        db.withTransaction {
            dao.deleteEndedItems()
            dao.deleteEndedAlarms()
            dao.deleteEndedStops()
            dao.deleteEndedTrips()
        }
        compact(db)
        return dao.endedRows() == 0
    }

    /** The end-of-trip summary card's store (stop names, unticked items). */
    suspend fun clearSummary(context: Context): Boolean {
        TripSummaryStore.clear(context)
        return TripSummaryStore.flow(context).first() == null
    }

    /** The device-protected TripBootRecord, unless it is armed (then nothing changes and this is false). */
    suspend fun clearBootRecord(context: Context): Boolean {
        BootRecordStore.get(context).updateData { if (it.armed) it else TripBootRecordProto() }
        return BootRecordStore.read(context) == null
    }

    /** Alarm defaults, the lock-screen switch and the commute mode. */
    suspend fun resetSettings(context: Context): Boolean {
        val trip = context.applicationContext.tripSettings
        trip.edit { it.clear() }
        return AlarmDefaultsStore.reset(context) && trip.data.first().asMap().isEmpty()
    }

    /**
     * Folds the write-ahead log into the file and rewrites it, so deleted rows do not linger in
     * free pages. Best effort: the rows are already gone, and a reader holding the file can make it fail.
     */
    private suspend fun compact(db: TripDatabase) = withContext(Dispatchers.IO) {
        runCatching {
            val sqlite = db.openHelper.writableDatabase
            sqlite.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
            sqlite.execSQL("VACUUM")
        }
    }
}
