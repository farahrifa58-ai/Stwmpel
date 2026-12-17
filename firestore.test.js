const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_farah";
const ADMIN_TOKEN = {
  email: "farahrifa58@gmail.com",
  email_verified: true,
};
const SPOOF_ADMIN_TOKEN = {
  email: "farahrifa58@gmail.com",
  email_verified: false,
};
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const ALICE_WA = "6281234567890";
const BOB_WA = "6289876543210";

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

test("Unauthenticated user: cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("customers").get());
  await assertFails(unauthDb.collection("stamp_requests").get());
  await assertFails(unauthDb.collection("stamp_logs").get());
  await assertFails(
    unauthDb.collection("stamp_requests").doc("req_1").set({
      customer_whatsapp: ALICE_WA,
      customer_name: "Alice",
      request_type: "new_register",
      status: "pending",
      user_id: ALICE_UID,
      created_at: new Date(Date.now() - 1000),
    })
  );
});

test("Email spoofing test: unverified admin email is rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", SPOOF_ADMIN_TOKEN).firestore();
  await assertFails(spoofDb.collection("customers").get());
  await assertFails(
    spoofDb.collection("customers").doc(ALICE_WA).set({
      name: "Alice",
      whatsapp: ALICE_WA,
      current_stamps: 1,
      total_lifetime_stamps: 1,
      redeemed_rewards: 0,
      user_id: ALICE_UID,
      last_stamp_at: new Date(Date.now() - 1000),
      created_at: new Date(Date.now() - 1000),
    })
  );
});

