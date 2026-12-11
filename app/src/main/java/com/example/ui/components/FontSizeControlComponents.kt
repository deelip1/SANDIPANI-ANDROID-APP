package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.util.AppFontSizeOption

/**
 * Reusable global Zoom In / Zoom Out / Reset (80%–200%) controls card displayed in Settings / Profile.
 * Automatically persists independently per authenticated user account.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FontSizePreferenceCard(
    currentOption: AppFontSizeOption,
    onSelectOption: (AppFontSizeOption) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("font_size_preference_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.FormatSize,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "ज़ूम एवं फ़ॉन्ट आकार (Zoom & Text Size)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "80% से 200% • आपके खाते के लिए सभी स्क्रीन पर सहेजा जाता है",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = currentOption.percentLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Primary Zoom Out (−) and Zoom In (+) Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { onSelectOption(currentOption.decreased()) },
                    enabled = currentOption.canDecrease,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("font_size_decrease_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ZoomOut,
                        contentDescription = "ज़ूम आउट (छोटा करें)",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("ज़ूम आउट (−)")
                }

                FilledTonalButton(
                    onClick = { onSelectOption(currentOption.increased()) },
                    enabled = currentOption.canIncrease,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("font_size_increase_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ZoomIn,
                        contentDescription = "ज़ूम इन (बड़ा करें)",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("ज़ूम इन (+)")
                }
            }

            // All 8 Direct Zoom Preset Chips (80% - 200%)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppFontSizeOption.entries.forEach { option ->
                    FilterChip(
                        selected = currentOption == option,
                        onClick = { onSelectOption(option) },
                        label = { Text(option.percentLabel, fontWeight = if (currentOption == option) FontWeight.Bold else FontWeight.Medium) },
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("font_size_chip_${option.name}")
                    )
                }
            }

            // Live Text Preview Box
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "प्रीव्यू (${currentOption.percentLabel}): कक्षा 8-A • आरव शर्मा — उपस्थित (92.5%)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "सभी डैशबोर्ड, दक्षता अंक प्रविष्टि, परिवहन सूची व उपस्थिति स्क्रीन इसी आकार में दिखेंगी।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (currentOption != AppFontSizeOption.DEFAULT) {
                TextButton(
                    onClick = { onSelectOption(AppFontSizeOption.DEFAULT) },
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 48.dp)
                        .testTag("font_size_reset_medium_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("रीसेट करें (100% डिफ़ॉल्ट)")
                }
            }
        }
    }
}

/**
 * Quick-access Global Zoom dialog opened from the top header bar on any screen so every user
 * can immediately Zoom In (+), Zoom Out (−), pick any preset (80%–200%), or Reset to 100%.
 * Scrollable internally so it never clips even at 200% zoom on compact mobile displays.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FontSizeQuickDialog(
    currentOption: AppFontSizeOption,
    onSelectOption: (AppFontSizeOption) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.FormatSize,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "ज़ूम नियंत्रण (Zoom: ${currentOption.percentLabel})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "वर्तमान स्तर: ${currentOption.percentLabel} • ${currentOption.hindiLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSelectOption(currentOption.decreased()) },
                        enabled = currentOption.canDecrease,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("dialog_font_decrease_btn")
                    ) {
                        Icon(Icons.Default.ZoomOut, contentDescription = "ज़ूम आउट", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("−")
                    }
                    Button(
                        onClick = { onSelectOption(currentOption.increased()) },
                        enabled = currentOption.canIncrease,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("dialog_font_increase_btn")
                    ) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "ज़ूम इन", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("+")
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AppFontSizeOption.entries.forEach { option ->
                        FilterChip(
                            selected = currentOption == option,
                            onClick = { onSelectOption(option) },
                            label = { Text(option.percentLabel) },
                            modifier = Modifier.testTag("dialog_font_chip_${option.name}")
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "उदाहरण: सांदीपनि विद्यालय उपस्थिति एवं दक्षता रजिस्टर",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "यह ज़ूम स्तर आपके लॉगिन खाते के लिए स्वतः सहेजा जाएगा।",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        dismissButton = {
            if (currentOption != AppFontSizeOption.DEFAULT) {
                TextButton(
                    onClick = { onSelectOption(AppFontSizeOption.DEFAULT) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("dialog_font_reset_medium_btn")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("रीसेट (100%)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dialog_font_done_btn")
            ) {
                Text("ठीक है (Done)")
            }
        }
    )
}
