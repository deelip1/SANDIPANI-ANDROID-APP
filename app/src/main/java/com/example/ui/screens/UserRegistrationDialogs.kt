package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.RegisteredUser
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StaffRole
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.SaffronGold
import com.example.util.BundledTeacherStaffProvisioner
import com.example.util.CommunicationAndLocationHelper
import com.example.util.PasswordSecurityHelper
import com.example.util.PasswordStrengthLevel

val REGISTRABLE_ROLES = listOf(
    StaffRole.TEACHER,
    StaffRole.ADMIN,
    StaffRole.BUS_STAFF,
    StaffRole.BUS_INCHARGE,
    StaffRole.DRIVER,
    StaffRole.CONDUCTOR,
    StaffRole.STAFF,
    StaffRole.STUDENT,
    StaffRole.PARENT
)

data class IssuedCredentialSlip(
    val userId: String,
    val fullName: String,
    val email: String,
    val mobileNumber: String,
    val roleLabel: String,
    val plainPassword: String,
    val isPasswordReset: Boolean = false
) {
    fun toShareText(schoolName: String = SCHOOL_FULL_NAME_HI): String = buildString {
        appendLine("🔐 $schoolName")
        appendLine(if (isPasswordReset) "नया पासवर्ड विवरण (Password Reset)" else "सुरक्षित लॉगिन विवरण (Login Credentials)")
        appendLine("━━━━━━━━━━━━━━━━━━")
        appendLine("नाम: $fullName")
        appendLine("भूमिका: $roleLabel")
        appendLine("यूनिक यूज़र ID: $userId")
        if (email.isNotBlank()) appendLine("लॉगिन ईमेल: $email")
        appendLine("पासवर्ड: $plainPassword")
        appendLine("━━━━━━━━━━━━━━━━━━")
        append("कृपया इस पासवर्ड को सुरक्षित रखें और ऐप में यूज़र ID या ईमेल व पासवर्ड से लॉगिन करें।")
    }
}

