package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EffectivePermissions
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.Student
import com.example.ui.components.StudentAvatar
import com.example.ui.components.StudentWhatsAppIconButton
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.StudentContactFilter
import com.example.util.StudentContactMetrics
import com.example.util.StudentSortOption

/**
 * Contact completeness filter chips + sort order dropdown bar for the Student Database Manager.
 */
@Composable
fun StudentDatabaseFilterStrip(
    contactMetrics: StudentContactMetrics,
    selectedContactFilter: StudentContactFilter,
    selectedSortOption: StudentSortOption,
    onSelectContactFilter: (StudentContactFilter) -> Unit,
    onSelectSortOption: (StudentSortOption) -> Unit,
    modifier: Modifier = Modifier
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(StudentContactFilter.entries) { filter ->
                    val badgeCount = when (filter) {
                        StudentContactFilter.ALL -> contactMetrics.totalStudents
                        StudentContactFilter.WITH_MOBILE -> contactMetrics.withMobileCount
                        StudentContactFilter.MISSING_MOBILE -> contactMetrics.missingMobileCount
                        StudentContactFilter.WITH_EMAIL -> contactMetrics.withEmailCount
                    }
                    FilterChip(
                        selected = selectedContactFilter == filter,
                        onClick = { onSelectContactFilter(filter) },
                        label = { Text("${filter.hindiLabel} ($badgeCount)") },
                        modifier = Modifier.testTag("contact_filter_${filter.name}")
                    )
                }
            }

            Box {
                OutlinedButton(
                    onClick = { sortMenuExpanded = true },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("student_sort_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = "क्रम बदलें",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = selectedSortOption.hindiLabel,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false }
                ) {
                    StudentSortOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text("${option.hindiLabel} (${option.englishLabel})") },
                            onClick = {
                                onSelectSortOption(option)
                                sortMenuExpanded = false
                            },
                            modifier = Modifier.testTag("sort_option_${option.name}")
                        )
                    }
                }
            }
        }
    }
}

/**
 * Wide-screen / Desktop / Tablet 2-pane Student Database Table + Contact Detail Inspector.
 * Displays structured columns (Roll No, Student Name, Class-Section, Contact Details, Actions)
 * on the left and a live inspector card on the right for fast admin workflows.
 */
