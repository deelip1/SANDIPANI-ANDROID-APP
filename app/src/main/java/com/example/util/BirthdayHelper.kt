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
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import java.util.Calendar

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
    val daysUntil: Int
)

object BirthdayHelper {

    private const val CHANNEL_ID = "sandipani_birthday_notifications"
    private const val CHANNEL_NAME = "जन्मदिन सूचनाएँ (Birthday Alerts)"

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
            // YYYY-MM-DD
            p2 to p1
        } else {
            // DD/MM/YYYY
            p0 to p1
        }
        if (month !in 1..12 || day !in 1..31) return null
        return day to month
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

    /**
     * Finds students and teachers/staff whose birthdays fall today or within [upcomingWindowDays].
     */
    fun findBirthdayCelebrants(
        students: List<Student>,
        staffMembers: List<StaffProfile>,
        todayCal: Calendar = Calendar.getInstance(),
        upcomingWindowDays: Int = 7
    ): List<BirthdayCelebrant> {
        val celebrants = mutableListOf<BirthdayCelebrant>()

        students.forEach { stu ->
            val dm = parseDayAndMonth(stu.dateOfBirth) ?: return@forEach
            val days = daysUntilBirthday(dm.first, dm.second, todayCal)
            if (days in 0..upcomingWindowDays) {
                celebrants += BirthdayCelebrant(
                    id = "student_${stu.id}",
                    name = stu.name,
                    isTeacherOrStaff = false,
                    roleLabel = "विद्यार्थी",
                    subtitle = "कक्षा ${stu.className}-${stu.section} • रोल ${stu.rollNo.ifBlank { "-" }}",
                    classKey = "${stu.className}-${stu.section}",
                    dateOfBirth = stu.dateOfBirth,
                    mobileNumber = stu.mobileNumber.ifBlank { stu.alternateMobile },
                    photoBase64 = stu.photoBase64,
                    isToday = days == 0,
                    daysUntil = days
                )
            }
        }

        staffMembers.forEach { staff ->
            val dm = parseDayAndMonth(staff.dateOfBirth) ?: return@forEach
            val days = daysUntilBirthday(dm.first, dm.second, todayCal)
            if (days in 0..upcomingWindowDays) {
                val role = StaffRole.safeValueOf(staff.role)
                celebrants += BirthdayCelebrant(
                    id = "staff_${staff.userId.ifBlank { staff.id }}",
                    name = staff.displayName.ifBlank { staff.email.substringBefore("@") },
                    isTeacherOrStaff = true,
                    roleLabel = role.hindiLabel,
                    subtitle = staff.designation.ifBlank { role.hindiLabel },
                    classKey = if (staff.assignedClass.isNotBlank()) "${staff.assignedClass}-${staff.assignedSection.ifBlank { "A" }}" else "",
                    dateOfBirth = staff.dateOfBirth,
                    mobileNumber = staff.mobileNumber,
                    photoBase64 = staff.photoBase64,
                    isToday = days == 0,
                    daysUntil = days
                )
            }
        }

        return celebrants.sortedWith(compareBy({ it.daysUntil }, { it.isTeacherOrStaff }, { it.name.lowercase() }))
    }

    fun buildBirthdayWishMessage(
        celebrant: BirthdayCelebrant,
        schoolName: String = SCHOOL_FULL_NAME_HI
    ): String {
        return if (celebrant.isTeacherOrStaff) {
            "🎂 जन्मदिन की हार्दिक शुभकामनाएँ ${celebrant.name} जी! 🎉\n" +
                "$schoolName परिवार की ओर से आपके उत्तम स्वास्थ्य, दीर्घायु और उज्ज्वल भविष्य की मंगलकामनाएँ।\n" +
                "Happy Birthday ${celebrant.name}! Wishing you a wonderful year ahead. 🌟"
        } else {
            "🎂 जन्मदिन की ढेरों शुभकामनाएँ प्रिय ${celebrant.name} (${celebrant.subtitle})! 🎉\n" +
                "$schoolName परिवार की ओर से आपके उज्ज्वल भविष्य, उत्तम स्वास्थ्य एवं सफलता की कामना करते हैं।\n" +
                "Happy Birthday ${celebrant.name}! Stay blessed and keep shining! 🌟"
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

    /**
     * Posts a rich Android system notification with photo (when available) for today's birthdays.
     * Safely respects Android 13+ POST_NOTIFICATIONS runtime permission.
     */
    fun postBirthdayNotificationIfPermitted(
        context: Context,
        todaysCelebrants: List<BirthdayCelebrant>
    ) {
        if (todaysCelebrants.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureNotificationChannel(context)

        val primary = todaysCelebrants.first()
        val extraCount = todaysCelebrants.size - 1
        val title = if (extraCount > 0) {
            "🎂 आज ${primary.name} और $extraCount अन्य का जन्मदिन है!"
        } else {
            "🎂 जन्मदिन शुभकामना: ${primary.name}"
        }
        val body = if (extraCount > 0) {
            "जन्मदिन की बधाई और फोटो देखने के लिए ऐप खोलें (${todaysCelebrants.take(3).joinToString { it.name }})"
        } else {
            "${primary.roleLabel} • ${primary.subtitle} — शुभकामना संदेश भेजने के लिए टैप करें!"
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            2026,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        decodePhotoBitmap(primary.photoBase64)?.let { photo ->
            builder.setLargeIcon(photo)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(202601, builder.build())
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
                description = "विद्यार्थियों और शिक्षकों के जन्मदिन की सूचनाएँ"
            }
            manager.createNotificationChannel(channel)
        }
    }
}
