package com.example.util

import com.example.auth.UserAuthRoleProfile
import com.example.data.model.AccountStatus
import com.example.data.model.AttendanceDelegation
import com.example.data.model.ClassPermissionFlags
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableEntry
import java.util.Locale

/**
 * School-wide configurable Attendance Permission Matrix evaluated by [CentralizedPermissionService].
 *
 * Role            | View Attendance       | Mark Attendance | Edit Attendance
 * Super Admin     | All Classes           | All Classes     | All Classes
 * Principal       | All Classes           | As authorized   | As authorized
 * Class Teacher   | Assigned Class/Sec    | If permitted    | If permitted
 * Subject Teacher | As authorized         | Only if granted | Only if granted
 * Read-only User  | Authorized Classes    | No              | No
 */
enum class AttendancePermissionTier(val labelEn: String, val labelHi: String) {
    SUPER_ADMIN("Super Admin", "सुपर एडमिन"),
    PRINCIPAL("Principal / Admin", "प्राचार्य / एडमिन"),
    CLASS_TEACHER("Class Teacher", "कक्षा शिक्षक"),
    SUBJECT_TEACHER("Subject Teacher", "विषय शिक्षक"),
    READ_ONLY_USER("Read-only User", "केवल दर्शक")
}

data class AttendanceMatrixRow(
    val tier: AttendancePermissionTier,
    val viewScope: String,
    val canMarkAttendance: Boolean,
    val canEditAttendance: Boolean,
    val configurableByAdmin: Boolean
)

/**
 * Single authoritative authorization snapshot consumed across ALL modules:
 * Student Management, Attendance, Dakshata Tracker, Unit Test, Examination Marks,
 * Marksheet, Student Reports, Teacher Dashboard, and Class Teacher Dashboard.
 */
data class CentralizedAccessDecision(
    val authUid: String,
    val effectiveRole: StaffRole,
    val permissionTier: AttendancePermissionTier,
    val isApprovedAndActive: Boolean,
    val isUnrestrictedSchoolWide: Boolean,
    val assignedClassTeacherSections: List<ClassSectionKey>,
    val delegatedClassSections: List<ClassSectionKey>,
    val activeDelegationsForTeacher: List<AttendanceDelegation>,
    val subjectAndGrantClassSections: List<ClassSectionKey>,
    val allAccessibleClassSections: List<ClassSectionKey>,
    val canAccessStudentManagement: Boolean,
    val canAccessAttendanceModule: Boolean,
    val canAccessDakshataAndExams: Boolean,
    val canAccessMarksheetAndReports: Boolean,
    val isUnassignedTeacher: Boolean,
    val unassignedWarningMessage: String? = null,
    val markableClassSections: List<ClassSectionKey> = emptyList(),
    val canMarkAnyClassAttendance: Boolean = isUnrestrictedSchoolWide || markableClassSections.isNotEmpty()
) {
    val assignedClassesSorted: List<String>
        get() = allAccessibleClassSections
            .map { it.normalizedClass }
            .distinct()
            .sortedWith(compareBy({ it.toIntOrNull() ?: 99 }, { it }))

    fun sectionsForClass(className: String): List<String> {
        val norm = className.trim()
        return allAccessibleClassSections
            .filter { it.normalizedClass.equals(norm, ignoreCase = true) }
            .map { it.normalizedSection }
            .distinct()
            .sorted()
    }

    fun canViewClassSection(className: String, section: String): Boolean {
        if (!isApprovedAndActive) return false
        if (isUnrestrictedSchoolWide) return true
        val target = ClassSectionKey(className, section)
        return allAccessibleClassSections.any { it == target }
    }

    fun canViewStudent(student: Student): Boolean =
        canViewClassSection(student.className, student.section)

    fun filterStudents(students: List<Student>): List<Student> {
        if (!isApprovedAndActive) return emptyList()
        if (isUnrestrictedSchoolWide) return students
        if (allAccessibleClassSections.isEmpty()) return emptyList()
        val allowed = allAccessibleClassSections.toSet()
        return students.filter { ClassSectionKey(it.className, it.section) in allowed }
    }
}

/**
 * Centralized Permission & Assignment Service — single source of truth for role resolution,
 * class-section authorization, attendance permission matrix, and cross-module scoping.
 */
object CentralizedPermissionService {

    const val UNASSIGNED_CLASS_MESSAGE =
        "No class or section has been assigned to your account. Please contact the Admin or Principal."

