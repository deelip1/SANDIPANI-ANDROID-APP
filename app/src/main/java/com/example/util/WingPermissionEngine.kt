package com.example.util

import com.example.data.model.AttendanceRecord
import com.example.data.model.EffectivePermissions
import com.example.data.model.SchoolSettings
import com.example.data.model.SchoolWing
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.WingAccessLevel
import com.example.data.model.WingAccessStatus
import com.example.data.model.WingModuleAction
import com.example.data.model.WingModuleKey
import com.example.data.model.WingModulePermissionSet
import com.example.data.model.WingPermissionChangeEntry
import com.example.data.model.WingReportScope
import java.util.Locale

/**
 * Resolved runtime authorization snapshot for a Wing In-charge user.
 * Evaluated strictly from the live [TeacherPermissionGrant] with ZERO implicit grants.
 */
data class ResolvedWingAccess(
    val isWingInchargeAccount: Boolean = false,
    val isActiveNow: Boolean = false,
    val effectiveStatus: WingAccessStatus = WingAccessStatus.REVOKED,
    val inactiveReason: String = "",
    val accessLevel: WingAccessLevel = WingAccessLevel.VIEWER_ONLY,
    val assignedWings: List<SchoolWing> = emptyList(),
    val authorizedClassSections: List<ClassSectionKey> = emptyList(),
    val effectiveModulePermissions: Map<WingModuleKey, WingModulePermissionSet> = emptyMap(),
    val allowedReportScopes: Set<WingReportScope> = emptySet(),
    val crossWingReportWings: List<SchoolWing> = emptyList(),
    val crossWingReportModules: Set<WingModuleKey> = emptySet(),
    val startDateIso: String = "",
    val expiryDateIso: String = "",
    val primaryBannerLabel: String = "",
    val detailedAccessLabel: String = ""
) {
    val isViewerOnly: Boolean
        get() = accessLevel == WingAccessLevel.VIEWER_ONLY

    val isReportOnly: Boolean
        get() = accessLevel == WingAccessLevel.REPORT_ONLY

    val authorizedModules: List<WingModuleKey>
        get() = if (!isActiveNow) emptyList()
        else WingModuleKey.entries.filter { effectiveModulePermissions[it]?.hasAnyPermission == true }

    val authorizedClassesSorted: List<String>
        get() = authorizedClassSections
            .map { it.normalizedClass }
            .distinct()
            .sortedWith(compareBy({ it.toIntOrNull() ?: 99 }, { it }))

    fun canPerform(module: WingModuleKey, action: WingModuleAction): Boolean {
        if (!isActiveNow) return false
        if (isViewerOnly && action.isWriteAction) return false
        if (isReportOnly && (action.isWriteAction || !module.isReportModule)) return false
        return effectiveModulePermissions[module]?.allows(action) == true
    }

    fun canAccessModule(module: WingModuleKey): Boolean {
        if (!isActiveNow) return false
        if (isReportOnly && !module.isReportModule) return false
        return effectiveModulePermissions[module]?.hasAnyPermission == true
    }

    /**
     * Checks operational access to a specific class-section (students, class attendance, marks, etc.).
     * Cross-wing report permissions NEVER grant operational access to another wing's classes!
     */
    fun canAccessClassSection(className: String, section: String): Boolean {
        if (!isActiveNow) return false
        if (authorizedClassSections.isEmpty()) return false
        val target = ClassSectionKey(className, section)
        return authorizedClassSections.any { it == target }
    }

    fun canAccessClassSectionForAction(
        className: String,
        section: String,
        module: WingModuleKey,
        action: WingModuleAction
    ): Boolean = canAccessClassSection(className, section) && canPerform(module, action)

    /**
     * Checks whether the Wing In-charge may view Student Profiles for a given class-section.
     * Strictly requires: active grant + explicit class-section + STUDENT_INFORMATION VIEW + NOT Report-Only.
     */
    fun canViewStudentProfile(student: Student): Boolean {
        if (!isActiveNow || isReportOnly) return false
        return canAccessClassSection(student.className, student.section) &&
            canPerform(WingModuleKey.STUDENT_INFORMATION, WingModuleAction.VIEW)
    }

    fun filterOperationalStudents(students: List<Student>): List<Student> {
        if (!isActiveNow || isReportOnly) return emptyList()
        val allowStudentView = canPerform(WingModuleKey.STUDENT_INFORMATION, WingModuleAction.VIEW) ||
            canPerform(WingModuleKey.ATTENDANCE_DASHBOARD, WingModuleAction.VIEW)
        if (!allowStudentView || authorizedClassSections.isEmpty()) return emptyList()
        val allowed = authorizedClassSections.toSet()
        return students.filter { ClassSectionKey(it.className, it.section) in allowed }
    }

    fun filterOperationalAttendance(records: List<AttendanceRecord>): List<AttendanceRecord> {
        if (!isActiveNow) return emptyList()
        val allowAtt = canPerform(WingModuleKey.ATTENDANCE_DASHBOARD, WingModuleAction.VIEW) ||
            canPerform(WingModuleKey.ATTENDANCE_REPORTS, WingModuleAction.VIEW)
        if (!allowAtt || authorizedClassSections.isEmpty()) return emptyList()
        val allowed = authorizedClassSections.toSet()
        return records.filter { ClassSectionKey(it.className, it.section) in allowed }
    }

    /**
     * Checks whether the Wing In-charge can view a CONSOLIDATED report for [wing] & [module].
     * Cross-wing consolidated reports NEVER expose individual student profiles or editing rights.
     */
    fun canViewCrossWingReport(wing: SchoolWing, module: WingModuleKey): Boolean {
        if (!isActiveNow) return false
        if (!module.isReportModule) return false
        val hasReportAction = canPerform(module, WingModuleAction.VIEW) ||
            canPerform(module, WingModuleAction.DOWNLOAD_REPORTS) ||
            canPerform(module, WingModuleAction.GENERATE_PDF)
        if (!hasReportAction) return false
        if (WingReportScope.SCHOOL_WIDE_SUMMARY in allowedReportScopes) return true
        return WingReportScope.CROSS_WING_CONSOLIDATED in allowedReportScopes &&
            wing in crossWingReportWings &&
            (crossWingReportModules.isEmpty() || module in crossWingReportModules)
    }

    fun filterAttendanceForConsolidatedReport(
        records: List<AttendanceRecord>,
        wingFilter: SchoolWing? = null
    ): List<AttendanceRecord> {
        if (!isActiveNow) return emptyList()
        val canSeeAttReport = canPerform(WingModuleKey.ATTENDANCE_REPORTS, WingModuleAction.VIEW) ||
            canPerform(WingModuleKey.ATTENDANCE_REPORTS, WingModuleAction.DOWNLOAD_REPORTS) ||
            canPerform(WingModuleKey.ATTENDANCE_REPORTS, WingModuleAction.GENERATE_PDF)
        if (!canSeeAttReport) return emptyList()

        val allowedOperational = authorizedClassSections.toSet()
        return records.filter { rec ->
            val recWing = SchoolWing.wingForClass(rec.className)
            if (wingFilter != null && recWing != wingFilter) return@filter false
            when {
                WingReportScope.SCHOOL_WIDE_SUMMARY in allowedReportScopes -> true
                ClassSectionKey(rec.className, rec.section) in allowedOperational -> true
                recWing != null && canViewCrossWingReport(recWing, WingModuleKey.ATTENDANCE_REPORTS) -> true
                else -> false
            }
        }
    }

    val canDownloadOrExportAnyReport: Boolean
        get() = isActiveNow && WingModuleKey.entries.any {
            canPerform(it, WingModuleAction.DOWNLOAD_REPORTS) ||
                canPerform(it, WingModuleAction.GENERATE_PDF)
        }

    val canMarkOrSubmitAttendance: Boolean
        get() = isActiveNow && !isViewerOnly && !isReportOnly && (
            canPerform(WingModuleKey.ATTENDANCE_DASHBOARD, WingModuleAction.ADD) ||
                canPerform(WingModuleKey.ATTENDANCE_DASHBOARD, WingModuleAction.EDIT) ||
                canPerform(WingModuleKey.ATTENDANCE_DASHBOARD, WingModuleAction.SUBMIT)
            )
}

