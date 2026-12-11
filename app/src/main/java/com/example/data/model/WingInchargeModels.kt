package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.IgnoreExtraProperties
import java.util.Locale

/**
 * Academic Wings of Sandipani Vidyalaya.
 * Assigning a wing NEVER automatically grants access to all classes in that wing —
 * Admin/Principal must explicitly select authorized class-sections.
 */
enum class SchoolWing(
    val hindiLabel: String,
    val englishLabel: String,
    val classes: List<String>
) {
    PRE_PRIMARY(
        hindiLabel = "प्री-प्राइमरी विंग (Nursery–KG2)",
        englishLabel = "Pre-Primary Wing",
        classes = listOf("Nursery", "LKG", "UKG", "KG-1", "KG-2")
    ),
    PRIMARY(
        hindiLabel = "प्राइमरी विंग (कक्षा 1–5)",
        englishLabel = "Primary Wing",
        classes = listOf("1", "2", "3", "4", "5")
    ),
    MIDDLE(
        hindiLabel = "मिडिल विंग (कक्षा 6–8)",
        englishLabel = "Middle Wing",
        classes = listOf("6", "7", "8")
    ),
    HIGH_SCHOOL(
        hindiLabel = "हाई स्कूल विंग (कक्षा 9–10)",
        englishLabel = "High School Wing",
        classes = listOf("9", "10")
    ),
    HIGHER_SECONDARY(
        hindiLabel = "हायर सेकेंडरी विंग (कक्षा 11–12)",
        englishLabel = "Higher Secondary Wing",
        classes = listOf("11", "12")
    );

    fun containsClass(className: String): Boolean {
        val norm = className.trim()
        return classes.any { it.equals(norm, ignoreCase = true) }
    }

    companion object {
        fun safeValueOf(raw: String?): SchoolWing? {
            val norm = raw?.trim()?.uppercase(Locale.ROOT)?.replace('-', '_')?.replace(' ', '_') ?: return null
            return entries.firstOrNull { it.name == norm }
        }

        fun wingForClass(className: String): SchoolWing? {
            val norm = className.trim()
            return entries.firstOrNull { it.containsClass(norm) }
        }
    }
}

/**
 * Configurable Access Level for a Wing In-charge assignment.
 */
enum class WingAccessLevel(val hindiLabel: String, val englishLabel: String) {
    VIEWER_ONLY("केवल दर्शक (Read Only)", "Viewer Only"),
    LIMITED_CLASS("सीमित कक्षा पहुँच", "Limited Class Access"),
    SELECTED_MODULE("चयनित मॉड्यूल पहुँच", "Selected Module Access"),
    REPORT_ONLY("केवल रिपोर्ट पहुँच", "Report-Only Access"),
    CUSTOM("कस्टम अनुमतियाँ", "Custom Permissions");

    companion object {
        fun safeValueOf(raw: String?): WingAccessLevel =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: VIEWER_ONLY
    }
}

/**
 * Lifecycle state of a Wing In-charge permission grant.
 * Suspended, Revoked, or Expired access stops immediately across UI, ViewModels, and Firestore rules.
 */
enum class WingAccessStatus(val hindiLabel: String, val englishLabel: String) {
    ACTIVE("सक्रिय", "Active"),
    SUSPENDED("निलंबित", "Suspended"),
    REVOKED("निरस्त", "Revoked"),
    EXPIRED("अवधि समाप्त", "Expired");

    companion object {
        fun safeValueOf(raw: String?): WingAccessStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: REVOKED
    }
}

/**
 * Individual school modules controllable per Wing In-charge.
 */
