const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_op_123";
const BOB_UID = "bob_op_456";
const CHARLIE_UID = "charlie_op_789";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function validProfile(uid) {
  const ts = new Date(Date.now() - 1000);
  return {
    userId: uid,
    callsign: "GHOST_7",
    level: 1,
    xp: 0,
    kills: 0,
    deaths: 0,
    wins: 0,
    matchesPlayed: 0,
    selectedOperatorId: "ghost",
    activeLoadoutSlot: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write profiles or matches", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(unauth.collection("matches").where("status", "==", "waiting").get());
});

test("User profile, loadout, and settings strictly enforce ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 1000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ callsign: "HACKED", updatedAt: ts }));

  const loadoutPayload = {
    userId: ALICE_UID,
    slotIndex: 0,
    name: "Assault Prime",
    primaryWeaponId: "m4_tac",
    secondaryWeaponId: "mp5k",
    opticId: "red_dot",
    muzzleId: "mono_suppressor",
    barrelId: "owc_marksman",
    underbarrelId: "merc_grip",
    magazineId: "ext_mag",
    stockId: "tac_stock",
    camoId: "gold_damascus",
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("loadouts").doc("slot_0").set(loadoutPayload)
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("loadouts").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("loadouts").doc("slot_0").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("loadouts").doc("slot_1").set({
      ...loadoutPayload,
      id: "slot_1",
    })
  );
});

test("Multiplayer match room lifecycle, join, start, player sync, and terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = new Date(Date.now() - 1000);

  const matchRef = aliceDb.collection("matches").doc("match_001");
  await assertSucceeds(matchRef.set({
    hostUid: ALICE_UID,
    roomCode: "AB12CD",
    mode: "TDM",
    mapId: "killhouse",
    status: "waiting",
    maxPlayers: 8,
    memberUids: [ALICE_UID],
    redScore: 0,
    blueScore: 0,
    scoreLimit: 25,
    createdAt: ts,
    updatedAt: ts,
  }));

  // Filtered waiting query succeeds; unfiltered fails
  await assertSucceeds(bobDb.collection("matches").where("status", "==", "waiting").get());
  await assertFails(bobDb.collection("matches").get());

  // Bob joins waiting lobby
  await assertSucceeds(bobDb.collection("matches").doc("match_001").update({
    memberUids: [ALICE_UID, BOB_UID],
    updatedAt: new Date(Date.now() - 500),
  }));

  // Bob cannot start match (host only)
  await assertFails(bobDb.collection("matches").doc("match_001").update({
    status: "active",
    updatedAt: new Date(Date.now() - 400),
  }));

  // Alice starts match
  await assertSucceeds(matchRef.update({
    status: "active",
    updatedAt: new Date(Date.now() - 300),
  }));

  // Alice writes player state; Charlie (non-member) cannot read
  const alicePlayerRef = matchRef.collection("players").doc(ALICE_UID);
  await assertSucceeds(alicePlayerRef.set({
    playerUid: ALICE_UID,
    displayName: "GHOST_7",
    team: "blue",
    operatorId: "ghost",
    weaponId: "m4_tac",
    camoId: "black",
    x: 0.0,
    y: 0.0,
    z: 10.0,
    yaw: 0.0,
    pitch: 0.0,
    hp: 100,
    alive: true,
    crouching: false,
    firing: false,
    kills: 0,
    deaths: 0,
    memberUids: [ALICE_UID, BOB_UID],
    updatedAt: ts,
  }));

  await assertSucceeds(
    bobDb.collection("matches").doc("match_001").collection("players")
      .where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(
    charlieDb.collection("matches").doc("match_001").collection("players").doc(ALICE_UID).get()
  );

  // Member emits immutable combat event
  await assertSucceeds(matchRef.collection("events").doc("evt_1").set({
    senderUid: ALICE_UID,
    targetUid: BOB_UID,
    eventType: "hit",
    damage: 28,
    headshot: false,
    weaponName: "M4 Tactical",
    x: 1.0,
    y: 1.5,
    z: 2.0,
    memberUids: [ALICE_UID, BOB_UID],
    createdAt: ts,
  }));

  // Finish match -> terminal lock prevents further updates
  await assertSucceeds(matchRef.update({
    blueScore: 25,
    redScore: 18,
    status: "finished",
    updatedAt: new Date(Date.now() - 200),
  }));
  await assertFails(matchRef.update({
    redScore: 30,
    updatedAt: new Date(Date.now() - 100),
  }));
});
