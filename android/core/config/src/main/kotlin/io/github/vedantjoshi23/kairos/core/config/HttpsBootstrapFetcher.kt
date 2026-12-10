package io.github.vedantjoshi23.kairos.core.config

import kotlinx.coroutines.runInterruptible
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Fetches the bootstrap file over HTTPS only (STD-SECURITY rule 4), with normal TLS
 * validation, short timeouts, no cache and a size cap. Returns null for anything but a
 * 200 response; network errors are thrown and handled by [BootstrapClient].
 */
class HttpsBootstrapFetcher(
    private val url: String,
    private val connectTimeoutMs: Int = 5_000,
    private val readTimeoutMs: Int = 5_000,
) : BootstrapFetcher {
    override suspend fun fetch(): String? {
        val target = URL(url)
        if (target.protocol != "https") return null
        return runInterruptible {
            val connection = target.openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = connectTimeoutMs
                connection.readTimeout = readTimeoutMs
                connection.useCaches = false
                connection.setRequestProperty("Accept", "application/json")
                // Redirects stay on HTTPS: HttpURLConnection never follows https -> http.
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    null
                } else {
                    connection.inputStream.use { readCapped(it, BootstrapCodec.MAX_BYTES) }
                }
            } finally {
                connection.disconnect()
            }
        }
    }

    internal companion object {
        /** The text in [input], or null if it is longer than [maxBytes]. */
        fun readCapped(input: InputStream, maxBytes: Int): String? {
            val bytes = input.readNBytes(maxBytes + 1)
            return if (bytes.size > maxBytes) null else bytes.toString(Charsets.UTF_8)
        }
    }
}
