package com.example.util

import com.example.data.model.AttendanceLockStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Student

enum class AttendanceApprovalStatus(val labelHi: String, val labelEn: String) {
    PENDING_APPROVAL("अनुमोदन लंबित", "Pending Approval"),
    APPROVED("स्वीकृत (Approved)", "Approved"),
    RETURNED_FOR_CORRECTION("सुधार हेतु वापस", "Returned for Correction"),
    REJECTED("अस्वीकृत (Rejected)", "Rejected"),
    NOT_SUBMITTED("ड्राफ्ट / असबमिटेड", "Draft");

    companion object {
        fun safeValueOf(raw: String?): AttendanceApprovalStatus {
            val cleaned = raw?.trim()?.uppercase() ?: return NOT_SUBMITTED
            return entries.firstOrNull { it.name == cleaned } ?: NOT_SUBMITTED
        }
    }
}

enum class AttendanceSyncStatus(val labelHi: String, val labelEn: String) {
    SYNCED("सर्वर सिंक्ड (Synced)", "Synced"),
    LOCAL_OFFLINE("ऑफ़लाइन सेव्ड (Not Synced)", "Offline Only"),
    CONFLICT_FLAGGED("संघर्ष चिह्नित (Conflict Review)", "Conflict Flagged");

    companion object {
        fun safeValueOf(raw: String?): AttendanceSyncStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: SYNCED
    }
}

enum class AttendanceApprovalDecision(val targetStatus: AttendanceApprovalStatus, val labelHi: String, val labelEn: String) {
    APPROVE(AttendanceApprovalStatus.APPROVED, "स्वीकृत करें (Approve)", "Approve"),
    RETURN_FOR_CORRECTION(AttendanceApprovalStatus.RETURNED_FOR_CORRECTION, "सुधार हेतु वापस भेजें", "Return for Correction"),
    REJECT(AttendanceApprovalStatus.REJECTED, "अस्वीकृत करें (Reject)", "Reject")
}

enum class AttendanceApprovalTab(val labelHi: String, val labelEn: String) {
    PENDING("लंबित (Pending)", "Pending Approval"),
    APPROVED("स्वीकृत (Approved)", "Approved"),
    RETURNED("सुधार हेतु वापस", "Returned"),
    REJECTED("अस्वीकृत (Rejected)", "Rejected"),
    ALL("सभी सबमिशन", "All Submissions")
}

data class AttendanceApprovalHistoryEntry(
    val action: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val remark: String = "",
    val timestampMillis: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "action" to action.take(40),
        "actorUid" to actorUid.take(128),
        "actorName" to actorName.take(120),
        "actorRole" to actorRole.take(40),
        "remark" to remark.take(300),
        "timestampMillis" to timestampMillis
    )

    companion object {
        fun fromMap(map: Map<String, Any>): AttendanceApprovalHistoryEntry =
            AttendanceApprovalHistoryEntry(
                action = (map["action"] as? String).orEmpty(),
                actorUid = (map["actorUid"] as? String).orEmpty(),
                actorName = (map["actorName"] as? String).orEmpty(),
                actorRole = (map["actorRole"] as? String).orEmpty(),
                remark = (map["remark"] as? String).orEmpty(),
                timestampMillis = (map["timestampMillis"] as? Number)?.toLong() ?: 0L
            )
    }
}

data class AttendanceApprovalFilter(
    val tab: AttendanceApprovalTab = AttendanceApprovalTab.PENDING,
    val dateFromIso: String = "",
    val dateToIso: String = "",
    val academicYear: String = "",
    val wing: TransportWingFilter = TransportWingFilter.ALL,
    val className: String = "",
    val section: String = "",
    val teacherQuery: String = ""
)

data class AttendanceApprovalValidationResult(
    val valid: Boolean,
    val errorMessage: String? = null
)

data class AttendanceSubmissionDisplaySummary(
    val record: AttendanceRecord,
    val enrolledCount: Int,
    val presentCount: Int,
    val absentCount: Int,
    val approvedLeaveCount: Int,
    val sickCount: Int,
    val attendancePercent: Double,
    val wing: TransportWingFilter,
    val approvalStatus: AttendanceApprovalStatus,
    val syncStatus: AttendanceSyncStatus
)

object AttendanceApprovalEngine {

    /**
     * Deterministic notification ID per attendance submission document so repeated syncs
     * NEVER create duplicate approval notifications (Part 1F).
     */
    fun buildDeterministicApprovalNotificationId(recordId: String): String {
        val safe = recordId.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").take(85)
        return "att_appr_$safe"
    }

