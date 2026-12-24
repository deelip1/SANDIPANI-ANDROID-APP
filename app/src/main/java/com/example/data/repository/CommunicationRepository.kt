package com.example.data.repository

import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.ClassWhatsAppGroupLink
import com.example.data.model.SchoolAnnouncement
import com.example.util.CommunicationBroadcastHelper
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Firestore repository for:
 * 1) Official Class WhatsApp Group invite links (`class_whatsapp_groups`)
 * 2) Principal Urgent School Announcements & Emergency Alerts (`school_announcements`)
 */
class CommunicationRepository(
    private val db: FirebaseFirestore
) {
    private val whatsAppGroupsCol get() = db.collection("class_whatsapp_groups")
    private val announcementsCol get() = db.collection("school_announcements")

    // =========================================================================
    // 1. OFFICIAL CLASS WHATSAPP GROUP INVITE LINKS
    // =========================================================================

    fun observeClassWhatsAppGroups(
        workspaceOwnerId: String,
        currentUserUid: String
    ): Flow<List<ClassWhatsAppGroupLink>> {
        val cleanOwner = workspaceOwnerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "whatsapp_groups_$cleanOwner",
            collectionGroup = "class_whatsapp_groups",
            queryProvider = { whatsAppGroupsCol.whereEqualTo("ownerId", cleanOwner) },
            mapper = { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(ClassWhatsAppGroupLink::class.java)?.copy(id = doc.id)
                }
            }
        )
    }

    suspend fun upsertClassWhatsAppGroup(
        ownerId: String,
        authorizedUids: List<String>,
        className: String,
        section: String,
        groupName: String,
        inviteUrl: String,
        description: String,
        classTeacherUserId: String,
        classTeacherName: String,
        active: Boolean,
        updatedByUid: String,
        updatedByName: String,
        updatedByRole: String,
        existingCreatedAt: Timestamp? = null
    ): Result<ClassWhatsAppGroupLink> = runCatching {
        val normalizedUrl = CommunicationBroadcastHelper.normalizeWhatsAppInviteUrl(inviteUrl)
        require(CommunicationBroadcastHelper.isValidWhatsAppInviteUrl(normalizedUrl)) {
            "कृपया मान्य WhatsApp ग्रुप लिंक दर्ज करें (https://chat.whatsapp.com/...)"
        }
        val cleanClass = className.trim()
        val cleanSection = section.trim().ifBlank { "A" }
        val docId = CommunicationBroadcastHelper.buildWhatsAppGroupDocId(ownerId, cleanClass, cleanSection)
        val mergedAuth = (authorizedUids + ownerId).filter { it.isNotBlank() }.distinct()
        val now = Timestamp.now()
        val createdTs = existingCreatedAt ?: now
        val cleanGroupName = groupName.trim().ifBlank { "कक्षा $cleanClass-$cleanSection आधिकारिक WhatsApp ग्रुप" }
        val cleanRole = when (updatedByRole.uppercase()) {
            "SUPER_ADMIN", "ADMIN", "PRINCIPAL", "VICE_PRINCIPAL", "TEACHER" -> updatedByRole.uppercase()
            else -> "TEACHER"
        }

        val payload = hashMapOf<String, Any>(
            "ownerId" to ownerId,
            "authorizedUids" to mergedAuth,
            "className" to cleanClass.take(20),
            "section" to cleanSection.take(10),
            "groupName" to cleanGroupName.take(120),
            "inviteUrl" to normalizedUrl.take(300),
            "description" to description.trim().take(250),
            "classTeacherUserId" to classTeacherUserId.trim().take(64),
            "classTeacherName" to classTeacherName.trim().take(120),
            "active" to active,
            "updatedByUid" to updatedByUid,
            "updatedByName" to updatedByName.trim().take(100),
            "updatedByRole" to cleanRole,
            "createdAt" to createdTs,
            "updatedAt" to now
        )

        try {
            com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(
                whatsAppGroupsCol.document(docId).set(payload, SetOptions.merge())
            )
            FirestoreCachedQueryStore.invalidateCollection("class_whatsapp_groups")
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "class_whatsapp_groups/$docId")
        }

        ClassWhatsAppGroupLink(
            id = docId,
            ownerId = ownerId,
            authorizedUids = mergedAuth,
            className = cleanClass,
            section = cleanSection,
            groupName = cleanGroupName,
            inviteUrl = normalizedUrl,
            description = description.trim(),
            classTeacherUserId = classTeacherUserId.trim(),
            classTeacherName = classTeacherName.trim(),
            active = active,
            updatedByUid = updatedByUid,
            updatedByName = updatedByName.trim(),
            updatedByRole = cleanRole,
            createdAt = createdTs,
            updatedAt = now
        )
    }

    suspend fun deleteClassWhatsAppGroup(docId: String): Result<Unit> = runCatching {
        try {
            com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(
                whatsAppGroupsCol.document(docId).delete()
            )
            FirestoreCachedQueryStore.invalidateCollection("class_whatsapp_groups")
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "class_whatsapp_groups/$docId")
        }
    }

    // =========================================================================
    // 2. SCHOOL-WIDE URGENT ANNOUNCEMENTS & EMERGENCY ALERTS
    // =========================================================================

    fun observeSchoolAnnouncements(
        workspaceOwnerId: String,
        currentUserUid: String
    ): Flow<List<SchoolAnnouncement>> {
        val cleanOwner = workspaceOwnerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "school_announcements_$cleanOwner",
            collectionGroup = "school_announcements",
            queryProvider = {
                announcementsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(30)
            },
            mapper = { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(SchoolAnnouncement::class.java)?.copy(id = doc.id)
                }
            }
        )
    }

    suspend fun broadcastAnnouncement(
        ownerId: String,
        authorizedUids: List<String>,
        title: String,
        message: String,
        priority: String,
        targetAudience: String,
        pinned: Boolean,
        createdByUid: String,
        createdByName: String,
        createdByRole: String,
        expiresAtMillis: Long = 0L
    ): Result<SchoolAnnouncement> = runCatching {
        val cleanTitle = title.trim()
        val cleanMsg = message.trim()
        require(cleanTitle.isNotBlank()) { "कृपया सूचना का शीर्षक दर्ज करें।" }
        require(cleanMsg.isNotBlank()) { "कृपया प्रसारण संदेश दर्ज करें।" }

        val nowMillis = System.currentTimeMillis()
        val now = Timestamp.now()
        val docId = "alert_${nowMillis}_${(1000..9999).random()}"
        val mergedAuth = (authorizedUids + ownerId).filter { it.isNotBlank() }.distinct()
        val cleanPriority = priority.trim().uppercase().takeIf { it in listOf("EMERGENCY", "URGENT", "INFO") } ?: "URGENT"
        val cleanAudience = targetAudience.trim().uppercase().takeIf {
            it in listOf("ALL", "TEACHERS", "STUDENTS_PARENTS", "TRANSPORT")
        } ?: "ALL"
        val cleanRole = when (createdByRole.trim().uppercase()) {
            "SUPER_ADMIN", "ADMIN", "PRINCIPAL", "VICE_PRINCIPAL", "TEACHER" -> createdByRole.trim().uppercase()
            else -> "TEACHER"
        }
        val safeExpiryMillis = expiresAtMillis.coerceAtLeast(0L)

        val payload = hashMapOf<String, Any>(
            "ownerId" to ownerId,
            "authorizedUids" to mergedAuth,
            "title" to cleanTitle.take(140),
            "message" to cleanMsg.take(1200),
            "priority" to cleanPriority,
            "targetAudience" to cleanAudience,
            "pinned" to pinned,
            "active" to true,
            "createdByUid" to createdByUid,
            "createdByName" to createdByName.trim().take(100),
            "createdByRole" to cleanRole,
            "createdAtMillis" to nowMillis,
            "createdAt" to now,
            "updatedAt" to now
        )
        if (safeExpiryMillis > 0L) {
            payload["expiresAtMillis"] = safeExpiryMillis
        }

        try {
            com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(
                announcementsCol.document(docId).set(payload)
            )
            FirestoreCachedQueryStore.invalidateCollection("school_announcements")
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "school_announcements/$docId")
        }

        SchoolAnnouncement(
            id = docId,
            ownerId = ownerId,
            authorizedUids = mergedAuth,
            title = cleanTitle,
            message = cleanMsg,
            priority = cleanPriority,
            targetAudience = cleanAudience,
            pinned = pinned,
            active = true,
            createdByUid = createdByUid,
            createdByName = createdByName.trim(),
            createdByRole = cleanRole,
            createdAtMillis = nowMillis,
            expiresAtMillis = safeExpiryMillis,
            createdAt = now,
            updatedAt = now
        )
    }

    suspend fun updateAnnouncementFlags(
        existing: SchoolAnnouncement,
        active: Boolean = existing.active,
        pinned: Boolean = existing.pinned,
        expiresAtMillis: Long = existing.expiresAtMillis
    ): Result<Unit> = runCatching {
        val now = Timestamp.now()
        val safeExpiryMillis = expiresAtMillis.coerceAtLeast(0L)
        val payload = hashMapOf<String, Any>(
            "ownerId" to existing.ownerId,
            "authorizedUids" to existing.authorizedUids,
            "title" to existing.title,
            "message" to existing.message,
            "priority" to existing.priority,
            "targetAudience" to existing.targetAudience,
            "pinned" to pinned,
            "active" to active,
            "createdByUid" to existing.createdByUid,
            "createdByName" to existing.createdByName,
            "createdByRole" to existing.createdByRole,
            "createdAtMillis" to existing.createdAtMillis.coerceAtLeast(1L),
            "createdAt" to (existing.createdAt ?: now),
            "updatedAt" to now
        )
        if (safeExpiryMillis > 0L) {
            payload["expiresAtMillis"] = safeExpiryMillis
        }
        try {
            com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(
                announcementsCol.document(existing.id).set(payload)
            )
            FirestoreCachedQueryStore.invalidateCollection("school_announcements")
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "school_announcements/${existing.id}")
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> = runCatching {
        try {
            com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(
                announcementsCol.document(announcementId).delete()
            )
            FirestoreCachedQueryStore.invalidateCollection("school_announcements")
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "school_announcements/$announcementId")
        }
    }
}
