const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const STUDENT_A = "student_a_101";
const STUDENT_B = "student_b_202";
const ADMIN_UID = "admin_narayana";
const ADMIN_EMAIL = "narayananakka475@gmail.com";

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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("study_rooms").where("active", "==", true).get());
  await assertFails(unauthDb.collection("announcements").where("published", "==", true).get());
  await assertFails(
    unauthDb.collection("study_rooms").doc("room_ai403").set({
      title: "AI-403 DBMS",
      branchCode: "AI",
      curriculumCode: "C-23",
      semester: 4,
      subjectCode: "AI-403",
      description: "DBMS study group",
      createdBy: STUDENT_A,
      memberCount: 1,
      active: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Students cannot self-promote to /admins", async () => {
  const studentDb = testEnv.authenticatedContext(STUDENT_A, {
    email: "student@example.com",
    email_verified: true,
  }).firestore();
  await assertFails(
    studentDb.collection("admins").doc(STUDENT_A).set({
      email: "student@example.com",
      role: "ADMIN",
      createdAt: pastDate(),
    })
  );
});

test("Spoofed unverified admin email is rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofDb.collection("announcements").doc("ann_1").set({
      title: "Fake Notice",
      body: "Spoofed",
      branchCode: "AI",
      curriculumCode: "C-23",
      authorId: "spoof_uid",
      published: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Study rooms & messages: Kotlin-aligned create, query, partial update, flag, and block", async () => {
  const studentADb = testEnv.authenticatedContext(STUDENT_A, {
    email: "a@example.com",
    email_verified: true,
  }).firestore();
  const studentBDb = testEnv.authenticatedContext(STUDENT_B, {
    email: "b@example.com",
    email_verified: true,
  }).firestore();

  const ts = pastDate(10000);
  // Create study room (no @DocumentId `id` field)
  await assertSucceeds(
    studentADb.collection("study_rooms").doc("room_ai403").set({
      title: "AI-403 DBMS Study Group",
      branchCode: "AI",
      curriculumCode: "C-23",
      semester: 4,
      subjectCode: "AI-403",
      description: "Normalization, SQL & Transactions",
      createdBy: STUDENT_A,
      memberCount: 1,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Ghost field rejected
  await assertFails(
    studentADb.collection("study_rooms").doc("room_ghost").set({
      id: "room_ghost",
      title: "Ghost",
      branchCode: "AI",
      curriculumCode: "C-23",
      semester: 4,
      subjectCode: "AI-403",
      description: "Invalid",
      createdBy: STUDENT_A,
      memberCount: 1,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered query succeeds, unfiltered fails
  await assertSucceeds(
    studentBDb.collection("study_rooms").where("active", "==", true).get()
  );
  await assertFails(studentBDb.collection("study_rooms").get());

  // Post discussion message
  await assertSucceeds(
    studentADb.collection("study_rooms").doc("room_ai403").collection("messages").doc("msg_1").set({
      roomId: "room_ai403",
      senderId: STUDENT_A,
      senderName: "Kiran",
      branchCode: "AI",
      messageType: "QUESTION",
      body: "Can someone explain 3NF with an example?",
      flagged: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Non-admin cannot post ANNOUNCEMENT
  await assertFails(
    studentADb.collection("study_rooms").doc("room_ai403").collection("messages").doc("msg_ann").set({
      roomId: "room_ai403",
      senderId: STUDENT_A,
      senderName: "Kiran",
      branchCode: "AI",
      messageType: "ANNOUNCEMENT",
      body: "Fake official notice",
      flagged: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student B can query unflagged messages, cannot edit Student A's body, can flag
  await assertSucceeds(
    studentBDb.collection("study_rooms").doc("room_ai403").collection("messages")
      .where("flagged", "==", false).get()
  );
  await assertFails(
    studentBDb.collection("study_rooms").doc("room_ai403").collection("messages").doc("msg_1")
      .update({ body: "Tampered", updatedAt: pastDate() })
  );
  await assertSucceeds(
    studentBDb.collection("study_rooms").doc("room_ai403").collection("messages").doc("msg_1")
      .update({ flagged: true, updatedAt: pastDate() })
  );

  // Student B can report & block Student A, scoped to Student B
  await assertSucceeds(
    studentBDb.collection("content_reports").doc("rep_1").set({
      reporterId: STUDENT_B,
      roomId: "room_ai403",
      messageId: "msg_1",
      targetUserId: STUDENT_A,
      reason: "Off-topic spam",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    studentBDb.collection("users").doc(STUDENT_B).collection("blocked_users").doc(STUDENT_A).set({
      blockedUserId: STUDENT_A,
      reason: "Muted",
      createdAt: ts,
    })
  );
  await assertFails(
    studentADb.collection("users").doc(STUDENT_B).collection("blocked_users").get()
  );
});

test("Verified Admin can publish announcements while students cannot", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_A, {
    email: "a@example.com",
    email_verified: true,
  }).firestore();

  const ts = pastDate(5000);
  await assertFails(
    studentDb.collection("announcements").doc("ann_1").set({
      title: "Student Notice",
      body: "Not allowed",
      branchCode: "AI",
      curriculumCode: "C-23",
      authorId: STUDENT_A,
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("announcements").doc("ann_1").set({
      title: "AI-403 DBMS Notes Published",
      body: "Unit 1 to 3 notes are now available.",
      branchCode: "AI",
      curriculumCode: "C-23",
      authorId: ADMIN_UID,
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    studentDb.collection("announcements").where("published", "==", true).get()
  );
});
