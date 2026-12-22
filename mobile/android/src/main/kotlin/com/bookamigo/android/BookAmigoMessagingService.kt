package com.bookamigo.android

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.bookamigo.shared.platform.NotificationDeepLinkBus
import com.bookamigo.shared.platform.NotificationDeepLinkTarget
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Receives FCM push notifications for incoming job offers and booking lifecycle updates,
 * posting heads-up system notifications when backgrounded/terminated and routing taps cleanly
 * via [MainActivity] and [NotificationDeepLinkBus].
 */
class BookAmigoMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        val data = remoteMessage.data
        val bookingId = data["bookingId"]
        val offerId = data["offerId"]
        val openScreen = data["openScreen"] ?: "AGENT_JOB_REQUESTS"

        val title = remoteMessage.notification?.title ?: data["title"] ?: "BookAmigo Update"
        val body = remoteMessage.notification?.body ?: data["body"] ?: "Tap to view latest booking details."

        showSystemNotification(title = title, body = body, bookingId = bookingId, offerId = offerId, openScreen = openScreen)
    }

    private fun showSystemNotification(
        title: String,
        body: String,
        bookingId: String?,
        offerId: String?,
        openScreen: String,
    ) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channelId = "bookamigo_jobs"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "BookAmigo Job Requests",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Incoming service job requests and booking updates."
            }
            manager.createNotificationChannel(channel)
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("openScreen", openScreen)
            if (!bookingId.isNullOrBlank()) putExtra("bookingId", bookingId)
            if (!offerId.isNullOrBlank()) putExtra("offerId", offerId)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            (bookingId ?: openScreen).hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify((bookingId ?: title).hashCode(), notification)
    }
}
