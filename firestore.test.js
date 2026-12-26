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
      loadType: "Part Load",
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

// --- Manual FTL Rate Management RBAC & Split Visibility Tests ---

const OWNER_EMAIL = "akarshsrivastava088@gmail.com";
const OWNER_UID = "owner_uid_001";
const SUPPLY_UID = "supply_uid_001";
const OPS_UID = "ops_uid_001";
const SELLER_UID = "seller_uid_001";
const OTHER_SELLER_UID = "seller_uid_002";
const VENDOR_UID = "vendor_uid_001";
const OTHER_VENDOR_UID = "vendor_uid_002";

function ownerCtx() {
  return testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  });
}

async function seedRoles({ supply = true, ops = true, sellers = true, adminUid = null } = {}) {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    if (supply) {
      await db.collection("roles").doc(SUPPLY_UID).set({
        userId: SUPPLY_UID,
        email: "supply@timebound.in",
        displayName: "Supply Lead",
        role: "SUPPLY_TEAM",
        active: true,
        assignedByUid: OWNER_UID,
        assignedByName: "Owner",
        createdAt: past,
        updatedAt: past,
      });
    }
    if (ops) {
      await db.collection("roles").doc(OPS_UID).set({
        userId: OPS_UID,
        email: "ops@timebound.in",
        displayName: "Ops Executive",
        role: "OPERATIONS",
        active: true,
        assignedByUid: OWNER_UID,
        assignedByName: "Owner",
        createdAt: past,
        updatedAt: past,
      });
    }
    if (sellers) {
      await db.collection("roles").doc(SELLER_UID).set({
        userId: SELLER_UID,
        email: "seller1@timebound.in",
        displayName: "Rohit Sharma",
        employeeId: "EMP-SL-101",
        role: "SELLER",
        active: true,
        assignedByUid: OWNER_UID,
        assignedByName: "Owner",
        createdAt: past,
        updatedAt: past,
      });
      await db.collection("roles").doc(OTHER_SELLER_UID).set({
        userId: OTHER_SELLER_UID,
        email: "seller2@timebound.in",
        displayName: "Neha Verma",
        employeeId: "EMP-SL-102",
        role: "SELLER",
        active: true,
        assignedByUid: OWNER_UID,
        assignedByName: "Owner",
        createdAt: past,
        updatedAt: past,
      });
    }
    if (adminUid) {
      await db.collection("roles").doc(adminUid).set({
        userId: adminUid,
        email: "admin@timebound.in",
        displayName: "Admin",
        role: "ADMIN",
        active: true,
        assignedByUid: OWNER_UID,
        assignedByName: "Owner",
        createdAt: past,
        updatedAt: past,
      });
    }
  });
}

function newLeadPayload(leadId, vendorUid = VENDOR_UID, nowOffsetMs = 3000) {
  const ts = new Date(Date.now() - nowOffsetMs);
  return {
    bookingRef: "TB-FTL-500101",
    idempotencyKey: leadId,
    vendorUserId: vendorUid,
    vendorName: "Vendor Alpha",
    vendorCompany: "Alpha Industries",
    originCity: "Gautam Buddha Nagar",
    originAddress: "Sector 62, Noida",
    destCity: "Lucknow",
    destState: "Uttar Pradesh",
    destAddress: "Transport Nagar",
    extraLoadingStops: ["Okhla Phase 2"],
    extraUnloadingStops: ["Kanpur Bypass"],
    vehicleTypeName: "Container 32ft",
    goodsName: "Electronics",
    materialDescription: "Palletized LED monitors",
    weightTons: 12.5,
    preferredLoadingDate: "2027-01-10",
    pickupDate: "2027-01-10",
    pickupTime: "09:30",
    pickupDateTimeIso: "2027-01-10T09:30:00+05:30",
    pickupContactName: "Rajesh Kumar",
    pickupContactMobile: "9876543211",
    deliveryDate: "2027-01-12",
    deliveryTime: "18:00",
    deliveryDateTimeIso: "2027-01-12T18:00:00+05:30",
    deliveryContactName: "Anil Gupta",
    deliveryContactMobile: "9876543212",
    numberOfVehicles: 2,
    quantityDescription: "40 pallets",
    loadingInstructions: "Use forklift at Bay 2",
    unloadingInstructions: "Call security 1 hour prior",
    specialRequirements: "Tarpaulin required",
    gstNumber: "07ABCDE1234F1Z5",
    supportingDocName: "eway_bill_500101.pdf",
    additionalRemarks: "Priority dispatch",
    sellerResponseStatus: "UNASSIGNED",
    distanceKm: 520,
    leadStatus: "NEW_LEAD",
    rateStatus: "RATE_PENDING",
    activeRevisionNumber: 0,
    vendorResponseStatus: "NONE",
    createdAt: ts,
    updatedAt: ts,
  };
}

