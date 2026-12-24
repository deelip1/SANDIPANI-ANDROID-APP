package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

const val SCHOOL_FULL_NAME_HI = "सरदार वल्लभभाई पटेल सांदीपनि विद्यालय शाजापुर"
const val SCHOOL_FULL_NAME_EN = "Sardar Vallabhbhai Patel Sandipani Vidyalaya, Shajapur"
const val SCHOOL_ADDRESS_HI = "ए.बी. रोड, शाजापुर, मध्य प्रदेश – 465001"
const val SCHOOL_ADDRESS_EN = "A.B. Road, Shajapur, Madhya Pradesh – 465001"
const val BOOTSTRAP_PRINCIPAL_EMAIL = "jaiswaldilip8@gmail.com"
const val DEFAULT_SCHOOL_ID = "svpsv_shajapur_primary"

val SCHOOL_CLASSES = listOf(
    "Nursery", "LKG", "UKG", "KG-1", "KG-2",
    "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"
)

val SCHOOL_SECTIONS = listOf("A", "B", "C", "D", "E", "F")

val BLOOD_GROUPS = listOf("", "A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-")

enum class AccountStatus(val hindiLabel: String, val englishLabel: String) {
    PENDING_APPROVAL("अनुमोदन लंबित", "Pending Approval"),
    APPROVED("स्वीकृत / सक्रिय", "Approved"),
    REJECTED("अस्वीकृत", "Rejected"),
    INACTIVE("निष्क्रिय", "Inactive");

    companion object {
        fun safeValueOf(raw: String?): AccountStatus {
            val normalized = raw?.trim()?.uppercase() ?: return PENDING_APPROVAL
            return entries.firstOrNull { it.name == normalized } ?: PENDING_APPROVAL
        }
    }
}

enum class StaffRole(val hindiLabel: String, val englishLabel: String) {
    SUPER_ADMIN("सुपर एडमिन (Super Admin)", "Super Admin"),
    ADMIN("एडमिन (Admin)", "Admin"),
    PRINCIPAL("प्राचार्य (Principal)", "Principal"),
    VICE_PRINCIPAL("उप-प्राचार्य (Vice Principal)", "Vice Principal"),
    WING_INCHARGE("विंग प्रभारी (Wing In-Charge)", "Wing In-Charge"),
    COUNSELOR("परामर्शदाता / मेंटर (Counselor / Mentor)", "School Counselor / Mentor"),
    CLASS_TEACHER("कक्षा शिक्षक (Class Teacher)", "Class Teacher"),
    TEACHER("शिक्षक (Teacher)", "Teacher"),
    COMPUTER_OPERATOR("कंप्यूटर ऑपरेटर (Computer Operator)", "Computer Operator"),
    REPORT_VIEWER("रिपोर्ट दर्शक (Report Viewer)", "Report Viewer"),
    STAFF("अन्य स्टाफ (Staff)", "Staff"),
    BUS_STAFF("बस स्टाफ (Bus Staff)", "Bus Staff"),
    BUS_INCHARGE("बस प्रभारी (Bus In-Charge)", "Bus In-Charge"),
    DRIVER("बस चालक (Driver)", "Driver"),
    CONDUCTOR("बस कंडक्टर (Conductor)", "Conductor"),
    STUDENT("विद्यार्थी (Student)", "Student"),
    PARENT("अभिभावक (Parent)", "Parent");

    val canEditOrDeleteStudents: Boolean
        get() = isAdminOrPrincipal

    val isAdminOrPrincipal: Boolean
        get() = this == SUPER_ADMIN || this == ADMIN || this == PRINCIPAL || this == VICE_PRINCIPAL

    val isWingIncharge: Boolean
        get() = this == WING_INCHARGE

    val isCounselor: Boolean
        get() = this == COUNSELOR

    val isClassTeacherRole: Boolean
        get() = this == CLASS_TEACHER

    val isTeacherOrHigher: Boolean
        get() = isAdminOrPrincipal || this == CLASS_TEACHER || this == TEACHER || this == COMPUTER_OPERATOR || this == WING_INCHARGE || this == COUNSELOR

    val isTransportCrew: Boolean
        get() = this == BUS_STAFF || this == BUS_INCHARGE || this == DRIVER || this == CONDUCTOR

    val isTransportStaff: Boolean
        get() = isTransportCrew

    val isStudentOrParent: Boolean
        get() = this == STUDENT || this == PARENT

    /**
     * Maps this staff role to the canonical attendance source role stored in Firestore
     * (`"Bus Staff"` for transport crew roles, `"Teacher"` for classroom teachers/admins).
     */
    fun toAttendanceSourceRole(): String =
        if (isTransportCrew) ATTENDANCE_SOURCE_BUS_STAFF else ATTENDANCE_SOURCE_TEACHER

    companion object {
        const val ATTENDANCE_SOURCE_TEACHER = "Teacher"
        const val ATTENDANCE_SOURCE_BUS_STAFF = "Bus Staff"

        fun safeValueOf(raw: String?): StaffRole {
            if (raw.isNullOrBlank()) return TEACHER
            com.example.util.DynamicRbacEngine.normalizeRoleKey(raw)?.let { return it }
            val normalized = raw.trim().uppercase().replace('-', '_').replace(' ', '_')
            return entries.firstOrNull { it.name == normalized } ?: TEACHER
        }

        val ASSIGNABLE_SCHOOL_ROLES: List<StaffRole> = listOf(
            CLASS_TEACHER,
            TEACHER,
            COUNSELOR,
            WING_INCHARGE,
            BUS_STAFF,
            BUS_INCHARGE,
            DRIVER,
            CONDUCTOR,
            COMPUTER_OPERATOR,
            REPORT_VIEWER,
            STAFF,
            VICE_PRINCIPAL,
            ADMIN,
            PRINCIPAL,
            SUPER_ADMIN
        )

        /**
         * Non-privileged roles that a new user may request during public self-registration.
         * Privileged roles (PRINCIPAL, ADMIN, SUPER_ADMIN, VICE_PRINCIPAL) can NEVER be self-selected
         * and can only be assigned by an existing Principal/Admin during or after approval.
         */
        val SELF_REGISTERABLE_ROLES: List<StaffRole> = listOf(
            TEACHER,
            COUNSELOR,
            BUS_STAFF,
            BUS_INCHARGE,
            DRIVER,
            CONDUCTOR,
            COMPUTER_OPERATOR,
            REPORT_VIEWER,
            STAFF,
            STUDENT,
            PARENT
        )

        fun clampSelfRegisterableRole(role: StaffRole): StaffRole =
            if (role in SELF_REGISTERABLE_ROLES) role else TEACHER
    }
}

enum class AttendanceLockStatus(val hindiLabel: String, val englishLabel: String) {
    DRAFT("ड्राफ्ट (संपादन योग्य)", "Draft"),
    SUBMITTED("सबमिट किया गया", "Submitted"),
    LOCKED("लॉक्ड (संपादन प्रतिबंधित)", "Locked"),
    ADMIN_EDITED("एडमिन द्वारा संशोधित (लॉक्ड)", "Admin Edited (Locked)");

    val isLockedForNonAdmin: Boolean
        get() = this == LOCKED || this == ADMIN_EDITED

    companion object {
        fun safeValueOf(raw: String?): AttendanceLockStatus {
            val cleaned = raw?.trim()?.uppercase() ?: return DRAFT
            return entries.firstOrNull { it.name == cleaned } ?: DRAFT
        }
    }
}

enum class BusTripType(val hindiLabel: String, val englishLabel: String, val eventCode: String) {
    MORNING_PICKUP("सुबह आगमन (Arrival / Morning Pickup)", "Arrival (Morning Pickup)", "ARRIVAL"),
    AFTERNOON_DROP("दोपहर प्रस्थान (Departure / Afternoon Drop)", "Departure (Afternoon Drop)", "DEPARTURE");

    companion object {
        fun safeValueOf(raw: String?): BusTripType {
            val norm = raw?.trim()?.uppercase() ?: return MORNING_PICKUP
            if (norm == "ARRIVAL") return MORNING_PICKUP
            if (norm == "DEPARTURE") return AFTERNOON_DROP
            return entries.firstOrNull { it.name == norm } ?: MORNING_PICKUP
        }
    }
}

enum class BusBoardingStatus(val hindiLabel: String, val englishLabel: String, val shortCode: String) {
    BOARDED("बस में चढ़े / उपस्थित", "Present / Boarded", "B"),
    ARRIVED_DROPPED("सुरक्षित पहुँचे / उतरे", "Arrived / Dropped", "✓"),
    ABSENT("अनुपस्थित / नहीं चढ़े", "Absent / Not Boarded", "A"),
    LATE("विलंबित (Late)", "Late", "L"),
    PARENT_PICKUP("अभिभावक साथ ले गए", "Parent Pickup", "PP"),
    LEFT_INDEPENDENTLY("स्वयं प्रस्थान", "Left Independently", "LI"),
    NOT_ASSIGNED_TO_BUS("बस आवंटित नहीं", "Not Assigned to Bus", "NA");

    val morningEnglish: String
        get() = when (this) {
            BOARDED -> "Present / Boarded"
            ARRIVED_DROPPED -> "Arrived School"
            ABSENT -> "Absent / Not Boarded"
            LATE -> "Late"
            PARENT_PICKUP -> "Parent Drop"
            LEFT_INDEPENDENTLY -> "Arrived Independently"
            NOT_ASSIGNED_TO_BUS -> "Not Assigned to Bus"
        }

    val afternoonEnglish: String
        get() = when (this) {
            BOARDED -> "Boarded for Departure"
            ARRIVED_DROPPED -> "Dropped Home"
            ABSENT -> "Absent / Not Boarded"
            LATE -> "Late Departure"
            PARENT_PICKUP -> "Parent Pickup"
            LEFT_INDEPENDENTLY -> "Left Independently"
            NOT_ASSIGNED_TO_BUS -> "Not Assigned to Bus"
        }

    fun shortLabel(tripType: BusTripType): String = when (this) {
        BOARDED -> if (tripType == BusTripType.MORNING_PICKUP) "चढ़े (Boarded)" else "प्रस्थान (Boarded)"
        ARRIVED_DROPPED -> if (tripType == BusTripType.MORNING_PICKUP) "पहुँचे (Arr)" else "उतरे (Drop)"
        ABSENT -> "अनुपस्थित (Absent)"
        LATE -> "विलंब (Late)"
        PARENT_PICKUP -> "अभिभावक पिकअप"
        LEFT_INDEPENDENTLY -> "स्वयं गए"
        NOT_ASSIGNED_TO_BUS -> "बस नहीं"
    }