test("Customer registration and seller approval lifecycle succeeds with exact Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, ADMIN_TOKEN).firestore();
  const t1 = new Date(Date.now() - 5000);
  const t2 = new Date(Date.now() - 2000);

  // 1. Alice submits new_register request (no reviewed_at, no @DocumentId id)
  await assertSucceeds(
    aliceDb.collection("stamp_requests").doc("req_new_1").set({
      customer_whatsapp: ALICE_WA,
      customer_name: "Alice",
      request_type: "new_register",
      status: "pending",
      user_id: ALICE_UID,
      created_at: t1,
    })
  );

  // Alice cannot self-approve or write directly to customers or stamp_logs
  await assertFails(
    aliceDb.collection("stamp_requests").doc("req_new_1").update({
      status: "approved",
      reviewed_at: t2,
    })
  );
  await assertFails(
    aliceDb.collection("customers").doc(ALICE_WA).set({
      name: "Alice",
      whatsapp: ALICE_WA,
      current_stamps: 10,
      total_lifetime_stamps: 10,
      redeemed_rewards: 0,
      user_id: ALICE_UID,
      last_stamp_at: t1,
      created_at: t1,
    })
  );

  // 2. Admin approves request, creates customer doc, and writes stamp_log
  await assertSucceeds(
    adminDb.collection("customers").doc(ALICE_WA).set({
      name: "Alice",
      whatsapp: ALICE_WA,
      current_stamps: 1,
      total_lifetime_stamps: 1,
      redeemed_rewards: 0,
      user_id: ALICE_UID,
      last_stamp_at: t2,
      created_at: t2,
    })
  );
  await assertSucceeds(
    adminDb.collection("stamp_requests").doc("req_new_1").update({
      status: "approved",
      reviewed_at: t2,
    })
  );
  await assertSucceeds(
    adminDb.collection("stamp_logs").doc("log_1").set({
      customer_whatsapp: ALICE_WA,
      customer_name: "Alice",
      action: "new_register_stamp",
      stamp_before: 0,
      stamp_after: 1,
      user_id: ALICE_UID,
      created_at: t2,
    })
  );

  // Terminal state lock: even admin cannot re-review an already approved request
  await assertFails(
    adminDb.collection("stamp_requests").doc("req_new_1").update({
      status: "rejected",
      reviewed_at: new Date(Date.now() - 1000),
    })
  );

  // 3. Alice can now submit add_stamp for her own registered WA number
  await assertSucceeds(
    aliceDb.collection("stamp_requests").doc("req_add_1").set({
      customer_whatsapp: ALICE_WA,
      customer_name: "Alice",
      request_type: "add_stamp",
      status: "pending",
      user_id: ALICE_UID,
      created_at: new Date(Date.now() - 1000),
    })
  );

  // 4. Admin updates stamp count to 10 and then claims reward -> reset to 0
  await assertSucceeds(
    adminDb.collection("customers").doc(ALICE_WA).update({
      name: "Alice",
      current_stamps: 10,
      total_lifetime_stamps: 10,
      last_stamp_at: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    adminDb.collection("customers").doc(ALICE_WA).update({
      current_stamps: 0,
      redeemed_rewards: 1,
      last_stamp_at: new Date(Date.now() - 200),
    })
  );
});

test("Cross-user isolation & client query alignment", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = new Date(Date.now() - 5000);
    await db.collection("customers").doc(BOB_WA).set({
      name: "Bob",
      whatsapp: BOB_WA,
      current_stamps: 4,
      total_lifetime_stamps: 4,
      redeemed_rewards: 0,
      user_id: BOB_UID,
      last_stamp_at: now,
      created_at: now,
    });
    await db.collection("stamp_requests").doc("bob_req").set({
      customer_whatsapp: BOB_WA,
      customer_name: "Bob",
      request_type: "add_stamp",
      status: "pending",
      user_id: BOB_UID,
      created_at: now,
    });
    await db.collection("stamp_logs").doc("bob_log").set({
      customer_whatsapp: BOB_WA,
      customer_name: "Bob",
      action: "add_stamp",
      stamp_before: 3,
      stamp_after: 4,
      user_id: BOB_UID,
      created_at: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, ADMIN_TOKEN).firestore();

  // Alice cannot read Bob's docs or run unfiltered list queries
  await assertFails(aliceDb.collection("customers").doc(BOB_WA).get());
  await assertFails(aliceDb.collection("customers").get());
  await assertFails(aliceDb.collection("stamp_requests").get());
  await assertFails(aliceDb.collection("stamp_logs").get());

  // Alice's scoped Kotlin queries succeed (even with 0 matching docs)
  await assertSucceeds(aliceDb.collection("customers").where("user_id", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("stamp_requests").where("user_id", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("stamp_logs").where("user_id", "==", ALICE_UID).get());

  // Alice cannot submit add_stamp for Bob's WA number
  await assertFails(
    aliceDb.collection("stamp_requests").doc("hijack_req").set({
      customer_whatsapp: BOB_WA,
      customer_name: "Alice",
      request_type: "add_stamp",
      status: "pending",
      user_id: ALICE_UID,
      created_at: new Date(Date.now() - 1000),
    })
  );

  // Admin queries succeed
  await assertSucceeds(adminDb.collection("customers").get());
  await assertSucceeds(adminDb.collection("stamp_requests").where("status", "==", "pending").get());
  await assertSucceeds(adminDb.collection("stamp_logs").get());
});

test("Shadow update, ghost field, and future timestamp attacks fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, ADMIN_TOKEN).firestore();

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("stamp_requests").doc("future_req").set({
      customer_whatsapp: ALICE_WA,
      customer_name: "Alice",
      request_type: "new_register",
      status: "pending",
      user_id: ALICE_UID,
      created_at: new Date(Date.now() + 60000),
    })
  );

  // Ghost field rejected
  await assertFails(
    adminDb.collection("customers").doc(ALICE_WA).set({
      name: "Alice",
      whatsapp: ALICE_WA,
      current_stamps: 1,
      total_lifetime_stamps: 1,
      redeemed_rewards: 0,
      user_id: ALICE_UID,
      last_stamp_at: new Date(Date.now() - 1000),
      created_at: new Date(Date.now() - 1000),
      isVerified: true,
    })
  );

  // Out-of-bounds stamp count (> 10) rejected
  await assertFails(
    adminDb.collection("customers").doc(ALICE_WA).set({
      name: "Alice",
      whatsapp: ALICE_WA,
      current_stamps: 11,
      total_lifetime_stamps: 11,
      redeemed_rewards: 0,
      user_id: ALICE_UID,
      last_stamp_at: new Date(Date.now() - 1000),
      created_at: new Date(Date.now() - 1000),
    })
  );
});
