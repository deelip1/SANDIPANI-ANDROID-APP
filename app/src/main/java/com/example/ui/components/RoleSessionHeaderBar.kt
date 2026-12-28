package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.model.StaffRole
import com.example.ui.theme.SandipaniSchoolTheme

/**
 * Compact top session bar that clearly distinguishes between active Admin/Principal
 * and Teacher workspaces, lets a Principal testing Teacher mode return with 1 tap,
 * and provides an accessible Sign-Out action.
 */
@Composable
fun RoleSessionHeaderBar(
    displayName: String,
    email: String,
    authoritativeRole: StaffRole,
    actingAsPrincipal: Boolean,
    isActualPrincipal: Boolean,
    previewTeacherMode: Boolean,
    roleAccessNotice: String?,
    onReturnToAdminMode: () -> Unit,
    onDismissAccessNotice: () -> Unit,
    onRequestSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    activeRole: StaffRole = if (actingAsPrincipal) authoritativeRole else StaffRole.TEACHER,
    onOpenAiChat: (() -> Unit)? = null,
    onOpenLocationTracker: (() -> Unit)? = null,
    onOpenFontSizeDialog: (() -> Unit)? = null,
    currentZoomLabel: String? = null,
    activeAlertsCount: Int = 0,
    hasEmergencyAlert: Boolean = false,
    onOpenAnnouncements: (() -> Unit)? = null,
    onOpenUserManual: (() -> Unit)? = null,
    isVerifiedSuperAdminOwner: Boolean = false,
    previewRoleOverride: StaffRole? = null,
    onOpenLiveRolePreview: (() -> Unit)? = null,
    userPhotoBase64: String = "",
    onOpenProfilePhotoEditor: (() -> Unit)? = null,
    onOpenThemeDialog: (() -> Unit)? = null,
    onRefreshData: (() -> Unit)? = null,
    isRefreshingData: Boolean = false,
    refreshButtonLabel: String? = null
) {
    val isPreviewingRole = isActualPrincipal && (previewRoleOverride != null || !actingAsPrincipal)
    val badgeContainerColor = when {
        isPreviewingRole -> MaterialTheme.colorScheme.tertiaryContainer
        actingAsPrincipal -> MaterialTheme.colorScheme.primaryContainer
        activeRole.isStudentOrParent -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val badgeContentColor = when {
        isPreviewingRole -> MaterialTheme.colorScheme.onTertiaryContainer
        actingAsPrincipal -> MaterialTheme.colorScheme.onPrimaryContainer
        activeRole.isStudentOrParent -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onTertiaryContainer
    }
    val roleLabel = when {
        isPreviewingRole -> "${activeRole.englishLabel} (Preview)"
        isVerifiedSuperAdminOwner && actingAsPrincipal -> "Owner / Super Admin"
        actingAsPrincipal && authoritativeRole == StaffRole.ADMIN -> "एडमिन"
        actingAsPrincipal -> "प्राचार्य (Principal)"
        else -> activeRole.hindiLabel
    }
    val roleSubtitle = when {
        isPreviewingRole -> "लाइव रोल प्रीव्यू सक्रिय"
        isVerifiedSuperAdminOwner && actingAsPrincipal -> com.example.util.OWNER_DISPLAY_NAME
        actingAsPrincipal -> "पूर्ण अधिकार सक्रिय"
        activeRole == StaffRole.TEACHER -> "शिक्षक पोर्टल"
        activeRole == StaffRole.STAFF -> "विद्यालय स्टाफ"
        else -> "विद्यार्थी / अभिभावक"
    }
    val badgeIcon = when {
        actingAsPrincipal -> Icons.Default.AdminPanelSettings
        activeRole == StaffRole.TEACHER -> Icons.Default.School
        activeRole == StaffRole.STAFF -> Icons.Default.Badge
        else -> Icons.Default.Groups
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                UserProfileAvatar(
                    name = displayName.ifBlank { "स्टाफ" },
                    photoBase64 = userPhotoBase64,
                    size = 36.dp,
                    onClick = onOpenProfilePhotoEditor,
                    showEditBadge = onOpenProfilePhotoEditor != null,
                    contentDescription = "प्रोफ़ाइल फ़ोटो बदलें",
                    modifier = Modifier.testTag("topbar_user_avatar")
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = badgeContainerColor,
                    border = BorderStroke(1.dp, badgeContentColor.copy(alpha = 0.22f)),
                    modifier = Modifier.testTag("active_role_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = roleLabel,
                            tint = badgeContentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = roleLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = badgeContentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = if (actingAsPrincipal) {
                                        Icons.Default.VerifiedUser
                                    } else {
                                        Icons.Default.Lock
                                    },
                                    contentDescription = null,
                                    tint = badgeContentColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = roleSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeContentColor.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = displayName.ifBlank { "स्टाफ सदस्य" },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (email.isNotBlank()) {
                        Text(
                            text = email,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isPreviewingRole || (isActualPrincipal && previewTeacherMode)) {
                    Surface(
                        onClick = onReturnToAdminMode,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("switch_to_admin_mode_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = "Admin/Principal मोड पर लौटें",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Exit",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onRequestSignOut,
                    modifier = Modifier.testTag("topbar_sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "साइन आउट (Sign Out)",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Row 2: Responsive scrollable quick-action bar (never clips on compact phones)
            val hasSecondaryActions = onRefreshData != null ||
                onOpenFontSizeDialog != null ||
                onOpenThemeDialog != null ||
                onOpenAnnouncements != null ||
                onOpenUserManual != null ||
                onOpenLocationTracker != null ||
                onOpenAiChat != null ||
                (isActualPrincipal && !isPreviewingRole && onOpenLiveRolePreview != null)

            if (hasSecondaryActions) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onRefreshData != null) {
                        item(key = "manual_refresh") {
                            Surface(
                                onClick = onRefreshData,
                                enabled = !isRefreshingData,
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("topbar_manual_refresh_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (isRefreshingData) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Sync,
                                            contentDescription = "डेटा सिंक एवं रिफ्रेश करें",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isRefreshingData) "सिंक जारी…" else (refreshButtonLabel ?: "सिंक / रिफ्रेश"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (onOpenFontSizeDialog != null) {
                        item(key = "zoom") {
                            Surface(
                                onClick = onOpenFontSizeDialog,
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("topbar_font_size_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FormatSize,
                                        contentDescription = "ज़ूम / फ़ॉन्ट साइज़ बदलें (Zoom 85%–150%)",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "ज़ूम ${currentZoomLabel ?: "100%"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (onOpenAnnouncements != null) {
                        item(key = "announcements") {
                            Surface(
                                onClick = onOpenAnnouncements,
                                shape = RoundedCornerShape(12.dp),
                                color = if (hasEmergencyAlert) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("topbar_announcements_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (activeAlertsCount > 0) {
                                                Badge(
                                                    containerColor = if (hasEmergencyAlert) {
                                                        MaterialTheme.colorScheme.error
                                                    } else {
                                                        MaterialTheme.colorScheme.primary
                                                    }
                                                ) {
                                                    Text(
                                                        text = if (activeAlertsCount > 9) "9+" else activeAlertsCount.toString(),
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.NotificationsActive,
                                            contentDescription = "विद्यालय सूचना एवं आपातकालीन अलर्ट",
                                            tint = if (hasEmergencyAlert) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = "सूचनाएँ",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (onOpenThemeDialog != null) {
                        item(key = "theme") {
                            Surface(
                                onClick = onOpenThemeDialog,
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("topbar_theme_switcher_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Palette,
                                        contentDescription = "ऐप थीम बदलें (Switch App Theme)",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "थीम",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (!isPreviewingRole && !previewTeacherMode && isActualPrincipal && onOpenLiveRolePreview != null) {
                        item(key = "preview") {
                            Surface(
                                onClick = onOpenLiveRolePreview,
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("header_live_role_preview_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Visibility,
                                        contentDescription = "लाइव रोल प्रीव्यू (Live Role Preview)",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "प्रीव्यू",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (onOpenUserManual != null) {
                        item(key = "manual") {
                            Surface(
                                onClick = onOpenUserManual,
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("topbar_user_manual_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = "ऐप उपयोग गाइड (User Manual — हिन्दी & English)",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "गाइड",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (onOpenLocationTracker != null) {
                        item(key = "location") {
                            Surface(
                                onClick = onOpenLocationTracker,
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("topbar_location_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = "मोबाइल GPS लोकेशन ट्रैकर",
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "GPS",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (onOpenAiChat != null) {
                        item(key = "ai") {
                            Surface(
                                onClick = onOpenAiChat,
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("topbar_ai_chat_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "Gemini AI विद्यालय सहायक",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "AI सहायक",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = !roleAccessNotice.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("role_access_denied_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.GppMaybe,
                            contentDescription = "भूमिका प्रतिबंध सूचना",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = roleAccessNotice.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissAccessNotice,
                            modifier = Modifier.testTag("dismiss_role_notice_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "सूचना बंद करें",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        }
    }
}

@Composable
fun SignOutConfirmationDialog(
    displayName: String,
    roleLabel: String,
    onDismiss: () -> Unit,
    onConfirmSignOut: () -> Unit,
    onConfirmSignOutWithCache: ((clearLocalCache: Boolean) -> Unit)? = null
) {
    var clearLocalCache by remember { androidx.compose.runtime.mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Logout,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = "साइन आउट करें?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${displayName.ifBlank { "स्टाफ सदस्य" }} ($roleLabel) के रूप में आपका सत्र बंद हो जाएगा। दोबारा लॉग-इन के लिए Google सत्यापन आवश्यक होगा।",
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { clearLocalCache = !clearLocalCache }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("clear_cache_on_signout_checkbox"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        androidx.compose.material3.Checkbox(
                            checked = clearLocalCache,
                            onCheckedChange = { clearLocalCache = it }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "साझा डिवाइस पर ऑफ़लाइन डेटा साफ करें",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Clear local cache, exports & camera scans (cloud data stays safe)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (onConfirmSignOutWithCache != null) {
                        onConfirmSignOutWithCache(clearLocalCache)
                    } else {
                        onConfirmSignOut()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_sign_out_button")
            ) {
                Text("साइन आउट")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_sign_out_button")
            ) {
                Text("रद्द करें")
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
private fun RoleSessionHeaderBarPrincipalPreview() {
    SandipaniSchoolTheme {
        RoleSessionHeaderBar(
            displayName = "दिलीप जायसवाल",
            email = "jaiswaldilip8@gmail.com",
            authoritativeRole = StaffRole.PRINCIPAL,
            actingAsPrincipal = true,
            isActualPrincipal = true,
            previewTeacherMode = false,
            roleAccessNotice = null,
            onReturnToAdminMode = {},
            onDismissAccessNotice = {},
            onRequestSignOut = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun RoleSessionHeaderBarTeacherDeniedPreview() {
    SandipaniSchoolTheme {
        RoleSessionHeaderBar(
            displayName = "सुनीता शर्मा",
            email = "teacher@school.edu.in",
            authoritativeRole = StaffRole.TEACHER,
            actingAsPrincipal = false,
            isActualPrincipal = false,
            previewTeacherMode = false,
            roleAccessNotice = "प्रवेश प्रतिबंधित: आपका खाता Firestore में 'शिक्षक (Teacher)' भूमिका में पंजीकृत है।",
            onReturnToAdminMode = {},
            onDismissAccessNotice = {},
            onRequestSignOut = {}
        )
    }
}
