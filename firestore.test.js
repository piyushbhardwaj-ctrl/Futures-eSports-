const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_player_01";
const BOB_UID = "bob_player_02";
const ADMIN_UID = "admin_official_01";
const BOOTSTRAP_ADMIN_EMAIL = "piyushbhardwaj2522007@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function futureDate(offsetMs = 60000) {
  return new Date(Date.now() + offsetMs);
}

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: BOOTSTRAP_ADMIN_EMAIL,
    email_verified: true,
  });
}

function validUserPayload(uid, username, email = `${uid}@futuresesports.gg`) {
  const now = pastDate(5000);
  return {
    userId: uid,
    fullName: `${username} Player`,
    username,
    email,
    mobileNumber: "+919876543210",
    dateOfBirth: "2004-05-14",
    avatarKey: "avatar_cyber",
    avatarData: "",
    gamingIds: { BGMI: "5123456789" },
    tournamentsJoined: 0,
    matchesPlayed: 0,
    wins: 0,
    totalKills: 0,
    rankingPoints: 0,
    achievements: ["Arena Recruit"],
    rememberQuickLogin: true,
    status: "active",
    role: "player",
    createdAt: now,
    updatedAt: now,
  };
}

function validLeaderboardPayload(uid, username) {
  return {
    userId: uid,
    username,
    fullName: `${username} Player`,
    avatarKey: "avatar_cyber",
    primaryGame: "BGMI",
    wins: 0,
    totalKills: 0,
    matchPoints: 0,
    tournamentPoints: 0,
    matchesPlayed: 0,
    recentForm: "New Challenger",
    publicVisible: true,
    updatedAt: pastDate(5000),
  };
}

function validTournamentPayload(overrides = {}) {
  const now = pastDate(10000);
  return {
    title: "PG SQUAD 1826",
    tournamentCode: "PG-1826",
    gameId: "game_bgmi",
    gameName: "BGMI",
    bannerKey: "banner_battle_royale",
    description: "Official FUTURES ESPORTS BGMI Squad Championship on Erangel.",
    rules: "Fair play required. Upload match screenshot within 20 minutes.",
    entryRequirements: "Registered FUTURES ESPORTS account & BGMI Level 35+",
    organizerName: "FUTURES ESPORTS Official",
    prizePoolPoints: 1000,
    perKillPoints: 8,
    prizeDistribution: ["1st Place: 500 pts", "2nd Place: 300 pts"],
    entryFeePoints: 0,
    monetaryEnabled: false,
    tournamentType: "SQUAD",
    perspective: "TPP",
    mapName: "Erangel",
    mode: "Classic",
    totalSlots: 95,
    registeredCount: 73,
    startTimeMillis: Date.now() + 3600000 * 3,
    registrationDeadlineMillis: Date.now() + 3600000 * 2,
    status: "OPEN",
    manualApproval: false,
    featured: true,
    published: true,
    createdBy: ADMIN_UID,
    createdAt: now,
    updatedAt: now,
    ...overrides,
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

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("tournaments").where("published", "==", true).get());
  await assertFails(unauth.collection("games").where("active", "==", true).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("leaderboards").where("publicVisible", "==", true).get());
  await assertFails(unauth.collection("teams").where("publicVisible", "==", true).get());
  await assertFails(unauth.collection("notifications").where("userId", "==", ALICE_UID).get());
  await assertFails(unauth.collection("auditLogs").get());
});

