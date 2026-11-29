const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();
const db = getFirestore();

async function sendToUsers(uids, payload) {
  const unique = [...new Set(uids)].filter(Boolean);
  const docs = await Promise.all(unique.map((uid) => db.collection("users").doc(uid).get()));
  const tokens = docs.filter((doc) => doc.get("notificationEnabled") !== false).map((doc) => doc.get("fcmToken")).filter((token) => typeof token === "string" && token.length > 10);
  if (!tokens.length) return;
  await getMessaging().sendEachForMulticast({ tokens, ...payload });
}

exports.notifyNewChatMessage = onDocumentCreated("chats/{chatId}/messages/{messageId}", async (event) => {
  const message = event.data?.data();
  if (!message || !message.senderId) return;
  const chatSnap = await db.collection("chats").doc(event.params.chatId).get();
  if (!chatSnap.exists) return;
  const members = chatSnap.get("memberIds") || [];
  const recipients = members.filter((uid) => uid !== message.senderId);
  const body = String(message.text || "Pesan baru").slice(0, 180);
  await sendToUsers(recipients, {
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
    notification: {
      title: video ? "Video call masuk" : "Panggilan suara masuk",
      body: "Ada panggilan masuk di ZORA CHAT."
    },
    data: {
      type: "call",
      callId: event.params.callId,
      chatId: String(call.chatId || ""),
      title: video ? "Video call masuk" : "Panggilan suara masuk",
      body: "Ada panggilan masuk di ZORA CHAT."
    }
  });
});