    /**
     * Builds the live Admin-configurable Attendance Permission Matrix for display & auditing.
     */
    fun buildAttendancePermissionMatrix(settings: SchoolSettings): List<AttendanceMatrixRow> = listOf(
        AttendanceMatrixRow(
            tier = AttendancePermissionTier.SUPER_ADMIN,
            viewScope = "All Classes",
            canMarkAttendance = true,
            canEditAttendance = true,
            configurableByAdmin = false
        ),
        AttendanceMatrixRow(
            tier = AttendancePermissionTier.PRINCIPAL,
            viewScope = "All Classes",
            canMarkAttendance = true,
            canEditAttendance = true,
            configurableByAdmin = true
        ),
        AttendanceMatrixRow(
            tier = AttendancePermissionTier.CLASS_TEACHER,
            viewScope = "Assigned Class/Section",
            canMarkAttendance = settings.teacherCanMarkAttendance,
            canEditAttendance = settings.teacherCanMarkAttendance,
            configurableByAdmin = true
        ),
        AttendanceMatrixRow(
            tier = AttendancePermissionTier.SUBJECT_TEACHER,
            viewScope = "As authorized",
            canMarkAttendance = false,
            canEditAttendance = false,
            configurableByAdmin = true
        ),
        AttendanceMatrixRow(
            tier = AttendancePermissionTier.READ_ONLY_USER,
            viewScope = "Authorized Classes",
            canMarkAttendance = false,
            canEditAttendance = false,
            configurableByAdmin = false
        )
    )

