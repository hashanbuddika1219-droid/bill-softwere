const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_alice";
const STAFF_UID = "staff_bob";
const OTHER_UID = "outsider_eve";
const ADMIN_EMAIL = "hashanbuddika1219@gmail.com";
const SHOP_ID = "shop_alpha_1";
const OTHER_SHOP_ID = "shop_beta_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast(ms = 2000) {
  return new Date(Date.now() - ms);
}

function validShopPayload(ownerId = OWNER_UID, members = [OWNER_UID]) {
  const ts = nowPast(5000);
  return {
    ownerId,
    memberUids: members,
    name: "Alpha Mart",
    businessType: "SUPERMARKET",
    address: "123 Galle Rd, Colombo",
    phone: "+94771234567",
    currency: "LKR",
    taxRate: 0,
    receiptHeader: "Welcome to Alpha Mart",
    receiptFooter: "Thank you! Come again.",
    paperWidthMm: 58,
    autoPrint: false,
    printerType: "NONE",
    printerName: "",
    printerAddress: "",
    printerPort: 9100,
    subscriptionStatus: "TRIAL",
    subscriptionPlan: "PRO",
    trialEndsAt: new Date(Date.now() + 14 * 86400000),
    staffCount: 1,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validProductPayload(shopId = SHOP_ID, ownerId = OWNER_UID, members = [OWNER_UID]) {
  const ts = nowPast(3000);
  return {
    shopId,
    ownerId,
    memberUids: members,
    name: "Munchee Cream Cracker 400g",
    barcode: "4792024001012",
    sku: "MCC-400",
    category: "Grocery",
    brand: "Munchee",
    purchasePrice: 280,
    sellingPrice: 340,
    wholesalePrice: 310,
    stockQty: 50,
    minStock: 10,
    maxStock: 200,
    unit: "pcs",
    soldCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

async function seedShop(shopId = SHOP_ID, ownerId = OWNER_UID, members = [OWNER_UID, STAFF_UID]) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("shops").doc(shopId).set(validShopPayload(ownerId, members));
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any shop data", async () => {
  await seedShop();
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("shops").doc(SHOP_ID).get());
  await assertFails(db.collection("shops").get());
  await assertFails(db.collection("shops").doc(SHOP_ID).collection("products").get());
  await assertFails(db.collection("users").doc(OWNER_UID).get());
});

test("User profile create, update, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const eveDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = nowPast(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      email: "alice@shop.lk",
      displayName: "Alice",
      language: "en",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(OWNER_UID).update({
      language: "si",
      activeShopId: SHOP_ID,
      updatedAt: nowPast(1000),
    })
  );

  await assertFails(eveDb.collection("users").doc(OWNER_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(OWNER_UID).update({
      createdAt: nowPast(500),
      updatedAt: nowPast(500),
    })
  );
  // Shadow field rejected
  await assertFails(
    aliceDb.collection("users").doc(OWNER_UID).update({
      isSuperAdmin: true,
      updatedAt: nowPast(500),
    })
  );
});

