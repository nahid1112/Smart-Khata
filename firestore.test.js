const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_001";
const STAFF_UID = "staff_uid_002";
const OUTSIDER_UID = "outsider_uid_999";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validShopPayload(uid = ADMIN_UID, shopCode = "SHOP-1024") {
  const now = new Date(Date.now() - 2000);
  return {
    shopCode,
    shopName: "মা-বাবা জেনারেল স্টোর",
    ownerName: "হাজী আব্দুর রহমান",
    ownerPhone: "01711223344",
    shopAdminPin: "1234",
    staffJointPin: "1111",
    monthlyFee: 500,
    expiryEpochMillis: Date.now() + 30 * 86400000,
    suspended: false,
    developerPhone: "01800009999",
    developerBkash: "01800009999",
    developerNagad: "01800009999",
    ownerUid: uid,
    memberUids: [uid],
    createdAt: now,
    updatedAt: now,
  };
}

function validProductPayload(uid = ADMIN_UID, shopCode = "SHOP-1024") {
  const now = new Date(Date.now() - 2000);
  return {
    shopCode,
    name: "মিনিকেট চাল",
    unit: "কেজি",
    sellingPrice: 72.0,
    purchasePrice: 64.0,
    category: "মুদি",
    ownerUid: uid,
    memberUids: [uid],
    createdAt: now,
    updatedAt: now,
  };
}

function validHouseholdPayload(uid = ADMIN_UID, shopCode = "SHOP-1024") {
  const now = new Date(Date.now() - 2000);
  return {
    shopCode,
    customerNumber: 1230,
    name: "রফিকুল ইসলাম",
    phone: "01712345678",
    address: "উত্তরপাড়া",
    currentDue: 0.0,
    promisedDateMillis: 0,
    ownerUid: uid,
    memberUids: [uid],
    createdAt: now,
    updatedAt: now,
  };
}

function validTransactionPayload(uid = ADMIN_UID, shopCode = "SHOP-1024") {
  const now = new Date(Date.now() - 2000);
  return {
    shopCode,
    householdId: "hh_1230",
    customerNumber: 1230,
    customerName: "রফিকুল ইসলাম",
    customerPhone: "01712345678",
    txType: "CREDIT",
    items: [
      {
        productName: "মিনিকেট চাল",
        quantity: 2.5,
        unit: "কেজি",
        unitPrice: 72.0,
        lineTotal: 180.0,
      },
    ],
    subtotal: 180.0,
    discount: 0.0,
    previousDue: 0.0,
    grandTotal: 180.0,
    paidAmount: 0.0,
    promisedDateMillis: Date.now() + 7 * 86400000,
    note: "বাকি হিসাব",
    staffName: "কাউন্টার-১",
    ownerUid: uid,
    memberUids: [uid],
    createdAt: now,
    updatedAt: now,
  };
}

function validExpensePayload(uid = ADMIN_UID, shopCode = "SHOP-1024") {
  const now = new Date(Date.now() - 2000);
  return {
    shopCode,
    title: "দোকান চা-নাস্তা",
    amount: 120.0,
    staffName: "দোকান মালিক",
    note: "",
    ownerUid: uid,
    memberUids: [uid],
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user: cannot read or write shops or subcollections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("shops").get());
  await assertFails(
    unauthDb.collection("shops").doc("SHOP-1024").set(validShopPayload(ADMIN_UID))
  );
  await assertFails(
    unauthDb.collection("shops").doc("SHOP-1024").collection("products").get()
  );
});

test("Shop owner: creates shop, products, households, transactions, expenses and queries with memberUids", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const shopRef = adminDb.collection("shops").doc("SHOP-1024");

  await assertSucceeds(shopRef.set(validShopPayload(ADMIN_UID)));
  await assertSucceeds(
    shopRef.collection("products").doc("prod_1").set(validProductPayload(ADMIN_UID))
  );
  await assertSucceeds(
    shopRef.collection("households").doc("hh_1230").set(validHouseholdPayload(ADMIN_UID))
  );
  await assertSucceeds(
    shopRef.collection("transactions").doc("tx_1").set(validTransactionPayload(ADMIN_UID))
  );
  await assertSucceeds(
    shopRef.collection("expenses").doc("exp_1").set(validExpensePayload(ADMIN_UID))
  );

  // Scoped list queries succeed
  await assertSucceeds(
    adminDb.collection("shops").where("memberUids", "array-contains", ADMIN_UID).get()
  );
  await assertSucceeds(
    shopRef.collection("products").where("memberUids", "array-contains", ADMIN_UID).get()
  );
  await assertSucceeds(
    shopRef.collection("households").where("memberUids", "array-contains", ADMIN_UID).get()
  );
  await assertSucceeds(
    shopRef.collection("transactions").where("memberUids", "array-contains", ADMIN_UID).get()
  );
  await assertSucceeds(
    shopRef.collection("expenses").where("memberUids", "array-contains", ADMIN_UID).get()
  );

  // Unfiltered list queries fail
  await assertFails(adminDb.collection("shops").get());
  await assertFails(shopRef.collection("products").get());
});

test("Partial updates and immutable field guards", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const shopRef = adminDb.collection("shops").doc("SHOP-1024");
  await assertSucceeds(shopRef.set(validShopPayload(ADMIN_UID)));

  // Extend / suspend shop succeeds
  await assertSucceeds(
    shopRef.update({
      suspended: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    shopRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp fails
  await assertFails(
    shopRef.update({
      suspended: false,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Ghost field fails (Shadow Update test)
  await assertFails(
    shopRef.update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Staff device joins shop with valid PIN; wrong PIN or outsider read is denied", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await assertSucceeds(
    adminDb.collection("shops").doc("SHOP-1024").set(validShopPayload(ADMIN_UID))
  );

  // Outsider cannot read shop before joining
  await assertFails(outsiderDb.collection("shops").doc("SHOP-1024").get());

  // Wrong PIN join attempt fails
  await assertFails(
    staffDb.collection("shops").doc("SHOP-1024").update({
      memberUids: [ADMIN_UID, STAFF_UID],
      lastJoinPinAttempt: "0000",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Correct Staff PIN join succeeds
  await assertSucceeds(
    staffDb.collection("shops").doc("SHOP-1024").update({
      memberUids: [ADMIN_UID, STAFF_UID],
      lastJoinPinAttempt: "1111",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Now staff can read the shop and create a transaction, while outsider still cannot
  await assertSucceeds(staffDb.collection("shops").doc("SHOP-1024").get());
  const txPayload = validTransactionPayload(STAFF_UID);
  txPayload.memberUids = [ADMIN_UID, STAFF_UID];
  await assertSucceeds(
    staffDb.collection("shops").doc("SHOP-1024").collection("transactions").doc("tx_staff_1").set(txPayload)
  );
  await assertFails(outsiderDb.collection("shops").doc("SHOP-1024").get());
});
