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
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function sampleQuestion(index = 0) {
  return {
    questionIndex: index,
    prompt: `Sample question ${index + 1}?`,
    options: ["Option A", "Option B", "Option C", "Option D"],
    correctIndex: 0,
    explanation: "Option A is correct because of core principles.",
    topic: "SQL",
  };
}

function samplePlayer(uid, username) {
  return {
    userId: uid,
    username,
    avatarId: "robot",
    ready: false,
    score: 0,
    correctCount: 0,
    totalResponseTimeMs: 0,
    lastAnsweredQuestionIndex: -1,
    lastSelectedOption: -1,
    usedShuffle: false,
    usedChangeQuestion: false,
    answers: [],
    eliminated: false,
  };
}

function sampleRoomPayload(hostUid, roomCode = "482910") {
  const now = pastDate(5000);
  return {
    roomCode,
    hostId: hostUid,
    hostName: "Alice",
    status: "lobby",
    topics: ["SQL", "Android Kotlin"],
    pdfFileName: "",
    questionCount: 10,
    currentQuestionIndex: 0,
    suddenDeathMode: false,
    playerIds: [hostUid],
    players: {
      [hostUid]: samplePlayer(hostUid, "Alice"),
    },
    questions: [sampleQuestion(0), sampleQuestion(1)],
    backupQuestions: [sampleQuestion(2)],
    questionStartedAt: now,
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

test("Unauthenticated users are denied across users, leaderboard, and rooms", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("leaderboard").get());
  await assertFails(unauthDb.collection("rooms").doc("482910").get());
  await assertFails(
    unauthDb.collection("rooms").doc("482910").set(sampleRoomPayload(ALICE_UID))
  );
});

test("User profile creation, partial update, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "Alice",
      avatarId: "robot",
      totalScore: 0,
      gamesPlayed: 0,
      gamesWon: 0,
      bestStreak: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "AlicePro",
      totalScore: 450,
      gamesPlayed: 1,
      gamesWon: 1,
      bestStreak: 5,
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable createdAt update & ghost fields
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Bob cannot read or overwrite Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      username: "Hacked",
      updatedAt: pastDate(500),
    })
  );
});

test("Leaderboard enforces ownership on writes and supports filtered list query", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "Alice",
      avatarId: "robot",
      totalScore: 840,
      gamesPlayed: 3,
      gamesWon: 2,
      lastTopic: "SQL",
      updatedAt: pastDate(2000),
    })
  );

  await assertSucceeds(
    bobDb
      .collection("leaderboard")
      .where("totalScore", ">=", 0)
      .orderBy("totalScore", "desc")
      .limit(30)
      .get()
  );

  await assertFails(
    bobDb.collection("leaderboard").doc(ALICE_UID).update({
      totalScore: 99999,
      updatedAt: pastDate(500),
    })
  );
});

test("Room creation, join (max 10), player score update, and host-only start", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("rooms").doc("482910").set(sampleRoomPayload(ALICE_UID))
  );

  // Invalid room code format rejected
  await assertFails(
    aliceDb.collection("rooms").doc("ABC123").set(sampleRoomPayload(ALICE_UID, "ABC123"))
  );

  // Bob joins room atomically
  await assertSucceeds(
    bobDb.collection("rooms").doc("482910").update({
      playerIds: [ALICE_UID, BOB_UID],
      "players.bob_456": samplePlayer(BOB_UID, "Bob"),
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot hijack host or start the game
  await assertFails(
    bobDb.collection("rooms").doc("482910").update({
      status: "playing",
      updatedAt: pastDate(500),
    })
  );

  // Bob cannot mutate Alice's player state
  await assertFails(
    bobDb.collection("rooms").doc("482910").update({
      "players.alice_123.score": 9999,
      updatedAt: pastDate(500),
    })
  );

  // Alice starts game
  await assertSucceeds(
    aliceDb.collection("rooms").doc("482910").update({
      status: "playing",
      currentQuestionIndex: 0,
      questionStartedAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Charlie cannot join once status is playing
  await assertFails(
    charlieDb.collection("rooms").doc("482910").update({
      playerIds: [ALICE_UID, BOB_UID, CHARLIE_UID],
      "players.charlie_789": samplePlayer(CHARLIE_UID, "Charlie"),
      updatedAt: pastDate(400),
    })
  );

  // Bob updates his own score during gameplay
  await assertSucceeds(
    bobDb.collection("rooms").doc("482910").update({
      "players.bob_456.score": 180,
      "players.bob_456.lastAnsweredQuestionIndex": 0,
      "players.bob_456.lastSelectedOption": 0,
      updatedAt: pastDate(300),
    })
  );

  // Filtered room list query succeeds for member, unfiltered fails
  await assertSucceeds(
    bobDb.collection("rooms").where("playerIds", "array-contains", BOB_UID).get()
  );
  await assertFails(bobDb.collection("rooms").get());
});

test("Lifeline broadcast subcollection requires room membership and memberUids filter", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("rooms").doc("482910").set(sampleRoomPayload(ALICE_UID))
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc("482910").update({
      playerIds: [ALICE_UID, BOB_UID],
      "players.bob_456": samplePlayer(BOB_UID, "Bob"),
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    bobDb
      .collection("rooms")
      .doc("482910")
      .collection("lifelines")
      .doc("evt_1")
      .set({
        userId: BOB_UID,
        username: "Bob",
        lifelineType: "CHANGE_QUESTION",
        questionIndex: 0,
        memberUids: [ALICE_UID, BOB_UID],
        createdAt: pastDate(500),
      })
  );

  // Member query succeeds
  await assertSucceeds(
    aliceDb
      .collection("rooms")
      .doc("482910")
      .collection("lifelines")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );

  // Non-member Charlie cannot write or read lifeline events
  await assertFails(
    charlieDb
      .collection("rooms")
      .doc("482910")
      .collection("lifelines")
      .doc("evt_2")
      .set({
        userId: CHARLIE_UID,
        username: "Charlie",
        lifelineType: "OPTION_SHUFFLE",
        questionIndex: 0,
        memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
        createdAt: pastDate(400),
      })
  );
  await assertFails(
    charlieDb.collection("rooms").doc("482910").collection("lifelines").doc("evt_1").get()
  );
  await assertFails(
    charlieDb.collection("rooms").doc("482910").collection("lifelines").get()
  );
  await assertFails(
    charlieDb
      .collection("rooms")
      .doc("482910")
      .collection("lifelines")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
});
