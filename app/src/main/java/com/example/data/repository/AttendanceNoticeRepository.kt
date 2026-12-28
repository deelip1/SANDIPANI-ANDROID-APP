package com.example.data.repository

import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.model.AttendanceNoticeStatus
import com.example.data.model.AttendancePolicyConfig
import com.example.data.model.NoticeLanguage
import com.example.data.model.StudentAttendanceAnalysisRow
import com.example.data.model.StudentAttendanceNotice
import com.example.util.LowAttendanceAnalyticsEngine
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Firestore repository for `/attendance_notices/{noticeId}` and Super Admin attendance policy settings.
 */
class AttendanceNoticeRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    companion object {
        const val COLLECTION_ATTENDANCE_NOTICES = "attendance_notices"
        const val COLLECTION_SCHOOL_SETTINGS = "school_settings"
    }

    fun observeNotices(ownerId: String): Flow<List<StudentAttendanceNotice>> {
        if (ownerId.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "attendance_notices:$ownerId",
            collectionGroup = COLLECTION_ATTENDANCE_NOTICES,
            queryProvider = {
                db.collection(COLLECTION_ATTENDANCE_NOTICES)
                    .whereEqualTo("ownerId", ownerId)
                    .orderBy("noticeDateIso", Query.Direction.DESCENDING)
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .limit(60)
            },
            mapper = { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            StudentAttendanceNotice::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.getOrNull()
                }.sortedWith(
                    compareByDescending<StudentAttendanceNotice> { it.noticeDateIso }
                        .thenByDescending { it.updatedAt?.seconds ?: 0L }
                )
            }
        )
    }

    suspend fun loadAttendanceNoticesPage(
        ownerId: String,
        cursor: DocumentSnapshot? = null,
        pageSize: Int = 50
    ): FirestoreCachedQueryStore.FirestorePageResult<StudentAttendanceNotice> {
        if (ownerId.isBlank()) return FirestoreCachedQueryStore.FirestorePageResult(emptyList())
        return FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "attendance_notices:$ownerId",
            collectionGroup = COLLECTION_ATTENDANCE_NOTICES,
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                db.collection(COLLECTION_ATTENDANCE_NOTICES)
                    .whereEqualTo("ownerId", ownerId)
                    .orderBy("noticeDateIso", Query.Direction.DESCENDING)
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            StudentAttendanceNotice::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.getOrNull()
                }
            }
        )
    }

    suspend fun createNotice(
        ownerId: String,
        row: StudentAttendanceAnalysisRow,
        academicSession: String,
        policy: AttendancePolicyConfig,
        existingNotices: List<StudentAttendanceNotice>,
        language: NoticeLanguage = NoticeLanguage.BILINGUAL,
        customTitleHi: String? = null,
        customTitleEn: String? = null,
        customBodyHi: String? = null,
        customBodyEn: String? = null,
        periodStartIso: String = "",
        periodEndIso: String = "",
        initialStatus: AttendanceNoticeStatus = AttendanceNoticeStatus.GENERATED,
        forceAuthorized: Boolean = false
    ): Result<StudentAttendanceNotice> {
        return try {
            val uid = auth.currentUser?.uid
                ?: return Result.failure(IllegalStateException("कृपया पहले साइन-इन करें।"))
            val actorName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.email?.substringBefore("@")
                ?: "Principal"
            val todayIso = LowAttendanceAnalyticsEngine.currentDateIso()

            val (allowed, guardReason) = LowAttendanceAnalyticsEngine.canGenerateNewNotice(
                studentId = row.student.id,
                existingNotices = existingNotices,
                todayIso = todayIso,
                cooldownDays = policy.noticeFollowUpCooldownDays,
                forceAuthorized = forceAuthorized
            )
            if (!allowed) {
                return Result.failure(IllegalStateException(guardReason ?: "डुप्लिकेट सूचना रोक दी गई।"))
            }

            val sequence = existingNotices.count { it.noticeDateIso == todayIso } + 1
            val noticeNo = LowAttendanceAnalyticsEngine.generateNoticeNumber(todayIso, sequence)
            val safeStudentId = row.student.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)
            val docId = "${ownerId}_${safeStudentId}_${todayIso.replace("-", "")}_$sequence".take(120)

            val titleHi = customTitleHi?.trim()?.take(200)?.ifBlank { null }
                ?: LowAttendanceAnalyticsEngine.DEFAULT_HINDI_HEADING
            val titleEn = customTitleEn?.trim()?.take(200)?.ifBlank { null }
                ?: LowAttendanceAnalyticsEngine.DEFAULT_ENGLISH_HEADING
            val bodyHi = customBodyHi?.trim()?.take(2500)?.ifBlank { null }
                ?: LowAttendanceAnalyticsEngine.buildDefaultHindiBody(
                    student = row.student,
                    workingDays = row.workingDays,
                    presentDays = row.presentDays,
                    absentDays = row.absentDays,
                    attendancePercentage = row.attendancePercentage,
                    requiredThreshold = policy.lowThresholdPercent
                )
            val bodyEn = customBodyEn?.trim()?.take(2500)?.ifBlank { null }
                ?: LowAttendanceAnalyticsEngine.buildDefaultEnglishBody(
                    student = row.student,
                    workingDays = row.workingDays,
                    presentDays = row.presentDays,
                    absentDays = row.absentDays,
                    attendancePercentage = row.attendancePercentage,
                    requiredThreshold = policy.lowThresholdPercent
                )

            val guardianName = row.student.fatherName.ifBlank { row.student.motherName }.trim().take(140)
            val guardianMobile = row.student.mobileNumber.ifBlank { row.student.alternateMobile }.trim().take(24)
            val followUpIso = LowAttendanceAnalyticsEngine.addDaysToIso(
                todayIso,
                policy.noticeFollowUpCooldownDays.coerceAtLeast(7)
            )

            val payload = hashMapOf<String, Any>(
                "ownerId" to ownerId,
                "noticeNumber" to noticeNo,
                "studentId" to row.student.id,
                "scholarNo" to row.student.scholarNo.take(40),
                "rollNo" to row.student.rollNo.take(24),
                "studentName" to row.student.name.trim().ifBlank { "Student" }.take(140),
                "guardianName" to guardianName,
                "guardianMobile" to guardianMobile,
                "className" to row.student.className.trim().take(24),
                "section" to row.student.section.trim().take(12),
                "academicSession" to academicSession.ifBlank { "2026-27" }.take(30),
                "noticeDateIso" to todayIso,
                "periodStartIso" to periodStartIso.take(16),
                "periodEndIso" to periodEndIso.take(16),
                "workingDays" to row.workingDays.coerceIn(0, 400),
                "presentDays" to row.presentDays.coerceIn(0, 400),
                "absentDays" to row.absentDays.coerceIn(0, 400),
                "leaveDays" to row.approvedLeaveDays.coerceIn(0, 400),
                "attendancePercentage" to row.attendancePercentage.coerceIn(0.0, 100.0),
                "requiredThresholdPercent" to policy.lowThresholdPercent.coerceIn(1.0, 100.0),
                "language" to language.name,
                "noticeTitleHi" to titleHi,
                "noticeTitleEn" to titleEn,
                "noticeBodyHi" to bodyHi,
                "noticeBodyEn" to bodyEn,
                "status" to initialStatus.name,
                "generatedByUid" to uid,
                "generatedByName" to actorName.take(120),
                "approvedByUid" to if (initialStatus == AttendanceNoticeStatus.APPROVED) uid else "",
                "approvedByName" to if (initialStatus == AttendanceNoticeStatus.APPROVED) actorName.take(120) else "",
                "issuedByUid" to "",
                "issuedByName" to "",
                "communicationMethod" to "",
                "parentAcknowledgement" to "",
                "followUpDateIso" to followUpIso,
                "remarks" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection(COLLECTION_ATTENDANCE_NOTICES).document(docId).set(payload)
            )
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_ATTENDANCE_NOTICES)

            Result.success(
                StudentAttendanceNotice(
                    id = docId,
                    ownerId = ownerId,
                    noticeNumber = noticeNo,
                    studentId = row.student.id,
                    scholarNo = row.student.scholarNo,
                    rollNo = row.student.rollNo,
                    studentName = row.student.name,
                    guardianName = guardianName,
                    guardianMobile = guardianMobile,
                    className = row.student.className,
                    section = row.student.section,
                    academicSession = academicSession,
                    noticeDateIso = todayIso,
                    periodStartIso = periodStartIso,
                    periodEndIso = periodEndIso,
                    workingDays = row.workingDays,
                    presentDays = row.presentDays,
                    absentDays = row.absentDays,
                    leaveDays = row.approvedLeaveDays,
                    attendancePercentage = row.attendancePercentage,
                    requiredThresholdPercent = policy.lowThresholdPercent,
                    language = language.name,
                    noticeTitleHi = titleHi,
                    noticeTitleEn = titleEn,
                    noticeBodyHi = bodyHi,
                    noticeBodyEn = bodyEn,
                    status = initialStatus.name,
                    generatedByUid = uid,
                    generatedByName = actorName,
                    followUpDateIso = followUpIso
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun bulkGenerateNotices(
        ownerId: String,
        eligibleRows: List<StudentAttendanceAnalysisRow>,
        academicSession: String,
        policy: AttendancePolicyConfig,
        existingNotices: List<StudentAttendanceNotice>,
        language: NoticeLanguage = NoticeLanguage.BILINGUAL,
        periodStartIso: String = "",
        periodEndIso: String = ""
    ): Result<Pair<List<StudentAttendanceNotice>, Int>> {
        return try {
            val uid = auth.currentUser?.uid
                ?: return Result.failure(IllegalStateException("कृपया पहले साइन-इन करें।"))
            val actorName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.email?.substringBefore("@")
                ?: "Principal"
            val todayIso = LowAttendanceAnalyticsEngine.currentDateIso()
            val created = mutableListOf<StudentAttendanceNotice>()
            var skipped = 0
            val rollingNotices = existingNotices.toMutableList()
            val ops = mutableListOf<FirestoreCacheConfigurator.BatchWriteOp>()
            val followUpIso = LowAttendanceAnalyticsEngine.addDaysToIso(
                todayIso,
                policy.noticeFollowUpCooldownDays.coerceAtLeast(7)
            )
            var nextSequence = existingNotices.count { it.noticeDateIso == todayIso } + 1

            for (row in eligibleRows) {
                if (row.isTransferredOrWithdrawn || !row.isBelowLowThreshold) {
                    skipped++
                    continue
                }
                val (allowed, _) = LowAttendanceAnalyticsEngine.canGenerateNewNotice(
                    studentId = row.student.id,
                    existingNotices = rollingNotices,
                    todayIso = todayIso,
                    cooldownDays = policy.noticeFollowUpCooldownDays,
                    forceAuthorized = false
                )
                if (!allowed) {
                    skipped++
                    continue
                }
                val sequence = nextSequence++
                val noticeNo = LowAttendanceAnalyticsEngine.generateNoticeNumber(todayIso, sequence)
                val safeStudentId = row.student.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)
                val docId = "${ownerId}_${safeStudentId}_${todayIso.replace("-", "")}_$sequence".take(120)
                val titleHi = LowAttendanceAnalyticsEngine.DEFAULT_HINDI_HEADING
                val titleEn = LowAttendanceAnalyticsEngine.DEFAULT_ENGLISH_HEADING
                val bodyHi = LowAttendanceAnalyticsEngine.buildDefaultHindiBody(
                    student = row.student,
                    workingDays = row.workingDays,
                    presentDays = row.presentDays,
                    absentDays = row.absentDays,
                    attendancePercentage = row.attendancePercentage,
                    requiredThreshold = policy.lowThresholdPercent
                )
                val bodyEn = LowAttendanceAnalyticsEngine.buildDefaultEnglishBody(
                    student = row.student,
                    workingDays = row.workingDays,
                    presentDays = row.presentDays,
                    absentDays = row.absentDays,
                    attendancePercentage = row.attendancePercentage,
                    requiredThreshold = policy.lowThresholdPercent
                )
                val guardianName = row.student.fatherName.ifBlank { row.student.motherName }.trim().take(140)
                val guardianMobile = row.student.mobileNumber.ifBlank { row.student.alternateMobile }.trim().take(24)

                val payload = hashMapOf<String, Any>(
                    "ownerId" to ownerId,
                    "noticeNumber" to noticeNo,
                    "studentId" to row.student.id,
                    "scholarNo" to row.student.scholarNo.take(40),
                    "rollNo" to row.student.rollNo.take(24),
                    "studentName" to row.student.name.trim().ifBlank { "Student" }.take(140),
                    "guardianName" to guardianName,
                    "guardianMobile" to guardianMobile,
                    "className" to row.student.className.trim().take(24),
                    "section" to row.student.section.trim().take(12),
                    "academicSession" to academicSession.ifBlank { "2026-27" }.take(30),
                    "noticeDateIso" to todayIso,
                    "periodStartIso" to periodStartIso.take(16),
                    "periodEndIso" to periodEndIso.take(16),
                    "workingDays" to row.workingDays.coerceIn(0, 400),
                    "presentDays" to row.presentDays.coerceIn(0, 400),
                    "absentDays" to row.absentDays.coerceIn(0, 400),
                    "leaveDays" to row.approvedLeaveDays.coerceIn(0, 400),
                    "attendancePercentage" to row.attendancePercentage.coerceIn(0.0, 100.0),
                    "requiredThresholdPercent" to policy.lowThresholdPercent.coerceIn(1.0, 100.0),
                    "language" to language.name,
                    "noticeTitleHi" to titleHi,
                    "noticeTitleEn" to titleEn,
                    "noticeBodyHi" to bodyHi,
                    "noticeBodyEn" to bodyEn,
                    "status" to AttendanceNoticeStatus.GENERATED.name,
                    "generatedByUid" to uid,
                    "generatedByName" to actorName.take(120),
                    "approvedByUid" to "",
                    "approvedByName" to "",
                    "issuedByUid" to "",
                    "issuedByName" to "",
                    "communicationMethod" to "",
                    "parentAcknowledgement" to "",
                    "followUpDateIso" to followUpIso,
                    "remarks" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ops.add(
                    FirestoreCacheConfigurator.BatchWriteOp.Set(
                        ref = db.collection(COLLECTION_ATTENDANCE_NOTICES).document(docId),
                        data = payload
                    )
                )
                val noticeObj = StudentAttendanceNotice(
                    id = docId,
                    ownerId = ownerId,
                    noticeNumber = noticeNo,
                    studentId = row.student.id,
                    scholarNo = row.student.scholarNo,
                    rollNo = row.student.rollNo,
                    studentName = row.student.name,
                    guardianName = guardianName,
                    guardianMobile = guardianMobile,
                    className = row.student.className,
                    section = row.student.section,
                    academicSession = academicSession,
                    noticeDateIso = todayIso,
                    periodStartIso = periodStartIso,
                    periodEndIso = periodEndIso,
                    workingDays = row.workingDays,
                    presentDays = row.presentDays,
                    absentDays = row.absentDays,
                    leaveDays = row.approvedLeaveDays,
                    attendancePercentage = row.attendancePercentage,
                    requiredThresholdPercent = policy.lowThresholdPercent,
                    language = language.name,
                    noticeTitleHi = titleHi,
                    noticeTitleEn = titleEn,
                    noticeBodyHi = bodyHi,
                    noticeBodyEn = bodyEn,
                    status = AttendanceNoticeStatus.GENERATED.name,
                    generatedByUid = uid,
                    generatedByName = actorName,
                    followUpDateIso = followUpIso
                )
                created.add(noticeObj)
                rollingNotices.add(noticeObj)
            }
            if (ops.isNotEmpty()) {
                FirestoreCacheConfigurator.commitBatchedWrites(db, ops)
                FirestoreCachedQueryStore.invalidateCollection(COLLECTION_ATTENDANCE_NOTICES)
            }
            Result.success(created to skipped)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateNotice(
        notice: StudentAttendanceNotice,
        newStatus: AttendanceNoticeStatus = notice.statusEnum,
        newTitleHi: String = notice.noticeTitleHi,
        newTitleEn: String = notice.noticeTitleEn,
        newBodyHi: String = notice.noticeBodyHi,
        newBodyEn: String = notice.noticeBodyEn,
        newLanguage: NoticeLanguage = notice.languageEnum,
        communicationMethod: String = notice.communicationMethod,
        parentAcknowledgement: String = notice.parentAcknowledgement,
        followUpDateIso: String = notice.followUpDateIso,
        remarks: String = notice.remarks
    ): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid
                ?: return Result.failure(IllegalStateException("कृपया पहले साइन-इन करें।"))
            val actorName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.email?.substringBefore("@")
                ?: "Principal"

            val patch = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "language" to newLanguage.name,
                "noticeTitleHi" to newTitleHi.trim().take(200),
                "noticeTitleEn" to newTitleEn.trim().take(200),
                "noticeBodyHi" to newBodyHi.trim().take(2500),
                "noticeBodyEn" to newBodyEn.trim().take(2500),
                "communicationMethod" to communicationMethod.trim().take(60),
                "parentAcknowledgement" to parentAcknowledgement.trim().take(400),
                "followUpDateIso" to followUpDateIso.trim().take(16),
                "remarks" to remarks.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus == AttendanceNoticeStatus.APPROVED && notice.approvedByUid.isBlank()) {
                patch["approvedByUid"] = uid
                patch["approvedByName"] = actorName.take(120)
            }
            if (newStatus in setOf(AttendanceNoticeStatus.ISSUED, AttendanceNoticeStatus.SHARED_WITH_PARENT) &&
                notice.issuedByUid.isBlank()
            ) {
                patch["issuedByUid"] = uid
                patch["issuedByName"] = actorName.take(120)
            }

            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection(COLLECTION_ATTENDANCE_NOTICES)
                    .document(notice.id)
                    .update(patch)
            )
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_ATTENDANCE_NOTICES)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteNotice(noticeId: String): Result<Unit> {
        return try {
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection(COLLECTION_ATTENDANCE_NOTICES).document(noticeId).delete()
            )
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_ATTENDANCE_NOTICES)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateAttendancePolicySettings(
        ownerId: String,
        policy: AttendancePolicyConfig,
        updateThresholds: Boolean
    ): Result<Unit> {
        return try {
            val patch = mutableMapOf<String, Any>(
                "excludeApprovedLeaveFromDenominator" to policy.excludeApprovedLeaveFromDenominator,
                "holidayDatesIso" to policy.holidayDatesIso.toList().sorted().take(366),
                "noticeFollowUpCooldownDays" to policy.noticeFollowUpCooldownDays.coerceIn(0, 90),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (updateThresholds) {
                patch["lowAttendanceThresholdPercent"] = policy.lowThresholdPercent.coerceIn(1.0, 99.0)
                patch["watchAttendanceThresholdPercent"] = policy.watchThresholdPercent.coerceIn(1.0, 99.0)
                patch["goodAttendanceThresholdPercent"] = policy.goodThresholdPercent.coerceIn(1.0, 100.0)
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection(COLLECTION_SCHOOL_SETTINGS)
                    .document(ownerId)
                    .update(patch)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
