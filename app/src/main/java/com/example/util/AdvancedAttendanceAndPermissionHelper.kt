package com.example.util

import com.example.data.model.AttendanceDelegation
import com.example.data.model.AttendanceLockStatus
import com.example.data.model.AttendanceModificationAudit
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.ClassPermissionFlags
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.ClassTeacherBusConfirmation
import com.example.data.model.NotificationDeliveryChannel
import com.example.data.model.NotificationDeliveryLog
import com.example.data.model.NotificationDeliveryStatus
import com.example.data.model.NotificationTemplateConfig
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentDailyTimelineEvent
import com.example.data.model.StudentTimelineEventType
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableEntry
import com.example.data.model.TransportAttendanceRecord
import java.util.Locale

/**
 * Resolved capabilities for a teacher on a specific Class + Section on a specific date.
 * Strictly separates:
 *  - Class Teacher assignment (can mark & lock daily attendance for own class-section)
 *  - Subject Teacher assignment (VIEW-ONLY by default across all assigned classes/sections)
 *  - Active Substitute Delegation (temporary attendance marking when Class Teacher is absent)
 *  - Explicit Admin/Principal Class-Specific Permission Override (`TeacherPermissionGrant`)
 */
data class ResolvedClassCapabilities(
    val className: String,
    val section: String,
    val isClassTeacherForThisClass: Boolean,
    val isDelegatedSubstituteForThisClass: Boolean,
    val isSubjectTeacherForThisClass: Boolean,
    val isViewOnlySubjectAccess: Boolean,
    val canViewStudents: Boolean,
    val canViewAttendance: Boolean,
    val canMarkAttendance: Boolean,
    val canEditAttendanceBeforeLock: Boolean,
    val canModifyLockedAttendance: Boolean,
    val canEditStudentProfile: Boolean,
    val canUpdateStudentMobile: Boolean,
    val canUpdateStudentAddress: Boolean,
    val canUpdateStudentInfo: Boolean,
    val canViewReports: Boolean,
    val canExportReports: Boolean,
    val canManageAssignedClasses: Boolean,
    val isPeriodAssignedForThisClass: Boolean = false
) {
    val canEditAnyStudentField: Boolean
        get() = canEditStudentProfile || canUpdateStudentMobile || canUpdateStudentAddress || canUpdateStudentInfo
}

/**
 * Aggregated Principal / Admin Bus & Class Attendance Control summary for a date.
 */
data class PrincipalBusControlMetrics(
    val dateIso: String,
    val totalBusStudents: Int,
    val arrivalRecordsCount: Int,
    val departureRecordsCount: Int,
    val arrivalLockedCount: Int,
    val departureLockedCount: Int,
    val arrivalBoardedCount: Int,
    val arrivalAbsentCount: Int,
    val arrivalLateCount: Int,
    val departureBoardedCount: Int,
    val departureAbsentCount: Int,
    val parentPickupCount: Int,
    val leftIndependentlyCount: Int,
    val pendingBusesArrival: Int,
    val pendingBusesDeparture: Int,
    val totalDeliveryLogs: Int,
    val pendingDeliveries: Int,
    val sentDeliveries: Int,
    val failedDeliveries: Int
)

/**
 * Pure, testable domain helper for:
 *  1) Distinguishing Class Teacher vs Subject Teacher View-Only access & class-specific Admin grants.
 *  2) Enforcing Attendance Lock rules (`DRAFT` -> `LOCKED`, Principal/Admin-only unlock/edit).
 *  3) Building Student Daily Attendance Timelines without overwriting separate events.
 *  4) Rendering bilingual Hindi/English SMS & WhatsApp templates + deterministic idempotency keys.
 *  5) Computing Principal Attendance Control dashboard metrics & bus-scoped student lists.
 */
object AdvancedAttendanceAndPermissionHelper {