    val countsAsBoardedOrPresent: Boolean
        get() = this == BOARDED || this == ARRIVED_DROPPED || this == LATE

    companion object {
        val ARRIVAL_OPTIONS: List<BusBoardingStatus> = listOf(
            BOARDED, ABSENT, LATE, ARRIVED_DROPPED, NOT_ASSIGNED_TO_BUS
        )

        val DEPARTURE_OPTIONS: List<BusBoardingStatus> = listOf(
            BOARDED, ABSENT, PARENT_PICKUP, LEFT_INDEPENDENTLY, ARRIVED_DROPPED, NOT_ASSIGNED_TO_BUS
        )

        fun optionsFor(tripType: BusTripType): List<BusBoardingStatus> =
            if (tripType == BusTripType.MORNING_PICKUP) ARRIVAL_OPTIONS else DEPARTURE_OPTIONS

        fun safeValueOf(raw: String?): BusBoardingStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: BOARDED
    }
}

enum class AttendanceStatus(val hindiLabel: String, val shortCode: String, val englishLabel: String) {
    PRESENT("उपस्थित", "P", "Present"),
    ABSENT("अनुपस्थित", "A", "Absent"),
    LEAVE("अवकाश", "L", "Leave"),
    APPROVED_LEAVE("स्वीकृत अवकाश", "AL", "Approved Leave"),
    SICK("बीमार", "S", "Sick");

    val isLeaveVariant: Boolean
        get() = this == LEAVE || this == APPROVED_LEAVE

    val isSickVariant: Boolean
        get() = this == SICK

    companion object {
        fun safeValueOf(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PRESENT
    }
}

enum class StudentGender(val hindiLabel: String) {
    MALE("बालक (Male)"),
    FEMALE("बालिका (Female)"),
    OTHER("अन्य (Other)");

    companion object {
        fun safeValueOf(raw: String?): StudentGender =
            entries.firstOrNull { it.name == raw } ?: MALE
    }
}

enum class StudentCategory(val label: String) {
    GEN("सामान्य (GEN)"),
    OBC("पिछड़ा वर्ग (OBC)"),
    SC("अनु. जाति (SC)"),
    ST("अनु. जनजाति (ST)"),
    EWS("EWS");

    companion object {
        fun safeValueOf(raw: String?): StudentCategory =
            entries.firstOrNull { it.name == raw } ?: GEN
    }
}

enum class MinorityCommunity(
    val canonicalValue: String,
    val hindiLabel: String,
    val englishLabel: String
) {
    NOT_APPLICABLE("Not Applicable", "लागू नहीं", "Not Applicable"),
    MUSLIM("Muslim", "मुस्लिम", "Muslim"),
    JAIN("Jain", "जैन", "Jain"),
    SIKH("Sikh", "सिख", "Sikh"),
    CHRISTIAN("Christian", "ईसाई", "Christian"),
    BUDDHIST("Buddhist", "बौद्ध", "Buddhist"),
    PARSI("Parsi", "पारसी", "Parsi"),
    OTHER_MINORITY("Other Minority", "अन्य अल्पसंख्यक", "Other Minority");

    val bilingualLabel: String
        get() = if (this == NOT_APPLICABLE) "$hindiLabel ($englishLabel)" else "$englishLabel / $hindiLabel"

    companion object {
        val SELECTABLE_COMMUNITIES: List<MinorityCommunity> = listOf(
            MUSLIM, JAIN, SIKH, CHRISTIAN, BUDDHIST, PARSI, OTHER_MINORITY
        )

        fun safeValueOf(raw: String?): MinorityCommunity {
            val cleaned = raw?.trim()?.lowercase() ?: return NOT_APPLICABLE
            if (cleaned.isBlank() || cleaned in setOf("na", "n/a", "none", "no", "नहीं", "लागू नहीं", "not applicable", "-")) {
                return NOT_APPLICABLE
            }
            return when {
                cleaned.contains("muslim") || cleaned.contains("islam") || cleaned.contains("मुस्लिम") || cleaned.contains("इस्लाम") || cleaned.contains("मुसलमान") -> MUSLIM
                cleaned.contains("jain") || cleaned.contains("जैन") -> JAIN
                cleaned.contains("sikh") || cleaned.contains("सिख") || cleaned.contains("सिक्ख") -> SIKH
                cleaned.contains("christian") || cleaned.contains("ईसाई") || cleaned.contains("क्रिश्चियन") -> CHRISTIAN
                cleaned.contains("buddhist") || cleaned.contains("buddh") || cleaned.contains("बौद्ध") -> BUDDHIST
                cleaned.contains("parsi") || cleaned.contains("zoroastrian") || cleaned.contains("पारसी") -> PARSI
                cleaned.contains("other") || cleaned.contains("अन्य") || cleaned.contains("minority") || cleaned.contains("अल्पसंख्यक") -> OTHER_MINORITY
                else -> entries.firstOrNull {
                    it.name.equals(cleaned, ignoreCase = true) ||
                        it.canonicalValue.equals(cleaned, ignoreCase = true)
                } ?: NOT_APPLICABLE
            }
        }

        fun parseYesNoFlag(raw: String?): Boolean {
            val c = raw?.trim()?.lowercase() ?: return false
            if (c.isBlank()) return false
            if (c in setOf("yes", "y", "true", "1", "हाँ", "हां", "ha", "haan", "minority", "अल्पसंख्यक")) return true
            return safeValueOf(c) != NOT_APPLICABLE
        }
    }
}

enum class TransportMode(val hindiLabel: String) {
    SCHOOL_BUS("स्कूल बस"),
    SELF("स्वयं / अभिभावक"),
    PRIVATE_VAN("प्राइवेट वैन"),
    WALKING("पैदल");

    companion object {
        fun safeValueOf(raw: String?): TransportMode =
            entries.firstOrNull { it.name == raw } ?: SCHOOL_BUS
    }
}

enum class UdiseStatus(val hindiLabel: String, val englishLabel: String) {
    IMPORTED("इम्पोर्टेड (Imported)", "Imported"),
    PROFILE_INCOMPLETE("प्रोफ़ाइल अपूर्ण (Profile Incomplete)", "Profile Incomplete"),
    COMPLETED("पूर्ण (Completed)", "Completed");

    companion object {
        fun safeValueOf(raw: String?): UdiseStatus {
            val cleaned = raw?.trim()?.uppercase()?.replace(" ", "_") ?: ""
            return when {
                cleaned == "COMPLETED" || cleaned.contains("COMPLETE") && !cleaned.contains("INCOMPLETE") -> COMPLETED
                cleaned == "IMPORTED" || cleaned.contains("IMPORT") -> IMPORTED
                cleaned == "PROFILE_INCOMPLETE" || cleaned.contains("INCOMPLETE") || cleaned.contains("PENDING") -> PROFILE_INCOMPLETE
                else -> PROFILE_INCOMPLETE
            }
        }
    }
}

enum class EduPortalStatus(val hindiLabel: String, val englishLabel: String) {
    MAPPED("मैप्ड (Mapped)", "Mapped"),
    TC("टी.सी. (TC)", "TC"),
    UNMAPPED("अनमॅप्ड (Unmapped)", "Unmapped");

    companion object {
        fun safeValueOf(raw: String?): EduPortalStatus {
            val cleaned = raw?.trim()?.uppercase() ?: ""
            return when {
                cleaned == "MAPPED" -> MAPPED
                cleaned == "TC" || cleaned.contains("TRANSFER") -> TC
                cleaned == "UNMAPPED" || cleaned.contains("UNMAP") -> UNMAPPED
                else -> UNMAPPED
            }
        }
    }
}

enum class DocumentType(val hindiLabel: String, val englishLabel: String) {
    AADHAAR_CARD("आधार कार्ड", "Aadhaar Card"),
    PREVIOUS_MARKSHEET("पिछले वर्ष की मार्कशीट", "Previous Year Marksheet"),
    SAMAGRA_CARD("समग्र आईडी कार्ड", "Samagra Card"),
    BIRTH_CERTIFICATE("जन्म प्रमाण पत्र", "Birth Certificate"),
    TRANSFER_CERTIFICATE("टी.सी. (TC)", "Transfer Certificate"),
    CASTE_CERTIFICATE("जाति प्रमाण पत्र", "Caste Certificate"),
    OTHER("अन्य दस्तावेज़", "Other Document");

