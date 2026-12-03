const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const path = require("path");
const rulesUnitDir = path.dirname(require.resolve("@firebase/rules-unit-testing"));
const firebase = require(require.resolve("firebase/compat/app", { paths: [rulesUnitDir] }));
require(require.resolve("firebase/compat/firestore", { paths: [rulesUnitDir] }));
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("userLookups").doc("phone_8801712345678").get());
  await assertFails(unauthDb.collection("presence").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("conversations").where("memberUids", "array-contains", ALICE_UID).get());
});

test("User profile: owner create, partial update, immutable uid/createdAt, cross-user & list denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      name: "Alice Rahman",
      email: "alice@example.com",
      phoneNumber: "+8801712345678",
      avatarColorIndex: 2,
      phoneVerified: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      uid: BOB_UID,
      name: "Bob",
      email: "bob@example.com",
      phoneNumber: "+15551234567",
      avatarColorIndex: 1,
      phoneVerified: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      name: "Alice R.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("UserLookups: exact get allowed for signed-in users, list forbidden, owner-only write", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("userLookups").doc("phone_8801712345678").set({
      uid: ALICE_UID,
      name: "Alice Rahman",
      phoneHint: "+880••••5678",
      avatarColorIndex: 2,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("userLookups").doc("phone_8801712345678").get());
  await assertFails(bobDb.collection("userLookups").get());
  await assertFails(
    bobDb.collection("userLookups").doc("phone_8801712345678").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User contacts subcollection: owner-scoped get/list/write", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc(BOB_UID).set({
      contactUid: BOB_UID,
      name: "Bob Hasan",
      phoneHint: "+880••••9999",
      avatarColorIndex: 4,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("contacts").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("contacts").get());
});

