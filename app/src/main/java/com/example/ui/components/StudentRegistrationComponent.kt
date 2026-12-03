package com.example.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.Student
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.StudentDatabaseHelper

/**
 * Reusable Jetpack Compose Student Registration UI Component capturing:
 * - Student Name
 * - Class & Section (Dropdown + Quick Chips)
 * - Roll Number (with smart next-roll suggestion & duplicate warning)
 * - Date of Birth (with Material 3 DatePickerDialog + DD/MM/YYYY validation + live age badge)
 *
 * Supports both standalone registration (with built-in Firestore Save CTA) and embedded usage
 * inside full profile screens such as [com.example.ui.screens.AddStudentScreen].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentRegistrationFormCard(
    studentName: String,
    onStudentNameChange: (String) -> Unit,
    className: String,
    onClassNameChange: (String) -> Unit,
    section: String,
    onSectionChange: (String) -> Unit,
    rollNo: String,
    onRollNoChange: (String) -> Unit,
    dateOfBirth: String,
    onDateOfBirthChange: (String) -> Unit,
    suggestedNextRoll: String,
    duplicateRollStudent: Student?,
    nameError: String? = null,
    rollError: String? = null,
    dateOfBirthError: String? = null,
    showSubmitButton: Boolean = false,
    isBusy: Boolean = false,
    canSubmit: Boolean = true,
    submitLabel: String = "विद्यार्थी पंजीकृत करें (Save to Firestore)",
    onSubmit: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var classDropdownExpanded by remember { mutableStateOf(false) }
    var showDobPickerDialog by remember { mutableStateOf(false) }

    val calculatedAge = remember(dateOfBirth) {
        StudentDatabaseHelper.calculateAgeYears(dateOfBirth)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("student_registration_form_card"),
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
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "विद्यार्थी पंजीकरण (Student Registration)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "नाम, कक्षा, रोल नंबर एवं जन्म तिथि दर्ज कर Firestore में सेव करें",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. Student Name
            OutlinedTextField(
                value = studentName,
                onValueChange = onStudentNameChange,
                label = { Text("विद्यार्थी का नाम (Student Name)*") },
                placeholder = { Text("उदा. आरव शर्मा") },
                leadingIcon = {
                    Icon(Icons.Default.Person, contentDescription = null)
                },
                isError = nameError != null,
                supportingText = nameError?.let { msg -> { Text(msg) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_student_name_input")
            )

            // 2. Class Selector (Dropdown + Quick Chips)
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
                                onClassNameChange(cls)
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
                        onClick = { onClassNameChange(cls) },
                        label = { Text(cls) },
                        modifier = Modifier.testTag("add_class_chip_$cls")
                    )
                }
            }

            // Section Selector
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
                            onClick = { onSectionChange(sec) },
                            label = { Text("सेक्शन $sec") },
                            modifier = Modifier.testTag("add_section_chip_$sec")
                        )
                    }
                }
            }

            // 3. Roll Number + Smart Suggestion Chip
            OutlinedTextField(
                value = rollNo,
                onValueChange = { onRollNoChange(it.take(20)) },
                label = { Text("रोल नंबर (Roll Number)*") },
                placeholder = { Text("उदा. $suggestedNextRoll") },
                leadingIcon = {
                    Icon(Icons.Default.Numbers, contentDescription = null)
                },
                trailingIcon = {
                    if (rollNo.isBlank() || rollNo != suggestedNextRoll) {
                        TextButton(
                            onClick = { onRollNoChange(suggestedNextRoll) },
                            modifier = Modifier.testTag("suggest_roll_button")
                        ) {
                            Text("सुझाव #$suggestedNextRoll")
                        }
                    }
                },
                isError = rollError != null,
                supportingText = {
                    when {
                        rollError != null -> Text(rollError)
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

            // 4. Date of Birth with Material 3 DatePickerDialog + Live Age Badge
            OutlinedTextField(
                value = dateOfBirth,
                onValueChange = { input ->
                    val cleaned = input.filter { ch -> ch.isDigit() || ch == '/' || ch == '-' }.take(10)
                    onDateOfBirthChange(cleaned)
                },
                label = { Text("जन्म तिथि (Date of Birth — DD/MM/YYYY)*") },
                placeholder = { Text("उदा. 15/08/2014 या कैलेंडर से चुनें") },
                leadingIcon = {
                    Icon(Icons.Default.Cake, contentDescription = null)
                },
                trailingIcon = {
                    IconButton(
                        onClick = { showDobPickerDialog = true },
                        modifier = Modifier.testTag("student_dob_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "कैलेंडर से जन्म तिथि चुनें",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                isError = dateOfBirthError != null,
                supportingText = {
                    when {
                        dateOfBirthError != null -> Text(dateOfBirthError)
                        calculatedAge != null -> Text(
                            text = "मान्य जन्म तिथि • अनुमानित आयु: $calculatedAge वर्ष",
                            color = EmeraldPresent
                        )
                        else -> Text("कैलेंडर आइकन पर टैप करें या DD/MM/YYYY प्रारूप में दर्ज करें")
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_dob_input")
            )

            if (calculatedAge != null && dateOfBirthError == null) {
                Surface(
                    color = EmeraldPresentContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cake,
                            contentDescription = null,
                            tint = OnEmeraldPresentContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "जन्म तिथि सत्यापित: $dateOfBirth (आयु $calculatedAge वर्ष)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = OnEmeraldPresentContainer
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

            if (showSubmitButton && onSubmit != null) {
                Spacer(Modifier.height(2.dp))
                Button(
                    onClick = onSubmit,
                    enabled = !isBusy && canSubmit,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("student_registration_submit_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Firestore में सेव हो रहा है...")
                    } else {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = submitLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (showDobPickerDialog) {
        StudentDobDatePickerDialog(
            initialDateOfBirth = dateOfBirth,
            onDismiss = { showDobPickerDialog = false },
            onDateSelected = { formatted ->
                onDateOfBirthChange(formatted)
                showDobPickerDialog = false
            }
        )
    }
}

/**
 * Reusable Material 3 DatePickerDialog restricted to valid past student birth dates.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDobDatePickerDialog(
    initialDateOfBirth: String,
    onDismiss: () -> Unit,
    onDateSelected: (String) -> Unit
) {
    val todayUtc = remember { System.currentTimeMillis() }
    val initialMillis = remember(initialDateOfBirth) {
        StudentDatabaseHelper.parseDateOfBirthToUtcMillis(initialDateOfBirth)
            ?: StudentDatabaseHelper.parseDateOfBirthToUtcMillis("01/01/2014")
    }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis,
        yearRange = 1995..2028,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayUtc
        }
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val selected = datePickerState.selectedDateMillis
                    if (selected != null) {
                        onDateSelected(StudentDatabaseHelper.formatDateOfBirthFromUtcMillis(selected))
                    } else {
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("confirm_student_dob_picker")
            ) {
                Text("चुनें (Select)")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_student_dob_picker")
            ) {
                Text("रद्द करें")
            }
        }
    ) {
        DatePicker(
            state = datePickerState,
            title = {
                Text(
                    text = "विद्यार्थी की जन्म तिथि चुनें (Date of Birth)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 24.dp, top = 16.dp, end = 12.dp)
                )
            }
        )
    }
}
