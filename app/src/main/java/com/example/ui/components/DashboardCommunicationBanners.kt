package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AnnouncementPriority
import com.example.data.model.ClassWhatsAppGroupLink
import com.example.data.model.SchoolAnnouncement
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.AmberLeaveContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.util.CommunicationBroadcastHelper

/**
 * Prominent real-time school broadcast alert banner displayed on every user dashboard
 * whenever the Principal publishes an Emergency, Urgent, or Pinned school announcement.
 */
@Composable
fun UrgentSchoolAlertsBanner(
    announcements: List<SchoolAnnouncement>,
    dismissedIds: Set<String>,
    isPrincipalOrAdmin: Boolean,
    onOpenAllAnnouncements: () -> Unit,
    onDismissBanner: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleAlerts = announcements.filter { it.active && it.id !in dismissedIds }
    val topAlert = visibleAlerts.firstOrNull()

    AnimatedVisibility(visible = topAlert != null, modifier = modifier) {
        if (topAlert != null) {
            val isEmergency = topAlert.priorityEnum == AnnouncementPriority.EMERGENCY
            val isUrgent = topAlert.priorityEnum == AnnouncementPriority.URGENT

            val containerColor = when {
                isEmergency -> CrimsonAbsentContainer
                isUrgent -> AmberLeaveContainer
                else -> MaterialTheme.colorScheme.primaryContainer
            }
            val accentColor = when {
                isEmergency -> CrimsonAbsent
                isUrgent -> AmberLeave
                else -> MaterialTheme.colorScheme.primary
            }
            val contentColor = when {
                isEmergency -> CrimsonAbsent
                isUrgent -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onPrimaryContainer
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("urgent_school_alert_banner"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = containerColor),
                border = BorderStroke(if (isEmergency) 1.5.dp else 1.dp, accentColor.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = accentColor
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isEmergency) Icons.Default.WarningAmber else Icons.Default.NotificationsActive,
                                    contentDescription = topAlert.priorityEnum.hindiLabel,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = topAlert.priorityEnum.hindiLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }

                        if (topAlert.pinned) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = "पिन की गई सूचना",
                                tint = accentColor,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        Text(
                            text = CommunicationBroadcastHelper.formatBroadcastTime(topAlert.createdAtMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        if (!isEmergency) {
                            IconButton(
                                onClick = { onDismissBanner(topAlert.id) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("dismiss_urgent_alert_banner")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "बैनर बंद करें",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = topAlert.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = topAlert.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val authorRole = CommunicationBroadcastHelper.formatAuthorRoleBadge(topAlert.createdByRole)
                        Text(
                            text = "— ${topAlert.createdByName.ifBlank { authorRole }} ($authorRole)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onOpenAllAnnouncements,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("open_all_announcements_from_banner")
                        ) {
                            Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = when {
                                    visibleAlerts.size > 1 -> "सभी (${visibleAlerts.size}) नोटिस"
                                    isPrincipalOrAdmin -> "नोटिस केंद्र"
                                    else -> "सूचना पट्ट"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dedicated live "Notices & Announcements" card displayed on ALL users' home screens
 * (Principal, Admin, Teacher, Student, Parent, Staff, Bus Crew).
 * Shows latest active notices from Principals & Teachers with 1-tap Post Notice for authorized authors.
 */
@Composable
fun SchoolNoticeBoardHomeCard(
    announcements: List<SchoolAnnouncement>,
    canPostNotices: Boolean,
    onOpenAnnouncements: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeNotices = announcements.filter { it.active }
    val previewNotices = activeNotices.take(3)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_notices_announcements_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Campaign,
                        contentDescription = "नोटिस एवं सूचना पट्ट",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "नोटिस एवं सूचना पट्ट (Notices & Announcements)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (activeNotices.isNotEmpty()) {
                            "${activeNotices.size} सक्रिय सूचनाएँ • प्राचार्य एवं शिक्षकों के लाइव अपडेट"
                        } else {
                            "प्राचार्य एवं शिक्षकों द्वारा पोस्ट किए गए विद्यालय अपडेट यहाँ दिखते हैं"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (previewNotices.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (canPostNotices) {
                            "अभी कोई सक्रिय नोटिस नहीं है। नीचे बटन से नया नोटिस पोस्ट करें — यह तुरंत सभी उपयोगकर्ताओं के होम स्क्रीन पर दिखेगा।"
                        } else {
                            "अभी कोई नया नोटिस प्रकाशित नहीं हुआ है। नया अपडेट आते ही यहाँ दिखेगा।"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    previewNotices.forEachIndexed { idx, notice ->
                        val accent = when (notice.priorityEnum) {
                            AnnouncementPriority.EMERGENCY -> CrimsonAbsent
                            AnnouncementPriority.URGENT -> AmberLeave
                            AnnouncementPriority.INFO -> MaterialTheme.colorScheme.primary
                        }
                        val roleBadge = CommunicationBroadcastHelper.formatAuthorRoleBadge(notice.createdByRole)
                        Surface(
                            onClick = onOpenAnnouncements,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = accent
                                    ) {
                                        Text(
                                            text = notice.priorityEnum.hindiLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (notice.pinned) {
                                        Icon(
                                            imageVector = Icons.Default.PushPin,
                                            contentDescription = "पिन किया गया नोटिस",
                                            tint = accent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = CommunicationBroadcastHelper.formatBroadcastTime(notice.createdAtMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = notice.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = notice.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "— ${notice.createdByName.ifBlank { roleBadge }} ($roleBadge)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (idx < previewNotices.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canPostNotices) {
                    Button(
                        onClick = onOpenAnnouncements,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("home_post_notice_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("नोटिस पोस्ट करें", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onOpenAnnouncements,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("home_view_all_notices_button")
                    ) {
                        Text("सभी (${activeNotices.size})")
                    }
                } else {
                    FilledTonalButton(
                        onClick = onOpenAnnouncements,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("home_view_all_notices_button")
                    ) {
                        Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("सभी नोटिस एवं सूचनाएँ देखें (${activeNotices.size})")
                    }
                }
            }
        }
    }
}

/**
 * Dashboard card surfacing Official Class WhatsApp Group invite links stored in Firestore.
 * Students and Parents get 1-tap Join access; Class Teachers & Principal get direct management access.
 */
@Composable
fun OfficialClassWhatsAppDashboardCard(
    groups: List<ClassWhatsAppGroupLink>,
    canManageLinks: Boolean,
    preferredClass: String?,
    preferredSection: String?,
    onJoinGroup: (ClassWhatsAppGroupLink) -> Unit,
    onCopyGroupLink: (ClassWhatsAppGroupLink) -> Unit,
    onOpenWhatsAppGroupsModule: () -> Unit,
    modifier: Modifier = Modifier
) {
    val orderedGroups = CommunicationBroadcastHelper.prioritizeWhatsAppGroupsForUser(
        groups = groups,
        preferredClass = preferredClass,
        preferredSection = preferredSection,
        onlyActiveWithValidLink = !canManageLinks
    )
    val previewGroups = orderedGroups.take(3)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_class_whatsapp_groups_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldPresentContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Forum,
                        contentDescription = "आधिकारिक कक्षा WhatsApp ग्रुप",
                        tint = EmeraldPresent,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "आधिकारिक कक्षा WhatsApp ग्रुप लिंक",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (canManageLinks) {
                            "कक्षा शिक्षक अपने वर्ग का आधिकारिक WhatsApp ग्रुप लिंक Firestore में सहेजें"
                        } else {
                            "विद्यार्थी एवं अभिभावक सीधे अपनी कक्षा के आधिकारिक WhatsApp ग्रुप से जुड़ें"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (previewGroups.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (canManageLinks) {
                            "अभी किसी कक्षा का आधिकारिक WhatsApp ग्रुप लिंक दर्ज नहीं है। नीचे बटन से लिंक जोड़ें।"
                        } else {
                            "कक्षा शिक्षक द्वारा अभी आधिकारिक WhatsApp ग्रुप लिंक जोड़ा नहीं गया है।"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    previewGroups.forEachIndexed { idx, group ->
                        val isPreferred = !preferredClass.isNullOrBlank() &&
                            group.className.equals(preferredClass.trim(), ignoreCase = true) &&
                            (preferredSection.isNullOrBlank() || group.section.equals(preferredSection.trim(), ignoreCase = true))

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isPreferred) EmeraldPresentContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                1.dp,
                                if (isPreferred) EmeraldPresent.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = EmeraldPresent
                                    ) {
                                        Text(
                                            text = group.displayClassLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = group.groupName.ifBlank { "${group.displayClassLabel} ग्रुप" },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (group.classTeacherName.isNotBlank()) {
                                            Text(
                                                text = "कक्षा शिक्षक: ${group.classTeacherName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (isPreferred) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = "आपकी कक्षा",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onJoinGroup(group) },
                                        enabled = group.hasValidInviteLink,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = EmeraldPresent,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 44.dp)
                                            .testTag("dashboard_join_wa_${group.classSectionKey}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("WhatsApp ग्रुप जॉइन करें", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }

                                    OutlinedButton(
                                        onClick = { onCopyGroupLink(group) },
                                        enabled = group.hasValidInviteLink,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.heightIn(min = 44.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = "लिंक कॉपी करें",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (idx < previewGroups.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        }
                    }
                }
            }

            FilledTonalButton(
                onClick = onOpenWhatsAppGroupsModule,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("dashboard_open_whatsapp_groups_module")
            ) {
                Icon(
                    imageVector = if (canManageLinks) Icons.Default.Edit else Icons.Default.Forum,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (canManageLinks) {
                        "कक्षा WhatsApp लिंक जोड़ें / प्रबंधित करें (${orderedGroups.size})"
                    } else {
                        "सभी कक्षा WhatsApp ग्रुप देखें (${orderedGroups.size})"
                    }
                )
            }
        }
    }
}
