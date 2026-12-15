package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.Channels

/**
 * Test stand-in for TripService's foreground notification: the same channel, ongoing and silent
 * flags and CATEGORY_SERVICE as TripService.ongoing(), but type shortService, because the real
 * location type needs a granted location permission (KC-288).
 */
class FgsStub : Service() {
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Channels.ensure(this)
        val n = NotificationCompat.Builder(this, Channels.TRIP)
            .setSmallIcon(R.drawable.ic_stat_kairos)
            .setContentTitle("Trip to D1")
            .setContentText("FGS stub")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
        val type = if (android.os.Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE else 0
        ServiceCompat.startForeground(this, 4242, n, type)
        return START_NOT_STICKY
    }
}
