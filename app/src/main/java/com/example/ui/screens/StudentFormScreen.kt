package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BLOOD_GROUPS
import com.example.data.model.BusRoute
import com.example.data.model.DocumentType
import com.example.data.model.EduPortalStatus
import com.example.data.model.EffectivePermissions
import com.example.data.model.MinorityCommunity
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.Student
import com.example.data.model.StudentCategory
import com.example.data.model.StudentDocument
import com.example.data.model.StudentGender
import com.example.data.model.TransportMode
import com.example.data.model.UdiseStatus
import com.example.ui.components.StudentAvatar
import com.example.ui.components.StudentBusRoutePickerSection
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.viewmodel.PendingDocumentUpload
import com.example.util.MediaStorageHelper

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudentFormScreen(
    existingStudent: Student?,
    existingDocuments: List<StudentDocument>,
    permissions: EffectivePermissions,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSave: (Student, List<PendingDocumentUpload>) -> Unit,
    onShowMessage: (String) -> Unit,
    busRoutes: List<BusRoute> = emptyList(),
    onLoadStudentFullMedia: (suspend (String) -> Result<Pair<String, String>>)? = null
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val isEditing = existingStudent != null
    val initial = existingStudent ?: Student()
    val stateKey = existingStudent?.id ?: "new_student"

    val canBasic = !isEditing || permissions.canEditBasicInfo
    val canAcademic = !isEditing || permissions.canEditAcademicTransport
    val canContact = !isEditing || permissions.canEditContactAddress
    val canGovIds = !isEditing || permissions.canEditGovernmentIds
    val canPhotoDocs = !isEditing || permissions.canUploadPhotoDocs

    var name by remember(stateKey) { mutableStateOf(initial.name) }
    var fatherName by remember(stateKey) { mutableStateOf(initial.fatherName) }
    var motherName by remember(stateKey) { mutableStateOf(initial.motherName) }
    var dateOfBirth by remember(stateKey) { mutableStateOf(initial.dateOfBirth) }
    var gender by remember(stateKey) { mutableStateOf(initial.gender) }
    var category by remember(stateKey) { mutableStateOf(initial.category) }
    var isMinority by remember(stateKey) { mutableStateOf(initial.isMinority) }
    var minorityCommunity by remember(stateKey) {
        mutableStateOf(
            if (initial.isMinority) {
                initial.effectiveMinorityCommunity.canonicalValue
            } else {
                ""
            }
        )
    }
    var bloodGroup by remember(stateKey) { mutableStateOf(initial.bloodGroup) }

    var scholarNo by remember(stateKey) { mutableStateOf(initial.scholarNo) }
    var rollNo by remember(stateKey) { mutableStateOf(initial.rollNo) }
    var className by remember(stateKey) { mutableStateOf(initial.className.ifBlank { "1" }) }
    var section by remember(stateKey) { mutableStateOf(initial.section.ifBlank { "A" }) }
    var transportMode by remember(stateKey) { mutableStateOf(initial.transportMode) }
    var busRouteNo by remember(stateKey) { mutableStateOf(initial.busRouteNo) }
    var busStopName by remember(stateKey) { mutableStateOf(initial.busStopName) }
    var previousSchool by remember(stateKey) { mutableStateOf(initial.previousSchool) }

    var mobileNumber by remember(stateKey) { mutableStateOf(initial.mobileNumber) }
    var alternateMobile by remember(stateKey) { mutableStateOf(initial.alternateMobile) }
    var email by remember(stateKey) { mutableStateOf(initial.email) }
    var villageName by remember(stateKey) { mutableStateOf(initial.villageName) }
    var address by remember(stateKey) { mutableStateOf(initial.address) }

    var aadhaarNumber by remember(stateKey) { mutableStateOf(initial.aadhaarNumber) }
    var penNumber by remember(stateKey) { mutableStateOf(initial.penNumber) }
    var samagraId by remember(stateKey) { mutableStateOf(initial.samagraId) }
    var apaarId by remember(stateKey) { mutableStateOf(initial.apaarId) }
    var udiseStatus by remember(stateKey) { mutableStateOf(initial.udiseStatus) }
    var eduPortalStatus by remember(stateKey) { mutableStateOf(initial.eduPortalStatus) }

    var photoBase64 by remember(stateKey) { mutableStateOf(initial.photoBase64) }
    var photoThumbnailBase64 by remember(stateKey) { mutableStateOf(initial.photoThumbnailBase64) }
    var parentsPhotoBase64 by remember(stateKey) { mutableStateOf(initial.parentsPhotoBase64) }

    LaunchedEffect(stateKey, onLoadStudentFullMedia) {
        val studentId = existingStudent?.id?.trim().orEmpty()
        if (studentId.isNotBlank() && onLoadStudentFullMedia != null &&
            (photoBase64.isBlank() || parentsPhotoBase64.isBlank())
        ) {
            onLoadStudentFullMedia(studentId).onSuccess { (fullPhoto, fullParentsPhoto) ->
                if (photoBase64.isBlank() && fullPhoto.isNotBlank()) {
                    photoBase64 = fullPhoto
                }
                if (parentsPhotoBase64.isBlank() && fullParentsPhoto.isNotBlank()) {
                    parentsPhotoBase64 = fullParentsPhoto
                }
            }
        }
    }

    // Essential documents queued for secure upload right from the student form
    val pendingDocuments = remember(stateKey) { mutableStateListOf<PendingDocumentUpload>() }
    var activePickDocType by remember { mutableStateOf(DocumentType.AADHAAR_CARD) }

    val avatarPicker = rememberLauncherForActivityResult(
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

    val parentsPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            MediaStorageHelper.optimizeProfilePhoto(context, uri, maxDimensionPx = 600, maxProfileBytes = 90_000)
                .onSuccess { opt ->
                    parentsPhotoBase64 = opt.profileBase64
                    onShowMessage("माता-पिता की फोटो ऑप्टिमाइज़ हो गई (${opt.optimizedSizeBytes / 1024} KB)")
                }
                .onFailure { err -> onShowMessage(err.localizedMessage ?: "माता-पिता की फोटो लोड नहीं हो सकी") }
        }
    }

    val handlePickedDocUri: (android.net.Uri?) -> Unit = { uri ->
        if (uri != null) {
            MediaStorageHelper.processDocumentForUpload(context, uri)
                .onSuccess { processed ->
                    val targetType = activePickDocType
                    pendingDocuments.removeAll { it.docType == targetType.name }
                    pendingDocuments.add(
                        PendingDocumentUpload(
                            docType = targetType.name,
                            title = targetType.hindiLabel,
                            fileName = processed.fileName,
                            mimeType = processed.mimeType,
                            fileSizeBytes = processed.sizeBytes,
                            base64Content = processed.base64Content
                        )
                    )
                    onShowMessage("${targetType.hindiLabel} संलग्न किया गया — सेव करने पर सुरक्षित स्टोर होगा।")
                }
                .onFailure { err ->
                    onShowMessage(err.localizedMessage ?: "दस्तावेज़ प्रोसेस करने में त्रुटि हुई")
                }
        }
    }

    val docPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
        onResult = handlePickedDocUri
    )
    val docFilePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
        onResult = handlePickedDocUri
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (isEditing) "विद्यार्थी जानकारी अपडेट करें" else "नया विद्यार्थी पंजीकरण")
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("form_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 6.dp, shadowElevation = 6.dp) {
                Button(
                    onClick = {
                        if (name.trim().isEmpty()) {
                            onShowMessage("कृपया विद्यार्थी का नाम दर्ज करें।")
                            return@Button
                        }
                        onSave(
                            initial.copy(
                                scholarNo = scholarNo.trim(),
                                rollNo = rollNo.trim(),
                                name = name.trim(),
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
                                photoThumbnailBase64 = photoThumbnailBase64,
                                parentsPhotoBase64 = parentsPhotoBase64
                            ),
                            pendingDocuments.toList()
                        )
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .height(52.dp)
                        .testTag("save_student_button")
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
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isEditing) "परिवर्तन सेव करें (Update)" else "विद्यार्थी सेव करें (Save Student)")
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Photo Upload Card (Student & Parents Photo)
            item {
                FormSectionCard(
                    title = "विद्यार्थी एवं माता-पिता फोटो (Student & Parents Photo)",
                    locked = !canPhotoDocs
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        StudentAvatar(
                            name = name.ifBlank { "S" },
                            photoBase64 = photoBase64,
                            size = 68.dp
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "विद्यार्थी फोटो (Student Photo)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        avatarPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = canPhotoDocs,
                                    modifier = Modifier.testTag("pick_student_photo_button")
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (photoBase64.isBlank()) "फोटो चुनें" else "बदलें")
                                }
                                if (photoBase64.isNotBlank() && canPhotoDocs) {
                                    TextButton(onClick = { photoBase64 = "" }) {
                                        Text("हटाएं")
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        StudentAvatar(
                            name = fatherName.ifBlank { "P" },
                            photoBase64 = parentsPhotoBase64,
                            size = 68.dp
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "माता-पिता फोटो (Parents Photo)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        parentsPhotoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = canPhotoDocs,
                                    modifier = Modifier.testTag("pick_parents_photo_button")
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (parentsPhotoBase64.isBlank()) "फोटो चुनें" else "बदलें")
                                }
                                if (parentsPhotoBase64.isNotBlank() && canPhotoDocs) {
                                    TextButton(onClick = { parentsPhotoBase64 = "" }) {
                                        Text("हटाएं")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 1: Basic Info
            item {
                FormSectionCard(
                    title = "1. मूल व्यक्तिगत जानकारी (Basic Information)",
                    locked = !canBasic
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("विद्यार्थी का नाम (Student Name)*") },
                        enabled = canBasic,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_name_input")
                    )
                    OutlinedTextField(
                        value = fatherName,
                        onValueChange = { fatherName = it },
                        label = { Text("पिता का नाम (Father's Name)") },
                        enabled = canBasic,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_father_input")
                    )
                    OutlinedTextField(
                        value = motherName,
                        onValueChange = { motherName = it },
                        label = { Text("माता का नाम (Mother's Name)") },
                        enabled = canBasic,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_mother_input")
                    )
                    OutlinedTextField(
                        value = dateOfBirth,
                        onValueChange = { dateOfBirth = it },
                        label = { Text("जन्म तिथि (DD/MM/YYYY)") },
                        placeholder = { Text("उदा. 15/08/2012") },
                        enabled = canBasic,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("लिंग (Gender)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudentGender.entries.forEach { g ->
                            FilterChip(
                                selected = gender == g.name,
                                onClick = { if (canBasic) gender = g.name },
                                enabled = canBasic,
                                label = { Text(g.hindiLabel) }
                            )
                        }
                    }

                    Text("सामाजिक वर्ग (Social Category)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudentCategory.entries.forEach { c ->
                            FilterChip(
                                selected = category == c.name,
                                onClick = { if (canBasic) category = c.name },
                                enabled = canBasic,
                                label = { Text(c.name) }
                            )
                        }
                    }

                    Text(
                        "अल्पसंख्यक वर्ग (Minority Category — सामाजिक वर्ग से पृथक)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isMinority,
                            onClick = {
                                if (canBasic) {
                                    isMinority = false
                                    minorityCommunity = ""
                                }
                            },
                            enabled = canBasic,
                            label = { Text("नहीं (No)") },
                            modifier = Modifier.testTag("student_minority_no_chip")
                        )
                        FilterChip(
                            selected = isMinority,
                            onClick = {
                                if (canBasic) {
                                    isMinority = true
                                    if (minorityCommunity.isBlank() ||
                                        MinorityCommunity.safeValueOf(minorityCommunity) == MinorityCommunity.NOT_APPLICABLE
                                    ) {
                                        minorityCommunity = MinorityCommunity.MUSLIM.canonicalValue
                                    }
                                }
                            },
                            enabled = canBasic,
                            label = { Text("हाँ (Yes)") },
                            modifier = Modifier.testTag("student_minority_yes_chip")
                        )
                    }
                    if (isMinority) {
                        Text(
                            "अल्पसंख्यक समुदाय चुनें (Minority Community)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MinorityCommunity.SELECTABLE_COMMUNITIES.forEach { comm ->
                                FilterChip(
                                    selected = MinorityCommunity.safeValueOf(minorityCommunity) == comm,
                                    onClick = { if (canBasic) minorityCommunity = comm.canonicalValue },
                                    enabled = canBasic,
                                    label = { Text(comm.bilingualLabel) },
                                    modifier = Modifier.testTag("student_minority_comm_${comm.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Text("ब्लड ग्रुप (Blood Group)", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BLOOD_GROUPS) { bg ->
                            FilterChip(
                                selected = bloodGroup == bg,
                                onClick = { if (canBasic) bloodGroup = bg },
                                enabled = canBasic,
                                label = { Text(bg.ifBlank { "अज्ञात" }) }
                            )
                        }
                    }
                }
            }

            // Section 2: Academic & Transport
            item {
                FormSectionCard(
                    title = "2. कक्षा, बस रूट एवं पूर्व विद्यालय (Academic & Transport)",
                    locked = !canAcademic
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = scholarNo,
                            onValueChange = { scholarNo = it },
                            label = { Text("स्कॉलर क्र. (Scholar No)") },
                            enabled = canAcademic,
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = rollNo,
                            onValueChange = { rollNo = it },
                            label = { Text("रोल नंबर (Roll No)") },
                            enabled = canAcademic,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("कक्षा (Class)*", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SCHOOL_CLASSES) { cls ->
                            FilterChip(
                                selected = className == cls,
                                onClick = { if (canAcademic) className = cls },
                                enabled = canAcademic,
                                label = { Text(cls) }
                            )
                        }
                    }

                    Text("सेक्शन (Section)*", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SCHOOL_SECTIONS.forEach { sec ->
                            FilterChip(
                                selected = section == sec,
                                onClick = { if (canAcademic) section = sec },
                                enabled = canAcademic,
                                label = { Text("सेक्शन $sec") }
                            )
                        }
                    }

                    Text("परिवहन माध्यम (Transport Mode)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TransportMode.entries.forEach { mode ->
                            FilterChip(
                                selected = transportMode == mode.name,
                                onClick = { if (canAcademic) transportMode = mode.name },
                                enabled = canAcademic,
                                label = { Text(mode.hindiLabel) }
                            )
                        }
                    }

                    StudentBusRoutePickerSection(
                        busRoutes = busRoutes,
                        selectedRouteNo = busRouteNo,
                        selectedStopName = busStopName,
                        transportMode = transportMode,
                        enabled = canAcademic,
                        testTagPrefix = "edit_student",
                        onRouteSelected = { nextRoute, nextStop, nextMode ->
                            busRouteNo = nextRoute
                            busStopName = nextStop
                            transportMode = nextMode
                        }
                    )

                    OutlinedTextField(
                        value = previousSchool,
                        onValueChange = { previousSchool = it },
                        label = { Text("प्रीवियस स्कूल डिटेल (Previous School Details)") },
                        enabled = canAcademic,
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Section 3: Contact & Address
            item {
                FormSectionCard(
                    title = "3. संपर्क एवं पता (Contact & Address)",
                    locked = !canContact
                ) {
                    OutlinedTextField(
                        value = mobileNumber,
                        onValueChange = { mobileNumber = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15) },
                        label = { Text("मोबाइल नंबर (Mobile Number)") },
                        enabled = canContact,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_mobile_input")
                    )
                    OutlinedTextField(
                        value = alternateMobile,
                        onValueChange = { alternateMobile = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15) },
                        label = { Text("वैकल्पिक / आपातकालीन मोबाइल (Emergency Mobile)") },
                        enabled = canContact,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("ईमेल आईडी (Email ID)") },
                        enabled = canContact,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_email_input")
                    )
                    OutlinedTextField(
                        value = villageName,
                        onValueChange = { villageName = it },
                        label = { Text("गांव / मोहल्ला का नाम (Village Name)") },
                        enabled = canContact,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_village_input")
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("पूरा पता (Full Address)") },
                        enabled = canContact,
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_address_input")
                    )
                }
            }

            // Section 4: Government IDs
            item {
                FormSectionCard(
                    title = "4. सरकारी आईडी विवरण (Government IDs)",
                    locked = !canGovIds
                ) {
                    OutlinedTextField(
                        value = aadhaarNumber,
                        onValueChange = { aadhaarNumber = it.filter(Char::isDigit).take(12) },
                        label = { Text("आधार नंबर (Aadhaar Number - 12 Digits)") },
                        enabled = canGovIds,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_aadhaar_input")
                    )
                    OutlinedTextField(
                        value = samagraId,
                        onValueChange = { samagraId = it.filter(Char::isDigit).take(12) },
                        label = { Text("समग्र आईडी (Samagra ID - 9 Digits)") },
                        enabled = canGovIds,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_samagra_input")
                    )
                    OutlinedTextField(
                        value = apaarId,
                        onValueChange = { apaarId = it.filter(Char::isDigit).take(12) },
                        label = { Text("अपार / आहार आईडी (APAAR / Ahaar ID)") },
                        enabled = canGovIds,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_apaar_input")
                    )
                    OutlinedTextField(
                        value = penNumber,
                        onValueChange = { penNumber = it.uppercase().take(24) },
                        label = { Text("पेन नंबर (PEN Number)") },
                        enabled = canGovIds,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_pen_input")
                    )

                    Text("UDISE+ स्थिति (UDISE Status)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UdiseStatus.entries.forEach { st ->
                            FilterChip(
                                selected = udiseStatus == st.name,
                                onClick = { if (canGovIds) udiseStatus = st.name },
                                enabled = canGovIds,
                                label = { Text(st.hindiLabel) }
                            )
                        }
                    }

                    Text("एजुकेशन पोर्टल 3.0 स्थिति (Education Portal 3.0)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EduPortalStatus.entries.forEach { ep ->
                            FilterChip(
                                selected = eduPortalStatus == ep.name,
                                onClick = { if (canGovIds) eduPortalStatus = ep.name },
                                enabled = canGovIds,
                                label = { Text(ep.hindiLabel) }
                            )
                        }
                    }
                }
            }

            // Section 5: Essential Documents (Aadhaar Card, Previous Year Marksheet, Samagra Card, TC)
            item {
                FormSectionCard(
                    title = "5. आवश्यक दस्तावेज़ सुरक्षित स्टोरेज (Essential Documents)",
                    locked = !canPhotoDocs
                ) {
                    Text(
                        text = "आधार कार्ड, पिछले वर्ष की मार्कशीट व अन्य प्रमाण पत्र सीधे यहाँ से संलग्न करें (फोटो या PDF)।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val coreDocTypes = listOf(
                        DocumentType.AADHAAR_CARD,
                        DocumentType.PREVIOUS_MARKSHEET,
                        DocumentType.SAMAGRA_CARD,
                        DocumentType.TRANSFER_CERTIFICATE
                    )

                    coreDocTypes.forEach { dt ->
                        val pending = pendingDocuments.firstOrNull { it.docType == dt.name }
                        val alreadyStored = existingDocuments.firstOrNull { it.docType == dt.name }
                        EssentialDocSlotRow(
                            docType = dt,
                            pending = pending,
                            existingDoc = alreadyStored,
                            enabled = canPhotoDocs,
                            onPickPhoto = {
                                activePickDocType = dt
                                docPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onPickFile = {
                                activePickDocType = dt
                                docFilePicker.launch(arrayOf("application/pdf", "image/*"))
                            },
                            onRemovePending = {
                                pendingDocuments.removeAll { it.docType == dt.name }
                            }
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun EssentialDocSlotRow(
    docType: DocumentType,
    pending: PendingDocumentUpload?,
    existingDoc: StudentDocument?,
    enabled: Boolean,
    onPickPhoto: () -> Unit,
    onPickFile: () -> Unit,
    onRemovePending: () -> Unit
) {
    val isAttached = pending != null || existingDoc != null
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isAttached) EmeraldPresentContainer.copy(alpha = 0.6f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isAttached) Icons.Default.CheckCircle else Icons.Default.UploadFile,
                        contentDescription = null,
                        tint = if (isAttached) EmeraldPresent else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "${docType.hindiLabel} (${docType.englishLabel})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        val statusText = when {
                            pending != null -> "नया संलग्न: ${pending.fileName} (${(pending.fileSizeBytes / 1024).coerceAtLeast(1)} KB)"
                            existingDoc != null -> "क्लाउड में सुरक्षित: ${existingDoc.fileName}"
                            else -> "अभी अपलोड नहीं है"
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isAttached) EmeraldPresent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (pending != null && enabled) {
                    IconButton(onClick = onRemovePending) {
                        Icon(Icons.Default.Close, contentDescription = "हटाएं", modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (enabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPickPhoto,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("form_doc_photo_${docType.name}")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("गैलरी फोटो", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onPickFile,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("form_doc_file_${docType.name}")
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF / फ़ाइल", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun FormSectionCard(
    title: String,
    locked: Boolean,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                if (locked) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "प्रतिबंधित",
                            tint = SaffronGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "लॉक्ड",
                            style = MaterialTheme.typography.labelSmall,
                            color = SaffronGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            content()
        }
    }
}
