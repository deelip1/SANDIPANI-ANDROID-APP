package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.DakshataCompetencyRecord
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.DakshataRemedialPlan
import com.example.data.model.EffectivePermissions
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.Student
import com.example.ui.components.StudentVerificationReportCard
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnSaffronContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.Class1To8SectionAuditRow
import com.example.util.StudentSectionEAnalyzer
import com.example.util.StudentVerificationReport

/**
 * Live Database Section E Analyzer & Safe Corrector (Classes 1–8).
 *
 * Allows the Principal / Admin to:
 * 1. Inspect the live Class 1–8 section distribution (A–E) and anomaly alerts.
 * 2. Launch authoritative File Reconciliation (Excel/CSV) in one tap.
 * 3. Review auto-flagged unnormalized Section E strings & duplicate-roll collisions, OR
 *    select any misassigned Class 1–8 students manually and move them safely to Section E.
 * 4. Apply fixes IN-PLACE with automatic recoverable backup, 100% preserved Student IDs,
 *    Attendance records & Exam Marks, and view/share the Class 1–8 Verification Report.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudentSectionEAuditScreen(
    schoolName: String,
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    dakshataMarksSheets: List<DakshataMarksSheet>,
    dakshataCompetencyRecords: List<DakshataCompetencyRecord>,
    dakshataRemedialPlans: List<DakshataRemedialPlan>,
    permissions: EffectivePermissions,
    isBusy: Boolean,
    lastVerificationReport: StudentVerificationReport?,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onOpenFileReconciliation: () -> Unit,
    onApplyDirectCorrections: (Map<String, String>) -> Unit,
    onRestoreBackup: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    val audit = remember(
        students,
        attendanceRecords,
        dakshataMarksSheets,
        dakshataCompetencyRecords,
        dakshataRemedialPlans
    ) {
        StudentSectionEAnalyzer.analyze(
            students = students,
            attendanceRecords = attendanceRecords,
            dakshataMarksSheets = dakshataMarksSheets,
            dakshataCompetencyRecords = dakshataCompetencyRecords,
            dakshataRemedialPlans = dakshataRemedialPlans
        )
    }

    // Selected studentId -> targetSection (defaults to "E")
    val selectedFixes = remember { mutableStateMapOf<String, String>() }
    var selectedClassFilter by remember { mutableStateOf("6") }
    var selectedSectionFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var targetSection by remember { mutableStateOf("E") }
    var showConfirmDialog by remember { mutableStateOf(false) }

    // Pre-select high-confidence unnormalized Section E records automatically
    LaunchedEffect(audit.suspectedStudents) {
        audit.suspectedStudents
            .filter { it.autoSelectByDefault }
            .forEach { candidate ->
                if (!selectedFixes.containsKey(candidate.student.id)) {
                    selectedFixes[candidate.student.id] = candidate.recommendedSection
                }
            }
        // Default class filter to the first class with an issue or missing Section E
        val priorityClass = audit.classRows.firstOrNull { it.suspectedIssuesCount > 0 || it.isSectionAOversized }?.className
            ?: audit.classRows.firstOrNull { it.totalStudents > 0 }?.className
        if (priorityClass != null && students.none { it.className.trim() == selectedClassFilter }) {
            selectedClassFilter = priorityClass
        }
    }

    val filteredClassStudents = remember(students, selectedClassFilter, selectedSectionFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        students
            .filter { it.className.trim() == selectedClassFilter }
            .filter { selectedSectionFilter == "ALL" || it.section.trim().equals(selectedSectionFilter, ignoreCase = true) }
            .filter { stu ->
                q.isEmpty() ||
                    stu.name.lowercase().contains(q) ||
                    stu.rollNo.lowercase().contains(q) ||
                    stu.scholarNo.lowercase().contains(q) ||
                    stu.fatherName.lowercase().contains(q)
            }
            .sortedWith(compareBy({ it.section.trim() }, { it.rollNo.toIntOrNull() ?: Int.MAX_VALUE }, { it.name }))
    }

    fun shareVerificationText(reportText: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Section E Verification Report (Classes 1-8)")
                putExtra(Intent.EXTRA_TEXT, reportText)
            }
            context.startActivity(Intent.createChooser(intent, "Share Verification Report"))
        }.onFailure {
            onShowMessage("रिपोर्ट शेयर करने में त्रुटि हुई।")
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Section E डेटाबेस जांच व सुधार",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Classes 1–8 • ID, Attendance & Exam Marks 100% Safe",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("section_e_audit_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!permissions.actingAsPrincipal && !permissions.canEditAnyStudentField) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "यह सुविधा केवल प्राचार्य / एडमिन के लिए उपलब्ध है।",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Data Integrity Guarantee Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = EmeraldPresentContainer.copy(alpha = 0.7f)),
                    border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("section_e_integrity_shield_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = EmeraldPresent,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "100% डेटा सुरक्षा गारंटी (In-Place Safe Correction)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPresent
                            )
                        }
                        Text(
                            text = "सुधार से पहले स्वतः बैकअप बनता है। सभी Student ID, उपस्थिति (${audit.totalLinkedAttendanceEntries}), परीक्षा अंक (${audit.totalLinkedExamMarksEntries}) और दक्षता रिकॉर्ड (${audit.totalLinkedCompetencyRecords + audit.totalLinkedRemedialPlans}) बिना किसी हानि के सुरक्षित रहेंगे।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MiniAuditBadge("Classes 1–8", "${audit.totalStudentsIn1To8}", Modifier.weight(1f))
                            MiniAuditBadge("Section E", "${audit.totalSectionEStudents}", Modifier.weight(1f))
                            MiniAuditBadge("संदिग्ध/त्रुटि", "${audit.suspectedStudents.size}", Modifier.weight(1f))
                        }
                    }
                }
            }

            // 2. Authoritative Source File Reconciliation CTA
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "विधि 1 (अनुशंसित): मूल छात्र फ़ाइल से स्वतः मिलान",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "अपनी मूल Excel/CSV छात्र सूची अपलोड करें — सिस्टम Scholar/Samagra/PEN/ID से मिलान कर सभी कक्षा 1–8 के Section E छात्रों को एक क्लिक में सही करेगा।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onOpenFileReconciliation,
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("open_file_reconciliation_button")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("मूल छात्र फ़ाइल चुनें (Reconcile & Fix from File)")
                        }
                    }
                }
            }

            // 3. Live Class 1–8 Section Distribution Matrix (A–E)
            item {
                Class1To8DistributionCard(
                    rows = audit.classRows,
                    selectedClass = selectedClassFilter,
                    onSelectClass = { cls ->
                        selectedClassFilter = cls
                        selectedSectionFilter = "ALL"
                    }
                )
            }

            // 4. Auto-Detected Suspected Section E Anomalies
            if (audit.suspectedStudents.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = SaffronContainer.copy(alpha = 0.55f)),
                        border = BorderStroke(1.dp, SaffronGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("suspected_section_e_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = OnSaffronContainer)
                                Text(
                                    text = "स्वतः पहचाने गए संभावित Section E छात्र (${audit.suspectedStudents.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSaffronContainer
                                )
                            }
                            audit.suspectedStudents.take(30).forEach { candidate ->
                                val isChecked = selectedFixes.containsKey(candidate.student.id)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (isChecked) selectedFixes.remove(candidate.student.id)
                                            else selectedFixes[candidate.student.id] = candidate.recommendedSection
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { checked ->
                                                if (checked) selectedFixes[candidate.student.id] = candidate.recommendedSection
                                                else selectedFixes.remove(candidate.student.id)
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${candidate.student.name} (कक्षा ${candidate.student.className}-${candidate.student.section} → ${candidate.recommendedSection})",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = candidate.reason,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Roll: ${candidate.student.rollNo.ifBlank { "-" }} • ID Safe • Att: ${candidate.linkedData.attendanceDaysCount} • Marks: ${candidate.linkedData.examMarksEntriesCount}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldPresent
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Method 2: Class-Wise Manual Selector (Classes 1–8)
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "विधि 2: लाइव डेटाबेस से कक्षा-वार सेक्शन सुधार (Classes 1–8)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(StudentSectionEAnalyzer.CLASSES_1_TO_8) { cls ->
                                FilterChip(
                                    selected = selectedClassFilter == cls,
                                    onClick = { selectedClassFilter = cls },
                                    label = { Text("कक्षा $cls") }
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("ALL") + SCHOOL_SECTIONS) { sec ->
                                FilterChip(
                                    selected = selectedSectionFilter == sec,
                                    onClick = { selectedSectionFilter = sec },
                                    label = { Text(if (sec == "ALL") "सभी सेक्शन" else "Sec $sec") }
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("लक्ष्य सेक्शन (Move To):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            SCHOOL_SECTIONS.forEach { sec ->
                                FilterChip(
                                    selected = targetSection == sec,
                                    onClick = { targetSection = sec },
                                    label = { Text(sec) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("नाम, रोल नं. या स्कॉलर नं. खोजें...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotBlank()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "साफ़ करें")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (filteredClassStudents.isEmpty()) {
                item {
                    Text(
                        text = "कक्षा $selectedClassFilter में इस फ़िल्टर के लिए कोई विद्यार्थी नहीं मिला।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            } else {
                items(filteredClassStudents, key = { it.id.ifBlank { "${it.className}_${it.rollNo}_${it.name}" } }) { stu ->
                    val assignedTarget = selectedFixes[stu.id]
                    val isSelected = assignedTarget != null
                    val links = audit.studentLinksById[stu.id]
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) EmeraldPresentContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) EmeraldPresent else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (isSelected) selectedFixes.remove(stu.id)
                                else if (!stu.section.trim().equals(targetSection, ignoreCase = true)) {
                                    selectedFixes[stu.id] = targetSection
                                } else {
                                    onShowMessage("${stu.name} पहले से ही Section $targetSection में हैं।")
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        if (!stu.section.trim().equals(targetSection, ignoreCase = true)) {
                                            selectedFixes[stu.id] = targetSection
                                        } else {
                                            onShowMessage("${stu.name} पहले से ही Section $targetSection में हैं।")
                                        }
                                    } else {
                                        selectedFixes.remove(stu.id)
                                    }
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${stu.name} • Roll ${stu.rollNo.ifBlank { "-" }}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "वर्तमान: कक्षा ${stu.className}-${stu.section}" +
                                        (if (assignedTarget != null) "  →  नया: कक्षा ${stu.className}-$assignedTarget" else "") +
                                        (if (stu.scholarNo.isNotBlank()) " • Scholar: ${stu.scholarNo}" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (assignedTarget != null) EmeraldPresent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (assignedTarget != null) FontWeight.Bold else FontWeight.Normal
                                )
                                Text(
                                    text = "Linked Attendance: ${links?.attendanceDaysCount ?: 0} • Exam Marks: ${links?.examMarksEntriesCount ?: 0}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 6. Apply Button Bar
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "चयनित विद्यार्थी सुधार हेतु: ${selectedFixes.size}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { selectedFixes.clear() },
                                enabled = selectedFixes.isNotEmpty() && !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("clear_section_e_selection_button")
                            ) {
                                Text("चयन हटाएं")
                            }
                            Button(
                                onClick = { showConfirmDialog = true },
                                enabled = selectedFixes.isNotEmpty() && !isBusy,
                                modifier = Modifier
                                    .weight(1.6f)
                                    .heightIn(min = 48.dp)
                                    .testTag("apply_section_e_corrections_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("सुरक्षित सुधार लागू करें")
                                }
                            }
                        }
                    }
                }
            }

            // 7. Post-Correction Class 1–8 Verification Report
            if (lastVerificationReport != null) {
                item {
                    StudentVerificationReportCard(
                        report = lastVerificationReport,
                        isPreviewOnly = false,
                        isBusy = isBusy,
                        onRestoreBackup = onRestoreBackup,
                        onShareReport = { shareVerificationText(it) },
                        schoolName = schoolName
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showConfirmDialog) {
        val affectedAttendance = selectedFixes.keys.sumOf { audit.studentLinksById[it]?.attendanceDaysCount ?: 0 }
        val affectedMarks = selectedFixes.keys.sumOf { audit.studentLinksById[it]?.examMarksEntriesCount ?: 0 }
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("Section E सुधार की पुष्टि करें") },
            text = {
                Text(
                    "आप ${selectedFixes.size} विद्यार्थियों का सेक्शन सुरक्षित रूप से अपडेट करने जा रहे हैं।\n\n" +
                        "• पहले स्वतः बैकअप स्नैपशॉट बनेगा\n" +
                        "• सभी Student ID यथावत रहेंगे (0 रिकॉर्ड डिलीट)\n" +
                        "• $affectedAttendance उपस्थिति रिकॉर्ड और $affectedMarks परीक्षा अंक सुरक्षित रहेंगे\n" +
                        "• सुधार के बाद कक्षा 1–8 सत्यापन रिपोर्ट स्वतः बनेगी।"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        val snapshot = selectedFixes.toMap()
                        selectedFixes.clear()
                        onApplyDirectCorrections(snapshot)
                    },
                    modifier = Modifier.testTag("confirm_apply_section_e_button")
                ) {
                    Text("हाँ, सुरक्षित सुधार करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text("रद्द करें")
                }
            }
        )
    }
}

@Composable
private fun MiniAuditBadge(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Class1To8DistributionCard(
    rows: List<Class1To8SectionAuditRow>,
    selectedClass: String,
    onSelectClass: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("class_1_to_8_section_matrix_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "लाइव डेटाबेस स्थिति: कक्षा 1–8 सेक्शन वितरण (A–E)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "किसी भी कक्षा की पंक्ति पर टैप करें ताकि उसके छात्र नीचे फ़िल्टर हो जाएं।",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text("Cls", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.1f))
                        SCHOOL_SECTIONS.forEach { sec ->
                            Text(
                                text = sec,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (sec == "E") EmeraldPresent else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.75f)
                            )
                        }
                        Text("Total", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.95f))
                    }
                    rows.forEachIndexed { index, row ->
                        val isSelected = row.className == selectedClass
                        val rowBg = when {
                            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            row.isSectionAOversized || row.suspectedIssuesCount > 0 -> SaffronContainer.copy(alpha = 0.4f)
                            index % 2 == 1 -> MaterialTheme.colorScheme.surfaceContainerLow
                            else -> MaterialTheme.colorScheme.surface
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .clickable { onSelectClass(row.className) }
                                .padding(horizontal = 8.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1.1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "C-${row.className}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (row.hasSectionE) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPresent, modifier = Modifier.size(13.dp))
                                } else if (row.isSectionAOversized || row.suspectedIssuesCount > 0) {
                                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = CrimsonAbsent, modifier = Modifier.size(13.dp))
                                }
                            }
                            SCHOOL_SECTIONS.forEach { sec ->
                                val cnt = row.sectionCounts[sec] ?: 0
                                Text(
                                    text = cnt.toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (sec == "E" && cnt > 0) FontWeight.ExtraBold else FontWeight.Normal,
                                    color = when {
                                        sec == "E" && cnt > 0 -> EmeraldPresent
                                        sec == "A" && row.isSectionAOversized -> CrimsonAbsent
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(0.75f)
                                )
                            }
                            Text(
                                text = row.totalStudents.toString(),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.95f)
                            )
                        }
                        if (index < rows.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                    }
                }
            }
        }
    }
}
