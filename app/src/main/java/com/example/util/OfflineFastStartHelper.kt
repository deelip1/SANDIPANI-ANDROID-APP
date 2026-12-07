package com.example.util

import com.example.data.model.AccountStatus
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.TeacherRegistration
import com.example.data.model.WorkspaceAccessState

/**
 * Pure helper that resolves instant offline workspace access from a previously approved Room-cached
 * profile so returning signed-in users bypass network timeouts when opening the app offline.
 */
object OfflineFastStartHelper {

    fun resolveInstantCachedAccess(
        authUid: String,
        cachedRegistration: TeacherRegistration?
    ): WorkspaceAccessState.Approved? {
        if (authUid.isBlank() || cachedRegistration == null) return null
        val regUid = cachedRegistration.resolvedUid
        if (!regUid.equals(authUid.trim(), ignoreCase = false)) return null
        if (cachedRegistration.statusEnum != AccountStatus.APPROVED) return null
        val ownerId = cachedRegistration.ownerId.trim()
        if (ownerId.isBlank()) return null

        val role = cachedRegistration.staffRole
        val profile = StaffProfile(
            userId = authUid,
            ownerId = ownerId,
            displayName = cachedRegistration.fullName.ifBlank { cachedRegistration.email.substringBefore("@") },
            email = cachedRegistration.email,
            mobileNumber = cachedRegistration.mobileNumber,
            role = role.name,
            designation = cachedRegistration.designation,
            staffUniqueId = cachedRegistration.employeeId,
            employeeId = cachedRegistration.employeeId,
            assignedClass = cachedRegistration.classTeacherClass.ifBlank {
                cachedRegistration.assignedClasses.firstOrNull().orEmpty()
            },
            assignedSection = cachedRegistration.classTeacherSection.ifBlank {
                cachedRegistration.assignedSections.firstOrNull().orEmpty()
            },
            assignedClasses = cachedRegistration.assignedClasses,
            assignedSections = cachedRegistration.assignedSections,
            assignedSubjects = cachedRegistration.assignedSubjects,
            classTeacherClass = cachedRegistration.classTeacherClass,
            classTeacherSection = cachedRegistration.classTeacherSection,
            canMarkAttendance = cachedRegistration.canMarkAttendance,
            canAccessStudents = cachedRegistration.canAccessStudents
        )
        return WorkspaceAccessState.Approved(
            centralOwnerId = ownerId,
            role = role,
            profile = profile
        )
    }
}
