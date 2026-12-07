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
  // Teacher cannot create exams
  await assertFails(
    assignedTeacherDb.collection("pratibha_parv_exams").doc(`${OWNER_UID}_pp2026_6_a_teacher`).set({
      ...examPayload,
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














