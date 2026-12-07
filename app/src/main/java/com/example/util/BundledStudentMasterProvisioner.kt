package com.example.util

import android.content.Context
import com.example.data.model.AttendanceRecord
import com.example.data.model.AuditLogAction
import com.example.data.model.DakshataCompetencyRecord
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.DakshataRemedialPlan
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.repository.SchoolRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads and idempotently reconciles the official bundled Sandipani Vidyalaya master student roster
 * (`app/src/main/assets/sandipani_master_students_2026.csv`, 2,399 verified students across LKG–12, Sections A–F).
 *
 * - Updates ALL authoritative fields (gender, class including LKG/UKG, section A–F, roll no, DOB,
 *   category including GEN, blood group, father/mother name, address, Samagra ID, UDISE status) IN-PLACE
 *   while preserving existing Firestore document IDs (protecting Attendance, Dakshata & Exam links)
 *   and never overwriting real unmasked mobile/Aadhaar/APAAR numbers with masked values.
 * - Adds any student from the verified master roster not yet present in Firestore.
 * - Registers all discovered classes (LKG, UKG, 1–12) and sections (A–F) in `school_settings`.
 */
object BundledStudentMasterProvisioner {

    const val ASSET_FILE_NAME = "sandipani_master_students_2026.csv"
    const val MASTER_SYNC_VERSION = "2026_v1_2399_students"
    private const val PREFS_NAME = "sandipani_master_student_sync_prefs"
    private const val KEY_PREFIX_SYNCED_VERSION = "synced_version_"

    fun loadBundledMasterStudents(context: Context): Result<ImportParseResult> = runCatching {
        context.assets.open(ASSET_FILE_NAME).use { stream ->
            val raw = StudentImportHelper.readSpreadsheetFromStream(
                fileName = ASSET_FILE_NAME,
                isExcel = false,
                inputStream = stream
            ).getOrThrow()
            val parsed = StudentImportHelper.buildStudentsWithMapping(
                fileName = ASSET_FILE_NAME,
                dataRows = raw.dataRows,
                columnMapping = raw.autoMapping
            )
            if (parsed.validStudents.isEmpty()) {
                error("बंडल की गई मास्टर छात्र फ़ाइल में कोई मान्य विद्यार्थी रिकॉर्ड नहीं मिला।")
            }
            parsed
        }
    }

    fun hasCompletedAutoSync(context: Context, ownerId: String): Boolean {
        if (ownerId.isBlank()) return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString("$KEY_PREFIX_SYNCED_VERSION$ownerId", null) == MASTER_SYNC_VERSION
    }

    fun markAutoSyncCompleted(context: Context, ownerId: String) {
        if (ownerId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString("$KEY_PREFIX_SYNCED_VERSION$ownerId", MASTER_SYNC_VERSION).apply()
    }

    suspend fun syncBundledMasterStudents(
        context: Context,
        repository: SchoolRepository,
        currentUserId: String,
        settings: SchoolSettings,
        actorRole: StaffRole,
        effectiveRoleOverride: StaffRole? = null,
        existingStudentsFallback: List<Student> = emptyList(),
        attendanceRecords: List<AttendanceRecord> = emptyList(),
        dakshataMarksSheets: List<DakshataMarksSheet> = emptyList(),
        dakshataCompetencyRecords: List<DakshataCompetencyRecord> = emptyList(),
        dakshataRemedialPlans: List<DakshataRemedialPlan> = emptyList()
    ): Result<StudentVerificationReport> = withContext(Dispatchers.IO) {
        runCatching {
            val ownerId = settings.ownerId.ifBlank { currentUserId }
            require(ownerId.isNotBlank()) { "स्कूल आईडी उपलब्ध नहीं है।" }

            // 1. Parse all verified students from bundled master CSV
            val parsed = loadBundledMasterStudents(context).getOrThrow()
            val masterStudents = parsed.validStudents

            // 2. Always fetch live Firestore records so reconciliation never runs against an empty/stale list
            val liveExistingStudents = repository.getStudentsForSchool(currentUserId, ownerId)
                .getOrElse { existingStudentsFallback }

            // 3. Save a recoverable pre-sync backup snapshot locally
            val snapshotMeta = StudentBackupSnapshotStore.createSnapshot(
                context = context,
                students = liveExistingStudents,
                sourceLabel = "Pre-Master-Sync ($ASSET_FILE_NAME)"
            ).getOrNull()

            // 4. Compute authoritative deterministic reconciliation plan
            val plan = StudentReconciliationEngine.reconcile(
                existingStudents = liveExistingStudents,
                importedStudents = masterStudents,
                existingClassSectionsMap = settings.classSectionsMap,
                sourceFileName = ASSET_FILE_NAME,
                authoritativeMaster = true
            )

            // 5. Apply in-place updates and genuinely missing additions in chunked Firestore batches
            val (updatedApplied, addedApplied) = if (plan.updatesToApply.isNotEmpty() || plan.newStudentsToAdd.isNotEmpty()) {
                repository.reconcileStudentsBatch(
                    updates = plan.updatesToApply,
                    additions = plan.newStudentsToAdd,
                    ownerId = ownerId,
                    authorizedUids = settings.authorizedUids,
                    effectiveRoleOverride = effectiveRoleOverride
                ).getOrThrow()
            } else {
                0 to 0
            }

            // 6. Register all discovered classes (LKG, UKG, 1..12) and sections (A..F) in school_settings
            val mergedSections = (settings.effectiveSections + SCHOOL_SECTIONS + plan.discoveredClassSections.values.flatten())
                .map { it.trim().uppercase() }
                .filter { it.isNotBlank() }
                .distinct()
            val mergedClasses = (settings.customClasses + SCHOOL_CLASSES + plan.discoveredClassSections.keys)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
            repository.saveClassSectionsMap(
                ownerId = ownerId,
                classSectionsMap = plan.discoveredClassSections,
                customSections = mergedSections,
                customClasses = mergedClasses
            )

            // 7. Build verification report with preserved data-integrity link counts
            val enrichedReport = StudentSectionEAnalyzer.enrichReportWithDataIntegrityCounts(
                report = plan.report,
                updatedStudentIds = plan.updatesToApply.map { it.first.id },
                attendanceRecords = attendanceRecords,
                dakshataMarksSheets = dakshataMarksSheets,
                dakshataCompetencyRecords = dakshataCompetencyRecords,
                dakshataRemedialPlans = dakshataRemedialPlans
            )

            val finalReport = enrichedReport.copy(
                backupSnapshotFileName = snapshotMeta?.fileName.orEmpty(),
                studentsCorrectedCount = updatedApplied,
                studentsNewlyAddedCount = addedApplied
            )

            if (updatedApplied > 0 || addedApplied > 0) {
                val auditDetails = buildString {
                    append("Verified Master Roster Sync ($ASSET_FILE_NAME): ")
                    append("Updated=$updatedApplied (Class/Section fixed=${finalReport.classOrSectionCorrectedCount}), ")
                    append("Added=$addedApplied, Unchanged=${finalReport.studentsUnchangedCount}, ")
                    append("TotalAfter=${finalReport.totalDatabaseStudentsAfter}")
                    if (snapshotMeta != null) append(" | Backup=${snapshotMeta.fileName}")
                }
                repository.writeAuditEntry(
                    ownerId = ownerId,
                    action = AuditLogAction.STUDENT_RECONCILIATION,
                    actorRole = actorRole,
                    targetUid = ownerId,
                    targetName = ASSET_FILE_NAME,
                    details = auditDetails
                )
            }

            markAutoSyncCompleted(context, ownerId)
            finalReport
        }
    }
}
