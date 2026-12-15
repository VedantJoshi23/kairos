package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import kotlin.math.roundToLong

/**
 * The precision-6 encoded polyline of the guidance answer (the format the gateway sends and
 * navigation-core reads): latitude then longitude, each as a zig-zag varint delta in 1e-6 degrees.
 * Malformed input decodes to the points read so far; it never throws.
 */
object Polyline6 {
    private const val SCALE = 1e6
    private const val CHUNK_MASK = 0x1f
    private const val CONTINUE_BIT = 0x20
    private const val OFFSET = 63

    fun decode(encoded: String): List<LatLng> {
        val out = ArrayList<LatLng>()
        var index = 0
        var lat = 0L
        var lon = 0L
        while (index < encoded.length) {
            val dLat = readValue(encoded, index)
            val dLon = readValue(encoded, dLat.second)
            index = dLon.second
            if (dLat.second > encoded.length || dLon.second > encoded.length) break
            lat += dLat.first
            lon += dLon.first
            out += LatLng(lat / SCALE, lon / SCALE)
        }
        return out
    }

    fun encode(points: List<LatLng>): String {
        val sb = StringBuilder()
        var lat = 0L
        var lon = 0L
        points.forEach { p ->
            val nLat = (p.lat * SCALE).roundToLong()
            val nLon = (p.lon * SCALE).roundToLong()
            writeValue(sb, nLat - lat)
            writeValue(sb, nLon - lon)
            lat = nLat
            lon = nLon
        }
        return sb.toString()
    }

    /** One value from [from]; the second is the index after it. An unfinished value reads as running past the end. */
    private fun readValue(s: String, from: Int): Pair<Long, Int> {
        var i = from
        var result = 0L
        var shift = 0
        var more = true
        while (more && i < s.length) {
            val b = s[i].code - OFFSET
            i++
            result = result or ((b and CHUNK_MASK).toLong() shl shift)
            shift += 5
            more = b >= CONTINUE_BIT
        }
        if (more) i = s.length + 1
        return (if (result and 1L != 0L) (result shr 1).inv() else result shr 1) to i
    }

    private fun writeValue(sb: StringBuilder, delta: Long) {
        var v = if (delta < 0) (delta shl 1).inv() else delta shl 1
        while (v >= CONTINUE_BIT) {
            sb.append((((v and CHUNK_MASK.toLong()) or CONTINUE_BIT.toLong()) + OFFSET).toInt().toChar())
            v = v shr 5
        }
        sb.append((v + OFFSET).toInt().toChar())
    }
}