    /**
     * Evaluates the authoritative access decision for the currently logged-in user across all
     * school modules without ever relying on stale caches or Cartesian-product cross-class leakage.
     */
    fun resolveAccess(
        authUid: String,
        effectiveRole: StaffRole,
        identity: TeacherIdentitySnapshot,
        settings: SchoolSettings,
        dateIso: String,
        staffProfile: StaffProfile? = null,
        userAuthRole: UserAuthRoleProfile? = null,
        classTeacherAssignments: List<ClassTeacherAssignment> = emptyList(),
        delegations: List<AttendanceDelegation> = emptyList(),
        subjectMappings: List<TeacherSubjectMapping> = emptyList(),
        permissionGrant: TeacherPermissionGrant? = null,
        timetableEntries: List<TimetableEntry> = emptyList(),
        teacherDisplayName: String = "",
        availableStudents: List<Student> = emptyList(),
        isLivePreview: Boolean = false
    ): CentralizedAccessDecision {
        // Explicit deactivation/rejection check (fail-closed)
        val profileStatus = staffProfile?.resolvedAccountStatus
        val userDocStatus = userAuthRole?.statusEnum
        val isExplicitlyBlocked =
            (profileStatus != null && profileStatus != AccountStatus.APPROVED) ||
                (userDocStatus != null && userDocStatus != AccountStatus.APPROVED)

        if (isExplicitlyBlocked && !effectiveRole.isAdminOrPrincipal) {
            return CentralizedAccessDecision(
                authUid = authUid,
                effectiveRole = effectiveRole,
                permissionTier = AttendancePermissionTier.READ_ONLY_USER,
                isApprovedAndActive = false,
                isUnrestrictedSchoolWide = false,
                assignedClassTeacherSections = emptyList(),
                delegatedClassSections = emptyList(),
                activeDelegationsForTeacher = emptyList(),
                subjectAndGrantClassSections = emptyList(),
                allAccessibleClassSections = emptyList(),
                canAccessStudentManagement = false,
                canAccessAttendanceModule = false,
                canAccessDakshataAndExams = false,
                canAccessMarksheetAndReports = false,
                isUnassignedTeacher = true,
                unassignedWarningMessage = UNASSIGNED_CLASS_MESSAGE
            )
        }

        // Super Admin / Principal / Admin / Vice-Principal have school-wide visibility
        if (effectiveRole.isAdminOrPrincipal) {
            val tier = if (effectiveRole == StaffRole.SUPER_ADMIN) {
                AttendancePermissionTier.SUPER_ADMIN
            } else {
                AttendancePermissionTier.PRINCIPAL
            }
            return CentralizedAccessDecision(
                authUid = authUid,
                effectiveRole = effectiveRole,
                permissionTier = tier,
                isApprovedAndActive = true,
                isUnrestrictedSchoolWide = true,
                assignedClassTeacherSections = emptyList(),
                delegatedClassSections = emptyList(),
                activeDelegationsForTeacher = emptyList(),
                subjectAndGrantClassSections = emptyList(),
                allAccessibleClassSections = emptyList(),
                canAccessStudentManagement = true,
                canAccessAttendanceModule = true,
                canAccessDakshataAndExams = true,
                canAccessMarksheetAndReports = true,
                isUnassignedTeacher = false
            )
        }

        // Transport crew are scoped to transport routes (not classroom teacher rosters)
        if (effectiveRole.isTransportCrew) {
            return CentralizedAccessDecision(
                authUid = authUid,
                effectiveRole = effectiveRole,
                permissionTier = AttendancePermissionTier.READ_ONLY_USER,
                isApprovedAndActive = true,
                isUnrestrictedSchoolWide = true,
                assignedClassTeacherSections = emptyList(),
                delegatedClassSections = emptyList(),
                activeDelegationsForTeacher = emptyList(),
                subjectAndGrantClassSections = emptyList(),
                allAccessibleClassSections = emptyList(),
                canAccessStudentManagement = false,
                canAccessAttendanceModule = false,
                canAccessDakshataAndExams = false,
                canAccessMarksheetAndReports = false,
                isUnassignedTeacher = false
            )
        }

        // Wing In-charge: evaluated via custom WingPermissionEngine with live Role Matrix & Preview support
        if (effectiveRole == StaffRole.WING_INCHARGE) {
            val wingAccess = WingPermissionEngine.evaluate(
                role = effectiveRole,
                grant = permissionGrant,
                todayIsoIst = dateIso,
                settings = settings,
                availableStudents = availableStudents,
                isLivePreview = isLivePreview
            )
            if (!wingAccess.isActiveNow) {
                return CentralizedAccessDecision(
                    authUid = authUid,
                    effectiveRole = effectiveRole,
                    permissionTier = AttendancePermissionTier.READ_ONLY_USER,
                    isApprovedAndActive = false,
                    isUnrestrictedSchoolWide = false,
                    assignedClassTeacherSections = emptyList(),
                    delegatedClassSections = emptyList(),
                    activeDelegationsForTeacher = emptyList(),
                    subjectAndGrantClassSections = emptyList(),
                    allAccessibleClassSections = emptyList(),
                    canAccessStudentManagement = false,
                    canAccessAttendanceModule = false,
                    canAccessDakshataAndExams = false,
                    canAccessMarksheetAndReports = false,
                    isUnassignedTeacher = true,
                    unassignedWarningMessage = wingAccess.inactiveReason.ifBlank { UNASSIGNED_CLASS_MESSAGE },
                    markableClassSections = emptyList(),
                    canMarkAnyClassAttendance = false
                )
            }
            val wingClasses = wingAccess.authorizedClassSections
            val canMarkAtt = wingAccess.canMarkOrSubmitAttendance
            val markableClasses = if (canMarkAtt) wingClasses else emptyList()
            val canViewStudents = !wingAccess.isReportOnly &&
                wingAccess.canPerform(com.example.data.model.WingModuleKey.STUDENT_INFORMATION, com.example.data.model.WingModuleAction.VIEW)
            val canViewAtt = wingAccess.canPerform(com.example.data.model.WingModuleKey.ATTENDANCE_DASHBOARD, com.example.data.model.WingModuleAction.VIEW)
            val canViewExams = wingAccess.canAccessModule(com.example.data.model.WingModuleKey.DAKSHATA) ||
                wingAccess.canAccessModule(com.example.data.model.WingModuleKey.EXAMINATION_REPORTS) ||
                wingAccess.canAccessModule(com.example.data.model.WingModuleKey.PRATIBHA_PARV) ||
                wingAccess.canAccessModule(com.example.data.model.WingModuleKey.PUBLISHED_RESULTS)
            val canViewReports = wingAccess.canAccessModule(com.example.data.model.WingModuleKey.ATTENDANCE_REPORTS) ||
                wingAccess.canAccessModule(com.example.data.model.WingModuleKey.EXAMINATION_REPORTS) ||
                wingAccess.canAccessModule(com.example.data.model.WingModuleKey.TRANSPORT_REPORTS) ||
                wingAccess.canAccessModule(com.example.data.model.WingModuleKey.LEAVE_REPORTS) ||
                wingAccess.canDownloadOrExportAnyReport
            return CentralizedAccessDecision(
                authUid = authUid,
                effectiveRole = effectiveRole,
                permissionTier = if (wingAccess.isViewerOnly || wingAccess.isReportOnly) {
                    AttendancePermissionTier.READ_ONLY_USER
                } else {
                    AttendancePermissionTier.SUBJECT_TEACHER
                },
                isApprovedAndActive = true,
                isUnrestrictedSchoolWide = false,
                assignedClassTeacherSections = emptyList(),
                delegatedClassSections = emptyList(),
                activeDelegationsForTeacher = emptyList(),
                subjectAndGrantClassSections = wingClasses,
                allAccessibleClassSections = wingClasses,
                canAccessStudentManagement = canViewStudents && wingClasses.isNotEmpty(),
                canAccessAttendanceModule = canViewAtt && wingClasses.isNotEmpty(),
                canAccessDakshataAndExams = canViewExams,
                canAccessMarksheetAndReports = canViewReports,
                isUnassignedTeacher = wingClasses.isEmpty() && !canViewReports,
                unassignedWarningMessage = if (wingClasses.isEmpty() && !canViewReports) {
                    "कोई विंग कक्षा या मॉड्यूल आवंटित नहीं है। कृपया प्राचार्य/एडमिन से संपर्क करें।"
                } else null,
                markableClassSections = markableClasses,
                canMarkAnyClassAttendance = markableClasses.isNotEmpty()
            )
        }

        // 2b. School Counselor / Mentor: school-wide read-only student & counseling/PTM visibility,
        // never flagged as an unassigned classroom teacher and never granted classroom attendance marking.
        if (effectiveRole == StaffRole.COUNSELOR) {
            return CentralizedAccessDecision(
                authUid = authUid,
                effectiveRole = effectiveRole,
                permissionTier = AttendancePermissionTier.READ_ONLY_USER,
                isApprovedAndActive = true,
                isUnrestrictedSchoolWide = true,
                assignedClassTeacherSections = emptyList(),
                delegatedClassSections = emptyList(),
                activeDelegationsForTeacher = emptyList(),
                subjectAndGrantClassSections = emptyList(),
                allAccessibleClassSections = emptyList(),
                canAccessStudentManagement = true,
                canAccessAttendanceModule = false,
                canAccessDakshataAndExams = false,
                canAccessMarksheetAndReports = true,
                isUnassignedTeacher = false,
                unassignedWarningMessage = null,
                markableClassSections = emptyList(),
                canMarkAnyClassAttendance = false
            )
        }

        // Strict class-section resolution for CLASS_TEACHER, TEACHER, COMPUTER_OPERATOR, REPORT_VIEWER, STAFF
        val rawClassTeacherKeys = collectClassTeacherSections(
            identity = identity,
            classTeacherAssignments = classTeacherAssignments,
            permissionGrant = permissionGrant,
            userAuthRole = userAuthRole
        )

        val previewFallbackKey = if (isLivePreview && rawClassTeacherKeys.isEmpty() && effectiveRole == StaffRole.CLASS_TEACHER) {
            availableStudents
                .firstOrNull { it.className.isNotBlank() }
                ?.let { ClassSectionKey(it.className, it.section.ifBlank { "A" }) }
                ?: ClassSectionKey("8", "A")
        } else null

        val classTeacherKeys = if (previewFallbackKey != null) {
            listOf(previewFallbackKey)
        } else {
            rawClassTeacherKeys
        }

        val matchingDelegations = delegations.filter { del ->
            del.isActiveOnDate(dateIso) &&
                identity.matches(
                    targetUserId = del.substituteTeacherUserId,
                    targetAuthUid = del.substituteTeacherAuthUid,
                    targetEmail = del.substituteTeacherEmail
                )
        }
        val delegatedKeys = matchingDelegations
            .map { ClassSectionKey(it.className, it.section) }
            .distinct()

        val subjectAndGrantKeys = collectSubjectAndGrantSections(
            identity = identity,
            subjectMappings = subjectMappings,
            permissionGrant = permissionGrant,
            userAuthRole = userAuthRole,
            timetableEntries = timetableEntries,
            teacherDisplayName = teacherDisplayName
        )

        // Fallback to single explicit profile class-section ONLY when no structured assignment exists
        // and NEVER expands multi-class × multi-section Cartesian product!
        val fallbackPairs = buildList {
            if (classTeacherKeys.isEmpty() && delegatedKeys.isEmpty() && subjectAndGrantKeys.isEmpty()) {
                val explicitUserPairs = userAuthRole?.assignedClassSections.orEmpty()
                    .mapNotNull { parseKey(it) }
                if (explicitUserPairs.isNotEmpty()) {
                    addAll(explicitUserPairs)
                } else if (identity.fallbackAssignedClass.isNotBlank()) {
                    add(ClassSectionKey(identity.fallbackAssignedClass, identity.fallbackAssignedSection.ifBlank { "A" }))
                } else if (identity.approvedAssignedClasses.size == 1) {
                    val onlyCls = identity.approvedAssignedClasses.first()
                    val secs = identity.approvedAssignedSections.filter { it.isNotBlank() }.ifEmpty { listOf("A") }
                    secs.forEach { sec -> add(ClassSectionKey(onlyCls, sec)) }
                } else if (identity.approvedAssignedClasses.isNotEmpty() && identity.approvedAssignedSections.size == 1) {
                    val onlySec = identity.approvedAssignedSections.first()
                    identity.approvedAssignedClasses.filter { it.isNotBlank() }.forEach { cls ->
                        add(ClassSectionKey(cls, onlySec))
                    }
                }
            }
        }

        val effectiveClassTeacherKeys = if (effectiveRole == StaffRole.CLASS_TEACHER && classTeacherKeys.isEmpty()) {
            fallbackPairs
        } else {
            classTeacherKeys
        }

        val allAccessible = (effectiveClassTeacherKeys + delegatedKeys + subjectAndGrantKeys + fallbackPairs)
            .distinct()
            .sortedWith(compareBy({ it.normalizedClass.toIntOrNull() ?: 99 }, { it.normalizedClass }, { it.normalizedSection }))

        val isReadOnlyRole = effectiveRole == StaffRole.REPORT_VIEWER ||
            effectiveRole == StaffRole.STUDENT ||
            effectiveRole == StaffRole.PARENT

        // Compute EXACT class-sections where this teacher is authorized to MARK attendance.
        // STRICT POLICY: Pure Subject Teachers NEVER get attendance marking permission by default
        // unless assigned as Class Teacher, active Substitute Delegation, or explicit Admin/Principal grant!
        val explicitlyRevokedMarkKeys = permissionGrant?.classSpecificGrants.orEmpty()
            .filterValues { !it.canMarkAttendance }
            .keys
            .mapNotNull { parseKey(it) }
            .toSet()

        val explicitGrantMarkKeys = buildList {
            permissionGrant?.classSpecificGrants.orEmpty().forEach { (key, flags) ->
                if (flags.canMarkAttendance) parseKey(key)?.let { add(it) }
            }
            if (permissionGrant?.globalMarkAttendance == true) {
                addAll(allAccessible)
            }
            if (userAuthRole != null &&
                userAuthRole.statusEnum == AccountStatus.APPROVED &&
                userAuthRole.canMarkClassAttendance
            ) {
                userAuthRole.assignedClassSections.forEach { raw -> parseKey(raw)?.let { add(it) } }
                if (userAuthRole.assignedClassSections.isEmpty() && userAuthRole.assignedClasses.isNotEmpty()) {
                    val secs = userAuthRole.assignedSections.filter { it.isNotBlank() }
                    userAuthRole.assignedClasses.forEach { cls ->
                        if (secs.size == 1) add(ClassSectionKey(cls, secs.first()))
                        else if (userAuthRole.assignedClasses.size == 1) {
                            secs.forEach { sec -> add(ClassSectionKey(cls, sec)) }
                        }
                    }
                }
            }
        }

        val markableKeys = if (isReadOnlyRole) {
            emptyList()
        } else {
            (classTeacherKeys + delegatedKeys + explicitGrantMarkKeys)
                .distinct()
                .filterNot { it in explicitlyRevokedMarkKeys }
                .sortedWith(compareBy({ it.normalizedClass.toIntOrNull() ?: 99 }, { it.normalizedClass }, { it.normalizedSection }))
        }

        val canMarkAny = markableKeys.isNotEmpty()

        val tier = when {
            isReadOnlyRole -> AttendancePermissionTier.READ_ONLY_USER
            classTeacherKeys.isNotEmpty() -> AttendancePermissionTier.CLASS_TEACHER
            else -> AttendancePermissionTier.SUBJECT_TEACHER
        }

        val unassigned = allAccessible.isEmpty()
        return CentralizedAccessDecision(
            authUid = authUid,
            effectiveRole = effectiveRole,
            permissionTier = tier,
            isApprovedAndActive = true,
            isUnrestrictedSchoolWide = false,
            assignedClassTeacherSections = classTeacherKeys,
            delegatedClassSections = delegatedKeys,
            activeDelegationsForTeacher = matchingDelegations,
            subjectAndGrantClassSections = subjectAndGrantKeys.filterNot { it in classTeacherKeys || it in delegatedKeys },
            allAccessibleClassSections = allAccessible,
            canAccessStudentManagement = !unassigned,
            canAccessAttendanceModule = !unassigned && canMarkAny,
            canAccessDakshataAndExams = !unassigned && !isReadOnlyRole,
            canAccessMarksheetAndReports = !unassigned,
            isUnassignedTeacher = unassigned,
            unassignedWarningMessage = if (unassigned) UNASSIGNED_CLASS_MESSAGE else null,
            markableClassSections = markableKeys,
            canMarkAnyClassAttendance = canMarkAny
        )
    }

