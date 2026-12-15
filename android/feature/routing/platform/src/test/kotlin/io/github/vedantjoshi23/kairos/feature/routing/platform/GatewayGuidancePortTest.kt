package io.github.vedantjoshi23.kairos.feature.routing.platform

import io.github.vedantjoshi23.kairos.core.config.GatewayResponse
import io.github.vedantjoshi23.kairos.core.config.GatewayTransport
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceAnswer
import io.github.vedantjoshi23.kairos.feature.routing.domain.Polyline6
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GatewayGuidancePortTest {
    private val origin = LatLng(18.9221, 72.8254)
    private val stop = LatLng(18.9192, 72.8256)

    /** The polyline as JSON text: a precision-6 polyline can hold a backslash. */
    private fun geometry(vararg p: LatLng) = Polyline6.encode(p.toList()).replace("\\", "\\\\")

    /** The gateway's answer for one leg of two steps and an arrival, in its schema (GuidanceModel.kt). */
    private val answer = """
        {"profile":"foot","provider":"valhalla","attribution":"Routing by FOSSGIS","attributionUrl":"https://routing.openstreetmap.de/about.html",
         "fixTheMapUrl":"https://www.openstreetmap.org/fixthemap",
         "route":{"geometry":"${geometry(origin, stop)}","distance":330.0,"duration":240.0,"weight":240.0,"weight_name":"routability","voiceLocale":"en-US",
          "legs":[{"distance":330.0,"duration":240.0,"summary":"","steps":[
            {"geometry":"${geometry(origin, LatLng(18.9195, 72.8255))}","distance":300.0,"duration":220.0,"name":"Marine Drive","mode":"walking","weight":220.0,
             "maneuver":{"location":[72.8254,18.9221],"bearing_before":0.0,"bearing_after":196.0,"instruction":"Head south on Marine Drive","type":"depart"},
             "voiceInstructions":[{"distanceAlongGeometry":300.0,"announcement":"Head south on Marine Drive","ssmlAnnouncement":"<speak>Head south</speak>"}],
             "bannerInstructions":[{"distanceAlongGeometry":300.0,"primary":{"text":"Turn left","components":[{"text":"Turn left","type":"text"}],"type":"turn","modifier":"left"},
               "secondary":{"text":"Park Road","components":[]}}],"driving_side":"right","weight":220.0},
            {"geometry":"${geometry(LatLng(18.9195, 72.8255), stop)}","distance":30.0,"duration":20.0,"name":"Park Road","mode":"walking","weight":20.0,
             "maneuver":{"location":[72.8255,18.9195],"bearing_before":196.0,"bearing_after":90.0,"instruction":"Turn left onto Park Road","type":"turn","modifier":"left"},
             "voiceInstructions":[],"bannerInstructions":[]},
            {"geometry":"${geometry(stop)}","distance":0.0,"duration":0.0,"name":"Park Road","mode":"walking","weight":0.0,
             "maneuver":{"location":[72.8256,18.9192],"bearing_before":90.0,"bearing_after":0.0,"instruction":"You have arrived","type":"arrive"},
             "voiceInstructions":[],"bannerInstructions":[]}]}]}}
    """.trimIndent()

    @Test fun postsOnlyPositionsAndTheProfileAndReadsTheRoute() = runBlocking<Unit> {
        var sent: Pair<String, String>? = null
        val port = GatewayGuidancePort { path, json ->
            sent = path to json
            GatewayResponse.Ok(answer)
        }
        val ok = assertIs<GuidanceAnswer.Ok>(port.guide(origin, listOf(stop), "foot"))
        val (path, json) = sent!!
        assertEquals("/v1/route/guidance", path)
        val body = Json.parseToJsonElement(json).jsonObject
        assertEquals(setOf("origin", "stops", "profile"), body.keys)
        assertEquals(setOf("lat", "lon"), body.getValue("origin").jsonObject.keys)
        assertEquals(setOf("lat", "lon"), body.getValue("stops").jsonArray[0].jsonObject.keys)
        val r = ok.route
        assertEquals(3, r.steps.size)
        assertEquals(1, r.legCount)
        assertEquals("Routing by FOSSGIS", r.attribution)
        assertEquals("https://www.openstreetmap.org/fixthemap", r.fixTheMapUrl)
        assertEquals("https://routing.openstreetmap.de/about.html", r.attributionUrl)
        val first = r.steps[0]
        assertEquals("depart", first.maneuver.type)
        assertEquals("Head south on Marine Drive", first.voice[0].text)
        assertEquals(300.0, first.voice[0].atM)
        assertEquals("Turn left", first.banners[0].primary)
        assertEquals("Park Road", first.banners[0].secondary)
        assertEquals("left", first.banners[0].modifier)
        assertEquals("turn", first.banners[0].type)
        assertEquals(2, first.points.size)
        assertEquals(origin.lat, first.points[0].lat, 1e-6)
        assertTrue(r.steps[2].voice.isEmpty())
        assertEquals("left", r.steps[1].maneuver.modifier)
    }

    @Test fun nothingButCoordinatesAndTheModeIsSent() = runBlocking<Unit> {
        var sent = ""
        val port = GatewayGuidancePort { _, json ->
            sent = json
            GatewayResponse.Ok("{}")
        }
        port.guide(origin, listOf(stop, origin), "car")
        assertTrue("label" !in sent && "tripId" !in sent && "rail" !in sent)
        assertEquals(2, Json.parseToJsonElement(sent).jsonObject.getValue("stops").jsonArray.size)
    }

    @Test fun responsesMapToAnswers() = runBlocking<Unit> {
        fun port(r: GatewayResponse) = GatewayGuidancePort(GatewayTransport { _, _ -> r })
        assertEquals(GuidanceAnswer.Busy(7), port(GatewayResponse.Throttled(7)).guide(origin, listOf(stop), "foot"))
        assertEquals(GuidanceAnswer.Busy(null), port(GatewayResponse.Throttled(null)).guide(origin, listOf(stop), "foot"))
        assertEquals(GuidanceAnswer.NoRoute, port(GatewayResponse.Refused(422)).guide(origin, listOf(stop), "foot"))
        assertEquals(GuidanceAnswer.Failed, port(GatewayResponse.Refused(400)).guide(origin, listOf(stop), "foot"))
        assertEquals(GuidanceAnswer.Offline, port(GatewayResponse.Unreachable(timedOut = false)).guide(origin, listOf(stop), "foot"))
        assertEquals(GuidanceAnswer.Failed, port(GatewayResponse.Unreachable(timedOut = true)).guide(origin, listOf(stop), "foot"))
        assertEquals(GuidanceAnswer.Failed, port(GatewayResponse.Ok("<html>")).guide(origin, listOf(stop), "foot"))
        assertEquals(GuidanceAnswer.Failed, port(GatewayResponse.Ok("""{"route":{"legs":[]}}""")).guide(origin, listOf(stop), "foot"))
    }

    @Test fun anAnswerMissingItsFieldsIsNotAGuidanceRoute() {
        assertNull(GatewayGuidancePort.parse("""{"route":{"legs":[{"steps":[{"name":"x"}]}]}}"""))
        assertNull(GatewayGuidancePort.parse("[]"))
    }
}