    /**
     * Case-insensitive role, identity & permission check determining whether attendance submitted by
     * this user should be immediately auto-approved (never queued as Pending Approval).
     * Matches: verified Owner/Super Admin (`actorUid == ownerId` or Owner email), 'admin',
     * 'super_admin', 'super admin', 'principal', 'owner', OR live `attendance.approve == true`.
     */
    fun shouldAutoApprove(
        role: com.example.data.model.StaffRole,
        rawRole: String = role.name,
        canApproveAttendance: Boolean = false,
        actorUid: String = "",
        ownerId: String = "",
        actorEmail: String = ""
    ): Boolean {
        if (canApproveAttendance) return true
        val cleanUid = actorUid.trim()
        val cleanOwner = ownerId.trim()
        if (cleanUid.isNotBlank() && cleanOwner.isNotBlank() && cleanUid.equals(cleanOwner, ignoreCase = true)) {
            return true
        }
        if (DynamicRbacEngine.isVerifiedOwnerEmail(actorEmail)) return true
        val norm = rawRole.trim().lowercase().replace('-', '_').replace(' ', '_')
        if (norm in setOf("admin", "super_admin", "superadmin", "principal", "owner")) return true
        return role == com.example.data.model.StaffRole.SUPER_ADMIN ||
            role == com.example.data.model.StaffRole.ADMIN ||
            role == com.example.data.model.StaffRole.PRINCIPAL
    }

    /**
     * Returns true if the given attendance record was marked by the school Owner / Super Admin /
     * Principal / Admin (including legacy records where `markedByUid == ownerId` or owner's name).
     */
    fun isMadeBySuperAdminOrOwner(
        record: AttendanceRecord,
        superAdminUids: Set<String> = emptySet()
    ): Boolean {
        val markerUid = record.resolvedMarkedByUid.trim()
        val owner = record.ownerId.trim()
        if (markerUid.isNotBlank() && owner.isNotBlank() && markerUid.equals(owner, ignoreCase = true)) {
            return true
        }
        if (markerUid.isNotBlank() && superAdminUids.any { it.equals(markerUid, ignoreCase = true) }) {
            return true
        }
        val markedRoleEnum = com.example.data.model.StaffRole.safeValueOf(record.markedByRole)
        if (shouldAutoApprove(markedRoleEnum, record.markedByRole, canApproveAttendance = false)) return true
        val fallbackRoleEnum = com.example.data.model.StaffRole.safeValueOf(record.role)
        if (shouldAutoApprove(fallbackRoleEnum, record.role, canApproveAttendance = false)) return true
        val normName = record.markedByName.trim().lowercase()
        return normName.contains("deelip jaiswal") ||
            normName.contains("dilip jaiswal") ||
            normName.contains("दिलीप जायसवाल")
    }

    /**
     * Checks the RAW persisted fields of a record to detect historical Admin / Super Admin /
     * Principal attendance documents that are still stored as `PENDING_APPROVAL` or not yet
     * marked `autoApproved = true` in Firestore and therefore need silent background repair.
     */
    fun needsFirestoreAutoApprovalRepair(
        record: AttendanceRecord,
        superAdminUids: Set<String> = emptySet()
    ): Boolean {
        if (!isMadeBySuperAdminOrOwner(record, superAdminUids)) return false
        val rawStatus = record.approvalStatus.trim().uppercase()
        if (rawStatus == AttendanceApprovalStatus.REJECTED.name ||
            rawStatus == AttendanceApprovalStatus.RETURNED_FOR_CORRECTION.name
        ) {
            return false
        }
        val rawResolvedPending = rawStatus == AttendanceApprovalStatus.PENDING_APPROVAL.name ||
            (rawStatus.isBlank() &&
                (record.resolvedLockStatus == AttendanceLockStatus.SUBMITTED ||
                    (record.resolvedLockStatus == AttendanceLockStatus.DRAFT && record.entries.isNotEmpty())))
        return !record.autoApproved && rawResolvedPending
    }

    /**
     * Identifies historical attendance records submitted by an Admin / Super Admin / Principal
     * that were mistakenly left stuck in `PENDING_APPROVAL` before the auto-approval fix.
     */
    fun isStuckAdminPendingRecord(
        record: AttendanceRecord,
        superAdminUids: Set<String> = emptySet()
    ): Boolean = needsFirestoreAutoApprovalRepair(record, superAdminUids)

