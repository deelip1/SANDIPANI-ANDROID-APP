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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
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
 * Reusable Font Size Increase / Decrease controls card displayed in the Profile / Settings screen
 * for all teachers, staff, students, and administrators. Defaults to Medium (100%).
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
                            text = "फ़ॉन्ट साइज़ / टेक्स्ट आकार (Font Size)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "डिफ़ॉल्ट आकार: मध्यम (Medium) • सभी स्क्रीन पर लागू",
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

            // Primary Decrease (-) and Increase (+) Buttons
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
                        imageVector = Icons.Default.TextDecrease,
                        contentDescription = "फ़ॉन्ट छोटा करें",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("छोटा करें (A−)")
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
                        imageVector = Icons.Default.TextIncrease,
                        contentDescription = "फ़ॉन्ट बड़ा करें",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("बड़ा करें (A+)")
                }
            }

            // Direct Preset Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppFontSizeOption.entries.forEach { option ->
                    FilterChip(
                        selected = currentOption == option,
                        onClick = { onSelectOption(option) },
                        label = { Text("${option.hindiLabel} (${option.percentLabel})") },
                        modifier = Modifier.testTag("font_size_chip_${option.name}")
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
                        text = "प्रीव्यू: कक्षा 8-A • आरव शर्मा — उपस्थित (92.5%)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "सभी मेनू, विद्यार्थी सूची व उपस्थिति बटन इसी आकार में दिखाई देंगे।",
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
                    Text("डिफ़ॉल्ट मध्यम (Medium) रीसेट करें")
                }
            }
        }
    }
}

/**
 * Quick-access Font Size dialog opened from the top app bar on any screen so teachers
 * and users can immediately increase or decrease text size and see live scaling.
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
                text = "फ़ॉन्ट साइज़ बदलें (Font Size)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "वर्तमान आकार: ${currentOption.hindiLabel} (${currentOption.percentLabel})",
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
                        Icon(Icons.Default.TextDecrease, contentDescription = "छोटा करें", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("A−")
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
                        Icon(Icons.Default.TextIncrease, contentDescription = "बड़ा करें", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("A+")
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
                            label = { Text(option.englishLabel) },
                            modifier = Modifier.testTag("dialog_font_chip_${option.name}")
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "उदाहरण टेक्स्ट: सांदीपनि विद्यालय उपस्थिति रजिस्टर",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        dismissButton = {
            if (currentOption != AppFontSizeOption.DEFAULT) {
                TextButton(
                    onClick = { onSelectOption(AppFontSizeOption.DEFAULT) },
                    modifier = Modifier.testTag("dialog_font_reset_medium_btn")
                ) {
                    Text("मध्यम (Default)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("dialog_font_done_btn")
            ) {
                Text("ठीक है (Done)")
            }
        }
    )
}