    /**
     * Converts a [CentralizedAccessDecision] into [TeacherClassAccessScope] so every existing
     * screen (Students, Attendance, Dakshata, Reports, Teacher Dashboard) uses the exact same scope.
     */
    fun toTeacherClassAccessScope(decision: CentralizedAccessDecision): TeacherClassAccessScope {
        if (decision.isUnrestrictedSchoolWide) return TeacherClassAccessScope.UNRESTRICTED
        return TeacherClassAccessScope(
            isRestrictedToAssignedClasses = true,
            primaryAssignedClasses = decision.allAccessibleClassSections,
            delegatedClasses = decision.delegatedClassSections,
            activeDelegationsForTeacher = decision.activeDelegationsForTeacher,
            classTeacherClasses = decision.assignedClassTeacherSections,
            periodViewOnlyClasses = decision.subjectAndGrantClassSections
        )
    }

    /**
     * Evaluates class-section attendance & student-editing capabilities with strict adherence to
     * the Attendance Permission Matrix and immediate reflection of Admin permission grants/revocations.
     */
    fun resolveClassCapabilities(
        role: StaffRole,
        identity: TeacherIdentitySnapshot,
        settings: SchoolSettings,
        className: String,
        section: String,
        dateIso: String,
        classTeacherAssignments: List<ClassTeacherAssignment>,
        delegations: List<AttendanceDelegation>,
        subjectMappings: List<TeacherSubjectMapping>,
        permissionGrant: TeacherPermissionGrant?,
        userAuthRole: UserAuthRoleProfile? = null,
        timetableEntries: List<TimetableEntry> = emptyList(),
        teacherDisplayName: String = "",
        availableStudents: List<Student> = emptyList(),
        isLivePreview: Boolean = false
    ): ResolvedClassCapabilities {
        val normClass = className.trim()
        val normSec = section.trim().ifBlank { "A" }

        // 1. Super Admin / Principal / Admin / Vice-Principal
        if (role.isAdminOrPrincipal) {
            return ResolvedClassCapabilities(
                className = normClass,
                section = normSec,
                isClassTeacherForThisClass = false,
                isDelegatedSubstituteForThisClass = false,
                isSubjectTeacherForThisClass = false,
                isViewOnlySubjectAccess = false,
                canViewStudents = true,
                canViewAttendance = true,
                canMarkAttendance = true,
                canEditAttendanceBeforeLock = true,
                canModifyLockedAttendance = true,
                canEditStudentProfile = true,
                canUpdateStudentMobile = true,
                canUpdateStudentAddress = true,
                canUpdateStudentInfo = true,
                canViewReports = true,
                canExportReports = true,
                canManageAssignedClasses = true,
                isPeriodAssignedForThisClass = false
            )
        }

        val targetKey = ClassSectionKey(normClass, normSec)

        // 2a. Wing In-charge: bounded by custom WingPermissionEngine with live Role Matrix & Preview support
        if (role == StaffRole.WING_INCHARGE) {
            val wingAccess = WingPermissionEngine.evaluate(
                role = role,
                grant = permissionGrant,
                todayIsoIst = dateIso,
                settings = settings,
                availableStudents = availableStudents,
                isLivePreview = isLivePreview
            )
            val inClass = wingAccess.canAccessClassSection(normClass, normSec)
            val canViewStu = inClass && !wingAccess.isReportOnly &&
                wingAccess.canPerform(com.example.data.model.WingModuleKey.STUDENT_INFORMATION, com.example.data.model.WingModuleAction.VIEW)
            val canViewAtt = inClass && (
                wingAccess.canPerform(com.example.data.model.WingModuleKey.ATTENDANCE_DASHBOARD, com.example.data.model.WingModuleAction.VIEW) ||
                    wingAccess.canPerform(com.example.data.model.WingModuleKey.ATTENDANCE_REPORTS, com.example.data.model.WingModuleAction.VIEW)
                )
            val canMark = inClass && wingAccess.canMarkOrSubmitAttendance
            val canEditAtt = inClass && !wingAccess.isViewerOnly && !wingAccess.isReportOnly &&
                wingAccess.canPerform(com.example.data.model.WingModuleKey.ATTENDANCE_DASHBOARD, com.example.data.model.WingModuleAction.EDIT)
            val canEditStu = inClass && !wingAccess.isViewerOnly && !wingAccess.isReportOnly &&
                wingAccess.canPerform(com.example.data.model.WingModuleKey.STUDENT_INFORMATION, com.example.data.model.WingModuleAction.EDIT)
            val canViewRep = inClass && (
                wingAccess.canPerform(com.example.data.model.WingModuleKey.ATTENDANCE_REPORTS, com.example.data.model.WingModuleAction.VIEW) ||
                    wingAccess.canPerform(com.example.data.model.WingModuleKey.EXAMINATION_REPORTS, com.example.data.model.WingModuleAction.VIEW)
                )
            val canExportRep = inClass && wingAccess.canDownloadOrExportAnyReport
            return ResolvedClassCapabilities(
                className = normClass,
                section = normSec,
                isClassTeacherForThisClass = false,
                isDelegatedSubstituteForThisClass = false,
                isSubjectTeacherForThisClass = false,
                isViewOnlySubjectAccess = !canMark && !canEditStu,
                canViewStudents = canViewStu,
                canViewAttendance = canViewAtt,
                canMarkAttendance = canMark,
                canEditAttendanceBeforeLock = canEditAtt,
                canModifyLockedAttendance = false,
                canEditStudentProfile = canEditStu,
                canUpdateStudentMobile = canEditStu,
                canUpdateStudentAddress = canEditStu,
                canUpdateStudentInfo = canEditStu,
                canViewReports = canViewRep,
                canExportReports = canExportRep,
                canManageAssignedClasses = false,
                isPeriodAssignedForThisClass = false
            )
        }

        // 2a-ii. School Counselor / Mentor: read-only student/attendance/report context across school for counseling & PTM
        if (role == StaffRole.COUNSELOR) {
            return ResolvedClassCapabilities(
                className = normClass,
                section = normSec,
                isClassTeacherForThisClass = false,
                isDelegatedSubstituteForThisClass = false,
                isSubjectTeacherForThisClass = false,
                isViewOnlySubjectAccess = true,
                canViewStudents = true,
                canViewAttendance = true,
                canMarkAttendance = false,
                canEditAttendanceBeforeLock = false,
                canModifyLockedAttendance = false,
                canEditStudentProfile = false,
                canUpdateStudentMobile = false,
                canUpdateStudentAddress = false,
                canUpdateStudentInfo = false,
                canViewReports = true,
                canExportReports = false,
                canManageAssignedClasses = false,
                isPeriodAssignedForThisClass = false
            )
        }

        // 2b. Read-only user (REPORT_VIEWER / STUDENT / PARENT): NEVER mark or edit attendance
        if (role == StaffRole.REPORT_VIEWER || role == StaffRole.STUDENT || role == StaffRole.PARENT) {
            val assigned = collectSubjectAndGrantSections(
                identity, subjectMappings, permissionGrant, userAuthRole, timetableEntries, teacherDisplayName
            ) + collectClassTeacherSections(identity, classTeacherAssignments, permissionGrant, userAuthRole)
            val canView = assigned.any { it == targetKey }
            return ResolvedClassCapabilities(
                className = normClass,
                section = normSec,
                isClassTeacherForThisClass = false,
                isDelegatedSubstituteForThisClass = false,
                isSubjectTeacherForThisClass = false,
                isViewOnlySubjectAccess = true,
                canViewStudents = canView,
                canViewAttendance = canView,
                canMarkAttendance = false,
                canEditAttendanceBeforeLock = false,
                canModifyLockedAttendance = false,
                canEditStudentProfile = false,
                canUpdateStudentMobile = false,
                canUpdateStudentAddress = false,
                canUpdateStudentInfo = false,
                canViewReports = canView,
                canExportReports = false,
                canManageAssignedClasses = false,
                isPeriodAssignedForThisClass = false
            )
        }

        val explicitClassFlags: ClassPermissionFlags? = permissionGrant?.flagsForClassSection(normClass, normSec)

        // Check authoritative Class Teacher assignment (matched by UID, Teacher ID, OR verified Email)
        val isClassTeacher = collectClassTeacherSections(
            identity = identity,
            classTeacherAssignments = classTeacherAssignments,
            permissionGrant = permissionGrant,
            userAuthRole = userAuthRole
        ).any { it == targetKey }

        // Check active Substitute Delegation for target date
        val isSubstitute = delegations.any {
            it.isActiveOnDate(dateIso) &&
                ClassSectionKey(it.className, it.section) == targetKey &&
                identity.matches(
                    targetUserId = it.substituteTeacherUserId,
                    targetAuthUid = it.substituteTeacherAuthUid,
                    targetEmail = it.substituteTeacherEmail
                )
        }

        // Check Assigned Timetable Period
        val isPeriodAssigned = timetableEntries.any { entry ->
            entry.className.isNotBlank() &&
                ClassSectionKey(entry.className, entry.section) == targetKey &&
                AdvancedAttendanceAndPermissionHelper.matchesTimetableEntry(entry, identity, teacherDisplayName)
        }

        // Check Subject / Timetable assignment
        val isSubjectTeacher = isPeriodAssigned || collectSubjectAndGrantSections(
            identity = identity,
            subjectMappings = subjectMappings,
            permissionGrant = permissionGrant,
            userAuthRole = userAuthRole,
            timetableEntries = timetableEntries,
            teacherDisplayName = teacherDisplayName
        ).any { it == targetKey }

        val hasExplicitAdminMarkGrant =
            (explicitClassFlags?.canMarkAttendance == true) ||
                (permissionGrant?.globalMarkAttendance == true)

        // If Admin explicitly set classSpecificGrants[key].canMarkAttendance = false, honor revocation immediately!
        val explicitlyRevokedMarkForClass = explicitClassFlags != null && !explicitClassFlags.canMarkAttendance

        val canMark = when {
            explicitlyRevokedMarkForClass -> false
            hasExplicitAdminMarkGrant -> true
            isSubstitute -> true
            isClassTeacher -> true // Active Class Teacher assignment is ALWAYS honored unless explicitly revoked above
            userAuthRole != null && userAuthRole.statusEnum == AccountStatus.APPROVED &&
                userAuthRole.canMarkClassAttendance &&
                userAuthRole.isAssignedToClassSection(normClass, normSec) -> true
            else -> false
        }

        val canEditBeforeLock = when {
            explicitlyRevokedMarkForClass -> false
            explicitClassFlags?.canEditAttendanceBeforeLock == true -> true
            permissionGrant?.globalEditAttendanceBeforeLock == true && canMark -> true
            canMark -> true
            else -> false
        }

        val canView = isClassTeacher || isSubstitute || isSubjectTeacher || hasExplicitAdminMarkGrant ||
            (explicitClassFlags?.canViewStudents == true) ||
            (explicitClassFlags?.canViewAttendance == true)

        val canEditProfile = (isClassTeacher && settings.teacherCanEditBasicInfo) ||
            (explicitClassFlags?.canEditStudentProfile == true) ||
            (permissionGrant?.globalEditStudentProfile == true && canView)
        val canUpdateMobile = canEditProfile ||
            (isClassTeacher && settings.teacherCanEditContactAddress) ||
            (explicitClassFlags?.canUpdateStudentMobile == true) ||
            (permissionGrant?.globalUpdateStudentMobile == true && canView)
        val canUpdateAddress = canEditProfile ||
            (isClassTeacher && settings.teacherCanEditContactAddress) ||
            (explicitClassFlags?.canUpdateStudentAddress == true) ||
            (permissionGrant?.globalUpdateStudentAddress == true && canView)
        val canUpdateInfo = canEditProfile ||
            (isClassTeacher && (settings.teacherCanEditBasicInfo || settings.teacherCanEditAcademicTransport)) ||
            (explicitClassFlags?.canUpdateStudentInfo == true) ||
            (permissionGrant?.globalUpdateStudentInfo == true && canView)

        val isViewOnlySubject = !isClassTeacher && !isSubstitute && !canMark &&
            !canEditProfile && !canUpdateMobile && !canUpdateAddress && !canUpdateInfo

        return ResolvedClassCapabilities(
            className = normClass,
            section = normSec,
            isClassTeacherForThisClass = isClassTeacher,
            isDelegatedSubstituteForThisClass = isSubstitute,
            isSubjectTeacherForThisClass = isSubjectTeacher,
            isViewOnlySubjectAccess = isViewOnlySubject,
            canViewStudents = canView,
            canViewAttendance = canView,
            canMarkAttendance = canMark,
            canEditAttendanceBeforeLock = canEditBeforeLock,
            canModifyLockedAttendance = false,
            canEditStudentProfile = canEditProfile,
            canUpdateStudentMobile = canUpdateMobile,
            canUpdateStudentAddress = canUpdateAddress,
            canUpdateStudentInfo = canUpdateInfo,
            canViewReports = canView && ((explicitClassFlags?.canViewReports ?: true) || isClassTeacher),
            canExportReports = canView && (
                (isClassTeacher && settings.teacherCanExportReports) ||
                    (explicitClassFlags?.canExportReports == true) ||
                    (permissionGrant?.globalExportReports == true)
                ),
            canManageAssignedClasses = isClassTeacher ||
                (explicitClassFlags?.canManageAssignedClasses == true) ||
                (permissionGrant?.globalManageAssignedClasses == true),
            isPeriodAssignedForThisClass = isPeriodAssigned
        )
    }

