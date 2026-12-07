package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.auth.UserAuthRoleProfile
import com.example.data.model.AccountStatus
import com.example.data.model.AttendanceDelegation
import com.example.data.model.ClassPermissionFlags
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.LESSON_PLAN_CLASSES
import com.example.data.model.MpBoardNcertSyllabusDefaults
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.data.model.defaultLessonPlanSubjectsForClass
import com.example.data.model.normalizeLessonPlanClassName
import com.example.ui.viewmodel.LessonPlanAccessHelper
import com.example.util.CentralizedPermissionService
import com.example.util.ClassSectionKey
import com.example.util.LessonPlanAiGenerator
import com.example.util.TeacherClassAccessScope
import com.example.util.TeacherIdentitySnapshot
import com.example.util.TimetableExportHelper
import com.example.util.TimetableScheduleHelper
import com.example.util.TimetableViewPerspective
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AllClassLessonRoleAttendanceTimetableTest {

    @Test
    fun lessonPlanSupportsAllSchoolClassesFromPrePrimaryToClass12() {
        assertEquals(SCHOOL_CLASSES, LESSON_PLAN_CLASSES)
        assertTrue(LESSON_PLAN_CLASSES.contains("Nursery"))
        assertTrue(LESSON_PLAN_CLASSES.contains("KG-1"))
        assertTrue(LESSON_PLAN_CLASSES.contains("9"))
        assertTrue(LESSON_PLAN_CLASSES.contains("12"))

        assertEquals("Nursery", normalizeLessonPlanClassName("Nursery"))
        assertEquals("KG-1", normalizeLessonPlanClassName("KG-1"))
        assertEquals("12", normalizeLessonPlanClassName("Class 12"))

        assertTrue(defaultLessonPlanSubjectsForClass("Nursery").isNotEmpty())
        assertTrue(defaultLessonPlanSubjectsForClass("10").any { it.contains("विज्ञान") })
        assertTrue(defaultLessonPlanSubjectsForClass("12").any { it.contains("भौतिक") })

        val nurseryChapters = MpBoardNcertSyllabusDefaults.mergeChapters(emptyList(), "Nursery", "प्रारंभिक हिंदी (Early Hindi)")
        val class10Chapters = MpBoardNcertSyllabusDefaults.mergeChapters(emptyList(), "10", "गणित (Mathematics)")
        val class12Chapters = MpBoardNcertSyllabusDefaults.mergeChapters(emptyList(), "12", "भौतिक विज्ञान (Physics)")
        assertTrue("Nursery should have curated syllabus chapters", nurseryChapters.isNotEmpty())
        assertTrue("Class 10 should have curated syllabus chapters", class10Chapters.isNotEmpty())
        assertTrue("Class 12 Physics should have curated syllabus chapters", class12Chapters.isNotEmpty())

        assertTrue(LessonPlanAiGenerator.buildPedagogyGuidance("Nursery").contains("Pre-Primary / Balvatika"))
        assertTrue(LessonPlanAiGenerator.buildPedagogyGuidance("10").contains("9–10"))
        assertTrue(LessonPlanAiGenerator.buildPedagogyGuidance("12").contains("11–12"))

        val scope = TeacherClassAccessScope(
            isRestrictedToAssignedClasses = true,
            primaryAssignedClasses = listOf(ClassSectionKey("Nursery", "A"), ClassSectionKey("12", "B")),
            delegatedClasses = emptyList(),
            activeDelegationsForTeacher = emptyList()
        )
        assertEquals(listOf("Nursery", "12"), LessonPlanAccessHelper.allowedClasses(false, scope, null))
        assertTrue(LessonPlanAccessHelper.canGenerateForClassAndSubject(false, "Nursery", "प्रारंभिक हिंदी (Early Hindi)", scope, listOf("प्रारंभिक हिंदी (Early Hindi)"), null))
        assertTrue(LessonPlanAccessHelper.canGenerateForClassAndSubject(false, "12", "भौतिक विज्ञान (Physics)", scope, listOf("भौतिक विज्ञान (Physics)"), null))
    }

    @Test
    fun pureSubjectTeacherHasAttendanceHiddenUntilExplicitlyPermittedByAdminOrPrincipal() {
        val identity = TeacherIdentitySnapshot(
            uniqueUserId = "TCH-099",
            authUid = "uid_subj_99",
            email = "subject.teacher@school.edu.in"
        )
        val settings = SchoolSettings(ownerId = "owner_1", teacherCanMarkAttendance = true)
        val subjectMappings = listOf(
            TeacherSubjectMapping(
                id = "m1",
                teacherUserId = "TCH-099",
                teacherAuthUid = "uid_subj_99",
                teacherEmail = "subject.teacher@school.edu.in",
                className = "9",
                section = "A",
                subjectName = "गणित (Mathematics)",
                active = true
            ),
            TeacherSubjectMapping(
                id = "m2",
                teacherUserId = "TCH-099",
                teacherAuthUid = "uid_subj_99",
                teacherEmail = "subject.teacher@school.edu.in",
                className = "10",
                section = "B",
                subjectName = "विज्ञान (Science)",
                active = true
            )
        )

        // 1. Default pure Subject Teacher (no Class Teacher, no delegation, no Admin special grant)
        val subjectOnlyAccess = CentralizedPermissionService.resolveAccess(
            authUid = "uid_subj_99",
            effectiveRole = StaffRole.TEACHER,
            identity = identity,
            settings = settings,
            dateIso = "2026-12-06",
            subjectMappings = subjectMappings
        )
        assertFalse("Pure subject teacher must NOT see attendance marking option", subjectOnlyAccess.canMarkAnyClassAttendance)
        assertFalse("Pure subject teacher must NOT access attendance module", subjectOnlyAccess.canAccessAttendanceModule)
        assertEquals(2, subjectOnlyAccess.allAccessibleClassSections.size)

        // 2. Admin grants special attendance permission for 9-A
        val specialGrant = TeacherPermissionGrant(
            teacherUid = "uid_subj_99",
            classSpecificGrants = mapOf("9_A" to ClassPermissionFlags(canViewStudents = true, canMarkAttendance = true))
        )
        val grantedAccess = CentralizedPermissionService.resolveAccess(
            authUid = "uid_subj_99",
            effectiveRole = StaffRole.TEACHER,
            identity = identity,
            settings = settings,
            dateIso = "2026-12-06",
            subjectMappings = subjectMappings,
            permissionGrant = specialGrant
        )
        assertTrue("Subject teacher with explicit special grant MUST get attendance access", grantedAccess.canMarkAnyClassAttendance)
        assertTrue(grantedAccess.canAccessAttendanceModule)

        // 3. Active Substitute Delegation also grants attendance for that date only
        val delegation = AttendanceDelegation(
            id = "del_1",
            className = "10",
            section = "B",
            substituteTeacherUserId = "TCH-099",
            substituteTeacherAuthUid = "uid_subj_99",
            dateIso = "2026-12-06",
            endDateIso = "2026-12-06",
            active = true
        )
        val delegatedAccess = CentralizedPermissionService.resolveAccess(
            authUid = "uid_subj_99",
            effectiveRole = StaffRole.TEACHER,
            identity = identity,
            settings = settings,
            dateIso = "2026-12-06",
            subjectMappings = subjectMappings,
            delegations = listOf(delegation)
        )
        assertTrue("Active substitute delegation must enable attendance", delegatedAccess.canMarkAnyClassAttendance)

        // 4. Class Teacher assignment enables attendance
        val ctAssignment = ClassTeacherAssignment(
            id = "ct_1",
            className = "9",
            section = "A",
            teacherUserId = "TCH-099",
            teacherAuthUid = "uid_subj_99",
            active = true
        )
        val classTeacherAccess = CentralizedPermissionService.resolveAccess(
            authUid = "uid_subj_99",
            effectiveRole = StaffRole.TEACHER,
            identity = identity,
            settings = settings,
            dateIso = "2026-12-06",
            classTeacherAssignments = listOf(ctAssignment),
            subjectMappings = subjectMappings
        )
        assertTrue(classTeacherAccess.canMarkAnyClassAttendance)

        // 5. Real-time role promotion to ADMIN immediately grants unrestricted access
        val promotedAccess = CentralizedPermissionService.resolveAccess(
            authUid = "uid_subj_99",
            effectiveRole = StaffRole.ADMIN,
            identity = identity,
            settings = settings,
            dateIso = "2026-12-06",
            subjectMappings = subjectMappings
        )
        assertTrue(promotedAccess.isUnrestrictedSchoolWide)
        assertTrue(promotedAccess.canMarkAnyClassAttendance)

        // 6. Real-time deactivation via /users/{uid} immediately blocks non-admin access
        val deactivatedDoc = UserAuthRoleProfile(
            uid = "uid_subj_99",
            role = StaffRole.TEACHER.name,
            accountStatus = AccountStatus.INACTIVE.name
        )
        val blockedAccess = CentralizedPermissionService.resolveAccess(
            authUid = "uid_subj_99",
            effectiveRole = StaffRole.TEACHER,
            identity = identity,
            settings = settings,
            dateIso = "2026-12-06",
            userAuthRole = deactivatedDoc,
            subjectMappings = subjectMappings
        )
        assertFalse(blockedAccess.isApprovedAndActive)
        assertFalse(blockedAccess.canMarkAnyClassAttendance)
    }

    @Test
    fun timetableCoversAllAssignedClassesAndGeneratesMultiPagePdfArtifact() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val identity = TeacherIdentitySnapshot(
            uniqueUserId = "TCH-101",
            authUid = "uid_101",
            email = "teacher101@school.edu.in"
        )
        val scope = TeacherClassAccessScope(
            isRestrictedToAssignedClasses = true,
            primaryAssignedClasses = listOf(
                ClassSectionKey("Nursery", "A"),
                ClassSectionKey("6", "A"),
                ClassSectionKey("12", "B")
            ),
            delegatedClasses = emptyList(),
            activeDelegationsForTeacher = emptyList()
        )
        val mappings = listOf(
            TeacherSubjectMapping(
                id = "map1",
                teacherUserId = "TCH-101",
                teacherAuthUid = "uid_101",
                className = "8",
                section = "A",
                subjectName = "गणित (Mathematics)",
                active = true
            )
        )
        val entries = listOf(
            TimetableEntry(
                id = "e1",
                className = "Nursery",
                section = "A",
                dayOfWeek = SchoolDayOfWeek.MONDAY.name,
                periodNumber = 1,
                startTime = "10:30",
                endTime = "11:10",
                subjectName = "प्रारंभिक हिंदी",
                teacherUserId = "TCH-101",
                teacherAuthUid = "uid_101",
                teacherName = "अनीता वर्मा"
            ),
            TimetableEntry(
                id = "e2",
                className = "6",
                section = "A",
                dayOfWeek = SchoolDayOfWeek.MONDAY.name,
                periodNumber = 2,
                startTime = "11:10",
                endTime = "11:50",
                subjectName = "गणित",
                teacherUserId = "TCH-101",
                teacherAuthUid = "uid_101",
                teacherName = "अनीता वर्मा"
            ),
            TimetableEntry(
                id = "e3",
                className = "12",
                section = "B",
                dayOfWeek = SchoolDayOfWeek.TUESDAY.name,
                periodNumber = 3,
                startTime = "11:50",
                endTime = "12:30",
                subjectName = "भौतिक विज्ञान",
                teacherUserId = "TCH-101",
                teacherAuthUid = "uid_101",
                teacherName = "अनीता वर्मा"
            )
        )

        val assignedKeys = TimetableScheduleHelper.resolveAllAssignedClassSections(
            teacherAccessScope = scope,
            mappings = mappings,
            timetableEntries = entries,
            teacherIdentity = identity,
            teacherDisplayName = "अनीता वर्मा"
        )
        assertEquals(
            listOf("Nursery-A", "6-A", "8-A", "12-B"),
            assignedKeys.map { it.displayKey }
        )

        val myWeek = TimetableScheduleHelper.filterEntriesForPerspective(
            entries = entries,
            perspective = TimetableViewPerspective.MY_SCHEDULE,
            effectiveRole = StaffRole.TEACHER,
            selectedClass = "",
            selectedSection = "",
            selectedSubject = "",
            teacherIdentity = identity,
            teacherDisplayName = "अनीता वर्मा",
            teacherAssignedSubjects = listOf("गणित", "भौतिक विज्ञान"),
            teacherAccessScope = scope
        )
        assertEquals(3, myWeek.size)

        val pageSpecs = TimetableExportHelper.buildMultiClassPdfPages(
            allEntries = entries,
            classSections = assignedKeys,
            teacherMasterEntries = myWeek,
            teacherMasterTitle = "अनीता वर्मा"
        )
        // 1 Teacher Master page + 4 Assigned Class-Section pages (Nursery-A, 6-A, 8-A, 12-B)
        assertEquals(5, pageSpecs.size)
        assertTrue(pageSpecs[0].showClassInCell)
        assertTrue(pageSpecs[0].titleSubtitle.contains("अनीता वर्मा"))
        assertEquals(3, pageSpecs[0].entries.size)
        assertTrue(pageSpecs[1].titleSubtitle.contains("Nursery-A"))
        assertEquals(1, pageSpecs[1].entries.size)
        assertTrue(pageSpecs[2].titleSubtitle.contains("6-A"))
        assertTrue(pageSpecs[3].titleSubtitle.contains("8-A"))
        assertTrue(pageSpecs[4].titleSubtitle.contains("12-B"))
        assertEquals(1, pageSpecs[4].entries.size)

        val excelResult = TimetableExportHelper.generateTimetableExcel(
            context = context,
            titleSubtitle = "All_Assigned_Classes",
            config = TimetableConfig(),
            entries = entries
        )
        assertTrue("Timetable Excel export must succeed: ${excelResult.exceptionOrNull()}", excelResult.isSuccess)
        val excelArtifact = excelResult.getOrThrow()
        assertTrue("Generated Excel file must exist and be non-empty", excelArtifact.file.exists() && excelArtifact.file.length() > 300)
    }
}
