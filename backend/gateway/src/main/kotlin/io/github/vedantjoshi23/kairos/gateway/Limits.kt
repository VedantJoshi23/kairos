package io.github.vedantjoshi23.kairos.gateway

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicLong

/**
 * One provider's aggregate pace (DOM-GATEWAY Invariant 1): each request takes the next free
 * slot, at least [minIntervalMs] after the last. A request whose slot is more than [maxWaitMs]
 * away is refused, and so is every request during a cool-off after the provider said 429.
 */
class ProviderGate(
    val provider: String,
    private val minIntervalMs: Long,
    private val maxWaitMs: Long,
    private val clock: Clock,
    private val sleep: suspend (Long) -> Unit = { delay(it) },
) {
    private val mutex = Mutex()

    @Volatile private var nextSlot = 0L
    private val coolUntil = AtomicLong(0)

    /** True once this request may go; false if it is refused. */
    suspend fun acquire(): Boolean {
        val wait = mutex.withLock {
            val now = clock.nowMs()
            val slot = maxOf(now, nextSlot)
            if (now < coolUntil.get() || slot - now > maxWaitMs) {
                null
            } else {
                nextSlot = slot + minIntervalMs
                slot - now
            }
        } ?: return false
        if (wait > 0) sleep(wait)
        return true
    }

    fun coolOff(ms: Long) {
        val until = clock.nowMs() + ms
        coolUntil.updateAndGet { maxOf(it, until) }
    }

    /** True while the provider is cooling off after a 429. */
    fun coolingOff(): Boolean = clock.nowMs() < coolUntil.get()

    /** True when no request holds a slot still to come: the provider's queue is empty. */
    fun idle(): Boolean = clock.nowMs() >= nextSlot
}

/**
 * A fixed one-minute window per client (STD-API rule 5). It holds a salted hash of the client
 * address and a count, nothing else: no coordinates, no queries (Law 5).
 */
class ClientLimiter(
    private val perWindow: Int,
    private val clock: Clock,
    private val windowMs: Long = 60_000,
) {
    private val windows = HashMap<String, LongArray>()

    /** Null if the request may go, otherwise the seconds until the client's window resets. */
    @Synchronized
    fun tryAcquire(client: String): Long? {
        val now = clock.nowMs()
        if (windows.size > MAX_CLIENTS) windows.values.removeIf { now - it[0] >= windowMs }
        val w = windows.getOrPut(client) { longArrayOf(now, 0) }
        if (now - w[0] >= windowMs) {
            w[0] = now
            w[1] = 0
        }
        if (w[1] >= perWindow) return ((w[0] + windowMs - now + 999) / 1_000).coerceAtLeast(1)
        w[1]++
        return null
    }

    private companion object {
        const val MAX_CLIENTS = 10_000
    }
}

/** Client keys for the limiters: a hash under a per-process random salt, kept in memory only. */
class ClientKeys(private val salt: ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }) {
    fun of(address: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        digest.update(address.toByteArray())
        return digest.digest().take(12).joinToString("") { "%02x".format(it) }
    }
}
