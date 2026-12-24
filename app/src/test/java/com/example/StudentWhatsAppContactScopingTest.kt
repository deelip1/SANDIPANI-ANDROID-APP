package com.example

import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.AppModuleKey
import com.example.data.model.EffectivePermissions
import com.example.data.model.ModuleActionKey
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TriStateOverride
import com.example.data.model.UserPermissionOverrideDoc
import com.example.util.ClassSectionKey
import com.example.util.ModulePermissionResolver
import com.example.util.StudentWhatsAppHelper
import com.example.util.TeacherClassAccessScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudentWhatsAppContactScopingTest {

    @Test
    fun resolveNormalizedPhone_fallsBackAcrossPrimaryAlternateAndExtraCandidates() {
        val primary = Student(id = "s1", name = "Aarav", mobileNumber = "+91 98765-43210")
        assertEquals("919876543210", StudentWhatsAppHelper.resolveNormalizedStudentWhatsAppPhone(primary))

        val altOnly = Student(
            id = "s2",
            name = "Diya",
            mobileNumber = "",
            alternateMobile = "08877665544"
        )
        assertEquals("918877665544", StudentWhatsAppHelper.resolveNormalizedStudentWhatsAppPhone(altOnly))

        val extraOnly = Student(
            id = "s3",
            name = "Kabir",
            mobileNumber = "123",
            alternateMobile = "",
            extraPhoneCandidates = listOf("N/A", "9988776655 / 9123456789")
        )
        assertEquals("919988776655", StudentWhatsAppHelper.resolveNormalizedStudentWhatsAppPhone(extraOnly))

        val missing = Student(
            id = "s4",
            name = "Meera",
            mobileNumber = "",
            alternateMobile = "0000000000",
            extraPhoneCandidates = listOf("invalid")
        )
        assertNull(StudentWhatsAppHelper.resolveNormalizedStudentWhatsAppPhone(missing))
        assertFalse(StudentWhatsAppHelper.hasValidStudentWhatsAppPhone(missing))
    }

    @Test
    fun teacherClassScoping_restrictsWhatsAppIconToAssignedSectionsOnly() {
        val settings = SchoolSettings(ownerId = "owner_1", teacherCanSendWhatsApp = true)
        val teacherPerms = EffectivePermissions.from(
            settings = settings,
            role = StaffRole.TEACHER,
            userEmail = "teacher@school.in"
        )
        assertTrue(teacherPerms.canSendWhatsApp)

        val assignedScope = TeacherClassAccessScope(
            isRestrictedToAssignedClasses = true,
            primaryAssignedClasses = listOf(ClassSectionKey("7", "A")),
            delegatedClasses = emptyList(),
            activeDelegationsForTeacher = emptyList()
        )
        val student7A = Student(id = "s7a", name = "Rohan", className = "7", section = "A", mobileNumber = "9876543210")
        val student7D = Student(id = "s7d", name = "Kiran", className = "7", section = "D", mobileNumber = "9876543211")

        assertTrue(
            StudentWhatsAppHelper.canTeacherContactStudentViaWhatsApp(
                student = student7A,
                permissions = teacherPerms,
                teacherClassAccessScope = assignedScope
            )
        )
        assertFalse(
            StudentWhatsAppHelper.canTeacherContactStudentViaWhatsApp(
                student = student7D,
                permissions = teacherPerms,
                teacherClassAccessScope = assignedScope
            )
        )

        val emptyUnrestrictedDefault = TeacherClassAccessScope(
            isRestrictedToAssignedClasses = false,
            primaryAssignedClasses = emptyList(),
            delegatedClasses = emptyList(),
            activeDelegationsForTeacher = emptyList()
        )
        assertFalse(
            StudentWhatsAppHelper.canTeacherContactStudentViaWhatsApp(
                student = student7D,
                permissions = teacherPerms,
                teacherClassAccessScope = emptyUnrestrictedDefault
            )
        )

        val principalPerms = EffectivePermissions.from(
            settings = settings,
            role = StaffRole.PRINCIPAL,
            userEmail = "principal@school.in"
        )
        assertTrue(
            StudentWhatsAppHelper.canTeacherContactStudentViaWhatsApp(
                student = student7D,
                permissions = principalPerms,
                teacherClassAccessScope = assignedScope
            )
        )
    }

    @Test
    fun studentWhatsAppModuleOverride_respectsAllowAndDenyInUserPermissions() {
        val settings = SchoolSettings(ownerId = "owner_1", teacherCanSendWhatsApp = true)
        val baseTeacher = EffectivePermissions.from(
            settings = settings,
            role = StaffRole.TEACHER,
            userEmail = "teacher@school.in"
        )
        val deniedDoc = UserPermissionOverrideDoc(
            ownerId = "owner_1",
            userId = "t1",
            modules = mapOf(
                AppModuleKey.STUDENT_WHATSAPP.key to mapOf(
                    ModuleActionKey.VIEW.key to TriStateOverride.DENY.name
                )
            )
        )
        val resolvedDenied = ModulePermissionResolver.applyUserOverridesToEffectivePermissions(
            base = baseTeacher,
            role = StaffRole.TEACHER,
            settings = settings,
            overrideDoc = deniedDoc,
            userUid = "t1"
        )
        assertFalse(resolvedDenied.canSendWhatsApp)

        val assignedScope = TeacherClassAccessScope(
            isRestrictedToAssignedClasses = true,
            primaryAssignedClasses = listOf(ClassSectionKey("7", "A")),
            delegatedClasses = emptyList(),
            activeDelegationsForTeacher = emptyList()
        )
        assertFalse(
            StudentWhatsAppHelper.canTeacherContactStudentViaWhatsApp(
                student = Student(id = "s1", className = "7", section = "A", mobileNumber = "9876543210"),
                permissions = resolvedDenied,
                teacherClassAccessScope = assignedScope
            )
        )

        val allScopeDoc = UserPermissionOverrideDoc(
            ownerId = "owner_1",
            userId = "t1",
            dataScope = AcademicDataScopeOverride.ALL_CLASSES_SUBJECTS.wireValue,
            modules = mapOf(
                AppModuleKey.STUDENT_WHATSAPP.key to mapOf(
                    ModuleActionKey.VIEW.key to TriStateOverride.ALLOW.name
                )
            )
        )
        val resolvedAllowAll = ModulePermissionResolver.applyUserOverridesToEffectivePermissions(
            base = baseTeacher.copy(canSendWhatsApp = false),
            role = StaffRole.TEACHER,
            settings = settings,
            overrideDoc = allScopeDoc,
            userUid = "t1"
        )
        assertTrue(resolvedAllowAll.canSendWhatsApp)
        assertTrue(
            StudentWhatsAppHelper.canTeacherContactStudentViaWhatsApp(
                student = Student(id = "s2", className = "10", section = "B", mobileNumber = "9876543210"),
                permissions = resolvedAllowAll,
                teacherClassAccessScope = assignedScope,
                resolvedAcademicDataScope = allScopeDoc.dataScopeEnum
            )
        )
    }

    @Test
    fun safeWhatsAppGreeting_containsZeroStudentPii() {
        val greeting = StudentWhatsAppHelper.buildSafeWhatsAppGreeting("SVBP Sandipani HSS Shajapur")
        assertTrue(greeting.contains("SVBP Sandipani HSS Shajapur"))
        assertFalse(greeting.contains("Aadhaar", ignoreCase = true))
        assertFalse(greeting.contains("Samagra", ignoreCase = true))
        assertFalse(greeting.contains("Marks", ignoreCase = true))
        assertFalse(greeting.contains("अंक"))
    }
}
