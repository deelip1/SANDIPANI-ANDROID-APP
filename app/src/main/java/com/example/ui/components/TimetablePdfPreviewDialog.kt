package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.util.ExportedArtifact
import com.example.util.LowAttendanceExportHelper
import com.example.util.TimetableExportHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * In-App Multi-Page Timetable PDF Viewer Dialog backed by Android [PdfRenderer].
 * Lets teachers, students, and principals inspect every page of a generated Timetable PDF
 * directly inside the app and Download to device, Print, Share, or open in an external PDF app.
 */
@Composable
fun TimetablePdfPreviewDialog(
    artifact: ExportedArtifact,
    title: String,
    onDownloadPdf: ((ExportedArtifact) -> Unit)? = null,
    onShowMessage: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var currentPageIndex by remember(artifact.file.absolutePath) { mutableIntStateOf(0) }
    var pageCount by remember(artifact.file.absolutePath) { mutableIntStateOf(0) }
    var renderedBitmap by remember(artifact.file.absolutePath) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(artifact.file.absolutePath) { mutableStateOf(true) }
    var renderError by remember(artifact.file.absolutePath) { mutableStateOf<String?>(null) }

    LaunchedEffect(artifact.file.absolutePath, currentPageIndex) {
        isLoading = true
        renderError = null
        val outcome = withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(artifact.file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val total = renderer.pageCount
                        if (total <= 0) error("PDF में कोई पृष्ठ नहीं मिला।")
                        val safeIdx = currentPageIndex.coerceIn(0, total - 1)
                        renderer.openPage(safeIdx).use { page ->
                            val targetW = 1440
                            val targetH = ((targetW.toFloat() / page.width.coerceAtLeast(1)) * page.height.coerceAtLeast(1))
                                .toInt()
                                .coerceAtLeast(400)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(AndroidColor.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            total to bmp
                        }
                    }
                }
            }
        }
        outcome.onSuccess { (total, bmp) ->
            pageCount = total
            renderedBitmap = bmp
            isLoading = false
        }.onFailure { err ->
            renderError = err.localizedMessage ?: "PDF प्रीव्यू लोड नहीं हो सका।"
            isLoading = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title.ifBlank { "समय-सारिणी PDF प्रीव्यू" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (pageCount > 0) {
                                "पृष्ठ ${currentPageIndex + 1} / $pageCount • ${artifact.displayName}"
                            } else {
                                artifact.displayName
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("tt_pdf_preview_close")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "बंद करें")
                    }
                }

                HorizontalDivider()

                // Rendered PDF Page Preview (pinch-to-zoom & double-tap enabled)
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F5F9)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ZoomableContainer(
                        testTagPrefix = "tt_pdf_zoom",
                        pillBottomPadding = 8.dp,
                        pillEndPadding = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(842f / 595f)
                            .background(Color.White)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                isLoading -> {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator()
                                        Text(
                                            text = "PDF पृष्ठ तैयार हो रहा है...",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                                renderError != null -> {
                                    Text(
                                        text = renderError.orEmpty(),
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                                renderedBitmap != null -> {
                                    Image(
                                        bitmap = renderedBitmap!!.asImageBitmap(),
                                        contentDescription = "Timetable PDF Page ${currentPageIndex + 1}",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }

                // Multi-page navigation controls
                if (pageCount > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedButton(
                            onClick = { if (currentPageIndex > 0) currentPageIndex-- },
                            enabled = currentPageIndex > 0,
                            modifier = Modifier.testTag("tt_pdf_prev_page")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                            Text("पिछला")
                        }
                        Text(
                            text = "पृष्ठ ${currentPageIndex + 1} / $pageCount",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(
                            onClick = { if (currentPageIndex < pageCount - 1) currentPageIndex++ },
                            enabled = currentPageIndex < pageCount - 1,
                            modifier = Modifier.testTag("tt_pdf_next_page")
                        ) {
                            Text("अगला")
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(pageCount) { idx ->
                            FilterChip(
                                selected = idx == currentPageIndex,
                                onClick = { currentPageIndex = idx },
                                label = { Text("P${idx + 1}") }
                            )
                        }
                    }
                }

                HorizontalDivider()

                // Primary Actions: Download PDF to Device + Print + Share + Open External
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (onDownloadPdf != null) {
                                onDownloadPdf(artifact)
                            } else {
                                LowAttendanceExportHelper.shareArtifact(context, artifact, title)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tt_pdf_preview_download_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("डाउनलोड PDF")
                    }
                    OutlinedButton(
                        onClick = {
                            LowAttendanceExportHelper.printPdfArtifact(context, artifact, title)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tt_pdf_preview_print_btn")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("प्रिंट करें")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            LowAttendanceExportHelper.shareArtifact(context, artifact, title)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tt_pdf_preview_share_btn")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("शेयर PDF")
                    }
                    TextButton(
                        onClick = {
                            TimetableExportHelper.openPdfInExternalViewer(context, artifact)
                                .onFailure {
                                    onShowMessage?.invoke("PDF व्यूअर ऐप नहीं मिला — कृपया डाउनलोड या शेयर उपयोग करें।")
                                }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tt_pdf_preview_open_ext_btn")
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF ऐप में खोलें")
                    }
                }
            }
        }
    }
}
