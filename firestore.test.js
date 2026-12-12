const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";
const CHARLIE_UID = "charlie_uid_3";
const DAVE_UID = "dave_uid_4";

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

test("Unauthenticated user cannot read or write profiles, leaderboard, or match rooms", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("leaderboard").where("isPublic", "==", true).get());
  await assertFails(unauthDb.collection("matchRooms").where("mode", "==", "RANDOM").where("status", "==", "WAITING").get());
});

test("User profile: owner can create and update; cross-user access and ghost fields are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "আরিফ",
      avatarId: "avatar_1",
      equippedFrameId: "frame_default",
      level: 1,
      coins: 500,
      diamonds: 20,
      totalMatches: 0,
      totalWins: 0,
      totalPoints: 0,
      friendCode: "CP1234",
      ownedShopItems: ["frame_default"],
      lastDailyRewardMs: 0,
      soundEnabled: true,
      musicEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      level: 2,
      coins: 650,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ coins: 99999, updatedAt: now }));

  // Ghost field & future timestamp must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 700,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Leaderboard: public query succeeds; unfiltered query and cross-user write fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "আরিফ",
      avatarId: "avatar_1",
      equippedFrameId: "frame_default",
      level: 3,
      totalWins: 2,
      totalPoints: 420,
      friendCode: "CP1234",
      isPublic: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("leaderboard").where("isPublic", "==", true).get());
  await assertFails(bobDb.collection("leaderboard").get());
  await assertFails(bobDb.collection("leaderboard").doc(ALICE_UID).update({ level: 99, updatedAt: now }));
});

test("Match room lifecycle, private role isolation, playerStates, and terminal state lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Host (Alice) creates a RANDOM waiting room
  await assertSucceeds(
    aliceDb.collection("matchRooms").doc("room_1").set({
      hostUid: ALICE_UID,
      mode: "RANDOM",
      roomCode: "CP8899",
      status: "WAITING",
      memberUids: [ALICE_UID],
      memberCount: 1,
      roundNumber: 1,
      phase: "LOBBY",
      phaseEndsAtMs: 0,
      policeUid: "",
      safeUid: "",
      revealedThiefUid: "",
      revealedBanditUid: "",
      guessedThiefUid: "",
      guessedBanditUid: "",
      policeWonRound: false,
      winnerUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob queries waiting random rooms and joins
  await assertSucceeds(
    bobDb.collection("matchRooms").where("mode", "==", "RANDOM").where("status", "==", "WAITING").get()
  );
  await assertSucceeds(
    bobDb.collection("matchRooms").doc("room_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberCount: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Host deals private roles for Alice (POLICE) and Bob (THIEF)
  await assertSucceeds(
    aliceDb.collection("matchRooms").doc("room_1").collection("privateRoles").doc(ALICE_UID).set({
      roomId: "room_1",
      playerUid: ALICE_UID,
      hostUid: ALICE_UID,
      roundNumber: 1,
      role: "POLICE",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("matchRooms").doc("room_1").collection("privateRoles").doc(BOB_UID).set({
      roomId: "room_1",
      playerUid: BOB_UID,
      hostUid: ALICE_UID,
      roundNumber: 1,
      role: "THIEF",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob CAN read his own role, CANNOT read Alice's role, CANNOT list all roles
  await assertSucceeds(bobDb.collection("matchRooms").doc("room_1").collection("privateRoles").doc(BOB_UID).get());
  await assertFails(bobDb.collection("matchRooms").doc("room_1").collection("privateRoles").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("matchRooms").doc("room_1").collection("privateRoles").get());

  // PlayerStates: Bob creates & updates his own state; Charlie (non-member) cannot read
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  await assertSucceeds(
    bobDb.collection("matchRooms").doc("room_1").collection("playerStates").doc(BOB_UID).set({
      roomId: "room_1",
      playerUid: BOB_UID,
      displayName: "রাহুল",
      avatarId: "avatar_2",
      seatIndex: 1,
      memberUids: [ALICE_UID, BOB_UID],
      posX: 1.5,
      posY: 0.0,
      posZ: -2.0,
      yaw: 0.0,
      seated: false,
      collectedItemIds: ["tv_drawing"],
      roundScore: 0,
      totalScore: 0,
      connected: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("matchRooms").doc("room_1").collection("playerStates")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    charlieDb.collection("matchRooms").doc("room_1").collection("playerStates").doc(BOB_UID).get()
  );

  // Host finishes match -> terminal state locked
  await assertSucceeds(
    aliceDb.collection("matchRooms").doc("room_1").update({
      status: "FINISHED",
      phase: "MATCH_RESULT",
      winnerUids: [ALICE_UID],
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("matchRooms").doc("room_1").update({
      phase: "ROLE_REVEAL",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