    fun collectClassTeacherSections(
        identity: TeacherIdentitySnapshot,
        classTeacherAssignments: List<ClassTeacherAssignment>,
        permissionGrant: TeacherPermissionGrant?,
        userAuthRole: UserAuthRoleProfile?
    ): List<ClassSectionKey> {
        val out = LinkedHashSet<ClassSectionKey>()

        // 1. Primary single source of truth: active class_teacher_assignments collection
        classTeacherAssignments
            .filter {
                it.active && identity.matches(
                    targetUserId = it.teacherUserId,
                    targetAuthUid = it.teacherAuthUid,
                    targetEmail = it.teacherEmail
                )
            }
            .forEach { out.add(ClassSectionKey(it.className, it.section)) }

        // 2. TeacherPermissionGrant explicit Class Teacher fields
        if (permissionGrant != null && permissionGrant.isClassTeacher && permissionGrant.classTeacherClass.isNotBlank()) {
            out.add(ClassSectionKey(permissionGrant.classTeacherClass, permissionGrant.classTeacherSection.ifBlank { "A" }))
        }
        permissionGrant?.additionalClassTeacherSections.orEmpty().forEach { raw ->
            parseKey(raw)?.let { out.add(it) }
        }

        // 3. Authoritative /users/{uid} Class Teacher fields (only if active)
        if (userAuthRole != null && userAuthRole.statusEnum == AccountStatus.APPROVED &&
            userAuthRole.isClassTeacher && userAuthRole.classTeacherClass.isNotBlank()
        ) {
            out.add(ClassSectionKey(userAuthRole.classTeacherClass, userAuthRole.classTeacherSection.ifBlank { "A" }))
        }

        return out.toList()
    }

