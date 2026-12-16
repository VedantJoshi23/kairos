package io.github.vedantjoshi23.kairos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.places.api.SearchBoost
import io.github.vedantjoshi23.kairos.feature.trip.domain.DistanceFormat

/** What a search result is, as an icon (B3, layout rework): from its OSM tag, else a plain pin. */
enum class PlaceCategory { TRAIN, TRAM, SUBWAY, BUS, PARKING, FUEL, TAXI, BIKE, SHOP, PIN }

/** The search list's display rules (B3): the category of a row, and one row per identical result. */
object PlaceRows {
    fun category(osmKey: String?, osmValue: String?): PlaceCategory = when (osmKey) {
        "railway" -> railway(osmValue)
        "building" -> if (osmValue == "train_station") PlaceCategory.TRAIN else PlaceCategory.PIN
        "public_transport" -> PlaceCategory.BUS
        "highway" -> if (osmValue == "bus_stop") PlaceCategory.BUS else PlaceCategory.PIN
        "amenity" -> amenity(osmValue)
        "shop" -> if (osmValue == "bicycle") PlaceCategory.BIKE else PlaceCategory.SHOP
        else -> PlaceCategory.PIN
    }

    private fun railway(value: String?): PlaceCategory = when (value) {
        "tram_stop" -> PlaceCategory.TRAM
        "subway_entrance" -> PlaceCategory.SUBWAY
        "station", "halt", "stop", "platform", "train_station_entrance" -> PlaceCategory.TRAIN
        else -> PlaceCategory.PIN
    }

    private fun amenity(value: String?): PlaceCategory = when {
        value == "bus_station" -> PlaceCategory.BUS
        value == "parking" -> PlaceCategory.PARKING
        value == "fuel" -> PlaceCategory.FUEL
        value == "taxi" -> PlaceCategory.TAXI
        value?.startsWith("bicycle") == true -> PlaceCategory.BIKE
        else -> PlaceCategory.PIN
    }

    /**
     * One row per result the user can't tell apart: the same name and detail (case and outer
     * spaces ignored) show once, in the first (best-ranked) position. So do rows with the same
     * name and the same kind of place within [MERGE_M] of a kept row, whatever their detail (a
     * station's stop positions, platforms and entrances read as one; DIV-028). Ranking is
     * untouched (DOM-PLACES Invariant 4 applies to distinct places; DIV-016).
     */
    fun dedupe(places: List<Place>): List<Place> {
        val kept = mutableListOf<Place>()
        val seen = HashSet<Pair<String, String?>>()
        for (p in places) {
            if (!seen.add(p.name.trim().lowercase() to p.detail?.trim()?.lowercase())) continue
            val repeat = kept.any {
                it.name.trim().equals(p.name.trim(), ignoreCase = true) &&
                    category(it.osmKey, it.osmValue) == category(p.osmKey, p.osmValue) &&
                    Geo.distanceMeters(it.position, p.position) <= MERGE_M
            }
            if (!repeat) kept += p
        }
        return kept
    }

    /** Same-named results of one kind this close are one row (DIV-028). */
    const val MERGE_M = 500.0

    /** What a place is, in words, for telling same-named rows apart: null for a plain pin. */
    fun kindLabel(osmKey: String?, osmValue: String?): String? = when (category(osmKey, osmValue)) {
        PlaceCategory.TRAIN -> "Railway station"
        PlaceCategory.TRAM -> "Tram stop"
        PlaceCategory.SUBWAY -> "Metro entrance"
        PlaceCategory.BUS -> "Bus stop"
        PlaceCategory.PARKING -> "Parking"
        PlaceCategory.FUEL -> "Fuel station"
        PlaceCategory.TAXI -> "Taxi stand"
        PlaceCategory.BIKE -> "Bicycles"
        PlaceCategory.SHOP -> "Shop"
        PlaceCategory.PIN -> null
    }

