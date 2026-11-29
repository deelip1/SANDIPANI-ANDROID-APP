package com.example

import com.example.data.model.AttendanceLockStatus
import com.example.data.model.AttendanceModificationAudit
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.ClassPermissionFlags
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.ClassTeacherBusConfirmation
import com.example.data.model.NotificationDeliveryChannel
import com.example.data.model.NotificationDeliveryLog
import com.example.data.model.NotificationDeliveryStatus
import com.example.data.model.NotificationTemplateConfig
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentTimelineEventType
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TransportAttendanceRecord
import com.example.util.AdvancedAttendanceAndPermissionHelper
import com.example.util.TeacherIdentitySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdvancedAttendanceAndPermissionHelperTest {

    private val subjectTeacherIdentity = TeacherIdentitySnapshot(
        uniqueUserId = "TCH-2001",
        authUid = "uid_sub_teacher",
        email = "english@school.in",
        approvedAssignedClasses = listOf("6", "7", "8", "9"),
        approvedAssignedSections = listOf("A", "B")
    )

    private val classTeacherIdentity = TeacherIdentitySnapshot(
        uniqueUserId = "TCH-1001",
        authUid = "uid_class_teacher",
        email = "ct8a@school.in",
        approvedAssignedClasses = listOf("6", "7", "8", "9"),
        approvedAssignedSections = listOf("A", "B")
    )

    @Test
    fun testE_subjectTeacherWithoutAttendancePermissionIsViewOnly() {
        val mappings = listOf(
            TeacherSubjectMapping(
                id = "m1",
                teacherUserId = "TCH-2001",
                teacherAuthUid = "uid_sub_teacher",
                className = "8",
                section = "A",
                subjectName = "English",
                active = true
            ),
            TeacherSubjectMapping(
                id = "m2",
                teacherUserId = "TCH-2001",
                teacherAuthUid = "uid_sub_teacher",
                className = "9",
                section = "A",
                subjectName = "English",
                active = true
            )
        )

        val caps8A = AdvancedAttendanceAndPermissionHelper.resolveClassCapabilities(
            role = StaffRole.TEACHER,
            identity = subjectTeacherIdentity,
            className = "8",
            section = "A",
            dateIso = "2026-07-15",
            classTeacherAssignments = emptyList(),
            delegations = emptyList(),
            subjectMappings = mappings,
            permissionGrant = null
        )

        assertTrue("Subject teacher should be allowed to view students", caps8A.canViewStudents)
        assertTrue("Subject teacher should be recognized as subject teacher", caps8A.isSubjectTeacherForThisClass)
        assertTrue("Subject teacher must be in view-only mode by default", caps8A.isViewOnlySubjectAccess)
        assertFalse("Test E: Subject teacher without grant MUST be denied marking attendance", caps8A.canMarkAttendance)
        assertFalse("Subject teacher cannot modify locked attendance", caps8A.canModifyLockedAttendance)
        assertFalse("Subject teacher cannot edit student profile by default", caps8A.canEditAnyStudentField)
    }

    @Test
    fun testF_adminGrantsSubjectTeacherAttendancePermissionForOneClassOnly() {
        val grantOnly8A = TeacherPermissionGrant(
            id = "uid_sub_teacher",
            ownerId = "owner_1",
            teacherUid = "uid_sub_teacher",
            teacherName = "English Teacher",
            isClassTeacher = false,
            globalMarkAttendance = false,
            classSpecificGrants = mapOf(
                TeacherPermissionGrant.normalizeClassSectionKey("8", "A") to ClassPermissionFlags(
                    canViewStudents = true,
                    canViewAttendance = true,
                    canMarkAttendance = true,
                    canEditAttendanceBeforeLock = true,
                    canUpdateStudentMobile = true
                )
            )
        )

        val caps8A = AdvancedAttendanceAndPermissionHelper.resolveClassCapabilities(
            role = StaffRole.TEACHER,
            identity = subjectTeacherIdentity,
            className = "8",
            section = "A",
            dateIso = "2026-07-15",
            classTeacherAssignments = emptyList(),
            delegations = emptyList(),
            subjectMappings = emptyList(),
            permissionGrant = grantOnly8A
        )

        val caps9A = AdvancedAttendanceAndPermissionHelper.resolveClassCapabilities(
            role = StaffRole.TEACHER,
            identity = subjectTeacherIdentity,
            className = "9",
            section = "A",
            dateIso = "2026-07-15",
            classTeacherAssignments = emptyList(),
            delegations = emptyList(),
            subjectMappings = emptyList(),
            permissionGrant = grantOnly8A
        )

        assertTrue("Test F: Granted class 8-A must allow marking attendance", caps8A.canMarkAttendance)
        assertTrue("Granted class 8-A allows mobile edit", caps8A.canUpdateStudentMobile)
        assertFalse("Test F: Non-granted class 9-A must remain denied for marking", caps9A.canMarkAttendance)
        assertFalse("Non-granted class 9-A must remain denied for editing", caps9A.canEditAnyStudentField)
    }

    @Test
    fun classTeacherCanMarkOwnClassOnlyAndIsViewOnlyInOtherSubjectClasses() {
        val ctAssignments = listOf(
            ClassTeacherAssignment(
                id = "ct_8A",
                className = "8",
                section = "A",
                teacherUserId = "TCH-1001",
                teacherAuthUid = "uid_class_teacher",
                teacherName = "Class Teacher 8A",
                active = true
            )
        )

        val capsOwn = AdvancedAttendanceAndPermissionHelper.resolveClassCapabilities(
            role = StaffRole.TEACHER,
            identity = classTeacherIdentity,
            className = "8",
            section = "A",
            dateIso = "2026-07-15",
            classTeacherAssignments = ctAssignments,
            delegations = emptyList(),
            subjectMappings = emptyList(),
            permissionGrant = null
        )

        val capsOther = AdvancedAttendanceAndPermissionHelper.resolveClassCapabilities(
            role = StaffRole.TEACHER,
            identity = classTeacherIdentity,
            className = "7",
            section = "B",
            dateIso = "2026-07-15",
            classTeacherAssignments = ctAssignments,
            delegations = emptyList(),
            subjectMappings = emptyList(),
            permissionGrant = null
        )

        assertTrue("Class Teacher can mark own class 8-A", capsOwn.canMarkAttendance)
        assertTrue("Recognized as Class Teacher for 8-A", capsOwn.isClassTeacherForThisClass)
        assertFalse("Class Teacher cannot mark another subject class 7-B without grant", capsOther.canMarkAttendance)
        assertTrue("Other subject class 7-B is view-only", capsOther.isViewOnlySubjectAccess)
    }

    @Test
    fun testG_and_testH_busScopeAndSeparateArrivalDepartureTimeline() {
        val route1 = BusRoute(
            id = "route_1",
            routeNo = "R-01",
            busNumber = "MP-42-P-1011",
            driverUid = "uid_driver_1",
            conductorUid = "uid_cond_1",
            active = true
        )
        val route2 = BusRoute(
            id = "route_2",
            routeNo = "R-02",
            busNumber = "MP-42-P-2022",
            driverUid = "uid_driver_2",
            conductorUid = "uid_cond_2",
            active = true
        )

        val s1 = Student(id = "stu_1", name = "Aarav Sharma", className = "8", section = "A", busRouteNo = "R-01")
        val s2 = Student(id = "stu_2", name = "Priya Verma", className = "8", section = "A", busRouteNo = "R-02")

        val crewRoutes = AdvancedAttendanceAndPermissionHelper.filterAssignedRoutesForCrew(
            role = StaffRole.CONDUCTOR,
            uid = "uid_cond_1",
            staffUniqueId = "",
            routes = listOf(route1, route2)
        )
        assertEquals(1, crewRoutes.size)
        assertEquals("R-01", crewRoutes.first().routeNo)

        val bus1Students = AdvancedAttendanceAndPermissionHelper.studentsAssignedToRoute(listOf(s1, s2), route1)
        assertEquals(listOf("stu_1"), bus1Students.map { it.id })

        val arrivalRec = TransportAttendanceRecord(
            id = "2026-07-15_R-01_MORNING_PICKUP",
            dateIso = "2026-07-15",
            routeNo = "R-01",
            busNumber = "MP-42-P-1011",
            tripType = BusTripType.MORNING_PICKUP.name,
            attendanceEvent = "ARRIVAL",
            lockStatus = AttendanceLockStatus.LOCKED.name,
            markedByName = "Conductor 1",
            entries = mapOf("stu_1" to BusBoardingStatus.BOARDED.name),
            entryTimestamps = mapOf("stu_1" to "07:45 AM")
        )
        val departureRec = TransportAttendanceRecord(
            id = "2026-07-15_R-01_AFTERNOON_DROP",
            dateIso = "2026-07-15",
            routeNo = "R-01",
            busNumber = "MP-42-P-1011",
            tripType = BusTripType.AFTERNOON_DROP.name,
            attendanceEvent = "DEPARTURE",
            lockStatus = AttendanceLockStatus.LOCKED.name,
            markedByName = "Conductor 1",
            entries = mapOf("stu_1" to BusBoardingStatus.PARENT_PICKUP.name),
            entryTimestamps = mapOf("stu_1" to "02:30 PM")
        )
        val classRec = AttendanceRecord(
            id = "2026-07-15_8_A",
            dateIso = "2026-07-15",
            className = "8",
            section = "A",
            lockStatus = AttendanceLockStatus.LOCKED.name,
            markedByName = "Class Teacher 8A",
            entries = mapOf("stu_1" to AttendanceStatus.PRESENT.name)
        )
        val teacherConfirmation = ClassTeacherBusConfirmation(
            id = "conf_1",
            dateIso = "2026-07-15",
            className = "8",
            section = "A",
            attendanceEvent = "ARRIVAL",
            teacherName = "Class Teacher 8A",
            status = "CONFIRMED",
            remarks = "Verified all students"
        )
        val adminAudit = AttendanceModificationAudit(
            id = "aud_1",
            dateIso = "2026-07-15",
            className = "8",
            section = "A",
            attendanceEvent = "CLASS",
            modifiedByName = "Principal",
            modifiedByRole = StaffRole.PRINCIPAL.name,
            reason = "Late arrival with parent letter",
            previousEntriesSnapshot = mapOf("stu_1" to "ABSENT"),
            newEntriesSnapshot = mapOf("stu_1" to "PRESENT")
        )

        val timeline = AdvancedAttendanceAndPermissionHelper.buildStudentDailyTimeline(
            student = s1,
            dateIso = "2026-07-15",
            classRecords = listOf(classRec),
            transportRecords = listOf(arrivalRec, departureRec),
            confirmations = listOf(teacherConfirmation),
            modificationAudits = listOf(adminAudit)
        )

        val types = timeline.map { it.eventType }
        assertTrue("Arrival preserved", StudentTimelineEventType.BUS_ARRIVAL in types)
        assertTrue("Class attendance preserved", StudentTimelineEventType.SCHOOL_ATTENDANCE in types)
        assertTrue("Test K: Class teacher review confirmation preserved separately", StudentTimelineEventType.CLASS_TEACHER_CONFIRMATION in types)
        assertTrue("Test H: Departure / Parent Pickup preserved separately", StudentTimelineEventType.PARENT_PICKUP in types)
        assertTrue("Test J: Admin correction audit preserved", StudentTimelineEventType.ADMIN_CORRECTION in types)
        assertEquals(5, timeline.size)
    }

    @Test
    fun testI_and_testJ_lockedAttendanceOnlyEditableByPrincipalOrAdmin() {
        assertFalse("Test I: Driver blocked from editing LOCKED attendance",
            AdvancedAttendanceAndPermissionHelper.canEditAttendanceRecord(StaffRole.DRIVER, AttendanceLockStatus.LOCKED))
        assertFalse("Test I: Conductor blocked from editing LOCKED attendance",
            AdvancedAttendanceAndPermissionHelper.canEditAttendanceRecord(StaffRole.CONDUCTOR, AttendanceLockStatus.LOCKED))
        assertFalse("Test I: Teacher blocked from editing LOCKED attendance",
            AdvancedAttendanceAndPermissionHelper.canEditAttendanceRecord(StaffRole.TEACHER, AttendanceLockStatus.LOCKED))
        assertFalse("Non-admin blocked from editing ADMIN_EDITED attendance",
            AdvancedAttendanceAndPermissionHelper.canEditAttendanceRecord(StaffRole.TEACHER, AttendanceLockStatus.ADMIN_EDITED))

        assertTrue("Test J: Principal can edit LOCKED attendance",
            AdvancedAttendanceAndPermissionHelper.canEditAttendanceRecord(StaffRole.PRINCIPAL, AttendanceLockStatus.LOCKED))
        assertTrue("Test J: Admin can edit LOCKED attendance",
            AdvancedAttendanceAndPermissionHelper.canEditAttendanceRecord(StaffRole.ADMIN, AttendanceLockStatus.LOCKED))
        assertTrue("Draft attendance remains editable before lock",
            AdvancedAttendanceAndPermissionHelper.canEditAttendanceRecord(StaffRole.CONDUCTOR, AttendanceLockStatus.DRAFT))
    }

    @Test
    fun testL_idempotentNotificationKeysAndHonestFailureMetrics() {
        val key1 = AdvancedAttendanceAndPermissionHelper.buildNotificationIdempotencyKey(
            ownerId = "owner_1",
            dateIso = "2026-07-15",
            eventCode = "ARRIVAL",
            routeNo = "R-01",
            studentId = "stu_1",
            channel = NotificationDeliveryChannel.SMS
        )
        val key2 = AdvancedAttendanceAndPermissionHelper.buildNotificationIdempotencyKey(
            ownerId = "owner_1",
            dateIso = "2026-07-15",
            eventCode = "arrival",
            routeNo = "R-01",
            studentId = "stu_1",
            channel = NotificationDeliveryChannel.SMS
        )
        assertEquals("Idempotency keys must be deterministic to prevent duplicates", key1, key2)

        val stu = Student(id = "stu_1", name = "Aarav", className = "8", section = "A", busRouteNo = "R-01")
        val rendered = AdvancedAttendanceAndPermissionHelper.renderParentAttendanceMessage(
            config = NotificationTemplateConfig(preferredLanguage = "BILINGUAL"),
            student = stu,
            dateIso = "2026-07-15",
            timeLabel = "07:45 AM",
            busNumber = "MP-42-P-1011",
            routeNo = "R-01",
            eventCode = "ARRIVAL",
            status = BusBoardingStatus.BOARDED
        )
        assertTrue(rendered.contains("Aarav"))
        assertTrue(rendered.contains("MP-42-P-1011"))

        val logs = listOf(
            NotificationDeliveryLog(
                id = key1,
                dateIso = "2026-07-15",
                deliveryStatus = NotificationDeliveryStatus.FAILED.name,
                errorDetails = "SMS Gateway not configured"
            ),
            NotificationDeliveryLog(
                id = "${key1}_wa",
                dateIso = "2026-07-15",
                deliveryStatus = NotificationDeliveryStatus.PENDING.name,
                errorDetails = "Queued for assisted dispatch"
            )
        )
        val metrics = AdvancedAttendanceAndPermissionHelper.computePrincipalBusControlMetrics(
            dateIso = "2026-07-15",
            students = listOf(stu),
            routes = listOf(BusRoute(id = "r1", routeNo = "R-01", active = true)),
            transportRecords = emptyList(),
            deliveryLogs = logs
        )
        assertEquals("Test L: Must NEVER falsely report unconfigured messages as SENT", 0, metrics.sentDeliveries)
        assertEquals(1, metrics.failedDeliveries)
        assertEquals(1, metrics.pendingDeliveries)
    }
}
