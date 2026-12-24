package com.example.util

import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.AppModuleKey
import com.example.data.model.EffectivePermissions
import com.example.data.model.ModuleActionKey
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.TriStateOverride
import com.example.data.model.UserPermissionOverrideDoc

/**
 * Single source of truth for module-level + action-level effective permissions and Academic Data Scope.
 *
 * Precedence:
 * 1. Verified Super Admin (owner account / SUPER_ADMIN) -> ALWAYS true for all modules & ALL_CLASSES_SUBJECTS.
 * 2. Active (non-expired) per-user override in `user_permissions/{userId}` (`ALLOW` / `DENY`).
 * 3. Role Matrix default from `DynamicRbacEngine` (`school_settings/{ownerId}` `rolePermissionsMatrix` + base role).
 *
 * Global Role Matrix defaults remain completely untouched when editing `user_permissions/{userId}`.
 */
object ModulePermissionResolver {

    fun isProtectedSuperAdmin(
        role: StaffRole?,
        email: String? = null,
        uid: String? = null,
        ownerId: String? = null
    ): Boolean {
        if (role == StaffRole.SUPER_ADMIN) return true
        if (DynamicRbacEngine.isVerifiedOwnerEmail(email)) return true
        // ownerId itself is only treated as Super Admin when email matches or role is SUPER_ADMIN
        return !uid.isNullOrBlank() && !ownerId.isNullOrBlank() &&
            uid.trim() == ownerId.trim() && DynamicRbacEngine.isVerifiedOwnerEmail(email)
    }

    /**
     * Checks whether an actor (Admin, Principal, Super Admin, or delegated user_permissions manager)
     * is allowed to edit overrides for a target user.
     */
    fun canEditTargetUserPermissions(
        actorRole: StaffRole,
        actorEmail: String?,
        actorPermissions: EffectivePermissions?,
        targetRole: StaffRole,
        targetEmail: String?
    ): Boolean {
        val actorIsSuperAdmin = DynamicRbacEngine.isVerifiedSuperAdmin(actorRole, actorEmail)
        val targetIsSuperAdmin = isProtectedSuperAdmin(targetRole, targetEmail)
        // Super Admin account can NEVER be restricted, downgraded, or edited by anyone else (even another Admin/Principal)
        if (targetIsSuperAdmin) return false

        val actorHasManageRight = actorIsSuperAdmin ||
            actorRole == StaffRole.ADMIN ||
            actorRole == StaffRole.PRINCIPAL ||
            (actorPermissions?.canManagePermissions == true) ||
            (actorPermissions?.canManageDynamicPermissions == true) ||
            (actorPermissions?.actingAsPrincipal == true && actorRole != StaffRole.VICE_PRINCIPAL)
        return actorHasManageRight
    }