    /**
     * Each place's detail, with the trailing parts that every row of the same name shares (the state and the
     * country) dropped, so same-name rows show only what tells them apart. At least the first part stays; a
     * name that is alone keeps its whole detail.
     */
    fun sharedTrimmed(places: List<Place>): List<String?> {
        val parts = places.map { p -> p.detail?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } }
        val groups = places.indices.groupBy { places[it].name.trim().lowercase() }
        val drop = IntArray(places.size)
        for (idx in groups.values.filter { it.size > 1 }) {
            val lists = idx.map { parts[it] }
            if (lists.any { it == null }) continue
            val common = commonSuffix(lists.filterNotNull())
            idx.forEach { drop[it] = common }
        }
        return places.indices.map { i -> parts[i]?.let { it.dropLast(drop[i]).joinToString(", ") }?.takeIf { it.isNotEmpty() } }
    }

    private fun commonSuffix(lists: List<List<String>>): Int {
        val max = lists.minOf { it.size } - 1
        var n = 0
        while (n < max && lists.all { it[it.size - 1 - n].equals(lists[0][lists[0].size - 1 - n], ignoreCase = true) }) n++
        return n
    }

    /**
     * The second line of each row, in order. A row whose name another row shares says what it is
     * ("Railway station") ahead of where it is (the gateway's locality, district, city); if that
     * still reads the same as another row of the same name, its straight-line distance from [from]
     * is added. Rows with a name of their own keep just the place's detail (UX polish, same-name stations).
     */
    fun secondaryLines(places: List<Place>, from: LatLng?): List<String?> {
        fun key(p: Place) = p.name.trim().lowercase()
        val same = places.groupingBy { key(it) }.eachCount()
        val details = sharedTrimmed(places)
        val texts = places.mapIndexed { i, p ->
            val detail = details[i]
            if ((same[key(p)] ?: 0) > 1) listOfNotNull(kindLabel(p.osmKey, p.osmValue), detail).joinToString(" · ").ifBlank { null } else detail
        }
        val reading = places.indices.groupingBy { key(places[it]) to texts[it] }.eachCount()
        return places.indices.map { i ->
            val tied = (reading[key(places[i]) to texts[i]] ?: 0) > 1
            if (tied && from != null) {
                listOfNotNull(texts[i], DistanceFormat.remaining(Geo.distanceMeters(from, places[i].position)) + " away").joinToString(" · ")
            } else {
                texts[i]
            }
        }
    }
}

private fun PlaceCategory.icon(): ImageVector = when (this) {
    PlaceCategory.TRAIN -> KairosIcons.Train
    PlaceCategory.TRAM -> KairosIcons.Tram
    PlaceCategory.SUBWAY -> KairosIcons.Subway
    PlaceCategory.BUS -> KairosIcons.DirectionsBus
    PlaceCategory.PARKING -> KairosIcons.LocalParking
    PlaceCategory.FUEL -> KairosIcons.LocalGasStation
    PlaceCategory.TAXI -> KairosIcons.DirectionsCar
    PlaceCategory.BIKE -> KairosIcons.DirectionsBike
    PlaceCategory.SHOP -> KairosIcons.ShoppingCart
    PlaceCategory.PIN -> KairosIcons.LocationOn
}

/** WALK's boost has no tag: its boosted rows keep the walking icon. */
private fun boostIcon(boost: SearchBoost): ImageVector = when (boost) {
    SearchBoost.RAIL -> KairosIcons.Train
    SearchBoost.ROAD -> KairosIcons.DirectionsCar
    SearchBoost.CYCLE -> KairosIcons.DirectionsBike
    SearchBoost.WALK, SearchBoost.NONE -> KairosIcons.DirectionsWalk
}

/**
 * One result (FEAT-PLACE-SEARCH §3; B3): the category icon on the left, a plain pin when the
 * place has none. A row the commute mode boosts tints its icon and labels it for TalkBack with
 * what the place is, e.g. "Railway station".
 */
@Composable
internal fun PlaceRow(place: Place, secondary: String?, boostLabel: String?, boost: SearchBoost, onClick: () -> Unit) {
    val detail = secondary
    val category = PlaceRows.category(place.osmKey, place.osmValue)
    val icon = if (boostLabel != null && category == PlaceCategory.PIN) boostIcon(boost) else category.icon()
    ListItem(
        headlineContent = { Text(place.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = if (detail != null) {
            { Text(detail, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        } else {
            null
        },
        leadingContent = {
            Icon(
                icon,
                contentDescription = boostLabel,
                modifier = Modifier.size(24.dp),
                tint = if (boostLabel != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = "Show on the map", onClick = onClick),
    )
}
