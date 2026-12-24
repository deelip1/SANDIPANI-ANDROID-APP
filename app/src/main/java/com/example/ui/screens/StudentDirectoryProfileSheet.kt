package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.EduPortalStatus
import com.example.data.model.Student
import com.example.data.model.StudentGender
import com.example.data.model.UdiseStatus
import com.example.ui.components.FullScreenZoomablePhotoDialog
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.util.AttendanceStandingTier
import com.example.util.CommunicationAndLocationHelper
import com.example.util.StudentAttendanceAnalyticsHelper
import com.example.util.StudentDirectoryFilterHelper
import java.util.Locale

/**
 * Rich, structured Student Profile Details view shared between the tablet side-by-side detail pane
 * and the phone modal profile sheet in [StudentDirectoryScreen].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentDirectoryProfileContent(
    student: Student,
    attendanceRecords: List<AttendanceRecord>,
    canEditStudent: Boolean,
    canSendWhatsApp: Boolean,
    onOpenFullProfile: () -> Unit,
    onOpenEditForm: () -> Unit,
    onOpenIdCard: () -> Unit,
    onOpenTimetable: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    schoolNameHi: String = com.example.data.model.SCHOOL_FULL_NAME_HI
) {
    val context = LocalContext.current
    var showFullScreenPhoto by remember(student.id) { mutableStateOf(false) }
    val attendanceSummary = remember(student.id, attendanceRecords) {
        StudentAttendanceAnalyticsHelper.computeProfileSummary(student.id, attendanceRecords)
    }
    val primaryPhone = student.mobileNumber.trim()
        .ifBlank { student.alternateMobile.trim() }
        .ifBlank { student.extraPhoneCandidates.firstOrNull { it.isNotBlank() }.orEmpty() }
    val normalizedWhatsAppPhone = remember(student.id, student.mobileNumber, student.alternateMobile, student.extraPhoneCandidates) {
        com.example.util.StudentWhatsAppHelper.resolveNormalizedStudentWhatsAppPhone(student)
    }
    val hasPhone = normalizedWhatsAppPhone != null || primaryPhone.filter { it.isDigit() }.length >= 10
    val hasEmail = student.email.trim().contains("@")

    val standingColor = when (attendanceSummary.standingTier) {
        AttendanceStandingTier.EXCELLENT, AttendanceStandingTier.GOOD -> EmeraldPresent
        AttendanceStandingTier.ATTENTION -> AmberLeave
        AttendanceStandingTier.LOW_ALERT -> CrimsonAbsent
        AttendanceStandingTier.NO_DATA -> MaterialTheme.colorScheme.outline
    }

    val genderLabel = when (student.gender.trim().uppercase(Locale.ROOT)) {
        StudentGender.MALE.name -> "बालक (Male)"
        StudentGender.FEMALE.name -> "बालिका (Female)"
        else -> student.gender.ifBlank { "—" }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("student_directory_profile_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Layered Hero Identity Header
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showFullScreenPhoto = true }
                                .testTag("directory_student_avatar_zoom_btn")
                        ) {
                            StudentAvatar(
                                name = student.name,
                                photoBase64 = student.photoBase64,
                                thumbnailBase64 = student.photoThumbnailBase64,
                                size = 68.dp
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = student.name.ifBlank { "Unnamed Student" },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ProfilePillBadge(
                                    text = "${StudentDirectoryFilterHelper.formatGradeLabel(student.className)} • सेक्शन ${student.section.ifBlank { "A" }}",
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                                if (student.rollNo.isNotBlank()) {
                                    ProfilePillBadge(
                                        text = "रोल नं. ${student.rollNo}",
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (student.scholarNo.isNotBlank()) {
                                    ProfilePillBadge(
                                        text = "प्रवेश क्र. ${student.scholarNo}",
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (student.isMinorityEffective) {
                                    ProfilePillBadge(
                                        text = "अल्पसंख्यक: ${student.effectiveMinorityCommunity.englishLabel}",
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                    }

                    // Quick Contact & Module Actions
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (hasPhone) {
                            FilledTonalButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$primaryPhone"))
                                        context.startActivity(intent)
                                    }.onFailure {
                                        onShowMessage("कॉल डायलर खोलने में त्रुटि।")
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_call_button")
                            ) {
                                Icon(Icons.Default.Call, contentDescription = "कॉल करें", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("कॉल", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (canSendWhatsApp) {
                            val hasValidWa = normalizedWhatsAppPhone != null
                            FilledTonalButton(
                                onClick = {
                                    com.example.util.StudentWhatsAppHelper.launchStudentWhatsApp(
                                        context = context,
                                        student = student,
                                        schoolNameHi = schoolNameHi,
                                        onMissingPhone = onShowMessage,
                                        onError = onShowMessage
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_whatsapp_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = if (hasValidWa) "WhatsApp" else "नंबर दर्ज नहीं",
                                    tint = if (hasValidWa) EmeraldPresent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (hasValidWa) "WhatsApp" else "WhatsApp (नंबर दर्ज नहीं)",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (hasEmail) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${student.email.trim()}"))
                                        context.startActivity(intent)
                                    }.onFailure {
                                        onShowMessage("ईमेल ऐप खोलने में त्रुटि।")
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_email_button")
                            ) {
                                Icon(Icons.Default.Email, contentDescription = "ईमेल", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ईमेल")
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenIdCard,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("profile_id_card_button")
                        ) {
                            Icon(Icons.Default.Badge, contentDescription = "ID कार्ड", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ID कार्ड")
                        }
                        OutlinedButton(
                            onClick = onOpenTimetable,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("profile_timetable_button")
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = "समय-सारिणी", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("समय-सारिणी")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenFullProfile,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("profile_open_full_detail_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("पूर्ण प्रोफ़ाइल व दस्तावेज़", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (canEditStudent) {
                            OutlinedButton(
                                onClick = onOpenEditForm,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_edit_student_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "संपादित करें", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("संपादित")
                            }
                        }
                    }
                }
            }
        }

        // Attendance Summary Card
        ProfileSectionCard(
            title = "उपस्थिति सारांश (Attendance Summary)",
            icon = Icons.Default.EventAvailable,
            accentColor = standingColor
        ) {
            if (attendanceSummary.totalRecordedDays > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AttendanceStatChip(
                        label = "प्रतिशत",
                        value = String.format(Locale.ROOT, "%.1f%%", attendanceSummary.overallAttendancePercent),
                        accent = standingColor,
                        modifier = Modifier.weight(1f)
                    )
                    AttendanceStatChip(
                        label = "उपस्थित",
                        value = "${attendanceSummary.presentDays}",
                        accent = EmeraldPresent,
                        modifier = Modifier.weight(1f)
                    )
                    AttendanceStatChip(
                        label = "अनुपस्थित",
                        value = "${attendanceSummary.absentDays}",
                        accent = CrimsonAbsent,
                        modifier = Modifier.weight(1f)
                    )
                    AttendanceStatChip(
                        label = "अवकाश",
                        value = "${attendanceSummary.leaveDays}",
                        accent = AmberLeave,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${attendanceSummary.standingTier.hindiLabel} • कुल दर्ज दिवस: ${attendanceSummary.totalRecordedDays}" +
                        if (attendanceSummary.currentPresentStreak > 1) " • लगातार उपस्थित: ${attendanceSummary.currentPresentStreak} दिन" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "अभी तक इस विद्यार्थी की उपस्थिति दर्ज नहीं हुई है। (No attendance records yet.)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Academic & Personal Details
        ProfileSectionCard(
            title = "शैक्षणिक एवं व्यक्तिगत विवरण (Academic & Personal)",
            icon = Icons.Default.School,
            accentColor = MaterialTheme.colorScheme.primary
        ) {
            ProfileDetailRow("कक्षा एवं सेक्शन (Grade / Section)", "${StudentDirectoryFilterHelper.formatGradeLabel(student.className)} — सेक्शन ${student.section.ifBlank { "A" }}")
            ProfileDetailRow("रोल नंबर (Roll No.)", student.rollNo.ifBlank { "—" })
            ProfileDetailRow("प्रवेश / स्कॉलर क्र. (Scholar No.)", student.scholarNo.ifBlank { "—" })
            ProfileDetailRow("लिंग (Gender)", genderLabel)
            ProfileDetailRow("जन्म तिथि (Date of Birth)", student.dateOfBirth.ifBlank { "—" })
            ProfileDetailRow("सामाजिक वर्ग (Social Category)", student.category.ifBlank { "—" })
            ProfileDetailRow("अल्पसंख्यक वर्ग (Minority)", student.minorityFullDisplay)
            if (student.bloodGroup.isNotBlank()) {
                ProfileDetailRow("रक्त समूह (Blood Group)", student.bloodGroup)
            }
            if (student.admissionDateIso.isNotBlank()) {
                ProfileDetailRow("प्रवेश दिनांक (Admission Date)", student.admissionDateIso)
            }
            if (student.previousSchool.isNotBlank()) {
                ProfileDetailRow("पूर्व विद्यालय (Previous School)", student.previousSchool)
            }
        }

        // Parent & Contact Details
        ProfileSectionCard(
            title = "अभिभावक एवं संपर्क विवरण (Parent & Contact)",
            icon = Icons.Default.FamilyRestroom,
            accentColor = MaterialTheme.colorScheme.secondary
        ) {
            ProfileDetailRow("पिता का नाम (Father's Name)", student.fatherName.ifBlank { "—" })
            ProfileDetailRow("माता का नाम (Mother's Name)", student.motherName.ifBlank { "—" })
            ProfileDetailRow("मोबाइल नंबर (Mobile)", student.mobileNumber.ifBlank { "—" })
            if (student.alternateMobile.isNotBlank()) {
                ProfileDetailRow("वैकल्पिक मोबाइल (Alternate)", student.alternateMobile)
            }
            if (student.email.isNotBlank()) {
                ProfileDetailRow("ईमेल (Email)", student.email)
            }
            ProfileDetailRow("ग्राम / क्षेत्र (Village / Locality)", student.villageName.ifBlank { "—" })
            if (student.address.isNotBlank()) {
                ProfileDetailRow("पूर्ण पता (Address)", student.address)
            }
            if (student.authorizedPickupGuardians.isNotEmpty()) {
                ProfileDetailRow(
                    "अधिकृत अभिभावक (Pickup Guardians)",
                    student.authorizedPickupGuardians.joinToString(", ")
                )
            }
        }

        // Transport Details
        ProfileSectionCard(
            title = "परिवहन विवरण (Transport Details)",
            icon = Icons.Default.DirectionsBus,
            accentColor = MaterialTheme.colorScheme.tertiary
        ) {
            ProfileDetailRow("परिवहन माध्यम (Mode)", student.transportModeEnum.hindiLabel)
            ProfileDetailRow(
                "बस रूट नंबर (Bus Route)",
                student.busRouteNo.ifBlank { "कोई बस रूट आवंटित नहीं (Not Assigned)" }
            )
        }

        // Government & Portal IDs
        ProfileSectionCard(
            title = "शासकीय एवं पोर्टल आईडी (Government & Portal IDs)",
            icon = Icons.Default.VerifiedUser,
            accentColor = MaterialTheme.colorScheme.primary
        ) {
            ProfileDetailRow("समग्र आईडी (Samagra ID)", student.samagraId.ifBlank { "—" })
            ProfileDetailRow("PEN नंबर (PEN)", student.penNumber.ifBlank { "—" })
            ProfileDetailRow("APAAR आईडी", student.apaarId.ifBlank { "—" })
            if (student.aadhaarNumber.isNotBlank()) {
                val digits = student.aadhaarNumber.filter { it.isDigit() }
                val masked = if (digits.length >= 4) "XXXX-XXXX-${digits.takeLast(4)}" else student.aadhaarNumber
                ProfileDetailRow("आधार (Aadhaar)", masked)
            }
            val udiseLabel = UdiseStatus.entries.firstOrNull { it.name == student.udiseStatus }?.hindiLabel ?: student.udiseStatus
            val eduLabel = EduPortalStatus.entries.firstOrNull { it.name == student.eduPortalStatus }?.hindiLabel ?: student.eduPortalStatus
            ProfileDetailRow("UDISE+ स्थिति", udiseLabel.ifBlank { "—" })
            ProfileDetailRow("शिक्षा पोर्टल स्थिति", eduLabel.ifBlank { "—" })
            if (student.documentCount > 0L) {
                ProfileDetailRow("अपलोडेड दस्तावेज़", "${student.documentCount} फ़ाइलें")
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showFullScreenPhoto) {
        FullScreenZoomablePhotoDialog(
            personName = student.name,
            subtitle = buildString {
                append("${StudentDirectoryFilterHelper.formatGradeLabel(student.className)}-${student.section.ifBlank { "A" }}")
                if (student.rollNo.isNotBlank()) append(" • रोल नं. ${student.rollNo}")
            },
            photoBase64 = student.photoBase64.ifBlank { student.photoThumbnailBase64 },
            onDismiss = { showFullScreenPhoto = false }
        )
    }
}

@Composable
private fun ProfileSectionCard(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            content()
        }
    }
}

@Composable
private fun ProfileDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.46f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.54f)
        )
    }
}

@Composable
private fun AttendanceStatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProfilePillBadge(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EmptyStudentProfilePanePlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Text(
                text = "विद्यार्थी प्रोफ़ाइल देखें (Select a Student)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "बाईं सूची से किसी भी विद्यार्थी को चुनें — पूर्ण शैक्षणिक, संपर्क, उपस्थिति व परिवहन विवरण यहाँ दिखेगा।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
