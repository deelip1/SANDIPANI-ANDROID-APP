package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * All functional school modules supported by the per-user permission override matrix (`user_permissions/{userId}`).
 */
enum class AppModuleKey(
    val key: String,
    val labelHi: String,
    val labelEn: String,
    val category: String
) {
    PRATIBHA_PARV("pratibha_parv", "प्रतिभा पर्व (3–8)", "Pratibha Parv", "Examination & Assessment"),
    MP_BOARD_9_12("mp_board_9_12", "एमपी बोर्ड (9–12)", "MP Board 9–12", "Examination & Assessment"),
    PRE_BOARD("pre_board", "प्री-बोर्ड परीक्षा", "Pre-Board Exams", "Examination & Assessment"),
    TERM_EXAMS("term_exams", "त्रैमासिक / अर्धवार्षिक / टेस्ट", "Quarterly / Half-Yearly / Tests", "Examination & Assessment"),
    INTERNAL_PRACTICAL_MARKS("internal_practical", "आंतरिक एवं प्रायोगिक अंक", "Internal & Practical Marks", "Examination & Assessment"),
    DAKSHATA("dakshata", "दक्षता ट्रैकर (1–8)", "Dakshata Tracker", "Examination & Assessment"),
    COMPETENCY("competency", "दक्षता समग्र मूल्यांकन", "Competency Assessment", "Examination & Assessment"),
    FLN("fln", "एफ.एल.एन. (1–5)", "FLN Foundational", "Examination & Assessment"),
    RUBRICS("rubrics", "रुब्रिक्स व LO", "Rubrics & LO", "Examination & Assessment"),
    ATTENDANCE("attendance", "उपस्थिति रजिस्टर", "Attendance", "Daily Operations"),
    TIMETABLE("timetable", "समय-सारिणी", "Timetable", "Daily Operations"),
    COUNSELING("counseling", "परामर्श एवं साइकोमेट्रिक", "Counseling & PTM", "Student Support"),
    TRANSPORT_GPS("transport_gps", "परिवहन व बस GPS", "Transport / Bus GPS", "Daily Operations"),
    STUDENTS("students", "विद्यार्थी प्रबंधन", "Students Directory", "Administration"),
    STAFF("staff", "स्टाफ एवं शिक्षक", "Staff Directory", "Administration"),
    REPORTS_EXPORT("reports_export", "रिपोर्ट एवं PDF/Excel एक्सपोर्ट", "Reports / Export", "Administration"),
    NOTICES("notices", "सूचनाएँ व नोटिस", "Notices & Announcements", "Communication"),
    STUDENT_WHATSAPP("student_whatsapp", "विद्यार्थी WhatsApp संपर्क", "Student WhatsApp Contact", "Communication"),
    USER_PERMISSIONS("user_permissions", "यूज़र अनुमति ओवरराइड", "User Permissions", "Governance");

    companion object {
        fun fromKey(raw: String?): AppModuleKey? {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.key.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            }
        }
    }
}

/**
 * Granular per-module CRUD/Export/Manage actions.
 */
enum class ModuleActionKey(
    val key: String,
    val labelHi: String,
    val labelEn: String
) {
    VIEW("view", "देखें", "View"),
    CREATE("create", "नया बनाएँ", "Create"),
    EDIT("edit", "संपादन", "Edit"),
    DELETE("delete", "हटाएँ", "Delete"),
    EXPORT("export", "प्रिंट/PDF", "Export"),
    MANAGE("manage", "प्रबंधन/लॉक", "Manage");

    companion object {
        fun fromKey(raw: String?): ModuleActionKey? {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.key.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            }
        }
    }
}

/**
 * Tri-state override decision stored in `user_permissions/{userId}`.
 */
