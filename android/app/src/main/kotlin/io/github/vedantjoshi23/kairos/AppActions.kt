package io.github.vedantjoshi23.kairos

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightItem

/** With no known position, a simulation starts this far north of the destination (debug builds only). */
internal fun offsetNorth(p: LatLng, meters: Double): LatLng =
    LatLng((p.lat + meters / 111_195.0).coerceAtMost(89.0), p.lon)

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
        PreflightItem.ALARM_TONE -> Unit // nothing to open: the bundled tone rings instead (R28)
        else -> requestLocation()
    }
}
