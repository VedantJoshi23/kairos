package io.github.vedantjoshi23.kairos.feature.trip.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode

/**
 * Trip, Stop, ChecklistItem and Alarm in credential-encrypted storage (DISC-DATA-MODEL v1.5.2;
 * one database per context). Since v3 the trip row's position and label are a summary (the
 * next stop); the stops are the truth. [mode] is the trip's current mode.
 */
@Entity(tableName = "trip")
data class TripEntity(
    @PrimaryKey val id: String,
    val lat: Double,
    val lon: Double,
    val label: String,
    val mode: String,
    val active: Boolean,
    /** v4 (R29): R3's speed cap, the highest of every mode used in the trip. Null reads as [mode]'s. */
    val r3SpeedCapMps: Double? = null,
) {
    override fun toString(): String = "TripEntity(id=$id, mode=$mode, active=$active)"
}

/**
 * v3 (FEAT-ERRAND-TRIP §6): one stop of a trip, in the user's order ([ordinal]). Device-only:
 * the name and note are user text and never logged (Law 5). [arrivedAt] and [doneAt] are
 * wall-clock epoch milliseconds.
 */
@Entity(tableName = "stop")
data class StopEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val ordinal: Int,
    val name: String,
    val lat: Double,
    val lon: Double,
    val note: String?,
    val state: String,
    val arrivedAt: Long?,
    val doneAt: Long?,
    /** v4 (R29): R17's default for this stop, captured at arming, only ever raised. Null reads as the trip mode's. */
    val arrivalDefaultM: Double? = null,
) {
    override fun toString(): String = "StopEntity(id=$id, tripId=$tripId, ordinal=$ordinal, state=$state)"
}

/** v3 (FEAT-ERRAND-TRIP §6): one checklist item of a stop, in user order. Device-only, CE only. */
@Entity(tableName = "checklist_item")
data class ChecklistItemEntity(
    @PrimaryKey val id: String,
    val stopId: String,
    val ordinal: Int,
    val text: String,
    val checked: Boolean,
) {
    override fun toString(): String = "ChecklistItemEntity(id=$id, stopId=$stopId, ordinal=$ordinal, checked=$checked)"
}

@Entity(tableName = "alarm")
data class AlarmEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val radiusM: Double,
    val state: String,
    // v2 (FEAT-ALARM-CUSTOMISATION §6): device-only alarm content, never logged (Law 5).
    val name: String? = null,
    val description: String? = null,
    /** `system:<uri>`, `bundled:<id>` or null. */
    val toneRef: String? = null,
    val vibrationPattern: String? = null,
    /** v3: the alarm's own stop (FEAT-ERRAND-TRIP §6). Null only in a row no migration has touched. */
    val stopId: String? = null,
    /**
     * v5 (DISC-DATA-MODEL v1.5.1; DIV-009): `RADIUS`, `ARRIVAL` (a confirmed R4 "Arm anyway"
     * alarm) or, since v1.5.2, `PENDING_ARRIVAL` (an unconfirmed one), which is text in the same
     * column, so no schema change. Null, or anything unknown, reads as `RADIUS`, which never fires
     * later than the radius.
     */
    val triggerMode: String? = null,
) {
    override fun toString(): String =
        "AlarmEntity(id=$id, tripId=$tripId, stopId=$stopId, radiusM=$radiusM, state=$state, triggerMode=$triggerMode)"
}

@Dao
internal interface TripDao {
    @Upsert suspend fun upsertTrip(trip: TripEntity)

    @Upsert suspend fun upsertAlarms(alarms: List<AlarmEntity>)

    @Upsert suspend fun upsertStops(stops: List<StopEntity>)

    @Upsert suspend fun upsertItems(items: List<ChecklistItemEntity>)

    @Query("SELECT * FROM trip WHERE active = 1 LIMIT 1")
    suspend fun activeTrip(): TripEntity?

