package io.github.vedantjoshi23.kairos.feature.trip.domain

import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Edge cases of the trip state machine and its policies: actions after the end, unknown
 * alarm ids, alarms that are not due, and the policy branches per mode. Keeps
 * feature/trip/domain above the 90% branch-coverage gate (STD-TESTING rule 7; DIV-002).
 */
class TripSessionEdgeCasesTest {
    private val dest = Destination(LatLng(19.0760, 72.8777), "Mumbai Central")
    private val trip = TripId("t1")
    private val wake = AlarmId("wake")
    private val ready = AlarmId("ready")
    private val unknown = AlarmId("nope")

    private fun northOf(km: Double) = LatLng(dest.position.lat + km / 111.195, dest.position.lon)
    private fun fix(km: Double, t: Long) = Fix(northOf(km), 10.0, t, FixSource.NETWORK)
    private fun start(vararg alarms: Pair<AlarmId, Double>, mode: TravelMode = TravelMode.RAIL) =
        TripSession.start(trip, dest, mode, alarms.toList(), nowElapsedMs = 0).first

    private fun List<TripEffect>.raised() = filterIsInstance<TripEffect.Raise>().map { it.alert }

    @Test fun anEndedSessionIgnoresEveryInput() {
        val s = start(wake to 10_000.0)
        s.onFix(fix(5.0, 1_000)) // fires wake
        s.end()
        assertTrue(s.ended)
        assertTrue(s.onFix(fix(0.0, 2_000)).isEmpty())
        assertTrue(s.onTick(TripSession.STALE_AFTER_MS * 2).isEmpty())
        assertTrue(s.snooze(wake, 3_000).isEmpty())
        assertTrue(s.dismiss(wake).isEmpty())
        assertTrue(s.addAlarm(AlarmId("late"), 5_000.0).isEmpty())
        assertEquals(1, s.alarms.size)
        assertFalse(s.bootRecord(null).armed)
    }

    @Test fun unknownAlarmIdsAreIgnored() {
        val s = start(wake to 10_000.0)
        assertTrue(s.snooze(unknown, 0).isEmpty())
        assertTrue(s.dismiss(unknown).isEmpty())
        assertFalse(s.ended)
    }

    @Test fun dismissingAnAlreadyDismissedAlarmDoesNothing() {
        val s = start(wake to 10_000.0, ready to 2_000.0)
        assertEquals(2, s.dismiss(wake).size)
        assertTrue(s.dismiss(wake).isEmpty())
        assertFalse(s.ended)
    }

    @Test fun dismissingAnArmedAlarmThatNeverRangEndsTheTripWhenItIsTheLast() {
        val s = start(wake to 10_000.0)
        val effects = s.dismiss(wake)
        assertTrue(s.ended)
        assertTrue(TripEffect.Publish(TripEvent.TripEnded(trip)) in effects)
        // Nothing was ringing, so the end clears nothing.
        assertTrue(effects.none { it is TripEffect.Clear && it.alert.alarmId != wake })
    }

    @Test fun addingADuplicateAlarmIsRejected() {
        val s = start(wake to 10_000.0)
        assertFailsWith<IllegalArgumentException> { s.addAlarm(wake, 5_000.0) }
    }

    @Test fun aSnoozeThatIsNotYetDueDoesNotReRing() {
        val s = start(wake to 10_000.0, ready to 2_000.0)
        s.onFix(fix(5.0, 1_000))
        s.snooze(wake, 1_000)
        val early = s.onTick(1_000 + TripSession.SNOOZE_MS - 1)
        assertTrue(early.raised().none { it.alarmId == wake })
        assertEquals(AlarmState.SNOOZED, s.alarms.first { it.id == wake }.state)
        assertTrue(s.hasActiveAlarm)
    }

    @Test fun noLocationLossAlertWhenNoAlarmIsStillArmed() {
        val s = start(wake to 10_000.0)
        s.onFix(fix(5.0, 1_000)) // wake fires; nothing is armed any more
        val effects = s.onTick(1_000 + TripSession.LOCATION_LOSS_GRACE_MS * 10)
        assertTrue(effects.raised().none { it.kind == AlertKind.LOCATION_LOST })
    }

    @Test fun locationLossUsesEachModesSpeedCap() {
        // Walking 2.5 m/s for 100 s covers 250 m: from 1.3 km the estimate stays outside a 1 km radius.
        val walk = start(wake to 1_000.0, mode = TravelMode.WALK)
        walk.onFix(fix(1.3, 0))
        assertTrue(walk.onTick(100_000).raised().none { it.kind == AlertKind.LOCATION_LOST })
        // By rail (50 m/s) the same 100 s could cover 5 km, so the estimate is inside: alert.
        val rail = start(wake to 1_000.0, mode = TravelMode.RAIL)
        rail.onFix(fix(1.3, 0))
        assertTrue(rail.onTick(100_000).raised().any { it.kind == AlertKind.LOCATION_LOST })
        // Cycling and road caps sit in between.
        assertEquals(9.0, TravelMode.CYCLE.maxSpeedMps)
        assertEquals(36.0, TravelMode.ROAD.maxSpeedMps)
    }

