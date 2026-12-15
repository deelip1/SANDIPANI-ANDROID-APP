package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EffectivePermissions
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.repository.FirestoreStudentRepository
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold

/**
 * Pure helper returning all roles that [authoritativeRole] is allowed to live-preview
 * (strictly downward in rank — zero privilege escalation).
 */
fun previewableRolesFor(authoritativeRole: StaffRole): List<StaffRole> {
    val ordered = listOf(
        StaffRole.PRINCIPAL,
        StaffRole.VICE_PRINCIPAL,
        StaffRole.ADMIN,
        StaffRole.WING_INCHARGE,
        StaffRole.COUNSELOR,
        StaffRole.CLASS_TEACHER,
        StaffRole.TEACHER,
        StaffRole.COMPUTER_OPERATOR,
        StaffRole.REPORT_VIEWER,
        StaffRole.STAFF,
        StaffRole.BUS_INCHARGE,
        StaffRole.BUS_STAFF,
        StaffRole.DRIVER,
        StaffRole.CONDUCTOR,
        StaffRole.PARENT,
        StaffRole.STUDENT
    )
    return ordered.filter { candidate ->
        candidate != authoritativeRole &&
            FirestoreStudentRepository.resolveEffectiveRole(authoritativeRole, candidate) == candidate
    }
}

/**
 * Persistent top banner shown across both Main Tabs and Sub-Screens whenever
 * Live Role Preview is active, so Super Admin / Principal always knows which role
 * experience they are viewing and can switch roles or exit in 1 tap.
 */
@Composable
fun LiveRolePreviewBanner(
    previewRole: StaffRole,
    actualRole: StaffRole,
    onSwitchPreviewRole: () -> Unit,
    onExitPreview: () -> Unit,
    modifier: Modifier = Modifier,
    applyStatusBarPadding: Boolean = false
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
            .testTag("live_role_preview_banner"),
        color = Color(0xFF1E2B58),
        contentColor = Color.White,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = SaffronGold,
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = "लाइव रोल प्रीव्यू सक्रिय",
                        tint = Color(0xFF1E2B58),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "लाइव प्रीव्यू: ${previewRole.hindiLabel} (${previewRole.englishLabel})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "आपकी वास्तविक भूमिका (${actualRole.englishLabel}) सुरक्षित है",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                onClick = onSwitchPreviewRole,
                shape = RoundedCornerShape(10.dp),
                color = Color.White.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                modifier = Modifier.testTag("live_preview_banner_switch_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "भूमिका बदलें",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "बदलें",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Surface(
                onClick = onExitPreview,
                shape = RoundedCornerShape(10.dp),
                color = SaffronGold,
                modifier = Modifier.testTag("live_preview_banner_exit_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "प्रीव्यू बंद करें",
                        tint = Color(0xFF1E2B58),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "बंद करें",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF1E2B58)
                    )
                }
            }
        }
    }
}

