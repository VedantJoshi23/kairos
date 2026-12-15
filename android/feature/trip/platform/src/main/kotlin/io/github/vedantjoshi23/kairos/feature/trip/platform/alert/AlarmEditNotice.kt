package io.github.vedantjoshi23.kairos.feature.trip.platform.alert

import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.vedantjoshi23.kairos.feature.trip.platform.R

/**
 * "Alarm changes not saved": posted when an "Edit alarms" save was refused while the app was out of sight
 * (DIV-025 item 2; Law 1). It sits on the prompt channel on purpose: a ringing arrival alarm clears
 * prompt-channel notices before it posts (KC-275), because the ring is the louder signal and Android 16
 * would otherwise group the two and silence the alarm. It never carries a place or a distance (Law 8).
 */
object AlarmEditNotice {
    private const val ID = 0x4B54

    fun post(context: Context) {
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val pi = open?.let { PendingIntent.getActivity(context, ID, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }
        val builder = NotificationCompat.Builder(context, Channels.PROMPT)
            .setSmallIcon(R.drawable.ic_stat_kairos)
            .setColor(Notifications.BRAND_AMBER)
            .setContentTitle("Alarm changes not saved")
            .setContentText("Your trip's alarms are unchanged. Open Kairos to check them and try again.")
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        if (pi != null) builder.setContentIntent(pi)
        NotificationManagerCompat.from(context).notifySafely(ID) { builder.build() }
    }

    fun clear(context: Context) = NotificationManagerCompat.from(context).cancel(ID)
}
