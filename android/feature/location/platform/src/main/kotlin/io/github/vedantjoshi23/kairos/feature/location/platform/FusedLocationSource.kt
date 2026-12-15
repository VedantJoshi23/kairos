package io.github.vedantjoshi23.kairos.feature.location.platform

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentApi
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentKind
import io.github.vedantjoshi23.kairos.feature.location.api.DevMovementSimulator
import io.github.vedantjoshi23.kairos.feature.location.api.LocationAccess
import io.github.vedantjoshi23.kairos.feature.location.api.LocationAccessProvider
import io.github.vedantjoshi23.kairos.feature.location.api.LocationFixDto
import io.github.vedantjoshi23.kairos.feature.location.api.LocationSource
import io.github.vedantjoshi23.kairos.feature.location.api.SamplingHint
import io.github.vedantjoshi23.kairos.feature.location.api.SamplingHints
import io.github.vedantjoshi23.kairos.feature.location.data.ConsentStore
import io.github.vedantjoshi23.kairos.feature.location.domain.CadenceController
import io.github.vedantjoshi23.kairos.feature.location.domain.CollectionPolicy
import io.github.vedantjoshi23.kairos.feature.location.domain.SimulatedRoute
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** The only code that touches platform location APIs (Law 13; ARCH-SYSTEM §4 rule 3). */
@Singleton
class AndroidLocationAccess @Inject constructor(@ApplicationContext private val context: Context) : LocationAccessProvider {
    @Volatile var disclosureRecorded: Boolean = false

    /**
     * The Play services check, as a `ConnectionResult` code. A var only so the R26 instrumented
     * test can simulate missing or outdated Play services (STD-TESTING rule 2(h)); production
     * never reassigns it.
     */
    internal var playServicesStatus: () -> Int = { GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) }

    override fun current(): LocationAccess {
        val fine = granted(Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = granted(Manifest.permission.ACCESS_COARSE_LOCATION)
        val lm = context.getSystemService(LocationManager::class.java)
        val gms = playServicesStatus() == ConnectionResult.SUCCESS
        return LocationAccess(
            disclosureRecorded = disclosureRecorded,
            permissionGranted = fine || coarse,
            precise = fine,
            systemLocationOn = lm != null && LocationManagerCompat.isLocationEnabled(lm),
            // Slice 1 has no LocationManager fallback yet, so a missing Play services blocks (R26).
            fixSourceAvailable = gms,
        )
    }

    private fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
}

/** Debug-only synthetic movement (see [DevMovementSimulator]); the route logic is [SimulatedRoute]. */
@Singleton
class DevSimulator @Inject constructor() : DevMovementSimulator {
    private class Run(val route: SimulatedRoute, val holdAt: (Int) -> Boolean)

    private val run = MutableStateFlow<Run?>(null)
    private val _active = MutableStateFlow(false)
    override val active: StateFlow<Boolean> = _active
    override val available: Boolean get() = BuildConfig.DEBUG

    override fun startRoute(from: LatLng, stops: List<LatLng>, speedMps: Double, holdAt: (Int) -> Boolean) {
        if (!available || stops.isEmpty() || speedMps <= 0.0) return
        run.value = Run(SimulatedRoute(from, stops, speedMps), holdAt)
        _active.value = true
    }

    override fun stop() {
        run.value = null
        _active.value = false
    }

    /**
     * Emits a fix every second along the route, waiting at each stop while it is held, then
     * holding at the last stop. Every collector reads the same journey (the trip service and
     * the map both collect).
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    internal fun fixes(): Flow<LocationFixDto> = run.flatMapLatest { r ->
        flow {
            if (r == null) return@flow
            while (true) {
                val now = SystemClock.elapsedRealtime()
                val p = r.route.positionAt(now) { i -> runCatching { r.holdAt(i) }.getOrDefault(false) }
                emit(LocationFixDto(p, accuracyM = 5.0, elapsedMs = now, fromNetwork = false))
                delay(1_000)
            }
        }
    }
}

@Singleton
class FusedLocationSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val access: AndroidLocationAccess,
    private val consent: ConsentApi,
    private val simulator: DevSimulator,
) : LocationSource,
    SamplingHints {
    private val hint = MutableStateFlow(SamplingHint.NORMAL)

    override fun set(hint: SamplingHint) {
        this.hint.value = hint
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun fixes(tripActive: Boolean): Flow<LocationFixDto> =
        // Debug builds only: while the simulator runs, its synthetic fixes replace real ones.
        // It reads no real location, so no permission is involved.
        simulator.active.flatMapLatest { simulating ->
            if (BuildConfig.DEBUG && simulating) simulator.fixes() else realFixes(tripActive)
        }

    @SuppressLint("MissingPermission") // checked through CollectionPolicy before requesting
    private fun realFixes(tripActive: Boolean): Flow<LocationFixDto> = callbackFlow {
        access.disclosureRecorded = consent.isInForce(ConsentKind.LOCATION_DISCLOSURE)
        val a = access.current()
        // A collector is either the trip service (tripActive) or the in-use UI (Law 3, R5).
        if (!CollectionPolicy.mayCollect(a.disclosureRecorded, a.permissionGranted, appInUse = !tripActive, tripActive = tripActive)) {
            close()
            return@callbackFlow
        }
        val client = LocationServices.getFusedLocationProviderClient(context)
        // The cadence (and the GUIDANCE hint, trip scope only) is applied to this one live request
        // through the same callback, so no fix is lost when it changes (DOM-LOCATION v1.1.0 §4).
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.locations.forEach { loc ->
                    trySend(
                        LocationFixDto(
                            position = LatLng(loc.latitude, loc.longitude),
                            accuracyM = loc.accuracy.toDouble(),
                            elapsedMs = loc.elapsedRealtimeNanos / 1_000_000,
                            fromNetwork = loc.provider == LocationManager.NETWORK_PROVIDER,
                        ),
                    )
                }
            }
        }
        val cadence = CadenceController(tripActive) { r ->
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, r.intervalMs).setMinUpdateIntervalMillis(r.minIntervalMs).build()
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        }
        cadence.start()
        val hinting = launch { hint.collect { cadence.set(it) } }
        awaitClose {
            hinting.cancel()
            client.removeLocationUpdates(callback)
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class LocationModule {
    @Binds abstract fun bindSource(impl: FusedLocationSource): LocationSource

    @Binds abstract fun bindHints(impl: FusedLocationSource): SamplingHints

    @Binds abstract fun bindAccess(impl: AndroidLocationAccess): LocationAccessProvider

    @Binds abstract fun bindConsent(impl: ConsentStore): ConsentApi

    @Binds abstract fun bindSimulator(impl: DevSimulator): DevMovementSimulator
}
