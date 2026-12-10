const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_1";
const BOB_UID = "bob_stranger_2";
const STAFF_UID = "carol_staff_3";
const ADMIN_EMAIL = "yusufmasoud522@gmail.com";
const BIZ_ID = "biz_alice_shop";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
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

async function seedBusiness() {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastTime(5000);
  await assertSucceeds(
    aliceDb.collection("businesses").doc(BIZ_ID).set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID, STAFF_UID],
      name: "Wanjiku Mini Mart",
      category: "Retail & Kiosk",
      country: "KE",
      currency: "KES",
      taxRatePercent: 16.0,
      taxInclusive: true,
      inventoryEnabled: true,
      paymentMethods: ["CASH", "MPESA", "CREDIT"],
      branches: ["Main Branch"],
      subscriptionPlan: "STARTER",
      subscriptionStatus: "ACTIVE",
      onboardingCompleted: true,
      aiQueriesUsedMonth: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
}

test("Unauthenticated users cannot read or write any business or profile data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("businesses").get());
  await assertFails(unauthDb.collection("user_profiles").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("marketplace_listings").doc("list_1").set({
      supplierBusinessId: BIZ_ID,
      ownerId: ALICE_UID,
      supplierName: "Test",
      productName: "Maize Flour",
      category: "Grains",
      unit: "Bale",
      wholesalePrice: 2100,
      currency: "KES",
      minOrderQty: 5,
      county: "Nairobi",
      verified: false,
      rating: 4.5,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("User profile enforces strict UID ownership and prevents future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(5000);

  await assertSucceeds(
    aliceDb.collection("user_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Wanjiku",
      email: "alice@example.com",
      country: "KE",
      language: "en",
      consentAccepted: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Future timestamp rejected
  await assertFails(
    bobDb.collection("user_profiles").doc(BOB_UID).set({
      userId: BOB_UID,
      fullName: "Bob",
      email: "bob@example.com",
      country: "KE",
      language: "en",
      consentAccepted: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: ts,
    })
  );

  // Cross-user profile read/write rejected
  await assertFails(bobDb.collection("user_profiles").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("user_profiles").doc(ALICE_UID).update({
      fullName: "Hijacked",
      updatedAt: pastTime(),
    })
  );
});

test("Multi-tenant business isolation: owner/member allowed, stranger denied", async () => {
  await seedBusiness();

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Filtered query matching Kotlin repository succeeds for member
  await assertSucceeds(
    aliceDb.collection("businesses").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    staffDb.collection("businesses").where("memberUids", "array-contains", STAFF_UID).get()
  );

  // Unfiltered business list fails
  await assertFails(aliceDb.collection("businesses").get());
  // Stranger cannot get or query Alice's business
  await assertFails(bobDb.collection("businesses").doc(BIZ_ID).get());
  await assertFails(
    bobDb.collection("businesses").where("memberUids", "array-contains", ALICE_UID).get()
  );
});

test("Products, POS sales, immutable stock movements, and terminal refund locking", async () => {
  await seedBusiness();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(3000);

  // Create product (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("businesses").doc(BIZ_ID).collection("products").doc("prod_1").set({
      businessId: BIZ_ID,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID, STAFF_UID],
      name: "Pembe Maize Flour 2kg",
      sku: "PMF-2KG",
      category: "Food & Grains",
      unit: "Pkt",
      buyingPrice: 145.0,
      sellingPrice: 180.0,
      quantity: 50.0,
      minStock: 10.0,
      reorderQty: 30.0,
      archived: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject ghost `id` field
  await assertFails(
    aliceDb.collection("businesses").doc(BIZ_ID).collection("products").doc("prod_bad").set({
      id: "prod_bad",
      businessId: BIZ_ID,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Bad",
      sku: "BAD",
      category: "Test",
      unit: "Pcs",
      buyingPrice: 10,
      sellingPrice: 20,
      quantity: 5,
      minStock: 1,
      reorderQty: 5,
      archived: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Query products with memberUids filter succeeds
  await assertSucceeds(
    aliceDb
      .collection("businesses")
      .doc(BIZ_ID)
      .collection("products")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );

  // Stranger cannot query products
  await assertFails(
    bobDb
      .collection("businesses")
      .doc(BIZ_ID)
      .collection("products")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );

  // Immutable stock movement: create allowed, update/delete denied
  await assertSucceeds(
    aliceDb.collection("businesses").doc(BIZ_ID).collection("stock_movements").doc("mov_1").set({
      businessId: BIZ_ID,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID, STAFF_UID],
      productId: "prod_1",
      productName: "Pembe Maize Flour 2kg",
      movementType: "OPENING_STOCK",
      quantityDelta: 50.0,
      previousQty: 0.0,
      newQty: 50.0,
      reason: "Initial inventory setup",
      actorUid: ALICE_UID,
      actorName: "Alice",
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("businesses").doc(BIZ_ID).collection("stock_movements").doc("mov_1").update({
      quantityDelta: 100.0,
    })
  );

  // Sale create & terminal state refund lock
  await assertSucceeds(
    aliceDb.collection("businesses").doc(BIZ_ID).collection("sales").doc("sale_1").set({
      businessId: BIZ_ID,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID, STAFF_UID],
      clientTxnId: "client_uuid_1",
      receiptNumber: "RCP-1001",
      itemsSummary: "2x Pembe Maize Flour 2kg",
      itemCount: 2,
      subtotal: 360.0,
      discountAmount: 0.0,
      taxAmount: 49.66,
      totalAmount: 360.0,
      cogsTotal: 290.0,
      amountPaid: 360.0,
      balanceDue: 0.0,
      paymentMethod: "MPESA",
      paymentReference: "SJK9A821P",
      cashierUid: ALICE_UID,
      cashierName: "Alice",
      status: "COMPLETED",
      syncStatus: "SYNCED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Refund transition succeeds
  await assertSucceeds(
    aliceDb.collection("businesses").doc(BIZ_ID).collection("sales").doc("sale_1").update({
      status: "REFUNDED",
      updatedAt: pastTime(500),
    })
  );

  // Subsequent update on REFUNDED sale fails
  await assertFails(
    aliceDb.collection("businesses").doc(BIZ_ID).collection("sales").doc("sale_1").update({
      status: "COMPLETED",
      updatedAt: pastTime(100),
    })
  );
});

test("Subscription orders prevent self-verification and enforce verified admin email", async () => {
  await seedBusiness();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  const realAdminDb = testEnv
    .authenticatedContext("real_admin_uid", { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const ts = pastTime(3000);

  // Client cannot self-create VERIFIED subscription order
  await assertFails(
    aliceDb.collection("businesses").doc(BIZ_ID).collection("subscription_orders").doc("ord_bad").set({
      businessId: BIZ_ID,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID, STAFF_UID],
      planId: "BUSINESS",
      billingCycle: "MONTHLY",
      amount: 499.0,
      currency: "KES",
      mpesaPhone: "254712345678",
      status: "VERIFIED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Client creates PENDING_DARAJA_CALLBACK order
  await assertSucceeds(
    aliceDb.collection("businesses").doc(BIZ_ID).collection("subscription_orders").doc("ord_1").set({
      businessId: BIZ_ID,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID, STAFF_UID],
      planId: "BUSINESS",
      billingCycle: "MONTHLY",
      amount: 499.0,
      currency: "KES",
      mpesaPhone: "254712345678",
      status: "PENDING_DARAJA_CALLBACK",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Spoofed admin (email_verified: false) cannot verify
  await assertFails(
    spoofedAdminDb
      .collection("businesses")
      .doc(BIZ_ID)
      .collection("subscription_orders")
      .doc("ord_1")
      .update({
        status: "VERIFIED",
        mpesaReceipt: "FAKE",
        updatedAt: pastTime(500),
      })
  );

  // Verified admin can reconcile order
  await assertSucceeds(
    realAdminDb
      .collection("businesses")
      .doc(BIZ_ID)
      .collection("subscription_orders")
      .doc("ord_1")
      .update({
        status: "VERIFIED",
        mpesaReceipt: "QKL823491Z",
        updatedAt: pastTime(500),
      })
  );

  // Client cannot directly escalate their own business subscriptionPlan
  await assertFails(
    aliceDb.collection("businesses").doc(BIZ_ID).update({
      subscriptionPlan: "GROWTH",
      updatedAt: pastTime(500),
    })
  );
});
