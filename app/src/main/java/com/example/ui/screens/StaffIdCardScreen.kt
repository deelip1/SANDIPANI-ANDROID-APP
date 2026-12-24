package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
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
import androidx.compose.ui.graphics.asImageBitmap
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
import com.example.data.model.StaffCategory
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRecord
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FullScreenZoomablePhotoDialog
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoDark
import com.example.ui.theme.SaffronGold
import com.example.util.BarcodeGenerator
import com.example.util.QrAttendanceHelper
import com.example.util.StaffIdCardPdfHelper
import java.io.ByteArrayOutputStream

/**
 * Full-Space Executive Teacher & Staff ID Card Studio.
 * Covers 100% of the ID card area with big bold fonts, framed staff photo (with zero-permission
 * Android Photo Picker), official school logo, full school address, QR + Code-128B barcode,
 * and Single PDF / HD PNG / Print / A4 2x2 Batch Print exports.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffIdCardScreen(
    staffRecords: List<StaffRecord>,
    staffProfiles: List<StaffProfile> = emptyList(),
    initialStaffId: String? = null,
    canEditStaffPhoto: Boolean = false,
    schoolNameHi: String = SCHOOL_FULL_NAME_HI,
    schoolNameEn: String = SCHOOL_FULL_NAME_EN,
    schoolAddress: String = SCHOOL_ADDRESS_HI,
    academicSession: String = "2026-27",
    onSaveStaffPhoto: ((StaffRecord, String) -> Unit)? = null,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var editableSchoolAddress by remember(schoolAddress) {
        mutableStateOf(schoolAddress.ifBlank { SCHOOL_ADDRESS_HI })
    }
    var selectedCategory by remember { mutableStateOf<StaffCategory?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var localPhotoOverrides by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val initialMember = remember(staffRecords, initialStaffId) {
        if (!initialStaffId.isNullOrBlank()) {
            staffRecords.firstOrNull { it.id == initialStaffId } ?: staffRecords.firstOrNull()
        } else {
            staffRecords.firstOrNull()
        }
    }
    var selectedStaffId by remember(initialMember) {
        mutableStateOf(initialMember?.id.orEmpty())
    }

    val photoLookupByStaffId = remember(staffRecords, staffProfiles, localPhotoOverrides) {
        val profileByEmail = staffProfiles
            .filter { it.photoBase64.isNotBlank() && it.email.isNotBlank() }
            .associate { it.email.trim().lowercase() to it.photoBase64 }
        val profileByName = staffProfiles
            .filter { it.photoBase64.isNotBlank() && it.displayName.isNotBlank() }
            .associate { it.displayName.trim().lowercase() to it.photoBase64 }
        staffRecords.associate { rec ->
            val resolved = localPhotoOverrides[rec.id]
                ?: rec.displayPhotoBase64.takeIf { it.isNotBlank() }
                ?: profileByEmail[rec.email.trim().lowercase()]
                ?: profileByName[rec.fullName.trim().lowercase()]
                ?: ""
            rec.id to resolved
        }
    }

    val filteredStaff = remember(staffRecords, selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        staffRecords.filter { rec ->
            val catOk = selectedCategory == null || rec.staffCategoryEnum == selectedCategory
            val qOk = q.isBlank() ||
                rec.fullName.lowercase().contains(q) ||
                rec.employeeCode.lowercase().contains(q) ||
                rec.designation.lowercase().contains(q) ||
                rec.mobileNumber.contains(q) ||
                rec.assignedSubjects.any { it.lowercase().contains(q) }
            catOk && qOk
        }.sortedWith(compareBy({ it.staffCategory }, { it.fullName.lowercase() }))
    }

    val activeStaff = remember(filteredStaff, selectedStaffId, staffRecords) {
        filteredStaff.firstOrNull { it.id == selectedStaffId }
            ?: staffRecords.firstOrNull { it.id == selectedStaffId }
            ?: filteredStaff.firstOrNull()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = activeStaff ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val encoded = encodeImageUriToBase64(context, uri)
            if (encoded != null) {
                localPhotoOverrides = localPhotoOverrides + (target.id to encoded)
                onSaveStaffPhoto?.invoke(target, encoded)
                onShowMessage("${target.fullName} की ID कार्ड फोटो अपडेट हो गई।")
            } else {
                onShowMessage("फोटो पढ़ने में त्रुटि हुई। कृपया अन्य इमेज चुनें।")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "शिक्षक व स्टाफ ID कार्ड (Teacher & Staff ID)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "फुल-स्पेस बड़े फ़ॉन्ट • फोटो • स्कूल लोगो व पूर्ण पता",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("staff_id_card_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0F172A),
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
                if (staffRecords.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Badge,
                            title = "कोई शिक्षक या स्टाफ रिकॉर्ड नहीं मिला",
                            description = "शिक्षक/स्टाफ ID कार्ड बनाने के लिए पहले स्टाफ डायरेक्टरी में विवरण जोड़ें।"
                        )
                    }
                } else {
                    if (activeStaff != null) {
                        val activePhoto = photoLookupByStaffId[activeStaff.id].orEmpty()

                        // 1. Live Full-Space Executive Teacher & Staff ID Card Preview
                        item {
                            OfficialStaffIdCardPreview(
                                staff = activeStaff,
                                photoBase64 = activePhoto,
                                schoolNameHi = schoolNameHi,
                                schoolNameEn = schoolNameEn,
                                schoolAddress = editableSchoolAddress,
                                academicSession = academicSession,
                                modifier = Modifier.testTag("staff_id_card_preview")
                            )
                        }

                        // 2. Photo Picker + School Address Customizer + Export/Print Controls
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
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "ID कार्ड नियंत्रण, फोटो व एक्सपोर्ट",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (canEditStaffPhoto || onSaveStaffPhoto != null) {
                                            OutlinedButton(
                                                onClick = {
                                                    photoPickerLauncher.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("staff_id_pick_photo_button")
                                            ) {
                                                Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(if (activePhoto.isBlank()) "फोटो लगाएँ" else "फोटो बदलें")
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = editableSchoolAddress,
                                        onValueChange = { editableSchoolAddress = it.take(120) },
                                        label = { Text("विद्यालय का पता (School Address on ID Card)") },
                                        leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("staff_id_school_address_input")
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                StaffIdCardPdfHelper.generateSingleStaffIdPdf(
                                                    context = context,
                                                    staff = activeStaff,
                                                    resolvedPhotoBase64 = activePhoto,
                                                    schoolNameHi = schoolNameHi,
                                                    schoolNameEn = schoolNameEn,
                                                    schoolAddress = editableSchoolAddress,
                                                    academicSession = academicSession
                                                ).onSuccess { art ->
                                                    StaffIdCardPdfHelper.openArtifactPreview(context, art)
                                                        .onFailure { StaffIdCardPdfHelper.shareArtifact(context, art) }
                                                    onShowMessage("स्टाफ ID कार्ड PDF तैयार है: ${art.displayName}")
                                                }.onFailure { err ->
                                                    onShowMessage("PDF त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = RoyalIndigo),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("export_single_staff_id_pdf_button")
                                        ) {
                                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("PDF खोलें", maxLines = 1)
                                        }

                                        Button(
                                            onClick = {
                                                StaffIdCardPdfHelper.generateSingleStaffIdPng(
                                                    context = context,
                                                    staff = activeStaff,
                                                    resolvedPhotoBase64 = activePhoto,
                                                    schoolNameHi = schoolNameHi,
                                                    schoolNameEn = schoolNameEn,
                                                    schoolAddress = editableSchoolAddress,
                                                    academicSession = academicSession
                                                ).onSuccess { art ->
                                                    StaffIdCardPdfHelper.shareArtifact(context, art)
                                                    onShowMessage("HD स्टाफ ID इमेज तैयार: ${art.displayName}")
                                                }.onFailure { err ->
                                                    onShowMessage("इमेज त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("share_single_staff_id_png_button")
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
                                                StaffIdCardPdfHelper.generateSingleStaffIdPdf(
                                                    context = context,
                                                    staff = activeStaff,
                                                    resolvedPhotoBase64 = activePhoto,
                                                    schoolNameHi = schoolNameHi,
                                                    schoolNameEn = schoolNameEn,
                                                    schoolAddress = editableSchoolAddress,
                                                    academicSession = academicSession
                                                ).onSuccess { art ->
                                                    StaffIdCardPdfHelper.shareArtifact(context, art)
                                                    onShowMessage("स्टाफ ID कार्ड PDF शेयर तैयार।")
                                                }.onFailure { err ->
                                                    onShowMessage("शेयर त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("share_single_staff_id_pdf_button")
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("PDF शेयर", maxLines = 1)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                val batchList = filteredStaff.ifEmpty { staffRecords }
                                                val label = selectedCategory?.englishLabel ?: "All_Staff"
                                                StaffIdCardPdfHelper.generateBatchStaffIdsPdf(
                                                    context = context,
                                                    staffList = batchList,
                                                    photoByStaffId = photoLookupByStaffId,
                                                    batchLabel = label,
                                                    schoolNameHi = schoolNameHi,
                                                    schoolNameEn = schoolNameEn,
                                                    schoolAddress = editableSchoolAddress,
                                                    academicSession = academicSession
                                                ).onSuccess { art ->
                                                    StaffIdCardPdfHelper.openArtifactPreview(context, art)
                                                        .onFailure { StaffIdCardPdfHelper.shareArtifact(context, art) }
                                                    onShowMessage("${batchList.size} स्टाफ के A4 2×2 बैच ID कार्ड PDF तैयार।")
                                                }.onFailure { err ->
                                                    onShowMessage("बैच PDF त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("export_batch_staff_id_pdf_button")
                                        ) {
                                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("A4 बैच (${filteredStaff.size})", maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Search & Category Filter for Selecting Staff Member
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                label = { Text("शिक्षक / स्टाफ खोजें (नाम, Emp ID, पदनाम)") },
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
                                    .testTag("staff_id_search_input")
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedCategory == null,
                                        onClick = { selectedCategory = null },
                                        label = { Text("सभी (${staffRecords.size})") }
                                    )
                                }
                                items(StaffCategory.entries) { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                        label = { Text(cat.hindiLabel) }
                                    )
                                }
                            }
                        }
                    }

                    items(filteredStaff, key = { it.id }) { member ->
                        val isSelected = activeStaff?.id == member.id
                        Card(
                            onClick = { selectedStaffId = member.id },
                            shape = RoundedCornerShape(14.dp),
                            border = if (isSelected) BorderStroke(2.dp, RoyalIndigo) else null,
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) RoyalIndigo.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("staff_id_selector_${member.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StaffPhotoThumb(
                                    name = member.fullName,
                                    photoBase64 = photoLookupByStaffId[member.id].orEmpty(),
                                    size = 50.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = member.fullName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${member.designation.ifBlank { member.staffRoleEnum.hindiLabel }} • ${member.employeeCode}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = RoyalIndigo
                                    ) {
                                        Text(
                                            text = "चयनित ✓",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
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
}

/**
 * Full-Space Attractive Teacher & Staff ID Card Compose Preview matching the exported PDF/PNG.
 * Covers the entire card area with BIG bold fonts, large photo, official school logo, and school address.
 */
