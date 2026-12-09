package com.zora.chat

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.media.AudioAttributes
import android.media.RingtoneManager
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
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (!chatId.isNullOrBlank() && !messageId.isNullOrBlank() && uid != null) {
            FirebaseFirestore.getInstance().collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update("deliveredTo", FieldValue.arrayUnion(uid))
        }
        val isIncomingCall = message.data["type"] == "call" || !message.data["callId"].isNullOrBlank()
        if (!isIncomingCall && !chatId.isNullOrBlank() && uid != null) {
            val firestore = FirebaseFirestore.getInstance()
            val senderUid = message.data["senderUid"]
            firestore.collection("users").document(uid).get()
                .addOnSuccessListener userCheck@ { user ->
                    val blockedUsers = (user.get("blockedUsers") as? List<*>)?.filterIsInstance<String>().orEmpty()
                    if (!senderUid.isNullOrBlank() && senderUid in blockedUsers) return@userCheck
                    firestore.collection("chats").document(chatId).get()
                        .addOnSuccessListener chatCheck@ { chat ->
                            val mutedBy = (chat.get("mutedBy") as? List<*>)?.filterIsInstance<String>().orEmpty()
                            if (uid !in mutedBy) showNotification(message)
                        }
                        .addOnFailureListener { showNotification(message) }
                }
                .addOnFailureListener { showNotification(message) }
        } else showNotification(message)
    }

    private fun showNotification(message: RemoteMessage) {
        val chatId = message.data["chatId"]
        val title = message.notification?.title ?: message.data["title"] ?: "ZORA CHAT"
        val body = message.notification?.body ?: message.data["body"] ?: "Ada pembaruan baru."
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val isIncomingCall = message.data["type"] == "call" || !message.data["callId"].isNullOrBlank()
        val channelId = if (isIncomingCall) "zora_incoming_calls_v2" else "zora_messages_v2"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = if (isIncomingCall) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(channelId, if (isIncomingCall) "Panggilan masuk" else "Pesan ZORA CHAT", importance)
            if (isIncomingCall) {
                channel.description = "Peringatan panggilan suara dan video masuk"
                channel.enableVibration(true)
                channel.vibrationPattern = longArrayOf(0, 450, 250, 450, 250, 700)
                channel.setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                )
            }
            manager.createNotificationChannel(channel)
        }
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("chatId", message.data["chatId"])
            putExtra("callId", message.data["callId"])
            putExtra("channelId", message.data["channelId"])
            putExtra("postId", message.data["postId"])
        }
        val notificationKey = message.data["callId"] ?: message.data["messageId"] ?: message.data["postId"] ?: chatId ?: System.currentTimeMillis().toString()
        val pending = PendingIntent.getActivity(this, notificationKey.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .setAutoCancel(!isIncomingCall)
            .setOngoing(isIncomingCall)
            .setCategory(if (isIncomingCall) NotificationCompat.CATEGORY_CALL else NotificationCompat.CATEGORY_MESSAGE)
            .setTimeoutAfter(if (isIncomingCall) 60_000L else 0L)
            .setPriority(if (isIncomingCall) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_DEFAULT)
            .build()
        manager.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
    }
}
