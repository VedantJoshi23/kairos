package io.github.vedantjoshi23.kairos

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.trip.data.TripStore
import io.github.vedantjoshi23.kairos.feature.trip.data.bootrecord.BootRecordStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmTriggerMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.ChecklistItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.ItemId
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopDetails
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopId
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPrompt
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.ErrandIntents
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The trip service's errand actions (FEAT-ERRAND-TRIP §3-§4; slice E3), on the real
 * TripService in the real app: a plan of three stops (x, y at A; z at B; w, g at C) starts
 * as one trip with one foreground service; ticks, edits, reorders, Done here, removal and a
 * stop added mid-trip all go through the session, reach the trip card's status, trip.db and
 * the notification text, and keep every other alarm armed (Law 2). An edit the session
 * refuses changes nothing and the trip runs on (Law 1). Removing the last armed stop ends the
 * trip like "End trip" (R2).
 */
@RunWith(AndroidJUnit4::class)
class ErrandServiceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val pkg = context.packageName

    // Far from wherever the emulator says it is, so nothing rings during the test.
    private val base = LatLng(-45.0, 170.0)

    private fun at(kmNorth: Double) = LatLng(base.lat + kmNorth / 111.195, base.lon)

    private fun stop(name: String, kmNorth: Double, vararg items: String, radiusM: Double = 500.0) = StopPlan(
        id = StopId(name),
        name = name,
        position = at(kmNorth),
        alarms = listOf(AlarmPlan(AlarmId("$name-alarm"), radiusM)),
        items = items.map { ChecklistItem(ItemId("$name-$it"), it) },
    )

    private fun eventually(timeoutMs: Long = 15_000, condition: () -> Boolean): Boolean {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (runCatching(condition).getOrDefault(false)) return true
            Thread.sleep(200)
        }
        return runCatching(condition).getOrDefault(false)
    }

    private fun status() = TripService.status.value

    private fun send(intent: Intent) {
        context.startService(intent)
    }

    private fun tripText(): String? = context.getSystemService(NotificationManager::class.java).activeNotifications
        .firstOrNull { it.packageName == pkg && it.notification.extras.getCharSequence(NotificationCompat.EXTRA_TITLE)?.toString() == "Errand trip" }
        ?.notification?.extras?.getCharSequence(NotificationCompat.EXTRA_TEXT)?.toString()

    @Before
    fun grant() {
        val ui = instrumentation.uiAutomation
        ui.grantRuntimePermission(pkg, Manifest.permission.ACCESS_FINE_LOCATION)
        ui.grantRuntimePermission(pkg, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) ui.grantRuntimePermission(pkg, Manifest.permission.POST_NOTIFICATIONS)
    }

    @After
    fun tearDown() {
        if (TripService.active.value) send(Intent(context, TripService::class.java).setAction(TripService.ACTION_END))
        eventually { !TripService.active.value }
    }

    /** Starts the owner's three-stop plan from the foreground, as the plan sheet's Start does (R5). */
    private fun startAbc(scenario: ActivityScenario<MainActivity>) {
        val plan = listOf(stop("A", 5.0, "x", "y"), stop("B", 10.0, "z"), stop("C", 15.0, "w", "g"))
        scenario.onActivity { ContextCompat.startForegroundService(it, ErrandIntents.startPlan(it, TravelMode.WALK, plan)) }
        assertTrue("The errand did not start", eventually { status()?.stops?.size == 3 })
    }

    @Test
    fun aPlanStartsOneTripWithEveryStopArmed() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            startAbc(scenario)
            val s = status()!!
            assertTrue(s.errand)
            assertEquals(TravelMode.WALK, s.mode)
            assertEquals(listOf("A", "B", "C"), s.stops.map { it.name })
            assertEquals(listOf(listOf("x", "y"), listOf("z"), listOf("w", "g")), s.stops.map { st -> st.items.map { it.text } })
            assertEquals("A", s.stops.first { it.id == s.nextStopId }.name)
            assertTrue("every stop's alarm is armed at once", s.stops.all { it.armedRadiiM == listOf(500.0) })
            assertTrue(s.stops.all { it.prompt == StopPrompt.CONFIRM })
            assertTrue(
                "the notification reads 'Errand · 3 stops · next: A'",
                eventually { tripText()?.startsWith("Errand · 3 stops · next: A") == true },
            )
            // trip.db holds the three stops; the DP boot record holds their names only (Invariant 17).
            assertTrue(eventually { runBlocking { TripStore.activeTrip(context) }?.stops?.size == 3 })
            assertTrue(eventually { runBlocking { BootRecordStore.read(context) }?.armedStopLabels == listOf("A", "B", "C") })
        }
    }

    @Test
    fun ticksEditsAndReorderReachTheStatusAndStorage() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            startAbc(scenario)
            send(ErrandIntents.tick(context, "A", "A-x", true))
            assertTrue(eventually { status()!!.stops.first { it.id == "A" }.items.first { it.text == "x" }.checked })

            val edited = StopDetails("Grocer A", "Ask for ripe ones", listOf(ChecklistItem(ItemId("A-x"), "x", true), ChecklistItem(ItemId("A-q"), "q")))
            send(ErrandIntents.editStop(context, "A", edited))
            assertTrue(eventually { status()!!.stops.first { it.id == "A" }.name == "Grocer A" })
            assertEquals(listOf("x", "q"), status()!!.stops.first { it.id == "A" }.items.map { it.text })

            send(ErrandIntents.reorder(context, listOf("C", "A", "B")))
            assertTrue(eventually { status()!!.stops.map { it.id } == listOf("C", "A", "B") })
            assertEquals("C", status()!!.nextStopId)
            assertTrue(eventually { tripText()?.startsWith("Errand · 3 stops · next: C") == true })
            assertTrue("a reorder disarms nothing (Invariant 14)", status()!!.stops.all { it.armedRadiiM == listOf(500.0) })
            assertTrue(eventually { runBlocking { TripStore.activeTrip(context) }?.items?.firstOrNull { it.id == "A-x" }?.checked == true })

            // A refused edit (an order that drops a stop) changes nothing, and the trip runs on.
            send(ErrandIntents.reorder(context, listOf("C", "A")))
            Thread.sleep(500)
            assertTrue(TripService.active.value)
            assertEquals(listOf("C", "A", "B"), status()!!.stops.map { it.id })
        }
    }

    @Test
    fun doneRemoveAndAddMidTrip() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            startAbc(scenario)
            send(ErrandIntents.stopDone(context, "A"))
            assertTrue(eventually { status()!!.stops.first { it.id == "A" }.state == StopState.DONE })
            assertEquals(emptyList<Double>(), status()!!.stops.first { it.id == "A" }.armedRadiiM)
            assertEquals("B", status()!!.nextStopId)

            send(ErrandIntents.removeStop(context, "B"))
            assertTrue(eventually { status()!!.stops.none { it.id == "B" } })
            assertEquals("C", status()!!.nextStopId)
            assertEquals(StopPrompt.END_TRIP, status()!!.stops.first { it.id == "C" }.prompt)

            // "Add stop here?" during the trip, armed under the trip's mode.
            val added = stop("D", 20.0, "milk").copy(alarms = listOf(AlarmPlan(AlarmId("D-alarm"), 800.0, triggerMode = AlarmTriggerMode.RADIUS)))
            send(ErrandIntents.addStop(context, added))
            assertTrue(eventually { status()!!.stops.any { it.id == "D" } })
            assertEquals(listOf(800.0), status()!!.stops.first { it.id == "D" }.armedRadiiM)
            assertEquals(StopPrompt.CONFIRM, status()!!.stops.first { it.id == "C" }.prompt)
            assertTrue(eventually { tripText()?.startsWith("Errand · 3 stops · next: C") == true })

            // Removing the last two armed stops ends the trip (R2), as "End trip" does.
            send(ErrandIntents.removeStop(context, "D"))
            assertTrue(eventually { status()!!.stops.none { it.id == "D" } })
            send(ErrandIntents.removeStop(context, "C"))
            assertTrue("removing the last armed stop ends the trip", eventually { !TripService.active.value })
            assertTrue(eventually { runBlocking { BootRecordStore.read(context) }.let { it == null || !it.armed } })
        }
    }
}
