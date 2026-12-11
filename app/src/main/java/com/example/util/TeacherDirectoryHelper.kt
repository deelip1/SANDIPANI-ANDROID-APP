package com.example.util

import com.example.data.model.AccountStatus
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.RegisteredUser
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.StaffServiceStatus
import com.example.data.model.TeacherApprovalSummary
import com.example.data.model.TeacherRegistration
import com.example.data.model.TeacherSubjectMapping
import java.util.Locale

enum class TeacherRecordSource(val hindiLabel: String, val englishLabel: String) {
    IMPORTED_STAFF_FILE("स्टाफ फ़ाइल इम्पोर्ट", "Imported from Staff File"),
    SELF_REGISTERED("स्व-पंजीकृत", "Manually Registered"),
    ADMIN_CREATED("एडमिन द्वारा जोड़ा गया", "Admin Added")
}

enum class TeacherActivationStatus(val hindiLabel: String, val englishLabel: String) {
    ACTIVATED("खाता सक्रिय (लॉगिन लिंक्ड)", "Activated"),
    NOT_YET_ACTIVATED("खाता सक्रियण लंबित", "Pending Activation")
}

/**
 * Unified, deduplicated teacher directory view combining:
 * - Master Staff Directory (`/staff_records`)
 * - Pre-registered Staff Login Accounts (`/registered_users`)
 * - Activated Auth Profiles (`/staff_profiles`)
 * - Self-registration Applications (`/teacher_registrations`)
 * - Live Class Teacher & Subject Assignments (`class_teacher_assignments`, `teacher_subject_mappings`)
 *
 * Strictly separates Approval Status (Approved / Pending / Rejected / Disabled) from
 * Login Activation Status (Activated vs Pending Activation) so imported teachers appear
 * immediately in All Teachers & Approved Teachers even before their first login.
 */
data class UnifiedTeacherRecord(
    val canonicalKey: String,
    val fullName: String,
    val normalizedEmail: String,
    val mobileNumber: String,
    val staffId: String,
    val authUid: String,
    val role: StaffRole,
    val designation: String,
    val department: String,
    val source: TeacherRecordSource,
    val approvalStatus: AccountStatus,
    val activationStatus: TeacherActivationStatus,
    val isActive: Boolean,
    val classTeacherSections: List<String>,
    val assignedClasses: List<String>,
    val assignedSubjects: List<String>,
    val staffRecord: StaffRecord? = null,
    val registeredUser: RegisteredUser? = null,
    val staffProfile: StaffProfile? = null,
    val teacherRegistration: TeacherRegistration? = null
) {
    val isApprovedAndActive: Boolean
        get() = approvalStatus == AccountStatus.APPROVED && isActive

    val displayTeacherId: String
        get() = staffId.ifBlank {
            staffRecord?.employeeCode
                ?: registeredUser?.userId
                ?: staffProfile?.resolvedUniqueId
                ?: teacherRegistration?.employeeId
                ?: authUid.take(10)
        }

    fun matchesTeacherReference(
        teacherUserId: String,
        teacherAuthUid: String,
        teacherEmail: String
    ): Boolean {
        val normEmail = TeacherDirectoryMerger.normalizeEmail(teacherEmail)
        if (normEmail.isNotBlank() && normEmail == normalizedEmail) return true
        val normUid = teacherAuthUid.trim()
        if (normUid.isNotBlank() && normUid == authUid) return true
        val normId = teacherUserId.trim().uppercase(Locale.ROOT)
        if (normId.isNotBlank() && (
                normId == staffId.trim().uppercase(Locale.ROOT) ||
                    normId == staffRecord?.employeeCode?.trim()?.uppercase(Locale.ROOT) ||
                    normId == registeredUser?.userId?.trim()?.uppercase(Locale.ROOT) ||
                    normId == staffProfile?.resolvedUniqueId?.trim()?.uppercase(Locale.ROOT)
                )
        ) return true
        return false
    }
}

object TeacherDirectoryMerger {

    fun normalizeEmail(raw: String?): String =
        raw?.trim()?.lowercase(Locale.ROOT).orEmpty()

    private fun normalizeCode(raw: String?): String =
        raw?.trim()?.uppercase(Locale.ROOT)?.replace(Regex("[^A-Z0-9_\\-]"), "").orEmpty()

