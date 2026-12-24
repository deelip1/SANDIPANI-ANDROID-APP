package com.example.data.migration

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.util.ExportedArtifact
import com.google.firebase.Timestamp
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.GeoPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Defines each canonical backup collection key requested for Laravel 12 MySQL migration
 * mapped to this Android app's actual live Firestore collections.
 */
data class BackupCollectionSpec(
    val exportKey: String,
    val labelHi: String,
    val liveFirestoreCollections: List<String>
)

data class BackupCollectionResult(
    val exportKey: String,
    val documentCount: Int,
    val status: String, // "ok" | "empty" | "permission_denied" | "error"
    val sourceCounts: Map<String, Int> = emptyMap(),
    val note: String = ""
)

data class BackupExportProgress(
    val currentCollectionKey: String = "",
    val currentCollectionLabelHi: String = "",
    val completedCollections: Int = 0,
    val totalCollections: Int = CANONICAL_BACKUP_SPECS.size,
    val documentsExportedSoFar: Int = 0,
    val chunkIndex: Int = 0,
    val isRunning: Boolean = false
) {
    val fraction: Float
        get() = if (totalCollections <= 0) 0f
        else (completedCollections.toFloat() / totalCollections.toFloat()).coerceIn(0f, 1f)
}

data class FirebaseBackupResult(
    val artifact: ExportedArtifact,
    val exportedAtIso: String,
    val totalDocuments: Int,
    val fileSizeBytes: Long,
    val collectionResults: List<BackupCollectionResult>
)

val CANONICAL_BACKUP_SPECS: List<BackupCollectionSpec> = listOf(
    BackupCollectionSpec("users", "उपयोगकर्ता (users)", listOf("users", "staff_profiles")),
    BackupCollectionSpec("role_permissions", "रोल अनुमति मैट्रिक्स (role_permissions)", listOf("school_settings")),
    BackupCollectionSpec("user_permissions", "यूज़र अनुमतियाँ (user_permissions)", listOf("user_permissions")),
    BackupCollectionSpec(
        "teacher_allocations",
        "शिक्षक आवंटन (teacher_allocations)",
        listOf("class_teacher_assignments", "teacher_subject_mappings", "teacher_permission_grants")
    ),
    BackupCollectionSpec("students", "विद्यार्थी (students)", listOf("students")),
    BackupCollectionSpec(
        "exams",
        "परीक्षाएँ (exams)",
        listOf("pratibha_parv_exams", "term_exam_schedules", "dakshata_exams", "mpbse_exam_configs")
    ),
    BackupCollectionSpec("pratibha_parv_questions", "प्रतिभा पर्व प्रश्न/LO (pratibha_parv_questions)", listOf("pratibha_parv_los")),
    BackupCollectionSpec("pratibha_parv_responses", "प्रतिभा पर्व उत्तर पत्रक (pratibha_parv_responses)", listOf("pratibha_parv_sheets")),
    BackupCollectionSpec(
        "exam_blueprints",
        "परीक्षा ब्लूप्रिंट व रूब्रिक (exam_blueprints)",
        listOf("assessment_rubrics", "learning_outcomes", "dakshata_exam_configs", "exam_admit_card_configs")
    ),
    BackupCollectionSpec(
        "exam_marks",
        "अंक व मूल्यांकन (exam_marks)",
        listOf("term_exam_marks", "dakshata_marks_sheets", "student_rubric_evaluations", "competency_assessments")
    ),
    BackupCollectionSpec("pratibha_parv_snapshots", "प्रतिभा पर्व स्नैपशॉट (pratibha_parv_snapshots)", listOf("pratibha_parv_snapshots")),
    BackupCollectionSpec(
        "counseling",
        "परामर्श व PTM (counseling)",
        listOf("counseling_case_notes", "ptm_counseling_records", "student_psychometric_results")
    ),
    BackupCollectionSpec(
        "security_audit_logs",
        "सुरक्षा ऑडिट लॉग (security_audit_logs)",
        listOf("security_audit_logs", "audit_logs", "permission_audit_logs")
    )
)

