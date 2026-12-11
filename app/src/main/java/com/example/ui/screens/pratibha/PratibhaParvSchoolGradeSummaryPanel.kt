package com.example.ui.screens.pratibha

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.Student
import com.example.util.ExportedArtifact
import com.example.util.LowAttendanceExportHelper
import com.example.util.PRATIBHA_GRADE_ORDER
import com.example.util.PRATIBHA_SCHOOL_SUMMARY_CLASSES
import com.example.util.PratibhaParvGradeSummaryPdfExporter
import com.example.util.PratibhaParvPdfExporter
import com.example.util.PratibhaParvSchoolGradeSummaryEngine
import com.example.util.PratibhaSummaryPdfMeta
import com.example.util.PratibhaSummaryPdfMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val NavyHeader = Color(0xFF1E355E)
private val TurquoiseRule = Color(0xFF1496A0)
private val LightBlueHeader = Color(0xFFDAECF5)
private val TableAltRow = Color(0xFFF5F9FC)
private val TableBorder = Color(0xFF94A3B8)

private fun gradeColColor(grade: String): Color = when (grade) {
    "A+" -> Color(0xFF216B3A)
    "A" -> Color(0xFF2F854C)
    "B+" -> Color(0xFF1B7D74)
    "B" -> Color(0xFF19879C)
    "C+" -> Color(0xFF2B538F)
    "C" -> Color(0xFF3B71C4)
    "D" -> Color(0xFF8F5B23)
    "E" -> Color(0xFF9B2C24)
    else -> NavyHeader
}

