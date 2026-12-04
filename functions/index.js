const {
  onDocumentCreated,
  onDocumentUpdated,
  onDocumentDeleted,
} = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { getStorage } = require("firebase-admin/storage");

initializeApp();

// Matches app/src/main/res/values/firebase_applet_config.xml -> firestore_database_id
const DATABASE_ID = "ai-studio-android-faizowor-aff44dbc-ac82-4f15-8c09-27f03abed2a9";
const db = getFirestore(DATABASE_ID);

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

async function cleanupStaleFcmTokens(entries, batchResponse) {
  if (!batchResponse || !Array.isArray(batchResponse.responses)) return;
  const staleCodes = new Set([
    "messaging/registration-token-not-registered",
    "messaging/invalid-registration-token",
  ]);
  const deleteOps = [];
  batchResponse.responses.forEach((res, idx) => {
    const code = res?.error?.code;
    if (!res?.success && code && staleCodes.has(code) && entries[idx]?.ref) {
      deleteOps.push(entries[idx].ref.delete());
    }
  });
  if (deleteOps.length > 0) {
    await Promise.allSettled(deleteOps);
  }
}

async function deleteStorageObjectFromUrl(urlOrData) {
  if (typeof urlOrData !== "string") return;
  const clean = urlOrData.trim();
  if (!clean) return;

  try {
    if (clean.startsWith("gs://")) {
      const withoutScheme = clean.slice(5);
      const slashIdx = withoutScheme.indexOf("/");
      if (slashIdx > 0) {
        const bucketName = withoutScheme.slice(0, slashIdx);
        const objectPath = withoutScheme.slice(slashIdx + 1);
        if (objectPath) {
          await getStorage().bucket(bucketName).file(objectPath).delete({ ignoreNotFound: true });
        }
      }
      return;
    }

    if (!clean.startsWith("https://") && !clean.startsWith("http://")) return;
    const parsed = new URL(clean);
    const match = parsed.pathname.match(/\/v0\/b\/([^/]+)\/o\/(.+)$/);
    if (!match) return;
    const bucketName = decodeURIComponent(match[1]);
    const objectPath = decodeURIComponent(match[2]);
    if (objectPath) {
      await getStorage().bucket(bucketName).file(objectPath).delete({ ignoreNotFound: true });
    }
  } catch (err) {
    console.warn("Storage object cleanup skipped:", err?.message || err);
  }
}

