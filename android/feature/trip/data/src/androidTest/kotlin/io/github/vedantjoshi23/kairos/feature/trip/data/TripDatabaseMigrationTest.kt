package io.github.vedantjoshi23.kairos.feature.trip.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmDefaults
import io.github.vedantjoshi23.kairos.feature.trip.domain.BundledTone
import io.github.vedantjoshi23.kairos.feature.trip.domain.ToneRef
import io.github.vedantjoshi23.kairos.feature.trip.domain.VibrationPatternId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The trip.db v1 -> v2 migration (FEAT-ALARM-CUSTOMISATION §6; STD-DATABASE rules 1 and 3):
 * an alarm armed before the update survives it, unchanged, with default content, so it
 * still rings (Law 1). The v1 tables are created exactly as Room 2.6 generated them.
 */
@RunWith(AndroidJUnit4::class)
class TripDatabaseMigrationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "trip-migration-test.db"

    @After
    fun tearDown() {
        context.deleteDatabase(name)
    }

    private fun createV1() {
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `trip` (`id` TEXT NOT NULL, `lat` REAL NOT NULL, `lon` REAL NOT NULL, " +
                    "`label` TEXT NOT NULL, `mode` TEXT NOT NULL, `active` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `alarm` (`id` TEXT NOT NULL, `tripId` TEXT NOT NULL, `radiusM` REAL NOT NULL, " +
                    "`state` TEXT NOT NULL, PRIMARY KEY(`id`))",
            )
            db.execSQL("INSERT INTO trip VALUES ('t1', 51.5, -0.12, 'Dropped pin', 'RAIL', 1)")
            db.execSQL("INSERT INTO alarm VALUES ('a1', 't1', 10000.0, 'ARMED')")
            db.execSQL("INSERT INTO alarm VALUES ('a2', 't1', 2000.0, 'FIRED')")
            db.version = 1
        }
    }

    @Test
    fun v1AlarmsSurviveWithDefaultContentAndTheNewColumnsWork() {
        createV1()
        val db = TripDatabase.build(context, name)
        try {
            runBlocking {
                val dao = db.dao()
                val trip = dao.activeTrip()
                assertNotNull("The active trip was lost", trip)
                assertEquals("Dropped pin", trip!!.label)
                val alarms = dao.alarmsFor(trip.id).sortedBy { it.id }
                assertEquals(listOf("a1" to "ARMED", "a2" to "FIRED"), alarms.map { it.id to it.state })
                assertEquals(listOf(10_000.0, 2_000.0), alarms.map { it.radiusM })
                alarms.forEach {
                    assertNull(it.name)
                    assertNull(it.description)
                    assertNull(it.toneRef)
                    assertNull(it.vibrationPattern)
                }

                dao.upsertAlarms(
                    listOf(alarms[0].copy(name = "Grocer A", description = "Buy milk", toneRef = "bundled:chime", vibrationPattern = "HEARTBEAT")),
                )
                val updated = dao.alarmsFor(trip.id).first { it.id == "a1" }
                assertEquals("Grocer A", updated.name)
                assertEquals("Buy milk", updated.description)
                assertEquals(ToneRef.Bundled(BundledTone.CHIME), ToneRef.parse(updated.toneRef))
                assertEquals(VibrationPatternId.HEARTBEAT, VibrationPatternId.parse(updated.vibrationPattern))
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun alarmTextNeverAppearsInTheEntityToString() {
        val e = AlarmEntity("a1", "t1", 2_000.0, "ARMED", name = "Grocer A", description = "Buy milk", toneRef = "system:content://x")
        val text = e.toString()
        assertFalse(text, text.contains("Grocer") || text.contains("milk") || text.contains("content://"))
    }

    @Test
    fun alarmDefaultsRoundTripAndNeverStoreSilence() = runBlocking {
        AlarmDefaultsStore.set(context, AlarmDefaults(ToneRef.Bundled(BundledTone.BEACON), VibrationPatternId.LONG_BUZZ))
        assertEquals(AlarmDefaults(ToneRef.Bundled(BundledTone.BEACON), VibrationPatternId.LONG_BUZZ), AlarmDefaultsStore.flow(context).first())
        AlarmDefaultsStore.set(context, AlarmDefaults(ToneRef.System(""), VibrationPatternId.HEARTBEAT))
        assertEquals(AlarmDefaults(null, VibrationPatternId.HEARTBEAT), AlarmDefaultsStore.flow(context).first())
        AlarmDefaultsStore.set(context, AlarmDefaults())
        assertEquals(AlarmDefaults(), AlarmDefaultsStore.flow(context).first())
    }
}