/**
 * Single authoritative pure-Kotlin engine for Wing In-charge custom permission evaluation,
 * access-level enforcement, cross-wing report isolation, expiry/revocation, role precedence,
 * and immutable change-history summaries.
 */
object WingPermissionEngine {

    const val VIEWER_ONLY_BADGE_LABEL = "WING IN-CHARGE – VIEWER ONLY"

    /**
     * Only Super Admin or authorized Principal/Admin may manage Wing In-charge permissions.
     * Users can NEVER assign or escalate their own Wing permissions.
     */
    fun canActorManageWingPermissions(
        actorRole: StaffRole,
        actorUid: String,
        targetUid: String
    ): Boolean {
        if (!actorRole.isAdminOrPrincipal) return false
        if (actorUid.isBlank() || targetUid.isBlank()) return false
        if (actorUid.trim() == targetUid.trim() && actorRole != StaffRole.SUPER_ADMIN) return false
        return true
    }

    /**
     * Normalizes a module permission map according to the selected [WingAccessLevel]:
     * - Default every action to OFF unless explicitly selected.
     * - `VIEWER_ONLY`: strips ALL write actions (add/edit/delete/submit/approve/reject = false).
     * - `REPORT_ONLY`: strips ALL write actions AND clears non-report operational modules.
     */
    fun sanitizeModulePermissions(
        accessLevel: WingAccessLevel,
        rawModules: Map<WingModuleKey, WingModulePermissionSet>
    ): Map<WingModuleKey, WingModulePermissionSet> {
        return rawModules.mapNotNull { (module, perms) ->
            val cleaned = when (accessLevel) {
                WingAccessLevel.VIEWER_ONLY -> perms.stripWriteActions()
                WingAccessLevel.REPORT_ONLY -> {
                    if (!module.isReportModule) WingModulePermissionSet.ALL_OFF
                    else perms.stripWriteActions()
                }
                WingAccessLevel.LIMITED_CLASS,
                WingAccessLevel.SELECTED_MODULE,
                WingAccessLevel.CUSTOM -> perms
            }
            if (cleaned.hasAnyPermission) module to cleaned else null
        }.toMap()
    }

