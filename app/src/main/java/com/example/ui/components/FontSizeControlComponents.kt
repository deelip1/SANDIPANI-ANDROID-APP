package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.Palette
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.util.AppFontSizeOption
import com.example.util.AppThemeOption
import com.example.util.DisplayZoomOption

/**
 * Combined Display Preferences section showing Theme Switcher and
 * "App Zoom / Text Size (ज़ूम स्तर)" (`85%`, `100% Default`, `115%`, `130%`, `150%`)
 * right beside each other for Profile & Dashboard Display Settings for all user roles.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DisplaySettingsSideBySideCard(
    themeOption: AppThemeOption,
    onOpenThemeDialog: (() -> Unit)?,
    currentOption: AppFontSizeOption,
    onSelectOption: (AppFontSizeOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeZoom = DisplayZoomOption.fromScale(currentOption.scaleFactor)
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val showSideBySide = maxWidth >= 560.dp && onOpenThemeDialog != null
        if (showSideBySide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (onOpenThemeDialog != null) {
                    ThemeSwitcherSummaryCard(
                        themeOption = themeOption,
                        onOpenThemeDialog = onOpenThemeDialog,
                        modifier = Modifier.weight(0.9f)
                    )
                }
                FontSizePreferenceCard(
                    currentOption = currentOption,
                    onSelectOption = onSelectOption,
                    modifier = Modifier.weight(1.3f)
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (onOpenThemeDialog != null) {
                    ThemeSwitcherSummaryCard(
                        themeOption = themeOption,
                        onOpenThemeDialog = onOpenThemeDialog
                    )
                }
                FontSizePreferenceCard(
                    currentOption = currentOption,
                    onSelectOption = onSelectOption
                )
            }
        }
    }
}

@Composable
fun ThemeSwitcherSummaryCard(
    themeOption: AppThemeOption,
    onOpenThemeDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_theme_switcher_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = "ऐप थीम",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ऐप थीम (App Theme)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${themeOption.titleHi} (${themeOption.titleEn})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalButton(
                onClick = onOpenThemeDialog,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_open_theme_switcher_btn")
            ) {
                Text("बदलें", maxLines = 1)
            }
        }
    }
}

/**
 * Reusable App Zoom / Text Size (ज़ूम स्तर) selector (`85%`, `100% Default`, `115%`, `130%`, `150%`)
 * displayed in Profile / Display Settings for all users.
 * Persists locally per account and syncs `preferredZoomScale` to Firestore.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FontSizePreferenceCard(
    currentOption: AppFontSizeOption,
    onSelectOption: (AppFontSizeOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeZoom = DisplayZoomOption.fromScale(currentOption.scaleFactor)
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
                            text = "App Zoom / Text Size (ज़ूम स्तर)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "85% से 150% • सभी स्क्रीन व प्रोफ़ाइल में स्वतः सिंक (Print/PDF सदैव 100%)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = activeZoom.percentLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Zoom Out (-) and Zoom In (+) Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { onSelectOption(activeZoom.decreased().toLegacyFontOption()) },
                    enabled = activeZoom.canDecrease,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("font_size_decrease_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ZoomOut,
                        contentDescription = "ज़ूम आउट (छोटा करें)",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("छोटा (−)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                FilledTonalButton(
                    onClick = { onSelectOption(activeZoom.increased().toLegacyFontOption()) },
                    enabled = activeZoom.canIncrease,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("font_size_increase_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ZoomIn,
                        contentDescription = "ज़ूम इन (बड़ा करें)",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("बड़ा (+)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // 5 Exact Display Zoom Presets: 85%, 100% Default, 115%, 130%, 150%
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DisplayZoomOption.entries.forEach { preset ->
                    val selected = activeZoom == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectOption(preset.toLegacyFontOption()) },
                        label = {
                            Text(
                                text = preset.displayLabelEn,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("font_size_chip_${preset.name}")
                    )
                }
            }

            // Live Text Preview Box
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "प्रीव्यू (${activeZoom.displayLabelEn}): कक्षा 8-A • आरव शर्मा — उपस्थित (92.5%)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "सभी स्क्रीन इसी ज़ूम पर दिखेंगी, जबकि A4 प्रिंट व PDF सदैव मानक 100% रहेंगे।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (activeZoom != DisplayZoomOption.DEFAULT) {
                TextButton(
                    onClick = { onSelectOption(DisplayZoomOption.DEFAULT.toLegacyFontOption()) },
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 48.dp)
                        .testTag("font_size_reset_medium_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("रीसेट करें (100% Default)")
                }
            }
        }
    }
}

/**
 * Quick-access Global App Zoom / Text Size (ज़ूम स्तर) dialog opened from the top header bar
 * so any user can pick `85%`, `100% Default`, `115%`, `130%`, `150%` or step `−`/`+`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FontSizeQuickDialog(
    currentOption: AppFontSizeOption,
    onSelectOption: (AppFontSizeOption) -> Unit,
    onDismiss: () -> Unit
) {
    val activeZoom = DisplayZoomOption.fromScale(currentOption.scaleFactor)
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
                text = "App Zoom / Text Size (${activeZoom.percentLabel})",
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
                    text = "ज़ूम स्तर: ${activeZoom.displayLabelHi}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSelectOption(activeZoom.decreased().toLegacyFontOption()) },
                        enabled = activeZoom.canDecrease,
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
                        onClick = { onSelectOption(activeZoom.increased().toLegacyFontOption()) },
                        enabled = activeZoom.canIncrease,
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
                    DisplayZoomOption.entries.forEach { preset ->
                        FilterChip(
                            selected = activeZoom == preset,
                            onClick = { onSelectOption(preset.toLegacyFontOption()) },
                            label = { Text(preset.displayLabelEn, maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dialog_font_chip_${preset.name}")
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
                            text = "यह ज़ूम स्तर आपके खाते में सहेजा जाएगा (प्रिंट/PDF सदैव 100% रहेंगे)।",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        dismissButton = {
            if (activeZoom != DisplayZoomOption.DEFAULT) {
                TextButton(
                    onClick = { onSelectOption(DisplayZoomOption.DEFAULT.toLegacyFontOption()) },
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
