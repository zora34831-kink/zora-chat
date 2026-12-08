const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { Timestamp, FieldValue } = require("firebase-admin/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const crypto = require("node:crypto");

initializeApp();
const db = getFirestore();

async function sendToUsers(uids, payload) {
  const unique = [...new Set(uids)].filter(Boolean);
  const docs = await Promise.all(unique.map((uid) => db.collection("users").doc(uid).get()));
  const now = Date.now();
  const eligibleDocs = docs.filter((doc) => {
    if (!doc.exists || doc.get("notificationEnabled") === false) return false;
    const status = doc.get("accountStatus") || "active";
    if (status === "active") return true;
    if (status !== "suspended") return false;
    const until = doc.get("suspendedUntil");
    return Boolean(until && typeof until.toMillis === "function" && until.toMillis() <= now);
  });
  const tokenRecords = await Promise.all(eligibleDocs.map(async (doc) => {
    const tokenRef = doc.ref.collection("private").doc("device");
    const tokenDoc = await tokenRef.get();
    return { uid: doc.id, tokenRef, token: tokenDoc.get("fcmToken") };
  }));
  const recipients = tokenRecords.filter((item) => typeof item.token === "string" && item.token.length > 10);
  if (!recipients.length) return;

  const result = await getMessaging().sendEachForMulticast({
    tokens: recipients.map((item) => item.token),
    ...payload
  });
  const batch = db.batch();
  let cleanupCount = 0;
  result.responses.forEach((response, index) => {
    const code = response.error?.code || "";
    if (!response.success && (
      code === "messaging/registration-token-not-registered"
      || code === "messaging/invalid-registration-token"
    )) {
      batch.update(recipients[index].tokenRef, { fcmToken: "" });
      cleanupCount += 1;
    }
  });
  if (cleanupCount > 0) await batch.commit();
}

exports.notifyNewChatMessage = onDocumentCreated("chats/{chatId}/messages/{messageId}", async (event) => {
  const message = event.data?.data();
  if (!message || !message.senderId) return;
  const senderSnap = await db.collection("users").doc(message.senderId).get();
  if (!senderSnap.exists || (senderSnap.get("accountStatus") || "active") !== "active") return;
  const chatSnap = await db.collection("chats").doc(event.params.chatId).get();
  if (!chatSnap.exists) return;
  const chatRef = db.collection("chats").doc(event.params.chatId);
  const messageRef = chatRef.collection("messages").doc(event.params.messageId);
  const unreadRecipients = await db.runTransaction(async (transaction) => {
    const [latestMessage, currentChat] = await Promise.all([
      transaction.get(messageRef),
      transaction.get(chatRef)
    ]);
    if (!latestMessage.exists || !currentChat.exists) return [];
    const recipients = (currentChat.get("memberIds") || []).filter((uid) => uid !== message.senderId);
    const readBy = latestMessage.get("readBy") || [];
    const unread = recipients.filter((uid) => !readBy.includes(uid));
    if (latestMessage.get("unreadCounted") !== true) {
      if (unread.length) {
        const updates = {};
        unread.forEach((uid) => {
          updates[`unreadCounts.${uid}`] = FieldValue.increment(1);
        });
        transaction.update(chatRef, updates);
      }
      transaction.update(messageRef, { unreadCounted: true });
    }
    return unread;
  });
  const body = String(message.text || "Pesan baru").slice(0, 180);
  await sendToUsers(unreadRecipients, {
    // High-priority data delivery lets Android wake the messaging service promptly.
    // The app records deliveredTo only after the recipient device receives this message.
    android: { priority: "high", ttl: 60 * 60 * 1000 },
    data: { type: "chat", chatId: event.params.chatId, messageId: event.params.messageId, title: "Pesan baru", body }
  });
});

exports.notifyNewChannelPost = onDocumentCreated("channels/{channelId}/posts/{postId}", async (event) => {
  const post = event.data?.data();
  if (!post || !post.adminUid) return;
  const channelSnap = await db.collection("channels").doc(event.params.channelId).get();
  if (!channelSnap.exists) return;
  const channelTitle = String(channelSnap.get("title") || "Saluran ZORA").slice(0, 80);
  const followers = await db.collection("channel_follows")
    .where("channelId", "==", event.params.channelId)
    .get();
  const recipients = followers.docs
    .map((doc) => doc.get("uid"))
    .filter((uid) => typeof uid === "string" && uid !== post.adminUid);
  await sendToUsers(recipients, {
    android: { priority: "high", ttl: 60 * 60 * 1000 },
    data: {
      type: "channel",
      channelId: event.params.channelId,
      postId: event.params.postId,
      title: channelTitle,
      body: String(post.text || "Pembaruan baru").slice(0, 180)
    }
  });
});

exports.notifyIncomingCall = onDocumentCreated("calls/{callId}", async (event) => {
  const call = event.data?.data();
  if (!call || call.status !== "ringing" || !call.receiverId) return;
  const video = call.type === "video";
  await sendToUsers([call.receiverId], {
    // Data-only high-priority delivery ensures ZoraMessagingService handles the call
    // and includes callId in the notification's launch intent.
    android: { priority: "high", ttl: 60 * 1000 },
    data: {
      type: "call",
      callId: event.params.callId,
      chatId: String(call.chatId || ""),
      title: video ? "Video call masuk" : "Panggilan suara masuk",
      body: "Ada panggilan masuk di ZORA CHAT."
    }
  });
});


// Expired suspensions are restored by trusted server code, never by the user's app.
exports.restoreExpiredSuspensions = onSchedule("every 15 minutes", async () => {
  const now = Timestamp.now();
  const snapshot = await db.collection("users")
    .where("accountStatus", "==", "suspended")
    .get();
  const expired = snapshot.docs.filter((doc) => {
    const until = doc.get("suspendedUntil");
    return until && typeof until.toMillis === "function" && until.toMillis() <= now.toMillis();
  });
  for (let offset = 0; offset < expired.length; offset += 400) {
    const batch = db.batch();
    expired.slice(offset, offset + 400).forEach((doc) => {
      batch.update(doc.ref, {
        accountStatus: "active",
        suspensionReason: "",
        suspendedUntil: null,
        restoredNotice: true
      });
    });
    await batch.commit();
  }
});


// Mark unanswered calls as missed even if the caller app closes before its timer fires.
exports.expireUnansweredCalls = onSchedule("every 1 minutes", async () => {
  const cutoff = Timestamp.fromMillis(Date.now() - 60 * 1000);
  const snapshot = await db.collection("calls")
    .where("status", "==", "ringing")
    .where("createdAt", "<=", cutoff)
    .limit(400)
    .get();
  if (snapshot.empty) return;
  const batch = db.batch();
  snapshot.docs.forEach((doc) => {
    batch.update(doc.ref, {
      status: "missed",
      endedAt: FieldValue.serverTimestamp()
    });
  });
  await batch.commit();
});


// Server-side anti-spam protection. This runs on trusted infrastructure so
// changing or reinstalling the Android app cannot bypass the limits.
exports.detectAutomaticSpam = onDocumentCreated("chats/{chatId}/messages/{messageId}", async (event) => {
  const message = event.data?.data();
  const uid = message?.senderId;
  if (!uid) return;

  const nowMs = Date.now();
  const windowMs = 60 * 1000;
  const duplicateWindowMs = 5 * 60 * 1000;
  const text = String(message.text || "").trim().toLowerCase();
  const textHash = text
    ? crypto.createHash("sha256").update(text).digest("hex")
    : "";
  const userRef = db.collection("users").doc(uid);
  const counterRef = userRef.collection("security").doc("antiSpam");
  const logRef = db.collection("moderation_logs").doc();

  await db.runTransaction(async (tx) => {
    const [userSnap, counterSnap] = await Promise.all([
      tx.get(userRef),
      tx.get(counterRef)
    ]);
    if (!userSnap.exists) return;
    const accountStatus = userSnap.get("accountStatus") || "active";
    if (accountStatus !== "active") return;

    const oldEvents = Array.isArray(counterSnap.get("events"))
      ? counterSnap.get("events")
      : [];
    const recent = oldEvents.filter((item) =>
      item && typeof item.at === "number" &&
      nowMs - item.at >= 0 && nowMs - item.at <= duplicateWindowMs
    );
    const current = {
      at: nowMs,
      chatId: String(event.params.chatId),
      textHash
    };
    const windowEvents = [...recent, current].filter(
      (item) => nowMs - item.at <= windowMs
    );
    const recentDuplicateCount = textHash
      ? recent.filter((item) => item.textHash === textHash).length + 1
      : 0;
    const recentChatIds = new Set(
      [...recent, current].filter((item) => nowMs - item.at <= 2 * 60 * 1000)
        .map((item) => item.chatId)
    );

    const reasons = [];
    if (windowEvents.length >= 20) reasons.push("20 pesan dalam 1 menit");
    if (recentChatIds.size >= 8) reasons.push("pesan massal ke 8 percakapan dalam 2 menit");
    if (recentDuplicateCount >= 8) reasons.push("8 pesan berulang dalam 5 menit");

    tx.set(counterRef, {
      events: [...recent, current].slice(-100),
      updatedAt: FieldValue.serverTimestamp()
    }, { merge: true });

    if (reasons.length) {
      const suspendedUntil = Timestamp.fromMillis(nowMs + 30 * 60 * 1000);
      tx.update(userRef, {
        accountStatus: "suspended",
        suspensionReason: "Sistem mendeteksi aktivitas spam otomatis: " + reasons.join("; "),
        suspendedUntil,
        restoredNotice: false,
        online: false,
        lastSeen: FieldValue.serverTimestamp(),
        autoSuspended: true
      });
      tx.set(logRef, {
        uid,
        type: "automatic_spam_suspension",
        reasons,
        messageId: event.params.messageId,
        chatId: event.params.chatId,
        createdAt: FieldValue.serverTimestamp(),
        suspendedUntil,
        durationMinutes: 30
      });
    }
  });
});