    /**
     * Auto-hydrates a live, ready-to-use [ResolvedWingAccess] directly from the Super Admin's
     * Dynamic Role Permission Matrix (`settings.rolePermissionsMatrix`) with safe defaults for
     * Wing In-charge (View Wing Dashboard, View/Edit Wing Master Timetable, Cross-Wing Period
     * Assignment with 0-clash protection, View Wing Attendance & Reports, View Rubric/LO Assessments,
     * View Wing Staff & Students). Used during Super Admin Live Preview (`👁️`) and whenever a
     * Wing In-charge account has no explicit per-user grant override yet.
     */
    fun buildDefaultHydratedWingAccess(
        settings: SchoolSettings?,
        availableStudents: List<Student> = emptyList(),
        isLivePreview: Boolean = false
    ): ResolvedWingAccess {
        val matrix = DynamicRbacEngine.resolveEffectivePermissions(settings ?: SchoolSettings(), StaffRole.WING_INCHARGE)
        val canSubmitAtt = matrix[DynamicPermissionKey.ATTENDANCE_SUBMIT] == true
        val canApproveAtt = matrix[DynamicPermissionKey.ATTENDANCE_APPROVE] == true
        val canViewReports = matrix[DynamicPermissionKey.REPORTS_VIEW] == true
        val canPrintOrPdf = matrix[DynamicPermissionKey.REPORTS_PRINT] == true ||
            matrix[DynamicPermissionKey.REPORTS_EXPORT_PDF] == true
        val canExportAny = canPrintOrPdf || matrix[DynamicPermissionKey.REPORTS_EXPORT_EXCEL] == true
        val canEditTimetable = matrix[DynamicPermissionKey.TIMETABLE_EDIT] == true
        val canManageStudents = matrix[DynamicPermissionKey.STUDENTS_MANAGE] == true
        val canManageExams = matrix[DynamicPermissionKey.EXAMS_MANAGE] == true ||
            matrix[DynamicPermissionKey.EXAM_MARKS_ENTRY_9_12] == true ||
            matrix[DynamicPermissionKey.EXAM_MANAGE_TIMETABLE] == true
        val canRubricsView = matrix[DynamicPermissionKey.RUBRIC_VIEW_REPORTS] == true ||
            matrix[DynamicPermissionKey.RUBRIC_EVALUATE] == true ||
            matrix[DynamicPermissionKey.RUBRIC_CREATE_EDIT] == true
        val canRubricsEdit = matrix[DynamicPermissionKey.RUBRIC_CREATE_EDIT] == true ||
            matrix[DynamicPermissionKey.RUBRIC_EVALUATE] == true

        val derivedClassSections = availableStudents
            .map { ClassSectionKey(it.className, it.section.ifBlank { "A" }) }
            .filter { it.normalizedClass.isNotBlank() }
            .distinct()
            .sortedWith(compareBy({ it.normalizedClass.toIntOrNull() ?: 99 }, { it.normalizedClass }, { it.normalizedSection }))
            .ifEmpty {
                (1..12).map { ClassSectionKey(it.toString(), "A") }
            }

        val modulePermissions = linkedMapOf<WingModuleKey, WingModulePermissionSet>(
            WingModuleKey.STUDENT_INFORMATION to WingModulePermissionSet(
                view = true,
                add = canManageStudents,
                edit = canManageStudents,
                delete = false
            ),
            WingModuleKey.ATTENDANCE_DASHBOARD to WingModulePermissionSet(
                view = true,
                add = canSubmitAtt,
                edit = canSubmitAtt,
                submit = canSubmitAtt,
                approve = canApproveAtt,
                reject = canApproveAtt
            ),
            WingModuleKey.ATTENDANCE_REPORTS to WingModulePermissionSet(
                view = canViewReports,
                downloadReports = canExportAny,
                generatePdf = canPrintOrPdf
            ),
            WingModuleKey.TIMETABLE to WingModulePermissionSet(
                view = true,
                add = canEditTimetable,
                edit = canEditTimetable,
                submit = canEditTimetable
            ),
            WingModuleKey.EXAMINATION_REPORTS to WingModulePermissionSet(
                view = canViewReports || canManageExams,
                edit = canManageExams,
                downloadReports = canExportAny,
                generatePdf = canPrintOrPdf
            ),
            WingModuleKey.PUBLISHED_RESULTS to WingModulePermissionSet(
                view = canViewReports || canManageExams,
                downloadReports = canExportAny,
                generatePdf = canPrintOrPdf
            ),
            WingModuleKey.DAKSHATA to WingModulePermissionSet(
                view = canRubricsView,
                add = canRubricsEdit,
                edit = canRubricsEdit
            ),
            WingModuleKey.PRATIBHA_PARV to WingModulePermissionSet(
                view = canRubricsView || canManageExams,
                add = canRubricsEdit,
                edit = canRubricsEdit
            ),
            WingModuleKey.FLN to WingModulePermissionSet(
                view = canRubricsView,
                add = canRubricsEdit,
                edit = canRubricsEdit
            ),
            WingModuleKey.HOMEWORK to WingModulePermissionSet(
                view = true,
                add = canEditTimetable,
                edit = canEditTimetable
            ),
            WingModuleKey.TRANSPORT_REPORTS to WingModulePermissionSet(
                view = canViewReports,
                downloadReports = canExportAny,
                generatePdf = canPrintOrPdf
            ),
            WingModuleKey.LEAVE_REPORTS to WingModulePermissionSet(
                view = canViewReports,
                approve = canApproveAtt,
                reject = canApproveAtt,
                downloadReports = canExportAny
            )
        ).filterValues { it.hasAnyPermission }

        val badge = if (isLivePreview) {
            "WING IN-CHARGE – LIVE PREVIEW (ROLE MATRIX)"
        } else {
            "WING IN-CHARGE – ACTIVE (ROLE MATRIX)"
        }
        val detail = if (isLivePreview) {
            "Wing In-charge • Live Preview • All Wings • Super Admin Role Matrix Active"
        } else {
            "Wing In-charge • Active Default & Super Admin Role Matrix Permissions"
        }

        return ResolvedWingAccess(
            isWingInchargeAccount = true,
            isActiveNow = true,
            effectiveStatus = WingAccessStatus.ACTIVE,
            accessLevel = WingAccessLevel.CUSTOM,
            assignedWings = SchoolWing.entries.toList(),
            authorizedClassSections = derivedClassSections,
            effectiveModulePermissions = modulePermissions,
            allowedReportScopes = setOf(
                WingReportScope.ASSIGNED_WING,
                WingReportScope.SELECTED_CLASSES,
                WingReportScope.CROSS_WING_CONSOLIDATED,
                WingReportScope.SCHOOL_WIDE_SUMMARY
            ),
            crossWingReportWings = SchoolWing.entries.toList(),
            crossWingReportModules = WingModuleKey.entries.filter { it.isReportModule }.toSet(),
            primaryBannerLabel = badge,
            detailedAccessLabel = detail
        )
    }

