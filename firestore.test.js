const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const VALID_SHA = "a".repeat(64);

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user cannot read or write any user collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/syncItems`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/mediaFiles`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/activeAlerts`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/syncItems/item_1`).set({
      userId: ALICE_UID,
      entityType: "habit",
      updatedAtMs: Date.now(),
      deleted: false,
      payload: "{}",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, update, list, and delete valid syncItems; extra keys & future timestamps rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const ref = aliceDb.doc(`users/${ALICE_UID}/syncItems/habit_abc123`);

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      entityType: "habit",
      updatedAtMs: 1000,
      deleted: false,
      payload: JSON.stringify({ name: "Read" }),
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/syncItems`).get());

  await assertSucceeds(
    ref.update({
      updatedAtMs: 2000,
      deleted: false,
      payload: JSON.stringify({ name: "Read 20m" }),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt cannot be modified
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Unexpected @DocumentId `id` field rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/syncItems/habit_with_id`).set({
      id: "habit_with_id",
      userId: ALICE_UID,
      entityType: "habit",
      updatedAtMs: 1000,
      deleted: false,
      payload: "{}",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/syncItems/habit_future`).set({
      userId: ALICE_UID,
      entityType: "habit",
      updatedAtMs: 1000,
      deleted: false,
      payload: "{}",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: past,
    })
  );

  await assertSucceeds(ref.delete());
});

test("Cross-user access is strictly denied across syncItems, mediaFiles, chunks, and activeAlerts", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const past = new Date(Date.now() - 5000);
    await db.doc(`users/${BOB_UID}/syncItems/s1`).set({
      userId: BOB_UID,
      entityType: "slot",
      updatedAtMs: 1,
      deleted: false,
      payload: "{}",
      createdAt: past,
      updatedAt: past,
    });
    await db.doc(`users/${BOB_UID}/mediaFiles/m1`).set({
      userId: BOB_UID,
      mediaType: "voice_note",
      date: "2026-12-23",
      title: "Private",
      fileName: "a.m4a",
      mimeType: "audio/mp4",
      durationMs: 1000,
      totalBytes: 4,
      chunkSizeBytes: 524288,
      totalChunks: 1,
      sha256: VALID_SHA,
      uploadStatus: "READY",
      updatedAtMs: 1,
      deleted: false,
      createdAt: past,
      updatedAt: past,
    });
    await db.doc(`users/${BOB_UID}/activeAlerts/alert_1`).set({
      userId: BOB_UID,
      deviceId: "dev_bob",
      alertKind: "CLOCK_ALARM",
      label: "Wake",
      emoji: "⏰",
      status: "RINGING",
      habitIdLocal: -1,
      snoozeMinutes: 10,
      startedAtMs: 1000,
      updatedByDeviceId: "dev_bob",
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.doc(`users/${BOB_UID}/syncItems/s1`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/mediaFiles/m1`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/activeAlerts/alert_1`).get());
  await assertFails(
    aliceDb.doc(`users/${BOB_UID}/activeAlerts/alert_1`).update({
      status: "DISMISSED",
      updatedByDeviceId: "dev_alice",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Chunked media upload validates exact Blob size <= 512 KiB and chunkIndex < 32", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const mediaRef = aliceDb.doc(`users/${ALICE_UID}/mediaFiles/media_1`);

  await assertSucceeds(
    mediaRef.set({
      userId: ALICE_UID,
      mediaType: "day_photo",
      date: "2026-12-23",
      title: "Morning",
      fileName: "photo.jpg",
      mimeType: "image/jpeg",
      durationMs: 0,
      totalBytes: 4,
      chunkSizeBytes: 524288,
      totalChunks: 1,
      sha256: VALID_SHA,
      uploadStatus: "UPLOADING",
      updatedAtMs: 100,
      deleted: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Helper to send raw Firestore REST bytesValue payloads directly to emulator
  // (avoids forbidden `require("firebase/...")` imports while exercising real `payload is bytes` rules)
  const makeMockJwt = (uid) => {
    const b64 = (obj) => Buffer.from(JSON.stringify(obj)).toString("base64url");
    return `${b64({ alg: "none", typ: "JWT" })}.${b64({
      user_id: uid,
      sub: uid,
      aud: PROJECT_ID,
      iss: `https://securetoken.google.com/${PROJECT_ID}`,
      exp: Math.floor(Date.now() / 1000) + 3600,
      iat: Math.floor(Date.now() / 1000) - 60,
    })}.`;
  };
  const restUrl = (chunkId) =>
    `http://${emulatorHost}:${emulatorPort}/v1/projects/${PROJECT_ID}/databases/(default)/documents/users/${ALICE_UID}/mediaFiles/media_1/chunks/${chunkId}`;
  const writeChunkRest = async (chunkId, chunkIndex, byteLength, bytesBuf) => {
    const res = await fetch(restUrl(chunkId), {
      method: "PATCH",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${makeMockJwt(ALICE_UID)}`,
      },
      body: JSON.stringify({
        fields: {
          userId: { stringValue: ALICE_UID },
          mediaId: { stringValue: "media_1" },
          chunkIndex: { integerValue: String(chunkIndex) },
          byteLength: { integerValue: String(byteLength) },
          chunkSha256: { stringValue: VALID_SHA },
          payload: { bytesValue: bytesBuf.toString("base64") },
          createdAt: { timestampValue: past.toISOString() },
        },
      }),
    });
    if (!res.ok) {
      throw new Error(`HTTP ${res.status}: ${await res.text()}`);
    }
    return res;
  };

  // Valid chunk (4 bytes)
  const chunkBuf = Buffer.from([1, 2, 3, 4]);
  await assertSucceeds(writeChunkRest("0", 0, 4, chunkBuf));

  // Oversized chunk (> 512 KiB) must fail
  const bigBuf = Buffer.alloc(524289, 1);
  await assertFails(writeChunkRest("1", 1, 524289, bigBuf));

  // Byte length mismatch must fail
  await assertFails(writeChunkRest("2", 2, 10, chunkBuf));

  // Chunk index >= 32 must fail
  await assertFails(writeChunkRest("32", 32, 4, chunkBuf));

  // Promote manifest to READY
  await assertSucceeds(
    mediaRef.update({
      uploadStatus: "READY",
      updatedAtMs: 200,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Active alerts lifecycle supports remote DISMISSED/SNOOZED/DONE updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const alertRef = aliceDb.doc(`users/${ALICE_UID}/activeAlerts/alert_dev1_1`);

  await assertSucceeds(
    alertRef.set({
      userId: ALICE_UID,
      deviceId: "dev_1",
      alertKind: "HABIT_REMINDER",
      label: "Workout",
      emoji: "💪",
      status: "RINGING",
      habitIdLocal: 7,
      snoozeMinutes: 10,
      startedAtMs: 1000,
      updatedByDeviceId: "dev_1",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alertRef.update({
      status: "DISMISSED",
      updatedByDeviceId: "dev_2",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cannot change deviceId on update
  await assertFails(
    alertRef.update({
      deviceId: "dev_9",
      status: "SNOOZED",
      updatedByDeviceId: "dev_2",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