exports.onNewMessageSendPush = onDocumentCreated(
  {
    database: DATABASE_ID,
    document: "conversations/{conversationId}/messages/{messageId}",
  },
  async (event) => {
    const message = event.data?.data();
    if (!message || message.messageType === "call_log") return;

    const { conversationId } = event.params;
    const convSnap = await db.collection("conversations").doc(conversationId).get();
    const mutedBy = convSnap.exists ? convSnap.data()?.mutedBy || {} : {};
    const senderId = message.senderId;
    const senderName = message.senderName || "FaizoWorld";
    const entries = await collectRecipientTokenEntries(message.memberUids, senderId, mutedBy);
    if (entries.length === 0) return;

    const preview =
      message.messageType === "temp_note"
        ? "Sent a quiet note"
        : message.messageType === "image"
        ? "Sent a photo"
        : message.messageType === "voice"
        ? "Sent a voice note"
        : message.messageType === "video"
        ? "Sent a video"
        : message.messageType === "file"
        ? `Sent file: ${message.fileName || "Document"}`
        : message.messageType === "poll"
        ? `📊 Poll: ${(message.text || "New poll").slice(0, 120)}`
        : message.messageType === "game"
        ? message.gameKind === "ludo"
          ? "🎲 Invited you to play Classic Ludo"
          : "🎮 Sent a mini-game challenge"
        : message.messageType === "countdown"
        ? `⏳ ${(message.text || "Shared a countdown").slice(0, 140)}`
        : (message.text || "New message").slice(0, 160);

    const timestampMillis = String(
      message.createdAt?.toDate?.()?.getTime?.() ||
        event.data?.createTime?.toDate?.()?.getTime?.() ||
        Date.now()
    );
    const messageId = event.params.messageId || "";

    const response = await getMessaging().sendEachForMulticast({
      tokens: entries.map((e) => e.token),
      notification: {
        title: senderName,
        body: preview,
      },
      data: {
        type: "message",
        conversationId,
        messageId,
        timestampMillis,
        messageType: message.messageType || "text",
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
    await cleanupStaleFcmTokens(entries, response);
  }
);

exports.onIncomingCallSendPush = onDocumentCreated(
  {
    database: DATABASE_ID,
    document: "conversations/{conversationId}/calls/{callId}",
  },
  async (event) => {
    const call = event.data?.data();
    if (!call || call.status !== "ringing") return;

    const { conversationId, callId } = event.params;
    const convSnap = await db.collection("conversations").doc(conversationId).get();
    const mutedBy = convSnap.exists ? convSnap.data()?.mutedBy || {} : {};
    const entries = await collectRecipientTokenEntries(call.memberUids, call.callerId, mutedBy);
    if (entries.length === 0) return;

    const callType = call.callType === "video" ? "video" : "audio";
    const callerName = call.callerName || "FaizoWorld";

    const response = await getMessaging().sendEachForMulticast({
      tokens: entries.map((e) => e.token),
      data: {
        type: "incoming_call",
        conversationId,
        callId,
        callType,
        timestampMillis: String(Date.now()),
        title: callerName,
        body: callType === "video" ? "Incoming video call" : "Incoming voice call",
      },
      android: {
        priority: "high",
        ttl: 30000,
      },
    });
    await cleanupStaleFcmTokens(entries, response);
  }
);

exports.onCallStatusUpdatedSendCancelPush = onDocumentUpdated(
  {
    database: DATABASE_ID,
    document: "conversations/{conversationId}/calls/{callId}",
  },
  async (event) => {
    const before = event.data?.before?.data();
    const after = event.data?.after?.data();
    if (!before || !after) return;
    if (before.status !== "ringing") return;
    if (!["ended", "declined", "missed"].includes(after.status)) return;

    const { conversationId, callId } = event.params;
    const entries = await collectRecipientTokenEntries(after.memberUids, after.callerId, {});
    if (entries.length === 0) return;

    const response = await getMessaging().sendEachForMulticast({
      tokens: entries.map((e) => e.token),
      data: {
        type: "call_ended",
        conversationId,
        callId,
        status: after.status,
      },
      android: {
        priority: "high",
        ttl: 30000,
      },
    });
    await cleanupStaleFcmTokens(entries, response);
  }
);

exports.onConversationDeletedCleanup = onDocumentDeleted(
  {
    database: DATABASE_ID,
    document: "conversations/{conversationId}",
  },
  async (event) => {
    const deletedConv = event.data?.data();
    const { conversationId } = event.params;
    const mediaPrefixes = [
      `chat_media/images/${conversationId}/`,
      `chat_media/voice/${conversationId}/`,
      `chat_media/videos/${conversationId}/`,
      `chat_media/files/${conversationId}/`,
    ];

    const cleanupOps = [db.recursiveDelete(event.data.ref)];
    if (deletedConv?.groupAvatarData) {
      cleanupOps.push(deleteStorageObjectFromUrl(deletedConv.groupAvatarData));
    }

    const bucket = getStorage().bucket();
    mediaPrefixes.forEach((prefix) => {
      cleanupOps.push(
        bucket.deleteFiles({ prefix, force: true }).catch((err) => {
          console.warn(`Prefix cleanup skipped for ${prefix}:`, err?.message || err);
        })
      );
    });

    await Promise.allSettled(cleanupOps);
  }
);

exports.onUserDeletedCleanup = onDocumentDeleted(
  {
    database: DATABASE_ID,
    document: "users/{userId}",
  },
  async (event) => {
    const deletedUser = event.data?.data();
    const { userId } = event.params;

    const ops = [
      db.recursiveDelete(event.data.ref),
      db.collection("presence").doc(userId).delete().catch(() => {}),
    ];

    if (deletedUser?.avatarData) {
      ops.push(deleteStorageObjectFromUrl(deletedUser.avatarData));
    }

    const lookupsSnap = await db.collection("userLookups").where("uid", "==", userId).get();
    lookupsSnap.forEach((doc) => {
      ops.push(doc.ref.delete().catch(() => {}));
    });

    const convsSnap = await db
      .collection("conversations")
      .where("memberUids", "array-contains", userId)
      .get();
    convsSnap.forEach((convDoc) => {
      ops.push(
        convDoc.ref
          .update({
            [`memberNames.${userId}`]: "Deleted User",
            [`memberAvatarData.${userId}`]: FieldValue.delete(),
            updatedAt: FieldValue.serverTimestamp(),
          })
          .catch(() => {})
      );
    });

    await Promise.allSettled(ops);
  }
);

exports.cleanupExpiredTempNotes = onSchedule(
  {
    schedule: "every 15 minutes",
    timeoutSeconds: 120,
  },
  async () => {
    const nowMillis = Date.now();
    const snap = await db
      .collectionGroup("messages")
      .where("messageType", "==", "temp_note")
      .get();

    if (snap.empty) return;

    const ops = [];
    for (const doc of snap.docs) {
      const msg = doc.data();
      const ttl = Number(msg?.ttlSeconds || 0);
      const createdAtMs = msg?.createdAt?.toDate?.()?.getTime?.();
      if (!ttl || ttl <= 0 || !createdAtMs) continue;
      if (createdAtMs + ttl * 1000 > nowMillis) continue;

      if (msg.mediaData) {
        ops.push(deleteStorageObjectFromUrl(msg.mediaData));
      }
      ops.push(doc.ref.delete().catch(() => {}));

      const convRef = doc.ref.parent?.parent;
      if (convRef) {
        ops.push(
          convRef
            .get()
            .then((convSnap) => {
              if (!convSnap.exists) return null;
              const conv = convSnap.data() || {};
              const updates = {};
              let needsUpdate = false;
              if (
                conv.lastMessageText === "⏳ Quiet note" &&
                conv.lastMessageSenderId === msg.senderId
              ) {
                updates.lastMessageText = "Quiet note expired";
                updates.lastMessageType = "text";
                needsUpdate = true;
              }
              if (conv.anchorMessageId === doc.id) {
                updates.anchorMessageId = FieldValue.delete();
                updates.anchorText = FieldValue.delete();
                updates.anchorAuthorName = FieldValue.delete();
                needsUpdate = true;
              }
              if (!needsUpdate) return null;
              updates.updatedAt = FieldValue.serverTimestamp();
              return convRef.update(updates);
            })
            .catch(() => {})
        );
      }
    }

    if (ops.length > 0) {
      await Promise.allSettled(ops);
    }
  }
);
