const http = require("http");
const { initializeApp, cert } = require("firebase-admin/app");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-faizowor-aff44dbc-ac82-4f15-8c09-27f03abed2a9";

function loadServiceAccount() {
  const raw = process.env.FIREBASE_SERVICE_ACCOUNT_JSON;
  if (!raw) {
    throw new Error(
      "Missing FIREBASE_SERVICE_ACCOUNT_JSON env var. Download Service Account JSON from Firebase Console -> Project Settings -> Service accounts."
    );
  }
  return JSON.parse(raw);
}

initializeApp({ credential: cert(loadServiceAccount()) });
const db = getFirestore(DATABASE_ID);
const messaging = getMessaging();

const seenMessageTimestamps = new Map();
const activeCallIds = new Map();
let initialized = false;

async function collectRecipientTokenEntries(memberUids, senderId, mutedBy = {}) {
  const recipients = (memberUids || []).filter(
    (uid) => uid && uid !== senderId && mutedBy?.[uid] !== true
  );
  const byToken = new Map();
  await Promise.all(
    recipients.map(async (uid) => {
      const userSnap = await db.collection("users").doc(uid).get();
      const blockedUids = userSnap.exists ? userSnap.data()?.blockedUids || [] : [];
      if (blockedUids.includes(senderId)) return;

      const devicesSnap = await db.collection("users").doc(uid).collection("devices").get();
      devicesSnap.forEach((doc) => {
        const token = doc.data()?.token;
        if (typeof token === "string" && token.length > 0 && !byToken.has(token)) {
          byToken.set(token, doc.ref);
        }
      });
    })
  );
  return Array.from(byToken.entries()).map(([token, ref]) => ({ token, ref }));
}

async function cleanupStaleTokens(entries, batchResponse) {
  if (!batchResponse || !Array.isArray(batchResponse.responses)) return;
  const staleCodes = new Set([
    "messaging/registration-token-not-registered",
    "messaging/invalid-registration-token",
  ]);
  const ops = [];
  batchResponse.responses.forEach((res, idx) => {
    const code = res?.error?.code;
    if (!res?.success && code && staleCodes.has(code) && entries[idx]?.ref) {
      ops.push(entries[idx].ref.delete());
    }
  });
  if (ops.length > 0) await Promise.allSettled(ops);
}

function previewForConversation(conv) {
  const type = conv.lastMessageType || "text";
  if (type === "temp_note") return "Sent a quiet note";
  if (type === "image") return "Sent a photo";
  if (type === "voice") return "Sent a voice note";
  if (type === "video") return "Sent a video";
  if (type === "file") return "Sent a file";
  if (type === "poll") return `📊 Poll: ${(conv.lastMessageText || "New poll").slice(0, 120)}`;
  if (type === "game") return conv.lastMessageText || "🎮 Sent a mini-game challenge";
  if (type === "countdown") return `⏳ ${(conv.lastMessageText || "Shared a countdown").slice(0, 140)}`;
  return (conv.lastMessageText || "New message").slice(0, 160);
}

async function handleConversationUpdate(convId, conv) {
  const msgTime =
    conv.lastMessageAt instanceof Timestamp
      ? conv.lastMessageAt.toDate().getTime()
      : 0;
  const prevTime = seenMessageTimestamps.get(convId) || 0;

  if (msgTime > prevTime) {
    seenMessageTimestamps.set(convId, msgTime);
    if (initialized && conv.lastMessageSenderId && conv.lastMessageType !== "call_log") {
      const senderId = conv.lastMessageSenderId;
      const senderName = conv.memberNames?.[senderId] || "FaizoWorld";
      const preview = previewForConversation(conv);
      const entries = await collectRecipientTokenEntries(
        conv.memberUids,
        senderId,
        conv.mutedBy || {}
      );
      if (entries.length > 0) {
        const res = await messaging.sendEachForMulticast({
          tokens: entries.map((e) => e.token),
          notification: { title: senderName, body: preview },
          data: {
            type: "message",
            conversationId: convId,
            timestampMillis: String(msgTime),
            messageType: conv.lastMessageType || "text",
            title: senderName,
            body: preview,
          },
          android: {
            priority: "high",
            ttl: 2419200000,
            notification: {
              channelId: "faizo_messages_v4",
              icon: "ic_notification_faizo",
              sound: "faizo_message_chime",
              defaultVibrateTimings: true,
              notificationPriority: "PRIORITY_MAX",
              visibility: "PUBLIC",
            },
          },
        });
        await cleanupStaleTokens(entries, res);
      }
    }
  }

  const callId = conv.activeCallId || "";
  const callStatus = conv.activeCallStatus || "";
  const prevCallId = activeCallIds.get(convId) || "";
  if (callId && callStatus === "ringing" && callId !== prevCallId) {
    activeCallIds.set(convId, callId);
    if (initialized && conv.activeCallCallerId) {
      const entries = await collectRecipientTokenEntries(
        conv.memberUids,
        conv.activeCallCallerId,
        conv.mutedBy || {}
      );
      if (entries.length > 0) {
        const callType = conv.activeCallType === "video" ? "video" : "audio";
        const callerName = conv.activeCallCallerName || "FaizoWorld";
        const res = await messaging.sendEachForMulticast({
          tokens: entries.map((e) => e.token),
          data: {
            type: "incoming_call",
            conversationId: convId,
            callId,
            callType,
            timestampMillis: String(Date.now()),
            title: callerName,
            body: callType === "video" ? "Incoming video call" : "Incoming voice call",
          },
          android: { priority: "high", ttl: 30000 },
        });
        await cleanupStaleTokens(entries, res);
      }
    }
  } else if (!callId && prevCallId) {
    activeCallIds.delete(convId);
  }
}

db.collection("conversations").onSnapshot(
  async (snapshot) => {
    const tasks = [];
    snapshot.docChanges().forEach((change) => {
      if (change.type === "removed") {
        seenMessageTimestamps.delete(change.doc.id);
        activeCallIds.delete(change.doc.id);
        return;
      }
      tasks.push(handleConversationUpdate(change.doc.id, change.doc.data() || {}));
    });
    await Promise.allSettled(tasks);
    if (!initialized) {
      initialized = true;
      console.log(`Push listener initialized for ${snapshot.size} conversations.`);
    }
  },
  (err) => {
    console.error("Firestore listener error:", err);
  }
);

const port = Number(process.env.PORT || 8080);
http
  .createServer((_req, res) => {
    res.writeHead(200, { "Content-Type": "text/plain" });
    res.end("FaizoWorld free push worker running\n");
  })
  .listen(port, () => {
    console.log(`Health endpoint listening on port ${port}`);
  });
