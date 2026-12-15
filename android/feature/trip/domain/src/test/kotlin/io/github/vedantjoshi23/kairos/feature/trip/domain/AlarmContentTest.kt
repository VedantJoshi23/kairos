package io.github.vedantjoshi23.kairos.feature.trip.domain

import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** FEAT-ALARM-CUSTOMISATION; R28; DOM-TRIP Invariant 16 (STD-TESTING rules 1 and 6). */
class AlarmContentTest {
    private val phoneTone = ToneRef.System("content://media/internal/audio/media/42")
    private val beacon = ToneRef.Bundled(BundledTone.BEACON)

    // ---------------------------------------------------------------- ToneRef

    @Test fun toneRefsRoundTripThroughTheirStoredForm() {
        assertEquals("system:content://media/internal/audio/media/42", phoneTone.encoded)
        assertEquals("bundled:beacon", beacon.encoded)
        assertEquals(phoneTone, ToneRef.parse(phoneTone.encoded))
        assertEquals(beacon, ToneRef.parse(beacon.encoded))
        BundledTone.entries.forEach { assertEquals(ToneRef.Bundled(it), ToneRef.parse("bundled:${it.id}")) }
    }

    @Test fun unreadableSilentOrUnknownReferencesMeanNoChoice() {
        assertNull(ToneRef.parse(null))
        assertNull(ToneRef.parse(""))
        assertNull(ToneRef.parse("system:"), "a silent pick is never a tone")
        assertNull(ToneRef.parse("system:   "))
        assertNull(ToneRef.parse("bundled:nope"))
        assertNull(ToneRef.parse("file:///sdcard/tone.ogg"))
    }

    @Test fun aBlankSystemUriIsSilent() {
        assertTrue(ToneRef.System("").isSilent)
        assertTrue(ToneRef.System(" ").isSilent)
        assertFalse(phoneTone.isSilent)
    }

    // ---------------------------------------------------------------- Bundled tones (Law 11, R28)

    @Test fun atLeastThreeBundledTonesCanBeChosenAndNoneIsSilent() {
        val choices = BundledTone.choices
        assertTrue(choices.size >= 3)
        assertTrue(BundledTone.FALLBACK in choices)
        assertFalse(BundledTone.LOCATION_LOST in choices, "the R3 tone is fixed, never offered")
        choices.forEach {
            assertFalse(it.label.contains("silent", ignoreCase = true))
            assertFalse(it.label.equals("none", ignoreCase = true))
        }
        assertEquals(BundledTone.entries.size, BundledTone.entries.map { it.id }.toSet().size)
        assertEquals(BundledTone.KAIROS, BundledTone.byId("kairos"))
        assertNull(BundledTone.byId("silent"))
    }

    // ---------------------------------------------------------------- Vibration (Law 14)

    @Test fun everyVibrationPatternRepeatsAndNoneIsOff() {
        VibrationPatternId.entries.forEach { p ->
            assertTrue(VibrationPatternId.REPEAT_INDEX in p.timingsMs.indices, "${p.name} must repeat")
            val on = p.timingsMs.filterIndexed { i, _ -> i % 2 == 1 }
            assertTrue(on.isNotEmpty() && on.all { it > 0 }, "${p.name} must buzz")
            assertTrue(p.timingsMs.all { it >= 0 })
            assertFalse(p.label.contains("off", ignoreCase = true))
            assertTrue(p.description.isNotBlank(), "every pattern has a content description")
        }
        assertEquals(listOf("Strong pulse", "Long buzz", "Heartbeat"), VibrationPatternId.entries.map { it.label })
        assertEquals(VibrationPatternId.STRONG_PULSE, VibrationPatternId.DEFAULT)
    }

    @Test fun unknownVibrationNamesFallBackToTheDefaultNeverOff() {
        assertEquals(VibrationPatternId.HEARTBEAT, VibrationPatternId.parse("HEARTBEAT"))
        assertEquals(VibrationPatternId.DEFAULT, VibrationPatternId.parse(null))
        assertEquals(VibrationPatternId.DEFAULT, VibrationPatternId.parse("OFF"))
    }