test("Player onboarding & profile isolation: owner creates/updates safely, cross-user PII and escalation denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Mirror EsportsRepository.createUserProfile batch
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "NovaStriker"))
  );
  await assertSucceeds(
    aliceDb.collection("leaderboards").doc(ALICE_UID).set(validLeaderboardPayload(ALICE_UID, "NovaStriker"))
  );

  // Allowed partial profile update mirroring updateUserProfile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Nova Striker Pro",
      username: "Nova_Pro",
      mobileNumber: "+919999999999",
      dateOfBirth: "2004-05-14",
      avatarKey: "avatar_cyber",
      avatarData: "",
      gamingIds: { BGMI: "5987654321", Valorant: "Nova#99" },
      rememberQuickLogin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject self-escalation, stat tampering, and tampered future timestamps
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      rankingPoints: 9999,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validUserPayload(BOB_UID, "FutureCheat"),
      createdAt: futureDate(),
      updatedAt: futureDate(),
    })
  );

  // Cross-user PII read/list must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Spoofed unverified admin email is rejected; verified bootstrap admin succeeds", async () => {
  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: BOOTSTRAP_ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();

  await assertFails(
    spoofedAdminDb.collection("tournaments").doc("tour_spoof").set(validTournamentPayload())
  );
  await assertFails(spoofedAdminDb.collection("users").get());

  const realAdminDb = adminContext().firestore();
  await assertSucceeds(
    realAdminDb.collection("tournaments").doc("tour_pg_squad_1826").set(validTournamentPayload())
  );
});

test("Atomic tournament registration: succeeds with slot update, prevents overbooking, duplicates, and forged approvals", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "AliceGG"));
    await db.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, "BobGG"));
    await db.collection("tournaments").doc("tour_open").set(
      validTournamentPayload({
        totalSlots: 95,
        registeredCount: 73,
        manualApproval: false,
      })
    );
    await db.collection("tournaments").doc("tour_manual").set(
      validTournamentPayload({
        title: "BERMUDA TITAN CUP",
        tournamentCode: "BT-221",
        totalSlots: 48,
        registeredCount: 19,
        manualApproval: true,
      })
    );
    await db.collection("tournaments").doc("tour_full").set(
      validTournamentPayload({
        title: "FULL CUP",
        tournamentCode: "FC-999",
        totalSlots: 10,
        registeredCount: 10,
        status: "CLOSED",
      })
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(1000);

  // Mirror EsportsRepository.registerForTournament atomic batch/transaction
  const regBatch = aliceDb.batch();
  regBatch.set(aliceDb.collection("registrations").doc(`tour_open_${ALICE_UID}`), {
    tournamentId: "tour_open",
    tournamentTitle: "PG SQUAD 1826",
    gameName: "BGMI",
    userId: ALICE_UID,
    playerUsername: "AliceGG",
    inGameName: "Alice_IGN",
    inGameId: "5123456789",
    tournamentType: "SQUAD",
    squadMembers: ["AliceGG"],
    memberUids: [ALICE_UID],
    slotNumber: 74,
    status: "APPROVED",
    startTimeMillis: Date.now() + 3600000 * 3,
    createdAt: now,
    updatedAt: now,
  });
  regBatch.update(aliceDb.collection("tournaments").doc("tour_open"), {
    registeredCount: 74,
    status: "OPEN",
    updatedAt: now,
  });
  regBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    tournamentsJoined: 1,
    updatedAt: now,
  });
  regBatch.set(aliceDb.collection("notifications").doc("notif_reg_alice"), {
    userId: ALICE_UID,
    title: "Slot #74 Confirmed!",
    message: "Registered for PG SQUAD 1826 (BGMI). Status: APPROVED.",
    type: "REGISTRATION",
    relatedId: "tour_open",
    readFlag: false,
    createdAt: now,
  });
  await assertSucceeds(regBatch.commit());

  // Forging APPROVED status on a manualApproval tournament must fail
  const forgedBatch = bobDb.batch();
  forgedBatch.set(bobDb.collection("registrations").doc(`tour_manual_${BOB_UID}`), {
    tournamentId: "tour_manual",
    tournamentTitle: "BERMUDA TITAN CUP",
    gameName: "BGMI",
    userId: BOB_UID,
    playerUsername: "BobGG",
    inGameName: "Bob_IGN",
    inGameId: "599999999",
    tournamentType: "SQUAD",
    squadMembers: ["BobGG"],
    memberUids: [BOB_UID],
    slotNumber: 20,
    status: "APPROVED",
    startTimeMillis: Date.now() + 3600000 * 3,
    createdAt: now,
    updatedAt: now,
  });
  forgedBatch.update(bobDb.collection("tournaments").doc("tour_manual"), {
    registeredCount: 20,
    status: "OPEN",
    updatedAt: now,
  });
  await assertFails(forgedBatch.commit());

  // Overbooking a full tournament must fail
  const fullBatch = bobDb.batch();
  fullBatch.set(bobDb.collection("registrations").doc(`tour_full_${BOB_UID}`), {
    tournamentId: "tour_full",
    tournamentTitle: "FULL CUP",
    gameName: "BGMI",
    userId: BOB_UID,
    playerUsername: "BobGG",
    inGameName: "Bob_IGN",
    inGameId: "599999999",
    tournamentType: "SQUAD",
    squadMembers: ["BobGG"],
    memberUids: [BOB_UID],
    slotNumber: 11,
    status: "APPROVED",
    startTimeMillis: Date.now() + 3600000 * 3,
    createdAt: now,
    updatedAt: now,
  });
  fullBatch.update(bobDb.collection("tournaments").doc("tour_full"), {
    registeredCount: 11,
    status: "CLOSED",
    updatedAt: now,
  });
  await assertFails(fullBatch.commit());
});

