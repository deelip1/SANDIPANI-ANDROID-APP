package com.example.ui.screens.pratibha

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PratibhaParvLearningOutcome
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoContainer
import com.example.ui.theme.SaffronGold
import com.example.util.LoCatalogEntry
import com.example.util.PratibhaParvBlueprintImporter
import com.example.util.PratibhaParvLoCatalog

enum class ScannerPipelineMode(
    val shortTitleHi: String,
    val badgeEn: String,
    val icon: ImageVector,
    val testTag: String
) {
    OCR_LOCAL(
        shortTitleHi = "ऑन-डिवाइस OCR",
        badgeEn = "निःशुल्क",
        icon = Icons.Default.DocumentScanner,
        testTag = "pp_scanner_mode_ocr"
    ),
    LO_LIBRARY(
        shortTitleHi = "LO लाइब्रेरी",
        badgeEn = "Offline",
        icon = Icons.Default.MenuBook,
        testTag = "pp_scanner_mode_lo_lib"
    ),
    PASTE_IMPORT(
        shortTitleHi = "JSON/CSV पेस्ट",
        badgeEn = "निःशुल्क",
        icon = Icons.Default.ContentPaste,
        testTag = "pp_scanner_mode_paste"
    ),
    CLOUD_AI(
        shortTitleHi = "वैकल्पिक AI",
        badgeEn = "Optional",
        icon = Icons.Default.AutoAwesome,
        testTag = "pp_scanner_mode_cloud_ai"
    )
}

