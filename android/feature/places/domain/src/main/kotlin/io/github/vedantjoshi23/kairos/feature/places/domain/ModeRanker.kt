package io.github.vedantjoshi23.kairos.feature.places.domain

import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.places.api.SearchBoost

/** A result's tier for one boost (FEAT-PLACE-SEARCH v1.2.0 §3): A first, then B, then everything else. */
enum class BoostTier { A, B, REST }

/**
 * The commute-mode ranker (DOM-PLACES v1.1.0 §2, Invariants 4 and 5; ADR-0014;
 * FEAT-PLACE-SEARCH v1.2.0 §3). Pure: the same function ranks online results and the offline
 * index, over the OSM key and value vocabulary. It re-orders and never removes a result of the
 * unboosted query.
 *
 * The tier tables are FEAT-PLACE-SEARCH v1.2.0's (KC-241): no `public_transport=*` entry, since
 * Photon and the pack never report it (KC-238); `railway=stop` sits in Rail tier B because its
 * rows repeat the station, often three to eight per station in Mumbai.
 */
object ModeRanker {
    /** FEAT-PLACE-SEARCH §3: at most 10 rows are shown. */
    const val MAX_SHOWN = 10

    /** DOM-PLACES Invariant 4: at least min(3, count) non-boosted results stay in the shown list. */
    const val MIN_REST = 3

    /** WALK's tier A: within 2 km straight-line of the origin (FEAT-PLACE-SEARCH §3). */
    const val WALK_RADIUS_M = 2_000.0

    private data class Table(val a: Set<String>, val b: Set<String>)

    private val TABLES: Map<SearchBoost, Table> = mapOf(
        SearchBoost.RAIL to Table(
            a = setOf("railway=station", "railway=halt", "railway=tram_stop"),
            b = setOf(
                "railway=subway_entrance",
                "railway=train_station_entrance",
                "railway=platform",
                "railway=stop",
                "building=train_station",
            ),
        ),
        SearchBoost.ROAD to Table(
            a = setOf("amenity=bus_station", "highway=bus_stop"),
            b = setOf("amenity=parking", "amenity=fuel", "amenity=taxi"),
        ),
        SearchBoost.CYCLE to Table(
            a = setOf("amenity=bicycle_rental", "amenity=bicycle_parking"),
            b = setOf("shop=bicycle", "amenity=bicycle_repair_station"),
        ),
    )

    /** What a boosted row's mode icon says to TalkBack (FEAT-PLACE-SEARCH §3). */
    private val LABELS: Map<String, String> = mapOf(
        "railway=station" to "Railway station",
        "railway=halt" to "Railway halt",
        "railway=tram_stop" to "Tram stop",
        "railway=subway_entrance" to "Subway entrance",
        "railway=train_station_entrance" to "Station entrance",
        "railway=platform" to "Platform",
        "railway=stop" to "Train stop",
        "building=train_station" to "Station building",
        "amenity=bus_station" to "Bus station",
        "highway=bus_stop" to "Bus stop",
        "amenity=parking" to "Parking",
        "amenity=fuel" to "Fuel station",
        "amenity=taxi" to "Taxi stand",
        "amenity=bicycle_rental" to "Bike rental",
        "amenity=bicycle_parking" to "Bike parking",
        "shop=bicycle" to "Bike shop",
        "amenity=bicycle_repair_station" to "Bike repair station",
    )

    private const val WALK_LABEL = "Within 2 km"

    /** Two results this close with the same name and tag are one place (the boost query repeating the primary). */
    private const val SAME_PLACE_M = 25.0

    /** An extra outside tier A with a listed row's name this close is that place again (a stop, platform or entrance). */
    const val REPEAT_M = 500.0

    /** The OSM tag as the tables spell it, or null when the source gave none (a Codex entry, say). */
    private fun tag(p: Place): String? = if (p.osmKey == null || p.osmValue == null) null else "${p.osmKey}=${p.osmValue}"

