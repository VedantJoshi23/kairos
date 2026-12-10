package io.github.vedantjoshi23.kairos.feature.trip.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** FEAT-COMMUTE-MODE §3: hint text snapshots (STD-TESTING rule 1), and no time or ETA in any hint (Law 2). */
class ModeHintsTest {
    @Test
    fun labelsAndStoredValues() {
        assertEquals(listOf("Walk", "Cycle", "Road", "Rail"), TravelMode.entries.map { ModeHints.label(it) })
        TravelMode.entries.forEach { assertEquals(it, ModeHints.parse(it.name)) }
        assertNull(ModeHints.parse(null))
        assertNull(ModeHints.parse("BOAT"))
    }

    @Test
    fun buttonDescription() {
        assertEquals("Travel mode: Rail. Double-tap to change.", ModeHints.buttonDescription(TravelMode.RAIL))
        assertEquals("Travel mode: not chosen. Double-tap to choose.", ModeHints.buttonDescription(null))
    }

    @Test
    fun radiusHints() {
        assertEquals(
            "Suggested 8 km for rail: trains cover ground fast and stations are spread out.",
            ModeHints.radius(TravelMode.RAIL, 8_000.0),
        )
        assertEquals("Suggested 5 km for road: buses and cars cover ground fast.", ModeHints.radius(TravelMode.ROAD, 5_000.0))
        assertEquals("Suggested 1.5 km for cycling: suggestions stay within 0.5–3 km.", ModeHints.radius(TravelMode.CYCLE, 1_500.0))
        assertEquals("Suggested 800 m for walking: suggestions stay within 0.2–1 km.", ModeHints.radius(TravelMode.WALK, 800.0))
        assertEquals("For rail: trains cover ground fast and stations are spread out.", ModeHints.radius(TravelMode.RAIL, null))
    }

    @Test
    fun radiusRangesAreUnchanged() {
        assertEquals(200.0 to 1_000.0, RadiusPolicy.suggestionRangeM(TravelMode.WALK))
        assertEquals(500.0 to 3_000.0, RadiusPolicy.suggestionRangeM(TravelMode.CYCLE))
        assertEquals(2_000.0 to 10_000.0, RadiusPolicy.suggestionRangeM(TravelMode.ROAD))
        assertEquals(2_000.0 to 10_000.0, RadiusPolicy.suggestionRangeM(TravelMode.RAIL))
        assertEquals(8_000.0, RadiusPolicy.suggest(80_000.0, TravelMode.RAIL))
    }

    @Test
    fun arrivalHintsUseArrivalPolicy() {
        assertEquals(
            "Counts as arrived within 500 m on rail and road, because stops are rarely at the exact pin.",
            ModeHints.arrival(TravelMode.RAIL, listOf(10_000.0, 2_000.0)),
        )
        assertEquals(
            "Counts as arrived within 500 m on rail and road, because stops are rarely at the exact pin.",
            ModeHints.arrival(TravelMode.ROAD, emptyList()),
        )
        assertEquals("Counts as arrived within 100 m walking or cycling.", ModeHints.arrival(TravelMode.WALK, listOf(1_000.0)))
        assertEquals("Counts as arrived within 100 m walking or cycling.", ModeHints.arrival(TravelMode.CYCLE, listOf(200.0)))
        // R17: a smaller radius caps the arrival distance.
        assertEquals(300.0, ArrivalPolicy.forRadii(TravelMode.RAIL, listOf(300.0, 4_000.0)))
        assertEquals(500.0, ArrivalPolicy.forRadii(TravelMode.RAIL, emptyList()))
    }

    @Test
    fun locationLossHintsUseMaxSpeed() {
        assertEquals(
            "If GPS drops (tunnels), Kairos assumes you could be moving up to 180 km/h by rail and warns you early.",
            ModeHints.locationLoss(TravelMode.RAIL),
        )
        assertEquals(listOf(9, 32, 130, 180), TravelMode.entries.map { ModeHints.maxSpeedKmh(it) })
        assertEquals(
            "If GPS drops (tunnels), Kairos assumes you could be moving up to 130 km/h by road and warns you early.",
            ModeHints.locationLoss(TravelMode.ROAD),
        )
        assertEquals(
            "If GPS drops (tunnels), Kairos assumes you could be moving up to 32 km/h by bike and warns you early.",
            ModeHints.locationLoss(TravelMode.CYCLE),
        )
        assertEquals(
            "If GPS drops (tunnels), Kairos assumes you could be moving up to 9 km/h on foot and warns you early.",
            ModeHints.locationLoss(TravelMode.WALK),
        )
    }

    @Test
    fun noHintStatesATimeOrEta() {
        val time = Regex("""\b(min|mins|minute|minutes|hour|hours|hr|ETA|arrive at|seconds?)\b""", RegexOption.IGNORE_CASE)
        TravelMode.entries.forEach { m ->
            listOf(ModeHints.radius(m, 4_000.0), ModeHints.radius(m, null), ModeHints.arrival(m, listOf(4_000.0)), ModeHints.locationLoss(m))
                .forEach { assertFalse(time.containsMatchIn(it), "time in hint: $it") }
        }
    }
}
