package com.example.ui.screens.lessonplan

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.model.InstructionMedium
import com.example.data.model.LessonPlanFormatMode
import com.example.data.model.LessonSourceMode
import com.example.data.model.LessonType
import com.example.data.model.MpBoardNcertSyllabusDefaults
import com.example.data.model.SyllabusChapterEntry
import com.example.data.model.TeacherPermissionGrant
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SaffronGold
import com.example.ui.viewmodel.LessonPlanAccessHelper
import com.example.util.LessonPlanAiGenerator
import com.example.util.LessonPlanAiUiState
import com.example.util.LessonPlanGenerationRequest
import com.example.util.TeacherClassAccessScope
import java.io.File

@Composable
internal fun LessonPlanInputPanel(
    schoolName: String,
    academicSession: String,
    todayDateIso: String,
    isPrincipalOrAdmin: Boolean,
    teacherUid: String,
    teacherName: String,
    teacherUniqueId: String,
    availableSections: List<String>,
    teacherAccessScope: TeacherClassAccessScope,
    assignedSubjectsForTeacher: List<String>,
    ownPermissionGrant: TeacherPermissionGrant?,
    customSyllabusChapters: List<SyllabusChapterEntry>,
    aiState: LessonPlanAiUiState,
    onGenerate: (LessonPlanGenerationRequest, List<Uri>, Uri?) -> Unit,
    onOpenPreviewTab: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val allowedClasses = remember(isPrincipalOrAdmin, teacherAccessScope, ownPermissionGrant) {
        LessonPlanAccessHelper.allowedClasses(isPrincipalOrAdmin, teacherAccessScope, ownPermissionGrant)
    }

    if (allowedClasses.isEmpty()) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "कक्षा आवंटन उपलब्ध नहीं (No Class Assignment Found)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = "AI पाठ योजना बनाने के लिए प्राचार्य/एडमिन द्वारा आपको कम से कम एक कक्षा (Pre-Primary से कक्षा 12) या विषय आवंटित होना आवश्यक है। कृपया प्राचार्य से कक्षा-विषय मैपिंग अपडेट करवाएँ।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
        return
    }

    var selectedClass by remember(allowedClasses) { mutableStateOf(allowedClasses.first()) }
    val allowedSections = remember(isPrincipalOrAdmin, selectedClass, availableSections, teacherAccessScope, ownPermissionGrant) {
        LessonPlanAccessHelper.allowedSectionsForClass(
            isPrincipalOrAdmin, selectedClass, availableSections, teacherAccessScope, ownPermissionGrant
        )
    }
    var selectedSection by remember(allowedSections) { mutableStateOf(allowedSections.firstOrNull() ?: "A") }

    val allowedSubjects = remember(isPrincipalOrAdmin, selectedClass, assignedSubjectsForTeacher, ownPermissionGrant) {
        LessonPlanAccessHelper.allowedSubjectsForClass(
            isPrincipalOrAdmin, selectedClass, assignedSubjectsForTeacher, ownPermissionGrant
        )
    }
    var selectedSubject by remember(allowedSubjects) { mutableStateOf(allowedSubjects.firstOrNull() ?: "हिंदी (Hindi)") }

    LaunchedEffect(allowedClasses) {
        if (selectedClass !in allowedClasses) selectedClass = allowedClasses.first()
    }
    LaunchedEffect(allowedSections) {
        if (selectedSection !in allowedSections) selectedSection = allowedSections.firstOrNull() ?: "A"
    }
    LaunchedEffect(allowedSubjects) {
        if (selectedSubject !in allowedSubjects) selectedSubject = allowedSubjects.firstOrNull() ?: "हिंदी (Hindi)"
    }

    val syllabusChapters = remember(customSyllabusChapters, selectedClass, selectedSubject) {
        MpBoardNcertSyllabusDefaults.mergeChapters(customSyllabusChapters, selectedClass, selectedSubject)
    }

    var matchedChapter by remember(selectedClass, selectedSubject) { mutableStateOf<SyllabusChapterEntry?>(null) }
    var chapterName by remember { mutableStateOf("") }
    var topicName by remember { mutableStateOf("") }
    var teachingDateIso by remember { mutableStateOf(todayDateIso) }
    var periodNumber by remember { mutableStateOf("1") }
    var durationText by remember { mutableStateOf("40") }
    var selectedMedium by remember { mutableStateOf(InstructionMedium.HINDI) }
    var selectedLessonType by remember { mutableStateOf(LessonType.NEW_TOPIC) }
    var selectedFormat by remember { mutableStateOf(LessonPlanFormatMode.BRIEF_DIARY) }

    val attachedImageUris = remember { mutableStateListOf<Uri>() }
    var attachedPdfUri by remember { mutableStateOf<Uri?>(null) }
    var attachedPdfName by remember { mutableStateOf("") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var capturedFromCamera by remember { mutableStateOf(false) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = pendingCameraUri
        if (saved && uri != null) {
            if (attachedImageUris.size < LessonPlanAiGenerator.MAX_UPLOAD_PAGES) {
                attachedImageUris.add(uri)
                capturedFromCamera = true
                onShowMessage("पाठ्यपुस्तक पृष्ठ की फोटो जोड़ी गई (${attachedImageUris.size}/${LessonPlanAiGenerator.MAX_UPLOAD_PAGES})।")
            } else {
                onShowMessage("अधिकतम ${LessonPlanAiGenerator.MAX_UPLOAD_PAGES} पृष्ठ जोड़े जा सकते हैं।")
            }
        }
        pendingCameraUri = null
    }

    fun launchCameraCapture() {
        runCatching {
            val scanDir = File(context.cacheDir, "camera_scans").apply { mkdirs() }
            val photoFile = File(scanDir, "lesson_page_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        }.onFailure { err ->
            onShowMessage("कैमरा प्रारंभ नहीं हो सका: ${err.localizedMessage ?: "अज्ञात त्रुटि"}")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            onShowMessage("फोटो खींचने के लिए कैमरा अनुमति आवश्यक है। आप गैलरी या PDF भी चुन सकते हैं।")
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(LessonPlanAiGenerator.MAX_UPLOAD_PAGES)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val remaining = (LessonPlanAiGenerator.MAX_UPLOAD_PAGES - attachedImageUris.size).coerceAtLeast(0)
            attachedImageUris.addAll(uris.take(remaining))
            onShowMessage("${uris.take(remaining).size} पाठ्यपुस्तक फोटो जोड़ी गईं।")
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            attachedPdfUri = uri
            attachedPdfName = resolveDisplayFileName(context, uri)
            onShowMessage("PDF चयनित: $attachedPdfName")
        }
    }

    val isGenerating = aiState is LessonPlanAiUiState.Generating

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Scope & Teacher Info Header
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(shape = CircleShape, color = RoyalIndigo, modifier = Modifier.size(40.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MP बोर्ड / NCERT दैनिक पाठ योजना निर्माता",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = if (isPrincipalOrAdmin) {
                            "प्राचार्य / एडमिन मोड — सभी कक्षाओं (Pre-Primary से 12) के सभी विषय उपलब्ध • शिक्षक: $teacherName"
                        } else {
                            "शिक्षक: $teacherName • आवंटित कक्षाएँ: ${allowedClasses.joinToString(", ")}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // 1. Class, Section & Subject Selector
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("1. कक्षा, अनुभाग व विषय चुनें", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(allowedClasses) { cls ->
                        FilterChip(
                            selected = selectedClass == cls,
                            onClick = {
                                selectedClass = cls
                                matchedChapter = null
                            },
                            label = { Text("कक्षा $cls") },
                            modifier = Modifier.testTag("lp_class_chip_$cls")
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("अनुभाग:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(allowedSections) { sec ->
                            FilterChip(
                                selected = selectedSection == sec,
                                onClick = { selectedSection = sec },
                                label = { Text(sec) }
                            )
                        }
                    }
                }

                Text("विषय (Subject):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(allowedSubjects) { subj ->
                        FilterChip(
                            selected = selectedSubject == subj,
                            onClick = {
                                selectedSubject = subj
                                matchedChapter = null
                            },
                            label = { Text(subj) },
                            modifier = Modifier.testTag("lp_subject_chip_${subj.take(10)}")
                        )
                    }
                }
            }
        }

        // 2. Option D: MP Board / NCERT Syllabus Chapter & Topic Suggestions
        if (syllabusChapters.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.MenuBook, contentDescription = null, tint = RoyalIndigo, modifier = Modifier.size(18.dp))
                        Text(
                            text = "पाठ्यक्रम सुझाव (MP बोर्ड / NCERT • कक्षा $selectedClass)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(syllabusChapters) { ch ->
                            val isSelected = matchedChapter?.chapterName == ch.chapterName
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    matchedChapter = ch
                                    chapterName = ch.chapterName
                                    topicName = ch.topics.firstOrNull().orEmpty()
                                },
                                label = { Text(ch.displayTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                    val activeTopics = matchedChapter?.topics.orEmpty()
                    if (activeTopics.isNotEmpty()) {
                        Text(
                            text = "उप-विषय चुनें (Topics):",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(activeTopics) { tp ->
                                FilterChip(
                                    selected = topicName == tp,
                                    onClick = { topicName = tp },
                                    label = { Text(tp) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Option A: Manual Input + Teaching Schedule
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("2. अध्याय, विषय व कालांश विवरण (Manual / Custom)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = chapterName,
                    onValueChange = {
                        chapterName = it
                        if (matchedChapter != null && matchedChapter?.chapterName != it.trim()) {
                            matchedChapter = null
                        }
                    },
                    label = { Text("पाठ / अध्याय का नाम (Chapter Name)") },
                    placeholder = { Text("जैसे: वर्णमाला, जोड़, भिन्न (Fractions), पादपों में पोषण...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("lp_chapter_input")
                )
                OutlinedTextField(
                    value = topicName,
                    onValueChange = { topicName = it },
                    label = { Text("आज का शिक्षण विषय / उप-विषय (Topic / Subtopic)") },
                    placeholder = { Text("जैसे: प्रकाश संश्लेषण की प्रक्रिया, समान भिन्नों का जोड़...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("lp_topic_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = teachingDateIso,
                        onValueChange = { teachingDateIso = it },
                        label = { Text("दिनांक (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = periodNumber,
                        onValueChange = { periodNumber = it.take(10) },
                        label = { Text("कालखंड") },
                        singleLine = true,
                        modifier = Modifier.weight(0.75f)
                    )
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("अवधि (मिनट)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.95f)
                    )
                }

                Text("शिक्षण माध्यम (Medium):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(InstructionMedium.entries) { m ->
                        FilterChip(
                            selected = selectedMedium == m,
                            onClick = { selectedMedium = m },
                            label = { Text(m.labelHi) }
                        )
                    }
                }

                Text("पाठ का प्रकार (Lesson Type):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LessonType.entries) { t ->
                        FilterChip(
                            selected = selectedLessonType == t,
                            onClick = { selectedLessonType = t },
                            label = { Text(t.labelHi) }
                        )
                    }
                }
            }
        }

        // 4. Options B & C: Upload PDF / Textbook Photos OR Click Camera Photo
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "3. पाठ्यपुस्तक फोटो खींचें या PDF / इमेज अपलोड करें (वैकल्पिक)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "अध्याय पृष्ठ, चित्र, अभ्यास या वर्कशीट की फोटो / PDF देने पर AI सीधे उसी सामग्री को पढ़कर (OCR + Vision) पाठ योजना बनाएगा।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                launchCameraCapture()
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        enabled = !isGenerating,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("lp_camera_capture_btn")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = "फोटो खींचें", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("फोटो खींचें", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !isGenerating,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("lp_pick_images_btn")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = "गैलरी फोटो", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("इमेज चुनें", maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                    enabled = !isGenerating,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("lp_pick_pdf_btn")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = "अध्याय PDF अपलोड", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("पाठ्यपुस्तक / अध्याय PDF अपलोड करें (अधिकतम 6 पृष्ठ)")
                }

                if (attachedPdfUri != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, RoyalIndigo.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Description, contentDescription = null, tint = RoyalIndigo, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = attachedPdfName.ifBlank { "चयनित PDF फ़ाइल" },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { attachedPdfUri = null; attachedPdfName = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "PDF हटाएँ", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                if (attachedImageUris.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(attachedImageUris) { idx, uri ->
                            Box(modifier = Modifier.size(84.dp)) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "पाठ्यपुस्तक पृष्ठ ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.7f),
                                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp)
                                ) {
                                    IconButton(
                                        onClick = { attachedImageUris.removeAt(idx) },
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "फोटो हटाएँ", tint = Color.White, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Preferred Output Format Selector (Brief Diary vs Detailed)
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("4. प्रारूप चुनें (दोनों प्रारूप स्वतः तैयार होंगे)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    LessonPlanFormatMode.entries.forEach { mode ->
                        val active = selectedFormat == mode
                        Surface(
                            onClick = { selectedFormat = mode },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) RoyalIndigo.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) RoyalIndigo else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.weight(1f).testTag("lp_format_${mode.name}")
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = mode.labelHi,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) RoyalIndigo else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = mode.subtitleHi,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // AI Status / Error / Unclear Image Feedback Banners
        when (aiState) {
            is LessonPlanAiUiState.Generating -> {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                        Text(
                            text = aiState.statusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            is LessonPlanAiUiState.UnclearSource -> {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                    border = BorderStroke(1.2.dp, SaffronGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = SaffronGold)
                            Text("फोटो स्पष्टता जांचें", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(aiState.feedbackHi, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            is LessonPlanAiUiState.Error -> {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = aiState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            is LessonPlanAiUiState.Ready -> {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = EmeraldPresent.copy(alpha = 0.14f)),
                    border = BorderStroke(1.dp, EmeraldPresent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "पाठ योजना तैयार है: ${aiState.plan.chapterName}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = onOpenPreviewTab) {
                            Text("प्रीव्यू देखें")
                        }
                    }
                }
            }
            LessonPlanAiUiState.Idle -> Unit
        }

        // Primary Generate CTA
        Button(
            onClick = {
                val hasMedia = attachedPdfUri != null || attachedImageUris.isNotEmpty()
                if (!hasMedia && chapterName.isBlank() && topicName.isBlank()) {
                    onShowMessage("कृपया पाठ/अध्याय या विषय लिखें, या पाठ्यपुस्तक की फोटो/PDF अपलोड करें।")
                    return@Button
                }
                val sourceMode = when {
                    attachedPdfUri != null -> LessonSourceMode.UPLOADED_PDF
                    attachedImageUris.isNotEmpty() && capturedFromCamera -> LessonSourceMode.CAMERA_CAPTURE
                    attachedImageUris.isNotEmpty() -> LessonSourceMode.UPLOADED_IMAGES
                    matchedChapter != null -> LessonSourceMode.SYLLABUS_PICK
                    else -> LessonSourceMode.MANUAL
                }
                val sourceSummary = buildString {
                    if (attachedPdfUri != null) append("PDF: ${attachedPdfName.ifBlank { "Textbook PDF" }} ")
                    if (attachedImageUris.isNotEmpty()) append("फोटो: ${attachedImageUris.size} पृष्ठ ")
                    if (matchedChapter != null) append("पाठ्यक्रम: ${matchedChapter!!.textbookName}")
                }.trim()

                val request = LessonPlanGenerationRequest(
                    schoolName = schoolName,
                    academicSession = academicSession,
                    teachingDateIso = teachingDateIso.trim().ifBlank { todayDateIso },
                    className = selectedClass,
                    section = selectedSection,
                    subjectName = selectedSubject,
                    chapterName = chapterName.trim(),
                    topicName = topicName.trim(),
                    periodNumber = periodNumber.trim(),
                    durationMinutes = durationText.toIntOrNull()?.coerceIn(10, 180) ?: 40,
                    medium = selectedMedium,
                    lessonType = selectedLessonType,
                    preferredFormat = selectedFormat,
                    sourceMode = sourceMode,
                    sourceSummary = sourceSummary,
                    matchedSyllabusEntry = matchedChapter,
                    teacherUid = teacherUid,
                    teacherName = teacherName,
                    teacherUniqueId = teacherUniqueId
                )
                onGenerate(request, attachedImageUris.toList(), attachedPdfUri)
            },
            enabled = !isGenerating,
            colors = ButtonDefaults.buttonColors(containerColor = RoyalIndigo),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("lp_generate_cta_btn")
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isGenerating) "AI पाठ योजना बना रहा है..." else "AI से पाठ योजना तैयार करें",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(16.dp))
    }
}

private fun resolveDisplayFileName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx).orEmpty()
            }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "textbook_chapter.pdf"
}
