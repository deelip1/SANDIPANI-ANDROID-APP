package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.FlowRow
import com.example.data.model.BusRoute
import com.example.data.model.MinorityCommunity
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.Student
import com.example.data.model.TransportMode
import com.example.ui.components.StudentBusRoutePickerSection
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.StudentDatabaseHelper
import com.example.util.StudentEntryValidationResult

/**
 * Rapid-entry Material 3 dialog for adding or editing a student's core database fields
 * (Name, Roll Number, Class & Section, and Contact Details: Primary Mobile, Alternate Mobile,
 * Email, Village, and Address) directly in Cloud Firestore.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentQuickDatabaseDialog(
    editingStudent: Student?,
    existingStudents: List<Student>,
    initialClass: String = "1",
    initialSection: String = "A",
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (student: Student, isEdit: Boolean) -> Unit,
    onOpenFullProfileForm: (() -> Unit)? = null,
    busRoutes: List<BusRoute> = emptyList()
) {
    val isEditing = editingStudent != null
    val base = editingStudent ?: Student(
        className = initialClass.takeIf { it != "ALL" && it.isNotBlank() } ?: "1",
        section = initialSection.takeIf { it != "ALL" && it.isNotBlank() } ?: "A",
        transportMode = TransportMode.SELF.name
    )

    var name by remember(editingStudent?.id) { mutableStateOf(base.name) }
    var fatherName by remember(editingStudent?.id) { mutableStateOf(base.fatherName) }
    var className by remember(editingStudent?.id) { mutableStateOf(base.className.ifBlank { "1" }) }
    var section by remember(editingStudent?.id) { mutableStateOf(base.section.ifBlank { "A" }) }
    var rollNo by remember(editingStudent?.id) {
        mutableStateOf(
            if (isEditing) base.rollNo
            else StudentDatabaseHelper.suggestNextRollNo(existingStudents, base.className.ifBlank { "1" }, base.section.ifBlank { "A" })
        )
    }
    var mobileNumber by remember(editingStudent?.id) { mutableStateOf(base.mobileNumber) }
    var alternateMobile by remember(editingStudent?.id) { mutableStateOf(base.alternateMobile) }
    var email by remember(editingStudent?.id) { mutableStateOf(base.email) }
    var villageName by remember(editingStudent?.id) { mutableStateOf(base.villageName) }
    var address by remember(editingStudent?.id) { mutableStateOf(base.address) }
    var busRouteNo by remember(editingStudent?.id) { mutableStateOf(base.busRouteNo) }
    var busStopName by remember(editingStudent?.id) { mutableStateOf(base.busStopName) }
    var transportMode by remember(editingStudent?.id) { mutableStateOf(base.transportMode) }
    var isMinority by remember(editingStudent?.id) { mutableStateOf(base.isMinority) }
    var minorityCommunity by remember(editingStudent?.id) {
        mutableStateOf(
            if (base.isMinority) base.effectiveMinorityCommunity.canonicalValue else ""
        )
    }
    var validation by remember(editingStudent?.id) { mutableStateOf(StudentEntryValidationResult()) }

    val suggestedNextRoll = remember(existingStudents, className, section) {
        StudentDatabaseHelper.suggestNextRollNo(existingStudents, className, section)
    }
    val duplicateRollStudent = remember(existingStudents, className, section, rollNo, editingStudent?.id) {
        StudentDatabaseHelper.findDuplicateRollStudent(
            existingStudents = existingStudents,
            className = className,
            section = section,
            rollNo = rollNo,
            excludeStudentId = editingStudent?.id
        )
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.School,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isEditing) "विद्यार्थी रिकॉर्ड त्वरित अपडेट" else "त्वरित विद्यार्थी प्रविष्टि (Quick Add)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "नाम • रोल नंबर • कक्षा • संपर्क विवरण (Firestore)",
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
                // 1. Student Name & Guardian Name
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (validation.nameError != null) validation = validation.copy(nameError = null)
                    },
                    label = { Text("विद्यार्थी का नाम (Student Name)*") },
                    placeholder = { Text("उदा. आरव शर्मा") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    isError = validation.nameError != null,
                    supportingText = validation.nameError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_student_name_input")
                )

                OutlinedTextField(
                    value = fatherName,
                    onValueChange = { fatherName = it },
                    label = { Text("पिता / अभिभावक का नाम (Father / Guardian)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_student_father_input")
                )

                // 2. Roll Number with 1-tap Next Suggestion
                OutlinedTextField(
                    value = rollNo,
                    onValueChange = {
                        rollNo = it.take(20)
                        if (validation.rollError != null) validation = validation.copy(rollError = null)
                    },
                    label = { Text("रोल नंबर (Roll Number)*") },
                    placeholder = { Text("उदा. $suggestedNextRoll") },
                    leadingIcon = { Icon(Icons.Default.Numbers, contentDescription = null) },
                    trailingIcon = {
                        if (rollNo != suggestedNextRoll) {
                            TextButton(
                                onClick = {
                                    rollNo = suggestedNextRoll
                                    validation = validation.copy(rollError = null)
                                },
                                modifier = Modifier.testTag("quick_suggest_roll_button")
                            ) {
                                Text("#$suggestedNextRoll")
                            }
                        }
                    },
                    isError = validation.rollError != null,
                    supportingText = validation.rollError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_student_roll_input")
                )

                if (duplicateRollStudent != null) {
                    Surface(
                        color = SaffronContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = SaffronGold, modifier = Modifier.size(16.dp))
                            Text(
                                text = "कक्षा $className-$section में रोल $rollNo पहले से '${duplicateRollStudent.name}' के पास है।",
                                style = MaterialTheme.typography.labelSmall,
                                color = SaffronGold
                            )
                        }
                    }
                }

                // 3. Class & Section Chips
                Text(
                    text = "कक्षा चुनें (Class)*",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SCHOOL_CLASSES) { cls ->
                        FilterChip(
                            selected = className == cls,
                            onClick = { className = cls },
                            label = { Text(cls) },
                            modifier = Modifier.testTag("quick_class_chip_$cls")
                        )
                    }
                }

                Text(
                    text = "सेक्शन (Section)*",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SCHOOL_SECTIONS.forEach { sec ->
                        FilterChip(
                            selected = section == sec,
                            onClick = { section = sec },
                            label = { Text(sec) },
                            modifier = Modifier.testTag("quick_section_chip_$sec")
                        )
                    }
                }

                // 3b. Minority Category (Separate from Social Category)
                Text(
                    text = "अल्पसंख्यक वर्ग (Minority Category)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isMinority,
                        onClick = {
                            isMinority = false
                            minorityCommunity = ""
                        },
                        label = { Text("नहीं (No)") },
                        modifier = Modifier.testTag("quick_minority_no_chip")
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
                        modifier = Modifier.testTag("quick_minority_yes_chip")
                    )
                }
                if (isMinority) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MinorityCommunity.SELECTABLE_COMMUNITIES.forEach { comm ->
                            FilterChip(
                                selected = MinorityCommunity.safeValueOf(minorityCommunity) == comm,
                                onClick = { minorityCommunity = comm.canonicalValue },
                                label = { Text(comm.bilingualLabel) },
                                modifier = Modifier.testTag("quick_minority_comm_${comm.name.lowercase()}")
                            )
                        }
                    }
                }

                StudentBusRoutePickerSection(
                    busRoutes = busRoutes,
                    selectedRouteNo = busRouteNo,
                    selectedStopName = busStopName,
                    transportMode = transportMode,
                    enabled = !isBusy,
                    testTagPrefix = "quick_student",
                    onRouteSelected = { nextRoute, nextStop, nextMode ->
                        busRouteNo = nextRoute
                        busStopName = nextStop
                        transportMode = nextMode
                    }
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                // 4. Contact Details Section
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContactPhone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "संपर्क विवरण (Contact Details)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedTextField(
                    value = mobileNumber,
                    onValueChange = {
                        mobileNumber = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15)
                        if (validation.mobileError != null) validation = validation.copy(mobileError = null)
                    },
                    label = { Text("प्राथमिक मोबाइल नंबर (Primary Mobile)*") },
                    placeholder = { Text("10 अंकों का मोबाइल नंबर") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    isError = validation.mobileError != null,
                    supportingText = validation.mobileError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_student_mobile_input")
                )

                OutlinedTextField(
                    value = alternateMobile,
                    onValueChange = {
                        alternateMobile = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15)
                        if (validation.alternateMobileError != null) {
                            validation = validation.copy(alternateMobileError = null)
                        }
                    },
                    label = { Text("वैकल्पिक / अभिभावक मोबाइल (Alternate Mobile)") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    isError = validation.alternateMobileError != null,
                    supportingText = validation.alternateMobileError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_student_alt_mobile_input")
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it.take(150)
                        if (validation.emailError != null) validation = validation.copy(emailError = null)
                    },
                    label = { Text("ईमेल आईडी (Email Address)") },
                    placeholder = { Text("student@example.com") },
                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                    isError = validation.emailError != null,
                    supportingText = validation.emailError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_student_email_input")
                )

                OutlinedTextField(
                    value = villageName,
                    onValueChange = { villageName = it.take(100) },
                    label = { Text("गांव / मोहल्ला (Village / Locality)") },
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_student_village_input")
                )

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it.take(300) },
                    label = { Text("पूरा पता (Full Address)") },
                    leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_student_address_input")
                )

                if (onOpenFullProfileForm != null) {
                    Spacer(Modifier.height(2.dp))
                    OutlinedButton(
                        onClick = onOpenFullProfileForm,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_open_full_profile_button")
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("पूर्ण प्रोफ़ाइल फ़ॉर्म खोलें (आधार/समग्र/दस्तावेज़)")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = StudentDatabaseHelper.validateStudentDatabaseEntry(
                        name = name,
                        rollNo = rollNo,
                        className = className,
                        section = section,
                        mobileNumber = mobileNumber,
                        alternateMobile = alternateMobile,
                        email = email,
                        requireRollNo = !isEditing,
                        requirePrimaryMobile = false
                    )
                    validation = result
                    if (result.isValid) {
                        val prepared = base.copy(
                            name = name.trim(),
                            fatherName = fatherName.trim(),
                            rollNo = rollNo.trim(),
                            className = className.trim(),
                            section = section.trim(),
                            busRouteNo = busRouteNo.trim(),
                            busStopName = busStopName.trim(),
                            transportMode = transportMode,
                            mobileNumber = mobileNumber.trim(),
                            alternateMobile = alternateMobile.trim(),
                            email = email.trim(),
                            villageName = villageName.trim(),
                            address = address.trim(),
                            isMinority = isMinority,
                            minorityCommunity = if (isMinority) {
                                minorityCommunity.ifBlank { MinorityCommunity.MUSLIM.canonicalValue }
                            } else {
                                ""
                            }
                        )
                        onSave(prepared, isEditing)
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("quick_student_save_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("सेव हो रहा...")
                } else {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isEditing) "अपडेट करें" else "सेव करें")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.testTag("quick_student_cancel_button")
            ) {
                Text("रद्द करें")
            }
        }
    )
}

@Composable
fun DeleteStudentConfirmDialog(
    student: Student,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.DeleteForever,
                contentDescription = null,
                tint = CrimsonAbsent
            )
        },
        title = {
            Text(
                text = "विद्यार्थी रिकॉर्ड हटाएं?",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "'${student.name}' (कक्षा ${student.className}-${student.section}, रोल नं. ${student.rollNo.ifBlank { "—" }}) का डेटाबेस रिकॉर्ड Firestore से स्थायी रूप से हट जाएगा। क्या आप जारी रखना चाहते हैं?"
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAbsent),
                modifier = Modifier.testTag("confirm_delete_student_button")
            ) {
                Text("हाँ, हटाएं (Delete)")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.testTag("cancel_delete_student_button")
            ) {
                Text("नहीं")
            }
        }
    )
}
