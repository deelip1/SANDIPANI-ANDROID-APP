package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRecord
import com.example.data.model.Student
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import com.example.util.BirthdayCelebrant
import com.example.util.BirthdayCelebrantCategory
import com.example.util.BirthdayHelper
import com.example.util.BirthdayMessageLanguage
import com.example.util.BirthdayPosterGenerator
import com.example.util.BirthdayPosterLayout
import com.example.util.BirthdayPosterTheme
import com.example.util.ExportedArtifact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class BirthdayAudienceFilter(val label: String) {
    ALL("सभी (All)"),
    STUDENTS("विद्यार्थी (Students)"),
    TEACHERS("शिक्षक (Teachers)"),
    STAFF("स्टाफ (Staff)")
}

private enum class BirthdayTimeFilter(val label: String) {
    ALL("सभी (All)"),
    TODAY("आज (Today)"),
    THIS_WEEK("इस सप्ताह (Week)"),
    THIS_MONTH("इस माह (Month)"),
    UPCOMING("आगामी (Upcoming)")
}

/**
 * Dedicated Birthday Wishes Tab supporting:
 * - Separate Students vs Teachers/Staff/Other Users filtering
 * - Pre-written Hindi, English, and Bilingual messages with 3 selectable templates
 * - Optional Birthday Poster generation (with official school logos) + live preview & Share/Save
 * - Dismissible birthday notifications (individual cards + banner/system notification)
 * - Directory search to wish any student or staff user anytime
 */
