package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Work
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.DEFAULT_STAFF_DEPARTMENTS
import com.example.data.model.DEFAULT_TEACHING_SUBJECTS
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.StaffCategory
import com.example.data.model.StaffEmploymentType
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.StaffServiceStatus
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.example.ui.components.PermissionLockedBanner
import com.example.util.StaffRecordImportHelper

private val STAFF_FORM_ROLES = listOf(
    StaffRole.TEACHER,
    StaffRole.PRINCIPAL,
    StaffRole.VICE_PRINCIPAL,
    StaffRole.ADMIN,
    StaffRole.COMPUTER_OPERATOR,
    StaffRole.BUS_STAFF,
    StaffRole.BUS_INCHARGE,
    StaffRole.DRIVER,
    StaffRole.CONDUCTOR,
    StaffRole.STAFF
)

@Stable
private class StaffFormState(
    existingRecord: StaffRecord?,
    allExistingRecords: List<StaffRecord>
) {
    val isEditing: Boolean = existingRecord != null
    var staffCategory by mutableStateOf(existingRecord?.staffCategoryEnum ?: StaffCategory.TEACHING)
    var employeeCode by mutableStateOf(
        existingRecord?.employeeCode?.ifBlank {
            StaffRecordImportHelper.generateNextEmployeeCode(
                existingRecord.staffCategoryEnum,
                allExistingRecords
            )
        } ?: StaffRecordImportHelper.generateNextEmployeeCode(StaffCategory.TEACHING, allExistingRecords)
    )
    var fullName by mutableStateOf(existingRecord?.fullName.orEmpty())
    var fatherOrSpouseName by mutableStateOf(existingRecord?.fatherOrSpouseName.orEmpty())
    var gender by mutableStateOf(existingRecord?.genderEnum ?: StudentGender.MALE)
    var dateOfBirth by mutableStateOf(existingRecord?.dateOfBirth.orEmpty())
    var bloodGroup by mutableStateOf(existingRecord?.bloodGroup.orEmpty())
    var socialCategory by mutableStateOf(existingRecord?.socialCategoryEnum ?: StudentCategory.GEN)

    var role by mutableStateOf(existingRecord?.staffRoleEnum ?: StaffRole.TEACHER)
    var designation by mutableStateOf(existingRecord?.designation?.ifBlank { "शिक्षक" } ?: "शिक्षक")
    var department by mutableStateOf(
        existingRecord?.department?.ifBlank { DEFAULT_STAFF_DEPARTMENTS.first() }
            ?: DEFAULT_STAFF_DEPARTMENTS.first()
    )
    var qualification by mutableStateOf(existingRecord?.qualification.orEmpty())
    var experienceYearsText by mutableStateOf(
        existingRecord?.experienceYears?.takeIf { it > 0 }?.toString().orEmpty()
    )
    var employmentType by mutableStateOf(existingRecord?.employmentTypeEnum ?: StaffEmploymentType.REGULAR)
    var joiningDate by mutableStateOf(existingRecord?.joiningDate.orEmpty())
    var serviceStatus by mutableStateOf(existingRecord?.statusEnum ?: StaffServiceStatus.ACTIVE)

    var isClassTeacher by mutableStateOf(existingRecord?.isClassTeacher ?: false)
    var assignedClass by mutableStateOf(existingRecord?.assignedClass.orEmpty())
    var assignedSection by mutableStateOf(existingRecord?.assignedSection.orEmpty())
    var selectedSubjects by mutableStateOf(existingRecord?.assignedSubjects.orEmpty().toSet())
    var busRouteNo by mutableStateOf(existingRecord?.busRouteNo.orEmpty())

    var mobileNumber by mutableStateOf(existingRecord?.mobileNumber.orEmpty())
    var alternateMobile by mutableStateOf(existingRecord?.alternateMobile.orEmpty())
    var email by mutableStateOf(existingRecord?.email.orEmpty())
    var address by mutableStateOf(existingRecord?.address.orEmpty())
    var teacherPortalCode by mutableStateOf(existingRecord?.teacherPortalCode.orEmpty())
    var aadhaarLast4 by mutableStateOf(existingRecord?.aadhaarLast4.orEmpty())
    var samagraId by mutableStateOf(existingRecord?.samagraId.orEmpty())
    var remarks by mutableStateOf(existingRecord?.remarks.orEmpty())
    var validationError by mutableStateOf<String?>(null)

    fun validateAndBuild(existingRecord: StaffRecord?): StaffRecord? {
        val cleanCode = employeeCode.trim().uppercase()
        val cleanName = fullName.trim()
        val cleanDesig = designation.trim()
        return when {
            cleanCode.length < 2 -> {
                validationError = "कृपया कम से कम 2 अक्षरों का एम्प्लॉयी कोड दर्ज करें।"
                null
            }
            cleanName.isBlank() -> {
                validationError = "कृपया शिक्षक / स्टाफ का पूरा नाम दर्ज करें।"
                null
            }
            cleanDesig.isBlank() -> {
                validationError = "कृपया पदनाम (Designation) दर्ज करें।"
                null
            }
            else -> {
                validationError = null
                StaffRecord(
                    id = existingRecord?.id.orEmpty(),
                    ownerId = existingRecord?.ownerId.orEmpty(),
                    employeeCode = cleanCode,
                    fullName = cleanName,
                    fatherOrSpouseName = fatherOrSpouseName.trim(),
                    gender = gender.name,
                    dateOfBirth = dateOfBirth.trim(),
                    bloodGroup = bloodGroup.trim().uppercase(),
                    socialCategory = socialCategory.name,
                    staffCategory = staffCategory.name,
                    role = role.name,
                    designation = cleanDesig,
                    department = department.trim(),
                    qualification = qualification.trim(),
                    experienceYears = experienceYearsText.toIntOrNull()?.coerceIn(0, 60) ?: 0,
                    employmentType = employmentType.name,
                    joiningDate = joiningDate.trim(),
                    status = serviceStatus.name,
                    isClassTeacher = isClassTeacher,
                    assignedClass = assignedClass.trim(),
                    assignedSection = assignedSection.trim().uppercase(),
                    assignedSubjects = selectedSubjects.toList().sorted(),
                    busRouteNo = busRouteNo.trim().uppercase(),
                    mobileNumber = mobileNumber.trim(),
                    alternateMobile = alternateMobile.trim(),
                    email = email.trim().lowercase(),
                    address = address.trim(),
                    teacherPortalCode = teacherPortalCode.trim(),
                    aadhaarLast4 = aadhaarLast4.filter { it.isDigit() }.takeLast(4),
                    samagraId = samagraId.trim(),
                    remarks = remarks.trim()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffRecordFormScreen(
    existingRecord: StaffRecord?,
    allExistingRecords: List<StaffRecord>,
    canEdit: Boolean,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSave: (StaffRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val form = remember(existingRecord?.id) {
        StaffFormState(existingRecord, allExistingRecords)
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
                            text = if (form.isEditing) "स्टाफ रिकॉर्ड संपादित करें" else "नया स्टाफ / शिक्षक जोड़ें",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (form.isEditing) "Edit Staff / Teacher Profile" else "Add Staff / Teacher to Firestore Directory",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("staff_form_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "वापस जाएँ"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!canEdit) {
                item {
                    PermissionLockedBanner(
                        "स्टाफ / शिक्षक मास्टर रिकॉर्ड जोड़ने या संपादित करने का अधिकार केवल प्राचार्य / एडमिन के पास है।"
                    )
                }
            }

            if (!form.validationError.isNullOrBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                            .testTag("staff_form_error_banner")
                    ) {
                        Text(
                            text = form.validationError.orEmpty(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            item { StaffIdentitySection(form = form, allExistingRecords = allExistingRecords, canEdit = canEdit) }
            item { StaffServiceSection(form = form, allExistingRecords = allExistingRecords, canEdit = canEdit) }
            item { StaffAcademicSection(form = form, canEdit = canEdit) }
            item { StaffContactSection(form = form, canEdit = canEdit) }

            item {
                Button(
                    onClick = { form.validateAndBuild(existingRecord)?.let(onSave) },
                    enabled = canEdit && !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .heightIn(min = 54.dp)
                        .testTag("staff_form_save_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Firestore में सहेजा जा रहा है...")
                    } else {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (form.isEditing) "परिवर्तन सहेजें (Update Staff Record)" else "स्टाफ रिकॉर्ड सहेजें (Save Staff Record)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffIdentitySection(
    form: StaffFormState,
    allExistingRecords: List<StaffRecord>,
    canEdit: Boolean
) {
    StaffFormSectionCard(
        title = "1. पहचान एवं व्यक्तिगत विवरण (Identity & Personal)",
        icon = Icons.Default.Person
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = form.employeeCode,
                onValueChange = {
                    form.employeeCode = it.uppercase().take(40)
                    form.validationError = null
                },
                label = { Text("एम्प्लॉयी कोड * (Employee Code)") },
                placeholder = { Text("TCH-1001") },
                leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                singleLine = true,
                enabled = canEdit,
                modifier = Modifier
                    .weight(1f)
                    .testTag("staff_form_employee_code")
            )
            OutlinedButton(
                onClick = {
                    form.employeeCode = StaffRecordImportHelper.generateNextEmployeeCode(
                        form.staffCategory,
                        allExistingRecords
                    )
                },
                enabled = canEdit,
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .testTag("staff_form_auto_code_btn")
            ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = "कोड जनरेट करें", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("ऑटो")
            }
        }

        OutlinedTextField(
            value = form.fullName,
            onValueChange = {
                form.fullName = it.take(140)
                form.validationError = null
            },
            label = { Text("पूरा नाम * (Full Name)") },
            placeholder = { Text("उदा. सुनीता वर्मा") },
            singleLine = true,
            enabled = canEdit,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("staff_form_full_name")
        )

        OutlinedTextField(
            value = form.fatherOrSpouseName,
            onValueChange = { form.fatherOrSpouseName = it.take(140) },
            label = { Text("पिता / पति का नाम (Father / Spouse Name)") },
            singleLine = true,
            enabled = canEdit,
            modifier = Modifier.fillMaxWidth()
        )

        Text("लिंग (Gender)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudentGender.entries.forEach { g ->
                FilterChip(
                    selected = form.gender == g,
                    onClick = { if (canEdit) form.gender = g },
                    label = { Text(g.hindiLabel) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = form.dateOfBirth,
                onValueChange = { form.dateOfBirth = it.take(24) },
                label = { Text("जन्म तिथि (DD-MM-YYYY)") },
                placeholder = { Text("15-08-1988") },
                singleLine = true,
                enabled = canEdit,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = form.bloodGroup,
                onValueChange = { form.bloodGroup = it.uppercase().take(10) },
                label = { Text("ब्लड ग्रुप") },
                placeholder = { Text("B+") },
                singleLine = true,
                enabled = canEdit,
                modifier = Modifier.weight(0.75f)
            )
        }

        Text("वर्ग (Social Category)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudentCategory.entries.forEach { cat ->
                FilterChip(
                    selected = form.socialCategory == cat,
                    onClick = { if (canEdit) form.socialCategory = cat },
                    label = { Text(cat.name) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffServiceSection(
    form: StaffFormState,
    allExistingRecords: List<StaffRecord>,
    canEdit: Boolean
) {
    StaffFormSectionCard(
        title = "2. पद, विभाग एवं सेवा विवरण (Role & Service)",
        icon = Icons.Default.Work
    ) {
        Text("स्टाफ श्रेणी (Staff Category)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            StaffCategory.entries.forEach { cat ->
                FilterChip(
                    selected = form.staffCategory == cat,
                    onClick = {
                        if (canEdit) {
                            form.staffCategory = cat
                            if (!form.isEditing && form.employeeCode.contains("-")) {
                                form.employeeCode = StaffRecordImportHelper.generateNextEmployeeCode(cat, allExistingRecords)
                            }
                        }
                    },
                    label = { Text(cat.hindiLabel) },
                    modifier = Modifier.testTag("staff_form_cat_${cat.name}")
                )
            }
        }

        Text("विद्यालय भूमिका (Role)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            STAFF_FORM_ROLES.forEach { r ->
                FilterChip(
                    selected = form.role == r,
                    onClick = {
                        if (canEdit) {
                            form.role = r
                            if (form.designation.isBlank()) form.designation = r.hindiLabel
                        }
                    },
                    label = { Text(r.hindiLabel) }
                )
            }
        }

        OutlinedTextField(
            value = form.designation,
            onValueChange = {
                form.designation = it.take(100)
                form.validationError = null
            },
            label = { Text("पदनाम * (Designation)") },
            placeholder = { Text("उदा. माध्यमिक शिक्षक (गणित)") },
            singleLine = true,
            enabled = canEdit,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("staff_form_designation")
        )

        Text("विभाग / विंग (Department)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DEFAULT_STAFF_DEPARTMENTS.forEach { dept ->
                FilterChip(
                    selected = form.department == dept,
                    onClick = { if (canEdit) form.department = dept },
                    label = { Text(dept) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = form.qualification,
                onValueChange = { form.qualification = it.take(140) },
                label = { Text("योग्यता (Qualification)") },
                placeholder = { Text("M.Sc., B.Ed.") },
                singleLine = true,
                enabled = canEdit,
                modifier = Modifier.weight(1.3f)
            )
            OutlinedTextField(
                value = form.experienceYearsText,
                onValueChange = { form.experienceYearsText = it.filter { c -> c.isDigit() }.take(2) },
                label = { Text("अनुभव (वर्ष)") },
                placeholder = { Text("8") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                enabled = canEdit,
                modifier = Modifier.weight(0.7f)
            )
        }

        Text("सेवा प्रकार (Employment Type)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            StaffEmploymentType.entries.forEach { et ->
                FilterChip(
                    selected = form.employmentType == et,
                    onClick = { if (canEdit) form.employmentType = et },
                    label = { Text(et.hindiLabel) }
                )
            }
        }

        OutlinedTextField(
            value = form.joiningDate,
            onValueChange = { form.joiningDate = it.take(24) },
            label = { Text("कार्यग्रहण तिथि (Joining Date DD-MM-YYYY)") },
            placeholder = { Text("01-07-2020") },
            singleLine = true,
            enabled = canEdit,
            modifier = Modifier.fillMaxWidth()
        )

        Text("सेवा स्थिति (Service Status)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            StaffServiceStatus.entries.forEach { st ->
                FilterChip(
                    selected = form.serviceStatus == st,
                    onClick = { if (canEdit) form.serviceStatus = st },
                    label = { Text(st.hindiLabel) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffAcademicSection(
    form: StaffFormState,
    canEdit: Boolean
) {
    StaffFormSectionCard(
        title = "3. कक्षा, विषय एवं परिवहन दायित्व (Academic & Bus Duty)",
        icon = Icons.Default.School
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "कक्षा शिक्षक (Class Teacher)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "यदि यह शिक्षक किसी कक्षा के कक्षाध्यापक हैं तो चालू करें",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = form.isClassTeacher,
                onCheckedChange = { if (canEdit) form.isClassTeacher = it },
                enabled = canEdit,
                modifier = Modifier.testTag("staff_form_class_teacher_switch")
            )
        }

        Text("आवंटित कक्षा (Assigned Class)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(
                selected = form.assignedClass.isBlank(),
                onClick = { if (canEdit) form.assignedClass = "" },
                label = { Text("कोई नहीं") }
            )
            SCHOOL_CLASSES.forEach { cls ->
                FilterChip(
                    selected = form.assignedClass == cls,
                    onClick = { if (canEdit) form.assignedClass = cls },
                    label = { Text("कक्षा $cls") }
                )
            }
        }

        if (form.assignedClass.isNotBlank()) {
            Text("सेक्शन (Section)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SCHOOL_SECTIONS.forEach { sec ->
                    FilterChip(
                        selected = form.assignedSection == sec,
                        onClick = { if (canEdit) form.assignedSection = sec },
                        label = { Text("सेक्शन $sec") }
                    )
                }
            }
        }

        Text("पढ़ाए जाने वाले विषय (Assigned Subjects)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DEFAULT_TEACHING_SUBJECTS.forEach { subj ->
                val isSel = subj in form.selectedSubjects
                FilterChip(
                    selected = isSel,
                    onClick = {
                        if (canEdit) {
                            form.selectedSubjects = if (isSel) form.selectedSubjects - subj else form.selectedSubjects + subj
                        }
                    },
                    leadingIcon = if (isSel) {
                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null,
                    label = { Text(subj) }
                )
            }
        }

        OutlinedTextField(
            value = form.busRouteNo,
            onValueChange = { form.busRouteNo = it.uppercase().take(40) },
            label = { Text("बस रूट नंबर (Bus Route No — परिवहन स्टाफ हेतु)") },
            placeholder = { Text("R-01") },
            leadingIcon = { Icon(Icons.Default.DirectionsBus, contentDescription = null) },
            singleLine = true,
            enabled = canEdit,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun StaffContactSection(
    form: StaffFormState,
    canEdit: Boolean
) {
    StaffFormSectionCard(
        title = "4. संपर्क एवं आधिकारिक विवरण (Contact & Official IDs)",
        icon = Icons.Default.Call
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = form.mobileNumber,
                onValueChange = { form.mobileNumber = it.filter { c -> c.isDigit() || c == '+' }.take(15) },
                label = { Text("मोबाइल नंबर") },
                placeholder = { Text("9826012345") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                enabled = canEdit,
                modifier = Modifier
                    .weight(1f)
                    .testTag("staff_form_mobile")
            )
            OutlinedTextField(
                value = form.alternateMobile,
                onValueChange = { form.alternateMobile = it.filter { c -> c.isDigit() || c == '+' }.take(15) },
                label = { Text("वैकल्पिक मोबाइल") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                enabled = canEdit,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = form.email,
            onValueChange = { form.email = it.trim().take(160) },
            label = { Text("ईमेल आईडी (Email)") },
            placeholder = { Text("teacher@school.edu") },
            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            enabled = canEdit,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("staff_form_email")
        )

        OutlinedTextField(
            value = form.address,
            onValueChange = { form.address = it.take(300) },
            label = { Text("निवास पता (Address)") },
            minLines = 2,
            maxLines = 3,
            enabled = canEdit,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = form.teacherPortalCode,
                onValueChange = { form.teacherPortalCode = it.take(40) },
                label = { Text("शिक्षा पोर्टल कोड") },
                singleLine = true,
                enabled = canEdit,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = form.aadhaarLast4,
                onValueChange = { form.aadhaarLast4 = it.filter { c -> c.isDigit() }.take(4) },
                label = { Text("आधार अंतिम 4 अंक") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                enabled = canEdit,
                modifier = Modifier.weight(0.9f)
            )
        }

        OutlinedTextField(
            value = form.samagraId,
            onValueChange = { form.samagraId = it.take(20) },
            label = { Text("समग्र आईडी (Samagra ID)") },
            singleLine = true,
            enabled = canEdit,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = form.remarks,
            onValueChange = { form.remarks = it.take(400) },
            label = { Text("अतिरिक्त टिप्पणी (Remarks)") },
            minLines = 2,
            maxLines = 3,
            enabled = canEdit,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun StaffFormSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            content()
        }
    }
}
