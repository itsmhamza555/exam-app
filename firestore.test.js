const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const TEACHER_UID = "teacher_hamza";
const TEACHER_EMAIL = "itsmhamza555@gmail.com";
const STUDENT_A_UID = "student_alice";
const STUDENT_B_UID = "student_bob";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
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

function teacherDb() {
  return testEnv
    .authenticatedContext(TEACHER_UID, {
      email: TEACHER_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function spoofedTeacherDb() {
  return testEnv
    .authenticatedContext("spoof_uid", {
      email: TEACHER_EMAIL,
      email_verified: false,
    })
    .firestore();
}

function studentDb(uid) {
  return testEnv
    .authenticatedContext(uid, {
      email: `${uid}@student.edu`,
      email_verified: true,
    })
    .firestore();
}

test("Unauthenticated user cannot read or write exams, profiles, or submissions", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("exams").where("published", "==", true).get());
  await assertFails(unauth.collection("submissions").get());
  await assertFails(unauth.collection("users").doc(STUDENT_A_UID).get());
});

test("Email spoofing with unverified email cannot gain teacher permissions", async () => {
  const spoofDb = spoofedTeacherDb();
  const now = pastTime();
  await assertFails(
    spoofDb.collection("exams").doc("exam_spoof").set({
      teacherId: "spoof_uid",
      teacherEmail: TEACHER_EMAIL,
      title: "Spoofed Exam",
      pdfFileName: "spoof.pdf",
      pdfPageCount: 5,
      difficulty: "Medium",
      questionStyle: "Mixed",
      durationMinutes: 10,
      questionCount: 0,
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Teacher creates exam and questions atomically; students can read published exams but cannot create or edit", async () => {
  const tDb = teacherDb();
  const now = pastTime();

  const batch = tDb.batch();
  const examRef = tDb.collection("exams").doc("exam_1");
  batch.set(examRef, {
    teacherId: TEACHER_UID,
    teacherEmail: TEACHER_EMAIL,
    title: "Physics Midterm",
    pdfFileName: "physics_ch3.pdf",
    pdfPageCount: 12,
    difficulty: "Medium",
    questionStyle: "Multiple Choice",
    durationMinutes: 15,
    questionCount: 1,
    published: true,
    createdAt: now,
    updatedAt: now,
  });
  batch.set(examRef.collection("questions").doc("q_1"), {
    examId: "exam_1",
    teacherId: TEACHER_UID,
    orderIndex: 0,
    prompt: "What is Newton's second law?",
    options: ["F = ma", "E = mc^2", "V = IR", "P = IV"],
    correctIndex: 0,
    explanation: "Force equals mass times acceleration.",
    published: true,
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  const sDb = studentDb(STUDENT_A_UID);
  // Student filtered queries succeed
  await assertSucceeds(sDb.collection("exams").where("published", "==", true).get());
  await assertSucceeds(
    sDb.collection("exams").doc("exam_1").collection("questions").where("published", "==", true).get()
  );

  // Student unfiltered query fails
  await assertFails(sDb.collection("exams").get());

  // Student cannot create or modify exams or add/delete questions
  await assertFails(
    sDb.collection("exams").doc("exam_student").set({
      teacherId: STUDENT_A_UID,
      teacherEmail: "student@student.edu",
      title: "Illegal Student Exam",
      pdfFileName: "cheat.pdf",
      pdfPageCount: 2,
      difficulty: "Easy",
      questionStyle: "Mixed",
      durationMinutes: 5,
      questionCount: 0,
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    sDb.collection("exams").doc("exam_1").collection("questions").doc("q_student").set({
      examId: "exam_1",
      teacherId: STUDENT_A_UID,
      orderIndex: 1,
      prompt: "Illegal student question?",
      options: ["Yes", "No"],
      correctIndex: 0,
      explanation: "",
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    sDb.collection("exams").doc("exam_1").update({ title: "Hijacked", updatedAt: pastTime(500) })
  );
  await assertFails(
    sDb.collection("exams").doc("exam_1").collection("questions").doc("q_1").delete()
  );

  // Mixed-case verified teacher email retains full teacher access
  const mixedCaseTeacherDb = testEnv
    .authenticatedContext("teacher_mixed", {
      email: "Itsmhamza555@gmail.com",
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(
    mixedCaseTeacherDb.collection("exams").doc("exam_1").collection("questions").doc("q_2").set({
      examId: "exam_1",
      teacherId: "teacher_mixed",
      orderIndex: 1,
      prompt: "Added by teacher?",
      options: ["Yes", "No"],
      correctIndex: 0,
      explanation: "Verified teacher",
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Student profile prevents role escalation and isolates PII", async () => {
  const sA = studentDb(STUDENT_A_UID);
  const sB = studentDb(STUDENT_B_UID);
  const now = pastTime();

  // Cannot self-assign teacher role
  await assertFails(
    sA.collection("users").doc(STUDENT_A_UID).set({
      userId: STUDENT_A_UID,
      fullName: "Alice",
      rollNumber: "101",
      email: "alice@student.edu",
      role: "teacher",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid student profile creation
  await assertSucceeds(
    sA.collection("users").doc(STUDENT_A_UID).set({
      userId: STUDENT_A_UID,
      fullName: "Alice Smith",
      rollNumber: "CS-101",
      email: "alice@student.edu",
      role: "student",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cannot escalate role on update
  await assertFails(
    sA.collection("users").doc(STUDENT_A_UID).update({
      role: "teacher",
      updatedAt: pastTime(500),
    })
  );

  // Student B cannot read Student A's profile or list users
  await assertFails(sB.collection("users").doc(STUDENT_A_UID).get());
  await assertFails(sB.collection("users").get());

  // Teacher can read student profiles
  const tDb = teacherDb();
  await assertSucceeds(tDb.collection("users").get());
});

test("Student submits exam result with name and roll number; teacher sees all results; students see only own", async () => {
  const tDb = teacherDb();
  const now = pastTime(5000);

  await assertSucceeds(
    tDb.collection("exams").doc("exam_bio").set({
      teacherId: TEACHER_UID,
      teacherEmail: TEACHER_EMAIL,
      title: "Biology Quiz",
      pdfFileName: "bio.pdf",
      pdfPageCount: 8,
      difficulty: "Easy",
      questionStyle: "Multiple Choice",
      durationMinutes: 10,
      questionCount: 1,
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  const sA = studentDb(STUDENT_A_UID);
  const sB = studentDb(STUDENT_B_UID);

  // Student A submits valid result
  await assertSucceeds(
    sA.collection("submissions").doc("sub_alice_1").set({
      userId: STUDENT_A_UID,
      studentName: "Alice Smith",
      rollNumber: "CS-101",
      studentEmail: "alice@student.edu",
      examId: "exam_bio",
      examTitle: "Biology Quiz",
      score: 1,
      totalQuestions: 1,
      percentage: 100,
      gradeLetter: "A",
      passed: true,
      elapsedSeconds: 42,
      autoSubmittedByTimer: false,
      answers: [
        {
          questionId: "q_1",
          questionPrompt: "Sample?",
          options: ["A", "B"],
          selectedIndex: 0,
          correctIndex: 0,
          explanation: "A",
        },
      ],
      submittedAt: pastTime(1000),
    })
  );

  // Student A cannot tamper with score after submitting
  await assertFails(
    sA.collection("submissions").doc("sub_alice_1").update({ score: 999 })
  );

  // Student B cannot submit under Alice's UID or read Alice's submission or list all submissions
  await assertFails(
    sB.collection("submissions").doc("sub_forged").set({
      userId: STUDENT_A_UID,
      studentName: "Alice",
      rollNumber: "CS-101",
      studentEmail: "alice@student.edu",
      examId: "exam_bio",
      examTitle: "Biology Quiz",
      score: 0,
      totalQuestions: 1,
      percentage: 0,
      gradeLetter: "F",
      passed: false,
      elapsedSeconds: 5,
      autoSubmittedByTimer: false,
      answers: [],
      submittedAt: pastTime(500),
    })
  );
  await assertFails(sB.collection("submissions").doc("sub_alice_1").get());
  await assertFails(sB.collection("submissions").get());

  // Student A can query their own submissions
  await assertSucceeds(sA.collection("submissions").where("userId", "==", STUDENT_A_UID).get());

  // Teacher can list ALL student submissions
  await assertSucceeds(tDb.collection("submissions").get());

  // Reject future timestamp & ghost field
  await assertFails(
    sB.collection("submissions").doc("sub_future").set({
      userId: STUDENT_B_UID,
      studentName: "Bob",
      rollNumber: "CS-102",
      studentEmail: "bob@student.edu",
      examId: "exam_bio",
      examTitle: "Biology Quiz",
      score: 1,
      totalQuestions: 1,
      percentage: 100,
      gradeLetter: "A",
      passed: true,
      elapsedSeconds: 20,
      autoSubmittedByTimer: false,
      answers: [],
      submittedAt: new Date(Date.now() + 60000),
      ghostField: "hack",
    })
  );
});
