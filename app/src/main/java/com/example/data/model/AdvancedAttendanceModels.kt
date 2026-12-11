package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Granular per-class-section permission flags granted by Principal/Admin to a teacher.
 * By default, Subject Teachers have VIEW-ONLY access (`canViewStudents = true`, `canViewAttendance = true`,
 * and all write/edit/mark permissions = false) unless explicitly granted by Principal/Admin.
 */
@Keep
@IgnoreExtraProperties
data class ClassPermissionFlags(
    val canViewStudents: Boolean = true,
    val canViewAttendance: Boolean = true,
    val canMarkAttendance: Boolean = false,
    val canEditAttendanceBeforeLock: Boolean = false,
    val canEditStudentProfile: Boolean = false,
    val canUpdateStudentMobile: Boolean = false,
    val canUpdateStudentAddress: Boolean = false,
    val canUpdateStudentInfo: Boolean = false,
    val canViewReports: Boolean = true,
    val canExportReports: Boolean = false,
    val canManageAssignedClasses: Boolean = false
) {
    val canEditAnyStudentField: Boolean
        get() = canEditStudentProfile || canUpdateStudentMobile || canUpdateStudentAddress || canUpdateStudentInfo

    companion object {
        val VIEW_ONLY_DEFAULT = ClassPermissionFlags(
            canViewStudents = true,
            canViewAttendance = true,
            canMarkAttendance = false,
            canEditAttendanceBeforeLock = false,
            canEditStudentProfile = false,
            canUpdateStudentMobile = false,
            canUpdateStudentAddress = false,
            canUpdateStudentInfo = false,
            canViewReports = true,
            canExportReports = false,
            canManageAssignedClasses = false
        )

        val CLASS_TEACHER_DEFAULT = ClassPermissionFlags(
            canViewStudents = true,
            canViewAttendance = true,
            canMarkAttendance = true,
            canEditAttendanceBeforeLock = true,
            canEditStudentProfile = false,
            canUpdateStudentMobile = false,
            canUpdateStudentAddress = false,
            canUpdateStudentInfo = false,
            canViewReports = true,
            canExportReports = true,
            canManageAssignedClasses = false
        )
    }
}

/**
 * Stored in `teacher_permission_grants/{ownerId}_{teacherUid}`.
 * Enforces independent per-teacher and per-class-section permissions assigned by Principal/Admin.
 * Keys of `classSpecificGrants` use normalized format `"${className.trim().uppercase()}_${section.trim().uppercase()}"`
 * (e.g. `"8_A"`, `"9_B"`).
 */
