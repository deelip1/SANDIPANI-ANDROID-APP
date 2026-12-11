package com.example.ui.screens.rubric

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EffectivePermissions
import com.example.data.model.LearningLevel
import com.example.data.model.LearningOutcomeDoc
import com.example.data.model.MpBoardAssessmentType
import com.example.data.model.RubricEvaluationStatus
import com.example.data.model.StudentRubricEvaluationDoc
import com.example.util.LoPerformanceStat
import com.example.util.MpBoardRubricEngine

/**
 * Tab 1 (Principal & Super Admin Analytics & Review Dashboard):
 * - Wing / Class / Subject / Assessment Type filters
 * - School-Wide Learning Level Donut Chart (Canvas)
 * - Class & Section Comparison Bars
 * - Subject-Wise & MP Board Grade Distribution (A+ to E)
 * - RSKMP LO Gap Analysis: Top 5 Performing vs Bottom 5 Non-Performing LOs with interactive weak-student drill-down
 * - Submission Tracking & Principal Review Workflow (Approve / Return with mandatory remark, strict no self-approval)
 */
@Composable
fun PrincipalLoAnalyticsTab(
    currentUserId: String,
    permissions: EffectivePermissions,
    learningOutcomes: List<LearningOutcomeDoc>,
    evaluationSheets: List<StudentRubricEvaluationDoc>,
    isBusy: Boolean,
    onReviewSheet: (sheet: StudentRubricEvaluationDoc, approve: Boolean, remark: String) -> Unit
) {
    var selectedWing by remember { mutableStateOf("All Wings") }
    var selectedClass by remember { mutableStateOf("All") }
    var selectedSubject by remember { mutableStateOf("All") }
    var selectedType by remember { mutableStateOf("All") }

    var drillDownLo by remember { mutableStateOf<LoPerformanceStat?>(null) }
    var returnDialogSheet by remember { mutableStateOf<StudentRubricEvaluationDoc?>(null) }
    var returnRemark by remember { mutableStateOf("") }

    val availableClasses = remember(evaluationSheets) {
        listOf("All") + evaluationSheets.map { it.className }.distinct()
            .sortedBy { it.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 99 }
    }

    val analytics = remember(
        evaluationSheets,
        learningOutcomes,
        selectedWing,
        selectedClass,
        selectedSubject,
        selectedType
    ) {
        MpBoardRubricEngine.computeSchoolAnalytics(
            sheets = evaluationSheets,
            allLos = learningOutcomes,
            wingFilter = selectedWing,
            classFilter = selectedClass,
            subjectFilter = selectedSubject,
            assessmentTypeFilter = selectedType
        )
    }

    val pendingReviewSheets = remember(evaluationSheets) {
        evaluationSheets.filter { it.statusEnum == RubricEvaluationStatus.SUBMITTED }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Filters Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "प्राचार्य RSKMP / MP Board लर्निंग लेवल डैशबोर्ड",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(MpBoardRubricEngine.WINGS) { wing ->
                            FilterChip(selected = selectedWing == wing, onClick = { selectedWing = wing }, label = { Text(wing) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableClasses) { cls ->
                            FilterChip(
                                selected = selectedClass == cls,
                                onClick = { selectedClass = cls },
                                label = { Text(if (cls == "All") "सभी कक्षाएँ" else "कक्षा $cls") }
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("All") + MpBoardRubricEngine.SUPPORTED_SUBJECTS) { subj ->
                            FilterChip(
                                selected = selectedSubject == subj,
                                onClick = { selectedSubject = subj },
                                label = { Text(if (subj == "All") "सभी विषय" else subj) }
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedType == "All",
                                onClick = { selectedType = "All" },
                                label = { Text("सभी परीक्षाएँ") }
                            )
                        }
                        items(MpBoardAssessmentType.entries) { type ->
                            FilterChip(
                                selected = selectedType == type.name,
                                onClick = { selectedType = type.name },
                                label = { Text(type.labelHi) }
                            )
                        }
                    }
                }
            }
        }

        // 2. KPI Summary Strip
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniMetricTile("कुल मूल्यांकन", "${analytics.totalEvaluatedStudents}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                MiniMetricTile("विद्यालय औसत", "${analytics.overallAveragePercent}%", Color(0xFF1D4ED8), Modifier.weight(1f))
                MiniMetricTile("समीक्षा लंबित", "${analytics.submittedSheets}", Color(0xFFD97706), Modifier.weight(1f))
                MiniMetricTile("अनुमोदित", "${analytics.approvedSheets}", Color(0xFF15803D), Modifier.weight(1f))
            }
        }

        // 3. School-Wide Learning Level Donut Chart
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "विद्यालय लर्निंग लेवल वितरण (4-Level Donut Chart)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        LearningLevelDonutChart(
                            levelCounts = analytics.levelCounts,
                            centerLabel = "${analytics.totalEvaluatedStudents}",
                            modifier = Modifier.size(136.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val total = analytics.totalEvaluatedStudents.coerceAtLeast(1)
                            LearningLevel.entries.forEach { lvl ->
                                val cnt = analytics.levelCounts[lvl] ?: 0
                                val pct = ((cnt * 1000) / total) / 10.0
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(Modifier.size(10.dp).background(Color(lvl.colorHex), CircleShape))
                                        Text(lvl.shortBadge, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    }
                                    Text("$cnt ($pct%)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. MP Board Grade Distribution (A+ to E)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "MP Board / RSKMP ग्रेड वितरण (A+ से E)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    val maxGradeCount = (analytics.gradeCounts.values.maxOrNull() ?: 1).coerceAtLeast(1)
                    Row(
                        modifier = Modifier.fillMaxWidth().height(110.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        listOf("A+", "A", "B+", "B", "C+", "C", "D", "E").forEach { grade ->
                            val cnt = analytics.gradeCounts[grade] ?: 0
                            val fraction = (cnt.toFloat() / maxGradeCount.toFloat()).coerceIn(0.06f, 1f)
                            val barColor = when (grade) {
                                "A+", "A" -> Color(0xFF15803D)
                                "B+", "B" -> Color(0xFF1D4ED8)
                                "C+", "C" -> Color(0xFFD97706)
                                else -> Color(0xFFDC2626)
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Text("$cnt", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.75f)
                                        .height((68 * fraction).dp)
                                        .background(barColor, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(grade, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 5. Class & Section Comparison
        if (analytics.classSectionComparison.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "कक्षा एवं सेक्शन तुलना (Class-Section Comparison)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        analytics.classSectionComparison.forEach { cs ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("कक्षा ${cs.classSectionLabel} (${cs.evaluatedRows} छात्र)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                    Text("औसत ${cs.averagePercent}% · उपचारात्मक: ${cs.remedialCount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                LinearProgressIndicator(
                                    progress = { (cs.averagePercent / 100.0).toFloat().coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(6.dp)),
                                    color = when {
                                        cs.averagePercent >= 80 -> Color(0xFF15803D)
                                        cs.averagePercent >= 60 -> Color(0xFF1D4ED8)
                                        cs.averagePercent >= 40 -> Color(0xFFD97706)
                                        else -> Color(0xFFDC2626)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. RSKMP LO Gap Analysis (Top 5 Performing vs Bottom 5 Non-Performing with Interactive Drill-Down)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "RSKMP लर्निंग आउटकम गैप विश्लेषण (LO Gap Analysis)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "कमज़ोर LO पर टैप करें → उपचारात्मक छात्रों की सूची देखें (Tap any weak LO to drill down)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (analytics.allLoStats.isEmpty()) {
                        Text(
                            text = "LO गैप विश्लेषण हेतु कम से कम एक कक्षा का रुब्रिक मूल्यांकन दर्ज करें।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.AutoMirrored.Filled.TrendingDown, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
                            Text("बॉटम 5 कमज़ोर LO (Remedial Focus)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFFB91C1C))
                        }
                        analytics.bottomNonPerformingLos.forEach { stat ->
                            LoStatBarRow(stat = stat, isWeak = true, onClick = { drillDownLo = stat })
                        }

                        HorizontalDivider()

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, tint = Color(0xFF15803D), modifier = Modifier.size(18.dp))
                            Text("शीर्ष 5 उच्च प्रदर्शन LO (Top Performing)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFF166534))
                        }
                        analytics.topPerformingLos.forEach { stat ->
                            LoStatBarRow(stat = stat, isWeak = false, onClick = { drillDownLo = stat })
                        }
                    }
                }
            }
        }

        // 7. Submission Tracking & Principal Review Queue
        item {
            Text(
                text = "शिक्षक रुब्रिक प्रस्तुति एवं अनुमोदन कतार (${pendingReviewSheets.size} लंबित)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (evaluationSheets.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "अभी तक कोई रुब्रिक मूल्यांकन शीट प्रस्तुत नहीं की गई है।",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(evaluationSheets, key = { it.id }) { sheet ->
                val isSelfSubmission = sheet.teacherUid.isNotBlank() &&
                    sheet.teacherUid == currentUserId &&
                    !permissions.isSuperAdminOwner
                val canReviewNow = (permissions.canApproveRubrics || permissions.isSuperAdminOwner) &&
                    sheet.statusEnum == RubricEvaluationStatus.SUBMITTED &&
                    !isSelfSubmission

                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "कक्षा ${sheet.className}-${sheet.section} · ${sheet.subject}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${sheet.assessmentTypeEnum.labelHi} · शिक्षक: ${sheet.teacherName.ifBlank { "-" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            RubricStatusPill(sheet.statusEnum)
                        }
                        Text(
                            text = "मूल्यांकित: ${sheet.evaluatedCount}/${sheet.totalStudentsCount} · औसत: ${sheet.averagePercentage}% · उपचारात्मक: ${sheet.remedialCount}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        if (sheet.reviewRemark.isNotBlank()) {
                            Text(
                                text = "समीक्षा टिप्पणी (${sheet.reviewedByName}): ${sheet.reviewRemark}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelfSubmission && sheet.statusEnum == RubricEvaluationStatus.SUBMITTED) {
                            Text(
                                text = "सुरक्षा नियम: स्वयं की प्रस्तुत शीट का स्व-अनुमोदन अवरुद्ध है (No Self-Approval)।",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFB91C1C),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (canReviewNow) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { onReviewSheet(sheet, true, "Approved by Principal") },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("rubric_approve_btn_${sheet.id}")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("अनुमोदित करें")
                                }
                                OutlinedButton(
                                    onClick = {
                                        returnRemark = ""
                                        returnDialogSheet = sheet
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("rubric_return_btn_${sheet.id}")
                                ) {
                                    Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("वापस भेजें")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Weak-Student Drill-Down Modal
    drillDownLo?.let { loStat ->
        AlertDialog(
            onDismissRequest = { drillDownLo = null },
            title = { Text("${loStat.loCode} · ${loStat.subject} (कक्षा ${loStat.className})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(loStat.descriptionHi, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(loStat.descriptionEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "दक्षता प्राप्ति: ${loStat.achievedCount}/${loStat.totalEvaluated} (${loStat.masteryPercent}%)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    HorizontalDivider()
                    if (loStat.weakStudents.isEmpty()) {
                        Text("सभी मूल्यांकित विद्यार्थियों ने यह LO प्राप्त कर लिया है!", color = Color(0xFF15803D))
                    } else {
                        Text("उपचारात्मक शिक्षण हेतु चिन्हित छात्र (${loStat.weakStudents.size}):", fontWeight = FontWeight.Bold)
                        loStat.weakStudents.take(12).forEach { w ->
                            Text(
                                text = "• ${w.studentName} (${w.className}-${w.section}) · Grade ${w.mpBoardGrade} · ${w.overallLevel.shortBadge}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { drillDownLo = null }) { Text("बंद करें") }
            }
        )
    }

    // Return for Correction Dialog (mandatory remark)
    returnDialogSheet?.let { sheet ->
        AlertDialog(
            onDismissRequest = { returnDialogSheet = null },
            title = { Text("सुधार हेतु वापस भेजें (${sheet.className}-${sheet.section} ${sheet.subject})") },
            text = {
                OutlinedTextField(
                    value = returnRemark,
                    onValueChange = { returnRemark = it },
                    label = { Text("सुधार का कारण / टिप्पणी (अनिवार्य)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReviewSheet(sheet, false, returnRemark)
                        returnDialogSheet = null
                    },
                    enabled = returnRemark.trim().length >= 3 && !isBusy
                ) {
                    Text("वापस भेजें")
                }
            },
            dismissButton = {
                TextButton(onClick = { returnDialogSheet = null }) { Text("रद्द करें") }
            }
        )
    }
}

@Composable
private fun LoStatBarRow(
    stat: LoPerformanceStat,
    isWeak: Boolean,
    onClick: () -> Unit
) {
    val barColor = if (isWeak) Color(0xFFDC2626) else Color(0xFF15803D)
    Surface(
        color = barColor.copy(alpha = 0.06f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("lo_drilldown_${stat.loCode}")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "${stat.loCode} · ${stat.subject} (कक्षा ${stat.className})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${stat.masteryPercent}% (${stat.weakStudents.size} कमज़ोर)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = barColor
                )
            }
            Text(
                text = stat.descriptionHi,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            LinearProgressIndicator(
                progress = { (stat.masteryPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                color = barColor,
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
            )
        }
    }
}

@Composable
private fun LearningLevelDonutChart(
    levelCounts: Map<LearningLevel, Int>,
    centerLabel: String,
    modifier: Modifier = Modifier
) {
    val total = levelCounts.values.sum()
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = size.minDimension * 0.22f
            val diameter = size.minDimension - strokeW
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            if (total <= 0) {
                drawArc(
                    color = Color(0xFFE2E8F0),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW)
                )
            } else {
                var startAngle = -90f
                LearningLevel.entries.forEach { lvl ->
                    val cnt = levelCounts[lvl] ?: 0
                    if (cnt > 0) {
                        val sweep = (cnt.toFloat() / total.toFloat()) * 360f
                        drawArc(
                            color = Color(lvl.colorHex),
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                        )
                        startAngle += sweep
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerLabel, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Text("छात्र", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
