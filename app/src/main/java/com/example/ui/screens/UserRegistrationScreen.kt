package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RegisteredUser
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StaffRole
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.PasswordSecurityHelper
import com.example.util.PasswordStrengthLevel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserRegistrationScreen(
    schoolName: String,
    registeredUsers: List<RegisteredUser>,
    isActualPrincipal: Boolean,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onRegisterUser: (
        uniqueUserId: String,
        fullName: String,
        email: String,
        mobile: String,
        role: StaffRole,
        designation: String,
        assignedClass: String,
        assignedSection: String,
        busRouteNo: String,
        plainPassword: String,
        onComplete: (Boolean, RegisteredUser?) -> Unit
    ) -> Unit,
    onUpdateUser: (
        existing: RegisteredUser,
        fullName: String,
        email: String,
        mobile: String,
        role: StaffRole,
        designation: String,
        assignedClass: String,
        assignedSection: String,
        busRouteNo: String,
        active: Boolean,
        onComplete: (Boolean) -> Unit
    ) -> Unit,
    onResetPassword: (RegisteredUser, String, (Boolean) -> Unit) -> Unit,
    onDeleteUser: (RegisteredUser) -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenStaffBatchImport: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    var issuedSlip by remember { mutableStateOf<IssuedCredentialSlip?>(null) }
    var resettingUser by remember { mutableStateOf<RegisteredUser?>(null) }
    var editingUser by remember { mutableStateOf<RegisteredUser?>(null) }
    var deletingUser by remember { mutableStateOf<RegisteredUser?>(null) }

    val existingIds = remember(registeredUsers) {
        registeredUsers.map { it.userId.trim().uppercase() }.toSet()
    }

    issuedSlip?.let { slip ->
        CredentialSlipDialog(
            slip = slip,
            schoolName = schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
            onDismiss = { issuedSlip = null },
            onShowMessage = onShowMessage
        )
    }

    resettingUser?.let { target ->
        ResetPasswordDialog(
            user = target,
            isBusy = isBusy,
            onDismiss = { resettingUser = null },
            onConfirmReset = { newPlainPw ->
                onResetPassword(target, newPlainPw) { ok ->
                    if (ok) {
                        resettingUser = null
                        issuedSlip = IssuedCredentialSlip(
                            userId = target.userId,
                            fullName = target.fullName,
                            email = target.email,
                            mobileNumber = target.mobileNumber,
                            roleLabel = target.staffRole.hindiLabel,
                            plainPassword = newPlainPw,
                            isPasswordReset = true
                        )
                    }
                }
            }
        )
    }

    editingUser?.let { target ->
        EditRegisteredUserDialog(
            user = target,
            isBusy = isBusy,
            onDismiss = { editingUser = null },
            onSave = { name, email, mob, role, desig, cls, sec, bus, active ->
                onUpdateUser(target, name, email, mob, role, desig, cls, sec, bus, active) { ok ->
                    if (ok) editingUser = null
                }
            }
        )
    }

    deletingUser?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingUser = null },
            title = { Text("पंजीकरण हटाएँ?", fontWeight = FontWeight.Bold) },
            text = {
                Text("क्या आप वाकई '${target.fullName} (${target.userId})' का खाता Firestore से हटाना चाहते हैं?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteUser(target)
                        deletingUser = null
                    }
                ) { Text("हटाएँ (Delete)") }
            },
            dismissButton = {
                TextButton(onClick = { deletingUser = null }) { Text("रद्द करें") }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "शिक्षक व यूज़र पंजीकरण (User Registration)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "यूनिक ID + पासवर्ड + ईमेल • Firestore सुरक्षित भंडारण",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("user_registration_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएँ")
                    }
                },
                actions = {
                    if (isActualPrincipal) {
                        TextButton(
                            onClick = onOpenStaffBatchImport,
                            modifier = Modifier.testTag("user_reg_bulk_import_action")
                        ) {
                            Text("Excel इम्पोर्ट", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!isActualPrincipal) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
            ) {
                PermissionLockedBanner(
                    "केवल अधिकृत प्राचार्य / एडमिन ही नए शिक्षक या यूज़र के यूनिक ID व पासवर्ड पंजीकृत कर सकते हैं।"
                )
            }
            return@Scaffold
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWideDesktop = maxWidth >= 860.dp

            if (isWideDesktop) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.48f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RegistrationSummaryStrip(registeredUsers)
                        RegistrationFormCard(
                            existingIds = existingIds,
                            isBusy = isBusy,
                            onRegisterUser = { id, name, email, mob, role, desig, cls, sec, bus, pw, onResetForm ->
                                onRegisterUser(id, name, email, mob, role, desig, cls, sec, bus, pw) { ok, created ->
                                    if (ok && created != null) {
                                        onResetForm()
                                        issuedSlip = IssuedCredentialSlip(
                                            userId = created.userId,
                                            fullName = created.fullName,
                                            email = created.email,
                                            mobileNumber = created.mobileNumber,
                                            roleLabel = created.staffRole.hindiLabel,
                                            plainPassword = pw
                                        )
                                    }
                                }
                            }
                        )
                    }
                    RegisteredUsersDirectoryPane(
                        registeredUsers = registeredUsers,
                        onEdit = { editingUser = it },
                        onResetPassword = { resettingUser = it },
                        onDelete = { deletingUser = it },
                        onShowMessage = onShowMessage,
                        modifier = Modifier.weight(0.52f)
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    TabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("नया पंजीकरण") },
                            modifier = Modifier.testTag("reg_tab_create")
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("पंजीकृत सूची (${registeredUsers.size})") },
                            modifier = Modifier.testTag("reg_tab_directory")
                        )
                    }
                    if (selectedTab == 0) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RegistrationSummaryStrip(registeredUsers)
                            RegistrationFormCard(
                                existingIds = existingIds,
                                isBusy = isBusy,
                                onRegisterUser = { id, name, email, mob, role, desig, cls, sec, bus, pw, onResetForm ->
                                    onRegisterUser(id, name, email, mob, role, desig, cls, sec, bus, pw) { ok, created ->
                                        if (ok && created != null) {
                                            onResetForm()
                                            issuedSlip = IssuedCredentialSlip(
                                                userId = created.userId,
                                                fullName = created.fullName,
                                                email = created.email,
                                                mobileNumber = created.mobileNumber,
                                                roleLabel = created.staffRole.hindiLabel,
                                                plainPassword = pw
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    } else {
                        RegisteredUsersDirectoryPane(
                            registeredUsers = registeredUsers,
                            onEdit = { editingUser = it },
                            onResetPassword = { resettingUser = it },
                            onDelete = { deletingUser = it },
                            onShowMessage = onShowMessage,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RegistrationSummaryStrip(users: List<RegisteredUser>) {
    val teachers = users.count { it.staffRole == StaffRole.TEACHER }
    val crew = users.count { it.staffRole.isTransportCrew }
    val active = users.count { it.active }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatMiniTile("कुल पंजीकृत", "${users.size}", MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f))
        StatMiniTile("शिक्षक", "$teachers", SaffronContainer, Modifier.weight(1f))
        StatMiniTile("बस स्टाफ", "$crew", MaterialTheme.colorScheme.tertiaryContainer, Modifier.weight(1f))
        StatMiniTile("सक्रिय", "$active", EmeraldPresentContainer, Modifier.weight(1f))
    }
}

@Composable
private fun StatMiniTile(
    label: String,
    value: String,
    containerColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RegistrationFormCard(
    existingIds: Set<String>,
    isBusy: Boolean,
    onRegisterUser: (
        uniqueUserId: String,
        fullName: String,
        email: String,
        mobile: String,
        role: StaffRole,
        designation: String,
        assignedClass: String,
        assignedSection: String,
        busRouteNo: String,
        plainPassword: String,
        onResetForm: () -> Unit
    ) -> Unit
) {
    var selectedRole by remember { mutableStateOf(StaffRole.TEACHER) }
    var uniqueUserId by remember(existingIds) {
        mutableStateOf(PasswordSecurityHelper.generateUniqueUserId(StaffRole.TEACHER, existingIds))
    }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var designation by remember { mutableStateOf("") }
    var assignedClass by remember { mutableStateOf("") }
    var assignedSection by remember { mutableStateOf("") }
    var busRouteNo by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val normalizedId = remember(uniqueUserId) { PasswordSecurityHelper.normalizeUserId(uniqueUserId) }
    val idDuplicate = normalizedId in existingIds
    val idValid = PasswordSecurityHelper.isValidUserId(normalizedId) && !idDuplicate
    val emailTrimmed = email.trim()
    val emailValid = emailTrimmed.isNotBlank() && emailTrimmed.contains("@") && emailTrimmed.contains(".")
    val passwordStrength = remember(password) { PasswordSecurityHelper.validatePasswordStrength(password) }
    val passwordsMatch = password.isNotEmpty() && password == confirmPassword
    val canSubmit = !isBusy && idValid && fullName.isNotBlank() && emailValid && passwordStrength.isValid && passwordsMatch

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = "नया शिक्षक / यूज़र खाता पंजीकृत करें",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Firebase Auth UID की आवश्यकता नहीं — यूनिक ID, ईमेल व पासवर्ड सीधे Firestore में सुरक्षित सेव होंगे",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Role chips
            Text(
                text = "भूमिका चुनें (User Role)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(REGISTRABLE_ROLES) { role ->
                    FilterChip(
                        selected = selectedRole == role,
                        onClick = {
                            selectedRole = role
                            uniqueUserId = PasswordSecurityHelper.generateUniqueUserId(role, existingIds)
                        },
                        label = { Text(role.hindiLabel) },
                        modifier = Modifier.testTag("reg_role_chip_${role.name}")
                    )
                }
            }

            // Unique Teacher / User ID with Auto-Generate button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = uniqueUserId,
                    onValueChange = { uniqueUserId = it.uppercase() },
                    label = { Text("यूनिक शिक्षक / यूज़र ID *") },
                    placeholder = { Text("TCH-1001") },
                    leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                    singleLine = true,
                    isError = uniqueUserId.isNotBlank() && !idValid,
                    supportingText = {
                        when {
                            idDuplicate -> Text("यह ID पहले से मौजूद है — दूसरा चुनें", color = CrimsonAbsent)
                            uniqueUserId.isNotBlank() && !idValid -> Text("4–32 अक्षर (A-Z, 0-9, -) दर्ज करें", color = CrimsonAbsent)
                            else -> Text("लॉगिन और बस रूट असाइनमेंट हेतु यही ID उपयोग होगी")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reg_unique_user_id_input")
                )
                IconButton(
                    onClick = {
                        uniqueUserId = PasswordSecurityHelper.generateUniqueUserId(selectedRole, existingIds)
                    },
                    modifier = Modifier.testTag("reg_refresh_unique_id_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "नया यूनिक ID बनाएँ")
                }
            }

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("पूरा नाम (Full Name) *") },
                placeholder = { Text("जैसे: श्री राजेश शर्मा") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reg_full_name_input")
            )

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("लॉगिन ईमेल (Email for Login) *") },
                placeholder = { Text("teacher@gmail.com") },
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                isError = email.isNotBlank() && !emailValid,
                supportingText = {
                    Text("ईमेल + पासवर्ड तथा Google ईमेल लॉगिन — दोनों के लिए उपयोगी")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reg_email_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("मोबाइल नं.") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reg_mobile_input")
                )
                OutlinedTextField(
                    value = designation,
                    onValueChange = { designation = it },
                    label = { Text("पदनाम / विषय") },
                    placeholder = { Text("गणित शिक्षक") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reg_designation_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = assignedClass,
                    onValueChange = { assignedClass = it },
                    label = { Text("कक्षा") },
                    placeholder = { Text("8") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = assignedSection,
                    onValueChange = { assignedSection = it },
                    label = { Text("सेक्शन") },
                    placeholder = { Text("A") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = busRouteNo,
                    onValueChange = { busRouteNo = it },
                    label = { Text("बस रूट") },
                    placeholder = { Text("Route 1") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider()

            // Secure Password Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "सुरक्षित पासवर्ड सेट करें (Credentials)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedButton(
                    onClick = {
                        val generated = PasswordSecurityHelper.generateSecurePassword(10)
                        password = generated
                        confirmPassword = generated
                        showPassword = true
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("reg_auto_generate_password_button")
                ) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("स्वतः पासवर्ड", style = MaterialTheme.typography.labelMedium)
                }
            }

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("पासवर्ड (न्यूनतम 8 अक्षर + अंक) *") },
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
                    .testTag("reg_password_input")
            )

            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = { Text("पासवर्ड पुनः दर्ज करें (Confirm Password) *") },
                leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                isError = confirmPassword.isNotEmpty() && !passwordsMatch,
                supportingText = if (confirmPassword.isNotEmpty() && !passwordsMatch) {
                    { Text("दोनों पासवर्ड मेल नहीं खा रहे हैं।", color = CrimsonAbsent) }
                } else null,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reg_confirm_password_input")
            )

            if (password.isNotEmpty()) {
                val progress = when (passwordStrength.level) {
                    PasswordStrengthLevel.WEAK -> 0.33f
                    PasswordStrengthLevel.MEDIUM -> 0.66f
                    PasswordStrengthLevel.STRONG -> 1f
                }
                val strengthColor = when (passwordStrength.level) {
                    PasswordStrengthLevel.WEAK -> CrimsonAbsent
                    PasswordStrengthLevel.MEDIUM -> SaffronGold
                    PasswordStrengthLevel.STRONG -> EmeraldPresent
                }
                LinearProgressIndicator(
                    progress = { progress },
                    color = strengthColor,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "${passwordStrength.level.hindiLabel} — ${passwordStrength.message}",
                    style = MaterialTheme.typography.labelSmall,
                    color = strengthColor
                )
            }

            Surface(
                color = EmeraldPresentContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = EmeraldPresent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "पासवर्ड सादे टेक्स्ट में सेव नहीं होता — प्रत्येक यूज़र के लिए रैंडम सॉल्ट के साथ PBKDF2-SHA256 हैश Firestore में सुरक्षित रखा जाता है।",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            Button(
                onClick = {
                    val pwToRegister = password
                    onRegisterUser(
                        normalizedId,
                        fullName,
                        emailTrimmed,
                        mobile,
                        selectedRole,
                        designation,
                        assignedClass,
                        assignedSection,
                        busRouteNo,
                        pwToRegister
                    ) {
                        fullName = ""
                        email = ""
                        mobile = ""
                        designation = ""
                        assignedClass = ""
                        assignedSection = ""
                        busRouteNo = ""
                        password = ""
                        confirmPassword = ""
                        uniqueUserId = PasswordSecurityHelper.generateUniqueUserId(
                            selectedRole,
                            existingIds + normalizedId
                        )
                    }
                },
                enabled = canSubmit,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("reg_submit_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                } else {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text("सुरक्षित पंजीकरण करें (Register User in Firestore)", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RegisteredUsersDirectoryPane(
    registeredUsers: List<RegisteredUser>,
    onEdit: (RegisteredUser) -> Unit,
    onResetPassword: (RegisteredUser) -> Unit,
    onDelete: (RegisteredUser) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var roleFilter by remember { mutableStateOf<StaffRole?>(null) }

    val filtered = remember(registeredUsers, searchQuery, roleFilter) {
        val q = searchQuery.trim().lowercase()
        registeredUsers.filter { user ->
            val roleMatch = roleFilter == null || user.staffRole == roleFilter
            val queryMatch = q.isBlank() ||
                user.userId.lowercase().contains(q) ||
                user.fullName.lowercase().contains(q) ||
                user.email.lowercase().contains(q) ||
                user.mobileNumber.contains(q) ||
                user.assignedClass.lowercase().contains(q) ||
                user.busRouteNo.lowercase().contains(q)
            roleMatch && queryMatch
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("यूनिक ID, नाम, ईमेल या मोबाइल से खोजें") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reg_directory_search_input")
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                FilterChip(
                    selected = roleFilter == null,
                    onClick = { roleFilter = null },
                    label = { Text("सभी (${registeredUsers.size})") }
                )
            }
            items(REGISTRABLE_ROLES) { role ->
                val count = registeredUsers.count { it.staffRole == role }
                if (count > 0 || role == StaffRole.TEACHER) {
                    FilterChip(
                        selected = roleFilter == role,
                        onClick = { roleFilter = if (roleFilter == role) null else role },
                        label = { Text("${role.englishLabel} ($count)") }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Badge,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = if (registeredUsers.isEmpty()) "अभी कोई शिक्षक या यूज़र पंजीकृत नहीं है" else "खोज के अनुसार कोई रिकॉर्ड नहीं मिला",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "नया पंजीकरण फॉर्म भरकर प्रत्येक शिक्षक को यूनिक ID (जैसे TCH-1001), ईमेल व पासवर्ड प्रदान करें।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filtered, key = { it.userId }) { user ->
                    RegisteredUserCard(
                        user = user,
                        onCopyId = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Unique User ID", user.userId))
                            onShowMessage("यूनिक यूज़र ID (${user.userId}) कॉपी की गई।")
                        },
                        onEdit = { onEdit(user) },
                        onResetPassword = { onResetPassword(user) },
                        onDelete = { onDelete(user) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RegisteredUserCard(
    user: RegisteredUser,
    onCopyId: () -> Unit,
    onEdit: () -> Unit,
    onResetPassword: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("registered_user_card_${user.userId}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (user.active) MaterialTheme.colorScheme.outlineVariant else CrimsonAbsent.copy(alpha = 0.4f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = user.userId,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = if (user.active) EmeraldPresentContainer else MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (user.active) "सक्रिय" else "निष्क्रिय",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (user.active) EmeraldPresent else CrimsonAbsent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
                IconButton(onClick = onCopyId, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "यूनिक ID कॉपी करें", modifier = Modifier.size(18.dp))
                }
            }

            Text(
                text = user.fullName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = buildString {
                    append(user.staffRole.hindiLabel)
                    if (user.designation.isNotBlank() && user.designation != user.staffRole.hindiLabel) {
                        append(" • ${user.designation}")
                    }
                    if (user.assignedClass.isNotBlank()) {
                        append(" • कक्षा ${user.assignedClass}")
                        if (user.assignedSection.isNotBlank()) append("-${user.assignedSection}")
                    }
                    if (user.busRouteNo.isNotBlank()) {
                        append(" • बस ${user.busRouteNo}")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (user.email.isNotBlank() || user.mobileNumber.isNotBlank()) {
                Text(
                    text = listOfNotNull(
                        user.email.takeIf { it.isNotBlank() }?.let { "📧 $it" },
                        user.mobileNumber.takeIf { it.isNotBlank() }?.let { "📞 $it" }
                    ).joinToString("   "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onResetPassword,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reset_pw_btn_${user.userId}")
                ) {
                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("पासवर्ड रीसेट", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onEdit,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("edit_user_btn_${user.userId}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("एडिट", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_user_btn_${user.userId}")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "यूज़र हटाएँ", tint = CrimsonAbsent)
                }
            }
        }
    }
}
