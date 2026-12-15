package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

/**
 * Priority level for real-time school-wide announcements and emergency broadcasts.
 */
enum class AnnouncementPriority(
    val hindiLabel: String,
    val englishLabel: String,
    val sortWeight: Int
) {
    EMERGENCY("आपातकालीन अलर्ट", "Emergency Alert", 0),
    URGENT("अत्यावश्यक सूचना", "Urgent Notice", 1),
    INFO("सामान्य सूचना", "Announcement", 2);

    companion object {
        fun safeValueOf(raw: String?): AnnouncementPriority =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: INFO
    }
}

/**
 * Target audience scope for Principal/Admin broadcasts.
 */
enum class AnnouncementAudience(
    val hindiLabel: String,
    val englishLabel: String
) {
    ALL("सभी उपयोगकर्ता (All)", "All Registered Users"),
    TEACHERS("शिक्षक एवं स्टाफ", "Teachers & Staff"),
    STUDENTS_PARENTS("विद्यार्थी एवं अभिभावक", "Students & Parents"),
    TRANSPORT("बस चालक एवं कंडक्टर", "Transport Crew");

    fun matchesRole(role: StaffRole): Boolean = when (this) {
        ALL -> true
        TEACHERS -> role.isAdminOrPrincipal ||
            role == StaffRole.WING_INCHARGE ||
            role == StaffRole.CLASS_TEACHER ||
            role == StaffRole.TEACHER || role == StaffRole.STAFF ||
            role == StaffRole.COMPUTER_OPERATOR || role == StaffRole.REPORT_VIEWER
        STUDENTS_PARENTS -> role.isAdminOrPrincipal ||
            role == StaffRole.STUDENT || role == StaffRole.PARENT
        TRANSPORT -> role.isAdminOrPrincipal ||
            role == StaffRole.DRIVER || role == StaffRole.CONDUCTOR
    }

    companion object {
        fun safeValueOf(raw: String?): AnnouncementAudience =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ALL
    }
}

/**
 * Official class WhatsApp group invite link stored in Firestore (`class_whatsapp_groups`).
 * Class teachers and Principal/Admin manage links; students & parents access them on their dashboard.
 */
@Keep
@IgnoreExtraProperties
data class ClassWhatsAppGroupLink(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val className: String = "",
    val section: String = "A",
    val groupName: String = "",
    val inviteUrl: String = "",
    val description: String = "",
    val classTeacherUserId: String = "",
    val classTeacherName: String = "",
    val active: Boolean = true,
    val updatedByUid: String = "",
    val updatedByName: String = "",
    val updatedByRole: String = StaffRole.TEACHER.name,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val classSectionKey: String
        get() = "${className.trim().uppercase()}-${section.trim().ifBlank { "A" }.uppercase()}"

    val displayClassLabel: String
        get() = "कक्षा ${className.trim()}-${section.trim().ifBlank { "A" }}"

    val hasValidInviteLink: Boolean
        get() = inviteUrl.trim().startsWith("https://chat.whatsapp.com/", ignoreCase = true) &&
            inviteUrl.trim().length > "https://chat.whatsapp.com/".length
}

/**
 * Auto-disappear preset options for Urgent Notices / Top Bar Notifications.
 */
enum class AnnouncementExpiryPreset(
    val hindiLabel: String,
    val englishLabel: String,
    val durationHours: Long?
) {
    HOURS_24("24 घंटे", "24 Hours", 24L),
    DAYS_3("3 दिन", "3 Days", 72L),
    DAYS_7("7 दिन", "7 Days", 168L),
    CUSTOM("कस्टम दिनांक व समय", "Custom Date & Time", null);
}

/**
 * Real-time school-wide urgent announcement or emergency alert stored in Firestore (`school_announcements`).
 * Created/managed by Principal/Admin and streamed in real time to all registered user dashboards.
 * Supports optional/scheduled auto-disappear expiry (`expiresAtMillis`) for top-bar banners while preserving
 * expired items in the Notice Center archive.
 */
@Keep
@IgnoreExtraProperties
data class SchoolAnnouncement(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val title: String = "",
    val message: String = "",
    val priority: String = AnnouncementPriority.URGENT.name,
    val targetAudience: String = AnnouncementAudience.ALL.name,
    val pinned: Boolean = false,
    val active: Boolean = true,
    val createdByUid: String = "",
    val createdByName: String = "",
    val createdByRole: String = StaffRole.PRINCIPAL.name,
    val createdAtMillis: Long = 0L,
    val expiresAtMillis: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val priorityEnum: AnnouncementPriority
        get() = AnnouncementPriority.safeValueOf(priority)

    val audienceEnum: AnnouncementAudience
        get() = AnnouncementAudience.safeValueOf(targetAudience)

    val isHighUrgency: Boolean
        get() = priorityEnum == AnnouncementPriority.EMERGENCY || priorityEnum == AnnouncementPriority.URGENT

    fun isExpiredAt(nowMillis: Long = System.currentTimeMillis()): Boolean =
        expiresAtMillis > 0L && nowMillis >= expiresAtMillis

    fun isVisibleInTopBanner(nowMillis: Long = System.currentTimeMillis()): Boolean =
        active && !isExpiredAt(nowMillis)
}
