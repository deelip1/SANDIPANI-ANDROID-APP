package com.example.ui.screens.lessonplan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.LESSON_PLAN_CLASSES
import com.example.data.model.LessonPlanFormatMode
import com.example.data.model.LessonPlanRecord
import com.example.data.model.MpBoardNcertSyllabusDefaults
import com.example.data.model.SyllabusChapterEntry
import com.example.data.model.defaultLessonPlanSubjectsForClass
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo

@Composable
internal fun LessonPlanHistoryPanel(
    plans: List<LessonPlanRecord>,
    todayDateIso: String,
    isPrincipalOrAdmin: Boolean,
    currentUid: String,
    onOpenPlan: (LessonPlanRecord) -> Unit,
    onDuplicateForToday: (LessonPlanRecord, String) -> Unit,
    onExportPdf: (LessonPlanRecord, LessonPlanFormatMode) -> Unit,
    onDeletePlan: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var classFilter by remember { mutableStateOf("ALL") }
    var subjectFilter by remember { mutableStateOf("ALL") }

    val availableSubjects = remember(plans) {
        plans.map { it.subjectName }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filteredPlans = remember(plans, searchQuery, classFilter, subjectFilter) {
        val q = searchQuery.trim().lowercase()
        plans.filter { p ->
            val matchClass = classFilter == "ALL" || p.className == classFilter
            val matchSubject = subjectFilter == "ALL" || p.subjectName == subjectFilter
            val matchSearch = q.isBlank() ||
                p.chapterName.lowercase().contains(q) ||
                p.topicName.lowercase().contains(q) ||
                p.subjectName.lowercase().contains(q) ||
                p.teachingDateIso.lowercase().contains(q) ||
                p.teacherName.lowercase().contains(q) ||
                "कक्षा ${p.className}".lowercase().contains(q)
            matchClass && matchSubject && matchSearch
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            label = { Text("दिनांक, कक्षा, विषय, पाठ या शिक्षक से खोजें") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("lp_history_search_input")
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                FilterChip(
                    selected = classFilter == "ALL",
                    onClick = { classFilter = "ALL" },
                    label = { Text("सभी कक्षाएँ (${plans.size})") }
                )
            }
            items(LESSON_PLAN_CLASSES) { cls ->
                val count = plans.count { it.className == cls }
                if (count > 0) {
                    FilterChip(
                        selected = classFilter == cls,
                        onClick = { classFilter = cls },
                        label = { Text("कक्षा $cls ($count)") }
                    )
                }
            }
        }

        if (availableSubjects.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = subjectFilter == "ALL",
                        onClick = { subjectFilter = "ALL" },
                        label = { Text("सभी विषय") }
                    )
                }
                items(availableSubjects) { subj ->
                    FilterChip(
                        selected = subjectFilter == subj,
                        onClick = { subjectFilter = subj },
                        label = { Text(subj) }
                    )
                }
            }
        }

        if (filteredPlans.isEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("कोई सहेजी गई पाठ योजना नहीं मिली", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "'1. नया प्लान' टैब से AI पाठ योजना बनाकर सेव करें — आपकी सभी योजनाएँ यहाँ सुरक्षित रहेंगी।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            filteredPlans.forEach { plan ->
                val canDelete = isPrincipalOrAdmin || plan.teacherUid == currentUid
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = RoyalIndigo.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = "कक्षा ${plan.className}-${plan.section} • ${plan.subjectName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = RoyalIndigo,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = plan.teachingDateIso,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${plan.chapterName} — ${plan.topicName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "शिक्षक: ${plan.teacherName} • अवधि: ${plan.durationMinutes} मि. • ${plan.sourceModeEnum.labelHi}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            FilledTonalButton(
                                onClick = { onOpenPlan(plan) },
                                modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("खोलें", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onDuplicateForToday(plan, todayDateIso) },
                                modifier = Modifier.weight(1.2f).heightIn(min = 42.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("पुनः उपयोग", maxLines = 1)
                            }
                            IconButton(onClick = { onExportPdf(plan, plan.preferredFormatEnum) }) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF डाउनलोड", tint = RoyalIndigo)
                            }
                            if (canDelete) {
                                IconButton(onClick = { onDeletePlan(plan.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "हटाएँ", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
internal fun LessonPlanMonitoringAndSyllabusPanel(
    allPlans: List<LessonPlanRecord>,
    customSyllabusChapters: List<SyllabusChapterEntry>,
    isPrincipalOrAdmin: Boolean,
    isBusy: Boolean,
    onSaveSyllabusChapter: (SyllabusChapterEntry) -> Unit,
    onDeleteSyllabusChapter: (String) -> Unit
) {
    var selectedClass by remember { mutableStateOf("6") }
    val subjectsForClass = remember(selectedClass) { defaultLessonPlanSubjectsForClass(selectedClass) }
    var selectedSubject by remember(subjectsForClass) { mutableStateOf(subjectsForClass.first()) }
    var textbookName by remember { mutableStateOf("MP बोर्ड / NCERT पाठ्यपुस्तक") }
    var chapterNoText by remember { mutableStateOf("1") }
    var chapterName by remember { mutableStateOf("") }
    var topicsRaw by remember { mutableStateOf("") }

    val mergedChapters = remember(customSyllabusChapters, selectedClass, selectedSubject) {
        MpBoardNcertSyllabusDefaults.mergeChapters(customSyllabusChapters, selectedClass, selectedSubject)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Principal Teacher-wise Lesson Planning Monitor
        if (isPrincipalOrAdmin) {
            val teacherStats = remember(allPlans) {
                allPlans.groupBy { it.teacherName.ifBlank { it.teacherUid } }
                    .map { (name, list) ->
                        Triple(
                            name,
                            list.size,
                            "कक्षाएँ: ${list.map { it.className }.distinct().sorted().joinToString(", ")} • अंतिम दिनांक: ${list.maxOfOrNull { it.teachingDateIso }.orEmpty()}"
                        )
                    }
                    .sortedByDescending { it.second }
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("lp_principal_monitor_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "प्राचार्य मॉनिटरिंग — शिक्षकवार पाठ योजना स्थिति",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "कुल सहेजी गई पाठ योजनाएँ: ${allPlans.size} • सक्रिय शिक्षक: ${teacherStats.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = RoyalIndigo,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (teacherStats.isEmpty()) {
                        Text(
                            text = "अभी तक किसी शिक्षक ने पाठ योजना सेव नहीं की है।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        teacherStats.forEach { (name, count, meta) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Surface(shape = RoundedCornerShape(8.dp), color = EmeraldPresent.copy(alpha = 0.16f)) {
                                        Text(
                                            text = "$count प्लान",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldPresent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Editable MP Board / NCERT Syllabus Catalog
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.MenuBook, contentDescription = null, tint = RoyalIndigo)
                    Text(
                        text = "MP बोर्ड / NCERT पाठ्यक्रम डेटाबेस (सभी कक्षाएँ: Pre-Primary से 12)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LESSON_PLAN_CLASSES) { cls ->
                        FilterChip(selected = selectedClass == cls, onClick = { selectedClass = cls }, label = { Text("कक्षा $cls") })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(subjectsForClass) { subj ->
                        FilterChip(selected = selectedSubject == subj, onClick = { selectedSubject = subj }, label = { Text(subj) })
                    }
                }

                mergedChapters.forEach { ch ->
                    val isCustom = !ch.id.startsWith("default_") && ch.id.isNotBlank()
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(ch.displayTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                if (ch.textbookName.isNotBlank()) {
                                    Text(ch.textbookName, style = MaterialTheme.typography.labelSmall, color = RoyalIndigo)
                                }
                                if (ch.topics.isNotEmpty()) {
                                    Text(
                                        text = "उप-विषय: ${ch.topics.joinToString(" • ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (isPrincipalOrAdmin && isCustom) {
                                IconButton(onClick = { onDeleteSyllabusChapter(ch.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "अध्याय हटाएँ", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                if (isPrincipalOrAdmin) {
                    Spacer(Modifier.height(4.dp))
                    Text("नया MP बोर्ड / NCERT अध्याय जोड़ें या अपडेट करें", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = textbookName,
                        onValueChange = { textbookName = it },
                        label = { Text("पाठ्यपुस्तक का नाम") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = chapterNoText,
                            onValueChange = { chapterNoText = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text("अध्याय क्र.") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.32f)
                        )
                        OutlinedTextField(
                            value = chapterName,
                            onValueChange = { chapterName = it },
                            label = { Text("अध्याय का नाम") },
                            singleLine = true,
                            modifier = Modifier.weight(0.68f)
                        )
                    }
                    OutlinedTextField(
                        value = topicsRaw,
                        onValueChange = { topicsRaw = it },
                        label = { Text("उप-विषय (कॉमा से अलग लिखें)") },
                        placeholder = { Text("जैसे: स्वपोषी पोषण, प्रकाश संश्लेषण, परजीवी पादप") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (chapterName.isBlank()) return@Button
                            val topics = topicsRaw.split(",", "،", "\n").map { it.trim() }.filter { it.isNotBlank() }
                            onSaveSyllabusChapter(
                                SyllabusChapterEntry(
                                    className = selectedClass,
                                    subjectName = selectedSubject,
                                    textbookName = textbookName.trim(),
                                    chapterNumber = chapterNoText.toIntOrNull() ?: 1,
                                    chapterName = chapterName.trim(),
                                    topics = topics,
                                    boardTag = "MP_BOARD_NCERT",
                                    verified = true,
                                    active = true
                                )
                            )
                            chapterName = ""
                            topicsRaw = ""
                        },
                        enabled = !isBusy && chapterName.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("पाठ्यक्रम अध्याय जोड़ें")
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