    /**
     * Default boolean for a (module, action) derived directly from the existing 6-role RBAC Role Matrix
     * and legacy `SchoolSettings` flags so there is ZERO regression for existing roles.
     */
    fun resolveRoleDefaultAction(
        module: AppModuleKey,
        action: ModuleActionKey,
        role: StaffRole,
        settings: SchoolSettings,
        staffProfile: StaffProfile? = null,
        userUid: String = "",
        userEmail: String = ""
    ): Boolean {
        if (isProtectedSuperAdmin(role, userEmail)) return true
        val dyn = DynamicRbacEngine.resolveEffectivePermissions(
            settings = settings,
            role = role,
            userUid = userUid,
            userEmail = userEmail,
            isClassTeacher = (role == StaffRole.CLASS_TEACHER) ||
                (staffProfile?.classTeacherClass?.isNotBlank() == true) ||
                (staffProfile?.roleEnum == StaffRole.CLASS_TEACHER)
        )
        val isAdminRole = role in setOf(StaffRole.SUPER_ADMIN, StaffRole.ADMIN, StaffRole.PRINCIPAL, StaffRole.VICE_PRINCIPAL)
        val isExecutiveAdmin = role in setOf(StaffRole.SUPER_ADMIN, StaffRole.ADMIN, StaffRole.PRINCIPAL)
        val isTeachingRole = role in setOf(StaffRole.TEACHER, StaffRole.CLASS_TEACHER, StaffRole.WING_INCHARGE)
        val isFamily = role.isStudentOrParent
        val isCrew = role.isTransportCrew

        val examsManage = dyn[DynamicPermissionKey.EXAMS_MANAGE] == true
        val marks912 = dyn[DynamicPermissionKey.EXAM_MARKS_ENTRY_9_12] == true
        val rubricCreate = dyn[DynamicPermissionKey.RUBRIC_CREATE_EDIT] == true
        val rubricEval = dyn[DynamicPermissionKey.RUBRIC_EVALUATE] == true
        val rubricApprove = dyn[DynamicPermissionKey.RUBRIC_APPROVE] == true
        val rubricView = dyn[DynamicPermissionKey.RUBRIC_VIEW_REPORTS] == true
        val rubricExport = dyn[DynamicPermissionKey.RUBRIC_PRINT_EXPORT] == true
        val reportsView = dyn[DynamicPermissionKey.REPORTS_VIEW] == true
        val reportsAnyExport = (dyn[DynamicPermissionKey.REPORTS_PRINT] == true) ||
            (dyn[DynamicPermissionKey.REPORTS_EXPORT_PDF] == true) ||
            (dyn[DynamicPermissionKey.REPORTS_EXPORT_EXCEL] == true)
        val approveResults = dyn[DynamicPermissionKey.EXAM_APPROVE_RESULTS] == true
        val manageTimetable = dyn[DynamicPermissionKey.EXAM_MANAGE_TIMETABLE] == true
        val printMarksheet912 = dyn[DynamicPermissionKey.EXAM_PRINT_MARKSHEET_9_12] == true
        val manageStreams = dyn[DynamicPermissionKey.EXAM_MANAGE_STREAMS_SUBJECTS] == true

        return when (module) {
            AppModuleKey.PRATIBHA_PARV -> when (action) {
                ModuleActionKey.VIEW -> isAdminRole || isTeachingRole || role == StaffRole.REPORT_VIEWER || role == StaffRole.COMPUTER_OPERATOR
                ModuleActionKey.CREATE, ModuleActionKey.EDIT -> isAdminRole || isTeachingRole || examsManage
                ModuleActionKey.DELETE -> isAdminRole
                ModuleActionKey.EXPORT -> isAdminRole || reportsAnyExport || rubricExport
                ModuleActionKey.MANAGE -> isAdminRole || approveResults
            }

            AppModuleKey.MP_BOARD_9_12 -> when (action) {
                ModuleActionKey.VIEW -> isAdminRole || isTeachingRole || role == StaffRole.COMPUTER_OPERATOR || role == StaffRole.REPORT_VIEWER || isFamily
                ModuleActionKey.CREATE, ModuleActionKey.EDIT -> isAdminRole || marks912 || isTeachingRole
                ModuleActionKey.DELETE -> isAdminRole
                ModuleActionKey.EXPORT -> isAdminRole || (printMarksheet912 && reportsAnyExport)
                ModuleActionKey.MANAGE -> isAdminRole || manageStreams || manageTimetable || approveResults
            }

            AppModuleKey.PRE_BOARD -> when (action) {
                ModuleActionKey.VIEW -> isAdminRole || isTeachingRole || role == StaffRole.COMPUTER_OPERATOR || role == StaffRole.REPORT_VIEWER
                ModuleActionKey.CREATE, ModuleActionKey.EDIT -> isAdminRole || marks912 || isTeachingRole
                ModuleActionKey.DELETE -> isAdminRole
                ModuleActionKey.EXPORT -> isAdminRole || reportsAnyExport
                ModuleActionKey.MANAGE -> isAdminRole || manageTimetable || approveResults
            }

            AppModuleKey.TERM_EXAMS -> when (action) {
                ModuleActionKey.VIEW -> isAdminRole || isTeachingRole || role == StaffRole.COMPUTER_OPERATOR || role == StaffRole.REPORT_VIEWER || isFamily
                ModuleActionKey.CREATE, ModuleActionKey.EDIT -> isAdminRole || marks912 || isTeachingRole || examsManage
                ModuleActionKey.DELETE -> isAdminRole
                ModuleActionKey.EXPORT -> isAdminRole || reportsAnyExport
                ModuleActionKey.MANAGE -> isAdminRole || manageTimetable || approveResults
            }

            AppModuleKey.INTERNAL_PRACTICAL_MARKS -> when (action) {
                ModuleActionKey.VIEW -> isAdminRole || isTeachingRole || role == StaffRole.COMPUTER_OPERATOR
                ModuleActionKey.CREATE, ModuleActionKey.EDIT -> isAdminRole || marks912 || isTeachingRole
                ModuleActionKey.DELETE -> isAdminRole
                ModuleActionKey.EXPORT -> isAdminRole || reportsAnyExport
                ModuleActionKey.MANAGE -> isAdminRole || approveResults
            }

            AppModuleKey.DAKSHATA -> when (action) {
                ModuleActionKey.VIEW -> isAdminRole || isTeachingRole || role == StaffRole.REPORT_VIEWER
                ModuleActionKey.CREATE, ModuleActionKey.EDIT -> isAdminRole || isTeachingRole || examsManage
                ModuleActionKey.DELETE -> isAdminRole
                ModuleActionKey.EXPORT -> isAdminRole || reportsAnyExport
                ModuleActionKey.MANAGE -> isAdminRole || approveResults
            }

            AppModuleKey.COMPETENCY -> when (action) {
                ModuleActionKey.VIEW -> isAdminRole || isTeachingRole || role == StaffRole.REPORT_VIEWER
                ModuleActionKey.CREATE, ModuleActionKey.EDIT -> isAdminRole || isTeachingRole
                ModuleActionKey.DELETE -> isAdminRole
                ModuleActionKey.EXPORT -> isAdminRole || reportsAnyExport
                ModuleActionKey.MANAGE -> isAdminRole || approveResults
            }

            AppModuleKey.FLN -> when (action) {
                ModuleActionKey.VIEW -> isAdminRole || isTeachingRole || role == StaffRole.REPORT_VIEWER
                ModuleActionKey.CREATE, ModuleActionKey.EDIT -> isAdminRole || isTeachingRole
                ModuleActionKey.DELETE -> isAdminRole
                ModuleActionKey.EXPORT -> isAdminRole || reportsAnyExport
                ModuleActionKey.MANAGE -> isAdminRole || approveResults
            }

            AppModuleKey.RUBRICS -> when (action) {
                ModuleActionKey.VIEW -> isAdminRole || isTeachingRole || rubricView || rubricEval
                ModuleActionKey.CREATE, ModuleActionKey.EDIT -> isAdminRole || rubricCreate || rubricEval
                ModuleActionKey.DELETE -> isAdminRole
                ModuleActionKey.EXPORT -> isAdminRole || (rubricExport && reportsAnyExport)
                ModuleActionKey.MANAGE -> isAdminRole || rubricApprove
            }

            AppModuleKey.ATTENDANCE -> when (action) {
                ModuleActionKey.VIEW -> !isCrew
                ModuleActionKey.CREATE, ModuleActionKey.EDIT -> isAdminRole ||
                    (dyn[DynamicPermissionKey.ATTENDANCE_SUBMIT] == true && settings.teacherCanMarkAttendance)
                ModuleActionKey.DELETE -> isExecutiveAdmin
                ModuleActionKey.EXPORT -> isAdminRole || reportsAnyExport
                ModuleActionKey.MANAGE -> isAdminRole || (dyn[DynamicPermissionKey.ATTENDANCE_APPROVE] == true)
            }

            AppModuleKey.TIMETABLE -> when (action) {
                ModuleActionKey.VIEW -> true
                ModuleActionKey.CREATE, ModuleActionKey.EDIT, ModuleActionKey.MANAGE ->
                    isAdminRole || (dyn[DynamicPermissionKey.TIMETABLE_EDIT] == true)
                ModuleActionKey.DELETE -> isAdminRole
                ModuleActionKey.EXPORT -> isAdminRole || reportsAnyExport || isTeachingRole
            }

            AppModuleKey.COUNSELING -> when (action) {
                ModuleActionKey.VIEW -> isAdminRole || role == StaffRole.COUNSELOR ||
                    (dyn[DynamicPermissionKey.COUNSELING_VIEW_REPORTS] == true) || isTeachingRole
                ModuleActionKey.CREATE, ModuleActionKey.EDIT -> isAdminRole || role == StaffRole.COUNSELOR ||
                    (dyn[DynamicPermissionKey.COUNSELING_CONDUCT_TEST] == true) ||
                    (dyn[DynamicPermissionKey.COUNSELING_PTM_TRACKER] == true)
                ModuleActionKey.DELETE -> isExecutiveAdmin
                ModuleActionKey.EXPORT -> isAdminRole || (dyn[DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF] == true)
                ModuleActionKey.MANAGE -> isAdminRole || (dyn[DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES] == true)
            }

            AppModuleKey.TRANSPORT_GPS -> when (action) {
                ModuleActionKey.VIEW -> !isFamily
                ModuleActionKey.CREATE, ModuleActionKey.EDIT -> isAdminRole || isCrew ||
                    (dyn[DynamicPermissionKey.TRANSPORT_MANAGE] == true)
                ModuleActionKey.DELETE -> isAdminRole
                ModuleActionKey.EXPORT -> isAdminRole || reportsAnyExport
                ModuleActionKey.MANAGE -> isAdminRole || (dyn[DynamicPermissionKey.TRANSPORT_MANAGE] == true)
            }

            AppModuleKey.STUDENTS -> when (action) {
                ModuleActionKey.VIEW -> !isFamily
                ModuleActionKey.CREATE -> isAdminRole || settings.teacherCanAddStudent || (dyn[DynamicPermissionKey.STUDENTS_MANAGE] == true)
                ModuleActionKey.EDIT -> isAdminRole ||
                    settings.teacherCanEditBasicInfo || settings.teacherCanEditContactAddress ||
                    settings.teacherCanEditGovernmentIds || settings.teacherCanEditAcademicTransport ||
                    (dyn[DynamicPermissionKey.STUDENTS_MANAGE] == true)
                ModuleActionKey.DELETE -> isAdminRole || settings.teacherCanDeleteStudent
                ModuleActionKey.EXPORT -> isAdminRole || reportsAnyExport
                ModuleActionKey.MANAGE -> isAdminRole || (dyn[DynamicPermissionKey.STUDENTS_MANAGE] == true)
            }

            AppModuleKey.STAFF -> when (action) {
                ModuleActionKey.VIEW -> !isFamily
                ModuleActionKey.CREATE, ModuleActionKey.EDIT, ModuleActionKey.DELETE, ModuleActionKey.MANAGE -> isExecutiveAdmin
                ModuleActionKey.EXPORT -> isAdminRole
            }

            AppModuleKey.REPORTS_EXPORT -> when (action) {
                ModuleActionKey.VIEW -> reportsView || isAdminRole
                ModuleActionKey.CREATE, ModuleActionKey.EDIT -> isAdminRole
                ModuleActionKey.DELETE -> isExecutiveAdmin
                ModuleActionKey.EXPORT -> isAdminRole || reportsAnyExport
                ModuleActionKey.MANAGE -> isAdminRole
            }

            AppModuleKey.NOTICES -> when (action) {
                ModuleActionKey.VIEW -> true
                ModuleActionKey.CREATE, ModuleActionKey.EDIT, ModuleActionKey.MANAGE -> isAdminRole || isTeachingRole
                ModuleActionKey.DELETE -> isAdminRole
                ModuleActionKey.EXPORT -> isAdminRole || reportsAnyExport
            }

            AppModuleKey.STUDENT_WHATSAPP -> when (action) {
                ModuleActionKey.VIEW, ModuleActionKey.CREATE, ModuleActionKey.EDIT -> {
                    val dynWhatsApp = dyn[DynamicPermissionKey.STUDENT_WHATSAPP_CONTACT] == true
                    when {
                        isFamily || isCrew -> false
                        role in setOf(StaffRole.TEACHER, StaffRole.CLASS_TEACHER) ->
                            dynWhatsApp && settings.teacherCanSendWhatsApp
                        else -> dynWhatsApp
                    }
                }
                ModuleActionKey.MANAGE -> isAdminRole
                ModuleActionKey.DELETE, ModuleActionKey.EXPORT -> isExecutiveAdmin
            }

            AppModuleKey.USER_PERMISSIONS -> when (action) {
                ModuleActionKey.VIEW, ModuleActionKey.CREATE, ModuleActionKey.EDIT, ModuleActionKey.MANAGE ->
                    isExecutiveAdmin || (dyn[DynamicPermissionKey.USERS_MANAGE] == true)
                ModuleActionKey.DELETE -> role == StaffRole.SUPER_ADMIN || isExecutiveAdmin
                ModuleActionKey.EXPORT -> isExecutiveAdmin
            }
        }
    }