    companion object {
        fun safeValueOf(raw: String?): DocumentType =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class MissingFieldFilter(
    val hindiTitle: String,
    val englishSubtitle: String,
    val shortBadgeLabel: String,
    val isCritical: Boolean
) {
    MISSING_AADHAAR("आधार नंबर नहीं", "Missing Aadhaar", "आधार नहीं", true),
    MISSING_MOBILE("मोबाइल नंबर नहीं", "Missing Mobile", "मोबाइल नहीं", true),
    MISSING_SAMAGRA("समग्र आईडी नहीं", "Missing Samagra ID", "समग्र ID नहीं", true),
    MISSING_APAAR("APAAR ID नहीं", "Missing APAAR ID", "APAAR नहीं", true),
    MISSING_PEN("PEN नंबर नहीं", "Missing PEN Number", "PEN नहीं", true),
    MISSING_EMAIL("ईमेल आईडी नहीं", "Missing Email", "ईमेल नहीं", true),
    UDISE_INCOMPLETE("UDISE अपूर्ण", "UDISE Not Completed", "UDISE अपूर्ण", false),
    EDU_PORTAL_UNMAPPED("Portal 3.0 Unmapped", "Edu Portal Unmapped", "Portal Unmapped", false),
    MISSING_BLOOD_GROUP("ब्लड ग्रुप नहीं", "Missing Blood Group", "ब्लड ग्रुप नहीं", false),
    MISSING_BUS_ROUTE("बस रूट नहीं", "Missing Bus Route", "बस रूट नहीं", false),
    MISSING_PHOTO("विद्यार्थी फोटो नहीं", "Missing Student Photo", "फोटो नहीं", false),
    MISSING_PARENTS_PHOTO("माता-पिता फोटो नहीं", "Missing Parents Photo", "पेरेंट्स फोटो नहीं", false),
    MISSING_DOCUMENTS("दस्तावेज़ अपलोड नहीं", "No Documents", "दस्तावेज़ नहीं", false);

    fun matches(student: Student): Boolean = when (this) {
        MISSING_AADHAAR -> student.aadhaarNumber.isBlank()
        MISSING_MOBILE -> student.mobileNumber.isBlank()
        MISSING_SAMAGRA -> student.samagraId.isBlank()
        MISSING_APAAR -> student.apaarId.isBlank()
        MISSING_PEN -> student.penNumber.isBlank()
        MISSING_EMAIL -> student.email.isBlank()
        UDISE_INCOMPLETE -> UdiseStatus.safeValueOf(student.udiseStatus) != UdiseStatus.COMPLETED
        EDU_PORTAL_UNMAPPED -> EduPortalStatus.safeValueOf(student.eduPortalStatus) == EduPortalStatus.UNMAPPED
        MISSING_BLOOD_GROUP -> student.bloodGroup.isBlank()
        MISSING_BUS_ROUTE -> student.transportMode == TransportMode.SCHOOL_BUS.name && student.busRouteNo.isBlank()
        MISSING_PHOTO -> student.photoBase64.isBlank() && student.studentPhotoUrl.isBlank()
        MISSING_PARENTS_PHOTO -> student.parentsPhotoBase64.isBlank() && student.parentsPhotoUrl.isBlank()
        MISSING_DOCUMENTS -> student.documentCount <= 0L &&
            student.aadhaarCardDocRef.isBlank() &&
            student.previousMarksheetDocRef.isBlank() &&
            student.documentRefs.isEmpty()
    }

    companion object {
        val PRIMARY_CRITICAL_FILTERS: List<MissingFieldFilter> = listOf(
            MISSING_AADHAAR,
            MISSING_MOBILE,
            MISSING_SAMAGRA
        )
    }
}

data class StudentMissingInfoItem(
    val student: Student,
    val missingFields: List<MissingFieldFilter>,
    val missingCriticalFields: List<MissingFieldFilter>,
    val completenessPercent: Int
) {
    val hasPrimaryCriticalMissing: Boolean
        get() = missingCriticalFields.any { it in MissingFieldFilter.PRIMARY_CRITICAL_FILTERS }
}

data class MissingInfoScanReport(
    val totalScanned: Int = 0,
    val studentsWithAnyMissing: Int = 0,
    val studentsWithCriticalMissing: Int = 0,
    val completeStudentsCount: Int = 0,
    val fieldCounts: Map<MissingFieldFilter, Int> = emptyMap(),
    val items: List<StudentMissingInfoItem> = emptyList(),
    val scannedAtMillis: Long = 0L
) {
    val overallCompletenessPercent: Int
        get() = if (totalScanned <= 0) 100 else ((completeStudentsCount * 100) / totalScanned)
}

@Keep
@IgnoreExtraProperties
data class SchoolSettings(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val roleByUid: Map<String, String> = emptyMap(),
    val authorizedEmails: List<String> = emptyList(),
    val roleByEmail: Map<String, String> = emptyMap(),
    val schoolName: String = SCHOOL_FULL_NAME_HI,
    val schoolAddress: String = SCHOOL_ADDRESS_HI,
    val academicSession: String = "2026-27",
    val schoolId: String = DEFAULT_SCHOOL_ID,
    val adminNotificationEmails: List<String> = emptyList(),
    val teacherCanAddStudent: Boolean = true,
    val teacherCanDeleteStudent: Boolean = false,
    val teacherCanEditBasicInfo: Boolean = true,
    val teacherCanEditContactAddress: Boolean = true,
    val teacherCanEditGovernmentIds: Boolean = false,
    val teacherCanEditAcademicTransport: Boolean = true,
    val teacherCanUploadPhotoDocs: Boolean = true,
    val teacherCanMarkAttendance: Boolean = true,
    val teacherCanExportReports: Boolean = true,
    val teacherCanSendWhatsApp: Boolean = true,
    val teacherCanTrackLocation: Boolean = true,
    val staffCanViewStudents: Boolean = true,
    val staffCanEditContact: Boolean = false,
    val staffCanSendWhatsApp: Boolean = false,
    val staffCanTrackLocation: Boolean = true,
    val studentParentCanViewAttendance: Boolean = true,
    val studentParentCanShareLocation: Boolean = true,
    val studentParentCanEditContact: Boolean = false,
    val teacherCanViewDocuments: Boolean = true,
    val teacherCanUploadDocuments: Boolean = true,
    val teacherCanDeleteDocuments: Boolean = false,
    val studentCanViewDocuments: Boolean = true,
    val studentCanUploadDocuments: Boolean = false,
    val studentCanDeleteDocuments: Boolean = false,
    val staffCanViewDocuments: Boolean = false,
    val staffCanUploadDocuments: Boolean = false,
    val staffCanDeleteDocuments: Boolean = false,
    val restrictedDocTypesForStudents: List<String> = listOf(
        DocumentType.AADHAAR_CARD.name,
        DocumentType.CASTE_CERTIFICATE.name
    ),
    val restrictedDocTypesForTeachers: List<String> = emptyList(),
    val customClasses: List<String> = emptyList(),
    val customSections: List<String> = emptyList(),
    val classSectionsMap: Map<String, List<String>> = emptyMap(),
    val classWhatsAppGroups: Map<String, String> = emptyMap(),
    val lowAttendanceThresholdPercent: Double = 70.0,
    val watchAttendanceThresholdPercent: Double = 80.0,
    val goodAttendanceThresholdPercent: Double = 90.0,
    val excludeApprovedLeaveFromDenominator: Boolean = false,
    val holidayDatesIso: List<String> = emptyList(),
    val noticeFollowUpCooldownDays: Int = 7,
    val birthdayAutoRemindersEnabled: Boolean = true,
    val birthdayPosterApprovalRequired: Boolean = false,
    // Centralized Dynamic Role & Permission Management (Super Admin controlled)
    val rolePermissionsMatrix: Map<String, Map<String, Boolean>> = emptyMap(),
    val userPermissionOverrides: Map<String, Map<String, Boolean>> = emptyMap(),
    val documentRbacMatrix: Map<String, Map<String, Boolean>> = emptyMap(),
    val principalAppointments: List<Map<String, Any>> = emptyList(),
    val vicePrincipalAppointments: List<Map<String, Any>> = emptyList(),
    // MP Board / RSKMP Grading Bands (editable by Super Admin)
    val mpBoardGradingBands: List<Map<String, Any>> = emptyList(),
    // School-wide default theme & Super Admin task notification master switch
    val defaultSchoolTheme: String = "CLASSIC_LIGHT",
    val superAdminNotificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedPrincipalAppointments: List<com.example.util.PrincipalAppointmentRecord>
        get() = principalAppointments
            .map { com.example.util.PrincipalAppointmentRecord.fromMap(it) }
            .sortedByDescending { it.appointedAtMillis }

    val parsedVicePrincipalAppointments: List<com.example.util.VicePrincipalAppointmentRecord>
        get() = vicePrincipalAppointments
            .map { com.example.util.VicePrincipalAppointmentRecord.fromMap(it) }
            .sortedByDescending { it.appointedAtMillis }

    val parsedMpBoardGradingBands: List<MpBoardGradeBand>
        get() = mpBoardGradingBands
            .map { MpBoardGradeBand.fromMap(it) }
            .takeIf { it.isNotEmpty() }
            ?: com.example.util.MpBoardRubricEngine.DEFAULT_MP_BOARD_BANDS

    fun roleForUser(uid: String, email: String = ""): StaffRole {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isNotBlank() && com.example.util.DynamicRbacEngine.isVerifiedOwnerEmail(cleanEmail)) {
            return StaffRole.SUPER_ADMIN
        }
        val cleanUid = uid.trim()
        if (cleanUid.isNotBlank()) {
            roleByUid[cleanUid]?.takeIf { it.isNotBlank() }?.let { return StaffRole.safeValueOf(it) }
            if (cleanUid == ownerId) return StaffRole.SUPER_ADMIN
        }
        if (cleanEmail.isNotBlank()) {
            roleByEmail[cleanEmail]?.takeIf { it.isNotBlank() }?.let { return StaffRole.safeValueOf(it) }
        }
        return StaffRole.TEACHER
    }

    val effectiveClasses: List<String>
        get() = customClasses.filter { it.isNotBlank() }.ifEmpty { SCHOOL_CLASSES }

    val effectiveSections: List<String>
        get() = (customSections.map { it.trim().uppercase() }.filter { it.isNotBlank() } + SCHOOL_SECTIONS)
            .distinct()
            .sorted()

    /**
     * Returns the actual sections available for a specific [className], keeping each class's
     * sections independent (e.g., Class 6 Section E vs Class 7 Section E). Combines explicit
     * per-class configured sections from [classSectionsMap] and any sections discovered on
     * existing [students] of that class, falling back to [effectiveSections] if none are configured yet.
     */
    fun effectiveSectionsForClass(
        className: String,
        students: List<Student> = emptyList()
    ): List<String> {
        val cleanClass = className.trim()
        if (cleanClass.isBlank()) return effectiveSections
        val configured = classSectionsMap.entries
            .firstOrNull { it.key.trim().equals(cleanClass, ignoreCase = true) }
            ?.value
            .orEmpty()
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() }
        val fromStudents = students
            .filter { it.className.trim().equals(cleanClass, ignoreCase = true) }
            .map { it.section.trim().uppercase() }
            .filter { it.isNotBlank() }
        val combined = (configured + fromStudents).distinct().sorted()
        return combined.ifEmpty { effectiveSections }
    }
}

@Keep
@IgnoreExtraProperties
data class StaffProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ownerId: String = "",
    val staffUniqueId: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = StaffRole.TEACHER.name,
    val designation: String = "",
    val assignedClass: String = "",
    val assignedSection: String = "",
    val dateOfBirth: String = "",
    val mobileNumber: String = "",
    val photoBase64: String = "",
    val photoThumbnailBase64: String = "",
    val photoURL: String = "",
    val preferredTheme: String = "",
    val preferredZoomScale: Double? = null,
    val accountStatus: String = AccountStatus.APPROVED.name,
    val employeeId: String = "",
    val assignedClasses: List<String> = emptyList(),
    val assignedSections: List<String> = emptyList(),
    @get:PropertyName("class_ids") @PropertyName("class_ids") val classIds: List<String> = emptyList(),
    @get:PropertyName("section_ids") @PropertyName("section_ids") val sectionIds: List<String> = emptyList(),
    val assignedSubjects: List<String> = emptyList(),
    val classTeacherClass: String = "",
    val classTeacherSection: String = "",
    val assignedBusRoutes: List<String> = emptyList(),
    val responsibilities: String = "",
    val canMarkAttendance: Boolean = true,
    val canAccessStudents: Boolean = true,
    val linkedStudentIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedUniqueId: String
        get() = staffUniqueId.trim().uppercase().ifBlank {
            generateUniqueId(StaffRole.safeValueOf(role), userId.ifBlank { id })
        }

    val resolvedAccountStatus: AccountStatus
        get() = AccountStatus.safeValueOf(accountStatus.ifBlank { AccountStatus.APPROVED.name })