    @Query("SELECT * FROM alarm WHERE tripId = :tripId")
    suspend fun alarmsFor(tripId: String): List<AlarmEntity>

    @Query("SELECT * FROM stop WHERE tripId = :tripId ORDER BY ordinal")
    suspend fun stopsFor(tripId: String): List<StopEntity>

    @Query(
        "SELECT * FROM checklist_item WHERE stopId IN (SELECT id FROM stop WHERE tripId = :tripId) ORDER BY stopId, ordinal",
    )
    suspend fun itemsFor(tripId: String): List<ChecklistItemEntity>

    @Query("DELETE FROM checklist_item WHERE stopId IN (SELECT id FROM stop WHERE tripId = :tripId)")
    suspend fun deleteItemsFor(tripId: String)

    @Query("UPDATE trip SET active = 0 WHERE id = :tripId")
    suspend fun deactivate(tripId: String)

    // Local erasure (Law 6): every row that does not belong to the armed trip. Each statement
    // names the armed trip's rows to keep, so an armed trip is never touched (Law 1).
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

@Database(
    entities = [TripEntity::class, StopEntity::class, ChecklistItemEntity::class, AlarmEntity::class],
    version = 5,
    exportSchema = false,
)
internal abstract class TripDatabase : RoomDatabase() {
    abstract fun dao(): TripDao

    companion object {
        @Volatile private var instance: TripDatabase? = null

        /**
         * v1 -> v2: the alarm content columns (FEAT-ALARM-CUSTOMISATION §6; STD-DATABASE rules 1
         * and 3). Additive and nullable, so every existing alarm keeps ringing with the defaults.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `alarm` ADD COLUMN `name` TEXT")
                db.execSQL("ALTER TABLE `alarm` ADD COLUMN `description` TEXT")
                db.execSQL("ALTER TABLE `alarm` ADD COLUMN `toneRef` TEXT")
                db.execSQL("ALTER TABLE `alarm` ADD COLUMN `vibrationPattern` TEXT")
            }
        }

        /**
         * v2 -> v3: stops and checklists (FEAT-ERRAND-TRIP §6; STD-DATABASE rules 1 and 3).
         * Additive, with no destructive fallback. Every existing trip becomes one stop with
         * the trip's position and label, with the id TripSession.singleStopId gives it, and
         * each of its alarms points at that stop, unchanged, so it still rings (Law 1). A
         * trip with an alarm that has already fired is marked arrived.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `stop` (`id` TEXT NOT NULL, `tripId` TEXT NOT NULL, `ordinal` INTEGER NOT NULL, " +
                        "`name` TEXT NOT NULL, `lat` REAL NOT NULL, `lon` REAL NOT NULL, `note` TEXT, `state` TEXT NOT NULL, " +
                        "`arrivedAt` INTEGER, `doneAt` INTEGER, PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `checklist_item` (`id` TEXT NOT NULL, `stopId` TEXT NOT NULL, " +
                        "`ordinal` INTEGER NOT NULL, `text` TEXT NOT NULL, `checked` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                )
                db.execSQL("ALTER TABLE `alarm` ADD COLUMN `stopId` TEXT")
                db.execSQL(
                    "INSERT INTO `stop` (`id`, `tripId`, `ordinal`, `name`, `lat`, `lon`, `note`, `state`, `arrivedAt`, `doneAt`) " +
                        "SELECT '$SINGLE_STOP_PREFIX' || t.`id`, t.`id`, 0, t.`label`, t.`lat`, t.`lon`, NULL, " +
                        "CASE WHEN EXISTS (SELECT 1 FROM `alarm` a WHERE a.`tripId` = t.`id` AND a.`state` <> 'ARMED') " +
                        "THEN 'ARRIVED' ELSE 'PENDING' END, NULL, NULL FROM `trip` t",
                )
                db.execSQL("UPDATE `alarm` SET `stopId` = '$SINGLE_STOP_PREFIX' || `tripId`")
            }
        }

        /**
         * v3 -> v4: the mid-trip mode change (FEAT-COMMUTE-MODE §6; DISC-DATA-MODEL v1.5.0; R29;
         * STD-DATABASE rules 1 and 3). Two additive nullable columns, filled from each trip's
         * mode, which is the only mode a v3 trip ever had: Trip.r3SpeedCapMps from
         * TravelMode.maxSpeedMps and Stop.arrivalDefaultM from TravelMode.arrivalDefaultM. Every
         * alarm, and every arrival and R3 distance, is exactly what it was before (Law 1).
         */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `trip` ADD COLUMN `r3SpeedCapMps` REAL")
                db.execSQL("ALTER TABLE `stop` ADD COLUMN `arrivalDefaultM` REAL")
                db.execSQL("UPDATE `trip` SET `r3SpeedCapMps` = ${byMode("`mode`") { it.maxSpeedMps }}")
                db.execSQL(
                    "UPDATE `stop` SET `arrivalDefaultM` = (SELECT ${byMode("t.`mode`") { it.arrivalDefaultM }} " +
                        "FROM `trip` t WHERE t.`id` = `stop`.`tripId`)",
                )
            }
        }

