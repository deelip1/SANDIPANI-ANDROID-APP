package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EduPortalStatus
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.Student
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.example.data.model.TransportMode
import com.example.data.model.UdiseStatus
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.ImportParseResult
import com.example.util.RawSpreadsheetData
import com.example.util.StudentImportField

@Composable
fun ImportFileUploadCard(
    rawSpreadsheet: RawSpreadsheetData?,
    isParsingFile: Boolean,
    canImport: Boolean,
    onPickFile: () -> Unit,
    onDownloadTemplate: () -> Unit,
    onDownloadExcelTemplate: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.TableChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CSV / Excel (.xlsx) से बैच इम्पोर्ट",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "फ़ाइल चुनें, कॉलम को विद्यार्थी फ़ील्ड से मैप करें और एक क्लिक में Firestore में सेव करें।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }

            if (rawSpreadsheet != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = EmeraldPresent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rawSpreadsheet.fileName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("loaded_import_file_name")
                            )
                            Text(
                                text = "${if (rawSpreadsheet.isExcel) "Excel (.xlsx)" else "CSV"} • ${rawSpreadsheet.headers.size} कॉलम • ${rawSpreadsheet.dataRows.size} पंक्तियाँ",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = EmeraldPresentContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "तैयार",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPresent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPickFile,
                    enabled = canImport && !isParsingFile,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("pick_import_file_button")
                ) {
                    if (isParsingFile) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("फ़ाइल पढ़ी जा रही है...")
                    } else {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (rawSpreadsheet == null) "CSV / Excel (.xlsx) फ़ाइल चुनें" else "दूसरी फ़ाइल चुनें",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDownloadTemplate,
                        enabled = !isParsingFile,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("download_import_template_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "CSV टेम्पलेट (27 फ़ील्ड)",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (onDownloadExcelTemplate != null) {
                        OutlinedButton(
                            onClick = onDownloadExcelTemplate,
                            enabled = !isParsingFile,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("download_import_excel_template_button")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Excel टेम्पलेट (.xlsx)",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ColumnMappingSectionCard(
    rawSpreadsheet: RawSpreadsheetData,
    columnMapping: Map<Int, StudentImportField>,
    onMapColumn: (colIndex: Int, field: StudentImportField?) -> Unit,
    onResetAutoMapping: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isNameMapped = columnMapping.values.contains(StudentImportField.NAME)
    val mappedCount = columnMapping.size

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "कॉलम मैपिंग (Column Mapping)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$mappedCount / ${rawSpreadsheet.headers.size} कॉलम विद्यार्थी फ़ील्ड से जुड़े हैं",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onResetAutoMapping,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("reset_column_mapping_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ऑटो-मैप")
                }
            }

            if (!isNameMapped) {
                Surface(
                    color = CrimsonAbsentContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("missing_name_mapping_warning")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = CrimsonAbsent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "आवश्यक: कम से कम एक कॉलम को 'विद्यार्थी का नाम (Student Name)' से मैप करें।",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = CrimsonAbsent
                        )
                    }
                }
            }

            rawSpreadsheet.headers.forEachIndexed { colIdx, header ->
                val sampleValue = remember(rawSpreadsheet.dataRows, colIdx) {
                    rawSpreadsheet.dataRows
                        .firstNotNullOfOrNull { row -> row.getOrNull(colIdx)?.trim()?.takeIf { it.isNotEmpty() } }
                        .orEmpty()
                }
                ColumnMappingRow(
                    colIndex = colIdx,
                    headerName = header,
                    sampleValue = sampleValue,
                    selectedField = columnMapping[colIdx],
                    assignedFieldsByOtherCols = columnMapping.filterKeys { it != colIdx }.values.toSet(),
                    onSelectField = { field -> onMapColumn(colIdx, field) }
                )
            }
        }
    }
}