    val roleEnum: StaffRole
        get() = StaffRole.safeValueOf(role)

    val accountStatusEnum: AccountStatus
        get() = resolvedAccountStatus

    val uniqueStaffId: String
        get() = resolvedUniqueId

    companion object {
        fun rolePrefix(role: StaffRole): String = when (role) {
            StaffRole.SUPER_ADMIN -> "SUP"
            StaffRole.PRINCIPAL -> "PRN"
            StaffRole.VICE_PRINCIPAL -> "VPN"
            StaffRole.WING_INCHARGE -> "WIC"
            StaffRole.COUNSELOR -> "CNS"
            StaffRole.ADMIN -> "ADM"
            StaffRole.CLASS_TEACHER -> "CTR"
            StaffRole.TEACHER -> "TCH"
            StaffRole.COMPUTER_OPERATOR -> "COP"
            StaffRole.REPORT_VIEWER -> "RPV"
            StaffRole.BUS_STAFF -> "BST"
            StaffRole.BUS_INCHARGE -> "BUS"
            StaffRole.DRIVER -> "DRV"
            StaffRole.CONDUCTOR -> "CND"
            StaffRole.STAFF -> "STF"
            StaffRole.STUDENT -> "STU"
            StaffRole.PARENT -> "PRT"
        }

        /**
         * Generates a deterministic, human-readable Unique Staff ID (e.g., TCH-4821, DRV-2190)
         * so Principals and Admins never need to memorize or type raw Firebase Auth UIDs.
         */
        fun generateUniqueId(role: StaffRole, seed: String): String {
            val cleaned = seed.trim()
            if (cleaned.isBlank()) return "${rolePrefix(role)}-1001"
            var hash = 2166136261L
            for (ch in cleaned) {
                hash = (hash xor ch.code.toLong()) * 16777619L
            }
            val code = ((hash and 0x7FFFFFFFL) % 9000L + 1000L).toInt()
            return "${rolePrefix(role)}-$code"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class RegisteredUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ownerId: String = "",
    val fullName: String = "",
    val email: String = "",
    val mobileNumber: String = "",
    val role: String = StaffRole.TEACHER.name,
    val designation: String = "",
    val assignedClass: String = "",
    val assignedSection: String = "",
    val busRouteNo: String = "",
    val passwordSalt: String = "",
    val passwordHash: String = "",
    val linkedAuthUid: String = "",
    val active: Boolean = true,
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val staffRole: StaffRole
        get() = StaffRole.safeValueOf(role)

    val isLinkedToAuth: Boolean
        get() = linkedAuthUid.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class Student(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val scholarNo: String = "",
    val rollNo: String = "",
    val name: String = "",
    val fatherName: String = "",
    val motherName: String = "",
    val dateOfBirth: String = "",
    val gender: String = StudentGender.MALE.name,
    val category: String = StudentCategory.GEN.name,
    @get:PropertyName("isMinority")
    @PropertyName("isMinority")
    val isMinority: Boolean = false,
    val minorityCommunity: String = "",
    val bloodGroup: String = "",
    val className: String = "1",
    val section: String = "A",
    val busRouteNo: String = "",
    val busStopName: String = "",
    val transportMode: String = TransportMode.SCHOOL_BUS.name,
    val previousSchool: String = "",
    val mobileNumber: String = "",
    val alternateMobile: String = "",
    val email: String = "",
    val villageName: String = "",
    val address: String = "",
    val aadhaarNumber: String = "",
    val penNumber: String = "",
    val samagraId: String = "",
    val apaarId: String = "",
    val udiseStatus: String = UdiseStatus.PROFILE_INCOMPLETE.name,
    val eduPortalStatus: String = EduPortalStatus.UNMAPPED.name,
    val photoBase64: String = "",
    val photoThumbnailBase64: String = "",
    val parentsPhotoBase64: String = "",
    val studentPhotoUrl: String = "",
    val parentsPhotoUrl: String = "",
    val aadhaarCardDocRef: String = "",
    val previousMarksheetDocRef: String = "",
    val documentRefs: Map<String, String> = emptyMap(),
    val documentCount: Long = 0L,
    val linkedParentUids: List<String> = emptyList(),
    val linkedStudentUid: String = "",
    val admissionDateIso: String = "",
    val struckOffDateIso: String = "",
    val authorizedPickupGuardians: List<String> = emptyList(),
    val updatedByUid: String = "",
    val updatedByName: String = "",
    @get:com.google.firebase.firestore.Exclude
    val extraPhoneCandidates: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val transportModeEnum: TransportMode
        get() = TransportMode.safeValueOf(transportMode)

    val effectiveMinorityCommunity: MinorityCommunity
        get() {
            val parsed = MinorityCommunity.safeValueOf(minorityCommunity)
            return when {
                isMinority && parsed != MinorityCommunity.NOT_APPLICABLE -> parsed
                isMinority -> MinorityCommunity.OTHER_MINORITY
                else -> MinorityCommunity.NOT_APPLICABLE
            }
        }

    val isMinorityEffective: Boolean
        get() = isMinority

    val minorityShortBadge: String
        get() = if (isMinorityEffective) {
            "अल्पसंख्यक: ${effectiveMinorityCommunity.englishLabel}"
        } else {
            "नहीं"
        }

    val minorityFullDisplay: String
        get() = if (isMinorityEffective) {
            "हाँ (Yes) • ${effectiveMinorityCommunity.bilingualLabel}"
        } else {
            "नहीं (No)"
        }

    companion object {
        private val FALLBACK_PHONE_FIELD_KEYS = listOf(
            "whatsappNumber",
            "mobile",
            "phone",
            "fatherMobile",
            "parentPhone",
            "contactNumber"
        )

        fun fromSnapshot(snap: com.google.firebase.firestore.DocumentSnapshot?): Student? {
            if (snap == null || !snap.exists()) return null
            val base = snap.toObject(
                Student::class.java,
                com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return null
            val extras = FALLBACK_PHONE_FIELD_KEYS.mapNotNull { key ->
                snap.get(key)?.toString()?.trim()?.takeIf { it.isNotBlank() }
            }.distinct()
            return if (extras.isEmpty()) base else base.copy(extraPhoneCandidates = extras)
        }

        fun fromQuerySnapshot(snapshot: com.google.firebase.firestore.QuerySnapshot?): List<Student> {
            if (snapshot == null) return emptyList()
            return snapshot.documents.mapNotNull { fromSnapshot(it) }
        }
    }
}

@Keep
@IgnoreExtraProperties
data class StudentDocument(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val studentId: String = "",
    val studentName: String = "",
    val docType: String = DocumentType.AADHAAR_CARD.name,
    val title: String = "",
    val fileName: String = "",
    val mimeType: String = "image/jpeg",
    val fileSizeBytes: Long = 0L,
    val contentBase64: String = "",
    val uploadedByUid: String = "",
    val uploadedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val dateIso: String = "",
    val className: String = "",
    val section: String = "",
    val totalStudents: Long = 0L,
    val presentCount: Long = 0L,
    val absentCount: Long = 0L,
    val leaveCount: Long = 0L,
    val entries: Map<String, String> = emptyMap(),
    val markedByUid: String = "",
    val markedByName: String = "",
    val markedByRole: String = StaffRole.TEACHER.name,
    val markedBy: String = "",
    val role: String = "",
    val lockStatus: String = AttendanceLockStatus.DRAFT.name,
    val lockedByUid: String = "",
    val lockedByName: String = "",
    val lockedAtMillis: Long = 0L,
    val lastEditedByUid: String = "",
    val lastEditedByName: String = "",
    val lastEditReason: String = "",
    // Attendance Approval Workflow & Server-Sync Tracking (backward-compatible defaults)
    val approvalStatus: String = "",
    val autoApproved: Boolean = false,
    val submittedAtMillis: Long = 0L,
    val syncStatus: String = "SYNCED",
    val approvedByUid: String = "",
    val approvedByName: String = "",
    val approvedByRole: String = "",
    val approvedAtMillis: Long = 0L,
    val approvalRemark: String = "",
    val academicYear: String = "",
    val approvalHistory: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedMarkedByUid: String
        get() = markedBy.ifBlank { markedByUid }

    val resolvedAttendanceSourceRole: String
        get() = role.trim().ifBlank {
            StaffRole.safeValueOf(markedByRole).toAttendanceSourceRole()
        }

    val resolvedLockStatus: AttendanceLockStatus
        get() = AttendanceLockStatus.safeValueOf(lockStatus)

    val isLocked: Boolean
        get() = resolvedLockStatus.isLockedForNonAdmin

    val resolvedApprovalStatus: com.example.util.AttendanceApprovalStatus
        get() = com.example.util.AttendanceApprovalEngine.resolveApprovalStatus(this)

    val parsedApprovalHistory: List<com.example.util.AttendanceApprovalHistoryEntry>
        get() = approvalHistory
            .map { com.example.util.AttendanceApprovalHistoryEntry.fromMap(it) }
            .sortedByDescending { it.timestampMillis }
}

@Keep
@IgnoreExtraProperties
data class LocationCheckIn(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val userId: String = "",
    val subjectName: String = "",
    val subjectRole: String = StaffRole.TEACHER.name,
    val className: String = "",
    val section: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val addressNote: String = "",
    val capturedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BusRoute(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val routeNo: String = "",
    val routeName: String = "",
    val busNumber: String = "",
    val stops: String = "",
    val routeWaypoints: List<String> = emptyList(),
    val driverName: String = "",
    val driverMobile: String = "",
    val driverUid: String = "",
    val driverStaffId: String = "",
    val conductorName: String = "",
    val conductorMobile: String = "",
    val conductorUid: String = "",
    val conductorStaffId: String = "",
    val inchargeTeacherName: String = "",
    val inchargeTeacherMobile: String = "",
    val inchargeTeacherUid: String = "",
    val inchargeTeacherStaffId: String = "",
    val inchargeTeacher2Name: String = "",
    val inchargeTeacher2Mobile: String = "",
    val inchargeTeacher2Uid: String = "",
    val inchargeTeacher2StaffId: String = "",
    val busId: String = "",
    val busName: String = "",
    val busCapacity: Int = 0,
    val busType: String = "",
    val fitnessExpiry: String = "",
    val insuranceExpiry: String = "",
    val permitExpiry: String = "",
    val gpsTrackingId: String = "",
    val routeDescription: String = "",
    val startingPoint: String = "",
    val destination: String = "",
    val estimatedDistance: String = "",
    val estimatedTravelTime: String = "",
    val stopTimings: List<String> = emptyList(),
    val effectiveFromDate: String = "",
    val effectiveToDate: String = "",
    val remarks: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isInchargeTeacher(uid: String, staffUniqueId: String = ""): Boolean {
        val uidMatch = uid.isNotBlank() && (inchargeTeacherUid == uid || inchargeTeacher2Uid == uid)
        val normStaffId = staffUniqueId.trim()
        val staffIdMatch = normStaffId.isNotBlank() && (
            inchargeTeacherStaffId.equals(normStaffId, ignoreCase = true) ||
                inchargeTeacher2StaffId.equals(normStaffId, ignoreCase = true)
            )
        return uidMatch || staffIdMatch
    }

    fun isAssignedCrew(uid: String, staffUniqueId: String = ""): Boolean {
        val uidMatch = uid.isNotBlank() && (driverUid == uid || conductorUid == uid)
        val normStaffId = staffUniqueId.trim()
        val staffIdMatch = normStaffId.isNotBlank() && (
            driverStaffId.equals(normStaffId, ignoreCase = true) ||
                conductorStaffId.equals(normStaffId, ignoreCase = true)
            )
        return uidMatch || staffIdMatch
    }

    val assignedInchargeTeacherCount: Int
        get() = listOf(inchargeTeacherName, inchargeTeacher2Name).count { it.isNotBlank() }

    val primaryAvailableInchargeMobile: String
        get() = inchargeTeacherMobile.ifBlank { inchargeTeacher2Mobile }

    val allInchargeMobiles: List<String>
        get() = listOf(inchargeTeacherMobile.trim(), inchargeTeacher2Mobile.trim())
            .filter { it.isNotBlank() }
            .distinct()

    val inchargeTeachersSummary: String
        get() = buildList {
            if (inchargeTeacherName.isNotBlank()) {
                add(
                    if (inchargeTeacherMobile.isNotBlank()) "$inchargeTeacherName ($inchargeTeacherMobile)"
                    else inchargeTeacherName
                )
            }
            if (inchargeTeacher2Name.isNotBlank()) {
                add(
                    if (inchargeTeacher2Mobile.isNotBlank()) "$inchargeTeacher2Name ($inchargeTeacher2Mobile)"
                    else inchargeTeacher2Name
                )
            }
        }.joinToString(" | ").ifBlank { "अनिर्धारित" }
}

data class RouteWaypoint(
    val label: String,
    val latitude: Double,
    val longitude: Double
)

@Keep
@IgnoreExtraProperties
data class BusLiveLocation(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val routeId: String = "",
    val routeNo: String = "",
    val busNumber: String = "",
    val driverName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val speedKmh: Double = 0.0,
    val bearing: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val statusNote: String = "",
    val updatedByUid: String = "",
    val updatedByName: String = "",
    val updatedByRole: String = StaffRole.DRIVER.name,
    val capturedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class GpsTrackingMode(val hindiLabel: String, val englishLabel: String) {
    HARDWARE_GPS_API("हार्डवेयर GPS डिवाइस / API", "Hardware GPS Device / API"),
    DRIVER_MOBILE_GPS("ड्राइवर मोबाइल ऐप GPS", "Driver Mobile App GPS");

    companion object {
        fun safeValueOf(raw: String?): GpsTrackingMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: DRIVER_MOBILE_GPS
    }
}

/**
 * GPS Hardware / Driver Mobile device binding for a school bus route stored in Firestore (`bus_gps_devices/{routeId}`).
 */
@Keep
@IgnoreExtraProperties
data class BusGpsDevice(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val routeId: String = "",
    val routeNo: String = "",
    val routeName: String = "",
    val busNumber: String = "",
    val deviceIdOrImei: String = "",
    val simOrProvider: String = "",
    val trackingMode: String = GpsTrackingMode.DRIVER_MOBILE_GPS.name,
    val webhookOrApiEndpoint: String = "",
    val active: Boolean = true,
    val verifiedLive: Boolean = false,
    val signalStrength: String = "उत्कृष्ट (Excellent)",
    val lastLatitude: Double = 0.0,
    val lastLongitude: Double = 0.0,
    val lastVerifiedAtMillis: Long = 0L,
    val configuredByUid: String = "",
    val configuredByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val trackingModeEnum: GpsTrackingMode
        get() = GpsTrackingMode.safeValueOf(trackingMode)

    val isActivelyWorking: Boolean
        get() = active && verifiedLive && deviceIdOrImei.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class TransportAttendanceRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val dateIso: String = "",
    val routeId: String = "",
    val routeNo: String = "",
    val busNumber: String = "",
    val tripType: String = BusTripType.MORNING_PICKUP.name,
    val attendanceEvent: String = "",
    val totalStudents: Long = 0L,
    val boardedCount: Long = 0L,
    val arrivedDroppedCount: Long = 0L,
    val absentCount: Long = 0L,
    val entries: Map<String, String> = emptyMap(),
    val entryTimestamps: Map<String, String> = emptyMap(),
    val entryRemarks: Map<String, String> = emptyMap(),
    val markedByUid: String = "",
    val markedByName: String = "",
    val markedByRole: String = StaffRole.BUS_STAFF.name,
    val markedBy: String = "",
    val role: String = "",
    val lockStatus: String = AttendanceLockStatus.DRAFT.name,
    val lockedByUid: String = "",
    val lockedByName: String = "",
    val lockedAtMillis: Long = 0L,
    val gpsLat: Double = 0.0,
    val gpsLng: Double = 0.0,
    val lastEditedByUid: String = "",
    val lastEditedByName: String = "",
    val lastEditReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedMarkedByUid: String
        get() = markedBy.ifBlank { markedByUid }

    val resolvedAttendanceSourceRole: String
        get() = role.trim().ifBlank { StaffRole.ATTENDANCE_SOURCE_BUS_STAFF }

    val resolvedTripType: BusTripType
        get() = BusTripType.safeValueOf(tripType)

    val resolvedEventCode: String
        get() = attendanceEvent.trim().uppercase().ifBlank { resolvedTripType.eventCode }

    val resolvedLockStatus: AttendanceLockStatus
        get() = AttendanceLockStatus.safeValueOf(lockStatus)

    val isLocked: Boolean
        get() = resolvedLockStatus.isLockedForNonAdmin
}

data class ClassSectionAttendanceSummary(
    val className: String,
    val section: String,
    val totalStudents: Int,
    val presentCount: Int,
    val absentCount: Int,
    val leaveCount: Int,
    val attendanceMarked: Boolean,
    val markedByName: String,
    val markedByRole: String,
    val record: AttendanceRecord?,
    val markedByUid: String = "",
    val attendanceSourceRole: String = ""
) {
    val presentPercent: Double
        get() = if (totalStudents > 0 && attendanceMarked) (presentCount * 100.0) / totalStudents else 0.0

    val absentPercent: Double
        get() = if (totalStudents > 0 && attendanceMarked) ((absentCount + leaveCount) * 100.0) / totalStudents else 0.0
}

data class OverallAttendanceSummary(
    val dateIso: String,
    val totalEnrolled: Int,
    val totalMarkedStudents: Int,
    val totalPresent: Int,
    val totalAbsent: Int,
    val totalLeave: Int,
    val markedSectionsCount: Int,
    val totalSectionsCount: Int,
    val classSummaries: List<ClassSectionAttendanceSummary>
) {
    val presentPercent: Double
        get() = if (totalMarkedStudents > 0) (totalPresent * 100.0) / totalMarkedStudents else 0.0

    val absentPercent: Double
        get() = if (totalMarkedStudents > 0) ((totalAbsent + totalLeave) * 100.0) / totalMarkedStudents else 0.0

    val unmarkedSections: List<ClassSectionAttendanceSummary>
        get() = classSummaries.filter { !it.attendanceMarked }
}

data class ClassAggregatedAttendance(
    val className: String,
    val sectionsCount: Int,
    val markedSectionsCount: Int,
    val totalStudents: Int,
    val markedStudents: Int,
    val presentCount: Int,
    val absentCount: Int,
    val leaveCount: Int,
    val sections: List<ClassSectionAttendanceSummary>
) {
    val isFullyMarked: Boolean
        get() = sectionsCount > 0 && markedSectionsCount >= sectionsCount

    val hasAnyMarked: Boolean
        get() = markedSectionsCount > 0 && markedStudents > 0

    val presentPercent: Double
        get() = if (hasAnyMarked) (presentCount * 100.0) / markedStudents else 0.0

    val absentPercent: Double
        get() = if (hasAnyMarked) ((absentCount + leaveCount) * 100.0) / markedStudents else 0.0
}

data class DailyAttendanceTrendPoint(
    val dateIso: String,
    val shortLabel: String,
    val presentPercent: Double,
    val totalMarkedStudents: Int,
    val hasData: Boolean
)

data class CalendarDaySummary(
    val dateIso: String,
    val presentPercent: Double,
    val totalMarkedStudents: Int,
    val presentCount: Int,
    val absentCount: Int,
    val leaveCount: Int,
    val markedSectionsCount: Int,
    val hasData: Boolean
)

data class PrincipalDashboardAnalytics(
    val dateIso: String = "",
    val classAggregates: List<ClassAggregatedAttendance> = emptyList(),
    val sevenDayTrend: List<DailyAttendanceTrendPoint> = emptyList(),
    val calendarDaySummaries: Map<String, CalendarDaySummary> = emptyMap(),
    val highestClass: ClassAggregatedAttendance? = null,
    val lowestClass: ClassAggregatedAttendance? = null,
    val lowAttendanceClassesCount: Int = 0,
    val averageClassPresentPercent: Double = 0.0
)

data class EffectivePermissions(
    val activeRole: StaffRole = StaffRole.TEACHER,
    val actingAsPrincipal: Boolean,
    val canAddStudent: Boolean,
    val canDeleteStudent: Boolean,
    val canEditBasicInfo: Boolean,
    val canEditContactAddress: Boolean,
    val canEditGovernmentIds: Boolean,
    val canEditAcademicTransport: Boolean,
    val canUploadPhotoDocs: Boolean,
    val canMarkAttendance: Boolean,
    val canExportReports: Boolean,
    val canManagePermissions: Boolean,
    val canSendWhatsApp: Boolean = false,
    val canTrackLocation: Boolean = false,
    val canShareOwnLocation: Boolean = false,
    val canViewAttendance: Boolean = true,
    val canUseAiAssistant: Boolean = true,
    val canViewDocuments: Boolean = true,
    val canUploadDocuments: Boolean = canUploadPhotoDocs,
    val canDeleteDocuments: Boolean = false,
    val restrictedDocTypes: Set<String> = emptySet(),
    val canManageBusRoutes: Boolean = false,
    val canMarkTransportAttendance: Boolean = false,
    val canAssignStudentRoutes: Boolean = false,
    val isTransportOnlyUser: Boolean = false,
    // Dynamic Super-Admin-Controlled Granular Permissions
    val isSuperAdminOwner: Boolean = false,
    val canApproveAttendance: Boolean = false,
    val canViewReports: Boolean = true,
    val canPrintReports: Boolean = false,
    val canExportPdfReports: Boolean = false,
    val canExportExcelReports: Boolean = false,
    val canManagePrincipalRole: Boolean = false,
    val canManageDynamicPermissions: Boolean = false,
    val canEditTimetable: Boolean = false,
    val canManageExams: Boolean = false,
    // MP Board / RSKMP Rubric & LO Dynamic Permissions
    val canCreateEditRubrics: Boolean = false,
    val canEvaluateRubrics: Boolean = false,
    val canApproveRubrics: Boolean = false,
    val canViewRubricReports: Boolean = false,
    val canPrintExportRubricReports: Boolean = false,
    // Class 9-12 MPBSE Examination, CCLE & UMANG Dynamic Permissions
    val canManageStreamsSubjects: Boolean = false,
    val canEnterMarks9To12: Boolean = false,
    val canManageCcleUmang: Boolean = false,
    val canApproveExamResults: Boolean = false,
    val canPrintMarksheet9To12: Boolean = false,
    // Exam Time Table & Student Admit Card Dynamic Permissions
    val canManageExamTimetable: Boolean = false,
    val canGenerateAdmitCard: Boolean = false,
    val canPrintAdmitCard: Boolean = false,
    val canViewOwnAdmitCard: Boolean = false,
    // Student Psychological Assessment, Career Counseling & PTM Dynamic Permissions
    val canConductPsychometricTest: Boolean = false,
    val canViewCounselingReports: Boolean = false,
    val canManagePrivateCounselingNotes: Boolean = false,
    val canManagePtmTracker: Boolean = false,
    val canPrintShareCounselingPdf: Boolean = false,
    val canStudentTakePsychometricTest: Boolean = false,
    val canViewClassTeacherReports: Boolean = false
) {
    val canEditAnyStudentField: Boolean
        get() = canEditBasicInfo || canEditContactAddress || canEditGovernmentIds ||
            canEditAcademicTransport

    val canEditOrDeleteStudents: Boolean
        get() = canEditAnyStudentField || canDeleteStudent

    val isStudentOrParent: Boolean
        get() = activeRole.isStudentOrParent

    val hasAnyReportOutputPermission: Boolean
        get() = canPrintReports || canExportPdfReports || canExportExcelReports

    fun canAccessDocType(docTypeName: String): Boolean =
        actingAsPrincipal || docTypeName !in restrictedDocTypes

    companion object {
        fun from(
            settings: SchoolSettings,
            role: StaffRole,
            staffProfile: StaffProfile? = null,
            userUid: String = staffProfile?.userId?.ifBlank { staffProfile.id }.orEmpty(),
            userEmail: String = staffProfile?.email.orEmpty()
        ): EffectivePermissions {
            val isOwnerSuperAdmin = com.example.util.DynamicRbacEngine.isVerifiedSuperAdmin(role, userEmail)
            val resolvedRole = if (isOwnerSuperAdmin) StaffRole.SUPER_ADMIN else role
            val dyn = com.example.util.DynamicRbacEngine.resolveEffectivePermissions(
                settings = settings,
                role = resolvedRole,
                userUid = userUid,
                userEmail = userEmail,
                isClassTeacher = (resolvedRole == StaffRole.CLASS_TEACHER) ||
                    (staffProfile?.classTeacherClass?.isNotBlank() == true) ||
                    (staffProfile?.roleEnum == StaffRole.CLASS_TEACHER)
            )
            val dynSubmitAtt = dyn[com.example.util.DynamicPermissionKey.ATTENDANCE_SUBMIT] == true
            val dynApproveAtt = dyn[com.example.util.DynamicPermissionKey.ATTENDANCE_APPROVE] == true
            val dynViewReports = dyn[com.example.util.DynamicPermissionKey.REPORTS_VIEW] == true
            val dynViewClassTeacherReports = dyn[com.example.util.DynamicPermissionKey.REPORTS_CLASS_TEACHER_VIEW] == true
            val dynPrint = dyn[com.example.util.DynamicPermissionKey.REPORTS_PRINT] == true
            val dynPdf = dyn[com.example.util.DynamicPermissionKey.REPORTS_EXPORT_PDF] == true
            val dynExcel = dyn[com.example.util.DynamicPermissionKey.REPORTS_EXPORT_EXCEL] == true
            val dynAnyExport = dynPrint || dynPdf || dynExcel
            val dynTimetable = dyn[com.example.util.DynamicPermissionKey.TIMETABLE_EDIT] == true
            val dynStudents = dyn[com.example.util.DynamicPermissionKey.STUDENTS_MANAGE] == true
            val dynTransport = dyn[com.example.util.DynamicPermissionKey.TRANSPORT_MANAGE] == true
            val dynExams = dyn[com.example.util.DynamicPermissionKey.EXAMS_MANAGE] == true
            val dynUsers = dyn[com.example.util.DynamicPermissionKey.USERS_MANAGE] == true
            val dynRubricCreate = dyn[com.example.util.DynamicPermissionKey.RUBRIC_CREATE_EDIT] == true
            val dynRubricEval = dyn[com.example.util.DynamicPermissionKey.RUBRIC_EVALUATE] == true
            val dynRubricApprove = dyn[com.example.util.DynamicPermissionKey.RUBRIC_APPROVE] == true
            val dynRubricView = dyn[com.example.util.DynamicPermissionKey.RUBRIC_VIEW_REPORTS] == true
            val dynRubricExport = dyn[com.example.util.DynamicPermissionKey.RUBRIC_PRINT_EXPORT] == true
            val dynManageStreams = dyn[com.example.util.DynamicPermissionKey.EXAM_MANAGE_STREAMS_SUBJECTS] == true
            val dynMarks9To12 = dyn[com.example.util.DynamicPermissionKey.EXAM_MARKS_ENTRY_9_12] == true
            val dynCcleUmang = dyn[com.example.util.DynamicPermissionKey.EXAM_CCLE_UMANG_MANAGE] == true
            val dynApproveResults = dyn[com.example.util.DynamicPermissionKey.EXAM_APPROVE_RESULTS] == true
            val dynPrintMarksheet = dyn[com.example.util.DynamicPermissionKey.EXAM_PRINT_MARKSHEET_9_12] == true
            val dynManageTimetable = dyn[com.example.util.DynamicPermissionKey.EXAM_MANAGE_TIMETABLE] == true
            val dynGenAdmitCard = dyn[com.example.util.DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD] == true
            val dynPrintAdmitCard = dyn[com.example.util.DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD] == true
            val dynViewOwnAdmit = dyn[com.example.util.DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD] == true
            val dynCounselConduct = dyn[com.example.util.DynamicPermissionKey.COUNSELING_CONDUCT_TEST] == true
            val dynCounselView = dyn[com.example.util.DynamicPermissionKey.COUNSELING_VIEW_REPORTS] == true
            val dynCounselPrivate = dyn[com.example.util.DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES] == true
            val dynCounselPtm = dyn[com.example.util.DynamicPermissionKey.COUNSELING_PTM_TRACKER] == true
            val dynCounselPdf = dyn[com.example.util.DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF] == true
            val dynStudentTakeTest = dyn[com.example.util.DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST] == true
            val dynWhatsApp = dyn[com.example.util.DynamicPermissionKey.STUDENT_WHATSAPP_CONTACT] == true

            return when (resolvedRole) {
                StaffRole.SUPER_ADMIN,
                StaffRole.ADMIN,
                StaffRole.PRINCIPAL,
                StaffRole.VICE_PRINCIPAL -> EffectivePermissions(
                    activeRole = resolvedRole,
                    actingAsPrincipal = true,
                    canAddStudent = isOwnerSuperAdmin || dynStudents,
                    canDeleteStudent = isOwnerSuperAdmin || dynStudents,
                    canEditBasicInfo = isOwnerSuperAdmin || dynStudents,
                    canEditContactAddress = isOwnerSuperAdmin || dynStudents,
                    canEditGovernmentIds = isOwnerSuperAdmin || dynStudents,
                    canEditAcademicTransport = isOwnerSuperAdmin || dynStudents || dynTransport,
                    canUploadPhotoDocs = isOwnerSuperAdmin || dynStudents,
                    canMarkAttendance = isOwnerSuperAdmin || dynSubmitAtt,
                    canExportReports = isOwnerSuperAdmin || dynAnyExport,
                    canManagePermissions = isOwnerSuperAdmin || dynUsers,
                    canSendWhatsApp = isOwnerSuperAdmin || dynWhatsApp,
                    canTrackLocation = true,
                    canShareOwnLocation = true,
                    canViewAttendance = true,
                    canUseAiAssistant = true,
                    canViewDocuments = true,
                    canUploadDocuments = true,
                    canDeleteDocuments = isOwnerSuperAdmin || dynStudents,
                    restrictedDocTypes = emptySet(),
                    canManageBusRoutes = isOwnerSuperAdmin || dynTransport,
                    canMarkTransportAttendance = true,
                    canAssignStudentRoutes = isOwnerSuperAdmin || dynTransport,
                    isTransportOnlyUser = false,
                    isSuperAdminOwner = isOwnerSuperAdmin,
                    canApproveAttendance = isOwnerSuperAdmin || dynApproveAtt,
                    canViewReports = isOwnerSuperAdmin || dynViewReports,
                    canPrintReports = isOwnerSuperAdmin || dynPrint,
                    canExportPdfReports = isOwnerSuperAdmin || dynPdf,
                    canExportExcelReports = isOwnerSuperAdmin || dynExcel,
                    canManagePrincipalRole = isOwnerSuperAdmin,
                    canManageDynamicPermissions = isOwnerSuperAdmin,
                    canEditTimetable = isOwnerSuperAdmin || dynTimetable,
                    canManageExams = isOwnerSuperAdmin || dynExams,
                    canCreateEditRubrics = isOwnerSuperAdmin || dynRubricCreate,
                    canEvaluateRubrics = isOwnerSuperAdmin || dynRubricEval,
                    canApproveRubrics = isOwnerSuperAdmin || dynRubricApprove,
                    canViewRubricReports = isOwnerSuperAdmin || dynRubricView,
                    canPrintExportRubricReports = isOwnerSuperAdmin || dynRubricExport,
                    canManageStreamsSubjects = isOwnerSuperAdmin || dynManageStreams,
                    canEnterMarks9To12 = isOwnerSuperAdmin || dynMarks9To12,
                    canManageCcleUmang = isOwnerSuperAdmin || dynCcleUmang,
                    canApproveExamResults = isOwnerSuperAdmin || dynApproveResults,
                    canPrintMarksheet9To12 = isOwnerSuperAdmin || dynPrintMarksheet,
                    canManageExamTimetable = isOwnerSuperAdmin || dynManageTimetable,
                    canGenerateAdmitCard = isOwnerSuperAdmin || dynGenAdmitCard,
                    canPrintAdmitCard = isOwnerSuperAdmin || dynPrintAdmitCard,
                    canViewOwnAdmitCard = isOwnerSuperAdmin || dynViewOwnAdmit,
                    canConductPsychometricTest = isOwnerSuperAdmin || dynCounselConduct,
                    canViewCounselingReports = isOwnerSuperAdmin || dynCounselView,
                    canManagePrivateCounselingNotes = isOwnerSuperAdmin || dynCounselPrivate,
                    canManagePtmTracker = isOwnerSuperAdmin || dynCounselPtm,
                    canPrintShareCounselingPdf = isOwnerSuperAdmin || dynCounselPdf,
                    canStudentTakePsychometricTest = isOwnerSuperAdmin || dynStudentTakeTest,
                    canViewClassTeacherReports = isOwnerSuperAdmin || dynViewClassTeacherReports
                )

                StaffRole.COUNSELOR -> {
                    val counselorDocRights = com.example.util.DocumentRbacEngine.resolveRightsForRole(
                        settings,
                        com.example.util.DocumentRbacRole.COUNSELOR
                    )
                    EffectivePermissions(
                        activeRole = StaffRole.COUNSELOR,
                        actingAsPrincipal = false,
                        canAddStudent = false,
                        canDeleteStudent = false,
                        canEditBasicInfo = false,
                        canEditContactAddress = false,
                        canEditGovernmentIds = false,
                        canEditAcademicTransport = false,
                        canUploadPhotoDocs = false,
                        canMarkAttendance = false,
                        canExportReports = dynAnyExport || dynCounselPdf,
                        canManagePermissions = false,
                        canSendWhatsApp = dynWhatsApp,
                        canTrackLocation = false,
                        canShareOwnLocation = false,
                        canViewAttendance = true,
                        canUseAiAssistant = true,
                        canViewDocuments = counselorDocRights.canView,
                        canUploadDocuments = counselorDocRights.canUpload,
                        canDeleteDocuments = counselorDocRights.canDelete,
                    restrictedDocTypes = emptySet(),
                    canManageBusRoutes = false,
                    canMarkTransportAttendance = false,
                    canAssignStudentRoutes = false,
                    isTransportOnlyUser = false,
                    canApproveAttendance = false,
                    canViewReports = dynViewReports,
                    canPrintReports = dynPrint || dynCounselPdf,
                    canExportPdfReports = dynPdf || dynCounselPdf,
                    canExportExcelReports = dynExcel,
                    canEditTimetable = false,
                    canManageExams = false,
                    canManageCcleUmang = dynCcleUmang,
                    canViewRubricReports = dynRubricView,
                    canConductPsychometricTest = dynCounselConduct,
                    canViewCounselingReports = dynCounselView,
                    canManagePrivateCounselingNotes = dynCounselPrivate,
                    canManagePtmTracker = dynCounselPtm,
                    canPrintShareCounselingPdf = dynCounselPdf,
                    canStudentTakePsychometricTest = dynStudentTakeTest
                    )
                }

                StaffRole.CLASS_TEACHER,
                StaffRole.TEACHER -> {
                    val teacherAttendanceEnabled = dynSubmitAtt &&
                        settings.teacherCanMarkAttendance &&
                        (staffProfile?.canMarkAttendance ?: true)
                    val teacherStudentsEnabled = staffProfile?.canAccessStudents ?: true
                    EffectivePermissions(
                        activeRole = resolvedRole,
                        actingAsPrincipal = false,
                        canAddStudent = teacherStudentsEnabled && (settings.teacherCanAddStudent || dynStudents),
                        canDeleteStudent = teacherStudentsEnabled && settings.teacherCanDeleteStudent,
                        canEditBasicInfo = teacherStudentsEnabled && (settings.teacherCanEditBasicInfo || dynStudents),
                        canEditContactAddress = teacherStudentsEnabled && (settings.teacherCanEditContactAddress || dynStudents),
                        canEditGovernmentIds = teacherStudentsEnabled && settings.teacherCanEditGovernmentIds,
                        canEditAcademicTransport = teacherStudentsEnabled && (settings.teacherCanEditAcademicTransport || dynTransport),
                        canUploadPhotoDocs = teacherStudentsEnabled && settings.teacherCanUploadDocuments && settings.teacherCanUploadPhotoDocs,
                        canMarkAttendance = teacherAttendanceEnabled,
                        canExportReports = dynAnyExport,
                        canManagePermissions = false,
                        canSendWhatsApp = settings.teacherCanSendWhatsApp && dynWhatsApp,
                        canTrackLocation = settings.teacherCanTrackLocation,
                        canShareOwnLocation = settings.teacherCanTrackLocation,
                        canViewAttendance = true,
                        canUseAiAssistant = true,
                        canViewDocuments = teacherStudentsEnabled && settings.teacherCanViewDocuments,
                        canUploadDocuments = teacherStudentsEnabled && settings.teacherCanUploadDocuments,
                        canDeleteDocuments = teacherStudentsEnabled && settings.teacherCanDeleteDocuments,
                        restrictedDocTypes = settings.restrictedDocTypesForTeachers.toSet(),
                        canManageBusRoutes = dynTransport,
                        canMarkTransportAttendance = true,
                        canAssignStudentRoutes = teacherStudentsEnabled || dynTransport,
                        isTransportOnlyUser = false,
                        isSuperAdminOwner = false,
                        canApproveAttendance = dynApproveAtt,
                        canViewReports = dynViewReports,
                        canPrintReports = dynPrint,
                        canExportPdfReports = dynPdf,
                        canExportExcelReports = dynExcel,
                        canManagePrincipalRole = false,
                        canManageDynamicPermissions = false,
                        canEditTimetable = dynTimetable,
                        canManageExams = dynExams,
                        canCreateEditRubrics = dynRubricCreate,
                        canEvaluateRubrics = dynRubricEval,
                        canApproveRubrics = dynRubricApprove,
                        canViewRubricReports = dynRubricView,
                        canPrintExportRubricReports = dynRubricExport,
                        canManageStreamsSubjects = dynManageStreams,
                        canEnterMarks9To12 = dynMarks9To12,
                        canManageCcleUmang = dynCcleUmang,
                        canApproveExamResults = dynApproveResults,
                        canPrintMarksheet9To12 = dynPrintMarksheet,
                        canManageExamTimetable = dynManageTimetable,
                        canGenerateAdmitCard = dynGenAdmitCard,
                        canPrintAdmitCard = dynPrintAdmitCard,
                        canViewOwnAdmitCard = dynViewOwnAdmit,
                        canConductPsychometricTest = dynCounselConduct,
                        canViewCounselingReports = dynCounselView,
                        canManagePrivateCounselingNotes = dynCounselPrivate,
                        canManagePtmTracker = dynCounselPtm,
                        canPrintShareCounselingPdf = dynCounselPdf,
                        canStudentTakePsychometricTest = dynStudentTakeTest,
                        canViewClassTeacherReports = dynViewClassTeacherReports || resolvedRole == StaffRole.CLASS_TEACHER
                    )
                }

                StaffRole.COMPUTER_OPERATOR -> EffectivePermissions(
                    activeRole = StaffRole.COMPUTER_OPERATOR,
                    actingAsPrincipal = false,
                    canAddStudent = dynStudents,
                    canDeleteStudent = false,
                    canEditBasicInfo = dynStudents,
                    canEditContactAddress = dynStudents,
                    canEditGovernmentIds = dynStudents,
                    canEditAcademicTransport = dynStudents || dynTransport,
                    canUploadPhotoDocs = dynStudents,
                    canMarkAttendance = dynSubmitAtt && settings.teacherCanMarkAttendance,
                    canExportReports = dynAnyExport,
                    canManagePermissions = false,
                    canSendWhatsApp = dynWhatsApp,
                    canTrackLocation = false,
                    canShareOwnLocation = false,
                    canViewAttendance = true,
                    canUseAiAssistant = true,
                    canViewDocuments = true,
                    canUploadDocuments = true,
                    canDeleteDocuments = false,
                    restrictedDocTypes = emptySet(),
                    canManageBusRoutes = dynTransport,
                    canMarkTransportAttendance = false,
                    canAssignStudentRoutes = dynStudents || dynTransport,
                    isTransportOnlyUser = false,
                    canApproveAttendance = dynApproveAtt,
                    canViewReports = dynViewReports,
                    canPrintReports = dynPrint,
                    canExportPdfReports = dynPdf,
                    canExportExcelReports = dynExcel,
                    canEditTimetable = dynTimetable,
                    canManageExams = dynExams,
                    canCreateEditRubrics = dynRubricCreate,
                    canEvaluateRubrics = dynRubricEval,
                    canApproveRubrics = dynRubricApprove,
                    canViewRubricReports = dynRubricView,
                    canPrintExportRubricReports = dynRubricExport,
                    canManageStreamsSubjects = dynManageStreams,
                    canEnterMarks9To12 = dynMarks9To12,
                    canManageCcleUmang = dynCcleUmang,
                    canApproveExamResults = dynApproveResults,
                    canPrintMarksheet9To12 = dynPrintMarksheet,
                    canManageExamTimetable = dynManageTimetable,
                    canGenerateAdmitCard = dynGenAdmitCard,
                    canPrintAdmitCard = dynPrintAdmitCard,
                    canViewOwnAdmitCard = dynViewOwnAdmit,
                    canConductPsychometricTest = dynCounselConduct,
                    canViewCounselingReports = dynCounselView,
                    canManagePrivateCounselingNotes = dynCounselPrivate,
                    canManagePtmTracker = dynCounselPtm,
                    canPrintShareCounselingPdf = dynCounselPdf,
                    canStudentTakePsychometricTest = dynStudentTakeTest
                )

                StaffRole.WING_INCHARGE -> EffectivePermissions(
                    activeRole = StaffRole.WING_INCHARGE,
                    actingAsPrincipal = false,
                    canAddStudent = dynStudents,
                    canDeleteStudent = false,
                    canEditBasicInfo = dynStudents,
                    canEditContactAddress = dynStudents,
                    canEditGovernmentIds = false,
                    canEditAcademicTransport = dynTransport,
                    canUploadPhotoDocs = false,
                    canMarkAttendance = dynSubmitAtt,
                    canExportReports = dynAnyExport,
                    canManagePermissions = false,
                    canSendWhatsApp = dynWhatsApp,
                    canTrackLocation = false,
                    canShareOwnLocation = false,
                    canViewAttendance = true,
                    canUseAiAssistant = false,
                    canViewDocuments = false,
                    canUploadDocuments = false,
                    canDeleteDocuments = false,
                    restrictedDocTypes = emptySet(),
                    canManageBusRoutes = dynTransport,
                    canMarkTransportAttendance = false,
                    canAssignStudentRoutes = dynTransport,
                    isTransportOnlyUser = false,
                    canApproveAttendance = dynApproveAtt,
                    canViewReports = dynViewReports,
                    canPrintReports = dynPrint,
                    canExportPdfReports = dynPdf,
                    canExportExcelReports = dynExcel,
                    canEditTimetable = dynTimetable,
                    canManageExams = dynExams,
                    canCreateEditRubrics = dynRubricCreate,
                    canEvaluateRubrics = dynRubricEval,
                    canApproveRubrics = dynRubricApprove,
                    canViewRubricReports = dynRubricView,
                    canPrintExportRubricReports = dynRubricExport,
                    canManageStreamsSubjects = dynManageStreams,
                    canEnterMarks9To12 = dynMarks9To12,
                    canManageCcleUmang = dynCcleUmang,
                    canApproveExamResults = dynApproveResults,
                    canPrintMarksheet9To12 = dynPrintMarksheet,
                    canManageExamTimetable = dynManageTimetable,
                    canGenerateAdmitCard = dynGenAdmitCard,
                    canPrintAdmitCard = dynPrintAdmitCard,
                    canViewOwnAdmitCard = dynViewOwnAdmit,
                    canConductPsychometricTest = dynCounselConduct,
                    canViewCounselingReports = dynCounselView,
                    canManagePrivateCounselingNotes = dynCounselPrivate,
                    canManagePtmTracker = dynCounselPtm,
                    canPrintShareCounselingPdf = dynCounselPdf,
                    canStudentTakePsychometricTest = dynStudentTakeTest,
                    canViewClassTeacherReports = dynViewClassTeacherReports
                )

                StaffRole.REPORT_VIEWER -> EffectivePermissions(
                    activeRole = StaffRole.REPORT_VIEWER,
                    actingAsPrincipal = false,
                    canAddStudent = false,
                    canDeleteStudent = false,
                    canEditBasicInfo = false,
                    canEditContactAddress = false,
                    canEditGovernmentIds = false,
                    canEditAcademicTransport = false,
                    canUploadPhotoDocs = false,
                    canMarkAttendance = false,
                    canExportReports = dynAnyExport,
                    canManagePermissions = false,
                    canSendWhatsApp = dynWhatsApp,
                    canTrackLocation = false,
                    canShareOwnLocation = false,
                    canViewAttendance = true,
                    canUseAiAssistant = false,
                    canViewDocuments = true,
                    canUploadDocuments = false,
                    canDeleteDocuments = false,
                    restrictedDocTypes = emptySet(),
                    canManageBusRoutes = false,
                    canMarkTransportAttendance = false,
                    canAssignStudentRoutes = false,
                    isTransportOnlyUser = false,
                    canApproveAttendance = dynApproveAtt,
                    canViewReports = dynViewReports,
                    canPrintReports = dynPrint,
                    canExportPdfReports = dynPdf,
                    canExportExcelReports = dynExcel,
                    canViewRubricReports = dynRubricView,
                    canPrintExportRubricReports = dynRubricExport,
                    canManageStreamsSubjects = dynManageStreams,
                    canEnterMarks9To12 = dynMarks9To12,
                    canManageCcleUmang = dynCcleUmang,
                    canApproveExamResults = dynApproveResults,
                    canPrintMarksheet9To12 = dynPrintMarksheet,
                    canManageExamTimetable = dynManageTimetable,
                    canGenerateAdmitCard = dynGenAdmitCard,
                    canPrintAdmitCard = dynPrintAdmitCard,
                    canViewOwnAdmitCard = dynViewOwnAdmit,
                    canConductPsychometricTest = dynCounselConduct,
                    canViewCounselingReports = dynCounselView,
                    canManagePrivateCounselingNotes = dynCounselPrivate,
                    canManagePtmTracker = dynCounselPtm,
                    canPrintShareCounselingPdf = dynCounselPdf,
                    canStudentTakePsychometricTest = dynStudentTakeTest,
                    canViewClassTeacherReports = dynViewClassTeacherReports
                )

                StaffRole.BUS_STAFF, StaffRole.BUS_INCHARGE, StaffRole.DRIVER, StaffRole.CONDUCTOR -> EffectivePermissions(
                    activeRole = resolvedRole,
                    actingAsPrincipal = false,
                    canAddStudent = false,
                    canDeleteStudent = false,
                    canEditBasicInfo = false,
                    canEditContactAddress = false,
                    canEditGovernmentIds = false,
                    canEditAcademicTransport = false,
                    canUploadPhotoDocs = false,
                    canMarkAttendance = false,
                    canExportReports = dynAnyExport,
                    canManagePermissions = false,
                    canSendWhatsApp = true,
                    canTrackLocation = true,
                    canShareOwnLocation = true,
                    canViewAttendance = false,
                    canUseAiAssistant = false,
                    canViewDocuments = false,
                    canUploadDocuments = false,
                    canDeleteDocuments = false,
                    restrictedDocTypes = DocumentType.entries.map { it.name }.toSet(),
                    canManageBusRoutes = dynTransport,
                    canMarkTransportAttendance = true,
                    canAssignStudentRoutes = dynTransport,
                    isTransportOnlyUser = true,
                    canApproveAttendance = dynApproveAtt,
                    canViewReports = dynViewReports,
                    canPrintReports = dynPrint,
                    canExportPdfReports = dynPdf,
                    canExportExcelReports = dynExcel,
                    canConductPsychometricTest = dynCounselConduct,
                    canViewCounselingReports = dynCounselView,
                    canManagePrivateCounselingNotes = dynCounselPrivate,
                    canManagePtmTracker = dynCounselPtm,
                    canPrintShareCounselingPdf = dynCounselPdf,
                    canStudentTakePsychometricTest = dynStudentTakeTest
                )

                StaffRole.STAFF -> EffectivePermissions(
                    activeRole = StaffRole.STAFF,
                    actingAsPrincipal = false,
                    canAddStudent = false,
                    canDeleteStudent = false,
                    canEditBasicInfo = false,
                    canEditContactAddress = settings.staffCanEditContact,
                    canEditGovernmentIds = false,
                    canEditAcademicTransport = false,
                    canUploadPhotoDocs = settings.staffCanUploadDocuments,
                    canMarkAttendance = false,
                    canExportReports = dynAnyExport,
                    canManagePermissions = false,
                    canSendWhatsApp = settings.staffCanSendWhatsApp || dynWhatsApp,
                    canTrackLocation = settings.staffCanTrackLocation,
                    canShareOwnLocation = settings.staffCanTrackLocation,
                    canViewAttendance = settings.staffCanViewStudents,
                    canUseAiAssistant = true,
                    canViewDocuments = settings.staffCanViewDocuments,
                    canUploadDocuments = settings.staffCanUploadDocuments,
                    canDeleteDocuments = settings.staffCanDeleteDocuments,
                    restrictedDocTypes = emptySet(),
                    canManageBusRoutes = false,
                    canMarkTransportAttendance = false,
                    canAssignStudentRoutes = false,
                    isTransportOnlyUser = false,
                    canApproveAttendance = dynApproveAtt,
                    canViewReports = dynViewReports,
                    canPrintReports = dynPrint,
                    canExportPdfReports = dynPdf,
                    canExportExcelReports = dynExcel,
                    canConductPsychometricTest = dynCounselConduct,
                    canViewCounselingReports = dynCounselView,
                    canManagePrivateCounselingNotes = dynCounselPrivate,
                    canManagePtmTracker = dynCounselPtm,
                    canPrintShareCounselingPdf = dynCounselPdf,
                    canStudentTakePsychometricTest = dynStudentTakeTest
                )

                StaffRole.STUDENT, StaffRole.PARENT -> EffectivePermissions(
                    activeRole = resolvedRole,
                    actingAsPrincipal = false,
                    canAddStudent = false,
                    canDeleteStudent = false,
                    canEditBasicInfo = false,
                    canEditContactAddress = settings.studentParentCanEditContact,
                    canEditGovernmentIds = false,
                    canEditAcademicTransport = false,
                    canUploadPhotoDocs = settings.studentCanUploadDocuments,
                    canMarkAttendance = false,
                    canExportReports = dynAnyExport,
                    canManagePermissions = false,
                    canSendWhatsApp = false,
                    canTrackLocation = settings.studentParentCanShareLocation,
                    canShareOwnLocation = settings.studentParentCanShareLocation,
                    canViewAttendance = settings.studentParentCanViewAttendance,
                    canUseAiAssistant = true,
                    canViewDocuments = settings.studentCanViewDocuments,
                    canUploadDocuments = settings.studentCanUploadDocuments,
                    canDeleteDocuments = settings.studentCanDeleteDocuments,
                    restrictedDocTypes = settings.restrictedDocTypesForStudents.toSet(),
                    canManageBusRoutes = false,
                    canMarkTransportAttendance = false,
                    canAssignStudentRoutes = false,
                    isTransportOnlyUser = false,
                    canApproveAttendance = false,
                    canViewReports = dynViewReports,
                    canPrintReports = dynPrint,
                    canExportPdfReports = dynPdf,
                    canExportExcelReports = dynExcel,
                    canManageStreamsSubjects = dynManageStreams,
                    canEnterMarks9To12 = dynMarks9To12,
                    canManageCcleUmang = dynCcleUmang,
                    canApproveExamResults = dynApproveResults,
                    canPrintMarksheet9To12 = dynPrintMarksheet,
                    canManageExamTimetable = dynManageTimetable,
                    canGenerateAdmitCard = dynGenAdmitCard,
                    canPrintAdmitCard = dynPrintAdmitCard,
                    canViewOwnAdmitCard = dynViewOwnAdmit,
                    canConductPsychometricTest = dynCounselConduct,
                    canViewCounselingReports = dynCounselView,
                    canManagePrivateCounselingNotes = false,
                    canManagePtmTracker = false,
                    canPrintShareCounselingPdf = dynCounselPdf,
                    canStudentTakePsychometricTest = dynStudentTakeTest
                )
            }
        }

        fun from(settings: SchoolSettings, actingAsPrincipal: Boolean): EffectivePermissions =
            from(settings, if (actingAsPrincipal) StaffRole.PRINCIPAL else StaffRole.TEACHER)
    }
}
