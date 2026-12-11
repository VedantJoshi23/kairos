package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import java.util.concurrent.atomic.AtomicInteger

/**
 * Whether Kairos's own map activity is resumed: the app is in front, so the screen is on and
 * unlocked. Then Android shows a full-screen intent only as a heads-up, so the alert adapter
 * opens the alarm screen itself, which a visible app may do (FEAT-ARRIVAL-ALARM §3; UX-BRIEF
 * §3.7). app/ reports its activity's onResume and onPause. In memory only.
 */
object AppForeground {
    private val resumed = AtomicInteger(0)

    fun onResume() {
        resumed.incrementAndGet()
    }

    fun onPause() {
        resumed.updateAndGet { (it - 1).coerceAtLeast(0) }
    }

    /** True while the app is resumed on an interactive, unlocked screen. */
    fun isInFront(context: Context): Boolean {
        if (resumed.get() <= 0) return false
        val interactive = context.getSystemService(PowerManager::class.java)?.isInteractive ?: false
        val locked = context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked ?: true
        return interactive && !locked
    }
}