/**
 * Interactive Live Role Preview picker dialog showing ALL previewable roles in the app
 * with live RBAC permission tags computed from the school's active Role & Document Matrix.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveRolePreviewDialog(
    authoritativeRole: StaffRole,
    activePreviewRole: StaffRole?,
    settings: SchoolSettings,
    onSelectPreviewRole: (StaffRole?) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val allPreviewRoles = remember(authoritativeRole) {
        previewableRolesFor(authoritativeRole)
    }
    val filteredRoles = remember(allPreviewRoles, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) allPreviewRoles else allPreviewRoles.filter { role ->
            role.englishLabel.lowercase().contains(q) ||
                role.hindiLabel.lowercase().contains(q) ||
                role.name.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Preview,
                contentDescription = null,
                tint = RoyalIndigo,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "लाइव रोल प्रीव्यू (Live Role Preview)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "किसी भी भूमिका का वास्तविक ऐप अनुभव तुरंत देखें — डेटा या आपकी भूमिका में कोई बदलाव नहीं होगा।",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activePreviewRole != null) {
                    Button(
                        onClick = {
                            onSelectPreviewRole(null)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_preview_exit_to_actual_btn")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "वापस ${authoritativeRole.hindiLabel} पर लौटें (Exit Preview)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("भूमिका खोजें (जैसे Vice Principal, Teacher, Wing)...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "साफ़ करें")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_preview_search_input")
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredRoles, key = { it.name }) { role ->
                        val isSelected = activePreviewRole == role
                        val perms = remember(settings, role) {
                            EffectivePermissions.from(settings = settings, role = role)
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) RoyalIndigo else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectPreviewRole(role)
                                    onDismiss()
                                }
                                .testTag("live_preview_pick_${role.name}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${role.hindiLabel} (${role.englishLabel})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) RoyalIndigo else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = roleExperienceSummary(role),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "सक्रिय प्रीव्यू",
                                            tint = RoyalIndigo,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = SaffronContainer
                                        ) {
                                            Text(
                                                text = "प्रीव्यू देखें",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = SaffronGold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (perms.canApproveAttendance) PreviewCapPill("उपस्थिति स्वीकृति")
                                    if (perms.canEditTimetable) PreviewCapPill("समय-सारिणी संपादन")
                                    if (perms.canViewReports) PreviewCapPill("रिपोर्ट देखें")
                                    if (perms.canPrintReports) PreviewCapPill("प्रिंट")
                                    if (perms.canViewDocuments) PreviewCapPill("दस्तावेज़")
                                    if (perms.canEvaluateRubrics) PreviewCapPill("रूब्रिक/प्रतिभा पर्व")
                                    if (!perms.canApproveAttendance && !perms.canEditTimetable && !perms.canViewReports && !perms.canViewDocuments) {
                                        PreviewCapPill("सीमित रोल व्यू")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("बंद करें")
            }
        }
    )
}

@Composable
private fun PreviewCapPill(label: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

private fun roleExperienceSummary(role: StaffRole): String = when (role) {
    StaffRole.SUPER_ADMIN -> "संपूर्ण स्कूल नियंत्रण व गवर्नेंस"
    StaffRole.PRINCIPAL -> "प्राचार्य डैशबोर्ड, उपस्थिति स्वीकृति व समग्र रिपोर्ट"
    StaffRole.VICE_PRINCIPAL -> "उप-प्राचार्य मॉनिटरिंग, समय-सारिणी व अकादमिक समीक्षा"
    StaffRole.ADMIN -> "प्रशासनिक मॉड्यूल, स्टाफ, छात्र व ऑटो-स्वीकृत उपस्थिति"
    StaffRole.WING_INCHARGE -> "विंग-स्तरीय डैशबोर्ड, विंग समय-सारिणी व कक्षा निगरानी"
    StaffRole.COUNSELOR -> "मनोवैज्ञानिक परीक्षण, करियर मार्गदर्शन, गोपनीय काउंसलिंग केस व PTM ट्रैकर"
    StaffRole.CLASS_TEACHER -> "कक्षा शिक्षक डैशबोर्ड, कक्षा उपस्थिति, 4-टैब कक्षा रिपोर्ट, रूब्रिक व PTM ट्रैकर"
    StaffRole.TEACHER -> "शिक्षक पोर्टल, कक्षा उपस्थिति, प्रतिभा पर्व व रूब्रिक प्रविष्टि"
    StaffRole.COMPUTER_OPERATOR -> "कार्यालय डेटा प्रविष्टि, छात्र सूची व दस्तावेज़ सहायता"
    StaffRole.REPORT_VIEWER -> "केवल रिपोर्ट व विश्लेषण देखने का अधिकार (Read-Only)"
    StaffRole.STAFF -> "विद्यालय स्टाफ / पुस्तकालय / प्रयोगशाला दृश्य"
    StaffRole.BUS_INCHARGE -> "परिवहन प्रभारी व बस रूट समन्वय"
    StaffRole.BUS_STAFF -> "बस स्टाफ उपस्थिति व रूट सूची"
    StaffRole.DRIVER -> "चालक पोर्टल, बस रूट व लाइव लोकेशन"
    StaffRole.CONDUCTOR -> "परिचालक पोर्टल व बस छात्र उपस्थिति"
    StaffRole.PARENT -> "अभिभावक पोर्टल — बच्चे की उपस्थिति, रिपोर्ट व सूचनाएँ"
    StaffRole.STUDENT -> "विद्यार्थी पोर्टल — प्रोफ़ाइल, समय-सारिणी व परिणाम"
}
