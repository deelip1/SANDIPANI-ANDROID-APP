const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "principal_uid_1";
const ADMIN_UID = "admin_uid_1";
const TEACHER1_UID = "teacher_incharge_1";
const TEACHER2_UID = "teacher_incharge_2";
const CLASS_TEACHER_UID = "class_teacher_3";
const SUBJECT_TEACHER_UID = "subject_teacher_4";
const BUS_INCHARGE_UID = "bus_incharge_uid_1";
const DRIVER_UID = "driver_uid_1";
const CONDUCTOR_UID = "conductor_uid_1";
const OUTSIDER_UID = "outsider_uid_999";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validSchoolSettingsPayload(now) {
  return {
    ownerId: OWNER_UID,
    authorizedUids: [
      OWNER_UID,
      TEACHER1_UID,
      TEACHER2_UID,
      CLASS_TEACHER_UID,
      DRIVER_UID,
      CONDUCTOR_UID,
    ],
    roleByUid: {
      [OWNER_UID]: "PRINCIPAL",
      [TEACHER1_UID]: "TEACHER",
      [TEACHER2_UID]: "TEACHER",
      [CLASS_TEACHER_UID]: "TEACHER",
      [DRIVER_UID]: "DRIVER",
      [CONDUCTOR_UID]: "CONDUCTOR",
    },
    schoolName: "Sandipani Vidyalaya Shajapur",
    academicSession: "2026-27",
    teacherCanAddStudent: true,
    teacherCanDeleteStudent: false,
    teacherCanEditBasicInfo: true,
    teacherCanEditContactAddress: true,
    teacherCanEditGovernmentIds: false,
    teacherCanEditAcademicTransport: true,
    teacherCanUploadPhotoDocs: true,
    teacherCanMarkAttendance: true,
    teacherCanExportReports: true,
    createdAt: now,
    updatedAt: now,
  };
}

function validBusRoutePayload(now) {
  return {
    ownerId: OWNER_UID,
    authorizedUids: [
      OWNER_UID,
      TEACHER1_UID,
      TEACHER2_UID,
      CLASS_TEACHER_UID,
      DRIVER_UID,
      CONDUCTOR_UID,
    ],
    routeNo: "Route-01",
    routeName: "Shajapur - Maksi Road",
    busNumber: "MP-42-P-1024",
    stops: "AB Road, Tanki Chauraha, Maksi",
    routeWaypoints: [],
    driverName: "Ramesh Patidar",
    driverMobile: "9826011111",
    driverUid: DRIVER_UID,
    driverStaffId: "DRV-1042",
    conductorName: "Suresh Verma",
    conductorMobile: "9826022222",
    conductorUid: CONDUCTOR_UID,
    conductorStaffId: "CND-2041",
    inchargeTeacherName: "Sunita Sharma",
    inchargeTeacherMobile: "9826033333",
    inchargeTeacherUid: TEACHER1_UID,
    inchargeTeacherStaffId: "TCH-4821",
    inchargeTeacher2Name: "Rajesh Joshi",
    inchargeTeacher2Mobile: "9826044444",
    inchargeTeacher2Uid: TEACHER2_UID,
    inchargeTeacher2StaffId: "TCH-5910",
    active: true,
    createdAt: now,
    updatedAt: now,
  };
}

function validUserRolePayload(uid, role, now, overrides = {}) {
  return {
    uid,
    ownerId: OWNER_UID,
    email: `${uid}@school.edu`,
    displayName: `User ${uid}`,
    role,
    accountStatus: "APPROVED",
    isClassTeacher: false,
    classTeacherClass: "",
    classTeacherSection: "",
    assignedClasses: [],
    assignedSections: [],
    assignedClassSections: [],
    assignedBusRouteIds: [],
    assignedBusRouteNos: [],
    canMarkClassAttendance: false,
    canMarkBusAttendance: false,
    updatedByUid: OWNER_UID,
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

test("Unauthenticated users cannot read or write bus_routes, transport_attendance, or attendance_records", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("bus_routes").get());
  await assertFails(unauthDb.collection("transport_attendance").get());
  await assertFails(unauthDb.collection("attendance_records").get());
  await assertFails(
    unauthDb.collection("bus_routes").doc("route_1").set(validBusRoutePayload(now))
  );
});

