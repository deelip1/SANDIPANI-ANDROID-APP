package com.example.ui.screens.fln

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.FlnAssessmentRecord
import com.example.data.model.FlnFormTemplate
import com.example.data.model.FlnOriginalFormsCatalog
import com.example.data.model.Student
import com.example.util.FlnAnalyticsEngine
import com.example.util.FlnRegisterRow

/**
 * Modules 5 & 6:
 * - Mode A: Individual Student Assessment (highest demonstrated competency + evidence + remarks + parent guidance + audit history)
 * - Mode B: Class-wise Spreadsheet Register closely resembling the uploaded PDF with instant tick (√) auto-save & live column totals.
 */
@Composable
fun FlnAssessmentRegisterPanel(
    template: FlnFormTemplate,
    rows: List<FlnRegisterRow>,
    allAssessmentsForClass: List<FlnAssessmentRecord>,
    periodLabel: String,
    canEdit: Boolean,
    savingStudentId: String?,
    onQuickTickStudent: (FlnRegisterRow, Int) -> Unit,
    onSaveDetailedStudent: (
        row: FlnRegisterRow,
        highestLevel: Int,
        evidenceNote: String,
        teacherRemarks: String,
        parentGuidance: String,
        nextAssessmentDate: String
    ) -> Unit,
    canEditStudentRow: (Student) -> Boolean = { canEdit },
    onDirtyStateChanged: (isDirty: Boolean, flushSave: (() -> Unit)?) -> Unit = { _, _ -> }
) {
    var mode by remember { mutableIntStateOf(1) } // 1 = Spreadsheet Register (default), 0 = Individual Assessment
    var searchQuery by remember { mutableStateOf("") }
    var selectedStudentId by remember(rows) { mutableStateOf(rows.firstOrNull()?.student?.id.orEmpty()) }

    if (mode == 1) {
        androidx.compose.runtime.LaunchedEffect(mode) {
            onDirtyStateChanged(false, null)
        }
    }

    val filteredRows = remember(rows, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) rows
        else rows.filter {
            it.student.name.lowercase().contains(q) ||
                it.student.rollNo.lowercase().contains(q) ||
                it.student.scholarNo.lowercase().contains(q)
        }
    }
    val columnTotals = remember(rows, template) {
        FlnAnalyticsEngine.calculateColumnTotals(rows, template)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Mode Switcher
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = { mode = 1 },
                modifier = Modifier.weight(1f).testTag("fln_mode_register")
            ) {
                Icon(Icons.Default.TableChart, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("कक्षा-वार रजिस्टर")
            }
            FilledTonalButton(
                onClick = { mode = 0 },
                modifier = Modifier.weight(1f).testTag("fln_mode_individual")
            ) {
                Icon(Icons.Default.Person, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("व्यक्तिगत आकलन")
            }
        }

        // Exact Rule Banner from uploaded PDF
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (template.officialOriginal) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.tertiaryContainer
            )
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(template.exactTopTitleHi, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "${template.exactRightInstructionHi}  •  प्रत्येक विद्यार्थी हेतु केवल एक ही उच्चतम दक्षता टिक (√) होगी। 'आकलन लंबित' (✕) को स्तर 0 नहीं माना जाता।",
                    style = MaterialTheme.typography.bodySmall
                )
                if (!template.officialOriginal) {
                    Text(template.disclaimerBannerHi, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Search box
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("विद्यार्थी खोजें (नाम / रोल नं. / स्कॉलर नं.)") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("fln_student_search")
        )

        if (filteredRows.isEmpty()) {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "चयनित कक्षा/अनुभाग में कोई विद्यार्थी नहीं मिला।",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            return
        }

        if (mode == 1) {
            // CLASS-WISE SPREADSHEET REGISTER (resembling original uploaded PDF with instant Auto-Save!)
            val hScroll = rememberScrollState()
            val borderColor = MaterialTheme.colorScheme.outline

            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .horizontalScroll(hScroll)
                        .padding(8.dp)
                ) {
                    // Header Level Numbers Row
                    Row(modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
                        RegisterHeaderCell("क्र.", 44.dp, borderColor)
                        RegisterHeaderCell("विद्यार्थियों का नाम", 168.dp, borderColor)
                        RegisterHeaderCell("लंबित\n(N/A)", 54.dp, borderColor)
                        template.columns.forEach { col ->
                            RegisterHeaderCell("स्तर ${col.level}\n${col.titleHi}", 104.dp, borderColor)
                        }
                    }

                    // Student Rows
                    filteredRows.forEach { row ->
                        val isSaving = savingStudentId == row.student.id
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.background(
                                if (row.serialNo % 2 == 0) MaterialTheme.colorScheme.surface
                                else MaterialTheme.colorScheme.surfaceContainerLowest
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(44.dp)
                                    .height(50.dp)
                                    .border(0.5.dp, borderColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(row.serialNo.toString(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                            Column(
                                modifier = Modifier
                                    .width(168.dp)
                                    .height(50.dp)
                                    .border(0.5.dp, borderColor)
                                    .clickable {
                                        selectedStudentId = row.student.id
                                        mode = 0
                                    }
                                    .padding(horizontal = 6.dp),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(row.student.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        if (row.assessed) "स्तर ${row.highestLevel}" else "आकलन लंबित",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (row.assessed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                    if (isSaving) {
                                        CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp)
                                    }
                                }
                            }

                            val rowEditable = canEditStudentRow(row.student)

                            // Not Assessed (N/A) toggle cell (explicitly separate from Level 0!)
                            val isNotAssessed = !row.assessed || row.highestLevel < 0
                            Box(
                                modifier = Modifier
                                    .width(54.dp)
                                    .height(50.dp)
                                    .border(0.5.dp, borderColor)
                                    .background(if (isNotAssessed) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f) else Color.Transparent)
                                    .clickable(enabled = rowEditable) { onQuickTickStudent(row, -1) }
                                    .testTag("fln_cell_${row.student.id}_na"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isNotAssessed) {
                                    Icon(Icons.Default.Close, contentDescription = "Not Assessed", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }

                            // Competency Level 0..N Tick Cells
                            template.columns.forEach { col ->
                                val ticked = row.assessed && row.highestLevel == col.level
                                Box(
                                    modifier = Modifier
                                        .width(104.dp)
                                        .height(50.dp)
                                        .border(0.5.dp, borderColor)
                                        .background(if (ticked) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                        .clickable(enabled = rowEditable) {
                                            onQuickTickStudent(row, col.level)
                                        }
                                        .testTag("fln_cell_${row.student.id}_l${col.level}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (ticked) {
                                        Text(
                                            "√",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Auto-Calculated Column Totals Row (exact match to original PDF!)
                    Row(modifier = Modifier.background(MaterialTheme.colorScheme.secondaryContainer)) {
                        RegisterHeaderCell("कुल", 44.dp, borderColor)
                        RegisterHeaderCell("${template.exactEnrollmentRowPrefixHi}: ${rows.size}\n${FlnOriginalFormsCatalog.EXACT_COLUMN_TOTAL_LABEL_HI}", 168.dp, borderColor)
                        val naCount = rows.count { !it.assessed || it.highestLevel < 0 }
                        RegisterHeaderCell(naCount.toString(), 54.dp, borderColor)
                        template.columns.forEach { col ->
                            RegisterHeaderCell((columnTotals[col.level] ?: 0).toString(), 104.dp, borderColor)
                        }
                    }
                }
            }
            Text(
                "टिप: किसी भी विद्यार्थी के नाम पर टैप कर विस्तृत साक्ष्य, टिप्पणी, अभिभावक मार्गदर्शन व इतिहास देखें। किसी भी दक्षता कॉलम पर टैप करते ही टिक (√) स्वतः सहेजा (Auto-Save) हो जाता है।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            // INDIVIDUAL STUDENT ASSESSMENT VIEW (Module 5A)
            val currentRow = filteredRows.firstOrNull { it.student.id == selectedStudentId } ?: filteredRows.first()
            IndividualStudentFlnEditor(
                row = currentRow,
                allRows = filteredRows,
                template = template,
                periodLabel = periodLabel,
                studentHistory = allAssessmentsForClass.filter { it.studentId == currentRow.student.id }
                    .sortedByDescending { it.assessmentDateIso },
                canEdit = canEditStudentRow(currentRow.student),
                onSelectStudent = { selectedStudentId = it },
                onSaveDetailed = { lvl, ev, rem, guide, nextDt ->
                    onSaveDetailedStudent(currentRow, lvl, ev, rem, guide, nextDt)
                },
                onDirtyStateChanged = onDirtyStateChanged
            )
        }
    }
}

@Composable
private fun RegisterHeaderCell(text: String, width: androidx.compose.ui.unit.Dp, borderColor: Color) {
    Box(
        modifier = Modifier
            .width(width)
            .height(58.dp)
            .border(0.5.dp, borderColor)
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 4
        )
    }
}

@Composable
private fun IndividualStudentFlnEditor(
    row: FlnRegisterRow,
    allRows: List<FlnRegisterRow>,
    template: FlnFormTemplate,
    periodLabel: String,
    studentHistory: List<FlnAssessmentRecord>,
    canEdit: Boolean,
    onSelectStudent: (String) -> Unit,
    onSaveDetailed: (Int, String, String, String, String) -> Unit,
    onDirtyStateChanged: (Boolean, (() -> Unit)?) -> Unit
) {
    val initialLevel = if (row.assessed) row.highestLevel else -1
    val initialEv = row.assessment?.evidenceNote.orEmpty()
    val initialRem = row.assessment?.teacherRemarks.orEmpty()
    val initialGuide = row.assessment?.parentGuidance.orEmpty()
    val initialNext = row.assessment?.nextAssessmentDate.orEmpty()

    var selectedLevel by remember(row.student.id, row.assessment?.id, row.highestLevel) {
        mutableIntStateOf(initialLevel)
    }
    var evidenceNote by remember(row.student.id, row.assessment?.id) {
        mutableStateOf(initialEv)
    }
    var teacherRemarks by remember(row.student.id, row.assessment?.id) {
        mutableStateOf(initialRem)
    }
    var parentGuidance by remember(row.student.id, row.assessment?.id) {
        mutableStateOf(initialGuide)
    }
    var nextDate by remember(row.student.id, row.assessment?.id) {
        mutableStateOf(initialNext)
    }

    val isDirty = canEdit && (
        selectedLevel != initialLevel ||
            evidenceNote != initialEv ||
            teacherRemarks != initialRem ||
            parentGuidance != initialGuide ||
            nextDate != initialNext
        )
    androidx.compose.runtime.LaunchedEffect(isDirty, row.student.id, selectedLevel, evidenceNote, teacherRemarks, parentGuidance, nextDate) {
        onDirtyStateChanged(
            isDirty,
            if (isDirty) {
                { onSaveDetailed(selectedLevel, evidenceNote, teacherRemarks, parentGuidance, nextDate) }
            } else null
        )
    }

    val currentIndex = allRows.indexOfFirst { it.student.id == row.student.id }.coerceAtLeast(0)

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        val prev = (currentIndex - 1).coerceAtLeast(0)
                        onSelectStudent(allRows[prev].student.id)
                    },
                    enabled = currentIndex > 0
                ) { Text("← पिछला") }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(row.student.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "क्र. ${row.serialNo} • कक्षा ${row.student.className}-${row.student.section} • रोल ${row.student.rollNo.ifBlank { "—" }}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                OutlinedButton(
                    onClick = {
                        val next = (currentIndex + 1).coerceAtMost(allRows.lastIndex)
                        onSelectStudent(allRows[next].student.id)
                    },
                    enabled = currentIndex < allRows.lastIndex
                ) { Text("अगला →") }
            }

            HorizontalDivider()
            Text("उच्चतम प्रदर्शित दक्षता चुनें ($periodLabel):", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

            // Explicit Not Assessed Option
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (selectedLevel == -1) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (selectedLevel == -1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = canEdit) { selectedLevel = -1 }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("आकलन लंबित (Not Assessed — स्तर 0 नहीं)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    if (selectedLevel == -1) Icon(Icons.Default.Check, contentDescription = null)
                }
            }

            // Level 0..N Cards (Single highest demonstrated competency rule)
            template.columns.forEach { col ->
                val active = selectedLevel == col.level
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = canEdit) { selectedLevel = col.level }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("स्तर ${col.level}: ${col.titleHi}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            if (col.criteriaHi.isNotBlank()) {
                                Text(col.criteriaHi, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (active) {
                            Text("√", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = evidenceNote,
                onValueChange = { evidenceNote = it },
                label = { Text("आकलन साक्ष्य / अवलोकन (Evidence Note)") },
                modifier = Modifier.fillMaxWidth(),
                enabled = canEdit
            )
            OutlinedTextField(
                value = teacherRemarks,
                onValueChange = { teacherRemarks = it },
                label = { Text("शिक्षक की टिप्पणी (Teacher Remarks)") },
                modifier = Modifier.fillMaxWidth(),
                enabled = canEdit
            )
            OutlinedTextField(
                value = parentGuidance,
                onValueChange = { parentGuidance = it },
                label = { Text("अभिभावक मार्गदर्शन (Parent Guidance)") },
                modifier = Modifier.fillMaxWidth(),
                enabled = canEdit
            )
            OutlinedTextField(
                value = nextDate,
                onValueChange = { nextDate = it },
                label = { Text("अगला पुनर्मूल्यांकन दिनांक (DD-MM-YYYY)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                enabled = canEdit
            )

            if (canEdit) {
                Button(
                    onClick = { onSaveDetailed(selectedLevel, evidenceNote, teacherRemarks, parentGuidance, nextDate) },
                    modifier = Modifier.fillMaxWidth().testTag("fln_save_individual_btn")
                ) {
                    Text("आकलन सहेजें (Save Assessment)")
                }
            }

            if (studentHistory.isNotEmpty()) {
                HorizontalDivider()
                Text("पूर्व आकलन एवं ऑडिट इतिहास (Historical Records)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                studentHistory.forEach { hist ->
                    Text(
                        "• ${hist.periodEnum.labelHi} (${hist.assessmentDateDdMmYyyy}): ${if (hist.assessed) "स्तर ${hist.highestLevel}" else "आकलन लंबित"} — ${hist.teacherName} [संशोधन: ${hist.auditLogs.size}]",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
