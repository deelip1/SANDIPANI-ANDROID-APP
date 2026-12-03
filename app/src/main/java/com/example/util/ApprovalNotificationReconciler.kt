package com.example.util

import com.example.data.model.AccountStatus
import com.example.data.model.AppNotification
import com.example.data.model.AppNotificationType
import com.example.data.model.TeacherRegistration
import java.util.Locale

/**
 * Snapshot state for live `teacher_registrations` observation so notification reconciliation
 * distinguishes between an uninitialized cold cache and a live server-confirmed snapshot.
 */
data class RegistrationsSnapshotState(
    val registrations: List<TeacherRegistration> = emptyList(),
    val hasSnapshot: Boolean = false,
    val isServerConfirmed: Boolean = false
)

/**
 * Result of reconciling persistent `app_notifications` against live `teacher_registrations`.
 *
 * - [activeNotifications]: Clean notifications safe to show in UI and count in unread badges.
 * - [orphanedNotificationIds]: Firestore document IDs of `NEW_TEACHER_REGISTRATION` notifications
 *   whose applicant registration no longer exists in `teacher_registrations` (deleted user) and
 *   should be permanently removed from Firestore once server-confirmed.
 * - [staleStatusUpdates]: Pairs of `(notificationId, liveAccountStatus)` whose stored
 *   `registrationStatus` drifted behind the live `TeacherRegistration` document.
 */
data class ReconciledNotificationsResult(
    val activeNotifications: List<AppNotification>,
    val orphanedNotificationIds: List<String>,
    val staleStatusUpdates: List<Pair<String, AccountStatus>>
)

object ApprovalNotificationReconciler {

    /**
     * Reconciles a combined list of [notifications] against the live [snapshotState] of
     * `teacher_registrations`.
     *
     * Guarantees:
     * 1. Any `NEW_TEACHER_REGISTRATION` notification whose applicant no longer exists in
     *    `teacher_registrations` (e.g., deleted teacher) is stripped from [activeNotifications]
     *    and queued for permanent Firestore deletion once server-confirmed.
     * 2. Any `NEW_TEACHER_REGISTRATION` notification whose applicant still exists always reflects
     *    the live `TeacherRegistration.statusEnum` (never stuck on `PENDING_APPROVAL`).
     * 3. Non-registration notifications (bus attendance alerts, approvals, rejections, etc.) are
     *    preserved untouched.
     */
    fun reconcile(
        notifications: List<AppNotification>,
        snapshotState: RegistrationsSnapshotState
    ): ReconciledNotificationsResult {
        if (notifications.isEmpty()) {
            return ReconciledNotificationsResult(
                activeNotifications = emptyList(),
                orphanedNotificationIds = emptyList(),
                staleStatusUpdates = emptyList()
            )
        }

        val canFilterOrphans = snapshotState.isServerConfirmed ||
            (snapshotState.hasSnapshot && snapshotState.registrations.isNotEmpty())
        val canPurgeOrphansFromDb = snapshotState.isServerConfirmed

        val regByUid = HashMap<String, TeacherRegistration>(snapshotState.registrations.size * 2)
        val regByEmail = HashMap<String, TeacherRegistration>(snapshotState.registrations.size)
        for (reg in snapshotState.registrations) {
            val uidKey = reg.resolvedUid.trim()
            if (uidKey.isNotBlank()) regByUid[uidKey] = reg
            val idKey = reg.id.trim()
            if (idKey.isNotBlank()) regByUid[idKey] = reg
            val emailKey = reg.email.trim().lowercase(Locale.ROOT)
            if (emailKey.isNotBlank() && emailKey !in regByEmail) {
                regByEmail[emailKey] = reg
            }
        }

        val active = ArrayList<AppNotification>(notifications.size)
        val orphanIds = mutableListOf<String>()
        val staleUpdates = mutableListOf<Pair<String, AccountStatus>>()

        for (notif in notifications) {
            if (notif.typeEnum != AppNotificationType.NEW_TEACHER_REGISTRATION) {
                active.add(notif)
                continue
            }

            val applicantUid = notif.applicantUid.trim()
            val applicantEmail = notif.applicantEmail.trim().lowercase(Locale.ROOT)
            val matchedReg = regByUid[applicantUid]
                ?: applicantEmail.takeIf { it.isNotBlank() }?.let { regByEmail[it] }

            if (matchedReg == null) {
                if (canFilterOrphans) {
                    if (canPurgeOrphansFromDb && notif.id.isNotBlank()) {
                        orphanIds.add(notif.id)
                    }
                    // Exclude orphaned registration notification from UI & unread count
                    continue
                } else {
                    // Snapshot not yet confirmed — retain temporarily to prevent premature flicker
                    active.add(notif)
                }
            } else {
                val liveStatus = matchedReg.statusEnum
                if (!notif.registrationStatus.equals(liveStatus.name, ignoreCase = true)) {
                    active.add(notif.copy(registrationStatus = liveStatus.name))
                    if (notif.id.isNotBlank()) {
                        staleUpdates.add(notif.id to liveStatus)
                    }
                } else {
                    active.add(notif)
                }
            }
        }

        return ReconciledNotificationsResult(
            activeNotifications = active,
            orphanedNotificationIds = orphanIds.distinct(),
            staleStatusUpdates = staleUpdates
        )
    }

    /**
     * Checks whether a persisted `app_notifications` document belongs to a deleted user
     * (by any of their UIDs or case-insensitive email) so cleanup removes every trace.
     */
    fun matchesApplicant(
        applicantUid: String?,
        targetUid: String?,
        applicantEmail: String?,
        matchUids: Set<String>,
        matchEmailLower: String
    ): Boolean {
        val cleanAppUid = applicantUid?.trim().orEmpty()
        val cleanTargetUid = targetUid?.trim().orEmpty()
        val cleanAppEmail = applicantEmail?.trim()?.lowercase(Locale.ROOT).orEmpty()

        if (cleanAppUid.isNotBlank() && cleanAppUid in matchUids) return true
        if (cleanTargetUid.isNotBlank() && cleanTargetUid in matchUids) return true
        if (matchEmailLower.isNotBlank() && cleanAppEmail == matchEmailLower) return true
        return false
    }
}