    /**
     * Resolves a single `(module, action)` permission combining Role Default + non-expired `UserPermissionOverrideDoc`.
     */
    fun resolveAction(
        module: AppModuleKey,
        action: ModuleActionKey,
        role: StaffRole,
        settings: SchoolSettings,
        overrideDoc: UserPermissionOverrideDoc?,
        staffProfile: StaffProfile? = null,
        userUid: String = "",
        userEmail: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (isProtectedSuperAdmin(role, userEmail)) return true

        val activeOverride = overrideDoc?.takeUnless { it.isExpiredAt(nowMillis) }
        val explicit = activeOverride?.actionOverride(module, action) ?: TriStateOverride.INHERIT
        return when (explicit) {
            TriStateOverride.ALLOW -> true
            TriStateOverride.DENY -> false
            TriStateOverride.INHERIT -> resolveRoleDefaultAction(
                module = module,
                action = action,
                role = role,
                settings = settings,
                staffProfile = staffProfile,
                userUid = userUid,
                userEmail = userEmail
            )
        }
    }

    /**
     * Resolves full module matrix for a user: `AppModuleKey -> (ModuleActionKey -> Boolean)`.
     */
    fun resolveAllModules(
        role: StaffRole,
        settings: SchoolSettings,
        overrideDoc: UserPermissionOverrideDoc?,
        staffProfile: StaffProfile? = null,
        userUid: String = "",
        userEmail: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): Map<AppModuleKey, Map<ModuleActionKey, Boolean>> {
        return AppModuleKey.entries.associateWith { mod ->
            ModuleActionKey.entries.associateWith { act ->
                resolveAction(
                    module = mod,
                    action = act,
                    role = role,
                    settings = settings,
                    overrideDoc = overrideDoc,
                    staffProfile = staffProfile,
                    userUid = userUid,
                    userEmail = userEmail,
                    nowMillis = nowMillis
                )
            }
        }
    }

