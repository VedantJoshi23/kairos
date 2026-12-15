package io.github.vedantjoshi23.kairos.feature.location.data

import android.util.Log
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Secure deletion for an erasable database (Law 6; FEAT-LOCAL-ERASURE v1.1.0 section 3, DIV-024
 * item 1). With `secure_delete` on, SQLite zeroes freed pages, so a deleted row's bytes do not
 * linger in the file. The setting is per connection; Room writes on its one primary connection,
 * which this callback sets on open.
 */
internal object SecureDelete {
    private const val TAG = "KairosErasure"
    private const val ATTEMPTS = 3
    private const val RETRY_MS = 200L

    val onOpen = object : RoomDatabase.Callback() {
        override fun onOpen(db: SupportSQLiteDatabase) {
            db.query("PRAGMA secure_delete = ON").use { it.moveToFirst() }
        }
    }

    /**
     * Folds the write-ahead log into the file and truncates it, so deleted pages are not left in
     * the log. True only when SQLite reports `busy` = 0; retried 3 times, 200 ms apart. Then a
     * best-effort VACUUM, whose failure is logged by [part] only (Law 5).
     */
    suspend fun checkpointAndCompact(db: SupportSQLiteDatabase, part: String): Boolean = withContext(Dispatchers.IO) {
        var done = false
        repeat(ATTEMPTS) { attempt ->
            if (!done) {
                done = runCatching { db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() && it.getInt(0) == 0 } }
                    .getOrDefault(false)
                if (!done && attempt < ATTEMPTS - 1) delay(RETRY_MS)
            }
        }
        runCatching { db.execSQL("VACUUM") }.onFailure { Log.w(TAG, "compaction of $part was not done") }
        done
    }
}
