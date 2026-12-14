package io.github.vedantjoshi23.kairos.gateway

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * A short-TTL, size-bounded cache of provider answers (FEAT-PROVIDER-GATEWAY §6). Keys use
 * coarsened coordinates ([Coarse]) and never name a client (Law 5). In memory only.
 */
class TtlCache<K : Any, V : Any>(
    private val maxEntries: Int,
    private val ttlMs: Long,
    private val clock: Clock,
) {
    private val map = object : LinkedHashMap<K, Pair<Long, V>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, Pair<Long, V>>): Boolean = size > maxEntries
    }

    @Synchronized
    fun get(key: K): V? {
        val (at, value) = map[key] ?: return null
        if (clock.nowMs() - at > ttlMs) {
            map.remove(key)
            return null
        }
        return value
    }

    @Synchronized
    fun put(key: K, value: V) {
        map[key] = clock.nowMs() to value
    }

    @Synchronized
    fun size(): Int = map.size
}

/**
 * Coordinate coarsening (Law 5; ADR-0004 round 1). Search bias: 2 decimals (about 1 km), and
 * that coarse value is also what Photon receives. Route and reverse points: 4 decimals (about
 * 11 m), for the provider query and the cache key alike, so a cached answer is exactly the
 * answer to the coarsened query.
 */
object Coarse {
    const val BIAS_DECIMALS = 2
    const val POINT_DECIMALS = 4

    fun round(value: Double, decimals: Int): Double = BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP).toDouble()

    fun bias(p: Point): Point = Point(round(p.lat, BIAS_DECIMALS), round(p.lon, BIAS_DECIMALS))

    fun point(p: Point): Point = Point(round(p.lat, POINT_DECIMALS), round(p.lon, POINT_DECIMALS))
}

/** A coordinate as plain decimal text for a provider URL (never "1.0E-4"). */
fun Double.plain(): String = BigDecimal.valueOf(this).stripTrailingZeros().toPlainString()