test("Gated match room credentials: hidden before release, restricted to eligible participants", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const past = pastDate(5000);
    await db.collection("matches").doc("match_locked").set({
      tournamentId: "tour_open",
      tournamentTitle: "PG SQUAD 1826",
      gameName: "BGMI",
      mapName: "Erangel",
      perspective: "TPP",
      matchNumber: 1,
      credentialsReleased: false,
      credentialsReleaseTimeMillis: Date.now() + 600000,
      matchStartTimeMillis: Date.now() + 1200000,
      status: "SCHEDULED",
      eligibleUids: [ALICE_UID],
      registeredTeamNames: ["Alpha Squad"],
      createdAt: past,
      updatedAt: past,
    });
    await db
      .collection("matches")
      .doc("match_locked")
      .collection("credentials")
      .doc("access")
      .set({
        roomId: "FE-881200",
        roomPassword: "SECRET",
        eligibleUids: [ALICE_UID],
        releaseTimeMillis: Date.now() + 600000,
        released: false,
        updatedAt: past,
      });

    await db.collection("matches").doc("match_ready").set({
      tournamentId: "tour_open",
      tournamentTitle: "PG SQUAD 1826",
      gameName: "BGMI",
      mapName: "Erangel",
      perspective: "TPP",
      matchNumber: 2,
      credentialsReleased: true,
      credentialsReleaseTimeMillis: Date.now() - 60000,
      matchStartTimeMillis: Date.now() + 300000,
      status: "ROOM_READY",
      eligibleUids: [ALICE_UID],
      registeredTeamNames: ["Alpha Squad"],
      createdAt: past,
      updatedAt: past,
    });
    await db
      .collection("matches")
      .doc("match_ready")
      .collection("credentials")
      .doc("access")
      .set({
        roomId: "FE-991122",
        roomPassword: "WIN42",
        eligibleUids: [ALICE_UID],
        releaseTimeMillis: Date.now() - 60000,
        released: true,
        updatedAt: past,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Eligible Alice cannot read locked room before release
  await assertFails(
    aliceDb.collection("matches").doc("match_locked").collection("credentials").doc("access").get()
  );

  // Eligible Alice CAN read released room
  await assertSucceeds(
    aliceDb.collection("matches").doc("match_ready").collection("credentials").doc("access").get()
  );

  // Ineligible Bob CANNOT read either match or credentials
  await assertFails(bobDb.collection("matches").doc("match_ready").get());
  await assertFails(
    bobDb.collection("matches").doc("match_ready").collection("credentials").doc("access").get()
  );
});

test("Team lifecycle, result submission, admin verification, and immutable audit logs", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const past = pastDate(10000);
    await db.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "AliceGG"));
    await db.collection("leaderboards").doc(ALICE_UID).set(validLeaderboardPayload(ALICE_UID, "AliceGG"));
    await db.collection("matches").doc("match_ready").set({
      tournamentId: "tour_open",
      tournamentTitle: "PG SQUAD 1826",
      gameName: "BGMI",
      mapName: "Erangel",
      perspective: "TPP",
      matchNumber: 1,
      credentialsReleased: true,
      credentialsReleaseTimeMillis: Date.now() - 60000,
      matchStartTimeMillis: Date.now() + 300000,
      status: "ROOM_READY",
      eligibleUids: [ALICE_UID],
      registeredTeamNames: ["Alpha"],
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = adminContext().firestore();
  const now = pastDate(1000);

  // Alice creates team and invites Bob
  await assertSucceeds(
    aliceDb.collection("teams").doc("team_alpha").set({
      name: "Cyber Phantoms",
      tag: "CYBR",
      description: "Competitive BGMI squad",
      logoKey: "avatar_cyber",
      logoData: "",
      captainUid: ALICE_UID,
      captainName: "AliceGG",
      memberUids: [ALICE_UID],
      memberNames: ["AliceGG"],
      invitedUids: [],
      wins: 0,
      totalKills: 0,
      tournamentPoints: 0,
      matchesPlayed: 0,
      publicVisible: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("teams").doc("team_alpha").update({
      invitedUids: [BOB_UID],
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(
    bobDb.collection("teams").doc("team_alpha").update({
      invitedUids: [],
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: ["AliceGG", "BobGG"],
      updatedAt: pastDate(400),
    })
  );

  // Eligible Alice submits PENDING result (points=0, verifiedBy='')
  await assertSucceeds(
    aliceDb.collection("matchResults").doc("res_match_ready_alice").set({
      matchId: "match_ready",
      tournamentId: "tour_open",
      tournamentTitle: "PG SQUAD 1826",
      gameName: "BGMI",
      userId: ALICE_UID,
      playerUsername: "AliceGG",
      teamId: "team_alpha",
      teamName: "Cyber Phantoms",
      placement: 1,
      kills: 8,
      calculatedPoints: 0,
      screenshotData: "",
      status: "PENDING",
      adminNotes: "",
      disputeReason: "",
      verifiedBy: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot self-approve her match result
  await assertFails(
    aliceDb.collection("matchResults").doc("res_match_ready_alice").update({
      status: "APPROVED",
      calculatedPoints: 200,
      updatedAt: pastDate(200),
    })
  );

  // Admin verifies result and writes immutable audit log
  await assertSucceeds(
    adminDb.collection("matchResults").doc("res_match_ready_alice").update({
      placement: 1,
      kills: 8,
      calculatedPoints: 164,
      status: "APPROVED",
      adminNotes: "Verified chicken dinner",
      verifiedBy: ADMIN_UID,
      updatedAt: pastDate(100),
    })
  );

  await assertSucceeds(
    adminDb.collection("auditLogs").doc("log_verify_1").set({
      actorUid: ADMIN_UID,
      actorEmail: BOOTSTRAP_ADMIN_EMAIL,
      action: "VERIFY_RESULT",
      targetCollection: "matchResults",
      targetId: "res_match_ready_alice",
      summary: "APPROVED result for AliceGG",
      createdAt: pastDate(100),
    })
  );

  // Audit logs are strictly immutable even for admins
  await assertFails(
    adminDb.collection("auditLogs").doc("log_verify_1").update({
      summary: "Tampered",
    })
  );
  await assertFails(adminDb.collection("auditLogs").doc("log_verify_1").delete());
});

test("Client query alignment: repository filtered queries succeed; unfiltered list queries fail", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const past = pastDate(5000);
    await db.collection("games").doc("game_bgmi").set({
      name: "BGMI",
      shortCode: "BGMI",
      genre: "Battle Royale",
      bannerKey: "banner_battle_royale",
      maps: ["Erangel"],
      modes: ["Classic"],
      active: true,
      popularityOrder: 1,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("tournaments").doc("tour_1").set(validTournamentPayload());
    await db.collection("announcements").doc("ann_1").set({
      title: "Season 01 Live",
      body: "Official qualifiers now open.",
      category: "TOURNAMENT",
      pinned: true,
      published: true,
      createdBy: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("leaderboards").doc(ALICE_UID).set(validLeaderboardPayload(ALICE_UID, "AliceGG"));
    await db.collection("notifications").doc("notif_1").set({
      userId: ALICE_UID,
      title: "Welcome",
      message: "Account ready",
      type: "ANNOUNCEMENT",
      relatedId: "",
      readFlag: false,
      createdAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Exact queries from EsportsRepository.kt must succeed
  await assertSucceeds(aliceDb.collection("games").where("active", "==", true).get());
  await assertSucceeds(aliceDb.collection("tournaments").where("published", "==", true).get());
  await assertSucceeds(aliceDb.collection("announcements").where("published", "==", true).get());
  await assertSucceeds(aliceDb.collection("registrations").where("memberUids", "array-contains", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("teams").where("publicVisible", "==", true).get());
  await assertSucceeds(aliceDb.collection("teams").where("memberUids", "array-contains", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("teams").where("invitedUids", "array-contains", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("matches").where("eligibleUids", "array-contains", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("matchResults").where("userId", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("leaderboards").where("publicVisible", "==", true).get());
  await assertSucceeds(aliceDb.collection("notifications").where("userId", "==", ALICE_UID).get());

  // Unfiltered collection scans must be denied for non-admins
  await assertFails(aliceDb.collection("tournaments").get());
  await assertFails(aliceDb.collection("registrations").get());
  await assertFails(aliceDb.collection("notifications").get());
  await assertFails(aliceDb.collection("matchResults").get());
  await assertFails(aliceDb.collection("resultAuditLogs").get());
});

test("Open player registration for Duo & Squad without team requirement, admin allocation, and admin Upload Results workflow", async () => {
  const CHARLIE_UID = "charlie_player_03";
  const DAVE_UID = "dave_player_04";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "AliceBGMI"));
    await db.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, "BobBGMI"));
    await db.collection("users").doc(CHARLIE_UID).set(validUserPayload(CHARLIE_UID, "CharlieBGMI"));
    await db.collection("users").doc(DAVE_UID).set(validUserPayload(DAVE_UID, "DaveBGMI"));
    await db.collection("leaderboards").doc(ALICE_UID).set(validLeaderboardPayload(ALICE_UID, "AliceBGMI"));
    await db.collection("tournaments").doc("tour_duo_open").set(
      validTournamentPayload({
        title: "BGMI DUO OPEN",
        tournamentCode: "DUO-101",
        tournamentType: "DUO",
        totalSlots: 50,
        registeredCount: 0,
      })
    );
    await db.collection("tournaments").doc("tour_squad_open").set(
      validTournamentPayload({
        title: "BGMI SQUAD OPEN",
        tournamentCode: "SQD-202",
        tournamentType: "SQUAD",
        totalSlots: 100,
        registeredCount: 0,
      })
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = adminContext().firestore();
  const now = pastDate(1000);

  // Alice and Bob register individually for DUO tournament without any team
  const b1 = aliceDb.batch();
  b1.set(aliceDb.collection("playerRegistrations").doc(`tour_duo_open_${ALICE_UID}`), {
    tournamentId: "tour_duo_open",
    tournamentTitle: "BGMI DUO OPEN",
    gameName: "BGMI",
    userId: ALICE_UID,
    playerUsername: "AliceBGMI",
    inGameName: "AliceOP",
    inGameId: "5111111111",
    tournamentType: "DUO",
    slotNumber: 1,
    allocationId: "",
    assignedTeamNumber: 0,
    assignedTeamName: "",
    status: "APPROVED",
    startTimeMillis: Date.now() + 3600000,
    createdAt: now,
    updatedAt: now,
  });
  b1.update(aliceDb.collection("tournaments").doc("tour_duo_open"), {
    registeredCount: 1,
    status: "OPEN",
    updatedAt: now,
  });
  await assertSucceeds(b1.commit());

  // Duplicate registration must fail
  const bDup = aliceDb.batch();
  bDup.set(aliceDb.collection("playerRegistrations").doc(`tour_duo_open_${ALICE_UID}`), {
    tournamentId: "tour_duo_open",
    tournamentTitle: "BGMI DUO OPEN",
    gameName: "BGMI",
    userId: ALICE_UID,
    playerUsername: "AliceBGMI",
    inGameName: "AliceOP",
    inGameId: "5111111111",
    tournamentType: "DUO",
    slotNumber: 2,
    allocationId: "",
    assignedTeamNumber: 0,
    assignedTeamName: "",
    status: "APPROVED",
    startTimeMillis: Date.now() + 3600000,
    createdAt: now,
    updatedAt: now,
  });
  await assertFails(bDup.commit());

  // Bob registers individually
  const b2 = bobDb.batch();
  b2.set(bobDb.collection("playerRegistrations").doc(`tour_duo_open_${BOB_UID}`), {
    tournamentId: "tour_duo_open",
    tournamentTitle: "BGMI DUO OPEN",
    gameName: "BGMI",
    userId: BOB_UID,
    playerUsername: "BobBGMI",
    inGameName: "BobClutch",
    inGameId: "5222222222",
    tournamentType: "DUO",
    slotNumber: 2,
    allocationId: "",
    assignedTeamNumber: 0,
    assignedTeamName: "",
    status: "APPROVED",
    startTimeMillis: Date.now() + 3600000,
    createdAt: now,
    updatedAt: now,
  });
  b2.update(bobDb.collection("tournaments").doc("tour_duo_open"), {
    registeredCount: 2,
    status: "OPEN",
    updatedAt: now,
  });
  await assertSucceeds(b2.commit());

  // Players cannot create playerAllocations or matchAssignments directly
  await assertFails(
    aliceDb.collection("playerAllocations").doc("alloc_1").set({
      tournamentId: "tour_duo_open",
      tournamentTitle: "BGMI DUO OPEN",
      gameName: "BGMI",
      tournamentType: "DUO",
      matchNumber: 1,
      teamNumber: 1,
      teamName: "Duo #1",
      playerUids: [ALICE_UID, BOB_UID],
      playerSummaries: ["AliceOP (5111111111)", "BobClutch (5222222222)"],
      wins: 0,
      totalKills: 0,
      tournamentPoints: 0,
      matchesPlayed: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin allocates Alice & Bob into Duo #1
  await assertSucceeds(
    adminDb.collection("playerAllocations").doc("alloc_duo_1").set({
      tournamentId: "tour_duo_open",
      tournamentTitle: "BGMI DUO OPEN",
      gameName: "BGMI",
      tournamentType: "DUO",
      matchNumber: 1,
      teamNumber: 1,
      teamName: "Duo Team #1",
      playerUids: [ALICE_UID, BOB_UID],
      playerSummaries: ["AliceOP (5111111111)", "BobClutch (5222222222)"],
      wins: 0,
      totalKills: 0,
      tournamentPoints: 0,
      matchesPlayed: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("matchAssignments").doc(`tour_duo_open_m1_${ALICE_UID}`).set({
      tournamentId: "tour_duo_open",
      tournamentTitle: "BGMI DUO OPEN",
      gameName: "BGMI",
      tournamentType: "DUO",
      matchId: "",
      matchNumber: 1,
      mapName: "Erangel",
      matchStartTimeMillis: Date.now() + 3600000,
      userId: ALICE_UID,
      playerUsername: "AliceBGMI",
      inGameName: "AliceOP",
      inGameId: "5111111111",
      allocationId: "alloc_duo_1",
      teamNumber: 1,
      teamName: "Duo Team #1",
      teammateUids: [BOB_UID],
      teammateLabels: ["BobClutch (UID: 5222222222)"],
      status: "ASSIGNED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can read her assignment and registered players list
  await assertSucceeds(
    aliceDb.collection("playerRegistrations").where("tournamentId", "==", "tour_duo_open").get()
  );
  await assertSucceeds(
    aliceDb.collection("matchAssignments").where("userId", "==", ALICE_UID).get()
  );

  // Admin saves DRAFT result and publishes
  await assertSucceeds(
    adminDb.collection("tournamentResults").doc("tr_tour_duo_open_m1_alice").set({
      tournamentId: "tour_duo_open",
      tournamentTitle: "BGMI DUO OPEN",
      gameName: "BGMI",
      matchNumber: 1,
      category: "DUO",
      mapName: "Erangel",
      matchDateMillis: Date.now(),
      playerUid: ALICE_UID,
      playerName: "AliceOP",
      teamName: "Duo Team #1",
      allocationId: "alloc_duo_1",
      inGameId: "5111111111",
      rank: 1,
      kills: 6,
      placementPoints: 15,
      killPoints: 48,
      totalPoints: 63,
      screenshotData: "",
      status: "DRAFT",
      uploadedBy: ADMIN_UID,
      uploadedByEmail: BOOTSTRAP_ADMIN_EMAIL,
      auditSummary: "Saved draft",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Player cannot view DRAFT tournamentResults or write publishedResults
  await assertFails(aliceDb.collection("tournamentResults").doc("tr_tour_duo_open_m1_alice").get());
  await assertFails(
    aliceDb.collection("publishedResults").doc("tr_tour_duo_open_m1_alice").set({
      tournamentId: "tour_duo_open",
      tournamentTitle: "BGMI DUO OPEN",
      gameName: "BGMI",
      matchNumber: 1,
      category: "DUO",
      mapName: "Erangel",
      matchDateMillis: Date.now(),
      playerUid: ALICE_UID,
      playerName: "AliceOP",
      teamName: "Duo Team #1",
      allocationId: "alloc_duo_1",
      inGameId: "5111111111",
      rank: 1,
      kills: 6,
      placementPoints: 15,
      killPoints: 48,
      totalPoints: 63,
      screenshotData: "",
      publishedBy: ALICE_UID,
      publishedAt: now,
      updatedAt: now,
    })
  );

  // Admin publishes and logs immutable resultAuditLogs entry
  await assertSucceeds(
    adminDb.collection("publishedResults").doc("tr_tour_duo_open_m1_alice").set({
      tournamentId: "tour_duo_open",
      tournamentTitle: "BGMI DUO OPEN",
      gameName: "BGMI",
      matchNumber: 1,
      category: "DUO",
      mapName: "Erangel",
      matchDateMillis: Date.now(),
      playerUid: ALICE_UID,
      playerName: "AliceOP",
      teamName: "Duo Team #1",
      allocationId: "alloc_duo_1",
      inGameId: "5111111111",
      rank: 1,
      kills: 6,
      placementPoints: 15,
      killPoints: 48,
      totalPoints: 63,
      screenshotData: "",
      publishedBy: ADMIN_UID,
      publishedAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("resultAuditLogs").doc("rlog_1").set({
      actorUid: ADMIN_UID,
      actorEmail: BOOTSTRAP_ADMIN_EMAIL,
      action: "PUBLISH_RESULT",
      tournamentId: "tour_duo_open",
      matchNumber: 1,
      resultId: "tr_tour_duo_open_m1_alice",
      summary: "Published #1 AliceOP (63 pts)",
      createdAt: now,
    })
  );
  await assertFails(adminDb.collection("resultAuditLogs").doc("rlog_1").delete());
  await assertSucceeds(aliceDb.collection("publishedResults").get());
});

