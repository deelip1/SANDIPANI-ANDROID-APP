package com.example.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.StaffCategory
import com.example.data.model.StaffEmploymentType
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.StaffServiceStatus
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender

/**
 * Room SQLite local entity for Teachers & School Staff (`teachers` table).
 * Mirrors Firestore `/staff_records/{staffId}` for offline-first teacher directory,
 * class/section/subject assignments, RBAC reference, and auto-sync.
 */
@Entity(
    tableName = "teachers",
    indices = [
        Index(value = ["employee_code"]),
        Index(value = ["assigned_class", "assigned_section"]),
        Index(value = ["role"]),
        Index(value = ["status"]),
        Index(value = ["sync_pending"])
    ]
)
data class TeacherEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "owner_id")
    val ownerId: String = "",
    @ColumnInfo(name = "employee_code")
    val employeeCode: String = "",
    @ColumnInfo(name = "full_name")
    val fullName: String = "",
    @ColumnInfo(name = "father_or_spouse_name")
    val fatherOrSpouseName: String = "",
    @ColumnInfo(name = "gender")
    val gender: String = StudentGender.MALE.name,
    @ColumnInfo(name = "date_of_birth")
    val dateOfBirth: String = "",
    @ColumnInfo(name = "blood_group")
    val bloodGroup: String = "",
    @ColumnInfo(name = "social_category")
    val socialCategory: String = StudentCategory.GEN.name,
    @ColumnInfo(name = "staff_category")
    val staffCategory: String = StaffCategory.TEACHING.name,
    @ColumnInfo(name = "role")
    val role: String = StaffRole.TEACHER.name,
    @ColumnInfo(name = "designation")
    val designation: String = "",
    @ColumnInfo(name = "department")
    val department: String = "",
    @ColumnInfo(name = "qualification")
    val qualification: String = "",
    @ColumnInfo(name = "experience_years")
    val experienceYears: Int = 0,
    @ColumnInfo(name = "employment_type")
    val employmentType: String = StaffEmploymentType.REGULAR.name,
    @ColumnInfo(name = "joining_date")
    val joiningDate: String = "",
    @ColumnInfo(name = "status")
    val status: String = StaffServiceStatus.ACTIVE.name,
    @ColumnInfo(name = "is_class_teacher")
    val isClassTeacher: Boolean = false,
    @ColumnInfo(name = "assigned_class")
    val assignedClass: String = "",
    @ColumnInfo(name = "assigned_section")
    val assignedSection: String = "",
    @ColumnInfo(name = "assigned_subjects")
    val assignedSubjects: List<String> = emptyList(),
    @ColumnInfo(name = "bus_route_no")
    val busRouteNo: String = "",
    @ColumnInfo(name = "mobile_number")
    val mobileNumber: String = "",
    @ColumnInfo(name = "alternate_mobile")
    val alternateMobile: String = "",
    @ColumnInfo(name = "email")
    val email: String = "",
    @ColumnInfo(name = "address")
    val address: String = "",
    @ColumnInfo(name = "teacher_portal_code")
    val teacherPortalCode: String = "",
    @ColumnInfo(name = "aadhaar_last4")
    val aadhaarLast4: String = "",
    @ColumnInfo(name = "samagra_id")
    val samagraId: String = "",
    @ColumnInfo(name = "remarks")
    val remarks: String = "",
    @ColumnInfo(name = "updated_by_uid")
    val updatedByUid: String = "",
    @ColumnInfo(name = "updated_by_name")
    val updatedByName: String = "",
    @ColumnInfo(name = "sync_pending")
    val syncPending: Boolean = false,
    @ColumnInfo(name = "last_synced_at_millis")
    val lastSyncedAtMillis: Long = System.currentTimeMillis()
)

fun StaffRecord.toLocalEntity(
    syncPending: Boolean = false,
    syncedAtMillis: Long = System.currentTimeMillis()
): TeacherEntity = TeacherEntity(
    id = id.ifBlank { employeeCode.ifBlank { fullName.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_") } },
    ownerId = ownerId,
    employeeCode = employeeCode,
    fullName = fullName,
    fatherOrSpouseName = fatherOrSpouseName,
    gender = gender,
    dateOfBirth = dateOfBirth,
    bloodGroup = bloodGroup,
    socialCategory = socialCategory,
    staffCategory = staffCategory,
    role = role,
    designation = designation,
    department = department,
    qualification = qualification,
    experienceYears = experienceYears,
    employmentType = employmentType,
    joiningDate = joiningDate,
    status = status,
    isClassTeacher = isClassTeacher,
    assignedClass = assignedClass,
    assignedSection = assignedSection,
    assignedSubjects = assignedSubjects,
    busRouteNo = busRouteNo,
    mobileNumber = mobileNumber,
    alternateMobile = alternateMobile,
    email = email,
    address = address,
    teacherPortalCode = teacherPortalCode,
    aadhaarLast4 = aadhaarLast4,
    samagraId = samagraId,
    remarks = remarks,
    updatedByUid = updatedByUid,
    updatedByName = updatedByName,
    syncPending = syncPending,
    lastSyncedAtMillis = syncedAtMillis
)

fun TeacherEntity.toDomainModel(): StaffRecord = StaffRecord(
    id = id,
    ownerId = ownerId,
    employeeCode = employeeCode,
    fullName = fullName,
    fatherOrSpouseName = fatherOrSpouseName,
    gender = gender,
    dateOfBirth = dateOfBirth,
    bloodGroup = bloodGroup,
    socialCategory = socialCategory,
    staffCategory = staffCategory,
    role = role,
    designation = designation,
    department = department,
    qualification = qualification,
    experienceYears = experienceYears,
    employmentType = employmentType,
    joiningDate = joiningDate,
    status = status,
    isClassTeacher = isClassTeacher,
    assignedClass = assignedClass,
    assignedSection = assignedSection,
    assignedSubjects = assignedSubjects,
    busRouteNo = busRouteNo,
    mobileNumber = mobileNumber,
    alternateMobile = alternateMobile,
    email = email,
    address = address,
    teacherPortalCode = teacherPortalCode,
    aadhaarLast4 = aadhaarLast4,
    samagraId = samagraId,
    remarks = remarks,
    updatedByUid = updatedByUid,
    updatedByName = updatedByName
)
