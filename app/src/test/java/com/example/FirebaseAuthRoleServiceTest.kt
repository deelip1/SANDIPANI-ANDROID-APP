package com.example

import com.example.auth.AuthRolePolicy
import com.example.auth.FirebaseAuthRoleService
import com.example.auth.LoginPortalChoice
import com.example.auth.RoleAssignmentSpec
import com.example.auth.UserAuthRoleProfile
import com.example.data.model.AccountStatus
import com.example.data.model.EffectivePermissions
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseAuthRoleServiceTest {

    @Test
    fun `core attendance roles include Principal, Admin, Teacher, Bus Staff, Bus In-Charge, Driver, and Conductor`() {
        val core = FirebaseAuthRoleService.CORE_ATTENDANCE_ROLES
        assertEquals(7, core.size)
        assertTrue(StaffRole.PRINCIPAL in core)
        assertTrue(StaffRole.ADMIN in core)
        assertTrue(StaffRole.TEACHER in core)
        assertTrue(StaffRole.BUS_STAFF in core)
        assertTrue(StaffRole.BUS_INCHARGE in core)
        assertTrue(StaffRole.DRIVER in core)
        assertTrue(StaffRole.CONDUCTOR in core)

        assertTrue(StaffRole.BUS_INCHARGE.isTransportCrew)
        assertTrue(StaffRole.DRIVER.isTransportCrew)
        assertTrue(StaffRole.CONDUCTOR.isTransportCrew)
        assertFalse(StaffRole.TEACHER.isTransportCrew)
        assertEquals("BUS", StaffProfile.rolePrefix(StaffRole.BUS_INCHARGE))
    }

    @Test
    fun `Bus In-Charge role is strictly transport-scoped and cannot escalate to Admin or Teacher portals`() {
        val perms = EffectivePermissions.from(SchoolSettings(), StaffRole.BUS_INCHARGE)
        assertTrue(perms.isTransportOnlyUser)
        assertTrue(perms.canMarkTransportAttendance)
        assertTrue(perms.canAssignStudentRoutes)
        assertFalse(perms.canMarkAttendance)
        assertFalse(perms.canManageBusRoutes)
        assertFalse(perms.canManagePermissions)
        assertFalse(perms.canDeleteStudent)

        val crewPortal = AuthRolePolicy.evaluateLoginAccess(
            authoritativeRole = StaffRole.BUS_INCHARGE,
            requestedPortal = LoginPortalChoice.TRANSPORT_CREW
        )
        assertEquals(StaffRole.BUS_INCHARGE, crewPortal.effectiveRole)
        assertNull(crewPortal.accessDeniedReason)

        val adminAttempt = AuthRolePolicy.evaluateLoginAccess(
            authoritativeRole = StaffRole.BUS_INCHARGE,
            requestedPortal = LoginPortalChoice.ADMIN_PRINCIPAL
        )
        assertEquals(StaffRole.BUS_INCHARGE, adminAttempt.effectiveRole)
        assertFalse(adminAttempt.effectiveAsAdminPrincipal)
        assertNotNull(adminAttempt.accessDeniedReason)
    }

    @Test
    fun `UserAuthRoleProfile enforces assignment-scoped class and bus route authorization`() {
        val classTeacher = UserAuthRoleProfile(
            uid = "ct_1",
            ownerId = "owner_1",
            role = StaffRole.TEACHER.name,
            accountStatus = AccountStatus.APPROVED.name,
            isClassTeacher = true,
            classTeacherClass = "8",
            classTeacherSection = "A",
            assignedClasses = listOf("8", "9"),
            assignedSections = listOf("A", "B"),
            assignedClassSections = listOf("8_A"),
            canMarkClassAttendance = false
        )
        assertTrue(classTeacher.isAssignedToClassSection("8", "A"))
        assertFalse(classTeacher.isAssignedToClassSection("9", "B"))
        assertFalse(classTeacher.isAssignedToBusRoute("route_1", "Route-01"))

        val subjectTeacherNoPerm = UserAuthRoleProfile(
            uid = "st_1",
            ownerId = "owner_1",
            role = StaffRole.TEACHER.name,
            accountStatus = AccountStatus.APPROVED.name,
            isClassTeacher = false,
            assignedClasses = listOf("8", "9"),
            assignedSections = listOf("A", "B"),
            assignedClassSections = listOf("8_A", "9_B"),
            canMarkClassAttendance = false
        )
        assertFalse(subjectTeacherNoPerm.isAssignedToClassSection("8", "A"))
        assertFalse(subjectTeacherNoPerm.isAssignedToClassSection("9", "B"))

        val subjectTeacherGranted = subjectTeacherNoPerm.copy(
            assignedClassSections = listOf("9_B"),
            assignedClasses = emptyList(),
            assignedSections = emptyList(),
            canMarkClassAttendance = true
        )
        assertTrue(subjectTeacherGranted.isAssignedToClassSection("9", "B"))
        assertFalse(subjectTeacherGranted.isAssignedToClassSection("8", "A"))

        val busIncharge = UserAuthRoleProfile(
            uid = "bi_1",
            ownerId = "owner_1",
            role = StaffRole.BUS_INCHARGE.name,
            accountStatus = AccountStatus.APPROVED.name,
            assignedBusRouteIds = listOf("route_1"),
            assignedBusRouteNos = listOf("Route-01"),
            canMarkBusAttendance = true
        )
        assertTrue(busIncharge.isAssignedToBusRoute("route_1", "Route-01"))
        assertFalse(busIncharge.isAssignedToBusRoute("route_2", "Route-02"))
        assertFalse(busIncharge.isAssignedToClassSection("8", "A"))

        val pendingBusIncharge = busIncharge.copy(accountStatus = AccountStatus.PENDING_APPROVAL.name)
        assertFalse(pendingBusIncharge.isAssignedToBusRoute("route_1", "Route-01"))

        val admin = UserAuthRoleProfile(
            uid = "adm_1",
            ownerId = "owner_1",
            role = StaffRole.ADMIN.name,
            accountStatus = AccountStatus.APPROVED.name
        )
        assertTrue(admin.isAssignedToClassSection("12", "C"))
        assertTrue(admin.isAssignedToBusRoute("route_99", "Route-99"))
    }

    @Test
    fun `FirebaseAuthRoleService builds normalized canonical class section keys and role specs`() {
        assertEquals("8_A", FirebaseAuthRoleService.normalizeClassSectionKey(" 8 ", " a "))
        assertEquals("10_A", FirebaseAuthRoleService.normalizeClassSectionKey("10", ""))

        val keys = FirebaseAuthRoleService.buildClassSectionKeys(
            explicitKeys = listOf("7-b", "invalid"),
            assignedClasses = listOf("8", "9"),
            assignedSections = listOf("a", "b"),
            classTeacherClass = "6",
            classTeacherSection = "c"
        )
        // Explicit keys + Class Teacher must NOT expand Cartesian product 8/9 x A/B (prevents cross-class leakage)
        assertEquals(listOf("7_B", "6_C"), keys)

        val singleClassMultiSection = FirebaseAuthRoleService.buildClassSectionKeys(
            explicitKeys = emptyList(),
            assignedClasses = listOf("8"),
            assignedSections = listOf("a", "b"),
            classTeacherClass = "",
            classTeacherSection = ""
        )
        assertEquals(listOf("8_A", "8_B"), singleClassMultiSection)

        val busSpec = RoleAssignmentSpec(
            role = StaffRole.BUS_INCHARGE,
            assignedBusRouteIds = listOf("route_1"),
            assignedBusRouteNos = listOf("Route-01")
        )
        assertFalse(busSpec.canMarkClassAttendance)
        assertTrue(busSpec.canMarkBusAttendance)
    }
}
