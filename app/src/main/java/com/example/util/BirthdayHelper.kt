package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Base64
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.Student
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class BirthdayMessageLanguage(
    val hindiLabel: String,
    val englishLabel: String
) {
    HINDI("हिंदी", "Hindi"),
    ENGLISH("English", "English"),
    BILINGUAL("दोनों (हिं + Eng)", "Hindi + English")
}

enum class BirthdayCelebrantCategory(val labelHi: String, val labelEn: String) {
    STUDENT("विद्यार्थी", "Student"),
    TEACHER("शिक्षक", "Teacher"),
    STAFF("स्टाफ", "Staff")
}

data class BirthdayWishTemplate(
    val id: String,
    val titleHindi: String,
    val titleEnglish: String,
    val buildHindi: (BirthdayCelebrant, String) -> String,
    val buildEnglish: (BirthdayCelebrant, String) -> String
)

data class BirthdayCelebrant(
    val id: String,
    val name: String,
    val isTeacherOrStaff: Boolean,
    val roleLabel: String,
    val subtitle: String,
    val classKey: String,
    val dateOfBirth: String,
    val mobileNumber: String,
    val photoBase64: String,
    val isToday: Boolean,
    val daysUntil: Int,
    val category: BirthdayCelebrantCategory = if (isTeacherOrStaff) BirthdayCelebrantCategory.STAFF else BirthdayCelebrantCategory.STUDENT,
    val birthMonthOneBased: Int = BirthdayHelper.parseDayAndMonth(dateOfBirth)?.second ?: 0
)

object BirthdayHelper {

    private const val CHANNEL_ID = "sandipani_birthday_notifications"
    private const val CHANNEL_NAME = "जन्मदिन सूचनाएँ (Birthday Alerts)"
    const val NOTIFICATION_ID_BIRTHDAY = 202601
    const val ACTION_DISMISS_BIRTHDAY_NOTIFICATION = "com.example.ACTION_DISMISS_BIRTHDAY_NOTIFICATION"
    const val EXTRA_OPEN_BIRTHDAY_TAB = "extra_open_birthday_tab"

    private const val PREFS_NAME = "sandipani_birthday_prefs"
    private const val KEY_BANNER_DISMISSED_DATE = "banner_dismissed_date"
    private const val KEY_LAST_NOTIF_SIGNATURE = "last_notif_signature"
    private const val KEY_DISMISSED_IDS_PREFIX = "dismissed_ids_"
    private const val KEY_APPROVED_POSTERS_PREFIX = "approved_posters_"
    private const val KEY_REMINDERS_ENABLED = "birthday_auto_reminders_enabled"

    private val MONTH_SHORT_EN = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    val studentTemplates: List<BirthdayWishTemplate> = listOf(
        BirthdayWishTemplate(
            id = "stu_blessings",
            titleHindi = "शुभकामनाएँ एवं आशीर्वाद",
            titleEnglish = "Warm Blessings",
            buildHindi = { person, schoolHi ->
                "🎂 जन्मदिन की हार्दिक शुभकामनाएँ प्रिय ${person.name} (${person.subtitle})! 🎉\n" +
                    "$schoolHi परिवार की ओर से आपके उज्ज्वल भविष्य, उत्तम स्वास्थ्य, दीर्घायु और अपार सफलता की मंगलकामनाएँ। सदैव मुस्कुराते रहें और आगे बढ़ते रहें! 🌟💐"
            },
            buildEnglish = { person, schoolEn ->
                "🎂 Happy Birthday, Dear ${person.name} (${person.subtitle})! 🎉\n" +
                    "Warmest wishes from the entire $schoolEn family. May your year ahead be filled with good health, joy, learning, and great success. Keep shining bright! 🌟💐"
            }
        ),
        BirthdayWishTemplate(
            id = "stu_success",
            titleHindi = "उज्ज्वल भविष्य व सफलता",
            titleEnglish = "Bright Future",
            buildHindi = { person, schoolHi ->
                "🎉 जन्मदिन मुबारक हो ${person.name}! 🎂\n" +
                    "ईश्वर आपको ज्ञान, संस्कार और सफलता की नई ऊँचाइयाँ प्रदान करें। आप अपने माता-पिता और $schoolHi का नाम रोशन करें — यही हमारी शुभकामना है! ✨📚"
            },
            buildEnglish = { person, schoolEn ->
                "🎉 Wishing you a very Happy Birthday, ${person.name}! 🎂\n" +
                    "May this special day bring new dreams, strong confidence, and wonderful achievements in your studies and life. Proud to have you at $schoolEn! ✨📚"
            }
        ),
        BirthdayWishTemplate(
            id = "stu_joy",
            titleHindi = "हर्षोल्लास बधाई",
            titleEnglish = "Joyful Celebration",
            buildHindi = { person, schoolHi ->
                "🎈 ढेरों खुशियाँ और जन्मदिन की बधाइयाँ ${person.name}! 🎂\n" +
                    "$schoolHi की ओर से आपके जीवन में हर दिन नई उमंग, खुशी और प्रगति आए। जन्मदिन की बहुत-बहुत शुभकामनाएँ! 🥳🎁"
            },
            buildEnglish = { person, schoolEn ->
                "🎈 Many Happy Returns of the Day, ${person.name}! 🎂\n" +
                    "Sending lots of happiness, smiles, and best wishes from $schoolEn. Have a fantastic birthday celebration! 🥳🎁"
            }
        )
    )