    // ---------------------------------------------------------------- Name and description

    @Test fun nameAndDescriptionAreTrimmedCappedAndBlankMeansUnset() {
        val long = AlarmContent.of("x".repeat(60), "y".repeat(200), beacon, VibrationPatternId.LONG_BUZZ)
        assertEquals(AlarmContent.NAME_MAX, long.name!!.length)
        assertEquals(AlarmContent.DESCRIPTION_MAX, long.description!!.length)
        assertEquals(beacon, long.tone)
        assertEquals(VibrationPatternId.LONG_BUZZ, long.vibration)

        val blank = AlarmContent.of("   ", "", null, VibrationPatternId.DEFAULT)
        assertNull(blank.name)
        assertNull(blank.description)
        assertEquals(AlarmContent(), AlarmContent.of(null, null, null, VibrationPatternId.DEFAULT))
        assertEquals("Grocer A", AlarmContent.of("  Grocer A ", null, null, VibrationPatternId.DEFAULT).name)
    }

    @Test fun aSilentToneIsNeverStoredAsAChoice() {
        assertNull(AlarmContent.of(null, null, ToneRef.System(""), VibrationPatternId.DEFAULT).tone)
        assertEquals(phoneTone, AlarmContent.of(null, null, phoneTone, VibrationPatternId.DEFAULT).tone)
    }

    @Test fun theDefaultNameIsTheRadius() {
        assertEquals("2 km alarm", AlarmContent.defaultName(2_000.0))
        assertEquals("800 m alarm", AlarmContent.defaultName(800.0))
    }

    @Test fun textNeverAppearsInToString() {
        val secret = AlarmContent.of("Grocer A", "Buy milk", phoneTone, VibrationPatternId.HEARTBEAT)
        val text = secret.toString()
        assertFalse(text.contains("Grocer"))
        assertFalse(text.contains("milk"))
        assertFalse(text.contains("content://"))
        assertTrue(text.contains("HEARTBEAT"))
        assertTrue(AlarmContent().toString().contains("default"))
        assertTrue(AlarmContent().toString().contains("none"))

        val ring = AlarmRing.of(Alarm(AlarmId("a"), 2_000.0, content = secret), "Home")
        assertFalse(ring.toString().contains("Grocer"))
        assertFalse(ring.toString().contains("Home"))
    }

    // ---------------------------------------------------------------- Ring text

    @Test fun theRingTitleIsTheAlarmNameAndTheStopName() {
        val named = AlarmRing.of(Alarm(AlarmId("a"), 2_000.0, content = AlarmContent.of("Grocer A", "Buy milk", beacon, VibrationPatternId.HEARTBEAT)), "Market")
        assertEquals("Grocer A · Market", named.title)
        assertEquals("Buy milk", named.description)
        assertEquals(beacon, named.tone)
        assertEquals(VibrationPatternId.HEARTBEAT, named.vibration)
        assertEquals(2_000.0, named.radiusM)

        val plain = AlarmRing.of(Alarm(AlarmId("b"), 10_000.0), "Dropped pin")
        assertEquals("10 km alarm · Dropped pin", plain.title)
        assertNull(plain.description)
        assertNull(plain.tone)
    }

    // ---------------------------------------------------------------- Resolution (R28)

    @Test fun theToneResolvesAlarmThenStopThenAppThenBundledFallback() {
        val stop = ToneRef.Bundled(BundledTone.CHIME)
        val app = ToneRef.System("content://app/default")
        assertEquals(phoneTone, TonePolicy.resolve(phoneTone, stop, app))
        assertEquals(stop, TonePolicy.resolve(null, stop, app))
        assertEquals(app, TonePolicy.resolve(null, null, app))
        assertEquals(ToneRef.FALLBACK, TonePolicy.resolve(null, null, null))
        // A silent choice anywhere is skipped, never played.
        assertEquals(app, TonePolicy.resolve(ToneRef.System(""), null, app))
        assertEquals(ToneRef.FALLBACK, TonePolicy.resolve(ToneRef.System(""), ToneRef.System(" "), ToneRef.System("")))
    }