@Composable
fun OfficialStaffIdCardPreview(
    staff: StaffRecord,
    photoBase64: String,
    schoolNameHi: String,
    schoolNameEn: String,
    schoolAddress: String,
    academicSession: String,
    modifier: Modifier = Modifier
) {
    val cleanHi = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI }
    val cleanEn = schoolNameEn.ifBlank { SCHOOL_FULL_NAME_EN }
    val cleanAddr = schoolAddress.ifBlank { SCHOOL_ADDRESS_HI }
    var showFullScreenPhoto by remember(staff.id) { mutableStateOf(false) }

    val qrMatrix = remember(staff.id, staff.employeeCode, staff.fullName, cleanEn) {
        QrAttendanceHelper.encodeQrMatrix(StaffIdCardPdfHelper.buildStaffQrPayload(staff, cleanEn))
    }
    val barcodeValue = remember(staff.employeeCode, staff.id) {
        staff.employeeCode.ifBlank { staff.id.take(12) }.ifBlank { "SVBP-STF" }
    }
    val barcodeBars = remember(barcodeValue) { BarcodeGenerator.encodeCode128B(barcodeValue) }

    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(3.dp, RoyalIndigoDark),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFCFBF7)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. BOLD FULL-WIDTH HEADER WITH SCHOOL LOGO + BIG NAME + SCHOOL ADDRESS
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF0F172A), RoyalIndigoDark, Color(0xFF1D4ED8))
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        border = BorderStroke(2.5.dp, Color(0xFFF59E0B)),
                        modifier = Modifier.size(66.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_school_id_emblem),
                            contentDescription = "आधिकारिक विद्यालय लोगो",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = cleanHi,
                            style = MaterialTheme.typography.titleMedium,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            lineHeight = 22.sp
                        )
                        Text(
                            text = cleanEn,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFDBEAFE),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFFFEF08A),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = cleanAddr,
                                style = MaterialTheme.typography.labelMedium,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFEF08A)
                            )
                        }
                    }
                }
            }

            // Gold accent stripe
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFFF59E0B), Color(0xFFFDE047), Color(0xFFEA580C))
                        )
                    )
            )

            // Role Ribbon Pill
            Surface(
                color = Color(0xFFEA580C),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "OFFICIAL TEACHER / STAFF IDENTITY CARD • $academicSession",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 10.dp)
                )
            }

            // 2. LARGE FRAMED PHOTO + BIG BOLD NAME & DESIGNATION
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 126.dp, height = 148.dp)
                        .border(3.dp, Color(0xFFF59E0B), RoundedCornerShape(14.dp))
                        .padding(3.dp)
                        .border(2.dp, RoyalIndigoDark, RoundedCornerShape(11.dp))
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color.White)
                        .clickable { showFullScreenPhoto = true }
                        .testTag("staff_id_card_photo_zoom_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    StaffPhotoThumb(
                        name = staff.fullName,
                        photoBase64 = photoBase64,
                        size = 142.dp,
                        isRoundedRect = true
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = staff.fullName.ifBlank { "Staff Member" },
                        fontSize = 23.sp,
                        lineHeight = 27.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RoyalIndigoDark
                    )
                    Surface(
                        color = RoyalIndigo,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = staff.designation.ifBlank { staff.staffRoleEnum.hindiLabel },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Text(
                        text = "EMP ID: ${staff.employeeCode.ifBlank { "SVBP-STF" }}",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "मोबाइल: ${staff.mobileNumber.ifBlank { "—" }}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E293B)
                    )
                    val bloodDob = listOfNotNull(
                        staff.bloodGroup.takeIf { it.isNotBlank() }?.let { "Blood: $it" },
                        staff.dateOfBirth.takeIf { it.isNotBlank() }?.let { "DOB: $it" }
                    ).joinToString(" • ")
                    if (bloodDob.isNotBlank()) {
                        Text(
                            text = bloodDob,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF475569)
                        )
                    }
                    if (staff.isClassTeacher && staff.assignedClass.isNotBlank()) {
                        Surface(
                            color = EmeraldPresent,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "कक्षा शिक्षक: ${staff.assignedClassDisplay}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // 3. FULL-WIDTH BOLD INFO GRID
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFF1F5F9),
                border = BorderStroke(1.2.dp, Color(0xFFCBD5E1)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val subjectOrDept = staff.assignedSubjects.takeIf { it.isNotEmpty() }?.joinToString(", ")
                        ?: staff.department.ifBlank { staff.staffCategoryEnum.hindiLabel }
                    StaffIdBigInfoRow("विभाग / विषय", subjectOrDept)
                    StaffIdBigInfoRow("भूमिका (Role)", staff.staffRoleEnum.hindiLabel)
                    StaffIdBigInfoRow("ईमेल / पोर्टल", staff.email.ifBlank { staff.teacherPortalCode.ifBlank { "—" } })
                    StaffIdBigInfoRow("निवास पता", staff.address.ifBlank { "शाजापुर, मध्य प्रदेश" })
                    StaffIdBigInfoRow("विद्यालय पता", cleanAddr)
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp), color = Color(0xFFCBD5E1))

            // 4. QR + BARCODE + PRINCIPAL SIGNATURE STRIP
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.5.dp, RoyalIndigoDark),
                    modifier = Modifier.size(68.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                        val rows = qrMatrix.size.coerceAtLeast(1)
                        val cols = qrMatrix[0].size.coerceAtLeast(1)
                        val cw = size.width / cols.toFloat()
                        val ch = size.height / rows.toFloat()
                        for (y in 0 until rows) {
                            for (x in 0 until cols) {
                                if (qrMatrix[y][x]) {
                                    drawRect(
                                        color = Color.Black,
                                        topLeft = Offset(x * cw, y * ch),
                                        size = Size(cw + 0.4f, ch + 0.4f)
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                    ) {
                        val modW = size.width / barcodeBars.size.coerceAtLeast(1).toFloat()
                        for (i in barcodeBars.indices) {
                            if (barcodeBars[i]) {
                                drawRect(
                                    color = Color.Black,
                                    topLeft = Offset(i * modW, 0f),
                                    size = Size(modW + 0.3f, size.height)
                                )
                            }
                        }
                    }
                    Text(
                        text = barcodeValue,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Spacer(Modifier.height(24.dp))
                    Box(
                        modifier = Modifier
                            .width(88.dp)
                            .height(1.5.dp)
                            .background(RoyalIndigoDark)
                    )
                    Text(
                        text = "प्राचार्य / Principal",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = RoyalIndigoDark
                    )
                }
            }

            // 5. FULL-WIDTH BOTTOM SCHOOL ADDRESS BANNER
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F172A))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$cleanHi • $cleanAddr",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFEF08A),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (showFullScreenPhoto) {
        FullScreenZoomablePhotoDialog(
            personName = staff.fullName,
            subtitle = staff.designation.ifBlank { staff.staffRoleEnum.hindiLabel },
            photoBase64 = photoBase64,
            onDismiss = { showFullScreenPhoto = false }
        )
    }
}