@Keep
@IgnoreExtraProperties
data class TeacherPermissionGrant(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val teacherUid: String = "",
    val teacherUserId: String = "",
    val teacherName: String = "",
    val teacherEmail: String = "",
    val isClassTeacher: Boolean = false,
    val classTeacherClass: String = "",
    val classTeacherSection: String = "",
    val additionalClassTeacherSections: List<String> = emptyList(), // Only if Principal explicitly authorizes
    val subjectAssignedClasses: List<String> = emptyList(), // e.g. ["6-A", "7-A", "8-A", "9-B"]
    val globalViewStudents: Boolean = true,
    val globalViewAttendance: Boolean = true,
    val globalMarkAttendance: Boolean = false,
    val globalEditAttendanceBeforeLock: Boolean = false,
    val globalEditStudentProfile: Boolean = false,
    val globalUpdateStudentMobile: Boolean = false,
    val globalUpdateStudentAddress: Boolean = false,
    val globalUpdateStudentInfo: Boolean = false,
    val globalViewReports: Boolean = true,
    val globalExportReports: Boolean = false,
    val globalManageAssignedClasses: Boolean = false,
    val classSpecificGrants: Map<String, ClassPermissionFlags> = emptyMap(),
    // --- Upgraded Wing In-Charge Custom Permission Management (Unified in TeacherPermissionGrant) ---
    val wingAccessEnabled: Boolean = false,
    val wingAccessStatus: String = WingAccessStatus.REVOKED.name, // ACTIVE | SUSPENDED | REVOKED | EXPIRED
    val wingAccessLevel: String = WingAccessLevel.VIEWER_ONLY.name, // VIEWER_ONLY | LIMITED_CLASS | SELECTED_MODULE | REPORT_ONLY | CUSTOM
    val assignedWings: List<String> = emptyList(), // e.g. ["PRIMARY", "MIDDLE"]
    val wingAllowedClassSections: List<String> = emptyList(), // Explicit e.g. ["1_A", "1_B", "2_A", "3_B"]
    val wingModulePermissions: Map<String, Map<String, Boolean>> = emptyMap(), // WingModuleKey.name -> action map (all default false)
    val wingReportScopes: List<String> = emptyList(), // WingReportScope.name values
    val wingCrossWingReportWings: List<String> = emptyList(), // e.g. ["MIDDLE"] for consolidated reports ONLY
    val wingCrossWingReportModules: List<String> = emptyList(), // e.g. ["ATTENDANCE_REPORTS", "EXAMINATION_REPORTS"]
    val wingStartDateIso: String = "",
    val wingExpiryDateIso: String = "",
    val wingStartAtMillis: Long = 0L,
    val wingExpiresAtMillis: Long = 0L,
    val wingPermissionHistory: List<Map<String, Any>> = emptyList(),
    val updatedByUid: String = "",
    val updatedByName: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun flagsForClassSection(className: String, section: String): ClassPermissionFlags? {
        val key = normalizeClassSectionKey(className, section)
        return classSpecificGrants[key]
    }

    val wingStatusEnum: WingAccessStatus
        get() = WingAccessStatus.safeValueOf(wingAccessStatus)

    val wingLevelEnum: WingAccessLevel
        get() = WingAccessLevel.safeValueOf(wingAccessLevel)

    val assignedWingEnums: List<SchoolWing>
        get() = assignedWings.mapNotNull { SchoolWing.safeValueOf(it) }.distinct()

    val crossWingReportWingEnums: List<SchoolWing>
        get() = wingCrossWingReportWings.mapNotNull { SchoolWing.safeValueOf(it) }.distinct()

    val reportScopeEnums: Set<WingReportScope>
        get() = wingReportScopes.mapNotNull { WingReportScope.safeValueOf(it) }.toSet()

    fun modulePermissionSet(module: WingModuleKey): WingModulePermissionSet =
        WingModulePermissionSet.fromMap(wingModulePermissions[module.name])

    val parsedWingPermissionHistory: List<WingPermissionChangeEntry>
        get() = wingPermissionHistory.map { WingPermissionChangeEntry.fromMap(it) }
            .sortedByDescending { it.changedAtMillis }

    companion object {
        fun normalizeClassSectionKey(className: String, section: String): String {
            val cls = className.trim().uppercase().replace(Regex("[^A-Z0-9]+"), "_")
            val sec = section.trim().ifBlank { "A" }.uppercase().replace(Regex("[^A-Z0-9]+"), "_")
            return "${cls}_${sec}"
        }
    }
}

/**
 * Separate confirmation record written when a Class Teacher reviews their class's Bus Attendance.
 * Stored in `class_teacher_confirmations/{ownerId}_{dateIso}_{class}_{sec}_{event}`.
 * NEVER modifies or unlocks the original bus/class attendance record.
 */