    @Test fun progressSmallerThanEpsilonDoesNotResetStaleness() {
        val s = start(wake to 2_000.0)
        s.onFix(fix(30.0, 0))
        s.onFix(fix(29.95, 1_000)) // 50 m closer: below the 100 m epsilon
        assertEquals(0, s.lastProgressElapsedMs)
        s.onFix(fix(29.8, 2_000)) // 200 m closer than the last progress point
        assertEquals(2_000, s.lastProgressElapsedMs)
    }

    @Test fun staleTripIsNotPromptedOnceEveryAlarmIsDismissed() {
        val s = start(wake to 10_000.0, ready to 2_000.0)
        s.dismiss(wake)
        s.dismiss(ready)
        assertTrue(s.ended)
        assertTrue(s.onTick(TripSession.STALE_AFTER_MS).isEmpty())
    }

    @Test fun restoreKeepsArmedAndDismissedAlarmsAsTheyWere() {
        val alarms = listOf(
            Alarm(wake, 10_000.0, AlarmState.DISMISSED),
            Alarm(ready, 2_000.0, AlarmState.ARMED),
        )
        val (s, effects) = TripSession.restore(trip, dest, TravelMode.ROAD, alarms, 0)
        assertTrue(effects.raised().isEmpty())
        assertEquals(alarms, s.alarms)
        assertNull(s.lastFix)
        assertNull(s.lastKnownDistanceM)
    }

    @Test fun acknowledgingEachNonArrivalKindClearsIt() {
        val s = start(wake to 10_000.0)
        for (kind in listOf(AlertKind.LOCATION_LOST, AlertKind.TRIP_INTERRUPTED, AlertKind.STALE_TRIP_PROMPT)) {
            assertEquals(listOf<TripEffect>(TripEffect.Clear(Alert(kind, trip))), s.acknowledge(kind))
        }
    }

    @Test fun bootRecordCarriesStatesAndHeartbeatButNoCoordinates() {
        val s = start(wake to 10_000.0, ready to 2_000.0)
        s.onFix(fix(5.0, 1_000))
        val hb = Heartbeat(atWallMs = 42, elapsedMs = 7, bootCount = 3)
        val r = s.bootRecord(hb)
        assertEquals(TripBootRecord("t1", true, "Mumbai Central", listOf("FIRED", "ARMED"), hb), r)
    }

    @Test fun arrivalDistanceFallsBackToTheModeDefaultWithNoActiveAlarm() {
        val dismissed = listOf(Alarm(wake, 200.0, AlarmState.DISMISSED))
        assertEquals(TravelMode.WALK.arrivalDefaultM, ArrivalPolicy.arrivalDistanceM(TravelMode.WALK, dismissed))
        assertEquals(TravelMode.CYCLE.arrivalDefaultM, ArrivalPolicy.arrivalDistanceM(TravelMode.CYCLE, emptyList()))
        assertEquals(200.0, ArrivalPolicy.arrivalDistanceM(TravelMode.ROAD, listOf(Alarm(wake, 200.0))))
    }

    @Test fun radiusValidityBoundsAreInclusive() {
        assertTrue(RadiusPolicy.isValid(RadiusPolicy.MIN_M))
        assertTrue(RadiusPolicy.isValid(RadiusPolicy.MAX_M))
        assertFalse(RadiusPolicy.isValid(RadiusPolicy.MIN_M - 1))
        assertFalse(RadiusPolicy.isValid(RadiusPolicy.MAX_M + 1))
    }

    @Test fun cycleSuggestionsStayWithinTheirBand() {
        assertEquals(3_000.0, RadiusPolicy.suggest(100_000.0, TravelMode.CYCLE))
        assertEquals(500.0, RadiusPolicy.suggest(2_000.0, TravelMode.CYCLE))
        assertEquals(1_500.0, RadiusPolicy.suggest(3_000.0, TravelMode.RAIL)) // half the trip caps the band floor
    }

    @Test fun preflightWithEverythingMissingBlocksOnEachItemInOrder() {
        val nothing = PreflightInput(
            disclosureRecorded = false, locationPermissionGranted = false, systemLocationOn = false,
            fixSourceAvailable = false, preciseGranted = false, reportedAccuracyM = 50.0,
            notificationsGranted = false, alarmVolume = 0, alarmVolumeMax = 16, fullScreenIntentAvailable = false,
            smallestRadiusM = 2_000.0, unplayableToneAlarms = listOf("2 km alarm"),
        )
        val findings = Preflight.check(nothing)
        assertEquals(PreflightItem.entries.toList(), findings.map { it.item })
        // A reported 50 m accuracy is fine for a 2 km radius: precision only warns.
        assertEquals(Severity.WARN, findings.first { it.item == PreflightItem.PRECISION }.severity)
        assertFalse(Preflight.canStart(findings))
    }
}
