package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountStatus
import com.example.data.model.RegistrationMessages
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.TeacherRegistration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountStatusGateScreen(
    status: AccountStatus,
    registration: TeacherRegistration?,
    schoolName: String,
    isBusy: Boolean,
    onRefreshStatus: () -> Unit,
    onReRegister: (() -> Unit)? = null,
    onSignOut: () -> Unit,
    currentZoomLabel: String? = null,
    onOpenZoomDialog: (() -> Unit)? = null
) {
    val isPending = status == AccountStatus.PENDING_APPROVAL
    val isRejected = status == AccountStatus.REJECTED

    val accentColor = when (status) {
        AccountStatus.PENDING_APPROVAL -> Color(0xFFD97706)
        AccountStatus.REJECTED -> MaterialTheme.colorScheme.error
        AccountStatus.INACTIVE -> Color(0xFF64748B)
        AccountStatus.APPROVED -> Color(0xFF15803D)
    }

    val statusIcon = when (status) {
        AccountStatus.PENDING_APPROVAL -> Icons.Default.HourglassTop
        AccountStatus.REJECTED -> Icons.Default.Cancel
        else -> Icons.Default.Block
    }

    val titleHi = when (status) {
        AccountStatus.PENDING_APPROVAL -> "खाता अनुमोदन लंबित है (Approval Pending)"
        AccountStatus.REJECTED -> "पंजीयन अस्वीकृत (Registration Rejected)"
        AccountStatus.INACTIVE -> "खाता निष्क्रिय है (Account Disabled)"
        AccountStatus.APPROVED -> "खाता स्वीकृत"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = SCHOOL_FULL_NAME_EN,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                },
                actions = {
                    if (onOpenZoomDialog != null) {
                        IconButton(
                            onClick = onOpenZoomDialog,
                            modifier = Modifier.testTag("account_gate_zoom_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatSize,
                                contentDescription = "ज़ूम स्तर बदलें (${currentZoomLabel ?: "100%"})",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(84.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = status.englishLabel,
                            tint = accentColor,
                            modifier = Modifier.size(46.dp)
                        )
                    }
                }

                Text(
                    text = titleHi,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = accentColor,
                    modifier = Modifier.testTag("account_gate_status_title")
                )

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when {
                            isPending -> {
                                Text(
                                    text = RegistrationMessages.HINDI_SUBMITTED,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                HorizontalDivider()
                                Text(
                                    text = RegistrationMessages.ENGLISH_SUBMITTED,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            isRejected -> {
                                Text(
                                    text = "आपका शिक्षक पंजीयन प्राचार्य / एडमिन द्वारा अस्वीकृत किया गया है। आप अभी विद्यालय डेटा या डैशबोर्ड एक्सेस नहीं कर सकते।",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                val reason = registration?.rejectionReason?.trim().orEmpty()
                                if (reason.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.errorContainer
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = "अस्वीकृति का कारण (Rejection Reason):",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = reason,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "अधिक जानकारी या पुनर्विचार के लिए कृपया विद्यालय के प्राचार्य / एडमिन से संपर्क करें।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            else -> {
                                Text(
                                    text = "आपका खाता वर्तमान में प्राचार्य / एडमिन द्वारा निष्क्रिय (Inactive) किया गया है। कृपया खाता पुनः सक्रिय करने के लिए विद्यालय प्रशासन से संपर्क करें।",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Your account is currently disabled. Please contact the school Principal or Administrator to reactivate access.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (registration != null) {
                    val dateFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                    val regDateText = if (registration.registeredAtMillis > 0L) {
                        dateFmt.format(Date(registration.registeredAtMillis))
                    } else "—"
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.School,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "पंजीयन विवरण (Registration Summary)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            GateDetailRow("नाम (Name)", registration.fullName)
                            GateDetailRow("ईमेल (Email)", registration.email)
                            GateDetailRow("मोबाइल (Mobile)", registration.mobileNumber)
                            GateDetailRow("पदनाम (Designation)", registration.designation)
                            if (registration.requestedSubject.isNotBlank()) {
                                GateDetailRow("विषय (Subject)", registration.requestedSubject)
                            }
                            val roleLabel = "${registration.resolvedRequestedRole.hindiLabel} (${registration.resolvedRequestedRole.englishLabel})"
                            GateDetailRow("अनुरोधित भूमिका (Role)", roleLabel)
                            GateDetailRow("स्थिति (Status)", "${status.hindiLabel} (${status.englishLabel})")
                            GateDetailRow("पंजीयन दिनांक", regDateText)
                        }
                    }
                }

                if ((status == AccountStatus.REJECTED || status == AccountStatus.INACTIVE) && onReRegister != null) {
                    Button(
                        onClick = onReRegister,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("account_gate_reregister_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.HowToReg, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("पुनः पंजीयन करें (Re-Register for Approval)", fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onRefreshStatus,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("account_gate_refresh_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("स्थिति जांचें (Refresh)")
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("account_gate_sign_out_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("लॉगआउट (Sign Out)")
                    }
                }
            }
        }
    }
}

@Composable
private fun GateDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value.ifBlank { "—" },
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}