@Keep
@IgnoreExtraProperties
data class ClassTeacherBusConfirmation(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val teacherUid: String = "",
    val teacherName: String = "",
    val className: String = "",
    val section: String = "",
    val dateIso: String = "",
    val attendanceEvent: String = "ARRIVAL", // ARRIVAL | DEPARTURE
    val confirmedAtMillis: Long = 0L,
    val status: String = "REVIEWED", // REVIEWED | DISCREPANCY_FLAGGED
    val discrepancyCount: Int = 0,
    val remarks: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

/**
 * Immutable audit trail stored in `attendance_modification_logs/{logId}` whenever Principal/Admin
 * unlocks or modifies a locked Class or Bus attendance record.
 * Strictly append-only (`allow update, delete: if false` in Firestore rules).
 */
@Keep
@IgnoreExtraProperties
data class AttendanceModificationAudit(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val attendanceType: String = "CLASS", // CLASS | BUS
    val recordId: String = "",
    val dateIso: String = "",
    val className: String = "",
    val section: String = "",
    val busNumber: String = "",
    val routeNo: String = "",
    val attendanceEvent: String = "", // CLASS_DAILY | ARRIVAL | DEPARTURE
    val previousStatusSummary: String = "",
    val newStatusSummary: String = "",
    val previousEntriesSnapshot: Map<String, String> = emptyMap(),
    val newEntriesSnapshot: Map<String, String> = emptyMap(),
    val modifiedByUid: String = "",
    val modifiedByName: String = "",
    val modifiedByRole: String = StaffRole.PRINCIPAL.name,
    val reason: String = "",
    val modifiedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class NotificationDeliveryChannel(val label: String) {
    SMS("SMS"),
    WHATSAPP("WhatsApp");

    companion object {
        fun safeValueOf(raw: String?): NotificationDeliveryChannel =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: SMS
    }
}

enum class NotificationDeliveryStatus(val hindiLabel: String, val englishLabel: String) {
    PENDING("लंबित (गेटवे कॉन्फ़िगर नहीं / कतार में)", "Pending"),
    SENT("भेजा गया", "Sent"),
    DELIVERED("वितरित", "Delivered"),
    FAILED("विफल", "Failed"),
    RETRYING("पुनः प्रयास", "Retrying");

    companion object {
        fun safeValueOf(raw: String?): NotificationDeliveryStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

/**
 * Parent SMS / WhatsApp notification delivery log stored in
 * `notification_delivery_logs/{idempotencyKey}`.
 * Deterministic document ID = `idempotencyKey` prevents duplicate parent alerts on retry/re-sync.
 */
@Keep
@IgnoreExtraProperties
data class NotificationDeliveryLog(
    @DocumentId val id: String = "",
    val idempotencyKey: String = "",
    val ownerId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val className: String = "",
    val section: String = "",
    val parentMobile: String = "",
    val channel: String = NotificationDeliveryChannel.SMS.name,
    val attendanceEvent: String = "ARRIVAL", // ARRIVAL | DEPARTURE | ADMIN_EDIT
    val attendanceStatus: String = "",
    val busNumber: String = "",
    val routeNo: String = "",
    val dateIso: String = "",
    val messageContent: String = "",
    val provider: String = "NOT_CONFIGURED",
    val deliveryStatus: String = NotificationDeliveryStatus.PENDING.name,
    val providerMessageId: String = "",
    val errorDetails: String = "",
    val attemptCount: Long = 1L,
    val triggeredByUid: String = "",
    val triggeredByName: String = "",
    val submittedAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val channelEnum: NotificationDeliveryChannel
        get() = NotificationDeliveryChannel.safeValueOf(channel)

    val statusEnum: NotificationDeliveryStatus
        get() = NotificationDeliveryStatus.safeValueOf(deliveryStatus)
}

enum class NotificationGatewayMode(val label: String) {
    NOT_CONFIGURED("Not Configured (Logs as PENDING)"),
    DEVICE_MANUAL_DISPATCH("Device SMS / WhatsApp Share Assisted"),
    CUSTOM_GATEWAY_CONFIGURED("External Gateway Configured (Admin Managed)");

    companion object {
        fun safeValueOf(raw: String?): NotificationGatewayMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: NOT_CONFIGURED
    }
}

/**
 * Stored in `notification_configs/{ownerId}`.
 * Holds non-secret provider metadata and bilingual Hindi/English message templates.
 * API secrets / tokens are NEVER stored here or hardcoded in source code.
 */
@Keep
@IgnoreExtraProperties
data class NotificationTemplateConfig(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val smsGatewayMode: String = NotificationGatewayMode.NOT_CONFIGURED.name,
    val smsProviderName: String = "None (Configure Gateway)",
    val whatsappGatewayMode: String = NotificationGatewayMode.NOT_CONFIGURED.name,
    val whatsappProviderName: String = "None (Official WhatsApp Business API)",
    val autoQueueSmsOnBusLock: Boolean = true,
    val autoQueueWhatsAppOnBusLock: Boolean = true,
    val preferredLanguage: String = "BILINGUAL", // HINDI | ENGLISH | BILINGUAL
    val arrivalBoardedTemplateEn: String =
        "Dear Parent, {student_name} (Class {class}-{section}) has boarded School Bus {bus_number} (Route {route_no}) at {time} on {date}. - {school_name}",
    val arrivalBoardedTemplateHi: String =
        "प्रिय अभिभावक, {student_name} (कक्षा {class}-{section}) दिनांक {date} को {time} बजे स्कूल बस {bus_number} (रूट {route_no}) में सुरक्षित चढ़ गए हैं। - {school_name}",
    val arrivalAbsentTemplateEn: String =
        "Alert: {student_name} (Class {class}-{section}) did NOT board School Bus {bus_number} (Route {route_no}) on {date} ({time}). Please confirm safety. - {school_name}",
    val arrivalAbsentTemplateHi: String =
        "सूचना: {student_name} (कक्षा {class}-{section}) दिनांक {date} ({time}) को स्कूल बस {bus_number} (रूट {route_no}) में अनुपस्थित / नहीं चढ़े। कृपया पुष्टि करें। - {school_name}",
    val departureBoardedTemplateEn: String =
        "Dear Parent, {student_name} (Class {class}-{section}) has boarded School Bus {bus_number} for afternoon departure at {time} on {date}. - {school_name}",
    val departureBoardedTemplateHi: String =
        "प्रिय अभिभावक, {student_name} (कक्षा {class}-{section}) दिनांक {date} को {time} बजे दोपहर वापसी हेतु स्कूल बस {bus_number} (रूट {route_no}) में प्रस्थान कर चुके हैं। - {school_name}",
    val parentPickupTemplateEn: String =
        "Notice: {student_name} (Class {class}-{section}) was recorded as Parent Pickup (not on return bus) at {time} on {date}. - {school_name}",
    val parentPickupTemplateHi: String =
        "सूचना: {student_name} (कक्षा {class}-{section}) दिनांक {date} को {time} बजे अभिभावक के साथ (Parent Pickup) स्कूल से प्रस्थान दर्ज किया गया। - {school_name}",
    val adminCorrectionTemplateEn: String =
        "Update: Attendance for {student_name} (Class {class}-{section}) on {date} ({event}) was updated by School Admin to {status}. Reason: {reason}. - {school_name}",
    val adminCorrectionTemplateHi: String =
        "अपडेट: {student_name} (कक्षा {class}-{section}) की दिनांक {date} ({event}) की उपस्थिति एडमिन द्वारा '{status}' संशोधित की गई। कारण: {reason}। - {school_name}",
    val updatedByUid: String = "",
    val updatedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedSmsMode: NotificationGatewayMode
        get() = NotificationGatewayMode.safeValueOf(smsGatewayMode)

    val resolvedWhatsAppMode: NotificationGatewayMode
        get() = NotificationGatewayMode.safeValueOf(whatsappGatewayMode)
}

enum class StudentTimelineEventType(val hindiLabel: String, val englishLabel: String) {
    BUS_ARRIVAL("बस आगमन (Morning Bus Arrival)", "Bus Arrival"),
    SCHOOL_ATTENDANCE("विद्यालय / कक्षा उपस्थिति", "School / Class Attendance"),
    BUS_DEPARTURE("बस प्रस्थान (Afternoon Bus Departure)", "Bus Departure"),
    PARENT_PICKUP("अभिभावक पिकअप (Parent Pickup)", "Parent Pickup"),
    CLASS_TEACHER_CONFIRMATION("कक्षा शिक्षक बस पुष्टि", "Class Teacher Reviewed"),
    ADMIN_CORRECTION("एडमिन संशोधन (Admin Correction)", "Admin Correction")
}

/**
 * Chronological daily attendance event displayed on a student's Daily Attendance Timeline.
 * Distinct events are NEVER merged into a single status field.
 */
data class StudentDailyTimelineEvent(
    val dateIso: String,
    val eventType: StudentTimelineEventType,
    val statusLabel: String,
    val timeLabel: String,
    val markedByName: String,
    val markedByRole: String,
    val busNumber: String = "",
    val routeNo: String = "",
    val lockStatus: AttendanceLockStatus = AttendanceLockStatus.DRAFT,
    val remarks: String = "",
    val sortOrder: Int = 0
)
