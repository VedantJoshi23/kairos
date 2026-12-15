package io.github.vedantjoshi23.kairos

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.location.api.DevMovementSimulator
import io.github.vedantjoshi23.kairos.feature.location.api.LocationAccess
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightInput
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService

/** With no known position, a simulation starts this far north of the destination (debug builds only). */
internal fun offsetNorth(p: LatLng, meters: Double): LatLng =
    LatLng((p.lat + meters / 111_195.0).coerceAtMost(89.0), p.lon)

/**
 * Debug builds only (KC-176): drives the simulator through every remaining stop of [trip] in
 * its planned order (not done, not removed), waiting at each while one of its alarms rings, so
 * after a dismissal it drives on to the next. With no stop left it drives to the destination.
 */
internal fun simulateTrip(simulator: DevMovementSimulator, trip: TripService.Companion.Status, me: LatLng?, kmh: Double) {
    val ahead = trip.stops.filter { it.state != StopState.DONE }
    val ids = ahead.map { it.id }
    val stops = ahead.map { LatLng(it.lat, it.lon) }.ifEmpty { listOf(LatLng(trip.lat, trip.lon)) }
    val from = me ?: offsetNorth(stops.first(), 15_000.0)
    simulator.startRoute(from, stops, kmh / 3.6) { i ->
        val id = ids.getOrNull(i)
        id != null && TripService.status.value?.ringing.orEmpty().any { it.stopId.value == id }
    }
}

/** The runtime permissions a trip needs (FEAT-LOCATION-CONSENT §3; never background location, Law 3). */
internal fun locationPermissions(): Array<String> = buildList {
    add(Manifest.permission.ACCESS_FINE_LOCATION)
    add(Manifest.permission.ACCESS_COARSE_LOCATION)
    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
}.toTypedArray()

/** A pre-flight finding's "Fix" (R26): the system screen that fixes it, or the location request. */
internal fun openPreflightFix(item: PreflightItem, ctx: Context, requestLocation: () -> Unit) {
    when (item) {
        PreflightItem.SYSTEM_LOCATION -> ctx.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        PreflightItem.FULL_SCREEN_INTENT -> if (Build.VERSION.SDK_INT >= 34) {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).setData(android.net.Uri.parse("package:" + ctx.packageName)))
        }
        PreflightItem.NOTIFICATIONS -> ctx.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName),
        )
        PreflightItem.ALARM_VOLUME -> ctx.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS))
        PreflightItem.ALARM_TONE -> Unit // nothing to open: the bundled tone rings instead (R28)
        else -> requestLocation()
    }
}

/** R26 inputs, read fresh on every start. A running simulation stands in for a fix source. */
internal fun preflightInputOf(ctx: Context, access: LocationAccess, smallestRadiusM: Double, disclosed: Boolean): PreflightInput {
    val audio = ctx.getSystemService(AudioManager::class.java)
    val nm = ctx.getSystemService(NotificationManager::class.java)
    return PreflightInput(
        disclosureRecorded = disclosed,
        locationPermissionGranted = access.permissionGranted,
        systemLocationOn = access.systemLocationOn,
        fixSourceAvailable = access.fixSourceAvailable,
        preciseGranted = access.precise,
        reportedAccuracyM = null,
        notificationsGranted = NotificationManagerCompat.from(ctx).areNotificationsEnabled(),
        alarmVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM),
        alarmVolumeMax = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM),
        fullScreenIntentAvailable = if (Build.VERSION.SDK_INT >= 34) nm.canUseFullScreenIntent() else true,
        smallestRadiusM = smallestRadiusM,
    )
}