    /**
     * Merges all teacher sources into a single deduplicated directory keyed cleanly by:
     * 1. Normalized email (case-insensitive, trimmed)
     * 2. Normalized Employee Code / Staff ID
     * 3. Firebase Auth UID
     */
    fun merge(
        staffRecords: List<StaffRecord>,
        registeredUsers: List<RegisteredUser>,
        staffProfiles: List<StaffProfile>,
        registrations: List<TeacherRegistration>,
        classTeacherAssignments: List<ClassTeacherAssignment> = emptyList(),
        teacherSubjectMappings: List<TeacherSubjectMapping> = emptyList()
    ): List<UnifiedTeacherRecord> {
        class Bucket(
            var key: String,
            var staffRecord: StaffRecord? = null,
            var registeredUser: RegisteredUser? = null,
            var staffProfile: StaffProfile? = null,
            var registration: TeacherRegistration? = null
        )

        val buckets = mutableListOf<Bucket>()
        val emailToBucket = mutableMapOf<String, Bucket>()
        val codeToBucket = mutableMapOf<String, Bucket>()
        val uidToBucket = mutableMapOf<String, Bucket>()
        val namePhoneToBucket = mutableMapOf<String, Bucket>()

        fun buildNamePhoneKey(nameRaw: String?, phoneRaw: String?): String {
            val normName = StaffDuplicateMergeEngine.normalizeFullNameKey(nameRaw)
            val normPhone = StaffDuplicateMergeEngine.normalizePhone10(phoneRaw)
            return if (normName.length >= 4 && normPhone.length == 10) "$normName|$normPhone" else ""
        }

        fun registerAliases(bucket: Bucket, email: String, code: String, uid: String, namePhoneKey: String) {
            if (email.isNotBlank()) emailToBucket[email] = bucket
            if (code.length >= 2) codeToBucket[code] = bucket
            if (uid.isNotBlank()) uidToBucket[uid] = bucket
            if (namePhoneKey.isNotBlank()) namePhoneToBucket[namePhoneKey] = bucket
        }

        fun findOrCreate(
            emailRaw: String?,
            codeRaw: String?,
            uidRaw: String?,
            nameRaw: String?,
            phoneRaw: String?,
            fallbackKey: String
        ): Bucket {
            val email = normalizeEmail(emailRaw)
            val code = normalizeCode(codeRaw)
            val uid = uidRaw?.trim().orEmpty()
            val namePhoneKey = buildNamePhoneKey(nameRaw, phoneRaw)
            val existing = (if (email.isNotBlank()) emailToBucket[email] else null)
                ?: (if (code.length >= 2) codeToBucket[code] else null)
                ?: (if (uid.isNotBlank()) uidToBucket[uid] else null)
                ?: (if (namePhoneKey.isNotBlank()) namePhoneToBucket[namePhoneKey] else null)
            if (existing != null) {
                registerAliases(existing, email, code, uid, namePhoneKey)
                return existing
            }
            val canonical = when {
                email.isNotBlank() -> "EMAIL:$email"
                code.length >= 2 -> "CODE:$code"
                uid.isNotBlank() -> "UID:$uid"
                else -> "KEY:$fallbackKey"
            }
            val created = Bucket(key = canonical)
            buckets.add(created)
            registerAliases(created, email, code, uid, namePhoneKey)
            return created
        }

        // 1. Official Staff Master File records (/staff_records)
        staffRecords.forEachIndexed { idx, rec ->
            val bucket = findOrCreate(
                emailRaw = rec.email,
                codeRaw = rec.employeeCode,
                uidRaw = null,
                nameRaw = rec.fullName,
                phoneRaw = rec.mobileNumber,
                fallbackKey = rec.id.ifBlank { "staff_$idx" }
            )
            if (bucket.staffRecord == null) bucket.staffRecord = rec
        }

        // 2. Pre-registered Staff Login Accounts (/registered_users)
        registeredUsers.forEachIndexed { idx, user ->
            val bucket = findOrCreate(
                emailRaw = user.email,
                codeRaw = user.userId,
                uidRaw = user.linkedAuthUid,
                nameRaw = user.fullName,
                phoneRaw = user.mobileNumber,
                fallbackKey = user.id.ifBlank { "reguser_$idx" }
            )
            if (bucket.registeredUser == null) bucket.registeredUser = user
        }

        // 3. Activated Auth Profiles (/staff_profiles)
        staffProfiles.forEachIndexed { idx, prof ->
            val bucket = findOrCreate(
                emailRaw = prof.email,
                codeRaw = prof.employeeId.ifBlank { prof.staffUniqueId },
                uidRaw = prof.userId.ifBlank { prof.id },
                nameRaw = prof.displayName,
                phoneRaw = prof.mobileNumber,
                fallbackKey = prof.id.ifBlank { "prof_$idx" }
            )
            if (bucket.staffProfile == null) bucket.staffProfile = prof
        }

        // 4. Self-Registration Applications (/teacher_registrations)
        registrations.forEachIndexed { idx, reg ->
            val bucket = findOrCreate(
                emailRaw = reg.email,
                codeRaw = reg.employeeId,
                uidRaw = reg.resolvedUid,
                nameRaw = reg.fullName,
                phoneRaw = reg.mobileNumber,
                fallbackKey = reg.id.ifBlank { "treg_$idx" }
            )
            if (bucket.registration == null) bucket.registration = reg
        }

        return buckets.mapNotNull { b ->
            val staff = b.staffRecord
            val regUser = b.registeredUser
            val profile = b.staffProfile
            val reg = b.registration

            val email = listOf(
                normalizeEmail(staff?.email),
                normalizeEmail(regUser?.email),
                normalizeEmail(profile?.email),
                normalizeEmail(reg?.email)
            ).firstOrNull { it.isNotBlank() }.orEmpty()

            val fullName = listOf(
                staff?.fullName?.trim().orEmpty(),
                regUser?.fullName?.trim().orEmpty(),
                profile?.displayName?.trim().orEmpty(),
                reg?.fullName?.trim().orEmpty()
            ).firstOrNull { it.isNotBlank() }.orEmpty()

            if (fullName.isBlank() && email.isBlank()) return@mapNotNull null

            val staffId = listOf(
                staff?.employeeCode?.trim().orEmpty(),
                regUser?.userId?.trim().orEmpty(),
                profile?.employeeId?.trim().orEmpty(),
                profile?.staffUniqueId?.trim().orEmpty(),
                reg?.employeeId?.trim().orEmpty()
            ).firstOrNull { it.isNotBlank() }.orEmpty()

            val authUid = listOf(
                profile?.userId?.ifBlank { profile.id }.orEmpty(),
                regUser?.linkedAuthUid.orEmpty(),
                reg?.resolvedUid.orEmpty()
            ).firstOrNull { it.isNotBlank() }.orEmpty()

            val role = when {
                profile != null -> StaffRole.safeValueOf(profile.role)
                staff != null -> staff.staffRoleEnum
                regUser != null -> regUser.staffRole
                reg != null -> reg.staffRole
                else -> StaffRole.TEACHER
            }

            val designation = listOf(
                staff?.designation?.trim().orEmpty(),
                profile?.designation?.trim().orEmpty(),
                regUser?.designation?.trim().orEmpty(),
                reg?.designation?.trim().orEmpty()
            ).firstOrNull { it.isNotBlank() } ?: role.hindiLabel

            val mobile = listOf(
                staff?.mobileNumber?.trim().orEmpty(),
                regUser?.mobileNumber?.trim().orEmpty(),
                profile?.mobileNumber?.trim().orEmpty(),
                reg?.mobileNumber?.trim().orEmpty()
            ).firstOrNull { it.isNotBlank() }.orEmpty()

            val source = when {
                staff != null -> TeacherRecordSource.IMPORTED_STAFF_FILE
                regUser != null && reg == null -> TeacherRecordSource.ADMIN_CREATED
                reg != null -> TeacherRecordSource.SELF_REGISTERED
                else -> TeacherRecordSource.ADMIN_CREATED
            }

            // Staff status check (disabled / resigned / retired / transferred)
            val staffIsServiceActive = staff == null ||
                staff.statusEnum == StaffServiceStatus.ACTIVE ||
                staff.statusEnum == StaffServiceStatus.ON_LEAVE
            val regUserActive = regUser == null || regUser.active
            val profileStatus = profile?.resolvedAccountStatus
            val regStatus = reg?.statusEnum

            val approvalStatus = when {
                // Self-registered applicant without staff file record obeys registration workflow strictly
                staff == null && regUser == null && reg != null -> regStatus ?: AccountStatus.PENDING_APPROVAL
                // Explicitly disabled/inactive in staff record, registered user, or profile
                !staffIsServiceActive || !regUserActive || profileStatus == AccountStatus.INACTIVE -> AccountStatus.INACTIVE
                // Explicitly rejected self-registration without an active staff master record
                regStatus == AccountStatus.REJECTED && staff == null -> AccountStatus.REJECTED
                // Imported official staff file records & admin-registered users are Approved by default
                staff != null || regUser != null || profile != null -> AccountStatus.APPROVED
                else -> AccountStatus.PENDING_APPROVAL
            }

            val isActive = approvalStatus == AccountStatus.APPROVED && staffIsServiceActive && regUserActive

            val isActivated = (profile != null && profile.userId.isNotBlank()) ||
                (regUser != null && regUser.linkedAuthUid.isNotBlank()) ||
                (reg != null && reg.resolvedUid.isNotBlank() && reg.statusEnum == AccountStatus.APPROVED)

            val activationStatus = if (isActivated) {
                TeacherActivationStatus.ACTIVATED
            } else {
                TeacherActivationStatus.NOT_YET_ACTIVATED
            }

            // Compute live Class Teacher + Subject Teacher assignments across all collections
            val matchedCt = classTeacherAssignments.filter { ct ->
                ct.active && matchesAssignment(ct.teacherUserId, ct.teacherAuthUid, ct.teacherEmail, staffId, authUid, email)
            }
            val matchedSub = teacherSubjectMappings.filter { map ->
                map.active && matchesAssignment(map.teacherUserId, map.teacherAuthUid, map.teacherEmail, staffId, authUid, email)
            }

            val ctLabels = buildList {
                matchedCt.forEach { add("Class ${it.className}-${it.section}") }
                if (isEmpty() && staff != null && staff.isClassTeacher && staff.assignedClass.isNotBlank()) {
                    val sec = staff.assignedSection.ifBlank { "A" }
                    add("Class ${staff.assignedClass}-$sec")
                }
                if (isEmpty() && profile != null && profile.classTeacherClass.isNotBlank()) {
                    val sec = profile.classTeacherSection.ifBlank { "A" }
                    add("Class ${profile.classTeacherClass}-$sec")
                }
            }.distinct()

            val classesList = buildList {
                matchedCt.forEach { add("${it.className}-${it.section}") }
                matchedSub.forEach { add("${it.className}-${it.section}") }
                profile?.assignedClasses.orEmpty().forEach { add(it) }
                reg?.assignedClasses.orEmpty().forEach { add(it) }
                if (staff != null && staff.assignedClass.isNotBlank()) {
                    val sec = staff.assignedSection.ifBlank { "" }
                    add(if (sec.isNotBlank()) "${staff.assignedClass}-$sec" else staff.assignedClass)
                }
            }.map { it.trim() }.filter { it.isNotBlank() }.distinct()

            val subjectsList = buildList {
                matchedSub.forEach { add(it.subjectName) }
                staff?.assignedSubjects.orEmpty().forEach { add(it) }
                profile?.assignedSubjects.orEmpty().forEach { add(it) }
                reg?.assignedSubjects.orEmpty().forEach { add(it) }
            }.map { it.trim() }.filter { it.isNotBlank() }.distinct()

            UnifiedTeacherRecord(
                canonicalKey = b.key,
                fullName = fullName.ifBlank { email.substringBefore("@") },
                normalizedEmail = email,
                mobileNumber = mobile,
                staffId = staffId,
                authUid = authUid,
                role = role,
                designation = designation,
                department = staff?.department.orEmpty(),
                source = source,
                approvalStatus = approvalStatus,
                activationStatus = activationStatus,
                isActive = isActive,
                classTeacherSections = ctLabels,
                assignedClasses = classesList,
                assignedSubjects = subjectsList,
                staffRecord = staff,
                registeredUser = regUser,
                staffProfile = profile,
                teacherRegistration = reg
            )
        }.sortedWith(
            compareBy<UnifiedTeacherRecord> {
                when (it.approvalStatus) {
                    AccountStatus.PENDING_APPROVAL -> 0
                    AccountStatus.APPROVED -> 1
                    AccountStatus.INACTIVE -> 2
                    AccountStatus.REJECTED -> 3
                }
            }.thenBy { it.fullName.lowercase(Locale.ROOT) }
        )
    }

