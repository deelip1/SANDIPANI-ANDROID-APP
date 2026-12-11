package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FixedMasterClashSummary
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.SchoolWing
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.SaffronGold
import com.example.util.TimetableAutoGenerator

private data class WingVisualSpec(
    val wing: SchoolWing?,
    val hindiTitle: String,
    val englishSubtitle: String,
    val classRange: String,
    val icon: ImageVector,
    val accentColor: Color,
    val testTagId: String
)

private fun wingAccentColor(wing: SchoolWing?): Color = when (wing) {
    null -> Color(0xFF1E3A8A)
    SchoolWing.PRE_PRIMARY -> Color(0xFFD97706)
    SchoolWing.PRIMARY -> Color(0xFF059669)
    SchoolWing.MIDDLE -> Color(0xFF2563EB)
    SchoolWing.HIGH_SCHOOL -> Color(0xFF7C3AED)
    SchoolWing.HIGHER_SECONDARY -> Color(0xFFBE185D)
}

private fun wingVisualSpecs(): List<WingVisualSpec> = listOf(
    WingVisualSpec(
        wing = null,
        hindiTitle = "सभी 5 विंग",
        englishSubtitle = "All Wings",
        classRange = "Nursery–12",
        icon = Icons.Rounded.GridView,
        accentColor = wingAccentColor(null),
        testTagId = "tt_wing_chip_all"
    ),
    WingVisualSpec(
        wing = SchoolWing.PRE_PRIMARY,
        hindiTitle = "प्री-प्राइमरी",
        englishSubtitle = "Pre-Primary",
        classRange = "Nursery–KG2",
        icon = Icons.Rounded.ChildCare,
        accentColor = wingAccentColor(SchoolWing.PRE_PRIMARY),
        testTagId = "tt_wing_chip_pre_primary"
    ),
    WingVisualSpec(
        wing = SchoolWing.PRIMARY,
        hindiTitle = "प्राइमरी विंग",
        englishSubtitle = "Primary",
        classRange = "Class 1–5",
        icon = Icons.Rounded.MenuBook,
        accentColor = wingAccentColor(SchoolWing.PRIMARY),
        testTagId = "tt_wing_chip_primary"
    ),
    WingVisualSpec(
        wing = SchoolWing.MIDDLE,
        hindiTitle = "मिडिल विंग",
        englishSubtitle = "Middle",
        classRange = "Class 6–8",
        icon = Icons.Rounded.School,
        accentColor = wingAccentColor(SchoolWing.MIDDLE),
        testTagId = "tt_wing_chip_middle"
    ),
    WingVisualSpec(
        wing = SchoolWing.HIGH_SCHOOL,
        hindiTitle = "हाई स्कूल",
        englishSubtitle = "High School",
        classRange = "Class 9–10",
        icon = Icons.Rounded.Science,
        accentColor = wingAccentColor(SchoolWing.HIGH_SCHOOL),
        testTagId = "tt_wing_chip_high_school"
    ),
    WingVisualSpec(
        wing = SchoolWing.HIGHER_SECONDARY,
        hindiTitle = "हायर सेकेंडरी",
        englishSubtitle = "Higher Sec.",
        classRange = "Class 11–12",
        icon = Icons.Rounded.WorkspacePremium,
        accentColor = wingAccentColor(SchoolWing.HIGHER_SECONDARY),
        testTagId = "tt_wing_chip_higher_secondary"
    )
)

/**
 * Wing-Wise Master Timetable Studio Selector supporting all 5 school wings
 * (Pre-Primary, Primary, Middle, High School, Higher Secondary + All 5 Wings overview)
 * with live per-wing metrics, cross-wing teacher count, and global 0-clash validation status.
 */
