package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.core.config.BootstrapCodec
import io.github.vedantjoshi23.kairos.core.config.ConfigResolver
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.api.PreviewUnavailable
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutePreview
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaceAndRouteTest {
    private val a = LatLng(28.6139, 77.209)
    private val b = LatLng(28.6328, 77.2195)

    @Test fun durationsRoundToMinutes() {
        assertEquals("1 min", RouteText.duration(10.0))
        assertEquals("12 min", RouteText.duration(12 * 60.0 + 20))
        assertEquals("1 h 5 min", RouteText.duration(65 * 60.0))
    }

    @Test fun onlyARoadRouteHasAnEta() {
        val road = RoutePreview.Road(listOf(a, b), 2_400.0, 600.0, RouteMode.WALK, "Walking route (estimate)", "OSRM", null)
        assertEquals("${formatDistance(2_400.0)} · 10 min", RouteText.headline(road))
        val rail = RoutePreview.Straight(listOf(a, b), 2_300.0, "Rail: straight line (no rail routing)")
        assertEquals("${formatDistance(2_300.0)} in a straight line", RouteText.headline(rail))
        assertNull(RouteText.headline(RoutePreview.Unavailable(PreviewUnavailable.OFFLINE)))
    }

    @Test fun theLineIsDrawnOnlyForAShownRoute() {
        val road = RoutePreview.Road(listOf(a, b), 1.0, 1.0, RouteMode.DRIVE, "By road (car estimate)", "OSRM", null)
        assertEquals(listOf(a, b), RouteText.line(RouteState.Shown(road)))
        assertTrue(RouteText.line(RouteState.Loading).isEmpty())
        assertTrue(RouteText.line(RouteState.Idle).isEmpty())
        assertTrue(RouteText.line(RouteState.Shown(RoutePreview.Unavailable(PreviewUnavailable.BUSY))).isEmpty())
    }

    @Test fun thePublishedBootstrapFileIsAcceptedByTheApp() {
        // docs/pages/bootstrap.json is what GitHub Pages serves (ADR-0009; KC-226).
        val file = File("../../docs/pages/bootstrap.json")
        val config = assertNotNull(BootstrapCodec.decode(file.readText()))
        val resolver = Bootstrap.resolver()
        assertTrue(resolver.isAcceptable(config))
        assertEquals(ConfigResolver.Source.FETCHED, resolver.resolve(config, null).source)
        assertEquals("https://${Bootstrap.API_HOST}/", config.apiBaseUrl)
    }

    /** Bug 9: the opening country view is no bias; the held fix is, until the user moves the map. */
    @Test fun theSearchBiasIsTheMovedMapElseTheFix() {
        val mumbai = LatLng(19.08, 72.88)
        val delhi = LatLng(28.61, 77.21)
        assertEquals(mumbai, searchBias(LatLng(22.0, 79.0), mumbai))
        assertEquals(mumbai, searchBias(null, mumbai))
        assertEquals(delhi, searchBias(delhi, mumbai))
        assertNull(searchBias(LatLng(22.0, 79.0), null))
        assertNull(searchBias(null, null))
    }
}
