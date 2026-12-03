package com.example.util

import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.Student
import com.example.data.repository.FirestoreStudentRepository
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class StudentSortOption(val hindiLabel: String, val englishLabel: String) {
    CLASS_ROLL("कक्षा व रोल क्रम", "Class & Roll"),
    NAME_ASC("नाम (A–Z)", "Name A–Z"),
    ROLL_ASC("रोल नंबर क्रम", "Roll No"),
    MISSING_CONTACT_FIRST("संपर्क अपूर्ण पहले", "Missing Contact First")
}

enum class StudentContactFilter(val hindiLabel: String) {
    ALL("सभी"),
    WITH_MOBILE("मोबाइल उपलब्ध"),
    MISSING_MOBILE("मोबाइल नहीं"),
    WITH_EMAIL("ईमेल उपलब्ध")
}

data class StudentContactMetrics(
    val totalStudents: Int = 0,
    val withMobileCount: Int = 0,
    val missingMobileCount: Int = 0,
    val withEmailCount: Int = 0,
    val withAddressCount: Int = 0
)

data class StudentEntryValidationResult(
    val nameError: String? = null,
    val rollError: String? = null,
    val classError: String? = null,
    val mobileError: String? = null,
    val alternateMobileError: String? = null,
    val emailError: String? = null
) {
    val isValid: Boolean
        get() = nameError == null &&
            rollError == null &&
            classError == null &&
            mobileError == null &&
            alternateMobileError == null &&
            emailError == null

    val firstErrorMessage: String?
        get() = listOfNotNull(
            nameError,
            rollError,
            classError,
            mobileError,
            alternateMobileError,
            emailError
        ).firstOrNull()
}

/**
 * Pure Kotlin business logic for the Student Database Management module:
 * field validation (Name, Roll Number, Class, Contact Details), contact completeness metrics,
 * smart next-roll-number suggestion, duplicate roll detection, and database sorting/filtering.
 */
object StudentDatabaseHelper {

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")

    fun computeContactMetrics(students: List<Student>): StudentContactMetrics {
        var withMobile = 0
        var withEmail = 0
        var withAddress = 0
        students.forEach { stu ->
            if (stu.mobileNumber.isNotBlank() || stu.alternateMobile.isNotBlank()) withMobile++
            if (stu.email.isNotBlank()) withEmail++
            if (stu.address.isNotBlank() || stu.villageName.isNotBlank()) withAddress++
        }
        return StudentContactMetrics(
            totalStudents = students.size,
            withMobileCount = withMobile,
            missingMobileCount = (students.size - withMobile).coerceAtLeast(0),
            withEmailCount = withEmail,
            withAddressCount = withAddress
        )
    }

    fun filterAndSort(
        students: List<Student>,
        contactFilter: StudentContactFilter = StudentContactFilter.ALL,
        sortOption: StudentSortOption = StudentSortOption.CLASS_ROLL
    ): List<Student> {
        val filtered = when (contactFilter) {
            StudentContactFilter.ALL -> students
            StudentContactFilter.WITH_MOBILE -> students.filter {
                it.mobileNumber.isNotBlank() || it.alternateMobile.isNotBlank()
            }
            StudentContactFilter.MISSING_MOBILE -> students.filter {
                it.mobileNumber.isBlank() && it.alternateMobile.isBlank()
            }
            StudentContactFilter.WITH_EMAIL -> students.filter { it.email.isNotBlank() }
        }

        return when (sortOption) {
            StudentSortOption.CLASS_ROLL -> filtered.sortedWith(FirestoreStudentRepository.STUDENT_COMPARATOR)
            StudentSortOption.NAME_ASC -> filtered.sortedWith(
                compareBy<Student>({ it.name.trim().lowercase() }, { classIndex(it.className) }, { it.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE })
            )
            StudentSortOption.ROLL_ASC -> filtered.sortedWith(
                compareBy<Student>(
                    { it.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE },
                    { it.rollNo.trim() },
                    { classIndex(it.className) },
                    { it.name.trim().lowercase() }
                )
            )
            StudentSortOption.MISSING_CONTACT_FIRST -> filtered.sortedWith(
                compareBy<Student>(
                    { if (it.mobileNumber.isBlank() && it.alternateMobile.isBlank()) 0 else 1 },
                    { if (it.email.isBlank()) 0 else 1 },
                    { classIndex(it.className) },
                    { it.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE },
                    { it.name.trim().lowercase() }
                )
            )
        }
    }

    fun suggestNextRollNo(
        existingStudents: List<Student>,
        className: String,
        section: String
    ): String {
        val maxRoll = existingStudents
            .asSequence()
            .filter {
                it.className.equals(className.trim(), ignoreCase = true) &&
                    it.section.equals(section.trim(), ignoreCase = true)
            }
            .mapNotNull { it.rollNo.trim().toIntOrNull() }
            .maxOrNull() ?: 0
        return (maxRoll + 1).toString()
    }

