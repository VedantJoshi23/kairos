package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Whether Kairos's own map activity is resumed: the app is in front, so the screen is on and
 * unlocked. Then Android shows a full-screen intent only as a heads-up, so the alert adapter
 * opens the alarm screen itself, which a visible app may do (FEAT-ARRIVAL-ALARM §3; UX-BRIEF
 * §3.7). app/ reports its activity's onResume and onPause. In memory only.
 */
object AppForeground {
    private val resumed = AtomicInteger(0)
    private val lastStartMs = AtomicLong(Long.MIN_VALUE / 2)

    /**
     * Alerts raised together (two stops' alarms on one fix) open one alarm screen: it lists every
     * ringing alarm from the trip's status. A second start before the first screen is up would
     * stack a second screen, so starts within [START_DEBOUNCE_MS] of the last are skipped; each
     * alert's notification is still posted.
     */
    fun claimAlarmScreenStart(nowMs: Long = SystemClock.elapsedRealtime()): Boolean {
        val last = lastStartMs.get()
        return nowMs - last >= START_DEBOUNCE_MS && lastStartMs.compareAndSet(last, nowMs)
    }

    private const val START_DEBOUNCE_MS = 2_000L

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
