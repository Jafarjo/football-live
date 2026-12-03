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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function nowPast() {
  return new Date(Date.now() - 2000);
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("teams").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("leagues").where("visibility", "==", "public").get());
  await assertFails(
    unauthDb.collection("teams").doc("team_unauth").set({
      ownerId: ALICE_UID,
      ownerName: "Alice",
      name: "Unauth FC",
      normalizedName: "unauth fc",
      city: "Moscow",
      crestColorHex: "#00E676",
      crestIcon: "SHIELD",
      visibility: "public",
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );
});

test("User profiles are strictly isolated and reject shadow fields and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      xp: 100,
      level: 1,
      teamsCreated: 1,
      leaguesCreated: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: nowPast(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc("alice_future").set({
      userId: "alice_future",
      displayName: "Alice",
      xp: 0,
      level: 1,
      teamsCreated: 0,
      leaguesCreated: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: ts,
    })
  );
});

test("Teams enforce global uniqueness by ID, owner-only updates, and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("teams").doc("team_spartak").set({
      ownerId: ALICE_UID,
      ownerName: "Alice",
      name: "Спартак",
      normalizedName: "спартак",
      city: "Москва",
      crestColorHex: "#E53935",
      crestIcon: "SHIELD",
      visibility: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot overwrite Alice's unique team document
  await assertFails(
    bobDb.collection("teams").doc("team_spartak").set({
      ownerId: BOB_UID,
      ownerName: "Bob",
      name: "Спартак",
      normalizedName: "спартак",
      city: "Казань",
      crestColorHex: "#1E88E5",
      crestIcon: "STAR",
      visibility: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject @DocumentId `id` field inside document body
  await assertFails(
    bobDb.collection("teams").doc("team_zenit").set({
      id: "team_zenit",
      ownerId: BOB_UID,
      ownerName: "Bob",
      name: "Зенит",
      normalizedName: "зенит",
      city: "СПб",
      crestColorHex: "#1E88E5",
      crestIcon: "STAR",
      visibility: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner can update city/logo, cannot rename team
  await assertSucceeds(
    aliceDb.collection("teams").doc("team_spartak").update({
      city: "Санкт-Петербург",
      updatedAt: nowPast(),
    })
  );
  await assertFails(
    aliceDb.collection("teams").doc("team_spartak").update({
      name: "Другое Имя",
      updatedAt: nowPast(),
    })
  );

  // Query alignment: filtered public query succeeds, unfiltered query fails
  await assertSucceeds(
    bobDb.collection("teams").where("visibility", "==", "public").get()
  );
  await assertFails(bobDb.collection("teams").get());
});

test("Players enforce Parent Gate ownership on parent team", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("teams").doc("team_alpha").set({
      ownerId: ALICE_UID,
      ownerName: "Alice",
      name: "Alpha FC",
      normalizedName: "alpha fc",
      city: "Kazan",
      crestColorHex: "#00E676",
      crestIcon: "BOLT",
      visibility: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("players").doc("player_1").set({
      teamId: "team_alpha",
      ownerId: ALICE_UID,
      name: "Артем",
      jerseyNumber: 10,
      position: "FWD",
      rating: 85,
      photoBase64: "abc123",
      visibility: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("players").doc("player_1").update({
      photoBase64: "xyz789",
      updatedAt: nowPast(),
    })
  );

  await assertFails(
    aliceDb.collection("players").doc("player_oversize").set({
      teamId: "team_alpha",
      ownerId: ALICE_UID,
      name: "Oversize",
      jerseyNumber: 7,
      position: "MID",
      rating: 80,
      photoBase64: "a".repeat(80005),
      visibility: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot add a player to Alice's team
  await assertFails(
    bobDb.collection("players").doc("player_2").set({
      teamId: "team_alpha",
      ownerId: BOB_UID,
      name: "Intruder",
      jerseyNumber: 9,
      position: "FWD",
      rating: 80,
      visibility: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Leagues, join requests, matches, events, and fan chat enforce lifecycle and ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("teams").doc("team_a").set({
      ownerId: ALICE_UID,
      ownerName: "Alice",
      name: "Team A",
      normalizedName: "team a",
      city: "City A",
      crestColorHex: "#00E676",
      crestIcon: "SHIELD",
      visibility: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("teams").doc("team_b").set({
      ownerId: BOB_UID,
      ownerName: "Bob",
      name: "Team B",
      normalizedName: "team b",
      city: "City B",
      crestColorHex: "#2979FF",
      crestIcon: "CROWN",
      visibility: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("leagues").doc("league_1").set({
      ownerId: ALICE_UID,
      ownerName: "Alice",
      name: "Кубок Города",
      season: "2026",
      format: "LEAGUE",
      roundsMode: "SINGLE",
      teamIds: ["team_a"],
      status: "OPEN",
      visibility: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob requests to join league_1 with team_b
  await assertSucceeds(
    bobDb.collection("league_requests").doc("req_1").set({
      leagueId: "league_1",
      leagueOwnerId: ALICE_UID,
      leagueName: "Кубок Города",
      teamId: "team_b",
      teamOwnerId: BOB_UID,
      teamName: "Team B",
      status: "PENDING",
      visibility: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot accept his own request
  await assertFails(
    bobDb.collection("league_requests").doc("req_1").update({
      status: "ACCEPTED",
      updatedAt: nowPast(),
    })
  );

  // Alice accepts request and adds team_b
  await assertSucceeds(
    aliceDb.collection("league_requests").doc("req_1").update({
      status: "ACCEPTED",
      updatedAt: nowPast(),
    })
  );
  // Terminal state lock prevents modifying accepted request
  await assertFails(
    aliceDb.collection("league_requests").doc("req_1").update({
      status: "REJECTED",
      updatedAt: nowPast(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("leagues").doc("league_1").update({
      teamIds: ["team_a", "team_b"],
      updatedAt: nowPast(),
    })
  );

  // Match lifecycle
  await assertSucceeds(
    aliceDb.collection("matches").doc("match_1").set({
      leagueId: "league_1",
      leagueOwnerId: ALICE_UID,
      leagueName: "Кубок Города",
      homeTeamId: "team_a",
      awayTeamId: "team_b",
      homeTeamName: "Team A",
      awayTeamName: "Team B",
      homeScore: 0,
      awayScore: 0,
      status: "PLANNED",
      roundNumber: 1,
      roundLabel: "Тур 1",
      minute: 0,
      visibility: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("matches").doc("match_1").update({
      status: "LIVE",
      minute: 1,
      updatedAt: nowPast(),
    })
  );

  // Organizer records goal event
  await assertSucceeds(
    aliceDb.collection("match_events").doc("ev_1").set({
      matchId: "match_1",
      leagueId: "league_1",
      leagueOwnerId: ALICE_UID,
      teamId: "team_a",
      teamName: "Team A",
      playerId: "",
      playerName: "Иван",
      eventType: "GOAL",
      minute: 12,
      visibility: "public",
      createdAt: ts,
    })
  );

  // Bob cannot update match score or add events
  await assertFails(
    bobDb.collection("matches").doc("match_1").update({
      awayScore: 5,
      updatedAt: nowPast(),
    })
  );

  // Bob CAN post fan comment
  await assertSucceeds(
    bobDb.collection("match_comments").doc("com_1").set({
      matchId: "match_1",
      authorId: BOB_UID,
      authorName: "Bob",
      message: "Вперед Team B!",
      visibility: "public",
      createdAt: ts,
    })
  );

  // Finish match -> terminal state lock
  await assertSucceeds(
    aliceDb.collection("matches").doc("match_1").update({
      status: "FINISHED",
      homeScore: 1,
      awayScore: 0,
      minute: 90,
      updatedAt: nowPast(),
    })
  );
  await assertFails(
    aliceDb.collection("matches").doc("match_1").update({
      homeScore: 2,
      updatedAt: nowPast(),
    })
  );
});