    @Test fun everyRingingChainEndsWithTheBundledFallback() {
        val defaults = AlarmDefaults(tone = ToneRef.System("content://app/default"), vibration = VibrationPatternId.LONG_BUZZ)
        val ring = AlarmRing.of(Alarm(AlarmId("a"), 2_000.0, content = AlarmContent(tone = phoneTone, vibration = VibrationPatternId.HEARTBEAT)), "Home")

        val arrival = assertNotNull(TonePolicy.ringFor(AlertKind.ARRIVAL, ring, null, defaults))
        assertEquals(listOf(phoneTone, ToneRef.FALLBACK), arrival.tones)
        assertEquals(VibrationPatternId.HEARTBEAT, arrival.vibration)

        // No ring content: the app defaults apply.
        val bare = assertNotNull(TonePolicy.ringFor(AlertKind.ARRIVAL, null, null, defaults))
        assertEquals(listOf(defaults.tone!!, ToneRef.FALLBACK), bare.tones)
        assertEquals(VibrationPatternId.LONG_BUZZ, bare.vibration)

        // Nothing chosen anywhere: the fallback alone, not twice.
        val nothing = assertNotNull(TonePolicy.ringFor(AlertKind.ARRIVAL, null, null, AlarmDefaults()))
        assertEquals(listOf(ToneRef.FALLBACK), nothing.tones)
        assertEquals(VibrationPatternId.DEFAULT, nothing.vibration)

        assertNull(TonePolicy.ringFor(AlertKind.STALE_TRIP_PROMPT, ring, null, defaults))
    }

    @Test fun locationLostAndInterruptedKeepFixedDistinctTones() {
        val custom = AlarmDefaults(tone = ToneRef.Bundled(BundledTone.CHIME), vibration = VibrationPatternId.HEARTBEAT)
        val lost = assertNotNull(TonePolicy.ringFor(AlertKind.LOCATION_LOST, null, ToneRef.Bundled(BundledTone.BEACON), custom))
        val interrupted = assertNotNull(TonePolicy.ringFor(AlertKind.TRIP_INTERRUPTED, null, ToneRef.Bundled(BundledTone.BEACON), custom))
        assertEquals(ToneRef.Bundled(BundledTone.LOCATION_LOST), lost.tones.first())
        assertEquals(ToneRef.System(ToneRef.SYSTEM_DEFAULT_ALARM_URI), interrupted.tones.first())
        assertEquals(ToneRef.FALLBACK, lost.tones.last())
        assertEquals(ToneRef.FALLBACK, interrupted.tones.last())
        // Neither follows the user's choices, and they differ from each other and from the arrival default.
        assertEquals(VibrationPatternId.STRONG_PULSE, lost.vibration)
        assertEquals(VibrationPatternId.STRONG_PULSE, interrupted.vibration)
        val arrivalDefault = TonePolicy.ringFor(AlertKind.ARRIVAL, null, null, AlarmDefaults())!!.tones.first()
        assertEquals(3, setOf(lost.tones.first(), interrupted.tones.first(), arrivalDefault).size)
    }

    @Test fun aRingSpecMustEndWithTheFallback() {
        assertFailsWith<IllegalArgumentException> { RingSpec(emptyList(), VibrationPatternId.DEFAULT) }
        assertFailsWith<IllegalArgumentException> { RingSpec(listOf(phoneTone), VibrationPatternId.DEFAULT) }
        RingSpec(listOf(phoneTone, ToneRef.FALLBACK), VibrationPatternId.DEFAULT)
    }

    @Test fun theFallbackFitsTheDecisionToRingBudget() {
        assertTrue(TonePolicy.PREPARE_TIMEOUT_MS < TonePolicy.SWITCH_BUDGET_MS)
        assertEquals(2_000L, TonePolicy.SWITCH_BUDGET_MS)
    }

