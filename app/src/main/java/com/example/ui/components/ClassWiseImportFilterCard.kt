package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.example.data.model.TransportMode
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.ImportBusFilter
import com.example.util.ImportCompletenessFilter
import com.example.util.IndexedImportStudent
import com.example.util.ParsedSpreadsheetSheet
import com.example.util.StudentImportFilterCriteria

/**
 * Interactive Class-Wise Student Data Filter & Row Selector Card for Batch Import.
 * Lets teachers and admins filter parsed spreadsheet records by Excel sheet, Class,
 * Section, Gender, Bus route, Completeness, Duplicates, and Search query before saving
 * the selected filtered students into Firestore.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClassWiseImportFilterCard(
    sheets: List<ParsedSpreadsheetSheet>,
    selectedSheetIndex: Int,
    onSelectSheetIndex: (Int) -> Unit,
    classCounts: List<Pair<String, Int>>,
    totalParsedCount: Int,
    duplicateCount: Int,
    filteredStudents: List<IndexedImportStudent>,
    excludedIndices: Set<Int>,
    criteria: StudentImportFilterCriteria,
    onUpdateCriteria: (StudentImportFilterCriteria) -> Unit,
    onToggleRowSelection: (Int) -> Unit,
    onSelectAllFiltered: () -> Unit,
    onDeselectAllFiltered: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAllFilteredRows by remember { mutableStateOf(false) }

    val selectedInFilteredCount = filteredStudents.count { it.index !in excludedIndices }
    val groupedByClass = remember(filteredStudents) {
        filteredStudents.groupBy { it.student.className.ifBlank { "1" } }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("class_wise_import_filter_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "कक्षा-वार फ़िल्टर एवं चयन (Class-Wise Filter)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "फ़िल्टर किए गए: ${filteredStudents.size} / $totalParsedCount • डेटाबेस हेतु चयनित: $selectedInFilteredCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (criteria != StudentImportFilterCriteria()) {
                    TextButton(
                        onClick = { onUpdateCriteria(StudentImportFilterCriteria()) },
                        modifier = Modifier.testTag("reset_import_filters_button")
                    ) {
                        Text("रीसेट")
                    }
                }
            }

            // Multi-sheet selector when Excel workbook contains multiple class sheets
            if (sheets.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Excel शीट चुनें (${sheets.size} शीट मिलीं):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedSheetIndex < 0,
                                onClick = { onSelectSheetIndex(-1) },
                                label = { Text("सभी शीट (Class-wise)") },
                                modifier = Modifier.testTag("import_sheet_all")
                            )
                        }
                        itemsIndexed(sheets) { idx, sheet ->
                            FilterChip(
                                selected = selectedSheetIndex == idx,
                                onClick = { onSelectSheetIndex(idx) },
                                label = { Text("${sheet.sheetName} (${sheet.dataRows.size})") },
                                modifier = Modifier.testTag("import_sheet_$idx")
                            )
                        }
                    }
                }
            }

            // Class-wise filter chips with live counts
            if (classCounts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "कक्षा के अनुसार फ़िल्टर (Filter by Class):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = criteria.selectedClass == null,
                                onClick = { onUpdateCriteria(criteria.copy(selectedClass = null)) },
                                label = { Text("सभी कक्षाएं ($totalParsedCount)") },
                                modifier = Modifier.testTag("import_filter_class_all")
                            )
                        }
                        items(classCounts) { (cls, count) ->
                            FilterChip(
                                selected = criteria.selectedClass == cls,
                                onClick = {
                                    onUpdateCriteria(
                                        criteria.copy(selectedClass = if (criteria.selectedClass == cls) null else cls)
                                    )
                                },
                                label = { Text("कक्षा $cls ($count)") },
                                modifier = Modifier.testTag("import_filter_class_$cls")
                            )
                        }
                    }
                }
            }

            // Section filter chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "सेक्शन:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = criteria.selectedSection == null,
                            onClick = { onUpdateCriteria(criteria.copy(selectedSection = null)) },
                            label = { Text("सभी") }
                        )
                    }
                    items(SCHOOL_SECTIONS) { sec ->
                        FilterChip(
                            selected = criteria.selectedSection == sec,
                            onClick = {
                                onUpdateCriteria(
                                    criteria.copy(selectedSection = if (criteria.selectedSection == sec) null else sec)
                                )
                            },
                            label = { Text(sec) },
                            modifier = Modifier.testTag("import_filter_section_$sec")
                        )
                    }
                }
            }

            // Gender + Bus + Completeness quick filters
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(
                    listOf(
                        StudentGender.MALE to "बालक",
                        StudentGender.FEMALE to "बालिका",
                        StudentGender.OTHER to "अन्य"
                    )
                ) { (g, label) ->
                    FilterChip(
                        selected = criteria.selectedGender == g,
                        onClick = {
                            onUpdateCriteria(
                                criteria.copy(selectedGender = if (criteria.selectedGender == g) null else g)
                            )
                        },
                        label = { Text(label) }
                    )
                }
                items(ImportBusFilter.entries.filter { it != ImportBusFilter.ALL }) { bf ->
                    FilterChip(
                        selected = criteria.busFilter == bf,
                        onClick = {
                            onUpdateCriteria(
                                criteria.copy(busFilter = if (criteria.busFilter == bf) ImportBusFilter.ALL else bf)
                            )
                        },
                        label = { Text(bf.label) }
                    )
                }
                items(ImportCompletenessFilter.entries.filter { it != ImportCompletenessFilter.ALL }) { cf ->
                    FilterChip(
                        selected = criteria.completenessFilter == cf,
                        onClick = {
                            onUpdateCriteria(
                                criteria.copy(completenessFilter = if (criteria.completenessFilter == cf) ImportCompletenessFilter.ALL else cf)
                            )
                        },
                        label = { Text(cf.label) }
                    )
                }
            }

            // Search bar within uploaded records
            OutlinedTextField(
                value = criteria.searchQuery,
                onValueChange = { onUpdateCriteria(criteria.copy(searchQuery = it)) },
                label = { Text("अपलोड डेटा में खोजें (नाम, पिता, रोल नं, गाँव, मोबाइल)") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (criteria.searchQuery.isNotBlank()) {
                        IconButton(onClick = { onUpdateCriteria(criteria.copy(searchQuery = "")) }) {
                            Icon(Icons.Default.Clear, contentDescription = "खोज साफ करें")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("import_filter_search_input")
            )

            // Duplicate detection toggle
            if (duplicateCount > 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SaffronContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = SaffronGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$duplicateCount संभावित डुप्लिकेट रिकॉर्ड मिले",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "पहले से Firestore में मौजूद छात्र छोड़ें",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = criteria.hideDuplicates,
                            onCheckedChange = { onUpdateCriteria(criteria.copy(hideDuplicates = it)) },
                            modifier = Modifier.testTag("import_hide_duplicates_switch")
                        )
                    }
                }
            }

            // Bulk Select / Deselect filtered students
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSelectAllFiltered,
                    enabled = filteredStudents.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("import_select_all_filtered_button")
                ) {
                    Icon(Icons.Default.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("सभी चुनें (${filteredStudents.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onDeselectAllFiltered,
                    enabled = selectedInFilteredCount > 0,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("import_deselect_all_filtered_button")
                ) {
                    Icon(Icons.Default.CheckBox, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("चयन हटाएँ", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            if (filteredStudents.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "चुने गए फ़िल्टर से कोई विद्यार्थी रिकॉर्ड मेल नहीं खाया। ऊपर फ़िल्टर बदलें या रीसेट करें।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                // Show class-wise grouped selectable list (capped initially at 25 rows with "Show All" button for performance)
                val maxVisible = if (showAllFilteredRows) filteredStudents.size else 25
                var rendered = 0

                groupedByClass.forEach { (className, rowsInClass) ->
                    if (rendered >= maxVisible) return@forEach
                    val selectedInClass = rowsInClass.count { it.index !in excludedIndices }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "कक्षा $className",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "$selectedInClass / ${rowsInClass.size} चयनित",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    rowsInClass.forEach { item ->
                        if (rendered >= maxVisible) return@forEach
                        rendered++
                        val isChecked = item.index !in excludedIndices
                        val stu = item.student

                        Surface(
                            onClick = { onToggleRowSelection(item.index) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isChecked) {
                                EmeraldPresentContainer.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isChecked) EmeraldPresent.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("import_row_select_${item.index}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { onToggleRowSelection(item.index) }
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = stu.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = "${stu.className}-${stu.section}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (item.isDuplicate) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = CrimsonAbsentContainer
                                            ) {
                                                Text(
                                                    text = "डुप्लिकेट",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = CrimsonAbsent,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    val subLine = listOfNotNull(
                                        stu.rollNo.takeIf { it.isNotBlank() }?.let { "रोल: $it" },
                                        stu.fatherName.takeIf { it.isNotBlank() }?.let { "पिता: $it" },
                                        stu.motherName.takeIf { it.isNotBlank() }?.let { "माता: $it" },
                                        stu.mobileNumber.takeIf { it.isNotBlank() }?.let { "मो.: $it" }
                                    ).joinToString(" • ")
                                    if (subLine.isNotBlank()) {
                                        Text(
                                            text = subLine,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val genderLabel = StudentGender.safeValueOf(stu.gender).hindiLabel
                                    val categoryLabel = StudentCategory.safeValueOf(stu.category).name
                                    val transportLabel = TransportMode.safeValueOf(stu.transportMode).hindiLabel
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "लिंग: $genderLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "वर्ग: $categoryLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        if (stu.dateOfBirth.isNotBlank()) {
                                            Text(
                                                text = "जन्म: ${stu.dateOfBirth}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (stu.bloodGroup.isNotBlank()) {
                                            Text(
                                                text = "ब्लड: ${stu.bloodGroup}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CrimsonAbsent
                                            )
                                        }
                                        if (stu.scholarNo.isNotBlank()) {
                                            Text(
                                                text = "स्कॉलर: ${stu.scholarNo}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Text(
                                            text = "परिवहन: $transportLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (stu.busRouteNo.isNotBlank()) {
                                            Text(
                                                text = "बस: ${stu.busRouteNo}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldPresent
                                            )
                                        }
                                        if (stu.villageName.isNotBlank()) {
                                            Text(
                                                text = "गाँव: ${stu.villageName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (filteredStudents.size > 25) {
                    TextButton(
                        onClick = { showAllFilteredRows = !showAllFilteredRows },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_toggle_show_all_rows")
                    ) {
                        Text(
                            if (showAllFilteredRows) "संक्षिप्त सूची दिखाएँ"
                            else "सभी ${filteredStudents.size} फ़िल्टर किए गए विद्यार्थी दिखाएँ (+${filteredStudents.size - 25} और)"
                        )
                    }
                }
            }
        }
    }
}