@Composable
fun CredentialSlipDialog(
    slip: IssuedCredentialSlip,
    schoolName: String,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val shareText = remember(slip, schoolName) { slip.toShareText(schoolName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = EmeraldPresent,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = if (slip.isPasswordReset) "पासवर्ड रीसेट सफल" else "खाता सफलतापूर्वक पंजीकृत!",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "सुरक्षा के कारण पासवर्ड केवल अभी दिखाया जा रहा है (Firestore में केवल एन्क्रिप्टेड हैश सेव है)। कृपया विवरण कॉपी या WhatsApp पर साझा करें:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = EmeraldPresentContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("issued_credential_slip_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CredentialLine("नाम (Name)", slip.fullName)
                        CredentialLine("भूमिका (Role)", slip.roleLabel)
                        CredentialLine("यूनिक यूज़र ID", slip.userId, highlight = true)
                        if (slip.email.isNotBlank()) {
                            CredentialLine("लॉगिन ईमेल", slip.email)
                        }
                        CredentialLine("पासवर्ड (Password)", slip.plainPassword, highlight = true)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("School Credentials", shareText))
                            onShowMessage("यूज़र ID व पासवर्ड विवरण कॉपी किया गया।")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("copy_credentials_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("कॉपी करें")
                    }
                    Button(
                        onClick = {
                            val result = if (slip.mobileNumber.isNotBlank()) {
                                CommunicationAndLocationHelper.openWhatsAppChat(context, slip.mobileNumber, shareText)
                            } else {
                                CommunicationAndLocationHelper.shareTextToWhatsAppGroup(context, shareText)
                            }
                            result.onFailure {
                                onShowMessage(it.localizedMessage ?: "WhatsApp शेयर उपलब्ध नहीं है।")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_credentials_whatsapp_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("WhatsApp")
                    }
                }
                if (slip.email.isNotBlank()) {
                    Button(
                        onClick = {
                            BundledTeacherStaffProvisioner.openRegistrationEmailForSlip(
                                context = context,
                                fullName = slip.fullName,
                                email = slip.email,
                                userId = slip.userId,
                                plainPassword = slip.plainPassword,
                                roleLabel = slip.roleLabel,
                                isPasswordReset = slip.isPasswordReset,
                                schoolNameHi = schoolName
                            ).onSuccess {
                                onShowMessage("${slip.email} पर पंजीकरण ईमेल तैयार किया गया।")
                            }.onFailure { err ->
                                onShowMessage(err.localizedMessage ?: "ईमेल ऐप खुलने में त्रुटि हुई।")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("send_credentials_email_button")
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("पंजीकरण ईमेल भेजें (Send Email)")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_credential_slip_button")
            ) {
                Text("पूर्ण (Done)")
            }
        }
    )
}

@Composable
private fun CredentialLine(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (highlight) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun ResetPasswordDialog(
    user: RegisteredUser,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmReset: (newPlainPassword: String) -> Unit
) {
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val strength = remember(newPassword) {
        PasswordSecurityHelper.validatePasswordStrength(newPassword)
    }
    val passwordsMatch = newPassword.isNotEmpty() && newPassword == confirmPassword

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("पासवर्ड रीसेट — ${user.userId}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${user.fullName} (${user.staffRole.hindiLabel}) के लिए नया सुरक्षित पासवर्ड सेट करें:",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(
                    onClick = {
                        val generated = PasswordSecurityHelper.generateSecurePassword(10)
                        newPassword = generated
                        confirmPassword = generated
                        showPassword = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reset_auto_generate_password_button")
                ) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("मजबूत पासवर्ड स्वतः बनाएं (Auto-Generate)")
                }
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("नया पासवर्ड *") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "पासवर्ड दिखाएँ / छिपाएँ"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reset_password_input")
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("पासवर्ड की पुष्टि करें *") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    isError = confirmPassword.isNotEmpty() && !passwordsMatch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reset_confirm_password_input")
                )
                if (newPassword.isNotEmpty()) {
                    val color = when (strength.level) {
                        PasswordStrengthLevel.STRONG -> EmeraldPresent
                        PasswordStrengthLevel.MEDIUM -> SaffronGold
                        PasswordStrengthLevel.WEAK -> CrimsonAbsent
                    }
                    Text(
                        text = "${strength.level.hindiLabel}: ${strength.message}",
                        style = MaterialTheme.typography.labelSmall,
                        color = color
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmReset(newPassword) },
                enabled = !isBusy && strength.isValid && passwordsMatch,
                modifier = Modifier.testTag("confirm_reset_password_button")
            ) {
                Text("पासवर्ड अपडेट करें")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें") }
        }
    )
}

@Composable
fun EditRegisteredUserDialog(
    user: RegisteredUser,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        fullName: String,
        email: String,
        mobile: String,
        role: StaffRole,
        designation: String,
        assignedClass: String,
        assignedSection: String,
        busRouteNo: String,
        active: Boolean
    ) -> Unit
) {
    var fullName by remember(user) { mutableStateOf(user.fullName) }
    var email by remember(user) { mutableStateOf(user.email) }
    var mobile by remember(user) { mutableStateOf(user.mobileNumber) }
    var role by remember(user) { mutableStateOf(user.staffRole) }
    var designation by remember(user) { mutableStateOf(user.designation) }
    var assignedClass by remember(user) { mutableStateOf(user.assignedClass) }
    var assignedSection by remember(user) { mutableStateOf(user.assignedSection) }
    var busRouteNo by remember(user) { mutableStateOf(user.busRouteNo) }
    var active by remember(user) { mutableStateOf(user.active) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("यूज़र विवरण एडिट — ${user.userId}", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("पूरा नाम *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("लॉगिन ईमेल (Email Login)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("मोबाइल नंबर") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("भूमिका (Role)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(REGISTRABLE_ROLES) { option ->
                        FilterChip(
                            selected = role == option,
                            onClick = { role = option },
                            label = { Text(option.englishLabel) }
                        )
                    }
                }
                OutlinedTextField(
                    value = designation,
                    onValueChange = { designation = it },
                    label = { Text("पदनाम / विषय") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = assignedClass,
                        onValueChange = { assignedClass = it },
                        label = { Text("कक्षा") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = assignedSection,
                        onValueChange = { assignedSection = it },
                        label = { Text("सेक्शन") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = busRouteNo,
                    onValueChange = { busRouteNo = it },
                    label = { Text("बस रूट नं. (वैकल्पिक)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (active) "खाता सक्रिय (Active)" else "खाता निष्क्रिय (Disabled)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(fullName, email, mobile, role, designation, assignedClass, assignedSection, busRouteNo, active)
                },
                enabled = !isBusy && fullName.isNotBlank()
            ) {
                Text("सेव करें")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें") }
        }
    )
}

/**
 * Reusable User ID / Email + Password login switcher dialog for shared school desktops/tablets
 * or instant credential verification inside an authenticated school workspace.
 */
@Composable
fun UserCredentialLoginDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onVerifyCredentials: (identifier: String, password: String, onResult: (Boolean, String) -> Unit) -> Unit
) {
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var feedbackError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Login, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("यूज़र ID / ईमेल लॉगिन स्विच", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "अपना यूनिक शिक्षक/यूज़र ID (जैसे TCH-1001) या पंजीकृत ईमेल और पासवर्ड दर्ज करें:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = identifier,
                    onValueChange = {
                        identifier = it
                        feedbackError = null
                    },
                    label = { Text("यूनिक यूज़र ID या ईमेल") },
                    placeholder = { Text("TCH-1001 या teacher@gmail.com") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("switch_login_identifier_input")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        feedbackError = null
                    },
                    label = { Text("पासवर्ड (Password)") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "पासवर्ड दिखाएँ / छिपाएँ"
                            )
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("switch_login_password_input")
                )
                if (!feedbackError.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = feedbackError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    feedbackError = null
                    onVerifyCredentials(identifier, password) { ok, msg ->
                        if (ok) {
                            onDismiss()
                        } else {
                            feedbackError = msg
                        }
                    }
                },
                enabled = !isBusy && identifier.isNotBlank() && password.isNotEmpty(),
                modifier = Modifier.testTag("confirm_switch_login_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text("सत्यापित करें")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें") }
        }
    )
}
