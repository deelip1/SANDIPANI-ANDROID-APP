package com.example.data.repository

import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.util.AttendanceAlertContent
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Shared Firestore notification dispatcher that delivers timestamped Arrival, Departure,
 * and Class Attendance notifications to BOTH Admin/Principal (`ADMIN_PRINCIPAL`) and
 * relevant Class Teacher(s) (`USER` via `class_teacher_assignments` lookup + `APPROVED_STAFF`
 * fallback for bus attendance). Strictly satisfies `isValidAppNotification` in `firestore.rules`.
 */
object AttendanceNotificationDispatcher {

    private const val COLLECTION_APP_NOTIFICATIONS = "app_notifications"
    private const val COLLECTION_CLASS_TEACHER_ASSIGNMENTS = "class_teacher_assignments"
    private const val SEVEN_DAYS_MILLIS = 7L * 24L * 60L * 60L * 1000L

    suspend fun dispatchToAdminAndClassTeachers(
        db: FirebaseFirestore,
        ownerId: String,
        actorUid: String,
        actorName: String,
        alert: AttendanceAlertContent,
        statusTag: String,
        idPrefix: String,
        affectedClasses: Set<Pair<String, String>>,
        broadcastToApprovedStaff: Boolean,
        nowMillis: Long
    ) {
        val cleanOwner = ownerId.trim()
        val cleanActorUid = actorUid.trim()
        if (cleanOwner.isBlank() || cleanActorUid.isBlank()) return

        val col = db.collection(COLLECTION_APP_NOTIFICATIONS)
        val safePrefix = sanitizeDocId(idPrefix).take(48)
        val expiresAt = nowMillis + SEVEN_DAYS_MILLIS

        // 1) Resolve affected Class Teachers (USER audience) first so we can deliver cleanly with zero duplicates
        val classTeacherUids = resolveClassTeacherUids(db, cleanOwner, affectedClasses)
        val distinctNonAdminTeachers = classTeacherUids.filter { it != cleanOwner }.distinct()

        if (broadcastToApprovedStaff && distinctNonAdminTeachers.isEmpty()) {
            // Single APPROVED_STAFF record is observed by BOTH Admin (observeAdminNotifications)
            // and all Approved Class Teachers (observeStaffBroadcastNotifications) — zero duplication!
            val staffDocId = sanitizeDocId("${safePrefix}_staff_$nowMillis").take(110)
            runCatching {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    col.document(staffDocId).set(
                        buildPayload(
                            ownerId = cleanOwner,
                            targetAudience = "APPROVED_STAFF",
                            targetUid = "",
                            actorUid = cleanActorUid,
                            actorName = actorName,
                            alert = alert,
                            statusTag = statusTag,
                            nowMillis = nowMillis,
                            expiresAtMillis = expiresAt
                        )
                    )
                )
            }
            return
        }

        // 2) Notify Principal / Admin with exact Date & Time
        val adminDocId = sanitizeDocId("${safePrefix}_admin_$nowMillis").take(110)
        runCatching {
            FirestoreCacheConfigurator.awaitOfflineSafe(
                col.document(adminDocId).set(
                    buildPayload(
                        ownerId = cleanOwner,
                        targetAudience = "ADMIN_PRINCIPAL",
                        targetUid = cleanOwner,
                        actorUid = cleanActorUid,
                        actorName = actorName,
                        alert = alert,
                        statusTag = statusTag,
                        nowMillis = nowMillis,
                        expiresAtMillis = expiresAt
                    )
                )
            )
        }

        // 3) Directly notify each affected Class Teacher (USER audience, excluding Admin to avoid duplicates)
        distinctNonAdminTeachers.forEachIndexed { idx, teacherUid ->
            val ctDocId = sanitizeDocId("${safePrefix}_ct_${idx}_${teacherUid.take(12)}_$nowMillis").take(110)
            runCatching {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    col.document(ctDocId).set(
                        buildPayload(
                            ownerId = cleanOwner,
                            targetAudience = "USER",
                            targetUid = teacherUid,
                            actorUid = cleanActorUid,
                            actorName = actorName,
                            alert = alert,
                            statusTag = statusTag,
                            nowMillis = nowMillis,
                            expiresAtMillis = expiresAt
                        )
                    )
                )
            }
        }
    }

    private suspend fun resolveClassTeacherUids(
        db: FirebaseFirestore,
        ownerId: String,
        affectedClasses: Set<Pair<String, String>>
    ): List<String> {
        if (affectedClasses.isEmpty()) return emptyList()
        val normalizedTargets = affectedClasses
            .map { (cls, sec) -> cls.trim().lowercase() to sec.trim().lowercase() }
            .filter { it.first.isNotBlank() }
            .toSet()
        if (normalizedTargets.isEmpty()) return emptyList()

        return runCatching {
            val snap = FirestoreCacheConfigurator.safeGetQuery(
                db.collection(COLLECTION_CLASS_TEACHER_ASSIGNMENTS)
                    .whereEqualTo("ownerId", ownerId)
            ) ?: return@runCatching emptyList()

            snap.documents.mapNotNull { doc ->
                val active = doc.getBoolean("active") ?: true
                if (!active) return@mapNotNull null
                val cls = doc.getString("className")?.trim()?.lowercase().orEmpty()
                val sec = doc.getString("section")?.trim()?.lowercase().orEmpty()
                val teacherUid = doc.getString("teacherAuthUid")?.trim().orEmpty()
                    .ifBlank { doc.getString("teacherUid")?.trim().orEmpty() }
                if (teacherUid.isBlank()) return@mapNotNull null
                val matches = normalizedTargets.any { (tCls, tSec) ->
                    tCls == cls && (tSec.isBlank() || sec.isBlank() || tSec == sec)
                }
                if (matches) teacherUid else null
            }.distinct().take(15)
        }.getOrDefault(emptyList())
    }

    private fun buildPayload(
        ownerId: String,
        targetAudience: String,
        targetUid: String,
        actorUid: String,
        actorName: String,
        alert: AttendanceAlertContent,
        statusTag: String,
        nowMillis: Long,
        expiresAtMillis: Long
    ): HashMap<String, Any> = hashMapOf(
        "ownerId" to ownerId,
        "targetAudience" to targetAudience,
        "targetUid" to targetUid.take(128),
        "type" to alert.type.name,
        "title" to alert.title.take(160),
        "message" to alert.message.take(1200),
        "applicantUid" to actorUid.take(128),
        "applicantName" to actorName.trim().ifBlank { "Staff" }.take(120),
        "applicantEmail" to "",
        "applicantMobile" to "",
        "applicantDesignation" to alert.roleLabel.take(80),
        "applicantSubject" to alert.subjectLabel.take(80),
        "registrationStatus" to statusTag.take(40),
        "actorUid" to actorUid,
        "actorName" to actorName.trim().ifBlank { "Staff" }.take(120),
        "readByUids" to emptyList<String>(),
        "isRead" to false,
        "isInfinite" to false,
        "expiresAtMillis" to expiresAtMillis,
        "expiryLabel" to "7 दिन (Auto-Expire)",
        "createdAtMillis" to nowMillis,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun sanitizeDocId(raw: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "notif" }
}