    /**
     * [p]'s tier for [boost]. WALK tiers by straight-line distance from [walkFrom] (the last
     * fix already held, else the viewport centre); with no origin, nothing is boosted. The
     * ranker never asks for a fix (Law 3).
     */
    fun tier(p: Place, boost: SearchBoost, walkFrom: LatLng? = null): BoostTier = when (boost) {
        SearchBoost.NONE -> BoostTier.REST
        SearchBoost.WALK -> if (walkFrom != null && Geo.distanceMeters(walkFrom, p.position) <= WALK_RADIUS_M) BoostTier.A else BoostTier.REST
        else -> {
            val t = tag(p)
            val table = TABLES.getValue(boost)
            when (t) {
                null -> BoostTier.REST
                in table.a -> BoostTier.A
                in table.b -> BoostTier.B
                else -> BoostTier.REST
            }
        }
    }

    /** The TalkBack label of a boosted row's mode icon, or null when [p] is not boosted for [boost]. */
    fun label(p: Place, boost: SearchBoost, walkFrom: LatLng? = null): String? = when (tier(p, boost, walkFrom)) {
        BoostTier.REST -> null
        else -> if (boost == SearchBoost.WALK) WALK_LABEL else tag(p)?.let(LABELS::get)
    }

    /**
     * Ranks [primary] (the unboosted query, in provider order) and [extras] (the boost query's
     * results, M3) for [boost]. Tier A, then B, then the rest; stable within a tier, primary
     * before extras. An extra that repeats a row already listed is dropped: the same place
     * ([SAME_PLACE_M]), or, outside tier A, a row of the same name within [REPEAT_M] (a station's
     * stop positions, platforms and entrances; Mumbai gives three to eight per station, KC-241),
     * so extras never fill the list with copies of one station. Over [MAX_SHOWN] rows, extras go
     * first (from the bottom), then non-boosted rows beyond the [MIN_REST] reserve, then boosted
     * primary rows; a primary result is only ever cut when the primary list alone is longer than
     * [MAX_SHOWN].
     */
    fun rank(primary: List<Place>, boost: SearchBoost, walkFrom: LatLng? = null, extras: List<Place> = emptyList()): List<Place> {
        val fresh = mutableListOf<Place>()
        for (e in extras) {
            val listed = primary + fresh
            val repeat = listed.any { it.sameAs(e) } ||
                (tier(e, boost, walkFrom) != BoostTier.A && listed.any { it.sameNameNear(e) })
            if (!repeat) fresh += e
        }
        val entries = primary.map { Entry(it, tier(it, boost, walkFrom), extra = false) } +
            fresh.map { Entry(it, tier(it, boost, walkFrom), extra = true) }
        val sorted = entries.sortedBy { it.tier.ordinal }
        return cap(sorted).map { it.place }
    }

    private class Entry(val place: Place, val tier: BoostTier, val extra: Boolean)

    private fun cap(sorted: List<Entry>): List<Entry> {
        if (sorted.size <= MAX_SHOWN) return sorted
        // Positions, not values: two identical results are still two rows.
        val rest = sorted.indices.filter { sorted[it].tier == BoostTier.REST }
        val reserved = rest.take(minOf(MIN_REST, rest.size)).toSet()
        val bottomUp = sorted.indices.reversed()
        // Cut order: extras, then rest beyond the reserve, then boosted primaries; each from the bottom.
        val cutOrder = bottomUp.filter { sorted[it].extra } +
            bottomUp.filter { !sorted[it].extra && sorted[it].tier == BoostTier.REST && it !in reserved } +
            bottomUp.filter { !sorted[it].extra && sorted[it].tier != BoostTier.REST }
        val cut = cutOrder.take(sorted.size - MAX_SHOWN).toSet()
        return sorted.filterIndexed { i, _ -> i !in cut }
    }

    private fun Place.sameNameNear(o: Place): Boolean =
        name.trim().equals(o.name.trim(), ignoreCase = true) && Geo.distanceMeters(position, o.position) < REPEAT_M

    private fun Place.sameAs(o: Place): Boolean = name == o.name && osmKey == o.osmKey && osmValue == o.osmValue && Geo.distanceMeters(position, o.position) < SAME_PLACE_M
}