function internalRatePayload(leadId, rev = 1, enteredByUid = SUPPLY_UID, status = "RATE_ENTERED") {
  const ts = new Date(Date.now() - 2000);
  return {
    leadId,
    revisionNumber: rev,
    currentRevision: true,
    proposedFreightRate: 42000,
    additionalCharges: 2500,
    totalAmount: 44500,
    vehicleType: "Container 32ft",
    origin: "Gautam Buddha Nagar",
    destination: "Lucknow",
    validUntil: "2027-01-31",
    quotationRemarks: "Excludes detention after 12 hours",
    internalNotes: "CONFIDENTIAL: carrier quote is 38000",
    rateStatus: status,
    enteredByUid,
    enteredByName: "Supply Lead",
    enteredAt: ts,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("FTL collections deny all unauthenticated access", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("roles").doc(SUPPLY_UID).get());
  await assertFails(unauth.collection("ftl_config").doc("rate_settings").get());
  await assertFails(unauth.collection("ftl_leads").get());
  await assertFails(unauth.collection("ftl_leads").doc("lead_001").get());
  await assertFails(unauth.collection("ftl_leads").doc("lead_001").collection("internal_rates").get());
  await assertFails(unauth.collection("ftl_leads").doc("lead_001").collection("rate_history").get());
  await assertFails(unauth.collection("audit_logs").get());
});

