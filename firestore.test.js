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
const TEACHER1_UID = "teacher_incharge_1";
const TEACHER2_UID = "teacher_incharge_2";
const CLASS_TEACHER_UID = "class_teacher_3";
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
    await ctx
      .firestore()
      .collection("school_settings")
      .doc(OWNER_UID)
      .set(validSchoolSettingsPayload(now));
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

  // Teacher & Parent CANNOT forge or delete Principal emergency broadcasts
  await assertFails(
    teacherDb.collection("school_announcements").doc("alert_fake").set({
      ...alertPayload,
      createdByUid: TEACHER1_UID,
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