test("Shop creation enforces TRIAL status for owners and blocks self-upgrade", async () => {
  const aliceDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  await assertSucceeds(aliceDb.collection("shops").doc(SHOP_ID).set(validShopPayload()));

  // Owner cannot self-upgrade subscriptionStatus
  await assertFails(
    aliceDb.collection("shops").doc(SHOP_ID).update({
      subscriptionStatus: "ACTIVE",
      updatedAt: nowPast(500),
    })
  );

  // Owner cannot forge ACTIVE on create
  const activePayload = validShopPayload();
  activePayload.subscriptionStatus = "ACTIVE";
  await assertFails(aliceDb.collection("shops").doc("shop_cheat").set(activePayload));

  // Unverified admin email spoof rejected
  const spoofDb = testEnv
    .authenticatedContext("spoofer", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  await assertFails(
    spoofDb.collection("shops").doc(SHOP_ID).update({
      subscriptionStatus: "ACTIVE",
      updatedAt: nowPast(500),
    })
  );

  // Verified super admin can update subscription
  const adminDb = testEnv
    .authenticatedContext("admin_uid", { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  await assertSucceeds(
    adminDb.collection("shops").doc(SHOP_ID).update({
      subscriptionStatus: "ACTIVE",
      subscriptionPlan: "ENTERPRISE",
      updatedAt: nowPast(500),
    })
  );
});

test("Multi-tenant isolation: shop A cannot read or write shop B products or invoices", async () => {
  await seedShop(SHOP_ID, OWNER_UID, [OWNER_UID, STAFF_UID]);
  await seedShop(OTHER_SHOP_ID, OTHER_UID, [OTHER_UID]);

  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const eveDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  // Owner creates product in own shop
  await assertSucceeds(
    ownerDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_1")
      .set(validProductPayload(SHOP_ID, OWNER_UID, [OWNER_UID, STAFF_UID]))
  );

  // Query aligned with rules succeeds for member
  await assertSucceeds(
    staffDb.collection("shops").doc(SHOP_ID).collection("products")
      .where("shopId", "==", SHOP_ID)
      .where("memberUids", "array-contains", STAFF_UID)
      .get()
  );

  // Unfiltered query rejected
  await assertFails(
    staffDb.collection("shops").doc(SHOP_ID).collection("products").get()
  );

  // Outsider denied read, list, create, update, delete
  await assertFails(eveDb.collection("shops").doc(SHOP_ID).get());
  await assertFails(
    eveDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_1").get()
  );
  await assertFails(
    eveDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_x")
      .set(validProductPayload(SHOP_ID, OTHER_UID, [OTHER_UID]))
  );
  await assertFails(
    eveDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_1")
      .update({ sellingPrice: 1, updatedAt: nowPast(500) })
  );
  await assertFails(
    eveDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_1").delete()
  );
});

test("Invoice terminal state locking and audit log immutability", async () => {
  await seedShop(SHOP_ID, OWNER_UID, [OWNER_UID, STAFF_UID]);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const ts = nowPast(3000);

  await assertSucceeds(
    ownerDb.collection("shops").doc(SHOP_ID).collection("invoices").doc("inv_1").set({
      shopId: SHOP_ID,
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID, STAFF_UID],
      invoiceNumber: "INV-0001",
      status: "COMPLETED",
      cashierName: "Alice",
      items: [{ productId: "prod_1", name: "Tea", qty: 2, unitPrice: 100, discount: 0, total: 200 }],
      subtotal: 200,
      itemDiscountTotal: 0,
      billDiscount: 0,
      taxAmount: 0,
      grandTotal: 200,
      totalCost: 140,
      profit: 60,
      paymentMethod: "CASH",
      cashPaid: 500,
      cardPaid: 0,
      bankPaid: 0,
      paidAmount: 200,
      creditAmount: 0,
      changeAmount: 300,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Return allowed once
  await assertSucceeds(
    ownerDb.collection("shops").doc(SHOP_ID).collection("invoices").doc("inv_1").update({
      status: "RETURNED",
      notes: "Customer returned",
      updatedAt: nowPast(500),
    })
  );

  // Further mutation blocked after terminal status
  await assertFails(
    ownerDb.collection("shops").doc(SHOP_ID).collection("invoices").doc("inv_1").update({
      status: "COMPLETED",
      updatedAt: nowPast(200),
    })
  );

  // Delete always denied
  await assertFails(
    ownerDb.collection("shops").doc(SHOP_ID).collection("invoices").doc("inv_1").delete()
  );

  // Audit log append-only
  await assertSucceeds(
    ownerDb.collection("shops").doc(SHOP_ID).collection("auditLogs").doc("log_1").set({
      shopId: SHOP_ID,
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID, STAFF_UID],
      actorUid: OWNER_UID,
      actorName: "Alice",
      action: "SALE_COMPLETED",
      details: "INV-0001 LKR 200",
      createdAt: ts,
    })
  );
  await assertFails(
    ownerDb.collection("shops").doc(SHOP_ID).collection("auditLogs").doc("log_1").update({
      details: "Tampered",
    })
  );
  await assertFails(
    ownerDb.collection("shops").doc(SHOP_ID).collection("auditLogs").doc("log_1").delete()
  );
});

test("Rejects @DocumentId field leak and future timestamps", async () => {
  await seedShop(SHOP_ID, OWNER_UID, [OWNER_UID]);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();

  const withId = validProductPayload();
  withId.id = "prod_bad";
  await assertFails(
    ownerDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_bad").set(withId)
  );

  const futureTs = validProductPayload();
  futureTs.createdAt = new Date(Date.now() + 120000);
  futureTs.updatedAt = new Date(Date.now() + 120000);
  await assertFails(
    ownerDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_future").set(futureTs)
  );
});

test("Allows bill counter increment, USB printer type, and PARTIAL_RETURN status", async () => {
  await seedShop(SHOP_ID, OWNER_UID, [OWNER_UID, STAFF_UID]);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = nowPast(3000);

  // Staff member can increment lastBillNumber during POS checkout
  await assertSucceeds(
    staffDb.collection("shops").doc(SHOP_ID).update({
      lastBillNumber: 1,
      updatedAt: nowPast(1000),
    })
  );
  // Staff member cannot modify shop name alongside lastBillNumber
  await assertFails(
    staffDb.collection("shops").doc(SHOP_ID).update({
      lastBillNumber: 2,
      name: "Hacked Name",
      updatedAt: nowPast(500),
    })
  );
  // Outsider cannot increment lastBillNumber
  await assertFails(
    outsiderDb.collection("shops").doc(SHOP_ID).update({
      lastBillNumber: 3,
      updatedAt: nowPast(500),
    })
  );
  // Owner can configure USB thermal printer
  await assertSucceeds(
    ownerDb.collection("shops").doc(SHOP_ID).update({
      printerType: "USB",
      updatedAt: nowPast(500),
    })
  );
  // Invoice supports PARTIAL_RETURN before terminal RETURNED state
  const invRef = ownerDb.collection("shops").doc(SHOP_ID).collection("invoices").doc("inv_partial");
  await assertSucceeds(
    invRef.set({
      shopId: SHOP_ID,
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID, STAFF_UID],
      invoiceNumber: "INV-0002",
      status: "COMPLETED",
      cashierName: "Alice",
      items: [{ productId: "prod_1", name: "Sugar", qty: 2, unitPrice: 200, discount: 0, total: 400 }],
      subtotal: 400,
      itemDiscountTotal: 0,
      billDiscount: 0,
      taxAmount: 0,
      grandTotal: 400,
      totalCost: 300,
      profit: 100,
      paymentMethod: "CASH",
      cashPaid: 400,
      cardPaid: 0,
      bankPaid: 0,
      paidAmount: 400,
      creditAmount: 0,
      changeAmount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    invRef.update({
      status: "PARTIAL_RETURN",
      notes: "Partial return: Sugar ×1",
      updatedAt: nowPast(400),
    })
  );
});

