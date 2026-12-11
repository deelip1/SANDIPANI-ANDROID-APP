package com.example

import com.example.data.model.AttendanceRecord
import com.example.data.model.SchoolWing
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.WingAccessLevel
import com.example.data.model.WingAccessStatus
import com.example.data.model.WingModuleAction
import com.example.data.model.WingModuleKey
import com.example.data.model.WingModulePermissionSet
import com.example.data.model.WingReportScope
import com.example.util.WingPermissionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WingInchargePermissionTest {

    private fun sampleStudent(id: String, cls: String, sec: String) = Student(
        id = id,
        name = "Student $id",
        className = cls,
        section = sec
    )

    private fun sampleAttendance(id: String, cls: String, sec: String) = AttendanceRecord(
        id = id,
        dateIso = "2026-12-07",
        className = cls,
        section = sec,
        totalStudents = 30,
        presentCount = 28,
        absentCount = 2
    )

    private fun baseGrant(
        level: WingAccessLevel = WingAccessLevel.VIEWER_ONLY,
        status: WingAccessStatus = WingAccessStatus.ACTIVE,
        wings: List<SchoolWing> = listOf(SchoolWing.PRIMARY),
        classSections: List<String> = listOf("1_A", "1_B"),
        modules: Map<WingModuleKey, WingModulePermissionSet> = mapOf(
            WingModuleKey.STUDENT_INFORMATION to WingModulePermissionSet.VIEW_ONLY,
            WingModuleKey.ATTENDANCE_DASHBOARD to WingModulePermissionSet.VIEW_ONLY,
            WingModuleKey.ATTENDANCE_REPORTS to WingModulePermissionSet.REPORT_VIEW_AND_PDF
        ),
        reportScopes: List<WingReportScope> = listOf(WingReportScope.SELECTED_SECTIONS),
        crossWingReportWings: List<SchoolWing> = emptyList(),
        crossWingReportModules: List<WingModuleKey> = emptyList(),
        startDateIso: String = "",
        expiryDateIso: String = "",
        startAtMillis: Long = 0L,
        expiresAtMillis: Long = 0L
    ) = TeacherPermissionGrant(
        id = "owner1_wing1",
        ownerId = "owner1",
        teacherUid = "wing1",
        teacherName = "Meera Verma",
        wingAccessEnabled = true,
        wingAccessStatus = status.name,
        wingAccessLevel = level.name,
        assignedWings = wings.map { it.name },
        wingAllowedClassSections = classSections,
        wingModulePermissions = modules.mapKeys { it.key.name }.mapValues { it.value.toFirestoreMap() },
        wingReportScopes = reportScopes.map { it.name },
        wingCrossWingReportWings = crossWingReportWings.map { it.name },
        wingCrossWingReportModules = crossWingReportModules.map { it.name },
        wingStartDateIso = startDateIso,
        wingExpiryDateIso = expiryDateIso,
        wingStartAtMillis = startAtMillis,
        wingExpiresAtMillis = expiresAtMillis
    )

    @Test
    fun scenario1_viewerOnly_stripsTamperedWritesAndShowsExactBadge() {
        val tamperedGrant = baseGrant(
            level = WingAccessLevel.VIEWER_ONLY,
            modules = mapOf(
                WingModuleKey.STUDENT_INFORMATION to WingModulePermissionSet(
                    view = true, add = true, edit = true, delete = true
                ),
                WingModuleKey.ATTENDANCE_DASHBOARD to WingModulePermissionSet(
                    view = true, add = true, submit = true, approve = true
                )
            )
        )

        val access = WingPermissionEngine.evaluate(
            role = StaffRole.WING_INCHARGE,
            grant = tamperedGrant,
            todayIsoIst = "2026-12-07"
        )

        assertTrue(access.isActiveNow)
        assertTrue(access.isViewerOnly)
        assertEquals("WING IN-CHARGE – VIEWER ONLY", access.primaryBannerLabel)
        assertEquals("Wing In-charge – Primary – Viewer Only", access.detailedAccessLabel)
        assertTrue(access.canPerform(WingModuleKey.STUDENT_INFORMATION, WingModuleAction.VIEW))
        assertFalse(access.canPerform(WingModuleKey.STUDENT_INFORMATION, WingModuleAction.ADD))
        assertFalse(access.canPerform(WingModuleKey.STUDENT_INFORMATION, WingModuleAction.EDIT))
        assertFalse(access.canPerform(WingModuleKey.STUDENT_INFORMATION, WingModuleAction.DELETE))
        assertFalse(access.canPerform(WingModuleKey.ATTENDANCE_DASHBOARD, WingModuleAction.SUBMIT))
        assertFalse(access.canPerform(WingModuleKey.ATTENDANCE_DASHBOARD, WingModuleAction.APPROVE))
    }

    @Test
    fun scenario2_viewerOnly_cannotMarkAttendanceOrEditStudentsInEffectivePermissions() {
        val access = WingPermissionEngine.evaluate(
            role = StaffRole.WING_INCHARGE,
            grant = baseGrant(level = WingAccessLevel.VIEWER_ONLY),
            todayIsoIst = "2026-12-07"
        )
        val eff = WingPermissionEngine.toEffectivePermissions(access)

        assertFalse(access.canMarkOrSubmitAttendance)
        assertFalse(eff.canMarkAttendance)
        assertFalse(eff.canAddStudent)
        assertFalse(eff.canEditBasicInfo)
        assertFalse(eff.canDeleteStudent)
        assertFalse(eff.canManagePermissions)
        assertTrue(eff.canViewAttendance)
        assertTrue(eff.canExportReports)
    }

    @Test
    fun scenario3_explicitClassSectionsOnly_neverAutoGrantsFullWing() {
        val access = WingPermissionEngine.evaluate(
            role = StaffRole.WING_INCHARGE,
            grant = baseGrant(wings = listOf(SchoolWing.PRIMARY), classSections = listOf("1_A", "1_B")),
            todayIsoIst = "2026-12-07"
        )

        assertTrue(access.canAccessClassSection("1", "A"))
        assertTrue(access.canAccessClassSection("1", "B"))
        assertFalse(access.canAccessClassSection("2", "A"))
        assertFalse(access.canAccessClassSection("5", "A"))
        assertFalse(access.canAccessClassSection("6", "A"))

        val students = listOf(
            sampleStudent("s1", "1", "A"),
            sampleStudent("s2", "1", "B"),
            sampleStudent("s3", "2", "A"),
            sampleStudent("s4", "6", "A")
        )
        val visibleStudents = access.filterOperationalStudents(students)
        assertEquals(listOf("s1", "s2"), visibleStudents.map { it.id })

        val attendance = listOf(
            sampleAttendance("a1", "1", "A"),
            sampleAttendance("a2", "2", "A"),
            sampleAttendance("a3", "6", "A")
        )
        val visibleAttendance = access.filterOperationalAttendance(attendance)
        assertEquals(listOf("a1"), visibleAttendance.map { it.id })
    }

    @Test
    fun scenario4_reportOnly_allowsReportsPdfButBlocksStudentProfilesAndWrites() {
        val grant = baseGrant(
            level = WingAccessLevel.REPORT_ONLY,
            modules = mapOf(
                WingModuleKey.STUDENT_INFORMATION to WingModulePermissionSet(view = true, edit = true),
                WingModuleKey.ATTENDANCE_DASHBOARD to WingModulePermissionSet(view = true, add = true),
                WingModuleKey.ATTENDANCE_REPORTS to WingModulePermissionSet.REPORT_VIEW_AND_PDF
            )
        )
        val access = WingPermissionEngine.evaluate(
            role = StaffRole.WING_INCHARGE,
            grant = grant,
            todayIsoIst = "2026-12-07"
        )

        assertTrue(access.isReportOnly)
        assertTrue(access.canDownloadOrExportAnyReport)
        assertTrue(access.canPerform(WingModuleKey.ATTENDANCE_REPORTS, WingModuleAction.GENERATE_PDF))
        assertFalse(access.canAccessModule(WingModuleKey.STUDENT_INFORMATION))
        assertFalse(access.canViewStudentProfile(sampleStudent("s1", "1", "A")))
        assertTrue(access.filterOperationalStudents(listOf(sampleStudent("s1", "1", "A"))).isEmpty())
        assertFalse(access.canMarkOrSubmitAttendance)
    }

    @Test
    fun scenario5_crossWingConsolidatedReport_isolatesMiddleWingStudentProfiles() {
        val grant = baseGrant(
            level = WingAccessLevel.VIEWER_ONLY,
            wings = listOf(SchoolWing.PRIMARY),
            classSections = listOf("1_A"),
            reportScopes = listOf(WingReportScope.SELECTED_SECTIONS, WingReportScope.CROSS_WING_CONSOLIDATED),
            crossWingReportWings = listOf(SchoolWing.MIDDLE),
            crossWingReportModules = listOf(WingModuleKey.ATTENDANCE_REPORTS)
        )
        val access = WingPermissionEngine.evaluate(
            role = StaffRole.WING_INCHARGE,
            grant = grant,
            todayIsoIst = "2026-12-07"
        )

        val primaryStudent = sampleStudent("p1", "1", "A")
        val middleStudent = sampleStudent("m1", "6", "A")

        // Cross-wing consolidated report allowed for Middle attendance reports
        assertTrue(access.canViewCrossWingReport(SchoolWing.MIDDLE, WingModuleKey.ATTENDANCE_REPORTS))
        assertFalse(access.canViewCrossWingReport(SchoolWing.HIGH_SCHOOL, WingModuleKey.ATTENDANCE_REPORTS))

        val records = listOf(
            sampleAttendance("a1", "1", "A"),
            sampleAttendance("a6", "6", "A"),
            sampleAttendance("a9", "9", "A")
        )
        val consolidated = access.filterAttendanceForConsolidatedReport(records)
        assertEquals(listOf("a1", "a6"), consolidated.map { it.id })

        // Middle Wing student profile & operational access strictly DENIED
        assertTrue(access.canViewStudentProfile(primaryStudent))
        assertFalse(access.canViewStudentProfile(middleStudent))
        assertEquals(listOf("p1"), access.filterOperationalStudents(listOf(primaryStudent, middleStudent)).map { it.id })
    }

    @Test
    fun scenario6_liveUpgrade_fromViewerOnlyToLimitedClassUnlocksSelectedClassAttendanceOnly() {
        val upgraded = baseGrant(
            level = WingAccessLevel.LIMITED_CLASS,
            classSections = listOf("1_A"),
            modules = mapOf(
                WingModuleKey.STUDENT_INFORMATION to WingModulePermissionSet.VIEW_ONLY,
                WingModuleKey.ATTENDANCE_DASHBOARD to WingModulePermissionSet(view = true, add = true, submit = true)
            )
        )
        val access = WingPermissionEngine.evaluate(
            role = StaffRole.WING_INCHARGE,
            grant = upgraded,
            todayIsoIst = "2026-12-07"
        )

        assertTrue(access.canMarkOrSubmitAttendance)
        assertTrue(access.canAccessClassSectionForAction("1", "A", WingModuleKey.ATTENDANCE_DASHBOARD, WingModuleAction.SUBMIT))
        assertFalse(access.canAccessClassSectionForAction("1", "B", WingModuleKey.ATTENDANCE_DASHBOARD, WingModuleAction.SUBMIT))
        assertFalse(access.canPerform(WingModuleKey.STUDENT_INFORMATION, WingModuleAction.EDIT))
    }

    @Test
    fun scenario7_revokedAndSuspendedGrants_failClosedImmediately() {
        val suspended = WingPermissionEngine.evaluate(
            role = StaffRole.WING_INCHARGE,
            grant = baseGrant(status = WingAccessStatus.SUSPENDED),
            todayIsoIst = "2026-12-07"
        )
        val revoked = WingPermissionEngine.evaluate(
            role = StaffRole.WING_INCHARGE,
            grant = baseGrant(status = WingAccessStatus.REVOKED),
            todayIsoIst = "2026-12-07"
        )

        assertFalse(suspended.isActiveNow)
        assertEquals(WingAccessStatus.SUSPENDED, suspended.effectiveStatus)
        assertTrue(suspended.authorizedModules.isEmpty())
        assertTrue(suspended.filterOperationalStudents(listOf(sampleStudent("s1", "1", "A"))).isEmpty())

        assertFalse(revoked.isActiveNow)
        assertEquals(WingAccessStatus.REVOKED, revoked.effectiveStatus)
        assertFalse(revoked.canAccessClassSection("1", "A"))
    }

    @Test
    fun scenario8_futureStartDateAndPastExpiryDate_failClosedImmediately() {
        val notStartedYet = WingPermissionEngine.evaluate(
            role = StaffRole.WING_INCHARGE,
            grant = baseGrant(startDateIso = "2026-12-10"),
            todayIsoIst = "2026-12-07"
        )
        assertFalse(notStartedYet.isActiveNow)

        val expiredByDate = WingPermissionEngine.evaluate(
            role = StaffRole.WING_INCHARGE,
            grant = baseGrant(expiryDateIso = "2026-12-06"),
            todayIsoIst = "2026-12-07"
        )
        assertFalse(expiredByDate.isActiveNow)
        assertEquals(WingAccessStatus.EXPIRED, expiredByDate.effectiveStatus)

        val expiredByMillis = WingPermissionEngine.evaluate(
            role = StaffRole.WING_INCHARGE,
            grant = baseGrant(expiresAtMillis = 1_000L),
            todayIsoIst = "2026-12-07",
            nowMillis = 2_000L
        )
        assertFalse(expiredByMillis.isActiveNow)
        assertEquals(WingAccessStatus.EXPIRED, expiredByMillis.effectiveStatus)
    }

    @Test
    fun scenario9_antiSelfAssignmentAndAdminAuthorityChecks() {
        assertFalse(WingPermissionEngine.canActorManageWingPermissions(StaffRole.TEACHER, "t1", "u2"))
        assertFalse(WingPermissionEngine.canActorManageWingPermissions(StaffRole.WING_INCHARGE, "w1", "w1"))
        assertFalse(WingPermissionEngine.canActorManageWingPermissions(StaffRole.PRINCIPAL, "p1", "p1"))
        assertTrue(WingPermissionEngine.canActorManageWingPermissions(StaffRole.PRINCIPAL, "p1", "w1"))
        assertTrue(WingPermissionEngine.canActorManageWingPermissions(StaffRole.SUPER_ADMIN, "sa1", "sa1"))
    }

    @Test
    fun scenario10_zeroImplicitDefault_allNineActionsDefaultOff() {
        val allOff = WingModulePermissionSet.ALL_OFF
        assertFalse(allOff.hasAnyPermission)
        assertFalse(allOff.hasAnyWritePermission)
        WingModuleAction.entries.forEach { action ->
            assertFalse("Expected $action to default OFF", allOff.allows(action))
        }
    }

    @Test
    fun scenario11_immutableHistorySnapshot_recordsPreviousNewActorIstAndReason() {
        val oldGrant = baseGrant(level = WingAccessLevel.VIEWER_ONLY)
        val newGrant = baseGrant(level = WingAccessLevel.LIMITED_CLASS, classSections = listOf("1_A"))

        val entry = WingPermissionEngine.buildChangeHistoryEntry(
            previousGrant = oldGrant,
            newGrant = newGrant,
            changedByUid = "principal1",
            changedByName = "Principal Sharma",
            changedByRole = StaffRole.PRINCIPAL,
            reason = "Granted temporary attendance submission for 1-A",
            nowMillis = 1_765_094_400_000L
        )

        assertEquals("wing1", entry.userUid)
        assertEquals("principal1", entry.changedByUid)
        assertEquals("PRINCIPAL", entry.changedByRole)
        assertTrue(entry.previousPermissionsSummary.contains("VIEWER_ONLY"))
        assertTrue(entry.newPermissionsSummary.contains("LIMITED_CLASS"))
        assertTrue(entry.changedDateTimeIst.isNotBlank())
        assertEquals("Granted temporary attendance submission for 1-A", entry.reason)
    }
}
