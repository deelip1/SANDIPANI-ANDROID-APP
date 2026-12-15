package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.AnnouncementAudience
import com.example.data.model.AnnouncementExpiryPreset
import com.example.data.model.AnnouncementPriority
import com.example.data.model.ClassWhatsAppGroupLink
import com.example.data.model.SchoolAnnouncement
import com.example.data.model.StaffRole
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Pure business logic & Android notification helper for:
 * 1) Official Class WhatsApp Group invite link validation, doc ID generation, and teacher scoping.
 * 2) Real-time Principal Urgent Announcements / Emergency Alerts filtering, sorting, and system notifications.
 */
object CommunicationBroadcastHelper {

    private const val URGENT_ALERT_CHANNEL_ID = "school_urgent_broadcasts_v1"
    private const val URGENT_ALERT_CHANNEL_NAME = "विद्यालय आपातकालीन अलर्ट एवं सूचनाएँ"
    private val WHATSAPP_INVITE_REGEX = Regex("^https://chat\\.whatsapp\\.com/[A-Za-z0-9._~:/?#\\[\\]@!$&'()*+,;=-]+$")

    /**
     * Normalizes user-entered invite URL (trims whitespace, promotes http://chat.whatsapp.com to https://).
     */
    fun normalizeWhatsAppInviteUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        return when {
            trimmed.startsWith("chat.whatsapp.com/", ignoreCase = true) -> "https://$trimmed"
            trimmed.startsWith("http://chat.whatsapp.com/", ignoreCase = true) ->
                "https://" + trimmed.removePrefix("http://").removePrefix("HTTP://")
            else -> trimmed
        }
    }

    /**
     * Strictly validates that a non-empty invite URL is an official `https://chat.whatsapp.com/...` invite link.
     * Matches our Firestore security rule (`^https://chat\\.whatsapp\\.com/.+`).
     */
    fun isValidWhatsAppInviteUrl(url: String): Boolean {
        val normalized = normalizeWhatsAppInviteUrl(url)
        if (normalized.isBlank()) return false
        if (normalized.length > 300) return false
        return WHATSAPP_INVITE_REGEX.matches(normalized)
    }

    /**
     * Deterministic Firestore document ID for a class-section's official WhatsApp group link.
     */
    fun buildWhatsAppGroupDocId(ownerId: String, className: String, section: String): String {
        val cleanOwner = ownerId.trim().take(24).replace(Regex("[^A-Za-z0-9_-]"), "")
        val cleanClass = className.trim().uppercase(Locale.ROOT).replace(Regex("[^A-Za-z0-9]"), "")
        val cleanSection = section.trim().ifBlank { "A" }.uppercase(Locale.ROOT).replace(Regex("[^A-Za-z0-9]"), "")
        return "wa_${cleanOwner}_${cleanClass}_${cleanSection}"
    }

    /**
     * Checks whether a user with [effectiveRole] and [teacherScope] can create/edit/delete
     * the official WhatsApp group link for `(className, section)`.
     */
    fun canEditClassWhatsAppGroup(
        effectiveRole: StaffRole,
        teacherScope: TeacherClassAccessScope,
        className: String,
        section: String
    ): Boolean {
        if (effectiveRole.isAdminOrPrincipal) return true
        if (effectiveRole != StaffRole.TEACHER && effectiveRole != StaffRole.CLASS_TEACHER) return false
        if (!teacherScope.isRestrictedToAssignedClasses) return true
        return teacherScope.canAccessClass(className, section)
    }

    /**
     * Orders class WhatsApp groups so the user's own assigned class (or matching student class)
     * appears first, followed by class/section alphabetical order.
     */
    fun prioritizeWhatsAppGroupsForUser(
        groups: List<ClassWhatsAppGroupLink>,
        preferredClass: String?,
        preferredSection: String?,
        onlyActiveWithValidLink: Boolean = false
    ): List<ClassWhatsAppGroupLink> {
        val prefCls = preferredClass?.trim()?.uppercase(Locale.ROOT).orEmpty()
        val prefSec = preferredSection?.trim()?.uppercase(Locale.ROOT).orEmpty()
        val filtered = if (onlyActiveWithValidLink) {
            groups.filter { it.active && it.hasValidInviteLink }
        } else {
            groups
        }
        return filtered.sortedWith(
            compareBy<ClassWhatsAppGroupLink>(
                { group ->
                    val clsMatch = prefCls.isNotBlank() && group.className.trim().equals(prefCls, ignoreCase = true)
                    val secMatch = prefSec.isBlank() || group.section.trim().equals(prefSec, ignoreCase = true)
                    if (clsMatch && secMatch) 0 else if (clsMatch) 1 else 2
                },
                { it.className.toIntOrNull() ?: 999 },
                { it.className.lowercase(Locale.ROOT) },
                { it.section.lowercase(Locale.ROOT) }
            )
        )
    }

    /**
     * Computes scheduled auto-disappear timestamp (`expiresAtMillis`) from a quick preset
     * (`24 Hours`, `3 Days`, `7 Days`) or custom date (`YYYY-MM-DD`) and time (`HH:mm`).
     * Returns null when custom date/time is invalid or already in the past.
     */
    fun computeExpiryMillis(
        preset: AnnouncementExpiryPreset,
        customDateIso: String = "",
        customTimeHm: String = "23:59",
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        val hours = preset.durationHours
        if (hours != null) {
            return nowMillis + hours * 3_600_000L
        }
        val parsed = parseCustomExpiryMillis(customDateIso, customTimeHm) ?: return null
        return parsed.takeIf { it > nowMillis + 60_000L }
    }

    fun parseCustomExpiryMillis(dateIso: String, timeHm: String): Long? {
        val cleanDate = dateIso.trim()
        val cleanTime = timeHm.trim().ifBlank { "23:59" }
        val dateMatch = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").matchEntire(cleanDate) ?: return null
        val timeMatch = Regex("^(\\d{1,2}):(\\d{2})$").matchEntire(cleanTime) ?: return null
        val year = dateMatch.groupValues[1].toIntOrNull() ?: return null
        val month = dateMatch.groupValues[2].toIntOrNull() ?: return null
        val day = dateMatch.groupValues[3].toIntOrNull() ?: return null
        val hour = timeMatch.groupValues[1].toIntOrNull() ?: return null
        val minute = timeMatch.groupValues[2].toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31 || hour !in 0..23 || minute !in 0..59) return null
        return try {
            val cal = Calendar.getInstance().apply {
                isLenient = false
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            cal.timeInMillis
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Default suggested custom expiry date (3 days from now, formatted YYYY-MM-DD).
     */
    fun defaultCustomExpiryDateIso(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis + 3L * 24L * 3_600_000L
        }
        return String.format(
            Locale.ROOT,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    /**
     * Filters announcements eligible for the Top Bar Urgent Banner:
     * must be active, NOT expired as of [nowMillis], and NOT dismissed in the current session.
     */
    fun filterActiveBannerAnnouncements(
        announcements: List<SchoolAnnouncement>,
        dismissedIds: Set<String>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SchoolAnnouncement> = announcements
        .filter { ann ->
            ann.isVisibleInTopBanner(nowMillis) && ann.id !in dismissedIds
        }
        .sortedWith(
            compareBy<SchoolAnnouncement>(
                { !it.pinned },
                { it.priorityEnum.sortWeight },
                { -it.createdAtMillis }
            )
        )

    /**
     * Filters announcements relevant to [role] for the Notice Center.
     * Expired notices remain archived in Notice Center history, ordered after currently active ones.
     */
    fun filterAndSortAnnouncementsForRole(
        announcements: List<SchoolAnnouncement>,
        role: StaffRole,
        includeInactiveForAdmin: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SchoolAnnouncement> {
        val isAdmin = role.isAdminOrPrincipal
        return announcements
            .filter { ann ->
                val activeOk = ann.active || (includeInactiveForAdmin && isAdmin)
                val audienceOk = isAdmin || ann.audienceEnum.matchesRole(role)
                activeOk && audienceOk
            }
            .sortedWith(
                compareBy<SchoolAnnouncement>(
                    { !it.active },
                    { it.isExpiredAt(nowMillis) },
                    { !it.pinned },
                    { it.priorityEnum.sortWeight },
                    { -it.createdAtMillis }
                )
            )
    }

    /**
     * Identifies newly arrived active, non-expired announcements (for triggering instant heads-up notifications
     * and in-app emergency alert banners when the Principal broadcasts in real time).
     */
    fun findNewlyArrivedAlerts(
        previousIds: Set<String>,
        currentAnnouncements: List<SchoolAnnouncement>,
        currentUserUid: String,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SchoolAnnouncement> {
        if (previousIds.isEmpty()) return emptyList()
        return currentAnnouncements.filter { ann ->
            ann.isVisibleInTopBanner(nowMillis) &&
                ann.id.isNotBlank() &&
                ann.id !in previousIds &&
                ann.createdByUid != currentUserUid
        }
    }

    /**
     * Formats broadcast timestamp into concise Indian date/time display.
     */
    fun formatBroadcastTime(millis: Long): String {
        if (millis <= 0L) return "अभी"
        return try {
            val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale("hi", "IN"))
            fmt.format(Date(millis))
        } catch (_: Exception) {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).format(Date(millis))
        }
    }

    /**
     * Formats scheduled auto-disappear expiry date/time for display in top bar banner and Notice Center.
     */
    fun formatExpiryLabel(expiresAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (expiresAtMillis <= 0L) return ""
        val formatted = formatBroadcastTime(expiresAtMillis)
        return if (nowMillis >= expiresAtMillis) {
            "समाप्त (Expired): $formatted"
        } else {
            "स्वतः समाप्ति: $formatted"
        }
    }

    /**
     * Posts a high-priority local Android notification when a real-time Emergency/Urgent
     * school broadcast arrives from Firestore, respecting Android 13+ POST_NOTIFICATIONS.
     */
    fun postUrgentAlertNotificationIfPermitted(
        context: Context,
        announcement: SchoolAnnouncement
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        ensureNotificationChannel(context)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            announcement.id.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prefix = when (announcement.priorityEnum) {
            AnnouncementPriority.EMERGENCY -> "🚨 आपातकालीन अलर्ट: "
            AnnouncementPriority.URGENT -> "📢 अत्यावश्यक सूचना: "
            AnnouncementPriority.INFO -> "📌 विद्यालय सूचना: "
        }

        val notifPriority = when (announcement.priorityEnum) {
            AnnouncementPriority.EMERGENCY -> NotificationCompat.PRIORITY_MAX
            AnnouncementPriority.URGENT -> NotificationCompat.PRIORITY_HIGH
            AnnouncementPriority.INFO -> NotificationCompat.PRIORITY_DEFAULT
        }

        val notification = NotificationCompat.Builder(context, URGENT_ALERT_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(prefix + announcement.title)
            .setContentText(announcement.message)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("${announcement.message}\n— ${announcement.createdByName.ifBlank { "प्राचार्य" }}")
            )
            .setPriority(notifPriority)
            .setCategory(
                if (announcement.priorityEnum == AnnouncementPriority.EMERGENCY) {
                    NotificationCompat.CATEGORY_ALARM
                } else {
                    NotificationCompat.CATEGORY_MESSAGE
                }
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            val notifId = 8000 + (announcement.id.hashCode() and 0x0FFF)
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (mgr.getNotificationChannel(URGENT_ALERT_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    URGENT_ALERT_CHANNEL_ID,
                    URGENT_ALERT_CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "प्राचार्य द्वारा प्रसारित आपातकालीन अलर्ट और विद्यालय-व्यापी तत्काल सूचनाएँ"
                    enableVibration(true)
                    enableLights(true)
                }
                mgr.createNotificationChannel(channel)
            }
        }
    }

    /**
     * Built-in quick templates for Principal urgent broadcasts.
     */
    data class BroadcastQuickTemplate(
        val label: String,
        val title: String,
        val message: String,
        val priority: AnnouncementPriority,
        val audience: AnnouncementAudience
    )

    fun formatAuthorRoleBadge(createdByRole: String): String = when (createdByRole.trim().uppercase()) {
        "PRINCIPAL" -> "प्राचार्य (Principal)"
        "VICE_PRINCIPAL" -> "उप-प्राचार्य (Vice Principal)"
        "SUPER_ADMIN", "ADMIN" -> "एडमिन (Admin)"
        "TEACHER" -> "शिक्षक (Teacher)"
        else -> "विद्यालय प्रशासन"
    }

    val PRINCIPAL_QUICK_TEMPLATES: List<BroadcastQuickTemplate> = listOf(
        BroadcastQuickTemplate(
            label = "आपातकालीन अवकाश",
            title = "आपातकालीन विद्यालय अवकाश सूचना",
            message = "अत्यधिक वर्षा / प्रशासनिक आदेश के कारण आज विद्यालय में अवकाश घोषित किया जाता है। सभी विद्यार्थी एवं अभिभावक सुरक्षित घर पर रहें।",
            priority = AnnouncementPriority.EMERGENCY,
            audience = AnnouncementAudience.ALL
        ),
        BroadcastQuickTemplate(
            label = "बस देरी अलर्ट",
            title = "विद्यालय बस संचालन समय में परिवर्तन",
            message = "ट्रैफ़िक / मौसम के कारण विद्यालय की बसें आज निर्धारित समय से लगभग 20 मिनट देरी से चलेंगी। कृपया बस स्टॉप पर धैर्य बनाए रखें।",
            priority = AnnouncementPriority.URGENT,
            audience = AnnouncementAudience.ALL
        ),
        BroadcastQuickTemplate(
            label = "आपातकालीन स्टाफ बैठक",
            title = "आवश्यक शिक्षक एवं स्टाफ बैठक (आज 1:30 बजे)",
            message = "सभी कक्षा शिक्षकों एवं स्टाफ सदस्यों को सूचित किया जाता है कि आज दोपहर 1:30 बजे प्राचार्य कक्ष में आवश्यक बैठक आयोजित है। उपस्थिति अनिवार्य है।",
            priority = AnnouncementPriority.URGENT,
            audience = AnnouncementAudience.TEACHERS
        ),
        BroadcastQuickTemplate(
            label = "अभिभावक बैठक (PTM)",
            title = "अभिभावक–शिक्षक बैठक (PTM) सूचना",
            message = "इस शनिवार प्रातः 9:30 से 12:30 बजे तक विद्यालय में अभिभावक–शिक्षक बैठक (PTM) आयोजित की गई है। सभी अभिभावकों से उपस्थिति का अनुरोध है।",
            priority = AnnouncementPriority.INFO,
            audience = AnnouncementAudience.STUDENTS_PARENTS
        )
    )

    val TEACHER_QUICK_TEMPLATES: List<BroadcastQuickTemplate> = listOf(
        BroadcastQuickTemplate(
            label = "इकाई परीक्षा / टेस्ट",
            title = "कक्षा इकाई परीक्षण (Unit Test) सूचना",
            message = "सभी विद्यार्थियों को सूचित किया जाता है कि आगामी कार्यदिवस में कक्षा का इकाई परीक्षण आयोजित होगा। कृपया समय पर एवं पूरी तैयारी के साथ उपस्थित हों।",
            priority = AnnouncementPriority.URGENT,
            audience = AnnouncementAudience.ALL
        ),
        BroadcastQuickTemplate(
            label = "गृहकार्य / प्रोजेक्ट",
            title = "गृहकार्य एवं प्रोजेक्ट जमा करने की सूचना",
            message = "सभी विद्यार्थी अपना दिया गया विषय प्रोजेक्ट एवं गृहकार्य कॉपी कल विद्यालय में अवश्य जमा करें।",
            priority = AnnouncementPriority.INFO,
            audience = AnnouncementAudience.STUDENTS_PARENTS
        ),
        BroadcastQuickTemplate(
            label = "अभिभावक संवाद",
            title = "कक्षा अभिभावक–शिक्षक संवाद (PTM)",
            message = "अभिभावकों से अनुरोध है कि विद्यार्थियों की मासिक प्रगति एवं उपस्थिति समीक्षा हेतु निर्धारित समय पर कक्षा शिक्षक से अवश्य मिलें।",
            priority = AnnouncementPriority.INFO,
            audience = AnnouncementAudience.STUDENTS_PARENTS
        ),
        BroadcastQuickTemplate(
            label = "अतिरिक्त कक्षा",
            title = "अतिरिक्त पुनरावृत्ति कक्षा (Revision Class) सूचना",
            message = "आगामी परीक्षा की तैयारी हेतु कल विद्यालय समय के उपरांत 45 मिनट की विशेष पुनरावृत्ति कक्षा आयोजित की जाएगी।",
            priority = AnnouncementPriority.URGENT,
            audience = AnnouncementAudience.ALL
        )
    )
}
