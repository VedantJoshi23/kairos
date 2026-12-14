package io.github.vedantjoshi23.kairos.core.config

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI

/** What the gateway said to one POST (STD-API rules 2 and 5). */
sealed interface GatewayResponse {
    /** 200, with the JSON body. */
    data class Ok(val body: String) : GatewayResponse

    /** 429 from the gateway or nginx, or 503 from a busy or failing provider. */
    data class Throttled(val retryAfterS: Long?) : GatewayResponse

    /** Any other non-200 status: the request was refused or the provider found nothing. */
    data class Refused(val status: Int) : GatewayResponse

    /** No answer: no network, a timeout, or a host that cannot be reached. */
    data class Unreachable(val timedOut: Boolean) : GatewayResponse
}

/**
 * The one way to reach the provider gateway (DOM-GATEWAY; ARCH-SYSTEM §4: BC6 and BC7 reach
 * BC10 over HTTP only). Coordinates go in the JSON body, never the URL (STD-API rule 4).
 */
fun interface GatewayTransport {
    suspend fun post(path: String, json: String): GatewayResponse
}

/**
 * [GatewayTransport] over HTTPS to the API base URL the bootstrap resolved ([baseUrl] is read
 * per call, so a newly fetched bootstrap file takes effect without a restart). Plain HTTP is
 * never used (STD-SECURITY rule 4). Bounded timeouts and a response size cap; it never throws,
 * except to propagate cancellation. The alarm path never calls it (Law 9).
 */
class HttpsGatewayTransport(
    private val baseUrl: () -> String,
    private val connectTimeoutMs: Int = 4_000,
    private val readTimeoutMs: Int = 8_000,
) : GatewayTransport {
    override suspend fun post(path: String, json: String): GatewayResponse {
        val target = runCatching { URI(baseUrl().trimEnd('/') + path).toURL() }.getOrNull()
        if (target == null || target.protocol != "https" || target.query != null) return GatewayResponse.Refused(0)
        // Off the main thread: Android throws NetworkOnMainThreadException otherwise (crash on device, 2026-12-14).
        return runInterruptible(Dispatchers.IO) {
            try {
                exchange(target.openConnection() as HttpURLConnection, json)
            } catch (ignored: SocketTimeoutException) {
                GatewayResponse.Unreachable(timedOut = true)
            } catch (ignored: IOException) {
                GatewayResponse.Unreachable(timedOut = false)
            } catch (ignored: RuntimeException) {
                // A platform refusal (e.g. a strict-mode network check or a security exception) must not crash the app.
                GatewayResponse.Unreachable(timedOut = false)
            }
        }
    }

    private fun exchange(connection: HttpURLConnection, json: String): GatewayResponse = try {
        connection.connectTimeout = connectTimeoutMs
        connection.readTimeout = readTimeoutMs
        connection.useCaches = false
        connection.instanceFollowRedirects = false
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        connection.setRequestProperty("Accept", "application/json")
        connection.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
        val status = connection.responseCode
        if (status == HttpURLConnection.HTTP_OK) {
            connection.inputStream.use { readCapped(it) }?.let { GatewayResponse.Ok(it) } ?: GatewayResponse.Refused(status)
        } else {
            classify(status, connection.getHeaderField("Retry-After"))
        }
    } finally {
        connection.disconnect()
    }

    companion object {
        /** A search or route answer is tens of kilobytes; anything far larger is not one. */
        const val MAX_BYTES = 512 * 1024

        /** Status to response: 429 and 503 are throttling, to be retried later; the rest are refusals. */
        fun classify(status: Int, retryAfter: String?): GatewayResponse = when (status) {
            HttpURLConnection.HTTP_OK -> GatewayResponse.Refused(status)
            429, HttpURLConnection.HTTP_UNAVAILABLE -> GatewayResponse.Throttled(retryAfter?.trim()?.toLongOrNull())
            else -> GatewayResponse.Refused(status)
        }

        fun readCapped(input: InputStream, maxBytes: Int = MAX_BYTES): String? {
            val bytes = input.readNBytes(maxBytes + 1)
            return if (bytes.size > maxBytes) null else bytes.toString(Charsets.UTF_8)
        }
    }
}