test("Conversations, rich media messages, mood theme, thread anchors, temp notes, and voice calls", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const convId = "group_dhaka_1";

  // Create group conversation
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      type: "group",
      title: "Dhaka Weekend Hangout",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 1, [BOB_UID]: 3 },
      lastMessageText: "Group created",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      moodTheme: "indigo_sky",
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Mood-adaptive update & invalid mood denial
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      moodTheme: "dhaka_sunset",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(convId).update({
      moodTheme: "invalid_theme",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Context thread anchor update by member
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).update({
      anchorMessageId: "msg_photo_1",
      anchorText: "Meet at Dhanmondi Lake at 5 PM",
      anchorAuthorName: "Alice",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Send photo message with reply anchor
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_photo_1").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Sunset view from Dhanmondi",
      messageType: "image",
      mediaData: "ZmFrZV9qcGVnX2Jhc2U2NA==",
      replyToMessageId: "msg_0",
      replyToSenderName: "Bob",
      replyToSnippet: "Send a photo!",
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );

  // Send voice note message
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_voice_1").set({
      conversationId: convId,
      senderId: BOB_UID,
      senderName: "Bob",
      text: "Voice note (0:08)",
      messageType: "voice",
      mediaData: "ZmFrZV9hYWNfYXVkaW8=",
      mediaDurationSec: 8,
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );

  // Send auto-fading temporary focus note
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_temp_1").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Deep focus for 30 mins",
      messageType: "temp_note",
      ttlSeconds: 300,
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );

  // Filtered message query succeeds for member; non-member fails
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages")
      .where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").get()
  );

  // Message reaction add, swap, remove, and cross-user protection
  const photoMsgRef = bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_photo_1");
  await assertSucceeds(photoMsgRef.update({ [`reactions.${BOB_UID}`]: "😲" }));
  await assertSucceeds(photoMsgRef.update({ [`reactions.${BOB_UID}`]: "❤️" }));
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_photo_1")
      .update({ [`reactions.${ALICE_UID}`]: "👍" })
  );
  // Bob can remove only his own reaction while preserving Alice's
  await assertSucceeds(photoMsgRef.update({ reactions: { [ALICE_UID]: "👍" } }));
  // Bob cannot modify Alice's reaction entry or non-reaction fields
  await assertFails(photoMsgRef.update({ [`reactions.${ALICE_UID}`]: "😂" }));
  await assertFails(photoMsgRef.update({ text: "Tampered message" }));
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("msg_photo_1")
      .update({ [`reactions.${CHARLIE_UID}`]: "👍" })
  );

  // Real-time voice call signaling lifecycle: ringing -> connected -> ended (terminal lock)
  const callRef = aliceDb.collection("conversations").doc(convId).collection("calls").doc("call_1");
  await assertSucceeds(
    callRef.set({
      conversationId: convId,
      callerId: ALICE_UID,
      callerName: "Alice",
      status: "ringing",
      memberUids: [ALICE_UID, BOB_UID],
      mutedUids: [],
      durationSec: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-member cannot list or read call
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("calls").get()
  );

  // Bob answers call and toggles mute
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("calls").doc("call_1").update({
      status: "connected",
      mutedUids: [BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // End call (terminal state)
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("calls").doc("call_1").update({
      status: "ended",
      durationSec: 42,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state lock prevents re-opening ended call
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("calls").doc("call_1").update({
      status: "connected",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Presence: owner create/update, signed-in peer get allowed, list & cross-user write denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("presence").doc(ALICE_UID).set({
      uid: ALICE_UID,
      online: true,
      lastActiveAt: past,
      updatedAt: past,
    })
  );

  // Signed-in peer can read exact presence document, but cannot list collection
  await assertSucceeds(bobDb.collection("presence").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("presence").get());

  // Owner transitions to offline
  await assertSucceeds(
    aliceDb.collection("presence").doc(ALICE_UID).update({
      online: false,
      lastActiveAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user write, UID spoofing, invalid type, and future timestamp rejected
  await assertFails(
    bobDb.collection("presence").doc(ALICE_UID).update({
      online: true,
      lastActiveAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("presence").doc(BOB_UID).set({
      uid: ALICE_UID,
      online: true,
      lastActiveAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    bobDb.collection("presence").doc(BOB_UID).set({
      uid: BOB_UID,
      online: "yes",
      lastActiveAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    bobDb.collection("presence").doc(BOB_UID).set({
      uid: BOB_UID,
      online: true,
      lastActiveAt: new Date(Date.now() + 60000),
      updatedAt: past,
    })
  );
});

test("Conversation typing indicators: own UID sync & clear allowed, cross-user & non-member rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 4000);
  const convId = "direct_typing_test";

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      type: "direct",
      title: "",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 1, [BOB_UID]: 2 },
      lastMessageText: "Hi Bob",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob marks himself as typing
  const bobTypingTs = new Date(Date.now() - 1000);
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      [`typingUpdatedAt.${BOB_UID}`]: bobTypingTs,
    })
  );

  // Alice marks herself as typing too without clobbering Bob's entry
  const aliceTypingTs = new Date(Date.now() - 800);
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).update({
      [`typingUpdatedAt.${ALICE_UID}`]: aliceTypingTs,
    })
  );

  // Bob cannot spoof or clear Alice's typing status
  await assertFails(
    bobDb.collection("conversations").doc(convId).update({
      [`typingUpdatedAt.${ALICE_UID}`]: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(convId).update({
      typingUpdatedAt: { [BOB_UID]: bobTypingTs },
    })
  );

  // Future timestamp or non-timestamp rejected
  await assertFails(
    bobDb.collection("conversations").doc(convId).update({
      [`typingUpdatedAt.${BOB_UID}`]: new Date(Date.now() + 60000),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(convId).update({
      [`typingUpdatedAt.${BOB_UID}`]: "typing",
    })
  );

  // Non-member Charlie cannot write typing state
  await assertFails(
    charlieDb.collection("conversations").doc(convId).update({
      [`typingUpdatedAt.${CHARLIE_UID}`]: new Date(Date.now() - 500),
    })
  );

  // Bob clears his own typing entry while sending a message update (preserving Alice's entry)
  const sentAt = new Date(Date.now() - 200);
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      lastMessageText: "Hello Alice!",
      lastMessageSenderId: BOB_UID,
      lastMessageAt: sentAt,
      unreadCounts: { [ALICE_UID]: 1, [BOB_UID]: 0 },
      typingUpdatedAt: { [ALICE_UID]: aliceTypingTs },
      updatedAt: sentAt,
    })
  );
});

test("WebRTC SDP, ICE candidates, global activeCall summary, and group add/rename/leave", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const convId = "group_webrtc_test";

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      type: "group",
      title: "Adda",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob", [CHARLIE_UID]: "Charlie" },
      memberColorIndices: { [ALICE_UID]: 1, [BOB_UID]: 2, [CHARLIE_UID]: 3 },
      lastMessageText: "Created group",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1, [CHARLIE_UID]: 1 },
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Action 7: Alice sets global activeCall summary on conversation
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).update({
      activeCallId: "call_webrtc_1",
      activeCallCallerId: ALICE_UID,
      activeCallCallerName: "Alice",
      activeCallStatus: "ringing",
      activeCallUpdatedAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // WebRTC call creation with offerSdp + ICE candidate subcollection
  const callRef = aliceDb.collection("conversations").doc(convId).collection("calls").doc("call_webrtc_1");
  await assertSucceeds(
    callRef.set({
      conversationId: convId,
      callerId: ALICE_UID,
      callerName: "Alice",
      status: "ringing",
      offerSdp: "v=0\r\no=- 12345 2 IN IP4 127.0.0.1\r\n",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      mutedUids: [],
      durationSec: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    callRef.collection("candidates").doc("cand_offer_1").set({
      senderId: ALICE_UID,
      role: "offer",
      sdpMid: "audio",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 udp 2122260223 192.168.1.2 50000 typ host",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      createdAt: new Date(Date.now() - 1500),
    })
  );

  // Bob reads candidates, writes answerSdp + answer candidate
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("calls").doc("call_webrtc_1")
      .collection("candidates").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("calls").doc("call_webrtc_1").update({
      status: "connected",
      calleeId: BOB_UID,
      answerSdp: "v=0\r\no=- 67890 2 IN IP4 127.0.0.1\r\n",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Spoofed candidate senderId or update fails
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("calls").doc("call_webrtc_1")
      .collection("candidates").doc("cand_spoof").set({
        senderId: ALICE_UID,
        role: "answer",
        sdpMid: "audio",
        sdpMLineIndex: 0,
        candidate: "candidate:2",
        memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
        createdAt: new Date(Date.now() - 900),
      })
  );

  // Clearing global activeCall summary with FieldValue.delete() succeeds
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      activeCallId: firebase.firestore.FieldValue.delete(),
      activeCallCallerId: firebase.firestore.FieldValue.delete(),
      activeCallCallerName: firebase.firestore.FieldValue.delete(),
      activeCallStatus: firebase.firestore.FieldValue.delete(),
      activeCallUpdatedAt: firebase.firestore.FieldValue.delete(),
      updatedAt: new Date(Date.now() - 850),
    })
  );

  // Group rename succeeds
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      title: "Dhaka Adda Pro",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Charlie can self-leave when >= 3 members
  await assertSucceeds(
    charlieDb.collection("conversations").doc(convId).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 1, [BOB_UID]: 2 },
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice cannot kick Bob when only 2 members remain (or kick someone else)
  await assertFails(
    aliceDb.collection("conversations").doc(convId).update({
      memberUids: [ALICE_UID],
      memberNames: { [ALICE_UID]: "Alice" },
      memberColorIndices: { [ALICE_UID]: 1 },
      unreadCounts: { [ALICE_UID]: 0 },
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Avatars, blockedUids, FCM device tokens, lastReadAt, per-user archive, message edit/forward, and video call type", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // User avatarData & blockedUids + lookup avatar sync
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      name: "Alice Rahman",
      email: "alice@example.com",
      phoneNumber: "+8801712345678",
      avatarColorIndex: 2,
      avatarData: "ZmFrZV9hdmF0YXJfanBlZw==",
      blockedUids: [CHARLIE_UID],
      phoneVerified: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner-only FCM device token registration & cross-user denial
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("fcm_primary").set({
      token: "fcm_token_sample_123456",
      platform: "android",
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("devices").doc("fcm_primary").get()
  );

  const convId = "conv_v2_features";
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      type: "group",
      title: "Family Group",
      groupAvatarData: "Z3JvdXBfYXZhdGFy",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 2, [BOB_UID]: 4 },
      memberAvatarData: { [ALICE_UID]: "ZmFrZV9hdmF0YXJfanBlZw==" },
      lastMessageText: "Forwarded note",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Action 2: Bob marks read with lastReadAt
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      [`unreadCounts.${BOB_UID}`]: 0,
      [`lastReadAt.${BOB_UID}`]: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  // Bob cannot forge Alice's lastReadAt
  await assertFails(
    bobDb.collection("conversations").doc(convId).update({
      [`lastReadAt.${ALICE_UID}`]: new Date(Date.now() - 1500),
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Action 8: Per-user archive toggle isolated to caller UID
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      [`archivedBy.${BOB_UID}`]: true,
      updatedAt: new Date(Date.now() - 1400),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(convId).update({
      [`archivedBy.${ALICE_UID}`]: true,
      updatedAt: new Date(Date.now() - 1300),
    })
  );

  // Action 9: Own member avatar sync
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      [`memberAvatarData.${BOB_UID}`]: "Ym9iX2F2YXRhcg==",
      updatedAt: new Date(Date.now() - 1200),
    })
  );

  // Forwarded message creation + sender edit + anti-spoof edit denial
  const msgRef = aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_edit_1");
  await assertSucceeds(
    msgRef.set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Original hello",
      messageType: "text",
      forwardedFromName: "Nadia",
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );

  await assertSucceeds(
    msgRef.update({
      text: "Edited Assalamu Alaikum",
      editedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_edit_1").update({
      text: "Hacked by Bob",
      editedAt: new Date(Date.now() - 900),
    })
  );

  // Video call summary & signaling creation
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).update({
      activeCallId: "video_call_1",
      activeCallCallerId: ALICE_UID,
      activeCallCallerName: "Alice",
      activeCallStatus: "ringing",
      activeCallType: "video",
      activeCallUpdatedAt: new Date(Date.now() - 800),
      updatedAt: new Date(Date.now() - 800),
    })
  );

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("calls").doc("video_call_1").set({
      conversationId: convId,
      callerId: ALICE_UID,
      callerName: "Alice",
      callType: "video",
      status: "ringing",
      offerSdp: "v=0\r\nm=video 9 UDP/TLS/RTP/SAVPF 96\r\n",
      memberUids: [ALICE_UID, BOB_UID],
      mutedUids: [],
      durationSec: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Bio, online privacy, per-user clear chat, video/file messages, message delete, and contact removal", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const convId = "direct_privacy_media";

  // Bio & showOnlineStatus on user profile and lookup/presence
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      name: "Alice",
      email: "alice@example.com",
      phoneNumber: "+8801712345678",
      avatarColorIndex: 1,
      bio: "Dhaka • Building things",
      showOnlineStatus: false,
      phoneVerified: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "x".repeat(141),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("presence").doc(ALICE_UID).set({
      uid: ALICE_UID,
      online: false,
      showOnlineStatus: false,
      lastActiveAt: now,
      updatedAt: now,
    })
  );

  // Contact save + owner delete + cross-user delete rejection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc(BOB_UID).set({
      contactUid: BOB_UID,
      name: "Bob",
      phoneHint: "+880••••5678",
      avatarColorIndex: 2,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("contacts").doc(BOB_UID).delete()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc(BOB_UID).delete()
  );

  // Conversation setup + per-user clearedAt isolation
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      type: "direct",
      title: "",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 1, [BOB_UID]: 2 },
      lastMessageText: "Hello",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      [`clearedAt.${BOB_UID}`]: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(convId).update({
      [`clearedAt.${ALICE_UID}`]: new Date(Date.now() - 900),
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Video & PDF file messages + oversized fileSizeBytes rejection
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_video_1").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Shared video",
      messageType: "video",
      mediaData: "https://storage.example.com/clip.mp4",
      fileName: "clip.mp4",
      fileSizeBytes: 2048000,
      mediaDurationSec: 12,
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_file_1").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Shared document: invoice.pdf",
      messageType: "file",
      mediaData: "https://storage.example.com/invoice.pdf",
      fileName: "invoice.pdf",
      fileSizeBytes: 512000,
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_file_bad").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Huge file",
      messageType: "file",
      mediaData: "https://storage.example.com/huge.bin",
      fileName: "huge.bin",
      fileSizeBytes: 200000000,
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );

  // Sender deletes own message & updates conversation preview
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_file_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_file_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).update({
      lastMessageText: "Shared video",
      lastMessageSenderId: ALICE_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Per-user mute, creator-only group member removal, and account deletion cleanup", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const groupId = "group_mod_mute_test";

  // Seed owner docs to verify account cleanup permissions
  await assertSucceeds(
    charlieDb.collection("users").doc(CHARLIE_UID).set({
      uid: CHARLIE_UID,
      name: "Charlie",
      email: "charlie@example.com",
      phoneNumber: "+8801812345678",
      avatarColorIndex: 3,
      phoneVerified: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    charlieDb.collection("users").doc(CHARLIE_UID).collection("devices").doc("fcm_primary").set({
      token: "fcm_tok_charlie",
      platform: "android",
      updatedAt: now,
    })
  );
  await assertSucceeds(
    charlieDb.collection("presence").doc(CHARLIE_UID).set({
      uid: CHARLIE_UID,
      online: true,
      showOnlineStatus: true,
      lastActiveAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    charlieDb.collection("userLookups").doc("phone_8801812345678").set({
      uid: CHARLIE_UID,
      name: "Charlie",
      phoneHint: "+880••••5678",
      avatarColorIndex: 3,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create group owned by Alice with Bob and Charlie
  await assertSucceeds(
    aliceDb.collection("conversations").doc(groupId).set({
      type: "group",
      title: "Moderation Group",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob", [CHARLIE_UID]: "Charlie" },
      memberColorIndices: { [ALICE_UID]: 1, [BOB_UID]: 2, [CHARLIE_UID]: 3 },
      lastMessageText: "Group created",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0, [CHARLIE_UID]: 0 },
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Per-user mute allowed only for own UID
  await assertSucceeds(
    bobDb.collection("conversations").doc(groupId).update({
      [`mutedBy.${BOB_UID}`]: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(groupId).update({
      [`mutedBy.${ALICE_UID}`]: true,
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Non-creator Bob CANNOT remove Charlie from the group
  await assertFails(
    bobDb.collection("conversations").doc(groupId).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 1, [BOB_UID]: 2 },
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Creator Alice CAN remove Charlie from the group
  await assertSucceeds(
    aliceDb.collection("conversations").doc(groupId).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 1, [BOB_UID]: 2 },
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Owner account cleanup deletes succeed; cross-user deletes rejected
  await assertFails(bobDb.collection("users").doc(CHARLIE_UID).delete());
  await assertFails(bobDb.collection("userLookups").doc("phone_8801812345678").delete());
  await assertSucceeds(charlieDb.collection("users").doc(CHARLIE_UID).collection("devices").doc("fcm_primary").delete());
  await assertSucceeds(charlieDb.collection("presence").doc(CHARLIE_UID).delete());
  await assertSucceeds(charlieDb.collection("userLookups").doc("phone_8801812345678").delete());
  await assertSucceeds(charlieDb.collection("users").doc(CHARLIE_UID).delete());
});

test("Messages starredBy: per-user personal bookmark isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const convId = "direct_star_test";
  const msgId = "msg_star_1";

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      type: "direct",
      title: "",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 1, [BOB_UID]: 2 },
      lastMessageText: "Hello",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc(msgId).set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Important address",
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );

  // Bob can star the message for himself
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc(msgId).update({
      [`starredBy.${BOB_UID}`]: true,
    })
  );

  // Bob cannot star/unstar for Alice
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc(msgId).update({
      [`starredBy.${ALICE_UID}`]: true,
    })
  );

  // Non-member Charlie cannot star
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc(msgId).update({
      [`starredBy.${CHARLIE_UID}`]: true,
    })
  );
});

test("Group mesh calls (max 4), meshSignals, targeted ICE, and write-only reports", async () => {
  const DAVE_UID = "dave_101";
  const EVE_UID = "eve_202";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const groupId = "group_mesh_test";
  const callId = "call_mesh_1";
  const members5 = [ALICE_UID, BOB_UID, CHARLIE_UID, DAVE_UID, EVE_UID];

  await assertSucceeds(
    aliceDb.collection("conversations").doc(groupId).set({
      type: "group",
      title: "Mesh Audio",
      memberUids: members5,
      memberNames: {
        [ALICE_UID]: "Alice",
        [BOB_UID]: "Bob",
        [CHARLIE_UID]: "Charlie",
        [DAVE_UID]: "Dave",
        [EVE_UID]: "Eve",
      },
      memberColorIndices: {
        [ALICE_UID]: 0,
        [BOB_UID]: 1,
        [CHARLIE_UID]: 2,
        [DAVE_UID]: 3,
        [EVE_UID]: 4,
      },
      lastMessageText: "Group created",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      unreadCounts: {
        [ALICE_UID]: 0,
        [BOB_UID]: 0,
        [CHARLIE_UID]: 0,
        [DAVE_UID]: 0,
        [EVE_UID]: 0,
      },
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create call with Alice in joinedUids
  await assertSucceeds(
    aliceDb.collection("conversations").doc(groupId).collection("calls").doc(callId).set({
      conversationId: groupId,
      callerId: ALICE_UID,
      callerName: "Alice",
      callType: "audio",
      status: "ringing",
      memberUids: members5,
      joinedUids: [ALICE_UID],
      mutedUids: [],
      durationSec: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Up to 4 joinedUids allowed
  await assertSucceeds(
    bobDb.collection("conversations").doc(groupId).collection("calls").doc(callId).update({
      status: "connected",
      joinedUids: [ALICE_UID, BOB_UID, CHARLIE_UID, DAVE_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 5th joined participant rejected
  await assertFails(
    charlieDb.collection("conversations").doc(groupId).collection("calls").doc(callId).update({
      joinedUids: [ALICE_UID, BOB_UID, CHARLIE_UID, DAVE_UID, EVE_UID],
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Mesh SDP signal from Alice -> Bob succeeds
  await assertSucceeds(
    aliceDb.collection("conversations").doc(groupId).collection("calls").doc(callId)
      .collection("meshSignals").doc("sig_1").set({
        fromUid: ALICE_UID,
        toUid: BOB_UID,
        type: "offer",
        sdp: "v=0\r\no=- 123 2 IN IP4 127.0.0.1\r\n",
        memberUids: members5,
        createdAt: now,
      })
  );

  // Impersonating fromUid fails
  await assertFails(
    bobDb.collection("conversations").doc(groupId).collection("calls").doc(callId)
      .collection("meshSignals").doc("sig_2").set({
        fromUid: ALICE_UID,
        toUid: CHARLIE_UID,
        type: "offer",
        sdp: "v=0\r\n",
        memberUids: members5,
        createdAt: now,
      })
  );

  // Targeted ICE candidate allowed
  await assertSucceeds(
    aliceDb.collection("conversations").doc(groupId).collection("calls").doc(callId)
      .collection("candidates").doc("cand_targeted_1").set({
        senderId: ALICE_UID,
        targetUid: BOB_UID,
        role: "offer",
        sdpMid: "0",
        sdpMLineIndex: 0,
        candidate: "candidate:1 1 UDP 2122260223 192.168.1.2 54321 typ host",
        memberUids: members5,
        createdAt: now,
      })
  );

  // Reports: write-only, no self-report, no read/update/delete
  const reportId = "rep_alice_bob_1";
  await assertSucceeds(
    aliceDb.collection("reports").doc(reportId).set({
      reporterUid: ALICE_UID,
      targetUid: BOB_UID,
      conversationId: groupId,
      messageId: "msg_1",
      messageSnippet: "Spam message",
      reason: "spam",
      details: "Repeated unsolicited links",
      status: "submitted",
      createdAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("reports").doc("rep_self").set({
      reporterUid: ALICE_UID,
      targetUid: ALICE_UID,
      reason: "other",
      status: "submitted",
      createdAt: now,
    })
  );

  await assertFails(aliceDb.collection("reports").doc(reportId).get());
  await assertFails(aliceDb.collection("reports").doc(reportId).update({ details: "tampered" }));
  await assertFails(aliceDb.collection("reports").doc(reportId).delete());
});

test("Creator-only group deletion, call_log integrity, and temp_note TTL bounds & editing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const groupId = "group_delete_and_logs";

  await assertSucceeds(
    aliceDb.collection("conversations").doc(groupId).set({
      type: "group",
      title: "Delete Guard Group",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 1, [BOB_UID]: 2 },
      lastMessageText: "Hello",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // CALL_LOG message creation & protection against edit or recipient deletion
  const callLogRef = aliceDb.collection("conversations").doc(groupId).collection("messages").doc("msg_call_log_1");
  await assertSucceeds(
    callLogRef.set({
      conversationId: groupId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Missed voice call",
      messageType: "call_log",
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );
  await assertFails(
    callLogRef.update({
      text: "Edited call log",
      editedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(groupId).collection("messages").doc("msg_call_log_1").delete()
  );

  // temp_note TTL bounds: < 10 and > 86400 rejected, 10 and 86400 allowed + sender-only edit allowed
  await assertFails(
    aliceDb.collection("conversations").doc(groupId).collection("messages").doc("msg_ttl_low").set({
      conversationId: groupId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Too short TTL",
      messageType: "temp_note",
      ttlSeconds: 9,
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc(groupId).collection("messages").doc("msg_ttl_high").set({
      conversationId: groupId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Too long TTL",
      messageType: "temp_note",
      ttlSeconds: 86401,
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );
  const validTempRef = aliceDb.collection("conversations").doc(groupId).collection("messages").doc("msg_ttl_valid");
  await assertSucceeds(
    validTempRef.set({
      conversationId: groupId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Quiet note 60s",
      messageType: "temp_note",
      ttlSeconds: 60,
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );
  await assertSucceeds(
    validTempRef.update({
      text: "Updated quiet note",
      editedAt: new Date(Date.now() - 400),
    })
  );

  // Non-creator member Bob and outsider Charlie cannot delete group conversation
  await assertFails(bobDb.collection("conversations").doc(groupId).delete());
  await assertFails(charlieDb.collection("conversations").doc(groupId).delete());

  // Creator Alice CAN delete group conversation
  await assertSucceeds(aliceDb.collection("conversations").doc(groupId).delete());
});

test("Conversation lastMessageType validation on create, Action 1, and Action 10", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const convId = "conv_last_message_type";

  // Invalid lastMessageType rejected on create
  await assertFails(
    aliceDb.collection("conversations").doc("conv_bad_type").set({
      type: "direct",
      title: "",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      lastMessageText: "Hello",
      lastMessageType: "unknown_kind",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid lastMessageType allowed on create
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      type: "direct",
      title: "",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      lastMessageText: "Started a new conversation",
      lastMessageType: "text",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Action 1 updates lastMessageType to call_log for Bob
  const t2 = new Date(Date.now() - 2500);
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      lastMessageText: "📞 Missed voice call",
      lastMessageType: "call_log",
      lastMessageSenderId: BOB_UID,
      lastMessageAt: t2,
      unreadCounts: { [ALICE_UID]: 1, [BOB_UID]: 0 },
      updatedAt: t2,
    })
  );

  // Action 1 rejects invalid lastMessageType
  const t3 = new Date(Date.now() - 1500);
  await assertFails(
    aliceDb.collection("conversations").doc(convId).update({
      lastMessageText: "Bad",
      lastMessageType: "bogus",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: t3,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      updatedAt: t3,
    })
  );

  // Action 10 sender preview sync updates lastMessageType
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      lastMessageText: "Previous text",
      lastMessageType: "text",
      lastMessageSenderId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Direct chat get-before-create existence check succeeds while existing non-member get stays denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 3000);
  const convId = `direct_${ALICE_UID}_${BOB_UID}`;

  // Before the direct conversation exists, checking existence via get() must succeed (returns exists=false)
  const missingSnap = await assertSucceeds(aliceDb.collection("conversations").doc(convId).get());
  if (missingSnap.exists) {
    throw new Error("Expected non-existent conversation snapshot");
  }

  // Create direct conversation mirroring FaizoRepository.getOrCreateDirectConversation
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      type: "direct",
      title: "",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 1, [BOB_UID]: 2 },
      lastMessageText: "Started a new conversation",
      lastMessageType: "text",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Members can read the created conversation and check non-existent message IDs before idempotent send
  await assertSucceeds(bobDb.collection("conversations").doc(convId).get());
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("client_msg_1").get()
  );

  // Non-member Charlie is still denied reading the existing conversation or probing its messages
  await assertFails(charlieDb.collection("conversations").doc(convId).get());
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("client_msg_1").get()
  );
});

test("Poll messages enforce valid options, empty initial votes, per-UID vote scoping, and range bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 4000);
  const convId = "conv_poll_group";

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      type: "group",
      title: "Weekend Poll",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      lastMessageText: "Poll started",
      lastMessageType: "poll",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject poll with fewer than 2 options
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("poll_bad_1").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Only one option?",
      messageType: "poll",
      pollOptions: ["Yes"],
      pollVotes: {},
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );

  // Reject poll pre-stuffing another user's vote on create
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("poll_bad_votes").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Pre-stuffed poll",
      messageType: "poll",
      pollOptions: ["Tea", "Coffee"],
      pollVotes: { [BOB_UID]: 0 },
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );

  // Create valid poll
  const pollRef = aliceDb.collection("conversations").doc(convId).collection("messages").doc("poll_valid_1");
  await assertSucceeds(
    pollRef.set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Where should we meet?",
      messageType: "poll",
      pollOptions: ["Dhanmondi", "Gulshan", "Uttara"],
      pollVotes: {},
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );

  // Alice and Bob can each vote for their own UID within option index bounds
  await assertSucceeds(pollRef.update({ [`pollVotes.${ALICE_UID}`]: 0 }));
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("poll_valid_1")
      .update({ [`pollVotes.${BOB_UID}`]: 2 })
  );

  // Bob can change his vote or remove his vote without touching Alice's vote
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("poll_valid_1")
      .update({ [`pollVotes.${BOB_UID}`]: 1 })
  );

  // Reject out-of-range option index
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("poll_valid_1")
      .update({ [`pollVotes.${BOB_UID}`]: 5 })
  );

  // Reject modifying another user's vote or editing poll text/options
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("poll_valid_1")
      .update({ [`pollVotes.${ALICE_UID}`]: 2 })
  );
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("poll_valid_1")
      .update({ text: "Tampered question", editedAt: new Date(Date.now() - 500) })
  );

  // Reject non-member Charlie voting
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("poll_valid_1")
      .update({ [`pollVotes.${CHARLIE_UID}`]: 0 })
  );
});

test("Tic-Tac-Toe game messages enforce initial board, turn-based updates, and non-member/cheater denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 4000);
  const convId = "conv_game_direct";

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      type: "direct",
      title: "",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      lastMessageText: "Tic-Tac-Toe",
      lastMessageType: "game",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject pre-filled board on create
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("game_bad_1").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Tic-Tac-Toe",
      messageType: "game",
      gameBoard: "X________",
      gameXUid: ALICE_UID,
      gameOUid: BOB_UID,
      gameTurn: "X",
      gameWinner: "",
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );

  const gameRef = aliceDb.collection("conversations").doc(convId).collection("messages").doc("game_valid_1");
  await assertSucceeds(
    gameRef.set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Tic-Tac-Toe",
      messageType: "game",
      gameBoard: "_________",
      gameXUid: ALICE_UID,
      gameOUid: BOB_UID,
      gameTurn: "X",
      gameWinner: "",
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: now,
    })
  );

  // Reject Bob playing out of turn when turn is X
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("game_valid_1").update({
      gameBoard: "O________",
      gameOUid: BOB_UID,
      gameTurn: "X",
      gameWinner: "",
    })
  );

  // Alice plays X -> turn switches to O
  await assertSucceeds(
    gameRef.update({
      gameBoard: "X________",
      gameOUid: BOB_UID,
      gameTurn: "O",
      gameWinner: "",
    })
  );

  // Bob plays O -> turn switches to X
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("game_valid_1").update({
      gameBoard: "X___O____",
      gameOUid: BOB_UID,
      gameTurn: "X",
      gameWinner: "",
    })
  );

  // Non-member Charlie cannot touch game
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("game_valid_1").update({
      gameBoard: "XX__O____",
      gameOUid: BOB_UID,
      gameTurn: "O",
      gameWinner: "",
    })
  );
});

test("Personal savedNotes subcollection enforces strict owner-only read, create, update, delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);
  const noteRef = aliceDb.collection("users").doc(ALICE_UID).collection("savedNotes").doc("note_1");

  await assertSucceeds(
    noteRef.set({
      text: "Emergency gate pass #4412",
      category: "note",
      pinned: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("savedNotes").get());
  await assertSucceeds(
    noteRef.update({
      pinned: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("savedNotes").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("savedNotes").doc("note_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("savedNotes").doc("note_hack").set({
      text: "Tampered",
      category: "note",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(noteRef.delete());
});

test("In-chat Connect Four, Rock-Paper-Scissors, and Trivia Quiz rules enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 4000);
  const convId = "group_arcade_test";

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      type: "group",
      title: "Arcade Group",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob", [CHARLIE_UID]: "Charlie" },
      memberColorIndices: { [ALICE_UID]: 0, [BOB_UID]: 1, [CHARLIE_UID]: 2 },
      lastMessageText: "Games!",
      lastMessageType: "game",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1, [CHARLIE_UID]: 1 },
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // --- 1. Connect Four (42-char board, turn-based) ---
  const emptyC4 = "_".repeat(42);
  const c4Ref = aliceDb.collection("conversations").doc(convId).collection("messages").doc("c4_1");
  await assertSucceeds(
    c4Ref.set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Connect Four",
      messageType: "game",
      gameKind: "connect4",
      gameBoard: emptyC4,
      gameXUid: ALICE_UID,
      gameOUid: "",
      gameTurn: "X",
      gameWinner: "",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      reactions: {},
      createdAt: now,
    })
  );

  // Reject Connect4 morphing into 9-char board
  await assertFails(
    c4Ref.update({
      gameBoard: "X________",
      gameOUid: "",
      gameTurn: "O",
      gameWinner: "",
    })
  );

  // Alice drops at bottom row (index 38)
  const afterAliceC4 = "_".repeat(38) + "X" + "_".repeat(3);
  await assertSucceeds(
    c4Ref.update({
      gameBoard: afterAliceC4,
      gameOUid: "",
      gameTurn: "O",
      gameWinner: "",
    })
  );

  // Bob claims O and drops at index 37
  const afterBobC4 = "_".repeat(37) + "OX" + "_".repeat(3);
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("c4_1").update({
      gameBoard: afterBobC4,
      gameOUid: BOB_UID,
      gameTurn: "X",
      gameWinner: "",
    })
  );

  // --- 2. Rock-Paper-Scissors (write-once picks, max 2 players) ---
  const rpsRef = aliceDb.collection("conversations").doc(convId).collection("messages").doc("rps_1");
  await assertSucceeds(
    rpsRef.set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Rock-Paper-Scissors",
      messageType: "game",
      gameKind: "rps",
      gamePicks: {},
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      reactions: {},
      createdAt: now,
    })
  );

  // Alice locks 'R'
  await assertSucceeds(rpsRef.update({ [`gamePicks.${ALICE_UID}`]: "R" }));
  // Alice cannot change her pick after locking
  await assertFails(rpsRef.update({ [`gamePicks.${ALICE_UID}`]: "P" }));
  // Bob locks 'S'
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("rps_1")
      .update({ [`gamePicks.${BOB_UID}`]: "S" })
  );
  // 3rd player Charlie rejected once 2 picks exist
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("rps_1")
      .update({ [`gamePicks.${CHARLIE_UID}`]: "P" })
  );

  // --- 3. Bilingual Trivia Quiz Duel (immutable answer & write-once per UID) ---
  const quizRef = aliceDb.collection("conversations").doc(convId).collection("messages").doc("quiz_1");
  await assertSucceeds(
    quizRef.set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Which river flows beside Dhaka?",
      messageType: "game",
      gameKind: "quiz",
      pollOptions: ["Padma", "Buriganga", "Meghna", "Jamuna"],
      gameQuizAnswer: 1,
      gamePicks: {},
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      reactions: {},
      createdAt: now,
    })
  );

  // Bob picks option '1'
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("quiz_1")
      .update({ [`gamePicks.${BOB_UID}`]: "1" })
  );
  // Bob cannot overwrite his quiz answer or tamper gameQuizAnswer
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("quiz_1")
      .update({ [`gamePicks.${BOB_UID}`]: "2" })
  );
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("quiz_1")
      .update({ gameQuizAnswer: 0 })
  );
});

test("Consecutive messages from same sender (including identical text & typing cleanup) succeed via Action 1 batch", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const convId = `direct_${ALICE_UID}_${BOB_UID}`;
  const convRefAlice = aliceDb.collection("conversations").doc(convId);
  const t0 = new Date(Date.now() - 8000);

  await assertSucceeds(
    convRefAlice.set({
      type: "direct",
      title: "",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 1, [BOB_UID]: 2 },
      lastMessageText: "Started a new conversation",
      lastMessageType: "text",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: t0,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdBy: ALICE_UID,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // Alice sends 1st message right after creating conversation (lastMessageSenderId was ALREADY ALICE_UID!)
  const t1 = new Date(Date.now() - 6000);
  const batch1 = aliceDb.batch();
  batch1.set(convRefAlice.collection("messages").doc("msg_seq_1"), {
    conversationId: convId,
    senderId: ALICE_UID,
    senderName: "Alice",
    text: "Oi",
    messageType: "text",
    memberUids: [ALICE_UID, BOB_UID],
    reactions: {},
    createdAt: t1,
  });
  batch1.update(convRefAlice, {
    lastMessageText: "Oi",
    lastMessageType: "text",
    lastMessageSenderId: ALICE_UID,
    lastMessageAt: t1,
    unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1 },
    updatedAt: t1,
  });
  await assertSucceeds(batch1.commit());

  // Alice sends 2nd consecutive message with identical text "Oi" AND unchanged lastMessageSenderId/Type
  const t2 = new Date(Date.now() - 4000);
  const batch2 = aliceDb.batch();
  batch2.set(convRefAlice.collection("messages").doc("msg_seq_2"), {
    conversationId: convId,
    senderId: ALICE_UID,
    senderName: "Alice",
    text: "Oi",
    messageType: "text",
    memberUids: [ALICE_UID, BOB_UID],
    reactions: {},
    createdAt: t2,
  });
  batch2.update(convRefAlice, {
    lastMessageText: "Oi",
    lastMessageType: "text",
    lastMessageSenderId: ALICE_UID,
    lastMessageAt: t2,
    unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 2 },
    updatedAt: t2,
  });
  await assertSucceeds(batch2.commit());

  // Spoofing another user's lastMessageSenderId is still rejected
  const t3 = new Date(Date.now() - 2000);
  await assertFails(
    bobDb.collection("conversations").doc(convId).update({
      lastMessageText: "Spoofed",
      lastMessageType: "text",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: t3,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 3 },
      updatedAt: t3,
    })
  );

  // Unauthorized field tamper alongside message update is still rejected
  await assertFails(
    convRefAlice.update({
      lastMessageText: "Tamper",
      lastMessageType: "text",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: t3,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 3 },
      updatedAt: t3,
      [`archivedBy.${BOB_UID}`]: true,
    })
  );
});

test("Live Event Countdown message card creation, validation bounds, and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const convId = "conv_countdown_test";
  const convRef = aliceDb.collection("conversations").doc(convId);
  const t0 = new Date(Date.now() - 5000);

  await assertSucceeds(
    convRef.set({
      type: "direct",
      title: "",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 1, [BOB_UID]: 2 },
      lastMessageText: "New chat",
      lastMessageType: "text",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: t0,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdBy: ALICE_UID,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  const t1 = new Date(Date.now() - 2000);
  const targetMs = Date.now() + 86400 * 1000;
  const msgRef = convRef.collection("messages").doc("cd_valid_1");
  const batch = aliceDb.batch();
  batch.set(msgRef, {
    conversationId: convId,
    senderId: ALICE_UID,
    senderName: "Alice",
    text: "HSC Final Exam",
    messageType: "countdown",
    countdownTargetMillis: targetMs,
    countdownEmoji: "📚",
    memberUids: [ALICE_UID, BOB_UID],
    reactions: {},
    createdAt: t1,
  });
  batch.update(convRef, {
    lastMessageText: "⏳ HSC Final Exam",
    lastMessageType: "countdown",
    lastMessageSenderId: ALICE_UID,
    lastMessageAt: t1,
    unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1 },
    updatedAt: t1,
  });
  await assertSucceeds(batch.commit());

  // Reactions work on countdown cards
  await assertSucceeds(msgRef.update({ [`reactions.${ALICE_UID}`]: "🔥" }));

  // Missing countdownTargetMillis is rejected
  await assertFails(
    convRef.collection("messages").doc("cd_missing_ts").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Trip to Cox's Bazar",
      messageType: "countdown",
      countdownEmoji: "🏖️",
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: t1,
    })
  );

  // Out-of-bounds countdownTargetMillis is rejected
  await assertFails(
    convRef.collection("messages").doc("cd_bad_ts").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Invalid year",
      messageType: "countdown",
      countdownTargetMillis: 1000,
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: t1,
    })
  );

  // Countdown card text/timestamp cannot be edited post-send
  await assertFails(
    msgRef.update({
      text: "Tampered Event",
      editedAt: new Date(Date.now() - 500),
    })
  );
});

test("Classic Ludo mini-game: create, member state updates, terminal DONE lock, and outsider denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const convId = "conv_ludo_rules_test";
  const convRef = aliceDb.collection("conversations").doc(convId);
  const t0 = new Date(Date.now() - 5000);

  await assertSucceeds(
    convRef.set({
      type: "direct",
      title: "",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberColorIndices: { [ALICE_UID]: 1, [BOB_UID]: 2 },
      lastMessageText: "New chat",
      lastMessageType: "text",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: t0,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdBy: ALICE_UID,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  const ludoRef = convRef.collection("messages").doc("ludo_1");
  await assertSucceeds(
    ludoRef.set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "🎲 Classic Ludo",
      messageType: "game",
      gameKind: "ludo",
      gameBoard: '{"v":1,"mode":"1v1","phase":"playing","turn":"red"}',
      gameXUid: ALICE_UID,
      gameOUid: BOB_UID,
      gameTurn: "red",
      gameWinner: "",
      memberUids: [ALICE_UID, BOB_UID],
      reactions: {},
      createdAt: t0,
    })
  );

  // Member Bob updates state turn to yellow
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("ludo_1").update({
      gameBoard: '{"v":1,"mode":"1v1","phase":"playing","turn":"yellow"}',
      gameTurn: "yellow",
      gameWinner: "",
    })
  );

  // Outsider Charlie denied
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("ludo_1").update({
      gameBoard: '{"v":1,"mode":"1v1","phase":"playing","turn":"red"}',
      gameTurn: "red",
      gameWinner: "",
    })
  );

  // Disallowed field tamper rejected
  await assertFails(
    ludoRef.update({
      text: "Hacked Ludo",
      gameBoard: '{"v":1,"mode":"1v1","phase":"playing","turn":"red"}',
      gameTurn: "red",
      gameWinner: "",
    })
  );

  // Finish match sets gameTurn to DONE
  await assertSucceeds(
    ludoRef.update({
      gameBoard: '{"v":1,"mode":"1v1","phase":"finished","turn":"red"}',
      gameTurn: "DONE",
      gameWinner: ALICE_UID,
    })
  );

  // Post-DONE updates rejected
  await assertFails(
    ludoRef.update({
      gameBoard: '{"v":1,"mode":"1v1","phase":"playing","turn":"red"}',
      gameTurn: "red",
      gameWinner: "",
    })
  );
});