    /**
     * Resolves an AttendanceRecord's effective approval status with backward compatibility
     * for records saved before the approval workflow upgrade.
     * Guarantees that attendance made by Super Admin / Owner / Principal / Admin NEVER
     * shows up as `PENDING_APPROVAL` in any queue or dashboard count.
     */
    fun resolveApprovalStatus(record: AttendanceRecord): AttendanceApprovalStatus {
        if (record.autoApproved) return AttendanceApprovalStatus.APPROVED
        val explicit = record.approvalStatus.trim().uppercase()
        val rawStatus = if (explicit.isNotBlank()) {
            AttendanceApprovalStatus.safeValueOf(explicit)
        } else {
            when (record.resolvedLockStatus) {
                AttendanceLockStatus.LOCKED, AttendanceLockStatus.ADMIN_EDITED -> AttendanceApprovalStatus.APPROVED
                AttendanceLockStatus.SUBMITTED -> AttendanceApprovalStatus.PENDING_APPROVAL
                AttendanceLockStatus.DRAFT -> if (record.entries.isNotEmpty()) {
                    AttendanceApprovalStatus.PENDING_APPROVAL
                } else {
                    AttendanceApprovalStatus.NOT_SUBMITTED
                }
            }
        }
        if (rawStatus == AttendanceApprovalStatus.PENDING_APPROVAL && isMadeBySuperAdminOrOwner(record)) {
            return AttendanceApprovalStatus.APPROVED
        }
        return rawStatus
    }

    /**
     * Returns true ONLY for server-synchronized records awaiting approval (excludes local offline drafts
     * and any records submitted by Super Admin / Owner / Principal / Admin).
     */
    fun isPendingServerApproval(record: AttendanceRecord): Boolean {
        val sync = AttendanceSyncStatus.safeValueOf(record.syncStatus)
        if (sync == AttendanceSyncStatus.LOCAL_OFFLINE) return false
        if (isMadeBySuperAdminOrOwner(record)) return false
        return resolveApprovalStatus(record) == AttendanceApprovalStatus.PENDING_APPROVAL
    }

    fun countPendingApprovals(records: List<AttendanceRecord>): Int =
        records.count { isPendingServerApproval(it) }

    /**
     * Validates an approval decision on both UI and backend layers:
     * - Actor MUST have live `attendance.approve` permission.
     * - Strictly forbids self-approval (teacher cannot approve their own attendance submission).
     * - Enforces mandatory reason/remark for Return for Correction and Rejection.
     * - Prevents approving local unsynced offline records.
     */
    fun validateDecision(
        record: AttendanceRecord,
        actorUid: String,
        canApproveAttendance: Boolean,
        decision: AttendanceApprovalDecision,
        remark: String
    ): AttendanceApprovalValidationResult {
        if (!canApproveAttendance) {
            return AttendanceApprovalValidationResult(
                valid = false,
                errorMessage = "आपके खाते में उपस्थिति अनुमोदन (attendance.approve) अनुमति सक्रिय नहीं है।"
            )
        }
        val cleanActor = actorUid.trim()
        if (cleanActor.isBlank()) {
            return AttendanceApprovalValidationResult(false, "सत्यापित लॉगिन आवश्यक है।")
        }
        val sync = AttendanceSyncStatus.safeValueOf(record.syncStatus)
        if (sync == AttendanceSyncStatus.LOCAL_OFFLINE) {
            return AttendanceApprovalValidationResult(
                valid = false,
                errorMessage = "ऑफ़लाइन सेव की गई उपस्थिति अभी सर्वर पर सिंक नहीं हुई है; सिंक होने के बाद ही अनुमोदन किया जा सकता है।"
            )
        }
        // Strict Safety Rule (Part 1E): Never allow a teacher to approve their own attendance submission
        val submitterUid = record.resolvedMarkedByUid.trim()
        if (submitterUid.isNotBlank() && submitterUid.equals(cleanActor, ignoreCase = true)) {
            return AttendanceApprovalValidationResult(
                valid = false,
                errorMessage = "सुरक्षा नियम: कोई भी शिक्षक अपनी स्वयं की दर्ज की गई उपस्थिति को अनुमोदित, वापस या अस्वीकृत नहीं कर सकता।"
            )
        }
        if (decision != AttendanceApprovalDecision.APPROVE && remark.trim().length < 3) {
            return AttendanceApprovalValidationResult(
                valid = false,
                errorMessage = "सुधार हेतु वापस (Return) या अस्वीकृत (Reject) करने के लिए कारण / टिप्पणी लिखना अनिवार्य है।"
            )
        }
        return AttendanceApprovalValidationResult(valid = true)
    }

