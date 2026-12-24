package com.example.data.repository

import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.model.AuditLogAction
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Shared Soft-Archive, Restore, and Immutable Audit-Logging helper for all Examination modules.
 * Ensures audit log documents strictly adhere to `isValidAuditLog` in `firestore.rules`.
 */
object ExamArchiveAuditHelper {

    fun buildSoftArchivePayload(
        actorUid: String,
        actorName: String,
        reason: String
    ): HashMap<String, Any> = hashMapOf(
        "isDeleted" to true,
        "deletedAt" to System.currentTimeMillis(),
        "deletedByUid" to actorUid.trim().take(128),
        "deletedByName" to actorName.trim().ifBlank { "Admin" }.take(120),
        "deleteReason" to reason.trim().take(300),
        "updatedByUid" to actorUid.trim().take(128),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun buildRestorePayload(
        actorUid: String
    ): HashMap<String, Any> = hashMapOf(
        "isDeleted" to false,
        "restoredAt" to System.currentTimeMillis(),
        "restoredByUid" to actorUid.trim().take(128),
        "updatedByUid" to actorUid.trim().take(128),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    suspend fun logExamLifecycleAudit(
        db: FirebaseFirestore,
        ownerId: String,
        action: AuditLogAction,
        actorUid: String,
        actorName: String,
        actorRole: String,
        targetId: String,
        targetTitle: String,
        details: String
    ) {
        val cleanOwner = ownerId.trim()
        val cleanActorUid = actorUid.trim()
        if (cleanOwner.isBlank() || cleanActorUid.isBlank()) return

        val normalizedRole = actorRole.trim().uppercase()
            .replace('-', '_')
            .replace(' ', '_')
            .takeIf {
                it in setOf(
                    "SUPER_ADMIN", "ADMIN", "PRINCIPAL", "VICE_PRINCIPAL",
                    "TEACHER", "CLASS_TEACHER", "WING_INCHARGE", "COUNSELOR",
                    "COMPUTER_OPERATOR", "REPORT_VIEWER", "STAFF"
                )
            } ?: "TEACHER"

        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "action" to action.name,
            "actorUid" to cleanActorUid,
            "actorName" to actorName.trim().ifBlank { "Staff" }.take(120),
            "actorRole" to normalizedRole,
            "targetUid" to targetId.trim().take(128),
            "targetName" to targetTitle.trim().ifBlank { "Exam" }.take(120),
            "targetEmail" to "",
            "details" to details.trim().take(600),
            "timestampMillis" to System.currentTimeMillis(),
            "createdAt" to FieldValue.serverTimestamp()
        )
        runCatching {
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection(TeacherApprovalRepository.COLLECTION_AUDIT_LOGS).document().set(payload)
            )
            FirestoreCachedQueryStore.invalidateCollection(TeacherApprovalRepository.COLLECTION_AUDIT_LOGS)
        }
    }
}
