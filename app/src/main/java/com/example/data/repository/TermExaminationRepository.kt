package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.AdmitCardEligibilityStatus
import com.example.data.model.CcleUmangSessionRecord
import com.example.data.model.ExamAdmitCardPolicy
import com.example.data.model.MpbseExamPolicyConfig
import com.example.data.model.MpbseStreamGroup
import com.example.data.model.Student
import com.example.data.model.StudentCoScholasticRecord
import com.example.data.model.StudentExamAdmitCardRecord
import com.example.data.model.StudentStreamAssignment
import com.example.data.model.TermExamMarkRecord
import com.example.data.model.TermExamSchedule
import com.example.util.MpbseResultCalculationEngine
import com.example.util.TermExaminationEngine
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

/**
 * Offline-first Firestore repository for 5-Wing Term-Wise Examinations, MPBSE Class 9–12 Streams/Marks,
 * and CCLE / UMANG Co-Curricular Modules:
 * - `/term_exam_schedules/{scheduleId}`
 * - `/term_exam_marks/{markId}`
 * - `/mpbse_exam_configs/{ownerId}`
 * - `/mpbse_student_streams/{docId}`
 * - `/ccle_umang_sessions/{docId}`
 * - `/ccle_umang_student_records/{docId}`
 * Strictly uses the named Firestore database ID (`R.string.firestore_database_id`) configured with persistent disk cache.
 */