enum class WingModuleKey(
    val hindiLabel: String,
    val englishLabel: String,
    val isReportModule: Boolean = false
) {
    STUDENT_INFORMATION("विद्यार्थी जानकारी", "Student Information"),
    ATTENDANCE_DASHBOARD("उपस्थिति डैशबोर्ड", "Attendance Dashboard"),
    ATTENDANCE_REPORTS("उपस्थिति रिपोर्ट्स", "Attendance Reports", isReportModule = true),
    EXAMINATION_REPORTS("परीक्षा रिपोर्ट्स", "Examination Reports", isReportModule = true),
    PUBLISHED_RESULTS("प्रकाशित परिणाम", "Published Results", isReportModule = true),
    TIMETABLE("समय-सारिणी (Timetable)", "Timetable"),
    DAKSHATA("दक्षता ट्रैकर", "Dakshata"),
    PRATIBHA_PARV("प्रतिभा पर्व", "Pratibha Parv"),
    FLN("FLN बुनियादी साक्षरता", "FLN"),
    HOMEWORK("गृहकार्य / पाठ योजना", "Homework & Lesson Plans"),
    TRANSPORT_REPORTS("परिवहन रिपोर्ट्स", "Transport Reports", isReportModule = true),
    LEAVE_REPORTS("अवकाश आवेदन व रिपोर्ट", "Leave Applications & Reports", isReportModule = true);

    companion object {
        fun safeValueOf(raw: String?): WingModuleKey? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

/**
 * Granular action permissions configurable independently per module.
 * All default to OFF (`false`) unless explicitly enabled by Super Admin or authorized Principal.
 */
enum class WingModuleAction(
    val hindiLabel: String,
    val englishLabel: String,
    val isWriteAction: Boolean
) {
    VIEW("देखें (View)", "View", isWriteAction = false),
    ADD("जोड़ें (Add)", "Add", isWriteAction = true),
    EDIT("संपादित करें (Edit)", "Edit", isWriteAction = true),
    DELETE("हटाएँ (Delete)", "Delete", isWriteAction = true),
    SUBMIT("सबमिट करें (Submit)", "Submit", isWriteAction = true),
    APPROVE("स्वीकृत करें (Approve)", "Approve", isWriteAction = true),
    REJECT("अस्वीकृत करें (Reject)", "Reject", isWriteAction = true),
    DOWNLOAD_REPORTS("रिपोर्ट डाउनलोड", "Download Reports", isWriteAction = false),
    GENERATE_PDF("PDF बनाएँ", "Generate PDF", isWriteAction = false);

    companion object {
        fun safeValueOf(raw: String?): WingModuleAction? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

/**
 * Report visibility scopes configurable for Wing In-charge.
 */
enum class WingReportScope(val hindiLabel: String, val englishLabel: String) {
    ASSIGNED_WING("आवंटित विंग रिपोर्ट", "Assigned Wing Reports"),
    SELECTED_CLASSES("चयनित कक्षा रिपोर्ट", "Selected Class Reports"),
    SELECTED_SECTIONS("चयनित सेक्शन रिपोर्ट", "Selected Section Reports"),
    CROSS_WING_CONSOLIDATED("अन्य विंग समेकित रिपोर्ट", "Cross-Wing Consolidated Reports"),
    SCHOOL_WIDE_SUMMARY("संपूर्ण विद्यालय सारांश रिपोर्ट", "School-Wide Summary Reports");

    companion object {
        fun safeValueOf(raw: String?): WingReportScope? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

/**
 * Per-module granular action flags. Every action defaults to OFF (`false`).
 */
@Keep
@IgnoreExtraProperties
data class WingModulePermissionSet(
    val view: Boolean = false,
    val add: Boolean = false,
    val edit: Boolean = false,
    val delete: Boolean = false,
    val submit: Boolean = false,
    val approve: Boolean = false,
    val reject: Boolean = false,
    val downloadReports: Boolean = false,
    val generatePdf: Boolean = false
) {
    fun allows(action: WingModuleAction): Boolean = when (action) {
        WingModuleAction.VIEW -> view
        WingModuleAction.ADD -> add
        WingModuleAction.EDIT -> edit
        WingModuleAction.DELETE -> delete
        WingModuleAction.SUBMIT -> submit
        WingModuleAction.APPROVE -> approve
        WingModuleAction.REJECT -> reject
        WingModuleAction.DOWNLOAD_REPORTS -> downloadReports
        WingModuleAction.GENERATE_PDF -> generatePdf
    }

    fun withAction(action: WingModuleAction, enabled: Boolean): WingModulePermissionSet = when (action) {
        WingModuleAction.VIEW -> copy(view = enabled)
        WingModuleAction.ADD -> copy(add = enabled)
        WingModuleAction.EDIT -> copy(edit = enabled)
        WingModuleAction.DELETE -> copy(delete = enabled)
        WingModuleAction.SUBMIT -> copy(submit = enabled)
        WingModuleAction.APPROVE -> copy(approve = enabled)
        WingModuleAction.REJECT -> copy(reject = enabled)
        WingModuleAction.DOWNLOAD_REPORTS -> copy(downloadReports = enabled)
        WingModuleAction.GENERATE_PDF -> copy(generatePdf = enabled)
    }

    fun stripWriteActions(): WingModulePermissionSet = copy(
        add = false,
        edit = false,
        delete = false,
        submit = false,
        approve = false,
        reject = false
    )

    val hasAnyPermission: Boolean
        get() = view || add || edit || delete || submit || approve || reject || downloadReports || generatePdf

    val hasAnyWritePermission: Boolean
        get() = add || edit || delete || submit || approve || reject

    fun toFirestoreMap(): Map<String, Boolean> = mapOf(
        "view" to view,
        "add" to add,
        "edit" to edit,
        "delete" to delete,
        "submit" to submit,
        "approve" to approve,
        "reject" to reject,
        "downloadReports" to downloadReports,
        "generatePdf" to generatePdf
    )

    fun activeActionLabels(): List<String> = WingModuleAction.entries.filter { allows(it) }.map { it.englishLabel }

    companion object {
        val ALL_OFF = WingModulePermissionSet()
        val VIEW_ONLY = WingModulePermissionSet(view = true)
        val REPORT_VIEW_AND_PDF = WingModulePermissionSet(view = true, downloadReports = true, generatePdf = true)

        fun fromMap(raw: Map<String, Any?>?): WingModulePermissionSet {
            if (raw == null) return ALL_OFF
            return WingModulePermissionSet(
                view = raw["view"] == true,
                add = raw["add"] == true,
                edit = raw["edit"] == true,
                delete = raw["delete"] == true,
                submit = raw["submit"] == true,
                approve = raw["approve"] == true,
                reject = raw["reject"] == true,
                downloadReports = raw["downloadReports"] == true,
                generatePdf = raw["generatePdf"] == true
            )
        }
    }
}

/**
 * Immutable change-history record attached to a Wing In-charge assignment whenever
 * Super Admin / authorized Principal grants, edits, suspends, or revokes permissions.
 */
@Keep
@IgnoreExtraProperties
data class WingPermissionChangeEntry(
    val userUid: String = "",
    val userName: String = "",
    val previousPermissionsSummary: String = "",
    val newPermissionsSummary: String = "",
    val changedByUid: String = "",
    val changedByName: String = "",
    val changedByRole: String = "",
    val changedAtMillis: Long = 0L,
    val changedDateTimeIst: String = "",
    val reason: String = ""
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "userUid" to userUid,
        "userName" to userName,
        "previousPermissionsSummary" to previousPermissionsSummary.take(500),
        "newPermissionsSummary" to newPermissionsSummary.take(500),
        "changedByUid" to changedByUid,
        "changedByName" to changedByName.take(120),
        "changedByRole" to changedByRole,
        "changedAtMillis" to changedAtMillis,
        "changedDateTimeIst" to changedDateTimeIst.take(60),
        "reason" to reason.take(300)
    )

    companion object {
        fun fromMap(raw: Map<String, Any?>?): WingPermissionChangeEntry {
            if (raw == null) return WingPermissionChangeEntry()
            return WingPermissionChangeEntry(
                userUid = raw["userUid"]?.toString().orEmpty(),
                userName = raw["userName"]?.toString().orEmpty(),
                previousPermissionsSummary = raw["previousPermissionsSummary"]?.toString().orEmpty(),
                newPermissionsSummary = raw["newPermissionsSummary"]?.toString().orEmpty(),
                changedByUid = raw["changedByUid"]?.toString().orEmpty(),
                changedByName = raw["changedByName"]?.toString().orEmpty(),
                changedByRole = raw["changedByRole"]?.toString().orEmpty(),
                changedAtMillis = (raw["changedAtMillis"] as? Number)?.toLong() ?: 0L,
                changedDateTimeIst = raw["changedDateTimeIst"]?.toString().orEmpty(),
                reason = raw["reason"]?.toString().orEmpty()
            )
        }
    }
}
