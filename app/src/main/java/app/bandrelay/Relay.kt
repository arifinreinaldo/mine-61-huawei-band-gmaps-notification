package app.bandrelay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.graphics.drawable.Icon

object Relay {
    private const val CHANNEL = "steps"

    fun post(context: Context, title: String, body: String): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        // Keep it high and audible: a silent channel did not reach the band through Huawei Health.
        manager.deleteNotificationChannel("steps_quiet")
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Trip steps", NotificationManager.IMPORTANCE_HIGH)
        )
        if (!manager.areNotificationsEnabled()) return false
        val prefs = context.getSharedPreferences("relay", Context.MODE_PRIVATE)
        val id = prefs.getInt("lastId", 0) + 1
        prefs.edit().putInt("lastId", id).apply()
        // A new ID each time, so the forwarder treats it as a new message and the band buzzes.
        manager.cancel(id - 1)
        manager.notify(
            id,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_route)
                .setLargeIcon(Icon.createWithResource(context, R.drawable.ic_launcher))
                .setContentTitle(title)
                .setContentText(body)
                .build()
        )
        return true
    }

    fun cancel(context: Context) {
        // cancelAll, not the last ID: nothing of ours should outlive the trip.
        context.getSystemService(NotificationManager::class.java).cancelAll()
    }
}