    fun findDuplicateRollStudent(
        existingStudents: List<Student>,
        className: String,
        section: String,
        rollNo: String,
        excludeStudentId: String? = null
    ): Student? {
        val cleaned = rollNo.trim()
        if (cleaned.isEmpty()) return null
        return existingStudents.firstOrNull { stu ->
            stu.id != excludeStudentId &&
                stu.className.equals(className.trim(), ignoreCase = true) &&
                stu.section.equals(section.trim(), ignoreCase = true) &&
                stu.rollNo.trim().equals(cleaned, ignoreCase = true)
        }
    }

    fun validateStudentDatabaseEntry(
        name: String,
        rollNo: String,
        className: String,
        section: String,
        mobileNumber: String,
        alternateMobile: String = "",
        email: String = "",
        requireRollNo: Boolean = true,
        requirePrimaryMobile: Boolean = false
    ): StudentEntryValidationResult {
        val trimmedName = name.trim()
        val trimmedRoll = rollNo.trim()
        val trimmedClass = className.trim()
        val trimmedSection = section.trim()
        val cleanedMobile = mobileNumber.trim()
        val cleanedAlt = alternateMobile.trim()
        val cleanedEmail = email.trim()

        val nameError = when {
            trimmedName.isEmpty() -> "विद्यार्थी का नाम आवश्यक है।"
            trimmedName.length > 120 -> "नाम 120 अक्षरों से अधिक नहीं हो सकता।"
            else -> null
        }

        val rollError = when {
            requireRollNo && trimmedRoll.isEmpty() -> "रोल नंबर आवश्यक है।"
            trimmedRoll.length > 20 -> "रोल नंबर 20 अक्षरों से कम होना चाहिए।"
            else -> null
        }

        val classError = when {
            trimmedClass.isEmpty() || trimmedSection.isEmpty() -> "कक्षा और सेक्शन चुनना आवश्यक है।"
            else -> null
        }

        val mobileError = validatePhoneNumber(
            raw = cleanedMobile,
            required = requirePrimaryMobile,
            label = "मोबाइल नंबर"
        )

        val altError = validatePhoneNumber(
            raw = cleanedAlt,
            required = false,
            label = "वैकल्पिक मोबाइल नंबर"
        )

        val emailError = when {
            cleanedEmail.isEmpty() -> null
            cleanedEmail.length > 150 -> "ईमेल 150 अक्षरों से कम होना चाहिए।"
            !EMAIL_REGEX.matches(cleanedEmail) -> "कृपया मान्य ईमेल आईडी दर्ज करें (उदा. name@example.com)।"
            else -> null
        }

        return StudentEntryValidationResult(
            nameError = nameError,
            rollError = rollError,
            classError = classError,
            mobileError = mobileError,
            alternateMobileError = altError,
            emailError = emailError
        )
    }

    fun validatePhoneNumber(
        raw: String,
        required: Boolean,
        label: String = "मोबाइल नंबर"
    ): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return if (required) "$label दर्ज करना आवश्यक है।" else null
        }
        val digitsOnly = trimmed.filter(Char::isDigit)
        if (digitsOnly.length < 10 || digitsOnly.length > 15) {
            return "कृपया मान्य 10 अंकों का $label दर्ज करें।"
        }
        return null
    }

    fun formatPrimaryContactSummary(student: Student): String {
        val parts = buildList {
            if (student.mobileNumber.isNotBlank()) add(student.mobileNumber.trim())
            else if (student.alternateMobile.isNotBlank()) add(student.alternateMobile.trim())
            if (student.email.isNotBlank()) add(student.email.trim())
            val location = listOf(student.villageName.trim(), student.address.trim())
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(", ")
            if (location.isNotBlank()) add(location)
        }
        return if (parts.isEmpty()) "संपर्क विवरण दर्ज नहीं" else parts.joinToString(" • ")
    }

    fun parseDateOfBirthToUtcMillis(rawDob: String): Long? {
        val cleaned = rawDob.trim()
        if (cleaned.isEmpty()) return null
        val patterns = listOf("dd/MM/yyyy", "dd-MM-yyyy", "yyyy-MM-dd", "dd.MM.yyyy")
        for (pattern in patterns) {
            val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = runCatching { fmt.parse(cleaned) }.getOrNull()
            if (parsed != null) return parsed.time
        }
        return null
    }

    fun formatDateOfBirthFromUtcMillis(utcMillis: Long): String {
        val fmt = SimpleDateFormat("dd/MM/yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(utcMillis))
    }

    fun calculateAgeYears(rawDob: String): Int? {
        val dobMillis = parseDateOfBirthToUtcMillis(rawDob) ?: return null
        val dobCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = dobMillis }
        val nowCal = Calendar.getInstance()
        var age = nowCal.get(Calendar.YEAR) - dobCal.get(Calendar.YEAR)
        val nowMonth = nowCal.get(Calendar.MONTH)
        val dobMonth = dobCal.get(Calendar.MONTH)
        if (nowMonth < dobMonth || (nowMonth == dobMonth && nowCal.get(Calendar.DAY_OF_MONTH) < dobCal.get(Calendar.DAY_OF_MONTH))) {
            age--
        }
        return age.takeIf { it in 0..100 }
    }

    private fun classIndex(className: String): Int {
        val idx = SCHOOL_CLASSES.indexOfFirst { it.equals(className.trim(), ignoreCase = true) }
        return if (idx >= 0) idx else (className.trim().toIntOrNull()?.plus(100) ?: 999)
    }
}
