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
