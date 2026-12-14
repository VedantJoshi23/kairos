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
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.places.api.SearchBoost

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
     * spaces ignored) show once, in the first (best-ranked) position. Ranking is untouched
     * (DOM-PLACES Invariant 4 applies to distinct places; DIV-016).
     */
    fun dedupe(places: List<Place>): List<Place> = places.distinctBy { it.name.trim().lowercase() to it.detail?.trim()?.lowercase() }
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
internal fun PlaceRow(place: Place, boostLabel: String?, boost: SearchBoost, onClick: () -> Unit) {
    val detail = place.detail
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
