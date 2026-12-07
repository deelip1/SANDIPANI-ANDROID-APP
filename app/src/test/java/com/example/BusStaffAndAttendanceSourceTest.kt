package com.example

import com.example.data.model.AttendanceRecord
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusTripType
import com.example.data.model.EffectivePermissions
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TransportAttendanceRecord
import com.example.data.repository.AttendanceCounts
import com.example.data.repository.BusAttendanceCrossCheckHelper
import com.example.data.repository.FirestoreAttendanceRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BusStaffAndAttendanceSourceTest {

    @Test
    fun busStaffRole_isTransportCrewAndMapsToBusStaffSourceRole() {
        assertTrue(StaffRole.BUS_STAFF.isTransportCrew)
        assertEquals(StaffRole.ATTENDANCE_SOURCE_BUS_STAFF, StaffRole.BUS_STAFF.toAttendanceSourceRole())
        assertEquals(StaffRole.ATTENDANCE_SOURCE_TEACHER, StaffRole.TEACHER.toAttendanceSourceRole())
        assertEquals(StaffRole.BUS_STAFF, StaffRole.safeValueOf("BUS_STAFF"))
        assertEquals(StaffRole.BUS_STAFF, StaffRole.safeValueOf("Bus Staff"))
        assertTrue(StaffRole.BUS_STAFF in StaffRole.ASSIGNABLE_SCHOOL_ROLES)
        assertTrue(StaffRole.BUS_STAFF in StaffRole.SELF_REGISTERABLE_ROLES)

        val perms = EffectivePermissions.from(SchoolSettings(), StaffRole.BUS_STAFF)
        assertTrue(perms.canMarkTransportAttendance)
        assertTrue(perms.isTransportOnlyUser)
        assertFalse(perms.canMarkAttendance)
        assertFalse(perms.canViewAttendance)
    }

    @Test
    fun attendancePayloads_includeMarkedByUidAndSourceRole() {
        val counts = AttendanceCounts(totalStudents = 2, presentCount = 2, absentCount = 0, leaveCount = 0)
        val createMap = FirestoreAttendanceRepository.buildCreatePayload(
            ownerId = "owner_1",
            authorizedUids = listOf("owner_1", "teacher_uid_42"),
            dateIso = "2026-12-04",
            className = "6",
            section = "A",
            counts = counts,
            entries = mapOf("stu_1" to "PRESENT", "stu_2" to "PRESENT"),
            markedByUid = "teacher_uid_42",
            markedByName = "Sunita Sharma",
            markedByRole = StaffRole.TEACHER
        )
        assertEquals("teacher_uid_42", createMap["markedBy"])
        assertEquals("Teacher", createMap["role"])
        assertEquals("teacher_uid_42", createMap["markedByUid"])

        val updateMap = FirestoreAttendanceRepository.buildUpdatePayload(
            counts = counts,
            entries = mapOf("stu_1" to "PRESENT", "stu_2" to "ABSENT"),
            markedByUid = "teacher_uid_42",
            markedByName = "Sunita Sharma",
            markedByRole = StaffRole.TEACHER
        )
        assertEquals("teacher_uid_42", updateMap["markedBy"])
        assertEquals("Teacher", updateMap["role"])
    }

    @Test
    fun attendanceModels_resolveMarkedByAndSourceRoleWithBackwardCompatibleFallbacks() {
        val explicitClassRecord = AttendanceRecord(
            markedByUid = "legacy_uid",
            markedBy = "uid_teacher_9",
            markedByRole = StaffRole.TEACHER.name,
            role = StaffRole.ATTENDANCE_SOURCE_TEACHER
        )
        assertEquals("uid_teacher_9", explicitClassRecord.resolvedMarkedByUid)
        assertEquals("Teacher", explicitClassRecord.resolvedAttendanceSourceRole)

        val legacyClassRecord = AttendanceRecord(
            markedByUid = "legacy_teacher_uid",
            markedByRole = StaffRole.TEACHER.name
        )
        assertEquals("legacy_teacher_uid", legacyClassRecord.resolvedMarkedByUid)
        assertEquals("Teacher", legacyClassRecord.resolvedAttendanceSourceRole)

        val busRecord = TransportAttendanceRecord(
            markedByUid = "bus_staff_uid_7",
            markedBy = "bus_staff_uid_7",
            markedByRole = StaffRole.BUS_STAFF.name,
            role = StaffRole.ATTENDANCE_SOURCE_BUS_STAFF
        )
        assertEquals("bus_staff_uid_7", busRecord.resolvedMarkedByUid)
        assertEquals("Bus Staff", busRecord.resolvedAttendanceSourceRole)
    }

    @Test
    fun teacherDashboardAttendanceSourceSummary_displaysTeacherAndBusStaffSources() {
        val stu1 = Student(id = "stu_1", name = "Aarav", className = "6", section = "A", busRouteNo = "Route-05")
        val stu2 = Student(id = "stu_2", name = "Diya", className = "6", section = "A", busRouteNo = "Route-05")
        val otherClassStu = Student(id = "stu_99", name = "Other", className = "8", section = "B", busRouteNo = "Route-05")

        val classRec = AttendanceRecord(
            id = "rec_6a",
            dateIso = "2026-12-04",
            className = "6",
            section = "A",
            totalStudents = 2,
            presentCount = 2,
            absentCount = 0,
            leaveCount = 0,
            entries = mapOf("stu_1" to "PRESENT", "stu_2" to "PRESENT"),
            markedByUid = "teacher_uid_100",
            markedBy = "teacher_uid_100",
            markedByName = "Sunita Sharma",
            markedByRole = StaffRole.TEACHER.name,
            role = StaffRole.ATTENDANCE_SOURCE_TEACHER
        )
        val busRec = TransportAttendanceRecord(
            id = "bus_r5",
            dateIso = "2026-12-04",
            routeId = "route_05",
            routeNo = "Route-05",
            busNumber = "MP-42-P-0505",
            tripType = BusTripType.MORNING_PICKUP.name,
            entries = mapOf(
                stu1.id to BusBoardingStatus.BOARDED.name,
                stu2.id to BusBoardingStatus.ABSENT.name,
                otherClassStu.id to BusBoardingStatus.BOARDED.name
            ),
            markedByUid = "bus_staff_uid_200",
            markedBy = "bus_staff_uid_200",
            markedByName = "Ramesh Patel",
            markedByRole = StaffRole.BUS_STAFF.name,
            role = StaffRole.ATTENDANCE_SOURCE_BUS_STAFF
        )

        val summary = BusAttendanceCrossCheckHelper.buildDashboardAttendanceSourceSummary(
            accessibleStudents = listOf(stu1, stu2),
            todayClassRecords = listOf(classRec),
            todayTransportRecords = listOf(busRec)
        )

        assertTrue(summary.hasAnySourceData)
        assertEquals(2, summary.teacherMarkedStudentCount)
        assertEquals(2, summary.busStaffMarkedStudentCount)
        assertEquals(1, summary.busStaffPickedUpStudentCount)
        assertEquals(2, summary.sourceEntries.size)

        val teacherSource = summary.sourceEntries[0]
        assertEquals("Teacher", teacherSource.sourceRole)
        assertEquals("teacher_uid_100", teacherSource.markedByUid)
        assertFalse(teacherSource.isBusStaffSource)

        val busSource = summary.sourceEntries[1]
        assertEquals("Bus Staff", busSource.sourceRole)
        assertEquals("bus_staff_uid_200", busSource.markedByUid)
        assertTrue(busSource.isBusStaffSource)
        assertEquals(1, busSource.presentOrPickedUpCount)
        assertEquals(2, busSource.totalMarkedCount)
    }
}