@Composable
fun BirthdayWishesScreen(
    celebrants: List<BirthdayCelebrant>,
    allStudents: List<Student>,
    allStaffProfiles: List<StaffProfile>,
    allStaffRecords: List<StaffRecord>,
    schoolName: String,
    onSendDirectWhatsAppText: (BirthdayCelebrant, String) -> Unit,
    onShareTextToGroup: (BirthdayCelebrant, String) -> Unit,
    onSavePosterToDevice: (ExportedArtifact) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val safeSchool = schoolName.ifBlank { SCHOOL_FULL_NAME_HI }

    var selectedLanguage by remember { mutableStateOf(BirthdayMessageLanguage.BILINGUAL) }
    var selectedTemplateIdx by remember { mutableIntStateOf(0) }
    var selectedPosterTheme by remember { mutableStateOf(BirthdayPosterTheme.ELEGANT_SCHOOL) }
    var selectedPosterLayout by remember { mutableStateOf(BirthdayPosterLayout.PORTRAIT) }
    var includePosterByDefault by remember { mutableStateOf(false) }
    var autoRemindersEnabled by remember { mutableStateOf(BirthdayHelper.areAutoRemindersEnabled(context)) }
    var audienceFilter by remember { mutableStateOf(BirthdayAudienceFilter.ALL) }
    var timeFilter by remember { mutableStateOf(BirthdayTimeFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var dismissedIds by remember { mutableStateOf(BirthdayHelper.getDismissedCelebrantIdsToday(context)) }
    var approvedPosterIds by remember { mutableStateOf(BirthdayHelper.getApprovedPosterIdsToday(context)) }
    var showDismissed by remember { mutableStateOf(false) }

    // Poster preview & generation state
    var isGeneratingPoster by remember { mutableStateOf(false) }
    var previewPosterData by remember { mutableStateOf<Triple<BirthdayCelebrant, ExportedArtifact, String>?>(null) }

    // Custom message editor dialog state
    var editingCelebrant by remember { mutableStateOf<BirthdayCelebrant?>(null) }

    val currentMonthOneBased = remember { java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1 }
    val todayCount = remember(celebrants) { celebrants.count { it.isToday } }
    val studentBirthdayCount = remember(celebrants) { celebrants.count { it.category == BirthdayCelebrantCategory.STUDENT } }
    val teacherBirthdayCount = remember(celebrants) { celebrants.count { it.category == BirthdayCelebrantCategory.TEACHER } }
    val staffBirthdayCount = remember(celebrants) { celebrants.count { it.category == BirthdayCelebrantCategory.STAFF } }

    val filteredCelebrants = remember(celebrants, audienceFilter, timeFilter, dismissedIds, showDismissed, currentMonthOneBased) {
        celebrants.filter { person ->
            val passDismiss = showDismissed || person.id !in dismissedIds
            val passAudience = when (audienceFilter) {
                BirthdayAudienceFilter.ALL -> true
                BirthdayAudienceFilter.STUDENTS -> person.category == BirthdayCelebrantCategory.STUDENT
                BirthdayAudienceFilter.TEACHERS -> person.category == BirthdayCelebrantCategory.TEACHER
                BirthdayAudienceFilter.STAFF -> person.category == BirthdayCelebrantCategory.STAFF
            }
            val passTime = when (timeFilter) {
                BirthdayTimeFilter.ALL -> true
                BirthdayTimeFilter.TODAY -> person.isToday
                BirthdayTimeFilter.THIS_WEEK -> person.daysUntil in 0..7
                BirthdayTimeFilter.THIS_MONTH -> person.birthMonthOneBased == currentMonthOneBased
                BirthdayTimeFilter.UPCOMING -> person.daysUntil in 1..31
            }
            passDismiss && passAudience && passTime
        }
    }

    // Optional directory search so users can wish ANY student or staff user anytime
    val searchResults = remember(searchQuery, allStudents, allStaffProfiles, allStaffRecords) {
        val q = searchQuery.trim().lowercase()
        if (q.length < 2) {
            emptyList()
        } else {
            val matchedStudents = allStudents
                .asSequence()
                .filter {
                    it.name.lowercase().contains(q) ||
                        it.className.lowercase().contains(q) ||
                        it.mobileNumber.contains(q)
                }
                .take(12)
                .map { BirthdayHelper.fromStudent(it) }
                .toList()
            val matchedStaff = allStaffProfiles
                .asSequence()
                .filter {
                    it.displayName.lowercase().contains(q) ||
                        it.email.lowercase().contains(q) ||
                        it.designation.lowercase().contains(q)
                }
                .take(8)
                .map { BirthdayHelper.fromStaffProfile(it) }
                .toList()
            val seenNames = matchedStaff.map { it.name.lowercase() }.toMutableSet()
            val matchedRecords = allStaffRecords
                .asSequence()
                .filter {
                    (it.fullName.lowercase().contains(q) ||
                        it.designation.lowercase().contains(q) ||
                        it.mobileNumber.contains(q)) &&
                        it.fullName.lowercase() !in seenNames
                }
                .take(8)
                .map { BirthdayHelper.fromStaffRecord(it) }
                .toList()
            (matchedStudents + matchedStaff + matchedRecords).take(20)
        }
    }

    fun triggerPosterCreation(
        person: BirthdayCelebrant,
        wishText: String,
        shareDirectlyToWhatsApp: Boolean = false,
        themeOverride: BirthdayPosterTheme = selectedPosterTheme,
        layoutOverride: BirthdayPosterLayout = selectedPosterLayout
    ) {
        if (isGeneratingPoster) return
        isGeneratingPoster = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                BirthdayPosterGenerator.generatePoster(
                    context = context,
                    celebrant = person,
                    wishMessage = wishText,
                    schoolName = safeSchool,
                    language = selectedLanguage,
                    theme = themeOverride,
                    layout = layoutOverride
                )
            }
            isGeneratingPoster = false
            result.onSuccess { artifact ->
                if (shareDirectlyToWhatsApp) {
                    BirthdayPosterGenerator.sharePosterArtifact(
                        context = context,
                        artifact = artifact,
                        wishMessage = wishText,
                        preferWhatsApp = true
                    ).onFailure { err ->
                        onShowMessage(err.localizedMessage ?: "पोस्टर शेयर नहीं हो सका।")
                    }
                } else {
                    previewPosterData = Triple(person, artifact, wishText)
                }
            }.onFailure { err ->
                onShowMessage(err.localizedMessage ?: "जन्मदिन पोस्टर तैयार नहीं हो सका।")
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("birthday_wishes_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Official Branded Birthday Hub Hero Card
            item {
                ElevatedCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.size(54.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_school_logo),
                                    contentDescription = "Official School Crest",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(3.dp)
                                        .clip(CircleShape)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "🎂 जन्मदिन शुभकामना केंद्र (Birthday Hub)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "विद्यार्थी, शिक्षक व अन्य उपयोगकर्ताओं को हिंदी / English संदेश व वैकल्पिक पोस्टर भेजें",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BirthdayStatPill(
                                label = "आज",
                                value = "$todayCount",
                                modifier = Modifier.weight(1f)
                            )
                            BirthdayStatPill(
                                label = "विद्यार्थी",
                                value = "$studentBirthdayCount",
                                modifier = Modifier.weight(1f)
                            )
                            BirthdayStatPill(
                                label = "शिक्षक",
                                value = "$teacherBirthdayCount",
                                modifier = Modifier.weight(1f)
                            )
                            BirthdayStatPill(
                                label = "स्टाफ",
                                value = "$staffBirthdayCount",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Dismiss system notification quick bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    BirthdayHelper.dismissBirthdayBannerForToday(context)
                                    onShowMessage("आज का जन्मदिन नोटिफिकेशन खारिज किया गया (Notification Dismissed)।")
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("dismiss_all_birthday_notifications_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("नोटिफिकेशन खारिज करें (Dismiss Alert)", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // 2. Language, Pre-Written Message Template & Optional Poster Controls
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "संदेश भाषा व पूर्व-लिखित टेम्पलेट (Pre-Message Language)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(BirthdayMessageLanguage.entries) { lang ->
                                FilterChip(
                                    selected = selectedLanguage == lang,
                                    onClick = { selectedLanguage = lang },
                                    label = { Text(lang.hindiLabel) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("birthday_lang_${lang.name.lowercase()}")
                                )
                            }
                        }

                        val previewTemplates = BirthdayHelper.templatesForCategory(
                            when (audienceFilter) {
                                BirthdayAudienceFilter.TEACHERS -> BirthdayCelebrantCategory.TEACHER
                                BirthdayAudienceFilter.STAFF -> BirthdayCelebrantCategory.STAFF
                                else -> BirthdayCelebrantCategory.STUDENT
                            }
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(previewTemplates) { idx, tpl ->
                                FilterChip(
                                    selected = selectedTemplateIdx == idx,
                                    onClick = { selectedTemplateIdx = idx },
                                    label = {
                                        Text(
                                            if (selectedLanguage == BirthdayMessageLanguage.ENGLISH) {
                                                tpl.titleEnglish
                                            } else {
                                                tpl.titleHindi
                                            }
                                        )
                                    },
                                    modifier = Modifier.testTag("birthday_template_$idx")
                                )
                            }
                        }

                        HorizontalDivider()

                        // Poster Studio: 6 Design Styles + Portrait/Square Layout
                        Text(
                            text = "🎨 पोस्टर स्टूडियो स्टाइल (6 थीम्स • एकल स्कूल लोगो)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(BirthdayPosterTheme.entries) { theme ->
                                FilterChip(
                                    selected = selectedPosterTheme == theme,
                                    onClick = { selectedPosterTheme = theme },
                                    label = { Text(theme.labelHi, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("poster_theme_${theme.name.lowercase()}")
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BirthdayPosterLayout.entries.forEach { layoutOpt ->
                                FilterChip(
                                    selected = selectedPosterLayout == layoutOpt,
                                    onClick = { selectedPosterLayout = layoutOpt },
                                    label = { Text(layoutOpt.labelHi, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("poster_layout_${layoutOpt.name.lowercase()}")
                                )
                            }
                        }

                        HorizontalDivider()

                        // Optional Birthday Poster Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "वैकल्पिक जन्मदिन पोस्टर साथ भेजें (Optional Poster)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (includePosterByDefault) {
                                            "चालू: 'Wish' दबाने पर एकल आधिकारिक स्कूल लोगो सहित पोस्टर बनेगा"
                                        } else {
                                            "बंद: केवल टेक्स्ट संदेश जाएगा (किसी भी कार्ड से अलग से पोस्टर बना सकते हैं)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = includePosterByDefault,
                                onCheckedChange = { includePosterByDefault = it },
                                modifier = Modifier.testTag("birthday_optional_poster_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "स्वतः जन्मदिन रिमाइंडर नोटिफिकेशन (Auto Reminders)",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = autoRemindersEnabled,
                                onCheckedChange = { enabled ->
                                    autoRemindersEnabled = enabled
                                    BirthdayHelper.setAutoRemindersEnabled(context, enabled)
                                    onShowMessage(if (enabled) "जन्मदिन रिमाइंडर चालू किए गए।" else "जन्मदिन रिमाइंडर बंद किए गए।")
                                },
                                modifier = Modifier.testTag("birthday_reminders_switch")
                            )
                        }
                    }
                }
            }

            // 3. Audience & Time Filters + Search Any Student/User
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BirthdayAudienceFilter.entries) { filter ->
                            FilterChip(
                                selected = audienceFilter == filter,
                                onClick = { audienceFilter = filter },
                                label = { Text(filter.label) },
                                modifier = Modifier.testTag("birthday_audience_${filter.name.lowercase()}")
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BirthdayTimeFilter.entries) { filter ->
                            FilterChip(
                                selected = timeFilter == filter,
                                onClick = { timeFilter = filter },
                                label = { Text(filter.label) }
                            )
                        }
                        if (dismissedIds.isNotEmpty()) {
                            item {
                                FilterChip(
                                    selected = showDismissed,
                                    onClick = { showDismissed = !showDismissed },
                                    label = {
                                        Text(
                                            if (showDismissed) "खारिज किए छिपाएं"
                                            else "खारिज किए दिखाएं (${dismissedIds.size})"
                                        )
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("किसी भी विद्यार्थी या शिक्षक को खोजें (Search Any User to Wish)") },
                        leadingIcon = { Icon(Icons.Default.PersonSearch, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "खोज साफ़ करें")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("birthday_search_user_input")
                    )
                }
            }

            if (isGeneratingPoster) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Text(
                                text = "आधिकारिक स्कूल लोगो के साथ जन्मदिन पोस्टर तैयार हो रहा है...",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // 4. Search Results Section (when searching directory)
            if (searchQuery.trim().length >= 2) {
                item {
                    Text(
                        text = "खोज परिणाम (${searchResults.size}) — किसी को भी शुभकामना या पोस्टर भेजें",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (searchResults.isEmpty()) {
                    item {
                        Text(
                            text = "कोई विद्यार्थी या स्टाफ सदस्य नहीं मिला।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(searchResults, key = { "search_${it.id}" }) { person ->
                        val wishText = remember(person.id, selectedLanguage, selectedTemplateIdx, safeSchool) {
                            BirthdayHelper.buildBirthdayWishMessage(
                                celebrant = person,
                                schoolName = safeSchool,
                                language = selectedLanguage,
                                templateIndex = selectedTemplateIdx
                            )
                        }
                        BirthdayWishCelebrantCard(
                            person = person,
                            wishText = wishText,
                            includePosterByDefault = includePosterByDefault,
                            showDismissButton = false,
                            onSendWish = {
                                if (includePosterByDefault) {
                                    triggerPosterCreation(person, wishText, shareDirectlyToWhatsApp = true)
                                } else {
                                    onSendDirectWhatsAppText(person, wishText)
                                }
                            },
                            onShareGroup = {
                                if (includePosterByDefault) {
                                    triggerPosterCreation(person, wishText, shareDirectlyToWhatsApp = false)
                                } else {
                                    onShareTextToGroup(person, wishText)
                                }
                            },
                            onCreatePoster = { triggerPosterCreation(person, wishText, shareDirectlyToWhatsApp = false) },
                            onEditCustom = { editingCelebrant = person },
                            onCopy = {
                                clipboard.setText(AnnotatedString(wishText))
                                onShowMessage("जन्मदिन संदेश कॉपी हो गया (Message Copied)।")
                            },
                            onDismissCard = {}
                        )
                    }
                }
            } else {
                // 5. Today & Upcoming Celebrants List
                if (filteredCelebrants.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Cake,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "आज या आगामी 14 दिनों में कोई लंबित जन्मदिन नहीं है",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "आप ऊपर खोज बॉक्स में किसी भी विद्यार्थी या शिक्षक का नाम खोजकर हिंदी/English शुभकामना व जन्मदिन पोस्टर बना सकते हैं।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredCelebrants, key = { it.id }) { person ->
                        val wishText = remember(person.id, selectedLanguage, selectedTemplateIdx, safeSchool) {
                            BirthdayHelper.buildBirthdayWishMessage(
                                celebrant = person,
                                schoolName = safeSchool,
                                language = selectedLanguage,
                                templateIndex = selectedTemplateIdx
                            )
                        }
                        BirthdayWishCelebrantCard(
                            person = person,
                            wishText = wishText,
                            includePosterByDefault = includePosterByDefault,
                            showDismissButton = true,
                            onSendWish = {
                                if (includePosterByDefault) {
                                    triggerPosterCreation(person, wishText, shareDirectlyToWhatsApp = true)
                                } else {
                                    onSendDirectWhatsAppText(person, wishText)
                                }
                            },
                            onShareGroup = {
                                if (includePosterByDefault) {
                                    triggerPosterCreation(person, wishText, shareDirectlyToWhatsApp = false)
                                } else {
                                    onShareTextToGroup(person, wishText)
                                }
                            },
                            onCreatePoster = { triggerPosterCreation(person, wishText, shareDirectlyToWhatsApp = false) },
                            onEditCustom = { editingCelebrant = person },
                            onCopy = {
                                clipboard.setText(AnnotatedString(wishText))
                                onShowMessage("जन्मदिन संदेश कॉपी हो गया (Message Copied)।")
                            },
                            onDismissCard = {
                                dismissedIds = BirthdayHelper.dismissCelebrantForToday(context, person.id)
                                if (celebrants.filter { it.isToday }.all { it.id in dismissedIds }) {
                                    BirthdayHelper.cancelBirthdaySystemNotification(context)
                                }
                                onShowMessage("${person.name} का जन्मदिन अलर्ट आज के लिए खारिज किया गया।")
                            }
                        )
                    }
                }
            }
        }
    }

    // Custom Wish Editor Dialog (Hindi / English / Bilingual + Optional Poster)
    val editPerson = editingCelebrant
    if (editPerson != null) {
        CustomBirthdayWishDialog(
            person = editPerson,
            schoolName = safeSchool,
            initialLanguage = selectedLanguage,
            initialTemplateIdx = selectedTemplateIdx,
            onDismiss = { editingCelebrant = null },
            onSendText = { finalWish ->
                editingCelebrant = null
                onSendDirectWhatsAppText(editPerson, finalWish)
            },
            onCreatePoster = { finalWish ->
                editingCelebrant = null
                triggerPosterCreation(editPerson, finalWish, shareDirectlyToWhatsApp = false)
            }
        )
    }

    // Live Birthday Poster Preview Dialog (with Regenerate Design & Admin Approve Poster)
    val preview = previewPosterData
    if (preview != null) {
        val (person, artifact, wishText) = preview
        val isApproved = person.id in approvedPosterIds
        BirthdayPosterPreviewDialog(
            person = person,
            artifact = artifact,
            activeTheme = selectedPosterTheme,
            activeLayout = selectedPosterLayout,
            isApproved = isApproved,
            onDismiss = { previewPosterData = null },
            onRegenerateDesign = {
                val themes = BirthdayPosterTheme.entries
                val nextTheme = themes[(themes.indexOf(selectedPosterTheme) + 1) % themes.size]
                selectedPosterTheme = nextTheme
                triggerPosterCreation(
                    person = person,
                    wishText = wishText,
                    shareDirectlyToWhatsApp = false,
                    themeOverride = nextTheme,
                    layoutOverride = selectedPosterLayout
                )
            },
            onApprovePoster = {
                approvedPosterIds = BirthdayHelper.approvePosterForToday(context, person.id)
                onShowMessage("${person.name} का जन्मदिन पोस्टर शेयर करने हेतु स्वीकृत (Approved) किया गया।")
            },
            onShareWhatsApp = {
                BirthdayPosterGenerator.sharePosterArtifact(
                    context = context,
                    artifact = artifact,
                    wishMessage = wishText,
                    preferWhatsApp = true
                ).onFailure { err ->
                    onShowMessage(err.localizedMessage ?: "पोस्टर शेयर नहीं हो सका।")
                }
            },
            onShareAnyApp = {
                BirthdayPosterGenerator.sharePosterArtifact(
                    context = context,
                    artifact = artifact,
                    wishMessage = wishText,
                    preferWhatsApp = false
                ).onFailure { err ->
                    onShowMessage(err.localizedMessage ?: "पोस्टर शेयर नहीं हो सका।")
                }
            },
            onSaveToDevice = {
                onSavePosterToDevice(artifact)
            }
        )
    }
}

@Composable
private fun BirthdayStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BirthdayWishCelebrantCard(
    person: BirthdayCelebrant,
    wishText: String,
    includePosterByDefault: Boolean,
    showDismissButton: Boolean,
    onSendWish: () -> Unit,
    onShareGroup: () -> Unit,
    onCreatePoster: () -> Unit,
    onEditCustom: () -> Unit,
    onCopy: () -> Unit,
    onDismissCard: () -> Unit
) {
    val photoBitmap = remember(person.photoBase64) {
        BirthdayHelper.decodePhotoBitmap(person.photoBase64)
    }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (person.isToday) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (person.isToday) 1.5.dp else 1.dp,
            color = if (person.isToday) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("birthday_card_${person.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(54.dp)
                ) {
                    if (photoBitmap != null) {
                        Image(
                            bitmap = photoBitmap.asImageBitmap(),
                            contentDescription = person.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = person.name.take(1).uppercase(),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = person.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${person.roleLabel} • ${person.subtitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val safeDob = BirthdayHelper.formatPrivacySafeBirthday(person.dateOfBirth, revealFullDate = false)
                        Text(
                            text = when {
                                person.isToday -> "🎉 आज जन्मदिन!"
                                safeDob.isNotBlank() && person.daysUntil in 1..31 ->
                                    "📅 ${person.daysUntil} दिन बाद ($safeDob)"
                                safeDob.isNotBlank() -> "📅 $safeDob"
                                else -> "🎂 विशेष शुभकामना"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        if (person.mobileNumber.isNotBlank()) {
                            Text(
                                text = "• ${person.mobileNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (showDismissButton) {
                    IconButton(
                        onClick = onDismissCard,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("dismiss_celebrant_${person.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "इस जन्मदिन सूचना को खारिज करें"
                        )
                    }
                }
            }

            // Pre-written message preview box
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = wishText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onEditCustom) {
                            Text("संदेश बदलें / Edit", style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(onClick = onCopy) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Primary Wish Actions + Optional Poster Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSendWish,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("send_birthday_wish_${person.id}")
                ) {
                    Icon(
                        imageVector = if (includePosterByDefault) Icons.Default.Image else Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (includePosterByDefault) "Wish + Poster" else "WhatsApp Wish",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                OutlinedButton(
                    onClick = onCreatePoster,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("create_birthday_poster_${person.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "पोस्टर (Poster)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            OutlinedButton(
                onClick = onShareGroup,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("share_birthday_group_${person.id}")
            ) {
                Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("WhatsApp ग्रुप में शेयर करें (Share to Group)", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun CustomBirthdayWishDialog(
    person: BirthdayCelebrant,
    schoolName: String,
    initialLanguage: BirthdayMessageLanguage,
    initialTemplateIdx: Int,
    onDismiss: () -> Unit,
    onSendText: (String) -> Unit,
    onCreatePoster: (String) -> Unit
) {
    var lang by remember { mutableStateOf(initialLanguage) }
    var tplIdx by remember { mutableIntStateOf(initialTemplateIdx) }
    var editedText by remember(person.id, lang, tplIdx) {
        mutableStateOf(
            BirthdayHelper.buildBirthdayWishMessage(
                celebrant = person,
                schoolName = schoolName,
                language = lang,
                templateIndex = tplIdx
            )
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "🎂 ${person.name} को शुभकामना",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "बंद करें")
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BirthdayMessageLanguage.entries) { option ->
                        FilterChip(
                            selected = lang == option,
                            onClick = { lang = option },
                            label = { Text(option.hindiLabel) }
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(BirthdayHelper.templatesFor(person.isTeacherOrStaff)) { idx, tpl ->
                        FilterChip(
                            selected = tplIdx == idx,
                            onClick = { tplIdx = idx },
                            label = {
                                Text(if (lang == BirthdayMessageLanguage.ENGLISH) tpl.titleEnglish else tpl.titleHindi)
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = editedText,
                    onValueChange = { editedText = it },
                    label = { Text("जन्मदिन संदेश (Hindi / English)") },
                    minLines = 5,
                    maxLines = 9,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSendText(editedText) },
                        enabled = editedText.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Text भेजें")
                    }
                    OutlinedButton(
                        onClick = { onCreatePoster(editedText) },
                        enabled = editedText.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Poster बनाएं")
                    }
                }
            }
        }
    }
}

@Composable
private fun BirthdayPosterPreviewDialog(
    person: BirthdayCelebrant,
    artifact: ExportedArtifact,
    activeTheme: BirthdayPosterTheme,
    activeLayout: BirthdayPosterLayout,
    isApproved: Boolean,
    onDismiss: () -> Unit,
    onRegenerateDesign: () -> Unit,
    onApprovePoster: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onShareAnyApp: () -> Unit,
    onSaveToDevice: () -> Unit
) {
    val posterBitmap = remember(artifact.file.absolutePath) {
        runCatching { BitmapFactory.decodeFile(artifact.file.absolutePath) }.getOrNull()
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 700.dp)
                .testTag("birthday_poster_preview_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "🎨 जन्मदिन पोस्टर — ${person.name}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${activeTheme.labelHi} • ${activeLayout.labelHi}" +
                                if (isApproved) " • ✓ स्वीकृत" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "बंद करें")
                    }
                }

                if (posterBitmap != null) {
                    Image(
                        bitmap = posterBitmap.asImageBitmap(),
                        contentDescription = "Birthday Poster Preview for ${person.name}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 240.dp, max = 400.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onRegenerateDesign,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("regenerate_birthday_poster_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("नया डिज़ाइन", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onApprovePoster,
                        enabled = !isApproved,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("approve_birthday_poster_button")
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isApproved) "स्वीकृत ✓" else "पोस्टर स्वीकृत", style = MaterialTheme.typography.labelMedium)
                    }
                }

                Button(
                    onClick = onShareWhatsApp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("share_birthday_poster_whatsapp_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("WhatsApp पर पोस्टर शेयर करें (Share Poster)")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onShareAnyApp,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("share_birthday_poster_other_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("अन्य ऐप")
                    }
                    OutlinedButton(
                        onClick = onSaveToDevice,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("save_birthday_poster_device_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("सेव करें")
                    }
                }
            }
        }
    }
}
