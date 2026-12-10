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
import androidx.sqlite.db.SupportSQLiteDatabase

/** Trip and Alarm in credential-encrypted storage (DISC-DATA-MODEL; one database per context). */
@Entity(tableName = "trip")
data class TripEntity(
    @PrimaryKey val id: String,
    val lat: Double,
    val lon: Double,
    val label: String,
    val mode: String,
    val active: Boolean,
)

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
) {
    override fun toString(): String = "AlarmEntity(id=$id, tripId=$tripId, radiusM=$radiusM, state=$state)"
}

@Dao
internal interface TripDao {
    @Upsert suspend fun upsertTrip(trip: TripEntity)
    @Upsert suspend fun upsertAlarms(alarms: List<AlarmEntity>)
    @Query("SELECT * FROM trip WHERE active = 1 LIMIT 1") suspend fun activeTrip(): TripEntity?
    @Query("SELECT * FROM alarm WHERE tripId = :tripId") suspend fun alarmsFor(tripId: String): List<AlarmEntity>
    @Query("UPDATE trip SET active = 0 WHERE id = :tripId") suspend fun deactivate(tripId: String)
}

@Database(entities = [TripEntity::class, AlarmEntity::class], version = 2, exportSchema = false)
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

        fun build(context: Context, name: String): TripDatabase =
            Room.databaseBuilder(context.applicationContext, TripDatabase::class.java, name)
                .addMigrations(MIGRATION_1_2)
                .build()

        /** CE storage: only call after the user has unlocked the device. */
        fun get(context: Context): TripDatabase = instance ?: synchronized(this) {
            instance ?: build(context, "trip.db").also { instance = it }
        }
    }
}

/** The data module's public surface: Room stays internal to the module (CE storage, after unlock). */
object TripStore {
    suspend fun activeTrip(context: Context): Pair<TripEntity, List<AlarmEntity>>? {
        val dao = TripDatabase.get(context).dao()
        val trip = dao.activeTrip() ?: return null
        return trip to dao.alarmsFor(trip.id)
    }

    suspend fun save(context: Context, trip: TripEntity, alarms: List<AlarmEntity>) {
        val dao = TripDatabase.get(context).dao()
        dao.upsertTrip(trip)
        dao.upsertAlarms(alarms)
    }
}
