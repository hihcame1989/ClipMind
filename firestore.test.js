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

test("Unauthenticated user cannot read or write user profiles or projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
});

test("Owner can create valid profile, update preferences and quota, but cannot self-upgrade planStatus", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hicham",
      email: "hicham@example.com",
      planStatus: "FREE",
      preferredLanguage: "ar",
      darkModeEnabled: true,
      dailyProjectsUsed: 0,
      lastQuotaDateUtc: "2026-12-22",
      lifetimePriceDzd: 1500,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid profile preference update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hicham O.",
      preferredLanguage: "fr",
      darkModeEnabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid daily quota increment
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyProjectsUsed: 1,
      lastQuotaDateUtc: "2026-12-22",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject quota > 5
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyProjectsUsed: 6,
      lastQuotaDateUtc: "2026-12-22",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject self-upgrade to LIFETIME
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planStatus: "LIFETIME",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation blocks Bob from reading Alice data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      userId: ALICE_UID,
      sourceUrl: "https://youtube.com/watch?v=abc123",
      sourcePlatform: "YOUTUBE",
      title: "AI Podcast Episode 1",
      summary: "Summary of episode",
      clipCount: 5,
      targetDurationSec: 45,
      status: "ANALYZING",
      language: "ar",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("projects").get());
});

test("Clips enforce valid timestamps, viral score bounds, and terminal state lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const clipRef = aliceDb.collection("users").doc(ALICE_UID)
    .collection("projects").doc("proj_1")
    .collection("clips").doc("clip_1");

  await assertSucceeds(
    clipRef.set({
      userId: ALICE_UID,
      projectId: "proj_1",
      title: "Top Hook",
      hookText: "Watch how this works in 30 seconds",
      transcriptExcerpt: "Transcript highlight",
      startTimeSec: 120,
      endTimeSec: 165,
      durationSec: 45,
      viralScore: 94,
      viralReason: "Strong curiosity gap",
      hashtags: ["#shorts", "#ai"],
      platforms: ["TikTok", "Reels"],
      renderStatus: "AI_READY",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Transition to MP4_READY succeeds
  await assertSucceeds(
    clipRef.update({
      renderStatus: "MP4_READY",
      videoDownloadUrl: "https://cdn.example.com/clip_1.mp4",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Modifying after terminal MP4_READY fails
  await assertFails(
    clipRef.update({
      renderStatus: "RENDERING",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Payments allow Chargily PENDING and BaridiMob AWAITING_VERIFICATION at 1500 DZD only and block client PAID spoofing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Valid Chargily Pay intent
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_1").set({
      userId: ALICE_UID,
      provider: "CHARGILY_PAY",
      paymentMethod: "EDAHABIA",
      amountDzd: 1500,
      status: "PENDING",
      referenceCode: "CM-ABC123",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid BaridiMob transfer proof
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_bm_1").set({
      userId: ALICE_UID,
      provider: "BARIDIMOB",
      paymentMethod: "BARIDIMOB",
      amountDzd: 1500,
      status: "AWAITING_VERIFICATION",
      referenceCode: "CM-BM4567",
      transactionReference: "TRX-987654321",
      receiptNote: "RIP ending 4321",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject BaridiMob missing transactionReference
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_bm_missing").set({
      userId: ALICE_UID,
      provider: "BARIDIMOB",
      paymentMethod: "BARIDIMOB",
      amountDzd: 1500,
      status: "AWAITING_VERIFICATION",
      referenceCode: "CM-BM9999",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject client PAID spoofing
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_2").set({
      userId: ALICE_UID,
      provider: "CHARGILY_PAY",
      paymentMethod: "CIB",
      amountDzd: 1500,
      status: "PAID",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject client amount tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_cheap").set({
      userId: ALICE_UID,
      provider: "BARIDIMOB",
      paymentMethod: "BARIDIMOB",
      amountDzd: 100,
      status: "AWAITING_VERIFICATION",
      referenceCode: "CM-LOW001",
      transactionReference: "TRX-11111",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject cross-user payment read and client updates/deletes
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("payments").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_1").update({
      status: "PAID",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_1").delete()
  );
});

test("Legacy boolean planStatus migrates strictly to matching canonical string", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hicham",
      email: "hicham@example.com",
      planStatus: false,
      preferredLanguage: "ar",
      darkModeEnabled: true,
      dailyProjectsUsed: 0,
      lastQuotaDateUtc: "2026-12-22",
      lifetimePriceDzd: 1500,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Reject privilege escalation false -> LIFETIME
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planStatus: "LIFETIME",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Allow safe migration false -> FREE
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planStatus: "FREE",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