@Composable
fun WingTimetableSelectorCard(
    selectedWing: SchoolWing?,
    onSelectWing: (SchoolWing?) -> Unit,
    timetableEntries: List<TimetableEntry>,
    timetableConfig: TimetableConfig,
    mappings: List<TeacherSubjectMapping>,
    activeTeacherCount: Int,
    clashSummary: FixedMasterClashSummary,
    canEditTimetable: Boolean,
    isBusy: Boolean,
    onAutoArrangeSelectedWing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val specs = remember { wingVisualSpecs() }
    val masterDay = remember(timetableConfig) {
        timetableConfig.activeDayEnums.firstOrNull() ?: SchoolDayOfWeek.MONDAY
    }
    val masterDayEntries = remember(timetableEntries, masterDay) {
        timetableEntries.filter { it.dayEnum == masterDay }.ifEmpty { timetableEntries }
    }
    val crossWingTeacherCount = remember(timetableEntries, timetableConfig) {
        TimetableAutoGenerator.countCrossWingTeachers(timetableEntries, timetableConfig)
    }
    val selectedWingMappingsCount = remember(mappings, selectedWing) {
        mappings.count { m ->
            m.active && (selectedWing == null || selectedWing.containsClass(m.className))
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tt_wing_selector_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row with title + global 0-clash cross-wing shield
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "विंग-वार मास्टर समय-सारिणी (5-Wing Studio)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$activeTeacherCount सक्रिय शिक्षक • Cross-Wing शिक्षक: $crossWingTeacherCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val shieldColor = if (clashSummary.crossWingClashCount == 0 && clashSummary.isZeroClash) {
                    EmeraldPresent
                } else {
                    CrimsonAbsent
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = shieldColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, shieldColor.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("tt_cross_wing_clash_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (clashSummary.isZeroClash) Icons.Rounded.Shield else Icons.Rounded.Warning,
                            contentDescription = "Cross-Wing 0-Clash Status",
                            tint = shieldColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = when {
                                clashSummary.crossWingClashCount > 0 -> "${clashSummary.crossWingClashCount} Cross-Wing टकराव"
                                clashSummary.isZeroClash -> "0-Clash ✓"
                                else -> "${clashSummary.totalClashes} टकराव"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = shieldColor
                        )
                    }
                }
            }

            // 5-Wing + All-Wings horizontal interactive selector cards
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tt_wing_selector_row")
            ) {
                items(specs, key = { it.testTagId }) { spec ->
                    val isSelected = selectedWing == spec.wing
                    val wingEntries = remember(masterDayEntries, spec.wing) {
                        if (spec.wing == null) masterDayEntries
                        else masterDayEntries.filter { spec.wing.containsClass(it.className) }
                    }
                    val scheduledClassesCount = remember(wingEntries) {
                        wingEntries.map { "${it.className.trim()}-${it.section.trim().ifBlank { "A" }}" }.distinct().size
                    }
                    val wingClashCount = if (spec.wing == null) {
                        clashSummary.totalClashes
                    } else {
                        clashSummary.wingClashCounts[spec.wing] ?: 0
                    }

                    val containerColor by animateColorAsState(
                        targetValue = if (isSelected) spec.accentColor else MaterialTheme.colorScheme.surface,
                        label = "wingCardBg"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                        label = "wingCardFg"
                    )
                    val borderColor = when {
                        wingClashCount > 0 && !isSelected -> CrimsonAbsent.copy(alpha = 0.7f)
                        isSelected -> spec.accentColor
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }

                    Surface(
                        onClick = { onSelectWing(spec.wing) },
                        shape = RoundedCornerShape(14.dp),
                        color = containerColor,
                        contentColor = contentColor,
                        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
                        tonalElevation = if (isSelected) 4.dp else 0.dp,
                        modifier = Modifier
                            .width(142.dp)
                            .heightIn(min = 76.dp)
                            .minimumInteractiveComponentSize()
                            .testTag(spec.testTagId)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = spec.icon,
                                    contentDescription = spec.englishSubtitle,
                                    tint = if (isSelected) Color.White else spec.accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (wingClashCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isSelected) Color.White.copy(alpha = 0.22f) else CrimsonAbsent.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = "⚠ $wingClashCount",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isSelected) Color.White else CrimsonAbsent,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "0 Clashes",
                                        tint = if (isSelected) Color.White.copy(alpha = 0.9f) else EmeraldPresent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Text(
                                text = spec.hindiTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${spec.classRange} • ${scheduledClassesCount} कक्षा",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) Color.White.copy(alpha = 0.88f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Cross-Wing Validation Status Strip
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (clashSummary.crossWingClashCount > 0) {
                    CrimsonAbsent.copy(alpha = 0.10f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SyncAlt,
                        contentDescription = null,
                        tint = if (clashSummary.crossWingClashCount > 0) CrimsonAbsent else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (clashSummary.crossWingClashCount > 0) {
                            "चेतावनी: ${clashSummary.crossWingClashCount} Cross-Wing शिक्षक टकराव मिले — लाल सेल पर टैप करके तुरंत 0-Clash Swap करें।"
                        } else if (selectedWing != null) {
                            "${selectedWing.hindiLabel} सक्रिय • अन्य 4 विंग के सभी शिक्षक पीरियड स्वचालित रूप से लॉक हैं (Global 0-Clash Guard)।"
                        } else {
                            "सभी 5 विंग का एकीकृत दृश्य • किसी भी शिक्षक को किसी भी विंग में आवंटित करें (Global 0-Clash Guard सक्रिय)।"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (clashSummary.crossWingClashCount > 0) CrimsonAbsent else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (clashSummary.crossWingClashCount > 0) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }

            // 1-Tap Wing-Scoped Auto-Arrange Button for authorized editors
            if (canEditTimetable) {
                Button(
                    onClick = onAutoArrangeSelectedWing,
                    enabled = !isBusy && selectedWingMappingsCount > 0,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("tt_quick_auto_arrange_wing_btn")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = selectedWing?.let {
                            "0-Clash Auto-Arrange: ${it.englishLabel} ($selectedWingMappingsCount आवंटन)"
                        } ?: "सभी 5 विंग Auto-Arrange ($selectedWingMappingsCount आवंटन)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
