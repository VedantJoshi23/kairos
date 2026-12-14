package io.github.vedantjoshi23.kairos.gateway

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import org.slf4j.LoggerFactory
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/** What a provider said. */
sealed interface Fetch {
    data class Body(val text: String) : Fetch

    /** A non-200, non-429 status, with its body (OSRM explains NoRoute in a 400 body). */
    data class Status(val code: Int, val text: String) : Fetch

    /** The provider answered 429. */
    data object Throttled : Fetch

    /** Our own pacing refused the request, or the provider is cooling off. */
    data object Busy : Fetch

    /** A timeout or a network failure. */
    data object Failed : Fetch
}

/** Provider counters (STD-OBSERVABILITY rule 3): requests, errors and throttles per provider. */
class Metrics {
    private val counters = ConcurrentHashMap<String, AtomicLong>()

    fun count(name: String, provider: String) {
        counters.computeIfAbsent("$name{provider=\"$provider\"}") { AtomicLong() }.incrementAndGet()
    }

    fun value(name: String, provider: String): Long = counters["$name{provider=\"$provider\"}"]?.get() ?: 0

    /** Prometheus text format. */
    fun render(): String = counters.entries.sortedBy { it.key }.joinToString("") { "kairos_gateway_${it.key} ${it.value.get()}\n" }
}

/**
 * The HTTP client to providers: an identifying User-Agent on every request (R10), and a
 * bounded timeout. Logs name the provider and the outcome only, never the URL, which carries
 * coordinates, and never an exception message, which can quote it (Law 5).
 */
class Upstream(engine: HttpClientEngine, userAgent: String, timeoutMs: Long, private val metrics: Metrics) {
    private val log = LoggerFactory.getLogger("io.github.vedantjoshi23.kairos.gateway.Upstream")

    private val client = HttpClient(engine) {
        expectSuccess = false
        install(HttpTimeout) {
            requestTimeoutMillis = timeoutMs
            connectTimeoutMillis = minOf(timeoutMs, 3_000)
            socketTimeoutMillis = timeoutMs
        }
        defaultRequest {
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Accept, "application/json")
        }
    }

    suspend fun get(provider: String, url: String, params: List<Pair<String, String>>): Fetch {
        metrics.count("provider_requests_total", provider)
        return try {
            val response = client.get(url) { params.forEach { (k, v) -> parameter(k, v) } }
            when (response.status) {
                HttpStatusCode.OK -> Fetch.Body(response.bodyAsText())
                HttpStatusCode.TooManyRequests -> {
                    metrics.count("provider_throttled_total", provider)
                    log.warn("provider={} outcome=throttled", provider)
                    Fetch.Throttled
                }
                else -> {
                    metrics.count("provider_errors_total", provider)
                    log.warn("provider={} outcome=status-{}", provider, response.status.value)
                    Fetch.Status(response.status.value, response.bodyAsText())
                }
            }
        } catch (e: CancellationException) {
            // A timeout can surface as a cancellation; only a cancelled caller rethrows.
            if (!currentCoroutineContext().isActive) throw e
            failed(provider, e)
        } catch (e: Exception) {
            failed(provider, e)
        }
    }

    private fun failed(provider: String, e: Exception): Fetch {
        metrics.count("provider_errors_total", provider)
        log.warn("provider={} outcome=failed cause={}", provider, e::class.simpleName)
        return Fetch.Failed
    }

    fun close() = client.close()
}