    /**
     * Detects whether an incoming synchronized attendance submission conflicts with an existing
     * server record (e.g., different teacher already submitted or already approved/locked).
     */
    fun detectSyncConflict(
        existingServerMarkedByUid: String,
        existingApprovalStatus: String,
        existingEntries: Map<String, String>,
        incomingMarkedByUid: String,
        incomingEntries: Map<String, String>
    ): Boolean {
        if (existingEntries.isEmpty()) return false
        val serverStatus = AttendanceApprovalStatus.safeValueOf(existingApprovalStatus)
        val differentTeacher = existingServerMarkedByUid.isNotBlank() &&
            incomingMarkedByUid.isNotBlank() &&
            !existingServerMarkedByUid.equals(incomingMarkedByUid, ignoreCase = true)
        val entriesDiffer = existingEntries != incomingEntries
        return (differentTeacher && entriesDiffer) || (serverStatus == AttendanceApprovalStatus.APPROVED && entriesDiffer)
    }

    fun buildDisplaySummary(
        record: AttendanceRecord,
        allStudents: List<Student>
    ): AttendanceSubmissionDisplaySummary {
        val classStudents = allStudents.filter {
            it.className.trim().equals(record.className.trim(), ignoreCase = true) &&
                it.section.trim().equals(record.section.trim(), ignoreCase = true)
        }
        var present = 0
        var absent = 0
        var approvedLeave = 0
        var sick = 0
        record.entries.values.forEach { raw ->
            when (AttendanceStatus.safeValueOf(raw)) {
                AttendanceStatus.PRESENT -> present++
                AttendanceStatus.ABSENT -> absent++
                AttendanceStatus.LEAVE, AttendanceStatus.APPROVED_LEAVE -> approvedLeave++
                AttendanceStatus.SICK -> sick++
            }
        }
        val enrolled = maxOf(classStudents.size, record.totalStudents.toInt(), record.entries.size)
        val pct = if (enrolled > 0) (present * 100.0) / enrolled else 0.0
        return AttendanceSubmissionDisplaySummary(
            record = record,
            enrolledCount = enrolled,
            presentCount = present,
            absentCount = absent,
            approvedLeaveCount = approvedLeave,
            sickCount = sick,
            attendancePercent = pct,
            wing = StudentBusAllocationEngine.inferWingForClass(record.className),
            approvalStatus = resolveApprovalStatus(record),
            syncStatus = AttendanceSyncStatus.safeValueOf(record.syncStatus)
        )
    }

    fun filterSubmissions(
        records: List<AttendanceRecord>,
        filter: AttendanceApprovalFilter,
        allStudents: List<Student>
    ): List<AttendanceSubmissionDisplaySummary> {
        val teacherQ = filter.teacherQuery.trim().lowercase()
        val fromIso = filter.dateFromIso.trim()
        val toIso = filter.dateToIso.trim()
        val yearFilter = filter.academicYear.trim()
        val clsFilter = filter.className.trim()
        val secFilter = filter.section.trim()

        return records
            .filter { AttendanceSyncStatus.safeValueOf(it.syncStatus) != AttendanceSyncStatus.LOCAL_OFFLINE }
            .map { buildDisplaySummary(it, allStudents) }
            .filter { item ->
                val tabOk = when (filter.tab) {
                    AttendanceApprovalTab.PENDING -> item.approvalStatus == AttendanceApprovalStatus.PENDING_APPROVAL
                    AttendanceApprovalTab.APPROVED -> item.approvalStatus == AttendanceApprovalStatus.APPROVED
                    AttendanceApprovalTab.RETURNED -> item.approvalStatus == AttendanceApprovalStatus.RETURNED_FOR_CORRECTION
                    AttendanceApprovalTab.REJECTED -> item.approvalStatus == AttendanceApprovalStatus.REJECTED
                    AttendanceApprovalTab.ALL -> true
                }
                val fromOk = fromIso.isBlank() || item.record.dateIso >= fromIso
                val toOk = toIso.isBlank() || item.record.dateIso <= toIso
                val yearOk = yearFilter.isBlank() ||
                    item.record.academicYear.isBlank() ||
                    item.record.academicYear.equals(yearFilter, ignoreCase = true)
                val wingOk = filter.wing == TransportWingFilter.ALL || item.wing == filter.wing
                val clsOk = clsFilter.isBlank() || item.record.className.equals(clsFilter, ignoreCase = true)
                val secOk = secFilter.isBlank() || item.record.section.equals(secFilter, ignoreCase = true)
                val teacherOk = teacherQ.isBlank() ||
                    item.record.markedByName.lowercase().contains(teacherQ) ||
                    item.record.markedByUid.lowercase().contains(teacherQ)
                tabOk && fromOk && toOk && yearOk && wingOk && clsOk && secOk && teacherOk
            }
            .sortedWith(
                compareByDescending<AttendanceSubmissionDisplaySummary> { it.record.dateIso }
                    .thenByDescending { it.record.submittedAtMillis }
                    .thenBy { it.record.className }
                    .thenBy { it.record.section }
            )
    }
}