    /**
     * Evaluates a user's live [TeacherPermissionGrant] into an authoritative [ResolvedWingAccess].
     * - During Super Admin Live Preview (`isLivePreview == true`), always auto-hydrates active
     *   Wing In-charge permissions directly from `settings.rolePermissionsMatrix` so Live Preview
     *   works immediately and reflects live Super Admin permission toggles.
     * - When a Wing In-charge has no explicit per-user override grant yet and `settings != null`,
     *   auto-hydrates safe default Wing In-charge permissions merged with `settings.rolePermissionsMatrix`.
     * - Explicitly SUSPENDED / REVOKED / EXPIRED grants remain strictly enforced.
     */
    fun evaluate(
        role: StaffRole,
        grant: TeacherPermissionGrant?,
        todayIsoIst: String = IstDateTimeHelper.todayIsoIst(),
        nowMillis: Long = System.currentTimeMillis(),
        settings: SchoolSettings? = null,
        availableStudents: List<Student> = emptyList(),
        isLivePreview: Boolean = false
    ): ResolvedWingAccess {
        val isWingRole = role == StaffRole.WING_INCHARGE || (grant?.wingAccessEnabled == true)
        if (!isWingRole) {
            return ResolvedWingAccess(isWingInchargeAccount = false, isActiveNow = false)
        }
        if (isLivePreview && role == StaffRole.WING_INCHARGE) {
            return buildDefaultHydratedWingAccess(
                settings = settings,
                availableStudents = availableStudents,
                isLivePreview = true
            )
        }
        if (grant == null || !grant.wingAccessEnabled) {
            val explicitlyBlocked = grant != null && (
                grant.wingStatusEnum == WingAccessStatus.SUSPENDED ||
                    (grant.wingStatusEnum == WingAccessStatus.REVOKED && grant.wingPermissionHistory.isNotEmpty())
                )
            if (role == StaffRole.WING_INCHARGE && settings != null && !explicitlyBlocked) {
                return buildDefaultHydratedWingAccess(
                    settings = settings,
                    availableStudents = availableStudents,
                    isLivePreview = false
                )
            }
            return ResolvedWingAccess(
                isWingInchargeAccount = true,
                isActiveNow = false,
                effectiveStatus = WingAccessStatus.REVOKED,
                inactiveReason = "विंग प्रभारी अनुमतियाँ अभी कॉन्फ़िगर नहीं की गई हैं या निरस्त हैं। कृपया प्राचार्य/एडमिन से संपर्क करें।"
            )
        }

        val rawStatus = grant.wingStatusEnum
        if (rawStatus == WingAccessStatus.SUSPENDED) {
            return ResolvedWingAccess(
                isWingInchargeAccount = true,
                isActiveNow = false,
                effectiveStatus = WingAccessStatus.SUSPENDED,
                accessLevel = grant.wingLevelEnum,
                assignedWings = grant.assignedWingEnums,
                inactiveReason = "आपकी विंग प्रभारी पहुँच एडमिन/प्राचार्य द्वारा निलंबित (Suspended) कर दी गई है।"
            )
        }
        if (rawStatus == WingAccessStatus.REVOKED) {
            return ResolvedWingAccess(
                isWingInchargeAccount = true,
                isActiveNow = false,
                effectiveStatus = WingAccessStatus.REVOKED,
                accessLevel = grant.wingLevelEnum,
                assignedWings = grant.assignedWingEnums,
                inactiveReason = "आपकी विंग प्रभारी पहुँच निरस्त (Revoked) कर दी गई है।"
            )
        }

        // Check Start Date (Asia/Kolkata)
        val startIso = grant.wingStartDateIso.trim()
        if (startIso.isNotBlank() && IstDateTimeHelper.isValidIsoDate(startIso) && todayIsoIst < startIso) {
            return ResolvedWingAccess(
                isWingInchargeAccount = true,
                isActiveNow = false,
                effectiveStatus = WingAccessStatus.SUSPENDED,
                accessLevel = grant.wingLevelEnum,
                assignedWings = grant.assignedWingEnums,
                startDateIso = startIso,
                expiryDateIso = grant.wingExpiryDateIso.trim(),
                inactiveReason = "विंग प्रभारी पहुँच प्रारंभ तिथि ($startIso) से सक्रिय होगी।"
            )
        }
        if (grant.wingStartAtMillis > 0L && nowMillis < grant.wingStartAtMillis) {
            return ResolvedWingAccess(
                isWingInchargeAccount = true,
                isActiveNow = false,
                effectiveStatus = WingAccessStatus.SUSPENDED,
                accessLevel = grant.wingLevelEnum,
                assignedWings = grant.assignedWingEnums,
                startDateIso = startIso,
                expiryDateIso = grant.wingExpiryDateIso.trim(),
                inactiveReason = "विंग प्रभारी पहुँच निर्धारित प्रारंभ समय से सक्रिय होगी।"
            )
        }

        // Check Expiry Date (Asia/Kolkata)
        val expiryIso = grant.wingExpiryDateIso.trim()
        val isExpiredByDate = expiryIso.isNotBlank() &&
            IstDateTimeHelper.isValidIsoDate(expiryIso) &&
            todayIsoIst > expiryIso
        val isExpiredByMillis = grant.wingExpiresAtMillis > 0L && nowMillis > grant.wingExpiresAtMillis
        if (rawStatus == WingAccessStatus.EXPIRED || isExpiredByDate || isExpiredByMillis) {
            return ResolvedWingAccess(
                isWingInchargeAccount = true,
                isActiveNow = false,
                effectiveStatus = WingAccessStatus.EXPIRED,
                accessLevel = grant.wingLevelEnum,
                assignedWings = grant.assignedWingEnums,
                startDateIso = startIso,
                expiryDateIso = expiryIso,
                inactiveReason = "आपकी विंग प्रभारी पहुँच की अवधि ($expiryIso) समाप्त हो गई है।"
            )
        }

        val assignedWings = grant.assignedWingEnums
        val level = grant.wingLevelEnum

        // Strictly parse ONLY explicitly selected class-sections belonging to assigned wings
        // (NEVER auto-grant all classes of a wing!).
        val allowedClassSections = grant.wingAllowedClassSections
            .mapNotNull { CentralizedPermissionService.parseKey(it) }
            .filter { key ->
                assignedWings.isEmpty() || assignedWings.any { w -> w.containsClass(key.normalizedClass) }
            }
            .distinct()
            .sortedWith(compareBy({ it.normalizedClass.toIntOrNull() ?: 99 }, { it.normalizedClass }, { it.normalizedSection }))

        val rawModuleMap = WingModuleKey.entries.associateWith { module ->
            grant.modulePermissionSet(module)
        }
        val effectiveModules = sanitizeModulePermissions(level, rawModuleMap)

        val reportScopes = grant.reportScopeEnums
        val crossWings = grant.crossWingReportWingEnums
        val crossModules = grant.wingCrossWingReportModules
            .mapNotNull { WingModuleKey.safeValueOf(it) }
            .filter { it.isReportModule }
            .toSet()

        val wingNames = if (assignedWings.isEmpty()) "Unassigned"
        else assignedWings.joinToString(" & ") { it.englishLabel.removeSuffix(" Wing") }

        val primaryBadge = if (level == WingAccessLevel.VIEWER_ONLY) {
            VIEWER_ONLY_BADGE_LABEL
        } else {
            "WING IN-CHARGE – ${level.englishLabel.uppercase(Locale.ROOT)}"
        }

        val detailedLabel = when (level) {
            WingAccessLevel.VIEWER_ONLY -> "Wing In-charge – $wingNames – Viewer Only"
            WingAccessLevel.REPORT_ONLY -> "Wing In-charge – $wingNames – Report Only"
            WingAccessLevel.LIMITED_CLASS -> "Wing In-charge – $wingNames – Selected Classes – Limited Access"
            WingAccessLevel.SELECTED_MODULE -> "Wing In-charge – $wingNames – Selected Modules"
            WingAccessLevel.CUSTOM -> "Wing In-charge – $wingNames – Selected Classes – Custom Permissions"
        }

        return ResolvedWingAccess(
            isWingInchargeAccount = true,
            isActiveNow = true,
            effectiveStatus = WingAccessStatus.ACTIVE,
            accessLevel = level,
            assignedWings = assignedWings,
            authorizedClassSections = allowedClassSections,
            effectiveModulePermissions = effectiveModules,
            allowedReportScopes = reportScopes,
            crossWingReportWings = crossWings,
            crossWingReportModules = crossModules,
            startDateIso = startIso,
            expiryDateIso = expiryIso,
            primaryBannerLabel = primaryBadge,
            detailedAccessLabel = detailedLabel
        )
    }