    val teacherTemplates: List<BirthdayWishTemplate> = listOf(
        BirthdayWishTemplate(
            id = "teacher_respect",
            titleHindi = "शिक्षक सम्मान एवं मार्गदर्शन",
            titleEnglish = "Respected Teacher Greeting",
            buildHindi = { person, schoolHi ->
                "🎂 जन्मदिन की हार्दिक शुभकामनाएँ आदरणीय ${person.name} जी (${person.subtitle})! 🎉\n" +
                    "$schoolHi परिवार की ओर से आपके उत्तम स्वास्थ्य, दीर्घायु और निरंतर प्रेरणादायक शिक्षण यात्रा की मंगलकामनाएँ। आपका मार्गदर्शन विद्यार्थियों का भविष्य संवारता है! 🙏💐"
            },
            buildEnglish = { person, schoolEn ->
                "🎂 Warm Birthday Wishes to Respected ${person.name} (${person.subtitle})! 🎉\n" +
                    "On behalf of the entire $schoolEn family, we wish you good health, joy, and continued excellence in inspiring young minds. Thank you for your dedicated teaching! 🙏💐"
            }
        ),
        BirthdayWishTemplate(
            id = "teacher_gratitude",
            titleHindi = "कृतज्ञता एवं आभार",
            titleEnglish = "Gratitude & Best Wishes",
            buildHindi = { person, schoolHi ->
                "🌟 सादर जन्मदिन शुभकामनाएँ आदरणीय ${person.name} जी! 🎂\n" +
                    "विद्यार्थियों के सर्वांगीण विकास में आपके अमूल्य योगदान के लिए हृदय से आभार। $schoolHi परिवार आपके मंगलमय जीवन की कामना करता है! ✨🙏"
            },
            buildEnglish = { person, schoolEn ->
                "🌟 Happy Birthday, Respected ${person.name}! 🎂\n" +
                    "We deeply value your dedication and mentorship to our students. Wishing you a fulfilling, healthy, and joyful year ahead from $schoolEn! ✨🙏"
            }
        ),
        BirthdayWishTemplate(
            id = "teacher_prosperity",
            titleHindi = "सुख-समृद्धि व स्वास्थ्य",
            titleEnglish = "Health & Prosperity",
            buildHindi = { person, schoolHi ->
                "💐 जन्मदिन की अनंत शुभकामनाएँ ${person.name} जी! 🎂\n" +
                    "ईश्वर से प्रार्थना है कि आपका जीवन सदैव खुशियों, उत्तम स्वास्थ्य और सफलताओं से परिपूर्ण रहे। $schoolHi परिवार की ओर से सादर बधाई! 🎉"
            },
            buildEnglish = { person, schoolEn ->
                "💐 Many Happy Returns of the Day, ${person.name}! 🎂\n" +
                    "May this birthday bring abundant happiness, peace, and prosperity to you and your family. Warm regards from $schoolEn! 🎉"
            }
        )
    )