@Composable
private fun StaffIdBigInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "$label:",
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = RoyalIndigoDark,
            modifier = Modifier.width(106.dp)
        )
        Text(
            text = value,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StaffPhotoThumb(
    name: String,
    photoBase64: String,
    size: androidx.compose.ui.unit.Dp,
    isRoundedRect: Boolean = false
) {
    val bmp = remember(photoBase64) {
        if (photoBase64.isBlank()) null
        else runCatching {
            val clean = photoBase64.substringAfter("base64,", photoBase64).trim()
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
    val shape = if (isRoundedRect) RoundedCornerShape(10.dp) else CircleShape
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "$name फोटो",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(shape)
        )
    } else {
        val initials = name.trim().split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "ST" }
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(RoyalIndigo.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                fontSize = if (isRoundedRect) 36.sp else 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = RoyalIndigoDark
            )
        }
    }
}

private fun encodeImageUriToBase64(context: Context, uri: Uri): String? = runCatching {
    val input = context.contentResolver.openInputStream(uri) ?: return null
    val original = input.use { BitmapFactory.decodeStream(it) } ?: return null
    val maxDim = 480
    val scale = minOf(maxDim.toFloat() / original.width.coerceAtLeast(1), maxDim.toFloat() / original.height.coerceAtLeast(1), 1f)
    val resized = if (scale < 1f) {
        Bitmap.createScaledBitmap(original, (original.width * scale).toInt().coerceAtLeast(1), (original.height * scale).toInt().coerceAtLeast(1), true)
    } else original
    val out = ByteArrayOutputStream()
    resized.compress(Bitmap.CompressFormat.JPEG, 82, out)
    if (resized !== original) resized.recycle()
    original.recycle()
    Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}.getOrNull()
