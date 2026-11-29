const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_alice_123";
const ADMIN_UID = "admin_budi_456";
const MEMBER_UID = "member_citra_789";
const OUTSIDER_UID = "outsider_deni_000";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTime = (offsetMs = 5000) => new Date(Date.now() - offsetMs);
const futureTime = (offsetMs = 60000) => new Date(Date.now() + offsetMs);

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

async function seedWorkspaceWithOwnerAndMember(demoMode = false) {
  const ts = pastTime(15000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("workspaces").doc("ws_main").set({
      name: "PT Nusantara Digital",
      joinCode: "LMB-84K2PQ",
      ownerUid: OWNER_UID,
      adminUids: [OWNER_UID, ADMIN_UID],
      memberUids: [OWNER_UID, ADMIN_UID, MEMBER_UID],
      demoMode,
      webPortalUrl: "https://catatanlembur.vercel.app/?code=LMB-84K2PQ",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("workspaceInvites").doc("LMB-84K2PQ").set({
      workspaceId: "ws_main",
      workspaceName: "PT Nusantara Digital",
      joinCode: "LMB-84K2PQ",
      ownerUid: OWNER_UID,
      createdAt: ts,
    });
    await db
      .collection("workspaces")
      .doc("ws_main")
      .collection("members")
      .doc(OWNER_UID)
      .set({
        workspaceId: "ws_main",
        userId: OWNER_UID,
        fullName: "Alice Utama",
        division: "HR & Operations",
        role: "PRIMARY_ADMIN",
        pinHash: "",
        active: true,
        memberUids: [OWNER_UID, ADMIN_UID, MEMBER_UID],
        createdAt: ts,
        updatedAt: ts,
      });
    await db
      .collection("workspaces")
      .doc("ws_main")
      .collection("members")
      .doc(MEMBER_UID)
      .set({
        workspaceId: "ws_main",
        userId: MEMBER_UID,
        fullName: "Citra Dewi",
        division: "Backend Engineering",
        role: "MEMBER",
        pinHash: "a".repeat(64),
        active: true,
        memberUids: [OWNER_UID, ADMIN_UID, MEMBER_UID],
        createdAt: ts,
        updatedAt: ts,
      });
  });
}

// --- 1. UNAUTHENTICATED DENIAL ---
test("Unauthenticated users are denied all reads and writes", async () => {
  await seedWorkspaceWithOwnerAndMember();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauthDb.collection("workspaceInvites").doc("LMB-84K2PQ").get());
  await assertFails(unauthDb.collection("workspaces").doc("ws_main").get());
  await assertFails(unauthDb.collection("workspaces").get());
  await assertFails(
    unauthDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("overtimeEntries")
      .get()
  );
});

// --- 2. WORKSPACE INVITE LOOKUP & NON-ENUMERABILITY ---
test("Invite codes support single-doc get by signed-in user but deny listing", async () => {
  await seedWorkspaceWithOwnerAndMember();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await assertSucceeds(
    outsiderDb.collection("workspaceInvites").doc("LMB-84K2PQ").get()
  );
  await assertFails(outsiderDb.collection("workspaceInvites").get());
  await assertFails(
    outsiderDb.collection("workspaceInvites").doc("LMB-84K2PQ").update({
      workspaceName: "Hacked",
    })
  );
});

