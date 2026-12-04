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

function pastTimestamp(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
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

test("Unauthenticated user cannot read or write any user profile, level record, or run", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      highScore: 0,
      highestLevel: 1,
      totalGamesPlayed: 0,
      totalBricksSmashed: 0,
      bestCombo: 0,
      totalStars: 0,
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("level_records")
      .get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("runs").get()
  );
});

test("Owner can create and update PlayerProfile matching Kotlin GameRepository", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastTimestamp(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Player",
      highScore: 0,
      highestLevel: 1,
      totalGamesPlayed: 0,
      totalBricksSmashed: 0,
      bestCombo: 0,
      totalStars: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Player",
      highScore: 2450,
      highestLevel: 2,
      totalGamesPlayed: 1,
      totalBricksSmashed: 32,
      bestCombo: 6,
      totalStars: 3,
      updatedAt: pastTimestamp(1000),
    })
  );

  // Reject ghost field, immutable createdAt mutation, future timestamp, and oversized displayName
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice",
      highScore: 3000,
      highestLevel: 2,
      totalGamesPlayed: 2,
      totalBricksSmashed: 40,
      bestCombo: 6,
      totalStars: 3,
      isAdmin: true,
      updatedAt: pastTimestamp(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastTimestamp(500),
      updatedAt: pastTimestamp(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "A".repeat(51),
      updatedAt: pastTimestamp(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      highScore: 9999,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user access to profile, level_records, and runs is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      highScore: 1200,
      highestLevel: 2,
      totalGamesPlayed: 1,
      totalBricksSmashed: 20,
      bestCombo: 4,
      totalStars: 2,
      createdAt: pastTimestamp(10000),
      updatedAt: pastTimestamp(10000),
    });
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("level_records")
      .doc("level_1")
      .set({
        userId: BOB_UID,
        levelNumber: 1,
        bestScore: 1200,
        stars: 2,
        completedCount: 1,
        createdAt: pastTimestamp(10000),
        updatedAt: pastTimestamp(10000),
      });
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("runs")
      .doc("run_1")
      .set({
        userId: BOB_UID,
        mode: "CAMPAIGN",
        levelReached: 1,
        score: 1200,
        bricksSmashed: 20,
        maxCombo: 4,
        starsEarned: 2,
        won: true,
        createdAt: pastTimestamp(10000),
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .update({ highScore: 99999, updatedAt: pastTimestamp() })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("level_records")
      .orderBy("levelNumber", "asc")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("runs")
      .orderBy("createdAt", "desc")
      .limit(15)
      .get()
  );
});

test("Owner level_records create, partial update, and query parity succeed; invalid bounds fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastTimestamp(10000);
  const recordRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("level_records")
    .doc("level_1");

  await assertSucceeds(
    recordRef.set({
      userId: ALICE_UID,
      levelNumber: 1,
      bestScore: 1850,
      stars: 2,
      completedCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    recordRef.update({
      bestScore: 2450,
      stars: 3,
      completedCount: 2,
      updatedAt: pastTimestamp(1000),
    })
  );

  // Matches Kotlin observeLevelRecords query
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("level_records")
      .orderBy("levelNumber", "asc")
      .get()
  );

  // Reject invalid stars or @DocumentId 'id' injection
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("level_records")
      .doc("level_2")
      .set({
        id: "level_2",
        userId: ALICE_UID,
        levelNumber: 2,
        bestScore: 1000,
        stars: 3,
        completedCount: 1,
        createdAt: created,
        updatedAt: created,
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("level_records")
      .doc("level_3")
      .set({
        userId: ALICE_UID,
        levelNumber: 3,
        bestScore: 1000,
        stars: 4,
        completedCount: 1,
        createdAt: created,
        updatedAt: created,
      })
  );
});

test("Owner runs create and query parity succeed; updates and invalid mode fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const runsCol = aliceDb.collection("users").doc(ALICE_UID).collection("runs");

  await assertSucceeds(
    runsCol.doc("run_a").set({
      userId: ALICE_UID,
      mode: "ENDLESS",
      levelReached: 4,
      score: 5200,
      bricksSmashed: 88,
      maxCombo: 9,
      starsEarned: 0,
      won: false,
      createdAt: pastTimestamp(2000),
    })
  );

  // Matches Kotlin observeRecentRuns query
  await assertSucceeds(
    runsCol.orderBy("createdAt", "desc").limit(15).get()
  );

  // Runs are immutable after creation
  await assertFails(runsCol.doc("run_a").update({ score: 999999 }));

  // Invalid mode fails
  await assertFails(
    runsCol.doc("run_b").set({
      userId: ALICE_UID,
      mode: "CHEAT",
      levelReached: 1,
      score: 100,
      bricksSmashed: 5,
      maxCombo: 1,
      starsEarned: 0,
      won: false,
      createdAt: pastTimestamp(1000),
    })
  );
});
