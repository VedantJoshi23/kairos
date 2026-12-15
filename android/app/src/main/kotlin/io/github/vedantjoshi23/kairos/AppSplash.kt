package io.github.vedantjoshi23.kairos

import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import io.github.vedantjoshi23.kairos.core.designsystem.systemAnimationsOff

/**
 * The splash (UX-BRIEF §2.3): it stays until the first style is produced ([styleReady]), capped at
 * 1 s (STD-PERFORMANCE), then fades out over 200 ms. With the system's animations off or the in-app
 * Reduce motion on ([reduceMotion], UX-13) it is removed without the fade. Call it before super.onCreate.
 */
internal fun installAppSplash(activity: ComponentActivity, styleReady: () -> Boolean, reduceMotion: () -> Boolean) {
    val splash = activity.installSplashScreen()
    val started = SystemClock.elapsedRealtime()
    splash.setKeepOnScreenCondition { !styleReady() && SystemClock.elapsedRealtime() - started < 1_000 }
    splash.setOnExitAnimationListener { provider ->
        if (systemAnimationsOff(activity) || reduceMotion()) {
            provider.remove()
        } else {
            // The icon view is null when the app starts without a launcher icon (shortcuts, adb, some
            // launchers), so only the splash view itself is animated (EVD-057).
            provider.view.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setDuration(200).withEndAction { provider.remove() }.start()
        }
    }
}
