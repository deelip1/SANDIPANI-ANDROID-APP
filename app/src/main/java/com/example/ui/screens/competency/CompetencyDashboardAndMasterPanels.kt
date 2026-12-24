package com.example.ui.screens.competency

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LibraryAddCheck
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AssessmentScheduleFrequency
import com.example.data.model.COMPETENCY_CLASSES
import com.example.data.model.COMPETENCY_CORE_SUBJECTS
import com.example.data.model.CompetencyAchievementLevel
import com.example.data.model.CompetencyAssessmentMode
import com.example.data.model.CompetencyAssessmentSchedule
import com.example.data.model.CompetencyDomainColumn
import com.example.data.model.CompetencyMasterItem
import com.example.data.model.CompetencyRemedialPlan
import com.example.data.model.CompetencyWrittenTest
import com.example.data.model.Student
import com.example.data.model.StudentCompetencyAssessment
import com.example.ui.components.ArchivedExamDisplayRow
import com.example.ui.components.ArchivedExamsSectionCard
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SaffronGold
import com.example.util.ChartBarPoint
import com.example.util.CompetencyAssessmentAnalyticsEngine
import com.example.util.CompetencyDashboardFilter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun CompetencyDashboardPanel(
    allStudents: List<Student>,
    assessments: List<StudentCompetencyAssessment>,
    writtenTests: List<CompetencyWrittenTest>,
    remedialPlans: List<CompetencyRemedialPlan>,
    schedules: List<CompetencyAssessmentSchedule>,
    allowedClasses: List<String>,
    allowedSubjects: List<String>,
    isPrincipalOrAdmin: Boolean,
    onOpenStudentProfile: (String) -> Unit
) {
    var selectedSession by remember { mutableStateOf("2026-27") }
    var selectedClass by remember { mutableStateOf("ALL") }
    var selectedSection by remember { mutableStateOf("ALL") }
    var selectedSubject by remember { mutableStateOf("ALL") }
    var selectedTeacher by remember { mutableStateOf("ALL") }
    var selectedMode by remember { mutableStateOf("ALL") }
    var selectedStatus by remember { mutableStateOf("ALL") }
    var selectedDate by remember { mutableStateOf("") }
    var studentQuery by remember { mutableStateOf("") }

    val availableSections = remember(allStudents, selectedClass) {
        allStudents
            .filter { selectedClass == "ALL" || it.className.trim() == selectedClass }
            .map { it.section.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }
    val availableTeachers = remember(assessments, writtenTests) {
        (assessments.map { it.teacherName } + writtenTests.map { it.teacherName })
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }
    val matchedStudentId = remember(studentQuery, allStudents) {
        if (studentQuery.isBlank()) "ALL"
        else allStudents.firstOrNull {
            it.name.contains(studentQuery.trim(), ignoreCase = true) ||
                it.rollNo.equals(studentQuery.trim(), ignoreCase = true)
        }?.id ?: "ALL"
    }

    val filter = remember(
        selectedSession, selectedClass, selectedSection, selectedSubject,
        selectedTeacher, matchedStudentId, selectedMode, selectedDate, selectedStatus
    ) {
        CompetencyDashboardFilter(
            academicSession = selectedSession,
            className = selectedClass,
            section = selectedSection,
            subjectName = selectedSubject,
            teacherName = selectedTeacher,
            studentId = matchedStudentId,
            assessmentMode = selectedMode,
            assessmentDateIso = selectedDate.trim(),
            competencyStatus = selectedStatus
        )
    }

    val summary = remember(allStudents, assessments, writtenTests, remedialPlans, filter) {
        CompetencyAssessmentAnalyticsEngine.computeDashboardSummary(
            allStudents = allStudents,
            assessments = assessments,
            writtenTests = writtenTests,
            remedialPlans = remedialPlans,
            filter = filter
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Filter Card (All 9 Filters)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "दक्षता मूल्यांकन एवं विद्यार्थी प्रगति — फ़िल्टर (कक्षा 1–8)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = RoyalIndigo
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = selectedSession,
                            onValueChange = { selectedSession = it },
                            label = { Text("शैक्षणिक सत्र") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = selectedDate,
                            onValueChange = { selectedDate = it },
                            label = { Text("दिनांक (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = studentQuery,
                        onValueChange = { studentQuery = it },
                        label = { Text("विद्यार्थी नाम / रोल नंबर से खोजें") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("comp_dash_student_search")
                    )
                    // Class Filter
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(selected = selectedClass == "ALL", onClick = { selectedClass = "ALL"; selectedSection = "ALL" }, label = { Text("सभी कक्षाएँ") })
                        }
                        items(allowedClasses) { cls ->
                            FilterChip(selected = selectedClass == cls, onClick = { selectedClass = cls; selectedSection = "ALL" }, label = { Text("कक्षा $cls") })
                        }
                    }
                    // Section & Subject Filters
                    if (availableSections.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item { FilterChip(selected = selectedSection == "ALL", onClick = { selectedSection = "ALL" }, label = { Text("सभी सेक्शन") }) }
                            items(availableSections) { sec ->
                                FilterChip(selected = selectedSection == sec, onClick = { selectedSection = sec }, label = { Text("सेक्शन $sec") })
                            }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { FilterChip(selected = selectedSubject == "ALL", onClick = { selectedSubject = "ALL" }, label = { Text("सभी विषय") }) }
                        items(allowedSubjects) { sub ->
                            FilterChip(selected = selectedSubject == sub, onClick = { selectedSubject = sub }, label = { Text(sub) })
                        }
                    }
                    // Mode, Status & Teacher Filters
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { FilterChip(selected = selectedMode == "ALL", onClick = { selectedMode = "ALL" }, label = { Text("सभी प्रकार") }) }
                        items(CompetencyAssessmentMode.entries) { m ->
                            FilterChip(selected = selectedMode == m.name, onClick = { selectedMode = m.name }, label = { Text(m.labelHi) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { FilterChip(selected = selectedStatus == "ALL", onClick = { selectedStatus = "ALL" }, label = { Text("सभी स्तर") }) }
                        items(CompetencyAchievementLevel.entries.filter { it.isAssessed }) { lvl ->
                            FilterChip(selected = selectedStatus == lvl.name, onClick = { selectedStatus = lvl.name }, label = { Text(lvl.labelHi) })
                        }
                    }
                    if (isPrincipalOrAdmin && availableTeachers.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item { FilterChip(selected = selectedTeacher == "ALL", onClick = { selectedTeacher = "ALL" }, label = { Text("सभी शिक्षक") }) }
                            items(availableTeachers) { tName ->
                                FilterChip(selected = selectedTeacher == tName, onClick = { selectedTeacher = tName }, label = { Text(tName) })
                            }
                        }
                    }
                }
            }
        }

        // All 10 KPI Dashboard Cards (2-column grid of 5 rows)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiStatCard("कुल विद्यार्थी", "${summary.totalStudents}", RoyalIndigo, Modifier.weight(1f))
                    KpiStatCard("मूल्यांकित विद्यार्थी", "${summary.studentsAssessed}", EmeraldPresent, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiStatCard("मूल्यांकन शेष विद्यार्थी", "${summary.studentsNotYetAssessed}", SaffronGold, Modifier.weight(1f))
                    KpiStatCard("प्राप्त दक्षताएँ (L3/L4)", "${summary.competenciesAchievedCount}", EmeraldPresent, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiStatCard("आंशिक प्राप्त (L2)", "${summary.competenciesPartiallyAchievedCount}", SaffronGold, Modifier.weight(1f))
                    KpiStatCard("सुधार आवश्यक (L1)", "${summary.competenciesRequiringImprovementCount}", CrimsonAbsent, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiStatCard("पूर्ण मौखिक परीक्षाएँ", "${summary.oralTestsCompleted}", RoyalIndigo, Modifier.weight(1f))
                    KpiStatCard("पूर्ण लिखित परीक्षाएँ", "${summary.writtenTestsCompleted}", RoyalIndigo, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiStatCard("लंबित मूल्यांकन", "${summary.pendingAssessmentsCount}", SaffronGold, Modifier.weight(1f))
                    KpiStatCard("विशेष सहयोग विद्यार्थी", "${summary.studentsRequiringSpecialSupportCount}", CrimsonAbsent, Modifier.weight(1f))
                }
            }
        }

        // Graphical Analysis 1: Oral vs Written Performance (Kept Strictly Separate!)
        item {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("मौखिक बनाम लिखित प्रदर्शन (पृथक विश्लेषण)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                    MetricProgressRow("मौखिक / भाषा दक्षता औसत (${summary.oralTestsCompleted} अभिलेख)", summary.oralAverageScorePercent, RoyalIndigo)
                    MetricProgressRow("लिखित परीक्षा औसत (${summary.writtenTestsCompleted} प्रविष्टियाँ)", summary.writtenAverageScorePercent, EmeraldPresent)
                    Text(
                        "नोट: मौखिक और लिखित अंक बिना निर्धारित योजना के मिश्रित नहीं किए जाते।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Graphical Analysis 2 & 3: Class-wise & Subject-wise Achievement
        item {
            ChartSeriesCard(
                title = "कक्षावार दक्षता उपलब्धि (Class-wise Achievement)",
                points = summary.classWiseAchievement,
                barColor = RoyalIndigo
            )
        }
        item {
            ChartSeriesCard(
                title = "विषयवार दक्षता उपलब्धि (Subject-wise Achievement)",
                points = summary.subjectWiseAchievement,
                barColor = EmeraldPresent
            )
        }

        // Graphical Analysis 4: Competency-wise Lowest Achievement
        item {
            ChartSeriesCard(
                title = "दक्षतावार उपलब्धि — विशेष ध्यान योग्य क्षेत्र",
                points = summary.competencyWiseAchievement,
                barColor = SaffronGold
            )
        }

        // Graphical Analysis 5: Students Requiring Special Academic Support
        item {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, CrimsonAbsent.copy(alpha = 0.4f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = CrimsonAbsent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("विशेष शैक्षणिक सहयोग वाले विद्यार्थी (${summary.studentsRequiringSupportList.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = CrimsonAbsent)
                    }
                    if (summary.studentsRequiringSupportList.isEmpty()) {
                        Text("वर्तमान फ़िल्टर में कोई Level-1 विशेष सहयोग विद्यार्थी चिह्नित नहीं है।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        summary.studentsRequiringSupportList.take(10).forEach { stu ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = CrimsonAbsent.copy(alpha = 0.06f),
                                onClick = { onOpenStudentProfile(stu.studentId) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${stu.studentName} (कक्षा ${stu.className}-${stu.section} • रोल ${stu.rollNo.ifBlank { "—" }})", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                        Text("कमज़ोर विषय: ${stu.weakSubjects.joinToString(", ")} | उपचारात्मक: ${stu.activeRemedials}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = { onOpenStudentProfile(stu.studentId) }) { Text("रिपोर्ट कार्ड") }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Graphical Analysis 6: Teacher Academic Completion Review (Non-Punitive)
        item {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("शिक्षकवार मूल्यांकन प्रगति (शैक्षणिक सहयोग एवं योजना हेतु)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                    if (summary.teacherCompletionSummaries.isEmpty()) {
                        Text("मूल्यांकन दर्ज होने पर शिक्षकवार प्रगति यहाँ दिखाई देगी।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        summary.teacherCompletionSummaries.forEach { t ->
                            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = RoyalIndigo, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(t.teacherName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "विद्यार्थी: ${t.uniqueStudentsAssessed} | मौखिक: ${t.oralCount} | लिखित टेस्ट: ${t.writtenTestCount} | गतिविधि: ${t.activityCount} | लंबित उपचारात्मक: ${t.pendingRemedials}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Upcoming Schedule Reminders Banner
        if (schedules.any { it.active }) {
            item {
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = RoyalIndigo.copy(alpha = 0.08f))) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = RoyalIndigo, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("सक्रिय मूल्यांकन कैलेंडर अनुस्मारक", fontWeight = FontWeight.Bold, color = RoyalIndigo, style = MaterialTheme.typography.titleSmall)
                        }
                        schedules.filter { it.active }.take(3).forEach { sc ->
                            Text("• ${sc.title} (${sc.frequencyEnum.labelHi}) • विषय: ${sc.subjectName} • अंतिम तिथि: ${sc.dueDateIso.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CompetencyMasterAndCalendarPanel(
    masterItems: List<CompetencyMasterItem>,
    schedules: List<CompetencyAssessmentSchedule>,
    isPrincipalOrAdmin: Boolean,
    onSeedDefaultFramework: () -> Unit,
    onSaveMasterItem: (CompetencyMasterItem) -> Unit,
    onDeleteMasterItem: (String) -> Unit,
    onSaveSchedule: (CompetencyAssessmentSchedule) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    canDeleteMasterOrSchedule: Boolean = isPrincipalOrAdmin,
    isSuperAdmin: Boolean = false,
    archivedMasterItems: List<CompetencyMasterItem> = emptyList(),
    archivedSchedules: List<CompetencyAssessmentSchedule> = emptyList(),
    onRequestDeleteMasterItem: (CompetencyMasterItem) -> Unit = { onDeleteMasterItem(it.id) },
    onRestoreMasterItem: (CompetencyMasterItem) -> Unit = {},
    onRequestPermanentDeleteMasterItem: (CompetencyMasterItem) -> Unit = {},
    onRequestDeleteSchedule: (CompetencyAssessmentSchedule) -> Unit = { onDeleteSchedule(it.id) },
    onRestoreSchedule: (CompetencyAssessmentSchedule) -> Unit = {},
    onRequestPermanentDeleteSchedule: (CompetencyAssessmentSchedule) -> Unit = {}
) {
    var selectedSubject by remember { mutableStateOf("English") }
    var selectedClass by remember { mutableStateOf("ALL") }
    var showAddMasterDialog by remember { mutableStateOf(false) }
    var showAddScheduleDialog by remember { mutableStateOf(false) }

    val subjects = remember(masterItems) {
        (COMPETENCY_CORE_SUBJECTS + masterItems.map { it.subjectName }).distinct()
    }
    val filteredMaster = remember(masterItems, selectedSubject, selectedClass) {
        masterItems.filter {
            it.subjectName.equals(selectedSubject, ignoreCase = true) &&
                (selectedClass == "ALL" || selectedClass in it.classRange)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, RoyalIndigo.copy(alpha = 0.35f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("विषयवार दक्षता मास्टर (कक्षा 1–8 • विद्यालय-विन्यासित)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                    Text(
                        "प्रत्येक विषय (English, Hindi, Mathematics, EVS, Science, Social Science, Sanskrit, Computer, GK) के लिए अलग आयु-उपयुक्त दक्षताएँ। सुपर एडमिन/प्राचार्य इन्हें संपादित या विस्तारित कर सकते हैं।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isPrincipalOrAdmin) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onSeedDefaultFramework,
                                modifier = Modifier.weight(1f).testTag("comp_seed_master_btn")
                            ) {
                                Icon(Icons.Default.LibraryAddCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("मानक दक्षताएँ लोड करें", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { showAddMasterDialog = true },
                                modifier = Modifier.testTag("comp_add_master_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("नई दक्षता")
                            }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(subjects) { sub ->
                            FilterChip(selected = selectedSubject == sub, onClick = { selectedSubject = sub }, label = { Text(sub) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { FilterChip(selected = selectedClass == "ALL", onClick = { selectedClass = "ALL" }, label = { Text("सभी कक्षाएँ") }) }
                        items(COMPETENCY_CLASSES) { c ->
                            FilterChip(selected = selectedClass == c, onClick = { selectedClass = c }, label = { Text("कक्षा $c") })
                        }
                    }
                }
            }
        }

        if (filteredMaster.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(14.dp)) {
                    Text(
                        "इस विषय के लिए अभी कोई दक्षता नहीं है। ऊपर 'मानक दक्षताएँ लोड करें' या 'नई दक्षता' बटन दबाएँ।",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredMaster, key = { it.id }) { item ->
                Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(item.displayTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${item.subSkillGroup.ifBlank { item.domainEnum.labelEn }} • डोमेन: ${item.domainEnum.labelHi} • कक्षाएँ: ${item.classRange.joinToString(",")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (canDeleteMasterOrSchedule) {
                            IconButton(
                                onClick = { onRequestDeleteMasterItem(item) },
                                modifier = Modifier.testTag("comp_delete_master_${item.id}")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "दक्षता हटाएँ / आर्काइव करें", tint = CrimsonAbsent)
                            }
                        }
                    }
                }
            }
        }

        // Assessment Calendar & Frequency Section
        item {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.4f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("मूल्यांकन कैलेंडर एवं आवृत्ति (Assessment Calendar)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = EmeraldPresent)
                        if (isPrincipalOrAdmin) {
                            OutlinedButton(onClick = { showAddScheduleDialog = true }, modifier = Modifier.testTag("comp_add_schedule_btn")) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("अनुसूची जोड़ें")
                            }
                        }
                    }
                    if (schedules.isEmpty()) {
                        Text("अभी कोई मूल्यांकन अनुसूची निर्धारित नहीं है।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        schedules.forEach { sc ->
                            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sc.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                        Text("${sc.frequencyEnum.labelHi} • ${sc.modeEnum.labelHi} • विषय: ${sc.subjectName}", style = MaterialTheme.typography.labelSmall)
                                        Text("तिथि: ${sc.startDateIso} से ${sc.dueDateIso} | कक्षाएँ: ${sc.targetClasses.joinToString(",")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (canDeleteMasterOrSchedule) {
                                        IconButton(
                                            onClick = { onRequestDeleteSchedule(sc) },
                                            modifier = Modifier.testTag("comp_delete_schedule_${sc.id}")
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "अनुसूची हटाएँ / आर्काइव करें", tint = CrimsonAbsent)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (archivedSchedules.isNotEmpty() && canDeleteMasterOrSchedule) {
            item(key = "archived_comp_schedules_section") {
                val rows = remember(archivedSchedules) {
                    archivedSchedules.map { sc ->
                        ArchivedExamDisplayRow(
                            item = sc,
                            id = sc.id,
                            title = sc.title,
                            subtitle = "${sc.frequencyEnum.labelHi} • ${sc.modeEnum.labelHi} • ${sc.subjectName}",
                            deletedByName = sc.deletedByName,
                            deleteReason = sc.deleteReason
                        )
                    }
                }
                ArchivedExamsSectionCard(
                    archivedItems = rows,
                    canRestore = canDeleteMasterOrSchedule,
                    isSuperAdmin = isSuperAdmin,
                    onRestore = onRestoreSchedule,
                    onRequestPermanentDelete = onRequestPermanentDeleteSchedule
                )
            }
        }

        if (archivedMasterItems.isNotEmpty() && canDeleteMasterOrSchedule) {
            item(key = "archived_comp_masters_section") {
                val rows = remember(archivedMasterItems) {
                    archivedMasterItems.map { it ->
                        ArchivedExamDisplayRow(
                            item = it,
                            id = it.id,
                            title = it.displayTitle,
                            subtitle = "${it.subjectName} • कक्षाएँ: ${it.classRange.joinToString(",")}",
                            deletedByName = it.deletedByName,
                            deleteReason = it.deleteReason
                        )
                    }
                }
                ArchivedExamsSectionCard(
                    archivedItems = rows,
                    canRestore = canDeleteMasterOrSchedule,
                    isSuperAdmin = isSuperAdmin,
                    onRestore = onRestoreMasterItem,
                    onRequestPermanentDelete = onRequestPermanentDeleteMasterItem
                )
            }
        }
    }

    if (showAddMasterDialog) {
        var subjectInput by remember { mutableStateOf(selectedSubject) }
        var subGroupInput by remember { mutableStateOf("") }
        var titleHiInput by remember { mutableStateOf("") }
        var titleEnInput by remember { mutableStateOf("") }
        var domain by remember { mutableStateOf(CompetencyDomainColumn.CONCEPTUAL) }
        var chosenClasses by remember { mutableStateOf(COMPETENCY_CLASSES.toSet()) }

        AlertDialog(
            onDismissRequest = { showAddMasterDialog = false },
            title = { Text("नई विषयगत दक्षता जोड़ें", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = subjectInput, onValueChange = { subjectInput = it }, label = { Text("विषय (Subject)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = subGroupInput, onValueChange = { subGroupInput = it }, label = { Text("उप-समूह (जैसे Speaking / Fractions)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = titleHiInput, onValueChange = { titleHiInput = it }, label = { Text("दक्षता विवरण (हिंदी)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = titleEnInput, onValueChange = { titleEnInput = it }, label = { Text("Competency Description (English)") }, modifier = Modifier.fillMaxWidth())
                    Text("डोमेन चुनें:", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(CompetencyDomainColumn.entries) { d ->
                            FilterChip(selected = domain == d, onClick = { domain = d }, label = { Text(d.labelHi) })
                        }
                    }
                    Text("कक्षाएँ चुनें:", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(COMPETENCY_CLASSES) { c ->
                            FilterChip(
                                selected = c in chosenClasses,
                                onClick = { chosenClasses = if (c in chosenClasses) chosenClasses - c else chosenClasses + c },
                                label = { Text(c) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (subjectInput.isNotBlank() && (titleHiInput.isNotBlank() || titleEnInput.isNotBlank()) && chosenClasses.isNotEmpty()) {
                            onSaveMasterItem(
                                CompetencyMasterItem(
                                    subjectName = subjectInput.trim(),
                                    classRange = COMPETENCY_CLASSES.filter { it in chosenClasses },
                                    domainColumn = domain.name,
                                    subSkillGroup = subGroupInput.trim().ifBlank { domain.labelEn },
                                    titleHi = titleHiInput.trim(),
                                    titleEn = titleEnInput.trim(),
                                    description = titleEnInput.ifBlank { titleHiInput }.trim(),
                                    sortOrder = masterItems.size + 1
                                )
                            )
                            showAddMasterDialog = false
                        }
                    }
                ) { Text("सहेजें") }
            },
            dismissButton = { TextButton(onClick = { showAddMasterDialog = false }) { Text("रद्द करें") } }
        )
    }

    if (showAddScheduleDialog) {
        val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
        var title by remember { mutableStateOf("") }
        var freq by remember { mutableStateOf(AssessmentScheduleFrequency.MONTHLY_COMPETENCY) }
        var mode by remember { mutableStateOf(CompetencyAssessmentMode.ORAL) }
        var subject by remember { mutableStateOf("ALL") }
        var startIso by remember { mutableStateOf(today) }
        var dueIso by remember { mutableStateOf(today) }
        var note by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddScheduleDialog = false },
            title = { Text("नई मूल्यांकन अनुसूची (Schedule)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("शीर्षक (जैसे पाक्षिक पठन जांच)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("विषय (या ALL)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = startIso, onValueChange = { startIso = it }, label = { Text("प्रारंभ") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = dueIso, onValueChange = { dueIso = it }, label = { Text("अंतिम तिथि") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(AssessmentScheduleFrequency.entries) { f ->
                            FilterChip(selected = freq == f, onClick = { freq = f }, label = { Text(f.labelHi) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(CompetencyAssessmentMode.entries) { m ->
                            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.labelHi) })
                        }
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("शिक्षकों हेतु निर्देश") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onSaveSchedule(
                                CompetencyAssessmentSchedule(
                                    title = title.trim(),
                                    frequency = freq.name,
                                    subjectName = subject.trim().ifBlank { "ALL" },
                                    assessmentMode = mode.name,
                                    startDateIso = startIso.trim(),
                                    dueDateIso = dueIso.trim(),
                                    guidanceNote = note.trim()
                                )
                            )
                            showAddScheduleDialog = false
                        }
                    }
                ) { Text("सहेजें") }
            },
            dismissButton = { TextButton(onClick = { showAddScheduleDialog = false }) { Text("रद्द करें") } }
        )
    }
}

@Composable
internal fun KpiStatCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.09f)),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

@Composable
internal fun MetricProgressRow(label: String, percent: Double, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(String.format(Locale.US, "%.1f%%", percent), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color)
        }
        LinearProgressIndicator(
            progress = { (percent / 100.0).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = color
        )
    }
}

@Composable
internal fun ChartSeriesCard(title: String, points: List<ChartBarPoint>, barColor: Color) {
    Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RoyalIndigo)
            if (points.isEmpty()) {
                Text("वास्तविक मूल्यांकन दर्ज होने पर ग्राफ़ स्वतः अद्यतन होगा।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                points.forEach { pt ->
                    MetricProgressRow("${pt.label} (${pt.count})", pt.valuePercent, barColor)
                }
            }
        }
    }
}

@Composable
internal fun LevelPillBadge(level: CompetencyAchievementLevel?) {
    val bg = when (level) {
        CompetencyAchievementLevel.LEVEL_4 -> EmeraldPresent.copy(alpha = 0.16f)
        CompetencyAchievementLevel.LEVEL_3 -> RoyalIndigo.copy(alpha = 0.14f)
        CompetencyAchievementLevel.LEVEL_2 -> SaffronGold.copy(alpha = 0.18f)
        CompetencyAchievementLevel.LEVEL_1 -> CrimsonAbsent.copy(alpha = 0.16f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when (level) {
        CompetencyAchievementLevel.LEVEL_4 -> EmeraldPresent
        CompetencyAchievementLevel.LEVEL_3 -> RoyalIndigo
        CompetencyAchievementLevel.LEVEL_2 -> SaffronGold
        CompetencyAchievementLevel.LEVEL_1 -> CrimsonAbsent
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(8.dp), color = bg) {
        Text(
            text = level?.labelHi ?: "N/A",
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