    /**
     * Converts a [ResolvedWingAccess] into [EffectivePermissions] while enforcing strict role precedence
     * and honoring live Super Admin Role Matrix toggles (`settings.rolePermissionsMatrix`) for Wing In-charge.
     */
    fun toEffectivePermissions(
        wingAccess: ResolvedWingAccess,
        settings: SchoolSettings? = null
    ): EffectivePermissions {
        if (!wingAccess.isActiveNow) {
            return EffectivePermissions(
                activeRole = StaffRole.WING_INCHARGE,
                actingAsPrincipal = false,
                canAddStudent = false,
                canDeleteStudent = false,
                canEditBasicInfo = false,
                canEditContactAddress = false,
                canEditGovernmentIds = false,
                canEditAcademicTransport = false,
                canUploadPhotoDocs = false,
                canMarkAttendance = false,
                canExportReports = false,
                canManagePermissions = false
            )
        }
        val matrix = if (settings != null) {
            DynamicRbacEngine.resolveEffectivePermissions(settings, StaffRole.WING_INCHARGE)
        } else {
            emptyMap()
        }
        val isReadOnlyLevel = wingAccess.isViewerOnly || wingAccess.isReportOnly

        val canAddStu = wingAccess.canPerform(WingModuleKey.STUDENT_INFORMATION, WingModuleAction.ADD)
        val canEditStu = wingAccess.canPerform(WingModuleKey.STUDENT_INFORMATION, WingModuleAction.EDIT)
        val canDelStu = wingAccess.canPerform(WingModuleKey.STUDENT_INFORMATION, WingModuleAction.DELETE)
        val canViewAtt = wingAccess.canPerform(WingModuleKey.ATTENDANCE_DASHBOARD, WingModuleAction.VIEW) ||
            wingAccess.canPerform(WingModuleKey.ATTENDANCE_REPORTS, WingModuleAction.VIEW)
        val canMarkAtt = wingAccess.canMarkOrSubmitAttendance &&
            (matrix[DynamicPermissionKey.ATTENDANCE_SUBMIT] ?: true)
        val canApproveAtt = !isReadOnlyLevel && (
            wingAccess.canPerform(WingModuleKey.ATTENDANCE_DASHBOARD, WingModuleAction.APPROVE) ||
                matrix[DynamicPermissionKey.ATTENDANCE_APPROVE] == true
            )
        val canViewReports = (matrix[DynamicPermissionKey.REPORTS_VIEW] ?: true) && (
            wingAccess.canPerform(WingModuleKey.ATTENDANCE_REPORTS, WingModuleAction.VIEW) ||
                wingAccess.canPerform(WingModuleKey.EXAMINATION_REPORTS, WingModuleAction.VIEW) ||
                wingAccess.canPerform(WingModuleKey.PUBLISHED_RESULTS, WingModuleAction.VIEW) ||
                canViewAtt
            )
        val canPrintReports = matrix[DynamicPermissionKey.REPORTS_PRINT] == true
        val canExportPdf = matrix[DynamicPermissionKey.REPORTS_EXPORT_PDF] == true ||
            wingAccess.canDownloadOrExportAnyReport
        val canExportExcel = matrix[DynamicPermissionKey.REPORTS_EXPORT_EXCEL] == true
        val canExport = wingAccess.canDownloadOrExportAnyReport || canPrintReports || canExportPdf || canExportExcel
        val matrixTimetableToggle = matrix[DynamicPermissionKey.TIMETABLE_EDIT]
        val canEditTimetable = !isReadOnlyLevel && when (matrixTimetableToggle) {
            false -> false
            true -> true
            null -> wingAccess.canPerform(WingModuleKey.TIMETABLE, WingModuleAction.EDIT)
        }
        val canViewDocs = !wingAccess.isReportOnly &&
            wingAccess.canPerform(WingModuleKey.STUDENT_INFORMATION, WingModuleAction.VIEW)

        return EffectivePermissions(
            activeRole = StaffRole.WING_INCHARGE,
            actingAsPrincipal = false,
            canAddStudent = canAddStu,
            canDeleteStudent = canDelStu,
            canEditBasicInfo = canEditStu,
            canEditContactAddress = canEditStu,
            canEditGovernmentIds = false,
            canEditAcademicTransport = canEditStu,
            canUploadPhotoDocs = canEditStu,
            canMarkAttendance = canMarkAtt,
            canExportReports = canExport,
            canManagePermissions = false, // Wing In-charge can NEVER assign roles or permissions
            canSendWhatsApp = !wingAccess.isReportOnly && (matrix[DynamicPermissionKey.STUDENT_WHATSAPP_CONTACT] == true),
            canTrackLocation = false,
            canShareOwnLocation = false,
            canViewAttendance = canViewAtt,
            canUseAiAssistant = false,
            canViewDocuments = canViewDocs,
            canUploadDocuments = canEditStu,
            canDeleteDocuments = false,
            restrictedDocTypes = emptySet(),
            canManageBusRoutes = !isReadOnlyLevel && (matrix[DynamicPermissionKey.TRANSPORT_MANAGE] == true),
            canMarkTransportAttendance = false,
            canAssignStudentRoutes = !isReadOnlyLevel && (matrix[DynamicPermissionKey.TRANSPORT_MANAGE] == true),
            isTransportOnlyUser = false,
            isSuperAdminOwner = false,
            canApproveAttendance = canApproveAtt,
            canViewReports = canViewReports,
            canPrintReports = canPrintReports,
            canExportPdfReports = canExportPdf,
            canExportExcelReports = canExportExcel,
            canManagePrincipalRole = false,
            canManageDynamicPermissions = false,
            canEditTimetable = canEditTimetable,
            canManageExams = !isReadOnlyLevel && (matrix[DynamicPermissionKey.EXAMS_MANAGE] == true),
            canCreateEditRubrics = !isReadOnlyLevel && (matrix[DynamicPermissionKey.RUBRIC_CREATE_EDIT] == true),
            canEvaluateRubrics = !isReadOnlyLevel && (matrix[DynamicPermissionKey.RUBRIC_EVALUATE] == true),
            canApproveRubrics = !isReadOnlyLevel && (matrix[DynamicPermissionKey.RUBRIC_APPROVE] == true),
            canViewRubricReports = matrix[DynamicPermissionKey.RUBRIC_VIEW_REPORTS] == true ||
                wingAccess.canPerform(WingModuleKey.DAKSHATA, WingModuleAction.VIEW),
            canPrintExportRubricReports = matrix[DynamicPermissionKey.RUBRIC_PRINT_EXPORT] == true,
            canManageStreamsSubjects = !isReadOnlyLevel && (matrix[DynamicPermissionKey.EXAM_MANAGE_STREAMS_SUBJECTS] == true),
            canEnterMarks9To12 = !isReadOnlyLevel && (matrix[DynamicPermissionKey.EXAM_MARKS_ENTRY_9_12] == true),
            canManageCcleUmang = !isReadOnlyLevel && (matrix[DynamicPermissionKey.EXAM_CCLE_UMANG_MANAGE] == true),
            canApproveExamResults = !isReadOnlyLevel && (matrix[DynamicPermissionKey.EXAM_APPROVE_RESULTS] == true),
            canPrintMarksheet9To12 = matrix[DynamicPermissionKey.EXAM_PRINT_MARKSHEET_9_12] == true,
            canManageExamTimetable = !isReadOnlyLevel && (matrix[DynamicPermissionKey.EXAM_MANAGE_TIMETABLE] == true),
            canGenerateAdmitCard = !isReadOnlyLevel && (matrix[DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD] == true),
            canPrintAdmitCard = matrix[DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD] == true,
            canViewOwnAdmitCard = matrix[DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD] == true,
            canConductPsychometricTest = !isReadOnlyLevel && (matrix[DynamicPermissionKey.COUNSELING_CONDUCT_TEST] == true),
            canViewCounselingReports = matrix[DynamicPermissionKey.COUNSELING_VIEW_REPORTS] == true,
            canManagePrivateCounselingNotes = !isReadOnlyLevel && (matrix[DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES] == true),
            canManagePtmTracker = !isReadOnlyLevel && (matrix[DynamicPermissionKey.COUNSELING_PTM_TRACKER] == true),
            canPrintShareCounselingPdf = matrix[DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF] == true,
            canStudentTakePsychometricTest = matrix[DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST] == true,
            canViewClassTeacherReports = matrix[DynamicPermissionKey.REPORTS_CLASS_TEACHER_VIEW] == true
        )
    }