@Composable
private fun ColumnMappingRow(
    colIndex: Int,
    headerName: String,
    sampleValue: String,
    selectedField: StudentImportField?,
    assignedFieldsByOtherCols: Set<StudentImportField>,
    onSelectField: (StudentImportField?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = 1.dp,
            color = if (selectedField != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "Col ${colIndex + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = headerName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (selectedField != null) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "मैप किया गया",
                        tint = EmeraldPresent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (sampleValue.isNotBlank()) {
                Text(
                    text = "उदाहरण मान: $sampleValue",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { expanded = true }
                        .testTag("column_map_dropdown_$colIndex")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedField?.let {
                                if (it.isRequired) "${it.displayLabel} *" else it.displayLabel
                            } ?: "छोड़ें (Skip this column)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selectedField != null) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selectedField != null) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "फ़ील्ड चुनें",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .heightIn(max = 320.dp)
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "छोड़ें (Skip column)",
                                fontWeight = if (selectedField == null) FontWeight.Bold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelectField(null)
                        }
                    )
                    HorizontalDivider()
                    StudentImportField.entries.forEach { field ->
                        val isUsedElsewhere = field in assignedFieldsByOtherCols
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = if (field.isRequired) "${field.displayLabel} *" else field.displayLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selectedField == field) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selectedField == field) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (isUsedElsewhere) {
                                        Text(
                                            text = "अन्य कॉलम से जुड़ा है (चुनने पर यहाँ शिफ्ट होगा)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SaffronGold
                                        )
                                    }
                                }
                            },
                            onClick = {
                                expanded = false
                                onSelectField(field)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DefaultFallbackClassCard(
    defaultClassName: String,
    defaultSection: String,
    onSelectClass: (String) -> Unit,
    onSelectSection: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "डिफ़ॉल्ट कक्षा एवं सेक्शन (Fallback Defaults)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "जिन पंक्तियों में कक्षा या सेक्शन खाली होगा, उनमें नीचे चुना गया मान स्वतः भर जाएगा।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "डिफ़ॉल्ट कक्षा:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SCHOOL_CLASSES) { cls ->
                    FilterChip(
                        selected = defaultClassName == cls,
                        onClick = { onSelectClass(cls) },
                        label = { Text(cls) },
                        modifier = Modifier.testTag("import_default_class_$cls")
                    )
                }
            }

            Text(
                text = "डिफ़ॉल्ट सेक्शन:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SCHOOL_SECTIONS.forEach { sec ->
                    FilterChip(
                        selected = defaultSection == sec,
                        onClick = { onSelectSection(sec) },
                        label = { Text("सेक्शन $sec") },
                        modifier = Modifier.testTag("import_default_section_$sec")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportPreviewSectionCard(
    parseResult: ImportParseResult,
    mappedColumnCount: Int,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "इम्पोर्ट प्रीव्यू (Live Import Preview)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ImportKpiPill(
                    label = "मान्य विद्यार्थी",
                    value = parseResult.validStudents.size.toString(),
                    bg = EmeraldPresentContainer,
                    fg = EmeraldPresent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("import_valid_count_pill")
                )
                ImportKpiPill(
                    label = "छोड़ी गई पंक्ति",
                    value = parseResult.skippedRowsCount.toString(),
                    bg = if (parseResult.skippedRowsCount > 0) CrimsonAbsentContainer else MaterialTheme.colorScheme.surfaceVariant,
                    fg = if (parseResult.skippedRowsCount > 0) CrimsonAbsent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                ImportKpiPill(
                    label = "मैप कॉलम",
                    value = mappedColumnCount.toString(),
                    bg = MaterialTheme.colorScheme.primaryContainer,
                    fg = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            if (parseResult.warnings.isNotEmpty()) {
                Surface(
                    color = SaffronContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = SaffronGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "चेतावनियाँ (${parseResult.warnings.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = SaffronGold
                            )
                        }
                        parseResult.warnings.take(5).forEach { warning ->
                            Text(
                                text = "• $warning",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (parseResult.validStudents.isNotEmpty()) {
                Text(
                    text = "प्रथम ${parseResult.validStudents.size.coerceAtMost(5)} रिकॉर्ड का पूर्वावलोकन:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                parseResult.validStudents.take(5).forEachIndexed { idx, student ->
                    PreviewStudentRow(index = idx + 1, student = student)
                }

                val remaining = parseResult.validStudents.size - 5
                if (remaining > 0) {
                    Text(
                        text = "+$remaining और विद्यार्थी Firestore में सेव होने के लिए तैयार हैं।",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportKpiPill(
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = fg
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreviewStudentRow(
    index: Int,
    student: Student
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$index. ${student.name}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "कक्षा ${student.className}-${student.section}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            if (student.fatherName.isNotBlank() || student.motherName.isNotBlank() || student.rollNo.isNotBlank() || student.scholarNo.isNotBlank()) {
                Text(
                    text = listOfNotNull(
                        student.rollNo.takeIf { it.isNotBlank() }?.let { "रोल: $it" },
                        student.scholarNo.takeIf { it.isNotBlank() }?.let { "स्कॉलर: $it" },
                        student.fatherName.takeIf { it.isNotBlank() }?.let { "पिता: $it" },
                        student.motherName.takeIf { it.isNotBlank() }?.let { "माता: $it" }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val genderEnum = StudentGender.safeValueOf(student.gender)
            val categoryEnum = StudentCategory.safeValueOf(student.category)
            val transportEnum = TransportMode.safeValueOf(student.transportMode)
            val udiseEnum = UdiseStatus.safeValueOf(student.udiseStatus)
            val portalEnum = EduPortalStatus.safeValueOf(student.eduPortalStatus)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PreviewMetaTag("लिंग: ${genderEnum.hindiLabel}")
                PreviewMetaTag("वर्ग: ${categoryEnum.name}")
                if (student.dateOfBirth.isNotBlank()) {
                    PreviewMetaTag("जन्म: ${student.dateOfBirth}")
                }
                if (student.bloodGroup.isNotBlank()) {
                    PreviewMetaTag("ब्लड: ${student.bloodGroup}")
                }
                if (student.mobileNumber.isNotBlank()) {
                    PreviewMetaTag("मो.: ${student.mobileNumber}")
                }
                if (student.alternateMobile.isNotBlank()) {
                    PreviewMetaTag("वैकल्पिक मो.: ${student.alternateMobile}")
                }
                if (student.email.isNotBlank()) {
                    PreviewMetaTag("ईमेल: ${student.email}")
                }
                if (student.villageName.isNotBlank()) {
                    PreviewMetaTag("गाँव: ${student.villageName}")
                }
                PreviewMetaTag("परिवहन: ${transportEnum.hindiLabel}")
                if (student.busRouteNo.isNotBlank()) {
                    PreviewMetaTag("बस: ${student.busRouteNo}")
                }
                if (student.aadhaarNumber.isNotBlank()) {
                    PreviewMetaTag("आधार: ${student.aadhaarNumber}")
                }
                if (student.samagraId.isNotBlank()) {
                    PreviewMetaTag("समग्र: ${student.samagraId}")
                }
                if (student.penNumber.isNotBlank()) {
                    PreviewMetaTag("PEN: ${student.penNumber}")
                }
                if (student.apaarId.isNotBlank()) {
                    PreviewMetaTag("APAAR: ${student.apaarId}")
                }
                if (student.previousSchool.isNotBlank()) {
                    PreviewMetaTag("पूर्व स्कूल: ${student.previousSchool}")
                }
                PreviewMetaTag("UDISE: ${udiseEnum.englishLabel}")
                PreviewMetaTag("Portal: ${portalEnum.englishLabel}")
            }
        }
    }
}

@Composable
private fun PreviewMetaTag(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