/**
 * Read-limit-safe chunked Firestore JSON exporter for zero-downtime migration to Hostinger MySQL.
 * Streams JSON directly to disk using `BufferedWriter`, queries strictly in bounded pages (`limit(chunkSize)`),
 * inserts small pacing delays between chunks to protect daily Firestore read quotas,
 * and emits `{ "exportedAt": "...", "collections": { ... } }`.
 */
object FirebaseBackupExporter {

    private const val CHUNK_DELAY_MS = 120L

    /**
     * Fetches server-side aggregate counts (`getCountFromServer`) for parity checking
     * (`students`, `exams`, `exam_marks`) at minimal read cost (~1 read per 1,000 docs).
     */
    suspend fun fetchParityCountsFromServer(
        db: FirebaseFirestore,
        ownerId: String
    ): Map<String, Long> = withContext(Dispatchers.IO) {
        val cleanOwner = ownerId.trim()
        suspend fun countCollection(colName: String, scopeByOwner: Boolean): Long {
            return runCatching {
                val baseQuery = if (scopeByOwner && cleanOwner.isNotBlank()) {
                    db.collection(colName).whereEqualTo("ownerId", cleanOwner)
                } else {
                    db.collection(colName)
                }
                baseQuery.count().get(AggregateSource.SERVER).await().count
            }.recoverCatching {
                // Fallback without owner filter only for config collections keyed by docId
                db.collection(colName).count().get(AggregateSource.SERVER).await().count
            }.getOrDefault(-1L)
        }

        val studentsCount = countCollection("students", scopeByOwner = true)

        val examCols = listOf("pratibha_parv_exams", "term_exam_schedules", "dakshata_exams", "mpbse_exam_configs")
        var examsSum = 0L
        var anyExamOk = false
        for (col in examCols) {
            val c = countCollection(col, scopeByOwner = col != "mpbse_exam_configs")
            if (c >= 0L) {
                examsSum += c
                anyExamOk = true
            }
        }

        val markCols = listOf("term_exam_marks", "dakshata_marks_sheets", "student_rubric_evaluations", "competency_assessments")
        var marksSum = 0L
        var anyMarkOk = false
        for (col in markCols) {
            val c = countCollection(col, scopeByOwner = true)
            if (c >= 0L) {
                marksSum += c
                anyMarkOk = true
            }
        }

        mapOf(
            "students" to studentsCount,
            "exams" to if (anyExamOk) examsSum else -1L,
            "exam_marks" to if (anyMarkOk) marksSum else -1L
        )
    }