    /**
     * Resolves effective Academic Data Scope (`ASSIGNED_ONLY` vs `ALL_CLASSES_SUBJECTS`).
     * Role defaults:
     * - Super Admin / Admin / Principal / Vice Principal -> ALL_CLASSES_SUBJECTS
     * - Others -> ASSIGNED_ONLY unless non-expired `UserPermissionOverrideDoc` sets `ALL_CLASSES_SUBJECTS`
     */
    fun resolveAcademicDataScope(
        role: StaffRole,
        overrideDoc: UserPermissionOverrideDoc?,
        userEmail: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): AcademicDataScopeOverride {
        if (isProtectedSuperAdmin(role, userEmail)) {
            return AcademicDataScopeOverride.ALL_CLASSES_SUBJECTS
        }
        val activeOverride = overrideDoc?.takeUnless { it.isExpiredAt(nowMillis) }
        val explicitScope = activeOverride?.dataScopeEnum ?: AcademicDataScopeOverride.INHERIT
        return when (explicitScope) {
            AcademicDataScopeOverride.ALL_CLASSES_SUBJECTS -> AcademicDataScopeOverride.ALL_CLASSES_SUBJECTS
            AcademicDataScopeOverride.ASSIGNED_ONLY -> AcademicDataScopeOverride.ASSIGNED_ONLY
            AcademicDataScopeOverride.INHERIT -> {
                if (role in setOf(StaffRole.SUPER_ADMIN, StaffRole.ADMIN, StaffRole.PRINCIPAL, StaffRole.VICE_PRINCIPAL)) {
                    AcademicDataScopeOverride.ALL_CLASSES_SUBJECTS
                } else {
                    AcademicDataScopeOverride.ASSIGNED_ONLY
                }
            }
        }
    }

