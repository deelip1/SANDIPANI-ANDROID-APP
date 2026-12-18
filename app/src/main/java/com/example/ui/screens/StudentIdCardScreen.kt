package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.SCHOOL_ADDRESS_HI
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.Student
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FullScreenZoomablePhotoDialog
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoDark
import com.example.ui.theme.SaffronGold
import com.example.util.BarcodeGenerator
import com.example.util.QrAttendanceHelper
import com.example.util.StudentIdCardPdfHelper

/**
 * Official Student ID Card Studio screen:
 * - Generates high-polish Student ID Cards with School Crest Emblem, Student Photo,
 *   Brief Student Details, and a scannable ISO Code-128B Barcode.
 * - Supports live preview, single-student PDF/PNG export & share, and batch class PDF generation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentIdCardScreen(
    students: List<Student>,
    initialStudentId: String? = null,
    schoolNameHi: String = SCHOOL_FULL_NAME_HI,
    schoolNameEn: String = SCHOOL_FULL_NAME_EN,
    schoolAddress: String = SCHOOL_ADDRESS_HI,
    academicSession: String = "2026-27",
    onOpenStaffIdCards: (() -> Unit)? = null,
    onSyncBundledIdCards: (() -> Unit)? = null,
    isSyncingIdCards: Boolean = false,
    lastIdCardSyncResult: com.example.util.StudentIdCardSyncResult? = null,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val initialStudent = remember(students, initialStudentId) {
        if (!initialStudentId.isNullOrBlank()) {
            students.firstOrNull { it.id == initialStudentId } ?: students.firstOrNull()
        } else {
            students.firstOrNull()
        }
    }

    var selectedClass by remember(initialStudent) {
        mutableStateOf(initialStudent?.className?.takeIf { it.isNotBlank() } ?: "ALL")
    }
    var searchQuery by remember { mutableStateOf("") }
    var selectedStudentId by remember(initialStudent) {
        mutableStateOf(initialStudent?.id.orEmpty())
    }

    val availableClasses = remember(students) {
        listOf("ALL") + students.map { it.className }.filter { it.isNotBlank() }.distinct()
            .sortedWith(compareBy({ it.toIntOrNull() ?: 99 }, { it }))
    }

    val filteredStudents = remember(students, selectedClass, searchQuery) {
        students.filter { stu ->
            val clsOk = selectedClass == "ALL" || stu.className.equals(selectedClass, ignoreCase = true)
            val q = searchQuery.trim().lowercase()
            val queryOk = q.isBlank() ||
                stu.name.lowercase().contains(q) ||
                stu.fatherName.lowercase().contains(q) ||
                stu.rollNo.lowercase().contains(q) ||
                stu.scholarNo.lowercase().contains(q) ||
                stu.samagraId.lowercase().contains(q)
            clsOk && queryOk
        }.sortedWith(compareBy({ it.className.toIntOrNull() ?: 99 }, { it.section }, { it.rollNo.toIntOrNull() ?: 999 }, { it.name }))
    }

    val activeStudent = remember(filteredStudents, selectedStudentId, students) {
        filteredStudents.firstOrNull { it.id == selectedStudentId }
            ?: students.firstOrNull { it.id == selectedStudentId }
            ?: filteredStudents.firstOrNull()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "विद्यार्थी पहचान पत्र (Student ID Cards)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "स्कूल लोगो, फोटो, संक्षिप्त विवरण व बारकोड सहित",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("id_card_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                },
                actions = {
                    if (onOpenStaffIdCards != null) {
                        OutlinedButton(
                            onClick = onOpenStaffIdCards,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .testTag("switch_to_staff_id_cards_button")
                        ) {
                            Icon(Icons.Default.Badge, contentDescription = null, tint = Color(0xFFFEF08A), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("स्टाफ ID", color = Color(0xFFFEF08A), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = RoyalIndigoDark,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (students.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Badge,
                            title = "कोई विद्यार्थी उपलब्ध नहीं है",
                            description = "ID कार्ड जनरेट करने के लिए पहले विद्यार्थी डेटाबेस में छात्रों को जोड़ें।"
                        )
                    }
                } else {
                    if (onSyncBundledIdCards != null) {
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "ID कार्ड डेटा व छात्र फोटो अपडेट (170 सत्यापित कार्ड)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (lastIdCardSyncResult != null) {
                                            "सिंक पूर्ण: ${lastIdCardSyncResult.matchedExistingStudents}/${lastIdCardSyncResult.totalCards} मौजूदा छात्र मिले • ${lastIdCardSyncResult.photosAttachedCount} फोटो व ${lastIdCardSyncResult.mobilesUpdatedCount} मोबाइल नंबर अपडेट।"
                                        } else {
                                            "मौजूदा छात्रों के रिकॉर्ड में सत्यापित पासपोर्ट फोटो, पूरा 10-अंकीय मोबाइल नंबर, जन्मतिथि व ग्राम/पता एक क्लिक में अपडेट करें।"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Button(
                                        onClick = onSyncBundledIdCards,
                                        enabled = !isSyncingIdCards,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("id_card_screen_sync_photos_button")
                                    ) {
                                        if (isSyncingIdCards) {
                                            Text("फोटो व डेटा अपडेट हो रहा है...")
                                        } else {
                                            Text("ID कार्ड डेटा व फोटो सिंक करें")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Live Student ID Card Visual Preview
                    if (activeStudent != null) {
                        item {
                            OfficialStudentIdCardPreview(
                                student = activeStudent,
                                schoolNameHi = schoolNameHi,
                                schoolNameEn = schoolNameEn,
                                schoolAddress = schoolAddress,
                                academicSession = academicSession,
                                modifier = Modifier.testTag("student_id_card_preview")
                            )
                        }

                        // Export / Print / Share Action Buttons
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "ID कार्ड डाउनलोड व साझा करें (Export & Print)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                StudentIdCardPdfHelper.generateSingleIdCardPdf(
                                                    context = context,
                                                    student = activeStudent,
                                                    schoolNameHi = schoolNameHi,
                                                    schoolNameEn = schoolNameEn,
                                                    academicSession = academicSession,
                                                    schoolAddress = schoolAddress
                                                ).onSuccess { art ->
                                                    StudentIdCardPdfHelper.openArtifactPreview(context, art)
                                                        .onFailure {
                                                            StudentIdCardPdfHelper.shareArtifact(context, art)
                                                        }
                                                    onShowMessage("ID कार्ड PDF तैयार है: ${art.displayName}")
                                                }.onFailure { err ->
                                                    onShowMessage("PDF त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = RoyalIndigo),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("export_single_id_pdf_button")
                                        ) {
                                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("PDF खोलें", maxLines = 1)
                                        }

                                        Button(
                                            onClick = {
                                                StudentIdCardPdfHelper.generateSingleIdCardPng(
                                                    context = context,
                                                    student = activeStudent,
                                                    schoolNameHi = schoolNameHi,
                                                    schoolNameEn = schoolNameEn,
                                                    academicSession = academicSession,
                                                    schoolAddress = schoolAddress
                                                ).onSuccess { art ->
                                                    StudentIdCardPdfHelper.shareArtifact(context, art)
                                                    onShowMessage("HD ID कार्ड इमेज तैयार है: ${art.displayName}")
                                                }.onFailure { err ->
                                                    onShowMessage("इमेज त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("share_single_id_png_button")
                                        ) {
                                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("HD PNG शेयर", maxLines = 1)
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                StudentIdCardPdfHelper.generateSingleIdCardPdf(
                                                    context = context,
                                                    student = activeStudent,
                                                    schoolNameHi = schoolNameHi,
                                                    schoolNameEn = schoolNameEn,
                                                    academicSession = academicSession,
                                                    schoolAddress = schoolAddress
                                                ).onSuccess { art ->
                                                    StudentIdCardPdfHelper.shareArtifact(context, art)
                                                }.onFailure { err ->
                                                    onShowMessage("शेयर त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("share_single_id_pdf_button")
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("PDF शेयर", maxLines = 1)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                val targetBatch = filteredStudents.ifEmpty { listOf(activeStudent) }
                                                val label = if (selectedClass == "ALL") "All_Students" else "Class_$selectedClass"
                                                StudentIdCardPdfHelper.generateBatchIdCardsPdf(
                                                    context = context,
                                                    students = targetBatch,
                                                    batchLabel = label,
                                                    schoolNameHi = schoolNameHi,
                                                    schoolNameEn = schoolNameEn,
                                                    academicSession = academicSession,
                                                    schoolAddress = schoolAddress
                                                ).onSuccess { art ->
                                                    StudentIdCardPdfHelper.shareArtifact(context, art)
                                                    onShowMessage("${targetBatch.size} विद्यार्थियों का बैच ID कार्ड PDF तैयार है।")
                                                }.onFailure { err ->
                                                    onShowMessage("बैच PDF त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1.25f)
                                                .heightIn(min = 48.dp)
                                                .testTag("export_batch_class_id_pdf_button")
                                        ) {
                                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("बैच PDF (${filteredStudents.size})", maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Class Filter & Student Search Picker
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "विद्यार्थी चुनें (Select Student)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("नाम, पिता का नाम, रोल या स्कॉलर नं. खोजें...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (searchQuery.isNotBlank()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Default.Close, contentDescription = "साफ़ करें")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("id_card_student_search_input")
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(availableClasses) { cls ->
                                    FilterChip(
                                        selected = selectedClass == cls,
                                        onClick = { selectedClass = cls },
                                        label = { Text(if (cls == "ALL") "सभी कक्षाएं" else "कक्षा $cls") },
                                        modifier = Modifier.testTag("id_card_class_chip_$cls")
                                    )
                                }
                            }
                        }
                    }

                    items(filteredStudents, key = { it.id }) { stu ->
                        val isPicked = activeStudent?.id == stu.id
                        Card(
                            onClick = { selectedStudentId = stu.id },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isPicked) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("id_card_student_item_${stu.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StudentAvatar(
                                    name = stu.name,
                                    photoBase64 = stu.photoBase64,
                                    size = 44.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stu.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "कक्षा ${stu.className}-${stu.section} • रोल ${stu.rollNo.ifBlank { "—" }} • पिता: ${stu.fatherName.ifBlank { "—" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isPicked) RoyalIndigo else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = if (isPicked) "चयनित" else "देखें",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isPicked) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold,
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
}

@Composable
fun OfficialStudentIdCardPreview(
    student: Student,
    schoolNameHi: String,
    schoolNameEn: String,
    schoolAddress: String = SCHOOL_ADDRESS_HI,
    academicSession: String,
    modifier: Modifier = Modifier
) {
    var showFullScreenPhoto by remember(student.id) { mutableStateOf(false) }
    val barcodeValue = remember(student) { BarcodeGenerator.buildStudentBarcodeValue(student) }
    val barcodeModules = remember(barcodeValue) { BarcodeGenerator.encodeCode128B(barcodeValue) }
    val qrPayload = remember(student) { QrAttendanceHelper.buildStudentQrPayload(student) }
    val qrMatrix = remember(qrPayload) { QrAttendanceHelper.encodeQrMatrix(qrPayload, minSize = 29) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(2.dp, RoyalIndigo, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFCFBF7)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Royal Indigo Header Banner with School Crest Emblem + Official School Address
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(RoyalIndigoDark, RoyalIndigo)))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        modifier = Modifier
                            .size(58.dp)
                            .border(2.dp, SaffronGold, CircleShape)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_school_id_emblem),
                            contentDescription = "विद्यालय राजचिह्न (School Emblem)",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp)
                                .clip(CircleShape)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "पता: ${schoolAddress.ifBlank { SCHOOL_ADDRESS_HI }}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFEF08A),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Surface(
                            color = SaffronGold,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "STUDENT IDENTITY CARD • $academicSession",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Gold accent divider stripe
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(SaffronGold)
            )

            // Student Photo + Brief Details
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .border(2.dp, RoyalIndigo, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showFullScreenPhoto = true }
                            .padding(3.dp)
                            .testTag("student_id_card_photo_zoom_btn")
                    ) {
                        StudentAvatar(
                            name = student.name,
                            photoBase64 = student.photoBase64,
                            size = 86.dp
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = RoyalIndigo.copy(alpha = 0.1f)
                    ) {
                        Text(
                            text = "कक्षा ${student.className}-${student.section}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = RoyalIndigoDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = student.name.ifBlank { "विद्यार्थी नाम" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = RoyalIndigoDark,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    IdCardDetailLine("पिता (Father)", student.fatherName.ifBlank { "—" })
                    IdCardDetailLine(
                        "रोल / स्कॉलर",
                        listOfNotNull(
                            student.rollNo.takeIf { it.isNotBlank() }?.let { "Roll $it" },
                            student.scholarNo.takeIf { it.isNotBlank() }?.let { "SR $it" }
                        ).joinToString(" • ").ifBlank { "—" }
                    )
                    val dobBlood = listOfNotNull(
                        student.dateOfBirth.takeIf { it.isNotBlank() },
                        student.bloodGroup.takeIf { it.isNotBlank() }?.let { "Blood: $it" }
                    ).joinToString(" • ").ifBlank { "—" }
                    IdCardDetailLine("जन्म / ब्लड", dobBlood)
                    IdCardDetailLine("मोबाइल", student.mobileNumber.ifBlank { student.alternateMobile }.ifBlank { "—" })
                    if (student.busRouteNo.isNotBlank() || student.villageName.isNotBlank()) {
                        IdCardDetailLine(
                            "बस / ग्राम",
                            listOfNotNull(
                                student.busRouteNo.takeIf { it.isNotBlank() }?.let { "Bus $it" },
                                student.villageName.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                        )
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = Color(0xFFCBD5E1)
            )

            // Scannable QR Code + Code-128B Barcode + Principal Signature Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Attendance QR Code (scannable by the in-app CameraX QR Attendance Scanner)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .size(64.dp)
                            .border(1.dp, RoyalIndigo.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(3.dp)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("student_id_card_qr_canvas")
                        ) {
                            val rows = qrMatrix.size.coerceAtLeast(1)
                            val cols = if (rows > 0) qrMatrix[0].size.coerceAtLeast(1) else 1
                            val cellW = size.width / cols.toFloat()
                            val cellH = size.height / rows.toFloat()
                            for (y in 0 until rows) {
                                val row = qrMatrix[y]
                                for (x in 0 until cols) {
                                    if (row[x]) {
                                        drawRect(
                                            color = Color.Black,
                                            topLeft = Offset(x * cellW, y * cellH),
                                            size = Size(cellW + 0.4f, cellH + 0.4f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = "QR SCAN",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = RoyalIndigoDark
                    )
                }

                Column(
                    modifier = Modifier.weight(1.3f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(6.dp))
                            .padding(horizontal = 5.dp, vertical = 4.dp)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("student_id_card_barcode_canvas")
                        ) {
                            val totalModules = barcodeModules.size.coerceAtLeast(1)
                            val modW = size.width / totalModules.toFloat()
                            var idx = 0
                            while (idx < barcodeModules.size) {
                                if (barcodeModules[idx]) {
                                    val start = idx
                                    while (idx < barcodeModules.size && barcodeModules[idx]) idx++
                                    drawRect(
                                        color = Color.Black,
                                        topLeft = Offset(start * modW, 0f),
                                        size = Size((idx - start) * modW, size.height)
                                    )
                                } else {
                                    idx++
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = barcodeValue,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color(0xFF0F172A),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("student_id_card_barcode_label")
                    )
                }

                Column(
                    modifier = Modifier.weight(0.85f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HorizontalDivider(color = RoyalIndigo, thickness = 1.2.dp)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "प्राचार्य / Principal",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = RoyalIndigoDark,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                    Text(
                        text = "शाजापुर (म.प्र.)",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = Color(0xFF64748B),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (showFullScreenPhoto) {
        FullScreenZoomablePhotoDialog(
            personName = student.name,
            subtitle = buildString {
                append("कक्षा ${student.className}-${student.section}")
                if (student.rollNo.isNotBlank()) append(" • रोल नं. ${student.rollNo}")
            },
            photoBase64 = student.photoBase64.ifBlank { student.photoThumbnailBase64 },
            onDismiss = { showFullScreenPhoto = false }
        )
    }
}

@Composable
private fun IdCardDetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF475569),
            modifier = Modifier.widthIn(min = 66.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF0F172A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