@Composable
fun StudentDatabaseDesktopTable(
    students: List<Student>,
    selectedStudentId: String?,
    permissions: EffectivePermissions,
    canSendWhatsApp: Boolean,
    onSelectRow: (Student) -> Unit,
    onOpenFullProfile: (Student) -> Unit,
    onQuickEdit: (Student) -> Unit,
    onRequestDelete: (Student) -> Unit,
    onCallStudent: (Student) -> Unit,
    onWhatsAppStudent: (Student) -> Unit,
    onEmailStudent: (Student) -> Unit,
    onOpenMaps: (Student) -> Unit,
    modifier: Modifier = Modifier,
    canEditStudent: (Student) -> Boolean = { permissions.canEditAnyStudentField },
    canWhatsAppStudent: (Student) -> Boolean = { canSendWhatsApp },
    schoolNameHi: String = SCHOOL_FULL_NAME_HI,
    onShowMessage: (String) -> Unit = {}
) {
    val activeStudent = remember(students, selectedStudentId) {
        students.firstOrNull { it.id == selectedStudentId } ?: students.firstOrNull()
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Left Pane: Structured Database Table
        Card(
            modifier = Modifier
                .weight(1.45f)
                .testTag("student_database_desktop_table"),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Table Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "रोल",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(56.dp)
                    )
                    Text(
                        text = "विद्यार्थी का नाम",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1.25f)
                    )
                    Text(
                        text = "कक्षा",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(86.dp)
                    )
                    Text(
                        text = "संपर्क विवरण (Contact)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1.4f)
                    )
                    Text(
                        text = "एक्शन",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(140.dp)
                    )
                }

                HorizontalDivider()

                students.forEachIndexed { idx, student ->
                    val isSelected = activeStudent?.id == student.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                when {
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    idx % 2 == 1 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                    else -> MaterialTheme.colorScheme.surface
                                }
                            )
                            .clickable { onSelectRow(student) }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("desktop_student_row_${student.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = student.rollNo.ifBlank { "—" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.width(56.dp)
                        )
                        Column(modifier = Modifier.weight(1.25f)) {
                            Text(
                                text = student.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (student.fatherName.isNotBlank()) {
                                Text(
                                    text = "पिता: ${student.fatherName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (student.isMinorityEffective) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    Text(
                                        text = "अल्पसंख्यक: ${student.effectiveMinorityCommunity.englishLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.width(78.dp)
                        ) {
                            Text(
                                text = "${student.className}-${student.section}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1.4f)) {
                            val phone = student.mobileNumber.ifBlank { student.alternateMobile }
                            Text(
                                text = phone.ifBlank { "मोबाइल दर्ज नहीं" },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (phone.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (phone.isNotBlank()) MaterialTheme.colorScheme.onSurface else CrimsonAbsent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val secondaryContact = listOf(student.email, student.villageName)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            if (secondaryContact.isNotBlank()) {
                                Text(
                                    text = secondaryContact,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.width(140.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StudentWhatsAppIconButton(
                                student = student,
                                visible = canWhatsAppStudent(student),
                                schoolNameHi = schoolNameHi,
                                onShowMessage = onShowMessage,
                                compact = true
                            )
                            val canEditRow = canEditStudent(student)
                            if (canEditRow) {
                                IconButton(
                                    onClick = { onQuickEdit(student) },
                                    modifier = Modifier.testTag("desktop_edit_student_${student.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "एडिट करें",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (permissions.canDeleteStudent && canEditRow) {
                                IconButton(
                                    onClick = { onRequestDelete(student) },
                                    modifier = Modifier.testTag("desktop_delete_student_${student.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "हटाएं",
                                        tint = CrimsonAbsent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (idx < students.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    }
                }
            }
        }

        // Right Pane: Selected Student Contact & Record Inspector
        if (activeStudent != null) {
            StudentInspectorPane(
                student = activeStudent,
                permissions = permissions,
                canSendWhatsApp = canWhatsAppStudent(activeStudent),
                canEditThisStudent = canEditStudent(activeStudent),
                onOpenFullProfile = { onOpenFullProfile(activeStudent) },
                onQuickEdit = { onQuickEdit(activeStudent) },
                onRequestDelete = { onRequestDelete(activeStudent) },
                onCallStudent = { onCallStudent(activeStudent) },
                onWhatsAppStudent = { onWhatsAppStudent(activeStudent) },
                onEmailStudent = { onEmailStudent(activeStudent) },
                onOpenMaps = { onOpenMaps(activeStudent) },
                modifier = Modifier.weight(0.95f)
            )
        }
    }
}

@Composable
private fun StudentInspectorPane(
    student: Student,
    permissions: EffectivePermissions,
    canSendWhatsApp: Boolean,
    canEditThisStudent: Boolean,
    onOpenFullProfile: () -> Unit,
    onQuickEdit: () -> Unit,
    onRequestDelete: () -> Unit,
    onCallStudent: () -> Unit,
    onWhatsAppStudent: () -> Unit,
    onEmailStudent: () -> Unit,
    onOpenMaps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasPhone = com.example.util.StudentWhatsAppHelper.hasValidStudentWhatsAppPhone(student) ||
        student.mobileNumber.isNotBlank() || student.alternateMobile.isNotBlank()
    val hasValidWa = com.example.util.StudentWhatsAppHelper.hasValidStudentWhatsAppPhone(student)
    Card(
        modifier = modifier.testTag("student_inspector_pane"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StudentAvatar(
                    name = student.name,
                    photoBase64 = student.photoBase64,
                    thumbnailBase64 = student.photoThumbnailBase64,
                    size = 56.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "कक्षा ${student.className}-${student.section} • रोल नं. ${student.rollNo.ifBlank { "—" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (student.fatherName.isNotBlank()) {
                        Text(
                            text = "पिता: ${student.fatherName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "सामाजिक वर्ग: ${student.category.ifBlank { "—" }} • अल्पसंख्यक: ${student.minorityFullDisplay}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (student.isMinorityEffective) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (student.isMinorityEffective) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider()

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.ContactPhone, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    text = "संपर्क विवरण (Contact Details)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            InspectorDetailRow(Icons.Default.Phone, "प्राथमिक मोबाइल", student.mobileNumber.ifBlank { "दर्ज नहीं" })
            if (student.alternateMobile.isNotBlank()) {
                InspectorDetailRow(Icons.Default.Phone, "वैकल्पिक मोबाइल", student.alternateMobile)
            }
            InspectorDetailRow(Icons.Default.Email, "ईमेल आईडी", student.email.ifBlank { "दर्ज नहीं" })
            InspectorDetailRow(Icons.Default.LocationOn, "गांव / मोहल्ला", student.villageName.ifBlank { "दर्ज नहीं" })
            if (student.address.isNotBlank()) {
                InspectorDetailRow(Icons.Default.Home, "पूरा पता", student.address)
            }

            // Quick Contact Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hasPhone) {
                    OutlinedButton(
                        onClick = onCallStudent,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("कॉल", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (canSendWhatsApp) {
                    OutlinedButton(
                        onClick = onWhatsAppStudent,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Chat,
                            contentDescription = if (hasValidWa) "WhatsApp" else "नंबर दर्ज नहीं",
                            tint = if (hasValidWa) EmeraldPresent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (hasValidWa) "WhatsApp" else "नंबर नहीं",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasValidWa) EmeraldPresent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
                if (student.email.isNotBlank()) {
                    OutlinedButton(
                        onClick = onEmailStudent,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ईमेल", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenFullProfile,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("inspector_full_profile_button")
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("पूर्ण प्रोफ़ाइल", style = MaterialTheme.typography.labelMedium)
                }
                if (canEditThisStudent) {
                    OutlinedButton(
                        onClick = onQuickEdit,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inspector_quick_edit_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("त्वरित एडिट", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (permissions.canDeleteStudent && canEditThisStudent) {
                OutlinedButton(
                    onClick = onRequestDelete,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inspector_delete_button")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = CrimsonAbsent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("डेटाबेस से हटाएं", color = CrimsonAbsent, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun InspectorDetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