test("Principal can create/update bus_routes with 2 Bus In-Charge Teachers and Teacher 2 has read access", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("school_settings")
      .doc(OWNER_UID)
      .set(validSchoolSettingsPayload(now));
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  await assertSucceeds(
    principalDb.collection("bus_routes").doc("route_1").set(validBusRoutePayload(now))
  );

  // Update Teacher 2 details + Unique Staff ID cleanly
  await assertSucceeds(
    principalDb.collection("bus_routes").doc("route_1").update({
      inchargeTeacher2Name: "Meena Verma",
      inchargeTeacher2Mobile: "9826055555",
      inchargeTeacher2Uid: TEACHER2_UID,
      inchargeTeacher2StaffId: "TCH-6102",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Staff profile with human-readable staffUniqueId succeeds
  const teacher1Db = testEnv.authenticatedContext(TEACHER1_UID).firestore();
  await assertSucceeds(
    teacher1Db.collection("staff_profiles").doc(TEACHER1_UID).set({
      userId: TEACHER1_UID,
      ownerId: OWNER_UID,
      staffUniqueId: "TCH-4821",
      displayName: "Sunita Sharma",
      email: "sunita@school.edu",
      role: "TEACHER",
      designation: "शिक्षक (Teacher)",
      assignedClass: "8",
      assignedSection: "A",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Teacher 2 can get and list the assigned route
  const teacher2Db = testEnv.authenticatedContext(TEACHER2_UID).firestore();
  await assertSucceeds(teacher2Db.collection("bus_routes").doc("route_1").get());
  await assertSucceeds(
    teacher2Db
      .collection("bus_routes")
      .where("inchargeTeacher2Uid", "==", TEACHER2_UID)
      .get()
  );

  // Teacher 2 cannot modify bus_routes (Admin/Principal only)
  await assertFails(
    teacher2Db.collection("bus_routes").doc("route_1").update({
      busNumber: "MP-42-P-9999",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Outsider cannot read bus_routes
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  await assertFails(outsiderDb.collection("bus_routes").doc("route_1").get());
});

test("Driver, Conductor, or Bus In-Charge Teacher 2 can save transport_attendance and Class Teacher can read it for cross-check", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb
      .collection("school_settings")
      .doc(OWNER_UID)
      .set(validSchoolSettingsPayload(now));
    await adminDb
      .collection("bus_routes")
      .doc("route_1")
      .set(validBusRoutePayload(now));
    await adminDb
      .collection("users")
      .doc(CLASS_TEACHER_UID)
      .set(
        validUserRolePayload(CLASS_TEACHER_UID, "TEACHER", now, {
          isClassTeacher: true,
          classTeacherClass: "8",
          classTeacherSection: "A",
          assignedClasses: ["8"],
          assignedSections: ["A"],
          assignedClassSections: ["8_A"],
          canMarkClassAttendance: true,
        })
      );
  });

  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const recordId = `${OWNER_UID}_2026-11-24_route_1_MORNING_PICKUP`;
  await assertSucceeds(
    driverDb.collection("transport_attendance").doc(recordId).set({
      ownerId: OWNER_UID,
      authorizedUids: [
        OWNER_UID,
        TEACHER1_UID,
        TEACHER2_UID,
        CLASS_TEACHER_UID,
        DRIVER_UID,
        CONDUCTOR_UID,
      ],
      dateIso: "2026-11-24",
      routeId: "route_1",
      routeNo: "Route-01",
      busNumber: "MP-42-P-1024",
      tripType: "MORNING_PICKUP",
      totalStudents: 2,
      boardedCount: 1,
      arrivedDroppedCount: 0,
      absentCount: 1,
      entries: { stu_1: "BOARDED", stu_2: "ABSENT" },
      entryTimestamps: { stu_1: "08:10 AM", stu_2: "08:10 AM" },
      markedByUid: DRIVER_UID,
      markedByName: "Ramesh Patidar",
      markedByRole: "DRIVER",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bus In-Charge Teacher 2 can also update transport_attendance (e.g. afternoon arrival/departure check)
  const teacher2Db = testEnv.authenticatedContext(TEACHER2_UID).firestore();
  await assertSucceeds(
    teacher2Db.collection("transport_attendance").doc(recordId).update({
      boardedCount: 0,
      arrivedDroppedCount: 1,
      absentCount: 1,
      entries: { stu_1: "ARRIVED_DROPPED", stu_2: "ABSENT" },
      entryTimestamps: { stu_1: "08:25 AM", stu_2: "08:10 AM" },
      markedByUid: TEACHER2_UID,
      markedByName: "Rajesh Joshi",
      markedByRole: "TEACHER",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Class teacher queries transport_attendance using authorizedUids to cross-check inside Teacher login
  const classTeacherDb = testEnv.authenticatedContext(CLASS_TEACHER_UID).firestore();
  await assertSucceeds(
    classTeacherDb
      .collection("transport_attendance")
      .where("authorizedUids", "array-contains", CLASS_TEACHER_UID)
      .get()
  );

  // Class teacher submits cross-checked class attendance record
  const attId = `${OWNER_UID}_2026-11-24_8_A`;
  await assertSucceeds(
    classTeacherDb.collection("attendance_records").doc(attId).set({
      ownerId: OWNER_UID,
      authorizedUids: [
        OWNER_UID,
        TEACHER1_UID,
        TEACHER2_UID,
        CLASS_TEACHER_UID,
        DRIVER_UID,
        CONDUCTOR_UID,
      ],
      dateIso: "2026-11-24",
      className: "8",
      section: "A",
      totalStudents: 2,
      presentCount: 1,
      absentCount: 1,
      leaveCount: 0,
      entries: { stu_1: "PRESENT", stu_2: "ABSENT" },
      markedByUid: CLASS_TEACHER_UID,
      markedByName: "Class Teacher",
      markedByRole: "TEACHER",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Outsider denied on transport_attendance and attendance_records
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  await assertFails(outsiderDb.collection("transport_attendance").doc(recordId).get());
  await assertFails(outsiderDb.collection("attendance_records").doc(attId).get());
});

test("Principal can register teachers in registered_users with unique Teacher ID + hashed password, email-verified teacher can read/link own record only, and role escalation/cross-user reads are denied", async () => {
  const now = new Date(Date.now() - 5000);
  const teacherEmail = "rajesh.sharma@school.edu";
  const otherEmail = "other.teacher@school.edu";
  const newTeacherUid = "new_teacher_uid_zero_uid_flow";
  const otherTeacherUid = "other_teacher_uid_2";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("school_settings")
      .doc(OWNER_UID)
      .set({
        ...validSchoolSettingsPayload(now),
        authorizedEmails: [teacherEmail],
        roleByEmail: { [teacherEmail]: "TEACHER" },
      });
  });

  const regPayload = {
    userId: "TCH-1001",
    ownerId: OWNER_UID,
    fullName: "Rajesh Sharma",
    email: teacherEmail,
    mobileNumber: "9826012345",
    role: "TEACHER",
    designation: "Maths Teacher",
    assignedClass: "8",
    assignedSection: "A",
    busRouteNo: "Route-01",
    passwordSalt: "a1b2c3d4e5f60718293a4b5c6d7e8f90",
    passwordHash: "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
    linkedAuthUid: "",
    active: true,
    createdByUid: OWNER_UID,
    createdByName: "Principal",
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated cannot read or create registered_users
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("registered_users").doc("TCH-1001").set(regPayload));
  await assertFails(unauthDb.collection("registered_users").get());

  // Principal can create registered_users keyed by Unique Teacher ID (no Firebase Auth UID needed!)
  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  await assertSucceeds(
    principalDb.collection("registered_users").doc("TCH-1001").set(regPayload)
  );

  // Principal can update authorizedEmails and roleByEmail on school_settings
  await assertSucceeds(
    principalDb.collection("school_settings").doc(OWNER_UID).update({
      authorizedEmails: [teacherEmail],
      roleByEmail: { [teacherEmail]: "TEACHER" },
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Email-verified teacher (NOT in authorizedUids yet!) can read their own registered_users record by email
  const verifiedTeacherDb = testEnv
    .authenticatedContext(newTeacherUid, {
      email: teacherEmail,
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(
    verifiedTeacherDb
      .collection("registered_users")
      .where("email", "==", teacherEmail)
      .get()
  );

  // Email-verified teacher can auto-link their own linkedAuthUid
  await assertSucceeds(
    verifiedTeacherDb.collection("registered_users").doc("TCH-1001").update({
      linkedAuthUid: newTeacherUid,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Email-verified teacher CANNOT self-escalate role to ADMIN or PRINCIPAL
  await assertFails(
    verifiedTeacherDb.collection("registered_users").doc("TCH-1001").update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Email-verified teacher can read school_settings via authorizedEmails without needing UID pre-added
  await assertSucceeds(
    verifiedTeacherDb
      .collection("school_settings")
      .where("authorizedEmails", "array-contains", teacherEmail)
      .get()
  );

  // Another teacher CANNOT read Rajesh's passwordHash / registered_users document
  const otherTeacherDb = testEnv
    .authenticatedContext(otherTeacherUid, {
      email: otherEmail,
      email_verified: true,
    })
    .firestore();
  await assertFails(otherTeacherDb.collection("registered_users").doc("TCH-1001").get());
  await assertFails(
    otherTeacherDb.collection("registered_users").doc("TCH-1002").set({
      ...regPayload,
      userId: "TCH-1002",
      createdByUid: otherTeacherUid,
    })
  );
});

test("Principal can manage class_teacher_assignments, attendance_delegations, teacher_subject_mappings, and timetable_entries; authorized teachers can read only and outsiders are denied", async () => {
  const now = new Date(Date.now() - 5000);
  const authorizedUids = [
    OWNER_UID,
    TEACHER1_UID,
    TEACHER2_UID,
    CLASS_TEACHER_UID,
    DRIVER_UID,
    CONDUCTOR_UID,
  ];
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("school_settings")
      .doc(OWNER_UID)
      .set(validSchoolSettingsPayload(now));
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const teacher1Db = testEnv.authenticatedContext(TEACHER1_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const assignmentPayload = {
    ownerId: OWNER_UID,
    authorizedUids,
    className: "8",
    section: "A",
    teacherUserId: "TCH-4821",
    teacherAuthUid: TEACHER1_UID,
    teacherName: "Sunita Sharma",
    teacherEmail: "sunita@school.edu",
    teacherMobile: "9826033333",
    active: true,
    assignedByUid: OWNER_UID,
    assignedByName: "Principal",
    createdAt: now,
    updatedAt: now,
  };

  const delegationPayload = {
    ownerId: OWNER_UID,
    authorizedUids,
    className: "8",
    section: "A",
    dateIso: "2026-11-26",
    endDateIso: "2026-11-27",
    absentTeacherUserId: "TCH-4821",
    absentTeacherName: "Sunita Sharma",
    substituteTeacherUserId: "TCH-5910",
    substituteTeacherAuthUid: TEACHER2_UID,
    substituteTeacherName: "Rajesh Joshi",
    substituteTeacherEmail: "rajesh@school.edu",
    reason: "Medical leave",
    active: true,
    grantedByUid: OWNER_UID,
    grantedByName: "Principal",
    createdAt: now,
    updatedAt: now,
  };

  const mappingPayload = {
    ownerId: OWNER_UID,
    authorizedUids,
    teacherUserId: "TCH-4821",
    teacherAuthUid: TEACHER1_UID,
    teacherName: "Sunita Sharma",
    teacherEmail: "sunita@school.edu",
    subjectName: "गणित (Mathematics)",
    className: "8",
    section: "A",
    periodsPerWeek: 6,
    active: true,
    createdByUid: OWNER_UID,
    createdAt: now,
    updatedAt: now,
  };

  const timetablePayload = {
    ownerId: OWNER_UID,
    authorizedUids,
    className: "8",
    section: "A",
    dayOfWeek: "MONDAY",
    periodNumber: 1,
    startTime: "08:00",
    endTime: "08:40",
    subjectName: "गणित (Mathematics)",
    teacherUserId: "TCH-4821",
    teacherAuthUid: TEACHER1_UID,
    teacherName: "Sunita Sharma",
    roomNo: "Room-108",
    createdByUid: OWNER_UID,
    createdAt: now,
    updatedAt: now,
  };

  // Principal can create all 4 collections
  await assertSucceeds(
    principalDb.collection("class_teacher_assignments").doc("asgn_8_A").set(assignmentPayload)
  );
  await assertSucceeds(
    principalDb.collection("attendance_delegations").doc("del_8_A_2026").set(delegationPayload)
  );
  await assertSucceeds(
    principalDb.collection("teacher_subject_mappings").doc("map_tch_math_8A").set(mappingPayload)
  );
  await assertSucceeds(
    principalDb.collection("timetable_entries").doc("tt_8A_MON_1").set(timetablePayload)
  );

  // Principal can update & revoke delegation
  await assertSucceeds(
    principalDb.collection("attendance_delegations").doc("del_8_A_2026").update({
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid timetable dayOfWeek rejected by rules
  await assertFails(
    principalDb.collection("timetable_entries").doc("tt_bad").set({
      ...timetablePayload,
      dayOfWeek: "SUNDAY",
    })
  );

  // Authorized teacher can read/list all 4 collections
  await assertSucceeds(
    teacher1Db
      .collection("class_teacher_assignments")
      .where("authorizedUids", "array-contains", TEACHER1_UID)
      .get()
  );
  await assertSucceeds(
    teacher1Db
      .collection("attendance_delegations")
      .where("authorizedUids", "array-contains", TEACHER1_UID)
      .get()
  );
  await assertSucceeds(
    teacher1Db
      .collection("teacher_subject_mappings")
      .where("authorizedUids", "array-contains", TEACHER1_UID)
      .get()
  );
  await assertSucceeds(
    teacher1Db
      .collection("timetable_entries")
      .where("authorizedUids", "array-contains", TEACHER1_UID)
      .get()
  );

  // Teacher CANNOT write/modify/delete any of the 4 Admin/Principal-only collections
  await assertFails(
    teacher1Db.collection("class_teacher_assignments").doc("asgn_9_A").set({
      ...assignmentPayload,
      className: "9",
      assignedByUid: TEACHER1_UID,
    })
  );
  await assertFails(
    teacher1Db.collection("attendance_delegations").doc("del_hack").set({
      ...delegationPayload,
      grantedByUid: TEACHER1_UID,
    })
  );
  await assertFails(
    teacher1Db.collection("teacher_subject_mappings").doc("map_hack").set({
      ...mappingPayload,
      createdByUid: TEACHER1_UID,
    })
  );
  await assertFails(
    teacher1Db.collection("timetable_entries").doc("tt_hack").set({
      ...timetablePayload,
      createdByUid: TEACHER1_UID,
    })
  );
  await assertFails(
    teacher1Db.collection("timetable_entries").doc("tt_8A_MON_1").delete()
  );

  // Outsider & Unauthenticated users are completely denied
  await assertFails(outsiderDb.collection("class_teacher_assignments").doc("asgn_8_A").get());
  await assertFails(outsiderDb.collection("attendance_delegations").doc("del_8_A_2026").get());
  await assertFails(outsiderDb.collection("teacher_subject_mappings").doc("map_tch_math_8A").get());
  await assertFails(outsiderDb.collection("timetable_entries").doc("tt_8A_MON_1").get());
  await assertFails(unauthDb.collection("timetable_entries").get());
});

test("Class Teacher can store valid class_whatsapp_groups invite link, Students/Parents can read it, and Principal-only school_announcements broadcasts work securely", async () => {
  const now = new Date(Date.now() - 5000);
  const parentUid = "parent_uid_1";
  const authorizedUids = [
    OWNER_UID,
    TEACHER1_UID,
    TEACHER2_UID,
    CLASS_TEACHER_UID,
    DRIVER_UID,
    CONDUCTOR_UID,
    parentUid,
  ];
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("school_settings")
      .doc(OWNER_UID)
      .set({
        ...validSchoolSettingsPayload(now),
        authorizedUids,
        roleByUid: {
          ...validSchoolSettingsPayload(now).roleByUid,
          [parentUid]: "PARENT",
        },
      });
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER1_UID).firestore();
  const parentDb = testEnv.authenticatedContext(parentUid).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  const groupPayload = {
    ownerId: OWNER_UID,
    authorizedUids,
    className: "8",
    section: "A",
    groupName: "कक्षा 8-A आधिकारिक ग्रुप",
    inviteUrl: "https://chat.whatsapp.com/AbCdEfGhIjKlMnOpQrStUv",
    description: "होमवर्क एवं विद्यालय सूचना हेतु",
    classTeacherUserId: "TCH-4821",
    classTeacherName: "Sunita Sharma",
    active: true,
    updatedByUid: TEACHER1_UID,
    updatedByName: "Sunita Sharma",
    updatedByRole: "TEACHER",
    createdAt: now,
    updatedAt: now,
  };

  // Class teacher can create valid WhatsApp invite link
  await assertSucceeds(
    teacherDb.collection("class_whatsapp_groups").doc("grp_8_A").set(groupPayload)
  );

  // Invalid phishing/non-WhatsApp URL is rejected by rules!
  await assertFails(
    teacherDb.collection("class_whatsapp_groups").doc("grp_bad").set({
      ...groupPayload,
      inviteUrl: "https://evil.example.com/phish",
    })
  );

  // Parent / Student can read the official WhatsApp invite link for their dashboard
  await assertSucceeds(
    parentDb
      .collection("class_whatsapp_groups")
      .where("authorizedUids", "array-contains", parentUid)
      .get()
  );

  // Parent CANNOT create or overwrite WhatsApp group links
  await assertFails(
    parentDb.collection("class_whatsapp_groups").doc("grp_8_A").update({
      inviteUrl: "https://chat.whatsapp.com/FakeParentLink12345",
      updatedByUid: parentUid,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const alertPayload = {
    ownerId: OWNER_UID,
    authorizedUids,
    title: "आपातकालीन सूचना — भारी वर्षा अवकाश",
    message: "आज भारी वर्षा के कारण विद्यालय में अवकाश घोषित किया जाता है।",
    priority: "EMERGENCY",
    targetAudience: "ALL",
    pinned: true,
    active: true,
    createdByUid: OWNER_UID,
    createdByName: "Principal",
    createdByRole: "PRINCIPAL",
    createdAtMillis: Date.now(),
    createdAt: now,
    updatedAt: now,
  };

  // Principal can broadcast urgent/emergency school-wide announcement
  await assertSucceeds(
    principalDb.collection("school_announcements").doc("alert_rain_1").set(alertPayload)
  );

  // Teacher & Parent can receive real-time broadcasts
  await assertSucceeds(
    teacherDb
      .collection("school_announcements")
      .where("authorizedUids", "array-contains", TEACHER1_UID)
      .get()
  );
  await assertSucceeds(
    parentDb
      .collection("school_announcements")
      .where("authorizedUids", "array-contains", parentUid)
      .get()
  );

  // Teacher CANNOT forge a Principal-role broadcast
  await assertFails(
    teacherDb.collection("school_announcements").doc("alert_fake_principal").set({
      ...alertPayload,
      createdByUid: TEACHER1_UID,
      createdByRole: "PRINCIPAL",
    })
  );

  // Approved Teacher CAN post a school/class notice with createdByRole == "TEACHER"
  const teacherNoticePayload = {
    ...alertPayload,
    title: "कक्षा 8 गणित इकाई परीक्षा सूचना",
    message: "कल प्रातः 10:00 बजे कक्षा 8 का गणित विषय का इकाई परीक्षण होगा।",
    priority: "INFO",
    targetAudience: "ALL",
    pinned: false,
    createdByUid: TEACHER1_UID,
    createdByName: "Sunita Sharma",
    createdByRole: "TEACHER",
  };
  await assertSucceeds(
    teacherDb.collection("school_announcements").doc("notice_teacher_1").set(teacherNoticePayload)
  );

  // Teacher can update and delete their OWN notice
  await assertSucceeds(
    teacherDb.collection("school_announcements").doc("notice_teacher_1").set({
      ...teacherNoticePayload,
      pinned: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Teacher CANNOT delete Principal's broadcast
  await assertFails(
    teacherDb.collection("school_announcements").doc("alert_rain_1").delete()
  );
  await assertSucceeds(
    teacherDb.collection("school_announcements").doc("notice_teacher_1").delete()
  );

  // Parent CANNOT post or delete any notice
  await assertFails(
    parentDb.collection("school_announcements").doc("alert_parent_fake").set({
      ...teacherNoticePayload,
      createdByUid: parentUid,
    })
  );
  await assertFails(
    parentDb.collection("school_announcements").doc("alert_rain_1").delete()
  );

  // Outsider is completely blocked from both collections
  await assertFails(outsiderDb.collection("class_whatsapp_groups").doc("grp_8_A").get());
  await assertFails(outsiderDb.collection("school_announcements").doc("alert_rain_1").get());
});

test("Teacher self-registration locks role=TEACHER & status=PENDING_APPROVAL, blocks school data until Principal approves, then grants shared central database access and maintains immutable audit logs", async () => {
  const now = new Date(Date.now() - 5000);
  const newTeacherUid = "new_teacher_self_reg_1";
  const newTeacherEmail = "newteacher.shajapur@gmail.com";

  // Seed existing Principal school_settings, school_directory, and an existing Student created earlier by Principal ONLY
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("school_settings").doc(OWNER_UID).set(validSchoolSettingsPayload(now));
    await adminDb.collection("school_directory").doc("primary_school").set({
      schoolId: "svpsv_shajapur_primary",
      ownerId: OWNER_UID,
      schoolName: "सरदार वल्लभभाई पटेल सांदीपनि विद्यालय शाजापुर",
      schoolNameEn: "Sardar Vallabhbhai Patel Sandipani Vidyalaya, Shajapur",
      academicSession: "2026-27",
      updatedAt: now,
    });
    // Existing student with ONLY OWNER_UID in authorizedUids (proving shared DB access without modifying old student docs!)
    await adminDb.collection("students").doc("existing_stu_1").set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID],
      scholarNo: "SCH-101",
      rollNo: "1",
      name: "Aarav Sharma",
      fatherName: "Rajesh Sharma",
      motherName: "Meena Sharma",
      dateOfBirth: "2014-05-10",
      gender: "MALE",
      category: "GEN",
      bloodGroup: "O+",
      className: "6",
      section: "A",
      busRouteNo: "",
      transportMode: "SELF",
      previousSchool: "",
      mobileNumber: "9826012345",
      alternateMobile: "",
      email: "",
      villageName: "Shajapur",
      address: "AB Road Shajapur",
      aadhaarNumber: "",
      penNumber: "",
      samagraId: "",
      apaarId: "",
      udiseStatus: "COMPLETED",
      eduPortalStatus: "MAPPED",
      photoBase64: "",
      parentsPhotoBase64: "",
      documentCount: 0,
      updatedByUid: OWNER_UID,
      updatedByName: "Principal",
      createdAt: now,
      updatedAt: now,
    });
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "jaiswaldilip8@gmail.com",
    email_verified: true,
  }).firestore();
  const newTeacherDb = testEnv.authenticatedContext(newTeacherUid, {
    email: newTeacherEmail,
    email_verified: true,
  }).firestore();

  // 1. New teacher can read school_directory/primary_school to join the SAME central school
  await assertSucceeds(newTeacherDb.collection("school_directory").doc("primary_school").get());

  // 2. New teacher CANNOT create a separate isolated school_settings or self-create PRINCIPAL staff_profile!
  await assertFails(
    newTeacherDb.collection("school_settings").doc(newTeacherUid).set({
      ...validSchoolSettingsPayload(now),
      ownerId: newTeacherUid,
      authorizedUids: [newTeacherUid],
    })
  );
  await assertFails(
    newTeacherDb.collection("staff_profiles").doc(newTeacherUid).set({
      userId: newTeacherUid,
      ownerId: newTeacherUid,
      displayName: "Rogue Teacher",
      email: newTeacherEmail,
      role: "PRINCIPAL",
      designation: "Principal",
      assignedClass: "",
      assignedSection: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. New teacher CANNOT self-register with role=PRINCIPAL or status=APPROVED!
  const validRegPayload = {
    authUid: newTeacherUid,
    ownerId: OWNER_UID,
    schoolId: "svpsv_shajapur_primary",
    fullName: "Kavita Verma",
    email: newTeacherEmail,
    mobileNumber: "9826099887",
    passwordSalt: "0123456789abcdef0123456789abcdef",
    passwordHash: "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789",
    designation: "Assistant Teacher",
    employeeId: "EMP-204",
    requestedSubject: "Mathematics",
    requestedClass: "6",
    requestedSection: "A",
    role: "TEACHER",
    accountStatus: "PENDING_APPROVAL",
    assignedClasses: [],
    assignedSections: [],
    assignedSubjects: [],
    isClassTeacher: false,
    classTeacherClass: "",
    classTeacherSection: "",
    responsibilities: "",
    canMarkAttendance: false,
    canAccessStudents: false,
    rejectionReason: "",
    approvedByUid: "",
    approvedByName: "",
    approvedAtMillis: 0,
    registeredAtMillis: Date.now(),
    createdAt: now,
    updatedAt: now,
  };

  await assertFails(
    newTeacherDb.collection("teacher_registrations").doc(newTeacherUid).set({
      ...validRegPayload,
      role: "PRINCIPAL",
    })
  );
  await assertFails(
    newTeacherDb.collection("teacher_registrations").doc(newTeacherUid).set({
      ...validRegPayload,
      accountStatus: "APPROVED",
    })
  );

  // 4. Valid self-registration with role=TEACHER and status=PENDING_APPROVAL succeeds!
  await assertSucceeds(
    newTeacherDb.collection("teacher_registrations").doc(newTeacherUid).set(validRegPayload)
  );

  // 5. Pending teacher can emit NEW_TEACHER_REGISTRATION notification to Principal & audit log
  await assertSucceeds(
    newTeacherDb.collection("app_notifications").doc("notif_reg_1").set({
      ownerId: OWNER_UID,
      type: "NEW_TEACHER_REGISTRATION",
      targetAudience: "ADMIN_PRINCIPAL",
      targetUid: "",
      title: "New Teacher Registration Pending Approval",
      message: "Kavita Verma registered as Teacher",
      applicantUid: newTeacherUid,
      applicantName: "Kavita Verma",
      applicantEmail: newTeacherEmail,
      applicantMobile: "9826099887",
      applicantDesignation: "Assistant Teacher",
      applicantSubject: "Mathematics",
      registrationStatus: "PENDING_APPROVAL",
      actorUid: newTeacherUid,
      actorName: "Kavita Verma",
      readByUids: [],
      isRead: false,
      createdAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    newTeacherDb.collection("audit_logs").doc("audit_reg_1").set({
      ownerId: OWNER_UID,
      action: "TEACHER_REGISTERED",
      actorUid: newTeacherUid,
      actorName: "Kavita Verma",
      actorRole: "TEACHER",
      targetUid: newTeacherUid,
      targetName: "Kavita Verma",
      details: "Self-registered awaiting Principal approval",
      timestampMillis: Date.now(),
      createdAt: now,
    })
  );

  // 6. PENDING teacher is COMPLETELY BLOCKED from reading existing students & cannot self-approve!
  await assertFails(
    newTeacherDb.collection("students").where("ownerId", "==", OWNER_UID).get()
  );
  await assertFails(
    newTeacherDb.collection("teacher_registrations").doc(newTeacherUid).update({
      accountStatus: "APPROVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    newTeacherDb.collection("audit_logs").doc("audit_reg_1").delete()
  );

  // 7. Principal reads pending registration & approves teacher in school_settings + teacher_registrations
  await assertSucceeds(
    principalDb.collection("teacher_registrations").where("ownerId", "==", OWNER_UID).get()
  );
  const currentSettings = validSchoolSettingsPayload(now);
  await assertSucceeds(
    principalDb.collection("school_settings").doc(OWNER_UID).update({
      authorizedUids: [...currentSettings.authorizedUids, newTeacherUid],
      roleByUid: { ...currentSettings.roleByUid, [newTeacherUid]: "TEACHER" },
      authorizedEmails: [newTeacherEmail],
      roleByEmail: { [newTeacherEmail]: "TEACHER" },
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    principalDb.collection("teacher_registrations").doc(newTeacherUid).update({
      accountStatus: "APPROVED",
      assignedClasses: ["6"],
      assignedSections: ["A"],
      assignedSubjects: ["Mathematics"],
      canMarkAttendance: true,
      canAccessStudents: true,
      approvedByUid: OWNER_UID,
      approvedByName: "Principal",
      approvedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 8. APPROVED teacher IMMEDIATELY sees existing students in the SAME CENTRAL SCHOOL DATABASE without migrating old student docs!
  const studentsSnap = await assertSucceeds(
    newTeacherDb.collection("students").where("ownerId", "==", OWNER_UID).get()
  );
  if (studentsSnap.size !== 1) {
    throw new Error(`Expected approved teacher to see 1 existing central student, got ${studentsSnap.size}`);
  }

  // 9. Approved teacher still CANNOT modify school_settings, approve other teachers, or delete audit_logs
  await assertFails(
    newTeacherDb.collection("school_settings").doc(OWNER_UID).update({
      teacherCanDeleteStudent: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    principalDb.collection("audit_logs").doc("audit_reg_1").delete()
  );
});

test("8. TeacherApprovalModule: Principal queries accountStatus == PENDING_APPROVAL, approves with class_ids & section_ids, and rejects pending teachers", async () => {
  const now = new Date(Date.now() - 2000);
  const pendingTeacherA = "pending_teacher_alpha";
  const pendingTeacherB = "pending_teacher_beta";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("school_settings").doc(OWNER_UID).set(validSchoolSettingsPayload(now));
    await adminDb.collection("staff_profiles").doc(OWNER_UID).set({
      userId: OWNER_UID,
      ownerId: OWNER_UID,
      displayName: "Principal",
      email: "jaiswaldilip8@gmail.com",
      role: "PRINCIPAL",
      designation: "Principal",
      assignedClass: "",
      assignedSection: "",
      createdAt: now,
      updatedAt: now,
    });
    const baseReg = {
      ownerId: OWNER_UID,
      schoolId: "svpsv_shajapur_primary",
      passwordSalt: "0123456789abcdef0123456789abcdef",
      passwordHash: "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789",
      designation: "Assistant Teacher",
      employeeId: "EMP-301",
      requestedSubject: "Science",
      requestedClass: "8",
      requestedSection: "A",
      role: "TEACHER",
      accountStatus: "PENDING_APPROVAL",
      assignedClasses: [],
      assignedSections: [],
      class_ids: [],
      section_ids: [],
      assignedSubjects: [],
      isClassTeacher: false,
      classTeacherClass: "",
      classTeacherSection: "",
      responsibilities: "",
      canMarkAttendance: false,
      canAccessStudents: false,
      rejectionReason: "",
      approvedByUid: "",
      approvedByName: "",
      approvedAtMillis: 0,
      registeredAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    };
    await adminDb.collection("teacher_registrations").doc(pendingTeacherA).set({
      ...baseReg,
      authUid: pendingTeacherA,
      fullName: "Meera Joshi",
      email: "meera.joshi@example.com",
      mobileNumber: "9826011111",
    });
    await adminDb.collection("teacher_registrations").doc(pendingTeacherB).set({
      ...baseReg,
      authUid: pendingTeacherB,
      fullName: "Rajendra Singh",
      email: "rajendra.singh@example.com",
      mobileNumber: "9826022222",
    });
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "jaiswaldilip8@gmail.com",
    email_verified: true,
  }).firestore();
  const teacherADb = testEnv.authenticatedContext(pendingTeacherA, {
    email: "meera.joshi@example.com",
    email_verified: true,
  }).firestore();

  // 1. Principal queries Firestore specifically where accountStatus == 'PENDING_APPROVAL'
  const pendingSnap = await assertSucceeds(
    principalDb
      .collection("teacher_registrations")
      .where("ownerId", "==", OWNER_UID)
      .where("accountStatus", "==", "PENDING_APPROVAL")
      .get()
  );
  if (pendingSnap.size !== 2) {
    throw new Error(`Expected 2 pending registrations, got ${pendingSnap.size}`);
  }

  // 2. Non-admin teacher CANNOT list other pending registrations or approve anyone
  await assertFails(
    teacherADb
      .collection("teacher_registrations")
      .where("ownerId", "==", OWNER_UID)
      .where("accountStatus", "==", "PENDING_APPROVAL")
      .get()
  );

  // 3. Principal approves Teacher A and maps explicit class_ids & section_ids lists
  await assertSucceeds(
    principalDb.collection("teacher_registrations").doc(pendingTeacherA).update({
      accountStatus: "APPROVED",
      assignedClasses: ["8", "9"],
      assignedSections: ["A", "B"],
      class_ids: ["CLASS_8", "CLASS_9"],
      section_ids: ["SEC_A", "SEC_B"],
      assignedSubjects: ["Science"],
      isClassTeacher: true,
      classTeacherClass: "8",
      classTeacherSection: "A",
      canMarkAttendance: true,
      canAccessStudents: true,
      approvedByUid: OWNER_UID,
      approvedByName: "Principal",
      approvedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    principalDb.collection("staff_profiles").doc(pendingTeacherA).set({
      userId: pendingTeacherA,
      ownerId: OWNER_UID,
      staffUniqueId: "TCH-3001",
      displayName: "Meera Joshi",
      email: "meera.joshi@example.com",
      role: "TEACHER",
      designation: "Assistant Teacher",
      assignedClass: "8",
      assignedSection: "A",
      accountStatus: "APPROVED",
      assignedClasses: ["8", "9"],
      assignedSections: ["A", "B"],
      class_ids: ["CLASS_8", "CLASS_9"],
      section_ids: ["SEC_A", "SEC_B"],
      assignedSubjects: ["Science"],
      canMarkAttendance: true,
      canAccessStudents: true,
      createdAt: now,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 4. Principal rejects Teacher B with a rejection reason
  await assertSucceeds(
    principalDb.collection("teacher_registrations").doc(pendingTeacherB).update({
      accountStatus: "REJECTED",
      rejectionReason: "Staff record not verified in school register",
      canMarkAttendance: false,
      canAccessStudents: false,
      approvedByUid: OWNER_UID,
      approvedByName: "Principal",
      approvedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 5. Re-querying accountStatus == 'PENDING_APPROVAL' now returns 0 records
  const afterSnap = await assertSucceeds(
    principalDb
      .collection("teacher_registrations")
      .where("ownerId", "==", OWNER_UID)
      .where("accountStatus", "==", "PENDING_APPROVAL")
      .get()
  );
  if (afterSnap.size !== 0) {
    throw new Error(`Expected 0 pending registrations after approval/rejection, got ${afterSnap.size}`);
  }
});

test("9. Class Attendance Locking: Class Teacher cannot modify LOCKED attendance, while Principal can edit with mandatory reason & immutable modification log", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("school_settings").doc(OWNER_UID).set(validSchoolSettingsPayload(now));
    await adminDb
      .collection("users")
      .doc(CLASS_TEACHER_UID)
      .set(
        validUserRolePayload(CLASS_TEACHER_UID, "TEACHER", now, {
          isClassTeacher: true,
          classTeacherClass: "8",
          classTeacherSection: "A",
          assignedClasses: ["8"],
          assignedSections: ["A"],
          assignedClassSections: ["8_A"],
          canMarkClassAttendance: true,
        })
      );
  });

  const teacherDb = testEnv.authenticatedContext(CLASS_TEACHER_UID).firestore();
  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const attId = `${OWNER_UID}_2026-11-27_8_A`;

  // Class teacher submits and LOCKS attendance
  await assertSucceeds(
    teacherDb.collection("attendance_records").doc(attId).set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, CLASS_TEACHER_UID],
      dateIso: "2026-11-27",
      className: "8",
      section: "A",
      totalStudents: 2,
      presentCount: 1,
      absentCount: 1,
      leaveCount: 0,
      entries: { stu_1: "PRESENT", stu_2: "ABSENT" },
      markedByUid: CLASS_TEACHER_UID,
      markedByName: "Class Teacher 8A",
      markedByRole: "TEACHER",
      lockStatus: "LOCKED",
      lockedByUid: CLASS_TEACHER_UID,
      lockedByName: "Class Teacher 8A",
      lockedAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Class Teacher CANNOT edit locked attendance (strictly enforced server-side!)
  await assertFails(
    teacherDb.collection("attendance_records").doc(attId).update({
      presentCount: 2,
      absentCount: 0,
      entries: { stu_1: "PRESENT", stu_2: "PRESENT" },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Principal attempting to edit locked attendance WITHOUT a reason is DENIED
  await assertFails(
    principalDb.collection("attendance_records").doc(attId).update({
      presentCount: 2,
      absentCount: 0,
      entries: { stu_1: "PRESENT", stu_2: "PRESENT" },
      lockStatus: "ADMIN_EDITED",
      lastEditReason: "",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Principal editing locked attendance WITH mandatory reason SUCCEEDS
  await assertSucceeds(
    principalDb.collection("attendance_records").doc(attId).update({
      presentCount: 2,
      absentCount: 0,
      entries: { stu_1: "PRESENT", stu_2: "PRESENT" },
      lockStatus: "ADMIN_EDITED",
      lastEditedByUid: OWNER_UID,
      lastEditedByName: "Principal",
      lastEditReason: "Student arrived late with parent permission slip",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Principal writes immutable attendance_modification_logs record
  const modLogId = "mod_log_class_1";
  await assertSucceeds(
    principalDb.collection("attendance_modification_logs").doc(modLogId).set({
      ownerId: OWNER_UID,
      attendanceType: "CLASS",
      recordId: attId,
      dateIso: "2026-11-27",
      className: "8",
      section: "A",
      attendanceEvent: "CLASS_DAILY",
      previousStatusSummary: "P:1 A:1 L:0",
      newStatusSummary: "P:2 A:0 L:0",
      modifiedByUid: OWNER_UID,
      modifiedByName: "Principal",
      modifiedByRole: "PRINCIPAL",
      reason: "Student arrived late with parent permission slip",
      modifiedAtMillis: Date.now(),
      createdAt: now,
    })
  );

  // Modification history is strictly immutable — even Principal cannot delete or alter it
  await assertFails(principalDb.collection("attendance_modification_logs").doc(modLogId).delete());
  await assertFails(
    principalDb.collection("attendance_modification_logs").doc(modLogId).update({
      reason: "Tampered reason",
    })
  );
});

test("10. Two-Event Bus Attendance Locking: Driver/Conductor cannot edit LOCKED Arrival, separate Departure succeeds, and Class Teacher bus confirmation stays separate", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("school_settings").doc(OWNER_UID).set(validSchoolSettingsPayload(now));
    await adminDb.collection("bus_routes").doc("route_1").set(validBusRoutePayload(now));
  });

  const conductorDb = testEnv.authenticatedContext(CONDUCTOR_UID).firestore();
  const classTeacherDb = testEnv.authenticatedContext(CLASS_TEACHER_UID).firestore();
  const arrivalId = `${OWNER_UID}_2026-11-27_route_1_MORNING_PICKUP`;
  const departureId = `${OWNER_UID}_2026-11-27_route_1_AFTERNOON_DROP`;

  // Conductor submits & LOCKS Morning Arrival bus attendance
  await assertSucceeds(
    conductorDb.collection("transport_attendance").doc(arrivalId).set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, CONDUCTOR_UID, CLASS_TEACHER_UID],
      dateIso: "2026-11-27",
      routeId: "route_1",
      routeNo: "Route-01",
      busNumber: "MP-42-P-1024",
      tripType: "MORNING_PICKUP",
      attendanceEvent: "ARRIVAL",
      totalStudents: 2,
      boardedCount: 1,
      arrivedDroppedCount: 0,
      absentCount: 1,
      entries: { stu_1: "BOARDED", stu_2: "ABSENT" },
      entryTimestamps: { stu_1: "07:45 AM", stu_2: "07:45 AM" },
      entryRemarks: { stu_2: "Parent informed fever" },
      markedByUid: CONDUCTOR_UID,
      markedByName: "Suresh Verma",
      markedByRole: "CONDUCTOR",
      lockStatus: "LOCKED",
      lockedByUid: CONDUCTOR_UID,
      lockedByName: "Suresh Verma",
      lockedAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Conductor CANNOT edit LOCKED Arrival record!
  await assertFails(
    conductorDb.collection("transport_attendance").doc(arrivalId).update({
      boardedCount: 2,
      absentCount: 0,
      entries: { stu_1: "BOARDED", stu_2: "BOARDED" },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Separate Afternoon Departure record succeeds without overwriting Arrival!
  await assertSucceeds(
    conductorDb.collection("transport_attendance").doc(departureId).set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, CONDUCTOR_UID, CLASS_TEACHER_UID],
      dateIso: "2026-11-27",
      routeId: "route_1",
      routeNo: "Route-01",
      busNumber: "MP-42-P-1024",
      tripType: "AFTERNOON_DROP",
      attendanceEvent: "DEPARTURE",
      totalStudents: 2,
      boardedCount: 1,
      arrivedDroppedCount: 0,
      absentCount: 0,
      entries: { stu_1: "BOARDED", stu_2: "PARENT_PICKUP" },
      entryTimestamps: { stu_1: "02:15 PM", stu_2: "02:15 PM" },
      markedByUid: CONDUCTOR_UID,
      markedByName: "Suresh Verma",
      markedByRole: "CONDUCTOR",
      lockStatus: "LOCKED",
      lockedByUid: CONDUCTOR_UID,
      lockedByName: "Suresh Verma",
      lockedAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Class Teacher writes separate Bus Attendance Reviewed confirmation (does NOT modify locked bus attendance)
  await assertSucceeds(
    classTeacherDb.collection("class_teacher_confirmations").doc("conf_8A_2026-11-27_ARRIVAL").set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, CLASS_TEACHER_UID],
      teacherUid: CLASS_TEACHER_UID,
      teacherName: "Class Teacher 8A",
      className: "8",
      section: "A",
      dateIso: "2026-11-27",
      attendanceEvent: "ARRIVAL",
      confirmedAtMillis: Date.now(),
      status: "REVIEWED",
      discrepancyCount: 0,
      remarks: "All bus students verified in class",
      createdAt: now,
    })
  );

  // Class Teacher still CANNOT alter locked bus attendance
  await assertFails(
    classTeacherDb.collection("transport_attendance").doc(arrivalId).update({
      absentCount: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("11. Granular Teacher Permission Grants & Idempotent Notification Delivery Logs", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("school_settings").doc(OWNER_UID).set(validSchoolSettingsPayload(now));
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const teacher1Db = testEnv.authenticatedContext(TEACHER1_UID).firestore();
  const conductorDb = testEnv.authenticatedContext(CONDUCTOR_UID).firestore();
  const grantId = `${OWNER_UID}_${TEACHER1_UID}`;

  // Principal saves class-specific permission grants for Teacher 1
  await assertSucceeds(
    principalDb.collection("teacher_permission_grants").doc(grantId).set({
      ownerId: OWNER_UID,
      teacherUid: TEACHER1_UID,
      teacherName: "Sunita Sharma",
      isClassTeacher: false,
      classSpecificGrants: {
        "8_A": {
          canViewStudents: true,
          canViewAttendance: true,
          canMarkAttendance: true,
          canUpdateStudentMobile: true,
        },
      },
      updatedByUid: OWNER_UID,
      updatedByName: "Principal",
      updatedAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Teacher 1 can read own permission grant, but CANNOT self-grant permissions
  await assertSucceeds(teacher1Db.collection("teacher_permission_grants").doc(grantId).get());
  await assertFails(
    teacher1Db.collection("teacher_permission_grants").doc(grantId).update({
      globalEditStudentProfile: true,
      updatedByUid: TEACHER1_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Conductor logs an idempotent parent SMS notification (status PENDING when gateway unconfigured)
  const idemKey = `${OWNER_UID}_2026-11-27_ARRIVAL_Route-01_stu_1_SMS`;
  await assertSucceeds(
    conductorDb.collection("notification_delivery_logs").doc(idemKey).set({
      idempotencyKey: idemKey,
      ownerId: OWNER_UID,
      studentId: "stu_1",
      studentName: "Aarav Sharma",
      className: "8",
      section: "A",
      parentMobile: "9826012345",
      channel: "SMS",
      attendanceEvent: "ARRIVAL",
      attendanceStatus: "BOARDED",
      busNumber: "MP-42-P-1024",
      routeNo: "Route-01",
      dateIso: "2026-11-27",
      messageContent: "Dear Parent, Aarav Sharma boarded Bus MP-42-P-1024 at 07:45 AM.",
      provider: "NOT_CONFIGURED",
      deliveryStatus: "PENDING",
      attemptCount: 1,
      triggeredByUid: CONDUCTOR_UID,
      triggeredByName: "Suresh Verma",
      submittedAtMillis: Date.now(),
      updatedAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Principal can retry/update delivery log status; nobody can delete delivery logs
  await assertSucceeds(
    principalDb.collection("notification_delivery_logs").doc(idemKey).update({
      deliveryStatus: "RETRYING",
      attemptCount: 2,
      updatedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(principalDb.collection("notification_delivery_logs").doc(idemKey).delete());
});

test("12. Extended Firebase Auth Role Registry (/users/{uid}): supports Principal, Admin, Teacher, Bus In-Charge, Driver, Conductor and prevents self-escalation", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    const baseSettings = validSchoolSettingsPayload(now);
    await adminDb.collection("school_settings").doc(OWNER_UID).set({
      ...baseSettings,
      authorizedUids: [
        ...baseSettings.authorizedUids,
        ADMIN_UID,
        BUS_INCHARGE_UID,
        SUBJECT_TEACHER_UID,
      ],
      roleByUid: {
        ...baseSettings.roleByUid,
        [ADMIN_UID]: "ADMIN",
        [BUS_INCHARGE_UID]: "BUS_INCHARGE",
        [SUBJECT_TEACHER_UID]: "TEACHER",
      },
    });
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const busInchargeDb = testEnv.authenticatedContext(BUS_INCHARGE_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  // Principal & Admin can define all 6 core attendance roles in /users/{uid}
  await assertSucceeds(
    principalDb
      .collection("users")
      .doc(OWNER_UID)
      .set(
        validUserRolePayload(OWNER_UID, "PRINCIPAL", now, {
          canMarkClassAttendance: true,
          canMarkBusAttendance: true,
        })
      )
  );
  await assertSucceeds(
    principalDb
      .collection("users")
      .doc(ADMIN_UID)
      .set(
        validUserRolePayload(ADMIN_UID, "ADMIN", now, {
          canMarkClassAttendance: true,
          canMarkBusAttendance: true,
        })
      )
  );
  await assertSucceeds(
    adminDb
      .collection("users")
      .doc(CLASS_TEACHER_UID)
      .set(
        validUserRolePayload(CLASS_TEACHER_UID, "TEACHER", now, {
          isClassTeacher: true,
          classTeacherClass: "8",
          classTeacherSection: "A",
          assignedClasses: ["8"],
          assignedSections: ["A"],
          assignedClassSections: ["8_A"],
          canMarkClassAttendance: true,
          updatedByUid: ADMIN_UID,
        })
      )
  );
  await assertSucceeds(
    adminDb
      .collection("users")
      .doc(BUS_INCHARGE_UID)
      .set(
        validUserRolePayload(BUS_INCHARGE_UID, "BUS_INCHARGE", now, {
          assignedBusRouteIds: ["route_1"],
          assignedBusRouteNos: ["Route-01"],
          canMarkBusAttendance: true,
          updatedByUid: ADMIN_UID,
        })
      )
  );
  await assertSucceeds(
    adminDb
      .collection("users")
      .doc(DRIVER_UID)
      .set(
        validUserRolePayload(DRIVER_UID, "DRIVER", now, {
          assignedBusRouteIds: ["route_1"],
          assignedBusRouteNos: ["Route-01"],
          canMarkBusAttendance: true,
          updatedByUid: ADMIN_UID,
        })
      )
  );
  await assertSucceeds(
    adminDb
      .collection("users")
      .doc(CONDUCTOR_UID)
      .set(
        validUserRolePayload(CONDUCTOR_UID, "CONDUCTOR", now, {
          assignedBusRouteIds: ["route_1"],
          assignedBusRouteNos: ["Route-01"],
          canMarkBusAttendance: true,
          updatedByUid: ADMIN_UID,
        })
      )
  );

  // Bus In-Charge can read own /users/{uid} and update ONLY displayName
  await assertSucceeds(busInchargeDb.collection("users").doc(BUS_INCHARGE_UID).get());
  await assertSucceeds(
    busInchargeDb.collection("users").doc(BUS_INCHARGE_UID).update({
      displayName: "Mahesh Tiwari (Bus In-Charge)",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bus In-Charge CANNOT self-escalate role, grant class attendance, or add another bus route!
  await assertFails(
    busInchargeDb.collection("users").doc(BUS_INCHARGE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertFails(
    busInchargeDb.collection("users").doc(BUS_INCHARGE_UID).update({
      assignedBusRouteIds: ["route_1", "route_2"],
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertFails(
    driverDb.collection("users").doc(DRIVER_UID).update({
      canMarkClassAttendance: true,
      assignedClassSections: ["8_A"],
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Non-admin cannot read another user's /users/{uid} doc, and outsider is completely blocked
  await assertFails(driverDb.collection("users").doc(BUS_INCHARGE_UID).get());
  await assertFails(outsiderDb.collection("users").doc(DRIVER_UID).get());
  await assertFails(
    outsiderDb
      .collection("users")
      .doc(OUTSIDER_UID)
      .set(
        validUserRolePayload(OUTSIDER_UID, "PRINCIPAL", now, {
          updatedByUid: OUTSIDER_UID,
        })
      )
  );
});

test("13. Class Attendance Assignment Enforcement: Teacher restricted to assigned class-section, Subject Teacher denied until granted, Bus Crew blocked, Principal/Admin full access", async () => {
  const now = new Date(Date.now() - 5000);
  const allUids = [
    OWNER_UID,
    ADMIN_UID,
    CLASS_TEACHER_UID,
    SUBJECT_TEACHER_UID,
    BUS_INCHARGE_UID,
    DRIVER_UID,
    CONDUCTOR_UID,
  ];
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("school_settings").doc(OWNER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: allUids,
      roleByUid: {
        [OWNER_UID]: "PRINCIPAL",
        [ADMIN_UID]: "ADMIN",
        [CLASS_TEACHER_UID]: "TEACHER",
        [SUBJECT_TEACHER_UID]: "TEACHER",
        [BUS_INCHARGE_UID]: "BUS_INCHARGE",
        [DRIVER_UID]: "DRIVER",
        [CONDUCTOR_UID]: "CONDUCTOR",
      },
    });
    // Class Teacher assigned specifically to 8-A
    await adminDb.collection("users").doc(CLASS_TEACHER_UID).set(
      validUserRolePayload(CLASS_TEACHER_UID, "TEACHER", now, {
        isClassTeacher: true,
        classTeacherClass: "8",
        classTeacherSection: "A",
        assignedClasses: ["8"],
        assignedSections: ["A"],
        assignedClassSections: ["8_A"],
        canMarkClassAttendance: true,
      })
    );
    // Subject Teacher assigned classes 8-A, 9-B for view-only (canMarkClassAttendance = false)
    await adminDb.collection("users").doc(SUBJECT_TEACHER_UID).set(
      validUserRolePayload(SUBJECT_TEACHER_UID, "TEACHER", now, {
        isClassTeacher: false,
        assignedClasses: ["8", "9"],
        assignedSections: ["A", "B"],
        assignedClassSections: ["8_A", "9_B"],
        canMarkClassAttendance: false,
      })
    );
    // Pure transport crew
    await adminDb.collection("users").doc(BUS_INCHARGE_UID).set(
      validUserRolePayload(BUS_INCHARGE_UID, "BUS_INCHARGE", now, {
        assignedBusRouteIds: ["route_1"],
        assignedBusRouteNos: ["Route-01"],
        canMarkBusAttendance: true,
      })
    );
    await adminDb.collection("users").doc(DRIVER_UID).set(
      validUserRolePayload(DRIVER_UID, "DRIVER", now, {
        assignedBusRouteIds: ["route_1"],
        assignedBusRouteNos: ["Route-01"],
        canMarkBusAttendance: true,
      })
    );
  });

  const classTeacherDb = testEnv.authenticatedContext(CLASS_TEACHER_UID).firestore();
  const subjectTeacherDb = testEnv.authenticatedContext(SUBJECT_TEACHER_UID).firestore();
  const busInchargeDb = testEnv.authenticatedContext(BUS_INCHARGE_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();

  const makeAttendance = (cls, sec, uid, role) => ({
    ownerId: OWNER_UID,
    authorizedUids: allUids,
    dateIso: "2026-11-27",
    className: cls,
    section: sec,
    totalStudents: 2,
    presentCount: 2,
    absentCount: 0,
    leaveCount: 0,
    entries: { stu_1: "PRESENT", stu_2: "PRESENT" },
    markedByUid: uid,
    markedByName: uid,
    markedByRole: role,
    lockStatus: "DRAFT",
    createdAt: now,
    updatedAt: now,
  });

  // 1. Class Teacher assigned to 8-A CAN create & edit unlocked 8-A attendance
  const doc8A = `${OWNER_UID}_2026-11-27_8_A`;
  await assertSucceeds(
    classTeacherDb
      .collection("attendance_records")
      .doc(doc8A)
      .set(makeAttendance("8", "A", CLASS_TEACHER_UID, "TEACHER"))
  );

  // 2. Class Teacher assigned ONLY to 8-A is DENIED on unassigned class 9-B!
  const doc9B = `${OWNER_UID}_2026-11-27_9_B`;
  await assertFails(
    classTeacherDb
      .collection("attendance_records")
      .doc(doc9B)
      .set(makeAttendance("9", "B", CLASS_TEACHER_UID, "TEACHER"))
  );

  // 3. Subject Teacher WITHOUT attendance permission is DENIED on 8-A and 9-B
  await assertFails(
    subjectTeacherDb
      .collection("attendance_records")
      .doc(doc9B)
      .set(makeAttendance("9", "B", SUBJECT_TEACHER_UID, "TEACHER"))
  );
  await assertFails(
    subjectTeacherDb.collection("attendance_records").doc(doc8A).update({
      presentCount: 1,
      absentCount: 1,
      entries: { stu_1: "PRESENT", stu_2: "ABSENT" },
      markedByUid: SUBJECT_TEACHER_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 4. Principal grants Subject Teacher class-specific attendance permission for 9-B ONLY
  await assertSucceeds(
    principalDb
      .collection("teacher_permission_grants")
      .doc(`${OWNER_UID}_${SUBJECT_TEACHER_UID}`)
      .set({
        ownerId: OWNER_UID,
        teacherUid: SUBJECT_TEACHER_UID,
        teacherName: "Subject Teacher",
        isClassTeacher: false,
        classSpecificGrants: {
          "9_B": {
            canViewStudents: true,
            canViewAttendance: true,
            canMarkAttendance: true,
          },
        },
        updatedByUid: OWNER_UID,
        updatedByName: "Principal",
        updatedAtMillis: Date.now(),
        createdAt: now,
        updatedAt: now,
      })
  );

  // Subject Teacher NOW succeeds on granted 9-B, and is STILL DENIED on ungranted 8-A!
  await assertSucceeds(
    subjectTeacherDb
      .collection("attendance_records")
      .doc(doc9B)
      .set(makeAttendance("9", "B", SUBJECT_TEACHER_UID, "TEACHER"))
  );
  await assertFails(
    subjectTeacherDb.collection("attendance_records").doc(doc8A).update({
      presentCount: 1,
      absentCount: 1,
      entries: { stu_1: "PRESENT", stu_2: "ABSENT" },
      markedByUid: SUBJECT_TEACHER_UID,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // 5. Pure Bus Crew (BUS_INCHARGE, DRIVER) are COMPLETELY BLOCKED from reading or writing class attendance
  await assertFails(busInchargeDb.collection("attendance_records").doc(doc8A).get());
  await assertFails(driverDb.collection("attendance_records").doc(doc8A).get());
  await assertFails(
    busInchargeDb
      .collection("attendance_records")
      .doc(`${OWNER_UID}_2026-11-27_7_A`)
      .set(makeAttendance("7", "A", BUS_INCHARGE_UID, "TEACHER"))
  );

  // 6. Admin can create & update any class attendance
  await assertSucceeds(
    adminDb
      .collection("attendance_records")
      .doc(`${OWNER_UID}_2026-11-27_10_A`)
      .set(makeAttendance("10", "A", ADMIN_UID, "ADMIN"))
  );
});

test("14. Bus Attendance Assignment Enforcement: Bus In-Charge, Driver, and Conductor restricted to assigned bus route only; non-assigned Teacher read-only; Principal/Admin full access", async () => {
  const now = new Date(Date.now() - 5000);
  const allUids = [
    OWNER_UID,
    ADMIN_UID,
    CLASS_TEACHER_UID,
    BUS_INCHARGE_UID,
    DRIVER_UID,
    CONDUCTOR_UID,
  ];
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("school_settings").doc(OWNER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: allUids,
      roleByUid: {
        [OWNER_UID]: "PRINCIPAL",
        [ADMIN_UID]: "ADMIN",
        [CLASS_TEACHER_UID]: "TEACHER",
        [BUS_INCHARGE_UID]: "BUS_INCHARGE",
        [DRIVER_UID]: "DRIVER",
        [CONDUCTOR_UID]: "CONDUCTOR",
      },
    });
    // Route 1 assigned to DRIVER_UID, CONDUCTOR_UID, BUS_INCHARGE_UID (via inchargeTeacherUid + /users)
    await adminDb.collection("bus_routes").doc("route_1").set({
      ...validBusRoutePayload(now),
      authorizedUids: allUids,
      inchargeTeacherUid: BUS_INCHARGE_UID,
      inchargeTeacher2Uid: "",
    });
    // Route 2 NOT assigned to DRIVER_UID / CONDUCTOR_UID / BUS_INCHARGE_UID
    await adminDb.collection("bus_routes").doc("route_2").set({
      ...validBusRoutePayload(now),
      authorizedUids: allUids,
      routeNo: "Route-02",
      routeName: "Shajapur - Bercha Road",
      busNumber: "MP-42-P-2048",
      driverUid: "other_driver_uid",
      conductorUid: "other_conductor_uid",
      inchargeTeacherUid: "other_incharge_uid",
      inchargeTeacher2Uid: "",
    });
    for (const [uid, role] of [
      [BUS_INCHARGE_UID, "BUS_INCHARGE"],
      [DRIVER_UID, "DRIVER"],
      [CONDUCTOR_UID, "CONDUCTOR"],
    ]) {
      await adminDb.collection("users").doc(uid).set(
        validUserRolePayload(uid, role, now, {
          assignedBusRouteIds: ["route_1"],
          assignedBusRouteNos: ["Route-01"],
          canMarkBusAttendance: true,
        })
      );
    }
    await adminDb.collection("users").doc(CLASS_TEACHER_UID).set(
      validUserRolePayload(CLASS_TEACHER_UID, "TEACHER", now, {
        isClassTeacher: true,
        classTeacherClass: "8",
        classTeacherSection: "A",
        assignedClassSections: ["8_A"],
        canMarkClassAttendance: true,
        canMarkBusAttendance: false,
      })
    );
  });

  const busInchargeDb = testEnv.authenticatedContext(BUS_INCHARGE_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const conductorDb = testEnv.authenticatedContext(CONDUCTOR_UID).firestore();
  const classTeacherDb = testEnv.authenticatedContext(CLASS_TEACHER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();

  const makeBusAttendance = (routeId, routeNo, busNumber, tripType, uid, role, lockStatus = "DRAFT") => ({
    ownerId: OWNER_UID,
    authorizedUids: allUids,
    dateIso: "2026-11-27",
    routeId,
    routeNo,
    busNumber,
    tripType,
    attendanceEvent: tripType === "MORNING_PICKUP" ? "ARRIVAL" : "DEPARTURE",
    totalStudents: 2,
    boardedCount: 2,
    arrivedDroppedCount: 0,
    absentCount: 0,
    entries: { stu_1: "BOARDED", stu_2: "BOARDED" },
    entryTimestamps: { stu_1: "07:50 AM", stu_2: "07:51 AM" },
    markedByUid: uid,
    markedByName: uid,
    markedByRole: role,
    lockStatus,
    createdAt: now,
    updatedAt: now,
  });

  const r1Arrival = `${OWNER_UID}_2026-11-27_route_1_MORNING_PICKUP`;
  const r2Arrival = `${OWNER_UID}_2026-11-27_route_2_MORNING_PICKUP`;

  // 1. BUS_INCHARGE assigned to route_1 CAN create unlocked Arrival attendance on route_1
  await assertSucceeds(
    busInchargeDb
      .collection("transport_attendance")
      .doc(r1Arrival)
      .set(makeBusAttendance("route_1", "Route-01", "MP-42-P-1024", "MORNING_PICKUP", BUS_INCHARGE_UID, "BUS_INCHARGE", "DRAFT"))
  );

  // 2. DRIVER assigned to route_1 CAN update unlocked route_1 attendance and lock it
  await assertSucceeds(
    driverDb.collection("transport_attendance").doc(r1Arrival).update({
      markedByUid: DRIVER_UID,
      markedByRole: "DRIVER",
      lockStatus: "LOCKED",
      lockedByUid: DRIVER_UID,
      lockedByName: "Driver",
      lockedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 3. BUS_INCHARGE, DRIVER, CONDUCTOR are DENIED from creating or reading unassigned route_2!
  await assertFails(
    busInchargeDb
      .collection("transport_attendance")
      .doc(r2Arrival)
      .set(makeBusAttendance("route_2", "Route-02", "MP-42-P-2048", "MORNING_PICKUP", BUS_INCHARGE_UID, "BUS_INCHARGE", "LOCKED"))
  );
  await assertFails(
    driverDb
      .collection("transport_attendance")
      .doc(r2Arrival)
      .set(makeBusAttendance("route_2", "Route-02", "MP-42-P-2048", "MORNING_PICKUP", DRIVER_UID, "DRIVER", "LOCKED"))
  );
  await assertFails(
    conductorDb
      .collection("transport_attendance")
      .doc(r2Arrival)
      .set(makeBusAttendance("route_2", "Route-02", "MP-42-P-2048", "MORNING_PICKUP", CONDUCTOR_UID, "CONDUCTOR", "LOCKED"))
  );

  // 4. Admin creates route_2 attendance; Driver/Bus In-Charge/Conductor CANNOT read route_2,
  //    but CAN query their own assigned route_1 via route-scoped list query!
  await assertSucceeds(
    adminDb
      .collection("transport_attendance")
      .doc(r2Arrival)
      .set(makeBusAttendance("route_2", "Route-02", "MP-42-P-2048", "MORNING_PICKUP", ADMIN_UID, "ADMIN", "LOCKED"))
  );
  await assertFails(busInchargeDb.collection("transport_attendance").doc(r2Arrival).get());
  await assertFails(driverDb.collection("transport_attendance").doc(r2Arrival).get());
  await assertFails(conductorDb.collection("transport_attendance").doc(r2Arrival).get());
  await assertSucceeds(busInchargeDb.collection("transport_attendance").doc(r1Arrival).get());

  // Route-scoped list query for assigned crew (mirrors SchoolRepository.observeTransportAttendanceForRoutes)
  const crewSnap = await assertSucceeds(
    busInchargeDb
      .collection("transport_attendance")
      .where("ownerId", "==", OWNER_UID)
      .where("routeId", "in", ["route_1"])
      .get()
  );
  if (crewSnap.size !== 1) {
    throw new Error(`Expected Bus In-Charge route_1 query to return 1 record, got ${crewSnap.size}`);
  }
  // Crew attempting unscoped list of ALL routes is DENIED!
  await assertFails(
    busInchargeDb
      .collection("transport_attendance")
      .where("ownerId", "==", OWNER_UID)
      .get()
  );

  // 5. Non-assigned Class Teacher CAN read bus attendance for cross-checking, CANNOT write bus attendance
  await assertSucceeds(classTeacherDb.collection("transport_attendance").doc(r1Arrival).get());
  await assertFails(
    classTeacherDb
      .collection("transport_attendance")
      .doc(`${OWNER_UID}_2026-11-27_route_1_AFTERNOON_DROP`)
      .set(makeBusAttendance("route_1", "Route-01", "MP-42-P-1024", "AFTERNOON_DROP", CLASS_TEACHER_UID, "TEACHER", "LOCKED"))
  );

  // 6. BUS_INCHARGE cannot edit LOCKED route_1 record, whereas ADMIN can edit with mandatory reason
  await assertFails(
    busInchargeDb.collection("transport_attendance").doc(r1Arrival).update({
      boardedCount: 1,
      absentCount: 1,
      entries: { stu_1: "BOARDED", stu_2: "ABSENT" },
      markedByUid: BUS_INCHARGE_UID,
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertSucceeds(
    adminDb.collection("transport_attendance").doc(r1Arrival).update({
      boardedCount: 1,
      absentCount: 1,
      entries: { stu_1: "BOARDED", stu_2: "ABSENT" },
      lockStatus: "ADMIN_EDITED",
      lastEditedByUid: ADMIN_UID,
      lastEditedByName: "Admin",
      lastEditReason: "Parent confirmed student did not board morning bus",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Deleted, revoked, or rejected user (reenajaiswal96@gmail.com) can cleanly re-register and appear in Admin pending approval queue", async () => {
  const now = new Date(Date.now() - 2000);
  const REENA_UID = "reena_jaiswal_uid";
  const REENA_EMAIL = "reenajaiswal96@gmail.com";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(OWNER_UID).set(validSchoolSettingsPayload(now));
  });

  const principalDb = testEnv
    .authenticatedContext(OWNER_UID, { email: "jaiswaldilip8@gmail.com", email_verified: true })
    .firestore();
  const reenaDb = testEnv
    .authenticatedContext(REENA_UID, { email: REENA_EMAIL, email_verified: true })
    .firestore();

  const makeReenaRegistration = (overrides = {}) => ({
    authUid: REENA_UID,
    ownerId: OWNER_UID,
    schoolId: "svpsv_shajapur_primary",
    fullName: "Reena Jaiswal",
    email: REENA_EMAIL,
    mobileNumber: "9826099999",
    passwordSalt: "a1b2c3d4e5f60718293a4b5c6d7e8f90",
    passwordHash: "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
    designation: "Teacher",
    employeeId: "EMP-96",
    requestedSubject: "Hindi",
    requestedClass: "8",
    requestedSection: "A",
    requestedRole: "TEACHER",
    role: "TEACHER",
    accountStatus: "PENDING_APPROVAL",
    assignedClasses: [],
    assignedSections: [],
    assignedSubjects: [],
    isClassTeacher: false,
    classTeacherClass: "",
    classTeacherSection: "",
    responsibilities: "",
    canMarkAttendance: false,
    canAccessStudents: false,
    rejectionReason: "",
    approvedByUid: "",
    approvedByName: "",
    approvedAtMillis: 0,
    registeredAtMillis: Date.now() - 1000,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  });

  // 1. First registration creates PENDING_APPROVAL doc
  await assertSucceeds(
    reenaDb.collection("teacher_registrations").doc(REENA_UID).set(makeReenaRegistration())
  );

  // 2. Principal approves Reena -> APPROVED & added to school_settings
  await assertSucceeds(
    principalDb.collection("teacher_registrations").doc(REENA_UID).update({
      accountStatus: "APPROVED",
      canMarkAttendance: true,
      canAccessStudents: true,
      approvedByUid: OWNER_UID,
      approvedByName: "Principal",
      approvedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // 3. Principal deletes Reena's ID (deletes teacher_registrations doc & removes from school_settings)
  await assertSucceeds(
    principalDb.collection("teacher_registrations").doc(REENA_UID).delete()
  );

  // 4. Reena re-registers fresh after deletion -> MUST succeed and appear in Principal's PENDING_APPROVAL query
  await assertSucceeds(
    reenaDb.collection("teacher_registrations").doc(REENA_UID).set(makeReenaRegistration())
  );
  const pendingSnap1 = await assertSucceeds(
    principalDb
      .collection("teacher_registrations")
      .where("ownerId", "==", OWNER_UID)
      .where("accountStatus", "==", "PENDING_APPROVAL")
      .get()
  );
  if (pendingSnap1.size !== 1 || pendingSnap1.docs[0].id !== REENA_UID) {
    throw new Error(`Expected Reena in PENDING_APPROVAL queue after delete+re-register, got ${pendingSnap1.size}`);
  }

  // 5. Scenario B: Principal marks Reena REJECTED (or revokes her from school_settings while doc still exists)
  await assertSucceeds(
    principalDb.collection("teacher_registrations").doc(REENA_UID).update({
      accountStatus: "REJECTED",
      rejectionReason: "Re-verify employee ID",
      updatedAt: new Date(Date.now() - 1200),
    })
  );

  // Reena re-registers by updating her existing doc back to PENDING_APPROVAL (preserving createdAt)
  await assertSucceeds(
    reenaDb.collection("teacher_registrations").doc(REENA_UID).update({
      fullName: "Reena Jaiswal",
      requestedRole: "TEACHER",
      role: "TEACHER",
      accountStatus: "PENDING_APPROVAL",
      canMarkAttendance: false,
      canAccessStudents: false,
      approvedByUid: "",
      approvedByName: "",
      approvedAtMillis: 0,
      rejectionReason: "",
      registeredAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // 6. Scenario C: Even if a stale APPROVED teacher_registrations doc remained after revocation from school_settings,
  //    Reena (no longer in isApprovedSchoolMember) can STILL reset her doc to PENDING_APPROVAL!
  await assertSucceeds(
    principalDb.collection("teacher_registrations").doc(REENA_UID).update({
      accountStatus: "APPROVED",
      canMarkAttendance: true,
      canAccessStudents: true,
      approvedByUid: OWNER_UID,
      approvedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertSucceeds(
    reenaDb.collection("teacher_registrations").doc(REENA_UID).update({
      accountStatus: "PENDING_APPROVAL",
      role: "TEACHER",
      requestedRole: "TEACHER",
      canMarkAttendance: false,
      canAccessStudents: false,
      approvedByUid: "",
      approvedByName: "",
      approvedAtMillis: 0,
      rejectionReason: "",
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Principal sees Reena in PENDING_APPROVAL queue and can approve & change her role to VICE_PRINCIPAL or ADMIN
  const pendingSnap2 = await assertSucceeds(
    principalDb
      .collection("teacher_registrations")
      .where("ownerId", "==", OWNER_UID)
      .where("accountStatus", "==", "PENDING_APPROVAL")
      .get()
  );
  if (pendingSnap2.size !== 1) {
    throw new Error(`Expected Reena in PENDING_APPROVAL queue after stale-revocation reset, got ${pendingSnap2.size}`);
  }
  await assertSucceeds(
    principalDb.collection("teacher_registrations").doc(REENA_UID).update({
      role: "VICE_PRINCIPAL",
      accountStatus: "APPROVED",
      canMarkAttendance: true,
      canAccessStudents: true,
      approvedByUid: OWNER_UID,
      approvedByName: "Principal",
      approvedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Role-based self-registration allows non-privileged roles and strictly blocks privileged role self-assignment", async () => {
  const now = new Date(Date.now() - 2000);
  const NEW_BUS_UID = "new_bus_incharge_uid";
  const ATTACKER_UID = "attacker_priv_uid";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("school_settings").doc(OWNER_UID).set(validSchoolSettingsPayload(now));
  });

  const busApplicantDb = testEnv
    .authenticatedContext(NEW_BUS_UID, { email: "busincharge.new@school.edu", email_verified: true })
    .firestore();
  const attackerDb = testEnv
    .authenticatedContext(ATTACKER_UID, { email: "attacker@school.edu", email_verified: true })
    .firestore();

  const makePayload = (uid, email, role, requestedRole) => ({
    authUid: uid,
    ownerId: OWNER_UID,
    schoolId: "svpsv_shajapur_primary",
    fullName: "Applicant Name",
    email,
    mobileNumber: "9826012345",
    passwordSalt: "a1b2c3d4e5f60718293a4b5c6d7e8f90",
    passwordHash: "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
    designation: "Transport In-Charge",
    employeeId: "",
    requestedSubject: "",
    requestedClass: "",
    requestedSection: "",
    requestedRole,
    role,
    accountStatus: "PENDING_APPROVAL",
    assignedClasses: [],
    assignedSections: [],
    assignedSubjects: [],
    isClassTeacher: false,
    classTeacherClass: "",
    classTeacherSection: "",
    responsibilities: "",
    canMarkAttendance: false,
    canAccessStudents: false,
    rejectionReason: "",
    approvedByUid: "",
    approvedByName: "",
    approvedAtMillis: 0,
    registeredAtMillis: Date.now(),
    createdAt: now,
    updatedAt: now,
  });

  // Allowed: non-privileged role BUS_INCHARGE in PENDING_APPROVAL status
  await assertSucceeds(
    busApplicantDb
      .collection("teacher_registrations")
      .doc(NEW_BUS_UID)
      .set(makePayload(NEW_BUS_UID, "busincharge.new@school.edu", "BUS_INCHARGE", "BUS_INCHARGE"))
  );

  // Denied: self-assigning PRINCIPAL, ADMIN, or SUPER_ADMIN
  for (const privRole of ["PRINCIPAL", "ADMIN", "SUPER_ADMIN", "VICE_PRINCIPAL"]) {
    await assertFails(
      attackerDb
        .collection("teacher_registrations")
        .doc(ATTACKER_UID)
        .set(makePayload(ATTACKER_UID, "attacker@school.edu", privRole, privRole))
    );
  }
});

test("App version update notifications (app_releases) are readable by all signed-in users, writable only by Principal/Admin with safe URLs", async () => {
  const now = new Date(Date.now() - 2000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("school_settings").doc(OWNER_UID).set(validSchoolSettingsPayload(now));
  });

  const principalDb = testEnv
    .authenticatedContext(OWNER_UID, { email: "jaiswaldilip8@gmail.com", email_verified: true })
    .firestore();
  const teacherDb = testEnv
    .authenticatedContext(TEACHER1_UID, { email: "teacher1@school.edu", email_verified: true })
    .firestore();
  const outsiderDb = testEnv
    .authenticatedContext(OUTSIDER_UID, { email: "anyuser@school.edu", email_verified: true })
    .firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const makeRelease = (overrides = {}) => ({
    ownerId: OWNER_UID,
    latestVersionCode: 2,
    latestVersionName: "2.0",
    minSupportedVersionCode: 1,
    releaseTitle: "New Version 2.0 Available",
    releaseNotes: "Monthly attendance charts, Student ID card generator, and role-based updates.",
    updateUrl: "https://play.google.com/store/apps/details?id=com.aistudio.sandipanishajapur.mrvkqp",
    forceUpdate: false,
    publishedAtMillis: Date.now(),
    publishedByUid: OWNER_UID,
    publishedByName: "Principal",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  });

  // 1. Non-admin / Teacher CANNOT publish an app release
  await assertFails(
    teacherDb
      .collection("app_releases")
      .doc("current")
      .set(makeRelease({ publishedByUid: TEACHER1_UID }))
  );

  // 2. Principal CANNOT publish unsafe http:// or javascript: update URLs
  await assertFails(
    principalDb
      .collection("app_releases")
      .doc("current")
      .set(makeRelease({ updateUrl: "http://evil.example.com/app.apk" }))
  );
  await assertFails(
    principalDb
      .collection("app_releases")
      .doc("current")
      .set(makeRelease({ updateUrl: "javascript:alert(1)" }))
  );

  // 3. Principal CAN publish a valid https:// release
  await assertSucceeds(
    principalDb.collection("app_releases").doc("current").set(makeRelease())
  );

  // 4. Principal CAN update to a market:// Play Store URI
  await assertSucceeds(
    principalDb.collection("app_releases").doc("current").update({
      latestVersionCode: 3,
      latestVersionName: "2.1",
      updateUrl: "market://details?id=com.aistudio.sandipanishajapur.mrvkqp",
      forceUpdate: true,
      publishedByUid: OWNER_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 5. All signed-in users (Teacher and even pending/other signed-in users) CAN read app_releases/current
  await assertSucceeds(teacherDb.collection("app_releases").doc("current").get());
  await assertSucceeds(outsiderDb.collection("app_releases").doc("current").get());

  // 6. Unauthenticated users CANNOT read or write app_releases
  await assertFails(unauthDb.collection("app_releases").doc("current").get());
  await assertFails(unauthDb.collection("app_releases").doc("current").set(makeRelease()));
});