    suspend fun exportFullBackupJson(
        context: Context,
        db: FirebaseFirestore,
        databaseId: String,
        ownerId: String,
        chunkSize: Int = 100,
        onProgress: (BackupExportProgress) -> Unit = {}
    ): Result<FirebaseBackupResult> = withContext(Dispatchers.IO) {
        val safeChunkSize = chunkSize.coerceIn(25, 250)
        val exportedAtIso = HostingerApiClient.nowIsoUtc()
        val fileTimestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "Sandipani_Firebase_Backup_${fileTimestamp}.json"
        val outFile = File(exportsDir, fileName)

        val results = mutableListOf<BackupCollectionResult>()
        var grandTotalDocs = 0

        try {
            BufferedWriter(OutputStreamWriter(FileOutputStream(outFile), StandardCharsets.UTF_8)).use { writer ->
                writer.write("{\n")
                writer.write("  \"exportedAt\": ${JSONObject.quote(exportedAtIso)},\n")
                writer.write("  \"app\": \"Sandipani Smart School (SVBP Shajapur)\",\n")
                writer.write("  \"databaseId\": ${JSONObject.quote(databaseId)},\n")
                writer.write("  \"ownerId\": ${JSONObject.quote(ownerId)},\n")
                writer.write("  \"chunkSize\": $safeChunkSize,\n")
                writer.write("  \"collections\": {\n")

                CANONICAL_BACKUP_SPECS.forEachIndexed { specIdx, spec ->
                    onProgress(
                        BackupExportProgress(
                            currentCollectionKey = spec.exportKey,
                            currentCollectionLabelHi = spec.labelHi,
                            completedCollections = specIdx,
                            totalCollections = CANONICAL_BACKUP_SPECS.size,
                            documentsExportedSoFar = grandTotalDocs,
                            chunkIndex = 0,
                            isRunning = true
                        )
                    )

                    writer.write("    ${JSONObject.quote(spec.exportKey)}: [")
                    var colDocCount = 0
                    var firstDocInKey = true
                    var denied = false
                    var lastErr = ""
                    val srcCounts = LinkedHashMap<String, Int>()

                    for (liveCol in spec.liveFirestoreCollections) {
                        var liveCount = 0
                        var lastDoc: DocumentSnapshot? = null
                        var chunkNo = 0
                        try {
                            while (true) {
                                var query = db.collection(liveCol)
                                    .orderBy(FieldPath.documentId())
                                    .limit(safeChunkSize.toLong())
                                if (lastDoc != null) {
                                    query = query.startAfter(lastDoc)
                                }
                                val snap = query.get().await()
                                if (snap.isEmpty) break

                                chunkNo++
                                for (doc in snap.documents) {
                                    val obj = documentToJson(doc, liveCol)
                                    if (!firstDocInKey) {
                                        writer.write(",")
                                    }
                                    writer.write("\n      ")
                                    writer.write(obj.toString())
                                    firstDocInKey = false
                                    liveCount++
                                    colDocCount++
                                    grandTotalDocs++
                                }

                                lastDoc = snap.documents.last()
                                onProgress(
                                    BackupExportProgress(
                                        currentCollectionKey = spec.exportKey,
                                        currentCollectionLabelHi = "${spec.labelHi} • $liveCol",
                                        completedCollections = specIdx,
                                        totalCollections = CANONICAL_BACKUP_SPECS.size,
                                        documentsExportedSoFar = grandTotalDocs,
                                        chunkIndex = chunkNo,
                                        isRunning = true
                                    )
                                )

                                if (snap.size() < safeChunkSize) break
                                delay(CHUNK_DELAY_MS)
                            }
                            srcCounts[liveCol] = liveCount
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (fse: FirebaseFirestoreException) {
                            if (fse.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                                denied = true
                                lastErr = "PERMISSION_DENIED on $liveCol"
                            } else {
                                lastErr = fse.localizedMessage ?: fse.code.name
                            }
                            srcCounts[liveCol] = liveCount
                        } catch (e: Exception) {
                            lastErr = e.localizedMessage ?: "error"
                            srcCounts[liveCol] = liveCount
                        }
                    }

                    if (!firstDocInKey) writer.write("\n    ")
                    writer.write("]")
                    if (specIdx < CANONICAL_BACKUP_SPECS.lastIndex) writer.write(",")
                    writer.write("\n")

                    val status = when {
                        colDocCount > 0 && denied -> "partial"
                        colDocCount > 0 -> "ok"
                        denied -> "permission_denied"
                        lastErr.isNotBlank() -> "error"
                        else -> "empty"
                    }
                    results.add(
                        BackupCollectionResult(
                            exportKey = spec.exportKey,
                            documentCount = colDocCount,
                            status = status,
                            sourceCounts = srcCounts,
                            note = lastErr
                        )
                    )
                }

                writer.write("  },\n")
                writer.write("  \"meta\": {\n")
                writer.write("    \"totalDocuments\": $grandTotalDocs,\n")
                writer.write("    \"collectionsSummary\": {\n")
                results.forEachIndexed { idx, r ->
                    val summaryObj = JSONObject().apply {
                        put("count", r.documentCount)
                        put("status", r.status)
                        val srcObj = JSONObject()
                        r.sourceCounts.forEach { (k, v) -> srcObj.put(k, v) }
                        put("sources", srcObj)
                        if (r.note.isNotBlank()) put("note", r.note)
                    }
                    writer.write("      ${JSONObject.quote(r.exportKey)}: $summaryObj")
                    if (idx < results.lastIndex) writer.write(",")
                    writer.write("\n")
                }
                writer.write("    }\n")
                writer.write("  }\n")
                writer.write("}\n")
                writer.flush()
            }

            onProgress(
                BackupExportProgress(
                    currentCollectionKey = "done",
                    currentCollectionLabelHi = "बैकअप तैयार ($grandTotalDocs रिकॉर्ड)",
                    completedCollections = CANONICAL_BACKUP_SPECS.size,
                    totalCollections = CANONICAL_BACKUP_SPECS.size,
                    documentsExportedSoFar = grandTotalDocs,
                    isRunning = false
                )
            )

            Result.success(
                FirebaseBackupResult(
                    artifact = ExportedArtifact(
                        file = outFile,
                        mimeType = "application/json",
                        displayName = fileName
                    ),
                    exportedAtIso = exportedAtIso,
                    totalDocuments = grandTotalDocs,
                    fileSizeBytes = outFile.length(),
                    collectionResults = results
                )
            )
        } catch (ce: CancellationException) {
            runCatching { outFile.delete() }
            throw ce
        } catch (e: Exception) {
            runCatching { outFile.delete() }
            Result.failure(e)
        }
    }

    /**
     * Zero-permission Downloads save under `Downloads/SandipaniBackups/`.
     */
    fun saveBackupToDeviceDownloads(
        context: Context,
        artifact: ExportedArtifact
    ): Result<String> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, artifact.displayName)
                put(MediaStore.Downloads.MIME_TYPE, "application/json")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SandipaniBackups")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Downloads फ़ोल्डर में बैकअप फ़ाइल नहीं बन सकी।")
            resolver.openOutputStream(uri)?.use { out ->
                artifact.file.inputStream().use { input -> input.copyTo(out) }
            } ?: error("बैकअप लिखने में त्रुटि।")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Downloads/SandipaniBackups/${artifact.displayName}"
        } else {
            val outDir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
                "SandipaniBackups"
            ).apply { mkdirs() }
            val dest = File(outDir, artifact.displayName)
            artifact.file.copyTo(dest, overwrite = true)
            dest.absolutePath
        }
    }

    private fun documentToJson(doc: DocumentSnapshot, sourceCollection: String): JSONObject {
        val obj = JSONObject()
        val data = doc.data.orEmpty()
        val hasValidId = data["id"]?.toString()?.isNotBlank() == true
        obj.put("_id", doc.id)
        if (!hasValidId) {
            obj.put("id", doc.id)
        }
        obj.put("_sourceCollection", sourceCollection)
        for ((k, v) in data) {
            if (k == "id" && !hasValidId) continue
            obj.put(k, toJsonValue(v))
        }
        return obj
    }

    internal fun toJsonValue(value: Any?): Any {
        return when (value) {
            null -> JSONObject.NULL
            is Boolean, is Int, is Long, is Double, is Float, is String -> value
            is Timestamp -> formatIsoUtc(value.toDate())
            is Date -> formatIsoUtc(value)
            is GeoPoint -> JSONObject().apply {
                put("lat", value.latitude)
                put("lng", value.longitude)
            }
            is com.google.firebase.firestore.DocumentReference -> value.path
            is com.google.firebase.firestore.Blob -> android.util.Base64.encodeToString(value.toBytes(), android.util.Base64.NO_WRAP)
            is Map<*, *> -> JSONObject().apply {
                value.forEach { (mk, mv) ->
                    if (mk != null) put(mk.toString(), toJsonValue(mv))
                }
            }
            is Iterable<*> -> JSONArray().apply {
                value.forEach { item -> put(toJsonValue(item)) }
            }
            else -> value.toString()
        }
    }

    private fun formatIsoUtc(date: Date): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(date)
    }
}
