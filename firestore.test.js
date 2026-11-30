const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_tazkiyah_123";
const BOB_UID = "bob_tazkiyah_456";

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

function buildValidProfile(uid, now) {
  return {
    userId: uid,
    displayName: "Ahmad Fadhil",
    dailyGoalCount: 5,
    currentStreak: 3,
    longestStreak: 7,
    lastCheckInDate: "2026-11-29",
    createdAt: now,
    updatedAt: now,
  };
}

function buildValidEntry(uid, now) {
  return {
    userId: uid,
    dateKey: "2026-11-29",
    timeWindow: "MALAM",
    qalbScore: 4,
    detectedAilment: "QALAQ",
    completedHabits: ["SHALAT_KHUSYU", "DZIKIR_NAPAS"],
    triggerNote: "Terbebani ekspektasi pekerjaan hari ini.",
    reframingNote: "Rezeki dan hasil adalah ketetapan Allah; tugasku berikhtiar tenang.",
    gratitudeNote: "Masih diberi kesehatan dan keteduhan keluarga.",
    createdAt: now,
    updatedAt: now,
  };
}

function buildValidSession(uid, now) {
  return {
    userId: uid,
    protocolId: "LEPASKAN_CEMAS",
    durationSeconds: 128,
    cyclesCompleted: 8,
    preCalmScore: 2,
    postCalmScore: 4,
    createdAt: now,
  };
}

test("Unauthenticated user: cannot read or write profiles, muhasabah, or sakinah sessions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(buildValidProfile(ALICE_UID, past)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("muhasabah_entries").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("muhasabah_entries").doc("e1").set(buildValidEntry(ALICE_UID, past))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("sakinah_sessions").doc("s1").set(buildValidSession(ALICE_UID, past))
  );
});

test("Owner: user profile create, partial update, and anti-tamper guards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 10000);

  // Listing /users collection is always forbidden
  await assertFails(aliceDb.collection("users").get());

  // Valid create
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(buildValidProfile(ALICE_UID, past)));

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currentStreak: 4,
      longestStreak: 7,
      lastCheckInDate: "2026-11-30",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner: muhasabah_entries create, list query, partial update, delete, and bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 10000);
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("muhasabah_entries");

  // Empty list query succeeds on user-scoped subcollection
  await assertSucceeds(col.orderBy("createdAt", "desc").get());

  // Valid create (NO `id` field inside document body)
  await assertSucceeds(col.doc("entry_1").set(buildValidEntry(ALICE_UID, past)));

  // Valid partial update (preserves createdAt and userId)
  await assertSucceeds(
    col.doc("entry_1").update({
      qalbScore: 5,
      detectedAilment: "TENANG",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject `id` field in payload (matches @DocumentId invariant)
  await assertFails(
    col.doc("entry_bad_id").set({
      ...buildValidEntry(ALICE_UID, past),
      id: "entry_bad_id",
    })
  );

  // Reject invalid enum or out-of-range qalbScore
  await assertFails(
    col.doc("entry_bad_score").set({
      ...buildValidEntry(ALICE_UID, past),
      qalbScore: 9,
    })
  );
  await assertFails(
    col.doc("entry_bad_ailment").set({
      ...buildValidEntry(ALICE_UID, past),
      detectedAilment: "UNKNOWN_AILMENT",
    })
  );

  // Reject future timestamp (> request.time)
  await assertFails(
    col.doc("entry_future").set(buildValidEntry(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Valid delete
  await assertSucceeds(col.doc("entry_1").delete());
});

test("Owner: sakinah_sessions create & list succeed; update is immutable", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("sakinah_sessions");

  await assertSucceeds(col.doc("sess_1").set(buildValidSession(ALICE_UID, past)));
  await assertSucceeds(col.orderBy("createdAt", "desc").get());

  // Immutable sessions cannot be updated
  await assertFails(col.doc("sess_1").update({ postCalmScore: 5 }));

  // Delete allowed
  await assertSucceeds(col.doc("sess_1").delete());
});

test("Cross-user isolation: Alice cannot read, write, or delete Bob's data", async () => {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).set(buildValidProfile(BOB_UID, past));
    await db.collection("users").doc(BOB_UID).collection("muhasabah_entries").doc("bob_e1").set(buildValidEntry(BOB_UID, past));
    await db.collection("users").doc(BOB_UID).collection("sakinah_sessions").doc("bob_s1").set(buildValidSession(BOB_UID, past));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ displayName: "Hacked" }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("muhasabah_entries").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("muhasabah_entries").doc("bob_e1").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("muhasabah_entries").doc("bob_e1").update({ qalbScore: 1 })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("muhasabah_entries").doc("bob_e1").delete()
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("sakinah_sessions").get());
  // Spoofed userId inside own path also rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("muhasabah_entries").doc("spoof").set(buildValidEntry(BOB_UID, past))
  );
});
