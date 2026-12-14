package io.github.vedantjoshi23.kairos.core.config

import kotlinx.coroutines.runBlocking
import java.io.ByteArrayInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GatewayTransportTest {
    @Test fun statusesAreClassified() {
        assertEquals(GatewayResponse.Throttled(30), HttpsGatewayTransport.classify(429, "30"))
        assertEquals(GatewayResponse.Throttled(5), HttpsGatewayTransport.classify(503, " 5 "))
        assertEquals(GatewayResponse.Throttled(null), HttpsGatewayTransport.classify(429, "Wed, 21 Oct 2026 07:28:00 GMT"))
        assertEquals(GatewayResponse.Refused(400), HttpsGatewayTransport.classify(400, null))
        assertEquals(GatewayResponse.Refused(422), HttpsGatewayTransport.classify(422, null))
        assertEquals(GatewayResponse.Refused(500), HttpsGatewayTransport.classify(500, null))
    }

    @Test fun plainHttpAndQueryStringsAreNeverSent() = runBlocking {
        // STD-SECURITY rule 4 and STD-API rule 4: nothing leaves over HTTP or in a URL.
        assertEquals(GatewayResponse.Refused(0), HttpsGatewayTransport({ "http://whisperingorion.duckdns.org/" }).post("/v1/search", "{}"))
        assertEquals(GatewayResponse.Refused(0), HttpsGatewayTransport({ "https://whisperingorion.duckdns.org/" }).post("/v1/search?lat=1", "{}"))
        assertEquals(GatewayResponse.Refused(0), HttpsGatewayTransport({ "not a url" }).post("/v1/search", "{}"))
    }

    @Test fun responsesAreCapped() {
        assertEquals("ab", HttpsGatewayTransport.readCapped(ByteArrayInputStream("ab".toByteArray()), 2))
        assertNull(HttpsGatewayTransport.readCapped(ByteArrayInputStream("abc".toByteArray()), 2))
    }
}