    fun buildUnifiedSummary(unified: List<UnifiedTeacherRecord>): TeacherApprovalSummary {
        var pending = 0
        var approved = 0
        var rejected = 0
        var inactive = 0
        for (item in unified) {
            when (item.approvalStatus) {
                AccountStatus.PENDING_APPROVAL -> pending++
                AccountStatus.APPROVED -> approved++
                AccountStatus.REJECTED -> rejected++
                AccountStatus.INACTIVE -> inactive++
            }
        }
        return TeacherApprovalSummary(
            totalTeachers = unified.size,
            pendingApproval = pending,
            approvedActive = approved,
            rejected = rejected,
            inactive = inactive
        )
    }

    private fun matchesAssignment(
        targetUserId: String,
        targetAuthUid: String,
        targetEmail: String,
        staffId: String,
        authUid: String,
        email: String
    ): Boolean {
        val tEmail = normalizeEmail(targetEmail)
        if (tEmail.isNotBlank() && tEmail == email) return true
        val tUid = targetAuthUid.trim()
        if (tUid.isNotBlank() && tUid == authUid) return true
        val tCode = normalizeCode(targetUserId)
        val sCode = normalizeCode(staffId)
        if (tCode.length >= 2 && sCode.length >= 2 && tCode == sCode) return true
        return false
    }
}
