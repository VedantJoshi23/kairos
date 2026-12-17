package io.github.vedantjoshi23.kairos.feature.map.platform

import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style

/**
 * Style generations (bug 14). Every skin switch starts a new generation; work that holds a [Style]
 * across a frame or a callback (the pin-drop animation, a style-load callback) asks [isCurrent]
 * first, because MapLibre throws IllegalStateException ("Calling getLayer when a newer style is
 * loading") when an old Style is touched after a newer one has begun to load. Main thread only.
 */
internal class StyleGate {
    private var generation = 0L

    val current: Long get() = generation

    fun beginSwitch(): Long = ++generation

    fun isCurrent(generation: Long): Boolean = generation == this.generation
}

/** The map's style only while it is fully loaded; null while a switch is in progress. */
internal fun MapLibreMap.loadedStyle(): Style? = style?.takeIf { it.isFullyLoaded }
