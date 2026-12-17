const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_jimma_01";
const OTHER_UID = "other_user_02";
const ADMIN_UID = "platform_admin_03";
const ADMIN_EMAIL = "ella.tf18@gmail.com";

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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user cannot read or write businesses, menus, or profiles", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("businesses").get());
  await assertFails(unauth.collection("public_menus").doc("jimma-buna").get());
  await assertFails(
    unauth.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Anon",
      role: "BUSINESS_OWNER",
      preferredLanguage: "en",
      lowBandwidthMode: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile prevents privilege escalation to PLATFORM_ADMIN and rejects spoofed admin email", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "owner@amal.et",
    email_verified: true,
  }).firestore();

  // Cannot self-assign PLATFORM_ADMIN
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Abebe",
      role: "PLATFORM_ADMIN",
      preferredLanguage: "en",
      lowBandwidthMode: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Valid BUSINESS_OWNER creation succeeds
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Abebe",
      email: "owner@amal.et",
      role: "BUSINESS_OWNER",
      preferredLanguage: "am",
      lowBandwidthMode: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Spoofed admin email with email_verified: false cannot list businesses
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofDb.collection("businesses").get());
});

test("Multi-tenant isolation: owner can manage own business, categories, products, and public menu; cross-user access fails", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = pastDate(10000);

  // Owner cannot create a business starting on PREMIUM_PLUS directly
  await assertFails(
    ownerDb.collection("businesses").doc("biz_1").set({
      ownerId: OWNER_UID,
      name: "Kaffa Buna House",
      slug: "kaffa-buna",
      businessType: "CAFE",
      city: "Jimma, Oromia",
      planTier: "PREMIUM_PLUS",
      approvalStatus: "APPROVED",
      menuPublished: false,
      qrVersion: 1,
      menuViewsCount: 0,
      qrScansCount: 0,
      branchCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid STANDARD business creation succeeds
  await assertSucceeds(
    ownerDb.collection("businesses").doc("biz_1").set({
      ownerId: OWNER_UID,
      name: "Kaffa Buna House",
      slug: "kaffa-buna",
      businessType: "CAFE",
      description: "Specialty Jimma coffee house",
      city: "Jimma, Oromia",
      address: "Merkato Rd",
      phone: "+251911000000",
      paymentMethods: ["Telebirr", "CBE Birr"],
      planTier: "STANDARD",
      approvalStatus: "APPROVED",
      menuPublished: true,
      qrVersion: 1,
      menuViewsCount: 0,
      qrScansCount: 0,
      primaryBrandColor: "#0F3D2E",
      branchCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered owner query succeeds; unfiltered query fails
  await assertSucceeds(ownerDb.collection("businesses").where("ownerId", "==", OWNER_UID).get());
  await assertFails(ownerDb.collection("businesses").get());

  // Cross-user read & write fail
  await assertFails(otherDb.collection("businesses").doc("biz_1").get());
  await assertFails(otherDb.collection("businesses").doc("biz_1").update({ name: "Hijacked", updatedAt: pastDate() }));

  // Owner cannot inject @DocumentId "id" or self-upgrade planTier on update
  await assertFails(
    ownerDb.collection("businesses").doc("biz_1").update({
      planTier: "PREMIUM",
      updatedAt: pastDate(),
    })
  );

  // Category & Product subcollections enforce ownerId & parent ownership
  await assertSucceeds(
    ownerDb.collection("businesses").doc("biz_1").collection("categories").doc("cat_1").set({
      ownerId: OWNER_UID,
      businessId: "biz_1",
      name: "Traditional Coffee",
      sortOrder: 0,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ownerDb.collection("businesses").doc("biz_1").collection("products").doc("prod_1").set({
      ownerId: OWNER_UID,
      businessId: "biz_1",
      categoryId: "cat_1",
      name: "Jebena Buna",
      description: "Freshly roasted Jimma Arabica",
      priceEtb: 45.0,
      available: true,
      sortOrder: 0,
      imageKey: "coffee",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered subcollection query succeeds; other user fails
  await assertSucceeds(
    ownerDb.collection("businesses").doc("biz_1").collection("products").where("ownerId", "==", OWNER_UID).get()
  );
  await assertFails(
    otherDb.collection("businesses").doc("biz_1").collection("products").where("ownerId", "==", OWNER_UID).get()
  );

  // Public menu snapshot allows published read by signed-in customer, blocks unpublished & cross-user writes
  await assertSucceeds(
    ownerDb.collection("public_menus").doc("kaffa-buna").set({
      ownerId: OWNER_UID,
      businessId: "biz_1",
      slug: "kaffa-buna",
      businessName: "Kaffa Buna House",
      businessType: "CAFE",
      city: "Jimma, Oromia",
      paymentMethods: ["Telebirr"],
      published: true,
      qrVersion: 1,
      items: [{ categoryName: "Traditional Coffee", name: "Jebena Buna", priceEtb: 45.0, available: true }],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(otherDb.collection("public_menus").doc("kaffa-buna").get());
  await assertSucceeds(otherDb.collection("public_menus").where("published", "==", true).get());
  await assertFails(otherDb.collection("public_menus").doc("kaffa-buna").update({ businessName: "Tampered", updatedAt: pastDate() }));
});

test("Subscription requests: owner cannot self-approve; verified admin can approve another owner's request", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = pastDate(10000);

  await assertSucceeds(
    ownerDb.collection("businesses").doc("biz_sub").set({
      ownerId: OWNER_UID,
      name: "Oromia Bakery",
      slug: "oromia-bakery",
      businessType: "BAKERY",
      city: "Jimma, Oromia",
      planTier: "STANDARD",
      approvalStatus: "APPROVED",
      menuPublished: false,
      qrVersion: 1,
      menuViewsCount: 0,
      qrScansCount: 0,
      branchCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner submits manual payment verification request
  await assertSucceeds(
    ownerDb.collection("subscription_requests").doc("req_1").set({
      ownerId: OWNER_UID,
      businessId: "biz_sub",
      businessName: "Oromia Bakery",
      requestedPlan: "PREMIUM",
      paymentMethod: "TELEBIRR",
      transactionRef: "TB-984321",
      amountNote: "Manual bank ref",
      status: "PENDING_VERIFICATION",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner cannot self-approve
  await assertFails(
    ownerDb.collection("subscription_requests").doc("req_1").update({
      status: "APPROVED",
      updatedAt: pastDate(),
    })
  );

  // Admin approves owner's request
  await assertSucceeds(
    adminDb.collection("subscription_requests").doc("req_1").update({
      status: "APPROVED",
      reviewedByUid: ADMIN_UID,
      reviewNotes: "Verified Telebirr ref",
      updatedAt: pastDate(),
    })
  );

  // Admin cannot approve their own business subscription request
  await assertSucceeds(
    adminDb.collection("businesses").doc("biz_admin").set({
      ownerId: ADMIN_UID,
      name: "Admin Cafe",
      slug: "admin-cafe",
      businessType: "CAFE",
      city: "Jimma, Oromia",
      planTier: "STANDARD",
      approvalStatus: "APPROVED",
      menuPublished: false,
      qrVersion: 1,
      menuViewsCount: 0,
      qrScansCount: 0,
      branchCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("subscription_requests").doc("req_self").set({
      ownerId: ADMIN_UID,
      businessId: "biz_admin",
      businessName: "Admin Cafe",
      requestedPlan: "PREMIUM_PLUS",
      paymentMethod: "CBE_BANK",
      transactionRef: "CBE-111222",
      status: "PENDING_VERIFICATION",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    adminDb.collection("subscription_requests").doc("req_self").update({
      status: "APPROVED",
      reviewedByUid: ADMIN_UID,
      updatedAt: pastDate(),
    })
  );
});

test("Audit logs are append-only and immutable", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  await assertSucceeds(
    ownerDb.collection("audit_logs").doc("log_1").set({
      actorUid: OWNER_UID,
      businessId: "biz_1",
      action: "MENU_PUBLISHED",
      targetType: "PUBLIC_MENU",
      targetId: "kaffa-buna",
      summary: "Published menu to amal.et/m/kaffa-buna",
      createdAt: pastDate(),
    })
  );
  await assertFails(ownerDb.collection("audit_logs").doc("log_1").update({ summary: "Edited" }));
  await assertFails(ownerDb.collection("audit_logs").doc("log_1").delete());
});
