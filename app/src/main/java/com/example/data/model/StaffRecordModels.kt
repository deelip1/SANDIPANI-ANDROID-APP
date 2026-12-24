package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StaffCategory(val hindiLabel: String, val englishLabel: String) {
    TEACHING("शिक्षण स्टाफ (Teaching)", "Teaching"),
    ADMINISTRATION("प्रशासनिक (Admin)", "Administration"),
    TRANSPORT("परिवहन / बस (Transport)", "Transport"),
    SUPPORT_STAFF("सहायक स्टाफ (Support)", "Support Staff");

    companion object {
        fun safeValueOf(raw: String?): StaffCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: TEACHING
    }
}

enum class StaffEmploymentType(val hindiLabel: String, val englishLabel: String) {
    REGULAR("नियमित (Regular)", "Regular"),
    GUEST_FACULTY("अतिथि शिक्षक (Guest)", "Guest Faculty"),
    CONTRACT("संविदा (Contract)", "Contract"),
    PART_TIME("अंशकालिक (Part-Time)", "Part-Time");

    companion object {
        fun safeValueOf(raw: String?): StaffEmploymentType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: REGULAR
    }
}

enum class StaffServiceStatus(val hindiLabel: String, val englishLabel: String) {
    ACTIVE("सक्रिय (Active)", "Active"),
    ON_LEAVE("अवकाश पर (On Leave)", "On Leave"),
    TRANSFERRED("स्थानांतरित (Transferred)", "Transferred"),
    RESIGNED("त्यागपत्र (Resigned)", "Resigned"),
    RETIRED("सेवानिवृत्त (Retired)", "Retired");

    companion object {
        fun safeValueOf(raw: String?): StaffServiceStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ACTIVE
    }
}

val DEFAULT_STAFF_DEPARTMENTS = listOf(
    "Primary Wing (Classes 1–5)",
    "Middle Wing (Classes 6–8)",
    "Pre-Primary (Nursery–KG)",
    "High / Higher Secondary",
    "Administration & Office",
    "Transport & Bus Fleet",
    "Support & Maintenance"
)

val DEFAULT_TEACHING_SUBJECTS = listOf(
    "Hindi",
    "English",
    "Mathematics",
    "Environmental Studies (EVS)",
    "Science",
    "Social Science",
    "Sanskrit",
    "General Knowledge",
    "Computer",
    "Art & Craft",
    "Physical Education"
)

/**
 * Firestore data model for `/staff_records/{staffId}`.
 * Stores comprehensive Teacher & Staff HR, academic qualification, class/subject assignment,
 * transport duty, contact, and service metadata with zero-trust Principal/Admin write enforcement.
 */
@Keep
@IgnoreExtraProperties
data class StaffRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val employeeCode: String = "",
    val fullName: String = "",
    val fatherOrSpouseName: String = "",
    val gender: String = StudentGender.MALE.name,
    val dateOfBirth: String = "",
    val bloodGroup: String = "",
    val socialCategory: String = StudentCategory.GEN.name,
    val staffCategory: String = StaffCategory.TEACHING.name,
    val role: String = StaffRole.TEACHER.name,
    val designation: String = "",
    val department: String = "",
    val qualification: String = "",
    val experienceYears: Int = 0,
    val employmentType: String = StaffEmploymentType.REGULAR.name,
    val joiningDate: String = "",
    val status: String = StaffServiceStatus.ACTIVE.name,
    val isClassTeacher: Boolean = false,
    val assignedClass: String = "",
    val assignedSection: String = "",
    val assignedSubjects: List<String> = emptyList(),
    val busRouteNo: String = "",
    val mobileNumber: String = "",
    val alternateMobile: String = "",
    val email: String = "",
    val address: String = "",
    val teacherPortalCode: String = "",
    val aadhaarLast4: String = "",
    val samagraId: String = "",
    val remarks: String = "",
    val photoBase64: String = "",
    val photoThumbnailBase64: String = "",
    val updatedByUid: String = "",
    val updatedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val displayPhotoBase64: String
        get() = photoBase64.ifBlank { photoThumbnailBase64 }

    val staffCategoryEnum: StaffCategory
        get() = StaffCategory.safeValueOf(staffCategory)

    val staffRoleEnum: StaffRole
        get() = StaffRole.safeValueOf(role)

    val employmentTypeEnum: StaffEmploymentType
        get() = StaffEmploymentType.safeValueOf(employmentType)

    val statusEnum: StaffServiceStatus
        get() = StaffServiceStatus.safeValueOf(status)

    val genderEnum: StudentGender
        get() = StudentGender.safeValueOf(gender)

    val socialCategoryEnum: StudentCategory
        get() = StudentCategory.safeValueOf(socialCategory)

    val assignedClassDisplay: String
        get() = if (assignedClass.isNotBlank()) {
            "कक्षा $assignedClass${if (assignedSection.isNotBlank()) "-$assignedSection" else ""}"
        } else ""
}