class TermExaminationRepository(context: Context) {

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    )
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private val schedulesCol get() = db.collection(COLLECTION_TERM_EXAM_SCHEDULES)
    private val marksCol get() = db.collection(COLLECTION_TERM_EXAM_MARKS)
    private val policyCol get() = db.collection(COLLECTION_MPBSE_EXAM_CONFIGS)
    private val streamsCol get() = db.collection(COLLECTION_MPBSE_STUDENT_STREAMS)
    private val sessionsCol get() = db.collection(COLLECTION_CCLE_UMANG_SESSIONS)
    private val coScholasticCol get() = db.collection(COLLECTION_CCLE_UMANG_STUDENT_RECORDS)
    private val admitCardPolicyCol get() = db.collection(COLLECTION_EXAM_ADMIT_CARD_CONFIGS)
    private val admitCardsCol get() = db.collection(COLLECTION_EXAM_ADMIT_CARDS)

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("लॉगिन आवश्यक है। (Sign-in required.)")

    fun observeSchedules(ownerId: String): Flow<List<TermExamSchedule>> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            schedulesCol
                .whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        TermExamSchedule::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<TermExamSchedule> { it.examDateIso.ifBlank { "9999-99-99" } }
                            .thenBy { it.shift }
                            .thenBy { it.className.toIntOrNull() ?: 99 }
                            .thenBy { it.section }
                    )
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeMarks(ownerId: String): Flow<List<TermExamMarkRecord>> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            marksCol
                .whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        TermExamMarkRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeMpbsePolicy(ownerId: String): Flow<MpbseExamPolicyConfig> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(MpbseExamPolicyConfig())
            return@flow
        }
        emitAll(
            policyCol.document(cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObject(
                        MpbseExamPolicyConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: MpbseExamPolicyConfig(id = cleanOwner, ownerId = cleanOwner)
                }
                .catch { emit(MpbseExamPolicyConfig(id = cleanOwner, ownerId = cleanOwner)) }
        )
    }

    fun observeStudentStreams(ownerId: String): Flow<List<StudentStreamAssignment>> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            streamsCol
                .whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StudentStreamAssignment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeCcleUmangSessions(ownerId: String): Flow<List<CcleUmangSessionRecord>> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            sessionsCol
                .whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CcleUmangSessionRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.sessionDateIso }
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeCoScholasticRecords(ownerId: String): Flow<List<StudentCoScholasticRecord>> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            coScholasticCol
                .whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StudentCoScholasticRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeAdmitCardPolicy(ownerId: String): Flow<ExamAdmitCardPolicy> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(ExamAdmitCardPolicy())
            return@flow
        }
        emitAll(
            admitCardPolicyCol.document(cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObject(
                        ExamAdmitCardPolicy::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: ExamAdmitCardPolicy(id = cleanOwner, ownerId = cleanOwner)
                }
                .catch { emit(ExamAdmitCardPolicy(id = cleanOwner, ownerId = cleanOwner)) }
        )
    }

    fun observeAdmitCards(ownerId: String): Flow<List<StudentExamAdmitCardRecord>> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            admitCardsCol
                .whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StudentExamAdmitCardRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { emit(emptyList()) }
        )
    }

    suspend fun saveSchedule(
        ownerId: String,
        schedule: TermExamSchedule,
        actorName: String
    ): Result<String> = runCatching {
        val uid = requireUid()
        val cleanOwner = ownerId.trim().ifBlank { uid }
        val safeClass = schedule.className.trim().replace(Regex("[^a-zA-Z0-9]"), "")
        val safeSec = schedule.section.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
        val safeSub = schedule.subjectName.trim().lowercase().replace(Regex("[^a-z0-9]"), "_").take(24)
        val docId = schedule.id.trim().ifBlank {
            "${cleanOwner}_${schedule.termType}_${safeClass}_${safeSec}_${safeSub}_${System.currentTimeMillis() % 100000}".take(120)
        }
        val isCreate = schedule.id.isBlank()
        val maxM = schedule.maxMarks.coerceAtLeast(1.0)
        val pracMax = schedule.practicalMaxMarks.coerceIn(0.0, maxM)
        val theoMax = if (schedule.theoryMaxMarks > 0.0) schedule.theoryMaxMarks.coerceIn(0.0, maxM)
        else (maxM - pracMax).coerceAtLeast(0.0)

        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "academicSession" to schedule.academicSession.ifBlank { "2026-27" },
            "termType" to schedule.termType,
            "wing" to schedule.wingEnum.name,
            "className" to schedule.className.trim(),
            "section" to schedule.section.trim().uppercase(),
            "subjectName" to schedule.subjectName.trim(),
            "subjectCode" to schedule.subjectCode.trim().take(24),
            "streamCode" to schedule.streamCode.trim().take(40),
            "examDateIso" to schedule.examDateIso.trim(),
            "shift" to schedule.shift,
            "reportingTime" to schedule.reportingTime.trim().ifBlank { "08:30 AM" }.take(24),
            "startTime" to schedule.startTime.trim(),
            "endTime" to schedule.endTime.trim(),
            "maxMarks" to maxM,
            "theoryMaxMarks" to theoMax,
            "practicalMaxMarks" to pracMax,
            "hasPractical" to (pracMax > 0.0 || schedule.hasPractical),
            "isNsqfVocational" to schedule.isNsqfVocational,
            "isAdditionalSubject" to schedule.isAdditionalSubject,
            "passingMarks" to schedule.passingMarks.coerceIn(0.0, maxM),
            "roomNo" to schedule.roomNo.trim().take(40),
            "invigilatorName" to schedule.invigilatorName.trim().take(100),
            "invigilatorUid" to schedule.invigilatorUid.trim().take(128),
            "instructions" to schedule.instructions.trim().take(500),
            "status" to schedule.status.ifBlank { "SCHEDULED" },
            "createdByUid" to (schedule.createdByUid.ifBlank { uid }),
            "createdByName" to (schedule.createdByName.ifBlank { actorName }),
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate || schedule.createdAt == null) {
            payload["createdAt"] = FieldValue.serverTimestamp()
        } else {
            payload["createdAt"] = schedule.createdAt
        }
        FirestoreCacheConfigurator.awaitOfflineSafe(
            schedulesCol.document(docId).set(payload, SetOptions.merge())
        )
        docId
    }

    suspend fun saveSchedulesBatch(
        ownerId: String,
        schedules: List<TermExamSchedule>,
        actorName: String
    ): Result<Int> = runCatching {
        val uid = requireUid()
        val cleanOwner = ownerId.trim().ifBlank { uid }
        if (schedules.isEmpty()) return@runCatching 0
        var saved = 0
        schedules.chunked(350).forEach { chunk ->
            val batch = db.batch()
            chunk.forEachIndexed { idx, schedule ->
                val safeClass = schedule.className.trim().replace(Regex("[^a-zA-Z0-9]"), "")
                val safeSec = schedule.section.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
                val safeSub = schedule.subjectCode.ifBlank { schedule.subjectName }
                    .trim().lowercase().replace(Regex("[^a-z0-9]"), "_").take(24)
                val docId = schedule.id.trim().ifBlank {
                    "${cleanOwner}_${schedule.termType}_${safeClass}_${safeSec}_${safeSub}_${(System.currentTimeMillis() + idx) % 100000}".take(120)
                }
                val maxM = schedule.maxMarks.coerceAtLeast(1.0)
                val pracMax = schedule.practicalMaxMarks.coerceIn(0.0, maxM)
                val theoMax = if (schedule.theoryMaxMarks > 0.0) schedule.theoryMaxMarks.coerceIn(0.0, maxM)
                else (maxM - pracMax).coerceAtLeast(0.0)
                val payload = hashMapOf<String, Any>(
                    "ownerId" to cleanOwner,
                    "academicSession" to schedule.academicSession.ifBlank { "2026-27" },
                    "termType" to schedule.termType,
                    "wing" to schedule.wingEnum.name,
                    "className" to schedule.className.trim(),
                    "section" to schedule.section.trim().uppercase(),
                    "subjectName" to schedule.subjectName.trim(),
                    "subjectCode" to schedule.subjectCode.trim().take(24),
                    "streamCode" to schedule.streamCode.trim().take(40),
                    "examDateIso" to schedule.examDateIso.trim(),
                    "shift" to schedule.shift,
                    "reportingTime" to schedule.reportingTime.trim().ifBlank { "08:30 AM" }.take(24),
                    "startTime" to schedule.startTime.trim(),
                    "endTime" to schedule.endTime.trim(),
                    "maxMarks" to maxM,
                    "theoryMaxMarks" to theoMax,
                    "practicalMaxMarks" to pracMax,
                    "hasPractical" to (pracMax > 0.0 || schedule.hasPractical),
                    "isNsqfVocational" to schedule.isNsqfVocational,
                    "isAdditionalSubject" to schedule.isAdditionalSubject,
                    "passingMarks" to schedule.passingMarks.coerceIn(0.0, maxM),
                    "roomNo" to schedule.roomNo.trim().take(40),
                    "invigilatorName" to schedule.invigilatorName.trim().take(100),
                    "invigilatorUid" to schedule.invigilatorUid.trim().take(128),
                    "instructions" to schedule.instructions.trim().take(500),
                    "status" to schedule.status.ifBlank { "SCHEDULED" },
                    "createdByUid" to (schedule.createdByUid.ifBlank { uid }),
                    "createdByName" to (schedule.createdByName.ifBlank { actorName }).take(100),
                    "updatedByUid" to uid,
                    "createdAt" to (schedule.createdAt ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(schedulesCol.document(docId), payload, SetOptions.merge())
                saved++
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
        }
        saved
    }

    suspend fun deleteSchedule(scheduleId: String): Result<Unit> = runCatching {
        val cleanId = scheduleId.trim()
        if (cleanId.isBlank()) return@runCatching
        FirestoreCacheConfigurator.awaitOfflineSafe(
            schedulesCol.document(cleanId).delete()
        )
    }

    suspend fun saveMarksBatch(
        ownerId: String,
        schedule: TermExamSchedule,
        records: List<TermExamMarkRecord>,
        actorName: String
    ): Result<Int> = runCatching {
        val uid = requireUid()
        val cleanOwner = ownerId.trim().ifBlank { uid }
        if (records.isEmpty()) return@runCatching 0

        val maxM = schedule.maxMarks.coerceAtLeast(1.0)
        val pracMax = schedule.effectivePracticalMax.coerceIn(0.0, maxM)
        val theoMax = schedule.effectiveTheoryMax.coerceIn(0.0, maxM)

        var saved = 0
        records.chunked(350).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { rec ->
                val safeStu = rec.studentId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)
                val safeSched = schedule.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(60)
                val docId = rec.id.trim().ifBlank { "${safeSched}_$safeStu".take(120) }

                val tMarks = if (rec.absent) 0.0 else rec.theoryMarks.coerceIn(0.0, theoMax)
                val pMarks = if (rec.absent) 0.0 else rec.practicalMarks.coerceIn(0.0, pracMax)
                val totalObt = if (rec.absent) {
                    0.0
                } else if (schedule.usesSplitMarks) {
                    (tMarks + pMarks).coerceIn(0.0, maxM)
                } else {
                    rec.obtainedMarks.coerceIn(0.0, maxM)
                }

                val outcome = TermExaminationEngine.calculateGradeAndStatus(
                    obtainedMarks = totalObt,
                    maxMarks = maxM,
                    passingMarks = schedule.passingMarks,
                    absent = rec.absent
                )
                val pctRounded = (outcome.percentage * 10.0).roundToInt() / 10.0
                val isDistinction = !rec.absent && pctRounded >= 75.0
                val resStatus = when {
                    rec.absent -> "ABSENT"
                    outcome.passed -> "PASS"
                    else -> "SUPP"
                }

                val payload = hashMapOf<String, Any>(
                    "ownerId" to cleanOwner,
                    "scheduleId" to schedule.id,
                    "academicSession" to schedule.academicSession.ifBlank { "2026-27" },
                    "termType" to schedule.termType,
                    "wing" to schedule.wingEnum.name,
                    "className" to schedule.className.trim(),
                    "section" to schedule.section.trim().uppercase(),
                    "subjectName" to schedule.subjectName.trim(),
                    "subjectCode" to (rec.subjectCode.ifBlank { schedule.subjectCode }).trim().take(24),
                    "studentId" to rec.studentId.trim(),
                    "studentName" to rec.studentName.trim().take(120),
                    "rollNo" to rec.rollNo.trim().take(32),
                    "theoryMarks" to tMarks,
                    "practicalMarks" to pMarks,
                    "theoryMaxMarks" to theoMax,
                    "practicalMaxMarks" to pracMax,
                    "obtainedMarks" to totalObt,
                    "maxMarks" to maxM,
                    "passingMarks" to schedule.passingMarks.coerceIn(0.0, maxM),
                    "graceMarks" to rec.graceMarks.coerceIn(0.0, 10.0),
                    "absent" to rec.absent,
                    "percentage" to pctRounded,
                    "grade" to if (rec.absent) "AB" else MpbseResultCalculationEngine.gradeForPercentage(pctRounded),
                    "distinction" to isDistinction,
                    "passed" to outcome.passed,
                    "resultStatus" to resStatus,
                    "approvalStatus" to rec.approvalStatus.ifBlank { "DRAFT" },
                    "approvedByUid" to rec.approvedByUid.take(128),
                    "approvedByName" to rec.approvedByName.take(100),
                    "remarks" to rec.remarks.trim().take(240),
                    "enteredByUid" to uid,
                    "enteredByName" to actorName.take(100),
                    "createdByUid" to rec.createdByUid.ifBlank { uid },
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (rec.createdAt != null) {
                    payload["createdAt"] = rec.createdAt
                } else {
                    payload["createdAt"] = FieldValue.serverTimestamp()
                }
                batch.set(marksCol.document(docId), payload, SetOptions.merge())
                saved++
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
        }
        saved
    }

    /**
     * Approves and locks/publishes exam marks for a class-section & term (gated by `exam.approve_results`).
     */
    suspend fun approveTermMarksBatch(
        markRecords: List<TermExamMarkRecord>,
        actorName: String,
        publishStatus: String = "APPROVED"
    ): Result<Int> = runCatching {
        val uid = requireUid()
        val valid = markRecords.filter { it.id.isNotBlank() }
        if (valid.isEmpty()) return@runCatching 0
        var count = 0
        valid.chunked(350).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { rec ->
                batch.set(
                    marksCol.document(rec.id),
                    mapOf(
                        "approvalStatus" to publishStatus,
                        "approvedByUid" to uid,
                        "approvedByName" to actorName.take(100),
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                count++
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
        }
        count
    }

    suspend fun saveMpbsePolicy(
        ownerId: String,
        policy: MpbseExamPolicyConfig,
        actorName: String
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val cleanOwner = ownerId.trim().ifBlank { uid }
        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "academicSession" to policy.academicSession.trim().ifBlank { "2026-27" },
            "udiseCode" to policy.udiseCode.trim().take(24),
            "schoolCode" to policy.schoolCode.trim().take(24),
            "boardCode" to policy.boardCode.trim().take(32),
            "sankulName" to policy.sankulName.trim().take(160),
            "defaultMedium" to policy.defaultMedium.trim().take(60),
            "bestOfFiveEnabled" to policy.bestOfFiveEnabled,
            "graceMarksEnabled" to policy.graceMarksEnabled,
            "maxGraceMarks" to policy.maxGraceMarks.coerceIn(0, 10),
            "annualWeightageMode" to policy.weightageModeEnum.name,
            "quarterlyWeightPct" to policy.quarterlyWeightPct.coerceIn(0, 100),
            "halfYearlyWeightPct" to policy.halfYearlyWeightPct.coerceIn(0, 100),
            "annualWeightPct" to policy.annualWeightPct.coerceIn(0, 100),
            "houses" to policy.effectiveHouses.take(12),
            "enabledNsqfSubjects" to policy.enabledNsqfSubjects.take(20),
            "customSubjects" to policy.customSubjects.take(40),
            "updatedByUid" to uid,
            "updatedByName" to actorName.take(100),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        FirestoreCacheConfigurator.awaitOfflineSafe(
            policyCol.document(cleanOwner).set(payload, SetOptions.merge())
        )
    }

    suspend fun saveStudentStreamAssignment(
        ownerId: String,
        assignment: StudentStreamAssignment,
        actorName: String
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val cleanOwner = ownerId.trim().ifBlank { uid }
        val safeStu = assignment.studentId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64)
        val docId = assignment.id.trim().ifBlank { "${cleanOwner}_$safeStu".take(120) }
        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "academicSession" to assignment.academicSession.ifBlank { "2026-27" },
            "studentId" to assignment.studentId.trim(),
            "studentName" to assignment.studentName.trim().take(120),
            "className" to assignment.className.trim().take(16),
            "section" to assignment.section.trim().uppercase().take(8),
            "streamCode" to assignment.streamEnum.code,
            "mainSubjects" to assignment.mainSubjects.filter { it.isNotBlank() }.take(8),
            "additionalSubject" to assignment.additionalSubject.trim().take(80),
            "mathLevel" to assignment.mathLevelEnum.code,
            "medium" to assignment.medium.trim().ifBlank { "हिन्दी माध्यम" }.take(60),
            "houseName" to assignment.houseName.trim().take(80),
            "updatedByUid" to uid,
            "updatedByName" to actorName.take(100),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        FirestoreCacheConfigurator.awaitOfflineSafe(
            streamsCol.document(docId).set(payload, SetOptions.merge())
        )
    }

    suspend fun bulkAssignStreamToStudents(
        ownerId: String,
        students: List<Student>,
        stream: MpbseStreamGroup,
        mainSubjects: List<String>,
        additionalSubject: String,
        medium: String,
        actorName: String,
        mathLevel: String = com.example.data.model.Class10MathLevel.STANDARD.code
    ): Result<Int> = runCatching {
        val uid = requireUid()
        val cleanOwner = ownerId.trim().ifBlank { uid }
        if (students.isEmpty()) return@runCatching 0
        var count = 0
        students.chunked(350).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { stu ->
                val safeStu = stu.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64)
                val docId = "${cleanOwner}_$safeStu".take(120)
                val payload = hashMapOf<String, Any>(
                    "ownerId" to cleanOwner,
                    "academicSession" to "2026-27",
                    "studentId" to stu.id.trim(),
                    "studentName" to stu.name.trim().take(120),
                    "className" to stu.className.trim().take(16),
                    "section" to stu.section.trim().uppercase().take(8),
                    "streamCode" to stream.code,
                    "mainSubjects" to mainSubjects.filter { it.isNotBlank() }.take(8),
                    "additionalSubject" to additionalSubject.trim().take(80),
                    "mathLevel" to com.example.data.model.Class10MathLevel.safeValueOf(mathLevel).code,
                    "medium" to medium.trim().ifBlank { "हिन्दी माध्यम" }.take(60),
                    "updatedByUid" to uid,
                    "updatedByName" to actorName.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(streamsCol.document(docId), payload, SetOptions.merge())
                count++
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
        }
        count
    }

    suspend fun saveCcleUmangSession(
        ownerId: String,
        session: CcleUmangSessionRecord,
        actorName: String
    ): Result<String> = runCatching {
        val uid = requireUid()
        val cleanOwner = ownerId.trim().ifBlank { uid }
        val docId = session.id.trim().ifBlank {
            "${cleanOwner}_${session.programType}_${System.currentTimeMillis()}".take(120)
        }
        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "academicSession" to session.academicSession.ifBlank { "2026-27" },
            "programType" to session.programType.ifBlank { "CCLE" },
            "sessionDateIso" to session.sessionDateIso.trim().take(20),
            "className" to session.className.trim().take(24),
            "section" to session.section.trim().uppercase().take(12),
            "categoryOrTopic" to session.categoryOrTopic.trim().take(120),
            "activityTitle" to session.activityTitle.trim().take(160),
            "houseName" to session.houseName.trim().take(80),
            "housePointsAwarded" to session.housePointsAwarded.coerceIn(0, 500),
            "nodalTeacherName" to session.nodalTeacherName.trim().take(100),
            "nodalTeacherUid" to session.nodalTeacherUid.trim().take(128),
            "participatingStudentIds" to session.participatingStudentIds.take(400),
            "participantCount" to session.participantCount.coerceAtLeast(session.participatingStudentIds.size),
            "remarks" to session.remarks.trim().take(400),
            "createdByUid" to session.createdByUid.ifBlank { uid },
            "createdByName" to session.createdByName.ifBlank { actorName }.take(100),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (session.createdAt == null) {
            payload["createdAt"] = FieldValue.serverTimestamp()
        } else {
            payload["createdAt"] = session.createdAt
        }
        FirestoreCacheConfigurator.awaitOfflineSafe(
            sessionsCol.document(docId).set(payload, SetOptions.merge())
        )
        docId
    }

    suspend fun deleteCcleUmangSession(sessionId: String): Result<Unit> = runCatching {
        val cleanId = sessionId.trim()
        if (cleanId.isBlank()) return@runCatching
        FirestoreCacheConfigurator.awaitOfflineSafe(
            sessionsCol.document(cleanId).delete()
        )
    }

    suspend fun saveStudentCoScholasticRecord(
        ownerId: String,
        record: StudentCoScholasticRecord,
        actorName: String
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val cleanOwner = ownerId.trim().ifBlank { uid }
        val safeStu = record.studentId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64)
        val docId = record.id.trim().ifBlank { "${cleanOwner}_$safeStu".take(120) }
        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "academicSession" to record.academicSession.ifBlank { "2026-27" },
            "studentId" to record.studentId.trim(),
            "studentName" to record.studentName.trim().take(120),
            "className" to record.className.trim().take(16),
            "section" to record.section.trim().uppercase().take(8),
            "houseName" to record.houseName.trim().take(80),
            "housePoints" to record.housePoints.coerceIn(0, 10000),
            "ccleGrade" to record.ccleGrade.trim().ifBlank { "A" }.take(4),
            "umangGrade" to record.umangGrade.trim().ifBlank { "A" }.take(4),
            "sportsYogaGrade" to record.sportsYogaGrade.trim().ifBlank { "A" }.take(4),
            "disciplineCleanlinessGrade" to record.disciplineCleanlinessGrade.trim().ifBlank { "A" }.take(4),
            "careerGuidanceStatus" to record.careerGuidanceStatus.trim().take(120),
            "selfDefenceGirlsStatus" to record.selfDefenceGirlsStatus.trim().take(120),
            "nccNssScoutClub" to record.nccNssScoutClub.trim().take(80),
            "ecoYouthClubStatus" to record.ecoYouthClubStatus.trim().take(120),
            "ptmAttendanceCount" to record.ptmAttendanceCount.coerceIn(0, 50),
            "ptmRemarks" to record.ptmRemarks.trim().take(300),
            "activityBadges" to record.activityBadges.take(20),
            "updatedByUid" to uid,
            "updatedByName" to actorName.take(100),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        FirestoreCacheConfigurator.awaitOfflineSafe(
            coScholasticCol.document(docId).set(payload, SetOptions.merge())
        )
    }

    suspend fun saveAdmitCardPolicy(
        ownerId: String,
        policy: ExamAdmitCardPolicy,
        actorName: String
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val cleanOwner = ownerId.trim().ifBlank { uid }
        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "academicSession" to policy.academicSession.ifBlank { "2026-27" },
            "instructionsHi" to policy.effectiveInstructionsHi.take(12),
            "instructionsEn" to policy.effectiveInstructionsEn.take(12),
            "defaultRollPrefix" to policy.defaultRollPrefix.trim().take(24),
            "defaultRollStart" to policy.defaultRollStart.coerceIn(1, 999999),
            "defaultRoomStart" to policy.defaultRoomStart.coerceIn(1, 200),
            "defaultRoomCapacity" to policy.defaultRoomCapacity.coerceIn(4, 120),
            "enforceAttendance75Flag" to policy.enforceAttendance75Flag,
            "minAttendancePercent" to policy.minAttendancePercent.coerceIn(0.0, 100.0),
            "defaultLayoutMode" to policy.layoutEnum.name,
            "updatedByUid" to uid,
            "updatedByName" to actorName.take(100),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        FirestoreCacheConfigurator.awaitOfflineSafe(
            admitCardPolicyCol.document(cleanOwner).set(payload, SetOptions.merge())
        )
    }

    suspend fun saveAdmitCardsBatch(
        ownerId: String,
        records: List<StudentExamAdmitCardRecord>,
        actorName: String
    ): Result<Int> = runCatching {
        val uid = requireUid()
        val cleanOwner = ownerId.trim().ifBlank { uid }
        if (records.isEmpty()) return@runCatching 0
        var count = 0
        records.chunked(350).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { rec ->
                val safeStu = rec.studentId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(50)
                val docId = rec.id.trim().ifBlank { "${cleanOwner}_${rec.termType}_$safeStu".take(120) }
                val payload = hashMapOf<String, Any>(
                    "ownerId" to cleanOwner,
                    "academicSession" to rec.academicSession.ifBlank { "2026-27" },
                    "termType" to rec.termEnum.name,
                    "studentId" to rec.studentId.trim(),
                    "studentName" to rec.studentName.trim().take(120),
                    "className" to rec.className.trim().take(16),
                    "section" to rec.section.trim().uppercase().take(8),
                    "streamCode" to rec.streamCode.trim().take(40),
                    "examRollNo" to rec.examRollNo.trim().take(40),
                    "roomNo" to rec.roomNo.trim().take(32),
                    "seatNo" to rec.seatNo.coerceIn(0, 500),
                    "attendancePercent" to rec.attendancePercent.coerceIn(0.0, 100.0),
                    "attendancePresentDays" to rec.attendancePresentDays.coerceAtLeast(0),
                    "attendanceTotalDays" to rec.attendanceTotalDays.coerceAtLeast(0),
                    "eligibilityStatus" to rec.eligibilityEnum.name,
                    "holdReason" to rec.holdReason.trim().take(240),
                    "issuedAtIso" to rec.issuedAtIso.trim().take(20),
                    "updatedByUid" to uid,
                    "updatedByName" to actorName.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(admitCardsCol.document(docId), payload, SetOptions.merge())
                count++
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
        }
        count
    }

    suspend fun updateAdmitCardEligibility(
        ownerId: String,
        record: StudentExamAdmitCardRecord,
        newStatus: AdmitCardEligibilityStatus,
        reason: String,
        actorName: String
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val cleanOwner = ownerId.trim().ifBlank { uid }
        val safeStu = record.studentId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(50)
        val docId = record.id.trim().ifBlank { "${cleanOwner}_${record.termType}_$safeStu".take(120) }
        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "academicSession" to record.academicSession.ifBlank { "2026-27" },
            "termType" to record.termEnum.name,
            "studentId" to record.studentId.trim(),
            "studentName" to record.studentName.trim().take(120),
            "className" to record.className.trim().take(16),
            "section" to record.section.trim().uppercase().take(8),
            "streamCode" to record.streamCode.trim().take(40),
            "examRollNo" to record.examRollNo.trim().take(40),
            "roomNo" to record.roomNo.trim().take(32),
            "seatNo" to record.seatNo.coerceIn(0, 500),
            "attendancePercent" to record.attendancePercent.coerceIn(0.0, 100.0),
            "attendancePresentDays" to record.attendancePresentDays.coerceAtLeast(0),
            "attendanceTotalDays" to record.attendanceTotalDays.coerceAtLeast(0),
            "eligibilityStatus" to newStatus.name,
            "holdReason" to reason.trim().take(240),
            "updatedByUid" to uid,
            "updatedByName" to actorName.take(100),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        FirestoreCacheConfigurator.awaitOfflineSafe(
            admitCardsCol.document(docId).set(payload, SetOptions.merge())
        )
    }

    companion object {
        const val COLLECTION_TERM_EXAM_SCHEDULES = "term_exam_schedules"
        const val COLLECTION_TERM_EXAM_MARKS = "term_exam_marks"
        const val COLLECTION_MPBSE_EXAM_CONFIGS = "mpbse_exam_configs"
        const val COLLECTION_MPBSE_STUDENT_STREAMS = "mpbse_student_streams"
        const val COLLECTION_CCLE_UMANG_SESSIONS = "ccle_umang_sessions"
        const val COLLECTION_CCLE_UMANG_STUDENT_RECORDS = "ccle_umang_student_records"
        const val COLLECTION_EXAM_ADMIT_CARD_CONFIGS = "exam_admit_card_configs"
        const val COLLECTION_EXAM_ADMIT_CARDS = "exam_admit_cards"
    }
}
