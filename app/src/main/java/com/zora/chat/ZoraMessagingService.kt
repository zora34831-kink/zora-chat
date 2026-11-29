package com.zora.chat

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class ZoraMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        FirebaseAuth.getInstance().currentUser?.uid?.let { uid ->
            FirebaseFirestore.getInstance().collection("users").document(uid)
                .collection("private").document("device")
                .set(mapOf("fcmToken" to token, "updatedAt" to FieldValue.serverTimestamp()))
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val chatId = message.data["chatId"]
        val messageId = message.data["messageId"]
        FirebaseAuth.getInstance().currentUser?.uid?.let { uid ->
            if (!chatId.isNullOrBlank() && !messageId.isNullOrBlank()) {
                FirebaseFirestore.getInstance().collection("chats").document(chatId)
                    .collection("messages").document(messageId)
                    .update("deliveredTo", com.google.firebase.firestore.FieldValue.arrayUnion(uid))
            }
        }
        val title = message.notification?.title ?: message.data["title"] ?: "ZORA CHAT"
        val body = message.notification?.body ?: message.data["body"] ?: "Ada pembaruan baru."
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "zora_messages"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(channelId, "Pesan dan panggilan", NotificationManager.IMPORTANCE_HIGH))
        }
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("chatId", message.data["chatId"])
            putExtra("callId", message.data["callId"])
        }
        val notificationKey = message.data["callId"] ?: message.data["messageId"] ?: chatId ?: System.currentTimeMillis().toString()
        val pending = PendingIntent.getActivity(this, notificationKey.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
    }
}
