package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountStatus
import com.example.data.model.ApprovalCredentialsDispatch
import com.example.data.model.AuditLog
import com.example.data.model.StaffRole
import com.example.data.model.TeacherApprovalAssignment
import com.example.data.model.TeacherClassIdMapper
import com.example.data.model.TeacherRegistration
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun TeacherProfileDetailDialog(
    registration: TeacherRegistration,
    onEditOrApprove: () -> Unit,
    onDismiss: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "शिक्षक पंजीयन प्रोफ़ाइल (Applicant Profile)",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ApprovalDetailRow("नाम (Full Name)", registration.fullName)
                ApprovalDetailRow("ईमेल (Email)", registration.email)
                ApprovalDetailRow("मोबाइल (Mobile)", registration.mobileNumber)
                ApprovalDetailRow("पदनाम (Designation)", registration.designation)
                ApprovalDetailRow("कर्मचारी ID", registration.employeeId.ifBlank { "—" })
                ApprovalDetailRow("अनुरोधित विषय", registration.requestedSubject.ifBlank { "—" })
                ApprovalDetailRow(
                    "अनुरोधित कक्षा",
                    listOf(registration.requestedClass, registration.requestedSection)
                        .filter { it.isNotBlank() }
                        .joinToString("-")
                        .ifBlank { "—" }
                )
                ApprovalDetailRow(
                    "अनुरोधित भूमिका (Requested Role)",
                    "${registration.resolvedRequestedRole.hindiLabel} (${registration.resolvedRequestedRole.englishLabel})"
                )
                ApprovalDetailRow("वर्तमान भूमिका (Assigned Role)", "${registration.staffRole.hindiLabel} (${registration.staffRole.englishLabel})")
                ApprovalDetailRow("स्थिति (Status)", "${registration.statusEnum.hindiLabel} (${registration.accountStatus})")
                if (registration.resolvedClassIds.isNotEmpty()) {
                    ApprovalDetailRow("class_ids", registration.resolvedClassIds.joinToString(", "))
                }
                if (registration.resolvedSectionIds.isNotEmpty()) {
                    ApprovalDetailRow("section_ids", registration.resolvedSectionIds.joinToString(", "))
                }
                if (registration.assignedSubjects.isNotEmpty()) {
                    ApprovalDetailRow("आवंटित विषय", registration.assignedSubjects.joinToString(", "))
                }
                if (registration.isClassTeacher) {
                    ApprovalDetailRow(
                        "कक्षा शिक्षक",
                        "कक्षा ${registration.classTeacherClass}-${registration.classTeacherSection}"
                    )
                }
                if (registration.responsibilities.isNotBlank()) {
                    ApprovalDetailRow("जिम्मेदारियां", registration.responsibilities)
                }
                if (registration.rejectionReason.isNotBlank()) {
                    ApprovalDetailRow("अस्वीकृति कारण", registration.rejectionReason)
                }
                val regTime = if (registration.registeredAtMillis > 0L) {
                    dateFmt.format(Date(registration.registeredAtMillis))
                } else {
                    "—"
                }
                ApprovalDetailRow("पंजीयन दिनांक", regTime)
            }
        },
        confirmButton = {
            Button(
                onClick = onEditOrApprove,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("profile_dialog_approve_or_edit_btn")
            ) {
                Text(
                    if (registration.statusEnum == AccountStatus.APPROVED) {
                        "मैपिंग बदलें (Edit Mapping)"
                    } else {
                        "स्वीकृत करें (Approve)"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("बंद करें")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdvancedApproveAndMapDialog(
    registration: TeacherRegistration,
    availableClasses: List<String>,
    availableSections: List<String>,
    initialSelectedClasses: Set<String> = emptySet(),
    initialSelectedSections: Set<String> = emptySet(),
    onConfirm: (TeacherApprovalAssignment) -> Unit,
    onDismiss: () -> Unit
) {
    val defaultClasses = remember(registration, initialSelectedClasses) {
        when {
            initialSelectedClasses.isNotEmpty() -> initialSelectedClasses
            registration.assignedClasses.isNotEmpty() -> registration.assignedClasses.toSet()
            registration.classIds.isNotEmpty() -> TeacherClassIdMapper.fromClassIds(registration.classIds).toSet()
            registration.requestedClass.isNotBlank() -> setOf(registration.requestedClass)
            else -> emptySet()
        }
    }
    val defaultSections = remember(registration, initialSelectedSections) {
        when {
            initialSelectedSections.isNotEmpty() -> initialSelectedSections
            registration.assignedSections.isNotEmpty() -> registration.assignedSections.toSet()
            registration.sectionIds.isNotEmpty() -> TeacherClassIdMapper.fromSectionIds(registration.sectionIds).toSet()
            registration.requestedSection.isNotBlank() -> setOf(registration.requestedSection)
            else -> setOf("A")
        }
    }
    val defaultSubjects = remember(registration) {
        registration.assignedSubjects.ifEmpty {
            listOfNotNull(registration.requestedSubject.takeIf { it.isNotBlank() })
        }
    }

    var selectedRole by remember(registration) {
        mutableStateOf(
            if (registration.statusEnum == AccountStatus.APPROVED) registration.staffRole
            else registration.resolvedRequestedRole
        )
    }
    var selectedClasses by remember(registration, defaultClasses) { mutableStateOf(defaultClasses) }
    var selectedSections by remember(registration, defaultSections) { mutableStateOf(defaultSections) }
    var subjectsText by remember(registration) { mutableStateOf(defaultSubjects.joinToString(", ")) }
    var isClassTeacher by remember(registration) {
        mutableStateOf(registration.isClassTeacher || registration.requestedIsClassTeacher)
    }
    var classTeacherClass by remember(registration) {
        mutableStateOf(
            registration.classTeacherClass
                .ifBlank { registration.requestedClassTeacherClass }
                .ifBlank { defaultClasses.firstOrNull().orEmpty() }
        )
    }
    var classTeacherSection by remember(registration) {
        mutableStateOf(
            registration.classTeacherSection
                .ifBlank { registration.requestedClassTeacherSection }
                .ifBlank { defaultSections.firstOrNull() ?: "A" }
        )
    }
    var responsibilities by remember(registration) { mutableStateOf(registration.responsibilities) }
    var canMarkAttendance by remember(registration) {
        mutableStateOf(if (registration.statusEnum == AccountStatus.APPROVED) registration.canMarkAttendance else true)
    }
    var canAccessStudents by remember(registration) {
        mutableStateOf(if (registration.statusEnum == AccountStatus.APPROVED) registration.canAccessStudents else true)
    }
    var resetAndEmailCredentials by remember(registration) {
        mutableStateOf(registration.statusEnum != AccountStatus.APPROVED)
    }

    val previewClassIds = remember(selectedClasses) {
        TeacherClassIdMapper.toClassIds(selectedClasses.toList())
    }
    val previewSectionIds = remember(selectedSections) {
        TeacherClassIdMapper.toSectionIds(selectedSections.toList())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "स्वीकृति व class_id / section_id मैपिंग",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${registration.fullName} • ${registration.email}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(450.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "1. भूमिका चुनें / बदलें (Assign / Change Role — Admin/Principal)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StaffRole.ASSIGNABLE_SCHOOL_ROLES.forEach { roleOption ->
                        FilterChip(
                            selected = selectedRole == roleOption,
                            onClick = { selectedRole = roleOption },
                            label = {
                                Text(roleOption.englishLabel, style = MaterialTheme.typography.labelSmall)
                            },
                            modifier = Modifier.testTag("dialog_role_chip_${roleOption.name}")
                        )
                    }
                }

                Text(
                    text = "2. कक्षाएं चुनें (Map class_id list)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    availableClasses.forEach { cls ->
                        val picked = cls in selectedClasses
                        val classId = TeacherClassIdMapper.toClassId(cls)
                        FilterChip(
                            selected = picked,
                            onClick = {
                                selectedClasses = if (picked) selectedClasses - cls else selectedClasses + cls
                                if (!picked && classTeacherClass.isBlank()) classTeacherClass = cls
                            },
                            label = {
                                Text("$cls ($classId)", style = MaterialTheme.typography.labelSmall)
                            },
                            modifier = Modifier.testTag("dialog_class_chip_$classId")
                        )
                    }
                }

                Text(
                    text = "3. सेक्शन चुनें (Map section_id list)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    availableSections.forEach { sec ->
                        val picked = sec in selectedSections
                        val sectionId = TeacherClassIdMapper.toSectionId(sec)
                        FilterChip(
                            selected = picked,
                            onClick = {
                                selectedSections = if (picked) selectedSections - sec else selectedSections + sec
                            },
                            label = {
                                Text("Sec $sec ($sectionId)", style = MaterialTheme.typography.labelSmall)
                            },
                            modifier = Modifier.testTag("dialog_section_chip_$sectionId")
                        )
                    }
                }

                // Live Firestore ID Mapping Preview
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "class_ids: ${if (previewClassIds.isEmpty()) "[]" else previewClassIds.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "section_ids: ${if (previewSectionIds.isEmpty()) "[]" else previewSectionIds.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                OutlinedTextField(
                    value = subjectsText,
                    onValueChange = { subjectsText = it },
                    label = { Text("4. आवंटित विषय (Subjects — अल्पविराम से अलग)") },
                    placeholder = { Text("Mathematics, Science") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_subjects_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "कक्षा शिक्षक दायित्व (Class Teacher)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "प्राथमिक कक्षा उपस्थिति एवं WhatsApp ग्रुप अधिकार",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isClassTeacher,
                        onCheckedChange = { isClassTeacher = it },
                        modifier = Modifier.testTag("dialog_class_teacher_switch")
                    )
                }

                if (isClassTeacher) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = classTeacherClass,
                            onValueChange = { classTeacherClass = it.take(20) },
                            label = { Text("प्राथमिक कक्षा") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = classTeacherSection,
                            onValueChange = { classTeacherSection = it.take(10) },
                            label = { Text("सेक्शन") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "उपस्थिति प्रविष्टि अनुमति (Attendance Entry)",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = canMarkAttendance,
                        onCheckedChange = { canMarkAttendance = it },
                        modifier = Modifier.testTag("dialog_can_mark_attendance_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "छात्र रिकॉर्ड एक्सेस (Student Access)",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = canAccessStudents,
                        onCheckedChange = { canAccessStudents = it },
                        modifier = Modifier.testTag("dialog_can_access_students_switch")
                    )
                }

                OutlinedTextField(
                    value = responsibilities,
                    onValueChange = { responsibilities = it.take(250) },
                    label = { Text("अतिरिक्त जिम्मेदारियां (Responsibilities)") },
                    placeholder = { Text("उदा. विज्ञान प्रयोगशाला प्रभारी / परीक्षा समिति") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "User ID व पासवर्ड ईमेल करें (Email Credentials)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (registration.statusEnum != AccountStatus.APPROVED) {
                                "स्वीकृति के तुरंत बाद शिक्षक को User ID और अस्थायी पासवर्ड ईमेल किया जाएगा"
                            } else {
                                "चालू करने पर नया अस्थायी पासवर्ड जनरेट होकर ईमेल होगा"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = resetAndEmailCredentials,
                        onCheckedChange = { resetAndEmailCredentials = it },
                        enabled = registration.statusEnum == AccountStatus.APPROVED,
                        modifier = Modifier.testTag("dialog_email_credentials_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val classesOut = selectedClasses.toList()
                    val sectionsOut = selectedSections.toList()
                    val subjectsOut = subjectsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    onConfirm(
                        TeacherApprovalAssignment(
                            role = selectedRole,
                            assignedClasses = classesOut,
                            assignedSections = sectionsOut,
                            classIds = TeacherClassIdMapper.toClassIds(classesOut),
                            sectionIds = TeacherClassIdMapper.toSectionIds(sectionsOut),
                            assignedSubjects = subjectsOut,
                            isClassTeacher = isClassTeacher,
                            classTeacherClass = classTeacherClass.trim(),
                            classTeacherSection = classTeacherSection.trim(),
                            responsibilities = responsibilities.trim(),
                            canMarkAttendance = canMarkAttendance,
                            canAccessStudents = canAccessStudents,
                            resetAndEmailCredentials = resetAndEmailCredentials
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_approve_teacher_button")
            ) {
                Text("स्वीकृत एवं सहेजें (Approve)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("रद्द करें")
            }
        }
    )
}

@Composable
internal fun RejectRegistrationDialog(
    registration: TeacherRegistration,
    onConfirmReject: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember(registration.resolvedUid) { mutableStateOf(registration.rejectionReason) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("पंजीयन अस्वीकृत करें (Reject Registration)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "आवेदक: ${registration.fullName} (${registration.email})",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(300) },
                    label = { Text("अस्वीकृति का कारण (Rejection Reason) *") },
                    placeholder = { Text("उदा. विद्यालय स्टाफ सूची में नाम सत्यापित नहीं हुआ") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reject_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmReject(
                        reason.trim().ifBlank { "Principal/Admin verification declined." }
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_reject_button")
            ) {
                Text("अस्वीकृत करें (Reject)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("रद्द करें")
            }
        }
    )
}

@Composable
internal fun DeleteRegistrationDialog(
    registration: TeacherRegistration,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("पंजीयन हटाएं? (Delete Registration)", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "क्या आप वाकई '${registration.fullName}' (${registration.email}) का पंजीयन हटाना चाहते हैं? " +
                    "उनका विद्यालय एक्सेस भी हटा दिया जाएगा।"
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_delete_registration_button")
            ) {
                Text("हटाएं (Delete)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("रद्द करें")
            }
        }
    )
}

@Composable
internal fun AdminNotificationEmailsDialog(
    adminNotificationEmails: List<String>,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var emailsInput by remember(adminNotificationEmails) {
        mutableStateOf(adminNotificationEmails.joinToString(", "))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("सूचना ईमेल सेटिंग्स (Notification Emails)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "नए शिक्षक पंजीयन की ईमेल सूचना हेतु प्राचार्य/एडमिन के ईमेल पते दर्ज करें (अल्पविराम से अलग करें)।",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = emailsInput,
                    onValueChange = { emailsInput = it },
                    label = { Text("प्राप्तकर्ता ईमेल (Recipient Emails)") },
                    placeholder = { Text("principal@school.org, admin@school.org") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_notification_emails_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(emailsInput) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_notification_emails_button")
            ) {
                Text("सहेजें (Save)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("बंद करें")
            }
        }
    )
}

@Composable
internal fun SecurityAuditLogsDialog(
    auditLogs: List<AuditLog>,
    onDismiss: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("सुरक्षा ऑडिट लॉग (Security Audit Logs)", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (auditLogs.isEmpty()) {
                    Text(
                        text = "अभी कोई ऑडिट लॉग रिकॉर्ड नहीं है।",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    auditLogs.take(40).forEach { log ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${log.actionEnum.hindiLabel} (${log.action})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "द्वारा: ${log.actorName} (${log.actorRole}) → ${log.targetName}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (log.details.isNotBlank()) {
                                    Text(
                                        text = log.details,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (log.timestampMillis > 0L) {
                                    Text(
                                        text = dateFmt.format(Date(log.timestampMillis)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("बंद करें")
            }
        }
    )
}

@Composable
private fun ApprovalDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.58f)
        )
    }
}

/**
 * Post-approval dialog displaying the teacher's newly issued User ID and one-time temporary password
 * (held strictly in memory only) with 1-tap Email dispatch, Copy, and optional WhatsApp share.
 */
@Composable
fun ApprovalCredentialsEmailDialog(
    dispatch: ApprovalCredentialsDispatch,
    onSendEmail: () -> Unit,
    onCopyCredentials: () -> Unit,
    onShareWhatsApp: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var showPassword by remember(dispatch.userId) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "खाता स्वीकृत • ईमेल विवरण तैयार",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Approved — Send User ID & Password Email",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldPresentContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = dispatch.recipientName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPresent
                        )
                        Text(
                            text = "Email: ${dispatch.recipientEmail.ifBlank { "—" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldPresent
                        )
                        Text(
                            text = "Role: ${dispatch.roleLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldPresent
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ApprovalDetailRow("User ID (यूज़र आईडी)", dispatch.userId)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Temporary Password (अस्थायी पासवर्ड)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (showPassword) dispatch.temporaryPassword else "•".repeat(dispatch.temporaryPassword.length.coerceAtLeast(8)),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag("approval_temp_password_text")
                                )
                            }
                            IconButton(
                                onClick = { showPassword = !showPassword },
                                modifier = Modifier.testTag("toggle_approval_password_visibility")
                            ) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPassword) "पासवर्ड छुपाएं" else "पासवर्ड दिखाएं"
                                )
                            }
                        }
                        if (dispatch.classIds.isNotEmpty()) {
                            ApprovalDetailRow("class_ids", dispatch.classIds.joinToString(", "))
                        }
                        if (dispatch.sectionIds.isNotEmpty()) {
                            ApprovalDetailRow("section_ids", dispatch.sectionIds.joinToString(", "))
                        }
                    }
                }

                Text(
                    text = "सुरक्षा नोट: यह अस्थायी पासवर्ड केवल हैश रूप में डेटाबेस में सुरक्षित है। इसे बंद करने के बाद दोबारा नहीं दिखाया जाएगा। कृपया शिक्षक को ईमेल भेजें।",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCopyCredentials,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("copy_approval_credentials_btn")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("कॉपी करें", style = MaterialTheme.typography.labelSmall)
                    }
                    if (onShareWhatsApp != null && dispatch.recipientMobile.isNotBlank()) {
                        OutlinedButton(
                            onClick = onShareWhatsApp,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("whatsapp_approval_credentials_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("WhatsApp", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSendEmail,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("send_approval_credentials_email_btn")
            ) {
                Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("ईमेल भेजें (Send Email)")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dismiss_approval_credentials_dialog_btn")
            ) {
                Text("पूर्ण (Done)")
            }
        }
    )
}
