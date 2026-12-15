package io.github.vedantjoshi23.kairos.feature.routing.domain

/**
 * Fair use of the gateway (ADR-0013 point 6; FEAT-TURN-BY-TURN §3): a reroute is asked at most
 * once every 30 s and at most 30 times an hour, and never before a Retry-After has passed. A
 * route the user asks for (a start, a stop edit) skips the 30 s gap but not the rest.
 */
class RerouteGate(private val nowMs: () -> Long) {
    private val sentAtMs = ArrayDeque<Long>()
    private var pausedUntilMs = 0L

    /** An automatic reroute. */
    fun mayReroute(): Boolean = allowed(MIN_GAP_MS)

    /** A route the user asked for. */
    fun mayStart(): Boolean = allowed(0L)

    private fun allowed(gapMs: Long): Boolean {
        val now = nowMs()
        while (sentAtMs.isNotEmpty() && now - sentAtMs.first() >= HOUR_MS) sentAtMs.removeFirst()
        val last = sentAtMs.lastOrNull()
        return now >= pausedUntilMs && sentAtMs.size < PER_HOUR && (last == null || now - last >= gapMs)
    }

    fun noteRequest() {
        sentAtMs.addLast(nowMs())
    }

    /** The gateway said 429 or 503: nothing is asked before [retryAfterS] (at least the 30 s gap) has passed. */
    fun noteBusy(retryAfterS: Long?) {
        val waitMs = maxOf(MIN_GAP_MS, (retryAfterS ?: 0L).coerceIn(0L, HOUR_S) * 1000L)
        pausedUntilMs = nowMs() + waitMs
    }

    companion object {
        const val MIN_GAP_MS = 30_000L
        const val PER_HOUR = 30
        private const val HOUR_S = 3_600L
        private const val HOUR_MS = HOUR_S * 1000L
    }
}