/**
 * Interactive in-app view + exact A4 Landscape PDF generator for BOTH uploaded Sandipani Vidyalaya
 * Pratibha Parv 2026 Principal Grade Summary templates (Classes 4–8):
 *  - Format 1: "प्रतिभा पर्व 2026 : विद्यालय का कक्षावार–विषयवार ग्रेड सारांश"
 *  - Format 2: "प्रतिभा पर्व 2026 : विद्यालय का संचयी ग्रेड सारांश" + Section ख (ग्रेडिंग संरचना)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PratibhaParvSchoolGradeSummaryPanel(
    schoolNameHi: String,
    defaultHeadmasterName: String,
    allStudents: List<Student>,
    sheets: List<PratibhaParvSheet>,
    onSavePdfArtifact: (ExportedArtifact) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedFormatTab by remember { mutableIntStateOf(0) } // 0 = Class-Subject, 1 = Cumulative
    var districtInput by remember { mutableStateOf("शाजापुर") }
    var blockInput by remember { mutableStateOf("शाजापुर") }
    var headmasterInput by remember(defaultHeadmasterName) { mutableStateOf(defaultHeadmasterName) }
    var dateInput by remember {
        mutableStateOf(SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date()))
    }
    var showMetaEditor by remember { mutableStateOf(false) }
    var isGenerating by remember { mutableStateOf(false) }
    var previewPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var previewArtifact by remember { mutableStateOf<ExportedArtifact?>(null) }

    val report = remember(allStudents, sheets) {
        PratibhaParvSchoolGradeSummaryEngine.buildReport(allStudents, sheets)
    }

    val pdfMeta = remember(schoolNameHi, districtInput, blockInput, headmasterInput, dateInput) {
        PratibhaSummaryPdfMeta(
            schoolName = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI },
            district = districtInput.trim(),
            block = blockInput.trim(),
            headmasterName = headmasterInput.trim(),
            dateLabel = dateInput.trim()
        )
    }

    fun exportPdf(mode: PratibhaSummaryPdfMode, action: (ExportedArtifact) -> Unit) {
        if (isGenerating) return
        scope.launch {
            isGenerating = true
            val res = withContext(Dispatchers.Default) {
                PratibhaParvGradeSummaryPdfExporter.generatePdf(
                    context = context,
                    meta = pdfMeta,
                    report = report,
                    mode = mode
                )
            }
            isGenerating = false
            res.onSuccess(action)
                .onFailure { onShowMessage("PDF बनाने में त्रुटि: ${it.localizedMessage}") }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pratibha_school_grade_summary_panel"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Official Header & Export Controls Card
        item(key = "summary_controls") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, TurquoiseRule.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "प्रतिभा पर्व 2026 : प्रधानाध्यापक ग्रेड सारांश (कक्षा 4–8)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = NavyHeader
                            )
                            Text(
                                text = "सांदीपनि विद्यालय के आधिकारिक A4 Landscape PDF प्रारूप में लाइव डेटा व प्रिंट/डाउनलोड",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { showMetaEditor = !showMetaEditor }) {
                            Text(if (showMetaEditor) "छुपाएँ" else "शीर्षक संपादित करें", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    if (showMetaEditor) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = districtInput,
                                onValueChange = { districtInput = it },
                                label = { Text("जिला") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = blockInput,
                                onValueChange = { blockInput = it },
                                label = { Text("विकासखंड") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = headmasterInput,
                                onValueChange = { headmasterInput = it },
                                label = { Text("प्रधानाध्यापक") },
                                singleLine = true,
                                modifier = Modifier.weight(1.3f)
                            )
                            OutlinedTextField(
                                value = dateInput,
                                onValueChange = { dateInput = it },
                                label = { Text("दिनांक") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Format Selector Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedFormatTab == 0,
                            onClick = { selectedFormatTab = 0 },
                            label = { Text("प्रारूप 1: कक्षावार–विषयवार", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.weight(1f).testTag("pp_grade_summary_tab_subject")
                        )
                        FilterChip(
                            selected = selectedFormatTab == 1,
                            onClick = { selectedFormatTab = 1 },
                            label = { Text("प्रारूप 2: संचयी ग्रेड सारांश", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.weight(1f).testTag("pp_grade_summary_tab_cumulative")
                        )
                    }

                    // Export & Print Action Buttons
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                exportPdf(PratibhaSummaryPdfMode.BOTH_FORMATS) { art ->
                                    onSavePdfArtifact(art)
                                }
                            },
                            enabled = !isGenerating,
                            modifier = Modifier.heightIn(min = 44.dp).testTag("pp_export_both_grade_summary_pdf")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("2-पृष्ठ PDF डाउनलोड", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                val mode = if (selectedFormatTab == 0) {
                                    PratibhaSummaryPdfMode.CLASS_SUBJECT_ONLY
                                } else {
                                    PratibhaSummaryPdfMode.CUMULATIVE_ONLY
                                }
                                exportPdf(mode) { art ->
                                    scope.launch {
                                        val pages = withContext(Dispatchers.IO) {
                                            PratibhaParvPdfExporter.renderPdfPreviewPages(art.file).getOrDefault(emptyList())
                                        }
                                        previewArtifact = art
                                        previewPages = pages
                                    }
                                }
                            },
                            enabled = !isGenerating,
                            modifier = Modifier.heightIn(min = 44.dp).testTag("pp_preview_grade_summary_pdf")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF प्रीव्यू", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                exportPdf(PratibhaSummaryPdfMode.BOTH_FORMATS) { art ->
                                    LowAttendanceExportHelper.printPdfArtifact(context, art, art.displayName)
                                }
                            },
                            enabled = !isGenerating,
                            modifier = Modifier.heightIn(min = 44.dp).testTag("pp_print_grade_summary_pdf")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("प्रिंट करें", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // 2. Official Format Live Table
        if (selectedFormatTab == 0) {
            item(key = "format_1_class_subject_table") {
                OfficialClassSubjectTableCard(pdfMeta = pdfMeta, report = report)
            }
        } else {
            item(key = "format_2_cumulative_table") {
                OfficialCumulativeTableCard(pdfMeta = pdfMeta, report = report)
            }
        }
    }

    // Native PDF Preview Dialog
    if (previewPages.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = {
                previewPages.forEach { if (!it.isRecycled) it.recycle() }
                previewPages = emptyList()
                previewArtifact = null
            },
            title = { Text("आधिकारिक A4 Landscape PDF प्रीव्यू", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(previewPages.size) { idx ->
                        val bmp = previewPages[idx]
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("पृष्ठ ${idx + 1}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "PDF Page ${idx + 1}",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, TableBorder, RoundedCornerShape(6.dp))
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        previewArtifact?.let(onSavePdfArtifact)
                        previewPages.forEach { if (!it.isRecycled) it.recycle() }
                        previewPages = emptyList()
                        previewArtifact = null
                    }
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF सेव करें")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        previewPages.forEach { if (!it.isRecycled) it.recycle() }
                        previewPages = emptyList()
                        previewArtifact = null
                    }
                ) { Text("बंद करें") }
            }
        )
    }
}

@Composable
private fun OfficialClassSubjectTableCard(
    pdfMeta: PratibhaSummaryPdfMeta,
    report: com.example.util.PratibhaSchoolGradeSummaryReport
) {
    val hScroll = rememberScrollState()
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, NavyHeader.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "प्रतिभा पर्व ${pdfMeta.examYear} : विद्यालय का कक्षावार–विषयवार ग्रेड सारांश",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = NavyHeader,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "प्रधानाध्यापक हेतु · कक्षा 4–8  |  ${pdfMeta.schoolName}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF475569),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            HorizontalDivider(thickness = 2.dp, color = TurquoiseRule)

            Column(modifier = Modifier.horizontalScroll(hScroll)) {
                // Header Row
                Row(modifier = Modifier.border(1.dp, NavyHeader)) {
                    SummaryHeaderBox("कक्षा", 46.dp, 46.dp, LightBlueHeader, NavyHeader)
                    SummaryHeaderBox("विषय", 118.dp, 46.dp, LightBlueHeader, NavyHeader)
                    SummaryHeaderBox("दर्ज\nसंख्या", 56.dp, 46.dp, LightBlueHeader, NavyHeader)
                    Column {
                        SummaryHeaderBox("ग्रेडवार विद्यार्थी संख्या", 352.dp, 22.dp, NavyHeader, Color.White)
                        Row {
                            PRATIBHA_GRADE_ORDER.forEach { g ->
                                SummaryHeaderBox(g, 44.dp, 24.dp, gradeColColor(g), Color.White)
                            }
                        }
                    }
                    SummaryHeaderBox("अनुपस्थित", 62.dp, 46.dp, LightBlueHeader, NavyHeader)
                    SummaryHeaderBox("योग\n= दर्ज", 58.dp, 46.dp, LightBlueHeader, NavyHeader)
                    SummaryHeaderBox("विषय शिक्षक\nहस्ताक्षर", 88.dp, 46.dp, LightBlueHeader, NavyHeader)
                }

                // Class Groups 4..8
                val grouped = report.classSubjectRows.groupBy { it.className }
                PRATIBHA_SCHOOL_SUMMARY_CLASSES.forEach { cls ->
                    val rows = grouped[cls].orEmpty()
                    Row(
                        modifier = Modifier.border(1.dp, NavyHeader),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(46.dp)
                                .height((rows.size * 28).dp)
                                .background(TableAltRow)
                                .border(0.5.dp, TableBorder),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(cls, fontWeight = FontWeight.ExtraBold, color = NavyHeader, fontSize = 13.sp)
                        }
                        Column {
                            rows.forEachIndexed { idx, r ->
                                val bg = if (idx % 2 == 1) TableAltRow else Color.White
                                Row(modifier = Modifier.background(bg)) {
                                    SummaryCellBox(r.subjectHi, 118.dp, alignLeft = true)
                                    SummaryCellBox(if (r.enrolledCount > 0) "${r.enrolledCount}" else "", 56.dp)
                                    PRATIBHA_GRADE_ORDER.forEach { g ->
                                        SummaryCellBox(if (r.hasSheetData) "${r.counts.countFor(g)}" else "", 44.dp)
                                    }
                                    SummaryCellBox(if (r.hasSheetData) "${r.counts.absentCount}" else "", 62.dp)
                                    SummaryCellBox(if (r.hasSheetData) "${r.rowTotalSum}" else "", 58.dp, bold = true)
                                    SummaryCellBox("", 88.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfficialCumulativeTableCard(
    pdfMeta: PratibhaSummaryPdfMeta,
    report: com.example.util.PratibhaSchoolGradeSummaryReport
) {
    val hScroll = rememberScrollState()
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, NavyHeader.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "प्रतिभा पर्व ${pdfMeta.examYear} : विद्यालय का संचयी ग्रेड सारांश",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = NavyHeader,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            HorizontalDivider(thickness = 2.dp, color = TurquoiseRule)

            Text(
                text = "क. कक्षावार संचयी ग्रेड सारांश",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = NavyHeader
            )
            Column(modifier = Modifier.horizontalScroll(hScroll)) {
                Row(modifier = Modifier.border(1.dp, NavyHeader)) {
                    SummaryHeaderBox("कक्षा", 56.dp, 46.dp, LightBlueHeader, NavyHeader)
                    SummaryHeaderBox("दर्ज विद्यार्थी", 78.dp, 46.dp, LightBlueHeader, NavyHeader)
                    Column {
                        SummaryHeaderBox("ग्रेडवार विद्यार्थी संख्या", 384.dp, 22.dp, NavyHeader, Color.White)
                        Row {
                            PRATIBHA_GRADE_ORDER.forEach { g ->
                                SummaryHeaderBox(g, 48.dp, 24.dp, gradeColColor(g), Color.White)
                            }
                        }
                    }
                    SummaryHeaderBox("अनुपस्थित", 68.dp, 46.dp, LightBlueHeader, NavyHeader)
                }

                val rows = report.cumulativeRows + report.cumulativeTotalRow
                rows.forEachIndexed { idx, row ->
                    val isTotal = idx == rows.lastIndex
                    val bg = when {
                        isTotal -> LightBlueHeader
                        idx % 2 == 1 -> TableAltRow
                        else -> Color.White
                    }
                    Row(modifier = Modifier.background(bg).border(if (isTotal) 1.dp else 0.5.dp, if (isTotal) NavyHeader else TableBorder)) {
                        SummaryCellBox(row.className, 56.dp, bold = true, textColor = NavyHeader)
                        SummaryCellBox(if (row.enrolledCount > 0 || (isTotal && row.hasData)) "${row.enrolledCount}" else "", 78.dp, bold = isTotal)
                        PRATIBHA_GRADE_ORDER.forEach { g ->
                            SummaryCellBox(if (row.hasData) "${row.counts.countFor(g)}" else "", 48.dp, bold = isTotal)
                        }
                        SummaryCellBox(if (row.hasData) "${row.counts.absentCount}" else "", 68.dp, bold = isTotal)
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "ख. ग्रेडिंग संरचना (कक्षा 4–8)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = NavyHeader
                )
                Spacer(Modifier.height(6.dp))

                Row(modifier = Modifier.border(1.dp, NavyHeader)) {
                    SummaryHeaderBox("ग्रेड", 134.dp, 28.dp, LightBlueHeader, NavyHeader)
                    report.gradingStructure.forEach { band ->
                        SummaryHeaderBox(band.grade, 68.dp, 28.dp, gradeColColor(band.grade), Color.White)
                    }
                }
                Row(modifier = Modifier.background(Color.White)) {
                    SummaryHeaderBox("प्रतिशत अंक", 134.dp, 30.dp, LightBlueHeader, NavyHeader)
                    report.gradingStructure.forEach { band ->
                        SummaryCellBox(band.percentLabelHi, 68.dp, height = 30.dp)
                    }
                }
                Row(modifier = Modifier.background(TableAltRow)) {
                    SummaryHeaderBox("प्राप्तांक : कक्षा 4–5\n(4 विषय · 240 में से)", 134.dp, 36.dp, TableAltRow, NavyHeader)
                    report.gradingStructure.forEach { band ->
                        SummaryCellBox(band.class45RangeLabel, 68.dp, height = 36.dp)
                    }
                }
                Row(modifier = Modifier.background(Color.White)) {
                    SummaryHeaderBox("प्राप्तांक : कक्षा 6–8\n(6 विषय · 360 में से)", 134.dp, 36.dp, TableAltRow, NavyHeader)
                    report.gradingStructure.forEach { band ->
                        SummaryCellBox(band.class68RangeLabel, 68.dp, height = 36.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryHeaderBox(
    text: String,
    width: Dp,
    height: Dp,
    bg: Color,
    textColor: Color
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .background(bg)
            .border(0.5.dp, TableBorder)
            .padding(horizontal = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SummaryCellBox(
    text: String,
    width: Dp,
    height: Dp = 28.dp,
    alignLeft: Boolean = false,
    bold: Boolean = false,
    textColor: Color = Color(0xFF162238)
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .border(0.5.dp, TableBorder)
            .padding(horizontal = 5.dp),
        contentAlignment = if (alignLeft) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 10.5f.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            textAlign = if (alignLeft) TextAlign.Start else TextAlign.Center,
            maxLines = 1
        )
    }
}
