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
  // Mirror assigned Class 6-A onto /users/{uid} (exact production TeacherApprovalRepository flow)
  await assertSucceeds(
    principalDb.collection("users").doc(newTeacherUid).set(
      validUserRolePayload(newTeacherUid, "TEACHER", now, {
        email: newTeacherEmail,
        displayName: "Kavita Verma",
        isClassTeacher: true,
        classTeacherClass: "6",
        classTeacherSection: "A",
        assignedClasses: ["6"],
        assignedSections: ["A"],
        assignedClassSections: ["6_A"],
        canMarkClassAttendance: true,
      })
    )
  );

  // 8. APPROVED teacher IMMEDIATELY sees ONLY assigned Class 6-A students in the central DB,
  //    while whole-school unfiltered queries are strictly BLOCKED at the database level!
  await assertFails(
    newTeacherDb.collection("students").where("ownerId", "==", OWNER_UID).get()
  );
  const studentsSnap = await assertSucceeds(
    newTeacherDb
      .collection("students")
      .where("ownerId", "==", OWNER_UID)
      .where("className", "==", "6")
      .where("section", "==", "A")
      .get()
  );
  if (studentsSnap.size !== 1) {
    throw new Error(`Expected approved teacher to see 1 existing central student in Class 6-A, got ${studentsSnap.size}`);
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

test("18. Dakshata Tracker & Exam Management: role-scoped marks entry, approval lock workflow, competency assessments, and remedial plans", async () => {
  const now = new Date(Date.now() - 2000);
  const teacherAssignedUid = "dakshata_teacher_6a";
  const outsiderUid = "dakshata_outsider";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("school_settings").doc(OWNER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: [OWNER_UID, teacherAssignedUid],
      roleByUid: { [OWNER_UID]: "PRINCIPAL", [teacherAssignedUid]: "TEACHER" },
    });
    await adminDb.collection("users").doc(teacherAssignedUid).set({
      uid: teacherAssignedUid,
      ownerId: OWNER_UID,
      displayName: "Sunita Verma",
      email: "sunita@school.in",
      role: "TEACHER",
      accountStatus: "APPROVED",
      isClassTeacher: true,
      classTeacherClass: "6",
      classTeacherSection: "A",
      assignedClasses: ["6"],
      assignedSections: ["A"],
      assignedClassSections: ["6_A"],
      assignedBusRouteIds: [],
      assignedBusRouteNos: [],
      canMarkClassAttendance: true,
      canMarkBusAttendance: false,
      updatedByUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID, { email: "jaiswaldilip8@gmail.com", email_verified: true }).firestore();
  const teacherDb = testEnv.authenticatedContext(teacherAssignedUid, { email: "sunita@school.in", email_verified: true }).firestore();
  const outsiderDb = testEnv.authenticatedContext(outsiderUid, { email: "outsider@example.com", email_verified: true }).firestore();

  // 1. Config: Principal can save exam config; Teacher CANNOT overwrite config; Outsider CANNOT read
  const configPayload = {
    ownerId: OWNER_UID,
    academicSession: "2026-27",
    competencyScaleMode: "LEVEL_1_4",
    enforcePassFail: false,
    enableClassRank: true,
    remedialThresholdPercent: 40,
    allowNegativeMarks: false,
    subjects: [{ name: "Mathematics", hindiName: "गणित", active: true }],
    gradeBands: [{ minPercent: 90, maxPercent: 100, grade: "A+", remark: "Outstanding" }],
    classPolicies: { "1-2": "COMPETENCY_FIRST", "3-5": "HYBRID", "6-8": "MARKS_AND_COMPETENCY" },
    updatedByUid: OWNER_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(principalDb.collection("dakshata_exam_configs").doc(OWNER_UID).set(configPayload));
  await assertFails(teacherDb.collection("dakshata_exam_configs").doc(OWNER_UID).set({ ...configPayload, updatedByUid: teacherAssignedUid }));
  await assertSucceeds(teacherDb.collection("dakshata_exam_configs").doc(OWNER_UID).get());
  await assertFails(outsiderDb.collection("dakshata_exam_configs").doc(OWNER_UID).get());

  // 2. Exam Creation: Principal creates Quarterly Exam; Teacher can create Unit Test ONLY for assigned Class 6-A
  const makeExam = (overrides = {}) => ({
    ownerId: OWNER_UID,
    academicSession: "2026-27",
    examName: "Quarterly Exam 2026",
    examType: "QUARTERLY",
    unitTestNumber: 0,
    className: "6",
    section: "A",
    subjectName: "Mathematics",
    topicOrChapter: "Fractions & Decimals",
    examDateDdMmYyyy: "15-09-2026",
    maxMarks: 50,
    passingMarks: 17,
    assessmentCategory: "Summative",
    durationMinutes: 90,
    marksDeadlineDdMmYyyy: "25-09-2026",
    resultPublishDateDdMmYyyy: "30-09-2026",
    competenciesTested: ["Fractions", "Problem solving"],
    status: "MARKS_ENTRY",
    createdByUid: OWNER_UID,
    createdByName: "Principal",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  });
  await assertSucceeds(principalDb.collection("dakshata_exams").doc("exam_q1_6a").set(makeExam()));
  // Teacher can create Unit Test for assigned 6-A
  await assertSucceeds(
    teacherDb.collection("dakshata_exams").doc("exam_ut1_6a").set(
      makeExam({ examName: "Unit Test 1", examType: "UNIT_TEST", unitTestNumber: 1, maxMarks: 20, passingMarks: 7, createdByUid: teacherAssignedUid, createdByName: "Sunita Verma" })
    )
  );
  // Teacher CANNOT create Unit Test for unassigned Class 7-A
  await assertFails(
    teacherDb.collection("dakshata_exams").doc("exam_ut1_7a").set(
      makeExam({ examName: "Unit Test 1", examType: "UNIT_TEST", unitTestNumber: 1, className: "7", createdByUid: teacherAssignedUid, createdByName: "Sunita Verma" })
    )
  );

  // 3. Marks Sheet: Teacher enters DRAFT & SUBMITS for assigned 6-A; blocked on unassigned 7-A; blocked once SUBMITTED/LOCKED
  const makeSheet = (overrides = {}) => ({
    ownerId: OWNER_UID,
    academicSession: "2026-27",
    examId: "exam_q1_6a",
    examName: "Quarterly Exam 2026",
    examType: "QUARTERLY",
    className: "6",
    section: "A",
    subjectName: "Mathematics",
    maxMarks: 50,
    passingMarks: 17,
    status: "DRAFT",
    submittedByUid: "",
    submittedByName: "",
    submittedAtMillis: 0,
    reviewedByUid: "",
    reviewedByName: "",
    reviewRemarks: "",
    lockedByUid: "",
    lockedAtMillis: 0,
    entries: { stu_1: { status: "PRESENT", marks: 42, remark: "Very Good" }, stu_2: { status: "AB", remark: "Absent" } },
    auditHistory: [],
    updatedByUid: teacherAssignedUid,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  });
  await assertSucceeds(teacherDb.collection("dakshata_marks_sheets").doc("ms_6a_math").set(makeSheet()));
  // Unassigned class 7-A must be denied
  await assertFails(teacherDb.collection("dakshata_marks_sheets").doc("ms_7a_math").set(makeSheet({ className: "7" })));
  // Teacher submits marks for approval
  await assertSucceeds(
    teacherDb.collection("dakshata_marks_sheets").doc("ms_6a_math").update({
      status: "SUBMITTED",
      submittedByUid: teacherAssignedUid,
      submittedByName: "Sunita Verma",
      submittedAtMillis: Date.now(),
      updatedByUid: teacherAssignedUid,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Once SUBMITTED, Teacher CANNOT edit marks!
  await assertFails(
    teacherDb.collection("dakshata_marks_sheets").doc("ms_6a_math").update({
      entries: { stu_1: { status: "PRESENT", marks: 50, remark: "Tampered" } },
      updatedByUid: teacherAssignedUid,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Principal returns marks for correction -> Teacher CAN edit again!
  await assertSucceeds(
    principalDb.collection("dakshata_marks_sheets").doc("ms_6a_math").update({
      status: "RETURNED",
      reviewedByUid: OWNER_UID,
      reviewedByName: "Principal",
      reviewRemarks: "Recheck Roll 2",
      updatedByUid: OWNER_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    teacherDb.collection("dakshata_marks_sheets").doc("ms_6a_math").update({
      status: "SUBMITTED",
      entries: { stu_1: { status: "PRESENT", marks: 44, remark: "Verified" } },
      updatedByUid: teacherAssignedUid,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  // Principal approves & locks
  await assertSucceeds(
    principalDb.collection("dakshata_marks_sheets").doc("ms_6a_math").update({
      status: "LOCKED",
      lockedByUid: OWNER_UID,
      lockedAtMillis: Date.now(),
      updatedByUid: OWNER_UID,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  // Teacher CANNOT edit locked marks
  await assertFails(
    teacherDb.collection("dakshata_marks_sheets").doc("ms_6a_math").update({
      status: "DRAFT",
      updatedByUid: teacherAssignedUid,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // 4. Competency Records & Remedial Plans: Teacher allowed on 6-A, denied on 7-A
  const makeCompRec = (overrides = {}) => ({
    ownerId: OWNER_UID,
    academicSession: "2026-27",
    studentId: "stu_1",
    studentName: "Aarav Sharma",
    className: "6",
    section: "A",
    subjectName: "Mathematics",
    competencyId: "comp_math_fractions",
    competencyTitle: "Fractions",
    assessmentDateDdMmYyyy: "18-09-2026",
    assessmentMethod: "Worksheet",
    level: 3,
    remarks: "Good conceptual clarity",
    evidenceNote: "Solved 8/10 fraction problems",
    assessedByUid: teacherAssignedUid,
    assessedByName: "Sunita Verma",
    assessedAtMillis: Date.now(),
    createdAt: now,
    updatedAt: now,
    ...overrides,
  });
  await assertSucceeds(teacherDb.collection("dakshata_competency_records").doc("cr_1").set(makeCompRec()));
  await assertFails(teacherDb.collection("dakshata_competency_records").doc("cr_2").set(makeCompRec({ className: "7" })));

  const makeRemedial = (overrides = {}) => ({
    ownerId: OWNER_UID,
    academicSession: "2026-27",
    studentId: "stu_2",
    studentName: "Rohan Verma",
    className: "6",
    section: "A",
    subjectName: "Mathematics",
    triggerReason: "Below 40% in Quarterly Exam",
    activityType: "WORKSHEET",
    activityDescription: "Daily 15-min basic multiplication & fractions worksheet",
    assignedDateDdMmYyyy: "20-09-2026",
    teacherUid: teacherAssignedUid,
    teacherName: "Sunita Verma",
    completionStatus: "ASSIGNED",
    initialCompetencyLevel: 1,
    reassessmentCompetencyLevel: 0,
    reassessmentMarksPercent: 0,
    improvementNote: "",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  });
  await assertSucceeds(teacherDb.collection("dakshata_remedial_plans").doc("rem_1").set(makeRemedial()));
  await assertFails(teacherDb.collection("dakshata_remedial_plans").doc("rem_2").set(makeRemedial({ className: "7" })));
  await assertFails(outsiderDb.collection("dakshata_remedial_plans").doc("rem_1").get());
});

test("19. Staff & Teacher Master Directory (/staff_records): Principal CRUD & bulk import, Teacher read-only, Outsider denied, schema enforced", async () => {
  const teacherUid = "staff_dir_teacher_1";
  const outsiderUid = "staff_dir_outsider_1";
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: [OWNER_UID, teacherUid],
      roleByUid: { [OWNER_UID]: "PRINCIPAL", [teacherUid]: "TEACHER" },
    });
    await db.collection("users").doc(teacherUid).set({
      uid: teacherUid,
      ownerId: OWNER_UID,
      displayName: "Sunita Verma",
      email: "sunita@school.edu",
      role: "TEACHER",
      accountStatus: "APPROVED",
      isClassTeacher: true,
      classTeacherClass: "6",
      classTeacherSection: "A",
      assignedClasses: ["6"],
      assignedSections: ["A"],
      assignedClassSections: ["6_A"],
      assignedBusRouteIds: [],
      assignedBusRouteNos: [],
      canMarkClassAttendance: true,
      canMarkBusAttendance: false,
      updatedByUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID, { email: "jaiswaldilip8@gmail.com", email_verified: true }).firestore();
  const teacherDb = testEnv.authenticatedContext(teacherUid, { email: "sunita@school.edu", email_verified: true }).firestore();
  const outsiderDb = testEnv.authenticatedContext(outsiderUid, { email: "outsider@example.com", email_verified: true }).firestore();

  const makeStaffDoc = (overrides = {}) => ({
    ownerId: OWNER_UID,
    employeeCode: "TCH-1001",
    fullName: "सुनीता वर्मा",
    fatherOrSpouseName: "श्री राजेश वर्मा",
    gender: "FEMALE",
    dateOfBirth: "14-05-1989",
    bloodGroup: "B+",
    socialCategory: "OBC",
    staffCategory: "TEACHING",
    role: "TEACHER",
    designation: "उच्च माध्यमिक शिक्षक (Maths)",
    department: "Middle Wing (Classes 6–8)",
    qualification: "M.Sc. Mathematics, B.Ed.",
    experienceYears: 8,
    employmentType: "REGULAR",
    joiningDate: "01-07-2018",
    status: "ACTIVE",
    isClassTeacher: true,
    assignedClass: "6",
    assignedSection: "A",
    assignedSubjects: ["Mathematics", "Science"],
    busRouteNo: "",
    mobileNumber: "9826012345",
    alternateMobile: "",
    email: "sunita@school.edu",
    address: "एबी रोड, शाजापुर (म.प्र.)",
    teacherPortalCode: "TCH-1001",
    aadhaarLast4: "4321",
    samagraId: "123456789",
    remarks: "Class Teacher 6-A",
    updatedByUid: OWNER_UID,
    updatedByName: "Principal",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  });

  await assertSucceeds(principalDb.collection("staff_records").doc("staff_1").set(makeStaffDoc()));

  const batch = principalDb.batch();
  batch.set(
    principalDb.collection("staff_records").doc("staff_2"),
    makeStaffDoc({
      employeeCode: "TRN-2001",
      fullName: "रमेश पाटीदार",
      gender: "MALE",
      staffCategory: "TRANSPORT",
      role: "DRIVER",
      designation: "School Bus Driver",
      department: "Transport & Bus Fleet",
      isClassTeacher: false,
      assignedClass: "",
      assignedSection: "",
      assignedSubjects: [],
      busRouteNo: "R-01",
    })
  );
  batch.set(
    principalDb.collection("staff_records").doc("staff_3"),
    makeStaffDoc({
      employeeCode: "ADM-3001",
      fullName: "अमित जोशी",
      gender: "MALE",
      staffCategory: "ADMINISTRATION",
      role: "COMPUTER_OPERATOR",
      designation: "Office Computer Operator",
      department: "Administration & Office",
      isClassTeacher: false,
      assignedClass: "",
      assignedSection: "",
      assignedSubjects: [],
    })
  );
  await assertSucceeds(batch.commit());

  await assertSucceeds(
    principalDb.collection("staff_records").doc("staff_1").update({
      designation: "वरिष्ठ शिक्षक (Maths & Science)",
      experienceYears: 9,
      assignedSubjects: ["Mathematics", "Science", "Computer"],
      updatedByUid: OWNER_UID,
      updatedByName: "Principal",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(teacherDb.collection("staff_records").doc("staff_1").get());
  await assertSucceeds(teacherDb.collection("staff_records").where("ownerId", "==", OWNER_UID).get());
  await assertFails(
    teacherDb.collection("staff_records").doc("staff_4").set(makeStaffDoc({ employeeCode: "TCH-9999", updatedByUid: teacherUid }))
  );
  await assertFails(
    teacherDb.collection("staff_records").doc("staff_1").update({
      designation: "Hacked",
      updatedByUid: teacherUid,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(teacherDb.collection("staff_records").doc("staff_1").delete());

  await assertFails(outsiderDb.collection("staff_records").doc("staff_1").get());
  await assertFails(outsiderDb.collection("staff_records").where("ownerId", "==", OWNER_UID).get());
  await assertFails(
    outsiderDb.collection("staff_records").doc("staff_out").set(makeStaffDoc({ updatedByUid: OUTSIDER_UID }))
  );

  await assertFails(
    principalDb.collection("staff_records").doc("bad_extra").set(makeStaffDoc({ hackedField: true }))
  );
  await assertFails(
    principalDb.collection("staff_records").doc("bad_cat").set(makeStaffDoc({ staffCategory: "INVALID" }))
  );
  await assertFails(
    principalDb.collection("staff_records").doc("bad_exp").set(makeStaffDoc({ experienceYears: -2 }))
  );
  await assertFails(
    principalDb.collection("staff_records").doc("bad_uid").set(makeStaffDoc({ updatedByUid: teacherUid }))
  );
  await assertFails(
    principalDb.collection("staff_records").doc("staff_1").update({
      createdAt: new Date(Date.now() - 100),
      updatedByUid: OWNER_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertSucceeds(principalDb.collection("staff_records").doc("staff_3").delete());
});

test("20. Approved General Teacher (Reena Jaiswal scenario) can save Class 9-A attendance, Principal dynamic approval & attendance toggles take effect immediately", async () => {
  const now = new Date(Date.now() - 4000);
  const reenaUid = "teacher_reena_jaiswal_uid";
  const reenaEmail = "reena.jaiswal@school.edu";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: [OWNER_UID, reenaUid],
      authorizedEmails: [reenaEmail],
      roleByUid: { [OWNER_UID]: "PRINCIPAL", [reenaUid]: "TEACHER" },
      roleByEmail: { [reenaEmail]: "TEACHER" },
    });
    await db.collection("users").doc(reenaUid).set(
      validUserRolePayload(reenaUid, "TEACHER", now, {
        email: reenaEmail,
        displayName: "Reena Jaiswal",
        accountStatus: "APPROVED",
        isClassTeacher: false,
        assignedClasses: [],
        assignedSections: [],
        assignedClassSections: [],
        canMarkClassAttendance: true,
      })
    );
    await db.collection("staff_profiles").doc(reenaUid).set({
      userId: reenaUid,
      ownerId: OWNER_UID,
      staffUniqueId: "TCH-9001",
      displayName: "Reena Jaiswal",
      email: reenaEmail,
      role: "TEACHER",
      designation: "Teacher",
      assignedClass: "",
      assignedSection: "",
      accountStatus: "APPROVED",
      assignedClasses: [],
      assignedSections: [],
      canMarkAttendance: true,
      canAccessStudents: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "jaiswaldilip8@gmail.com",
    email_verified: true,
  }).firestore();
  const reenaDb = testEnv.authenticatedContext(reenaUid, {
    email: reenaEmail,
    email_verified: true,
  }).firestore();

  const doc9A = `${OWNER_UID}_2026-11-30_9_A`;
  const make9APayload = (presentCount, absentCount) => ({
    ownerId: OWNER_UID,
    authorizedUids: [OWNER_UID, reenaUid],
    dateIso: "2026-11-30",
    className: "9",
    section: "A",
    totalStudents: 2,
    presentCount,
    absentCount,
    leaveCount: 0,
    entries: { stu_1: "PRESENT", stu_2: absentCount > 0 ? "ABSENT" : "PRESENT" },
    markedByUid: reenaUid,
    markedByName: "Reena Jaiswal",
    markedByRole: "TEACHER",
    createdAt: now,
    updatedAt: now,
  });

  // 1. Strict fail-closed policy: unassigned teacher without 9-A assignment is DENIED even if legacy flag is true
  await assertFails(
    reenaDb.collection("attendance_records").doc(doc9A).set(make9APayload(1, 1))
  );

  // 1b. Principal assigns Class 9-A explicitly -> Teacher CAN immediately create & update Class 9-A attendance!
  await assertSucceeds(
    principalDb.collection("users").doc(reenaUid).update({
      assignedClasses: ["9"],
      assignedSections: ["A"],
      assignedClassSections: ["9_A"],
      canMarkClassAttendance: true,
      updatedByUid: OWNER_UID,
      updatedAt: new Date(Date.now() - 1200),
    })
  );
  await assertSucceeds(
    reenaDb.collection("attendance_records").doc(doc9A).set(make9APayload(1, 1))
  );
  await assertSucceeds(
    reenaDb.collection("attendance_records").doc(doc9A).update({
      totalStudents: 2,
      presentCount: 2,
      absentCount: 0,
      leaveCount: 0,
      entries: { stu_1: "PRESENT", stu_2: "PRESENT" },
      markedByUid: reenaUid,
      markedByName: "Reena Jaiswal",
      markedByRole: "TEACHER",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 2. Principal toggles her attendance permission OFF dynamically -> immediately DENIED!
  await assertSucceeds(
    principalDb.collection("users").doc(reenaUid).update({
      canMarkClassAttendance: false,
      updatedByUid: OWNER_UID,
      updatedAt: new Date(Date.now() - 900),
    })
  );
  await assertFails(
    reenaDb.collection("attendance_records").doc(doc9A).update({
      presentCount: 1,
      absentCount: 1,
      entries: { stu_1: "PRESENT", stu_2: "ABSENT" },
      markedByUid: reenaUid,
      markedByName: "Reena Jaiswal",
      markedByRole: "TEACHER",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // 3. Principal grants explicit teacher_permission_grants with globalMarkAttendance=true -> works even if school-wide teacherCanMarkAttendance is false!
  await assertSucceeds(
    principalDb.collection("school_settings").doc(OWNER_UID).update({
      teacherCanMarkAttendance: false,
      updatedAt: new Date(Date.now() - 750),
    })
  );
  await assertSucceeds(
    principalDb
      .collection("teacher_permission_grants")
      .doc(`${OWNER_UID}_${reenaUid}`)
      .set({
        ownerId: OWNER_UID,
        teacherUid: reenaUid,
        teacherName: "Reena Jaiswal",
        globalMarkAttendance: true,
        updatedByUid: OWNER_UID,
        updatedByName: "Principal",
        updatedAtMillis: Date.now(),
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertSucceeds(
    reenaDb.collection("attendance_records").doc(doc9A).update({
      presentCount: 1,
      absentCount: 1,
      entries: { stu_1: "PRESENT", stu_2: "ABSENT" },
      markedByUid: reenaUid,
      markedByName: "Reena Jaiswal",
      markedByRole: "TEACHER",
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // 4. Principal toggles her approved status OFF (INACTIVE + removes from school_settings) -> immediately DENIED even with prior grant!
  await assertSucceeds(
    principalDb.collection("school_settings").doc(OWNER_UID).update({
      authorizedUids: [OWNER_UID],
      authorizedEmails: [],
      roleByUid: { [OWNER_UID]: "PRINCIPAL" },
      roleByEmail: {},
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    principalDb.collection("users").doc(reenaUid).update({
      accountStatus: "INACTIVE",
      canMarkClassAttendance: false,
      updatedByUid: OWNER_UID,
      updatedAt: new Date(Date.now() - 450),
    })
  );
  await assertFails(
    reenaDb.collection("attendance_records").doc(doc9A).update({
      presentCount: 2,
      absentCount: 0,
      entries: { stu_1: "PRESENT", stu_2: "PRESENT" },
      markedByUid: reenaUid,
      markedByName: "Reena Jaiswal",
      markedByRole: "TEACHER",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("22. Section E classSectionsMap, imported teacher verified-email staff_records self-read, and reconciliation/class-teacher audit logs", async () => {
  const now = new Date(Date.now() - 2000);
  const importedTeacherUid = "imported_teacher_uid_1";
  const otherUserUid = "outsider_teacher_uid_2";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(OWNER_UID).set(validSchoolSettingsPayload(now));
    await db.collection("staff_records").doc("staff_emp_101").set({
      ownerId: OWNER_UID,
      employeeCode: "EMP-101",
      fullName: "Rajesh Sharma",
      fatherOrSpouseName: "",
      gender: "MALE",
      dateOfBirth: "1985-05-10",
      bloodGroup: "",
      socialCategory: "GEN",
      staffCategory: "TEACHING",
      role: "TEACHER",
      designation: "Senior Teacher",
      department: "Middle Wing (Classes 6–8)",
      qualification: "M.Sc., B.Ed.",
      experienceYears: 10,
      employmentType: "REGULAR",
      joiningDate: "2018-07-01",
      status: "ACTIVE",
      isClassTeacher: false,
      assignedClass: "6",
      assignedSection: "E",
      assignedSubjects: ["Mathematics"],
      busRouteNo: "",
      mobileNumber: "9876543210",
      alternateMobile: "",
      email: "rajesh.sharma@school.edu",
      address: "Shajapur",
      teacherPortalCode: "",
      aadhaarLast4: "",
      samagraId: "",
      remarks: "",
      updatedByUid: OWNER_UID,
      updatedByName: "Principal",
      createdAt: now,
      updatedAt: now,
    });
  });

  const principalDb = testEnv
    .authenticatedContext(OWNER_UID, { email: "jaiswaldilip8@gmail.com", email_verified: true })
    .firestore();
  const teacherDb = testEnv
    .authenticatedContext(TEACHER1_UID, { email: "teacher1@school.edu", email_verified: true })
    .firestore();
  const importedTeacherDb = testEnv
    .authenticatedContext(importedTeacherUid, { email: "rajesh.sharma@school.edu", email_verified: true })
    .firestore();
  const outsiderDb = testEnv
    .authenticatedContext(otherUserUid, { email: "stranger@other.edu", email_verified: true })
    .firestore();

  // 1. Principal can persist independent classSectionsMap (Class 6-E, Class 7-E); Teacher CANNOT
  await assertSucceeds(
    principalDb.collection("school_settings").doc(OWNER_UID).update({
      classSectionsMap: {
        "6": ["A", "B", "C", "D", "E"],
        "7": ["A", "B", "C", "D", "E"],
      },
      customSections: ["A", "B", "C", "D", "E"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    teacherDb.collection("school_settings").doc(OWNER_UID).update({
      classSectionsMap: { "6": ["A", "E"] },
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // 2. Imported teacher with verified email CAN read their own staff_records doc for activation; stranger CANNOT
  await assertSucceeds(importedTeacherDb.collection("staff_records").doc("staff_emp_101").get());
  await assertFails(outsiderDb.collection("staff_records").doc("staff_emp_101").get());

  // 3. New immutable audit_logs actions: STUDENT_RECONCILIATION, CLASS_TEACHER_CHANGED, TEACHER_ACCOUNT_ACTIVATED
  await assertSucceeds(
    principalDb.collection("audit_logs").doc("audit_reconcile_1").set({
      ownerId: OWNER_UID,
      action: "STUDENT_RECONCILIATION",
      actorUid: OWNER_UID,
      actorName: "Principal",
      actorRole: "PRINCIPAL",
      targetUid: OWNER_UID,
      targetName: "students_master.xlsx",
      details: "Reconciled Section E for Classes 6 and 7",
      timestampMillis: Date.now(),
      createdAt: now,
    })
  );
  await assertSucceeds(
    principalDb.collection("audit_logs").doc("audit_ct_change_1").set({
      ownerId: OWNER_UID,
      action: "CLASS_TEACHER_CHANGED",
      actorUid: OWNER_UID,
      actorName: "Principal",
      actorRole: "PRINCIPAL",
      targetUid: "EMP-101",
      targetName: "Rajesh Sharma",
      details: "Class 7-E Class Teacher replaced Teacher A -> Rajesh Sharma",
      timestampMillis: Date.now(),
      createdAt: now,
    })
  );
  await assertSucceeds(
    importedTeacherDb.collection("audit_logs").doc("audit_activate_1").set({
      ownerId: OWNER_UID,
      action: "TEACHER_ACCOUNT_ACTIVATED",
      actorUid: importedTeacherUid,
      actorName: "Rajesh Sharma",
      actorRole: "TEACHER",
      targetUid: importedTeacherUid,
      targetName: "Rajesh Sharma",
      targetEmail: "rajesh.sharma@school.edu",
      details: "First-time Google Auth activation linked to EMP-101",
      timestampMillis: Date.now(),
      createdAt: now,
    })
  );
  // Audit logs remain strictly immutable
  await assertFails(
    principalDb.collection("audit_logs").doc("audit_reconcile_1").update({ details: "tampered" })
  );
  await assertFails(
    principalDb.collection("audit_logs").doc("audit_reconcile_1").delete()
  );
});

test("23. Database-level student class-section scoping, imported Class Teacher attendance, and immediate Admin revocation", async () => {
  const now = new Date(Date.now() - 4000);
  const importedCtUid = "imported_ct_6e_uid";
  const importedCtEmail = "imported.ct6e@school.edu";
  const unassignedTeacherUid = "unassigned_teacher_uid";
  const unassignedTeacherEmail = "unassigned@school.edu";
  const ctDocId = `${OWNER_UID}_6_E`;

  const makeStudent = (name, className, section, rollNo) => ({
    ownerId: OWNER_UID,
    authorizedUids: [OWNER_UID, importedCtUid, unassignedTeacherUid],
    scholarNo: `SCH-${className}-${section}-${rollNo}`,
    rollNo,
    name,
    fatherName: "Father Name",
    motherName: "Mother Name",
    dateOfBirth: "2014-05-10",
    gender: "MALE",
    category: "GEN",
    bloodGroup: "O+",
    className,
    section,
    busRouteNo: "",
    transportMode: "WALKING",
    previousSchool: "",
    mobileNumber: "9876543210",
    alternateMobile: "",
    email: "",
    villageName: "Shajapur",
    address: "Shajapur",
    aadhaarNumber: "",
    penNumber: "",
    samagraId: "",
    apaarId: "",
    udiseStatus: "COMPLETED",
    eduPortalStatus: "MAPPED",
    photoBase64: "",
    photoThumbnailBase64: "",
    parentsPhotoBase64: "",
    documentCount: 0,
    updatedByUid: OWNER_UID,
    updatedByName: "Principal",
    createdAt: now,
    updatedAt: now,
  });

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...validSchoolSettingsPayload(now),
      teacherCanMarkAttendance: false, // Even when global toggle is OFF, active Class Teacher must work
      authorizedUids: [OWNER_UID, importedCtUid, unassignedTeacherUid],
      authorizedEmails: [importedCtEmail, unassignedTeacherEmail],
      roleByUid: {
        [OWNER_UID]: "PRINCIPAL",
        [importedCtUid]: "TEACHER",
        [unassignedTeacherUid]: "TEACHER",
      },
      roleByEmail: {
        [importedCtEmail]: "TEACHER",
        [unassignedTeacherEmail]: "TEACHER",
      },
    });
    await db.collection("users").doc(importedCtUid).set(
      validUserRolePayload(importedCtUid, "TEACHER", now, {
        email: importedCtEmail,
        displayName: "Imported Class Teacher 6E",
        accountStatus: "APPROVED",
        isClassTeacher: true,
        classTeacherClass: "6",
        classTeacherSection: "E",
        assignedClassSections: ["6_E"],
        assignedClasses: ["6"],
        assignedSections: ["E"],
        canMarkClassAttendance: true,
      })
    );
    await db.collection("staff_profiles").doc(importedCtUid).set({
      userId: importedCtUid,
      ownerId: OWNER_UID,
      staffUniqueId: "EMP-6E",
      displayName: "Imported Class Teacher 6E",
      email: importedCtEmail,
      role: "TEACHER",
      designation: "Class Teacher",
      assignedClass: "6",
      assignedSection: "E",
      accountStatus: "APPROVED",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(unassignedTeacherUid).set(
      validUserRolePayload(unassignedTeacherUid, "TEACHER", now, {
        email: unassignedTeacherEmail,
        displayName: "Unassigned Teacher",
        accountStatus: "APPROVED",
        isClassTeacher: false,
        assignedClassSections: [],
        assignedClasses: [],
        assignedSections: [],
        canMarkClassAttendance: false,
      })
    );
    // Pre-imported Class Teacher assignment with blank teacherAuthUid (matched by verified email)
    await db.collection("class_teacher_assignments").doc(ctDocId).set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, importedCtUid],
      className: "6",
      section: "E",
      teacherUserId: "EMP-6E",
      teacherAuthUid: "",
      teacherName: "Imported Class Teacher 6E",
      teacherEmail: importedCtEmail,
      teacherMobile: "9876543210",
      academicSession: "2026-27",
      assignmentType: "CLASS_TEACHER",
      active: true,
      assignedByUid: OWNER_UID,
      assignedByName: "Principal",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("students").doc("stu_6e_1").set(makeStudent("Aarav Verma", "6", "E", "1"));
    await db.collection("students").doc("stu_6a_1").set(makeStudent("Diya Joshi", "6", "A", "1"));
    await db.collection("students").doc("stu_7e_1").set(makeStudent("Kabir Singh", "7", "E", "1"));
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "jaiswaldilip8@gmail.com",
    email_verified: true,
  }).firestore();
  const importedCtDb = testEnv.authenticatedContext(importedCtUid, {
    email: importedCtEmail,
    email_verified: true,
  }).firestore();
  const unassignedDb = testEnv.authenticatedContext(unassignedTeacherUid, {
    email: unassignedTeacherEmail,
    email_verified: true,
  }).firestore();

  // 1) Database-level student visibility enforcement:
  // Principal can read all school students
  await assertSucceeds(
    principalDb.collection("students").where("ownerId", "==", OWNER_UID).get()
  );

  // Teacher assigned ONLY to Class 6-E CAN query Class 6-E and get stu_6e_1
  await assertSucceeds(
    importedCtDb.collection("students")
      .where("ownerId", "==", OWNER_UID)
      .where("className", "==", "6")
      .where("section", "==", "E")
      .get()
  );
  await assertSucceeds(importedCtDb.collection("students").doc("stu_6e_1").get());

  // Teacher assigned ONLY to Class 6-E CANNOT query whole school, Class 6-A, or get Class 7-E
  await assertFails(
    importedCtDb.collection("students").where("ownerId", "==", OWNER_UID).get()
  );
  await assertFails(
    importedCtDb.collection("students")
      .where("ownerId", "==", OWNER_UID)
      .where("className", "==", "6")
      .where("section", "==", "A")
      .get()
  );
  await assertFails(importedCtDb.collection("students").doc("stu_6a_1").get());
  await assertFails(importedCtDb.collection("students").doc("stu_7e_1").get());

  // Unassigned teacher CANNOT read any students
  await assertFails(
    unassignedDb.collection("students")
      .where("ownerId", "==", OWNER_UID)
      .where("className", "==", "6")
      .where("section", "==", "E")
      .get()
  );
  await assertFails(unassignedDb.collection("students").doc("stu_6e_1").get());

  // 2) Imported Class Teacher can mark attendance for Class 6-E EVEN BEFORE self-linking UID and with global toggle OFF
  await assertSucceeds(
    importedCtDb.collection("attendance_records").doc(`${OWNER_UID}_2026-12-02_6_E`).set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, importedCtUid],
      dateIso: "2026-12-02",
      className: "6",
      section: "E",
      totalStudents: 1,
      presentCount: 1,
      absentCount: 0,
      leaveCount: 0,
      entries: { stu_6e_1: "PRESENT" },
      markedByUid: importedCtUid,
      markedByName: "Imported Class Teacher 6E",
      markedByRole: "TEACHER",
      createdAt: now,
      updatedAt: now,
    })
  );
  // Cannot mark attendance for another class-section (Class 6-A)
  await assertFails(
    importedCtDb.collection("attendance_records").doc(`${OWNER_UID}_2026-12-02_6_A`).set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, importedCtUid],
      dateIso: "2026-12-02",
      className: "6",
      section: "A",
      totalStudents: 1,
      presentCount: 1,
      absentCount: 0,
      leaveCount: 0,
      entries: { stu_6a_1: "PRESENT" },
      markedByUid: importedCtUid,
      markedByName: "Imported Class Teacher 6E",
      markedByRole: "TEACHER",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3) Imported Class Teacher can self-link ONLY teacherAuthUid once (cannot tamper with className/section/active)
  await assertFails(
    importedCtDb.collection("class_teacher_assignments").doc(ctDocId).update({
      teacherAuthUid: importedCtUid,
      className: "7",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    importedCtDb.collection("class_teacher_assignments").doc(ctDocId).update({
      teacherAuthUid: importedCtUid,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 4) Immediate Admin Revocation: Principal revokes mark permission for Class 6-E via teacher_permission_grants
  await assertSucceeds(
    principalDb.collection("teacher_permission_grants").doc(`${OWNER_UID}_${importedCtUid}`).set({
      ownerId: OWNER_UID,
      teacherUid: importedCtUid,
      teacherUserId: "EMP-6E",
      teacherName: "Imported Class Teacher 6E",
      teacherEmail: importedCtEmail,
      isClassTeacher: true,
      classTeacherClass: "6",
      classTeacherSection: "E",
      classSpecificGrants: {
        "6_E": {
          canViewStudents: true,
          canViewAttendance: true,
          canMarkAttendance: false,
          canEditAttendanceBeforeLock: false,
        },
      },
      updatedByUid: OWNER_UID,
      updatedByName: "Principal",
      updatedAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );
  // Immediately blocked from marking attendance for Class 6-E
  await assertFails(
    importedCtDb.collection("attendance_records").doc(`${OWNER_UID}_2026-12-03_6_E`).set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, importedCtUid],
      dateIso: "2026-12-03",
      className: "6",
      section: "E",
      totalStudents: 1,
      presentCount: 1,
      absentCount: 0,
      leaveCount: 0,
      entries: { stu_6e_1: "PRESENT" },
      markedByUid: importedCtUid,
      markedByName: "Imported Class Teacher 6E",
      markedByRole: "TEACHER",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 5) Principal can store optimized photoBase64 + photoThumbnailBase64 on student record
  await assertSucceeds(
    principalDb.collection("students").doc("stu_6e_1").update({
      photoBase64: "A".repeat(220000),
      photoThumbnailBase64: "B".repeat(12000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("BUS_STAFF role & attendance markedBy/role schema validation: Bus Staff marks assigned bus route, Teacher marks class attendance with markedBy & role, spoofing/invalid role rejected", async () => {
  const now = new Date(Date.now() - 5000);
  const busStaffUid = "bus_staff_user_1";
  const busStaffEmail = "busstaff1@shajapur.edu.in";
  const classTeacherUid = "class_teacher_6a_1";
  const classTeacherEmail = "classteacher6a@shajapur.edu.in";
  const routeId = "route_05";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: [OWNER_UID, busStaffUid, classTeacherUid],
      roleByUid: {
        [OWNER_UID]: "PRINCIPAL",
        [busStaffUid]: "BUS_STAFF",
        [classTeacherUid]: "TEACHER",
      },
      authorizedEmails: [busStaffEmail, classTeacherEmail],
      roleByEmail: {
        [busStaffEmail]: "BUS_STAFF",
        [classTeacherEmail]: "TEACHER",
      },
      teacherCanMarkAttendance: true,
    });
    await db.collection("users").doc(busStaffUid).set({
      uid: busStaffUid,
      ownerId: OWNER_UID,
      email: busStaffEmail,
      displayName: "Ramesh Bus Staff",
      role: "BUS_STAFF",
      accountStatus: "APPROVED",
      isClassTeacher: false,
      classTeacherClass: "",
      classTeacherSection: "",
      assignedClasses: [],
      assignedSections: [],
      assignedClassSections: [],
      assignedBusRouteIds: [routeId],
      assignedBusRouteNos: ["Route-05"],
      canMarkClassAttendance: false,
      canMarkBusAttendance: true,
      updatedByUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(classTeacherUid).set({
      uid: classTeacherUid,
      ownerId: OWNER_UID,
      email: classTeacherEmail,
      displayName: "Sunita Class Teacher",
      role: "TEACHER",
      accountStatus: "APPROVED",
      isClassTeacher: true,
      classTeacherClass: "6",
      classTeacherSection: "A",
      assignedClasses: ["6"],
      assignedSections: ["A"],
      assignedClassSections: ["6_A"],
      assignedBusRouteIds: [],
      assignedBusRouteNos: [],
      canMarkClassAttendance: true,
      canMarkBusAttendance: false,
      updatedByUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("bus_routes").doc(routeId).set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, busStaffUid],
      routeNo: "Route-05",
      routeName: "Shajapur - Bercha",
      busNumber: "MP-42-P-0505",
      stops: "Bus Stand, Bercha",
      driverName: "Ramesh",
      driverMobile: "9826011111",
      driverUid: busStaffUid,
      conductorName: "",
      conductorMobile: "",
      conductorUid: "",
      inchargeTeacherName: "",
      inchargeTeacherMobile: "",
      inchargeTeacherUid: "",
      active: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  const busStaffDb = testEnv.authenticatedContext(busStaffUid, {
    email: busStaffEmail,
    email_verified: true,
  }).firestore();
  const teacherDb = testEnv.authenticatedContext(classTeacherUid, {
    email: classTeacherEmail,
    email_verified: true,
  }).firestore();

  const busAttDocId = `${OWNER_UID}_2026-12-04_${routeId}_MORNING_PICKUP`;
  const validBusAttPayload = {
    ownerId: OWNER_UID,
    authorizedUids: [OWNER_UID, busStaffUid],
    dateIso: "2026-12-04",
    routeId,
    routeNo: "Route-05",
    busNumber: "MP-42-P-0505",
    tripType: "MORNING_PICKUP",
    attendanceEvent: "ARRIVAL",
    totalStudents: 1,
    boardedCount: 1,
    arrivedDroppedCount: 0,
    absentCount: 0,
    entries: { stu_1: "BOARDED" },
    entryTimestamps: { stu_1: "07:45 AM" },
    markedByUid: busStaffUid,
    markedByName: "Ramesh Bus Staff",
    markedByRole: "BUS_STAFF",
    markedBy: busStaffUid,
    role: "Bus Staff",
    lockStatus: "DRAFT",
    createdAt: now,
    updatedAt: now,
  };

  // 1) Bus Staff CANNOT spoof markedBy UID or pass an invalid source role
  await assertFails(
    busStaffDb.collection("transport_attendance").doc(busAttDocId).set({
      ...validBusAttPayload,
      markedBy: classTeacherUid,
    })
  );
  await assertFails(
    busStaffDb.collection("transport_attendance").doc(busAttDocId).set({
      ...validBusAttPayload,
      role: "InvalidSource",
    })
  );

  // 2) Bus Staff CAN create & update transport_attendance with markedBy == uid and role == "Bus Staff"
  await assertSucceeds(
    busStaffDb.collection("transport_attendance").doc(busAttDocId).set(validBusAttPayload)
  );
  await assertSucceeds(
    busStaffDb.collection("transport_attendance").doc(busAttDocId).update({
      boardedCount: 1,
      markedByUid: busStaffUid,
      markedBy: busStaffUid,
      role: "Bus Staff",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 3) Bus Staff CAN send BUS_ATTENDANCE_ARRIVAL notification, CANNOT create classroom attendance
  await assertSucceeds(
    busStaffDb.collection("app_notifications").doc("bus_staff_arrival_notif_1").set({
      ownerId: OWNER_UID,
      type: "BUS_ATTENDANCE_ARRIVAL",
      targetAudience: "ADMIN_PRINCIPAL",
      targetUid: "",
      title: "Bus Arrival Attendance Marked",
      message: "Route-05 morning pickup marked by Bus Staff.",
      applicantUid: "",
      applicantName: "",
      applicantEmail: "",
      applicantMobile: "",
      applicantDesignation: "Bus Staff",
      applicantSubject: "Route-05",
      registrationStatus: "SAVED",
      actorUid: busStaffUid,
      actorName: "Ramesh Bus Staff",
      readByUids: [],
      isRead: false,
      createdAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  const classAttDocId = `${OWNER_UID}_2026-12-04_6_A`;
  const validClassAttPayload = {
    ownerId: OWNER_UID,
    authorizedUids: [OWNER_UID, classTeacherUid],
    dateIso: "2026-12-04",
    className: "6",
    section: "A",
    totalStudents: 1,
    presentCount: 1,
    absentCount: 0,
    leaveCount: 0,
    entries: { stu_1: "PRESENT" },
    markedByUid: classTeacherUid,
    markedByName: "Sunita Class Teacher",
    markedByRole: "TEACHER",
    markedBy: classTeacherUid,
    role: "Teacher",
    createdAt: now,
    updatedAt: now,
  };

  await assertFails(
    busStaffDb.collection("attendance_records").doc(classAttDocId).set({
      ...validClassAttPayload,
      markedByUid: busStaffUid,
      markedBy: busStaffUid,
    })
  );

  // 4) Class Teacher CAN create & update attendance_records with markedBy == uid and role == "Teacher",
  //    AND can read Bus Staff transport_attendance to show source on the Class Teacher Dashboard
  await assertFails(
    teacherDb.collection("attendance_records").doc(classAttDocId).set({
      ...validClassAttPayload,
      role: "Student",
    })
  );
  await assertFails(
    teacherDb.collection("attendance_records").doc(classAttDocId).set({
      ...validClassAttPayload,
      markedBy: busStaffUid,
    })
  );
  await assertSucceeds(
    teacherDb.collection("attendance_records").doc(classAttDocId).set(validClassAttPayload)
  );
  await assertSucceeds(
    teacherDb.collection("attendance_records").doc(classAttDocId).update({
      presentCount: 1,
      markedByUid: classTeacherUid,
      markedBy: classTeacherUid,
      role: "Teacher",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    teacherDb.collection("transport_attendance").doc(busAttDocId).get()
  );
  // Bus Staff cannot read classroom attendance records
  await assertFails(
    busStaffDb.collection("attendance_records").doc(classAttDocId).get()
  );
});

test("Assigned Class Teacher (e.g. Mehrun Nisha) can pre-read missing attendance doc, create, and update their class attendance even before /users sync; unassigned classes remain denied", async () => {
  const mehrunUid = "mehrun_nisha_uid";
  const mehrunEmail = "nishamehrun971@gmail.com";
  const otherTeacherUid = "other_unassigned_teacher_uid";
  const now = new Date(Date.now() - 2000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(OWNER_UID).set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, otherTeacherUid],
      authorizedEmails: [mehrunEmail],
      roleByUid: { [OWNER_UID]: "PRINCIPAL", [otherTeacherUid]: "TEACHER" },
      roleByEmail: {},
      schoolName: "Sandipani Vidyalaya Shajapur",
      academicSession: "2026-27",
      teacherCanMarkAttendance: false,
      createdAt: now,
      updatedAt: now,
    });
    // Admin/Principal assigned Mehrun Nisha as Class Teacher of 6-A by email (before teacher first login / UID link)
    await db.collection("class_teacher_assignments").doc(`${OWNER_UID}_6_A`).set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID],
      className: "6",
      section: "A",
      teacherUserId: "TP65492268",
      teacherAuthUid: "",
      teacherName: "MEHRUN NISHA",
      teacherEmail: mehrunEmail,
      teacherMobile: "9893204388",
      academicSession: "2026-27",
      assignmentType: "CLASS_TEACHER",
      active: true,
      assignedByUid: OWNER_UID,
      assignedByName: "Principal",
      createdAt: now,
      updatedAt: now,
    });
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "jaiswaldilip8@gmail.com",
    email_verified: true,
  }).firestore();
  const mehrunDb = testEnv.authenticatedContext(mehrunUid, {
    email: mehrunEmail,
    email_verified: true,
  }).firestore();
  const otherTeacherDb = testEnv.authenticatedContext(otherTeacherUid, {
    email: "unassigned@school.org",
    email_verified: true,
  }).firestore();

  const att6A = `${OWNER_UID}_2026-12-05_6_A`;
  const att6B = `${OWNER_UID}_2026-12-05_6_B`;

  // 1) Mirror AttendanceRepository.saveAttendance: pre-check docRef.get() when today's doc does NOT exist yet!
  await assertSucceeds(mehrunDb.collection("attendance_records").doc(att6A).get());

  // 2) Mehrun Nisha creates attendance for her assigned class 6-A (even with empty roleByEmail & no /users doc)
  const payload6A = {
    ownerId: OWNER_UID,
    authorizedUids: [OWNER_UID, mehrunUid],
    dateIso: "2026-12-05",
    className: "6",
    section: "A",
    totalStudents: 2,
    presentCount: 2,
    absentCount: 0,
    leaveCount: 0,
    entries: { stu_1: "PRESENT", stu_2: "PRESENT" },
    markedByUid: mehrunUid,
    markedByName: "MEHRUN NISHA",
    markedByRole: "TEACHER",
    markedBy: mehrunUid,
    role: "Teacher",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(mehrunDb.collection("attendance_records").doc(att6A).set(payload6A));

  // 3) Mehrun Nisha reads back & updates attendance for 6-A before lock
  await assertSucceeds(mehrunDb.collection("attendance_records").doc(att6A).get());
  await assertSucceeds(
    mehrunDb.collection("attendance_records").doc(att6A).update({
      totalStudents: 2,
      presentCount: 1,
      absentCount: 1,
      leaveCount: 0,
      entries: { stu_1: "PRESENT", stu_2: "ABSENT" },
      markedByUid: mehrunUid,
      markedByName: "MEHRUN NISHA",
      markedByRole: "TEACHER",
      markedBy: mehrunUid,
      role: "Teacher",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 4) Mehrun Nisha CANNOT mark attendance for an unassigned section (6-B)
  await assertFails(
    mehrunDb.collection("attendance_records").doc(att6B).set({
      ...payload6A,
      section: "B",
    })
  );

  // 5) Another unassigned teacher CANNOT create or modify 6-A attendance
  await assertFails(
    otherTeacherDb.collection("attendance_records").doc(att6A).update({
      presentCount: 0,
      absentCount: 2,
      markedByUid: otherTeacherUid,
      markedBy: otherTeacherUid,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 6) Verify AcademicManagementRepository's fixed /users/{teacherAuthUid} create payload succeeds
  await assertSucceeds(
    principalDb.collection("users").doc(mehrunUid).set({
      uid: mehrunUid,
      ownerId: OWNER_UID,
      email: mehrunEmail,
      displayName: "MEHRUN NISHA",
      role: "TEACHER",
      accountStatus: "APPROVED",
      isClassTeacher: true,
      classTeacherClass: "6",
      classTeacherSection: "A",
      assignedClasses: ["6"],
      assignedSections: ["A"],
      assignedClassSections: ["6_A"],
      assignedBusRouteIds: [],
      assignedBusRouteNos: [],
      canMarkClassAttendance: true,
      canMarkBusAttendance: false,
      updatedByUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("26. Super Admin (jaiswaldilip8@gmail.com) protection, exclusive attendance thresholds, and anti-escalation", async () => {
  const now = new Date(Date.now() - 5000);
  const superAdminUid = "uid_dilip_super_admin";
  const superAdminEmail = "jaiswaldilip8@gmail.com";
  const secondaryPrincipalUid = "uid_secondary_principal";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const base = validSchoolSettingsPayload(now);
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...base,
      authorizedUids: [...base.authorizedUids, superAdminUid, secondaryPrincipalUid],
      authorizedEmails: [superAdminEmail, "principal2@school.edu"],
      roleByUid: {
        ...base.roleByUid,
        [superAdminUid]: "SUPER_ADMIN",
        [secondaryPrincipalUid]: "PRINCIPAL",
      },
      roleByEmail: {
        [superAdminEmail]: "SUPER_ADMIN",
        "principal2@school.edu": "PRINCIPAL",
      },
      lowAttendanceThresholdPercent: 70,
      watchAttendanceThresholdPercent: 80,
      goodAttendanceThresholdPercent: 90,
    });
    await db.collection("users").doc(superAdminUid).set({
      uid: superAdminUid,
      ownerId: OWNER_UID,
      email: superAdminEmail,
      displayName: "Dilip Jaiswal",
      role: "SUPER_ADMIN",
      accountStatus: "APPROVED",
      isClassTeacher: false,
      classTeacherClass: "",
      classTeacherSection: "",
      assignedClasses: [],
      assignedSections: [],
      assignedClassSections: [],
      assignedBusRouteIds: [],
      assignedBusRouteNos: [],
      canMarkClassAttendance: true,
      canMarkBusAttendance: true,
      updatedByUid: superAdminUid,
      createdAt: now,
      updatedAt: now,
    });
  });

  const superAdminDb = testEnv
    .authenticatedContext(superAdminUid, { email: superAdminEmail, email_verified: true })
    .firestore();
  const secondaryPrincipalDb = testEnv
    .authenticatedContext(secondaryPrincipalUid, { email: "principal2@school.edu", email_verified: true })
    .firestore();

  // Super Admin CAN update attendance thresholds
  await assertSucceeds(
    superAdminDb.collection("school_settings").doc(OWNER_UID).update({
      lowAttendanceThresholdPercent: 75,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Secondary Principal CANNOT alter Super Admin attendance thresholds
  await assertFails(
    secondaryPrincipalDb.collection("school_settings").doc(OWNER_UID).update({
      lowAttendanceThresholdPercent: 60,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Secondary Principal CANNOT downgrade or deactivate Super Admin in /users/{superAdminUid}
  await assertFails(
    secondaryPrincipalDb.collection("users").doc(superAdminUid).update({
      role: "TEACHER",
      accountStatus: "INACTIVE",
      updatedByUid: secondaryPrincipalUid,
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Secondary Principal CANNOT escalate themselves or another user to SUPER_ADMIN
  await assertFails(
    secondaryPrincipalDb.collection("users").doc(secondaryPrincipalUid).set({
      uid: secondaryPrincipalUid,
      ownerId: OWNER_UID,
      email: "principal2@school.edu",
      displayName: "Principal Two",
      role: "SUPER_ADMIN",
      accountStatus: "APPROVED",
      isClassTeacher: false,
      classTeacherClass: "",
      classTeacherSection: "",
      assignedClasses: [],
      assignedSections: [],
      assignedClassSections: [],
      assignedBusRouteIds: [],
      assignedBusRouteNos: [],
      canMarkClassAttendance: true,
      canMarkBusAttendance: false,
      updatedByUid: secondaryPrincipalUid,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("27. Strict Class Teacher vs Pure Subject Teacher attendance enforcement (fail-closed)", async () => {
  const now = new Date(Date.now() - 5000);
  const pureSubjectTeacherUid = "uid_pure_subject_teacher";
  const grantedSubjectTeacherUid = "uid_granted_subject_teacher";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const base = validSchoolSettingsPayload(now);
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...base,
      authorizedUids: [...base.authorizedUids, pureSubjectTeacherUid, grantedSubjectTeacherUid],
      roleByUid: {
        ...base.roleByUid,
        [pureSubjectTeacherUid]: "TEACHER",
        [grantedSubjectTeacherUid]: "TEACHER",
      },
      teacherCanMarkAttendance: true,
    });
    // Pure subject teacher has NO class teacher assignment and NO class-specific mark grant
    await db.collection("staff_profiles").doc(pureSubjectTeacherUid).set({
      uid: pureSubjectTeacherUid,
      ownerId: OWNER_UID,
      displayName: "Science Subject Teacher",
      email: "science@school.edu",
      role: "TEACHER",
      accountStatus: "APPROVED",
      canMarkAttendance: true, // Even if legacy flag was true, unassigned wildcard is REMOVED!
      assignedClasses: [],
      assignedSections: [],
      createdAt: now,
      updatedAt: now,
    });
    // Granted subject teacher has explicit class-specific grant ONLY for 7_B
    await db.collection("teacher_permission_grants").doc(`${OWNER_UID}_${grantedSubjectTeacherUid}`).set({
      ownerId: OWNER_UID,
      teacherUid: grantedSubjectTeacherUid,
      teacherName: "Maths Teacher Granted 7B",
      isClassTeacher: false,
      classSpecificGrants: {
        "7_B": {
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
    });
  });

  const pureSubDb = testEnv.authenticatedContext(pureSubjectTeacherUid, { email: "science@school.edu", email_verified: true }).firestore();
  const grantedSubDb = testEnv.authenticatedContext(grantedSubjectTeacherUid, { email: "maths@school.edu", email_verified: true }).firestore();

  const baseAtt = (uid, cls, sec) => ({
    ownerId: OWNER_UID,
    authorizedUids: [OWNER_UID, uid],
    dateIso: "2026-10-15",
    className: cls,
    section: sec,
    totalStudents: 1,
    presentCount: 1,
    absentCount: 0,
    leaveCount: 0,
    entries: { stu_1: "PRESENT" },
    markedByUid: uid,
    markedByName: "Teacher",
    markedByRole: "TEACHER",
    markedBy: uid,
    role: "Teacher",
    createdAt: now,
    updatedAt: now,
  });

  // Pure subject teacher MUST be DENIED when attempting to mark attendance
  await assertFails(
    pureSubDb.collection("attendance_records").doc(`${OWNER_UID}_2026-10-15_7_B`).set(baseAtt(pureSubjectTeacherUid, "7", "B"))
  );

  // Subject teacher WITH explicit 7-B grant succeeds ONLY on 7-B and fails on 7-A
  await assertSucceeds(
    grantedSubDb.collection("attendance_records").doc(`${OWNER_UID}_2026-10-15_7_B`).set(baseAtt(grantedSubjectTeacherUid, "7", "B"))
  );
  await assertFails(
    grantedSubDb.collection("attendance_records").doc(`${OWNER_UID}_2026-10-15_7_A`).set(baseAtt(grantedSubjectTeacherUid, "7", "A"))
  );
});

test("28. Low Attendance Notices (/attendance_notices) and Timetable Configs (/timetable_configs) CRUD & isolation", async () => {
  const now = new Date(Date.now() - 5000);
  const superAdminUid = "uid_super_28";
  const superAdminEmail = "jaiswaldilip8@gmail.com";
  const outsiderUid = "uid_outsider_28";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const base = validSchoolSettingsPayload(now);
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...base,
      authorizedUids: [...base.authorizedUids, superAdminUid],
      authorizedEmails: [superAdminEmail],
      roleByUid: {
        ...base.roleByUid,
        [superAdminUid]: "SUPER_ADMIN",
      },
      roleByEmail: {
        [superAdminEmail]: "SUPER_ADMIN",
      },
    });
  });

  const superAdminDb = testEnv.authenticatedContext(superAdminUid, { email: superAdminEmail, email_verified: true }).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER1_UID).firestore();
  const conductorDb = testEnv.authenticatedContext(CONDUCTOR_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(outsiderUid).firestore();

  const noticeId = `${OWNER_UID}_stu1_20261015`;
  const noticePayload = {
    ownerId: OWNER_UID,
    noticeNumber: "ATT-2026-0001",
    studentId: "stu_1",
    scholarNo: "SCH101",
    rollNo: "12",
    studentName: "Aarav Verma",
    guardianName: "Rajesh Verma",
    guardianMobile: "9826012345",
    className: "6",
    section: "E",
    academicSession: "2026-27",
    noticeDateIso: "2026-10-15",
    periodStartIso: "2026-07-01",
    periodEndIso: "2026-10-15",
    workingDays: 50,
    presentDays: 28,
    absentDays: 22,
    leaveDays: 0,
    attendancePercentage: 56.0,
    requiredThresholdPercent: 70.0,
    language: "BILINGUAL",
    noticeTitleHi: "न्यून उपस्थिति के संबंध में सूचना",
    noticeTitleEn: "Notice Regarding Low Attendance",
    noticeBodyHi: "उपस्थिति 70% से कम है।",
    noticeBodyEn: "Attendance is below 70%.",
    status: "GENERATED",
    generatedByUid: superAdminUid,
    generatedByName: "Dilip Jaiswal",
    approvedByUid: "",
    approvedByName: "",
    issuedByUid: "",
    issuedByName: "",
    communicationMethod: "",
    parentAcknowledgement: "",
    followUpDateIso: "",
    remarks: "",
    createdAt: now,
    updatedAt: now,
  };

  // Super Admin creates & updates notice; Conductor & Outsider denied
  await assertSucceeds(superAdminDb.collection("attendance_notices").doc(noticeId).set(noticePayload));
  await assertSucceeds(
    superAdminDb.collection("attendance_notices").doc(noticeId).update({
      status: "APPROVED",
      approvedByUid: superAdminUid,
      approvedByName: "Dilip Jaiswal",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(conductorDb.collection("attendance_notices").doc(noticeId).get());
  await assertFails(outsiderDb.collection("attendance_notices").doc(noticeId).get());
  await assertFails(teacherDb.collection("attendance_notices").doc(noticeId).delete());

  // Timetable Config CRUD: Super Admin writes, approved teacher reads, teacher cannot write, outsider denied
  const ttConfigPayload = {
    ownerId: OWNER_UID,
    academicSession: "2026-27",
    workingDays: ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"],
    schoolStartTime: "10:30",
    schoolEndTime: "16:30",
    periodsPerDay: 8,
    periodDurationMinutes: 40,
    assemblyMinutes: 20,
    shortBreakAfterPeriod: 2,
    shortBreakMinutes: 10,
    lunchBreakAfterPeriod: 4,
    lunchBreakMinutes: 30,
    subjectWeeklyLimits: { Mathematics: 6, Science: 5 },
    allowTeamTeaching: false,
    published: true,
    updatedByUid: superAdminUid,
    updatedByName: "Dilip Jaiswal",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(superAdminDb.collection("timetable_configs").doc(OWNER_UID).set(ttConfigPayload));
  await assertSucceeds(teacherDb.collection("timetable_configs").doc(OWNER_UID).get());
  await assertFails(
    teacherDb.collection("timetable_configs").doc(OWNER_UID).update({
      periodsPerDay: 5,
      updatedByUid: TEACHER1_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(outsiderDb.collection("timetable_configs").doc(OWNER_UID).get());
  await assertSucceeds(superAdminDb.collection("timetable_configs").doc(OWNER_UID).delete());
});

test("29. Pratibha Parv 2026 (/pratibha_parv_exams, /pratibha_parv_los, /pratibha_parv_sheets, /pratibha_parv_remedial) RBAC & workflow", async () => {
  const now = new Date(Date.now() - 5000);
  const superAdminUid = "uid_super_29";
  const superAdminEmail = "jaiswaldilip8@gmail.com";
  const assignedTeacherUid = "uid_pp_teacher_6a";
  const otherTeacherUid = "uid_pp_teacher_7b";
  const outsiderUid = "uid_pp_outsider";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const base = validSchoolSettingsPayload(now);
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...base,
      authorizedUids: [...base.authorizedUids, superAdminUid, assignedTeacherUid, otherTeacherUid],
      authorizedEmails: [superAdminEmail],
      roleByUid: {
        ...base.roleByUid,
        [superAdminUid]: "SUPER_ADMIN",
        [assignedTeacherUid]: "SUBJECT_TEACHER",
        [otherTeacherUid]: "SUBJECT_TEACHER",
      },
      roleByEmail: {
        [superAdminEmail]: "SUPER_ADMIN",
      },
    });
    await db.collection("users").doc(assignedTeacherUid).set({
      uid: assignedTeacherUid,
      ownerId: OWNER_UID,
      name: "Mehrun Nisha",
      email: "mehrun@school.in",
      role: "SUBJECT_TEACHER",
      accountStatus: "APPROVED",
      assignedClass: "6",
      assignedSection: "A",
      assignedClasses: ["6"],
      assignedSections: ["A"],
      assignedSubjects: ["गणित (Mathematics)"],
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(otherTeacherUid).set({
      uid: otherTeacherUid,
      ownerId: OWNER_UID,
      name: "Rakesh Sharma",
      email: "rakesh@school.in",
      role: "SUBJECT_TEACHER",
      accountStatus: "APPROVED",
      assignedClass: "7",
      assignedSection: "B",
      assignedClasses: ["7"],
      assignedSections: ["B"],
      assignedSubjects: ["विज्ञान (Science)"],
      createdAt: now,
      updatedAt: now,
    });
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const superAdminDb = testEnv.authenticatedContext(superAdminUid, { email: superAdminEmail, email_verified: true }).firestore();
  const assignedTeacherDb = testEnv.authenticatedContext(assignedTeacherUid).firestore();
  const otherTeacherDb = testEnv.authenticatedContext(otherTeacherUid).firestore();
  const outsiderDb = testEnv.authenticatedContext(outsiderUid).firestore();

  const sampleQuestions = [
    { questionNumber: 1, maxMarks: 1, questionType: "OBJECTIVE", questionTitle: "Q1", loCode: "M601", loDescription: "पूर्णांक समझ" },
    { questionNumber: 2, maxMarks: 2, questionType: "VERY_SHORT", questionTitle: "Q2", loCode: "M602", loDescription: "भिन्न गणना" },
  ];
  const sampleGradeBands = [
    { grade: "A+", minMarks: 52, maxMarks: 60, labelHi: "उत्कृष्ट", labelEn: "Outstanding" },
    { grade: "E", minMarks: 0, maxMarks: 19, labelHi: "विशेष सहयोग", labelEn: "Needs Intensive Support" },
  ];

  // 1. pratibha_parv_exams: Principal creates Class 6-A exam; Teacher denied; Class 2 denied; LOCKED only editable by Super Admin
  const examId = `${OWNER_UID}_pp2026_6_a_math`;
  const examPayload = {
    ownerId: OWNER_UID,
    academicSession: "2026-27",
    examYear: 2026,
    examName: "प्रतिभा पर्व 2026 (अर्धवार्षिक परीक्षा)",
    className: "6",
    section: "A",
    subjectName: "गणित (Mathematics)",
    examDateIso: "2026-10-15",
    teacherUid: assignedTeacherUid,
    teacherName: "Mehrun Nisha",
    allowDecimalMarks: false,
    totalEnrolledCount: 32,
    totalPresentCount: 30,
    totalAbsentCount: 2,
    status: "CONFIGURED",
    totalMaxMarks: 60,
    questions: sampleQuestions,
    gradeBands: sampleGradeBands,
    createdByUid: OWNER_UID,
    updatedByUid: OWNER_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(principalDb.collection("pratibha_parv_exams").doc(examId).set(examPayload));
  // Assigned teacher can create exam for assigned section (6-A), NOT unassigned section (7-B)
  await assertSucceeds(
    assignedTeacherDb.collection("pratibha_parv_exams").doc(`${OWNER_UID}_pp2026_6_a_teacher`).set({
      ...examPayload,
      createdByUid: assignedTeacherUid,
      updatedByUid: assignedTeacherUid,
    })
  );
  await assertFails(
    assignedTeacherDb.collection("pratibha_parv_exams").doc(`${OWNER_UID}_pp2026_7_b_teacher`).set({
      ...examPayload,
      className: "7",
      section: "B",
      createdByUid: assignedTeacherUid,
      updatedByUid: assignedTeacherUid,
    })
  );
  // Class 2 is out of allowed Pratibha Parv range (Classes 3-8 only)
  await assertFails(
    principalDb.collection("pratibha_parv_exams").doc(`${OWNER_UID}_pp2026_2_a_math`).set({
      ...examPayload,
      className: "2",
    })
  );
  // Principal locks exam -> then Principal cannot modify LOCKED exam, but Super Admin can
  await assertSucceeds(
    principalDb.collection("pratibha_parv_exams").doc(examId).update({
      status: "LOCKED",
      updatedByUid: OWNER_UID,
      updatedAt: new Date(Date.now() - 3000),
    })
  );
  await assertFails(
    principalDb.collection("pratibha_parv_exams").doc(examId).update({
      status: "IN_PROGRESS",
      updatedByUid: OWNER_UID,
      updatedAt: new Date(Date.now() - 2500),
    })
  );
  await assertSucceeds(
    superAdminDb.collection("pratibha_parv_exams").doc(examId).update({
      status: "IN_PROGRESS",
      updatedByUid: superAdminUid,
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertFails(outsiderDb.collection("pratibha_parv_exams").doc(examId).get());

  // 2. pratibha_parv_los: Assigned Class 6 teacher creates LO; Class 7 teacher denied for Class 6
  const loId = `${OWNER_UID}_lo_m601`;
  const loPayload = {
    ownerId: OWNER_UID,
    className: "6",
    subjectName: "गणित (Mathematics)",
    loCode: "M601",
    descriptionHi: "पूर्णांकों का योग एवं व्यवकलन कर पाना",
    descriptionEn: "Add and subtract integers accurately",
    active: true,
    createdByUid: assignedTeacherUid,
    updatedByUid: assignedTeacherUid,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(assignedTeacherDb.collection("pratibha_parv_los").doc(loId).set(loPayload));
  await assertFails(
    otherTeacherDb.collection("pratibha_parv_los").doc(`${OWNER_UID}_lo_m602`).set({
      ...loPayload,
      loCode: "M602",
      createdByUid: otherTeacherUid,
      updatedByUid: otherTeacherUid,
    })
  );

  // 3. pratibha_parv_sheets: Assigned subject teacher creates DRAFT & submits SUBMITTED;
  // other teacher denied; teacher denied APPROVE/DELETE; Principal approves & publishes
  const sheetId = `${OWNER_UID}_sheet_6_a_math`;
  const sheetPayload = {
    ownerId: OWNER_UID,
    examId,
    academicSession: "2026-27",
    examYear: 2026,
    examName: "प्रतिभा पर्व 2026 (अर्धवार्षिक परीक्षा)",
    className: "6",
    section: "A",
    subjectName: "गणित (Mathematics)",
    examDateIso: "2026-10-15",
    teacherUid: assignedTeacherUid,
    teacherName: "Mehrun Nisha",
    allowDecimalMarks: false,
    status: "DRAFT",
    totalMaxMarks: 60,
    questionsSnapshot: sampleQuestions,
    gradeBandsSnapshot: sampleGradeBands,
    studentEntries: {
      stu_1: {
        studentId: "stu_1",
        serialNo: 1,
        rollNo: "01",
        scholarNo: "SCH101",
        studentName: "Aarav Verma",
        gender: "Male",
        absent: false,
        marksByQuestion: { "1": "1", "2": "2" },
        remarks: "",
        updatedAtMillis: Date.now(),
      },
    },
    top10Notes: {},
    submittedByUid: "",
    submittedByName: "",
    submittedAtMillis: 0,
    reviewedByUid: "",
    reviewedByName: "",
    reviewRemarks: "",
    approvedAtMillis: 0,
    publishedAtMillis: 0,
    auditLogs: [
      {
        action: "DRAFT_SAVED",
        actorUid: assignedTeacherUid,
        actorName: "Mehrun Nisha",
        actorRole: "SUBJECT_TEACHER",
        summary: "Saved draft",
        timestampMillis: Date.now(),
      },
    ],
    updatedByUid: assignedTeacherUid,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(assignedTeacherDb.collection("pratibha_parv_sheets").doc(sheetId).set(sheetPayload));
  // Other teacher cannot edit Class 6-A sheet
  await assertFails(
    otherTeacherDb.collection("pratibha_parv_sheets").doc(sheetId).update({
      updatedByUid: otherTeacherUid,
      updatedAt: new Date(Date.now() - 1800),
    })
  );
  // Assigned teacher CANNOT self-approve
  await assertFails(
    assignedTeacherDb.collection("pratibha_parv_sheets").doc(sheetId).update({
      status: "APPROVED",
      updatedByUid: assignedTeacherUid,
      updatedAt: new Date(Date.now() - 1700),
    })
  );
  // Assigned teacher submits sheet with appended audit log
  await assertSucceeds(
    assignedTeacherDb.collection("pratibha_parv_sheets").doc(sheetId).update({
      status: "SUBMITTED",
      submittedByUid: assignedTeacherUid,
      submittedByName: "Mehrun Nisha",
      submittedAtMillis: Date.now(),
      auditLogs: [
        ...sheetPayload.auditLogs,
        {
          action: "SUBMITTED",
          actorUid: assignedTeacherUid,
          actorName: "Mehrun Nisha",
          actorRole: "SUBJECT_TEACHER",
          summary: "Submitted to Principal",
          timestampMillis: Date.now(),
        },
      ],
      updatedByUid: assignedTeacherUid,
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  // Teacher cannot delete sheet
  await assertFails(assignedTeacherDb.collection("pratibha_parv_sheets").doc(sheetId).delete());
  // Principal approves & publishes sheet
  await assertSucceeds(
    principalDb.collection("pratibha_parv_sheets").doc(sheetId).update({
      status: "PUBLISHED",
      reviewedByUid: OWNER_UID,
      reviewedByName: "Principal",
      reviewRemarks: "Verified and approved",
      approvedAtMillis: Date.now(),
      publishedAtMillis: Date.now(),
      updatedByUid: OWNER_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 4. pratibha_parv_remedial: Assigned teacher creates remedial plan; unassigned/outsider denied
  const planId = `${OWNER_UID}_rem_6_a_q2`;
  const remedialPayload = {
    ownerId: OWNER_UID,
    examId,
    sheetId,
    academicSession: "2026-27",
    className: "6",
    section: "A",
    subjectName: "गणित (Mathematics)",
    questionNumber: 2,
    loCode: "M602",
    loDescription: "भिन्न गणना",
    identifiedDifficulty: "भिन्न के हर समान करने में त्रुटि",
    possibleCauseCategory: "अवधारणा की कमी",
    possibleReason: "लघुत्तम समापवर्त्य का अभ्यास कम",
    remedialStrategy: "TLM और कार्यपत्रक द्वारा समूह अभ्यास",
    worksheetActivity: "कार्यपत्रक-02",
    teachingMethod: "समूह गतिविधि",
    responsibleTeacherUid: assignedTeacherUid,
    responsibleTeacherName: "Mehrun Nisha",
    targetDateIso: "2026-11-15",
    reassessmentDateIso: "2026-11-25",
    improvementNotes: "",
    baselineFullCorrectPct: 42.5,
    reassessmentPct: 0.0,
    status: "IN_PROGRESS",
    updatedByUid: assignedTeacherUid,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(assignedTeacherDb.collection("pratibha_parv_remedial").doc(planId).set(remedialPayload));
  await assertFails(
    otherTeacherDb.collection("pratibha_parv_remedial").doc(`${OWNER_UID}_rem_6_a_q3`).set({
      ...remedialPayload,
      questionNumber: 3,
      updatedByUid: otherTeacherUid,
    })
  );
  await assertFails(outsiderDb.collection("pratibha_parv_remedial").doc(planId).get());
  await assertSucceeds(principalDb.collection("pratibha_parv_remedial").doc(planId).delete());
});

test("30. Student Competency Assessment & Holistic Progress (5 collections) RBAC, isolation & workflow", async () => {
  const now = new Date(Date.now() - 5000);
  const teacher6AUid = "uid_comp_teacher_6a";
  const teacher7BUid = "uid_comp_teacher_7b";
  const outsiderUid = "uid_comp_outsider";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const base = validSchoolSettingsPayload(now);
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...base,
      authorizedUids: [...base.authorizedUids, teacher6AUid, teacher7BUid],
      roleByUid: {
        ...base.roleByUid,
        [teacher6AUid]: "SUBJECT_TEACHER",
        [teacher7BUid]: "SUBJECT_TEACHER",
      },
    });
    await db.collection("users").doc(teacher6AUid).set({
      uid: teacher6AUid,
      ownerId: OWNER_UID,
      name: "Anjali Verma",
      email: "anjali@school.in",
      role: "SUBJECT_TEACHER",
      accountStatus: "APPROVED",
      assignedClass: "6",
      assignedSection: "A",
      assignedClasses: ["6"],
      assignedSections: ["A"],
      assignedSubjects: ["English", "Mathematics"],
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(teacher7BUid).set({
      uid: teacher7BUid,
      ownerId: OWNER_UID,
      name: "Suresh Tiwari",
      email: "suresh@school.in",
      role: "SUBJECT_TEACHER",
      accountStatus: "APPROVED",
      assignedClass: "7",
      assignedSection: "B",
      assignedClasses: ["7"],
      assignedSections: ["B"],
      assignedSubjects: ["Science"],
      createdAt: now,
      updatedAt: now,
    });
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const teacher6ADb = testEnv.authenticatedContext(teacher6AUid).firestore();
  const teacher7BDb = testEnv.authenticatedContext(teacher7BUid).firestore();
  const outsiderDb = testEnv.authenticatedContext(outsiderUid).firestore();

  // 1. competency_master_items: Principal creates; Teacher reads; Teacher cannot write; Outsider denied
  const masterId = `cm_${OWNER_UID}_eng_1`;
  const masterPayload = {
    ownerId: OWNER_UID,
    subjectName: "English",
    classRange: ["1", "2", "3", "4", "5", "6", "7", "8"],
    domainColumn: "READING",
    subSkillGroup: "Reading Skills",
    titleHi: "धाराप्रवाह वाक्य पढ़ना",
    titleEn: "Reads sentences fluently",
    description: "Reading fluency in English",
    schoolConfiguredTag: "SCHOOL_CONFIGURED",
    active: true,
    sortOrder: 1,
    createdByUid: OWNER_UID,
    updatedByUid: OWNER_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(principalDb.collection("competency_master_items").doc(masterId).set(masterPayload));
  await assertSucceeds(teacher6ADb.collection("competency_master_items").doc(masterId).get());
  await assertFails(
    teacher6ADb.collection("competency_master_items").doc(`cm_${OWNER_UID}_t_write`).set({
      ...masterPayload,
      createdByUid: teacher6AUid,
      updatedByUid: teacher6AUid,
    })
  );
  await assertFails(outsiderDb.collection("competency_master_items").doc(masterId).get());

  // 2. competency_assessment_schedules: Principal creates; Teacher reads; Teacher cannot create
  const schedId = `cs_${OWNER_UID}_oct_oral`;
  const schedPayload = {
    ownerId: OWNER_UID,
    academicSession: "2026-27",
    title: "मासिक मौखिक पठन मूल्यांकन",
    frequency: "FORTNIGHTLY_READING",
    targetClasses: ["1", "2", "3", "4", "5", "6", "7", "8"],
    subjectName: "English",
    assessmentMode: "READING",
    startDateIso: "2026-10-01",
    dueDateIso: "2026-10-15",
    guidanceNote: "कक्षा स्तर अनुसार गद्यांश पठन",
    active: true,
    createdByUid: OWNER_UID,
    updatedByUid: OWNER_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(principalDb.collection("competency_assessment_schedules").doc(schedId).set(schedPayload));
  await assertSucceeds(teacher6ADb.collection("competency_assessment_schedules").doc(schedId).get());
  await assertFails(
    teacher6ADb.collection("competency_assessment_schedules").doc(`cs_${OWNER_UID}_bad`).set({
      ...schedPayload,
      createdByUid: teacher6AUid,
      updatedByUid: teacher6AUid,
    })
  );

  // 3. competency_assessments: Assigned Class 6-A teacher creates & updates own assessment;
  // other teacher DENIED editing; teacher CANNOT self-approve or delete; Principal approves
  const assessId = `ca_${OWNER_UID}_6a_stu1_oral`;
  const assessPayload = {
    ownerId: OWNER_UID,
    academicSession: "2026-27",
    assessmentPeriod: "Monthly",
    assessmentDateIso: "2026-10-12",
    className: "6",
    section: "A",
    subjectName: "English",
    studentId: "stu_6a_1",
    studentName: "Rohan Patidar",
    rollNo: "01",
    scholarNo: "SCH201",
    teacherUid: teacher6AUid,
    teacherName: "Anjali Verma",
    assessmentMode: "ORAL",
    subType: "सस्वर वाचन",
    activityOrPassageTitle: "Unit 2 Story",
    promptQuestion: "Read paragraph 1 aloud",
    isGroupActivity: false,
    participationNote: "",
    attachmentReference: "",
    competencyScores: [
      {
        competencyId: masterId,
        competencyTitle: "धाराप्रवाह वाक्य पढ़ना",
        domainColumn: "READING",
        level: "LEVEL_3",
        score: 3,
        observation: "Clear pronunciation",
      },
    ],
    languageMetricLevels: { Fluency: "LEVEL_3" },
    overallLevel: "LEVEL_3",
    obtainedMarks: 3,
    maxMarks: 4,
    teacherObservation: "Reads clearly with minor support.",
    recommendations: ["Additional Reading Practice"],
    remarks: "Good progress",
    reviewStatus: "SUBMITTED",
    reviewedByUid: "",
    reviewedByName: "",
    reviewRemarks: "",
    auditLogs: [
      {
        action: "ASSESSMENT_SAVED",
        actorUid: teacher6AUid,
        actorName: "Anjali Verma",
        actorRole: "SUBJECT_TEACHER",
        summary: "Saved oral test",
        timestampMillis: Date.now(),
      },
    ],
    createdByUid: teacher6AUid,
    updatedByUid: teacher6AUid,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(teacher6ADb.collection("competency_assessments").doc(assessId).set(assessPayload));
  // Unassigned teacher 7-B DENIED creating Class 6-A assessment or editing teacher 6-A's assessment
  await assertFails(
    teacher7BDb.collection("competency_assessments").doc(`ca_${OWNER_UID}_unauth`).set({
      ...assessPayload,
      teacherUid: teacher7BUid,
      createdByUid: teacher7BUid,
      updatedByUid: teacher7BUid,
    })
  );
  await assertFails(
    teacher7BDb.collection("competency_assessments").doc(assessId).update({
      remarks: "Tampered",
      updatedByUid: teacher7BUid,
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  // Teacher cannot self-approve or delete
  await assertFails(
    teacher6ADb.collection("competency_assessments").doc(assessId).update({
      reviewStatus: "APPROVED",
      updatedByUid: teacher6AUid,
      updatedAt: new Date(Date.now() - 1400),
    })
  );
  await assertFails(teacher6ADb.collection("competency_assessments").doc(assessId).delete());
  // Principal approves
  await assertSucceeds(
    principalDb.collection("competency_assessments").doc(assessId).update({
      reviewStatus: "APPROVED",
      reviewedByUid: OWNER_UID,
      reviewedByName: "Principal",
      reviewRemarks: "Verified",
      updatedByUid: OWNER_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 4. competency_written_tests: Assigned teacher 6-A creates; teacher 7-B denied; Principal deletes
  const wtId = `wt_${OWNER_UID}_6a_math_1`;
  const wtPayload = {
    ownerId: OWNER_UID,
    academicSession: "2026-27",
    assessmentPeriod: "Unit Test",
    testName: "Fractions Worksheet 1",
    writtenType: "MATH_PROBLEMS",
    className: "6",
    section: "A",
    subjectName: "Mathematics",
    assessmentDateIso: "2026-10-14",
    maxMarks: 20,
    timeAllowedMinutes: 40,
    teacherUid: teacher6AUid,
    teacherName: "Anjali Verma",
    questions: [
      { questionNumber: 1, maxMarks: 10, competencyId: "cm_math_1", competencyTitle: "Fractions", domainColumn: "CONCEPTUAL" },
      { questionNumber: 2, maxMarks: 10, competencyId: "cm_math_2", competencyTitle: "Problem solving", domainColumn: "COMPREHENSION" },
    ],
    studentScores: {
      stu_6a_1: {
        studentId: "stu_6a_1",
        studentName: "Rohan Patidar",
        rollNo: "01",
        absent: false,
        questionMarks: { "1": 8, "2": 9 },
        totalObtained: 17,
        percentage: 85,
        achievementLevel: "LEVEL_4",
        observation: "Strong calculation",
        updatedAtMillis: Date.now(),
      },
    },
    reviewStatus: "SUBMITTED",
    reviewedByUid: "",
    reviewedByName: "",
    reviewRemarks: "",
    auditLogs: [
      {
        action: "WRITTEN_SAVED",
        actorUid: teacher6AUid,
        actorName: "Anjali Verma",
        actorRole: "SUBJECT_TEACHER",
        summary: "Saved written test",
        timestampMillis: Date.now(),
      },
    ],
    createdByUid: teacher6AUid,
    updatedByUid: teacher6AUid,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(teacher6ADb.collection("competency_written_tests").doc(wtId).set(wtPayload));
  await assertFails(
    teacher7BDb.collection("competency_written_tests").doc(wtId).update({
      testName: "Hacked",
      updatedByUid: teacher7BUid,
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertFails(outsiderDb.collection("competency_written_tests").doc(wtId).get());

  // 5. competency_remedial_plans: Assigned teacher 6-A creates; teacher 7-B denied for 6-A; Principal deletes
  const remId = `cr_${OWNER_UID}_6a_stu1`;
  const remPayload = {
    ownerId: OWNER_UID,
    academicSession: "2026-27",
    studentId: "stu_6a_1",
    studentName: "Rohan Patidar",
    rollNo: "01",
    className: "6",
    section: "A",
    subjectName: "English",
    competencyId: masterId,
    competencyTitle: "Reading Comprehension",
    identifiedLearningGap: "Needs practice making simple inferences",
    proposedActivity: "Guided story Q&A",
    remedialStrategy: "Small-group reading circle",
    responsibleTeacherUid: teacher6AUid,
    responsibleTeacherName: "Anjali Verma",
    startDateIso: "2026-10-16",
    targetDateIso: "2026-11-05",
    reassessmentDateIso: "2026-11-10",
    baselineLevel: "LEVEL_1",
    reassessedLevel: "LEVEL_3",
    baselineScorePct: 25,
    reassessedScorePct: 75,
    status: "IMPROVED",
    finalObservation: "Showed steady improvement in reassessment.",
    auditLogs: [],
    createdByUid: teacher6AUid,
    updatedByUid: teacher6AUid,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(teacher6ADb.collection("competency_remedial_plans").doc(remId).set(remPayload));
  await assertFails(
    teacher7BDb.collection("competency_remedial_plans").doc(`cr_${OWNER_UID}_bad`).set({
      ...remPayload,
      createdByUid: teacher7BUid,
      updatedByUid: teacher7BUid,
    })
  );
  await assertSucceeds(principalDb.collection("competency_remedial_plans").doc(remId).delete());
});

test("AI Daily Lesson Plans & Syllabus Catalog enforce teacher-scoped RBAC, Principal monitoring, and schema validation", async () => {
  const now = new Date(Date.now() - 2000);
  const teacher6AUid = "lp_teacher_6a";
  const teacher7BUid = "lp_teacher_7b";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: [OWNER_UID, teacher6AUid, teacher7BUid],
      roleByUid: {
        [OWNER_UID]: "PRINCIPAL",
        [teacher6AUid]: "TEACHER",
        [teacher7BUid]: "TEACHER",
      },
    });
    await db.collection("users").doc(teacher6AUid).set(
      validUserRolePayload(teacher6AUid, "TEACHER", now, {
        isClassTeacher: true,
        classTeacherClass: "6",
        classTeacherSection: "A",
        assignedClasses: ["6"],
        assignedSections: ["A"],
        assignedClassSections: ["6_A"],
      })
    );
    await db.collection("users").doc(teacher7BUid).set(
      validUserRolePayload(teacher7BUid, "TEACHER", now, {
        isClassTeacher: true,
        classTeacherClass: "7",
        classTeacherSection: "B",
        assignedClasses: ["7"],
        assignedSections: ["B"],
        assignedClassSections: ["7_B"],
      })
    );
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const teacher6ADb = testEnv.authenticatedContext(teacher6AUid).firestore();
  const teacher7BDb = testEnv.authenticatedContext(teacher7BUid).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // 1. Editable Syllabus Catalog: Principal manages; teachers read; teachers & outsiders cannot write
  const chId = `syl_${OWNER_UID}_c6_math_ch7`;
  const syllabusPayload = {
    ownerId: OWNER_UID,
    className: "6",
    subjectName: "गणित (Mathematics)",
    textbookName: "NCERT / MP बोर्ड गणित (कक्षा 6)",
    chapterNumber: 7,
    chapterName: "भिन्न (Fractions)",
    topics: ["उचित एवं विषम भिन्न", "समान भिन्नों का जोड़"],
    boardTag: "MP_BOARD_NCERT",
    verified: true,
    active: true,
    createdByUid: OWNER_UID,
    updatedByUid: OWNER_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(principalDb.collection("lesson_syllabus_chapters").doc(chId).set(syllabusPayload));
  await assertSucceeds(teacher6ADb.collection("lesson_syllabus_chapters").doc(chId).get());
  await assertFails(
    teacher6ADb.collection("lesson_syllabus_chapters").doc("syl_bad").set({
      ...syllabusPayload,
      createdByUid: teacher6AUid,
      updatedByUid: teacher6AUid,
    })
  );
  await assertFails(outsiderDb.collection("lesson_syllabus_chapters").doc(chId).get());
  await assertFails(unauthDb.collection("lesson_syllabus_chapters").doc(chId).get());

  // 2. Lesson Plans: Teacher 6A creates for Class 6-A; Teacher 6A cannot create for unassigned Class 7-B
  const planId = `lp_${OWNER_UID}_6a_fractions`;
  const validPlan = {
    ownerId: OWNER_UID,
    academicSession: "2026-27",
    schoolName: "शासकीय सरदार वल्लभभाई पटेल सांदीपनि विद्यालय, शाजापुर",
    teachingDateIso: "2026-12-05",
    className: "6",
    section: "A",
    subjectName: "गणित (Mathematics)",
    chapterName: "भिन्न (Fractions)",
    topicName: "समान भिन्नों का जोड़",
    periodNumber: "2",
    durationMinutes: 40,
    medium: "HINDI",
    lessonType: "NEW_TOPIC",
    preferredFormat: "BRIEF_DIARY",
    sourceMode: "SYLLABUS_PICK",
    sourceSummary: "NCERT कक्षा 6",
    syllabusVerificationStatus: "VERIFIED_SYLLABUS",
    syllabusVerificationNote: "निर्धारित पाठ्यक्रम सूची से मिलान किया गया।",
    generalObjectives: "गणितीय तर्क शक्ति विकसित करना।",
    specificLearningOutcomes: "विद्यार्थी समान हर वाले भिन्नों को जोड़ सकेंगे।",
    previousKnowledge: "रोटी या कागज के बराबर भागों की समझ।",
    tlmMaterials: "कागज की पट्टियाँ, चॉक, ब्लैकबोर्ड।",
    teachingMethodAndActivities: "कागज मोड़कर भिन्न पट्टी गतिविधि।",
    teacherRole: "प्रदर्शन और मार्गदर्शन।",
    studentParticipation: "समूह में कागज मोड़कर भिन्न बनाना।",
    teachingProcessIntro: "रोटी के आधे और चौथाई भाग पर चर्चा।",
    teachingProcessPresentation: "1/4 + 2/4 = 3/4 का प्रदर्शन।",
    teachingProcessExplanation: "समान हर होने पर अंश जोड़े जाते हैं।",
    teachingProcessPractice: "ब्लैकबोर्ड पर 4 अभ्यास प्रश्न हल।",
    blackboardWork: "1/5 + 2/5 = 3/5",
    oralQuestions: ["1/2 में अंश कौन सा है?", "1/4 + 1/4 कितना होगा?"],
    writtenQuestions: ["2/7 + 3/7 हल करें।", "3/8 + 4/8 हल करें।"],
    applicationActivityQuestion: "कागज की पट्टी को 6 भागों में मोड़कर 2/6 और 3/6 रंगें।",
    homework: "अभ्यास 7.5 के प्रश्न 1 से 3 हल करें।",
    expectedLearningOutcome: "समान भिन्नों का सही योग।",
    diarySubjectAndLesson: "गणित — अध्याय 7: भिन्न (समान भिन्नों का जोड़)",
    diaryLearningObjective: "छात्र समान हर वाले भिन्नों का जोड़ कर सकेंगे।",
    diaryPreviousKnowledge: "भाग व पूर्ण की समझ की जाँच की गई।",
    diaryTlm: "कागज की पट्टी, चॉक, श्यामपट्ट।",
    diaryTeachingProcess: "कागज मोड़कर अंश-हर समझाया व प्रश्न हल कराए।",
    diaryActivity: "समूह में भिन्न पट्टी जोड़ गतिविधि।",
    diaryEvaluation: "2 मौखिक व 2 लिखित प्रश्न पूछे गए।",
    diaryHomework: "5 समान भिन्न जोड़ प्रश्न अभ्यास पुस्तिका में हल करें।",
    fastLearnersTask: "मिश्रित भिन्न उदाहरण बनाएँ।",
    remedialSupportTask: "चित्र बनाकर सरल भिन्न जोड़ अभ्यास।",
    multiLevelSupportNote: "जोड़ी बनाकर सहपाठी सहायता से अभ्यास।",
    teacherUid: teacher6AUid,
    teacherName: "Anjali Verma",
    teacherUniqueId: "TCH-601",
    aiModelUsed: "gemini-4-hydrogen",
    editedByTeacher: false,
    duplicatedFromPlanId: "",
    createdByUid: teacher6AUid,
    updatedByUid: teacher6AUid,
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(teacher6ADb.collection("lesson_plans").doc(planId).set(validPlan));
  await assertSucceeds(teacher6ADb.collection("lesson_plans").doc(planId).get());

  // Teacher 6A cannot create a plan for unassigned Class 7-B
  await assertFails(
    teacher6ADb.collection("lesson_plans").doc("lp_unassigned").set({
      ...validPlan,
      className: "7",
      section: "B",
    })
  );

  // Cross-teacher isolation: Teacher 7B cannot read or update Teacher 6A's lesson plan
  await assertFails(teacher7BDb.collection("lesson_plans").doc(planId).get());
  await assertFails(
    teacher7BDb.collection("lesson_plans").doc(planId).update({
      diaryHomework: "Tampered",
      updatedByUid: teacher7BUid,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Teacher 6A can edit & update own plan
  await assertSucceeds(
    teacher6ADb.collection("lesson_plans").doc(planId).set({
      ...validPlan,
      editedByTeacher: true,
      diaryHomework: "संशोधित गृहकार्य: 4 प्रश्न हल करें।",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Principal can monitor (read all), create for all school classes (e.g., Nursery & Class 12), and delete
  await assertSucceeds(principalDb.collection("lesson_plans").doc(planId).get());
  await assertSucceeds(
    principalDb.collection("lesson_plans").doc(`lp_${OWNER_UID}_c12_phys`).set({
      ...validPlan,
      className: "12",
      section: "A",
      subjectName: "भौतिक विज्ञान (Physics)",
      teacherUid: OWNER_UID,
      createdByUid: OWNER_UID,
      updatedByUid: OWNER_UID,
    })
  );
  await assertSucceeds(
    principalDb.collection("lesson_plans").doc(`lp_${OWNER_UID}_nursery_hi`).set({
      ...validPlan,
      className: "Nursery",
      section: "A",
      subjectName: "बालवाटिका गतिविधि (Pre-Primary)",
      teacherUid: OWNER_UID,
      createdByUid: OWNER_UID,
      updatedByUid: OWNER_UID,
    })
  );
  await assertFails(
    principalDb.collection("lesson_plans").doc(`lp_${OWNER_UID}_blank_cls`).set({
      ...validPlan,
      className: "",
      teacherUid: OWNER_UID,
      createdByUid: OWNER_UID,
      updatedByUid: OWNER_UID,
    })
  );
  await assertFails(outsiderDb.collection("lesson_plans").doc(planId).get());
  await assertFails(unauthDb.collection("lesson_plans").doc(planId).get());
  await assertSucceeds(principalDb.collection("lesson_plans").doc(planId).delete());
});

test("FLN Module (Classes 1-5) enforces Not Assessed vs Level 0, Teacher class RBAC, audit immutability, and Principal oversight", async () => {
  const now = new Date(Date.now() - 2000);
  const teacher1AUid = "fln_teacher_1a";
  const teacher3BUid = "fln_teacher_3b";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: [OWNER_UID, teacher1AUid, teacher3BUid],
      roleByUid: {
        [OWNER_UID]: "PRINCIPAL",
        [teacher1AUid]: "TEACHER",
        [teacher3BUid]: "TEACHER",
      },
    });
    await db.collection("users").doc(teacher1AUid).set(
      validUserRolePayload(teacher1AUid, "TEACHER", now, {
        isClassTeacher: true,
        classTeacherClass: "1",
        classTeacherSection: "A",
        assignedClasses: ["1"],
        assignedSections: ["A"],
        assignedClassSections: ["1_A"],
      })
    );
    await db.collection("users").doc(teacher3BUid).set(
      validUserRolePayload(teacher3BUid, "TEACHER", now, {
        isClassTeacher: true,
        classTeacherClass: "3",
        classTeacherSection: "B",
        assignedClasses: ["3"],
        assignedSections: ["B"],
        assignedClassSections: ["3_B"],
      })
    );
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const teacher1ADb = testEnv.authenticatedContext(teacher1AUid).firestore();
  const teacher3BDb = testEnv.authenticatedContext(teacher3BUid).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // 1. FLN Frameworks: Principal configures Class 4 & metadata; teachers read only
  const fwPayload = {
    ownerId: OWNER_UID,
    academicSession: "2026-27",
    className: "4",
    subject: "HINDI",
    formCode: "H4_CONFIG",
    titleHi: "कक्षा 4 हिंदी (एप्लिकेशन-कॉन्फ़िगर)",
    officialOriginal: false,
    janShikshaKendra: "शाजापुर जनशिक्षा केन्द्र",
    janShikshakName: "राजेश शर्मा",
    defaultWeek: "सप्ताह 12",
    defaultDay: "दिवस 5",
    competencies: [{ level: 0, titleHi: "प्रारंभिक स्तर", descHi: "शुरुआती स्तर" }],
    assessmentPeriods: ["BASELINE", "MONTHLY", "MID_TERM", "END_TERM"],
    createdByUid: OWNER_UID,
    updatedByUid: OWNER_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(principalDb.collection("fln_frameworks").doc("fw_c4_hi").set(fwPayload));
  await assertSucceeds(teacher1ADb.collection("fln_frameworks").doc("fw_c4_hi").get());
  await assertFails(
    teacher1ADb.collection("fln_frameworks").doc("fw_teacher_try").set({
      ...fwPayload,
      createdByUid: teacher1AUid,
      updatedByUid: teacher1AUid,
    })
  );
  await assertFails(outsiderDb.collection("fln_frameworks").doc("fw_c4_hi").get());

  // 2. FLN Assessments: Teacher 1A assesses Class 1-A student; Level 0 vs Not Assessed enforced
  const assessId = `fln_${OWNER_UID}_2026_BASELINE_1_A_HINDI_stu1`;
  const validLevel0Assessment = {
    ownerId: OWNER_UID,
    academicSession: "2026-27",
    assessmentPeriod: "BASELINE",
    assessmentDateDdMmYyyy: "05-12-2026",
    assessmentDateIso: "2026-12-05",
    weekLabel: "सप्ताह 12",
    dayLabel: "दिवस 6",
    monthLabel: "दिसम्बर",
    className: "1",
    section: "A",
    subject: "HINDI",
    formCode: "H1",
    studentId: "stu_1a_01",
    studentName: "आरव शर्मा",
    scholarNo: "101",
    rollNo: "1",
    assessed: true,
    highestLevel: 0,
    evidenceNote: "वर्ण पहचान में अभ्यास आवश्यक",
    teacherRemarks: "प्रतिदिन वर्ण कार्ड अभ्यास",
    parentGuidance: "घर पर क से ज्ञ तक चित्रों से अभ्यास कराएँ",
    nextAssessmentDate: "25-12-2026",
    teacherUid: teacher1AUid,
    teacherName: "अंजलि वर्मा",
    auditLogs: [{ at: "05-12-2026", actor: "अंजलि वर्मा", change: "Baseline Level 0" }],
    createdByUid: teacher1AUid,
    updatedByUid: teacher1AUid,
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(teacher1ADb.collection("fln_assessments").doc(assessId).set(validLevel0Assessment));
  await assertSucceeds(principalDb.collection("fln_assessments").doc(assessId).get());

  // Invalid: Not Assessed (assessed=false) MUST have highestLevel == -1 (cannot fake Level 0)
  await assertFails(
    teacher1ADb.collection("fln_assessments").doc("fln_bad_not_assessed").set({
      ...validLevel0Assessment,
      assessed: false,
      highestLevel: 0,
    })
  );

  // Valid Not Assessed record (assessed=false, highestLevel=-1)
  await assertSucceeds(
    teacher1ADb.collection("fln_assessments").doc("fln_valid_not_assessed").set({
      ...validLevel0Assessment,
      studentId: "stu_1a_02",
      assessed: false,
      highestLevel: -1,
    })
  );

  // Class restriction: Teacher 1A cannot assess unassigned Class 3-B
  await assertFails(
    teacher1ADb.collection("fln_assessments").doc("fln_unassigned_3b").set({
      ...validLevel0Assessment,
      className: "3",
      section: "B",
      formCode: "H3",
    })
  );

  // Cross-class edit denied: Teacher 3B cannot update Teacher 1A's Class 1-A assessment
  await assertFails(
    teacher3BDb.collection("fln_assessments").doc(assessId).set({
      ...validLevel0Assessment,
      highestLevel: 3,
      updatedByUid: teacher3BUid,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Teachers cannot delete historical assessments; Principal can delete
  await assertFails(teacher1ADb.collection("fln_assessments").doc(assessId).delete());
  await assertFails(outsiderDb.collection("fln_assessments").doc(assessId).get());
  await assertFails(unauthDb.collection("fln_assessments").doc(assessId).get());

  // 3. FLN Support Records (Remedial Plan / AI Material / Learning Group / Reminder)
  const remedialId = `fln_rem_${OWNER_UID}_stu1`;
  const remedialPayload = {
    ownerId: OWNER_UID,
    academicSession: "2026-27",
    recordType: "REMEDIAL_PLAN",
    className: "1",
    section: "A",
    subject: "HINDI",
    studentId: "stu_1a_01",
    studentName: "आरव शर्मा",
    title: "वर्ण पहचान उपचारात्मक योजना",
    groupOrLevelTag: "प्रारंभिक स्तर समूह",
    status: "ACTIVE",
    dueDateDdMmYyyy: "25-12-2026",
    targetLevel: 1,
    payloadJson: "{\"dailyActivity\":\"वर्ण कार्ड मिलान\"}",
    teacherUid: teacher1AUid,
    teacherName: "अंजलि वर्मा",
    createdByUid: teacher1AUid,
    updatedByUid: teacher1AUid,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(teacher1ADb.collection("fln_support_records").doc(remedialId).set(remedialPayload));
  await assertFails(
    teacher1ADb.collection("fln_support_records").doc("fln_rem_3b").set({
      ...remedialPayload,
      className: "3",
      section: "B",
    })
  );
  await assertSucceeds(principalDb.collection("fln_support_records").doc(remedialId).delete());
  await assertSucceeds(principalDb.collection("fln_assessments").doc(assessId).delete());
});

test("Privacy & Isolation: Parents and Students can read ONLY verified linked child data and have ZERO attendance write permissions", async () => {
  const now = new Date(Date.now() - 2000);
  const parentUid = "parent_verified_1";
  const studentUid = "student_verified_1";
  const otherStudentId = "stu_other_99";
  const childAId = "stu_child_a";
  const childBId = "stu_child_b";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: [OWNER_UID, CLASS_TEACHER_UID, parentUid, studentUid],
      roleByUid: {
        [OWNER_UID]: "PRINCIPAL",
        [CLASS_TEACHER_UID]: "TEACHER",
        [parentUid]: "PARENT",
        [studentUid]: "STUDENT",
      },
    });
    await db.collection("users").doc(parentUid).set(
      validUserRolePayload(parentUid, "PARENT", now, {
        linkedStudentIds: [childAId, childBId],
      })
    );
    await db.collection("users").doc(studentUid).set(
      validUserRolePayload(studentUid, "STUDENT", now, {
        linkedStudentIds: [childAId],
      })
    );
    await db.collection("users").doc(CLASS_TEACHER_UID).set(
      validUserRolePayload(CLASS_TEACHER_UID, "TEACHER", now, {
        isClassTeacher: true,
        classTeacherClass: "6",
        classTeacherSection: "A",
        assignedClassSections: ["6_A"],
        canMarkClassAttendance: true,
      })
    );

    const makeStu = (id, name, linkedParentUids, linkedStudentUid) => ({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, CLASS_TEACHER_UID],
      name,
      className: "6",
      section: "A",
      rollNumber: "1",
      scholarNo: `SCH-${id}`,
      fatherName: "Father",
      motherName: "Mother",
      mobileNumber: "9826012345",
      linkedParentUids,
      linkedStudentUid,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("students").doc(childAId).set(makeStu(childAId, "Aarav Sharma", [parentUid], studentUid));
    await db.collection("students").doc(childBId).set(makeStu(childBId, "Ananya Sharma", [parentUid], ""));
    await db.collection("students").doc(otherStudentId).set(makeStu(otherStudentId, "Other Child", [], ""));

    const makeDaily = (studentId, status) => ({
      ownerId: OWNER_UID,
      studentId,
      studentName: studentId,
      className: "6",
      section: "A",
      dateIso: "2026-12-06",
      status,
      leaveApplicationId: "",
      markedByUid: CLASS_TEACHER_UID,
      markedByName: "Class Teacher",
      markedByRole: "TEACHER",
      markedAtMillis: Date.now(),
      remark: "",
      timezone: "Asia/Kolkata",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("student_attendance_records").doc(`${OWNER_UID}_${childAId}_2026-12-06`).set(makeDaily(childAId, "PRESENT"));
    await db.collection("student_attendance_records").doc(`${OWNER_UID}_${childBId}_2026-12-06`).set(makeDaily(childBId, "APPROVED_LEAVE"));
    await db.collection("student_attendance_records").doc(`${OWNER_UID}_${otherStudentId}_2026-12-06`).set(makeDaily(otherStudentId, "ABSENT"));
    await db.collection("attendance_records").doc(`${OWNER_UID}_2026-12-06_6_A`).set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, CLASS_TEACHER_UID],
      dateIso: "2026-12-06",
      className: "6",
      section: "A",
      totalStudents: 3,
      presentCount: 1,
      absentCount: 1,
      leaveCount: 1,
      entries: { [childAId]: "PRESENT", [childBId]: "APPROVED_LEAVE", [otherStudentId]: "ABSENT" },
      markedByUid: CLASS_TEACHER_UID,
      markedByName: "Class Teacher",
      markedByRole: "TEACHER",
      createdAt: now,
      updatedAt: now,
    });
  });

  const parentDb = testEnv.authenticatedContext(parentUid).firestore();
  const studentDb = testEnv.authenticatedContext(studentUid).firestore();

  // Parent reads both verified linked children, BLOCKED on unlinked classmate
  await assertSucceeds(parentDb.collection("students").doc(childAId).get());
  await assertSucceeds(parentDb.collection("students").doc(childBId).get());
  await assertFails(parentDb.collection("students").doc(otherStudentId).get());

  // Student reads ONLY own record, BLOCKED on sibling & classmate
  await assertSucceeds(studentDb.collection("students").doc(childAId).get());
  await assertFails(studentDb.collection("students").doc(childBId).get());
  await assertFails(studentDb.collection("students").doc(otherStudentId).get());

  // Per-student daily attendance isolation
  await assertSucceeds(parentDb.collection("student_attendance_records").doc(`${OWNER_UID}_${childAId}_2026-12-06`).get());
  await assertSucceeds(parentDb.collection("student_attendance_records").doc(`${OWNER_UID}_${childBId}_2026-12-06`).get());
  await assertFails(parentDb.collection("student_attendance_records").doc(`${OWNER_UID}_${otherStudentId}_2026-12-06`).get());
  await assertSucceeds(studentDb.collection("student_attendance_records").doc(`${OWNER_UID}_${childAId}_2026-12-06`).get());
  await assertFails(studentDb.collection("student_attendance_records").doc(`${OWNER_UID}_${childBId}_2026-12-06`).get());

  // ZERO attendance write / edit / delete permissions for Parent and Student!
  const fakeDailyWrite = {
    ownerId: OWNER_UID,
    studentId: childAId,
    studentName: "Aarav Sharma",
    className: "6",
    section: "A",
    dateIso: "2026-12-07",
    status: "PRESENT",
    leaveApplicationId: "",
    markedByUid: parentUid,
    markedByName: "Parent",
    markedByRole: "PARENT",
    markedAtMillis: Date.now(),
    remark: "",
    timezone: "Asia/Kolkata",
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(parentDb.collection("student_attendance_records").doc(`${OWNER_UID}_${childAId}_2026-12-07`).set(fakeDailyWrite));
  await assertFails(studentDb.collection("student_attendance_records").doc(`${OWNER_UID}_${childAId}_2026-12-07`).set({ ...fakeDailyWrite, markedByUid: studentUid, markedByRole: "STUDENT" }));
  await assertFails(parentDb.collection("student_attendance_records").doc(`${OWNER_UID}_${childAId}_2026-12-06`).delete());
  await assertFails(studentDb.collection("student_attendance_records").doc(`${OWNER_UID}_${childAId}_2026-12-06`).delete());
  await assertFails(parentDb.collection("attendance_records").doc(`${OWNER_UID}_2026-12-06_6_A`).get());
});

test("Bus Cross-Route Single-Trip Approval & Duplicate/Overwrite Prevention Rules", async () => {
  const now = new Date(Date.now() - 2000);
  const driver2Uid = "driver_route2_uid";
  const parentUid = "parent_bus_1";
  const stuId = "stu_bus_01";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: [OWNER_UID, DRIVER_UID, driver2Uid, parentUid],
      roleByUid: {
        [OWNER_UID]: "PRINCIPAL",
        [DRIVER_UID]: "DRIVER",
        [driver2Uid]: "DRIVER",
        [parentUid]: "PARENT",
      },
    });
    await db.collection("users").doc(DRIVER_UID).set(
      validUserRolePayload(DRIVER_UID, "DRIVER", now, {
        assignedBusRouteIds: ["route_1"],
        assignedBusRouteNos: ["Route-01"],
        canMarkBusAttendance: true,
      })
    );
    await db.collection("users").doc(driver2Uid).set(
      validUserRolePayload(driver2Uid, "DRIVER", now, {
        assignedBusRouteIds: ["route_2"],
        assignedBusRouteNos: ["Route-02"],
        canMarkBusAttendance: true,
      })
    );
    await db.collection("users").doc(parentUid).set(
      validUserRolePayload(parentUid, "PARENT", now, { linkedStudentIds: [stuId] })
    );
    await db.collection("bus_routes").doc("route_1").set(validBusRoutePayload(now));
    await db.collection("bus_routes").doc("route_2").set({
      ...validBusRoutePayload(now),
      routeNo: "Route-02",
      routeName: "Bercha Road",
      busNumber: "MP-42-P-2048",
      driverUid: driver2Uid,
      conductorUid: "",
    });
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const driver1Db = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const driver2Db = testEnv.authenticatedContext(driver2Uid).firestore();
  const parentDb = testEnv.authenticatedContext(parentUid).firestore();

  // 1. Driver 2 submits PENDING cross-route request for Route-02 (succeeds); cannot self-approve (fails)
  const reqId = "cr_req_01";
  const baseReq = {
    ownerId: OWNER_UID,
    authorizedUids: [OWNER_UID, driver2Uid],
    studentId: stuId,
    studentName: "Rohan Verma",
    admissionNo: "SCH-101",
    className: "7",
    section: "A",
    assignedBusRouteNo: "Route-01",
    requestedBusRouteId: "route_2",
    requestedBusRouteNo: "Route-02",
    requestedBusNumber: "MP-42-P-2048",
    tripType: "AFTERNOON_DROP",
    dateIso: "2026-12-06",
    reason: "Assigned Bus Route-01 departed early due to parent late arrival",
    requestedByUid: driver2Uid,
    requestedByName: "Driver 2",
    requestedByRole: "DRIVER",
    requestedAtMillis: Date.now(),
    status: "PENDING",
    reviewedByUid: "",
    reviewedByName: "",
    reviewedAtMillis: 0,
    reviewerRemarks: "",
    usedAtMillis: 0,
    usedAttendanceDocId: "",
    timezone: "Asia/Kolkata",
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(driver2Db.collection("bus_cross_route_requests").doc("cr_self_approved").set({ ...baseReq, status: "APPROVED" }));
  await assertSucceeds(driver2Db.collection("bus_cross_route_requests").doc(reqId).set(baseReq));
  // Driver 2 cannot approve own request
  await assertFails(driver2Db.collection("bus_cross_route_requests").doc(reqId).update({ status: "APPROVED", updatedAt: now }));
  // Principal approves request
  await assertSucceeds(principalDb.collection("bus_cross_route_requests").doc(reqId).update({
    status: "APPROVED",
    reviewedByUid: OWNER_UID,
    reviewedByName: "Principal",
    reviewedAtMillis: Date.now(),
    reviewerRemarks: "Approved for single afternoon trip",
    updatedAt: now,
  }));

  // 2. Driver 2 marks student bus attendance & consumes single-trip request into USED
  const busRecId = `${OWNER_UID}_${stuId}_2026-12-06_DEPARTURE`;
  const busRecPayload = {
    ownerId: OWNER_UID,
    studentId: stuId,
    studentName: "Rohan Verma",
    className: "7",
    section: "A",
    dateIso: "2026-12-06",
    tripType: "AFTERNOON_DROP",
    eventCode: "DEPARTURE",
    status: "BOARDED",
    busRouteId: "route_2",
    busRouteNo: "Route-02",
    busNumber: "MP-42-P-2048",
    markedByUid: driver2Uid,
    markedByName: "Driver 2",
    markedByRole: "DRIVER",
    markedAtMillis: Date.now(),
    markedTimeLabel: "03:15 PM",
    reason: "Cross-Route Approved: Assigned Bus Route-01 departed early",
    crossRoute: true,
    crossRouteRequestId: reqId,
    correctedByUid: "",
    correctedByName: "",
    correctionReason: "",
    timezone: "Asia/Kolkata",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(driver2Db.collection("student_bus_attendance_records").doc(busRecId).set(busRecPayload));
  await assertSucceeds(driver2Db.collection("bus_cross_route_requests").doc(reqId).update({
    status: "USED",
    usedAtMillis: Date.now(),
    usedAttendanceDocId: busRecId,
    updatedAt: now,
  }));
  // Single-trip expiration: Driver 2 CANNOT reuse USED request
  await assertFails(driver2Db.collection("bus_cross_route_requests").doc(reqId).update({
    status: "APPROVED",
    updatedAt: now,
  }));

  // 3. Duplicate & overwrite prevention: Driver 1, Driver 2, and Parent CANNOT overwrite existing student bus attendance
  await assertFails(driver1Db.collection("student_bus_attendance_records").doc(busRecId).update({
    status: "ABSENT",
    updatedAt: now,
  }));
  await assertFails(driver2Db.collection("student_bus_attendance_records").doc(busRecId).update({
    status: "ABSENT",
    updatedAt: now,
  }));
  await assertFails(parentDb.collection("student_bus_attendance_records").doc(busRecId).update({
    status: "ABSENT",
    updatedAt: now,
  }));
  // Parent CAN read linked child's bus attendance
  await assertSucceeds(parentDb.collection("student_bus_attendance_records").doc(busRecId).get());
  // Principal CAN perform audited correction
  await assertSucceeds(principalDb.collection("student_bus_attendance_records").doc(busRecId).update({
    status: "ARRIVED_DROPPED",
    correctedByUid: OWNER_UID,
    correctedByName: "Principal",
    correctionReason: "Verified safe drop at stop",
    updatedAt: now,
  }));
});

test("Examination Result Approval & Publication Workflow: Teachers submit only; Parents/Students see ONLY published linked results", async () => {
  const now = new Date(Date.now() - 2000);
  const parentUid = "parent_exam_1";
  const studentUid = "student_exam_1";
  const childId = "stu_exam_a";
  const otherChildId = "stu_exam_b";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: [OWNER_UID, TEACHER1_UID, parentUid, studentUid],
      roleByUid: {
        [OWNER_UID]: "PRINCIPAL",
        [TEACHER1_UID]: "TEACHER",
        [parentUid]: "PARENT",
        [studentUid]: "STUDENT",
      },
    });
    await db.collection("users").doc(TEACHER1_UID).set(
      validUserRolePayload(TEACHER1_UID, "TEACHER", now, {
        assignedClassSections: ["8_A"],
      })
    );
    await db.collection("users").doc(parentUid).set(
      validUserRolePayload(parentUid, "PARENT", now, { linkedStudentIds: [childId] })
    );
    await db.collection("users").doc(studentUid).set(
      validUserRolePayload(studentUid, "STUDENT", now, { linkedStudentIds: [childId] })
    );

    const makeResult = (studentId, published) => ({
      ownerId: OWNER_UID,
      academicSession: "2026-27",
      examId: "ex_hy_2026",
      examName: "Half-Yearly 2026",
      examType: "HALF_YEARLY",
      sheetId: "ms_8a_math",
      studentId,
      studentName: studentId,
      admissionNo: "SCH-801",
      className: "8",
      section: "A",
      subjectName: "Mathematics",
      markStatus: "ENTERED",
      marksObtained: 86,
      maxMarks: 100,
      passingMarks: 33,
      percentage: 86,
      grade: "A",
      remark: "Good",
      published,
      versionNumber: 1,
      approvedByUid: OWNER_UID,
      approvedByName: "Principal",
      publishedByUid: OWNER_UID,
      publishedByName: "Principal",
      publishedAtMillis: Date.now(),
      correctionHistory: [],
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("published_student_results").doc("res_child_pub").set(makeResult(childId, true));
    await db.collection("published_student_results").doc("res_child_unpub").set(makeResult(childId, false));
    await db.collection("published_student_results").doc("res_other_pub").set(makeResult(otherChildId, true));
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER1_UID).firestore();
  const parentDb = testEnv.authenticatedContext(parentUid).firestore();
  const studentDb = testEnv.authenticatedContext(studentUid).firestore();

  // Parent & Student read ONLY published == true result for linked child
  await assertSucceeds(parentDb.collection("published_student_results").doc("res_child_pub").get());
  await assertSucceeds(studentDb.collection("published_student_results").doc("res_child_pub").get());
  // Unpublished result is STRICTLY DENIED to Parent & Student
  await assertFails(parentDb.collection("published_student_results").doc("res_child_unpub").get());
  await assertFails(studentDb.collection("published_student_results").doc("res_child_unpub").get());
  // Other student's published result is STRICTLY DENIED to Parent & Student
  await assertFails(parentDb.collection("published_student_results").doc("res_other_pub").get());
  await assertFails(studentDb.collection("published_student_results").doc("res_other_pub").get());

  // Teacher CANNOT publish or modify published_student_results directly
  await assertFails(teacherDb.collection("published_student_results").doc("res_child_unpub").update({
    published: true,
    updatedAt: now,
  }));
  // Principal CAN publish result with incremented version
  await assertSucceeds(principalDb.collection("published_student_results").doc("res_child_unpub").update({
    published: true,
    versionNumber: 2,
    updatedAt: now,
  }));
  // Now Parent CAN read it
  await assertSucceeds(parentDb.collection("published_student_results").doc("res_child_unpub").get());
});

test("Student Leave Applications & Family Absence Notifications enforce privacy, class-teacher approval, and read-only notification updates", async () => {
  const now = new Date(Date.now() - 2000);
  const parentUid = "parent_lv_1";
  const otherParentUid = "parent_lv_2";
  const childId = "stu_lv_01";
  const otherChildId = "stu_lv_02";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: [OWNER_UID, CLASS_TEACHER_UID, parentUid, otherParentUid],
      roleByUid: {
        [OWNER_UID]: "PRINCIPAL",
        [CLASS_TEACHER_UID]: "TEACHER",
        [parentUid]: "PARENT",
        [otherParentUid]: "PARENT",
      },
    });
    await db.collection("users").doc(CLASS_TEACHER_UID).set(
      validUserRolePayload(CLASS_TEACHER_UID, "TEACHER", now, {
        isClassTeacher: true,
        classTeacherClass: "5",
        classTeacherSection: "A",
        assignedClassSections: ["5_A"],
        canMarkClassAttendance: true,
      })
    );
    await db.collection("users").doc(parentUid).set(
      validUserRolePayload(parentUid, "PARENT", now, { linkedStudentIds: [childId] })
    );
    await db.collection("users").doc(otherParentUid).set(
      validUserRolePayload(otherParentUid, "PARENT", now, { linkedStudentIds: [otherChildId] })
    );
  });

  const teacherDb = testEnv.authenticatedContext(CLASS_TEACHER_UID).firestore();
  const parentDb = testEnv.authenticatedContext(parentUid).firestore();
  const otherParentDb = testEnv.authenticatedContext(otherParentUid).firestore();

  const leaveId = "lv_001";
  const leavePayload = {
    ownerId: OWNER_UID,
    authorizedUids: [OWNER_UID, parentUid, CLASS_TEACHER_UID],
    studentId: childId,
    studentName: "Meera Patel",
    admissionNo: "SCH-501",
    className: "5",
    section: "A",
    applicantUid: parentUid,
    applicantName: "Meera Mother",
    applicantRole: "PARENT",
    startDateIso: "2026-12-08",
    endDateIso: "2026-12-09",
    totalCalendarDays: 2,
    workingDaysList: ["2026-12-08", "2026-12-09"],
    totalWorkingDays: 2,
    reason: "Suffering from fever, doctor advised two days rest",
    attachmentName: "",
    attachmentMimeType: "",
    attachmentBase64: "",
    submittedAtMillis: Date.now(),
    submittedDateTimeIst: "06-12-2026 09:30 AM IST",
    status: "PENDING",
    assignedClassTeacherUid: CLASS_TEACHER_UID,
    assignedClassTeacherName: "Class Teacher 5A",
    reviewedByUid: "",
    reviewedByName: "",
    reviewedByRole: "",
    reviewedAtMillis: 0,
    reviewerRemarks: "",
    generatedAttendanceIds: [],
    conflictDates: [],
    conflictDetails: {},
    auditHistory: [],
    timezone: "Asia/Kolkata",
    createdAt: now,
    updatedAt: now,
  };

  // Parent CANNOT apply for unlinked child
  await assertFails(parentDb.collection("student_leave_applications").doc("lv_unlinked").set({
    ...leavePayload,
    studentId: otherChildId,
  }));
  // Parent CAN apply for verified linked child (PENDING only)
  await assertFails(parentDb.collection("student_leave_applications").doc("lv_self_ok").set({
    ...leavePayload,
    status: "APPROVED",
  }));
  await assertSucceeds(parentDb.collection("student_leave_applications").doc(leaveId).set(leavePayload));

  // Unlinked parent CANNOT read Meera's leave application
  await assertFails(otherParentDb.collection("student_leave_applications").doc(leaveId).get());
  // Parent CANNOT self-approve
  await assertFails(parentDb.collection("student_leave_applications").doc(leaveId).update({
    status: "APPROVED",
    updatedAt: now,
  }));
  // Assigned Class Teacher CAN approve & write APPROVED_LEAVE daily attendance mirror
  await assertSucceeds(teacherDb.collection("student_leave_applications").doc(leaveId).update({
    status: "APPROVED",
    reviewedByUid: CLASS_TEACHER_UID,
    reviewedByName: "Class Teacher 5A",
    reviewedByRole: "TEACHER",
    reviewedAtMillis: Date.now(),
    reviewerRemarks: "Get well soon",
    updatedAt: now,
  }));

  // Automatic Absence Notification isolation & read-ack rules
  const notifId = `abs_${OWNER_UID}_${childId}_2026-12-10`;
  const notifPayload = {
    ownerId: OWNER_UID,
    studentId: childId,
    studentName: "Meera Patel",
    className: "5",
    section: "A",
    dateIso: "2026-12-10",
    eventType: "ABSENCE_ALERT",
    title: "Absence Alert • 10-12-2026",
    message: "Dear Parent, your child Meera Patel of Class 5-A has been marked ABSENT on 10-12-2026. If your child is on leave, please submit a leave application through the school application.",
    attendanceStatus: "ABSENT",
    supersededStatus: "",
    recipientUids: [parentUid],
    readByUids: [],
    timezone: "Asia/Kolkata",
    dateTimeIst: "10-12-2026 10:15 AM IST",
    createdAtMillis: Date.now(),
    updatedAtMillis: Date.now(),
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(teacherDb.collection("student_family_notifications").doc(notifId).set(notifPayload));
  // Linked parent reads & marks readByUids ONLY; cannot tamper message
  await assertSucceeds(parentDb.collection("student_family_notifications").doc(notifId).get());
  await assertSucceeds(parentDb.collection("student_family_notifications").doc(notifId).update({
    readByUids: [parentUid],
    updatedAt: now,
  }));
  await assertFails(parentDb.collection("student_family_notifications").doc(notifId).update({
    message: "Tampered",
    updatedAt: now,
  }));
  // Unlinked parent CANNOT read notification
  await assertFails(otherParentDb.collection("student_family_notifications").doc(notifId).get());
});

test("36. Wing In-Charge Custom Permissions: Viewer Only, Explicit Class-Sections (1-A & 1-B only), Report-Only, and Cross-Wing Consolidated Report Isolation", async () => {
  const now = new Date(Date.now() - 5000);
  const wicUid = "wing_incharge_primary_1";
  const wicGrantId = `${OWNER_UID}_${wicUid}`;

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    const baseSettings = validSchoolSettingsPayload(now);
    await adminDb.collection("school_settings").doc(OWNER_UID).set({
      ...baseSettings,
      authorizedUids: [...baseSettings.authorizedUids, wicUid],
      roleByUid: {
        ...baseSettings.roleByUid,
        [wicUid]: "WING_INCHARGE",
      },
    });
    await adminDb.collection("users").doc(wicUid).set({
      ownerId: OWNER_UID,
      uid: wicUid,
      email: "wing.primary@sandipani.edu",
      displayName: "Meena Joshi (Wing In-Charge)",
      role: "WING_INCHARGE",
      accountStatus: "APPROVED",
      isClassTeacher: false,
      classTeacherClass: "",
      classTeacherSection: "",
      assignedClassSections: ["1_A", "1_B"],
      assignedClasses: [],
      assignedSections: [],
      assignedBusRouteIds: [],
      assignedBusRouteNos: [],
      canMarkClassAttendance: false,
      canMarkBusAttendance: false,
      linkedStudentIds: [],
      createdAt: now,
      updatedAt: now,
    });

    const mkStudent = (id, name, cls, sec) => ({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, wicUid],
      name,
      fatherName: "Father",
      motherName: "Mother",
      className: cls,
      section: sec,
      rollNumber: "1",
      scholarNumber: `SC_${id}`,
      mobileNumber: "9826000001",
      updatedByUid: OWNER_UID,
      updatedByName: "Principal",
      createdAt: now,
      updatedAt: now,
    });
    await adminDb.collection("students").doc("stu_1a").set(mkStudent("stu_1a", "Aarav 1A", "1", "A"));
    await adminDb.collection("students").doc("stu_1b").set(mkStudent("stu_1b", "Diya 1B", "1", "B"));
    await adminDb.collection("students").doc("stu_2a").set(mkStudent("stu_2a", "Kabir 2A", "2", "A"));
    await adminDb.collection("students").doc("stu_6a").set(mkStudent("stu_6a", "Rohan 6A", "6", "A"));

    const mkAtt = (cls, sec) => ({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, wicUid],
      dateIso: "2026-12-07",
      className: cls,
      section: sec,
      entries: { [`stu_${cls}${sec.toLowerCase()}`]: "P" },
      markedByUid: OWNER_UID,
      markedByName: "Principal",
      markedByRole: "PRINCIPAL",
      lockStatus: "DRAFT",
      createdAt: now,
      updatedAt: now,
    });
    await adminDb.collection("attendance_records").doc("att_1a").set(mkAtt("1", "A"));
    await adminDb.collection("attendance_records").doc("att_2a").set(mkAtt("2", "A"));
    await adminDb.collection("attendance_records").doc("att_6a").set(mkAtt("6", "A"));
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const wicDb = testEnv.authenticatedContext(wicUid).firestore();

  // Scenario 1, 2, 3, 5: Principal assigns Primary Wing In-Charge as VIEWER_ONLY on 1-A & 1-B ONLY,
  // with Cross-Wing Consolidated Attendance Report access for MIDDLE wing.
  await assertSucceeds(
    principalDb.collection("teacher_permission_grants").doc(wicGrantId).set({
      ownerId: OWNER_UID,
      teacherUid: wicUid,
      teacherName: "Meena Joshi",
      wingAccessEnabled: true,
      wingAccessStatus: "ACTIVE",
      wingAccessLevel: "VIEWER_ONLY",
      assignedWings: ["PRIMARY"],
      wingAllowedClassSections: ["1_A", "1_B"],
      wingModulePermissions: {
        STUDENT_INFORMATION: { view: true, add: false, edit: false, delete: false },
        ATTENDANCE_DASHBOARD: { view: true, add: true, edit: true, submit: true }, // writes MUST still be stripped/blocked by VIEWER_ONLY!
        ATTENDANCE_REPORTS: { view: true, downloadReports: true, generatePdf: true },
      },
      wingReportScopes: ["SELECTED_CLASSES", "CROSS_WING_CONSOLIDATED"],
      wingCrossWingReportWings: ["MIDDLE"],
      wingCrossWingReportModules: ["ATTENDANCE_REPORTS"],
      wingStartDateIso: "2026-01-01",
      wingExpiryDateIso: "2028-12-31",
      wingStartAtMillis: 0,
      wingExpiresAtMillis: 0,
      wingPermissionHistory: [],
      updatedByUid: OWNER_UID,
      updatedByName: "Principal",
      updatedAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Authorized classes 1-A & 1-B students readable
  await assertSucceeds(wicDb.collection("students").doc("stu_1a").get());
  await assertSucceeds(wicDb.collection("students").doc("stu_1b").get());

  // Scenario 3: Unselected Primary class 2-A & Middle Wing 6-A student profiles MUST BE DENIED!
  await assertFails(wicDb.collection("students").doc("stu_2a").get());
  await assertFails(wicDb.collection("students").doc("stu_6a").get());

  // Scenario 2: Viewer Only CANNOT edit student or mark/edit attendance even if write flags tampered in doc
  await assertFails(
    wicDb.collection("students").doc("stu_1a").update({
      mobileNumber: "9999999999",
      updatedByUid: wicUid,
      updatedAt: now,
    })
  );
  await assertFails(
    wicDb.collection("attendance_records").doc("att_new_1a").set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, wicUid],
      dateIso: "2026-12-08",
      className: "1",
      section: "A",
      totalStudents: 1,
      presentCount: 1,
      absentCount: 0,
      leaveCount: 0,
      entries: { stu_1a: "P" },
      markedByUid: wicUid,
      markedByName: "Meena Joshi",
      markedByRole: "WING_INCHARGE",
      lockStatus: "DRAFT",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scenario 4 & 5: Can read 1-A attendance AND Middle Wing 6-A attendance for consolidated report,
  // while STILL denied Class 2-A (unselected Primary class) and STILL denied 6-A student profiles!
  await assertSucceeds(wicDb.collection("attendance_records").doc("att_1a").get());
  await assertSucceeds(wicDb.collection("attendance_records").doc("att_6a").get());
  await assertFails(wicDb.collection("attendance_records").doc("att_2a").get());
  await assertFails(wicDb.collection("students").doc("stu_6a").get());

  // Scenario 4 (REPORT_ONLY): Switch to REPORT_ONLY -> Student profiles on 1-A immediately DENIED,
  // attendance report read still ALLOWED, attendance write still DENIED!
  await assertSucceeds(
    principalDb.collection("teacher_permission_grants").doc(wicGrantId).update({
      wingAccessLevel: "REPORT_ONLY",
      updatedByUid: OWNER_UID,
      updatedAtMillis: Date.now(),
      updatedAt: now,
    })
  );
  await assertFails(wicDb.collection("students").doc("stu_1a").get());
  await assertSucceeds(wicDb.collection("attendance_records").doc("att_1a").get());
  await assertFails(
    wicDb.collection("attendance_records").doc("att_1a_rep").set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, wicUid],
      dateIso: "2026-12-09",
      className: "1",
      section: "A",
      entries: { stu_1a: "P" },
      markedByUid: wicUid,
      markedByName: "Meena Joshi",
      markedByRole: "WING_INCHARGE",
      lockStatus: "DRAFT",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("37. Wing In-Charge Lifecycle: Live Upgrade to Limited Access, Suspension, Revocation, Expiry, and Anti-Self-Escalation", async () => {
  const now = new Date(Date.now() - 5000);
  const wicUid = "wing_incharge_lifecycle_1";
  const wicGrantId = `${OWNER_UID}_${wicUid}`;

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    const baseSettings = validSchoolSettingsPayload(now);
    await adminDb.collection("school_settings").doc(OWNER_UID).set({
      ...baseSettings,
      authorizedUids: [...baseSettings.authorizedUids, wicUid],
      roleByUid: {
        ...baseSettings.roleByUid,
        [wicUid]: "WING_INCHARGE",
      },
    });
    await adminDb.collection("users").doc(wicUid).set({
      ownerId: OWNER_UID,
      uid: wicUid,
      email: "wing.life@sandipani.edu",
      displayName: "Rajesh Verma",
      role: "WING_INCHARGE",
      accountStatus: "APPROVED",
      isClassTeacher: false,
      classTeacherClass: "",
      classTeacherSection: "",
      assignedClassSections: ["1_A"],
      assignedClasses: [],
      assignedSections: [],
      assignedBusRouteIds: [],
      assignedBusRouteNos: [],
      canMarkClassAttendance: true,
      canMarkBusAttendance: false,
      linkedStudentIds: [],
      createdAt: now,
      updatedAt: now,
    });
    await adminDb.collection("students").doc("stu_life_1a").set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, wicUid],
      name: "Ananya 1A",
      fatherName: "Father",
      motherName: "Mother",
      className: "1",
      section: "A",
      rollNumber: "2",
      scholarNumber: "SC_LIFE_1A",
      mobileNumber: "9826000099",
      updatedByUid: OWNER_UID,
      updatedByName: "Principal",
      createdAt: now,
      updatedAt: now,
    });
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const wicDb = testEnv.authenticatedContext(wicUid).firestore();

  // Scenario 6: Admin upgrades Wing In-Charge to LIMITED_CLASS with Attendance Submit on 1-A ONLY
  await assertSucceeds(
    principalDb.collection("teacher_permission_grants").doc(wicGrantId).set({
      ownerId: OWNER_UID,
      teacherUid: wicUid,
      teacherName: "Rajesh Verma",
      wingAccessEnabled: true,
      wingAccessStatus: "ACTIVE",
      wingAccessLevel: "LIMITED_CLASS",
      assignedWings: ["PRIMARY"],
      wingAllowedClassSections: ["1_A"],
      wingModulePermissions: {
        STUDENT_INFORMATION: { view: true, edit: false },
        ATTENDANCE_DASHBOARD: { view: true, add: true, submit: true },
      },
      wingReportScopes: ["SELECTED_CLASSES"],
      wingCrossWingReportWings: [],
      wingCrossWingReportModules: [],
      wingStartAtMillis: 0,
      wingExpiresAtMillis: 0,
      wingPermissionHistory: [],
      updatedByUid: OWNER_UID,
      updatedByName: "Principal",
      updatedAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Can mark attendance for 1-A, CANNOT mark for 1-B (not assigned), CANNOT edit student (edit=false)
  await assertSucceeds(
    wicDb.collection("attendance_records").doc("att_life_1a").set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, wicUid],
      dateIso: "2026-12-07",
      className: "1",
      section: "A",
      totalStudents: 1,
      presentCount: 1,
      absentCount: 0,
      leaveCount: 0,
      entries: { stu_life_1a: "P" },
      markedByUid: wicUid,
      markedByName: "Rajesh Verma",
      markedByRole: "WING_INCHARGE",
      lockStatus: "SUBMITTED",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    wicDb.collection("attendance_records").doc("att_life_1b").set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, wicUid],
      dateIso: "2026-12-07",
      className: "1",
      section: "B",
      totalStudents: 1,
      presentCount: 1,
      absentCount: 0,
      leaveCount: 0,
      entries: { stu_1b: "P" },
      markedByUid: wicUid,
      markedByName: "Rajesh Verma",
      markedByRole: "WING_INCHARGE",
      lockStatus: "SUBMITTED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scenario 9: Wing In-Charge CANNOT self-modify their own grant or escalate permissions
  await assertFails(
    wicDb.collection("teacher_permission_grants").doc(wicGrantId).update({
      wingAllowedClassSections: ["1_A", "1_B", "6_A"],
      updatedByUid: wicUid,
      updatedAtMillis: Date.now(),
      updatedAt: now,
    })
  );

  // Scenario 8: Expired access stops immediately!
  await assertSucceeds(
    principalDb.collection("teacher_permission_grants").doc(wicGrantId).update({
      wingExpiresAtMillis: Date.now() - 60000,
      updatedByUid: OWNER_UID,
      updatedAtMillis: Date.now(),
      updatedAt: now,
    })
  );
  await assertFails(wicDb.collection("students").doc("stu_life_1a").get());
  await assertFails(
    wicDb.collection("attendance_records").doc("att_life_1a_exp").set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, wicUid],
      dateIso: "2026-12-08",
      className: "1",
      section: "A",
      totalStudents: 1,
      presentCount: 1,
      absentCount: 0,
      leaveCount: 0,
      entries: { stu_life_1a: "P" },
      markedByUid: wicUid,
      markedByName: "Rajesh Verma",
      markedByRole: "WING_INCHARGE",
      lockStatus: "DRAFT",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scenario 7: Revoked / Suspended access stops immediately!
  await assertSucceeds(
    principalDb.collection("teacher_permission_grants").doc(wicGrantId).update({
      wingExpiresAtMillis: 0,
      wingAccessStatus: "REVOKED",
      wingAccessEnabled: false,
      updatedByUid: OWNER_UID,
      updatedAtMillis: Date.now(),
      updatedAt: now,
    })
  );
  await assertFails(wicDb.collection("students").doc("stu_life_1a").get());
});

test("38. Student Early Departure & Return Tracking: Role Permissions, Safety Verification, Return-Only Teacher Updates, Wing Scope, and Family Privacy", async () => {
  const now = new Date(Date.now() - 5000);
  const vpUid = "vp_early_dep_1";
  const wicUid = "wic_early_dep_1";
  const parentUid = "parent_early_dep_1";
  const studentUid = "student_early_dep_1";
  const wicGrantId = `${OWNER_UID}_${wicUid}`;

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    const baseSettings = validSchoolSettingsPayload(now);
    await adminDb.collection("school_settings").doc(OWNER_UID).set({
      ...baseSettings,
      authorizedUids: [
        ...baseSettings.authorizedUids,
        vpUid,
        wicUid,
        parentUid,
        studentUid,
      ],
      roleByUid: {
        ...baseSettings.roleByUid,
        [vpUid]: "VICE_PRINCIPAL",
        [wicUid]: "WING_INCHARGE",
        [parentUid]: "PARENT",
        [studentUid]: "STUDENT",
      },
    });

    await adminDb.collection("users").doc(CLASS_TEACHER_UID).set({
      ownerId: OWNER_UID,
      uid: CLASS_TEACHER_UID,
      email: "ct6a@sandipani.edu",
      displayName: "Sunita Sharma",
      role: "TEACHER",
      accountStatus: "APPROVED",
      isClassTeacher: true,
      classTeacherClass: "6",
      classTeacherSection: "A",
      assignedClassSections: ["6_A"],
      assignedClasses: ["6"],
      assignedSections: ["A"],
      assignedBusRouteIds: [],
      assignedBusRouteNos: [],
      canMarkClassAttendance: true,
      canMarkBusAttendance: false,
      linkedStudentIds: [],
      createdAt: now,
      updatedAt: now,
    });

    await adminDb.collection("users").doc(vpUid).set({
      ownerId: OWNER_UID,
      uid: vpUid,
      email: "vp@sandipani.edu",
      displayName: "Vice Principal",
      role: "VICE_PRINCIPAL",
      accountStatus: "APPROVED",
      isClassTeacher: false,
      classTeacherClass: "",
      classTeacherSection: "",
      assignedClassSections: [],
      assignedClasses: [],
      assignedSections: [],
      assignedBusRouteIds: [],
      assignedBusRouteNos: [],
      canMarkClassAttendance: false,
      canMarkBusAttendance: false,
      linkedStudentIds: [],
      createdAt: now,
      updatedAt: now,
    });

    await adminDb.collection("users").doc(wicUid).set({
      ownerId: OWNER_UID,
      uid: wicUid,
      email: "wic6a@sandipani.edu",
      displayName: "Wing Incharge Middle",
      role: "WING_INCHARGE",
      accountStatus: "APPROVED",
      isClassTeacher: false,
      classTeacherClass: "",
      classTeacherSection: "",
      assignedClassSections: ["6_A"],
      assignedClasses: ["6"],
      assignedSections: ["A"],
      assignedBusRouteIds: [],
      assignedBusRouteNos: [],
      canMarkClassAttendance: false,
      canMarkBusAttendance: false,
      linkedStudentIds: [],
      createdAt: now,
      updatedAt: now,
    });

    await adminDb.collection("teacher_permission_grants").doc(wicGrantId).set({
      ownerId: OWNER_UID,
      teacherUid: wicUid,
      teacherName: "Wing Incharge Middle",
      wingAccessEnabled: true,
      wingAccessStatus: "ACTIVE",
      wingAccessLevel: "VIEWER_ONLY",
      assignedWings: ["MIDDLE"],
      wingAllowedClassSections: ["6_A"],
      wingModulePermissions: {
        ATTENDANCE_DASHBOARD: { view: true, add: false, edit: false, submit: false },
      },
      wingReportScopes: ["SELECTED_CLASSES"],
      wingCrossWingReportWings: [],
      wingCrossWingReportModules: [],
      wingStartAtMillis: 0,
      wingExpiresAtMillis: 0,
      wingPermissionHistory: [],
      updatedByUid: OWNER_UID,
      updatedByName: "Principal",
      updatedAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    });

    await adminDb.collection("users").doc(parentUid).set({
      ownerId: OWNER_UID,
      uid: parentUid,
      email: "parent.aarav@sandipani.edu",
      displayName: "Rajesh Verma",
      role: "PARENT",
      accountStatus: "APPROVED",
      linkedStudentIds: ["stu_6a_1"],
      createdAt: now,
      updatedAt: now,
    });

    await adminDb.collection("users").doc(studentUid).set({
      ownerId: OWNER_UID,
      uid: studentUid,
      email: "student.aarav@sandipani.edu",
      displayName: "Aarav Verma",
      role: "STUDENT",
      accountStatus: "APPROVED",
      linkedStudentIds: ["stu_6a_1"],
      createdAt: now,
      updatedAt: now,
    });

    await adminDb.collection("users").doc(DRIVER_UID).set({
      ownerId: OWNER_UID,
      uid: DRIVER_UID,
      email: "driver@sandipani.edu",
      displayName: "Driver 1",
      role: "DRIVER",
      accountStatus: "APPROVED",
      linkedStudentIds: [],
      createdAt: now,
      updatedAt: now,
    });
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const ctDb = testEnv.authenticatedContext(CLASS_TEACHER_UID).firestore();
  const vpDb = testEnv.authenticatedContext(vpUid).firestore();
  const wicDb = testEnv.authenticatedContext(wicUid).firestore();
  const parentDb = testEnv.authenticatedContext(parentUid).firestore();
  const studentDb = testEnv.authenticatedContext(studentUid).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();

  const baseDeparture = (overrides = {}) => ({
    ownerId: OWNER_UID,
    studentId: "stu_6a_1",
    studentName: "Aarav Verma",
    scholarNumber: "SC601",
    rollNumber: "1",
    className: "6",
    section: "A",
    wingName: "MIDDLE",
    dateIso: "2026-12-07",
    originalAttendanceStatus: "PRESENT",
    status: "LEFT_SCHOOL",
    departureTimeLabel: "12:30 PM",
    departureTimeMillis: Date.now() - 1000,
    reasonCode: "MEDICAL",
    reasonLabel: "Medical",
    reasonDetail: "Fever",
    collectorName: "Meena Verma",
    collectorRelation: "MOTHER",
    collectorRelationLabel: "Mother",
    collectorMobile: "9826012345",
    collectorIdProof: "Aadhaar 1234",
    verificationStatus: "VERIFIED_MOTHER",
    verifiedOnAuthorizedList: true,
    teacherConfirmedHandover: true,
    requiresPrincipalApproval: false,
    approvalStatus: "APPROVED",
    recordedByUid: CLASS_TEACHER_UID,
    recordedByName: "Sunita Sharma",
    recordedByRole: "TEACHER",
    returned: false,
    returnDateIso: "",
    returnTimeLabel: "",
    returnTimeMillis: 0,
    returnedByPersonName: "",
    returnedByRelation: "",
    returnRecordedByUid: "",
    returnRecordedByName: "",
    returnRemarks: "",
    auditTrail: ["Recorded by Sunita Sharma"],
    updatedAt: now,
    ...overrides,
  });

  // 1. Class Teacher CAN create verified LEFT_SCHOOL record for assigned class 6-A
  await assertSucceeds(
    ctDb.collection("student_early_departures").doc("dep_6a_1").set(baseDeparture())
  );

  // 2. Class Teacher DENIED creating early departure for unassigned class 6-B
  await assertFails(
    ctDb.collection("student_early_departures").doc("dep_6b_unassigned").set(
      baseDeparture({
        studentId: "stu_6b_1",
        className: "6",
        section: "B",
      })
    )
  );

  // 3. Unverified / OTHER_AUTHORIZED pickup CANNOT bypass Principal approval as LEFT_SCHOOL
  await assertFails(
    ctDb.collection("student_early_departures").doc("dep_6a_bypass").set(
      baseDeparture({
        studentId: "stu_6a_2",
        collectorName: "Neighbor Uncle",
        collectorRelation: "OTHER_AUTHORIZED",
        verifiedOnAuthorizedList: false,
        requiresPrincipalApproval: false,
        status: "LEFT_SCHOOL",
      })
    )
  );

  // 4. Unverified / OTHER_AUTHORIZED pickup SUCCEEDS as PENDING_APPROVAL
  await assertSucceeds(
    ctDb.collection("student_early_departures").doc("dep_6a_pending").set(
      baseDeparture({
        studentId: "stu_6a_2",
        collectorName: "Neighbor Uncle",
        collectorRelation: "OTHER_AUTHORIZED",
        verifiedOnAuthorizedList: false,
        requiresPrincipalApproval: true,
        approvalStatus: "PENDING",
        status: "PENDING_APPROVAL",
      })
    )
  );

  // 5. Class Teacher CANNOT overwrite saved departure fields (collectorName / reasonCode)
  await assertFails(
    ctDb.collection("student_early_departures").doc("dep_6a_1").update({
      collectorName: "Tampered Name",
      updatedAt: now,
    })
  );

  // 6. Class Teacher CANNOT delete saved early departure
  await assertFails(
    ctDb.collection("student_early_departures").doc("dep_6a_1").delete()
  );

  // 7. Class Teacher CAN mark Return on LEFT_SCHOOL record (return fields only)
  await assertSucceeds(
    ctDb.collection("student_early_departures").doc("dep_6a_1").update({
      status: "RETURNED_TO_SCHOOL",
      returned: true,
      returnDateIso: "2026-12-07",
      returnTimeLabel: "02:15 PM",
      returnTimeMillis: Date.now(),
      returnedByPersonName: "Meena Verma",
      returnedByRelation: "MOTHER",
      returnRecordedByUid: CLASS_TEACHER_UID,
      returnRecordedByName: "Sunita Sharma",
      returnRemarks: "Returned after clinic checkup",
      auditTrail: ["Recorded by Sunita Sharma", "Returned by Meena Verma"],
      updatedAt: now,
    })
  );

  // 8. Principal CAN approve pending exceptional handover, perform audited correction, and create 7-A record
  await assertSucceeds(
    principalDb.collection("student_early_departures").doc("dep_6a_pending").update({
      status: "LEFT_SCHOOL",
      approvalStatus: "APPROVED",
      approvedByUid: OWNER_UID,
      approvedByName: "Principal",
      updatedAt: now,
    })
  );
  await assertSucceeds(
    principalDb.collection("student_early_departures").doc("dep_7a_1").set(
      baseDeparture({
        studentId: "stu_7a_1",
        className: "7",
        section: "A",
        recordedByUid: OWNER_UID,
        recordedByName: "Principal",
        recordedByRole: "PRINCIPAL",
      })
    )
  );

  // 9. Vice Principal: read-only (CAN read, CANNOT create, update, or delete)
  await assertSucceeds(vpDb.collection("student_early_departures").doc("dep_6a_1").get());
  await assertFails(
    vpDb.collection("student_early_departures").doc("dep_vp_create").set(
      baseDeparture({ recordedByUid: vpUid, recordedByRole: "VICE_PRINCIPAL" })
    )
  );
  await assertFails(
    vpDb.collection("student_early_departures").doc("dep_6a_1").update({
      returnRemarks: "VP edit",
      updatedAt: now,
    })
  );
  await assertFails(
    vpDb.collection("student_early_departures").doc("dep_6a_1").delete()
  );

  // 10. Wing In-charge (Viewer-Only assigned to 6-A): CAN read 6-A, CANNOT read 7-A, CANNOT create/update
  await assertSucceeds(wicDb.collection("student_early_departures").doc("dep_6a_1").get());
  await assertFails(wicDb.collection("student_early_departures").doc("dep_7a_1").get());
  await assertFails(
    wicDb.collection("student_early_departures").doc("dep_wic_create").set(
      baseDeparture({ recordedByUid: wicUid, recordedByRole: "WING_INCHARGE" })
    )
  );

  // 11. Parent & Student privacy: CAN read verified linked child (stu_6a_1), DENIED classmate (stu_6a_2) and writes
  await assertSucceeds(parentDb.collection("student_early_departures").doc("dep_6a_1").get());
  await assertFails(parentDb.collection("student_early_departures").doc("dep_6a_pending").get());
  await assertFails(
    parentDb.collection("student_early_departures").doc("dep_parent_create").set(
      baseDeparture({ recordedByUid: parentUid, recordedByRole: "PARENT" })
    )
  );
  await assertSucceeds(studentDb.collection("student_early_departures").doc("dep_6a_1").get());
  await assertFails(studentDb.collection("student_early_departures").doc("dep_6a_pending").get());
  await assertFails(
    studentDb.collection("student_early_departures").doc("dep_6a_1").delete()
  );

  // 12. Driver / Conductor completely denied read & write
  await assertFails(driverDb.collection("student_early_departures").doc("dep_6a_1").get());
  await assertFails(
    driverDb.collection("student_early_departures").doc("dep_driver_create").set(
      baseDeparture({ recordedByUid: DRIVER_UID, recordedByRole: "DRIVER" })
    )
  );

  // 13. Principal CAN delete when authorized
  await assertSucceeds(
    principalDb.collection("student_early_departures").doc("dep_7a_1").delete()
  );
});

test("bus_routes extended Bus Master, Route Master & Stop Master fields (Admin-only write)", async () => {
  const now = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(OWNER_UID).set(validSchoolSettingsPayload(now));
    await db.collection("user_roles").doc(OWNER_UID).set(validUserRolePayload(OWNER_UID, "PRINCIPAL", now));
    await db.collection("user_roles").doc(DRIVER_UID).set(validUserRolePayload(DRIVER_UID, "DRIVER", now));
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();

  const extendedPayload = {
    ...validBusRoutePayload(now),
    busId: "BUS-01",
    busName: "Sandipani Express 1",
    busCapacity: 48,
    busType: "Non-AC School Bus",
    fitnessExpiry: "2027-03-31",
    insuranceExpiry: "2027-02-28",
    permitExpiry: "2028-03-31",
    gpsTrackingId: "GPS-SVP-01",
    routeDescription: "Highway route",
    startingPoint: "Maksi Tiraha",
    destination: "Sandipani Vidyalaya",
    estimatedDistance: "18 km",
    estimatedTravelTime: "40 min",
    stopTimings: ["1. Maksi Tiraha | Pickup: 07:15 AM | Drop: 02:35 PM"],
    effectiveFromDate: "2026-04-01",
    effectiveToDate: "2027-03-31",
    remarks: "Imported from Bus Master Excel",
  };

  // Principal/Admin CAN create & update with extended fields
  await assertSucceeds(principalDb.collection("bus_routes").doc("route_imported_1").set(extendedPayload));
  await assertSucceeds(
    principalDb.collection("bus_routes").doc("route_imported_1").update({
      busCapacity: 52,
      updatedAt: now,
    })
  );

  // Invalid capacity (>200) is rejected by rules
  await assertFails(
    principalDb.collection("bus_routes").doc("route_imported_bad").set({
      ...extendedPayload,
      busCapacity: 500,
    })
  );

  // Driver can read assigned route but CANNOT write/import bus_routes
  await assertSucceeds(driverDb.collection("bus_routes").doc("route_imported_1").get());
  await assertFails(driverDb.collection("bus_routes").doc("route_imported_driver").set(extendedPayload));

  // Admin can write immutable TRANSPORT_DATA_IMPORT and TRANSPORT_MAPPING_UPDATED audit logs
  const importAuditPayload = {
    ownerId: OWNER_UID,
    action: "TRANSPORT_DATA_IMPORT",
    actorUid: OWNER_UID,
    actorName: "Principal",
    actorRole: "PRINCIPAL",
    targetUid: "BUS_ROUTE_STAFF_MAPPING",
    targetName: "buses_2026.xlsx",
    targetEmail: "",
    details: "Routes created: 2, updated: 1",
    timestampMillis: Date.now(),
    createdAt: now,
  };
  await assertSucceeds(principalDb.collection("audit_logs").doc("audit_transport_import_1").set(importAuditPayload));
  await assertSucceeds(
    principalDb.collection("audit_logs").doc("audit_transport_map_1").set({
      ...importAuditPayload,
      action: "TRANSPORT_MAPPING_UPDATED",
      targetUid: "route_imported_1",
      targetName: "Route-01",
      details: "Bus changed from MP-42-P-1001 to MP-42-P-1024",
    })
  );
  // Audit logs are strictly immutable (no update/delete even by Admin) and Driver cannot forge them
  await assertFails(
    principalDb.collection("audit_logs").doc("audit_transport_import_1").update({ details: "Tampered" })
  );
  await assertFails(principalDb.collection("audit_logs").doc("audit_transport_import_1").delete());
  await assertFails(
    driverDb.collection("audit_logs").doc("audit_transport_driver_forge").set({
      ...importAuditPayload,
      actorUid: DRIVER_UID,
      actorRole: "DRIVER",
    })
  );
});

test("Fixed 6-Day Master Timetable & Live Teacher Attendance: Admin writes config/activityTags/staff_daily_attendance; Teacher reads only and cannot forge attendance", async () => {
  const now = new Date(Date.now() - 2000);
  const TEACHER_UID = "teacher_fixed_6day_uid";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(OWNER_UID).set(validSchoolSettingsPayload(now));
    await db.collection("staff_profiles").doc(OWNER_UID).set({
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
    await db.collection("users").doc(TEACHER_UID).set(
      validUserRolePayload(TEACHER_UID, "TEACHER", now, {
        email: "teacher.fixed@example.com",
        displayName: "Harsha Arya",
        accountStatus: "APPROVED",
      })
    );
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "jaiswaldilip8@gmail.com",
    email_verified: true,
  }).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID, {
    email: "teacher.fixed@example.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    principalDb.collection("timetable_configs").doc(OWNER_UID).set({
      ownerId: OWNER_UID,
      academicSession: "2026-27",
      workingDays: ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"],
      schoolStartTime: "10:30",
      schoolEndTime: "16:35",
      periodsPerDay: 7,
      periodDurationMinutes: 45,
      assemblyMinutes: 30,
      shortBreakAfterPeriod: 0,
      shortBreakMinutes: 0,
      lunchBreakAfterPeriod: 3,
      lunchBreakMinutes: 30,
      maxTeacherPeriodsPerWeek: 36,
      maxTeacherPeriodsPerDay: 6,
      allowTeamTeaching: false,
      published: true,
      fixedSixDayMode: true,
      headerTitle: "SVBP SANDIPANI HSS SHAJAPUR TIME TABLE",
      effectiveDate: "17/10/2026",
      prayerLabel: "PRAYER",
      prayerStartTime: "10:30",
      prayerEndTime: "11:00",
      lunchLabel: "LUNCH TIME",
      lunchStartTime: "01:20",
      lunchEndTime: "01:50",
      customPeriodTimings: ["11:00 - 11:50", "11:50 - 12:35", "12:35 - 01:20", "01:50 - 02:35", "02:35 - 03:20", "03:20 - 04:00", "04:00 - 04:35"],
      fixedSchoolWidePeriod: 7,
      fixedSchoolWideLabel: "दक्षता",
      preventActivityTagClash: true,
      updatedByUid: OWNER_UID,
      updatedByName: "Principal",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    principalDb.collection("timetable_entries").doc("tt_6A_MON_2").set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID, TEACHER_UID],
      className: "6",
      section: "A",
      dayOfWeek: "MONDAY",
      periodNumber: 2,
      startTime: "11:50",
      endTime: "12:35",
      subjectName: "गणित",
      teacherUserId: "SVBP-T25",
      teacherAuthUid: TEACHER_UID,
      teacherName: "श्रीमती हर्षा आर्या",
      roomNo: "R-6A",
      activityTags: "SAT-C, DM-MON, LIB-TUE",
      assignmentId: "seed_6_A_P2",
      syncStatus: "VALID",
      syncNote: "",
      createdByUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  const staffAttPayload = {
    ownerId: OWNER_UID,
    authorizedUids: [OWNER_UID, TEACHER_UID],
    dateIso: "2026-10-19",
    teacherKey: "SVBP-T25",
    teacherUserId: "SVBP-T25",
    teacherAuthUid: TEACHER_UID,
    teacherName: "श्रीमती हर्षा आर्या",
    status: "ABSENT",
    remark: "Medical Leave",
    markedByUid: OWNER_UID,
    markedByName: "Principal",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(
    principalDb.collection("staff_daily_attendance").doc("staff_att_1").set(staffAttPayload)
  );

  await assertSucceeds(teacherDb.collection("staff_daily_attendance").doc("staff_att_1").get());
  await assertSucceeds(teacherDb.collection("timetable_configs").doc(OWNER_UID).get());
  await assertFails(
    teacherDb.collection("staff_daily_attendance").doc("staff_att_forge").set({
      ...staffAttPayload,
      markedByUid: TEACHER_UID,
      status: "PRESENT",
    })
  );
  await assertFails(
    principalDb.collection("staff_daily_attendance").doc("staff_att_bad").set({
      ...staffAttPayload,
      status: "INVALID_STATUS",
    })
  );
});

test("Owner Super Admin exclusive Principal security, Dynamic RBAC Matrix, and Attendance Approval No-Self-Approval Rules", async () => {
  const now = new Date();
  const SUPER_UID = OWNER_UID;
  const APPOINTED_PRINCIPAL_UID = "appointed_principal_uid_1";
  const ORDINARY_ADMIN_UID = ADMIN_UID;
  const TEACHER_UID = CLASS_TEACHER_UID;

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(SUPER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: [SUPER_UID, APPOINTED_PRINCIPAL_UID, ORDINARY_ADMIN_UID, TEACHER_UID],
      roleByUid: {
        [SUPER_UID]: "SUPER_ADMIN",
        [APPOINTED_PRINCIPAL_UID]: "PRINCIPAL",
        [ORDINARY_ADMIN_UID]: "ADMIN",
        [TEACHER_UID]: "TEACHER",
      },
      rolePermissionsMatrix: {
        PRINCIPAL: {
          "attendance.approve": true,
          "reports.view": true,
          "reports.print": false,
          "reports.export_pdf": false,
          "reports.export_excel": false,
        },
      },
      userPermissionOverrides: {},
      principalAppointments: [],
    });
    await db.collection("users").doc(SUPER_UID).set(
      validUserRolePayload(SUPER_UID, "SUPER_ADMIN", now, {
        email: "jaiswaldilip8@gmail.com",
        displayName: "Deelip Jaiswal",
        updatedByUid: SUPER_UID,
      })
    );
    await db.collection("users").doc(APPOINTED_PRINCIPAL_UID).set(
      validUserRolePayload(APPOINTED_PRINCIPAL_UID, "PRINCIPAL", now, {
        email: "principal@school.edu",
        displayName: "Dr. Meena Verma",
        updatedByUid: SUPER_UID,
      })
    );
    await db.collection("users").doc(ORDINARY_ADMIN_UID).set(
      validUserRolePayload(ORDINARY_ADMIN_UID, "ADMIN", now, {
        email: "admin@school.edu",
        displayName: "Office Admin",
        updatedByUid: SUPER_UID,
      })
    );
    await db.collection("users").doc(TEACHER_UID).set(
      validUserRolePayload(TEACHER_UID, "TEACHER", now, {
        email: "teacher@school.edu",
        displayName: "Sunita Sharma",
        isClassTeacher: true,
        classTeacherClass: "6",
        classTeacherSection: "A",
        assignedClasses: ["6"],
        assignedSections: ["A"],
        assignedClassSections: ["6-A"],
        canMarkClassAttendance: true,
        updatedByUid: SUPER_UID,
      })
    );
  });

  const ownerDb = testEnv.authenticatedContext(SUPER_UID, {
    email: "jaiswaldilip8@gmail.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ORDINARY_ADMIN_UID, {
    email: "admin@school.edu",
    email_verified: true,
  }).firestore();
  const principalDb = testEnv.authenticatedContext(APPOINTED_PRINCIPAL_UID, {
    email: "principal@school.edu",
    email_verified: true,
  }).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID, {
    email: "teacher@school.edu",
    email_verified: true,
  }).firestore();

  // 1. Ordinary Admin is DENIED modifying Dynamic RBAC matrix or Principal appointments
  await assertFails(
    adminDb.collection("school_settings").doc(SUPER_UID).update({
      rolePermissionsMatrix: { PRINCIPAL: { "reports.print": true } },
      updatedAt: now,
    })
  );
  // 2. Ordinary Admin & Principal are DENIED creating/modifying a PRINCIPAL user or touching Owner
  await assertFails(
    adminDb.collection("users").doc("new_principal_attempt").set(
      validUserRolePayload("new_principal_attempt", "PRINCIPAL", now, {
        updatedByUid: ORDINARY_ADMIN_UID,
      })
    )
  );
  await assertFails(
    adminDb.collection("users").doc(APPOINTED_PRINCIPAL_UID).update({
      role: "TEACHER",
      updatedByUid: ORDINARY_ADMIN_UID,
      updatedAt: now,
    })
  );
  await assertFails(
    principalDb.collection("users").doc(SUPER_UID).update({
      role: "TEACHER",
      updatedByUid: APPOINTED_PRINCIPAL_UID,
      updatedAt: now,
    })
  );
  // 3. Verified Owner Super Admin SUCCEEDS updating Dynamic RBAC Matrix & appointing Principal
  await assertSucceeds(
    ownerDb.collection("school_settings").doc(SUPER_UID).update({
      rolePermissionsMatrix: {
        PRINCIPAL: {
          "attendance.approve": true,
          "reports.view": true,
          "reports.print": true,
          "reports.export_pdf": true,
          "reports.export_excel": false,
        },
      },
      principalAppointments: [
        {
          id: "princ_1",
          userUid: APPOINTED_PRINCIPAL_UID,
          userName: "Dr. Meena Verma",
          status: "ACTIVE",
        },
      ],
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ownerDb.collection("users").doc("new_principal_by_owner").set(
      validUserRolePayload("new_principal_by_owner", "PRINCIPAL", now, {
        updatedByUid: SUPER_UID,
      })
    )
  );

  // 4. Attendance Submission -> Pending Approval -> No Self-Approval -> Authorized Approval
  const recId = `${SUPER_UID}_2026-10-20_6_A`;
  await assertSucceeds(
    teacherDb.collection("attendance_records").doc(recId).set({
      ownerId: SUPER_UID,
      authorizedUids: [SUPER_UID, APPOINTED_PRINCIPAL_UID, ORDINARY_ADMIN_UID, TEACHER_UID],
      dateIso: "2026-10-20",
      className: "6",
      section: "A",
      totalStudents: 2,
      presentCount: 2,
      absentCount: 0,
      leaveCount: 0,
      entries: { s1: "PRESENT", s2: "PRESENT" },
      markedByUid: TEACHER_UID,
      markedByName: "Sunita Sharma",
      markedByRole: "TEACHER",
      markedBy: TEACHER_UID,
      role: "Teacher",
      lockStatus: "SUBMITTED",
      approvalStatus: "PENDING_APPROVAL",
      submittedAtMillis: Date.now(),
      syncStatus: "SYNCED",
      academicYear: "2026-27",
      approvalHistory: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Teacher creates deterministic Pending Approval notification
  await assertSucceeds(
    teacherDb.collection("app_notifications").doc(`att_appr_${recId}`).set({
      ownerId: SUPER_UID,
      type: "ATTENDANCE_PENDING_APPROVAL",
      targetAudience: "ADMIN_PRINCIPAL",
      targetUid: SUPER_UID,
      title: "Attendance Pending Approval: 6-A",
      message: "Sunita Sharma submitted attendance for 6-A.",
      applicantUid: TEACHER_UID,
      applicantName: "Sunita Sharma",
      registrationStatus: "PENDING_APPROVAL",
      actorUid: TEACHER_UID,
      actorName: "Sunita Sharma",
      readByUids: [],
      isRead: false,
      createdAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Strict No-Self-Approval Rule: Teacher CANNOT approve their own submission!
  await assertFails(
    teacherDb.collection("attendance_records").doc(recId).update({
      approvalStatus: "APPROVED",
      approvedByUid: TEACHER_UID,
      approvedByName: "Sunita Sharma",
      approvedAtMillis: Date.now(),
      updatedAt: now,
    })
  );

  // Dynamic toggle test: When Owner disables attendance.approve for PRINCIPAL, Principal is DENIED
  await assertSucceeds(
    ownerDb.collection("school_settings").doc(SUPER_UID).update({
      rolePermissionsMatrix: {
        PRINCIPAL: { "attendance.approve": false },
      },
      updatedAt: now,
    })
  );
  await assertFails(
    principalDb.collection("attendance_records").doc(recId).update({
      approvalStatus: "APPROVED",
      approvedByUid: APPOINTED_PRINCIPAL_UID,
      approvedByName: "Dr. Meena Verma",
      approvedAtMillis: Date.now(),
      updatedAt: now,
    })
  );

  // Owner re-enables attendance.approve for PRINCIPAL -> Principal SUCCEEDS immediately!
  await assertSucceeds(
    ownerDb.collection("school_settings").doc(SUPER_UID).update({
      rolePermissionsMatrix: {
        PRINCIPAL: { "attendance.approve": true },
      },
      updatedAt: now,
    })
  );
  await assertSucceeds(
    principalDb.collection("attendance_records").doc(recId).update({
      approvalStatus: "APPROVED",
      approvedByUid: APPOINTED_PRINCIPAL_UID,
      approvedByName: "Dr. Meena Verma",
      approvedAtMillis: Date.now(),
      approvalRemark: "Verified",
      lockStatus: "LOCKED",
      updatedAt: now,
    })
  );

  // Immutable governance audit log append succeeds & update/delete fails
  await assertSucceeds(
    ownerDb.collection("audit_logs").doc("gov_audit_1").set({
      ownerId: SUPER_UID,
      action: "PRINCIPAL_APPOINTED",
      actorUid: SUPER_UID,
      actorName: "Deelip Jaiswal",
      actorRole: "SUPER_ADMIN",
      targetUid: APPOINTED_PRINCIPAL_UID,
      targetName: "Dr. Meena Verma",
      targetEmail: "principal@school.edu",
      details: "Appointed Principal",
      timestampMillis: Date.now(),
      createdAt: now,
    })
  );
  await assertFails(
    ownerDb.collection("audit_logs").doc("gov_audit_1").delete()
  );
});

test("MP Board / RSKMP Rubric Assessment, LO Security, Principal Review & Wing In-Charge Timetable Permissions", async () => {
  const now = new Date(Date.now() - 5000);
  const SUPER_UID = "owner_super_uid_rubric";
  const PRINCIPAL_UID = "principal_uid_rubric";
  const WING_UID = "wing_incharge_uid_rubric";
  const TEACHER_UID = "teacher_uid_rubric";
  const OUTSIDER_UID_R = "outsider_uid_rubric";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("school_settings").doc(SUPER_UID).set({
      ...validSchoolSettingsPayload(now),
      ownerId: SUPER_UID,
      authorizedUids: [SUPER_UID, PRINCIPAL_UID, WING_UID, TEACHER_UID],
      roleByUid: {
        [SUPER_UID]: "SUPER_ADMIN",
        [PRINCIPAL_UID]: "PRINCIPAL",
        [WING_UID]: "WING_INCHARGE",
        [TEACHER_UID]: "TEACHER",
      },
      authorizedEmails: ["jaiswaldilip8@gmail.com", "principal@svbp.edu", "wing@svbp.edu", "teacher@svbp.edu"],
      roleByEmail: {
        "jaiswaldilip8@gmail.com": "SUPER_ADMIN",
        "principal@svbp.edu": "PRINCIPAL",
        "wing@svbp.edu": "WING_INCHARGE",
        "teacher@svbp.edu": "TEACHER",
      },
    });
    await adminDb.collection("users").doc(TEACHER_UID).set(
      validUserRolePayload(TEACHER_UID, "TEACHER", now, {
        ownerId: SUPER_UID,
        email: "teacher@svbp.edu",
        displayName: "Sunita Sharma",
        isClassTeacher: true,
        classTeacherClass: "6",
        classTeacherSection: "A",
        assignedClasses: ["6"],
        assignedSections: ["A"],
        assignedClassSections: ["6_A"],
        updatedByUid: SUPER_UID,
      })
    );
  });

  const ownerDb = testEnv.authenticatedContext(SUPER_UID, {
    email: "jaiswaldilip8@gmail.com",
    email_verified: true,
  }).firestore();
  const principalDb = testEnv.authenticatedContext(PRINCIPAL_UID, {
    email: "principal@svbp.edu",
    email_verified: true,
  }).firestore();
  const wingDb = testEnv.authenticatedContext(WING_UID, {
    email: "wing@svbp.edu",
    email_verified: true,
  }).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID, {
    email: "teacher@svbp.edu",
    email_verified: true,
  }).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID_R).firestore();

  // 1. Learning Outcome & Rubric creation: Principal/Wing In-Charge succeed, ordinary Teacher & Outsider fail by default
  const loDoc = {
    ownerId: SUPER_UID,
    authorizedUids: [SUPER_UID, PRINCIPAL_UID, WING_UID, TEACHER_UID],
    loCode: "HIN-601",
    className: "6",
    subject: "Hindi",
    domain: "Reading",
    descriptionEn: "Reads Hindi passages with comprehension",
    descriptionHi: "हिन्दी गद्यांश को समझकर पढ़ता है",
    active: true,
    isBuiltInSample: false,
    createdByUid: PRINCIPAL_UID,
    updatedByUid: PRINCIPAL_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(principalDb.collection("learning_outcomes").doc("lo_6_hin_601").set(loDoc));
  await assertFails(
    teacherDb.collection("learning_outcomes").doc("lo_6_hin_602").set({
      ...loDoc,
      loCode: "HIN-602",
      createdByUid: TEACHER_UID,
      updatedByUid: TEACHER_UID,
    })
  );
  await assertFails(outsiderDb.collection("learning_outcomes").doc("lo_6_hin_601").get());

  // 2. Teacher creates & submits Student Rubric Evaluation sheet
  const sheetId = "eval_2026_27_6_a_hindi_fa1";
  const baseEval = {
    ownerId: SUPER_UID,
    authorizedUids: [SUPER_UID, PRINCIPAL_UID, WING_UID, TEACHER_UID],
    academicYear: "2026-27",
    wing: "MIDDLE",
    className: "6",
    section: "A",
    subject: "Hindi",
    assessmentType: "FA1",
    rubricId: "rubric_6_hindi",
    rubricTitle: "Class 6 Hindi FA1 Rubric",
    maxTotalMarks: 20,
    status: "SUBMITTED",
    teacherUid: TEACHER_UID,
    teacherName: "Sunita Sharma",
    submittedAtMillis: Date.now(),
    reviewedByUid: "",
    reviewedByName: "",
    reviewedAtMillis: 0,
    reviewRemark: "",
    evaluatedCount: 1,
    totalStudentsCount: 1,
    averagePercentage: 85.0,
    remedialCount: 0,
    level4Count: 1,
    level3Count: 0,
    level2Count: 0,
    level1Count: 0,
    studentRows: [{ studentId: "stu1", totalMarks: 17, percentage: 85.0, grade: "A+", learningLevel: 4 }],
    updatedByUid: TEACHER_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(teacherDb.collection("student_rubric_evaluations").doc(sheetId).set(baseEval));

  // Teacher CANNOT edit a SUBMITTED (locked) sheet or self-approve it!
  await assertFails(
    teacherDb.collection("student_rubric_evaluations").doc(sheetId).update({
      averagePercentage: 95.0,
      updatedAt: now,
    })
  );
  await assertFails(
    teacherDb.collection("student_rubric_evaluations").doc(sheetId).update({
      status: "APPROVED",
      reviewedByUid: TEACHER_UID,
      updatedAt: now,
    })
  );

  // Principal returns sheet -> Teacher can edit RETURNED sheet -> Principal approves sheet
  await assertSucceeds(
    principalDb.collection("student_rubric_evaluations").doc(sheetId).update({
      status: "RETURNED",
      reviewedByUid: PRINCIPAL_UID,
      reviewedByName: "Dr. Meena Verma",
      reviewedAtMillis: Date.now(),
      reviewRemark: "Verify LO-2 score",
      updatedByUid: PRINCIPAL_UID,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    teacherDb.collection("student_rubric_evaluations").doc(sheetId).update({
      status: "SUBMITTED",
      updatedByUid: TEACHER_UID,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    principalDb.collection("student_rubric_evaluations").doc(sheetId).update({
      status: "APPROVED",
      reviewedByUid: PRINCIPAL_UID,
      reviewedByName: "Dr. Meena Verma",
      reviewedAtMillis: Date.now(),
      reviewRemark: "Verified & Approved",
      updatedByUid: PRINCIPAL_UID,
      updatedAt: now,
    })
  );

  // 3. Super Admin edits MP Board grading bands; Principal cannot
  await assertFails(
    principalDb.collection("school_settings").doc(SUPER_UID).update({
      mpBoardGradingBands: [{ grade: "A+", minPercent: 85, maxPercent: 100 }],
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ownerDb.collection("school_settings").doc(SUPER_UID).update({
      mpBoardGradingBands: [{ grade: "A+", minPercent: 85, maxPercent: 100 }],
      updatedAt: now,
    })
  );

  // 4. Wing In-Charge can edit cross-wing Timetable entries by default, and Super Admin can revoke timetable.edit dynamically
  const slotPayload = {
    ownerId: SUPER_UID,
    authorizedUids: [SUPER_UID, PRINCIPAL_UID, WING_UID, TEACHER_UID],
    className: "9",
    section: "A",
    dayOfWeek: "MONDAY",
    periodNumber: 2,
    startTime: "10:45",
    endTime: "11:25",
    subjectName: "Mathematics",
    teacherUserId: "TR53149861",
    teacherAuthUid: TEACHER_UID,
    teacherName: "Sunita Sharma",
    roomNo: "9-A",
    createdByUid: WING_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(wingDb.collection("timetable_entries").doc("slot_9_a_mon_p2").set(slotPayload));

  // Super Admin revokes timetable.edit for WING_INCHARGE -> Wing In-Charge write is immediately DENIED
  await assertSucceeds(
    ownerDb.collection("school_settings").doc(SUPER_UID).update({
      rolePermissionsMatrix: {
        WING_INCHARGE: { "timetable.edit": false },
      },
      updatedAt: now,
    })
  );
  await assertFails(
    wingDb.collection("timetable_entries").doc("slot_9_a_mon_p3").set({
      ...slotPayload,
      periodNumber: 3,
    })
  );
});

test("37. 5-Wing Term-Wise Exam Scheduler, Marks Entry & Notification Dismiss/Delete Rules", async () => {
  const now = new Date(Date.now() - 2000);
  const SUPER_UID = "term_super_uid";
  const WING_UID = "term_wing_uid";
  const TEACHER_UID = "term_teacher_uid";
  const OUTSIDER_UID = "term_outsider_uid";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(SUPER_UID).set({
      ...validSchoolSettingsPayload(now),
      ownerId: SUPER_UID,
      authorizedUids: [SUPER_UID, WING_UID, TEACHER_UID],
      roleByUid: {
        [SUPER_UID]: "SUPER_ADMIN",
        [WING_UID]: "WING_INCHARGE",
        [TEACHER_UID]: "TEACHER",
      },
    });
    for (const [uid, role, email] of [
      [SUPER_UID, "SUPER_ADMIN", "jaiswaldilip8@gmail.com"],
      [WING_UID, "WING_INCHARGE", "wing@school.edu"],
      [TEACHER_UID, "TEACHER", "teacher@school.edu"],
    ]) {
      await db.collection("users").doc(uid).set({
        uid,
        ownerId: SUPER_UID,
        displayName: role,
        email,
        role,
        accountStatus: "APPROVED",
        assignedClasses: ["10"],
        assignedSections: ["A"],
        updatedByUid: SUPER_UID,
        createdAt: now,
        updatedAt: now,
      });
    }
    await db.collection("app_notifications").doc("notif_staff_broadcast").set({
      ownerId: SUPER_UID,
      type: "GENERAL_NOTICE",
      targetAudience: "APPROVED_STAFF",
      targetUid: "",
      title: "Staff Notice",
      message: "Important meeting at 1 PM",
      actorUid: SUPER_UID,
      actorName: "Deelip Jaiswal",
      readByUids: [],
      dismissedByUids: [],
      isRead: false,
      createdAtMillis: Date.now() - 5000,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("app_notifications").doc("notif_personal_teacher").set({
      ownerId: SUPER_UID,
      type: "TEACHER_APPROVED",
      targetAudience: "USER",
      targetUid: TEACHER_UID,
      title: "Account Approved",
      message: "Welcome to Sandipani Vidyalaya",
      actorUid: SUPER_UID,
      actorName: "Deelip Jaiswal",
      readByUids: [],
      dismissedByUids: [],
      isRead: false,
      createdAtMillis: Date.now() - 4000,
      createdAt: now,
      updatedAt: now,
    });
  });

  const ownerDb = testEnv.authenticatedContext(SUPER_UID, { email: "jaiswaldilip8@gmail.com", email_verified: true }).firestore();
  const wingDb = testEnv.authenticatedContext(WING_UID, { email: "wing@school.edu", email_verified: true }).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID, { email: "teacher@school.edu", email_verified: true }).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID, { email: "outsider@example.com", email_verified: true }).firestore();

  const schedPayload = {
    ownerId: SUPER_UID,
    academicSession: "2026-27",
    termType: "HALF_YEARLY",
    wing: "HIGH_SCHOOL",
    className: "10",
    section: "A",
    subjectName: "गणित",
    examDateIso: "2026-10-18",
    shift: "MORNING",
    startTime: "09:00",
    endTime: "12:00",
    maxMarks: 100,
    passingMarks: 33,
    roomNo: "Room-10A",
    invigilatorName: "Teacher One",
    invigilatorUid: TEACHER_UID,
    instructions: "Arrive 15 mins early",
    status: "SCHEDULED",
    createdByUid: WING_UID,
    createdByName: "Wing Incharge",
    updatedByUid: WING_UID,
    createdAt: now,
    updatedAt: now,
  };

  // Wing In-Charge can create schedule; Teacher & Outsider cannot
  await assertSucceeds(wingDb.collection("term_exam_schedules").doc("sched_10a_math").set(schedPayload));
  await assertFails(
    teacherDb.collection("term_exam_schedules").doc("sched_teacher_denied").set({
      ...schedPayload,
      createdByUid: TEACHER_UID,
      updatedByUid: TEACHER_UID,
    })
  );
  await assertFails(outsiderDb.collection("term_exam_schedules").doc("sched_10a_math").get());

  // Teacher can enter valid marks; invalid marks (> maxMarks) or outsider denied
  const markPayload = {
    ownerId: SUPER_UID,
    scheduleId: "sched_10a_math",
    academicSession: "2026-27",
    termType: "HALF_YEARLY",
    wing: "HIGH_SCHOOL",
    className: "10",
    section: "A",
    subjectName: "गणित",
    studentId: "stu_10a_01",
    studentName: "आरव वर्मा",
    rollNo: "1",
    obtainedMarks: 87,
    maxMarks: 100,
    passingMarks: 33,
    absent: false,
    percentage: 87,
    grade: "A+",
    passed: true,
    remarks: "Excellent",
    enteredByUid: TEACHER_UID,
    enteredByName: "Teacher",
    createdByUid: TEACHER_UID,
    updatedByUid: TEACHER_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(teacherDb.collection("term_exam_marks").doc("mark_10a_01").set(markPayload));
  await assertFails(
    teacherDb.collection("term_exam_marks").doc("mark_invalid").set({
      ...markPayload,
      obtainedMarks: 120,
    })
  );
  await assertFails(outsiderDb.collection("term_exam_marks").doc("mark_10a_01").get());

  // Teacher can dismiss broadcast notification via dismissedByUids + delete own personal notification
  await assertSucceeds(
    teacherDb.collection("app_notifications").doc("notif_staff_broadcast").update({
      readByUids: [TEACHER_UID],
      dismissedByUids: [TEACHER_UID],
      updatedAt: now,
    })
  );
  await assertSucceeds(teacherDb.collection("app_notifications").doc("notif_personal_teacher").delete());
  // Teacher cannot delete school-wide broadcast notification (only dismiss it)
  await assertFails(teacherDb.collection("app_notifications").doc("notif_staff_broadcast").delete());
  // Super Admin can delete school-wide broadcast notification
  await assertSucceeds(ownerDb.collection("app_notifications").doc("notif_staff_broadcast").delete());
});

test("38. Super Admin Role Matrix & 14-role Document RBAC Matrix + Admin Attendance Auto-Approval & Stuck Repair", async () => {
  const now = new Date(Date.now() - 2000);
  const SUPER_UID = "t38_super_admin";
  const ADMIN_UID = "t38_admin";
  const VP_UID = "t38_vice_principal";
  const TEACHER_UID = "t38_teacher";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(SUPER_UID).set({
      ...validSchoolSettingsPayload(now),
      ownerId: SUPER_UID,
      authorizedUids: [SUPER_UID, ADMIN_UID, VP_UID, TEACHER_UID],
      roleByUid: {
        [SUPER_UID]: "SUPER_ADMIN",
        [ADMIN_UID]: "ADMIN",
        [VP_UID]: "VICE_PRINCIPAL",
        [TEACHER_UID]: "TEACHER",
      },
      roleByEmail: {
        "jaiswaldilip8@gmail.com": "SUPER_ADMIN",
        "admin38@school.edu": "ADMIN",
        "vp38@school.edu": "VICE_PRINCIPAL",
        "teacher38@school.edu": "TEACHER",
      },
    });
    for (const [uid, role, email] of [
      [ADMIN_UID, "ADMIN", "admin38@school.edu"],
      [VP_UID, "VICE_PRINCIPAL", "vp38@school.edu"],
      [TEACHER_UID, "TEACHER", "teacher38@school.edu"],
    ]) {
      await db.collection("users").doc(uid).set({
        uid,
        ownerId: SUPER_UID,
        email,
        displayName: `User ${role}`,
        role,
        accountStatus: "APPROVED",
        isClassTeacher: role === "TEACHER",
        classTeacherClass: role === "TEACHER" ? "8" : "",
        classTeacherSection: role === "TEACHER" ? "A" : "",
        assignedClasses: role === "TEACHER" ? ["8"] : [],
        assignedSections: role === "TEACHER" ? ["A"] : [],
        assignedClassSections: role === "TEACHER" ? ["8_A"] : [],
        assignedBusRouteIds: [],
        assignedBusRouteNos: [],
        canMarkClassAttendance: true,
        canMarkBusAttendance: false,
        linkedStudentIds: [],
        updatedByUid: SUPER_UID,
        createdAt: now,
        updatedAt: now,
      });
    }
    // Seed a stuck Admin PENDING_APPROVAL attendance record to verify 1-click repair
    await db.collection("attendance_records").doc("t38_stuck_admin_att").set({
      ownerId: SUPER_UID,
      authorizedUids: [SUPER_UID, ADMIN_UID, VP_UID, TEACHER_UID],
      dateIso: "2026-10-10",
      className: "8",
      section: "A",
      totalStudents: 2,
      presentCount: 2,
      absentCount: 0,
      leaveCount: 0,
      entries: { s1: "PRESENT", s2: "PRESENT" },
      markedByUid: ADMIN_UID,
      markedByName: "Admin User",
      markedByRole: "ADMIN",
      markedBy: ADMIN_UID,
      role: "Teacher",
      lockStatus: "SUBMITTED",
      approvalStatus: "PENDING_APPROVAL",
      autoApproved: false,
      submittedAtMillis: Date.now() - 10000,
      syncStatus: "SYNCED",
      academicYear: "2026-27",
      createdAt: now,
      updatedAt: now,
    });
    // Seed a student document to test Vice Principal documentRbacMatrix enforcement
    await db.collection("student_documents").doc("t38_doc_1").set({
      ownerId: SUPER_UID,
      authorizedUids: [SUPER_UID, ADMIN_UID, VP_UID, TEACHER_UID],
      studentId: "stu_8a_1",
      studentName: "Aarav",
      className: "8",
      section: "A",
      docType: "MARKSHEET",
      title: "Class 8 Marksheet",
      fileUrl: "https://example.com/m.pdf",
      uploadedByUid: SUPER_UID,
      uploadedByName: "Deelip Jaiswal",
      uploadedByRole: "SUPER_ADMIN",
      createdAt: now,
      updatedAt: now,
    });
  });

  const superDb = testEnv.authenticatedContext(SUPER_UID, { email: "jaiswaldilip8@gmail.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "admin38@school.edu", email_verified: true }).firestore();
  const vpDb = testEnv.authenticatedContext(VP_UID, { email: "vp38@school.edu", email_verified: true }).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID, { email: "teacher38@school.edu", email_verified: true }).firestore();

  // 1. Super Admin atomically saves Wing In-charge Role Matrix + 14-role Document RBAC Matrix (including VICE_PRINCIPAL)
  await assertSucceeds(
    superDb.collection("school_settings").doc(SUPER_UID).update({
      rolePermissionsMatrix: {
        WING_INCHARGE: { "timetable.edit": true, "attendance.approve": false, "reports.export_pdf": false },
      },
      documentRbacMatrix: {
        SUPER_ADMIN: { view: true, upload: true, edit: true, delete: true, download: true },
        VICE_PRINCIPAL: { view: true, upload: true, edit: true, delete: false, download: true },
        WING_INCHARGE: { view: true, upload: true, edit: false, delete: false, download: true },
      },
      updatedAt: now,
    })
  );

  // Non-SuperAdmin (regular Admin) cannot modify rolePermissionsMatrix
  await assertFails(
    adminDb.collection("school_settings").doc(SUPER_UID).update({
      rolePermissionsMatrix: { TEACHER: { "attendance.approve": true } },
      updatedAt: now,
    })
  );

  // Vice Principal documentRbacMatrix enforcement: CAN view, CANNOT delete when delete=false
  await assertSucceeds(vpDb.collection("student_documents").doc("t38_doc_1").get());
  await assertFails(vpDb.collection("student_documents").doc("t38_doc_1").delete());

  // 2. Admin creating attendance directly with approvalStatus='APPROVED', autoApproved=true succeeds
  await assertSucceeds(
    adminDb.collection("attendance_records").doc("t38_admin_auto_approved").set({
      ownerId: SUPER_UID,
      authorizedUids: [SUPER_UID, ADMIN_UID, VP_UID, TEACHER_UID],
      dateIso: "2026-10-12",
      className: "8",
      section: "A",
      totalStudents: 2,
      presentCount: 2,
      absentCount: 0,
      leaveCount: 0,
      entries: { s1: "PRESENT", s2: "PRESENT" },
      markedByUid: ADMIN_UID,
      markedByName: "Admin User",
      markedByRole: "ADMIN",
      markedBy: ADMIN_UID,
      role: "Teacher",
      lockStatus: "LOCKED",
      approvalStatus: "APPROVED",
      autoApproved: true,
      approvedByUid: ADMIN_UID,
      approvedByName: "Admin User",
      approvedByRole: "ADMIN",
      approvedAtMillis: Date.now(),
      approvalRemark: "Auto-approved on submission by Admin",
      submittedAtMillis: Date.now(),
      syncStatus: "SYNCED",
      academicYear: "2026-27",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Admin repairing own previously stuck PENDING_APPROVAL record -> APPROVED succeeds
  await assertSucceeds(
    adminDb.collection("attendance_records").doc("t38_stuck_admin_att").update({
      approvalStatus: "APPROVED",
      lockStatus: "LOCKED",
      autoApproved: true,
      approvedByUid: ADMIN_UID,
      approvedByName: "Admin User",
      approvedByRole: "ADMIN",
      approvedAtMillis: Date.now(),
      approvalRemark: "Auto-approved on Admin submission (repaired)",
      updatedAt: now,
    })
  );

  // 4. Teacher attempting to spoof autoApproved=true or approvalStatus='APPROVED' on create is DENIED
  await assertFails(
    teacherDb.collection("attendance_records").doc("t38_teacher_spoof").set({
      ownerId: SUPER_UID,
      authorizedUids: [SUPER_UID, ADMIN_UID, VP_UID, TEACHER_UID],
      dateIso: "2026-10-13",
      className: "8",
      section: "A",
      totalStudents: 2,
      presentCount: 2,
      absentCount: 0,
      leaveCount: 0,
      entries: { s1: "PRESENT", s2: "PRESENT" },
      markedByUid: TEACHER_UID,
      markedByName: "Teacher User",
      markedByRole: "TEACHER",
      markedBy: TEACHER_UID,
      role: "Teacher",
      lockStatus: "LOCKED",
      approvalStatus: "APPROVED",
      autoApproved: true,
      submittedAtMillis: Date.now(),
      syncStatus: "SYNCED",
      academicYear: "2026-27",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("39. Psychometric Assessment, Career Counseling, Strictly Confidential Case Notes & PTM Tracker RBAC enforcement", async () => {
  const now = new Date(Date.now() - 2000);
  const SUPER_UID = "super_t39_owner";
  const COUNSELOR_UID = "counselor_t39";
  const TEACHER_UID = "teacher_t39";
  const STUDENT_UID = "student_t39";
  const PARENT_UID = "parent_t39";
  const LINKED_STU_ID = "stu_10a_t39";
  const OTHER_STU_ID = "stu_12a_t39";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(SUPER_UID).set({
      ...validSchoolSettingsPayload(now),
      ownerId: SUPER_UID,
      authorizedUids: [SUPER_UID, COUNSELOR_UID, TEACHER_UID, STUDENT_UID, PARENT_UID],
      roleByUid: {
        [SUPER_UID]: "SUPER_ADMIN",
        [COUNSELOR_UID]: "COUNSELOR",
        [TEACHER_UID]: "TEACHER",
        [STUDENT_UID]: "STUDENT",
        [PARENT_UID]: "PARENT",
      },
      rolePermissionsMatrix: {},
      userPermissionOverrides: {},
      createdAt: now,
      updatedAt: now,
    });
    const seedUser = async (uid, role, email, extra = {}) => {
      await db.collection("users").doc(uid).set({
        ...validUserRolePayload(uid, role, now, { ownerId: SUPER_UID, email, ...extra }),
        ownerId: SUPER_UID,
      });
    };
    await seedUser(SUPER_UID, "SUPER_ADMIN", "jaiswaldilip8@gmail.com");
    await seedUser(COUNSELOR_UID, "COUNSELOR", "counselor39@school.edu");
    await seedUser(TEACHER_UID, "TEACHER", "teacher39@school.edu", {
      isClassTeacher: true,
      classTeacherClass: "10",
      classTeacherSection: "A",
      assignedClasses: ["10"],
      assignedSections: ["A"],
      assignedClassSections: ["10_A"],
      canMarkClassAttendance: true,
    });
    await seedUser(STUDENT_UID, "STUDENT", "student39@school.edu", {
      linkedStudentIds: [LINKED_STU_ID],
    });
    await seedUser(PARENT_UID, "PARENT", "parent39@school.edu", {
      linkedStudentIds: [LINKED_STU_ID],
    });
    await db.collection("students").doc(LINKED_STU_ID).set({
      ownerId: SUPER_UID,
      authorizedUids: [SUPER_UID, COUNSELOR_UID, TEACHER_UID],
      scholarNo: "SCH-1001",
      rollNo: "12",
      name: "Aarav Sharma",
      fatherName: "Rajesh Sharma",
      motherName: "Sunita Sharma",
      className: "10",
      section: "A",
      mobileNumber: "9826012345",
      createdAt: now,
      updatedAt: now,
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const superDb = testEnv.authenticatedContext(SUPER_UID, { email: "jaiswaldilip8@gmail.com", email_verified: true }).firestore();
  const counselorDb = testEnv.authenticatedContext(COUNSELOR_UID, { email: "counselor39@school.edu", email_verified: true }).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID, { email: "teacher39@school.edu", email_verified: true }).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID, { email: "student39@school.edu", email_verified: true }).firestore();
  const parentDb = testEnv.authenticatedContext(PARENT_UID, { email: "parent39@school.edu", email_verified: true }).firestore();

  // 1. Counselor CAN read school students and create/read custom psychometric_tests
  await assertSucceeds(counselorDb.collection("students").where("ownerId", "==", SUPER_UID).get());
  const customTestPayload = {
    ownerId: SUPER_UID,
    titleHi: "कक्षा 10 करियर जांच",
    titleEn: "Class 10 Career Check",
    batteryType: "CUSTOM",
    wingTarget: "SECONDARY_9_12",
    descriptionHi: "बायलिन्गुअल कस्टम प्रश्नावली",
    descriptionEn: "Bilingual custom questionnaire",
    builtIn: false,
    active: true,
    questions: [{ id: "C1", domain: "RIASEC_I", textHi: "विज्ञान प्रयोग पसंद हैं", textEn: "I enjoy science experiments" }],
    createdByUid: COUNSELOR_UID,
    createdByName: "Dr. Meera Counselor",
    updatedByUid: COUNSELOR_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(counselorDb.collection("psychometric_tests").doc("t39_custom_1").set(customTestPayload));
  await assertFails(unauthDb.collection("psychometric_tests").doc("t39_custom_1").get());
  await assertFails(studentDb.collection("psychometric_tests").doc("t39_custom_2").set({ ...customTestPayload, createdByUid: STUDENT_UID, updatedByUid: STUDENT_UID }));

  // 2. Psychometric results: Student CAN self-attempt for own linked studentId, DENIED for other students or COUNSELOR_ASSISTED
  const makeResultPayload = (uid, studentId, attemptMode) => ({
    ownerId: SUPER_UID,
    studentId,
    studentName: "Aarav Sharma",
    scholarNo: "SCH-1001",
    className: "10",
    section: "A",
    wing: "HIGH_SCHOOL",
    testId: "builtin_complete_30q",
    testTitleHi: "संपूर्ण 30-प्रश्न परीक्षण",
    testTitleEn: "Complete 30Q Assessment",
    batteryType: "COMPLETE_30Q",
    attemptMode,
    languageUsed: "BILINGUAL",
    attemptStatus: "COMPLETED",
    attemptDateIso: "2026-12-14",
    answeredCount: 30,
    totalQuestions: 30,
    answersMap: { Q1: 5, Q2: 5 },
    riasecScores: { R: 80, I: 95, A: 60, S: 70, E: 55, C: 65 },
    top3RiasecCode: "IRS",
    recommendedStreams: ["विज्ञान — गणित (Science PCM)"],
    recommendedSubjects: ["Physics", "Chemistry", "Mathematics"],
    recommendedActivities: ["Science Club"],
    multipleIntelligences: { LOGICAL_MATH: 90 },
    topIntelligences: ["Logical-Mathematical"],
    oceanScores: { O: 85, C: 82, E: 70, A: 80, N: 30 },
    eqScore: 84,
    selfEsteemScore: 80,
    peerHarmonyScore: 86,
    homeAdjustmentScore: 85,
    schoolAdjustmentScore: 84,
    emotionalAdjustmentScore: 82,
    varkScores: { V: 80, A: 65, R: 75, K: 85 },
    dominantVark: "K",
    academicMotivationScore: 88,
    examAnxietyRisk: false,
    peerConflictRisk: false,
    isolationRisk: false,
    subjectDisinterestRisk: false,
    digitalDistractionRisk: false,
    earlyWarningFlags: [],
    remedialRecommended: false,
    executiveSummaryHi: "उत्कृष्ट वैज्ञानिक अभिरुचि",
    executiveSummaryEn: "Strong scientific aptitude",
    studyActionPlanHi: "प्रयोगात्मक अभ्यास",
    studyActionPlanEn: "Hands-on lab practice",
    careerRoadmapHi: "PCM + JEE/Engineering",
    careerRoadmapEn: "PCM + Engineering",
    conductedByUid: uid,
    conductedByName: "Tester",
    createdByUid: uid,
    updatedByUid: uid,
    createdAt: now,
    updatedAt: now,
  });

  await assertSucceeds(studentDb.collection("student_psychometric_results").doc("t39_res_self").set(makeResultPayload(STUDENT_UID, LINKED_STU_ID, "STUDENT_SELF")));
  await assertFails(studentDb.collection("student_psychometric_results").doc("t39_res_other").set(makeResultPayload(STUDENT_UID, OTHER_STU_ID, "STUDENT_SELF")));
  await assertFails(studentDb.collection("student_psychometric_results").doc("t39_res_spoof_mode").set(makeResultPayload(STUDENT_UID, LINKED_STU_ID, "COUNSELOR_ASSISTED")));
  await assertSucceeds(counselorDb.collection("student_psychometric_results").doc("t39_res_cns").set(makeResultPayload(COUNSELOR_UID, OTHER_STU_ID, "COUNSELOR_ASSISTED")));

  // Linked Student & Parent CAN read own result, DENIED reading another student's result
  await assertSucceeds(studentDb.collection("student_psychometric_results").doc("t39_res_self").get());
  await assertSucceeds(parentDb.collection("student_psychometric_results").doc("t39_res_self").get());
  await assertFails(studentDb.collection("student_psychometric_results").doc("t39_res_cns").get());
  await assertFails(parentDb.collection("student_psychometric_results").doc("t39_res_cns").get());
  await assertSucceeds(teacherDb.collection("student_psychometric_results").doc("t39_res_cns").get());
  await assertFails(unauthDb.collection("student_psychometric_results").doc("t39_res_self").get());

  // 3. STRICT PRIVACY on counseling_case_notes: ONLY Counselor, Principal, Admin, Super Admin!
  const privateNotePayload = {
    ownerId: SUPER_UID,
    studentId: LINKED_STU_ID,
    studentName: "Aarav Sharma",
    scholarNo: "SCH-1001",
    className: "10",
    section: "A",
    sessionDateIso: "2026-12-14",
    category: "EXAM_ANXIETY",
    confidentialityLevel: "STRICTLY_CONFIDENTIAL",
    summaryNotes: "Confidential session regarding pre-board exam anxiety and breathing techniques.",
    peerInvolvedNames: "",
    triggerIdentified: "Math mock test stress",
    interventionPlan: "Weekly 15-min check-in and Pomodoro schedule",
    remedialLinked: true,
    followUpDateIso: "2026-12-21",
    followUpStatus: "OPEN",
    counselorUid: COUNSELOR_UID,
    counselorName: "Dr. Meera Counselor",
    createdByUid: COUNSELOR_UID,
    updatedByUid: COUNSELOR_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(counselorDb.collection("counseling_case_notes").doc("t39_case_1").set(privateNotePayload));
  await assertSucceeds(counselorDb.collection("counseling_case_notes").where("ownerId", "==", SUPER_UID).get());
  await assertSucceeds(superDb.collection("counseling_case_notes").doc("t39_case_1").get());
  await assertSucceeds(superDb.collection("counseling_case_notes").where("ownerId", "==", SUPER_UID).get());

  // Teacher, Student, Parent, and Unauthenticated are ALL strictly DENIED read, list, create, update, delete!
  await assertFails(teacherDb.collection("counseling_case_notes").doc("t39_case_1").get());
  await assertFails(teacherDb.collection("counseling_case_notes").where("ownerId", "==", SUPER_UID).get());
  await assertFails(teacherDb.collection("counseling_case_notes").doc("t39_case_teacher").set({ ...privateNotePayload, createdByUid: TEACHER_UID, updatedByUid: TEACHER_UID }));
  await assertFails(studentDb.collection("counseling_case_notes").doc("t39_case_1").get());
  await assertFails(parentDb.collection("counseling_case_notes").doc("t39_case_1").get());
  await assertFails(unauthDb.collection("counseling_case_notes").doc("t39_case_1").get());
  await assertFails(teacherDb.collection("counseling_case_notes").doc("t39_case_1").delete());

  // 4. PTM Counseling Tracker: Counselor & Teacher CAN create/read; Student/Parent/Unauth DENIED
  const ptmPayload = {
    ownerId: SUPER_UID,
    ptmDateIso: "2026-12-14",
    academicSession: "2026-27",
    wing: "HIGH_SCHOOL",
    className: "10",
    section: "A",
    studentId: LINKED_STU_ID,
    studentName: "Aarav Sharma",
    scholarNo: "SCH-1001",
    parentMobile: "9826012345",
    attendedBy: "FATHER",
    guardianName: "Rajesh Sharma",
    academicPercentSnapshot: 78.5,
    attendancePercentSnapshot: 89.0,
    linkedPsychometricResultId: "t39_res_self",
    recommendedStreamSnapshot: "Science PCM",
    dominantVarkSnapshot: "K",
    peerAdjustmentSummary: "Positive peer harmony",
    parentFeedback: "Father agreed with PCM stream and daily 2-hour math practice.",
    streamConsentStatus: "AGREED",
    preferredStreamByParent: "Science PCM",
    jointActionPlanItems: ["Daily 2-hr structured study", "Limit screen time"],
    customActionPlan: "Weekly parent check-in",
    parentAcknowledged: true,
    followUpDateIso: "2027-01-10",
    followUpCompleted: false,
    conductedByUid: TEACHER_UID,
    conductedByName: "Class Teacher 10A",
    createdByUid: TEACHER_UID,
    updatedByUid: TEACHER_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(teacherDb.collection("ptm_counseling_records").doc("t39_ptm_1").set(ptmPayload));
  await assertSucceeds(counselorDb.collection("ptm_counseling_records").where("ownerId", "==", SUPER_UID).get());
  await assertFails(studentDb.collection("ptm_counseling_records").doc("t39_ptm_1").get());
  await assertFails(parentDb.collection("ptm_counseling_records").doc("t39_ptm_1").get());
  await assertFails(unauthDb.collection("ptm_counseling_records").doc("t39_ptm_1").get());
  await assertFails(teacherDb.collection("ptm_counseling_records").doc("t39_ptm_1").delete());
  await assertSucceeds(counselorDb.collection("ptm_counseling_records").doc("t39_ptm_1").delete());
});

test("T40: Student isMinority and minorityCommunity fields persist on create and update with strict type validation", async () => {
  const now = new Date();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(OWNER_UID).set(validSchoolSettingsPayload(now));
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  const validStudentWithMinority = {
    ownerId: OWNER_UID,
    authorizedUids: [OWNER_UID, TEACHER1_UID],
    name: "Ayaan Khan",
    className: "10",
    section: "A",
    rollNo: "14",
    category: "OBC",
    isMinority: true,
    minorityCommunity: "MUSLIM",
    gender: "MALE",
    fatherName: "Mohammad Irfan Khan",
    motherName: "Shabana Khan",
    transportMode: "SELF",
    udiseStatus: "COMPLETED",
    eduPortalStatus: "MAPPED",
    photoBase64: "",
    parentsPhotoBase64: "",
    documentCount: 0,
    updatedByUid: OWNER_UID,
    updatedByName: "Principal",
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(principalDb.collection("students").doc("t40_stu_1").set(validStudentWithMinority));
  await assertSucceeds(
    principalDb.collection("students").doc("t40_stu_1").update({
      isMinority: true,
      minorityCommunity: "JAIN",
      updatedByUid: OWNER_UID,
      updatedByName: "Principal",
      updatedAt: now,
    })
  );
  await assertFails(
    principalDb.collection("students").doc("t40_stu_invalid_bool").set({
      ...validStudentWithMinority,
      isMinority: "Yes",
    })
  );
  await assertFails(
    principalDb.collection("students").doc("t40_stu_invalid_comm").set({
      ...validStudentWithMinority,
      minorityCommunity: "X".repeat(45),
    })
  );
  await assertFails(
    outsiderDb.collection("students").doc("t40_stu_1").update({
      isMinority: false,
      minorityCommunity: "",
    })
  );
});

test("T41: Vice Principal appointment is strictly Super-Admin-only and Student busStopName persists with length validation", async () => {
  const now = new Date();
  const SUPER_UID = OWNER_UID;
  const APPOINTED_PRINCIPAL_UID = "t41_principal_uid";
  const APPOINTED_VP_UID = "t41_vp_uid";
  const ORDINARY_ADMIN_UID = ADMIN_UID;

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(SUPER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: [SUPER_UID, APPOINTED_PRINCIPAL_UID, APPOINTED_VP_UID, ORDINARY_ADMIN_UID],
      roleByUid: {
        [SUPER_UID]: "SUPER_ADMIN",
        [APPOINTED_PRINCIPAL_UID]: "PRINCIPAL",
        [APPOINTED_VP_UID]: "VICE_PRINCIPAL",
        [ORDINARY_ADMIN_UID]: "ADMIN",
      },
      vicePrincipalAppointments: [],
    });
    await db.collection("users").doc(SUPER_UID).set(
      validUserRolePayload(SUPER_UID, "SUPER_ADMIN", now, {
        email: "jaiswaldilip8@gmail.com",
        displayName: "Deelip Jaiswal",
        updatedByUid: SUPER_UID,
      })
    );
    await db.collection("users").doc(APPOINTED_PRINCIPAL_UID).set(
      validUserRolePayload(APPOINTED_PRINCIPAL_UID, "PRINCIPAL", now, {
        email: "principal41@school.edu",
        displayName: "Principal User",
        updatedByUid: SUPER_UID,
      })
    );
    await db.collection("users").doc(APPOINTED_VP_UID).set(
      validUserRolePayload(APPOINTED_VP_UID, "VICE_PRINCIPAL", now, {
        email: "vp41@school.edu",
        displayName: "Vice Principal User",
        updatedByUid: SUPER_UID,
      })
    );
    await db.collection("users").doc(ORDINARY_ADMIN_UID).set(
      validUserRolePayload(ORDINARY_ADMIN_UID, "ADMIN", now, {
        email: "admin41@school.edu",
        displayName: "Admin User",
        updatedByUid: SUPER_UID,
      })
    );
  });

  const ownerDb = testEnv.authenticatedContext(SUPER_UID, {
    email: "jaiswaldilip8@gmail.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ORDINARY_ADMIN_UID, {
    email: "admin41@school.edu",
    email_verified: true,
  }).firestore();
  const principalDb = testEnv.authenticatedContext(APPOINTED_PRINCIPAL_UID, {
    email: "principal41@school.edu",
    email_verified: true,
  }).firestore();

  // 1. Ordinary Admin & Principal CANNOT modify vicePrincipalAppointments in school_settings
  await assertFails(
    adminDb.collection("school_settings").doc(SUPER_UID).update({
      vicePrincipalAppointments: [{ id: "vp_bad", userUid: TEACHER1_UID, status: "ACTIVE" }],
      updatedAt: now,
    })
  );
  await assertFails(
    principalDb.collection("school_settings").doc(SUPER_UID).update({
      vicePrincipalAppointments: [{ id: "vp_bad2", userUid: TEACHER1_UID, status: "ACTIVE" }],
      updatedAt: now,
    })
  );

  // 2. Ordinary Admin & Principal CANNOT create or demote a VICE_PRINCIPAL user
  await assertFails(
    adminDb.collection("users").doc("t41_vp_attempt_admin").set(
      validUserRolePayload("t41_vp_attempt_admin", "VICE_PRINCIPAL", now, {
        updatedByUid: ORDINARY_ADMIN_UID,
      })
    )
  );
  await assertFails(
    principalDb.collection("users").doc("t41_vp_attempt_principal").set(
      validUserRolePayload("t41_vp_attempt_principal", "VICE_PRINCIPAL", now, {
        updatedByUid: APPOINTED_PRINCIPAL_UID,
      })
    )
  );
  await assertFails(
    adminDb.collection("users").doc(APPOINTED_VP_UID).update({
      role: "TEACHER",
      updatedByUid: ORDINARY_ADMIN_UID,
      updatedAt: now,
    })
  );
  await assertFails(
    principalDb.collection("users").doc(APPOINTED_VP_UID).update({
      role: "TEACHER",
      updatedByUid: APPOINTED_PRINCIPAL_UID,
      updatedAt: now,
    })
  );

  // 3. Verified Owner Super Admin CAN appoint Vice Principal and update vicePrincipalAppointments
  await assertSucceeds(
    ownerDb.collection("school_settings").doc(SUPER_UID).update({
      vicePrincipalAppointments: [
        {
          id: "vp_1",
          userUid: APPOINTED_VP_UID,
          userName: "Vice Principal User",
          wingScope: "HIGH_SCHOOL",
          status: "ACTIVE",
        },
      ],
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ownerDb.collection("users").doc("t41_vp_by_owner").set(
      validUserRolePayload("t41_vp_by_owner", "VICE_PRINCIPAL", now, {
        updatedByUid: SUPER_UID,
      })
    )
  );

  // 4. Student busStopName persists on create/update and enforces max 120 chars
  const validBusStudent = {
    ownerId: SUPER_UID,
    authorizedUids: [SUPER_UID, APPOINTED_PRINCIPAL_UID],
    name: "Kabir Verma",
    className: "8",
    section: "A",
    rollNo: "12",
    category: "OBC",
    isMinority: false,
    minorityCommunity: "",
    gender: "MALE",
    fatherName: "Suresh Verma",
    motherName: "Rekha Verma",
    transportMode: "SCHOOL_BUS",
    busRouteNo: "Route-01",
    busStopName: "Tanki Chauraha",
    udiseStatus: "COMPLETED",
    eduPortalStatus: "MAPPED",
    photoBase64: "",
    parentsPhotoBase64: "",
    documentCount: 0,
    updatedByUid: SUPER_UID,
    updatedByName: "Deelip Jaiswal",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(ownerDb.collection("students").doc("t41_stu_bus").set(validBusStudent));
  await assertSucceeds(
    ownerDb.collection("students").doc("t41_stu_bus").update({
      busStopName: "AB Road Bus Stand",
      updatedByUid: SUPER_UID,
      updatedByName: "Deelip Jaiswal",
      updatedAt: now,
    })
  );
  await assertFails(
    ownerDb.collection("students").doc("t41_stu_bus_too_long").set({
      ...validBusStudent,
      busStopName: "S".repeat(125),
    })
  );
});

test("T42: Super Admin can save/update/delete all psychometric & counseling collections and CLASS_TEACHER respects RBAC boundaries", async () => {
  const now = new Date(Date.now() - 3000);
  const SUPER_UID = OWNER_UID;
  const CT_UID = "t42_class_teacher_uid";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(SUPER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: [SUPER_UID, CT_UID],
      roleByUid: {
        [SUPER_UID]: "SUPER_ADMIN",
        [CT_UID]: "CLASS_TEACHER",
      },
    });
    await db.collection("users").doc(SUPER_UID).set({
      ...validUserRolePayload(SUPER_UID, "SUPER_ADMIN", now, {
        email: "jaiswaldilip8@gmail.com",
        displayName: "Deelip Jaiswal",
        updatedByUid: SUPER_UID,
      }),
      isOwner: true,
      isSuperAdmin: true,
    });
    await db.collection("users").doc(CT_UID).set(
      validUserRolePayload(CT_UID, "CLASS_TEACHER", now, {
        email: "classteacher42@school.edu",
        displayName: "Suman Verma",
        isClassTeacher: true,
        classTeacherClass: "8",
        classTeacherSection: "A",
        assignedClasses: ["8"],
        assignedSections: ["A"],
        assignedClassSections: ["8_A"],
        canMarkClassAttendance: true,
        updatedByUid: SUPER_UID,
      })
    );
  });

  // Mixed-case email verifies case-insensitive bootstrap Super Admin matching
  const ownerDb = testEnv.authenticatedContext(SUPER_UID, {
    email: "JaiswalDilip8@gmail.com",
    email_verified: true,
  }).firestore();
  const ctDb = testEnv.authenticatedContext(CT_UID, {
    email: "classteacher42@school.edu",
    email_verified: true,
  }).firestore();

  // 1. Super Admin creates custom psychometric test, updates it preserving createdAt, then deletes it
  const testDocRef = ownerDb.collection("psychometric_tests").doc("t42_custom_test");
  await assertSucceeds(
    testDocRef.set({
      ownerId: SUPER_UID,
      titleHi: "करियर अभिरुचि परीक्षण",
      titleEn: "Career Interest Inventory",
      batteryType: "CAREER_RIASEC",
      wingTarget: "SECONDARY_9_12",
      descriptionHi: "कक्षा 9-12 हेतु",
      descriptionEn: "For Classes 9-12",
      builtIn: false,
      active: true,
      questions: [{ id: "Q1", questionNo: 1, textHi: "प्रश्न 1", textEn: "Question 1" }],
      createdByUid: SUPER_UID,
      updatedByUid: SUPER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    testDocRef.update({
      titleEn: "Career Interest Inventory v2",
      updatedByUid: SUPER_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(testDocRef.delete());

  // 2. Super Admin saves DRAFT psychometric result, then promotes DRAFT -> COMPLETED
  const resDocRef = ownerDb.collection("student_psychometric_results").doc("t42_stu_res");
  await assertSucceeds(
    resDocRef.set({
      ownerId: SUPER_UID,
      studentId: "stu_t42_1",
      studentName: "Aarav Sharma",
      className: "10",
      section: "A",
      attemptMode: "COUNSELOR_ASSISTED",
      attemptStatus: "IN_PROGRESS",
      answeredCount: 5,
      totalQuestions: 30,
      createdByUid: SUPER_UID,
      updatedByUid: SUPER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    resDocRef.update({
      attemptStatus: "COMPLETED",
      answeredCount: 30,
      top3RiasecCode: "IAS",
      updatedByUid: SUPER_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 3. Super Admin reads, creates, updates, and deletes confidential counseling_case_notes
  const noteDocRef = ownerDb.collection("counseling_case_notes").doc("t42_case_1");
  await assertSucceeds(
    noteDocRef.set({
      ownerId: SUPER_UID,
      studentId: "stu_t42_1",
      studentName: "Aarav Sharma",
      summaryNotes: "Initial counseling discussion completed with positive response.",
      followUpStatus: "OPEN",
      createdByUid: SUPER_UID,
      updatedByUid: SUPER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(noteDocRef.get());
  await assertSucceeds(
    noteDocRef.update({
      followUpStatus: "RESOLVED",
      updatedByUid: SUPER_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 4. Super Admin creates & updates PTM counseling record
  const ptmDocRef = ownerDb.collection("ptm_counseling_records").doc("t42_ptm_1");
  await assertSucceeds(
    ptmDocRef.set({
      ownerId: SUPER_UID,
      studentId: "stu_t42_1",
      studentName: "Aarav Sharma",
      attendedBy: "FATHER",
      streamConsentStatus: "AGREED",
      createdByUid: SUPER_UID,
      updatedByUid: SUPER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 5. CLASS_TEACHER can conduct psychometric test & save PTM record, CANNOT read/write private counseling notes
  await assertSucceeds(
    ctDb.collection("student_psychometric_results").doc("t42_ct_res").set({
      ownerId: SUPER_UID,
      studentId: "stu_8a_1",
      studentName: "Riya Verma",
      className: "8",
      section: "A",
      attemptMode: "COUNSELOR_ASSISTED",
      attemptStatus: "COMPLETED",
      answeredCount: 30,
      totalQuestions: 30,
      createdByUid: CT_UID,
      updatedByUid: CT_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ctDb.collection("ptm_counseling_records").doc("t42_ct_ptm").set({
      ownerId: SUPER_UID,
      studentId: "stu_8a_1",
      studentName: "Riya Verma",
      attendedBy: "MOTHER",
      streamConsentStatus: "NOT_APPLICABLE",
      createdByUid: CT_UID,
      updatedByUid: CT_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(ctDb.collection("counseling_case_notes").doc("t42_case_1").get());
  await assertFails(
    ctDb.collection("counseling_case_notes").doc("t42_ct_note_bad").set({
      ownerId: SUPER_UID,
      studentId: "stu_8a_1",
      summaryNotes: "Unauthorized note attempt by class teacher",
      followUpStatus: "OPEN",
      createdByUid: CT_UID,
      updatedByUid: CT_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cleanup delete check for Super Admin
  await assertSucceeds(noteDocRef.delete());
});

test("T43: Existing legacy students, teachers/staff, and bus/transport records remain accessible without permission errors", async () => {
  const now = new Date(Date.now() - 5000);
  const SCHOOL_OWNER_UID = "legacy_school_owner";
  const SUPER_UID = "legacy_super_admin_uid";
  const VP_UID = "legacy_vp_uid";
  const CT_UID = "legacy_class_teacher_uid";
  const BUS_UID = "legacy_bus_incharge_uid";
  const OUTSIDER_UID = "legacy_outsider_uid";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(SCHOOL_OWNER_UID).set({
      ...validSchoolSettingsPayload(now),
      ownerId: SCHOOL_OWNER_UID,
      authorizedUids: [SCHOOL_OWNER_UID, SUPER_UID, VP_UID, CT_UID, BUS_UID],
      authorizedEmails: [
        "jaiswaldilip8@gmail.com",
        "vp@school.in",
        "ct10a@school.in",
        "bus@school.in",
      ],
      roleByUid: {
        [SCHOOL_OWNER_UID]: "PRINCIPAL",
        [SUPER_UID]: "SUPER_ADMIN",
        [VP_UID]: "VICE_PRINCIPAL",
        [CT_UID]: "CLASS_TEACHER",
        [BUS_UID]: "BUS_INCHARGE",
      },
      teacherCanAddStudent: true,
      teacherCanEditBasicInfo: true,
    });
    await db.collection("users").doc(CT_UID).set({
      uid: CT_UID,
      ownerId: SCHOOL_OWNER_UID,
      displayName: "Legacy Class Teacher",
      email: "ct10a@school.in",
      role: "CLASS_TEACHER",
      accountStatus: "APPROVED",
      isClassTeacher: true,
      classTeacherClass: "10",
      classTeacherSection: "A",
      assignedClasses: ["10"],
      assignedSections: ["A"],
      assignedClassSections: ["10_A"],
      assignedBusRouteIds: [],
      assignedBusRouteNos: [],
      canMarkClassAttendance: true,
      canMarkBusAttendance: true,
      updatedByUid: SCHOOL_OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("staff_profiles").doc(CT_UID).set({
      userId: CT_UID,
      ownerId: SCHOOL_OWNER_UID,
      displayName: "Legacy Class Teacher",
      email: "ct10a@school.in",
      role: "CLASS_TEACHER",
      accountStatus: "APPROVED",
      assignedClass: "10",
      assignedSection: "A",
      classTeacherClass: "10",
      classTeacherSection: "A",
      canMarkAttendance: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("staff_profiles").doc(BUS_UID).set({
      userId: BUS_UID,
      ownerId: SCHOOL_OWNER_UID,
      displayName: "Legacy Bus Incharge",
      email: "bus@school.in",
      role: "BUS_INCHARGE",
      accountStatus: "APPROVED",
      assignedBusRoutes: ["legacy_route_1", "R-01"],
      canMarkAttendance: true,
      createdAt: now,
      updatedAt: now,
    });
    // Legacy student doc missing newer optional fields (transportMode, udiseStatus, eduPortalStatus, photoBase64, parentsPhotoBase64, documentCount)
    await db.collection("students").doc("legacy_stu_10a").set({
      ownerId: SCHOOL_OWNER_UID,
      authorizedUids: [SCHOOL_OWNER_UID],
      name: "Mohit Parmar",
      gender: "MALE",
      category: "OBC",
      className: "10",
      section: "A",
      busRouteNo: "R-01",
      updatedByUid: SCHOOL_OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
    // Legacy staff_records (one with lowercase email, one without email field)
    await db.collection("staff_records").doc("legacy_staff_1").set({
      ownerId: SCHOOL_OWNER_UID,
      employeeCode: "EMP-101",
      fullName: "Legacy Class Teacher",
      role: "CLASS_TEACHER",
      status: "ACTIVE",
      email: "ct10a@school.in",
      updatedByUid: SCHOOL_OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("staff_records").doc("legacy_staff_2").set({
      ownerId: SCHOOL_OWNER_UID,
      employeeCode: "EMP-102",
      fullName: "Driver Without Email",
      role: "DRIVER",
      status: "ACTIVE",
      updatedByUid: SCHOOL_OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
    // Legacy bus_routes doc missing optional crew UIDs and authorizedUids
    await db.collection("bus_routes").doc("legacy_route_1").set({
      ownerId: SCHOOL_OWNER_UID,
      routeNo: "R-01",
      routeName: "Shajapur Main Route",
      busNumber: "MP-42-P-1001",
      active: true,
      createdAt: now,
      updatedAt: now,
    });
    // Legacy transport_attendance doc missing authorizedUids
    await db.collection("transport_attendance").doc("legacy_ta_1").set({
      ownerId: SCHOOL_OWNER_UID,
      dateIso: "2026-12-14",
      routeId: "legacy_route_1",
      routeNo: "R-01",
      busNumber: "MP-42-P-1001",
      tripType: "MORNING_PICKUP",
      totalStudents: 20,
      boardedCount: 18,
      arrivedDroppedCount: 0,
      absentCount: 2,
      entries: {},
      entryTimestamps: {},
      markedByUid: SCHOOL_OWNER_UID,
      markedByName: "Principal",
      markedByRole: "PRINCIPAL",
      createdAt: now,
      updatedAt: now,
    });
    // Legacy bus_live_locations doc missing authorizedUids
    await db.collection("bus_live_locations").doc("legacy_route_1").set({
      ownerId: SCHOOL_OWNER_UID,
      routeId: "legacy_route_1",
      routeNo: "R-01",
      busNumber: "MP-42-P-1001",
      driverName: "Ramesh",
      latitude: 23.427,
      longitude: 76.273,
      speedKmh: 35,
      bearing: 90,
      accuracyMeters: 10,
      statusNote: "On route",
      updatedByUid: SCHOOL_OWNER_UID,
      updatedByName: "Principal",
      updatedByRole: "PRINCIPAL",
      capturedAtMillis: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    });
    // Legacy teacher_registrations doc
    await db.collection("teacher_registrations").doc("legacy_reg_uid").set({
      uid: "legacy_reg_uid",
      ownerId: SCHOOL_OWNER_UID,
      fullName: "Pending Teacher",
      email: "pending@school.in",
      requestedRole: "TEACHER",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    });
  });

  const superDb = testEnv.authenticatedContext(SUPER_UID, { email: "jaiswaldilip8@gmail.com", email_verified: true }).firestore();
  const vpDb = testEnv.authenticatedContext(VP_UID, { email: "vp@school.in", email_verified: true }).firestore();
  const ctDb = testEnv.authenticatedContext(CT_UID, { email: "ct10a@school.in", email_verified: true }).firestore();
  const busDb = testEnv.authenticatedContext(BUS_UID, { email: "bus@school.in", email_verified: true }).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID, { email: "outsider@example.com", email_verified: true }).firestore();

  // 1. Students: Super Admin, VP, and assigned CLASS_TEACHER can list, get, and update legacy student docs; outsider denied
  await assertSucceeds(superDb.collection("students").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertSucceeds(vpDb.collection("students").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertSucceeds(
    ctDb.collection("students")
      .where("ownerId", "==", SCHOOL_OWNER_UID)
      .where("className", "==", "10")
      .where("section", "==", "A")
      .get()
  );
  await assertSucceeds(
    superDb.collection("students").doc("legacy_stu_10a").update({
      busStopName: "AB Road Square",
      updatedByUid: SUPER_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    ctDb.collection("students").doc("legacy_stu_10a").update({
      mobileNumber: "9876543210",
      updatedByUid: CT_UID,
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertFails(outsiderDb.collection("students").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertFails(outsiderDb.collection("students").doc("legacy_stu_10a").get());

  // 2. Teachers & Staff: staff_records, staff_profiles, users, teacher_registrations accessible cleanly
  await assertSucceeds(superDb.collection("staff_records").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertSucceeds(vpDb.collection("staff_records").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertSucceeds(ctDb.collection("staff_records").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertSucceeds(ctDb.collection("staff_records").where("email", "==", "ct10a@school.in").limit(1).get());
  await assertSucceeds(superDb.collection("staff_profiles").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertSucceeds(superDb.collection("users").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertSucceeds(superDb.collection("teacher_registrations").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertFails(outsiderDb.collection("staff_records").where("ownerId", "==", SCHOOL_OWNER_UID).get());

  // 3. Bus & Transport: bus_routes, transport_attendance, bus_live_locations, bus_gps_devices accessible cleanly
  await assertSucceeds(superDb.collection("bus_routes").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertSucceeds(vpDb.collection("bus_routes").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertSucceeds(ctDb.collection("bus_routes").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertSucceeds(busDb.collection("bus_routes").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertSucceeds(superDb.collection("transport_attendance").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertSucceeds(vpDb.collection("transport_attendance").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertSucceeds(
    busDb.collection("transport_attendance")
      .where("ownerId", "==", SCHOOL_OWNER_UID)
      .where("routeId", "==", "legacy_route_1")
      .get()
  );
  await assertFails(
    busDb.collection("transport_attendance")
      .where("ownerId", "==", SCHOOL_OWNER_UID)
      .where("routeId", "==", "unassigned_route_99")
      .get()
  );
  await assertSucceeds(superDb.collection("bus_live_locations").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertSucceeds(busDb.collection("bus_live_locations").doc("legacy_route_1").get());
  await assertSucceeds(busDb.collection("bus_gps_devices").doc("nonexistent_route_doc").get());
  await assertFails(outsiderDb.collection("bus_routes").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertFails(outsiderDb.collection("transport_attendance").where("ownerId", "==", SCHOOL_OWNER_UID).get());
  await assertFails(outsiderDb.collection("bus_live_locations").where("ownerId", "==", SCHOOL_OWNER_UID).get());
});

test("T44: Per-user permission overrides, immutable audit logs, Super Admin protection, ALL_CLASSES_SUBJECTS, and DENY enforcement", async () => {
  const now = new Date(Date.now() - 4000);
  const SCHOOL_OWNER_UID = OWNER_UID;
  const SUPER_UID = "t44_super_uid";
  const TEACHER_A = "t44_teacher_a";
  const TEACHER_B = "t44_teacher_b";
  const DELEGATE_UID = "t44_delegate_uid";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(SCHOOL_OWNER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: [SCHOOL_OWNER_UID, SUPER_UID, TEACHER_A, TEACHER_B, DELEGATE_UID],
      authorizedEmails: [
        "principal@school.in",
        "jaiswaldilip8@gmail.com",
        "ta44@school.in",
        "tb44@school.in",
        "del44@school.in",
      ],
      roleByUid: {
        [SCHOOL_OWNER_UID]: "PRINCIPAL",
        [SUPER_UID]: "SUPER_ADMIN",
        [TEACHER_A]: "TEACHER",
        [TEACHER_B]: "TEACHER",
        [DELEGATE_UID]: "VICE_PRINCIPAL",
      },
    });
    await db.collection("users").doc(TEACHER_A).set(
      validUserRolePayload(TEACHER_A, "TEACHER", now, {
        email: "ta44@school.in",
        displayName: "Teacher Alpha",
        assignedClasses: ["7"],
        assignedSections: ["A"],
        assignedClassSections: ["7_A"],
        updatedByUid: SCHOOL_OWNER_UID,
      })
    );
    await db.collection("users").doc(TEACHER_B).set(
      validUserRolePayload(TEACHER_B, "TEACHER", now, {
        email: "tb44@school.in",
        displayName: "Teacher Beta",
        assignedClasses: ["7"],
        assignedSections: ["B"],
        assignedClassSections: ["7_B"],
        updatedByUid: SCHOOL_OWNER_UID,
      })
    );
    await db.collection("users").doc(DELEGATE_UID).set(
      validUserRolePayload(DELEGATE_UID, "VICE_PRINCIPAL", now, {
        email: "del44@school.in",
        displayName: "Delegated VP",
        updatedByUid: SCHOOL_OWNER_UID,
      })
    );
    await db.collection("students").doc("t44_stu_10c").set({
      ownerId: SCHOOL_OWNER_UID,
      authorizedUids: [SCHOOL_OWNER_UID],
      name: "Rohan 10C",
      gender: "MALE",
      category: "GEN",
      className: "10",
      section: "C",
      updatedByUid: SCHOOL_OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("user_permissions").doc(DELEGATE_UID).set({
      ownerId: SCHOOL_OWNER_UID,
      userId: DELEGATE_UID,
      userEmail: "del44@school.in",
      userName: "Delegated VP",
      userRole: "VICE_PRINCIPAL",
      userDesignation: "Vice Principal",
      staffUniqueId: "VP-44",
      modules: { user_permissions: { view: "ALLOW", manage: "ALLOW" } },
      dataScope: "INHERIT",
      note: "Delegated permission manager",
      expiresAtMillis: 0,
      updatedByUid: SCHOOL_OWNER_UID,
      updatedByName: "Principal",
      updatedByRole: "PRINCIPAL",
      createdAt: now,
      updatedAt: now,
    });
  });

  const principalDb = testEnv.authenticatedContext(SCHOOL_OWNER_UID, { email: "principal@school.in", email_verified: true }).firestore();
  const teacherADb = testEnv.authenticatedContext(TEACHER_A, { email: "ta44@school.in", email_verified: true }).firestore();
  const delegateDb = testEnv.authenticatedContext(DELEGATE_UID, { email: "del44@school.in", email_verified: true }).firestore();

  // Teacher Alpha initially CANNOT read Class 10-C student
  await assertFails(
    teacherADb.collection("students")
      .where("ownerId", "==", SCHOOL_OWNER_UID)
      .where("className", "==", "10")
      .where("section", "==", "C")
      .get()
  );

  // Non-admin Teacher Alpha CANNOT write /user_permissions or /permission_audit_logs
  await assertFails(
    teacherADb.collection("user_permissions").doc(TEACHER_A).set({
      ownerId: SCHOOL_OWNER_UID,
      userId: TEACHER_A,
      userEmail: "ta44@school.in",
      userName: "Teacher Alpha",
      userRole: "TEACHER",
      modules: { user_permissions: { manage: "ALLOW" } },
      dataScope: "ALL_CLASSES_SUBJECTS",
      note: "Self escalation attempt",
      expiresAtMillis: 0,
      updatedByUid: TEACHER_A,
      updatedByName: "Teacher Alpha",
      updatedByRole: "TEACHER",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Principal saves override granting Teacher Alpha ALL_CLASSES_SUBJECTS + term_exams edit, while DENYING dakshata edit
  await assertSucceeds(
    principalDb.collection("user_permissions").doc(TEACHER_A).set({
      ownerId: SCHOOL_OWNER_UID,
      userId: TEACHER_A,
      userEmail: "ta44@school.in",
      userName: "Teacher Alpha",
      userRole: "TEACHER",
      userDesignation: "TGT",
      staffUniqueId: "TCH-44A",
      modules: {
        term_exams: { edit: "ALLOW", export: "ALLOW" },
        dakshata: { edit: "DENY" },
      },
      dataScope: "ALL_CLASSES_SUBJECTS",
      note: "Cross-class exam duty with Dakshata edit paused",
      expiresAtMillis: 0,
      updatedByUid: SCHOOL_OWNER_UID,
      updatedByName: "Principal",
      updatedByRole: "PRINCIPAL",
      createdAt: now,
      updatedAt: now,
    })
  );

  const auditRef = principalDb.collection("permission_audit_logs").doc("t44_audit_1");
  await assertSucceeds(
    auditRef.set({
      ownerId: SCHOOL_OWNER_UID,
      targetUserId: TEACHER_A,
      targetUserName: "Teacher Alpha",
      targetUserEmail: "ta44@school.in",
      targetUserRole: "TEACHER",
      actionType: "OVERRIDE_SAVED",
      actionSummary: "Granted ALL_CLASSES_SUBJECTS + term_exams.edit; denied dakshata.edit",
      previousModulesJson: "{}",
      newModulesJson: '{"term_exams":{"edit":"ALLOW"},"dakshata":{"edit":"DENY"}}',
      previousDataScope: "INHERIT",
      newDataScope: "ALL_CLASSES_SUBJECTS",
      reasonNote: "Term duty",
      expiresAtMillis: 0,
      actorUid: SCHOOL_OWNER_UID,
      actorName: "Principal",
      actorRole: "PRINCIPAL",
      timestampMillis: Date.now(),
      createdAt: now,
    })
  );
  // Audit log is strictly immutable even for Principal
  await assertFails(auditRef.update({ reasonNote: "Tamper" }));
  await assertFails(auditRef.delete());

  // Teacher Alpha can read own permission override AND now read Class 10-C student via ALL_CLASSES_SUBJECTS
  await assertSucceeds(teacherADb.collection("user_permissions").doc(TEACHER_A).get());
  const crossSnap = await assertSucceeds(
    teacherADb.collection("students")
      .where("ownerId", "==", SCHOOL_OWNER_UID)
      .where("className", "==", "10")
      .where("section", "==", "C")
      .get()
  );
  if (crossSnap.size !== 1) {
    throw new Error(`Expected Teacher Alpha with ALL_CLASSES_SUBJECTS to see 1 student in 10-C, got ${crossSnap.size}`);
  }

  // Teacher Alpha's dakshata.edit DENY blocks writing dakshata_marks_sheets
  await assertFails(
    teacherADb.collection("dakshata_marks_sheets").doc("t44_denied_sheet").set({
      ownerId: SCHOOL_OWNER_UID,
      academicSession: "2026-27",
      examId: "exam_1",
      examName: "Unit Test 1",
      examType: "UNIT_TEST",
      className: "7",
      section: "A",
      subjectName: "Maths",
      maxMarks: 20,
      passingMarks: 7,
      status: "DRAFT",
      entries: {},
      auditHistory: [],
      updatedByUid: TEACHER_A,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Delegated VP can manage Teacher Beta's permissions, CANNOT self-edit own doc, CANNOT modify protected Super Admin
  await assertSucceeds(
    delegateDb.collection("user_permissions").doc(TEACHER_B).set({
      ownerId: SCHOOL_OWNER_UID,
      userId: TEACHER_B,
      userEmail: "tb44@school.in",
      userName: "Teacher Beta",
      userRole: "TEACHER",
      modules: { pratibha_parv: { view: "ALLOW", edit: "ALLOW" } },
      dataScope: "ASSIGNED_ONLY",
      note: "Granted by delegate VP",
      expiresAtMillis: 0,
      updatedByUid: DELEGATE_UID,
      updatedByName: "Delegated VP",
      updatedByRole: "VICE_PRINCIPAL",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    delegateDb.collection("user_permissions").doc(DELEGATE_UID).update({
      dataScope: "ALL_CLASSES_SUBJECTS",
      updatedByUid: DELEGATE_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    principalDb.collection("user_permissions").doc(SUPER_UID).set({
      ownerId: SCHOOL_OWNER_UID,
      userId: SUPER_UID,
      userEmail: "jaiswaldilip8@gmail.com",
      userName: "Deelip Jaiswal",
      userRole: "SUPER_ADMIN",
      modules: { students: { view: "DENY" } },
      dataScope: "ASSIGNED_ONLY",
      note: "Attempted Super Admin downgrade",
      expiresAtMillis: 0,
      updatedByUid: SCHOOL_OWNER_UID,
      updatedByName: "Principal",
      updatedByRole: "PRINCIPAL",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("T45: Multi-section subject teacher access and cross-section copy/import audit metadata across exam modules", async () => {
  const now = new Date(Date.now() - 4000);
  const SCHOOL_OWNER_UID = OWNER_UID;
  const MULTI_TEACHER = "t45_multi_sec_teacher";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(SCHOOL_OWNER_UID).set({
      ...validSchoolSettingsPayload(now),
      authorizedUids: [SCHOOL_OWNER_UID, MULTI_TEACHER],
      authorizedEmails: ["principal@school.in", "multi45@school.in"],
      roleByUid: {
        [SCHOOL_OWNER_UID]: "PRINCIPAL",
        [MULTI_TEACHER]: "TEACHER",
      },
    });
    await db.collection("users").doc(MULTI_TEACHER).set(
      validUserRolePayload(MULTI_TEACHER, "TEACHER", now, {
        email: "multi45@school.in",
        displayName: "Sunita Maths",
        isClassTeacher: true,
        classTeacherClass: "7",
        classTeacherSection: "A",
        assignedClasses: ["7"],
        assignedSections: ["A", "B"],
        assignedClassSections: ["7_A", "7_B"],
        updatedByUid: SCHOOL_OWNER_UID,
      })
    );
    await db.collection("user_permissions").doc(MULTI_TEACHER).set({
      ownerId: SCHOOL_OWNER_UID,
      userId: MULTI_TEACHER,
      userEmail: "multi45@school.in",
      userName: "Sunita Maths",
      userRole: "TEACHER",
      modules: { term_exams: { edit: "ALLOW" } },
      dataScope: "ASSIGNED_ONLY",
      note: "Can configure multi-section term schedules for assigned classes",
      expiresAtMillis: 0,
      updatedByUid: SCHOOL_OWNER_UID,
      updatedByName: "Principal",
      updatedByRole: "PRINCIPAL",
      createdAt: now,
      updatedAt: now,
    });
  });

  const teacherDb = testEnv.authenticatedContext(MULTI_TEACHER, { email: "multi45@school.in", email_verified: true }).firestore();

  // 1. Copy Pratibha Parv exam setup from 7-A into 7-B with audit metadata
  await assertSucceeds(
    teacherDb.collection("pratibha_parv_exams").doc("t45_pp_7b").set({
      ownerId: SCHOOL_OWNER_UID,
      academicSession: "2026-27",
      examYear: 2026,
      examName: "Pratibha Parv 2026",
      className: "7",
      section: "B",
      subjectName: "Maths",
      examDateIso: "2026-12-18",
      teacherUid: MULTI_TEACHER,
      teacherName: "Sunita Maths",
      allowDecimalMarks: false,
      totalEnrolledCount: 35,
      totalPresentCount: 0,
      totalAbsentCount: 0,
      status: "CONFIGURED",
      totalMaxMarks: 50,
      questions: [{ questionNumber: 1, maxMarks: 10, loCode: "M701" }],
      gradeBands: [{ grade: "A", minPercent: 75 }],
      copiedFromSectionId: "t45_pp_7a",
      copiedByUid: MULTI_TEACHER,
      copiedByName: "Sunita Maths",
      copiedAt: now,
      createdByUid: MULTI_TEACHER,
      updatedByUid: MULTI_TEACHER,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Edit Pratibha Parv draft marks sheet in 7-B, but DENIED for unassigned 7-C
  await assertSucceeds(
    teacherDb.collection("pratibha_parv_sheets").doc("t45_pp_sheet_7b").set({
      ownerId: SCHOOL_OWNER_UID,
      examId: "t45_pp_7b",
      academicSession: "2026-27",
      examYear: 2026,
      examName: "Pratibha Parv 2026",
      className: "7",
      section: "B",
      subjectName: "Maths",
      teacherUid: MULTI_TEACHER,
      allowDecimalMarks: false,
      status: "DRAFT",
      totalMaxMarks: 50,
      questionsSnapshot: [{ questionNumber: 1, maxMarks: 10, loCode: "M701" }],
      gradeBandsSnapshot: [{ grade: "A", minPercent: 75 }],
      studentEntries: {},
      top10Notes: {},
      auditLogs: [],
      copiedFromSectionId: "t45_pp_7a",
      copiedByUid: MULTI_TEACHER,
      copiedByName: "Sunita Maths",
      copiedAt: now,
      updatedByUid: MULTI_TEACHER,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    teacherDb.collection("pratibha_parv_sheets").doc("t45_pp_sheet_7c").set({
      ownerId: SCHOOL_OWNER_UID,
      examId: "t45_pp_7c",
      academicSession: "2026-27",
      examYear: 2026,
      examName: "Pratibha Parv 2026",
      className: "7",
      section: "C",
      subjectName: "Maths",
      teacherUid: MULTI_TEACHER,
      allowDecimalMarks: false,
      status: "DRAFT",
      totalMaxMarks: 50,
      questionsSnapshot: [{ questionNumber: 1, maxMarks: 10, loCode: "M701" }],
      gradeBandsSnapshot: [{ grade: "A", minPercent: 75 }],
      studentEntries: {},
      top10Notes: {},
      auditLogs: [],
      updatedByUid: MULTI_TEACHER,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Copy Dakshata exam setup into 7-B with audit metadata
  await assertSucceeds(
    teacherDb.collection("dakshata_exams").doc("t45_dak_7b").set({
      ownerId: SCHOOL_OWNER_UID,
      academicSession: "2026-27",
      examName: "Unit Test 1",
      examType: "UNIT_TEST",
      unitTestNumber: 1,
      className: "7",
      section: "B",
      subjectName: "Maths",
      maxMarks: 25,
      passingMarks: 9,
      status: "ACTIVE",
      copiedFromSectionId: "t45_dak_7a",
      copiedByUid: MULTI_TEACHER,
      copiedByName: "Sunita Maths",
      copiedAt: now,
      createdByUid: MULTI_TEACHER,
      createdByName: "Sunita Maths",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 4. Copy Competency written test & Rubric evaluation into 7-B, plus Term schedule into 7-B
  await assertSucceeds(
    teacherDb.collection("competency_written_tests").doc("t45_comp_7b").set({
      ownerId: SCHOOL_OWNER_UID,
      academicSession: "2026-27",
      assessmentPeriod: "Q1",
      testName: "Quarterly Competency Check",
      className: "7",
      section: "B",
      subjectName: "Maths",
      assessmentDateIso: "2026-12-19",
      maxMarks: 20,
      teacherUid: MULTI_TEACHER,
      teacherName: "Sunita Maths",
      questions: [{ qNo: 1, maxMarks: 10 }],
      studentScores: {},
      reviewStatus: "DRAFT",
      auditLogs: [],
      copiedFromSectionId: "t45_comp_7a",
      copiedByUid: MULTI_TEACHER,
      copiedByName: "Sunita Maths",
      copiedAt: now,
      createdByUid: MULTI_TEACHER,
      updatedByUid: MULTI_TEACHER,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    teacherDb.collection("student_rubric_evaluations").doc("t45_rub_7b").set({
      ownerId: SCHOOL_OWNER_UID,
      authorizedUids: [SCHOOL_OWNER_UID, MULTI_TEACHER],
      academicYear: "2026-27",
      wing: "MIDDLE",
      className: "7",
      section: "B",
      subject: "Maths",
      assessmentType: "FA1",
      rubricId: "rub_1",
      rubricTitle: "FA1 Rubric",
      maxTotalMarks: 20,
      status: "DRAFT",
      teacherUid: MULTI_TEACHER,
      teacherName: "Sunita Maths",
      evaluatedCount: 0,
      totalStudentsCount: 35,
      studentRows: [],
      copiedFromSectionId: "t45_rub_7a",
      copiedByUid: MULTI_TEACHER,
      copiedByName: "Sunita Maths",
      copiedAt: now,
      updatedByUid: MULTI_TEACHER,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    teacherDb.collection("term_exam_schedules").doc("t45_term_7b").set({
      ownerId: SCHOOL_OWNER_UID,
      academicSession: "2026-27",
      termType: "QUARTERLY",
      wing: "MIDDLE",
      className: "7",
      section: "B",
      subjectName: "Maths",
      examDateIso: "2026-12-22",
      maxMarks: 100,
      passingMarks: 33,
      copiedFromSectionId: "t45_term_7a",
      copiedByUid: MULTI_TEACHER,
      copiedByName: "Sunita Maths",
      copiedAt: now,
      createdByUid: MULTI_TEACHER,
      updatedByUid: MULTI_TEACHER,
      createdAt: now,
      updatedAt: now,
    })
  );
  // Term schedule copy into unassigned 7-C is DENIED
  await assertFails(
    teacherDb.collection("term_exam_schedules").doc("t45_term_7c").set({
      ownerId: SCHOOL_OWNER_UID,
      academicSession: "2026-27",
      termType: "QUARTERLY",
      wing: "MIDDLE",
      className: "7",
      section: "C",
      subjectName: "Maths",
      examDateIso: "2026-12-22",
      maxMarks: 100,
      passingMarks: 33,
      createdByUid: MULTI_TEACHER,
      updatedByUid: MULTI_TEACHER,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("T46: pratibha_parv_snapshots Principal/Admin create & delete, Teacher read-only via ownerId query, and Outsider denied", async () => {
  const now = new Date(Date.now() - 5000);
  const TEACHER_UID = "t46_teacher_1";
  const OUTSIDER_UID = "t46_outsider_1";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const base = validSchoolSettingsPayload(now);
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...base,
      authorizedUids: [...base.authorizedUids, TEACHER_UID],
      roleByUid: {
        ...base.roleByUid,
        [TEACHER_UID]: "TEACHER",
      },
    });
    await db.collection("users").doc(TEACHER_UID).set(
      validUserRolePayload(TEACHER_UID, "TEACHER", now, {
        email: "t46_teacher@school.in",
        displayName: "T46 Teacher",
      })
    );
  });

  const principalDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID, { email: "t46_teacher@school.in", email_verified: true }).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const snap2Id = `${OWNER_UID}_t46_p2`;
  const snap3Id = `${OWNER_UID}_t46_p3`;
  const basePayload = {
    ownerId: OWNER_UID,
    reportType: "prapatra_2",
    academicSession: "2026-27",
    scopeLabel: "समस्त शाला (कक्षा 6–8)",
    className: "ALL",
    sectionName: "ALL",
    subjectName: "",
    examId: "",
    tableA: [{ className: "6", enrolled: 40, appeared: 38, absent: 2 }],
    tableB: [{ className: "6", subject: "हिन्दी", appeared: 38 }],
    reconciled: true,
    reconciliationSummary: "प्रपत्र-1 से पूर्णतः मिलान",
    savedByUid: OWNER_UID,
    savedByName: "Principal",
    note: "Verified submission",
    savedAt: now,
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(principalDb.collection("pratibha_parv_snapshots").doc(snap2Id).set(basePayload));
  await assertSucceeds(
    principalDb.collection("pratibha_parv_snapshots").doc(snap3Id).set({
      ...basePayload,
      reportType: "prapatra_3",
      scopeLabel: "कक्षा 6-A • हिन्दी",
      className: "6",
      sectionName: "A",
      subjectName: "हिन्दी",
      examId: "exam_6_a_hi",
    })
  );

  // Matches Kotlin query: db.collection("pratibha_parv_snapshots").whereEqualTo("ownerId", ownerId)
  await assertSucceeds(teacherDb.collection("pratibha_parv_snapshots").where("ownerId", "==", OWNER_UID).get());
  await assertSucceeds(teacherDb.collection("pratibha_parv_snapshots").doc(snap2Id).get());

  // Teacher cannot create/overwrite/delete snapshots
  await assertFails(
    teacherDb.collection("pratibha_parv_snapshots").doc(`${OWNER_UID}_t46_teacher`).set({
      ...basePayload,
      savedByUid: TEACHER_UID,
    })
  );
  await assertFails(teacherDb.collection("pratibha_parv_snapshots").doc(snap2Id).delete());

  // Future timestamp rejected
  await assertFails(
    principalDb.collection("pratibha_parv_snapshots").doc(`${OWNER_UID}_t46_future`).set({
      ...basePayload,
      savedAt: new Date(Date.now() + 60000),
    })
  );

  // Unauthenticated and outsiders denied
  await assertFails(unauthDb.collection("pratibha_parv_snapshots").where("ownerId", "==", OWNER_UID).get());
  await assertFails(outsiderDb.collection("pratibha_parv_snapshots").doc(snap2Id).get());
  await assertFails(outsiderDb.collection("pratibha_parv_snapshots").where("ownerId", "==", OWNER_UID).get());

  // Principal can delete
  await assertSucceeds(principalDb.collection("pratibha_parv_snapshots").doc(snap2Id).delete());
  await assertSucceeds(principalDb.collection("pratibha_parv_snapshots").doc(snap3Id).delete());
});

test("T47: immutable security_audit_logs & new anti-fraud audit actions (append-only, admin-read, no spoof)", async () => {
  const now = new Date(Date.now() - 5000);
  const TEACHER_UID = "t47_teacher_1";
  const OUTSIDER_UID = "t47_outsider_1";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const base = validSchoolSettingsPayload(now);
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...base,
      authorizedUids: [...base.authorizedUids, TEACHER_UID],
      roleByUid: {
        ...base.roleByUid,
        [TEACHER_UID]: "TEACHER",
      },
    });
    await db.collection("users").doc(TEACHER_UID).set(
      validUserRolePayload(TEACHER_UID, "TEACHER", now, {
        email: "t47_teacher@school.in",
        displayName: "T47 Teacher",
      })
    );
  });

  const adminDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID, { email: "t47_teacher@school.in", email_verified: true }).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const makeEntry = (actorUid, actorRole, action) => ({
    ownerId: OWNER_UID,
    action,
    actorUid,
    actorName: actorRole === "TEACHER" ? "T47 Teacher" : "Owner Admin",
    actorRole,
    targetUid: "doc_7b_hindi",
    targetName: "Class 7-B Hindi",
    targetEmail: "",
    details: "Diagnostic audit event",
    timestampMillis: Date.now(),
    createdAt: now,
  });

  // Approved teacher can log all 4 new security audit actions into both collections
  for (const action of [
    "SECURITY_EXPORT_BULK",
    "MARKSHEET_UNLOCKED",
    "APPCHECK_VERIFICATION_FAILED",
    "AI_PRIVACY_REDACTED",
  ]) {
    const docId = `t47_${action.toLowerCase()}`;
    await assertSucceeds(teacherDb.collection("audit_logs").doc(docId).set(makeEntry(TEACHER_UID, "TEACHER", action)));
    await assertSucceeds(teacherDb.collection("security_audit_logs").doc(docId).set(makeEntry(TEACHER_UID, "TEACHER", action)));
  }

  // Admin can read security_audit_logs; teacher, outsider, and unauth cannot
  await assertSucceeds(adminDb.collection("security_audit_logs").doc("t47_ai_privacy_redacted").get());
  await assertFails(teacherDb.collection("security_audit_logs").doc("t47_ai_privacy_redacted").get());
  await assertFails(outsiderDb.collection("security_audit_logs").doc("t47_ai_privacy_redacted").get());
  await assertFails(unauthDb.collection("security_audit_logs").doc("t47_ai_privacy_redacted").get());

  // Spoofed actorUid and outsider create denied
  await assertFails(
    teacherDb.collection("security_audit_logs").doc("t47_spoof").set(makeEntry(OWNER_UID, "PRINCIPAL", "MARKSHEET_UNLOCKED"))
  );
  await assertFails(
    outsiderDb.collection("security_audit_logs").doc("t47_out").set(makeEntry(OUTSIDER_UID, "TEACHER", "APPCHECK_VERIFICATION_FAILED"))
  );

  // Strictly immutable: even Admin cannot update or delete audit logs
  await assertFails(adminDb.collection("security_audit_logs").doc("t47_marksheet_unlocked").update({ details: "tampered" }));
  await assertFails(adminDb.collection("security_audit_logs").doc("t47_marksheet_unlocked").delete());
  await assertFails(adminDb.collection("audit_logs").doc("t47_marksheet_unlocked").update({ details: "tampered" }));
  await assertFails(adminDb.collection("audit_logs").doc("t47_marksheet_unlocked").delete());
});

test("T48: pratibha_parv_exams copy/merge preserves audit metadata, delete honors pratibha_parv.delete override, and lowercase role casing works", async () => {
  const now = new Date(Date.now() - 10000);
  const later = new Date(Date.now() - 2000);
  const LOWER_PRINCIPAL_UID = "t48_lower_principal";
  const DEL_TEACHER_UID = "t48_del_teacher";
  const NORMAL_TEACHER_UID = "t48_normal_teacher";
  const SUPER_ADMIN_UID = "t48_super_admin";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const base = validSchoolSettingsPayload(now);
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...base,
      authorizedUids: [...base.authorizedUids, LOWER_PRINCIPAL_UID, DEL_TEACHER_UID, NORMAL_TEACHER_UID, SUPER_ADMIN_UID],
      roleByUid: {
        ...base.roleByUid,
        [LOWER_PRINCIPAL_UID]: "principal",
        [DEL_TEACHER_UID]: "TEACHER",
        [NORMAL_TEACHER_UID]: "TEACHER",
        [SUPER_ADMIN_UID]: "SUPER_ADMIN",
      },
    });
    await db.collection("users").doc(LOWER_PRINCIPAL_UID).set(
      validUserRolePayload(LOWER_PRINCIPAL_UID, "principal", now, {
        email: "t48_principal@school.in",
        displayName: "Lowercase Principal",
      })
    );
    await db.collection("users").doc(DEL_TEACHER_UID).set(
      validUserRolePayload(DEL_TEACHER_UID, "TEACHER", now, {
        email: "t48_del@school.in",
        displayName: "Delete Override Teacher",
      })
    );
    await db.collection("users").doc(NORMAL_TEACHER_UID).set(
      validUserRolePayload(NORMAL_TEACHER_UID, "TEACHER", now, {
        email: "t48_norm@school.in",
        displayName: "Normal Teacher",
      })
    );
    await db.collection("users").doc(SUPER_ADMIN_UID).set(
      validUserRolePayload(SUPER_ADMIN_UID, "SUPER_ADMIN", now, {
        email: "t48_sa@school.in",
        displayName: "Super Admin",
      })
    );
    await db.collection("user_permissions").doc(DEL_TEACHER_UID).set({
      ownerId: OWNER_UID,
      uid: DEL_TEACHER_UID,
      email: "t48_del@school.in",
      role: "TEACHER",
      dataScope: "ALL_CLASSES_SUBJECTS",
      modules: {
        pratibha_parv: { view: "ALLOW", create: "ALLOW", edit: "ALLOW", delete: "ALLOW", export: "ALLOW", approve: "DENY" },
      },
      expiresAtMillis: 0,
      updatedByUid: OWNER_UID,
      updatedByName: "Principal",
      updatedAtMillis: Date.now() - 5000,
      createdAt: now,
      updatedAt: now,
    });
  });

  const lowerPrincipalDb = testEnv.authenticatedContext(LOWER_PRINCIPAL_UID, { email: "t48_principal@school.in", email_verified: true }).firestore();
  const delTeacherDb = testEnv.authenticatedContext(DEL_TEACHER_UID, { email: "t48_del@school.in", email_verified: true }).firestore();
  const normalTeacherDb = testEnv.authenticatedContext(NORMAL_TEACHER_UID, { email: "t48_norm@school.in", email_verified: true }).firestore();
  const superAdminDb = testEnv.authenticatedContext(SUPER_ADMIN_UID, { email: "t48_sa@school.in", email_verified: true }).firestore();

  const examId = `${OWNER_UID}_t48_7E_science`;
  const examPayload = {
    ownerId: OWNER_UID,
    academicSession: "2026-27",
    examName: "प्रतिभा पर्व (अर्धवार्षिक परीक्षा) (2026)",
    className: "7",
    section: "E",
    subjectName: "विज्ञान (Science)",
    totalMaxMarks: 60,
    questions: [{ questionNumber: 1, maxMarks: 1, loCode: "SCI701", loDescriptionHi: "LO1", loDescriptionEn: "LO1" }],
    status: "CONFIGURED",
    teacherUid: DEL_TEACHER_UID,
    teacherName: "MUKESH BAMNIYA",
    createdByUid: LOWER_PRINCIPAL_UID,
    updatedByUid: LOWER_PRINCIPAL_UID,
    createdAt: now,
    updatedAt: now,
  };

  // Lowercase 'principal' role can create exam
  await assertSucceeds(lowerPrincipalDb.collection("pratibha_parv_exams").doc(examId).set(examPayload));

  // Merge update preserving createdAt / createdByUid (matches copyExamSetupToTargetsBatch)
  await assertSucceeds(
    delTeacherDb.collection("pratibha_parv_exams").doc(examId).set(
      {
        questions: [{ questionNumber: 1, maxMarks: 2, loCode: "SCI701", loDescriptionHi: "LO1", loDescriptionEn: "LO1" }],
        totalMaxMarks: 2,
        updatedByUid: DEL_TEACHER_UID,
        updatedAt: later,
      },
      { merge: true }
    )
  );

  // Overwriting immutable createdByUid is still denied
  await assertFails(
    delTeacherDb.collection("pratibha_parv_exams").doc(examId).update({
      createdByUid: DEL_TEACHER_UID,
      updatedByUid: DEL_TEACHER_UID,
      updatedAt: later,
    })
  );

  // Normal teacher without delete override CANNOT archive or hard delete
  await assertFails(
    normalTeacherDb.collection("pratibha_parv_exams").doc(examId).update({
      isDeleted: true,
      deletedAt: Date.now(),
      deletedByUid: NORMAL_TEACHER_UID,
      deletedByName: "Normal Teacher",
      deleteReason: "Unauthorized",
      updatedByUid: NORMAL_TEACHER_UID,
      updatedAt: later,
    })
  );
  await assertFails(normalTeacherDb.collection("pratibha_parv_exams").doc(examId).delete());

  // Teacher WITH pratibha_parv.delete override CAN soft-archive and restore, CANNOT hard delete
  await assertSucceeds(
    delTeacherDb.collection("pratibha_parv_exams").doc(examId).update({
      isDeleted: true,
      deletedAt: Date.now(),
      deletedByUid: DEL_TEACHER_UID,
      deletedByName: "Delete Override Teacher",
      deleteReason: "Duplicate setup",
      updatedByUid: DEL_TEACHER_UID,
      updatedAt: later,
    })
  );
  await assertSucceeds(
    delTeacherDb.collection("pratibha_parv_exams").doc(examId).update({
      isDeleted: false,
      restoredAt: Date.now(),
      restoredByUid: DEL_TEACHER_UID,
      updatedByUid: DEL_TEACHER_UID,
      updatedAt: later,
    })
  );
  await assertFails(delTeacherDb.collection("pratibha_parv_exams").doc(examId).delete());
  await assertFails(lowerPrincipalDb.collection("pratibha_parv_exams").doc(examId).delete());

  // ONLY Super Admin CAN permanently delete exam document
  await assertSucceeds(superAdminDb.collection("pratibha_parv_exams").doc(examId).delete());
});

test("T49: dakshata_competencies approved member read, admin write, teacher write denied", async () => {
  const now = new Date(Date.now() - 5000);
  const TEACHER_UID = "t49_teacher_1";
  const OUTSIDER_UID = "t49_outsider_1";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const base = validSchoolSettingsPayload(now);
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...base,
      authorizedUids: [...base.authorizedUids, TEACHER_UID],
      roleByUid: {
        ...base.roleByUid,
        [TEACHER_UID]: "TEACHER",
      },
    });
    await db.collection("users").doc(TEACHER_UID).set(
      validUserRolePayload(TEACHER_UID, "TEACHER", now, {
        email: "t49_teacher@school.in",
        displayName: "T49 Teacher",
      })
    );
  });

  const adminDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID, { email: "t49_teacher@school.in", email_verified: true }).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  const compPayload = {
    ownerId: OWNER_UID,
    className: "7",
    subjectName: "Maths",
    code: "M701",
    titleEn: "Compares fractions",
    titleHi: "भिन्नों की तुलना करता है",
    active: true,
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(adminDb.collection("dakshata_competencies").doc("comp_m701").set(compPayload));
  await assertSucceeds(teacherDb.collection("dakshata_competencies").doc("comp_m701").get());
  await assertFails(teacherDb.collection("dakshata_competencies").doc("comp_m702").set({ ...compPayload, code: "M702" }));
  await assertFails(outsiderDb.collection("dakshata_competencies").doc("comp_m701").get());
});

test("T50: Central DB loading regressions (legacy docs, null role map, list queries, dot-ID student get, attendance_notices < 1000 exprs)", async () => {
  const now = new Date(Date.now() - 5000);
  const LEGACY_TCH = "t50_legacy_tch";
  const NULL_MAP_TCH = "t50_null_map_tch";
  const STAFF_EMAIL = "t50_staff@school.edu";
  const STAFF_UID = "t50_staff_uid";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const base = validSchoolSettingsPayload(now);
    await db.collection("school_settings").doc(OWNER_UID).set({
      ...base,
      authorizedUids: [...base.authorizedUids, LEGACY_TCH, NULL_MAP_TCH, STAFF_UID],
      authorizedEmails: [STAFF_EMAIL],
      roleByUid: {
        ...base.roleByUid,
        [LEGACY_TCH]: "TEACHER",
        [NULL_MAP_TCH]: null,
        [STAFF_UID]: "TEACHER",
      },
      roleByEmail: {
        [STAFF_EMAIL]: null,
      },
    });
    // Legacy user doc missing ownerId and accountStatus
    await db.collection("users").doc(LEGACY_TCH).set({
      uid: LEGACY_TCH,
      displayName: "Legacy Teacher",
      role: "TEACHER",
      isClassTeacher: true,
      classTeacherClass: "7",
      classTeacherSection: "A",
      assignedClassSections: ["7_A"],
    });
    // Partial staff profile missing ownerId
    await db.collection("staff_profiles").doc(LEGACY_TCH).set({
      userId: LEGACY_TCH,
      displayName: "Legacy Teacher",
      role: "TEACHER",
    });
    // Valid user doc for NULL_MAP_TCH
    await db.collection("users").doc(NULL_MAP_TCH).set(
      validUserRolePayload(NULL_MAP_TCH, "TEACHER", now, {
        email: "t50_null@school.edu",
        isClassTeacher: true,
        classTeacherClass: "7",
        classTeacherSection: "A",
        assignedClassSections: ["7_A"],
      })
    );
    // Student with legacy dot-containing doc ID
    await db.collection("students").doc("stu.dot.50").set({
      ownerId: OWNER_UID,
      authorizedUids: [OWNER_UID],
      name: "Dot ID Student",
      className: "7",
      section: "A",
      gender: "MALE",
      category: "OBC",
      updatedByUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
    // staff_records doc for email lookup
    await db.collection("staff_records").doc("sr_t50").set({
      ownerId: OWNER_UID,
      employeeCode: "EMP-50",
      fullName: "T50 Staff",
      email: STAFF_EMAIL,
      role: "TEACHER",
      status: "ACTIVE",
      updatedByUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
    // registered_users doc for email lookup
    await db.collection("registered_users").doc("TCH-50").set({
      userId: "TCH-50",
      ownerId: OWNER_UID,
      fullName: "T50 Staff",
      email: STAFF_EMAIL,
      mobileNumber: "9826000050",
      role: "TEACHER",
      designation: "Teacher",
      assignedClass: "7",
      assignedSection: "A",
      busRouteNo: "",
      passwordSalt: "0123456789abcdef0123456789abcdef",
      passwordHash: "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
      linkedAuthUid: "",
      active: true,
      createdByUid: OWNER_UID,
      createdByName: "Principal",
      createdAt: now,
      updatedAt: now,
    });
    // adminCfgCol documents
    await db.collection("timetable_configs").doc(OWNER_UID).set({
      ownerId: OWNER_UID,
      workingDays: ["MONDAY"],
      periodsPerDay: 6,
      periodDurationMinutes: 40,
      published: true,
      updatedByUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("dakshata_exam_configs").doc(OWNER_UID).set({
      ownerId: OWNER_UID,
      competencyScaleMode: "LEVEL_1_4",
      subjects: ["Hindi"],
      gradeBands: [],
      updatedByUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
    // attendance_notices doc for class 7-A
    await db.collection("attendance_notices").doc("notice_t50").set({
      ownerId: OWNER_UID,
      studentId: "stu_t50",
      className: "7",
      section: "A",
      status: "GENERATED",
      generatedByUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const bootstrapDb = testEnv.authenticatedContext("boot_uid", {
    email: "jaiswaldilip8@gmail.com",
    email_verified: true,
  }).firestore();
  const legacyTchDb = testEnv.authenticatedContext(LEGACY_TCH, {
    email: "t50_legacy@school.edu",
    email_verified: true,
  }).firestore();
  const nullMapTchDb = testEnv.authenticatedContext(NULL_MAP_TCH, {
    email: "t50_null@school.edu",
    email_verified: true,
  }).firestore();
  const staffEmailDb = testEnv.authenticatedContext(STAFF_UID, {
    email: STAFF_EMAIL,
    email_verified: true,
  }).firestore();
  const outsiderDb = testEnv.authenticatedContext("t50_outsider", {
    email: "outsider50@gmail.com",
    email_verified: true,
  }).firestore();

  // 1. Legacy user/staff docs missing ownerId/accountStatus do not crash authorized member reads
  await assertSucceeds(legacyTchDb.collection("staff_profiles").doc(LEGACY_TCH).get());
  await assertSucceeds(legacyTchDb.collection("attendance_records").where("ownerId", "==", OWNER_UID).get());
  await assertSucceeds(legacyTchDb.collection("school_settings").where("authorizedUids", "array-contains", LEGACY_TCH).get());

  // 2. Null roleByUid/roleByEmail values do not throw Null value error
  await assertSucceeds(
    nullMapTchDb.collection("students").where("ownerId", "==", OWNER_UID).where("className", "==", "7").where("section", "==", "A").get()
  );
  await assertSucceeds(nullMapTchDb.collection("attendance_records").where("ownerId", "==", OWNER_UID).get());

  // 3. school_settings, staff_records, registered_users discovery queries succeed for matching user and fail for outsider
  await assertSucceeds(staffEmailDb.collection("school_settings").where("authorizedEmails", "array-contains", STAFF_EMAIL).get());
  await assertSucceeds(staffEmailDb.collection("staff_records").where("email", "==", STAFF_EMAIL).limit(1).get());
  await assertSucceeds(staffEmailDb.collection("registered_users").where("email", "==", STAFF_EMAIL).limit(1).get());
  await assertFails(outsiderDb.collection("staff_records").where("email", "==", STAFF_EMAIL).limit(1).get());
  await assertFails(outsiderDb.collection("registered_users").where("email", "==", STAFF_EMAIL).limit(1).get());

  // 4. Legacy dot-ID student get works for bootstrap admin, fails for outsider
  await assertSucceeds(bootstrapDb.collection("students").doc("stu.dot.50").get());
  await assertFails(outsiderDb.collection("students").doc("stu.dot.50").get());

  // 5. adminCfgCol list query by ownerId succeeds for bootstrap & approved member, fails for outsider
  await assertSucceeds(bootstrapDb.collection("timetable_configs").where("ownerId", "==", OWNER_UID).get());
  await assertSucceeds(legacyTchDb.collection("dakshata_exam_configs").where("ownerId", "==", OWNER_UID).get());
  await assertFails(outsiderDb.collection("timetable_configs").where("ownerId", "==", OWNER_UID).get());

  // 6. attendance_notices list query for assigned teacher succeeds without hitting 1000-expression cap
  await assertSucceeds(
    nullMapTchDb
      .collection("attendance_notices")
      .where("ownerId", "==", OWNER_UID)
      .where("className", "==", "7")
      .where("section", "==", "A")
      .get()
  );
  await assertFails(outsiderDb.collection("attendance_notices").where("ownerId", "==", OWNER_UID).get());
});

test("T51: Privacy tightening (location, staff PII, teacher att, mod logs, exam/marks, user notifs) and get-only split media collections", async () => {
  const now = new Date(Date.now() - 5000);
  const T51_OWNER = "t51_owner";
  const T51_TEACHER = "t51_teacher";
  const T51_TEACHER2 = "t51_teacher2";
  const T51_PARENT = "t51_parent";
  const T51_BUS = "t51_bus";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(T51_OWNER).set({
      ...validSchoolSettingsPayload(now),
      ownerId: T51_OWNER,
      authorizedUids: [T51_OWNER, T51_TEACHER, T51_TEACHER2, T51_PARENT, T51_BUS],
      roleByUid: {
        [T51_OWNER]: "PRINCIPAL",
        [T51_TEACHER]: "TEACHER",
        [T51_TEACHER2]: "TEACHER",
        [T51_PARENT]: "PARENT",
        [T51_BUS]: "DRIVER",
      },
      authorizedEmails: ["jaiswaldilip8@gmail.com", "t51_t1@school.in", "t51_t2@school.in", "t51_p@school.in", "t51_bus@school.in"],
      roleByEmail: {
        "t51_t1@school.in": "TEACHER",
        "t51_t2@school.in": "TEACHER",
        "t51_p@school.in": "PARENT",
        "t51_bus@school.in": "DRIVER",
      },
      teacherCanAddStudent: true,
      teacherCanEditBasicInfo: true,
      teacherCanViewDocuments: true,
      teacherCanUploadDocuments: true,
      studentCanViewDocuments: true,
    });
    await db.collection("users").doc(T51_TEACHER).set(
      validUserRolePayload(T51_TEACHER, "TEACHER", now, {
        ownerId: T51_OWNER,
        email: "t51_t1@school.in",
        assignedClassSections: ["7_A"],
        assignedClasses: ["7"],
        assignedSections: ["A"],
      })
    );
    await db.collection("users").doc(T51_TEACHER2).set(
      validUserRolePayload(T51_TEACHER2, "TEACHER", now, {
        ownerId: T51_OWNER,
        email: "t51_t2@school.in",
        assignedClassSections: ["7_B"],
        assignedClasses: ["7"],
        assignedSections: ["B"],
      })
    );
    await db.collection("users").doc(T51_PARENT).set(
      validUserRolePayload(T51_PARENT, "PARENT", now, {
        ownerId: T51_OWNER,
        email: "t51_p@school.in",
        linkedStudentIds: ["stu_t51_1"],
        isClassTeacher: false,
        canMarkClassAttendance: false,
        assignedClassSections: [],
        assignedClasses: [],
        assignedSections: [],
      })
    );
    await db.collection("users").doc(T51_BUS).set(
      validUserRolePayload(T51_BUS, "DRIVER", now, {
        ownerId: T51_OWNER,
        email: "t51_bus@school.in",
        isClassTeacher: false,
        canMarkClassAttendance: false,
        assignedClassSections: [],
        assignedClasses: [],
        assignedSections: [],
      })
    );
    await db.collection("students").doc("stu_t51_1").set({
      ownerId: T51_OWNER,
      authorizedUids: [T51_OWNER, T51_TEACHER],
      scholarNo: "5101",
      rollNo: "1",
      name: "Aarav Sharma",
      fatherName: "Rajesh Sharma",
      motherName: "Sunita Sharma",
      dateOfBirth: "2014-05-10",
      gender: "MALE",
      category: "GEN",
      className: "7",
      section: "A",
      updatedByUid: T51_OWNER,
      updatedByName: "Principal",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("staff_profiles").doc(T51_TEACHER).set({
      userId: T51_TEACHER,
      ownerId: T51_OWNER,
      displayName: "T51 Teacher 1",
      email: "t51_t1@school.in",
      role: "TEACHER",
      accountStatus: "APPROVED",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("staff_records").doc("staff_t51_1").set({
      ownerId: T51_OWNER,
      employeeCode: "EMP51",
      fullName: "T51 Teacher 1",
      role: "TEACHER",
      status: "ACTIVE",
      email: "t51_t1@school.in",
      updatedByUid: T51_OWNER,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("location_checkins").doc("loc_t51_1").set({
      ownerId: T51_OWNER,
      authorizedUids: [T51_OWNER, T51_TEACHER],
      userId: T51_TEACHER,
      subjectName: "T51 Teacher 1",
      subjectRole: "TEACHER",
      className: "7",
      section: "A",
      latitude: 23.4,
      longitude: 76.2,
      accuracyMeters: 12,
      addressNote: "Campus",
      capturedAtMillis: Date.now() - 2000,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("staff_daily_attendance").doc("sda_t51_1").set({
      ownerId: T51_OWNER,
      authorizedUids: [T51_OWNER, T51_TEACHER],
      dateIso: "2026-12-20",
      teacherKey: "EMP51",
      teacherUserId: "EMP51",
      teacherAuthUid: T51_TEACHER,
      teacherName: "T51 Teacher 1",
      status: "ABSENT",
      remark: "Medical Leave",
      markedByUid: T51_OWNER,
      markedByName: "Principal",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("attendance_modification_logs").doc("mod_t51_1").set({
      ownerId: T51_OWNER,
      attendanceType: "CLASS",
      recordId: "rec_1",
      dateIso: "2026-12-20",
      className: "7",
      section: "A",
      busNumber: "",
      routeNo: "",
      attendanceEvent: "CLASS_DAILY",
      previousStatusSummary: "P:10",
      newStatusSummary: "P:11",
      previousEntriesSnapshot: {},
      newEntriesSnapshot: {},
      modifiedByUid: T51_OWNER,
      modifiedByName: "Principal",
      modifiedByRole: "PRINCIPAL",
      reason: "Correction",
      modifiedAtMillis: Date.now() - 1000,
      createdAt: now,
    });
    await db.collection("term_exam_marks").doc("tm_t51_1").set({
      ownerId: T51_OWNER,
      scheduleId: "sch_1",
      studentId: "stu_t51_1",
      maxMarks: 100,
      obtainedMarks: 88,
      absent: false,
      passed: true,
      grade: "A+",
      enteredByUid: T51_TEACHER,
      createdByUid: T51_TEACHER,
      updatedByUid: T51_TEACHER,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("exam_admit_cards").doc("ac_t51_1").set({
      ownerId: T51_OWNER,
      studentId: "stu_t51_1",
      className: "7",
      section: "A",
      updatedByUid: T51_OWNER,
      createdByUid: T51_OWNER,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("exam_admit_cards").doc("ac_t51_other").set({
      ownerId: T51_OWNER,
      studentId: "stu_other_child",
      className: "7",
      section: "A",
      updatedByUid: T51_OWNER,
      createdByUid: T51_OWNER,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("app_notifications").doc("notif_t51_private_t2").set({
      ownerId: T51_OWNER,
      targetAudience: "USER",
      targetUid: T51_TEACHER2,
      applicantUid: "",
      type: "GENERAL_NOTICE",
      title: "Private Note",
      message: "Private",
      actorUid: T51_OWNER,
      actorName: "Principal",
      readByUids: [],
      isRead: false,
      createdAtMillis: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("app_notifications").doc("notif_t51_staff").set({
      ownerId: T51_OWNER,
      targetAudience: "APPROVED_STAFF",
      targetUid: "",
      applicantUid: "",
      type: "GENERAL_NOTICE",
      title: "Staff Meeting",
      message: "1 PM",
      actorUid: T51_OWNER,
      actorName: "Principal",
      readByUids: [],
      isRead: false,
      createdAtMillis: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("student_documents").doc("sdoc_t51_1").set({
      ownerId: T51_OWNER,
      authorizedUids: [T51_OWNER, T51_TEACHER],
      studentId: "stu_t51_1",
      studentName: "Aarav",
      docType: "BIRTH_CERTIFICATE",
      title: "Birth Cert",
      fileName: "bc.jpg",
      mimeType: "image/jpeg",
      fileSizeBytes: 1234,
      contentBase64: "",
      uploadedByUid: T51_OWNER,
      uploadedByName: "Principal",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("student_document_blobs").doc("sdoc_t51_1").set({
      ownerId: T51_OWNER,
      authorizedUids: [T51_OWNER, T51_TEACHER],
      studentId: "stu_t51_1",
      docType: "BIRTH_CERTIFICATE",
      contentBase64: "AAAA",
      uploadedByUid: T51_OWNER,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("student_media").doc("stu_t51_1").set({
      ownerId: T51_OWNER,
      authorizedUids: [T51_OWNER, T51_TEACHER],
      studentId: "stu_t51_1",
      className: "7",
      section: "A",
      photoBase64: "BBBB",
      parentsPhotoBase64: "CCCC",
      updatedByUid: T51_OWNER,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("staff_media").doc("staff_t51_1").set({
      ownerId: T51_OWNER,
      staffId: "staff_t51_1",
      email: "t51_t1@school.in",
      photoBase64: "DDDD",
      updatedByUid: T51_OWNER,
      createdAt: now,
      updatedAt: now,
    });
  });

  const ownerDb = testEnv.authenticatedContext(T51_OWNER, { email: "t51_p0@school.in", email_verified: true }).firestore();
  const t1Db = testEnv.authenticatedContext(T51_TEACHER, { email: "t51_t1@school.in", email_verified: true }).firestore();
  const t2Db = testEnv.authenticatedContext(T51_TEACHER2, { email: "t51_t2@school.in", email_verified: true }).firestore();
  const parentDb = testEnv.authenticatedContext(T51_PARENT, { email: "t51_p@school.in", email_verified: true }).firestore();
  const busDb = testEnv.authenticatedContext(T51_BUS, { email: "t51_bus@school.in", email_verified: true }).firestore();

  // location_checkins: owner + self only; teacher2 denied
  await assertSucceeds(ownerDb.collection("location_checkins").where("ownerId", "==", T51_OWNER).get());
  await assertSucceeds(t1Db.collection("location_checkins").where("ownerId", "==", T51_OWNER).where("userId", "==", T51_TEACHER).get());
  await assertFails(t2Db.collection("location_checkins").doc("loc_t51_1").get());
  await assertFails(t2Db.collection("location_checkins").where("ownerId", "==", T51_OWNER).get());

  // staff_daily_attendance: owner + self only; teacher2 and parent denied
  await assertSucceeds(ownerDb.collection("staff_daily_attendance").where("ownerId", "==", T51_OWNER).get());
  await assertSucceeds(t1Db.collection("staff_daily_attendance").where("ownerId", "==", T51_OWNER).where("teacherAuthUid", "==", T51_TEACHER).get());
  await assertFails(t2Db.collection("staff_daily_attendance").doc("sda_t51_1").get());
  await assertFails(parentDb.collection("staff_daily_attendance").doc("sda_t51_1").get());

  // staff_profiles & staff_records: parents cannot read staff PII; teacher1 can
  await assertSucceeds(t1Db.collection("staff_records").doc("staff_t51_1").get());
  await assertFails(parentDb.collection("staff_records").doc("staff_t51_1").get());
  await assertFails(parentDb.collection("staff_profiles").doc(T51_TEACHER).get());

  // attendance_modification_logs & term_exam_marks: parents & drivers denied; academic staff allowed
  await assertSucceeds(t1Db.collection("attendance_modification_logs").doc("mod_t51_1").get());
  await assertFails(parentDb.collection("attendance_modification_logs").doc("mod_t51_1").get());
  await assertFails(busDb.collection("attendance_modification_logs").doc("mod_t51_1").get());
  await assertSucceeds(t1Db.collection("term_exam_marks").doc("tm_t51_1").get());
  await assertFails(parentDb.collection("term_exam_marks").doc("tm_t51_1").get());

  // exam_admit_cards: parent can read linked child card only, never classmate card
  await assertSucceeds(parentDb.collection("exam_admit_cards").doc("ac_t51_1").get());
  await assertFails(parentDb.collection("exam_admit_cards").doc("ac_t51_other").get());

  // app_notifications: owner cannot read private USER notification without applicantUid; parent cannot read APPROVED_STAFF
  await assertFails(ownerDb.collection("app_notifications").doc("notif_t51_private_t2").get());
  await assertSucceeds(t2Db.collection("app_notifications").doc("notif_t51_private_t2").get());
  await assertFails(parentDb.collection("app_notifications").doc("notif_t51_staff").get());

  // Split media collections: get succeeds for authorized users, list is NEVER allowed
  await assertSucceeds(t1Db.collection("student_document_blobs").doc("sdoc_t51_1").get());
  await assertSucceeds(parentDb.collection("student_document_blobs").doc("sdoc_t51_1").get());
  await assertFails(ownerDb.collection("student_document_blobs").where("ownerId", "==", T51_OWNER).get());
  await assertSucceeds(t1Db.collection("student_media").doc("stu_t51_1").get());
  await assertSucceeds(parentDb.collection("student_media").doc("stu_t51_1").get());
  await assertFails(t2Db.collection("student_media").doc("stu_t51_1").get());
  await assertFails(ownerDb.collection("student_media").where("ownerId", "==", T51_OWNER).get());
  await assertSucceeds(t1Db.collection("staff_media").doc("staff_t51_1").get());
  await assertFails(parentDb.collection("staff_media").doc("staff_t51_1").get());
  await assertFails(ownerDb.collection("staff_media").where("ownerId", "==", T51_OWNER).get());
});

test("T52: Exam soft-archive, restore, Super-Admin-only hard delete & audit_logs lifecycle across all exam modules", async () => {
  const now = new Date(Date.now() - 10000);
  const later = new Date(Date.now() - 2000);
  const T52_OWNER = "t52_owner_principal";
  const T52_SA = "t52_super_admin";
  const T52_ADMIN = "t52_lower_admin";
  const T52_DEL_TEACHER = "t52_del_teacher";
  const T52_PLAIN_TEACHER = "t52_plain_teacher";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(T52_OWNER).set({
      ...validSchoolSettingsPayload(now),
      ownerId: T52_OWNER,
      authorizedUids: [T52_OWNER, T52_SA, T52_ADMIN, T52_DEL_TEACHER, T52_PLAIN_TEACHER],
      authorizedEmails: ["t52_p@school.in", "t52_sa@school.in", "t52_adm@school.in", "t52_dt@school.in", "t52_pt@school.in"],
      roleByUid: {
        [T52_OWNER]: "PRINCIPAL",
        [T52_SA]: "super_admin",
        [T52_ADMIN]: "admin",
        [T52_DEL_TEACHER]: "TEACHER",
        [T52_PLAIN_TEACHER]: "TEACHER",
      },
      roleByEmail: {
        "t52_p@school.in": "PRINCIPAL",
        "t52_sa@school.in": "super_admin",
        "t52_adm@school.in": "admin",
        "t52_dt@school.in": "TEACHER",
        "t52_pt@school.in": "TEACHER",
      },
    });
    for (const [uid, role, email] of [
      [T52_OWNER, "PRINCIPAL", "t52_p@school.in"],
      [T52_SA, "super_admin", "t52_sa@school.in"],
      [T52_ADMIN, "admin", "t52_adm@school.in"],
      [T52_DEL_TEACHER, "TEACHER", "t52_dt@school.in"],
      [T52_PLAIN_TEACHER, "TEACHER", "t52_pt@school.in"],
    ]) {
      await db.collection("users").doc(uid).set(
        validUserRolePayload(uid, role, now, {
          ownerId: T52_OWNER,
          email,
          isOwner: uid === T52_SA,
          isSuperAdmin: uid === T52_SA,
        })
      );
    }
    await db.collection("user_permissions").doc(T52_DEL_TEACHER).set({
      ownerId: T52_OWNER,
      uid: T52_DEL_TEACHER,
      email: "t52_dt@school.in",
      role: "TEACHER",
      dataScope: "ASSIGNED_ONLY",
      modules: {
        term_exams: { view: "ALLOW", delete: "ALLOW" },
        mp_board_9_12: { view: "ALLOW", delete: "ALLOW" },
        dakshata: { view: "ALLOW", delete: "ALLOW" },
        competency: { view: "ALLOW", delete: "ALLOW" },
        rubrics: { view: "ALLOW", delete: "ALLOW" },
      },
      expiresAtMillis: 0,
      updatedByUid: T52_SA,
      updatedByName: "Super Admin",
      updatedAtMillis: Date.now() - 5000,
      createdAt: now,
      updatedAt: now,
    });

    await db.collection("term_exam_schedules").doc("t52_term_1").set({
      ownerId: T52_OWNER,
      academicSession: "2026-27",
      termType: "PRE_BOARD",
      wing: "HIGH_SCHOOL",
      className: "10",
      section: "A",
      subjectName: "Mathematics",
      examDateIso: "2026-12-10",
      maxMarks: 80,
      passingMarks: 27,
      isDeleted: false,
      createdByUid: T52_ADMIN,
      updatedByUid: T52_ADMIN,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("dakshata_exams").doc("t52_dak_1").set({
      ownerId: T52_OWNER,
      academicSession: "2026-27",
      examName: "Unit Test 1",
      examType: "UNIT_TEST",
      className: "6",
      section: "A",
      subjectName: "Hindi",
      maxMarks: 20,
      passingMarks: 7,
      status: "MARKS_ENTRY",
      isDeleted: false,
      createdByUid: T52_ADMIN,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("competency_written_tests").doc("t52_wt_1").set({
      ownerId: T52_OWNER,
      academicSession: "2026-27",
      assessmentDateIso: "2026-12-12",
      testName: "Decimal Test",
      className: "7",
      section: "A",
      subjectName: "Mathematics",
      maxMarks: 25,
      teacherUid: T52_ADMIN,
      questions: [{ questionNumber: 1, maxMarks: 25 }],
      studentScores: {},
      reviewStatus: "DRAFT",
      auditLogs: [],
      isDeleted: false,
      createdByUid: T52_ADMIN,
      updatedByUid: T52_ADMIN,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("assessment_rubrics").doc("t52_rub_1").set({
      ownerId: T52_OWNER,
      authorizedUids: [T52_OWNER, T52_SA, T52_ADMIN],
      titleEn: "Science Lab Rubric",
      titleHi: "विज्ञान रूब्रिक",
      className: "8",
      subject: "Science",
      assessmentType: "FA1",
      maxTotalMarks: 20,
      criteria: [{ id: "c1", title: "Observation", maxMarks: 20 }],
      active: true,
      isDeleted: false,
      createdByUid: T52_ADMIN,
      updatedByUid: T52_ADMIN,
      createdAt: now,
      updatedAt: now,
    });
  });

  const saDb = testEnv.authenticatedContext(T52_SA, { email: "t52_sa@school.in", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(T52_ADMIN, { email: "t52_adm@school.in", email_verified: true }).firestore();
  const principalDb = testEnv.authenticatedContext(T52_OWNER, { email: "t52_p@school.in", email_verified: true }).firestore();
  const delTeacherDb = testEnv.authenticatedContext(T52_DEL_TEACHER, { email: "t52_dt@school.in", email_verified: true }).firestore();
  const plainTeacherDb = testEnv.authenticatedContext(T52_PLAIN_TEACHER, { email: "t52_pt@school.in", email_verified: true }).firestore();

  const softArchiveFor = (uid, name) => ({
    isDeleted: true,
    deletedAt: Date.now(),
    deletedByUid: uid,
    deletedByName: name,
    deleteReason: "Cleanup",
    updatedByUid: uid,
    updatedAt: later,
  });
  const restoreFor = (uid) => ({
    isDeleted: false,
    restoredAt: Date.now(),
    restoredByUid: uid,
    updatedByUid: uid,
    updatedAt: later,
  });

  for (const [col, docId] of [
    ["term_exam_schedules", "t52_term_1"],
    ["dakshata_exams", "t52_dak_1"],
    ["competency_written_tests", "t52_wt_1"],
    ["assessment_rubrics", "t52_rub_1"],
  ]) {
    // Plain teacher without delete permission CANNOT archive or restore
    await assertFails(plainTeacherDb.collection(col).doc(docId).update(softArchiveFor(T52_PLAIN_TEACHER, "Plain")));

    // Teacher WITH module delete ALLOW CAN archive & restore
    await assertSucceeds(delTeacherDb.collection(col).doc(docId).update(softArchiveFor(T52_DEL_TEACHER, "DelTeacher")));
    await assertSucceeds(delTeacherDb.collection(col).doc(docId).update(restoreFor(T52_DEL_TEACHER)));

    // Lowercase admin & principal CAN archive & restore
    await assertSucceeds(adminDb.collection(col).doc(docId).update(softArchiveFor(T52_ADMIN, "Admin")));
    await assertSucceeds(principalDb.collection(col).doc(docId).update(restoreFor(T52_OWNER)));

    // Permanent hard delete DENIED for plainTeacher, delTeacher, admin, and principal
    await assertFails(plainTeacherDb.collection(col).doc(docId).delete());
    await assertFails(delTeacherDb.collection(col).doc(docId).delete());
    await assertFails(adminDb.collection(col).doc(docId).delete());
    await assertFails(principalDb.collection(col).doc(docId).delete());

    // Super Admin ONLY succeeds on permanent hard delete
    await assertSucceeds(saDb.collection(col).doc(docId).delete());
  }

  // Immutable audit_logs allows EXAM_ARCHIVED, EXAM_RESTORED, EXAM_PERMANENTLY_DELETED for authorized staff
  for (const action of ["EXAM_ARCHIVED", "EXAM_RESTORED", "EXAM_PERMANENTLY_DELETED"]) {
    await assertSucceeds(
      delTeacherDb.collection("audit_logs").doc(`t52_log_${action}`).set({
        ownerId: T52_OWNER,
        action,
        actorUid: T52_DEL_TEACHER,
        actorName: "DelTeacher",
        actorRole: "TEACHER",
        targetUid: "t52_term_1",
        targetName: "Pre-Board Math",
        targetEmail: "",
        details: `Mode=${action}`,
        timestampMillis: Date.now(),
        createdAt: later,
      })
    );
  }
});

test("Backup export and scoped reads for teacher_subject_mappings and learning_outcomes keep writes restricted and block outsiders/students/unauth", async () => {
  const now = new Date(Date.now() - 2000);
  const T53_OWNER = "t53_owner_1";
  const T53_SA = "t53_sa_bootstrap";
  const T53_ADMIN = "t53_admin_1";
  const T53_PRINCIPAL = "t53_principal_1";
  const T53_TEACHER_SELF = "t53_teacher_self";
  const T53_TEACHER_OTHER = "t53_teacher_other";
  const T53_STAFF_PENDING = "t53_staff_pending";
  const T53_STUDENT = "t53_student_1";
  const T53_OUTSIDER = "t53_outsider_1";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("school_settings").doc(T53_OWNER).set({
      ...validSchoolSettingsPayload(now),
      ownerId: T53_OWNER,
      authorizedUids: [T53_OWNER, T53_ADMIN, T53_PRINCIPAL, T53_TEACHER_SELF, T53_TEACHER_OTHER, T53_STUDENT],
      roleByUid: {
        [T53_OWNER]: "PRINCIPAL",
        [T53_ADMIN]: "ADMIN",
        [T53_PRINCIPAL]: "PRINCIPAL",
        [T53_TEACHER_SELF]: "TEACHER",
        [T53_TEACHER_OTHER]: "TEACHER",
        [T53_STUDENT]: "STUDENT",
      },
    });
    await db.collection("users").doc(T53_ADMIN).set({
      uid: T53_ADMIN, ownerId: T53_OWNER, role: "ADMIN", accountStatus: "APPROVED",
    });
    await db.collection("users").doc(T53_PRINCIPAL).set({
      uid: T53_PRINCIPAL, ownerId: T53_OWNER, role: "PRINCIPAL", accountStatus: "APPROVED",
    });
    await db.collection("users").doc(T53_TEACHER_SELF).set({
      uid: T53_TEACHER_SELF, ownerId: T53_OWNER, role: "TEACHER", accountStatus: "APPROVED",
    });
    await db.collection("users").doc(T53_TEACHER_OTHER).set({
      uid: T53_TEACHER_OTHER, ownerId: T53_OWNER, role: "TEACHER", accountStatus: "APPROVED",
    });
    await db.collection("users").doc(T53_STAFF_PENDING).set({
      uid: T53_STAFF_PENDING, ownerId: T53_OWNER, role: "TEACHER", accountStatus: "PENDING_APPROVAL",
    });
    await db.collection("users").doc(T53_STUDENT).set({
      uid: T53_STUDENT, ownerId: T53_OWNER, role: "STUDENT", accountStatus: "APPROVED",
    });

    // Mapping 1: minimal authorizedUids (owner only), matched via teacherUid / email
    await db.collection("teacher_subject_mappings").doc("t53_map_self").set({
      ownerId: T53_OWNER,
      authorizedUids: [T53_OWNER],
      teacherUserId: "TCH-5301",
      teacherAuthUid: "",
      teacherUid: T53_TEACHER_SELF,
      teacherName: "Self Teacher",
      teacherEmail: "self.teacher@school.edu",
      subjectName: "Hindi",
      className: "7",
      section: "A",
      periodsPerWeek: 6,
      active: true,
      createdByUid: T53_OWNER,
      createdAt: now,
      updatedAt: now,
    });
    // Mapping 2: matched strictly by verified email (empty teacherAuthUid, no teacherUid)
    await db.collection("teacher_subject_mappings").doc("t53_map_email").set({
      ownerId: T53_OWNER,
      authorizedUids: [T53_OWNER],
      teacherUserId: "TCH-5302",
      teacherAuthUid: "",
      teacherName: "Email Teacher",
      teacherEmail: "self.teacher@school.edu",
      subjectName: "Sanskrit",
      className: "7",
      section: "B",
      periodsPerWeek: 4,
      active: true,
      createdByUid: T53_OWNER,
      createdAt: now,
      updatedAt: now,
    });
    // Legacy doc missing ownerId & authorizedUids
    await db.collection("teacher_subject_mappings").doc("t53_map_legacy").set({
      teacherUserId: "TCH-LEG",
      teacherName: "Legacy Teacher",
      subjectName: "Math",
      className: "6",
      section: "A",
    });

    // Learning Outcome normal & legacy doc
    await db.collection("learning_outcomes").doc("t53_lo_1").set({
      ownerId: T53_OWNER,
      authorizedUids: [T53_OWNER],
      loCode: "HIN-701",
      className: "7",
      subject: "Hindi",
      domain: "Reading",
      descriptionEn: "Reads comprehension passage",
      descriptionHi: "गद्यांश समझता है",
      active: true,
      createdByUid: T53_OWNER,
      updatedByUid: T53_OWNER,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("learning_outcomes").doc("t53_lo_legacy").set({
      loCode: "HIN-LEG",
      className: "7",
      subject: "Hindi",
    });
  });

  const saVerifiedDb = testEnv.authenticatedContext(T53_SA, {
    email: "jaiswaldilip8@gmail.com",
    email_verified: true,
  }).firestore();
  const saUnverifiedDb = testEnv.authenticatedContext(T53_SA, {
    email: "jaiswaldilip8@gmail.com",
    email_verified: false,
  }).firestore();
  const ownerDb = testEnv.authenticatedContext(T53_OWNER).firestore();
  const adminDb = testEnv.authenticatedContext(T53_ADMIN).firestore();
  const principalDb = testEnv.authenticatedContext(T53_PRINCIPAL).firestore();
  const teacherSelfDb = testEnv.authenticatedContext(T53_TEACHER_SELF, {
    email: "self.teacher@school.edu",
    email_verified: true,
  }).firestore();
  const teacherSelfUnverifiedEmailDb = testEnv.authenticatedContext("t53_other_uid", {
    email: "self.teacher@school.edu",
    email_verified: false,
  }).firestore();
  const teacherOtherDb = testEnv.authenticatedContext(T53_TEACHER_OTHER).firestore();
  const pendingStaffDb = testEnv.authenticatedContext(T53_STAFF_PENDING).firestore();
  const studentDb = testEnv.authenticatedContext(T53_STUDENT).firestore();
  const outsiderDb = testEnv.authenticatedContext(T53_OUTSIDER).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // 1. Verified bootstrap Super Admin can run unfiltered chunked backup list queries (incl. legacy docs)
  const mapSnap = await assertSucceeds(saVerifiedDb.collection("teacher_subject_mappings").orderBy("__name__").limit(100).get());
  if (!mapSnap.docs.some((d) => d.id === "t53_map_legacy")) {
    throw new Error("Expected legacy teacher_subject_mappings doc in bootstrap backup query");
  }
  const loSnap = await assertSucceeds(saVerifiedDb.collection("learning_outcomes").orderBy("__name__").limit(100).get());
  if (!loSnap.docs.some((d) => d.id === "t53_lo_legacy")) {
    throw new Error("Expected legacy learning_outcomes doc in bootstrap backup query");
  }

  // Unverified spoofed owner email is DENIED
  await assertFails(saUnverifiedDb.collection("teacher_subject_mappings").doc("t53_map_self").get());
  await assertFails(saUnverifiedDb.collection("learning_outcomes").doc("t53_lo_1").get());

  // 2. Owner, Admin, and Principal can read owner-scoped records
  for (const db of [ownerDb, adminDb, principalDb]) {
    await assertSucceeds(db.collection("teacher_subject_mappings").where("ownerId", "==", T53_OWNER).get());
    await assertSucceeds(db.collection("learning_outcomes").where("ownerId", "==", T53_OWNER).get());
  }

  // 3. Teacher can read own mapping via teacherUid or verified email, NOT other teacher's mapping
  await assertSucceeds(teacherSelfDb.collection("teacher_subject_mappings").doc("t53_map_self").get());
  await assertSucceeds(teacherSelfDb.collection("teacher_subject_mappings").doc("t53_map_email").get());
  await assertFails(teacherSelfUnverifiedEmailDb.collection("teacher_subject_mappings").doc("t53_map_email").get());
  await assertFails(teacherOtherDb.collection("teacher_subject_mappings").doc("t53_map_self").get());
  await assertFails(outsiderDb.collection("teacher_subject_mappings").doc("t53_map_self").get());
  await assertFails(unauthDb.collection("teacher_subject_mappings").doc("t53_map_self").get());

  // 4. learning_outcomes readable by approved school staff, DENIED to pending staff, student, outsider, unauth
  await assertSucceeds(teacherSelfDb.collection("learning_outcomes").where("ownerId", "==", T53_OWNER).get());
  await assertSucceeds(teacherOtherDb.collection("learning_outcomes").doc("t53_lo_1").get());
  await assertFails(pendingStaffDb.collection("learning_outcomes").doc("t53_lo_1").get());
  await assertFails(studentDb.collection("learning_outcomes").doc("t53_lo_1").get());
  await assertFails(outsiderDb.collection("learning_outcomes").doc("t53_lo_1").get());
  await assertFails(unauthDb.collection("learning_outcomes").doc("t53_lo_1").get());

  // 5. Writes remain strictly restricted (teacher, student, outsider CANNOT write or delete)
  await assertFails(teacherSelfDb.collection("teacher_subject_mappings").doc("t53_map_self").update({ periodsPerWeek: 10, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(teacherSelfDb.collection("teacher_subject_mappings").doc("t53_map_self").delete());
  await assertFails(teacherSelfDb.collection("learning_outcomes").doc("t53_lo_1").update({ active: false, updatedByUid: T53_TEACHER_SELF, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(teacherSelfDb.collection("learning_outcomes").doc("t53_lo_1").delete());
  await assertFails(studentDb.collection("learning_outcomes").doc("t53_lo_1").delete());
  await assertFails(outsiderDb.collection("teacher_subject_mappings").doc("t53_map_self").delete());
});




