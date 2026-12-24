const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any TIMEBOUND collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Sneaky",
      role: "CUSTOMER",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("trips").get());
});

test("Owner can create and partially update profile; ghost keys and cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Akarsh",
      role: "CUSTOMER",
      companyName: "Adclan Media Service",
      kycDone: false,
      walletBalance: 4250.0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update preserves immutable userId/createdAt/role/kycDone/walletBalance
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      companyName: "Adclan Logistics Pvt Ltd",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject self-escalation to SUPER_ADMIN or tampering with kycDone/walletBalance
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Mallory",
      role: "SUPER_ADMIN",
      kycDone: false,
      walletBalance: 0,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "SUPER_ADMIN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      kycDone: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      walletBalance: 999999.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isSuperHack: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ companyName: "Hijacked" }));
});

test("Trips subcollection enforces schema, owner isolation, status transitions, and list access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 4000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_1").set({
      userId: ALICE_UID,
      bookingRef: "TB-FTL-123456",
      originCity: "Gautam Buddha Nagar",
      destCity: "Lucknow",
      vehicleTypeName: "Container 32ft",
      goodsName: "Electronics",
      loadType: "Full Truck",
      distanceKm: 520,
      estimatedFare: 37600,
      status: "Confirmed",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Customer cannot spoof Delivered status
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_1").update({
      status: "Delivered",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Customer can cancel a Confirmed trip
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_1").update({
      status: "Cancelled",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("trips").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("trips").get());
});

test("AI chat_messages, doc_analyses, and decision_checks enforce owner isolation and immutable writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chat_messages").doc("msg_1").set({
      userId: ALICE_UID,
      sender: "user",
      text: "Best truck for 12 ton electronics from Noida to Mumbai?",
      modelName: "gemini-4-hydrogen",
      createdAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("doc_analyses").doc("doc_1").set({
      userId: ALICE_UID,
      fileName: "lr_copy.pdf",
      mimeType: "application/pdf",
      question: "Summarize freight invoice",
      summary: "Invoice for 18 tons shipped Noida -> Lucknow",
      extractedData: "Total: Rs 37,600",
      modelName: "gemini-4-hydrogen",
      createdAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("decision_checks").doc("dec_1").set({
      userId: ALICE_UID,
      cargoDescription: "Packaged LED TVs in wooden crates",
      originCity: "Noida",
      destCity: "Lucknow",
      allowed: true,
      decision: "APPROVED",
      riskScore: 18,
      recommendedVehicle: "Container 32ft",
      reasoning: "Fragile electronics require weatherproof closed container.",
      createdAt: past,
    })
  );

  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("chat_messages").doc("msg_1").update({ text: "tampered" }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("decision_checks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("doc_analyses").get());
});