test("Roles RBAC: verified bootstrap Owner assigns roles; spoofed email & vendors denied", async () => {
  const ownerDb = ownerCtx().firestore();
  const spoofOwnerDb = testEnv.authenticatedContext("spoof_uid", {
    email: OWNER_EMAIL,
    email_verified: false,
  }).firestore();
  const vendorDb = testEnv.authenticatedContext(VENDOR_UID).firestore();
  const past = new Date(Date.now() - 3000);

  // Vendor cannot self-assign role
  await assertFails(
    vendorDb.collection("roles").doc(VENDOR_UID).set({
      userId: VENDOR_UID,
      role: "OWNER",
      active: true,
      assignedByUid: VENDOR_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Unverified email spoofing bootstrap owner is DENIED
  await assertFails(
    spoofOwnerDb.collection("roles").doc(SUPPLY_UID).set({
      userId: SUPPLY_UID,
      email: "supply@timebound.in",
      role: "SUPPLY_TEAM",
      active: true,
      assignedByUid: "spoof_uid",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Verified bootstrap Owner can assign & list roles and update settings
  await assertSucceeds(
    ownerDb.collection("roles").doc(SUPPLY_UID).set({
      userId: SUPPLY_UID,
      email: "supply@timebound.in",
      displayName: "Supply Lead",
      role: "SUPPLY_TEAM",
      active: true,
      assignedByUid: OWNER_UID,
      assignedByName: "Owner",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(ownerDb.collection("roles").get());
  await assertSucceeds(
    ownerDb.collection("ftl_config").doc("rate_settings").set({
      approvalRequired: true,
      negotiationEnabled: true,
      updatedByUid: OWNER_UID,
      updatedByName: "Owner",
      updatedAt: past,
    })
  );

  // Supply Team cannot list roles or alter approval settings
  const supplyDb = testEnv.authenticatedContext(SUPPLY_UID).firestore();
  await assertSucceeds(supplyDb.collection("roles").doc(SUPPLY_UID).get());
  await assertFails(supplyDb.collection("roles").get());
  await assertFails(
    supplyDb.collection("ftl_config").doc("rate_settings").update({
      approvalRequired: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("FTL lead creation enforces RATE_PENDING, idempotencyKey == leadId, zero rate fields, and vendor isolation", async () => {
  await seedRoles();
  const vendorDb = testEnv.authenticatedContext(VENDOR_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_VENDOR_UID).firestore();
  const supplyDb = testEnv.authenticatedContext(SUPPLY_UID).firestore();
  const leadId = "lead_idem_001";

  // Reject mismatched idempotencyKey
  await assertFails(
    vendorDb.collection("ftl_leads").doc(leadId).set({
      ...newLeadPayload("different_key"),
    })
  );

  // Reject pre-populated freight rate or non-pending status
  await assertFails(
    vendorDb.collection("ftl_leads").doc(leadId).set({
      ...newLeadPayload(leadId),
      sharedTotalAmount: 35000,
    })
  );
  await assertFails(
    vendorDb.collection("ftl_leads").doc(leadId).set({
      ...newLeadPayload(leadId),
      rateStatus: "RATE_APPROVED",
    })
  );

  // Valid lead succeeds
  await assertSucceeds(vendorDb.collection("ftl_leads").doc(leadId).set(newLeadPayload(leadId)));

  // Vendor filtered query succeeds; cross-vendor read/list denied
  await assertSucceeds(vendorDb.collection("ftl_leads").where("vendorUserId", "==", VENDOR_UID).get());
  await assertFails(vendorDb.collection("ftl_leads").get());
  await assertFails(otherDb.collection("ftl_leads").doc(leadId).get());
  await assertFails(otherDb.collection("ftl_leads").where("vendorUserId", "==", VENDOR_UID).get());

  // Supply Team can read all leads
  await assertSucceeds(supplyDb.collection("ftl_leads").get());
});

test("Internal rates & history are strictly invisible to vendors; fail-safe approval & sharing enforced", async () => {
  await seedRoles();
  const vendorDb = testEnv.authenticatedContext(VENDOR_UID).firestore();
  const supplyDb = testEnv.authenticatedContext(SUPPLY_UID).firestore();
  const opsDb = testEnv.authenticatedContext(OPS_UID).firestore();
  const ownerDb = ownerCtx().firestore();
  const leadId = "lead_rate_001";
  const rateId = "rev_1";
  const nowMinus1s = new Date(Date.now() - 1000);

  await assertSucceeds(vendorDb.collection("ftl_leads").doc(leadId).set(newLeadPayload(leadId)));

  // Vendor and Operations cannot create or read internal_rates or rate_history
  await assertFails(
    vendorDb.collection("ftl_leads").doc(leadId).collection("internal_rates").doc(rateId).set(
      internalRatePayload(leadId, 1, VENDOR_UID)
    )
  );
  await assertFails(
    opsDb.collection("ftl_leads").doc(leadId).collection("internal_rates").doc(rateId).set(
      internalRatePayload(leadId, 1, OPS_UID)
    )
  );

  // Reject inconsistent totalAmount (proposed + additional != total)
  await assertFails(
    supplyDb.collection("ftl_leads").doc(leadId).collection("internal_rates").doc(rateId).set({
      ...internalRatePayload(leadId, 1, SUPPLY_UID),
      totalAmount: 40000,
    })
  );

  // Supply Team creates Rev 1 draft
  const rateRef = supplyDb.collection("ftl_leads").doc(leadId).collection("internal_rates").doc(rateId);
  await assertSucceeds(rateRef.set(internalRatePayload(leadId, 1, SUPPLY_UID)));
  await assertSucceeds(
    supplyDb.collection("ftl_leads").doc(leadId).update({
      leadStatus: "RATE_ENTERED",
      rateStatus: "RATE_ENTERED",
      activeRevisionNumber: 1,
      updatedAt: nowMinus1s,
    })
  );

  // Vendor strictly denied read of internal_rates and rate_history
  await assertFails(vendorDb.collection("ftl_leads").doc(leadId).collection("internal_rates").doc(rateId).get());
  await assertFails(vendorDb.collection("ftl_leads").doc(leadId).collection("internal_rates").get());
  await assertFails(vendorDb.collection("ftl_leads").doc(leadId).collection("rate_history").get());

  // Supply Team CANNOT self-approve when ftl_config/rate_settings does not exist (fail-safe)
  await assertFails(
    rateRef.update({
      rateStatus: "RATE_APPROVED",
      approvedByUid: SUPPLY_UID,
      approvedByName: "Supply Lead",
      approvedAt: nowMinus1s,
      updatedAt: nowMinus1s,
    })
  );
  await assertFails(
    supplyDb.collection("ftl_leads").doc(leadId).update({
      rateStatus: "RATE_APPROVED",
      updatedAt: nowMinus1s,
    })
  );

  // Supply Team submits for approval
  await assertSucceeds(rateRef.update({ rateStatus: "PENDING_APPROVAL", updatedAt: nowMinus1s }));
  await assertSucceeds(
    supplyDb.collection("ftl_leads").doc(leadId).update({
      leadStatus: "PENDING_APPROVAL",
      rateStatus: "PENDING_APPROVAL",
      updatedAt: nowMinus1s,
    })
  );

  // Supply Team CANNOT share unapproved rate
  await assertFails(
    supplyDb.collection("ftl_leads").doc(leadId).update({
      leadStatus: "RATE_SHARED",
      rateStatus: "RATE_SHARED",
      sharedTotalAmount: 44500,
      updatedAt: nowMinus1s,
    })
  );

  // Set approvalRequired = true explicitly; Supply Team still cannot self-approve
  await assertSucceeds(
    ownerDb.collection("ftl_config").doc("rate_settings").set({
      approvalRequired: true,
      negotiationEnabled: true,
      updatedByUid: OWNER_UID,
      updatedByName: "Owner",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertFails(
    supplyDb.collection("ftl_leads").doc(leadId).update({
      rateStatus: "RATE_APPROVED",
      updatedAt: nowMinus1s,
    })
  );

  // Owner approves Rev 1
  await assertSucceeds(
    ownerDb.collection("ftl_leads").doc(leadId).collection("internal_rates").doc(rateId).update({
      rateStatus: "RATE_APPROVED",
      approvedByUid: OWNER_UID,
      approvedByName: "Owner",
      approvedAt: nowMinus1s,
      approvalRemarks: "Margin verified",
      updatedAt: nowMinus1s,
    })
  );
  await assertSucceeds(
    ownerDb.collection("ftl_leads").doc(leadId).update({
      leadStatus: "RATE_FINALISED",
      rateStatus: "RATE_APPROVED",
      updatedAt: nowMinus1s,
    })
  );

  // Supply Team shares approved Rev 1 (no internalNotes copied)
  await assertSucceeds(
    rateRef.update({
      rateStatus: "RATE_SHARED",
      sharedByUid: SUPPLY_UID,
      sharedByName: "Supply Lead",
      sharedAt: nowMinus1s,
      updatedAt: nowMinus1s,
    })
  );
  await assertSucceeds(
    supplyDb.collection("ftl_leads").doc(leadId).update({
      leadStatus: "RATE_SHARED",
      rateStatus: "RATE_SHARED",
      sharedRateId: rateId,
      sharedRevisionNumber: 1,
      sharedFreightRate: 42000,
      sharedAdditionalCharges: 2500,
      sharedTotalAmount: 44500,
      sharedVehicleType: "Container 32ft",
      sharedOrigin: "Gautam Buddha Nagar",
      sharedDestination: "Lucknow",
      sharedValidUntil: "2027-01-31",
      sharedRemarks: "Excludes detention after 12 hours",
      sharedByUid: SUPPLY_UID,
      sharedByName: "Supply Lead",
      sharedAt: nowMinus1s,
      vendorResponseStatus: "NONE",
      updatedAt: nowMinus1s,
    })
  );

  // Cannot delete internal rate revision
  await assertFails(ownerDb.collection("ftl_leads").doc(leadId).collection("internal_rates").doc(rateId).delete());

  // Vendor cannot tamper with sharedTotalAmount or rateStatus
  await assertFails(
    vendorDb.collection("ftl_leads").doc(leadId).update({
      sharedTotalAmount: 1000,
      updatedAt: nowMinus1s,
    })
  );
  // Vendor can Accept shared quote -> ORDER_CONFIRMED
  await assertSucceeds(
    vendorDb.collection("ftl_leads").doc(leadId).update({
      vendorResponseStatus: "ACCEPTED",
      vendorResponseNote: "Confirmed for loading",
      vendorRespondedAt: nowMinus1s,
      leadStatus: "ORDER_CONFIRMED",
      updatedAt: nowMinus1s,
    })
  );

  // Operations can advance confirmed fulfillment stage
  await assertSucceeds(
    opsDb.collection("ftl_leads").doc(leadId).update({
      leadStatus: "TRUCK_ASSIGNED",
      updatedAt: nowMinus1s,
    })
  );

  // Direct finalise allowed for Supply Team ONLY when approvalRequired == false
  await assertSucceeds(
    ownerDb.collection("ftl_config").doc("rate_settings").update({
      approvalRequired: false,
      updatedAt: nowMinus1s,
    })
  );
  const lead2 = "lead_direct_002";
  await assertSucceeds(vendorDb.collection("ftl_leads").doc(lead2).set(newLeadPayload(lead2)));
  const rate2 = supplyDb.collection("ftl_leads").doc(lead2).collection("internal_rates").doc("rev_1");
  await assertSucceeds(rate2.set(internalRatePayload(lead2, 1, SUPPLY_UID)));
  await assertSucceeds(
    rate2.update({
      rateStatus: "RATE_APPROVED",
      approvedByUid: SUPPLY_UID,
      approvedByName: "Supply Lead",
      approvedAt: nowMinus1s,
      updatedAt: nowMinus1s,
    })
  );
});

test("rate_history and audit_logs are append-only and vendor read-denied", async () => {
  await seedRoles();
  const vendorDb = testEnv.authenticatedContext(VENDOR_UID).firestore();
  const supplyDb = testEnv.authenticatedContext(SUPPLY_UID).firestore();
  const leadId = "lead_audit_001";
  const nowMinus1s = new Date(Date.now() - 1000);

  await assertSucceeds(vendorDb.collection("ftl_leads").doc(leadId).set(newLeadPayload(leadId)));

  // Vendor can append allowed audit_log for own lead creation
  const vendorAuditRef = vendorDb.collection("audit_logs").doc("log_vendor_1");
  await assertSucceeds(
    vendorAuditRef.set({
      actorUid: VENDOR_UID,
      actorName: "Vendor Alpha",
      actorRole: "CUSTOMER",
      action: "FTL_LEAD_CREATED",
      entityType: "FTL_LEAD",
      entityRef: "TB-FTL-500101",
      details: "Created FTL lead",
      createdAt: nowMinus1s,
    })
  );
  // Vendor cannot spoof staff audit action or read audit logs
  await assertFails(
    vendorDb.collection("audit_logs").doc("log_spoof").set({
      actorUid: VENDOR_UID,
      actorName: "Vendor Alpha",
      actorRole: "CUSTOMER",
      action: "RATE_APPROVED",
      entityType: "FTL_RATE",
      entityRef: "TB-FTL-500101",
      details: "Spoofed approval",
      createdAt: nowMinus1s,
    })
  );
  await assertFails(vendorDb.collection("audit_logs").get());
  await assertFails(vendorAuditRef.update({ details: "tampered" }));
  await assertFails(vendorAuditRef.delete());

  // Supply Team can append & read rate_history and audit_logs, never update/delete
  const histRef = supplyDb.collection("ftl_leads").doc(leadId).collection("rate_history").doc("evt_1");
  await assertSucceeds(
    histRef.set({
      leadId,
      action: "RATE_ENTERED",
      revisionNumber: 1,
      previousStatus: "RATE_PENDING",
      newStatus: "RATE_ENTERED",
      amountSnapshot: 44500,
      actorUid: SUPPLY_UID,
      actorName: "Supply Lead",
      actorRole: "SUPPLY_TEAM",
      remarks: "Initial manual quote",
      createdAt: nowMinus1s,
    })
  );
  await assertSucceeds(supplyDb.collection("audit_logs").get());
  await assertFails(histRef.update({ remarks: "rewritten" }));
  await assertFails(histRef.delete());
});

test("Mandatory schedule fields enforced on FTL lead creation", async () => {
  await seedRoles();
  const vendorDb = testEnv.authenticatedContext(VENDOR_UID).firestore();
  const leadId = "lead_missing_sched";
  const incomplete = newLeadPayload(leadId);
  delete incomplete.pickupDate;
  await assertFails(vendorDb.collection("ftl_leads").doc(leadId).set(incomplete));

  const missingDelivery = newLeadPayload("lead_missing_del");
  delete missingDelivery.deliveryTime;
  await assertFails(vendorDb.collection("ftl_leads").doc("lead_missing_del").set(missingDelivery));
});

test("Seller RBAC, Owner assignment/reassignment, and append-only assignment_history", async () => {
  await seedRoles();
  const vendorDb = testEnv.authenticatedContext(VENDOR_UID).firestore();
  const ownerDb = ownerCtx().firestore();
  const seller1Db = testEnv.authenticatedContext(SELLER_UID).firestore();
  const seller2Db = testEnv.authenticatedContext(OTHER_SELLER_UID).firestore();
  const leadId = "lead_seller_001";
  const nowMinus1s = new Date(Date.now() - 1000);

  await assertSucceeds(vendorDb.collection("ftl_leads").doc(leadId).set(newLeadPayload(leadId)));

  // Unassigned lead is invisible to both sellers
  await assertFails(seller1Db.collection("ftl_leads").doc(leadId).get());
  await assertFails(seller1Db.collection("ftl_leads").get());

  // Seller cannot self-assign lead
  await assertFails(
    seller1Db.collection("ftl_leads").doc(leadId).update({
      assignedSellerUid: SELLER_UID,
      assignedSellerName: "Rohit Sharma",
      assignedByUid: SELLER_UID,
      sellerResponseStatus: "PENDING",
      leadStatus: "SELLER_ASSIGNED",
      updatedAt: nowMinus1s,
    })
  );

  // Owner assigns lead to Seller 1 and writes immutable assignment_history
  await assertSucceeds(
    ownerDb.collection("ftl_leads").doc(leadId).update({
      assignedSellerUid: SELLER_UID,
      assignedSellerName: "Rohit Sharma",
      assignedSellerEmployeeId: "EMP-SL-101",
      assignedByUid: OWNER_UID,
      assignedByName: "Owner",
      assignedAt: nowMinus1s,
      assignmentReason: "North lane owner",
      sellerResponseStatus: "PENDING",
      leadStatus: "SELLER_ASSIGNED",
      updatedAt: nowMinus1s,
    })
  );
  const assignEvtRef = ownerDb.collection("ftl_leads").doc(leadId).collection("assignment_history").doc("evt_assign_1");
  await assertSucceeds(
    assignEvtRef.set({
      leadId,
      newSellerUid: SELLER_UID,
      newSellerName: "Rohit Sharma",
      newSellerEmployeeId: "EMP-SL-101",
      assignedByUid: OWNER_UID,
      assignedByName: "Owner",
      actionType: "ASSIGNED",
      reason: "North lane owner",
      assignedAt: nowMinus1s,
    })
  );

  // assignment_history is append-only (no update or delete)
  await assertFails(assignEvtRef.update({ reason: "tampered" }));
  await assertFails(assignEvtRef.delete());

  // Assigned Seller 1 can read lead, list own leads, and read assignment_history; Seller 2 DENIED
  await assertSucceeds(seller1Db.collection("ftl_leads").doc(leadId).get());
  await assertSucceeds(seller1Db.collection("ftl_leads").where("assignedSellerUid", "==", SELLER_UID).get());
  await assertSucceeds(seller1Db.collection("ftl_leads").doc(leadId).collection("assignment_history").get());
  await assertFails(seller2Db.collection("ftl_leads").doc(leadId).get());
  await assertFails(seller2Db.collection("ftl_leads").where("assignedSellerUid", "==", SELLER_UID).get());
  await assertFails(seller2Db.collection("ftl_leads").doc(leadId).collection("assignment_history").get());

  // Seller 1 CANNOT read internal_rates or rate_history or alter rate fields
  await assertFails(seller1Db.collection("ftl_leads").doc(leadId).collection("internal_rates").get());
  await assertFails(seller1Db.collection("ftl_leads").doc(leadId).collection("rate_history").get());
  await assertFails(
    seller1Db.collection("ftl_leads").doc(leadId).update({
      sharedTotalAmount: 1000,
      updatedAt: nowMinus1s,
    })
  );

  // Seller reject without mandatory reason fails
  await assertFails(
    seller1Db.collection("ftl_leads").doc(leadId).update({
      sellerResponseStatus: "REJECTED",
      sellerResponseNote: "",
      sellerRespondedAt: nowMinus1s,
      leadStatus: "SELLER_REJECTED",
      updatedAt: nowMinus1s,
    })
  );

  // Seller 1 accepts lead & writes allowed audit action
  await assertSucceeds(
    seller1Db.collection("ftl_leads").doc(leadId).update({
      sellerResponseStatus: "ACCEPTED",
      sellerResponseNote: "Confirmed with vendor",
      sellerRespondedAt: nowMinus1s,
      leadStatus: "SELLER_ACCEPTED",
      updatedAt: nowMinus1s,
    })
  );
  await assertSucceeds(
    seller1Db.collection("audit_logs").doc("log_seller_accept").set({
      actorUid: SELLER_UID,
      actorName: "Rohit Sharma",
      actorRole: "SELLER",
      action: "SELLER_ACCEPTED",
      entityType: "FTL_LEAD",
      entityRef: "TB-FTL-500101",
      details: "Seller accepted assigned lead",
      createdAt: nowMinus1s,
    })
  );

  // Owner reassigns lead to Seller 2; Seller 1 loses access and Seller 2 gains access
  await assertSucceeds(
    ownerDb.collection("ftl_leads").doc(leadId).update({
      assignedSellerUid: OTHER_SELLER_UID,
      assignedSellerName: "Neha Verma",
      assignedSellerEmployeeId: "EMP-SL-102",
      assignedByUid: OWNER_UID,
      assignedByName: "Owner",
      assignedAt: nowMinus1s,
      assignmentReason: "Capacity balancing",
      sellerResponseStatus: "PENDING",
      leadStatus: "SELLER_ASSIGNED",
      updatedAt: nowMinus1s,
    })
  );
  await assertSucceeds(
    ownerDb.collection("ftl_leads").doc(leadId).collection("assignment_history").doc("evt_reassign_2").set({
      leadId,
      previousSellerUid: SELLER_UID,
      previousSellerName: "Rohit Sharma",
      previousSellerEmployeeId: "EMP-SL-101",
      newSellerUid: OTHER_SELLER_UID,
      newSellerName: "Neha Verma",
      newSellerEmployeeId: "EMP-SL-102",
      assignedByUid: OWNER_UID,
      assignedByName: "Owner",
      actionType: "REASSIGNED",
      reason: "Capacity balancing",
      assignedAt: nowMinus1s,
    })
  );
  await assertFails(seller1Db.collection("ftl_leads").doc(leadId).get());
  await assertSucceeds(seller2Db.collection("ftl_leads").doc(leadId).get());
});



test("Security regressions: probe new lead id, no unapproved price, no skipped steps, no self-promotion", async () => {
  await seedRoles({ adminUid: "admin_reg_uid" });
  const vendorDb = testEnv.authenticatedContext(VENDOR_UID).firestore();
  const supplyDb = testEnv.authenticatedContext(SUPPLY_UID).firestore();
  const past = new Date(Date.now() - 1000);
  const id = "lead_regress_001";
  await assertSucceeds(vendorDb.collection("ftl_leads").doc(id).get());
  await assertSucceeds(vendorDb.collection("ftl_leads").doc(id).set(newLeadPayload(id)));
  await assertFails(supplyDb.collection("ftl_leads").doc(id).update({
    rateStatus: "PENDING_APPROVAL", leadStatus: "ORDER_CONFIRMED", sharedTotalAmount: 1, updatedAt: past,
  }));
  await assertFails(supplyDb.collection("ftl_leads").doc(id).update({ leadStatus: "ORDER_COMPLETED", updatedAt: past }));
  await assertFails(supplyDb.collection("roles").doc(SUPPLY_UID).update({ role: "OWNER", updatedAt: past }));
});

test("Dispatch: only staff price and assign, only the assigned driver moves the trip", async () => {
  await seedRoles();
  const c = testEnv.authenticatedContext(VENDOR_UID).firestore();
  const s = testEnv.authenticatedContext(SUPPLY_UID).firestore();
  const o = ownerCtx().firestore();
  const d = testEnv.authenticatedContext("driver_1").firestore();
  const x = testEnv.authenticatedContext("driver_2").firestore();
  const now = () => new Date(Date.now() - 1000);
  const id = VENDOR_UID + "_TB-1";
  const ref = (db) => db.collection("dispatch_requests").doc(id);
  const driver = { name: "Ravi", phone: "9000000000", vehicleNumber: "UP16AB1234" };

  await assertSucceeds(ref(c).set({ customerUid: VENDOR_UID, bookingRef: "TB-1", origin: "Noida", destination: "Agra",
    vehicleType: "32ft", pickupDate: "", contactPhone: "9000000001", status: "REQUESTED", price: 0, driverUid: "",
    driverName: "", driverPhone: "", vehicleNumber: "", createdAt: now(), updatedAt: now() }));
  await assertFails(ref(c).update({ status: "QUOTED", price: 1, updatedAt: now() }));
  await assertFails(ref(s).update({ status: "QUOTED", price: 5000, updatedAt: now() }));
  await assertSucceeds(ref(o).update({ status: "QUOTED", price: 5000, updatedAt: now() }));
  await assertSucceeds(ref(c).update({ status: "CONFIRMED", updatedAt: now() }));

  await assertSucceeds(d.collection("drivers").doc("driver_1").set({ ...driver, approved: false }));
  await assertFails(d.collection("drivers").doc("driver_1").update({ approved: true }));
  const assign = { status: "ASSIGNED", driverUid: "driver_1", driverName: driver.name, driverPhone: driver.phone,
    vehicleNumber: driver.vehicleNumber, updatedAt: now() };
  await assertFails(ref(o).update(assign));
  await assertSucceeds(o.collection("drivers").doc("driver_1").update({ approved: true }));
  await assertSucceeds(ref(o).update(assign));

  await assertFails(ref(x).get());
  await assertFails(ref(x).update({ status: "ACCEPTED", updatedAt: now() }));
  await assertFails(ref(d).update({ status: "DELIVERED", updatedAt: now() }));
  await assertSucceeds(ref(d).update({ status: "ACCEPTED", updatedAt: now() }));
});