    fun matchesTimetableEntry(
        entry: TimetableEntry,
        identity: TeacherIdentitySnapshot,
        teacherDisplayName: String = ""
    ): Boolean {
        if (identity.matches(entry.teacherUserId, entry.teacherAuthUid, "")) return true
        val normalizedTargetName = entry.teacherName.trim()
        val normalizedSelfName = teacherDisplayName.trim()
        if (normalizedTargetName.length >= 3 && normalizedSelfName.length >= 3) {
            if (normalizedTargetName.equals(normalizedSelfName, ignoreCase = true)) return true
            // Handle displayName formatted as "Name (CODE)"
            val baseSelfName = normalizedSelfName.substringBefore("(").trim()
            if (baseSelfName.length >= 3 && normalizedTargetName.equals(baseSelfName, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    fun resolveClassCapabilities(
        role: StaffRole,
        identity: TeacherIdentitySnapshot,
        className: String,
        section: String,
        dateIso: String,
        classTeacherAssignments: List<ClassTeacherAssignment>,
        delegations: List<AttendanceDelegation>,
        subjectMappings: List<TeacherSubjectMapping>,
        permissionGrant: TeacherPermissionGrant?,
        timetableEntries: List<TimetableEntry> = emptyList(),
        teacherDisplayName: String = ""
    ): ResolvedClassCapabilities {
        val normClass = className.trim()
        val normSec = section.trim().ifBlank { "A" }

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
                canManageAssignedClasses = true
            )
        }

        if (role.isTransportCrew || role.isStudentOrParent || role == StaffRole.REPORT_VIEWER) {
            return ResolvedClassCapabilities(
                className = normClass,
                section = normSec,
                isClassTeacherForThisClass = false,
                isDelegatedSubstituteForThisClass = false,
                isSubjectTeacherForThisClass = false,
                isViewOnlySubjectAccess = true,
                canViewStudents = role == StaffRole.REPORT_VIEWER,
                canViewAttendance = role == StaffRole.REPORT_VIEWER || role.isStudentOrParent,
                canMarkAttendance = false,
                canEditAttendanceBeforeLock = false,
                canModifyLockedAttendance = false,
                canEditStudentProfile = false,
                canUpdateStudentMobile = false,
                canUpdateStudentAddress = false,
                canUpdateStudentInfo = false,
                canViewReports = role == StaffRole.REPORT_VIEWER,
                canExportReports = role == StaffRole.REPORT_VIEWER,
                canManageAssignedClasses = false
            )
        }

        val targetKey = ClassSectionKey(normClass, normSec)

        // 1. Check explicit Class Teacher assignment (from class_teacher_assignments OR permissionGrant)
        val isExplicitClassTeacher = classTeacherAssignments.any {
            it.active &&
                ClassSectionKey(it.className, it.section) == targetKey &&
                identity.matches(it.teacherUserId, it.teacherAuthUid, it.teacherEmail)
        } || (permissionGrant != null && permissionGrant.isClassTeacher &&
            permissionGrant.classTeacherClass.isNotBlank() &&
            ClassSectionKey(permissionGrant.classTeacherClass, permissionGrant.classTeacherSection) == targetKey) ||
            (permissionGrant?.additionalClassTeacherSections?.any { raw ->
                val parts = raw.split("-", "_")
                parts.size >= 2 && ClassSectionKey(parts[0], parts[1]) == targetKey
            } == true)

        // Backward-compatible legacy Class Teacher fallback ONLY if no explicit grant says isClassTeacher=false
        // and no OTHER teacher is explicitly assigned to that class-section
        val isLegacyFallbackClassTeacher = if (!isExplicitClassTeacher &&
            (permissionGrant == null || permissionGrant.isClassTeacher) &&
            identity.fallbackAssignedClass.isNotBlank()
        ) {
            val fallbackKey = ClassSectionKey(identity.fallbackAssignedClass, identity.fallbackAssignedSection)
            val otherAssigned = classTeacherAssignments.any {
                it.active &&
                    ClassSectionKey(it.className, it.section) == targetKey &&
                    !identity.matches(it.teacherUserId, it.teacherAuthUid, it.teacherEmail)
            }
            fallbackKey == targetKey && !otherAssigned
        } else {
            false
        }

        val isClassTeacherForThisClass = isExplicitClassTeacher || isLegacyFallbackClassTeacher

        // 2. Check active substitute delegation for this class on dateIso
        val isDelegated = delegations.any { del ->
            del.isActiveOnDate(dateIso) &&
                ClassSectionKey(del.className, del.section) == targetKey &&
                identity.matches(del.substituteTeacherUserId, del.substituteTeacherAuthUid, del.substituteTeacherEmail)
        }

        // 3. Check Assigned Timetable Period for this class-section
        val isPeriodAssignedForThisClass = timetableEntries.any { entry ->
            entry.className.isNotBlank() &&
                ClassSectionKey(entry.className, entry.section) == targetKey &&
                matchesTimetableEntry(entry, identity, teacherDisplayName)
        }

        // 4. Check Subject Teacher assignment for this class-section (subject mapping, permissionGrant, or assigned period)
        val isSubjectTeacherForThisClass = isPeriodAssignedForThisClass ||
            subjectMappings.any { map ->
                map.active &&
                    ClassSectionKey(map.className, map.section) == targetKey &&
                    identity.matches(map.teacherUserId, map.teacherAuthUid, map.teacherEmail)
            } ||
            (permissionGrant?.subjectAssignedClasses?.any { raw ->
                val parts = raw.split("-", "_")
                parts.size >= 2 && ClassSectionKey(parts[0], parts[1]) == targetKey
            } == true)

        // 5. Resolve class-specific Admin override flags
        val classGrant: ClassPermissionFlags? = permissionGrant?.flagsForClassSection(normClass, normSec)
        val explicitlyRevokedMark = classGrant != null && !classGrant.canMarkAttendance

        // Every teacher with an assigned period, subject mapping, delegation, or class teacher role can VIEW students.
        val canViewStudents = classGrant?.canViewStudents
            ?: if (isClassTeacherForThisClass || isDelegated || isPeriodAssignedForThisClass || isSubjectTeacherForThisClass) {
                true
            } else {
                false
            }
        val canViewAttendance = classGrant?.canViewAttendance
            ?: if (isClassTeacherForThisClass || isDelegated || isPeriodAssignedForThisClass || isSubjectTeacherForThisClass) {
                true
            } else {
                permissionGrant?.globalViewAttendance ?: false
            }

        // CRITICAL: Subject/Period Teachers CANNOT mark attendance by default!
        // Only Class Teacher (for their own class), active substitute delegation, or explicit Admin grant can mark,
        // and explicit revocation in classSpecificGrants ALWAYS takes immediate effect!
        val canMarkAttendance = if (explicitlyRevokedMark) {
            false
        } else {
            isClassTeacherForThisClass ||
                isDelegated ||
                (classGrant?.canMarkAttendance == true) ||
                (permissionGrant?.globalMarkAttendance == true)
        }

        val canEditBeforeLock = if (explicitlyRevokedMark) {
            false
        } else {
            isClassTeacherForThisClass ||
                isDelegated ||
                (classGrant?.canEditAttendanceBeforeLock == true) ||
                (classGrant?.canMarkAttendance == true) ||
                (permissionGrant?.globalEditAttendanceBeforeLock == true)
        }

        // CRITICAL: Student profile edit access is granted ONLY to the Class Teacher of this specific
        // class-section (or explicit Admin/Principal override) — NEVER to period-only/subject teachers!
        val canEditProfile = isClassTeacherForThisClass ||
            (classGrant?.canEditStudentProfile == true) ||
            (permissionGrant?.globalEditStudentProfile == true)
        val canUpdateMobile = canEditProfile ||
            (classGrant?.canUpdateStudentMobile == true) ||
            (permissionGrant?.globalUpdateStudentMobile == true)
        val canUpdateAddress = canEditProfile ||
            (classGrant?.canUpdateStudentAddress == true) ||
            (permissionGrant?.globalUpdateStudentAddress == true)
        val canUpdateInfo = canEditProfile ||
            (classGrant?.canUpdateStudentInfo == true) ||
            (permissionGrant?.globalUpdateStudentInfo == true)
        val canViewReports = classGrant?.canViewReports ?: (permissionGrant?.globalViewReports ?: true)
        val canExportReports = isClassTeacherForThisClass ||
            (classGrant?.canExportReports == true) ||
            (permissionGrant?.globalExportReports == true)
        val canManageClasses = (classGrant?.canManageAssignedClasses == true) ||
            (permissionGrant?.globalManageAssignedClasses == true)

        val isViewOnlySubject = !isClassTeacherForThisClass && !isDelegated && !canMarkAttendance && !canEditProfile &&
            !canUpdateMobile && !canUpdateAddress && !canUpdateInfo

        return ResolvedClassCapabilities(
            className = normClass,
            section = normSec,
            isClassTeacherForThisClass = isClassTeacherForThisClass,
            isDelegatedSubstituteForThisClass = isDelegated,
            isSubjectTeacherForThisClass = isSubjectTeacherForThisClass,
            isViewOnlySubjectAccess = isViewOnlySubject,
            canViewStudents = canViewStudents,
            canViewAttendance = canViewAttendance,
            canMarkAttendance = canMarkAttendance,
            canEditAttendanceBeforeLock = canEditBeforeLock,
            canModifyLockedAttendance = false, // NEVER true for non-admin
            canEditStudentProfile = canEditProfile,
            canUpdateStudentMobile = canUpdateMobile,
            canUpdateStudentAddress = canUpdateAddress,
            canUpdateStudentInfo = canUpdateInfo,
            canViewReports = canViewReports,
            canExportReports = canExportReports,
            canManageAssignedClasses = canManageClasses,
            isPeriodAssignedForThisClass = isPeriodAssignedForThisClass
        )
    }

    /**
     * Returns whether a user with [role] can edit a class or bus attendance record given its [lockStatus].
     */
    fun canEditAttendanceRecord(role: StaffRole, lockStatus: AttendanceLockStatus): Boolean {
        if (role.isAdminOrPrincipal) return true
        return !lockStatus.isLockedForNonAdmin
    }

    /**
     * Collects ONLY the Class-Section combinations where the teacher is the designated Class Teacher
     * (these are the classes where the teacher has Student Profile Edit access).
     */
    fun collectTeacherClassTeacherSections(
        identity: TeacherIdentitySnapshot,
        assignments: List<ClassTeacherAssignment>,
        permissionGrant: TeacherPermissionGrant?
    ): List<ClassSectionKey> {
        val result = LinkedHashSet<ClassSectionKey>()

        assignments.filter { it.active && identity.matches(it.teacherUserId, it.teacherAuthUid, it.teacherEmail) }
            .forEach { result.add(ClassSectionKey(it.className, it.section)) }

        if (permissionGrant != null && permissionGrant.isClassTeacher) {
            if (permissionGrant.classTeacherClass.isNotBlank()) {
                result.add(ClassSectionKey(permissionGrant.classTeacherClass, permissionGrant.classTeacherSection))
            }
            permissionGrant.additionalClassTeacherSections.forEach { raw ->
                val parts = raw.split("-", "_")
                if (parts.size >= 2 && parts[0].isNotBlank()) {
                    result.add(ClassSectionKey(parts[0], parts[1]))
                }
            }
        }

        if ((permissionGrant == null || permissionGrant.isClassTeacher) && identity.fallbackAssignedClass.isNotBlank()) {
            val fallbackKey = ClassSectionKey(identity.fallbackAssignedClass, identity.fallbackAssignedSection)
            val otherAssigned = assignments.any {
                it.active &&
                    ClassSectionKey(it.className, it.section) == fallbackKey &&
                    !identity.matches(it.teacherUserId, it.teacherAuthUid, it.teacherEmail)
            }
            if (!otherAssigned) {
                result.add(fallbackKey)
            }
        }

        return result.sortedWith(compareBy({ it.normalizedClass.toIntOrNull() ?: 99 }, { it.normalizedClass }, { it.normalizedSection }))
    }

    /**
     * Collects all Class-Section combinations where the teacher has at least one assigned period
     * in the school Timetable so they always have View access to those students.
     */
    fun collectTeacherPeriodAssignedClassSections(
        identity: TeacherIdentitySnapshot,
        timetableEntries: List<TimetableEntry>,
        teacherDisplayName: String = ""
    ): List<ClassSectionKey> {
        val result = LinkedHashSet<ClassSectionKey>()
        timetableEntries
            .filter { it.className.isNotBlank() && matchesTimetableEntry(it, identity, teacherDisplayName) }
            .forEach { result.add(ClassSectionKey(it.className, it.section)) }
        return result.sortedWith(compareBy({ it.normalizedClass.toIntOrNull() ?: 99 }, { it.normalizedClass }, { it.normalizedSection }))
    }

    /**
     * Returns all Class-Section combinations a teacher can view (Class Teacher + Assigned Timetable
     * Periods + Subject Teacher + Delegated + Admin-granted classes) so every teacher can view
     * students for every period they teach while edit access remains restricted to Class Teachers.
     */
    fun collectAllTeacherAccessibleClassSections(
        identity: TeacherIdentitySnapshot,
        dateIso: String,
        assignments: List<ClassTeacherAssignment>,
        delegations: List<AttendanceDelegation>,
        subjectMappings: List<TeacherSubjectMapping>,
        permissionGrant: TeacherPermissionGrant?,
        timetableEntries: List<TimetableEntry> = emptyList(),
        teacherDisplayName: String = ""
    ): List<ClassSectionKey> {
        val result = LinkedHashSet<ClassSectionKey>()

        assignments.filter { it.active && identity.matches(it.teacherUserId, it.teacherAuthUid, it.teacherEmail) }
            .forEach { result.add(ClassSectionKey(it.className, it.section)) }

        delegations.filter {
            it.isActiveOnDate(dateIso) &&
                identity.matches(it.substituteTeacherUserId, it.substituteTeacherAuthUid, it.substituteTeacherEmail)
        }.forEach { result.add(ClassSectionKey(it.className, it.section)) }

        subjectMappings.filter { it.active && identity.matches(it.teacherUserId, it.teacherAuthUid, it.teacherEmail) }
            .forEach { result.add(ClassSectionKey(it.className, it.section)) }

        collectTeacherPeriodAssignedClassSections(
            identity = identity,
            timetableEntries = timetableEntries,
            teacherDisplayName = teacherDisplayName
        ).forEach { result.add(it) }

        if (permissionGrant != null) {
            if (permissionGrant.isClassTeacher && permissionGrant.classTeacherClass.isNotBlank()) {
                result.add(ClassSectionKey(permissionGrant.classTeacherClass, permissionGrant.classTeacherSection))
            }
            permissionGrant.additionalClassTeacherSections.forEach { raw ->
                val parts = raw.split("-", "_")
                if (parts.size >= 2 && parts[0].isNotBlank()) {
                    result.add(ClassSectionKey(parts[0], parts[1]))
                }
            }
            permissionGrant.subjectAssignedClasses.forEach { raw ->
                val parts = raw.split("-", "_")
                if (parts.size >= 2 && parts[0].isNotBlank()) {
                    result.add(ClassSectionKey(parts[0], parts[1]))
                }
            }
            permissionGrant.classSpecificGrants.forEach { (rawKey, flags) ->
                if (flags.canViewStudents || flags.canViewAttendance || flags.canMarkAttendance) {
                    val parts = rawKey.split("_")
                    if (parts.size >= 2 && parts[0].isNotBlank()) {
                        result.add(ClassSectionKey(parts[0], parts.last()))
                    }
                }
            }
        }

        // Only fall back to approvedAssignedClasses/fallbackAssignedClass when NO explicit structured assignment exists
        if (result.isEmpty()) {
            val cleanClasses = identity.approvedAssignedClasses.map { it.trim() }.filter { it.isNotBlank() }
            val cleanSections = identity.approvedAssignedSections.map { it.trim() }.filter { it.isNotBlank() }
            when {
                cleanClasses.size == 1 -> {
                    val secs = cleanSections.ifEmpty { listOf("A") }
                    secs.forEach { sec -> result.add(ClassSectionKey(cleanClasses.first(), sec)) }
                }
                cleanClasses.isNotEmpty() && cleanSections.size == 1 -> {
                    cleanClasses.forEach { cls -> result.add(ClassSectionKey(cls, cleanSections.first())) }
                }
            }
            if (result.isEmpty() && identity.fallbackAssignedClass.isNotBlank()) {
                result.add(ClassSectionKey(identity.fallbackAssignedClass, identity.fallbackAssignedSection))
            }
        }

        return result.sortedWith(compareBy({ it.normalizedClass.toIntOrNull() ?: 99 }, { it.normalizedClass }, { it.normalizedSection }))
    }

    /**
     * Filters bus routes strictly to those assigned to the logged-in Driver, Conductor, or Bus In-Charge Teacher.
     * Principal / Admin see all routes.
     */
    fun filterAssignedRoutesForCrew(
        role: StaffRole,
        uid: String,
        staffUniqueId: String,
        routes: List<BusRoute>
    ): List<BusRoute> {
        if (role.isAdminOrPrincipal) return routes
        return routes.filter { route ->
            route.isAssignedCrew(uid, staffUniqueId) || route.isInchargeTeacher(uid, staffUniqueId)
        }
    }

    /**
     * Returns ONLY students belonging to the given bus route (never exposes students from other buses).
     */
    fun studentsAssignedToRoute(students: List<Student>, route: BusRoute): List<Student> {
        val normRoute = route.routeNo.trim()
        if (normRoute.isBlank()) return emptyList()
        return students
            .filter { it.busRouteNo.trim().equals(normRoute, ignoreCase = true) }
            .sortedWith(compareBy({ it.className.toIntOrNull() ?: 99 }, { it.className }, { it.section }, { it.name.lowercase(Locale.ROOT) }))
    }

    /**
     * Deterministic idempotency key for parent SMS/WhatsApp delivery logs so retries/re-submissions
     * never send duplicate messages for the same student, date, event, route, and channel.
     */
    fun buildNotificationIdempotencyKey(
        ownerId: String,
        dateIso: String,
        eventCode: String,
        routeNo: String,
        studentId: String,
        channel: NotificationDeliveryChannel
    ): String {
        val raw = "${ownerId}_${dateIso}_${eventCode.uppercase()}_${routeNo}_${studentId}_${channel.name}"
        return raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
    }

    /**
     * Renders a bilingual/Hindi/English parent notification message from [NotificationTemplateConfig].
     */
    fun renderParentAttendanceMessage(
        config: NotificationTemplateConfig,
        student: Student,
        dateIso: String,
        timeLabel: String,
        busNumber: String,
        routeNo: String,
        eventCode: String,
        status: BusBoardingStatus?,
        customStatusLabel: String = "",
        reason: String = "",
        schoolName: String = SCHOOL_FULL_NAME_EN
    ): String {
        val cleanTime = timeLabel.ifBlank { "Now" }
        val normalizedEvent = eventCode.trim().uppercase()

        val (enTpl, hiTpl) = when {
            normalizedEvent == "ADMIN_EDIT" ->
                config.adminCorrectionTemplateEn to config.adminCorrectionTemplateHi
            normalizedEvent == "DEPARTURE" && status == BusBoardingStatus.PARENT_PICKUP ->
                config.parentPickupTemplateEn to config.parentPickupTemplateHi
            normalizedEvent == "DEPARTURE" ->
                config.departureBoardedTemplateEn to config.departureBoardedTemplateHi
            status == BusBoardingStatus.ABSENT ->
                config.arrivalAbsentTemplateEn to config.arrivalAbsentTemplateHi
            else ->
                config.arrivalBoardedTemplateEn to config.arrivalBoardedTemplateHi
        }

        val statusText = customStatusLabel.ifBlank { status?.englishLabel ?: "Updated" }

        fun fill(tpl: String): String = tpl
            .replace("{student_name}", student.name)
            .replace("{class}", student.className)
            .replace("{section}", student.section)
            .replace("{bus_number}", busNumber.ifBlank { "School Bus" })
            .replace("{route_no}", routeNo.ifBlank { "-" })
            .replace("{time}", cleanTime)
            .replace("{date}", dateIso)
            .replace("{event}", normalizedEvent)
            .replace("{status}", statusText)
            .replace("{reason}", reason.ifBlank { "School Admin Update" })
            .replace("{school_name}", schoolName)

        return when (config.preferredLanguage.trim().uppercase()) {
            "ENGLISH" -> fill(enTpl)
            "HINDI" -> fill(hiTpl)
            else -> "${fill(hiTpl)}\n${fill(enTpl)}"
        }
    }

    /**
     * Builds the chronological Daily Attendance Timeline for a single student on [dateIso].
     * Strictly preserves Bus Arrival, School Attendance, Bus Departure, Parent Pickup, Class Teacher
     * Review Confirmation, and Admin Corrections as distinct entries (NEVER overwrites Arrival with Departure).
     */
    fun buildStudentDailyTimeline(
        student: Student,
        dateIso: String,
        classRecords: List<AttendanceRecord>,
        transportRecords: List<TransportAttendanceRecord>,
        confirmations: List<ClassTeacherBusConfirmation>,
        modificationAudits: List<AttendanceModificationAudit>
    ): List<StudentDailyTimelineEvent> {
        val events = mutableListOf<StudentDailyTimelineEvent>()

        // 1. Morning Bus Arrival records
        transportRecords
            .filter { it.dateIso == dateIso && it.resolvedTripType == BusTripType.MORNING_PICKUP && student.id in it.entries }
            .forEach { rec ->
                val st = BusBoardingStatus.safeValueOf(rec.entries[student.id])
                events.add(
                    StudentDailyTimelineEvent(
                        dateIso = dateIso,
                        eventType = StudentTimelineEventType.BUS_ARRIVAL,
                        statusLabel = "${st.hindiLabel} (${st.morningEnglish})",
                        timeLabel = rec.entryTimestamps[student.id].orEmpty().ifBlank { "Morning" },
                        markedByName = rec.markedByName,
                        markedByRole = rec.markedByRole,
                        busNumber = rec.busNumber,
                        routeNo = rec.routeNo,
                        lockStatus = rec.resolvedLockStatus,
                        remarks = rec.entryRemarks[student.id].orEmpty(),
                        sortOrder = 10
                    )
                )
            }

        // 2. Classroom / School Attendance
        classRecords
            .filter {
                it.dateIso == dateIso &&
                    it.className.equals(student.className, ignoreCase = true) &&
                    it.section.equals(student.section, ignoreCase = true) &&
                    student.id in it.entries
            }
            .forEach { rec ->
                val st = AttendanceStatus.safeValueOf(rec.entries[student.id])
                events.add(
                    StudentDailyTimelineEvent(
                        dateIso = dateIso,
                        eventType = StudentTimelineEventType.SCHOOL_ATTENDANCE,
                        statusLabel = "${st.hindiLabel} (${st.englishLabel})",
                        timeLabel = "School Day",
                        markedByName = rec.markedByName,
                        markedByRole = rec.markedByRole,
                        lockStatus = rec.resolvedLockStatus,
                        remarks = rec.lastEditReason,
                        sortOrder = 20
                    )
                )
            }

        // 3. Class Teacher Bus Attendance Confirmation
        confirmations
            .filter {
                it.dateIso == dateIso &&
                    it.className.equals(student.className, ignoreCase = true) &&
                    it.section.equals(student.section, ignoreCase = true)
            }
            .forEach { conf ->
                events.add(
                    StudentDailyTimelineEvent(
                        dateIso = dateIso,
                        eventType = StudentTimelineEventType.CLASS_TEACHER_CONFIRMATION,
                        statusLabel = "Reviewed (${conf.attendanceEvent}): ${conf.status}",
                        timeLabel = "Verified",
                        markedByName = conf.teacherName,
                        markedByRole = StaffRole.TEACHER.name,
                        remarks = conf.remarks,
                        sortOrder = if (conf.attendanceEvent == "ARRIVAL") 25 else 35
                    )
                )
            }

        // 4. Afternoon Bus Departure / Parent Pickup records
        transportRecords
            .filter { it.dateIso == dateIso && it.resolvedTripType == BusTripType.AFTERNOON_DROP && student.id in it.entries }
            .forEach { rec ->
                val st = BusBoardingStatus.safeValueOf(rec.entries[student.id])
                val evType = if (st == BusBoardingStatus.PARENT_PICKUP) {
                    StudentTimelineEventType.PARENT_PICKUP
                } else {
                    StudentTimelineEventType.BUS_DEPARTURE
                }
                events.add(
                    StudentDailyTimelineEvent(
                        dateIso = dateIso,
                        eventType = evType,
                        statusLabel = "${st.hindiLabel} (${st.afternoonEnglish})",
                        timeLabel = rec.entryTimestamps[student.id].orEmpty().ifBlank { "Afternoon" },
                        markedByName = rec.markedByName,
                        markedByRole = rec.markedByRole,
                        busNumber = rec.busNumber,
                        routeNo = rec.routeNo,
                        lockStatus = rec.resolvedLockStatus,
                        remarks = rec.entryRemarks[student.id].orEmpty(),
                        sortOrder = 30
                    )
                )
            }

        // 5. Admin Modification Corrections for this student's class or bus on this date
        modificationAudits
            .filter { audit ->
                audit.dateIso == dateIso && (
                    student.id in audit.newEntriesSnapshot ||
                        student.id in audit.previousEntriesSnapshot ||
                        (audit.className.equals(student.className, ignoreCase = true) &&
                            audit.section.equals(student.section, ignoreCase = true))
                    )
            }
            .forEach { audit ->
                val oldVal = audit.previousEntriesSnapshot[student.id] ?: audit.previousStatusSummary
                val newVal = audit.newEntriesSnapshot[student.id] ?: audit.newStatusSummary
                events.add(
                    StudentDailyTimelineEvent(
                        dateIso = dateIso,
                        eventType = StudentTimelineEventType.ADMIN_CORRECTION,
                        statusLabel = "${audit.attendanceEvent}: $oldVal → $newVal",
                        timeLabel = "Admin Edit",
                        markedByName = audit.modifiedByName,
                        markedByRole = audit.modifiedByRole,
                        busNumber = audit.busNumber,
                        routeNo = audit.routeNo,
                        lockStatus = AttendanceLockStatus.ADMIN_EDITED,
                        remarks = "Reason: ${audit.reason}",
                        sortOrder = 40
                    )
                )
            }

        return events.sortedBy { it.sortOrder }
    }

    /**
     * Computes summary cards for the Principal / Admin Attendance Control Dashboard.
     */
    fun computePrincipalBusControlMetrics(
        dateIso: String,
        students: List<Student>,
        routes: List<BusRoute>,
        transportRecords: List<TransportAttendanceRecord>,
        deliveryLogs: List<NotificationDeliveryLog>
    ): PrincipalBusControlMetrics {
        val activeRoutes = routes.filter { it.active }
        val totalBusStudents = students.count { it.busRouteNo.isNotBlank() }
        val dayRecords = transportRecords.filter { it.dateIso == dateIso }
        val arrivalRecords = dayRecords.filter { it.resolvedTripType == BusTripType.MORNING_PICKUP }
        val departureRecords = dayRecords.filter { it.resolvedTripType == BusTripType.AFTERNOON_DROP }

        var arrBoarded = 0
        var arrAbsent = 0
        var arrLate = 0
        arrivalRecords.forEach { rec ->
            rec.entries.values.forEach { raw ->
                when (BusBoardingStatus.safeValueOf(raw)) {
                    BusBoardingStatus.BOARDED, BusBoardingStatus.ARRIVED_DROPPED -> arrBoarded++
                    BusBoardingStatus.ABSENT -> arrAbsent++
                    BusBoardingStatus.LATE -> arrLate++
                    else -> {}
                }
            }
        }

        var depBoarded = 0
        var depAbsent = 0
        var parentPickup = 0
        var leftIndep = 0
        departureRecords.forEach { rec ->
            rec.entries.values.forEach { raw ->
                when (BusBoardingStatus.safeValueOf(raw)) {
                    BusBoardingStatus.BOARDED, BusBoardingStatus.ARRIVED_DROPPED -> depBoarded++
                    BusBoardingStatus.ABSENT -> depAbsent++
                    BusBoardingStatus.PARENT_PICKUP -> parentPickup++
                    BusBoardingStatus.LEFT_INDEPENDENTLY -> leftIndep++
                    else -> {}
                }
            }
        }

        val arrivalRouteIds = arrivalRecords.map { it.routeNo.trim().lowercase(Locale.ROOT) }.toSet()
        val departureRouteIds = departureRecords.map { it.routeNo.trim().lowercase(Locale.ROOT) }.toSet()
        val pendingArr = activeRoutes.count { it.routeNo.trim().lowercase(Locale.ROOT) !in arrivalRouteIds }
        val pendingDep = activeRoutes.count { it.routeNo.trim().lowercase(Locale.ROOT) !in departureRouteIds }

        val dayLogs = deliveryLogs.filter { it.dateIso == dateIso }
        val pendingDel = dayLogs.count { it.statusEnum == NotificationDeliveryStatus.PENDING || it.statusEnum == NotificationDeliveryStatus.RETRYING }
        val sentDel = dayLogs.count { it.statusEnum == NotificationDeliveryStatus.SENT || it.statusEnum == NotificationDeliveryStatus.DELIVERED }
        val failedDel = dayLogs.count { it.statusEnum == NotificationDeliveryStatus.FAILED }

        return PrincipalBusControlMetrics(
            dateIso = dateIso,
            totalBusStudents = totalBusStudents,
            arrivalRecordsCount = arrivalRecords.size,
            departureRecordsCount = departureRecords.size,
            arrivalLockedCount = arrivalRecords.count { it.isLocked },
            departureLockedCount = departureRecords.count { it.isLocked },
            arrivalBoardedCount = arrBoarded,
            arrivalAbsentCount = arrAbsent,
            arrivalLateCount = arrLate,
            departureBoardedCount = depBoarded,
            departureAbsentCount = depAbsent,
            parentPickupCount = parentPickup,
            leftIndependentlyCount = leftIndep,
            pendingBusesArrival = pendingArr,
            pendingBusesDeparture = pendingDep,
            totalDeliveryLogs = dayLogs.size,
            pendingDeliveries = pendingDel,
            sentDeliveries = sentDel,
            failedDeliveries = failedDel
        )
    }
}