    /**
     * Bridges active per-user overrides (`user_permissions/{uid}`) seamlessly into existing [EffectivePermissions]
     * so every UI button, route guard, export guard, and ViewModel method stays 100% consistent.
     */
    fun applyUserOverridesToEffectivePermissions(
        base: EffectivePermissions,
        role: StaffRole,
        settings: SchoolSettings,
        overrideDoc: UserPermissionOverrideDoc?,
        staffProfile: StaffProfile? = null,
        userUid: String = "",
        userEmail: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): EffectivePermissions {
        if (isProtectedSuperAdmin(role, userEmail) || base.isSuperAdminOwner) {
            return base
        }
        val activeDoc = overrideDoc?.takeUnless { it.isExpiredAt(nowMillis) } ?: return base

        fun overrideOrBase(module: AppModuleKey, action: ModuleActionKey, currentVal: Boolean): Boolean {
            return when (activeDoc.actionOverride(module, action)) {
                TriStateOverride.ALLOW -> true
                TriStateOverride.DENY -> false
                TriStateOverride.INHERIT -> currentVal
            }
        }

        val anyExamCreateEdit = listOf(
            AppModuleKey.PRATIBHA_PARV,
            AppModuleKey.MP_BOARD_9_12,
            AppModuleKey.PRE_BOARD,
            AppModuleKey.TERM_EXAMS,
            AppModuleKey.INTERNAL_PRACTICAL_MARKS,
            AppModuleKey.DAKSHATA,
            AppModuleKey.COMPETENCY,
            AppModuleKey.FLN
        ).any { m ->
            activeDoc.actionOverride(m, ModuleActionKey.EDIT) == TriStateOverride.ALLOW ||
                activeDoc.actionOverride(m, ModuleActionKey.CREATE) == TriStateOverride.ALLOW ||
                activeDoc.actionOverride(m, ModuleActionKey.MANAGE) == TriStateOverride.ALLOW
        }

        val anyExamManage = listOf(
            AppModuleKey.PRATIBHA_PARV,
            AppModuleKey.MP_BOARD_9_12,
            AppModuleKey.PRE_BOARD,
            AppModuleKey.TERM_EXAMS,
            AppModuleKey.DAKSHATA
        ).any { m -> activeDoc.actionOverride(m, ModuleActionKey.MANAGE) == TriStateOverride.ALLOW }

        val mpBoardEdit = overrideOrBase(AppModuleKey.MP_BOARD_9_12, ModuleActionKey.EDIT, base.canEnterMarks9To12)
        val preBoardEdit = activeDoc.actionOverride(AppModuleKey.PRE_BOARD, ModuleActionKey.EDIT) == TriStateOverride.ALLOW
        val internalEdit = activeDoc.actionOverride(AppModuleKey.INTERNAL_PRACTICAL_MARKS, ModuleActionKey.EDIT) == TriStateOverride.ALLOW
        val termEdit = activeDoc.actionOverride(AppModuleKey.TERM_EXAMS, ModuleActionKey.EDIT) == TriStateOverride.ALLOW

        val rubricEdit = overrideOrBase(AppModuleKey.RUBRICS, ModuleActionKey.EDIT, base.canEvaluateRubrics)
        val rubricCreate = overrideOrBase(AppModuleKey.RUBRICS, ModuleActionKey.CREATE, base.canCreateEditRubrics)
        val rubricManage = overrideOrBase(AppModuleKey.RUBRICS, ModuleActionKey.MANAGE, base.canApproveRubrics)
        val rubricView = overrideOrBase(AppModuleKey.RUBRICS, ModuleActionKey.VIEW, base.canViewRubricReports)
        val rubricExport = overrideOrBase(AppModuleKey.RUBRICS, ModuleActionKey.EXPORT, base.canPrintExportRubricReports)

        val reportsView = overrideOrBase(AppModuleKey.REPORTS_EXPORT, ModuleActionKey.VIEW, base.canViewReports)
        val reportsExport = overrideOrBase(AppModuleKey.REPORTS_EXPORT, ModuleActionKey.EXPORT, base.canExportReports)
        val printReports = when (activeDoc.actionOverride(AppModuleKey.REPORTS_EXPORT, ModuleActionKey.EXPORT)) {
            TriStateOverride.ALLOW -> true
            TriStateOverride.DENY -> false
            TriStateOverride.INHERIT -> base.canPrintReports
        }
        val exportPdf = when (activeDoc.actionOverride(AppModuleKey.REPORTS_EXPORT, ModuleActionKey.EXPORT)) {
            TriStateOverride.ALLOW -> true
            TriStateOverride.DENY -> false
            TriStateOverride.INHERIT -> base.canExportPdfReports
        }
        val exportExcel = when (activeDoc.actionOverride(AppModuleKey.REPORTS_EXPORT, ModuleActionKey.EXPORT)) {
            TriStateOverride.ALLOW -> true
            TriStateOverride.DENY -> false
            TriStateOverride.INHERIT -> base.canExportExcelReports
        }

        val mpBoardExport = when (activeDoc.actionOverride(AppModuleKey.MP_BOARD_9_12, ModuleActionKey.EXPORT)) {
            TriStateOverride.ALLOW -> true
            TriStateOverride.DENY -> false
            TriStateOverride.INHERIT -> base.canPrintMarksheet9To12
        }

        val attendanceView = overrideOrBase(AppModuleKey.ATTENDANCE, ModuleActionKey.VIEW, base.canViewAttendance)
        val attendanceMark = when (activeDoc.actionOverride(AppModuleKey.ATTENDANCE, ModuleActionKey.EDIT)) {
            TriStateOverride.ALLOW -> true
            TriStateOverride.DENY -> false
            TriStateOverride.INHERIT -> when (activeDoc.actionOverride(AppModuleKey.ATTENDANCE, ModuleActionKey.CREATE)) {
                TriStateOverride.ALLOW -> true
                TriStateOverride.DENY -> false
                TriStateOverride.INHERIT -> base.canMarkAttendance
            }
        }
        val attendanceApprove = overrideOrBase(AppModuleKey.ATTENDANCE, ModuleActionKey.MANAGE, base.canApproveAttendance)

        val timetableEdit = overrideOrBase(AppModuleKey.TIMETABLE, ModuleActionKey.EDIT, base.canEditTimetable)
        val studentCreate = overrideOrBase(AppModuleKey.STUDENTS, ModuleActionKey.CREATE, base.canAddStudent)
        val studentDelete = overrideOrBase(AppModuleKey.STUDENTS, ModuleActionKey.DELETE, base.canDeleteStudent)
        val studentEdit = activeDoc.actionOverride(AppModuleKey.STUDENTS, ModuleActionKey.EDIT)
        val transportManage = overrideOrBase(AppModuleKey.TRANSPORT_GPS, ModuleActionKey.MANAGE, base.canManageBusRoutes)

        val counselingConduct = overrideOrBase(AppModuleKey.COUNSELING, ModuleActionKey.EDIT, base.canConductPsychometricTest)
        val counselingView = overrideOrBase(AppModuleKey.COUNSELING, ModuleActionKey.VIEW, base.canViewCounselingReports)
        val counselingManage = overrideOrBase(AppModuleKey.COUNSELING, ModuleActionKey.MANAGE, base.canManagePrivateCounselingNotes)
        val counselingPdf = overrideOrBase(AppModuleKey.COUNSELING, ModuleActionKey.EXPORT, base.canPrintShareCounselingPdf)

        val studentWhatsAppPerm = when (activeDoc.actionOverride(AppModuleKey.STUDENT_WHATSAPP, ModuleActionKey.VIEW)) {
            TriStateOverride.ALLOW -> true
            TriStateOverride.DENY -> false
            TriStateOverride.INHERIT -> when (activeDoc.actionOverride(AppModuleKey.STUDENT_WHATSAPP, ModuleActionKey.EDIT)) {
                TriStateOverride.ALLOW -> true
                TriStateOverride.DENY -> false
                TriStateOverride.INHERIT -> base.canSendWhatsApp
            }
        }

        val userPermsManage = overrideOrBase(AppModuleKey.USER_PERMISSIONS, ModuleActionKey.MANAGE, base.canManagePermissions)

        return base.copy(
            canAddStudent = studentCreate,
            canDeleteStudent = studentDelete,
            canEditBasicInfo = when (studentEdit) {
                TriStateOverride.ALLOW -> true
                TriStateOverride.DENY -> false
                TriStateOverride.INHERIT -> base.canEditBasicInfo
            },
            canEditContactAddress = when (studentEdit) {
                TriStateOverride.ALLOW -> true
                TriStateOverride.DENY -> false
                TriStateOverride.INHERIT -> base.canEditContactAddress
            },
            canEditGovernmentIds = when (studentEdit) {
                TriStateOverride.ALLOW -> true
                TriStateOverride.DENY -> false
                TriStateOverride.INHERIT -> base.canEditGovernmentIds
            },
            canEditAcademicTransport = when (studentEdit) {
                TriStateOverride.ALLOW -> true
                TriStateOverride.DENY -> false
                TriStateOverride.INHERIT -> base.canEditAcademicTransport
            },
            canViewAttendance = attendanceView,
            canMarkAttendance = attendanceMark,
            canApproveAttendance = attendanceApprove,
            canEditTimetable = timetableEdit,
            canManageExams = base.canManageExams || anyExamManage,
            canManageExamTimetable = overrideOrBase(AppModuleKey.TERM_EXAMS, ModuleActionKey.MANAGE, base.canManageExamTimetable),
            canManageStreamsSubjects = overrideOrBase(AppModuleKey.MP_BOARD_9_12, ModuleActionKey.MANAGE, base.canManageStreamsSubjects),
            canEnterMarks9To12 = mpBoardEdit || preBoardEdit || internalEdit || termEdit || anyExamCreateEdit,
            canApproveExamResults = anyExamManage || base.canApproveExamResults,
            canPrintMarksheet9To12 = mpBoardExport,
            canCreateEditRubrics = rubricCreate,
            canEvaluateRubrics = rubricEdit,
            canApproveRubrics = rubricManage,
            canViewRubricReports = rubricView,
            canPrintExportRubricReports = rubricExport,
            canViewReports = reportsView,
            canExportReports = reportsExport,
            canPrintReports = printReports,
            canExportPdfReports = exportPdf,
            canExportExcelReports = exportExcel,
            canManageBusRoutes = transportManage,
            canManagePermissions = userPermsManage,
            canConductPsychometricTest = counselingConduct,
            canViewCounselingReports = counselingView,
            canManagePrivateCounselingNotes = counselingManage,
            canPrintShareCounselingPdf = counselingPdf,
            canSendWhatsApp = studentWhatsAppPerm
        )
    }
}
