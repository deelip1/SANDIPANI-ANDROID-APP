package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.util.AppPresentationPptxGenerator
import com.example.util.AppPresentationScreenshotRenderer
import com.example.util.AppPresentationSlideContent
import com.example.util.PresentationDeckContext
import com.example.util.PresentationExportAction
import com.example.util.PresentationLanguage
import com.example.util.PresentationSlide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private enum class PresentationStudioViewMode {
    SLIDE_VIEW,
    PDF_VIEW
}

/**
 * Admin-Only interactive PowerPoint (.pptx) & In-App PDF Presentation Studio.
 * Supports Hindi, English, and Bilingual (Hindi + English) decks with attached module UI
 * screenshots, 8-step application workflow, stakeholder benefits, and Deelip Jaiswal credits.
 */
@Composable
fun AppPresentationDialog(
    deckContext: PresentationDeckContext,
    onDismiss: () -> Unit,
    onExportAction: (PresentationExportAction, PresentationLanguage) -> Unit
) {
    val context = LocalContext.current
    var selectedLanguage by remember { mutableStateOf(deckContext.language) }
    var viewMode by remember { mutableStateOf(PresentationStudioViewMode.SLIDE_VIEW) }
    var currentIndex by remember { mutableIntStateOf(0) }

    val activeContext = remember(deckContext, selectedLanguage) {
        deckContext.copy(language = selectedLanguage)
    }
    val slides = remember(activeContext) { AppPresentationPptxGenerator.buildSlides(activeContext) }
    val safeIndex = currentIndex.coerceIn(0, (slides.size - 1).coerceAtLeast(0))
    val activeSlide = slides.getOrNull(safeIndex)

    // In-App PDF Renderer state (lazy-built when Admin taps PDF View tab or switches language)
    var renderedPdfPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isRenderingPdf by remember { mutableStateOf(false) }
    var pdfRenderError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            renderedPdfPages.forEach { bmp -> if (!bmp.isRecycled) bmp.recycle() }
        }
    }

    LaunchedEffect(viewMode, activeContext) {
        if (viewMode != PresentationStudioViewMode.PDF_VIEW) return@LaunchedEffect
        isRenderingPdf = true
        pdfRenderError = null
        val oldBitmaps = renderedPdfPages
        renderedPdfPages = emptyList()
        oldBitmaps.forEach { bmp -> if (!bmp.isRecycled) bmp.recycle() }

        val result = withContext(Dispatchers.IO) {
            runCatching {
                val artifact = AppPresentationPptxGenerator.generateSlideDeckPdf(context, activeContext)
                    .getOrThrow()
                renderPdfFileToBitmaps(artifact.file)
            }
        }
        result.onSuccess { pages ->
            renderedPdfPages = pages
        }.onFailure { err ->
            pdfRenderError = err.localizedMessage ?: "PDF प्रीव्यू लोड करने में त्रुटि हुई।"
        }
        isRenderingPdf = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .heightIn(max = 820.dp)
                .testTag("app_presentation_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Rich Graphical Gradient Header with Official School Emblem
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF0F172A), Color(0xFF1E3A8A), Color(0xFF2563EB))
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        border = BorderStroke(2.dp, Color(0xFFF59E0B)),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_school_logo),
                            contentDescription = "सांदीपनि विद्यालय लोगो",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ग्राफ़िकल ऐप प्रस्तुति स्टूडियो (Super Admin Only PPT & PDF)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = Color(0xFFFEF08A),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "22 मॉड्यूल • ${slides.size} स्लाइड्स • केवल Super Admin • हिंदी व English",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFEF08A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_app_presentation_dialog")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "बंद करें", tint = Color.White)
                    }
                }

                // Live Graphical School KPI Strip
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF1F5F9))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        PresentationMetricPill(
                            icon = Icons.Default.AutoAwesome,
                            value = "22 मॉड्यूल",
                            label = "${slides.size} स्लाइड्स",
                            accent = Color(0xFF1E3A8A)
                        )
                    }
                    item {
                        PresentationMetricPill(
                            icon = Icons.Default.School,
                            value = if (deckContext.totalStudents > 0) "${deckContext.totalStudents}" else "सभी",
                            label = "विद्यार्थी",
                            accent = Color(0xFF15803D)
                        )
                    }
                    item {
                        PresentationMetricPill(
                            icon = Icons.Default.Groups,
                            value = if (deckContext.totalTeachers > 0) "${deckContext.totalTeachers}" else "स्टाफ",
                            label = "शिक्षक/स्टाफ",
                            accent = Color(0xFF7C3AED)
                        )
                    }
                    item {
                        PresentationMetricPill(
                            icon = Icons.Default.Badge,
                            value = "${deckContext.totalClasses} कक्षाएँ",
                            label = "सत्र ${deckContext.academicSession}",
                            accent = Color(0xFFB45309)
                        )
                    }
                    item {
                        PresentationMetricPill(
                            icon = Icons.Default.DirectionsBus,
                            value = if (deckContext.totalBusRoutes > 0) "${deckContext.totalBusRoutes} रूट" else "GPS लाइव",
                            label = "बस परिवहन",
                            accent = Color(0xFF0E7490)
                        )
                    }
                }

                // Controls strip: Language selector + Slide/PDF View Mode toggle
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        itemsIndexed(PresentationLanguage.entries) { _, lang ->
                            FilterChip(
                                selected = selectedLanguage == lang,
                                onClick = { selectedLanguage = lang },
                                label = {
                                    Text(
                                        text = lang.hindiLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selectedLanguage == lang) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("ppt_lang_${lang.name}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = viewMode == PresentationStudioViewMode.SLIDE_VIEW,
                            onClick = { viewMode = PresentationStudioViewMode.SLIDE_VIEW },
                            leadingIcon = {
                                Icon(Icons.Default.Slideshow, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("PPT स्लाइड व्यू (Slides)") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ppt_mode_slide_view")
                        )
                        FilterChip(
                            selected = viewMode == PresentationStudioViewMode.PDF_VIEW,
                            onClick = { viewMode = PresentationStudioViewMode.PDF_VIEW },
                            leadingIcon = {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("PDF व्यू (In-App PDF)") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ppt_mode_pdf_view")
                        )
                    }
                }

                // Main Content Area
                if (viewMode == PresentationStudioViewMode.PDF_VIEW) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .heightIn(min = 300.dp, max = 460.dp)
                            .background(Color(0xFFE2E8F0))
                    ) {
                        when {
                            isRenderingPdf -> {
                                Column(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator()
                                    Text(
                                        text = "PDF स्लाइड डेक तैयार हो रहा है (${selectedLanguage.hindiLabel})...",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            pdfRenderError != null -> {
                                Text(
                                    text = pdfRenderError ?: "PDF लोड त्रुटि",
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(16.dp)
                                )
                            }
                            else -> {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("in_app_pdf_pages_list"),
                                    contentPadding = PaddingValues(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    itemsIndexed(renderedPdfPages) { idx, bmp ->
                                        Card(
                                            shape = RoundedCornerShape(12.dp),
                                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                                            colors = CardDefaults.cardColors(containerColor = Color.White),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column {
                                                Image(
                                                    bitmap = bmp.asImageBitmap(),
                                                    contentDescription = "PDF पेज ${idx + 1}",
                                                    contentScale = ContentScale.FillWidth,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(842f / 595f)
                                                )
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .background(Color(0xFF0F172A))
                                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = "PDF Page ${idx + 1} / ${renderedPdfPages.size}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color(0xFFFEF08A),
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = "A4 Landscape • Print Ready",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color(0xFFCBD5E1)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Visual Progress Bar + Quick Section Jump
                        val progress = if (slides.isNotEmpty()) (safeIndex + 1f) / slides.size.toFloat() else 0f
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "प्रस्तुति प्रगति • Slide ${safeIndex + 1} of ${slides.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${(progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF0F766E)
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = parseComposeHex(activeSlide?.accentHex ?: "1E3A8A"),
                                trackColor = Color(0xFFE2E8F0)
                            )
                        }

                        // Rich Named Slide Thumbnail Selector Strip
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            itemsIndexed(slides) { idx, s ->
                                val selected = idx == safeIndex
                                val chipColor = parseComposeHex(s.accentHex)
                                val shortTag = remember(s.badge, idx) {
                                    when (idx) {
                                        0 -> "कवर"
                                        1 -> "कार्यचक्र"
                                        2 -> "22 मॉड्यूल"
                                        3 -> "उपस्थिति"
                                        4 -> "<70% नोटिस"
                                        5 -> "छात्र 360°"
                                        6 -> "आवंटन/सारणी"
                                        7 -> "प्रतिभा पर्व"
                                        8 -> "AI पेपर स्कैन"
                                        9 -> "दक्षता HPC"
                                        10 -> "AI FLN 1–5"
                                        11 -> "AI पाठ योजना"
                                        12 -> "स्टाफ ID"
                                        13 -> "बस GPS"
                                        14 -> "जन्मदिन"
                                        15 -> "नोटिस/AI"
                                        16 -> "रिपोर्ट्स"
                                        17 -> "MPBSE 9–12"
                                        18 -> "DPI प्रीबोर्ड"
                                        19 -> "प्रवेश QR"
                                        20 -> "5 थीम/Vico"
                                        21 -> "उप-प्राचार्य/अलर्ट"
                                        22 -> "मनोवैज्ञानिक/PTM"
                                        23 -> "ज़ूम व ऑफ़लाइन"
                                        24 -> "सुरक्षा RBAC"
                                        25 -> "एंटी-फ्रॉड"
                                        26 -> "DPDP 2023"
                                        27 -> "App Check"
                                        28 -> "लाभ: प्रशासन"
                                        29 -> "लाभ: शिक्षक"
                                        30 -> "लाभ: छात्र"
                                        31 -> "लाभ: अभिभावक"
                                        else -> "क्रेडिट"
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) chipColor else Color(0xFFF1F5F9),
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) Color(0xFFF59E0B) else chipColor.copy(alpha = 0.35f)
                                    ),
                                    modifier = Modifier
                                        .clickable { currentIndex = idx }
                                        .testTag("presentation_slide_chip_${idx + 1}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .background(
                                                    if (selected) Color.White.copy(alpha = 0.22f) else chipColor,
                                                    CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${idx + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
                                        }
                                        Text(
                                            text = shortTag,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (selected) Color.White else Color(0xFF1E293B),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Active Slide Interactive Preview Card
                        if (activeSlide != null) {
                            PresentationSlidePreviewCard(
                                slide = activeSlide,
                                totalSlides = slides.size,
                                language = selectedLanguage
                            )
                        }

                        // Prev / Next navigation row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { if (safeIndex > 0) currentIndex = safeIndex - 1 },
                                enabled = safeIndex > 0,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("presentation_prev_slide")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("पिछली स्लाइड")
                            }
                            Text(
                                text = "स्लाइड ${safeIndex + 1} / ${slides.size}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            OutlinedButton(
                                onClick = { if (safeIndex < slides.lastIndex) currentIndex = safeIndex + 1 },
                                enabled = safeIndex < slides.lastIndex,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("presentation_next_slide")
                            ) {
                                Text("अगली स्लाइड")
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }

                        // Creator Credit Spotlight Banner
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFFEF9C3),
                            border = BorderStroke(1.dp, Color(0xFFD97706)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("presentation_creator_credit_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = "निर्माता",
                                    tint = Color(0xFF92400E),
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = AppPresentationSlideContent.CREATOR_CREDIT_EN,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF78350F)
                                    )
                                    Text(
                                        text = AppPresentationSlideContent.CREATOR_CREDIT_HI,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF92400E)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Action buttons footer (PPTX + PDF Download & Share)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onExportAction(PresentationExportAction.DOWNLOAD_PPTX, selectedLanguage) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("download_pptx_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(".pptx डाउनलोड", maxLines = 1)
                        }
                        Button(
                            onClick = { onExportAction(PresentationExportAction.SHARE_PPTX, selectedLanguage) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("share_pptx_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(".pptx शेयर करें", maxLines = 1)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onExportAction(PresentationExportAction.PREVIEW_PDF, selectedLanguage) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("preview_presentation_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PDF खोलें / शेयर", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onExportAction(PresentationExportAction.DOWNLOAD_PDF, selectedLanguage) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("download_presentation_pdf_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PDF डाउनलोड", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresentationSlidePreviewCard(
    slide: PresentationSlide,
    totalSlides: Int,
    language: PresentationLanguage
) {
    val accent = parseComposeHex(slide.accentHex)
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.45f)),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Graphical Gradient Slide Header Banner with School Emblem
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF0F172A), accent, accent.copy(alpha = 0.85f))
                        )
                    )
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White,
                    border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                    modifier = Modifier.size(40.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_school_logo),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(3.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = slide.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFEF08A),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "${slide.slideNumber}/$totalSlides",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = slide.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = slide.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE2E8F0)
                    )
                }
            }

            // Gold accent divider
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFFF59E0B), Color(0xFFFDE047), Color(0xFFD97706))
                        )
                    )
            )

            // Slide Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (slide.highlightStrip.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = slide.highlightStrip,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Visual 8-Step Application Workflow Grid
                if (slide.workflowNodes.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        slide.workflowNodes.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { node ->
                                    val nodeClr = parseComposeHex(node.accentHex)
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = nodeClr.copy(alpha = 0.08f),
                                        border = BorderStroke(1.dp, nodeClr.copy(alpha = 0.45f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "Step ${node.stepNumber} • ${node.title}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = nodeClr
                                            )
                                            Text(
                                                text = node.detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFF334155)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Sub-Modules Chip Strip
                if (slide.subModules.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "उप-मॉड्यूल • Sub-Modules",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(slide.subModules) { sub ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = accent.copy(alpha = 0.10f),
                                    border = BorderStroke(0.8.dp, accent.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF1E293B),
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Attached Module Screenshot Card (Custom Canvas Renderer or Drawable)
                val context = LocalContext.current
                val renderedBitmap = remember(slide.screenshotTemplateKey, slide.accentHex) {
                    if (slide.screenshotTemplateKey.isNotBlank()) {
                        AppPresentationScreenshotRenderer.renderModuleScreenshot(
                            context = context,
                            templateKey = slide.screenshotTemplateKey,
                            accentHex = slide.accentHex
                        )
                    } else null
                }
                DisposableEffect(renderedBitmap) {
                    onDispose {
                        if (renderedBitmap != null && !renderedBitmap.isRecycled) {
                            renderedBitmap.recycle()
                        }
                    }
                }
                val drawableRes = slide.moduleDrawableRes
                if (renderedBitmap != null || drawableRes != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("presentation_module_screenshot_${slide.slideNumber}")
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (renderedBitmap != null) {
                                Image(
                                    bitmap = renderedBitmap.asImageBitmap(),
                                    contentDescription = slide.screenshotCaption.ifBlank { slide.title },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(4f / 3f)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            } else if (drawableRes != null) {
                                Image(
                                    painter = painterResource(id = drawableRes),
                                    contentDescription = slide.screenshotCaption.ifBlank { slide.title },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(4f / 3f)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                            if (slide.screenshotCaption.isNotBlank()) {
                                Text(
                                    text = slide.screenshotCaption,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF334155)
                                )
                            }
                        }
                    }
                }

                // Per-Module 4-Step Workflow Strip
                if (slide.moduleWorkflowSteps.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "मॉड्यूल कार्यप्रणाली • Module Workflow",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                        slide.moduleWorkflowSteps.chunked(2).forEachIndexed { rowIdx, pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                pair.forEachIndexed { colIdx, stepText ->
                                    val stepNum = rowIdx * 2 + colIdx + 1
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = accent.copy(alpha = 0.08f),
                                        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.4f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "$stepNum. $stepText",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF1E293B),
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bullet Points
                slide.bullets.forEach { bullet ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .size(7.dp)
                                .background(accent, CircleShape)
                        )
                        Text(
                            text = bullet,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF1E293B),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Slide Footer with Creator Credit
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F172A))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = AppPresentationSlideContent.creatorFooter(language),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFEF08A),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private fun renderPdfFileToBitmaps(file: File): List<Bitmap> {
    val pages = mutableListOf<Bitmap>()
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
        PdfRenderer(pfd).use { renderer ->
            for (i in 0 until renderer.pageCount) {
                renderer.openPage(i).use { page ->
                    val scale = 1.5f
                    val width = (page.width * scale).toInt().coerceAtLeast(1)
                    val height = (page.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    pages.add(bitmap)
                }
            }
        }
    }
    return pages
}

@Composable
private fun PresentationMetricPill(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(accent.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF475569)
                )
            }
        }
    }
}

private fun parseComposeHex(hex: String): Color = try {
    Color(android.graphics.Color.parseColor("#${hex.removePrefix("#")}"))
} catch (_: Exception) {
    Color(0xFF1E3A8A)
}
