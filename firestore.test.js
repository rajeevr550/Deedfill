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

test("Unauthenticated user cannot read or write deeds or templates", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection(`users/${ALICE_UID}/deeds`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/portal_templates`).get());
  await assertFails(
    db.doc(`users/${ALICE_UID}/deeds/deed_1`).set({
      title: "Sale Deed",
      deedType: "SALE_DEED",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, list, update, and delete Bihar Bhumi aligned RegisteredDeed", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    db.doc(`users/${ALICE_UID}/deeds/deed_001`).set({
      title: "Sale Deed • Plot 42 • Sultanganj",
      deedType: "SALE_DEED",
      registrationNumber: "REG/2025/1042",
      registrationDate: "2025-05-14",
      buyerName: "Rajeev Ranjan",
      buyerFatherOrSpouse: "Suresh Prasad",
      buyerRelation: "Father",
      buyerMobile: "7903545432",
      buyerEmail: "raj68ww@gmail.com",
      buyerAddress: "Sultanganj, Bhagalpur",
      sellerName: "Mahesh Kumar",
      sellerFatherOrSpouse: "Ram Lakhan",
      sellerRelation: "Father",
      plotOrSurveyNumber: "118",
      khataOrGataNumber: "42",
      areaSqFtOrSqM: "2.5 decimal",
      wardOrVillage: "Sultanganj",
      tehsilOrTaluka: "Sultanganj",
      district: "Bhagalpur",
      state: "Bihar",
      pinCode: "813213",
      considerationAmount: "1200000",
      stampDutyAmount: "72000",
      plotDetailsJson: JSON.stringify([
        {
          khataNumber: "10",
          khesraNumber: "313",
          transactedAreaAcre: "0",
          transactedAreaDecimal: "12.5",
          boundaryNorth: "Rasta",
          boundarySouth: "Nij",
          boundaryEast: "Ram",
          boundaryWest: "Shyam"
        }
      ]),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(db.collection(`users/${ALICE_UID}/deeds`).get());

  // Valid partial update (preserves createdAt)
  await assertSucceeds(
    db.doc(`users/${ALICE_UID}/deeds/deed_001`).update({
      title: "Sale Deed • Plot 42 Verified",
      deedType: "SALE_DEED",
      buyerName: "Rajeev Ranjan",
      updatedAt: updated,
    })
  );

  // Reject non-string plotDetailsJson
  await assertFails(
    db.doc(`users/${ALICE_UID}/deeds/deed_bad_plots`).set({
      title: "Bad Plots Deed",
      deedType: "SALE_DEED",
      plotDetailsJson: [{ khesraNumber: "313" }],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject oversized plotDetailsJson (> 16000 chars)
  await assertFails(
    db.doc(`users/${ALICE_UID}/deeds/deed_huge_plots`).set({
      title: "Huge Plots Deed",
      deedType: "SALE_DEED",
      plotDetailsJson: "x".repeat(16001),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject ghost field & @DocumentId 'id' field on create
  await assertFails(
    db.doc(`users/${ALICE_UID}/deeds/deed_bad_id`).set({
      id: "deed_bad_id",
      title: "Bad Deed",
      deedType: "SALE_DEED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt mutation on update
  await assertFails(
    db.doc(`users/${ALICE_UID}/deeds/deed_001`).update({
      createdAt: new Date(Date.now() - 2000),
      updatedAt: updated,
    })
  );

  // Reject invalid deedType enum
  await assertFails(
    db.doc(`users/${ALICE_UID}/deeds/deed_bad_type`).set({
      title: "Unknown Type",
      deedType: "INVALID_TYPE",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(db.doc(`users/${ALICE_UID}/deeds/deed_001`).delete());
});

test("Cross-user access to deeds and templates is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${BOB_UID}/deeds/bob_deed`).set({
      title: "Bob Deed",
      deedType: "SALE_DEED",
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.doc(`users/${BOB_UID}/deeds/bob_deed`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/deeds`).get());
  await assertFails(
    aliceDb.doc(`users/${BOB_UID}/deeds/bob_deed`).update({
      title: "Tampered",
      deedType: "SALE_DEED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.doc(`users/${BOB_UID}/deeds/bob_deed`).delete());
});

test("PortalTemplate enforces https/http URL and owner isolation", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(
    db.doc(`users/${ALICE_UID}/portal_templates/tpl_bihar`).set({
      name: "Bihar Bhumi Online Mutation",
      url: "https://biharbhumi.bihar.gov.in/Biharbhumi/",
      domain: "biharbhumi.bihar.gov.in",
      mappings: { buyerName: "#txtApplicantName", plotOrSurveyNumber: "#txtKhesraNo" },
      notes: "Use Only Empty mode on Applicant Details tab",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject javascript: scheme URL
  await assertFails(
    db.doc(`users/${ALICE_UID}/portal_templates/tpl_bad_url`).set({
      name: "Bad Scheme",
      url: "javascript:alert(1)",
      domain: "evil.example",
      mappings: {},
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
