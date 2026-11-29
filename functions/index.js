const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { Timestamp, FieldValue } = require("firebase-admin/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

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
  const chatSnap = await db.collection("chats").doc(event.params.chatId).get();
  if (!chatSnap.exists) return;
  const members = chatSnap.get("memberIds") || [];
  const recipients = members.filter((uid) => uid !== message.senderId);
  const latestMessage = await db.collection("chats").doc(event.params.chatId)
    .collection("messages").doc(event.params.messageId).get();
  const readBy = latestMessage.get("readBy") || [];
  const unreadRecipients = recipients.filter((uid) => !readBy.includes(uid));
  if (unreadRecipients.length) {
    const unreadUpdates = {};
    unreadRecipients.forEach((uid) => {
      unreadUpdates[`unreadCounts.${uid}`] = FieldValue.increment(1);
    });
    await db.collection("chats").doc(event.params.chatId).update(unreadUpdates);
  }
  const body = String(message.text || "Pesan baru").slice(0, 180);
  await sendToUsers(unreadRecipients, {
    // High-priority data delivery lets Android wake the messaging service promptly.
    // The app records deliveredTo only after the recipient device receives this message.
    android: { priority: "high", ttl: 60 * 60 * 1000 },
    data: { type: "chat", chatId: event.params.chatId, messageId: event.params.messageId, title: "Pesan baru", body }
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
