package com.example.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.EduPortalStatus
import com.example.data.model.Student
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.example.data.model.TransportMode
import com.example.data.model.UdiseStatus

/**
 * Room SQLite local entity for Students (`students` table).
 * Supports offline-first student management, attendance, marks entry,
 * Dakshata competency tracking, and automatic cloud sync with Firestore.
 */
@Entity(
    tableName = "students",
    indices = [
        Index(value = ["class_name", "section"]),
        Index(value = ["roll_no"]),
        Index(value = ["scholar_no"]),
        Index(value = ["student_status"]),
        Index(value = ["sync_pending"])
    ]
)
data class StudentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "owner_id")
    val ownerId: String = "",
    @ColumnInfo(name = "academic_session")
    val academicSession: String = "2026-27",
    @ColumnInfo(name = "scholar_no")
    val scholarNo: String = "",
    @ColumnInfo(name = "roll_no")
    val rollNo: String = "",
    @ColumnInfo(name = "name")
    val name: String = "",
    @ColumnInfo(name = "father_name")
    val fatherName: String = "",
    @ColumnInfo(name = "mother_name")
    val motherName: String = "",
    @ColumnInfo(name = "date_of_birth")
    val dateOfBirth: String = "",
    @ColumnInfo(name = "gender")
    val gender: String = StudentGender.MALE.name,
    @ColumnInfo(name = "category")
    val category: String = StudentCategory.GEN.name,
    @ColumnInfo(name = "blood_group")
    val bloodGroup: String = "",
    @ColumnInfo(name = "class_name")
    val className: String = "1",
    @ColumnInfo(name = "section")
    val section: String = "A",
    @ColumnInfo(name = "student_status")
    val studentStatus: String = "ACTIVE",
    @ColumnInfo(name = "bus_route_no")
    val busRouteNo: String = "",
    @ColumnInfo(name = "transport_mode")
    val transportMode: String = TransportMode.SCHOOL_BUS.name,
    @ColumnInfo(name = "previous_school")
    val previousSchool: String = "",
    @ColumnInfo(name = "mobile_number")
    val mobileNumber: String = "",
    @ColumnInfo(name = "alternate_mobile")
    val alternateMobile: String = "",
    @ColumnInfo(name = "email")
    val email: String = "",
    @ColumnInfo(name = "village_name")
    val villageName: String = "",
    @ColumnInfo(name = "address")
    val address: String = "",
    @ColumnInfo(name = "aadhaar_number")
    val aadhaarNumber: String = "",
    @ColumnInfo(name = "pen_number")
    val penNumber: String = "",
    @ColumnInfo(name = "samagra_id")
    val samagraId: String = "",
    @ColumnInfo(name = "apaar_id")
    val apaarId: String = "",
    @ColumnInfo(name = "udise_status")
    val udiseStatus: String = UdiseStatus.PROFILE_INCOMPLETE.name,
    @ColumnInfo(name = "edu_portal_status")
    val eduPortalStatus: String = EduPortalStatus.UNMAPPED.name,
    @ColumnInfo(name = "updated_by_uid")
    val updatedByUid: String = "",
    @ColumnInfo(name = "updated_by_name")
    val updatedByName: String = "",
    @ColumnInfo(name = "sync_pending")
    val syncPending: Boolean = false,
    @ColumnInfo(name = "last_synced_at_millis")
    val lastSyncedAtMillis: Long = System.currentTimeMillis()
)

fun Student.toLocalEntity(
    academicSession: String = "2026-27",
    studentStatus: String = "ACTIVE",
    syncPending: Boolean = false,
    syncedAtMillis: Long = System.currentTimeMillis()
): StudentEntity = StudentEntity(
    id = id.ifBlank { "${className.trim()}_${section.trim()}_${rollNo.trim()}_${name.trim()}".lowercase() },
    ownerId = ownerId,
    academicSession = academicSession,
    scholarNo = scholarNo,
    rollNo = rollNo,
    name = name,
    fatherName = fatherName,
    motherName = motherName,
    dateOfBirth = dateOfBirth,
    gender = gender,
    category = category,
    bloodGroup = bloodGroup,
    className = className,
    section = section,
    studentStatus = studentStatus,
    busRouteNo = busRouteNo,
    transportMode = transportMode,
    previousSchool = previousSchool,
    mobileNumber = mobileNumber,
    alternateMobile = alternateMobile,
    email = email,
    villageName = villageName,
    address = address,
    aadhaarNumber = aadhaarNumber,
    penNumber = penNumber,
    samagraId = samagraId,
    apaarId = apaarId,
    udiseStatus = udiseStatus,
    eduPortalStatus = eduPortalStatus,
    updatedByUid = updatedByUid,
    updatedByName = updatedByName,
    syncPending = syncPending,
    lastSyncedAtMillis = syncedAtMillis
)

fun StudentEntity.toDomainModel(): Student = Student(
    id = id,
    ownerId = ownerId,
    scholarNo = scholarNo,
    rollNo = rollNo,
    name = name,
    fatherName = fatherName,
    motherName = motherName,
    dateOfBirth = dateOfBirth,
    gender = gender,
    category = category,
    bloodGroup = bloodGroup,
    className = className,
    section = section,
    busRouteNo = busRouteNo,
    transportMode = transportMode,
    previousSchool = previousSchool,
    mobileNumber = mobileNumber,
    alternateMobile = alternateMobile,
    email = email,
    villageName = villageName,
    address = address,
    aadhaarNumber = aadhaarNumber,
    penNumber = penNumber,
    samagraId = samagraId,
    apaarId = apaarId,
    udiseStatus = udiseStatus,
    eduPortalStatus = eduPortalStatus,
    updatedByUid = updatedByUid,
    updatedByName = updatedByName
)
