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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.DEFAULT_SCHOOL_ID
import com.example.data.model.RegistrationMessages
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.StaffRole
import com.example.util.TestLabRegistrationDetector

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.RadioButton

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TeacherSelfRegistrationScreen(
    centralSchoolOwnerId: String,
    schoolName: String,
    schoolNameEn: String,
    signedInEmail: String,
    signedInDisplayName: String,
    isBusy: Boolean,
    errorMessage: String?,
    onSubmitRegistration: (
        fullName: String,
        email: String,
        mobileNumber: String,
        password: String,
        designation: String,
        employeeId: String,
        requestedRole: StaffRole,
        requestedSubject: String,
        requestedClass: String,
        requestedSection: String,
        requestedClasses: List<String>,
        requestedSections: List<String>,
        requestedSubjects: List<String>,
        requestedAcademicSession: String,
        requestedIsClassTeacher: Boolean,
        requestedClassTeacherClass: String,
        requestedClassTeacherSection: String,
        onResult: (Boolean, String?) -> Unit
    ) -> Unit,
    onRefreshStatus: () -> Unit,
    onSignOut: () -> Unit,
    currentZoomLabel: String? = null,
    onOpenZoomDialog: (() -> Unit)? = null
) {
    var fullName by remember(signedInDisplayName) { mutableStateOf(signedInDisplayName) }
    var email by remember(signedInEmail) { mutableStateOf(signedInEmail) }
    var mobileNumber by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var requestedRole by remember { mutableStateOf(StaffRole.TEACHER) }
    var designation by remember { mutableStateOf("Teacher") }
    var employeeId by remember { mutableStateOf("") }
    var requestedSubject by remember { mutableStateOf("") }
    var academicSession by remember { mutableStateOf("2026-27") }
    var selectedClasses by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedSections by remember { mutableStateOf<Set<String>>(setOf("A")) }
    var isClassTeacher by remember { mutableStateOf(false) }
    var classTeacherClass by remember { mutableStateOf("") }
    var classTeacherSection by remember { mutableStateOf("A") }
    var ctClassDropdownOpen by remember { mutableStateOf(false) }
    var ctSectionDropdownOpen by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var submittedSuccessfully by remember { mutableStateOf(false) }

    val hasCentralSchool = centralSchoolOwnerId.isNotBlank()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "शिक्षक पंजीयन (Teacher Registration)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = schoolNameEn.ifBlank { SCHOOL_FULL_NAME_EN },
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                },
                actions = {
                    if (onOpenZoomDialog != null) {
                        IconButton(
                            onClick = onOpenZoomDialog,
                            modifier = Modifier.testTag("registration_zoom_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FormatSize,
                                contentDescription = "ऐप ज़ूम स्तर (${currentZoomLabel ?: "100%"}) / App Zoom"
                            )
                        }
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("registration_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "लॉगआउट / Sign Out"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // School Identity Header Banner
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.tertiary
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.School,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = schoolNameEn.ifBlank { SCHOOL_FULL_NAME_EN },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Security,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "भूमिका-आधारित पंजीयन • प्राचार्य/एडमिन अनुमोदन एवं अंतिम भूमिका सत्यापन अनिवार्य",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                if (submittedSuccessfully) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Registration Submitted",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(56.dp)
                            )
                            Text(
                                text = "पंजीयन सफलतापूर्वक सबमिट हुआ!",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = RegistrationMessages.HINDI_SUBMITTED,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = RegistrationMessages.ENGLISH_SUBMITTED,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                            Button(
                                onClick = onRefreshStatus,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("registration_check_status_button")
                            ) {
                                Text("अनुमोदन स्थिति देखें (Check Approval Status)")
                            }
                        }
                    }
                } else if (!hasCentralSchool) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "केंद्रीय विद्यालय डेटाबेस प्रारंभ नहीं हुआ है (Central School Not Yet Initialized)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "कृपया प्राचार्य / एडमिन से अनुरोध करें कि वे पहले एक बार ऐप में साइन-इन करें ताकि केंद्रीय विद्यालय निर्देशिका (Central School Database) सक्रिय हो सके। इसके बाद आप पुनः प्रयास करें।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onRefreshStatus,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("पुनः जांचें (Retry)")
                                }
                                OutlinedButton(
                                    onClick = onSignOut,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("लॉगआउट")
                                }
                            }
                        }
                    }
                } else {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "नया शिक्षक पंजीयन फॉर्म (New Teacher Registration)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "पंजीयन के बाद आपका खाता 'PENDING APPROVAL' स्थिति में प्राचार्य/एडमिन के पास भेजा जाएगा। स्वीकृति मिलने के बाद ही आप विद्यालय डेटा और शिक्षक डैशबोर्ड देख सकेंगे।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it; localError = null },
                                label = { Text("पूरा नाम (Full Name) *") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reg_full_name_input")
                            )

                            OutlinedTextField(
                                value = email,
                                onValueChange = { if (signedInEmail.isBlank()) email = it; localError = null },
                                readOnly = signedInEmail.isNotBlank(),
                                label = { Text("ईमेल पता (Email Address) *") },
                                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                supportingText = {
                                    if (signedInEmail.isNotBlank()) {
                                        Text("सत्यापित Google खाता ईमेल स्वतः लिंक किया गया है।")
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reg_email_input")
                            )

                            OutlinedTextField(
                                value = mobileNumber,
                                onValueChange = { mobileNumber = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15); localError = null },
                                label = { Text("मोबाइल नंबर (Mobile Number) *") },
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reg_mobile_input")
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it; localError = null },
                                label = { Text("पासवर्ड (Password — कम से कम 6 अक्षर) *") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = "पासवर्ड दिखाएं/छिपाएं"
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
                                onValueChange = { confirmPassword = it; localError = null },
                                label = { Text("पासवर्ड की पुष्टि करें (Confirm Password) *") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reg_confirm_password_input")
                            )

                            // Role-Based Registration Selector (non-privileged roles only; Admin/Principal verifies final role)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "अपनी भूमिका चुनें (Select Requested Role) *",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "प्राचार्य/एडमिन अनुमोदन के समय आपकी भूमिका सत्यापित या संशोधित कर सकते हैं। (Admin/Principal verifies final role on approval.)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        StaffRole.SELF_REGISTERABLE_ROLES.forEach { roleOption ->
                                            val isSelected = requestedRole == roleOption
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = {
                                                    requestedRole = roleOption
                                                    if (designation.isBlank() || StaffRole.SELF_REGISTERABLE_ROLES.any {
                                                            it.englishLabel.equals(designation, ignoreCase = true)
                                                        }
                                                    ) {
                                                        designation = roleOption.englishLabel
                                                    }
                                                },
                                                label = {
                                                    Text(
                                                        text = "${roleOption.hindiLabel} (${roleOption.englishLabel})",
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                },
                                                modifier = Modifier.testTag("reg_role_chip_${roleOption.name}")
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = designation,
                                onValueChange = { designation = it; localError = null },
                                label = { Text("पदनाम (Designation) *") },
                                placeholder = { Text("उदा. उच्च माध्यमिक शिक्षक / Bus Conductor") },
                                leadingIcon = { Icon(Icons.Default.Work, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reg_designation_input")
                            )

                            OutlinedTextField(
                                value = employeeId,
                                onValueChange = { employeeId = it.take(40) },
                                label = { Text("कर्मचारी आईडी (Employee ID — वैकल्पिक / Optional)") },
                                leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reg_employee_id_input")
                            )

                            OutlinedTextField(
                                value = requestedSubject,
                                onValueChange = { requestedSubject = it.take(120) },
                                label = { Text("विषय (Subject(s) — कॉमा से अलग करें)") },
                                placeholder = { Text("उदा. English, Mathematics, Science") },
                                leadingIcon = { Icon(Icons.Default.Book, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reg_subject_input")
                            )

                            OutlinedTextField(
                                value = academicSession,
                                onValueChange = { academicSession = it.take(20) },
                                label = { Text("शैक्षणिक सत्र (Academic Session)") },
                                placeholder = { Text("2026-27") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reg_academic_session_input")
                            )

                            // Multi-select Classes (checkboxes / chips)
                            Text(
                                text = "पढ़ाई जाने वाली कक्षाएँ चुनें (Select Multiple Classes):",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SCHOOL_CLASSES.forEach { cls ->
                                    val checked = cls in selectedClasses
                                    FilterChip(
                                        selected = checked,
                                        onClick = {
                                            selectedClasses = if (checked) selectedClasses - cls else selectedClasses + cls
                                        },
                                        label = { Text("Class $cls") },
                                        leadingIcon = {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        modifier = Modifier.testTag("reg_class_chip_$cls")
                                    )
                                }
                            }

                            // Multi-select Sections (checkboxes / chips)
                            Text(
                                text = "सेक्शन चुनें (Select Multiple Sections):",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SCHOOL_SECTIONS.forEach { sec ->
                                    val checked = sec in selectedSections
                                    FilterChip(
                                        selected = checked,
                                        onClick = {
                                            selectedSections = if (checked) selectedSections - sec else selectedSections + sec
                                        },
                                        label = { Text("Section $sec") },
                                        leadingIcon = {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        modifier = Modifier.testTag("reg_section_chip_$sec")
                                    )
                                }
                            }

                            // Class Teacher Identification (Yes / No)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "क्या आप कक्षा शिक्षक (Class Teacher) हैं? (Are you a Class Teacher?)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            RadioButton(
                                                selected = isClassTeacher,
                                                onClick = { isClassTeacher = true },
                                                modifier = Modifier.testTag("reg_is_class_teacher_yes")
                                            )
                                            Text("हाँ (Yes)")
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            RadioButton(
                                                selected = !isClassTeacher,
                                                onClick = { isClassTeacher = false },
                                                modifier = Modifier.testTag("reg_is_class_teacher_no")
                                            )
                                            Text("नहीं (No — Subject Teacher)")
                                        }
                                    }

                                    if (isClassTeacher) {
                                        Text(
                                            text = "कृपया अपनी सटीक कक्षा शिक्षक कक्षा और सेक्शन चुनें (प्राचार्य अनुमोदन उपरांत सक्रिय):",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            ExposedDropdownMenuBox(
                                                expanded = ctClassDropdownOpen,
                                                onExpandedChange = { ctClassDropdownOpen = it },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                OutlinedTextField(
                                                    value = classTeacherClass.ifBlank { "कक्षा चुनें *" },
                                                    onValueChange = {},
                                                    readOnly = true,
                                                    label = { Text("Class Teacher कक्षा *") },
                                                    leadingIcon = { Icon(Icons.Default.Class, contentDescription = null) },
                                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(ctClassDropdownOpen) },
                                                    modifier = Modifier
                                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                                        .fillMaxWidth()
                                                        .testTag("reg_ct_class_dropdown")
                                                )
                                                ExposedDropdownMenu(
                                                    expanded = ctClassDropdownOpen,
                                                    onDismissRequest = { ctClassDropdownOpen = false }
                                                ) {
                                                    SCHOOL_CLASSES.forEach { cls ->
                                                        DropdownMenuItem(
                                                            text = { Text("कक्षा $cls") },
                                                            onClick = {
                                                                classTeacherClass = cls
                                                                selectedClasses = selectedClasses + cls
                                                                ctClassDropdownOpen = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }

                                            ExposedDropdownMenuBox(
                                                expanded = ctSectionDropdownOpen,
                                                onExpandedChange = { ctSectionDropdownOpen = it },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                OutlinedTextField(
                                                    value = classTeacherSection.ifBlank { "सेक्शन *" },
                                                    onValueChange = {},
                                                    readOnly = true,
                                                    label = { Text("Class Teacher सेक्शन *") },
                                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(ctSectionDropdownOpen) },
                                                    modifier = Modifier
                                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                                        .fillMaxWidth()
                                                        .testTag("reg_ct_section_dropdown")
                                                )
                                                ExposedDropdownMenu(
                                                    expanded = ctSectionDropdownOpen,
                                                    onDismissRequest = { ctSectionDropdownOpen = false }
                                                ) {
                                                    SCHOOL_SECTIONS.forEach { sec ->
                                                        DropdownMenuItem(
                                                            text = { Text("सेक्शन $sec") },
                                                            onClick = {
                                                                classTeacherSection = sec
                                                                selectedSections = selectedSections + sec
                                                                ctSectionDropdownOpen = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = "नोट: विषय शिक्षक (Subject Teacher) को डिफ़ॉल्ट रूप से केवल देखने की अनुमति (View-Only) मिलती है।",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            val isAutomatedTestLabUser = remember(email, fullName, designation) {
                                TestLabRegistrationDetector.isAutomatedTestLabAccount(
                                    email = email,
                                    fullName = fullName,
                                    designation = designation
                                )
                            }
                            if (isAutomatedTestLabUser) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("test_lab_bot_registration_warning")
                                ) {
                                    Text(
                                        text = "${TestLabRegistrationDetector.TEST_LAB_BOT_TAG}: ${TestLabRegistrationDetector.BLOCKED_REGISTRATION_MESSAGE}",
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            val displayedError = localError ?: errorMessage
                            if (!displayedError.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Text(
                                        text = displayedError,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    when {
                                        isAutomatedTestLabUser ->
                                            localError = TestLabRegistrationDetector.BLOCKED_REGISTRATION_MESSAGE
                                        fullName.trim().length < 2 ->
                                            localError = "कृपया पूरा नाम दर्ज करें। (Full name is required.)"
                                        email.trim().isBlank() || !email.contains("@") ->
                                            localError = "कृपया मान्य ईमेल पता दर्ज करें। (Valid email required.)"
                                        mobileNumber.filter { it.isDigit() }.length < 10 ->
                                            localError = "कृपया 10 अंकों का मान्य मोबाइल नंबर दर्ज करें। (Valid 10-digit mobile required.)"
                                        password.length < 6 ->
                                            localError = "पासवर्ड कम से कम 6 अक्षरों का होना चाहिए। (Password must be at least 6 characters.)"
                                        password != confirmPassword ->
                                            localError = "दोनों पासवर्ड मेल नहीं खा रहे हैं। (Passwords do not match.)"
                                        designation.trim().isBlank() ->
                                            localError = "कृपया पदनाम दर्ज करें। (Designation is required.)"
                                        isClassTeacher && (classTeacherClass.isBlank() || classTeacherSection.isBlank()) ->
                                            localError = "कक्षा शिक्षक के लिए कृपया सटीक कक्षा और सेक्शन चुनें। (Select Class Teacher Class & Section.)"
                                        else -> {
                                            localError = null
                                            val reqClassesList = selectedClasses.toList()
                                            val reqSectionsList = selectedSections.toList()
                                            val reqSubjectsList = requestedSubject
                                                .split(",")
                                                .map { it.trim() }
                                                .filter { it.isNotBlank() }
                                            onSubmitRegistration(
                                                fullName.trim(),
                                                email.trim(),
                                                mobileNumber.trim(),
                                                password,
                                                designation.trim(),
                                                employeeId.trim(),
                                                requestedRole,
                                                requestedSubject.trim(),
                                                (if (isClassTeacher) classTeacherClass else reqClassesList.firstOrNull().orEmpty()),
                                                (if (isClassTeacher) classTeacherSection else reqSectionsList.firstOrNull().orEmpty()),
                                                reqClassesList,
                                                reqSectionsList,
                                                reqSubjectsList,
                                                academicSession.trim().ifBlank { "2026-27" },
                                                isClassTeacher,
                                                if (isClassTeacher) classTeacherClass else "",
                                                if (isClassTeacher) classTeacherSection else ""
                                            ) { ok, err ->
                                                if (ok) {
                                                    localError = null
                                                    submittedSuccessfully = true
                                                } else {
                                                    submittedSuccessfully = false
                                                    localError = err ?: "पंजीयन डेटाबेस में सेव नहीं हो सका। कृपया पुनः प्रयास करें।"
                                                }
                                            }
                                        }
                                    }
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("submit_teacher_registration_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                }
                                Text(
                                    text = "पंजीयन सबमिट करें (Submit Registration)",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
