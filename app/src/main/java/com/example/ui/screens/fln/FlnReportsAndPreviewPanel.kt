package com.example.ui.screens.fln

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FlnAssessmentRecord
import com.example.data.model.FlnFormTemplate
import com.example.data.model.FlnFrameworkConfig
import com.example.data.model.FlnOriginalFormsCatalog
import com.example.data.model.FlnSubject
import com.example.data.model.Student
import com.example.util.FlnAnalyticsEngine
import com.example.util.FlnOriginalHeaderMetadata
import com.example.util.FlnProgressComparisonRow
import com.example.util.FlnProgressStatus
import com.example.util.FlnRegisterRow

/**
 * Module 12: EXACT ORIGINAL PDF PRINT PREVIEW + A4 LANDSCAPE PDF & EXCEL (.xlsx) EXPORTER
 * Shows a faithful black-and-white visual replica of H1, M1, H2, M2, H3, M3 (and clearly marked
 * application-configured Class 4–5 forms) with 15 rows per page before printing or downloading.
 */
@Composable
fun FlnOriginalReportsAndPreviewPanel(
    template: FlnFormTemplate,
    rows: List<FlnRegisterRow>,
    headerMeta: FlnOriginalHeaderMetadata,
    periodLabel: String,
    onSelectQuickTemplate: (className: String, subject: FlnSubject) -> Unit,
    onExportOriginalPdf: (printDirectly: Boolean) -> Unit,
    onExportExcelXlsx: () -> Unit,
    onExportSchoolConsolidatedPdf: () -> Unit,
    allowedClasses: List<String> = listOf("1", "2", "3", "4", "5"),
    scopeSummaryLabel: String = ""
) {
    val pages = remember(rows, template) {
        FlnAnalyticsEngine.paginateRegisterForOriginalPrint(rows, template)
    }
    var previewPageIdx by remember(pages.size, template.formCode) { mutableIntStateOf(0) }
    val safePageIdx = previewPageIdx.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val activePage = pages[safePageIdx]

    val quickForms = remember(allowedClasses) {
        listOf(
            Triple("H1", "1", FlnSubject.HINDI),
            Triple("M1", "1", FlnSubject.MATH),
            Triple("H2", "2", FlnSubject.HINDI),
            Triple("M2", "2", FlnSubject.MATH),
            Triple("H3", "3", FlnSubject.HINDI),
            Triple("M3", "3", FlnSubject.MATH),
            Triple("H4*", "4", FlnSubject.HINDI),
            Triple("M4*", "4", FlnSubject.MATH),
            Triple("H5*", "5", FlnSubject.HINDI),
            Triple("M5*", "5", FlnSubject.MATH)
        ).filter { (_, cls, _) -> cls in allowedClasses }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 6 Original Templates + Class 4-5 Quick Selector
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("मूल 6 शासकीय FLN प्रपत्र (H1–M3) एवं कक्षा 4–5 कॉन्फ़िगर प्रपत्र (*)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (scopeSummaryLabel.isNotBlank()) {
                    Text(
                        text = scopeSummaryLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickForms.forEach { (label, cls, subj) ->
                        val selected = template.className == cls && template.subject == subj
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectQuickTemplate(cls, subj) },
                            label = { Text("$label (कक्षा $cls ${subj.labelHi})") },
                            modifier = Modifier.testTag("fln_tpl_${label.replace("*", "_cfg")}")
                        )
                    }
                }

                // Primary Export Action Buttons
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onExportOriginalPdf(false) },
                        modifier = Modifier.weight(1f).testTag("fln_export_original_pdf")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("मूल PDF डाउनलोड")
                    }
                    OutlinedButton(
                        onClick = { onExportOriginalPdf(true) },
                        modifier = Modifier.weight(1f).testTag("fln_print_original_pdf")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("प्रिंट (A4 Landscape)")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onExportExcelXlsx,
                        modifier = Modifier.weight(1f).testTag("fln_export_excel")
                    ) {
                        Icon(Icons.Default.TableView, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Excel (.xlsx) रजिस्टर")
                    }
                    OutlinedButton(
                        onClick = onExportSchoolConsolidatedPdf,
                        modifier = Modifier.weight(1f).testTag("fln_export_consolidated_pdf")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("स्कूल समेकित PDF")
                    }
                }
            }
        }

        // Page Switcher for Multi-page Classes (>15 students)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "प्रिंट प्रीव्यू (Print Preview • 15 विद्यार्थी/पृष्ठ)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { previewPageIdx = (safePageIdx - 1).coerceAtLeast(0) },
                    enabled = safePageIdx > 0
                ) { Text("←") }
                Text("पृष्ठ ${activePage.pageNumber}/${activePage.totalPages}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                OutlinedButton(
                    onClick = { previewPageIdx = (safePageIdx + 1).coerceAtMost(pages.lastIndex) },
                    enabled = safePageIdx < pages.lastIndex
                ) { Text("→") }
            }
        }

        // FAITHFUL BLACK-AND-WHITE PAPER PRINT PREVIEW (Matching the 6 uploaded PDF pages!)
        Surface(
            color = Color.White,
            shadowElevation = 3.dp,
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.Black, RoundedCornerShape(4.dp))
                .testTag("fln_original_print_preview")
        ) {
            Column(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(10.dp)
            ) {
                val previewWidth = (240 + template.columns.size * 84).dp
                Text(
                    text = template.exactTopTitleHi,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(previewWidth).padding(bottom = 4.dp)
                )
                if (!template.officialOriginal) {
                    Text(
                        text = template.disclaimerBannerHi,
                        color = Color.DarkGray,
                        fontSize = 9.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(previewWidth).padding(bottom = 4.dp)
                    )
                }

                // Header Grid matching original PDF
                Row(modifier = Modifier.width(previewWidth).border(1.dp, Color.Black)) {
                    Column(modifier = Modifier.width(240.dp)) {
                        Row(modifier = Modifier.fillMaxWidth().border(0.5.dp, Color.Black).padding(3.dp)) {
                            Text("विद्यालय: ${headerMeta.schoolName}", color = Color.Black, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                            Text("जनशिक्षा केन्द्र: ${headerMeta.janShikshaKendra}", color = Color.Black, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                        }
                        Row(modifier = Modifier.fillMaxWidth().border(0.5.dp, Color.Black).padding(3.dp)) {
                            Text("जनशिक्षक: ${headerMeta.janShikshakName}", color = Color.Black, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                            Text("सप्ताह: ${headerMeta.weekLabel.ifBlank { "___" }} दिवस: ${headerMeta.dayLabel.ifBlank { "___" }}", color = Color.Black, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                        }
                        Row(modifier = Modifier.fillMaxWidth().border(0.5.dp, Color.Black).padding(3.dp)) {
                            Text("माह: ${headerMeta.monthLabel}", color = Color.Black, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                            Text("दिनांक: ${headerMeta.dateDdMmYyyy}", color = Color.Black, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f).padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(template.exactRightHeadingHi, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(template.exactRightInstructionHi, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    }
                }

                // Level Numbers Row
                Row(modifier = Modifier.width(previewWidth)) {
                    PaperCell("", 34.dp, 20.dp, bold = true)
                    PaperCell("", 206.dp, 20.dp, bold = true)
                    template.columns.forEach { col ->
                        PaperCell(col.level.toString(), 84.dp, 20.dp, bold = true)
                    }
                }
                // Competency Description Row
                Row(modifier = Modifier.width(previewWidth)) {
                    PaperCell("क्र.", 34.dp, 54.dp, bold = true)
                    PaperCell("विद्यार्थियों का नाम", 206.dp, 54.dp, bold = true)
                    template.columns.forEach { col ->
                        PaperCell(col.displayColumnHeader, 84.dp, 54.dp, bold = true, fontSize = 8f)
                    }
                }
                // 15 Student Rows
                val baseSerial = (activePage.pageNumber - 1) * FlnOriginalFormsCatalog.ORIGINAL_ROWS_PER_PAGE
                for (slot in 0 until FlnOriginalFormsCatalog.ORIGINAL_ROWS_PER_PAGE) {
                    val rowItem = activePage.rows.getOrNull(slot)
                    val serial = rowItem?.serialNo ?: (baseSerial + slot + 1)
                    Row(modifier = Modifier.width(previewWidth)) {
                        PaperCell(serial.toString(), 34.dp, 22.dp)
                        PaperCell(rowItem?.student?.name.orEmpty(), 206.dp, 22.dp, alignLeft = true)
                        template.columns.forEach { col ->
                            val mark = if (rowItem != null && rowItem.assessed && rowItem.highestLevel == col.level) "√" else ""
                            PaperCell(mark, 84.dp, 22.dp, bold = true, fontSize = 11f)
                        }
                    }
                }
                // Totals Row
                val shownTotals = if (activePage.pageNumber == activePage.totalPages) activePage.grandColumnTotals else activePage.pageColumnTotals
                Row(modifier = Modifier.width(previewWidth)) {
                    PaperCell("", 34.dp, 24.dp, bold = true)
                    PaperCell("${template.exactEnrollmentRowPrefixHi} ${activePage.totalEnrolledCount}  ${FlnOriginalFormsCatalog.EXACT_COLUMN_TOTAL_LABEL_HI}", 206.dp, 24.dp, bold = true, alignLeft = true, fontSize = 8f)
                    template.columns.forEach { col ->
                        PaperCell((shownTotals[col.level] ?: 0).toString(), 84.dp, 24.dp, bold = true)
                    }
                }

                // Exact Footer Row
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.width(previewWidth), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(FlnOriginalFormsCatalog.EXACT_FOOTER_TEACHER_SIGN_HI, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                    Column {
                        Text(FlnOriginalFormsCatalog.EXACT_FOOTER_HEAD_NOTE_HI, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                        Text(FlnOriginalFormsCatalog.EXACT_FOOTER_JANSHIKSHAK_NOTE_HI, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(FlnOriginalFormsCatalog.EXACT_FOOTER_HEAD_SIGN_HI, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                        Text(FlnOriginalFormsCatalog.EXACT_FOOTER_JANSHIKSHAK_SIGN_HI, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PaperCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    bold: Boolean = false,
    alignLeft: Boolean = false,
    fontSize: Float = 9f
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .border(0.6.dp, Color.Black)
            .padding(horizontal = 3.dp, vertical = 1.dp),
        contentAlignment = if (alignLeft) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.Black,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            fontSize = fontSize.sp,
            lineHeight = (fontSize + 2f).sp,
            textAlign = if (alignLeft) TextAlign.Start else TextAlign.Center,
            maxLines = 4
        )
    }
}

/**
 * Module 11 (Periodic Reassessment Comparison) & Module 13 (Individual Student FLN Report Card)
 */
@Composable
fun FlnProgressAndReportCardPanel(
    students: List<Student>,
    allAssessments: List<FlnAssessmentRecord>,
    selectedSubject: FlnSubject,
    savedFrameworks: List<FlnFrameworkConfig>,
    onExportStudentReportCardPdf: (Student) -> Unit
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Reassessment Comparison, 1 = Student Report Card
    var selectedStudentId by remember(students) { mutableStateOf(students.firstOrNull()?.id.orEmpty()) }
    val comparisons = remember(students, allAssessments, selectedSubject, savedFrameworks) {
        FlnAnalyticsEngine.compareProgress(students, allAssessments, selectedSubject, savedFrameworks)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == 0,
                onClick = { mode = 0 },
                label = { Text("पुनर्मूल्यांकन एवं तुलना (${comparisons.size})") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = mode == 1,
                onClick = { mode = 1 },
                label = { Text("विद्यार्थी FLN रिपोर्ट कार्ड") },
                modifier = Modifier.weight(1f)
            )
        }

        if (mode == 0) {
            val improvedCount = comparisons.count { it.progressStatus == FlnProgressStatus.IMPROVED }
            val stagnantCount = comparisons.count { it.progressStatus == FlnProgressStatus.NO_PROGRESS }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Text(
                    "प्रगति सारांश (${selectedSubject.labelHi}): प्रगति करने वाले विद्यार्थी: $improvedCount  |  स्थिर (प्रगति नहीं): $stagnantCount  |  कुल विद्यार्थी: ${comparisons.size}",
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold
                )
            }
            comparisons.forEach { row ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${row.student.name} (कक्षा ${row.student.className}-${row.student.section})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                row.progressStatus.labelHi,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = when (row.progressStatus) {
                                    FlnProgressStatus.IMPROVED -> MaterialTheme.colorScheme.primary
                                    FlnProgressStatus.NO_PROGRESS, FlnProgressStatus.DECLINED -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Text("पूर्व आकलन (${row.previousPeriodLabel}): ${row.previousLevelTitleHi}", style = MaterialTheme.typography.bodySmall)
                        Text("वर्तमान आकलन (${row.currentPeriodLabel}): ${row.currentLevelTitleHi}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                }
            }
        } else {
            if (students.isEmpty()) {
                Text("रिपोर्ट कार्ड हेतु कोई विद्यार्थी उपलब्ध नहीं है।")
                return
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                students.forEach { stu ->
                    FilterChip(
                        selected = stu.id == selectedStudentId,
                        onClick = { selectedStudentId = stu.id },
                        label = { Text(stu.name) }
                    )
                }
            }
            val stu = students.firstOrNull { it.id == selectedStudentId } ?: students.first()
            val cleanClass = FlnAnalyticsEngine.normalizeClassDigit(stu.className).ifBlank { "1" }
            val hiTpl = FlnOriginalFormsCatalog.resolveTemplate(cleanClass, FlnSubject.HINDI, savedFrameworks)
            val maTpl = FlnOriginalFormsCatalog.resolveTemplate(cleanClass, FlnSubject.MATH, savedFrameworks)
            val hiFiveQ = FlnAnalyticsEngine.buildFiveQuestionsForStudent(stu, allAssessments, FlnSubject.HINDI, savedFrameworks)
            val maFiveQ = FlnAnalyticsEngine.buildFiveQuestionsForStudent(stu, allAssessments, FlnSubject.MATH, savedFrameworks)
            val hiProg = FlnAnalyticsEngine.compareProgress(listOf(stu), allAssessments, FlnSubject.HINDI, savedFrameworks).first()
            val maProg = FlnAnalyticsEngine.compareProgress(listOf(stu), allAssessments, FlnSubject.MATH, savedFrameworks).first()

            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("विद्यार्थी FLN रिपोर्ट कार्ड — ${stu.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("कक्षा ${stu.className}-${stu.section} • रोल नं.: ${stu.rollNo.ifBlank { "—" }} • स्कॉलर नं.: ${stu.scholarNo.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()

                    SubjectProgressCardBlock("हिंदी FLN प्रगति", hiFiveQ, hiProg, hiTpl.maxLevel)
                    HorizontalDivider()
                    SubjectProgressCardBlock("गणित FLN प्रगति", maFiveQ, maProg, maTpl.maxLevel)

                    Button(
                        onClick = { onExportStudentReportCardPdf(stu) },
                        modifier = Modifier.fillMaxWidth().testTag("fln_export_student_report_card")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("विद्यार्थी FLN रिपोर्ट कार्ड PDF डाउनलोड / प्रिंट")
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectProgressCardBlock(
    title: String,
    fiveQ: com.example.util.FlnFiveQuestionsSummary,
    progress: FlnProgressComparisonRow,
    maxLevel: Int
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        val pct = if (progress.currentLevel >= 0 && maxLevel > 0) (progress.currentLevel.toFloat() / maxLevel.toFloat()).coerceIn(0f, 1f) else 0f
        LinearProgressIndicator(
            progress = { pct },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
        )
        Text("1. वर्तमान दक्षता स्तर: ${fiveQ.q1CurrentLevelHi}", style = MaterialTheme.typography.bodySmall)
        Text("2. प्राप्त दक्षताएँ: ${if (fiveQ.q2AchievedCompetenciesHi.isEmpty()) "अभी दर्ज नहीं" else fiveQ.q2AchievedCompetenciesHi.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
        Text("3. कठिनाई का क्षेत्र: ${fiveQ.q3DifficultyAreaHi}", style = MaterialTheme.typography.bodySmall)
        Text("4. आगामी शिक्षण गतिविधि: ${fiveQ.q4NextTeachingActivityHi}", style = MaterialTheme.typography.bodySmall)
        Text("5. पुनर्मूल्यांकन प्रगति: ${fiveQ.q5ReassessmentProgressHi}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}
