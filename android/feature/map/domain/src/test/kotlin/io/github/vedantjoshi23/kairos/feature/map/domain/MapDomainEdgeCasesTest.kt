package io.github.vedantjoshi23.kairos.feature.map.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Edge cases of the map domain's parsers and guards (STD-TESTING rule 7: >= 70% branch coverage). */
class MapDomainEdgeCasesTest {

    @Test fun luminanceOfBlackWhiteAndUnreadableColours() {
        assertEquals(0.0, relativeLuminance("#000000"), 1e-9)
        assertEquals(1.0, relativeLuminance("#FFFFFF"), 1e-9)
        // Unreadable hex is treated as light (dark icons), the safe default over an unknown map.
        assertEquals(1.0, relativeLuminance("not-a-colour"))
        assertEquals(1.0, relativeLuminance("#"))
        // A very dark channel takes the linear branch of the WCAG formula.
        assertTrue(relativeLuminance("#010101") < 0.001)
        assertFalse(SkinMeta("x", is3D = false, grid = false, accent = "#000000", land = "#101418").isLight)
    }

    @Test fun parserDefaultsWhenOptionalFieldsAreMissing() {
        val meta = SkinMetaParser.parse("""{"codename":"plain"}""")
        assertEquals(SkinMeta("plain", is3D = false, grid = false, accent = "#0E6B6A", land = "#E9DCC0"), meta)
        assertTrue(meta.isLight)
    }

    @Test fun parserReadsEveryDeclaredField() {
        val meta = SkinMetaParser.parse(
            """{"codename":"c","is3D":true,"fallback2D":"derived:flatten","grid":true,"accents":{"primary":"#112233","land":"#0A0B0C"}}""",
        )
        assertEquals(SkinMeta("c", is3D = true, grid = true, accent = "#112233", land = "#0A0B0C"), meta)
        assertFalse(meta.isLight)
    }

    @Test fun parserToleratesNullsAndAccentsWithoutColours() {
        val meta = SkinMetaParser.parse("""{"codename":"n","is3D":null,"grid":null,"accents":{}}""")
        assertEquals(SkinMeta("n", is3D = false, grid = false, accent = "#0E6B6A", land = "#E9DCC0"), meta)
    }

    @Test fun parserRejectsAMissingOrNullCodename() {
        assertFailsWith<IllegalArgumentException> { SkinMetaParser.parse("""{"is3D":false}""") }
        assertFailsWith<IllegalArgumentException> { SkinMetaParser.parse("""{"codename":null}""") }
        assertFailsWith<IllegalArgumentException> { SkinMetaParser.parse("""{"codename":"x","is3D":true}""") }
    }

    @Test fun flattenLeavesAStyleWithoutLayersUnchanged() {
        val style = """{"version":8,"sources":{}}"""
        assertEquals(style, StyleFlattener.flatten(style))
    }

    @Test fun flattenUsesDefaultsForAnExtrusionWithoutPaint() {
        val style = """{"version":8,"layers":[{"id":"b","type":"fill-extrusion"},{"id":"bg","type":"background"},{"id":"t"}]}"""
        val layers = Json.parseToJsonElement(StyleFlattener.flatten(style)).jsonObject["layers"]!!.jsonArray
        val b = layers.first().jsonObject
        assertEquals("fill", b["type"]!!.jsonPrimitive.content)
        val paint = b["paint"]!!.jsonObject
        assertEquals("#888888", paint["fill-color"]!!.jsonPrimitive.content)
        assertEquals(1.0, paint["fill-opacity"]!!.jsonPrimitive.content.toDouble())
        assertEquals("background", layers[1].jsonObject["type"]!!.jsonPrimitive.content)
    }

    @Test fun flattenKeepsTheExtrusionColourAndOpacity() {
        val style = """{"layers":[{"id":"b","type":"fill-extrusion","paint":{"fill-extrusion-color":"#123456","fill-extrusion-opacity":0.5}}]}"""
        val paint = Json.parseToJsonElement(StyleFlattener.flatten(style)).jsonObject["layers"]!!.jsonArray
            .single().jsonObject["paint"]!!.jsonObject
        assertEquals("#123456", paint["fill-color"]!!.jsonPrimitive.content)
        assertEquals(0.5, paint["fill-opacity"]!!.jsonPrimitive.content.toDouble())
    }

    @Test fun guardHandlesAStyleWithoutLayersOrSources() {
        val result = StyleGuard.prepare("""{"version":8}""", "https://t/{z}/{x}/{y}.pbf", null)
        assertEquals(0, result.removedLayers)
        val obj = Json.parseToJsonElement(result.styleJson).jsonObject
        assertEquals(0, obj["layers"]!!.jsonArray.size)
        assertEquals(0, obj["sources"]!!.jsonObject.size)
        assertFalse(obj.containsKey("glyphs"))
    }

    @Test fun guardLeavesNonVectorSourcesAndAnExplicitMaxzoomAlone() {
        val style = """
            {"sources":{
              "dem":{"type":"raster-dem","tiles":["https://dem/{z}/{x}/{y}.png"]},
              "v":{"type":"vector","url":"https://old/tiles.json","maxzoom":12}
            },"layers":[{"id":"l","type":"line","source":"v"}]}
        """.trimIndent()
        val sources = Json.parseToJsonElement(StyleGuard.prepare(style, "https://t/{z}/{x}/{y}.pbf", null).styleJson)
            .jsonObject["sources"]!!.jsonObject
        assertEquals("https://dem/{z}/{x}/{y}.png", sources["dem"]!!.jsonObject["tiles"]!!.jsonArray.single().jsonPrimitive.content)
        assertEquals(12, sources["v"]!!.jsonObject["maxzoom"]!!.jsonPrimitive.content.toInt())
        assertEquals(null, sources["v"]!!.jsonObject["url"])
    }
}