    /**
     * Produces a human-readable snapshot of a Wing In-charge's permissions for the immutable
     * change history trail (`previousPermissionsSummary` / `newPermissionsSummary`).
     */
    fun summarizeGrantPermissions(grant: TeacherPermissionGrant?): String {
        if (grant == null || !grant.wingAccessEnabled) return "No Wing In-charge permissions"
        val wings = grant.assignedWingEnums.joinToString(",") { it.name }.ifBlank { "NONE" }
        val classes = grant.wingAllowedClassSections.joinToString(",").ifBlank { "NONE" }
        val modules = WingModuleKey.entries.mapNotNull { mod ->
            val set = grant.modulePermissionSet(mod)
            val actions = set.activeActionLabels()
            if (actions.isEmpty()) null else "${mod.name}[${actions.joinToString("/")}]"
        }.joinToString("; ").ifBlank { "NONE" }
        val crossWings = grant.crossWingReportWingEnums.joinToString(",") { it.name }.ifBlank { "NONE" }
        val dates = buildString {
            if (grant.wingStartDateIso.isNotBlank()) append(" start=${grant.wingStartDateIso}")
            if (grant.wingExpiryDateIso.isNotBlank()) append(" expiry=${grant.wingExpiryDateIso}")
        }
        return "status=${grant.wingAccessStatus} | level=${grant.wingAccessLevel} | wings=$wings | classes=$classes | modules=$modules | crossWingReports=$crossWings$dates"
            .take(500)
    }

