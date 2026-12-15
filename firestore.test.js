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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validMachinePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    name: "PA大海物語5 Withアグネス・ラム",
    border: 18.0,
    exchangeRate: 28.0,
    hasYuTime: true,
    yuTimeCeiling: 299,
    startSpins: 0,
    currentSpins: 0,
    investedYen: 0,
    investedBalls: 0,
    outputBalls: 0,
    yuTimeRemaining: 299,
    memo: "",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validSessionPayload(uid, machineId, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    machineId,
    machineName: "PA大海物語5 Withアグネス・ラム",
    normalSpins: 420,
    investedYen: 15000,
    investedBalls: 1250,
    outputBalls: 5600,
    rotationRate: 21.0,
    border: 18.0,
    exchangeRate: 28.0,
    expectedValueYen: 3800,
    actualProfitYen: 550,
    hasYuTime: true,
    yuTimeRemainingAtStart: 120,
    memo: "32番台 釘良し",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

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

test("Unauthenticated user cannot read or write machines or sessions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("machines").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("machines")
      .doc("m_1")
      .set(validMachinePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
});

test("Owner can create, list, update specs, update counter, and delete machine", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const machineRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("machines")
    .doc("m_1");

  // Create
  await assertSucceeds(machineRef.set(validMachinePayload(ALICE_UID)));

  // List subcollection (mirrors Kotlin repository)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("machines").get()
  );

  // Action 1: Update specs
  await assertSucceeds(
    machineRef.update({
      name: "P新世紀エヴァンゲリオン15",
      border: 17.2,
      exchangeRate: 25.0,
      hasYuTime: false,
      yuTimeCeiling: 0,
      yuTimeRemaining: 0,
      memo: "等価ホール",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action 2: Update live counter
  await assertSucceeds(
    machineRef.update({
      startSpins: 100,
      currentSpins: 310,
      investedYen: 10000,
      investedBalls: 500,
      outputBalls: 4200,
      yuTimeRemaining: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete
  await assertSucceeds(machineRef.delete());
});

test("Machine rules reject shadow fields, @DocumentId 'id', immutable mutations, and out-of-range values", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const machinesCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("machines");

  // Reject redundant 'id' field
  await assertFails(
    machinesCol.doc("m_bad_id").set(validMachinePayload(ALICE_UID, { id: "m_bad_id" }))
  );

  // Reject ghost field
  await assertFails(
    machinesCol
      .doc("m_ghost")
      .set(validMachinePayload(ALICE_UID, { isVerified: true }))
  );

  // Reject empty name & oversized name
  await assertFails(
    machinesCol.doc("m_empty").set(validMachinePayload(ALICE_UID, { name: "" }))
  );
  await assertFails(
    machinesCol
      .doc("m_long")
      .set(validMachinePayload(ALICE_UID, { name: "あ".repeat(61) }))
  );

  // Reject future timestamp
  await assertFails(
    machinesCol
      .doc("m_future")
      .set(validMachinePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Reject invalid border
  await assertFails(
    machinesCol.doc("m_border").set(validMachinePayload(ALICE_UID, { border: 0.5 }))
  );

  // Create valid doc then reject immutable createdAt mutation and cross-action mixed update
  await assertSucceeds(machinesCol.doc("m_valid").set(validMachinePayload(ALICE_UID)));
  await assertFails(
    machinesCol.doc("m_valid").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    machinesCol.doc("m_valid").update({
      name: "Changed",
      investedYen: 5000, // Disallowed mix of settings + counter action
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user access is strictly blocked for machines and sessions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("machines")
      .doc("alice_m1")
      .set(validMachinePayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("alice_s1")
      .set(validSessionPayload(ALICE_UID, "alice_m1"))
  );

  // Bob cannot read, list, write, or delete Alice's machines or sessions
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("machines").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("machines")
      .doc("alice_m1")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("machines")
      .doc("alice_m1")
      .update({ memo: "hacked", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("machines")
      .doc("alice_m1")
      .delete()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("alice_s1")
      .delete()
  );
});

test("Session creation enforces parent machine existence and memo-only updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Creating session referencing non-existent machine fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("s_orphan")
      .set(validSessionPayload(ALICE_UID, "missing_machine"))
  );

  // Create machine first
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("machines")
      .doc("m_parent")
      .set(validMachinePayload(ALICE_UID))
  );

  // Create session succeeds
  const sessionRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("sessions")
    .doc("s_1");
  await assertSucceeds(sessionRef.set(validSessionPayload(ALICE_UID, "m_parent")));

  // List sessions succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );

  // Memo update succeeds
  await assertSucceeds(
    sessionRef.update({
      memo: "夕方まで粘って+15000円",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Mutating locked outcome metrics fails
  await assertFails(
    sessionRef.update({
      actualProfitYen: 999999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete session succeeds
  await assertSucceeds(sessionRef.delete());
});

test("Jackpot spin history, accumulated spins, and session hitCount are validated cleanly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const machineRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("machines")
    .doc("m_hits");

  await assertSucceeds(
    machineRef.set(
      validMachinePayload(ALICE_UID, {
        accumulatedNormalSpins: 0,
        hitSpins: [],
      })
    )
  );

  // Record a jackpot at 215G and set post-hit ST start to 100G
  await assertSucceeds(
    machineRef.update({
      startSpins: 100,
      currentSpins: 100,
      accumulatedNormalSpins: 215,
      hitSpins: [215],
      hitLog: "0:215:4500",
      outputBalls: 4500,
      yuTimeRemaining: 199,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Record a second jackpot with multi-entry hitLog
  await assertSucceeds(
    machineRef.update({
      startSpins: 100,
      currentSpins: 100,
      accumulatedNormalSpins: 365,
      hitSpins: [215, 250],
      hitLog: "0:215:4500,100:250:3000",
      outputBalls: 7500,
      yuTimeRemaining: 199,
      updatedAt: new Date(Date.now() - 450),
    })
  );

  // Save session with hitCount
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("s_hits")
      .set(validSessionPayload(ALICE_UID, "m_hits", { hitCount: 2 }))
  );

  // Full 20-element hitSpins succeeds within CEL expression budget
  await assertSucceeds(
    machineRef.update({
      hitSpins: Array.from({ length: 20 }, (_, i) => i + 10),
      updatedAt: new Date(Date.now() - 420),
    })
  );

  // Reject oversized hitSpins (> 20), non-first invalid element types, negative/out-of-range entries, and malformed hitLog
  await assertFails(
    machineRef.update({
      hitSpins: Array.from({ length: 21 }, (_, i) => i + 10),
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    machineRef.update({
      hitSpins: ["not-an-int"],
      updatedAt: new Date(Date.now() - 350),
    })
  );
  await assertFails(
    machineRef.update({
      hitSpins: [215, "injected-second-element"],
      updatedAt: new Date(Date.now() - 320),
    })
  );
  await assertFails(
    machineRef.update({
      hitSpins: [215, -5],
      updatedAt: new Date(Date.now() - 310),
    })
  );
  await assertFails(
    machineRef.update({
      hitSpins: [215, 100001],
      updatedAt: new Date(Date.now() - 305),
    })
  );
  await assertFails(
    machineRef.update({
      hitLog: "invalid-hit-log",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    machineRef.update({
      accumulatedNormalSpins: -1,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reset clears jackpot history and hitLog
  await assertSucceeds(
    machineRef.update({
      startSpins: 0,
      currentSpins: 0,
      accumulatedNormalSpins: 0,
      hitSpins: [],
      hitLog: "",
      investedYen: 0,
      investedBalls: 0,
      outputBalls: 0,
      yuTimeRemaining: 299,
      memo: "",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

