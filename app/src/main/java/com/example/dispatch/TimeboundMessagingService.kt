package com.example.dispatch

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

const val TRIP_CHANNEL_ID = "trips"

fun createTripChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(TRIP_CHANNEL_ID, "Trip updates", NotificationManager.IMPORTANCE_HIGH)
        )
    }
}

class TimeboundMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        CoroutineScope(Dispatchers.IO).launch {
            DispatchRepository.get(applicationContext).registerPushToken(token)
        }
    }

    // Called while the app is open; in the background Android shows the notification itself
    override fun onMessageReceived(message: RemoteMessage) {
        val note = message.notification ?: return
        createTripChannel(this)
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val built = NotificationCompat.Builder(this, TRIP_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(note.title)
            .setContentText(note.body)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        // Silently ignored by Android if the notification permission was refused
        getSystemService(NotificationManager::class.java).notify(message.messageId.hashCode(), built)
    }
}