    private fun collectSubjectAndGrantSections(
        identity: TeacherIdentitySnapshot,
        subjectMappings: List<TeacherSubjectMapping>,
        permissionGrant: TeacherPermissionGrant?,
        userAuthRole: UserAuthRoleProfile?,
        timetableEntries: List<TimetableEntry>,
        teacherDisplayName: String
    ): List<ClassSectionKey> {
        val out = LinkedHashSet<ClassSectionKey>()

        // 1. Active Teacher-Subject-Class mappings
        subjectMappings
            .filter {
                it.active && identity.matches(
                    targetUserId = it.teacherUserId,
                    targetAuthUid = it.teacherAuthUid,
                    targetEmail = it.teacherEmail
                )
            }
            .forEach { out.add(ClassSectionKey(it.className, it.section)) }

        // 2. Explicit classSpecificGrants (only where at least view or mark is enabled)
        permissionGrant?.classSpecificGrants.orEmpty().forEach { (key, flags) ->
            if (flags.canViewStudents || flags.canViewAttendance || flags.canMarkAttendance) {
                parseKey(key)?.let { out.add(it) }
            }
        }
        permissionGrant?.subjectAssignedClasses.orEmpty().forEach { raw ->
            parseKey(raw)?.let { out.add(it) }
        }

        // 3. Explicit assignedClassSections on /users/{uid} (NEVER Cartesian-product cross-class!)
        if (userAuthRole != null && userAuthRole.statusEnum == AccountStatus.APPROVED) {
            userAuthRole.assignedClassSections.forEach { raw ->
                parseKey(raw)?.let { out.add(it) }
            }
        }

        // 4. Active weekly timetable periods
        timetableEntries
            .filter { entry ->
                entry.className.isNotBlank() &&
                    AdvancedAttendanceAndPermissionHelper.matchesTimetableEntry(entry, identity, teacherDisplayName)
            }
            .forEach { out.add(ClassSectionKey(it.className, it.section)) }

        return out.toList()
    }

    fun parseKey(raw: String): ClassSectionKey? {
        val clean = raw.trim()
        if (clean.isBlank()) return null
        val parts = clean.split("-", "_", " ").map { it.trim() }.filter { it.isNotBlank() }
        return when {
            parts.size >= 2 -> ClassSectionKey(parts.dropLast(1).joinToString(" "), parts.last())
            else -> null
        }
    }
}
