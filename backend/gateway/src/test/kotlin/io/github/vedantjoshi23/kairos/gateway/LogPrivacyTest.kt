package io.github.vedantjoshi23.kairos.gateway

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.delay
import org.slf4j.LoggerFactory
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * FEAT-PROVIDER-GATEWAY §3 and STD-SECURITY rule 7, tested (STD-TESTING rule 5): the logs hold
 * no coordinates, on success and on every failure path, with the shipped logback.xml and the
 * gateway's own loggers opened up to TRACE.
 */
class LogPrivacyTest {
    private val appender = ListAppender<ILoggingEvent>()
    private val root = LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME) as Logger
    private val ours = LoggerFactory.getLogger("io.github.vedantjoshi23.kairos") as Logger
    private var previous: Level? = null

    @BeforeTest fun attach() {
        appender.start()
        root.addAppender(appender)
        previous = ours.level
        ours.level = Level.TRACE
    }

    @AfterTest fun detach() {
        root.detachAppender(appender)
        ours.level = previous
    }

    private val point = """{"lat":${Secret.LAT},"lon":${Secret.LON}}"""

    /** Every request shape that carries the secret position, valid or not. */
    private val calls = listOf(
        "/v1/search" to """{"q":"chai near ${Secret.LAT} ${Secret.LON}","bias":$point}""",
        "/v1/search" to """{"q":"station near ${Secret.LAT}","bias":$point,"boost":"RAIL"}""",
        "/v1/search" to """{"q":"bus ${Secret.LON}","bias":$point,"boost":"ROAD","limit":5}""",
        "/v1/search" to """{"q":"bike ${Secret.LON}","bias":$point,"boost":"${Secret.LAT}"}""",
        "/v1/reverse" to """{"point":$point}""",
        "/v1/route" to """{"from":$point,"to":{"lat":28.6328,"lon":77.2195},"profile":"bike"}""",
        "/v1/route" to """{"from":$point,"to":$point,"profile":"bike","label":"Home"}""",
        "/v1/route/multi" to """{"origin":$point,"stops":[{"lat":28.6328,"lon":77.2195},$point],"profile":"foot","optimise":true}""",
        "/v1/route/multi" to """{"origin":$point,"stops":[$point],"profile":"car","optimise":false}""",
        "/v1/route/multi" to """{"origin":$point,"stops":[{"lat":28.6328,"lon":77.2195,"label":"Grocer A"}],"profile":"foot"}""",
        "/v1/route/guidance" to """{"origin":$point,"stops":[{"lat":28.6328,"lon":77.2195},$point],"profile":"car"}""",
        "/v1/route/guidance" to """{"origin":$point,"stops":[$point],"profile":"foot"}""",
        "/v1/route/guidance" to """{"origin":$point,"stops":[$point],"profile":"rail"}""",
        "/v1/route/guidance?lat=${Secret.LAT}" to """{"origin":$point,"stops":[$point],"profile":"car"}""",
        "/v1/route/multi?lat=${Secret.LAT}" to """{"stops":[$point,$point],"profile":"foot"}""",
        "/v1/search" to """{"q":"x","bias":$point""",
        "/v1/search?lat=${Secret.LAT}&lon=${Secret.LON}" to """{"q":"chai"}""",
        "/v1/${Secret.LAT},${Secret.LON}" to point,
    )

    private fun exercise(handler: suspend io.ktor.client.engine.mock.MockRequestHandleScope.(io.ktor.client.request.HttpRequestData) -> io.ktor.client.request.HttpResponseData) {
        val providers = Providers4Test(handler)
        testApplication {
            val gateway = Gateway(testConfig(timeoutMs = 200), providers.engine)
            application { gatewayModule(gateway) }
            calls.forEach { (path, body) ->
                client.post(path) {
                    contentType(ContentType.Application.Json)
                    header(HttpHeaders.XForwardedFor, "203.0.113.7")
                    setBody(body)
                }
            }
        }
    }

    private fun assertNoCoordinates() {
        val lines = appender.list.map { e ->
            listOfNotNull(e.loggerName, e.formattedMessage, e.throwableProxy?.className, e.throwableProxy?.message).joinToString(" ")
        }
        assertTrue(lines.any { it.contains("POST /v1/route ") }, "the access log ran: $lines")
        assertTrue(lines.any { it.contains("POST /v1/route/multi ") }, "the multi-stop route was logged: $lines")
        assertTrue(lines.any { it.contains("POST /v1/route/guidance ") }, "guidance was logged: $lines")
        val decimal = Regex("\\d{1,3}\\.\\d{3,}")
        lines.forEach { line ->
            Secret.fragments.forEach { if (line.contains(it)) fail("log line holds a coordinate fragment '$it': $line") }
            decimal.find(line)?.let { fail("log line holds a decimal coordinate '${it.value}': $line") }
        }
    }

    @Test fun successLogsHoldNoCoordinates() {
        exercise { req ->
            when {
                req.url.encodedPath.contains("/trip/") -> json(OSRM_TRIP)
                req.url.host == "valhalla.test" -> json(VALHALLA_2LEGS)
                req.url.parameters["steps"] == "true" -> json(OSRM_STEPS_2LEGS)
                req.url.host == "osrm.test" -> json(OSRM_MULTI)
                else -> json(PHOTON_ONE)
            }
        }
        assertNoCoordinates()
    }

    @Test fun providerErrorsLogNoCoordinates() {
        exercise { respond("upstream error at ${Secret.LAT},${Secret.LON}", HttpStatusCode.BadGateway) }
        assertNoCoordinates()
    }

    @Test fun providerThrottlingLogsNoCoordinates() {
        exercise { respond("", HttpStatusCode.TooManyRequests) }
        assertNoCoordinates()
    }

    @Test fun exceptionsThatQuoteTheUrlAreNotLogged() {
        // A network failure's message often quotes the request URL, which holds the coordinates.
        exercise { req -> throw IOException("connect failed: ${req.url}") }
        assertNoCoordinates()
    }

    @Test fun timeoutsLogNoCoordinates() {
        exercise {
            delay(5_000)
            json(PHOTON_ONE)
        }
        assertNoCoordinates()
    }
}
