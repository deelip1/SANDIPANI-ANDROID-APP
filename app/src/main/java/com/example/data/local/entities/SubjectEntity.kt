package com.example.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.DakshataExamConfig
import com.example.data.model.DakshataSubjectConfig

/**
 * Room SQLite local entity for Class-wise Subject Master (`subjects` table).
 * Stores configurable Class 1–8 subjects, Hindi/English labels, max/passing marks,
 * competency tracking flag, and assigned teacher reference for offline-first exams & Dakshata.
 */
@Entity(
    tableName = "subjects",
    indices = [
        Index(value = ["academic_session", "class_name", "subject_name"], unique = true),
        Index(value = ["class_name", "is_active"]),
        Index(value = ["assigned_teacher_id"]),
        Index(value = ["sync_pending"])
    ]
)
data class SubjectEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "owner_id")
    val ownerId: String = "",
    @ColumnInfo(name = "academic_session")
    val academicSession: String = "2026-27",
    @ColumnInfo(name = "class_name")
    val className: String,
    @ColumnInfo(name = "subject_name")
    val subjectName: String,
    @ColumnInfo(name = "hindi_name")
    val hindiName: String = "",
    @ColumnInfo(name = "is_active")
    val isActive: Boolean = true,
    @ColumnInfo(name = "default_max_marks")
    val defaultMaxMarks: Double = 100.0,
    @ColumnInfo(name = "default_passing_marks")
    val defaultPassingMarks: Double = 33.0,
    @ColumnInfo(name = "competency_enabled")
    val competencyEnabled: Boolean = true,
    @ColumnInfo(name = "assigned_teacher_id")
    val assignedTeacherId: String = "",
    @ColumnInfo(name = "assigned_teacher_name")
    val assignedTeacherName: String = "",
    @ColumnInfo(name = "sync_pending")
    val syncPending: Boolean = false,
    @ColumnInfo(name = "last_synced_at_millis")
    val lastSyncedAtMillis: Long = System.currentTimeMillis()
)

fun buildSubjectEntityId(
    academicSession: String,
    className: String,
    subjectName: String
): String {
    val cleanSession = academicSession.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_")
    val cleanClass = className.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_")
    val cleanSubject = subjectName.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_")
    return "${cleanSession}_cls_${cleanClass}_${cleanSubject}"
}

fun DakshataSubjectConfig.toLocalEntitiesForClasses(
    ownerId: String = "",
    academicSession: String = "2026-27",
    syncedAtMillis: Long = System.currentTimeMillis()
): List<SubjectEntity> {
    val classes = applicableClasses.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    return classes.map { cls ->
        SubjectEntity(
            id = buildSubjectEntityId(academicSession, cls, name),
            ownerId = ownerId,
            academicSession = academicSession,
            className = cls,
            subjectName = name.trim(),
            hindiName = hindiName.trim(),
            isActive = active,
            defaultMaxMarks = defaultMaxMarks,
            defaultPassingMarks = defaultPassingMarks,
            competencyEnabled = competencyEnabled,
            syncPending = false,
            lastSyncedAtMillis = syncedAtMillis
        )
    }
}

fun DakshataExamConfig.toLocalSubjectEntities(
    syncedAtMillis: Long = System.currentTimeMillis()
): List<SubjectEntity> {
    return resolvedSubjects
        .filter { it.name.isNotBlank() }
        .flatMap { subject ->
            subject.toLocalEntitiesForClasses(
                ownerId = ownerId,
                academicSession = academicSession.ifBlank { "2026-27" },
                syncedAtMillis = syncedAtMillis
            )
        }
}

fun List<SubjectEntity>.toDakshataSubjectConfigs(): List<DakshataSubjectConfig> {
    return groupBy { it.subjectName.trim().lowercase() }
        .values
        .mapNotNull { group ->
            val first = group.firstOrNull() ?: return@mapNotNull null
            DakshataSubjectConfig(
                name = first.subjectName,
                hindiName = first.hindiName,
                active = group.any { it.isActive },
                applicableClasses = group.map { it.className }.distinct().sortedBy { it.toIntOrNull() ?: 99 },
                defaultMaxMarks = first.defaultMaxMarks,
                defaultPassingMarks = first.defaultPassingMarks,
                competencyEnabled = group.any { it.competencyEnabled }
            )
        }
        .sortedBy { it.name.lowercase() }
}
