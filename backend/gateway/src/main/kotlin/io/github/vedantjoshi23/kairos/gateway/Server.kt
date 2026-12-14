package io.github.vedantjoshi23.kairos.gateway

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.hooks.ResponseSent
import io.ktor.server.application.install
import io.ktor.server.plugins.origin
import io.ktor.server.request.contentLength
import io.ktor.server.request.contentType
import io.ktor.server.request.header
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.request.queryString
import io.ktor.server.request.receiveText
import io.ktor.server.response.header
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.util.AttributeKey
import kotlinx.coroutines.CancellationException
import org.slf4j.LoggerFactory
import java.net.InetAddress

private val log = LoggerFactory.getLogger("io.github.vedantjoshi23.kairos.gateway.Access")
private val StartedAt = AttributeKey<Long>("kairos.startedAt")
private val ProblemJson = ContentType.parse("application/problem+json")

/** Paths the access log may name; any other path is logged as "(other)", since a path can carry anything. */
private val KNOWN_PATHS = setOf("/health", "/metrics") + Endpoint.entries.map { it.path }

/**
 * The location-free access log (Law 5; STD-SECURITY rule 7): method, a known endpoint, status
 * and duration. No query string, no body, no client address.
 */
val AccessLog = createApplicationPlugin("KairosAccessLog") {
    onCall { call -> call.attributes.put(StartedAt, System.nanoTime()) }
    on(ResponseSent) { call ->
        val started = call.attributes.getOrNull(StartedAt) ?: return@on
        val path = call.request.path().takeIf { it in KNOWN_PATHS } ?: "(other)"
        log.info("{} {} {} {}ms", call.request.httpMethod.value, path, call.response.status()?.value, (System.nanoTime() - started) / 1_000_000)
    }
}

fun Application.gatewayModule(gateway: Gateway) {
    install(AccessLog)
    routing {
        // STD-API Exceptions: /health is unversioned.
        get("/health") {
            call.respondText("{\"status\":\"ok\",\"version\":\"${GatewayConfig.VERSION}\"}", ContentType.Application.Json)
        }
        // STD-OBSERVABILITY rule 3: provider request, error and throttle counters.
        get("/metrics") { call.respondText(gateway.metrics.render(), ContentType.Text.Plain) }
        Endpoint.entries.forEach { endpoint ->
            post(endpoint.path) { call.serve(gateway, endpoint) }
        }
    }
}

private suspend fun ApplicationCall.serve(gateway: Gateway, endpoint: Endpoint) {
    val reply = try {
        when {
            // STD-API rule 4: coordinates in POST bodies only, never in the URL.
            request.queryString().isNotEmpty() -> Gateway.problem(400, "query-string", "Parameters go in the body", "Send parameters as a JSON body, never in the URL.")
            !request.contentType().match(ContentType.Application.Json) -> Gateway.problem(415, "unsupported-media-type", "JSON only")
            (request.contentLength() ?: 0) > Gateway.MAX_BODY_BYTES -> Gateway.problem(413, "too-large", "The body is too large")
            else -> gateway.admit(endpoint, clientAddress()) ?: readAndAnswer(gateway, endpoint)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // The class only: a message can quote the request (Law 5).
        log.error("endpoint={} unhandled={}", endpoint.path, e::class.simpleName)
        Gateway.problem(500, "internal", "Internal error")
    }
    reply.retryAfterS?.let { response.header(HttpHeaders.RetryAfter, it.toString()) }
    response.header(HttpHeaders.CacheControl, "no-store")
    respondText(reply.body, if (reply.isProblem) ProblemJson else ContentType.Application.Json, HttpStatusCode.fromValue(reply.status))
}

private suspend fun ApplicationCall.readAndAnswer(gateway: Gateway, endpoint: Endpoint): Reply {
    val body = receiveText()
    if (body.length > Gateway.MAX_BODY_BYTES) return Gateway.problem(413, "too-large", "The body is too large")
    return gateway.answer(endpoint, body)
}

/**
 * The client for the per-client caps. nginx is the only peer on 127.0.0.1 (or the Docker bridge)
 * and sets X-Forwarded-For to the real address; from anyone else the header is ignored.
 */
private fun ApplicationCall.clientAddress(): String {
    val peer = request.origin.remoteAddress
    val forwarded = request.header(HttpHeaders.XForwardedFor)?.substringBefore(',')?.trim()?.takeIf { it.isNotEmpty() }
    return if (forwarded != null && isLocalPeer(peer)) forwarded else peer
}

private fun isLocalPeer(address: String): Boolean = address == "localhost" ||
    (IP_LITERAL.matches(address) && runCatching { InetAddress.getByName(address) }.getOrNull()?.let { it.isLoopbackAddress || it.isSiteLocalAddress } == true)

/** An IPv4 or IPv6 literal, so InetAddress.getByName never does a DNS lookup. */
private val IP_LITERAL = Regex("^[0-9.]+$|^[0-9A-Fa-f:.]*:[0-9A-Fa-f:.]*$")
