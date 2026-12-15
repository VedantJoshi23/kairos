package io.github.vedantjoshi23.kairos.feature.map.platform

import android.content.Context
import org.maplibre.android.MapLibre
import org.maplibre.android.offline.OfflineManager

/**
 * The map library's own tile cache (Privacy policy: "map tiles the map has already shown").
 * Local erasure empties it (Law 6; FEAT-LOCAL-ERASURE). Kairos stores no offline regions.
 */
object MapCaches {
    /** Clears the ambient tile cache; [onDone] gets true once the library confirms. Call on the main thread. */
    fun clearAmbient(context: Context, onDone: (Boolean) -> Unit) {
        val app = context.applicationContext
        val started = runCatching {
            MapLibre.getInstance(app)
            OfflineManager.getInstance(app).clearAmbientCache(
                object : OfflineManager.FileSourceCallback {
                    override fun onSuccess() = onDone(true)

                    override fun onError(message: String) = onDone(false)
                },
            )
        }
        if (started.isFailure) onDone(false)
    }
}