    val staffAndOtherUserTemplates: List<BirthdayWishTemplate> = listOf(
        BirthdayWishTemplate(
            id = "staff_respect",
            titleHindi = "विद्यालय परिवार सम्मान बधाई",
            titleEnglish = "School Family Greeting",
            buildHindi = { person, schoolHi ->
                "🎂 जन्मदिन की हार्दिक शुभकामनाएँ आदरणीय ${person.name} जी (${person.roleLabel})! 🎉\n" +
                    "$schoolHi परिवार की ओर से आपके उत्तम स्वास्थ्य, दीर्घायु, सुख-समृद्धि एवं निरंतर सफलता की मंगलकामनाएँ। आपकी निष्ठा और सहयोग सराहनीय है! 🙏💐"
            },
            buildEnglish = { person, schoolEn ->
                "🎂 Warm Birthday Wishes to ${person.name} (${person.roleLabel})! 🎉\n" +
                    "On behalf of the entire $schoolEn family, we wish you wonderful health, happiness, peace, and continued success. Thank you for your dedicated service! 🙏💐"
            }
        ),
        BirthdayWishTemplate(
            id = "staff_health",
            titleHindi = "उत्तम स्वास्थ्य व दीर्घायु",
            titleEnglish = "Health & Prosperity",
            buildHindi = { person, schoolHi ->
                "🌟 जन्मदिन की अनंत शुभकामनाएँ ${person.name} जी! 🎂\n" +
                    "ईश्वर से प्रार्थना है कि आपका जीवन सदैव खुशियों, उत्तम स्वास्थ्य और सफलताओं से परिपूर्ण रहे। $schoolHi परिवार की ओर से सादर बधाई! ✨🎉"
            },
            buildEnglish = { person, schoolEn ->
                "🌟 Happy Birthday, ${person.name}! 🎂\n" +
                    "May your birthday be filled with joy and your year ahead bring good health, prosperity, and fulfilling moments. Warm regards from $schoolEn! ✨🎉"
            }
        ),
        BirthdayWishTemplate(
            id = "staff_gratitude",
            titleHindi = "कृतज्ञता एवं आभार",
            titleEnglish = "Appreciation & Gratitude",
            buildHindi = { person, schoolHi ->
                "💐 सादर जन्मदिन शुभकामनाएँ ${person.name} जी! 🎂\n" +
                    "विद्यालय परिवार के प्रति आपके समर्पण के लिए हृदय से आभार। $schoolHi आपके मंगलमय एवं यशस्वी जीवन की कामना करता है! 🥳🙏"
            },
            buildEnglish = { person, schoolEn ->
                "💐 Wishing a Wonderful Birthday to ${person.name}! 🎂\n" +
                    "We truly appreciate your dedication and contribution to our school community. Best wishes from everyone at $schoolEn! 🥳🙏"
            }
        )
    )

    fun templatesFor(isTeacherOrStaff: Boolean): List<BirthdayWishTemplate> =
        if (isTeacherOrStaff) staffAndOtherUserTemplates else studentTemplates

    fun templatesForCategory(category: BirthdayCelebrantCategory): List<BirthdayWishTemplate> = when (category) {
        BirthdayCelebrantCategory.STUDENT -> studentTemplates
        BirthdayCelebrantCategory.TEACHER -> teacherTemplates
        BirthdayCelebrantCategory.STAFF -> staffAndOtherUserTemplates
    }

    /**
     * Parses common Indian/ISO DOB formats (`DD/MM/YYYY`, `DD-MM-YYYY`, `DD.MM.YYYY`, `YYYY-MM-DD`)
     * into `(dayOfMonth, monthOneBased)`. Returns null if unparseable.
     */
    fun parseDayAndMonth(rawDob: String): Pair<Int, Int>? {
        val cleaned = rawDob.trim()
        if (cleaned.isBlank()) return null
        val parts = cleaned.split("/", "-", ".").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size != 3) return null
        val p0 = parts[0].toIntOrNull() ?: return null
        val p1 = parts[1].toIntOrNull() ?: return null
        val p2 = parts[2].toIntOrNull() ?: return null

