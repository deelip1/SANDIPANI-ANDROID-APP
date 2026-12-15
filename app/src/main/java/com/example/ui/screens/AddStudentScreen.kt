package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BLOOD_GROUPS
import com.example.data.model.BusRoute
import com.example.data.model.EduPortalStatus
import com.example.data.model.EffectivePermissions
import com.example.data.model.MinorityCommunity
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.Student
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.example.data.model.TransportMode
import com.example.data.model.UdiseStatus
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.components.StudentAvatar
import com.example.ui.components.StudentBusRoutePickerSection
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoDark
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.MediaStorageHelper
import com.example.util.StudentDatabaseHelper

/**
 * Dedicated Jetpack Compose screen for registering and saving a new [Student] to Cloud Firestore.
 * Highlights the core required fields (Student Name, Roll Number, Class & Section) upfront with
 * real-time duplicate roll number detection, smart next-roll suggestion, and an expandable section
 * for full school profile details (parents, contact, transport, government IDs, portal status, photo).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddStudentScreen(
    existingStudents: List<Student>,
    permissions: EffectivePermissions,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSaveStudent: (student: Student, addAnother: Boolean, onResetForNext: () -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    busRoutes: List<BusRoute> = emptyList()
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current

    // Core Student Fields (Name, Roll Number, Class & Section)
    var studentName by remember { mutableStateOf("") }
    var rollNo by remember { mutableStateOf("") }
    var className by remember { mutableStateOf("1") }
    var section by remember { mutableStateOf("A") }
    var classDropdownExpanded by remember { mutableStateOf(false) }

    // Inline validation flags
    var showNameError by remember { mutableStateOf(false) }
    var showRollError by remember { mutableStateOf(false) }
    var mobileError by remember { mutableStateOf<String?>(null) }
    var altMobileError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }

    // Contact Details (First-class database fields)
    var mobileNumber by remember { mutableStateOf("") }
    var alternateMobile by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var villageName by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }

    // Optional Full-Profile Fields (expandable for quick vs detailed entry)
    var showOptionalDetails by remember { mutableStateOf(false) }
    var scholarNo by remember { mutableStateOf("") }
    var fatherName by remember { mutableStateOf("") }
    var motherName by remember { mutableStateOf("") }
    var dateOfBirth by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf(StudentGender.MALE.name) }
    var category by remember { mutableStateOf(StudentCategory.GEN.name) }
    var isMinority by remember { mutableStateOf(false) }
    var minorityCommunity by remember { mutableStateOf("") }
    var bloodGroup by remember { mutableStateOf("") }
    var transportMode by remember { mutableStateOf(TransportMode.SELF.name) }
    var busRouteNo by remember { mutableStateOf("") }
    var busStopName by remember { mutableStateOf("") }
    var previousSchool by remember { mutableStateOf("") }
    var aadhaarNumber by remember { mutableStateOf("") }
    var samagraId by remember { mutableStateOf("") }
    var apaarId by remember { mutableStateOf("") }
    var penNumber by remember { mutableStateOf("") }
    var udiseStatus by remember { mutableStateOf(UdiseStatus.PROFILE_INCOMPLETE.name) }
    var eduPortalStatus by remember { mutableStateOf(EduPortalStatus.UNMAPPED.name) }
    var photoBase64 by remember { mutableStateOf("") }
    var photoThumbnailBase64 by remember { mutableStateOf("") }

    // Live class-section intelligence: next available roll number & duplicate check
    val classSectionStudents = remember(existingStudents, className, section) {
        existingStudents.filter {
            it.className.equals(className, ignoreCase = true) &&
                it.section.equals(section, ignoreCase = true)
        }
    }

    val suggestedNextRoll = remember(classSectionStudents) {
        val maxRoll = classSectionStudents.mapNotNull { it.rollNo.trim().toIntOrNull() }.maxOrNull() ?: 0
        (maxRoll + 1).toString()
    }

    val duplicateRollStudent = remember(classSectionStudents, rollNo) {
        val cleaned = rollNo.trim()
        if (cleaned.isEmpty()) null
        else classSectionStudents.firstOrNull { it.rollNo.trim().equals(cleaned, ignoreCase = true) }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            MediaStorageHelper.optimizeProfilePhoto(context, uri)
                .onSuccess { opt ->
                    photoBase64 = opt.profileBase64
                    photoThumbnailBase64 = opt.thumbnailBase64
                    onShowMessage("फोटो ऑटो-ऑप्टिमाइज़ हो गई (${opt.widthPx}x${opt.heightPx}, ${opt.optimizedSizeBytes / 1024} KB)")
                }
                .onFailure { err -> onShowMessage(err.localizedMessage ?: "फोटो लोड नहीं हो सकी") }
        }
    }

    fun resetFieldsForNextStudent() {
        val nextRoll = (rollNo.trim().toIntOrNull()?.plus(1))?.toString() ?: ""
        studentName = ""
        rollNo = nextRoll
        showNameError = false
        showRollError = false
        mobileError = null
        altMobileError = null
        emailError = null
        scholarNo = ""
        fatherName = ""
        motherName = ""
        dateOfBirth = ""
        mobileNumber = ""
        alternateMobile = ""
        email = ""
        villageName = ""
        address = ""
        busRouteNo = ""
        busStopName = ""
        transportMode = TransportMode.SELF.name
        previousSchool = ""
        aadhaarNumber = ""
        samagraId = ""
        apaarId = ""
        penNumber = ""
        photoBase64 = ""
        photoThumbnailBase64 = ""
        isMinority = false
        minorityCommunity = ""
    }

    fun submit(addAnother: Boolean) {
        val validation = StudentDatabaseHelper.validateStudentDatabaseEntry(
            name = studentName,
            rollNo = rollNo,
            className = className,
            section = section,
            mobileNumber = mobileNumber,
            alternateMobile = alternateMobile,
            email = email,
            requireRollNo = true,
            requirePrimaryMobile = false
        )
        showNameError = validation.nameError != null
        showRollError = validation.rollError != null
        mobileError = validation.mobileError
        altMobileError = validation.alternateMobileError
        emailError = validation.emailError

        if (!validation.isValid) {
            onShowMessage(validation.firstErrorMessage ?: "कृपया आवश्यक जानकारी सही ढंग से दर्ज करें।")
            return
        }

        val newStudent = Student(
            scholarNo = scholarNo.trim(),
            rollNo = rollNo.trim(),
            name = studentName.trim(),
            fatherName = fatherName.trim(),
            motherName = motherName.trim(),
            dateOfBirth = dateOfBirth.trim(),
            gender = gender,
            category = category,
            isMinority = isMinority,
            minorityCommunity = if (isMinority) {
                minorityCommunity.ifBlank { MinorityCommunity.MUSLIM.canonicalValue }
            } else {
                ""
            },
            bloodGroup = bloodGroup,
            className = className,
            section = section,
            busRouteNo = busRouteNo.trim(),
            busStopName = busStopName.trim(),
            transportMode = transportMode,
            previousSchool = previousSchool.trim(),
            mobileNumber = mobileNumber.trim(),
            alternateMobile = alternateMobile.trim(),
            email = email.trim(),
            villageName = villageName.trim(),
            address = address.trim(),
            aadhaarNumber = aadhaarNumber.trim(),
            penNumber = penNumber.trim().uppercase(),
            samagraId = samagraId.trim(),
            apaarId = apaarId.trim(),
            udiseStatus = udiseStatus,
            eduPortalStatus = eduPortalStatus,
            photoBase64 = photoBase64,
            photoThumbnailBase64 = photoThumbnailBase64
        )
        onSaveStudent(newStudent, addAnother) {
            resetFieldsForNextStudent()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "नया विद्यार्थी जोड़ें",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Add New Student to Cloud Database",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("add_student_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "वापस जाएं"
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { submit(addAnother = true) },
                        enabled = !isBusy && permissions.canAddStudent,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .height(52.dp)
                            .testTag("save_and_add_another_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "सेव व अगला",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Button(
                        onClick = { submit(addAnother = false) },
                        enabled = !isBusy && permissions.canAddStudent,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(52.dp)
                            .testTag("save_new_student_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("सेव हो रहा है...")
                        } else {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "विद्यार्थी सेव करें",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!permissions.canAddStudent) {
                    item {
                        PermissionLockedBanner(
                            "प्रिंसिपल द्वारा नया विद्यार्थी जोड़ने की अनुमति बंद है।"
                        )
                    }
                }

                // Live Student Identity Preview Header
                item {
                    StudentPreviewBanner(
                        studentName = studentName,
                        rollNo = rollNo,
                        className = className,
                        section = section,
                        photoBase64 = photoBase64,
                        enrolledInSection = classSectionStudents.size,
                        canUploadPhoto = permissions.canUploadPhotoDocs,
                        onPickPhoto = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                }

                // Core Required Details Card: Student Name, Roll Number, Class & Section
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.School,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "मुख्य जानकारी (Required Student Info)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "नाम, रोल नंबर और कक्षा दर्ज कर सीधे Firestore में सेव करें",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // 1. Student Name
                            OutlinedTextField(
                                value = studentName,
                                onValueChange = {
                                    studentName = it
                                    if (showNameError && it.isNotBlank()) showNameError = false
                                },
                                label = { Text("विद्यार्थी का नाम (Student Name)*") },
                                placeholder = { Text("उदा. आरव शर्मा") },
                                leadingIcon = {
                                    Icon(Icons.Default.Person, contentDescription = null)
                                },
                                isError = showNameError,
                                supportingText = if (showNameError) {
                                    { Text("विद्यार्थी का नाम दर्ज करना आवश्यक है") }
                                } else null,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_student_name_input")
                            )

                            // 2. Roll Number + Smart Suggestion Chip
                            OutlinedTextField(
                                value = rollNo,
                                onValueChange = {
                                    rollNo = it.take(20)
                                    if (showRollError && it.isNotBlank()) showRollError = false
                                },
                                label = { Text("रोल नंबर (Roll Number)*") },
                                placeholder = { Text("उदा. $suggestedNextRoll") },
                                leadingIcon = {
                                    Icon(Icons.Default.Numbers, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (rollNo.isBlank()) {
                                        TextButton(
                                            onClick = {
                                                rollNo = suggestedNextRoll
                                                showRollError = false
                                            },
                                            modifier = Modifier.testTag("suggest_roll_button")
                                        ) {
                                            Text("सुझाव #$suggestedNextRoll")
                                        }
                                    }
                                },
                                isError = showRollError,
                                supportingText = {
                                    when {
                                        showRollError -> Text("कृपया रोल नंबर दर्ज करें")
                                        duplicateRollStudent != null -> Text(
                                            text = "सावधानी: कक्षा $className-$section में रोल नं. $rollNo पहले से '${duplicateRollStudent.name}' के पास है",
                                            color = SaffronGold
                                        )
                                        else -> Text("कक्षा $className-$section में अगला खाली रोल नं.: $suggestedNextRoll")
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_student_roll_input")
                            )

                            // 3. Class Selector (Dropdown + Quick Chips)
                            ExposedDropdownMenuBox(
                                expanded = classDropdownExpanded,
                                onExpandedChange = { classDropdownExpanded = !classDropdownExpanded }
                            ) {
                                OutlinedTextField(
                                    value = "कक्षा $className (Class $className)",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("कक्षा चुनें (Class)*") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Badge, contentDescription = null)
                                    },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = classDropdownExpanded)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                        .testTag("add_student_class_dropdown")
                                )
                                ExposedDropdownMenu(
                                    expanded = classDropdownExpanded,
                                    onDismissRequest = { classDropdownExpanded = false }
                                ) {
                                    SCHOOL_CLASSES.forEach { cls ->
                                        DropdownMenuItem(
                                            text = { Text("कक्षा $cls (Class $cls)") },
                                            onClick = {
                                                className = cls
                                                classDropdownExpanded = false
                                            },
                                            modifier = Modifier.testTag("class_option_$cls")
                                        )
                                    }
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(SCHOOL_CLASSES) { cls ->
                                    FilterChip(
                                        selected = className == cls,
                                        onClick = { className = cls },
                                        label = { Text(cls) },
                                        modifier = Modifier.testTag("add_class_chip_$cls")
                                    )
                                }
                            }

                            // 4. Section Selector
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "सेक्शन चुनें (Section)*",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SCHOOL_SECTIONS.forEach { sec ->
                                        FilterChip(
                                            selected = section == sec,
                                            onClick = { section = sec },
                                            label = { Text("सेक्शन $sec") },
                                            modifier = Modifier.testTag("add_section_chip_$sec")
                                        )
                                    }
                                }
                            }

                            if (duplicateRollStudent != null) {
                                Surface(
                                    color = SaffronContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = SaffronGold,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "रोल नंबर $rollNo पहले से उपयोग में है। आप इसे बदल सकते हैं या जारी रख सकते हैं।",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SaffronGold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Dedicated Contact Details Card (Primary Mobile, Alternate Mobile, Email, Village & Address)
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_student_contact_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContactPhone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "संपर्क विवरण (Contact Details)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "अभिभावक मोबाइल, वैकल्पिक नंबर, ईमेल और पता",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = mobileNumber,
                                onValueChange = {
                                    mobileNumber = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15)
                                    if (mobileError != null) mobileError = null
                                },
                                label = { Text("प्राथमिक मोबाइल नंबर (Primary Mobile)") },
                                placeholder = { Text("10 अंकों का मोबाइल नंबर") },
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                isError = mobileError != null,
                                supportingText = mobileError?.let { msg -> { Text(msg) } },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_student_mobile_input")
                            )

                            OutlinedTextField(
                                value = alternateMobile,
                                onValueChange = {
                                    alternateMobile = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15)
                                    if (altMobileError != null) altMobileError = null
                                },
                                label = { Text("वैकल्पिक / आपातकालीन मोबाइल (Alternate Mobile)") },
                                placeholder = { Text("माता-पिता या अभिभावक का दूसरा नंबर") },
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                isError = altMobileError != null,
                                supportingText = altMobileError?.let { msg -> { Text(msg) } },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_student_alt_mobile_input")
                            )

                            OutlinedTextField(
                                value = email,
                                onValueChange = {
                                    email = it.take(150)
                                    if (emailError != null) emailError = null
                                },
                                label = { Text("ईमेल आईडी (Email Address)") },
                                placeholder = { Text("student@example.com") },
                                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                isError = emailError != null,
                                supportingText = emailError?.let { msg -> { Text(msg) } },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_student_email_input")
                            )

                            OutlinedTextField(
                                value = villageName,
                                onValueChange = { villageName = it.take(100) },
                                label = { Text("गांव / मोहल्ला (Village / Locality)") },
                                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_student_village_input")
                            )

                            OutlinedTextField(
                                value = address,
                                onValueChange = { address = it.take(300) },
                                label = { Text("पूरा पता (Full Address)") },
                                leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
                                minLines = 2,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_student_address_input")
                            )
                        }
                    }
                }

                // Expandable Optional School Profile Details
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showOptionalDetails = !showOptionalDetails }
                                    .padding(16.dp)
                                    .testTag("toggle_optional_details_button"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "अतिरिक्त जानकारी जोड़ें (Optional Details)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "माता-पिता, बस रूट, आधार, समग्र, APAAR, PEN, UDISE+",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (showOptionalDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (showOptionalDetails) "छुपाएं" else "दिखाएं",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            AnimatedVisibility(
                                visible = showOptionalDetails,
                                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = scholarNo,
                                        onValueChange = { scholarNo = it },
                                        label = { Text("स्कॉलर क्रमांक (Scholar No)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = fatherName,
                                        onValueChange = { fatherName = it },
                                        label = { Text("पिता का नाम (Father's Name)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = motherName,
                                        onValueChange = { motherName = it },
                                        label = { Text("माता का नाम (Mother's Name)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = dateOfBirth,
                                        onValueChange = { dateOfBirth = it },
                                        label = { Text("जन्म तिथि (DD/MM/YYYY)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Text("लिंग एवं वर्ग (Gender & Category)", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StudentGender.entries.forEach { g ->
                                            FilterChip(
                                                selected = gender == g.name,
                                                onClick = { gender = g.name },
                                                label = { Text(g.hindiLabel) }
                                            )
                                        }
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StudentCategory.entries.forEach { c ->
                                            FilterChip(
                                                selected = category == c.name,
                                                onClick = { category = c.name },
                                                label = { Text(c.name) }
                                            )
                                        }
                                    }

                                    Text(
                                        "अल्पसंख्यक वर्ग (Minority Category — सामाजिक वर्ग से पृथक)",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = !isMinority,
                                            onClick = {
                                                isMinority = false
                                                minorityCommunity = ""
                                            },
                                            label = { Text("नहीं (No)") },
                                            modifier = Modifier.testTag("add_student_minority_no_chip")
                                        )
                                        FilterChip(
                                            selected = isMinority,
                                            onClick = {
                                                isMinority = true
                                                if (minorityCommunity.isBlank()) {
                                                    minorityCommunity = MinorityCommunity.MUSLIM.canonicalValue
                                                }
                                            },
                                            label = { Text("हाँ (Yes)") },
                                            modifier = Modifier.testTag("add_student_minority_yes_chip")
                                        )
                                    }
                                    if (isMinority) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            MinorityCommunity.SELECTABLE_COMMUNITIES.forEach { comm ->
                                                FilterChip(
                                                    selected = MinorityCommunity.safeValueOf(minorityCommunity) == comm,
                                                    onClick = { minorityCommunity = comm.canonicalValue },
                                                    label = { Text(comm.bilingualLabel) },
                                                    modifier = Modifier.testTag("add_student_minority_comm_${comm.name.lowercase()}")
                                                )
                                            }
                                        }
                                    }

                                    Text("ब्लड ग्रुप (Blood Group)", style = MaterialTheme.typography.labelMedium)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(BLOOD_GROUPS) { bg ->
                                            FilterChip(
                                                selected = bloodGroup == bg,
                                                onClick = { bloodGroup = bg },
                                                label = { Text(bg.ifBlank { "अज्ञात" }) }
                                            )
                                        }
                                    }

                                    Text("परिवहन माध्यम (Transport)", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TransportMode.entries.forEach { mode ->
                                            FilterChip(
                                                selected = transportMode == mode.name,
                                                onClick = { transportMode = mode.name },
                                                label = { Text(mode.hindiLabel) }
                                            )
                                        }
                                    }
                                    StudentBusRoutePickerSection(
                                        busRoutes = busRoutes,
                                        selectedRouteNo = busRouteNo,
                                        selectedStopName = busStopName,
                                        transportMode = transportMode,
                                        enabled = true,
                                        testTagPrefix = "add_student",
                                        onRouteSelected = { nextRoute, nextStop, nextMode ->
                                            busRouteNo = nextRoute
                                            busStopName = nextStop
                                            transportMode = nextMode
                                        }
                                    )
                                    OutlinedTextField(
                                        value = previousSchool,
                                        onValueChange = { previousSchool = it },
                                        label = { Text("पूर्व विद्यालय विवरण (Previous School)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    OutlinedTextField(
                                        value = aadhaarNumber,
                                        onValueChange = { aadhaarNumber = it.filter(Char::isDigit).take(12) },
                                        label = { Text("आधार नंबर (Aadhaar - 12 Digits)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = samagraId,
                                        onValueChange = { samagraId = it.filter(Char::isDigit).take(12) },
                                        label = { Text("समग्र आईडी (Samagra ID)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = apaarId,
                                        onValueChange = { apaarId = it.filter(Char::isDigit).take(12) },
                                        label = { Text("अपार आईडी (APAAR ID)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = penNumber,
                                        onValueChange = { penNumber = it.uppercase().take(24) },
                                        label = { Text("पेन नंबर (PEN Number)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Text("UDISE+ एवं पोर्टल 3.0", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        UdiseStatus.entries.forEach { st ->
                                            FilterChip(
                                                selected = udiseStatus == st.name,
                                                onClick = { udiseStatus = st.name },
                                                label = { Text(st.englishLabel) }
                                            )
                                        }
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        EduPortalStatus.entries.forEach { ep ->
                                            FilterChip(
                                                selected = eduPortalStatus == ep.name,
                                                onClick = { eduPortalStatus = ep.name },
                                                label = { Text(ep.englishLabel) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun StudentPreviewBanner(
    studentName: String,
    rollNo: String,
    className: String,
    section: String,
    photoBase64: String,
    enrolledInSection: Int,
    canUploadPhoto: Boolean,
    onPickPhoto: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(RoyalIndigoDark, RoyalIndigo)
                    )
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    StudentAvatar(
                        name = studentName.ifBlank { "S" },
                        photoBase64 = photoBase64,
                        size = 64.dp
                    )
                    if (canUploadPhoto) {
                        Surface(
                            onClick = onPickPhoto,
                            shape = CircleShape,
                            color = SaffronGold,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .size(26.dp)
                                .testTag("add_student_photo_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = "विद्यार्थी फोटो चुनें",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = studentName.ifBlank { "नया विद्यार्थी कार्ड (Live Preview)" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "कक्षा $className - $section",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            color = Color(0xFFFDE68A).copy(alpha = 0.22f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (rollNo.isNotBlank()) "रोल नं. $rollNo" else "रोल नं. —",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFDE68A),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = EmeraldPresent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "इस सेक्शन में वर्तमान विद्यार्थी: $enrolledInSection • क्लाउड सिंक",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}