        /**
         * v4 -> v5: Alarm.triggerMode (DISC-DATA-MODEL v1.5.1; DIV-009; STD-DATABASE rules 1 and
         * 3). One additive nullable column, set to RADIUS for every existing alarm: before v5 every
         * alarm fired at its radius, so each fires exactly as it did (Law 1).
         */
        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `alarm` ADD COLUMN `triggerMode` TEXT")
                db.execSQL("UPDATE `alarm` SET `triggerMode` = 'RADIUS'")
            }
        }

        /** A SQL CASE over a mode column; an unknown mode stays NULL and reads as its mode's value. */
        private fun byMode(column: String, value: (TravelMode) -> Double): String =
            TravelMode.entries.joinToString(" ", prefix = "CASE $column ", postfix = " ELSE NULL END") { "WHEN '${it.name}' THEN ${value(it)}" }

        /** Must match TripSession.singleStopId. */
        internal const val SINGLE_STOP_PREFIX = "stop-"

        fun build(context: Context, name: String): TripDatabase =
            Room.databaseBuilder(context.applicationContext, TripDatabase::class.java, name)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()

        /** CE storage: only call after the user has unlocked the device. */
        fun get(context: Context): TripDatabase = instance ?: synchronized(this) {
            instance ?: build(context, "trip.db").also { instance = it }
        }
    }
}

/** A stored trip with its stops (in order), their checklist items and every alarm. */
data class StoredTrip(
    val trip: TripEntity,
    val stops: List<StopEntity>,
    val items: List<ChecklistItemEntity>,
    val alarms: List<AlarmEntity>,
)

/** The data module's public surface: Room stays internal to the module (CE storage, after unlock). */
object TripStore {
    suspend fun activeTrip(context: Context): StoredTrip? = load(TripDatabase.get(context))

    suspend fun save(context: Context, stored: StoredTrip) = write(TripDatabase.get(context), stored)

    internal suspend fun load(db: TripDatabase): StoredTrip? {
        val dao = db.dao()
        val trip = dao.activeTrip() ?: return null
        return StoredTrip(trip, dao.stopsFor(trip.id), dao.itemsFor(trip.id), dao.alarmsFor(trip.id))
    }

    /** One transaction, so a checklist edit is never half written. Items are rewritten whole. */
    internal suspend fun write(db: TripDatabase, stored: StoredTrip) {
        val dao = db.dao()
        db.withTransaction {
            dao.upsertTrip(stored.trip)
            dao.upsertStops(stored.stops)
            dao.deleteItemsFor(stored.trip.id)
            dao.upsertItems(stored.items)
            dao.upsertAlarms(stored.alarms)
        }
    }
}
