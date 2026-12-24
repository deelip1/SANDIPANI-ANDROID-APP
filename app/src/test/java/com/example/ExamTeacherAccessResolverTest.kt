package com.example

import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.AppModuleKey
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.EffectivePermissions
import com.example.data.model.MpbseStreamGroup
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentStreamAssignment
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.UserPermissionOverrideDoc
import com.example.util.ClassSectionKey
import com.example.util.ExamTeacherAccessResolver
import com.example.util.TeacherClassAccessScope
import com.example.util.TeacherIdentitySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamTeacherAccessResolverTest {

    private val settings = SchoolSettings(ownerId = "owner_1")

    @Test
    fun deduplicatesRepeatedPeriodMappings_andGrantsAllMappedSectionsNotJustHomeroom() {
        val identity = TeacherIdentitySnapshot(
            uniqueUserId = "TCH-101",
            authUid = "uid_sunita",
            email = "sunita@school.in",
            fallbackAssignedClass = "9",
            fallbackAssignedSection = "A"
        )
        val mappings = listOf(
            // Duplicate Class 9-A English entries (e.g. from timetable / multiple periods)
            TeacherSubjectMapping(id = "m1", teacherAuthUid = "uid_sunita", className = "9", section = "A", subjectName = "English", periodsPerWeek = 3),
            TeacherSubjectMapping(id = "m2", teacherEmail = "sunita@school.in", className = "9", section = "a", subjectName = "अंग्रेजी (English)", periodsPerWeek = 3),
            TeacherSubjectMapping(id = "m3", teacherUserId = "TCH-101", className = "9", section = "B", subjectName = "English", periodsPerWeek = 6),
            TeacherSubjectMapping(id = "m4", teacherAuthUid = "uid_sunita", className = "9", section = "C", subjectName = "English", periodsPerWeek = 6),
            // Unrelated teacher
            TeacherSubjectMapping(id = "m5", teacherAuthUid = "uid_other", className = "10", section = "A", subjectName = "Mathematics")
        )
        val homerooms = listOf(
            ClassTeacherAssignment(id = "ct_9a", className = "9", section = "A", teacherAuthUid = "uid_sunita", active = true)
        )
        val scope = TeacherClassAccessScope(
            isRestrictedToAssignedClasses = true,
            primaryAssignedClasses = listOf(ClassSectionKey("9", "A")),
            delegatedClasses = emptyList(),
            activeDelegationsForTeacher = emptyList()
        )
        val eff = EffectivePermissions.from(settings, StaffRole.CLASS_TEACHER, null, "uid_sunita", "sunita@school.in")

        val resolved = ExamTeacherAccessResolver.resolve(
            module = AppModuleKey.TERM_EXAMS,
            effectiveRole = StaffRole.CLASS_TEACHER,
            permissions = eff,
            settings = settings,
            identity = identity,
            teacherSubjectMappings = mappings,
            classTeacherAssignments = homerooms,
            teacherClassAccessScope = scope
        )

        assertFalse(resolved.hasSchoolWideAccess)
        assertFalse(resolved.hasZeroAllocationsForRestrictedTeacher)
        // Deduplicated to 3 sections (A, B, C), NOT 4
        assertEquals(3, resolved.allocations.size)
        val groups = resolved.buildGroupedClassSubjects()
        assertEquals(1, groups.size)
        assertEquals(listOf("A", "B", "C"), groups.first().sections)
        assertTrue(groups.first().supportsCombinedAllSections)

        // Subject teacher can edit 9-A, 9-B, and 9-C English, NOT 9-D or 10-A
        assertTrue(resolved.canEditMarksOrSetup("9", "A", "English"))
        assertTrue(resolved.canEditMarksOrSetup("9", "B", "English"))
        assertTrue(resolved.canEditMarksOrSetup("9", "C", "English"))
        assertFalse(resolved.canEditMarksOrSetup("9", "D", "English"))
        assertFalse(resolved.canEditMarksOrSetup("10", "A", "Mathematics"))

        // Class Teacher of 9-A retains homeroom report view even for non-taught subjects in 9-A
        assertTrue(resolved.canViewEntry("9", "A", "Hindi"))
        assertFalse(resolved.canViewEntry("9", "B", "Hindi"))
    }

    @Test
    fun teacherWithZeroAllocationsAndNoHomeroom_seesEmptyStateFlag() {
        val identity = TeacherIdentitySnapshot(authUid = "uid_new", email = "new@school.in")
        val eff = EffectivePermissions.from(settings, StaffRole.TEACHER, null, "uid_new", "new@school.in")
        val scope = TeacherClassAccessScope(
            isRestrictedToAssignedClasses = true,
            primaryAssignedClasses = emptyList(),
            delegatedClasses = emptyList(),
            activeDelegationsForTeacher = emptyList()
        )
        val resolved = ExamTeacherAccessResolver.resolve(
            module = AppModuleKey.PRATIBHA_PARV,
            effectiveRole = StaffRole.TEACHER,
            permissions = eff,
            settings = settings,
            identity = identity,
            teacherSubjectMappings = emptyList(),
            teacherClassAccessScope = scope
        )

        assertTrue(resolved.hasZeroAllocationsForRestrictedTeacher)
        assertFalse(resolved.canEditMarksOrSetup("6", "A", "Hindi"))
    }

    @Test
    fun teacherWithAllClassesSubjectsOverride_gainsSchoolWideAccess() {
        val identity = TeacherIdentitySnapshot(authUid = "uid_t2", email = "t2@school.in")
        val eff = EffectivePermissions.from(settings, StaffRole.TEACHER, null, "uid_t2", "t2@school.in")
        val overrideDoc = UserPermissionOverrideDoc(
            ownerId = "owner_1",
            userId = "uid_t2",
            userRole = StaffRole.TEACHER.name,
            dataScope = AcademicDataScopeOverride.ALL_CLASSES_SUBJECTS.wireValue
        )
        val resolved = ExamTeacherAccessResolver.resolve(
            module = AppModuleKey.DAKSHATA,
            effectiveRole = StaffRole.TEACHER,
            permissions = eff,
            settings = settings,
            identity = identity,
            teacherSubjectMappings = emptyList(),
            ownOverride = overrideDoc
        )

        assertTrue(resolved.hasSchoolWideAccess)
        assertTrue(resolved.canEditMarksOrSetup("8", "C", "Science"))
    }

    @Test
    fun filterRosterWithStream_strictlySeparatesClass11And12Streams() {
        val students = listOf(
            Student(id = "s1", name = "Aarav", className = "11", section = "A"),
            Student(id = "s2", name = "Bhavna", className = "11", section = "A"),
            Student(id = "s3", name = "Chirag", className = "11", section = "A")
        )
        val streams = listOf(
            StudentStreamAssignment(studentId = "s1", className = "11", section = "A", academicSession = "2026-27", streamCode = MpbseStreamGroup.SCIENCE_PCM.code),
            StudentStreamAssignment(studentId = "s2", className = "11", section = "A", academicSession = "2026-27", streamCode = MpbseStreamGroup.SCIENCE_PCB.code),
            StudentStreamAssignment(studentId = "s3", className = "11", section = "A", academicSession = "2026-27", streamCode = MpbseStreamGroup.SCIENCE_PCM.code)
        )

        val pcmRoster = ExamTeacherAccessResolver.filterRosterWithStream(
            students = students,
            className = "11",
            section = "A",
            streamCode = MpbseStreamGroup.SCIENCE_PCM.code,
            studentStreams = streams,
            academicSession = "2026-27"
        )
        assertEquals(listOf("s1", "s3"), pcmRoster.map { it.id })

        val pcbRoster = ExamTeacherAccessResolver.filterRosterWithStream(
            students = students,
            className = "11",
            section = "A",
            streamCode = MpbseStreamGroup.SCIENCE_PCB.code,
            studentStreams = streams,
            academicSession = "2026-27"
        )
        assertEquals(listOf("s2"), pcbRoster.map { it.id })
    }
}
