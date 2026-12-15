package io.github.vedantjoshi23.kairos.feature.location.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentApi
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentKind
import io.github.vedantjoshi23.kairos.feature.location.api.DisclosureVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ConsentRecord, device-only, every kind with withdrawal (Law 12; DISC-DATA-MODEL v1.1.0).
 * [disclosureVersion] is the wording shown ([DisclosureVersion]); rows from before v2 of this
 * database were the first wording (FEAT-LOCATION-CONSENT v1.1.0 §3).
 */
@Entity(tableName = "consent_record")
data class ConsentRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val shownAtMs: Long,
    val granted: Boolean,
    val withdrawnAtMs: Long?,
    val appVersion: String,
    @ColumnInfo(defaultValue = "1") val disclosureVersion: Int = DisclosureVersion.FIRST,
)

@Dao
interface ConsentDao {
    @Insert suspend fun insert(record: ConsentRecordEntity)

    @Query("SELECT * FROM consent_record WHERE kind = :kind ORDER BY shownAtMs DESC, id DESC LIMIT 1")
    suspend fun latest(kind: String): ConsentRecordEntity?

    @Query("UPDATE consent_record SET withdrawnAtMs = :at WHERE kind = :kind AND withdrawnAtMs IS NULL")
    suspend fun withdraw(kind: String, at: Long)

    @Query("DELETE FROM consent_record")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM consent_record")
    suspend fun count(): Int
}

@Database(entities = [ConsentRecordEntity::class], version = 2, exportSchema = false)
abstract class LocationDatabase : RoomDatabase() {
    abstract fun consent(): ConsentDao

    companion object {
        /** v1 → v2: every existing consent was given on the first disclosure wording. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE consent_record ADD COLUMN disclosureVersion INTEGER NOT NULL DEFAULT 1")
            }
        }
    }
}

@Singleton
class ConsentStore @Inject constructor(@ApplicationContext context: Context) : ConsentApi {
    private val db by lazy {
        Room.databaseBuilder(context.applicationContext, LocationDatabase::class.java, "location.db")
            .addMigrations(LocationDatabase.MIGRATION_1_2)
            .build()
    }
    private val version = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    }.getOrDefault("?")

    override suspend fun record(kind: ConsentKind, granted: Boolean) {
        db.consent().insert(ConsentRecordEntity(kind = kind.name, shownAtMs = System.currentTimeMillis(), granted = granted, withdrawnAtMs = null, appVersion = version, disclosureVersion = DisclosureVersion.CURRENT))
    }

    override suspend fun withdraw(kind: ConsentKind) {
        db.consent().withdraw(kind.name, System.currentTimeMillis())
    }

    override suspend fun eraseAll(): Boolean {
        db.consent().deleteAll()
        // Folds the log into the file and rewrites it so deleted rows do not linger; best effort.
        withContext(Dispatchers.IO) {
            runCatching {
                val sqlite = db.openHelper.writableDatabase
                sqlite.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
                sqlite.execSQL("VACUUM")
            }
        }
        return db.consent().count() == 0
    }

    override suspend fun isInForce(kind: ConsentKind): Boolean =
        db.consent().latest(kind.name)?.let { it.granted && it.withdrawnAtMs == null } ?: false

    override suspend fun inForceVersion(kind: ConsentKind): Int? =
        db.consent().latest(kind.name)?.takeIf { it.granted && it.withdrawnAtMs == null }?.disclosureVersion

    override suspend fun recordedAtMillis(kind: ConsentKind): Long? =
        db.consent().latest(kind.name)?.takeIf { it.granted && it.withdrawnAtMs == null }?.shownAtMs
}
