package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceStatus
import com.example.data.model.CollectorRelationship
import com.example.data.model.EarlyDepartureReason
import com.example.data.model.Student
import com.example.data.model.StudentEarlyDepartureRecord
import com.example.util.DailyAttendanceRegisterEngine
import com.example.util.EarlyDepartureEngine
import com.example.util.IstDateTimeHelper

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EarlyDepartureEntryDialog(
    student: Student,
    dateIso: String,
    canEditTime: Boolean,
    isExecutiveAdmin: Boolean,
    onDismiss: () -> Unit,
    onConfirmSubmit: (
        departureTimeMillis: Long,
        departureTimeLabel: String,
        reason: EarlyDepartureReason,
        reasonDetail: String,
        parentGuardianName: String,
        collectorRelation: CollectorRelationship,
        collectorName: String,
        collectorMobile: String,
        remarks: String,
        teacherConfirmedHandover: Boolean
    ) -> Unit
) {
    val nowMillis = remember { System.currentTimeMillis() }
    var departureTimeLabel by remember { mutableStateOf(IstDateTimeHelper.formatTime12HrIst(nowMillis)) }
    var selectedReason by remember { mutableStateOf(EarlyDepartureReason.PARENTS_REQUEST) }
    var reasonDetail by remember { mutableStateOf("") }
    var selectedRelation by remember { mutableStateOf(CollectorRelationship.FATHER) }
    var parentGuardianName by remember { mutableStateOf(student.fatherName.ifBlank { student.motherName }) }
    var collectorName by remember { mutableStateOf(student.fatherName) }
    var collectorMobile by remember { mutableStateOf(student.mobileNumber) }
    var remarks by remember { mutableStateOf("") }
    var teacherConfirmed by remember { mutableStateOf(false) }
    var showFinalConfirm by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val verificationPreview = remember(student, selectedRelation, collectorName, collectorMobile, isExecutiveAdmin) {
        EarlyDepartureEngine.evaluateHandoverVerification(
            student = student,
            relation = selectedRelation,
            collectorName = collectorName,
            collectorMobile = collectorMobile,
            isExecutiveAdminOverride = isExecutiveAdmin
        )
    }

    if (showFinalConfirm) {
        AlertDialog(
            onDismissRequest = { showFinalConfirm = false },
            icon = { Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = {
                Text(
                    text = if (verificationPreview.requiresPrincipalApproval) {
                        "Submit for Principal Approval?"
                    } else {
                        "Confirm Student Handover & Save"
                    },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Student: ${student.name} (Class ${student.className}-${student.section})")
                    Text("Date: ${DailyAttendanceRegisterEngine.formatDateDdMmYyyy(dateIso)} • Time: $departureTimeLabel IST")
                    Text("Collecting Person: $collectorName (${selectedRelation.englishLabel}) • $collectorMobile")
                    Text("Reason: ${selectedReason.englishLabel}${if (reasonDetail.isNotBlank()) " – $reasonDetail" else ""}")
                    Surface(
                        color = Color(0xFFDCFCE7),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Attendance Preservation: Daily attendance stays PRESENT. This records a separate early departure entry.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF166534),
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    if (verificationPreview.requiresPrincipalApproval) {
                        Surface(
                            color = Color(0xFFFEF3C7),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "⚠ ${verificationPreview.verificationNote}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF92400E),
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFinalConfirm = false
                        onConfirmSubmit(
                            nowMillis,
                            departureTimeLabel,
                            selectedReason,
                            reasonDetail,
                            parentGuardianName,
                            selectedRelation,
                            collectorName,
                            collectorMobile,
                            remarks,
                            teacherConfirmed
                        )
                    },
                    modifier = Modifier.testTag("early_departure_final_confirm_btn")
                ) {
                    Text(if (verificationPreview.requiresPrincipalApproval) "Request Approval" else "Confirm & Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinalConfirm = false }) { Text("Review Again") }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Mark Left School with Parent",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "अभिभावक के साथ प्रस्थान दर्ज करें",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Student Summary Banner
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(student.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Class ${student.className}-${student.section}  •  Adm/Roll: ${student.scholarNo.ifBlank { student.rollNo.ifBlank { "—" } }}",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            text = "Date: ${DailyAttendanceRegisterEngine.formatDateDdMmYyyy(dateIso)}  •  Attendance: PRESENT (Preserved)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF15803D),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Departure Time (Auto IST; editable ONLY if Principal/Admin)
                OutlinedTextField(
                    value = departureTimeLabel,
                    onValueChange = { if (canEditTime) departureTimeLabel = it },
                    enabled = canEditTime,
                    label = {
                        Text(if (canEditTime) "Departure Time (IST - Editable by Admin)" else "Departure Time (Auto-Captured IST)")
                    },
                    trailingIcon = {
                        if (!canEditTime) Icon(Icons.Default.Lock, contentDescription = "Auto captured", modifier = Modifier.size(16.dp))
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Reason selection
                Text("Reason for Early Departure *", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EarlyDepartureReason.entries.forEach { r ->
                        FilterChip(
                            selected = selectedReason == r,
                            onClick = { selectedReason = r },
                            label = { Text(r.englishLabel, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("early_dep_reason_${r.name}")
                        )
                    }
                }

                OutlinedTextField(
                    value = reasonDetail,
                    onValueChange = { reasonDetail = it },
                    label = {
                        Text(if (selectedReason.requiresExplanation) "Mandatory Reason Explanation *" else "Reason Details (optional)")
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()

                // Collecting Person Relationship
                Text("Collecting Person Relationship *", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CollectorRelationship.entries.forEach { rel ->
                        FilterChip(
                            selected = selectedRelation == rel,
                            onClick = {
                                selectedRelation = rel
                                when (rel) {
                                    CollectorRelationship.FATHER -> collectorName = student.fatherName
                                    CollectorRelationship.MOTHER -> collectorName = student.motherName
                                    CollectorRelationship.AUTHORIZED_GUARDIAN ->
                                        collectorName = student.authorizedPickupGuardians.firstOrNull().orEmpty()
                                    CollectorRelationship.OTHER_AUTHORIZED -> collectorName = ""
                                }
                            },
                            label = { Text(rel.englishLabel, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("early_dep_rel_${rel.name}")
                        )
                    }
                }

                OutlinedTextField(
                    value = parentGuardianName,
                    onValueChange = { parentGuardianName = it },
                    label = { Text("Official Parent / Guardian Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = collectorName,
                    onValueChange = { collectorName = it },
                    label = { Text("Collecting Person Full Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("early_dep_collector_name")
                )

                OutlinedTextField(
                    value = collectorMobile,
                    onValueChange = { collectorMobile = it },
                    label = { Text("Collecting Person Mobile Number (10 digits) *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("early_dep_collector_mobile")
                )

                // Live Safety Verification Card
                val isVerified = verificationPreview.verifiedOnAuthorizedList
                Surface(
                    color = if (isVerified) Color(0xFFDCFCE7) else Color(0xFFFEF3C7),
                    border = BorderStroke(1.dp, if (isVerified) Color(0xFF16A34A) else Color(0xFFD97706)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = if (isVerified) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (isVerified) Color(0xFF15803D) else Color(0xFFB45309),
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = verificationPreview.verificationStatus.englishLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isVerified) Color(0xFF166534) else Color(0xFF92400E)
                            )
                            Text(
                                text = verificationPreview.verificationNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isVerified) Color(0xFF166534) else Color(0xFF92400E)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks / Gate Verification Note") },
                    modifier = Modifier.fillMaxWidth()
                )

                // Mandatory Teacher Handover Confirmation Checkbox
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = teacherConfirmed,
                        onCheckedChange = { teacherConfirmed = it },
                        modifier = Modifier.testTag("early_dep_confirm_checkbox")
                    )
                    Text(
                        text = "I confirm I have verified the collecting person's identity and safely handed over the child.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val check = EarlyDepartureEngine.validateNewDeparture(
                        student = student,
                        dateIso = dateIso,
                        currentAttendanceStatus = AttendanceStatus.PRESENT,
                        existingDeparturesForStudentOnDate = emptyList(),
                        reason = selectedReason,
                        reasonDetail = reasonDetail,
                        relation = selectedRelation,
                        collectorName = collectorName,
                        collectorMobile = collectorMobile,
                        teacherConfirmedHandover = teacherConfirmed,
                        isExecutiveAdminOverride = isExecutiveAdmin
                    )
                    if (!check.isValid) {
                        validationError = check.errorMessage
                    } else {
                        validationError = null
                        showFinalConfirm = true
                    }
                },
                modifier = Modifier.testTag("early_dep_review_btn")
            ) {
                Text("Proceed to Confirm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun StudentReturnDialog(
    record: StudentEarlyDepartureRecord,
    canEditTime: Boolean,
    onDismiss: () -> Unit,
    onConfirmReturn: (
        returnDateIso: String,
        returnTimeMillis: Long,
        returnTimeLabel: String,
        returnedByPersonName: String,
        returnedByRelation: String,
        returnRemarks: String
    ) -> Unit
) {
    val nowMillis = remember { System.currentTimeMillis() }
    var returnTimeLabel by remember { mutableStateOf(IstDateTimeHelper.formatTime12HrIst(nowMillis)) }
    var returnedByName by remember { mutableStateOf(record.collectorName) }
    var returnedByRelation by remember { mutableStateOf(record.relationEnum.englishLabel) }
    var returnRemarks by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Mark Student Returned to School", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text("विद्यार्थी की विद्यालय वापसी दर्ज करें", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("${record.studentName} (Class ${record.className}-${record.section})", fontWeight = FontWeight.Bold)
                        Text(
                            text = "Left at ${record.departureTimeLabel} with ${record.collectorName} (${record.relationEnum.englishLabel})",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                OutlinedTextField(
                    value = returnTimeLabel,
                    onValueChange = { if (canEditTime) returnTimeLabel = it },
                    enabled = canEditTime,
                    label = { Text(if (canEditTime) "Return Time (IST - Editable)" else "Return Time (Auto-Captured IST)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = returnedByName,
                    onValueChange = { returnedByName = it },
                    label = { Text("Person Who Brought Student Back *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("early_return_person_name")
                )
                OutlinedTextField(
                    value = returnedByRelation,
                    onValueChange = { returnedByRelation = it },
                    label = { Text("Relationship (Father / Mother / Guardian)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = returnRemarks,
                    onValueChange = { returnRemarks = it },
                    label = { Text("Return Remarks (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val check = EarlyDepartureEngine.validateReturn(
                        departure = record,
                        returnTimeMillis = nowMillis,
                        returnedByPersonName = returnedByName
                    )
                    if (!check.isValid) {
                        errorMsg = check.errorMessage
                    } else {
                        onConfirmReturn(
                            record.dateIso,
                            nowMillis,
                            returnTimeLabel,
                            returnedByName.trim(),
                            returnedByRelation.trim(),
                            returnRemarks.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("early_return_confirm_btn")
            ) {
                Text("Confirm Return")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminEarlyDepartureCorrectionDialog(
    record: StudentEarlyDepartureRecord,
    onDismiss: () -> Unit,
    onSaveCorrection: (
        newDepartureTimeLabel: String,
        newReason: EarlyDepartureReason,
        newReasonDetail: String,
        newCollectorName: String,
        newCollectorMobile: String,
        newRemarks: String,
        correctionReason: String
    ) -> Unit
) {
    var timeLabel by remember { mutableStateOf(record.departureTimeLabel) }
    var reason by remember { mutableStateOf(record.reasonEnum) }
    var reasonDetail by remember { mutableStateOf(record.reasonDetail) }
    var collectorName by remember { mutableStateOf(record.collectorName) }
    var collectorMobile by remember { mutableStateOf(record.collectorMobile) }
    var remarks by remember { mutableStateOf(record.remarks) }
    var correctionReason by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Audited Principal/Admin Correction", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${record.studentName} (${record.className}-${record.section}) • ${DailyAttendanceRegisterEngine.formatDateDdMmYyyy(record.dateIso)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = timeLabel,
                    onValueChange = { timeLabel = it },
                    label = { Text("Departure Time (IST)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    EarlyDepartureReason.entries.forEach { r ->
                        FilterChip(
                            selected = reason == r,
                            onClick = { reason = r },
                            label = { Text(r.englishLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = reasonDetail,
                    onValueChange = { reasonDetail = it },
                    label = { Text("Reason Detail") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = collectorName,
                    onValueChange = { collectorName = it },
                    label = { Text("Collecting Person Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = collectorMobile,
                    onValueChange = { collectorMobile = it },
                    label = { Text("Collecting Person Mobile") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = correctionReason,
                    onValueChange = { correctionReason = it },
                    label = { Text("Mandatory Audit Reason for Correction *") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (correctionReason.trim().length < 4) {
                        errorMsg = "Please enter an audit reason (minimum 4 characters)."
                    } else {
                        onSaveCorrection(timeLabel, reason, reasonDetail, collectorName, collectorMobile, remarks, correctionReason)
                    }
                }
            ) { Text("Save Audited Correction") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/**
 * Optional post-save dialog letting the teacher/Principal explicitly open WhatsApp or SMS
 * to inform the parent (never fakes automatic delivery).
 */
@Composable
fun EarlyDepartureShareParentDialog(
    record: StudentEarlyDepartureRecord,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val msg = remember(record) {
        "Sardar Vallabhbhai Patel Sandipani Vidyalaya: ${record.studentName} (Class ${record.className}-${record.section}) left school on ${DailyAttendanceRegisterEngine.formatDateDdMmYyyy(record.dateIso)} at ${record.departureTimeLabel} IST with ${record.collectorName} (${record.relationEnum.englishLabel}). Reason: ${record.displayReason}. Daily attendance remains PRESENT."
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Notify Parent (Optional)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "An in-app parent portal notification has already been recorded. You may optionally open WhatsApp or SMS to send an external message:",
                    style = MaterialTheme.typography.bodySmall
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(msg, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(8.dp))
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        val digits = record.collectorMobile.filter { it.isDigit() }.takeLast(10)
                        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits")).apply {
                            putExtra("sms_body", msg)
                        }
                        runCatching { context.startActivity(smsIntent) }
                        onDismiss()
                    }
                ) { Text("SMS") }
                Button(
                    onClick = {
                        val digits = record.collectorMobile.filter { it.isDigit() }.takeLast(10)
                        val waUri = Uri.parse("https://wa.me/91$digits?text=${Uri.encode(msg)}")
                        val waIntent = Intent(Intent.ACTION_VIEW, waUri)
                        runCatching { context.startActivity(waIntent) }
                        onDismiss()
                    }
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("WhatsApp")
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
