package io.github.vedantjoshi23.kairos

import java.util.concurrent.atomic.AtomicBoolean

/**
 * A one-shot request from Settings to the map: "show the location disclosure" (DIV-027, readiness Fix
 * for a consent that is not in force). The map takes it when it next appears; it never opens a system
 * permission screen first (Law 3's consent comes before any permission).
 */
internal object DisclosureRequest {
    private val pending = AtomicBoolean(false)

    fun request() = pending.set(true)

    /** True once, for the request made since the last take. */
    fun take(): Boolean = pending.getAndSet(false)
}
