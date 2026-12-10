package io.github.vedantjoshi23.kairos.core.config

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Fetches the raw bootstrap file. It may throw or hang; [BootstrapClient] bounds both. */
fun interface BootstrapFetcher {
    suspend fun fetch(): String?
}

/** The on-device last-known-good endpoints (ARCH-SYSTEM §1: a non-user cache in CE storage). */
interface LastKnownGoodStore {
    suspend fun read(): BootstrapConfig?

    suspend fun write(config: BootstrapConfig)
}

/**
 * The bootstrap-config client (DOM-KERNEL `core/config`; FEAT-SKINNED-MAP §3; STD-SECURITY
 * rule 4). [current] is always usable and never waits: the built-in default until the
 * last-known-good value is read, then that, then the fetched file once it is accepted.
 *
 * [refresh] runs on [io] and is bounded by [fetchTimeoutMs], so no network call blocks
 * startup or the map (Law 9). It never throws, except to propagate cancellation. A fetched
 * file is used only if [ConfigResolver] accepts it (HTTPS, exact-host allowlist), and only
 * an accepted file replaces the last-known-good value. The alarm path never calls this.
 */
class BootstrapClient(
    private val resolver: ConfigResolver,
    private val fetcher: BootstrapFetcher,
    private val store: LastKnownGoodStore,
    private val io: CoroutineDispatcher,
    private val fetchTimeoutMs: Long = FETCH_TIMEOUT_MS,
) {
    private val state = MutableStateFlow(resolver.resolve(null, null))

    /** The endpoints in use and where they came from. */
    val resolution: StateFlow<ConfigResolver.Resolution> = state.asStateFlow()

    fun current(): ConfigResolver.Resolution = state.value

    /** Reads last-known-good, fetches the file, resolves fetched -> last-known-good -> built-in. */
    suspend fun refresh(): ConfigResolver.Resolution = withContext(io) {
        val lastKnownGood = guarded { store.read() }
        state.value = resolver.resolve(null, lastKnownGood)
        val fetched = guarded { withTimeoutOrNull(fetchTimeoutMs) { fetcher.fetch() } }?.let(BootstrapCodec::decode)
        val result = resolver.resolve(fetched, lastKnownGood)
        if (result.source == ConfigResolver.Source.FETCHED && result.config != lastKnownGood) {
            guarded { store.write(result.config) }
        }
        state.value = result
        result
    }

    /** Any failure is a fallback, not a crash; cancellation still propagates. */
    private suspend fun <T> guarded(block: suspend () -> T): T? = runCatching { block() }
        .onFailure { if (it is CancellationException) throw it }
        .getOrNull()

    companion object {
        /** The whole fetch, connection included. The fetcher's own timeouts are shorter. */
        const val FETCH_TIMEOUT_MS = 10_000L
    }
}