        val (day, month) = if (parts[0].length == 4) {
            p2 to p1
        } else {
            p0 to p1
        }
        if (month !in 1..12 || day !in 1..31) return null
        return day to month
    }

    /**
     * Privacy-safe birthday date formatting: shows only Day & Month (e.g., `05 Dec`) by default,
     * hiding birth year and age unless [revealFullDate] is explicitly authorized.
     */
    fun formatPrivacySafeBirthday(rawDob: String, revealFullDate: Boolean = false): String {
        val cleaned = rawDob.trim()
        if (cleaned.isBlank()) return ""
        if (revealFullDate) return cleaned
        val dm = parseDayAndMonth(cleaned) ?: return ""
        val dayStr = dm.first.toString().padStart(2, '0')
        val monthStr = MONTH_SHORT_EN.getOrElse(dm.second - 1) { dm.second.toString() }
        return "$dayStr $monthStr"
    }

    fun isInCurrentMonth(rawDob: String, todayCal: Calendar = Calendar.getInstance()): Boolean {
        val dm = parseDayAndMonth(rawDob) ?: return false
        return dm.second == (todayCal.get(Calendar.MONTH) + 1)
    }

    /**
     * Computes days until the next occurrence of `(day, monthOneBased)` relative to [todayCal].
     * Returns `0` when the birthday is today.
     */
    fun daysUntilBirthday(day: Int, monthOneBased: Int, todayCal: Calendar = Calendar.getInstance()): Int {
        val base = (todayCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val target = (base.clone() as Calendar).apply {
            set(Calendar.MONTH, monthOneBased - 1)
            set(Calendar.DAY_OF_MONTH, day.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
        }
        if (target.before(base)) {
            target.add(Calendar.YEAR, 1)
        }
        val diffMillis = target.timeInMillis - base.timeInMillis
        return (diffMillis / (24L * 60L * 60L * 1000L)).toInt()
    }

    private fun categoryForRole(role: StaffRole): BirthdayCelebrantCategory = when (role) {
        StaffRole.CLASS_TEACHER, StaffRole.TEACHER, StaffRole.PRINCIPAL, StaffRole.VICE_PRINCIPAL -> BirthdayCelebrantCategory.TEACHER
        StaffRole.STUDENT -> BirthdayCelebrantCategory.STUDENT
        else -> BirthdayCelebrantCategory.STAFF
    }

    fun fromStudent(
        stu: Student,
        todayCal: Calendar = Calendar.getInstance()
    ): BirthdayCelebrant {
        val dm = parseDayAndMonth(stu.dateOfBirth)
        val days = dm?.let { daysUntilBirthday(it.first, it.second, todayCal) } ?: 0
        return BirthdayCelebrant(
            id = "student_${stu.id.ifBlank { stu.scholarNo.ifBlank { stu.name } }}",
            name = stu.name,
            isTeacherOrStaff = false,
            roleLabel = "विद्यार्थी",
            subtitle = "कक्षा ${stu.className}-${stu.section} • रोल ${stu.rollNo.ifBlank { "-" }}",
            classKey = "${stu.className}-${stu.section}",
            dateOfBirth = stu.dateOfBirth,
            mobileNumber = stu.mobileNumber.ifBlank { stu.alternateMobile },
            photoBase64 = stu.photoBase64,
            isToday = dm != null && days == 0,
            daysUntil = days,
            category = BirthdayCelebrantCategory.STUDENT,
            birthMonthOneBased = dm?.second ?: 0
        )
    }

    fun fromStaffProfile(
        staff: StaffProfile,
        todayCal: Calendar = Calendar.getInstance()
    ): BirthdayCelebrant {
        val dm = parseDayAndMonth(staff.dateOfBirth)
        val days = dm?.let { daysUntilBirthday(it.first, it.second, todayCal) } ?: 0
        val role = StaffRole.safeValueOf(staff.role)
        return BirthdayCelebrant(
            id = "staff_${staff.userId.ifBlank { staff.id.ifBlank { staff.email } }}",
            name = staff.displayName.ifBlank { staff.email.substringBefore("@") },
            isTeacherOrStaff = true,
            roleLabel = role.hindiLabel,
            subtitle = staff.designation.ifBlank { role.hindiLabel },
            classKey = if (staff.assignedClass.isNotBlank()) "${staff.assignedClass}-${staff.assignedSection.ifBlank { "A" }}" else "",
            dateOfBirth = staff.dateOfBirth,
            mobileNumber = staff.mobileNumber,
            photoBase64 = staff.photoBase64,
            isToday = dm != null && days == 0,
            daysUntil = days,
            category = categoryForRole(role),
            birthMonthOneBased = dm?.second ?: 0
        )
    }

    fun fromStaffRecord(
        record: StaffRecord,
        todayCal: Calendar = Calendar.getInstance()
    ): BirthdayCelebrant {
        val dm = parseDayAndMonth(record.dateOfBirth)
        val days = dm?.let { daysUntilBirthday(it.first, it.second, todayCal) } ?: 0
        val role = StaffRole.safeValueOf(record.role)
        return BirthdayCelebrant(
            id = "staffrec_${record.id.ifBlank { record.employeeCode.ifBlank { record.fullName } }}",
            name = record.fullName.ifBlank { record.email.substringBefore("@") },
            isTeacherOrStaff = true,
            roleLabel = role.hindiLabel,
            subtitle = record.designation.ifBlank { role.hindiLabel },
            classKey = if (record.assignedClass.isNotBlank()) "${record.assignedClass}-${record.assignedSection.ifBlank { "A" }}" else "",
            dateOfBirth = record.dateOfBirth,
            mobileNumber = record.mobileNumber.ifBlank { record.alternateMobile },
            photoBase64 = "",
            isToday = dm != null && days == 0,
            daysUntil = days,
            category = categoryForRole(role),
            birthMonthOneBased = dm?.second ?: 0
        )
    }

    /**
     * Finds students, teachers, and staff whose birthdays fall today, within [upcomingWindowDays],
     * or (when [includeRestOfCurrentMonth] is true) anywhere in the current calendar month.
     * Always uses saved `dateOfBirth` (never admission date or joining date).
     */
    fun findBirthdayCelebrants(
        students: List<Student>,
        staffMembers: List<StaffProfile>,
        todayCal: Calendar = Calendar.getInstance(),
        upcomingWindowDays: Int = 31,
        staffRecords: List<StaffRecord> = emptyList(),
        includeRestOfCurrentMonth: Boolean = true
    ): List<BirthdayCelebrant> {
        val celebrants = mutableListOf<BirthdayCelebrant>()
        val seenStaffKeys = mutableSetOf<String>()
        val currentMonth = todayCal.get(Calendar.MONTH) + 1

        fun qualifies(day: Int, month: Int): Pair<Boolean, Int> {
            val days = daysUntilBirthday(day, month, todayCal)
            val ok = days in 0..upcomingWindowDays || (includeRestOfCurrentMonth && month == currentMonth)
            return ok to days
        }

        students.forEach { stu ->
            val dm = parseDayAndMonth(stu.dateOfBirth) ?: return@forEach
            val (ok, days) = qualifies(dm.first, dm.second)
            if (ok) {
                celebrants += fromStudent(stu, todayCal).copy(isToday = days == 0, daysUntil = days)
            }
        }

        staffMembers.forEach { staff ->
            val dm = parseDayAndMonth(staff.dateOfBirth) ?: return@forEach
            val (ok, days) = qualifies(dm.first, dm.second)
            if (ok) {
                val item = fromStaffProfile(staff, todayCal).copy(isToday = days == 0, daysUntil = days)
                val dedupeKey = "${item.name.trim().lowercase()}_${dm.first}_${dm.second}"
                if (seenStaffKeys.add(dedupeKey)) {
                    celebrants += item
                }
            }
        }

        staffRecords.forEach { record ->
            val dm = parseDayAndMonth(record.dateOfBirth) ?: return@forEach
            val (ok, days) = qualifies(dm.first, dm.second)
            if (ok) {
                val item = fromStaffRecord(record, todayCal).copy(isToday = days == 0, daysUntil = days)
                val dedupeKey = "${item.name.trim().lowercase()}_${dm.first}_${dm.second}"
                if (seenStaffKeys.add(dedupeKey)) {
                    celebrants += item
                }
            }
        }

        return celebrants.sortedWith(compareBy({ it.daysUntil }, { it.isTeacherOrStaff }, { it.name.lowercase() }))
    }

    /**
     * Builds a pre-written birthday wish message in Hindi, English, or Bilingual format
     * tailored distinctly for Students, Teachers, or Staff.
     */
    fun buildBirthdayWishMessage(
        celebrant: BirthdayCelebrant,
        schoolName: String = SCHOOL_FULL_NAME_HI,
        language: BirthdayMessageLanguage = BirthdayMessageLanguage.BILINGUAL,
        templateIndex: Int = 0
    ): String {
        val templates = templatesForCategory(celebrant.category)
        val template = templates[templateIndex.coerceIn(0, templates.lastIndex)]
        val hiSchool = schoolName.ifBlank { SCHOOL_FULL_NAME_HI }
        val enSchool = SCHOOL_FULL_NAME_EN

        return when (language) {
            BirthdayMessageLanguage.HINDI -> template.buildHindi(celebrant, hiSchool)
            BirthdayMessageLanguage.ENGLISH -> template.buildEnglish(celebrant, enSchool)
            BirthdayMessageLanguage.BILINGUAL -> {
                "${template.buildHindi(celebrant, hiSchool)}\n\n${template.buildEnglish(celebrant, enSchool)}"
            }
        }
    }

    fun decodePhotoBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return runCatching {
            val cleaned = base64.substringAfter("base64,", base64)
            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    fun todayDateKey(now: Date = Date()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)

    fun areAutoRemindersEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_REMINDERS_ENABLED, true)
    }

    fun setAutoRemindersEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_REMINDERS_ENABLED, enabled).apply()
        if (!enabled) cancelBirthdaySystemNotification(context)
    }

    fun getApprovedPosterIdsToday(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet("$KEY_APPROVED_POSTERS_PREFIX${todayDateKey()}", emptySet())
            ?.toSet()
            ?: emptySet()
    }

    fun approvePosterForToday(context: Context, celebrantId: String): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "$KEY_APPROVED_POSTERS_PREFIX${todayDateKey()}"
        val updated = getApprovedPosterIdsToday(context) + celebrantId
        prefs.edit().putStringSet(key, updated).apply()
        return updated
    }

    fun isBirthdayBannerDismissedToday(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_BANNER_DISMISSED_DATE, null) == todayDateKey()
    }

    fun dismissBirthdayBannerForToday(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_BANNER_DISMISSED_DATE, todayDateKey()).apply()
        cancelBirthdaySystemNotification(context)
    }

    fun getDismissedCelebrantIdsToday(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet("$KEY_DISMISSED_IDS_PREFIX${todayDateKey()}", emptySet())
            ?.toSet()
            ?: emptySet()
    }

    fun dismissCelebrantForToday(context: Context, celebrantId: String): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "$KEY_DISMISSED_IDS_PREFIX${todayDateKey()}"
        val updated = getDismissedCelebrantIdsToday(context) + celebrantId
        prefs.edit().putStringSet(key, updated).apply()
        return updated
    }

    fun cancelBirthdaySystemNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_BIRTHDAY)
        }
    }

    /**
     * Posts a single dismissible Android notification per day for today's birthdays (no duplicates).
     */
    fun postBirthdayNotificationIfPermitted(
        context: Context,
        todaysCelebrants: List<BirthdayCelebrant>
    ) {
        if (!areAutoRemindersEnabled(context)) return
        if (todaysCelebrants.isEmpty()) return
        if (isBirthdayBannerDismissedToday(context)) return

        val dismissedIds = getDismissedCelebrantIdsToday(context)
        val activeCelebrants = todaysCelebrants.filterNot { it.id in dismissedIds }
        if (activeCelebrants.isEmpty()) {
            cancelBirthdaySystemNotification(context)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val todayKey = todayDateKey()
        val signature = "$todayKey:${activeCelebrants.map { it.id }.sorted().joinToString(",")}"
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_NOTIF_SIGNATURE, null) == signature) {
            return
        }

        ensureNotificationChannel(context)

        val primary = activeCelebrants.first()
        val extraCount = activeCelebrants.size - 1
        val title = if (extraCount > 0) {
            "🎂 आज ${primary.name} और $extraCount अन्य का जन्मदिन है!"
        } else {
            "🎂 जन्मदिन शुभकामना: ${primary.name}"
        }
        val body = if (extraCount > 0) {
            "हिंदी/अंग्रेज़ी बधाई व पोस्टर भेजने के लिए टैप करें (${activeCelebrants.take(3).joinToString { it.name }})"
        } else {
            "${primary.roleLabel} • ${primary.subtitle} — हिंदी/English शुभकामना व पोस्टर भेजें!"
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_BIRTHDAY_TAB, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            2026,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, BirthdayNotificationDismissReceiver::class.java).apply {
            action = ACTION_DISMISS_BIRTHDAY_NOTIFICATION
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            202602,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .setDeleteIntent(dismissPendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "खारिज करें / Dismiss",
                dismissPendingIntent
            )

        decodePhotoBitmap(primary.photoBase64)?.let { photo ->
            builder.setLargeIcon(photo)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_BIRTHDAY, builder.build())
            prefs.edit().putString(KEY_LAST_NOTIF_SIGNATURE, signature).apply()
        }
    }

    private fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "विद्यार्थियों, शिक्षकों और स्टाफ के जन्मदिन की सूचनाएँ"
            }
            manager.createNotificationChannel(channel)
        }
    }
}