// --- 3. WORKSPACE CREATION, JOINING, MULTI-ADMIN CAP & ISOLATION ---
test("Owner can create workspace, invite, and primary admin member profile", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const ts = pastTime(5000);

  await assertSucceeds(
    ownerDb.collection("workspaces").doc("ws_new_1").set({
      name: "Tim Produk",
      joinCode: "LMB-NEW001",
      ownerUid: OWNER_UID,
      adminUids: [OWNER_UID],
      memberUids: [OWNER_UID],
      demoMode: false,
      webPortalUrl: "https://catatanlembur.vercel.app/?code=LMB-NEW001",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    ownerDb.collection("workspaceInvites").doc("LMB-NEW001").set({
      workspaceId: "ws_new_1",
      workspaceName: "Tim Produk",
      joinCode: "LMB-NEW001",
      ownerUid: OWNER_UID,
      createdAt: ts,
    })
  );

  await assertSucceeds(
    ownerDb
      .collection("workspaces")
      .doc("ws_new_1")
      .collection("members")
      .doc(OWNER_UID)
      .set({
        workspaceId: "ws_new_1",
        userId: OWNER_UID,
        fullName: "Alice Utama",
        division: "Manajemen",
        role: "PRIMARY_ADMIN",
        pinHash: "",
        active: true,
        memberUids: [OWNER_UID],
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Reject ghost field ("id" or unknown key)
  await assertFails(
    ownerDb.collection("workspaces").doc("ws_bad").set({
      id: "ws_bad",
      name: "Bad WS",
      joinCode: "LMB-BAD001",
      ownerUid: OWNER_UID,
      adminUids: [OWNER_UID],
      memberUids: [OWNER_UID],
      demoMode: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject future timestamp
  await assertFails(
    ownerDb.collection("workspaces").doc("ws_future").set({
      name: "Future WS",
      joinCode: "LMB-FUT001",
      ownerUid: OWNER_UID,
      adminUids: [OWNER_UID],
      memberUids: [OWNER_UID],
      demoMode: false,
      createdAt: futureTime(),
      updatedAt: futureTime(),
    })
  );
});

test("Outsider can join via valid self-join action as MEMBER only (no privilege escalation)", async () => {
  await seedWorkspaceWithOwnerAndMember();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const ts = pastTime(2000);

  // Outsider cannot read workspace before joining
  await assertFails(outsiderDb.collection("workspaces").doc("ws_main").get());

  // Outsider cannot add themselves to adminUids during join
  await assertFails(
    outsiderDb.collection("workspaces").doc("ws_main").update({
      memberUids: [OWNER_UID, ADMIN_UID, MEMBER_UID, OUTSIDER_UID],
      adminUids: [OWNER_UID, ADMIN_UID, OUTSIDER_UID],
      updatedAt: ts,
    })
  );

  // Valid self-join appending only own UID to memberUids succeeds
  await assertSucceeds(
    outsiderDb.collection("workspaces").doc("ws_main").update({
      memberUids: [OWNER_UID, ADMIN_UID, MEMBER_UID, OUTSIDER_UID],
      updatedAt: ts,
    })
  );

  // Outsider cannot self-assign ADMIN role in members subcollection
  await assertFails(
    outsiderDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("members")
      .doc(OUTSIDER_UID)
      .set({
        workspaceId: "ws_main",
        userId: OUTSIDER_UID,
        fullName: "Deni Hacker",
        division: "QA",
        role: "ADMIN",
        pinHash: "b".repeat(64),
        active: true,
        memberUids: [OWNER_UID, ADMIN_UID, MEMBER_UID, OUTSIDER_UID],
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Valid MEMBER profile creation succeeds
  await assertSucceeds(
    outsiderDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("members")
      .doc(OUTSIDER_UID)
      .set({
        workspaceId: "ws_main",
        userId: OUTSIDER_UID,
        fullName: "Deni Pratama",
        division: "QA Engineer",
        role: "MEMBER",
        pinHash: "b".repeat(64),
        active: true,
        memberUids: [OWNER_UID, ADMIN_UID, MEMBER_UID, OUTSIDER_UID],
        createdAt: ts,
        updatedAt: ts,
      })
  );
});

test("Multi-admin management enforces max 10 admins and owner-only role updates", async () => {
  await seedWorkspaceWithOwnerAndMember();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const ts = pastTime(1000);

  // Promoting up to 10 admins succeeds
  const tenAdmins = [
    OWNER_UID,
    ADMIN_UID,
    "a3",
    "a4",
    "a5",
    "a6",
    "a7",
    "a8",
    "a9",
    "a10",
  ];
  await assertSucceeds(
    ownerDb.collection("workspaces").doc("ws_main").update({
      adminUids: tenAdmins,
      updatedAt: ts,
    })
  );

  // Exceeding 10 admins (11 admins) fails
  await assertFails(
    ownerDb.collection("workspaces").doc("ws_main").update({
      adminUids: [...tenAdmins, "a11"],
      updatedAt: ts,
    })
  );

  // Regular member cannot escalate own role in members doc
  await assertFails(
    memberDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("members")
      .doc(MEMBER_UID)
      .update({
        role: "ADMIN",
        updatedAt: ts,
      })
  );
});

// --- 4. OVERTIME SUBMISSION, EDITING, TERMINAL LOCKING & ADMIN APPROVAL ---
test("Member can submit, edit, and cancel PENDING overtime; locked after Admin approves or rejects", async () => {
  await seedWorkspaceWithOwnerAndMember(false);
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const ts = pastTime(3000);

  // Member cannot self-approve on create
  await assertFails(
    memberDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("overtimeEntries")
      .doc("ot_cheat")
      .set({
        workspaceId: "ws_main",
        userId: MEMBER_UID,
        memberId: MEMBER_UID,
        memberName: "Citra Dewi",
        memberDivision: "Backend Engineering",
        dateIso: "2026-11-25",
        startTime: "22:00",
        endTime: "02:00",
        durationMinutes: 240,
        overnight: true,
        notes: "Deploy rilis produksi",
        status: "APPROVED",
        memberUids: [OWNER_UID, ADMIN_UID, MEMBER_UID],
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Valid PENDING overtime creation (cross-midnight 22:00 -> 02:00 = 240 min)
  const otRef = memberDb
    .collection("workspaces")
    .doc("ws_main")
    .collection("overtimeEntries")
    .doc("ot_1");

  await assertSucceeds(
    otRef.set({
      workspaceId: "ws_main",
      userId: MEMBER_UID,
      memberId: MEMBER_UID,
      memberName: "Citra Dewi",
      memberDivision: "Backend Engineering",
      dateIso: "2026-11-25",
      startTime: "22:00",
      endTime: "02:00",
      durationMinutes: 240,
      overnight: true,
      notes: "Deploy rilis produksi dan monitoring",
      status: "PENDING",
      memberUids: [OWNER_UID, ADMIN_UID, MEMBER_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Member can edit own PENDING entry
  await assertSucceeds(
    otRef.update({
      notes: "Deploy rilis produksi v2.4 + verifikasi database",
      durationMinutes: 270,
      endTime: "02:30",
      updatedAt: pastTime(2000),
    })
  );

  // Member cannot approve their own entry
  await assertFails(
    otRef.update({
      status: "APPROVED",
      reviewedByUid: MEMBER_UID,
      reviewedByName: "Citra Dewi",
      reviewedAt: pastTime(1500),
      updatedAt: pastTime(1500),
    })
  );

  // Co-Admin can approve PENDING entry
  const adminOtRef = adminDb
    .collection("workspaces")
    .doc("ws_main")
    .collection("overtimeEntries")
    .doc("ot_1");

  await assertSucceeds(
    adminOtRef.update({
      status: "APPROVED",
      reviewedByUid: ADMIN_UID,
      reviewedByName: "Budi Santoso",
      approvedByName: "Budi Santoso",
      approvedByEmail: "budi.santoso@gmail.com",
      approvedAt: pastTime(1000),
      reviewedAt: pastTime(1000),
      updatedAt: pastTime(1000),
    })
  );

  // Terminal lock: member can no longer edit or delete APPROVED entry
  await assertFails(
    otRef.update({
      notes: "Edit setelah disetujui",
      updatedAt: pastTime(500),
    })
  );
  await assertFails(otRef.delete());
});

test("Admin rejection requires rejectionReason and member can delete PENDING entry", async () => {
  await seedWorkspaceWithOwnerAndMember(false);
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const ts = pastTime(4000);

  const ot2 = memberDb
    .collection("workspaces")
    .doc("ws_main")
    .collection("overtimeEntries")
    .doc("ot_2");

  await assertSucceeds(
    ot2.set({
      workspaceId: "ws_main",
      userId: MEMBER_UID,
      memberId: MEMBER_UID,
      memberName: "Citra Dewi",
      memberDivision: "Backend Engineering",
      dateIso: "2026-11-24",
      startTime: "18:00",
      endTime: "20:00",
      durationMinutes: 120,
      overnight: false,
      notes: "Perbaikan bug laporan",
      status: "PENDING",
      memberUids: [OWNER_UID, ADMIN_UID, MEMBER_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Rejecting without rejectionReason fails
  await assertFails(
    adminDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("overtimeEntries")
      .doc("ot_2")
      .update({
        status: "REJECTED",
        reviewedByUid: ADMIN_UID,
        reviewedByName: "Budi Santoso",
        reviewedAt: pastTime(1000),
        updatedAt: pastTime(1000),
      })
  );

  // Rejecting with reason succeeds
  await assertSucceeds(
    adminDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("overtimeEntries")
      .doc("ot_2")
      .update({
        status: "REJECTED",
        reviewedByUid: ADMIN_UID,
        reviewedByName: "Budi Santoso",
        approvedByName: "Budi Santoso",
        approvedByEmail: "budi.santoso@gmail.com",
        approvedAt: pastTime(1000),
        rejectionReason: "Belum ada konfirmasi tiket sprint",
        reviewedAt: pastTime(1000),
        updatedAt: pastTime(1000),
      })
  );

  // Pending entry can be cancelled (deleted) by member
  const ot3 = memberDb
    .collection("workspaces")
    .doc("ws_main")
    .collection("overtimeEntries")
    .doc("ot_3");
  await assertSucceeds(
    ot3.set({
      workspaceId: "ws_main",
      userId: MEMBER_UID,
      memberId: MEMBER_UID,
      memberName: "Citra Dewi",
      memberDivision: "Backend Engineering",
      dateIso: "2026-11-25",
      startTime: "17:30",
      endTime: "19:30",
      durationMinutes: 120,
      overnight: false,
      notes: "Sinkronisasi data",
      status: "PENDING",
      memberUids: [OWNER_UID, ADMIN_UID, MEMBER_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(ot3.delete());
});

// --- 5. CLIENT QUERY ALIGNMENT (RULES ARE NOT FILTERS) ---
test("Filtered Kotlin queries succeed; unfiltered list queries fail", async () => {
  await seedWorkspaceWithOwnerAndMember();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  // Matches Kotlin: db.collection("workspaces").whereArrayContains("memberUids", uid)
  await assertSucceeds(
    memberDb
      .collection("workspaces")
      .where("memberUids", "array-contains", MEMBER_UID)
      .get()
  );
  // Unfiltered fails
  await assertFails(memberDb.collection("workspaces").get());

  // Matches Kotlin: members.whereArrayContains("memberUids", uid)
  await assertSucceeds(
    memberDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("members")
      .where("memberUids", "array-contains", MEMBER_UID)
      .get()
  );
  // Unfiltered fails
  await assertFails(
    memberDb.collection("workspaces").doc("ws_main").collection("members").get()
  );

  // Matches Kotlin: overtimeEntries.whereArrayContains("memberUids", uid)
  await assertSucceeds(
    memberDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("overtimeEntries")
      .where("memberUids", "array-contains", MEMBER_UID)
      .get()
  );
  // Outsider query trying to spoof member's UID fails
  await assertFails(
    outsiderDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("overtimeEntries")
      .where("memberUids", "array-contains", MEMBER_UID)
      .get()
  );
});

// --- 6. OPTIONAL HOURLY RATE RBAC & VALIDATION BOUNDS ---
test("Admins can set team defaultHourlyRate and per-member hourlyRate; members can only edit own rate", async () => {
  await seedWorkspaceWithOwnerAndMember();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const ts = pastTime(1000);

  // Admin sets team default hourly rate (Rp 50.000)
  await assertSucceeds(
    adminDb.collection("workspaces").doc("ws_main").update({
      defaultHourlyRate: 50000,
      updatedAt: ts,
    })
  );

  // Regular member cannot change team default hourly rate
  await assertFails(
    memberDb.collection("workspaces").doc("ws_main").update({
      defaultHourlyRate: 999999,
      updatedAt: ts,
    })
  );

  // Negative hourly rate rejected
  await assertFails(
    ownerDb.collection("workspaces").doc("ws_main").update({
      defaultHourlyRate: -1000,
      updatedAt: ts,
    })
  );

  // Member updates own hourlyRate (Rp 65.000) on existing doc without hourlyRate field
  await assertSucceeds(
    memberDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("members")
      .doc(MEMBER_UID)
      .update({
        hourlyRate: 65000,
        updatedAt: ts,
      })
  );

  // Member cannot escalate role while updating own hourlyRate
  await assertFails(
    memberDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("members")
      .doc(MEMBER_UID)
      .update({
        hourlyRate: 70000,
        role: "ADMIN",
        updatedAt: ts,
      })
  );

  // Co-Admin sets custom hourly rate for a specific member (Rp 75.000)
  await assertSucceeds(
    adminDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("members")
      .doc(MEMBER_UID)
      .update({
        hourlyRate: 75000,
        updatedAt: ts,
      })
  );

  // Member cannot edit another member's hourlyRate
  await assertFails(
    memberDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("members")
      .doc(OWNER_UID)
      .update({
        hourlyRate: 10000,
        updatedAt: ts,
      })
  );
});

// --- 7. PENDING MEMBER & CANDIDATE ADMIN ONBOARDING, TIERED RATES, AND PEER-ADMIN OVERTIME APPROVAL ---
test("Pending member / candidate admin onboarding, co-admin approval, and max 10 admin cap work securely", async () => {
  await seedWorkspaceWithOwnerAndMember();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const candidateDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const ts = pastTime(1500);

  // Candidate joins workspace memberUids
  await assertSucceeds(
    candidateDb.collection("workspaces").doc("ws_main").update({
      memberUids: [OWNER_UID, ADMIN_UID, MEMBER_UID, OUTSIDER_UID],
      updatedAt: ts,
    })
  );

  // Candidate cannot directly create APPROVED ADMIN profile
  await assertFails(
    candidateDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("members")
      .doc(OUTSIDER_UID)
      .set({
        workspaceId: "ws_main",
        userId: OUTSIDER_UID,
        fullName: "Deni Calon Admin",
        division: "Operasional",
        role: "ADMIN",
        requestedRole: "ADMIN",
        membershipStatus: "APPROVED",
        pinHash: "",
        active: true,
        memberUids: [OWNER_UID, ADMIN_UID, MEMBER_UID, OUTSIDER_UID],
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Candidate creates PENDING profile requesting ADMIN
  const candMemberRef = candidateDb
    .collection("workspaces")
    .doc("ws_main")
    .collection("members")
    .doc(OUTSIDER_UID);

  await assertSucceeds(
    candMemberRef.set({
      workspaceId: "ws_main",
      userId: OUTSIDER_UID,
      fullName: "Deni Calon Admin",
      division: "Operasional",
      role: "MEMBER",
      requestedRole: "ADMIN",
      membershipStatus: "PENDING",
      pinHash: "",
      active: false,
      memberUids: [OWNER_UID, ADMIN_UID, MEMBER_UID, OUTSIDER_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Candidate cannot self-approve
  await assertFails(
    candMemberRef.update({
      membershipStatus: "APPROVED",
      active: true,
      role: "ADMIN",
      updatedAt: pastTime(500),
    })
  );

  // Co-Admin approves candidate into adminUids (total 3 <= 10) and updates invite adminCount
  await assertSucceeds(
    adminDb.collection("workspaces").doc("ws_main").update({
      adminUids: [OWNER_UID, ADMIN_UID, OUTSIDER_UID],
      updatedAt: pastTime(800),
    })
  );
  await assertSucceeds(
    adminDb.collection("workspaceInvites").doc("LMB-84K2PQ").update({
      adminCount: 3,
    })
  );
  await assertSucceeds(
    adminDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("members")
      .doc(OUTSIDER_UID)
      .update({
        membershipStatus: "APPROVED",
        active: true,
        role: "ADMIN",
        reviewedByUid: ADMIN_UID,
        reviewedByName: "Budi Santoso",
        approvedByName: "Budi Santoso",
        approvedByEmail: "budi.santoso@gmail.com",
        approvedAt: pastTime(700),
        updatedAt: pastTime(700),
      })
  );

  // Co-Admin cannot push adminUids past 10
  await assertFails(
    adminDb.collection("workspaces").doc("ws_main").update({
      adminUids: [
        OWNER_UID,
        ADMIN_UID,
        OUTSIDER_UID,
        "a4",
        "a5",
        "a6",
        "a7",
        "a8",
        "a9",
        "a10",
        "a11",
      ],
      updatedAt: pastTime(400),
    })
  );
});

test("Admins can configure flat & tiered overtime rates and peer-admin approval applies to multi-admin overtime", async () => {
  await seedWorkspaceWithOwnerAndMember(false);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const ts = pastTime(2500);

  // Admin enables tiered rate calculation
  await assertSucceeds(
    adminDb.collection("workspaces").doc("ws_main").update({
      rateEnabled: true,
      rateMode: "TIERED",
      defaultHourlyRate: 25000,
      tier1HourlyRate: 20000,
      tier2HourlyRate: 30000,
      tier3PlusHourlyRate: 40000,
      updatedAt: ts,
    })
  );

  // Invalid rateMode rejected
  await assertFails(
    adminDb.collection("workspaces").doc("ws_main").update({
      rateMode: "INVALID_MODE",
      updatedAt: ts,
    })
  );

  // Member cannot alter rate settings
  await assertFails(
    memberDb.collection("workspaces").doc("ws_main").update({
      rateEnabled: false,
      updatedAt: ts,
    })
  );

  // Owner (one of 2 admins) submits overtime
  const adminOtRef = ownerDb
    .collection("workspaces")
    .doc("ws_main")
    .collection("overtimeEntries")
    .doc("ot_owner_1");

  await assertSucceeds(
    adminOtRef.set({
      workspaceId: "ws_main",
      userId: OWNER_UID,
      memberId: OWNER_UID,
      memberName: "Alice Utama",
      memberDivision: "HR & Operations",
      submitterRole: "PRIMARY_ADMIN",
      dateIso: "2026-11-26",
      startTime: "18:00",
      endTime: "21:00",
      durationMinutes: 180,
      overnight: false,
      notes: "Audit penggajian bulanan",
      status: "PENDING",
      memberUids: [OWNER_UID, ADMIN_UID, MEMBER_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // In a multi-admin team (adminUids = 2, demoMode = false), Owner cannot self-approve own overtime
  await assertFails(
    adminOtRef.update({
      status: "APPROVED",
      reviewedByUid: OWNER_UID,
      reviewedByName: "Alice Utama",
      reviewedAt: pastTime(500),
      updatedAt: pastTime(500),
    })
  );

  // Co-Admin can approve Owner's overtime
  await assertSucceeds(
    adminDb
      .collection("workspaces")
      .doc("ws_main")
      .collection("overtimeEntries")
      .doc("ot_owner_1")
      .update({
        status: "APPROVED",
        reviewedByUid: ADMIN_UID,
        reviewedByName: "Budi Santoso",
        approvedByName: "Budi Santoso",
        approvedByEmail: "budi.santoso@gmail.com",
        approvedAt: pastTime(400),
        reviewedAt: pastTime(400),
        updatedAt: pastTime(400),
      })
  );
});


