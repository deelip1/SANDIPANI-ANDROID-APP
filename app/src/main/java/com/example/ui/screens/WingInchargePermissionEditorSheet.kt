package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.SchoolWing
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.WingAccessLevel
import com.example.data.model.WingAccessStatus
import com.example.data.model.WingModuleAction
import com.example.data.model.WingModuleKey
import com.example.data.model.WingModulePermissionSet
import com.example.data.model.WingReportScope
import com.example.util.WingPermissionEngine

/**
 * Full-featured modal dialog for creating or editing a Wing In-charge custom permission grant.
 * Guarantees:
 * - Zero implicit permissions (all 9 actions per module default to OFF).
 * - Assigning a wing NEVER auto-selects its classes; Admin explicitly picks class-sections.
 * - VIEWER_ONLY and REPORT_ONLY disable write toggles and strip writes before save.
 * - Cross-wing consolidated reports are configured separately and NEVER expose student profiles.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WingInchargePermissionEditorSheet(
    existingGrant: TeacherPermissionGrant?,
    candidates: List<WingCandidateUser>,
    availableSectionsByClass: Map<String, List<String>>,
    onDismiss: () -> Unit,
    onSave: (
        targetUid: String,
        targetUserId: String,
        targetName: String,
        targetEmail: String,
        accessLevel: WingAccessLevel,
        accessStatus: WingAccessStatus,
        assignedWings: List<SchoolWing>,
        allowedClassSections: List<String>,
        modulePermissions: Map<WingModuleKey, WingModulePermissionSet>,
        reportScopes: Set<WingReportScope>,
        crossWingReportWings: List<SchoolWing>,
        crossWingReportModules: Set<WingModuleKey>,
        startDateIso: String,
        expiryDateIso: String,
        reason: String
    ) -> Unit
) {
    var selectedCandidate by remember {
        mutableStateOf(
            if (existingGrant != null) {
                WingCandidateUser(
                    uid = existingGrant.teacherUid,
                    userId = existingGrant.teacherUserId,
                    name = existingGrant.teacherName,
                    email = existingGrant.teacherEmail,
                    currentRole = com.example.data.model.StaffRole.WING_INCHARGE
                )
            } else {
                candidates.firstOrNull()
            }
        )
    }
    var userDropdownExpanded by remember { mutableStateOf(false) }

    var accessLevel by remember {
        mutableStateOf(existingGrant?.wingLevelEnum ?: WingAccessLevel.VIEWER_ONLY)
    }
    var accessStatus by remember {
        mutableStateOf(
            if (existingGrant?.wingAccessEnabled == true) existingGrant.wingStatusEnum
            else WingAccessStatus.ACTIVE
        )
    }
    var selectedWings by remember {
        mutableStateOf(existingGrant?.assignedWingEnums?.toSet() ?: emptySet())
    }
    var selectedClassSections by remember {
        mutableStateOf(existingGrant?.wingAllowedClassSections?.toSet() ?: emptySet())
    }
    var modulePermissions by remember {
        mutableStateOf(
            WingModuleKey.entries.associateWith { mod ->
                existingGrant?.modulePermissionSet(mod) ?: WingModulePermissionSet.ALL_OFF
            }
        )
    }
    var reportScopes by remember {
        mutableStateOf(
            existingGrant?.reportScopeEnums ?: setOf(WingReportScope.SELECTED_CLASSES)
        )
    }
    var crossWingReportWings by remember {
        mutableStateOf(existingGrant?.crossWingReportWingEnums?.toSet() ?: emptySet())
    }
    var crossWingReportModules by remember {
        mutableStateOf(
            existingGrant?.wingCrossWingReportModules
                ?.mapNotNull { WingModuleKey.safeValueOf(it) }
                ?.filter { it.isReportModule }
                ?.toSet()
                ?: emptySet()
        )
    }
    var startDateIso by remember { mutableStateOf(existingGrant?.wingStartDateIso.orEmpty()) }
    var expiryDateIso by remember { mutableStateOf(existingGrant?.wingExpiryDateIso.orEmpty()) }
    var reason by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val writesLockedOut = accessLevel == WingAccessLevel.VIEWER_ONLY || accessLevel == WingAccessLevel.REPORT_ONLY

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 720.dp),
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Dialog Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (existingGrant == null) "विंग प्रभारी असाइन करें" else "विंग प्रभारी अनुमतियाँ बदलें",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Granular Wing, Class, Section, Module & Report Controls",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                HorizontalDivider()

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. User Selection
                    Text("1. शिक्षक / उपयोगकर्ता चुनें (Select User)", fontWeight = FontWeight.Bold)
                    if (existingGrant != null) {
                        OutlinedTextField(
                            value = "${existingGrant.teacherName} (${existingGrant.teacherEmail})",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("चयनित उपयोगकर्ता") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (candidates.isEmpty()) {
                        Text(
                            "कोई उपलब्ध स्वीकृत शिक्षक/स्टाफ खाता नहीं मिला।",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        ExposedDropdownMenuBox(
                            expanded = userDropdownExpanded,
                            onExpandedChange = { userDropdownExpanded = !userDropdownExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedCandidate?.let { "${it.name} (${it.currentRole.hindiLabel})" } ?: "",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("मौजूदा शिक्षक / स्टाफ चुनें") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = userDropdownExpanded) },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth()
                                    .testTag("wing_editor_user_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = userDropdownExpanded,
                                onDismissRequest = { userDropdownExpanded = false }
                            ) {
                                candidates.forEach { cand ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(cand.name, fontWeight = FontWeight.Medium)
                                                Text(
                                                    "${cand.email} • ${cand.currentRole.englishLabel}",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        },
                                        onClick = {
                                            selectedCandidate = cand
                                            userDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 2. Access Level
                    Text("2. पहुँच स्तर चुनें (Access Level)", fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WingAccessLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = accessLevel == lvl,
                                onClick = {
                                    accessLevel = lvl
                                    if (lvl == WingAccessLevel.VIEWER_ONLY || lvl == WingAccessLevel.REPORT_ONLY) {
                                        modulePermissions = WingModuleKey.entries.associateWith { m ->
                                            WingPermissionEngine.sanitizeModulePermissions(lvl, modulePermissions)[m]
                                                ?: WingModulePermissionSet.ALL_OFF
                                        }
                                    }
                                },
                                label = { Text(lvl.hindiLabel, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("wing_level_chip_${lvl.name}")
                            )
                        }
                    }

                    // Status selector
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("स्थिति:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        listOf(WingAccessStatus.ACTIVE, WingAccessStatus.SUSPENDED, WingAccessStatus.REVOKED).forEach { st ->
                            FilterChip(
                                selected = accessStatus == st,
                                onClick = { accessStatus = st },
                                label = { Text(st.hindiLabel, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("wing_status_chip_${st.name}")
                            )
                        }
                    }

                    // 3. Wings
                    Text("3. विंग चुनें (Select One or More Wings)", fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SchoolWing.entries.forEach { wing ->
                            val isSelected = wing in selectedWings
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    val updated = if (isSelected) selectedWings - wing else selectedWings + wing
                                    selectedWings = updated
                                    // Drop class-sections belonging to unselected wings
                                    selectedClassSections = selectedClassSections.filter { key ->
                                        val cls = key.substringBefore("_")
                                        updated.any { w -> w.containsClass(cls) }
                                    }.toSet()
                                },
                                label = { Text(wing.englishLabel, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("wing_select_chip_${wing.name}")
                            )
                        }
                    }

                    // 4. Explicit Class & Section Selection (NEVER auto-selects all classes!)
                    Text("4. विशिष्ट कक्षा व सेक्शन चुनें (Explicit Classes & Sections)", fontWeight = FontWeight.Bold)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                                Text(
                                    "केवल नीचे टिक किए गए कक्षा-सेक्शन ही खुलेंगे। विंग चुनने से सभी कक्षाएँ स्वतः नहीं जुड़तीं।",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            if (selectedWings.isEmpty()) {
                                Text(
                                    "पहले ऊपर कम से कम एक विंग चुनें।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                selectedWings.forEach { wing ->
                                    Text(
                                        wing.hindiLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        wing.classes.forEach { cls ->
                                            val sections = availableSectionsByClass[cls] ?: listOf("A", "B")
                                            sections.forEach { sec ->
                                                val key = TeacherPermissionGrant.normalizeClassSectionKey(cls, sec)
                                                val chosen = key in selectedClassSections
                                                FilterChip(
                                                    selected = chosen,
                                                    onClick = {
                                                        selectedClassSections = if (chosen) {
                                                            selectedClassSections - key
                                                        } else {
                                                            selectedClassSections + key
                                                        }
                                                    },
                                                    label = { Text("$cls-$sec", style = MaterialTheme.typography.labelSmall) },
                                                    modifier = Modifier.testTag("wing_class_chip_$key")
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                        }
                    }

                    // 5. Module-Wise Granular 9-Action Permissions
                    Text("5. मॉड्यूल-वार अनुमतियाँ (All Actions Default OFF)", fontWeight = FontWeight.Bold)
                    if (writesLockedOut) {
                        Text(
                            text = if (accessLevel == WingAccessLevel.VIEWER_ONLY) {
                                "Viewer Only मोड सक्रिय है: Add/Edit/Delete/Submit/Approve/Reject स्वतः बंद हैं।"
                            } else {
                                "Report-Only मोड सक्रिय है: केवल रिपोर्ट मॉड्यूल के View / Download / PDF विकल्प चालू किए जा सकते हैं।"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    WingModuleKey.entries.forEach { mod ->
                        val modBlockedByReportOnly = accessLevel == WingAccessLevel.REPORT_ONLY && !mod.isReportModule
                        val currentSet = modulePermissions[mod] ?: WingModulePermissionSet.ALL_OFF
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (currentSet.hasAnyPermission) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                }
                            )
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${mod.hindiLabel} (${mod.englishLabel})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (!modBlockedByReportOnly) {
                                        Row {
                                            TextButton(onClick = {
                                                modulePermissions = modulePermissions + (mod to WingModulePermissionSet.VIEW_ONLY)
                                            }) { Text("View", style = MaterialTheme.typography.labelSmall) }
                                            if (mod.isReportModule) {
                                                TextButton(onClick = {
                                                    modulePermissions = modulePermissions + (mod to WingModulePermissionSet.REPORT_VIEW_AND_PDF)
                                                }) { Text("Report+PDF", style = MaterialTheme.typography.labelSmall) }
                                            }
                                            TextButton(onClick = {
                                                modulePermissions = modulePermissions + (mod to WingModulePermissionSet.ALL_OFF)
                                            }) { Text("Clear", style = MaterialTheme.typography.labelSmall) }
                                        }
                                    }
                                }
                                if (modBlockedByReportOnly) {
                                    Text(
                                        "Report-Only स्तर में निष्क्रिय",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        WingModuleAction.entries.forEach { action ->
                                            val disabled = writesLockedOut && action.isWriteAction
                                            val checked = !disabled && currentSet.allows(action)
                                            FilterChip(
                                                selected = checked,
                                                enabled = !disabled,
                                                onClick = {
                                                    val updated = currentSet.withAction(action, !checked)
                                                    modulePermissions = modulePermissions + (mod to updated)
                                                },
                                                label = { Text(action.englishLabel, style = MaterialTheme.typography.labelSmall) },
                                                modifier = Modifier.testTag("wing_mod_${mod.name}_${action.name}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 6. Wing & Cross-Wing Report Scopes
                    Text("6. रिपोर्ट दायरा व क्रॉस-विंग समेकित रिपोर्ट (Report Scopes)", fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WingReportScope.entries.forEach { scope ->
                            val chosen = scope in reportScopes
                            FilterChip(
                                selected = chosen,
                                onClick = {
                                    reportScopes = if (chosen) reportScopes - scope else reportScopes + scope
                                },
                                label = { Text(scope.hindiLabel, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("wing_report_scope_${scope.name}")
                            )
                        }
                    }

                    if (WingReportScope.CROSS_WING_CONSOLIDATED in reportScopes) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    "क्रॉस-विंग समेकित रिपोर्ट (केवल सारांश — कोई छात्र प्रोफ़ाइल या एडिट नहीं)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Text("किन अन्य विंग्स की समेकित रिपोर्ट दिखें:", style = MaterialTheme.typography.labelSmall)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    SchoolWing.entries.forEach { wing ->
                                        val chosen = wing in crossWingReportWings
                                        FilterChip(
                                            selected = chosen,
                                            onClick = {
                                                crossWingReportWings = if (chosen) crossWingReportWings - wing else crossWingReportWings + wing
                                            },
                                            label = { Text(wing.englishLabel, style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.testTag("wing_cross_wing_${wing.name}")
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("क्रॉस-विंग रिपोर्ट मॉड्यूल:", style = MaterialTheme.typography.labelSmall)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    WingModuleKey.entries.filter { it.isReportModule }.forEach { rMod ->
                                        val chosen = rMod in crossWingReportModules
                                        FilterChip(
                                            selected = chosen,
                                            onClick = {
                                                crossWingReportModules = if (chosen) crossWingReportModules - rMod else crossWingReportModules + rMod
                                            },
                                            label = { Text(rMod.englishLabel, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 7. Start Date, Expiry Date & Reason
                    Text("7. अवधि व कारण (Schedule & Audit Reason)", fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = startDateIso,
                            onValueChange = { startDateIso = it.trim().take(10) },
                            label = { Text("प्रारंभ तिथि (YYYY-MM-DD)") },
                            placeholder = { Text("2026-07-01") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wing_start_date_input")
                        )
                        OutlinedTextField(
                            value = expiryDateIso,
                            onValueChange = { expiryDateIso = it.trim().take(10) },
                            label = { Text("समाप्ति तिथि (YYYY-MM-DD)") },
                            placeholder = { Text("2027-03-31") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wing_expiry_date_input")
                        )
                    }

                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(250) },
                        label = { Text("परिवर्तन का कारण (Audit Reason)") },
                        placeholder = { Text("उदा. प्राइमरी विंग कक्षा 1-A व 1-B के लिए Viewer Only पहुँच") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wing_reason_input")
                    )

                    validationError?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss) { Text("रद्द करें") }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = {
                            val target = selectedCandidate
                            if (target == null) {
                                validationError = "कृपया एक शिक्षक या उपयोगकर्ता चुनें।"
                                return@Button
                            }
                            if (accessStatus == WingAccessStatus.ACTIVE && selectedWings.isEmpty()) {
                                validationError = "कम से कम एक विंग चुनें।"
                                return@Button
                            }
                            validationError = null
                            onSave(
                                target.uid,
                                target.userId,
                                target.name,
                                target.email,
                                accessLevel,
                                accessStatus,
                                selectedWings.toList(),
                                selectedClassSections.toList(),
                                modulePermissions,
                                reportScopes,
                                crossWingReportWings.toList(),
                                crossWingReportModules,
                                startDateIso,
                                expiryDateIso,
                                reason.ifBlank { "Updated Wing In-charge custom permissions" }
                            )
                        },
                        modifier = Modifier.testTag("wing_editor_save_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("अनुमतियाँ सेव करें")
                    }
                }
            }
        }
    }
}
