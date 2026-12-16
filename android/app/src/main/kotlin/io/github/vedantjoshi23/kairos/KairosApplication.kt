package io.github.vedantjoshi23.kairos

import android.app.Application
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import io.github.vedantjoshi23.kairos.erasure.AppErasure
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentApi
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import javax.inject.Inject

/**
 * Direct-boot rule (ADR-0002): onCreate and every eagerly created singleton must never
 * touch credential-encrypted storage. Nothing is initialised here.
 */
@HiltAndroidApp
class KairosApplication : Application() {
    @Inject lateinit var consent: Lazy<ConsentApi>

    override fun onCreate() {
        super.onCreate()
        // Installs a handler only; it writes nothing until a crash (direct-boot safe).
        CrashGuard.install(this)
        // Finishes an erasure a crash interrupted (Law 6); touches CE storage only after unlock.
        AppErasure.resumeWhenUnlocked(this, consent = { consent.get() })
        // DIV-050: logs earlier process exits (logcat only) on the first start after unlock.
        AppErasure.logExitsWhenUnlocked(this)
        AppErasure.resumeWhenTripEnds(this, { consent.get() }, TripService.active)
    }
}
