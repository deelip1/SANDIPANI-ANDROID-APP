package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppUserManualCatalog
import com.example.data.model.ManualModuleAction
import com.example.data.model.ManualRoleFilter
import com.example.data.model.StaffRole
import com.example.data.model.UserManualModule
import com.example.util.ManualLanguageMode
import com.example.util.UserManualPreferenceStore
import kotlinx.coroutines.launch

/**
 * Interactive Bilingual (Hindi & English) User Manual Screen.
 * Shown automatically on each user's first login and reopenable anytime from the top header
 * or dashboard so Principals, imported Teachers, Transport Crew, and Parents can learn every module.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppUserManualScreen(
    effectiveRole: StaffRole,
    userDisplayName: String,
    isFirstLoginPrompt: Boolean,
    onClose: () -> Unit,
    onQuickJumpToModule: (ManualModuleAction) -> Unit = {}
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedLanguage by UserManualPreferenceStore.observePreferredLanguage(context)
        .collectAsState(initial = ManualLanguageMode.BILINGUAL)

    var selectedLanguage by remember(savedLanguage) { mutableStateOf(savedLanguage) }
    var selectedRoleFilter by remember(effectiveRole) {
        mutableStateOf(ManualRoleFilter.defaultForRole(effectiveRole))
    }
    var searchQuery by remember { mutableStateOf("") }
    val expandedStateMap = remember { mutableStateMapOf<String, Boolean>() }

    val filteredModules = remember(selectedRoleFilter, searchQuery) {
        AppUserManualCatalog.filterModules(selectedRoleFilter, searchQuery)
    }

    LaunchedEffect(filteredModules) {
        if (expandedStateMap.isEmpty() && filteredModules.isNotEmpty()) {
            expandedStateMap[filteredModules.first().id] = true
            filteredModules.getOrNull(1)?.let { expandedStateMap[it.id] = true }
        }
    }

    fun selectLanguage(mode: ManualLanguageMode) {
        selectedLanguage = mode
        scope.launch {
            runCatching { UserManualPreferenceStore.savePreferredLanguage(context, mode) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = when (selectedLanguage) {
                                ManualLanguageMode.HINDI -> "ऐप उपयोग गाइड (User Manual)"
                                ManualLanguageMode.ENGLISH -> "App User Manual"
                                ManualLanguageMode.BILINGUAL -> "ऐप उपयोग गाइड • User Manual"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (selectedLanguage) {
                                ManualLanguageMode.HINDI -> "सांदीपनि विद्यालय शाजापुर • सभी मॉड्यूल मार्गदर्शन"
                                ManualLanguageMode.ENGLISH -> "Sandipani Vidyalaya Shajapur • Step-by-Step Guide"
                                ManualLanguageMode.BILINGUAL -> "हिन्दी + English • कभी भी दोबारा खोलें"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("user_manual_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "वापस जाएं (Back)"
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (isFirstLoginPrompt) {
                Surface(
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Button(
                            onClick = onClose,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("user_manual_start_app_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when (selectedLanguage) {
                                    ManualLanguageMode.HINDI -> "समझ गया — ऐप का उपयोग शुरू करें"
                                    ManualLanguageMode.ENGLISH -> "Got It — Start Using the App"
                                    ManualLanguageMode.BILINGUAL -> "समझ गया — ऐप शुरू करें (Start App)"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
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
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Welcome / Context Hero Card
                item {
                    ManualWelcomeHeroCard(
                        userDisplayName = userDisplayName,
                        effectiveRole = effectiveRole,
                        isFirstLoginPrompt = isFirstLoginPrompt,
                        languageMode = selectedLanguage
                    )
                }

                // Language Mode Selector (Bilingual / Hindi / English)
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Translate,
                                    contentDescription = "भाषा चुनें (Choose Language)",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "भाषा चुनें / Choose Manual Language",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ManualLanguageMode.entries.forEach { mode ->
                                    val selected = selectedLanguage == mode
                                    FilterChip(
                                        selected = selected,
                                        onClick = { selectLanguage(mode) },
                                        label = {
                                            Text(
                                                text = mode.hindiLabel,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("manual_lang_${mode.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }

                // Search Bar (Hindi & English)
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = when (selectedLanguage) {
                                    ManualLanguageMode.HINDI -> "मॉड्यूल खोजें (जैसे उपस्थिति, पीरियड, PDF, बस)..."
                                    ManualLanguageMode.ENGLISH -> "Search modules (Attendance, Period, PDF, Bus)..."
                                    ManualLanguageMode.BILINGUAL -> "खोजें / Search (उपस्थिति, Period, PDF, Bus...)"
                                }
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "खोजें") },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.testTag("manual_clear_search_btn")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "खोज साफ़ करें")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_manual_search_input")
                    )
                }

                // Role Filter Chips
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(ManualRoleFilter.entries) { roleFilter ->
                            FilterChip(
                                selected = selectedRoleFilter == roleFilter,
                                onClick = { selectedRoleFilter = roleFilter },
                                label = {
                                    Text(
                                        text = when (selectedLanguage) {
                                            ManualLanguageMode.HINDI -> roleFilter.hindiLabel
                                            ManualLanguageMode.ENGLISH -> roleFilter.englishLabel
                                            ManualLanguageMode.BILINGUAL -> "${roleFilter.hindiLabel} (${roleFilter.englishLabel})"
                                        }
                                    )
                                },
                                modifier = Modifier.testTag("manual_role_${roleFilter.name.lowercase()}")
                            )
                        }
                    }
                }

                // Count + Expand All / Collapse All Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (selectedLanguage) {
                                ManualLanguageMode.HINDI -> "कुल ${filteredModules.size} मॉड्यूल गाइड"
                                ManualLanguageMode.ENGLISH -> "${filteredModules.size} Module Guides"
                                ManualLanguageMode.BILINGUAL -> "${filteredModules.size} मॉड्यूल गाइड • Module Guides"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val shouldExpand = filteredModules.any { expandedStateMap[it.id] != true }
                                    filteredModules.forEach { expandedStateMap[it.id] = shouldExpand }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("manual_toggle_expand_all_btn")
                            ) {
                                val allOpen = filteredModules.isNotEmpty() && filteredModules.all { expandedStateMap[it.id] == true }
                                Text(
                                    text = if (allOpen) "सभी बंद करें / Collapse" else "सभी खोलें / Expand",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                // Expandable Step-by-Step Module Cards
                items(filteredModules, key = { it.id }) { module ->
                    val expanded = expandedStateMap[module.id] == true
                    UserManualModuleCard(
                        module = module,
                        languageMode = selectedLanguage,
                        expanded = expanded,
                        onToggleExpand = { expandedStateMap[module.id] = !expanded },
                        onQuickJump = module.quickAction?.let { action ->
                            { onQuickJumpToModule(action) }
                        }
                    )
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun ManualWelcomeHeroCard(
    userDisplayName: String,
    effectiveRole: StaffRole,
    isFirstLoginPrompt: Boolean,
    languageMode: ManualLanguageMode
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("user_manual_hero_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.tertiary
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isFirstLoginPrompt) {
                                when (languageMode) {
                                    ManualLanguageMode.HINDI -> "स्वागत है, ${userDisplayName.ifBlank { "सदस्य" }}!"
                                    ManualLanguageMode.ENGLISH -> "Welcome, ${userDisplayName.ifBlank { "Member" }}!"
                                    ManualLanguageMode.BILINGUAL -> "स्वागत है / Welcome, ${userDisplayName.ifBlank { "सदस्य" }}!"
                                }
                            } else {
                                when (languageMode) {
                                    ManualLanguageMode.HINDI -> "सम्पूर्ण ऐप उपयोग पुस्तिका"
                                    ManualLanguageMode.ENGLISH -> "Complete App User Guide"
                                    ManualLanguageMode.BILINGUAL -> "सम्पूर्ण ऐप उपयोग पुस्तिका • User Guide"
                                }
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "भूमिका / Role: ${effectiveRole.hindiLabel} (${effectiveRole.englishLabel})",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }

                if (languageMode != ManualLanguageMode.ENGLISH) {
                    Text(
                        text = if (isFirstLoginPrompt) {
                            "आपके पहले लॉगिन पर यह त्वरित गाइड खोला गया है। नीचे किसी भी मॉड्यूल पर टैप कर आसान चरण देखें। आप इसे ऊपर गाइड आइकन से कभी भी दोबारा खोल सकते हैं।"
                        } else {
                            "किसी भी मॉड्यूल (छात्र, उपस्थिति, समय-सारणी, दक्षता, PDF रिपोर्ट, बस) को सरलता से उपयोग करने के लिए नीचे चरण-दर-चरण निर्देश पढ़ें।"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.95f)
                    )
                }
                if (languageMode != ManualLanguageMode.HINDI) {
                    Text(
                        text = if (isFirstLoginPrompt) {
                            "This quick guide opens on your first login to help you get started smoothly. Tap any module below for step-by-step instructions, and reopen it anytime from the top Book icon."
                        } else {
                            "Tap any module card below for clear step-by-step guidance on Students, Attendance, Timetable, Dakshata Exams, PDF Reports, and Transport."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
        }
    }
}

@Composable
private fun UserManualModuleCard(
    module: UserManualModule,
    languageMode: ManualLanguageMode,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onQuickJump: (() -> Unit)?
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (expanded) 2.5.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("manual_module_card_${module.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${module.order}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (languageMode != ManualLanguageMode.ENGLISH) {
                        Text(
                            text = module.titleHi,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (languageMode != ManualLanguageMode.HINDI) {
                        Text(
                            text = module.titleEn,
                            style = if (languageMode == ManualLanguageMode.ENGLISH) {
                                MaterialTheme.typography.titleSmall
                            } else {
                                MaterialTheme.typography.labelMedium
                            },
                            fontWeight = FontWeight.SemiBold,
                            color = if (languageMode == ManualLanguageMode.ENGLISH) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                    if (languageMode != ManualLanguageMode.ENGLISH) {
                        Text(
                            text = module.summaryHi,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (expanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (languageMode != ManualLanguageMode.HINDI) {
                        Text(
                            text = module.summaryEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f),
                            maxLines = if (expanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "बंद करें (Collapse)" else "खोलें (Expand)",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    module.steps.forEachIndexed { idx, step ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (languageMode != ManualLanguageMode.ENGLISH) {
                                    Text(
                                        text = step.hindiText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (languageMode != ManualLanguageMode.HINDI) {
                                    Text(
                                        text = step.englishText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (languageMode == ManualLanguageMode.ENGLISH) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Helpful Pro Tip Strip
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = "उपयोगी सुझाव (Tip)",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(18.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (languageMode != ManualLanguageMode.ENGLISH) {
                                    Text(
                                        text = "सुझाव: ${module.tipHi}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                                if (languageMode != ManualLanguageMode.HINDI) {
                                    Text(
                                        text = "Tip: ${module.tipEn}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }
                    }

                    if (onQuickJump != null && (module.quickActionLabelHi.isNotBlank() || module.quickActionLabelEn.isNotBlank())) {
                        OutlinedButton(
                            onClick = onQuickJump,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_jump_${module.id}")
                        ) {
                            Text(
                                text = when (languageMode) {
                                    ManualLanguageMode.HINDI -> module.quickActionLabelHi
                                    ManualLanguageMode.ENGLISH -> module.quickActionLabelEn
                                    ManualLanguageMode.BILINGUAL -> "${module.quickActionLabelHi} (${module.quickActionLabelEn})"
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
