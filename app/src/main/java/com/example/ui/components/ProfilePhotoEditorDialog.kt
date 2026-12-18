package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.util.PortraitBackdrop
import com.example.util.PortraitBackgroundRemovalHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Built-in Profile Photo Upload, Crop & Automatic Background Removal Modal.
 *
 * Uses the zero-permission Android Photo Picker (`ActivityResultContracts.PickVisualMedia`)
 * and lightweight camera preview (`TakePicturePreview`), lets the user crop/zoom, toggle
 * automatic on-device background removal (Transparent, Clean White, Soft Sky), and compresses
 * cleanly under 250 KB (max 400x400px) before persisting to Firestore.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfilePhotoEditorDialog(
    personName: String,
    personSubtitle: String = "",
    existingPhotoBase64: String = "",
    isSaving: Boolean = false,
    onSavePhoto: (photoBase64: String, thumbnailBase64: String) -> Unit,
    onRemovePhoto: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceBytes by remember { mutableStateOf<ByteArray?>(null) }
    var zoom by remember { mutableFloatStateOf(1.0f) }
    var removeBgEnabled by remember { mutableStateOf(true) }
    var sensitivity by remember { mutableFloatStateOf(0.55f) }
    var selectedBackdrop by remember { mutableStateOf(PortraitBackdrop.TRANSPARENT) }
    var isProcessingPreview by remember { mutableStateOf(false) }
    var isEncodingForSave by remember { mutableStateOf(false) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var statusNote by remember { mutableStateOf<String?>(null) }
    var showFullScreenPhoto by remember { mutableStateOf(false) }

    // Seed initial bytes from existing photo so user can remove background on their existing photo too!
    LaunchedEffect(existingPhotoBase64) {
        if (sourceBytes == null && existingPhotoBase64.isNotBlank()) {
            val decodedBytes = withContext(Dispatchers.Default) {
                runCatching {
                    val clean = existingPhotoBase64.substringAfter("base64,", existingPhotoBase64).trim()
                    Base64.decode(clean, Base64.DEFAULT)
                }.getOrNull()
            }
            if (decodedBytes != null && decodedBytes.isNotEmpty()) {
                sourceBytes = decodedBytes
                removeBgEnabled = false
            }
        }
    }

    // Recompute live processed preview whenever source, crop zoom, BG removal, or backdrop changes
    LaunchedEffect(sourceBytes, zoom, removeBgEnabled, sensitivity, selectedBackdrop) {
        val bytes = sourceBytes
        if (bytes == null || bytes.isEmpty()) {
            previewBitmap = null
            return@LaunchedEffect
        }
        isProcessingPreview = true
        val processed = withContext(Dispatchers.Default) {
            runCatching {
                val cropped = PortraitBackgroundRemovalHelper.decodeAndCropSquare(
                    rawBytes = bytes,
                    zoom = zoom,
                    outputSize = 360
                ) ?: return@runCatching null
                if (removeBgEnabled) {
                    val cutout = PortraitBackgroundRemovalHelper.removeBackground(
                        source = cropped,
                        backdrop = selectedBackdrop,
                        sensitivity = sensitivity
                    )
                    cropped.recycle()
                    cutout
                } else {
                    cropped
                }
            }.getOrNull()
        }
        previewBitmap = processed
        isProcessingPreview = false
    }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    }.getOrNull()
                }
                if (bytes != null && bytes.isNotEmpty()) {
                    sourceBytes = bytes
                    zoom = 1.0f
                    removeBgEnabled = true
                    statusNote = "फोटो लोड हो गई — बैकग्राउंड रिमूवल प्रीव्यू तैयार है।"
                } else {
                    statusNote = "चयनित फोटो पढ़ी नहीं जा सकी।"
                }
            }
        }
    }

    // Lightweight Camera Preview capture (no storage permission required)
    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { captured ->
        if (captured != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.Default) {
                    val out = ByteArrayOutputStream()
                    captured.compress(Bitmap.CompressFormat.PNG, 100, out)
                    out.toByteArray()
                }
                sourceBytes = bytes
                zoom = 1.0f
                removeBgEnabled = true
                statusNote = "कैमरा फोटो कैप्चर की गई।"
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving && !isEncodingForSave) onDismiss() },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "प्रोफ़ाइल फोटो अपलोड व बैकग्राउंड रिमूवर",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = buildString {
                        append(personName.ifBlank { "यूज़र प्रोफ़ाइल" })
                        if (personSubtitle.isNotBlank()) append(" • $personSubtitle")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val hasPreviewPhoto = previewBitmap != null || existingPhotoBase64.isNotBlank()
                // Live Circular & Clean Portrait Preview (with checkerboard behind transparent cutouts)
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .clip(CircleShape)
                        .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape)
                        .then(
                            if (hasPreviewPhoto) {
                                Modifier
                                    .clickable { showFullScreenPhoto = true }
                                    .testTag("profile_photo_zoom_trigger")
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (removeBgEnabled && selectedBackdrop == PortraitBackdrop.TRANSPARENT) {
                        TransparentCheckerboardBackdrop(modifier = Modifier.fillMaxSize())
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        )
                    }

                    val bmp = previewBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "$personName प्रीव्यू फोटो",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val existingBmp = remember(existingPhotoBase64) {
                            if (existingPhotoBase64.isBlank()) null
                            else runCatching {
                                val clean = existingPhotoBase64.substringAfter("base64,", existingPhotoBase64).trim()
                                val b = Base64.decode(clean, Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(b, 0, b.size)
                            }.getOrNull()
                        }
                        if (existingBmp != null) {
                            Image(
                                bitmap = existingBmp.asImageBitmap(),
                                contentDescription = "$personName वर्तमान फोटो",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = "फोटो चुनें\n(Select Photo)",
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isProcessingPreview) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(30.dp),
                                strokeWidth = 2.5.dp,
                                color = Color.White
                            )
                        }
                    }
                }

                if (hasPreviewPhoto) {
                    TextButton(
                        onClick = { showFullScreenPhoto = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("profile_photo_fullscreen_zoom_btn")
                    ) {
                        Text("फुल-स्क्रीन ज़ूम देखें (Pinch-to-Zoom)")
                    }
                }

                // Pick from Gallery or Camera
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isSaving && !isEncodingForSave,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("photo_editor_pick_gallery_btn")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("गैलरी (Gallery)")
                    }
                    OutlinedButton(
                        onClick = { cameraPreviewLauncher.launch(null) },
                        enabled = !isSaving && !isEncodingForSave,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("photo_editor_take_camera_btn")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("कैमरा (Camera)")
                    }
                }

                if (sourceBytes != null) {
                    // Crop Zoom Control
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "क्रॉप / ज़ूम (Crop Zoom)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${(zoom * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = zoom,
                                onValueChange = { zoom = it },
                                valueRange = 1.0f..2.2f,
                                modifier = Modifier.testTag("photo_editor_zoom_slider")
                            )
                        }
                    }

                    // Background Removal Tool Toggle & Backdrop Selector
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoFixHigh,
                                        contentDescription = "बैकग्राउंड हटाएँ",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "बैकग्राउंड हटाएँ (Remove Background)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "ऑटोमैटिक पोर्ट्रेट कटआउट • कोई बाहरी सर्वर नहीं",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = removeBgEnabled,
                                    onCheckedChange = { removeBgEnabled = it },
                                    modifier = Modifier.testTag("photo_editor_remove_bg_switch")
                                )
                            }

                            if (removeBgEnabled) {
                                Text(
                                    text = "बैकड्रॉप चुनें (Backdrop)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    PortraitBackdrop.entries.forEach { bd ->
                                        FilterChip(
                                            selected = selectedBackdrop == bd,
                                            onClick = { selectedBackdrop = bd },
                                            leadingIcon = if (selectedBackdrop == bd) {
                                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            label = { Text(bd.labelEn) },
                                            modifier = Modifier.testTag("photo_editor_backdrop_${bd.name.lowercase()}")
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "कटआउट सेंसिटिविटी (Edge Sensitivity)",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Text(
                                        text = "${(sensitivity * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = sensitivity,
                                    onValueChange = { sensitivity = it },
                                    valueRange = 0.25f..0.85f,
                                    modifier = Modifier.testTag("photo_editor_sensitivity_slider")
                                )
                            }
                        }
                    }
                }

                statusNote?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                }

                if (existingPhotoBase64.isNotBlank() && onRemovePhoto != null) {
                    TextButton(
                        onClick = { onRemovePhoto() },
                        enabled = !isSaving && !isEncodingForSave,
                        modifier = Modifier.testTag("photo_editor_remove_current_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("वर्तमान फोटो हटाएँ (Remove Photo)", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bmp = previewBitmap ?: return@Button
                    isEncodingForSave = true
                    scope.launch {
                        val encoded = withContext(Dispatchers.Default) {
                            runCatching {
                                PortraitBackgroundRemovalHelper.compressForFirestore(
                                    bitmap = bmp,
                                    preferTransparency = removeBgEnabled && selectedBackdrop == PortraitBackdrop.TRANSPARENT
                                )
                            }.getOrNull()
                        }
                        isEncodingForSave = false
                        if (encoded != null) {
                            onSavePhoto(encoded.photoBase64, encoded.thumbnailBase64)
                        } else {
                            statusNote = "फोटो संपीड़ित (compress) करने में त्रुटि हुई।"
                        }
                    }
                },
                enabled = previewBitmap != null && !isSaving && !isEncodingForSave && !isProcessingPreview,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("photo_editor_save_btn")
            ) {
                if (isSaving || isEncodingForSave) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("सेव हो रहा है...")
                } else {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("फोटो सेव करें (Save)")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving && !isEncodingForSave,
                modifier = Modifier.testTag("photo_editor_cancel_btn")
            ) {
                Text("रद्द करें")
            }
        }
    )

    if (showFullScreenPhoto) {
        val fullScreenBase64 = remember(previewBitmap, existingPhotoBase64) {
            val bmp = previewBitmap
            if (bmp != null) {
                runCatching {
                    val out = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                }.getOrDefault(existingPhotoBase64)
            } else {
                existingPhotoBase64
            }
        }
        FullScreenZoomablePhotoDialog(
            personName = personName,
            subtitle = personSubtitle,
            photoBase64 = fullScreenBase64,
            onDismiss = { showFullScreenPhoto = false }
        )
    }
}

@Composable
private fun TransparentCheckerboardBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val tile = 10.dp.toPx()
        val light = Color(0xFFF3F4F6)
        val dark = Color(0xFFE2E8F0)
        val cols = (size.width / tile).toInt() + 1
        val rows = (size.height / tile).toInt() + 1
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                drawRect(
                    color = if ((r + c) % 2 == 0) light else dark,
                    topLeft = Offset(c * tile, r * tile),
                    size = Size(tile, tile)
                )
            }
        }
    }
}
