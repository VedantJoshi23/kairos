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
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The trip.db migrations (STD-DATABASE rules 1 and 3). v1 -> v2 (FEAT-ALARM-CUSTOMISATION §6):
 * an alarm armed before the update survives it, unchanged, with default content, so it
 * still rings (Law 1). v2 -> v3 (FEAT-ERRAND-TRIP §6): a single-destination trip becomes one
 * stop and its alarms point at it, unchanged. v3 -> v4 (FEAT-COMMUTE-MODE §6; R29): each trip
 * gets its mode's R3 speed cap and each stop its trip mode's arrival default, so nothing
 * rings differently. v4 -> v5 (DISC-DATA-MODEL v1.5.1; DIV-009): every existing alarm is a
 * RADIUS alarm, as every alarm was before. Old tables are created exactly as Room 2.6
 * generated them; opening the database through [TripDatabase.build] runs the migrations and
 * Room's schema validation.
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

    /** v2 as E1 shipped it: the v1 tables plus the four alarm content columns. */
    private fun createV2() {
        createV1()
        SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("ALTER TABLE `alarm` ADD COLUMN `name` TEXT")
            db.execSQL("ALTER TABLE `alarm` ADD COLUMN `description` TEXT")
            db.execSQL("ALTER TABLE `alarm` ADD COLUMN `toneRef` TEXT")
            db.execSQL("ALTER TABLE `alarm` ADD COLUMN `vibrationPattern` TEXT")
            db.execSQL("UPDATE alarm SET name = 'Wake up', toneRef = 'bundled:chime', vibrationPattern = 'HEARTBEAT' WHERE id = 'a1'")
            // An ended trip whose alarm never rang: it migrates too, as a pending stop.
            db.execSQL("INSERT INTO trip VALUES ('t0', 48.85, 2.35, 'Old trip', 'WALK', 0)")
            db.execSQL("INSERT INTO alarm (id, tripId, radiusM, state) VALUES ('b1', 't0', 500.0, 'ARMED')")
            db.version = 2
        }
    }

    @Test
    fun v2SingleDestinationTripsBecomeOneStopWithTheirAlarmsUnchanged() {
        createV2()
        val db = TripDatabase.build(context, name)
        try {
            runBlocking {
                val found = TripStore.load(db)
                assertNotNull("The active trip was lost", found)
                val stored = found!!
                assertEquals("t1", stored.trip.id)
                assertEquals("Dropped pin", stored.trip.label)
                val stop = stored.stops.single()
                assertEquals("stop-t1", stop.id)
                assertEquals("t1", stop.tripId)
                assertEquals(0, stop.ordinal)
                assertEquals("Dropped pin", stop.name)
                assertEquals(51.5, stop.lat, 0.0)
                assertEquals(-0.12, stop.lon, 0.0)
                assertNull(stop.note)
                assertEquals("ARRIVED", stop.state) // a2 had already fired
                assertNull(stop.arrivedAt)
                assertNull(stop.doneAt)
                assertTrue(stored.items.isEmpty())
                val alarms = stored.alarms.sortedBy { it.id }
                assertEquals(listOf("a1" to "ARMED", "a2" to "FIRED"), alarms.map { it.id to it.state })
                assertEquals(listOf(10_000.0, 2_000.0), alarms.map { it.radiusM })
                assertEquals(listOf("stop-t1", "stop-t1"), alarms.map { it.stopId })
                assertEquals("Wake up", alarms[0].name)
                assertEquals("bundled:chime", alarms[0].toneRef)
                assertEquals("HEARTBEAT", alarms[0].vibrationPattern)

                val old = db.dao().stopsFor("t0").single()
                assertEquals("stop-t0", old.id)
                assertEquals("PENDING", old.state)
                assertEquals(listOf("stop-t0"), db.dao().alarmsFor("t0").map { it.stopId })
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun stopsAndChecklistsRoundTripAndAnEditRewritesTheItems() {
        createV2()
        val db = TripDatabase.build(context, name)
        try {
            runBlocking {
                db.dao().deactivate("t1") // the migrated trip; e1 is the one active trip below
                val trip = TripEntity("e1", 1.0, 2.0, "Grocer A", "WALK", active = true)
                val stops = listOf(
                    StopEntity("s2", "e1", 1, "Pharmacy", 1.1, 2.1, null, "PENDING", null, null),
                    StopEntity("s1", "e1", 0, "Grocer A", 1.0, 2.0, "Back door", "ARRIVED", 1_700_000_000_000, null),
                )
                val items = listOf(
                    ChecklistItemEntity("i2", "s1", 1, "eggs", false),
                    ChecklistItemEntity("i1", "s1", 0, "milk", true),
                    ChecklistItemEntity("i3", "s2", 0, "plasters", false),
                )
                val alarms = listOf(
                    AlarmEntity("a1", "e1", 300.0, "FIRED", stopId = "s1"),
                    AlarmEntity("a2", "e1", 500.0, "ARMED", stopId = "s2"),
                )
                TripStore.write(db, StoredTrip(trip, stops, items, alarms))
                val loaded = TripStore.load(db)!!
                assertEquals(listOf("s1", "s2"), loaded.stops.map { it.id })
                assertEquals("Back door", loaded.stops[0].note)
                assertEquals(1_700_000_000_000, loaded.stops[0].arrivedAt)
                assertEquals(listOf("i1", "i2", "i3"), loaded.items.map { it.id })
                assertEquals(listOf(true, false, false), loaded.items.map { it.checked })
                assertEquals(mapOf("a1" to "s1", "a2" to "s2"), loaded.alarms.associate { it.id to it.stopId })

                // Removing an item from the checklist removes its row.
                TripStore.write(db, StoredTrip(trip, stops, items.filter { it.id != "i2" }, alarms))
                assertEquals(listOf("i1", "i3"), TripStore.load(db)!!.items.map { it.id })
            }
        } finally {
            db.close()
        }
    }

    /** v3 as E2 shipped it: v2 plus the stop and checklist tables and alarm.stopId, with a two-stop errand. */
    private fun createV3() {
        createV2()
        SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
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
            db.execSQL("INSERT INTO stop VALUES ('stop-t1', 't1', 0, 'Dropped pin', 51.5, -0.12, NULL, 'ARRIVED', NULL, NULL)")
            db.execSQL("INSERT INTO stop VALUES ('stop-t0', 't0', 0, 'Old trip', 48.85, 2.35, NULL, 'PENDING', NULL, NULL)")
            db.execSQL("UPDATE alarm SET stopId = 'stop-' || tripId")
            // A walking errand from E2, ended, with a checklist.
            db.execSQL("INSERT INTO trip VALUES ('e1', 1.0, 2.0, 'Grocer A', 'WALK', 0)")
            db.execSQL("INSERT INTO stop VALUES ('s1', 'e1', 0, 'Grocer A', 1.0, 2.0, 'Back door', 'PENDING', NULL, NULL)")
            db.execSQL("INSERT INTO stop VALUES ('s2', 'e1', 1, 'Pharmacy', 1.1, 2.1, NULL, 'PENDING', NULL, NULL)")
            db.execSQL("INSERT INTO checklist_item VALUES ('i1', 's1', 0, 'milk', 0)")
            db.execSQL("INSERT INTO alarm (id, tripId, radiusM, state, stopId) VALUES ('e1a', 'e1', 300.0, 'ARMED', 's1')")
            db.execSQL("INSERT INTO alarm (id, tripId, radiusM, state, stopId) VALUES ('e1b', 'e1', 500.0, 'ARMED', 's2')")
            db.version = 3
        }
    }

    @Test
    fun v3TripsGetTheirModesSpeedCapAndArrivalDefaultsWithEverythingElseUnchanged() {
        createV3()
        val db = TripDatabase.build(context, name)
        try {
            runBlocking {
                val stored = TripStore.load(db)!!
                assertEquals("t1", stored.trip.id)
                assertEquals("RAIL", stored.trip.mode)
                assertEquals(50.0, stored.trip.r3SpeedCapMps!!, 0.0)
                val stop = stored.stops.single()
                assertEquals("stop-t1", stop.id)
                assertEquals("ARRIVED", stop.state)
                assertEquals(500.0, stop.arrivalDefaultM!!, 0.0)
                val alarms = stored.alarms.sortedBy { it.id }
                assertEquals(listOf("a1" to "ARMED", "a2" to "FIRED"), alarms.map { it.id to it.state })
                assertEquals(listOf(10_000.0, 2_000.0), alarms.map { it.radiusM })
                assertEquals(listOf("stop-t1", "stop-t1"), alarms.map { it.stopId })
                assertEquals("Wake up", alarms[0].name)
                assertEquals("bundled:chime", alarms[0].toneRef)

                // The walking trips: walking's cap and default, on every stop.
                db.dao().deactivate("t1")
                db.openHelper.writableDatabase.execSQL("UPDATE trip SET active = 1 WHERE id = 'e1'")
                val errand = TripStore.load(db)!!
                assertEquals("e1", errand.trip.id)
                assertEquals(2.5, errand.trip.r3SpeedCapMps!!, 0.0)
                assertEquals(listOf("s1" to 100.0, "s2" to 100.0), errand.stops.map { it.id to it.arrivalDefaultM })
                assertEquals("Back door", errand.stops[0].note)
                assertEquals(listOf("milk"), errand.items.map { it.text })
                assertEquals(mapOf("e1a" to "s1", "e1b" to "s2"), errand.alarms.associate { it.id to it.stopId })
                assertEquals(100.0, db.dao().stopsFor("t0").single().arrivalDefaultM!!, 0.0)
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun aMidTripModeChangeRoundTrips() {
        createV3()
        val db = TripDatabase.build(context, name)
        try {
            runBlocking {
                db.dao().deactivate("t1")
                // Rail -> Walk: the trip says WALK, but keeps rail's cap and the stop rail's default (R29).
                val trip = TripEntity("m1", 1.0, 2.0, "Station", "WALK", active = true, r3SpeedCapMps = 50.0)
                val stops = listOf(StopEntity("m1s", "m1", 0, "Station", 1.0, 2.0, null, "PENDING", null, null, arrivalDefaultM = 500.0))
                val alarms = listOf(AlarmEntity("m1a", "m1", 2_000.0, "ARMED", stopId = "m1s"))
                TripStore.write(db, StoredTrip(trip, stops, emptyList(), alarms))
                val loaded = TripStore.load(db)!!
                assertEquals("WALK", loaded.trip.mode)
                assertEquals(50.0, loaded.trip.r3SpeedCapMps!!, 0.0)
                assertEquals(500.0, loaded.stops.single().arrivalDefaultM!!, 0.0)
            }
        } finally {
            db.close()
        }
    }

    /** v4 as M1b shipped it: v3 plus Trip.r3SpeedCapMps and Stop.arrivalDefaultM, filled from each trip's mode. */
    private fun createV4() {
        createV3()
        SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("ALTER TABLE `trip` ADD COLUMN `r3SpeedCapMps` REAL")
            db.execSQL("ALTER TABLE `stop` ADD COLUMN `arrivalDefaultM` REAL")
            db.execSQL("UPDATE trip SET r3SpeedCapMps = CASE mode WHEN 'RAIL' THEN 50.0 WHEN 'WALK' THEN 2.5 ELSE NULL END")
            db.execSQL("UPDATE stop SET arrivalDefaultM = (SELECT CASE t.mode WHEN 'RAIL' THEN 500.0 WHEN 'WALK' THEN 100.0 ELSE NULL END FROM trip t WHERE t.id = stop.tripId)")
            // A Rail trip changed to Walk mid-trip (M1b), ended.
            db.execSQL("INSERT INTO trip VALUES ('m1', 1.0, 2.0, 'Station', 'WALK', 0, 50.0)")
            db.execSQL("INSERT INTO stop VALUES ('m1s', 'm1', 0, 'Station', 1.0, 2.0, NULL, 'PENDING', NULL, NULL, 500.0)")
            db.execSQL("INSERT INTO alarm (id, tripId, radiusM, state, stopId) VALUES ('m1a', 'm1', 2000.0, 'ARMED', 'm1s')")
            db.version = 4
        }
    }

    @Test
    fun v4AlarmsBecomeRadiusAlarmsWithEverythingElseUnchanged() {
        createV4()
        val db = TripDatabase.build(context, name)
        try {
            runBlocking {
                val stored = TripStore.load(db)!!
                assertEquals("t1", stored.trip.id)
                assertEquals(50.0, stored.trip.r3SpeedCapMps!!, 0.0)
                assertEquals(500.0, stored.stops.single().arrivalDefaultM!!, 0.0)
                val alarms = stored.alarms.sortedBy { it.id }
                assertEquals(listOf("a1" to "ARMED", "a2" to "FIRED"), alarms.map { it.id to it.state })
                assertEquals(listOf(10_000.0, 2_000.0), alarms.map { it.radiusM })
                assertEquals(listOf("stop-t1", "stop-t1"), alarms.map { it.stopId })
                assertEquals("Wake up", alarms[0].name)
                assertEquals(listOf("RADIUS", "RADIUS"), alarms.map { it.triggerMode })
                // Every alarm of every trip, ended ones included.
                for (trip in listOf("t0", "e1", "m1")) {
                    val rows = db.dao().alarmsFor(trip)
                    assertTrue(trip, rows.isNotEmpty())
                    assertTrue(trip, rows.all { it.triggerMode == "RADIUS" })
                }
                assertEquals(500.0, db.dao().stopsFor("m1").single().arrivalDefaultM!!, 0.0)
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun anArmAnywayAlarmsTriggerModeRoundTrips() {
        createV4()
        val db = TripDatabase.build(context, name)
        try {
            runBlocking {
                db.dao().deactivate("t1")
                val trip = TripEntity("r4", 1.0, 2.0, "Station", "RAIL", active = true, r3SpeedCapMps = 50.0)
                val stops = listOf(StopEntity("r4s", "r4", 0, "Station", 1.0, 2.0, null, "PENDING", null, null, arrivalDefaultM = 500.0))
                val alarms = listOf(
                    AlarmEntity("r4a", "r4", 10_000.0, "ARMED", stopId = "r4s", triggerMode = "ARRIVAL"),
                    AlarmEntity("r4b", "r4", 2_000.0, "ARMED", stopId = "r4s", triggerMode = "RADIUS"),
                )
                TripStore.write(db, StoredTrip(trip, stops, emptyList(), alarms))
                val loaded = TripStore.load(db)!!
                assertEquals(mapOf("r4a" to "ARRIVAL", "r4b" to "RADIUS"), loaded.alarms.associate { it.id to it.triggerMode })
                // Reverting to RADIUS is written back.
                TripStore.write(db, StoredTrip(trip, stops, emptyList(), alarms.map { it.copy(triggerMode = "RADIUS") }))
                assertTrue(TripStore.load(db)!!.alarms.all { it.triggerMode == "RADIUS" })
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun stopTextNeverAppearsInTheEntityToString() {
        val texts = listOf(
            StopEntity("s1", "e1", 0, "Grocer A", 51.5, -0.12, "Back door", "PENDING", null, null).toString(),
            ChecklistItemEntity("i1", "s1", 0, "milk", false).toString(),
            TripEntity("e1", 51.5, -0.12, "Grocer A", "WALK", active = true).toString(),
        )
        for (text in texts) {
            assertFalse(text, text.contains("Grocer") || text.contains("Back door") || text.contains("milk") || text.contains("51.5"))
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