enum class TriStateOverride(
    val wireValue: String,
    val labelHi: String,
    val labelEn: String
) {
    INHERIT("INHERIT", "भूमिका डिफ़ॉल्ट", "Inherit"),
    ALLOW("ALLOW", "अनुमति (Allow)", "Allow"),
    DENY("DENY", "अवरोध (Deny)", "Deny");

    companion object {
        fun fromWire(raw: String?): TriStateOverride {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.wireValue.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            } ?: INHERIT
        }
    }
}

/**
 * Academic data visibility scope override for a specific user.
 */
enum class AcademicDataScopeOverride(
    val wireValue: String,
    val labelHi: String,
    val labelEn: String
) {
    INHERIT("INHERIT", "भूमिका डिफ़ॉल्ट (Inherit)", "Inherit Role Default"),
    ASSIGNED_ONLY("ASSIGNED_ONLY", "केवल आवंटित कक्षा व विषय", "Assigned Classes & Subjects Only"),
    ALL_CLASSES_SUBJECTS("ALL_CLASSES_SUBJECTS", "सभी कक्षाएँ व विषय (School-Wide)", "All Classes & Subjects");

    companion object {
        fun fromWire(raw: String?): AcademicDataScopeOverride {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.wireValue.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            } ?: INHERIT
        }
    }
}

/**
 * Firestore document stored at `/user_permissions/{userId}`.
 * Only explicit ALLOW/DENY actions (or ALL_CLASSES_SUBJECTS/ASSIGNED_ONLY scope) alter role defaults.
 */
@Keep
@IgnoreExtraProperties
data class UserPermissionOverrideDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val userRole: String = StaffRole.TEACHER.name,
    val userDesignation: String = "",
    val staffUniqueId: String = "",
    val modules: Map<String, Map<String, String>> = emptyMap(),
    val dataScope: String = AcademicDataScopeOverride.INHERIT.wireValue,
    val note: String = "",
    val expiresAtMillis: Long = 0L,
    val updatedByUid: String = "",
    val updatedByName: String = "",
    val updatedByRole: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val dataScopeEnum: AcademicDataScopeOverride
        get() = AcademicDataScopeOverride.fromWire(dataScope)

    fun actionOverride(module: AppModuleKey, action: ModuleActionKey): TriStateOverride {
        val raw = modules[module.key]?.get(action.key)
        return TriStateOverride.fromWire(raw)
    }

    fun isExpiredAt(nowMillis: Long = System.currentTimeMillis()): Boolean =
        expiresAtMillis > 0L && nowMillis > expiresAtMillis

    fun hasAnyActiveOverride(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (isExpiredAt(nowMillis)) return false
        if (dataScopeEnum != AcademicDataScopeOverride.INHERIT) return true
        return modules.values.any { actionMap ->
            actionMap.values.any { TriStateOverride.fromWire(it) != TriStateOverride.INHERIT }
        }
    }

    fun activeOverrideCount(nowMillis: Long = System.currentTimeMillis()): Int {
        if (isExpiredAt(nowMillis)) return 0
        val moduleCount = modules.values.sumOf { actionMap ->
            actionMap.values.count { TriStateOverride.fromWire(it) != TriStateOverride.INHERIT }
        }
        return moduleCount + if (dataScopeEnum != AcademicDataScopeOverride.INHERIT) 1 else 0
    }
}

/**
 * Immutable permission change log stored at `/permission_audit_logs/{logId}`.
 */
@Keep
@IgnoreExtraProperties
data class PermissionAuditLogDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val targetUserId: String = "",
    val targetUserName: String = "",
    val targetUserEmail: String = "",
    val targetUserRole: String = "",
    val actionType: String = "OVERRIDE_SAVED",
    val actionSummary: String = "",
    val previousModulesJson: String = "",
    val newModulesJson: String = "",
    val previousDataScope: String = AcademicDataScopeOverride.INHERIT.wireValue,
    val newDataScope: String = AcademicDataScopeOverride.INHERIT.wireValue,
    val reasonNote: String = "",
    val expiresAtMillis: Long = 0L,
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val timestampMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)