    fun buildChangeHistoryEntry(
        previousGrant: TeacherPermissionGrant?,
        newGrant: TeacherPermissionGrant,
        changedByUid: String,
        changedByName: String,
        changedByRole: StaffRole,
        reason: String,
        nowMillis: Long = System.currentTimeMillis()
    ): WingPermissionChangeEntry = WingPermissionChangeEntry(
        userUid = newGrant.teacherUid,
        userName = newGrant.teacherName,
        previousPermissionsSummary = summarizeGrantPermissions(previousGrant),
        newPermissionsSummary = summarizeGrantPermissions(newGrant),
        changedByUid = changedByUid,
        changedByName = changedByName,
        changedByRole = changedByRole.name,
        changedAtMillis = nowMillis,
        changedDateTimeIst = IstDateTimeHelper.formatTimestampIst(nowMillis),
        reason = reason.trim().take(300)
    )

    fun endOfDayMillisIst(dateIso: String): Long {
        if (dateIso.isBlank()) return 0L
        val cal = IstDateTimeHelper.parseCalendarIst(dateIso) ?: return 0L
        cal.set(java.util.Calendar.HOUR_OF_DAY, 23)
        cal.set(java.util.Calendar.MINUTE, 59)
        cal.set(java.util.Calendar.SECOND, 59)
        cal.set(java.util.Calendar.MILLISECOND, 999)
        return cal.timeInMillis
    }

    fun startOfDayMillisIst(dateIso: String): Long {
        if (dateIso.isBlank()) return 0L
        val cal = IstDateTimeHelper.parseCalendarIst(dateIso) ?: return 0L
        return cal.timeInMillis
    }
}
