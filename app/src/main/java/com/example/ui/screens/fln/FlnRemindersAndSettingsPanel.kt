package com.example.ui.screens.fln

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.example.data.model.FlnCompetencyColumn
import com.example.data.model.FlnDateClock
import com.example.data.model.FlnFrameworkConfig
import com.example.data.model.FlnOriginalFormsCatalog
import com.example.data.model.FlnSubject
import com.example.data.model.FlnSupportRecord
import com.example.data.model.FlnSupportRecordType
import com.example.data.model.FlnSupportStatus

/**
 * Module 15: FLN Reminders Panel (pending assessments, scheduled reassessments,
 * remedial teaching activities, weekly/monthly FLN updates, Principal review & personal reminders).
 */
@Composable
fun FlnRemindersPanel(
    reminders: List<FlnSupportRecord>,
    pendingAssessmentCount: Int,
    remedialNeededCount: Int,
    selectedClass: String,
    selectedSection: String,
    selectedSubject: FlnSubject,
    onCreateReminder: (title: String, category: String, dueDate: String, notes: String) -> Unit,
    onUpdateStatus: (FlnSupportRecord, FlnSupportStatus) -> Unit,
    onDeleteReminder: (String) -> Unit
) {
    val categories = listOf(
        "लंबित आकलन (Pending Assessment)",
        "पुनर्मूल्यांकन (Reassessment)",
        "उपचारात्मक शिक्षण (Remedial)",
        "साप्ताहिक / मासिक रिपोर्ट",
        "संस्था प्रधान समीक्षा"
    )
    var title by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(categories.first()) }
    var dueDate by remember { mutableStateOf(FlnDateClock.todayDdMmYyyy()) }
    var notes by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Automated Actionable FLN Alert Summary
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null)
                    Text("स्वचालित FLN स्थिति अलर्ट (कक्षा $selectedClass ${selectedSubject.labelHi})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                }
                Text("• लंबित आकलन विद्यार्थी: $pendingAssessmentCount   |   उपचारात्मक शिक्षण आवश्यक: $remedialNeededCount", style = MaterialTheme.typography.bodySmall)
                if (pendingAssessmentCount > 0) {
                    OutlinedButton(
                        onClick = {
                            onCreateReminder(
                                "कक्षा $selectedClass-$selectedSection ${selectedSubject.labelHi}: $pendingAssessmentCount लंबित विद्यार्थियों का FLN आकलन पूर्ण करें",
                                categories[0],
                                FlnDateClock.todayDdMmYyyy(),
                                "स्वचालित लंबित आकलन रिमाइंडर"
                            )
                        }
                    ) {
                        Text("लंबित आकलन रिमाइंडर जोड़ें")
                    }
                }
            }
        }

        // Create Custom / Personal FLN Reminder
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("नया FLN रिमाइंडर जोड़ें", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("रिमाइंडर शीर्षक") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("नियत दिनांक (DD-MM-YYYY)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("विवरण / निर्देश (वैकल्पिक)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onCreateReminder(title, selectedCategory, dueDate, notes)
                            title = ""
                            notes = ""
                        }
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("fln_add_reminder_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("रिमाइंडर सहेजें")
                }
            }
        }

        // Active Reminders List
        val activeList = reminders.filter { it.recordTypeEnum == FlnSupportRecordType.REMINDER }
        if (activeList.isEmpty()) {
            Text("अभी कोई FLN रिमाइंडर दर्ज नहीं है।", style = MaterialTheme.typography.bodySmall)
        } else {
            activeList.forEach { rec ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text("दिनांक: ${rec.dueDateDdMmYyyy} • स्थिति: ${rec.statusEnum.labelHi} • ${rec.teacherName}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (rec.statusEnum != FlnSupportStatus.COMPLETED) {
                            IconButton(onClick = { onUpdateStatus(rec, FlnSupportStatus.COMPLETED) }) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "पूर्ण करें")
                            }
                        }
                        IconButton(onClick = { onDeleteReminder(rec.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "हटाएँ")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Modules 4 & 16: FLN Administrative Settings (Jan Shiksha Kendra, Jan Shikshak, Week, Day)
 * and Super Admin / Principal Configurable Competency Framework for Classes 4 & 5.
 * Original Classes 1–3 templates (H1–M3) remain locked for 100% source fidelity.
 */
@Composable
fun FlnSettingsAndFrameworkPanel(
    isPrincipalOrAdmin: Boolean,
    savedFrameworks: List<FlnFrameworkConfig>,
    onSaveSchoolMeta: (janShikshaKendra: String, janShikshakName: String, week: String, day: String) -> Unit,
    onSaveClass45Framework: (className: String, subject: FlnSubject, titleHi: String, columns: List<FlnCompetencyColumn>) -> Unit
) {
    val schoolMeta = remember(savedFrameworks) {
        savedFrameworks.firstOrNull { it.className == "SCHOOL_META" }
    }
    var jsk by remember(schoolMeta) { mutableStateOf(schoolMeta?.janShikshaKendra.orEmpty()) }
    var janShikshak by remember(schoolMeta) { mutableStateOf(schoolMeta?.janShikshakName.orEmpty()) }
    var defaultWeek by remember(schoolMeta) { mutableStateOf(schoolMeta?.defaultWeek.orEmpty()) }
    var defaultDay by remember(schoolMeta) { mutableStateOf(schoolMeta?.defaultDay.orEmpty()) }

    var editClass by remember { mutableStateOf("4") }
    var editSubject by remember { mutableStateOf(FlnSubject.HINDI) }
    val resolvedTpl = remember(editClass, editSubject, savedFrameworks) {
        FlnOriginalFormsCatalog.resolveTemplate(editClass, editSubject, savedFrameworks)
    }
    var editColumns by remember(editClass, editSubject, savedFrameworks) {
        mutableStateOf(resolvedTpl.columns)
    }
    var newColTitle by remember { mutableStateOf("") }
    var newColCriteria by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!isPrincipalOrAdmin) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Text(
                    "FLN प्रशासनिक सेटिंग्स एवं कक्षा 4–5 दक्षता ढाँचा केवल संस्था प्रधान / सुपर एडमिन द्वारा संपादित किया जा सकता है।",
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            return
        }

        // School Original PDF Header Defaults
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("मूल PDF प्रपत्र हेडर विवरण (विद्यालय / जनशिक्षा केन्द्र)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = jsk, onValueChange = { jsk = it }, label = { Text("जनशिक्षा केन्द्र (Jan Shiksha Kendra)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = janShikshak, onValueChange = { janShikshak = it }, label = { Text("जनशिक्षक का नाम (Jan Shikshak)") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = defaultWeek, onValueChange = { defaultWeek = it }, label = { Text("डिफ़ॉल्ट सप्ताह") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = defaultDay, onValueChange = { defaultDay = it }, label = { Text("डिफ़ॉल्ट दिवस") }, modifier = Modifier.weight(1f))
                }
                Button(
                    onClick = { onSaveSchoolMeta(jsk, janShikshak, defaultWeek, defaultDay) },
                    modifier = Modifier.fillMaxWidth().testTag("fln_save_meta_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("हेडर विवरण सहेजें")
                }
            }
        }

        // Super Admin Class 4 & 5 Configurable Framework Editor
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("कक्षा 4 एवं 5 दक्षता ढाँचा संपादक (एप्लिकेशन-कॉन्फ़िगर)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "कक्षा 1–3 के मूल प्रपत्र (H1, M1, H2, M2, H3, M3) शासकीय PDF के अनुसार संरक्षित हैं। यहाँ आप कक्षा 4 व 5 की दक्षताएँ कॉन्फ़िगर कर सकते हैं।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = editClass == "4", onClick = { editClass = "4" }, label = { Text("कक्षा 4") })
                    FilterChip(selected = editClass == "5", onClick = { editClass = "5" }, label = { Text("कक्षा 5") })
                    FilterChip(selected = editSubject == FlnSubject.HINDI, onClick = { editSubject = FlnSubject.HINDI }, label = { Text("हिंदी") })
                    FilterChip(selected = editSubject == FlnSubject.MATH, onClick = { editSubject = FlnSubject.MATH }, label = { Text("गणित") })
                }

                HorizontalDivider()
                editColumns.forEachIndexed { idx, col ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("स्तर ${col.level}: ${col.titleHi}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                            if (col.criteriaHi.isNotBlank()) {
                                Text(col.criteriaHi, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (col.level > 0) {
                            IconButton(
                                onClick = {
                                    val updated = editColumns.filterIndexed { i, _ -> i != idx }
                                        .mapIndexed { newIdx, c -> c.copy(level = newIdx) }
                                    editColumns = updated
                                }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "हटाएँ")
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = newColTitle,
                    onValueChange = { newColTitle = it },
                    label = { Text("नई दक्षता का नाम जोड़ें") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newColCriteria,
                    onValueChange = { newColCriteria = it },
                    label = { Text("आकलन मानदंड / विवरण (वैकल्पिक)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (newColTitle.isNotBlank() && editColumns.size < 20) {
                                editColumns = editColumns + FlnCompetencyColumn(
                                    level = editColumns.size,
                                    titleHi = newColTitle.trim(),
                                    criteriaHi = newColCriteria.trim()
                                )
                                newColTitle = ""
                                newColCriteria = ""
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("दक्षता जोड़ें")
                    }
                    Button(
                        onClick = {
                            onSaveClass45Framework(editClass, editSubject, resolvedTpl.exactTopTitleHi, editColumns)
                        },
                        modifier = Modifier.weight(1f).testTag("fln_save_framework_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("ढाँचा सहेजें")
                    }
                }
            }
        }
    }
}