    // ---------------------------------------------------------------- The session carries the content

    private val trip = TripId("t")
    private val dest = Destination(LatLng(51.5, -0.12), "Market")
    private val near = Fix(LatLng(51.5, -0.12), 5.0, 10_000, FixSource.GPS)

    @Test fun anArrivalAlertCarriesTheAlarmsContentButKeepsItsIdentity() {
        val wake = AlarmId("wake")
        val content = AlarmContent.of("Grocer A", "Buy milk", beacon, VibrationPatternId.HEARTBEAT)
        val (s, _) = TripSession.start(trip, dest, TravelMode.WALK, listOf(wake to 2_000.0), 0, mapOf(wake to content))
        assertEquals(content, s.alarms.single().content)

        val raised = s.onFix(near).filterIsInstance<TripEffect.Raise>().single().alert
        assertEquals(Alert(AlertKind.ARRIVAL, trip, wake), raised, "the ring is not part of identity")
        val ring = assertNotNull(raised.ring)
        assertEquals("Grocer A · Market", ring.title)
        assertEquals("Buy milk", ring.description)
        assertEquals(beacon, ring.tone)

        // Snooze and re-ring keep the content.
        s.snooze(wake, 20_000)
        val again = s.onTick(20_000 + TripSession.SNOOZE_MS).filterIsInstance<TripEffect.Raise>().single().alert
        assertEquals("Grocer A · Market", again.ring?.title)
        assertNull(Alert(AlertKind.ARRIVAL, trip, wake).ring)
    }

    @Test fun alarmsWithoutContentGetDefaultsAndRestoreKeepsContent() {
        val a = AlarmId("a")
        val b = AlarmId("b")
        val (s, _) = TripSession.start(trip, dest, TravelMode.RAIL, listOf(a to 10_000.0), 0)
        assertEquals(AlarmContent(), s.alarms.single().content)
        s.addAlarm(b, 2_000.0, AlarmContent.of("Last stop", null, null, VibrationPatternId.LONG_BUZZ))
        assertEquals("Last stop", s.alarms.last().content.name)

        val stored = listOf(Alarm(a, 10_000.0, AlarmState.FIRED, content = AlarmContent.of("Wake", "Get up", null, VibrationPatternId.DEFAULT)))
        val (_, effects) = TripSession.restore(trip, dest, TravelMode.RAIL, stored, 0)
        val reRing = effects.filterIsInstance<TripEffect.Raise>().single().alert
        assertEquals("Wake · Market", reRing.ring?.title)
        assertEquals("Get up", reRing.ring?.description)
    }

    @Test fun theBootRecordNeverHoldsAlarmText() {
        val wake = AlarmId("wake")
        val (s, _) = TripSession.start(
            trip,
            dest,
            TravelMode.WALK,
            listOf(wake to 2_000.0),
            0,
            mapOf(wake to AlarmContent.of("Secret name", "Secret note", null, VibrationPatternId.DEFAULT)),
        )
        val record = s.bootRecord(null).toString()
        assertFalse(record.contains("Secret"))
    }

    // ---------------------------------------------------------------- Pre-flight tone check (R26, R28)

    @Test fun anUnplayableToneWarnsAndNeverBlocks() {
        val ok = PreflightInput(
            disclosureRecorded = true, locationPermissionGranted = true, systemLocationOn = true,
            fixSourceAvailable = true, preciseGranted = true, reportedAccuracyM = 8.0,
            notificationsGranted = true, alarmVolume = 16, alarmVolumeMax = 16, fullScreenIntentAvailable = true,
            smallestRadiusM = 2_000.0,
        )
        assertEquals(emptyList(), Preflight.check(ok))
        val findings = Preflight.check(ok.copy(unplayableToneAlarms = listOf("Grocer A")))
        assertEquals(listOf(PreflightFinding(PreflightItem.ALARM_TONE, Severity.WARN, listOf("Grocer A"))), findings)
        assertTrue(Preflight.canStart(findings))
    }
}
