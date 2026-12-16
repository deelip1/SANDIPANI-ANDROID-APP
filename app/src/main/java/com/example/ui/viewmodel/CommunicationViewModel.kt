package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.AnnouncementAudience
import com.example.data.model.AnnouncementPriority
import com.example.data.model.ClassWhatsAppGroupLink
import com.example.data.model.SchoolAnnouncement
import com.example.data.repository.CommunicationRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel managing real-time Official Class WhatsApp Group invite links
 * and Principal Urgent School-Wide Broadcasts / Emergency Alerts.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CommunicationViewModel(
    private val repository: CommunicationRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _workspaceOwnerId = MutableStateFlow("")

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _dismissedBannerIds = MutableStateFlow<Set<String>>(emptySet())
    val dismissedBannerIds: StateFlow<Set<String>> = _dismissedBannerIds.asStateFlow()

    val classWhatsAppGroups: StateFlow<List<ClassWhatsAppGroupLink>> =
        _workspaceOwnerId.flatMapLatest { ownerId ->
            if (ownerId.isBlank()) flowOf(emptyList())
            else repository.observeClassWhatsAppGroups(ownerId, currentUserId)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val schoolAnnouncements: StateFlow<List<SchoolAnnouncement>> =
        _workspaceOwnerId.flatMapLatest { ownerId ->
            if (ownerId.isBlank()) flowOf(emptyList())
            else repository.observeSchoolAnnouncements(ownerId, currentUserId)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun bindWorkspaceOwner(ownerId: String) {
        val clean = ownerId.trim()
        if (clean.isNotBlank() && _workspaceOwnerId.value != clean) {
            _workspaceOwnerId.value = clean
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun dismissBanner(announcementId: String) {
        if (announcementId.isBlank()) return
        _dismissedBannerIds.value = _dismissedBannerIds.value + announcementId
    }

    fun saveClassWhatsAppGroup(
        ownerId: String,
        authorizedUids: List<String>,
        canEditTargetClass: Boolean,
        className: String,
        section: String,
        groupName: String,
        inviteUrl: String,
        description: String,
        classTeacherUserId: String,
        classTeacherName: String,
        active: Boolean,
        updatedByName: String,
        updatedByRole: String,
        existingGroup: ClassWhatsAppGroupLink? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!canEditTargetClass) {
            _statusMessage.value = "केवल आवंटित कक्षा शिक्षक या प्राचार्य इस कक्षा का WhatsApp लिंक सहेज सकते हैं।"
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.upsertClassWhatsAppGroup(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    className = className,
                    section = section,
                    groupName = groupName,
                    inviteUrl = inviteUrl,
                    description = description,
                    classTeacherUserId = classTeacherUserId,
                    classTeacherName = classTeacherName,
                    active = active,
                    updatedByUid = currentUserId,
                    updatedByName = updatedByName,
                    updatedByRole = updatedByRole,
                    existingCreatedAt = existingGroup?.createdAt
                )
                result.onSuccess { saved ->
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${saved.displayClassLabel} का आधिकारिक WhatsApp ग्रुप लिंक Firestore में सहेजा गया।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "WhatsApp ग्रुप लिंक सहेजने में त्रुटि हुई।",
                        isWriteOperation = true
                    ) ?: "WhatsApp ग्रुप लिंक सहेजने में त्रुटि हुई।"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteClassWhatsAppGroup(
        canEditTargetClass: Boolean,
        group: ClassWhatsAppGroupLink,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!canEditTargetClass) {
            _statusMessage.value = "इस कक्षा का WhatsApp लिंक हटाने की अनुमति नहीं है।"
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.deleteClassWhatsAppGroup(group.id)
                result.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${group.displayClassLabel} का WhatsApp ग्रुप लिंक हटाया गया।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "लिंक हटाने में त्रुटि हुई।",
                        isWriteOperation = true
                    ) ?: "लिंक हटाने में त्रुटि हुई।"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun broadcastAnnouncement(
        ownerId: String,
        authorizedUids: List<String>,
        canPostNotice: Boolean,
        title: String,
        message: String,
        priority: AnnouncementPriority,
        audience: AnnouncementAudience,
        pinned: Boolean,
        senderName: String,
        senderRole: String,
        expiresAtMillis: Long = 0L,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!canPostNotice) {
            _statusMessage.value = "केवल प्राचार्य, एडमिन या स्वीकृत शिक्षक ही नोटिस / सूचना पोस्ट कर सकते हैं।"
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.broadcastAnnouncement(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    title = title,
                    message = message,
                    priority = priority.name,
                    targetAudience = audience.name,
                    pinned = pinned,
                    createdByUid = currentUserId,
                    createdByName = senderName,
                    createdByRole = senderRole,
                    expiresAtMillis = expiresAtMillis
                )
                result.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "📢 नोटिस / सूचना सभी उपयोगकर्ताओं के होम स्क्रीन पर लाइव प्रकाशित हो गई!"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "सूचना पोस्ट करने में त्रुटि हुई।",
                        isWriteOperation = true
                    ) ?: "सूचना पोस्ट करने में त्रुटि हुई।"
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateAnnouncementExpiry(
        canManageAnnouncement: Boolean,
        announcement: SchoolAnnouncement,
        expiresAtMillis: Long
    ) {
        if (!canManageAnnouncement) {
            _statusMessage.value = "आप केवल अपनी पोस्ट की गई सूचना या प्राचार्य के रूप में समाप्ति दिनांक बदल सकते हैं।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.updateAnnouncementFlags(
                    existing = announcement,
                    active = true,
                    expiresAtMillis = expiresAtMillis
                )
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "सूचना की स्वतः समाप्ति दिनांक व समय अपडेट हो गई।"
                    )
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "समाप्ति दिनांक अपडेट विफल रहा।",
                        isWriteOperation = true
                    ) ?: "समाप्ति दिनांक अपडेट विफल रहा।"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun toggleAnnouncementActive(
        canManageAnnouncement: Boolean,
        announcement: SchoolAnnouncement,
        active: Boolean
    ) {
        if (!canManageAnnouncement) {
            _statusMessage.value = "आप केवल अपनी पोस्ट की गई सूचना या प्राचार्य के रूप में स्थिति बदल सकते हैं।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.updateAnnouncementFlags(announcement, active = active)
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        if (active) "सूचना पुनः सक्रिय की गई।" else "सूचना को समाप्त (Archive) किया गया।"
                    )
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "अपडेट विफल रहा।",
                        isWriteOperation = true
                    ) ?: "अपडेट विफल रहा।"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun toggleAnnouncementPinned(
        canManageAnnouncement: Boolean,
        announcement: SchoolAnnouncement,
        pinned: Boolean
    ) {
        if (!canManageAnnouncement) {
            _statusMessage.value = "आप केवल अपनी पोस्ट की गई सूचना या प्राचार्य के रूप में पिन कर सकते हैं।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.updateAnnouncementFlags(announcement, pinned = pinned)
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        if (pinned) "सूचना शीर्ष पर पिन की गई।" else "सूचना अनपिन की गई।"
                    )
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "अपडेट विफल रहा।",
                        isWriteOperation = true
                    ) ?: "अपडेट विफल रहा।"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteAnnouncement(
        canManageAnnouncement: Boolean,
        announcement: SchoolAnnouncement
    ) {
        if (!canManageAnnouncement) {
            _statusMessage.value = "आप केवल अपनी पोस्ट की गई सूचना या प्राचार्य के रूप में सूचना हटा सकते हैं।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.deleteAnnouncement(announcement.id)
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "सूचना सफलतापूर्वक हटाई गई।"
                    )
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "सूचना हटाने में त्रुटि हुई।",
                        isWriteOperation = true
                    ) ?: "सूचना हटाने में त्रुटि हुई।"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }
}
