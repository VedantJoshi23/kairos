package io.github.vedantjoshi23.kairos.core.config

import java.io.ByteArrayInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BootstrapCodecTest {
    private val config = BootstrapConfig(
        apiBaseUrl = "https://kairos-api.duckdns.org/",
        tileUrl = "https://tiles.openfreemap.org/planet",
        glyphUrl = null,
        demUrl = "https://elevation-tiles-prod.s3.amazonaws.com/terrarium/{z}/{x}/{y}.png",
    )

    @Test fun roundTrips() {
        assertEquals(config, BootstrapCodec.decode(BootstrapCodec.encode(config)))
        val withGlyphs = config.copy(glyphUrl = "https://glyphs.example/{fontstack}/{range}.pbf")
        assertEquals(withGlyphs, BootstrapCodec.decode(BootstrapCodec.encode(withGlyphs)))
    }

    @Test fun readsTheDocumentedFile() {
        val file = """
            { "version": 1,
              "apiBaseUrl": "https://kairos-api.duckdns.org/",
              "tileUrl": "https://tiles.openfreemap.org/planet",
              "demUrl": "https://elevation-tiles-prod.s3.amazonaws.com/terrarium/{z}/{x}/{y}.png" }
        """.trimIndent()
        assertEquals(config, BootstrapCodec.decode(file))
    }

    @Test fun ignoresAStyleAndOtherUnknownKeys() {
        // DOM-MAP Invariant 5: the file carries no styles; one that does is never read.
        val file = """{"apiBaseUrl":"https://kairos-api.duckdns.org/","tileUrl":"https://tiles.openfreemap.org/planet",
            "demUrl":"https://elevation-tiles-prod.s3.amazonaws.com/terrarium/{z}/{x}/{y}.png","style":{"layers":[]},"x":1}"""
        assertEquals(config, BootstrapCodec.decode(file))
    }

    @Test fun rejectsWhatIsNotAVersionOneBootstrapFile() {
        val good = BootstrapCodec.encode(config)
        assertNull(BootstrapCodec.decode(""))
        assertNull(BootstrapCodec.decode("<html>404</html>"))
        assertNull(BootstrapCodec.decode("[1, 2]"))
        assertNull(BootstrapCodec.decode(good.replace("\"version\":1", "\"version\":2")))
        assertNull(BootstrapCodec.decode(good.replace("\"version\":1", "\"version\":{}")))
        assertNull(BootstrapCodec.decode(good.replace("\"tileUrl\"", "\"tiles\"")))
        assertNull(BootstrapCodec.decode(good.replace("\"https://tiles.openfreemap.org/planet\"", "42")))
        assertNull(BootstrapCodec.decode(good.replace("\"glyphUrl\":null", "\"glyphUrl\":7")))
        assertNull(BootstrapCodec.decode(good + " ".repeat(BootstrapCodec.MAX_BYTES)))
    }

    @Test fun readsAtMostTheCap() {
        assertEquals("abc", HttpsBootstrapFetcher.readCapped(ByteArrayInputStream("abc".toByteArray()), 3))
        assertNull(HttpsBootstrapFetcher.readCapped(ByteArrayInputStream("abcd".toByteArray()), 3))
    }
}