@Composable
internal fun ScannerModeSelectorRow(
    selectedMode: ScannerPipelineMode,
    onSelectMode: (ScannerPipelineMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ScannerPipelineMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val accent = when (mode) {
                ScannerPipelineMode.OCR_LOCAL -> EmeraldPresent
                ScannerPipelineMode.LO_LIBRARY -> RoyalIndigo
                ScannerPipelineMode.PASTE_IMPORT -> SaffronGold
                ScannerPipelineMode.CLOUD_AI -> RoyalIndigo
            }
            Surface(
                onClick = { onSelectMode(mode) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) accent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(mode.testTag)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = mode.icon,
                        contentDescription = mode.shortTitleHi,
                        tint = if (selected) Color.White else accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Column {
                        Text(
                            text = mode.shortTitleHi,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = mode.badgeEn,
                            fontSize = 10.sp,
                            color = if (selected) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Mode B: Reusable Local NCERT / MP Board LO Master Library & Offline Auto-Match + Admin CSV/JSON Import.
 */
@Composable
internal fun ScannerLoLibraryPanel(
    className: String,
    subjectName: String,
    schoolLos: List<PratibhaParvLearningOutcome>,
    isPrincipalOrAdmin: Boolean,
    isBusy: Boolean,
    onRequestImportLoMaster: () -> Unit,
    onOpenManualEditor: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val merged = remember(className, subjectName, schoolLos) {
        PratibhaParvLoCatalog.getMergedCatalogForClassSubject(className, subjectName, schoolLos)
    }
    val filtered = remember(merged, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) merged
        else merged.filter {
            it.loCode.lowercase().contains(q) ||
                it.descriptionHi.lowercase().contains(q) ||
                it.descriptionEn.lowercase().contains(q)
        }
    }
    val liveCount = remember(merged) { merged.count { !it.isSamplePlaceholder } }
    val sampleCount = remember(merged) { merged.count { it.isSamplePlaceholder } }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = RoyalIndigoContainer.copy(alpha = 0.45f)),
            border = BorderStroke(1.dp, RoyalIndigo.copy(alpha = 0.25f))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    "लोकल NCERT / MP Board LO लाइब्रेरी (0 AI क्रेडिट)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = RoyalIndigo
                )
                Text(
                    "कक्षा $className • $subjectName — स्कूल LO: $liveCount | नमूना टेम्पलेट: $sampleCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "नोट: 'SAMPLE-*' कोड केवल नमूना हैं। आधिकारिक RSK MP / NCERT कोड हेतु Admin एक बार CSV/JSON आयात करें।",
                    style = MaterialTheme.typography.labelSmall,
                    color = SaffronGold
                )
            }
        }

        if (isPrincipalOrAdmin) {
            Button(
                onClick = onRequestImportLoMaster,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("pp_lo_master_admin_import_btn")
            ) {
                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("आधिकारिक LO CSV / JSON आयात करें (Admin)")
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text("LO कोड या विवरण खोजें...") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pp_lo_lib_search_input")
        )

        if (filtered.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "इस खोज के लिए कोई LO नहीं मिला।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filtered.take(40).forEach { entry ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (entry.isSamplePlaceholder) SaffronGold.copy(alpha = 0.35f)
                            else EmeraldPresent.copy(alpha = 0.35f)
                        ),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (entry.isSamplePlaceholder) SaffronGold else EmeraldPresent
                                ) {
                                    Text(
                                        entry.loCode,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (entry.isSamplePlaceholder) {
                                    Text(
                                        "नमूना (Sample)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SaffronGold,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                } else {
                                    Text(
                                        "स्कूल मास्टर",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldPresent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            if (entry.descriptionHi.isNotBlank()) {
                                Text(entry.descriptionHi, style = MaterialTheme.typography.bodySmall)
                            }
                            if (entry.descriptionEn.isNotBlank()) {
                                Text(
                                    entry.descriptionEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onOpenManualEditor,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("pp_lo_lib_manual_btn")
        ) {
            Text("मैन्युअल प्रश्न / LO संपादक खोलें")
        }
    }
}

/**
 * Mode C: Free Paste / Upload JSON or CSV (Gemini Chat workflow with zero API credits).
 */
@Composable
internal fun ScannerPasteImportPanel(
    className: String,
    subjectName: String,
    isBusy: Boolean,
    onParsePastedContent: (String) -> Unit,
    onUploadFileClick: () -> Unit
) {
    val context = LocalContext.current
    var pastedText by remember { mutableStateOf("") }
    var promptCopiedNotice by remember { mutableStateOf(false) }

    val extractionPrompt = remember(className, subjectName) {
        PratibhaParvBlueprintImporter.buildGeminiExtractionPrompt(
            className = className,
            subjectName = subjectName,
            expectedMarks = 60
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = SaffronGold.copy(alpha = 0.12f)),
            border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "Gemini चैट से निःशुल्क JSON / CSV पेस्ट करें",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "1. नीचे से प्रॉम्प्ट कॉपी करें और निःशुल्क Gemini ऐप/वेब में प्रश्नपत्र फोटो के साथ पेस्ट करें।\n" +
                        "2. प्राप्त CSV या JSON (```json``` सहित) नीचे पेस्ट करें या फ़ाइल अपलोड करें।",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cb?.setPrimaryClip(ClipData.newPlainText("Extraction Prompt", extractionPrompt))
                            promptCopiedNotice = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pp_copy_gemini_prompt_btn"),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("प्रॉम्प्ट कॉपी करें", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onUploadFileClick,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pp_paste_tab_upload_file_btn"),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV / JSON फ़ाइल", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (promptCopiedNotice) {
                    Text(
                        "प्रॉम्प्ट क्लिपबोर्ड पर कॉपी हो गया।",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldPresent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        OutlinedTextField(
            value = pastedText,
            onValueChange = {
                pastedText = it
                promptCopiedNotice = false
            },
            label = { Text("JSON या CSV यहाँ पेस्ट करें") },
            placeholder = {
                Text("questionNo,maxMarks,questionText,questionType,chapter,loCode,loDescriptionHi,loDescriptionEn")
            },
            minLines = 5,
            maxLines = 9,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pp_paste_json_csv_input")
        )

        Button(
            onClick = { onParsePastedContent(pastedText) },
            enabled = pastedText.isNotBlank() && !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("pp_parse_pasted_blueprint_btn")
        ) {
            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("पार्स व प्रीव्यू करें (निःशुल्क)")
        }
    }
}

/**
 * Searchable LO picker rendered inside the Question/LO edit dialog so teachers can quickly
 * pick either an imported school LO or a sample template LO without typing codes manually.
 */
@Composable
internal fun ScannerLoPickerDropdown(
    className: String,
    subjectName: String,
    schoolLos: List<PratibhaParvLearningOutcome>,
    onPick: (LoCatalogEntry) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val catalog = remember(className, subjectName, schoolLos) {
        PratibhaParvLoCatalog.getMergedCatalogForClassSubject(className, subjectName, schoolLos)
    }
    val matches = remember(catalog, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) catalog.take(15)
        else catalog.filter {
            it.loCode.lowercase().contains(q) ||
                it.descriptionHi.lowercase().contains(q) ||
                it.descriptionEn.lowercase().contains(q)
        }.take(15)
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("pp_edit_q_lo_picker_toggle")
            ) {
                Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "LO लाइब्रेरी से चुनें (${catalog.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "खोलें या बंद करें"
                )
            }
            if (expanded) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("LO खोजें...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    matches.forEach { entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onPick(entry)
                                    expanded = false
                                }
                                .padding(vertical = 6.dp)
                        ) {
                            Text(
                                text = entry.loCode + if (entry.isSamplePlaceholder) " (नमूना)" else "",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (entry.isSamplePlaceholder) SaffronGold else EmeraldPresent
                            )
                            Text(
                                text = entry.descriptionHi.ifBlank { entry.descriptionEn },
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }
    }
}
