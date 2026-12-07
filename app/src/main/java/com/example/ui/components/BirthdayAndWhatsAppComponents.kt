package com.example.ui.components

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.Student
import com.example.util.BirthdayCelebrant
import com.example.util.BirthdayHelper
import com.example.util.CommunicationAndLocationHelper
import com.example.util.WhatsAppShareOutcome

/**
 * In-app Birthday Notification & Celebration Card showing student/teacher photos
 * and one-tap Birthday Wish actions (direct WhatsApp or Class WhatsApp Group share).
 */
@Composable
fun BirthdayCelebrationCard(
    celebrants: List<BirthdayCelebrant>,
    schoolName: String,
    onSendDirectWish: (BirthdayCelebrant, String) -> Unit,
    onShareWishToGroup: (BirthdayCelebrant, String) -> Unit,
    onDismissBanner: (() -> Unit)? = null,
    onOpenBirthdayTab: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (celebrants.isEmpty()) return

    var selectedLang by remember { mutableStateOf(com.example.util.BirthdayMessageLanguage.BILINGUAL) }
    val todayCount = celebrants.count { it.isToday }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("birthday_celebration_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Cake,
                    contentDescription = "जन्मदिन सूचना",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (todayCount > 0) {
                            "🎂 आज $todayCount जन्मदिन शुभकामनाएँ!"
                        } else {
                            "🎂 आगामी जन्मदिन (${celebrants.size})"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "हिंदी / English संदेश व वैकल्पिक जन्मदिन पोस्टर भेजें",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                    )
                }
                if (onDismissBanner != null) {
                    IconButton(
                        onClick = onDismissBanner,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("dismiss_birthday_banner_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "जन्मदिन सूचना खारिज करें (Dismiss)",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // Quick Language Switcher + Open Dedicated Wishes Tab button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.example.util.BirthdayMessageLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = selectedLang == lang,
                            onClick = { selectedLang = lang },
                            label = {
                                Text(
                                    text = when (lang) {
                                        com.example.util.BirthdayMessageLanguage.HINDI -> "हिंदी"
                                        com.example.util.BirthdayMessageLanguage.ENGLISH -> "Eng"
                                        com.example.util.BirthdayMessageLanguage.BILINGUAL -> "दोनों"
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
                if (onOpenBirthdayTab != null) {
                    TextButton(
                        onClick = onOpenBirthdayTab,
                        modifier = Modifier.testTag("open_birthday_wishes_tab_button")
                    ) {
                        Text(
                            text = "सभी व पोस्टर →",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(celebrants, key = { it.id }) { person ->
                    val wishText = remember(person.id, schoolName, selectedLang) {
                        BirthdayHelper.buildBirthdayWishMessage(
                            celebrant = person,
                            schoolName = schoolName,
                            language = selectedLang
                        )
                    }
                    val photoBitmap = remember(person.photoBase64) {
                        BirthdayHelper.decodePhotoBitmap(person.photoBase64)
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.width(235.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(46.dp)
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
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = person.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${person.roleLabel} • ${person.subtitle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (person.isToday) "🎉 आज जन्मदिन!" else "${person.daysUntil} दिन बाद (${person.dateOfBirth})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (person.mobileNumber.isNotBlank()) {
                                    Button(
                                        onClick = { onSendDirectWish(person, wishText) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("birthday_wish_direct_${person.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Wish", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onShareWishToGroup(person, wishText) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("birthday_wish_group_${person.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("ग्रुप", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dialog allowing Class Teachers and Principals to assign/connect a Class-Wise WhatsApp Group
 * invite link (`https://chat.whatsapp.com/...`) and share any activity to that group easily.
 */
@Composable
fun ClassWhatsAppGroupDialog(
    initialClass: String,
    initialSection: String,
    existingGroups: Map<String, String>,
    canEditGroups: Boolean,
    defaultActivityMessage: String = "",
    onDismiss: () -> Unit,
    onSaveGroupLink: (classKey: String, groupUrl: String) -> Unit,
    onOpenGroupLink: (String) -> Unit,
    onShareActivityToWhatsApp: (String) -> Unit
) {
    var selectedClass by remember(initialClass) {
        mutableStateOf(initialClass.ifBlank { "8" })
    }
    var selectedSection by remember(initialSection) {
        mutableStateOf(initialSection.ifBlank { "A" })
    }
    val classKey = "$selectedClass-$selectedSection"
    var groupUrlInput by remember(classKey, existingGroups) {
        mutableStateOf(existingGroups[classKey].orEmpty())
    }
    var activityMessage by remember(defaultActivityMessage) {
        mutableStateOf(defaultActivityMessage)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            text = "कक्षा WhatsApp ग्रुप कनेक्ट",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "बंद करें")
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SCHOOL_CLASSES) { cls ->
                        FilterChip(
                            selected = selectedClass == cls,
                            onClick = { selectedClass = cls },
                            label = { Text("कक्षा $cls") }
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SCHOOL_SECTIONS) { sec ->
                        FilterChip(
                            selected = selectedSection == sec,
                            onClick = { selectedSection = sec },
                            label = { Text("सेक्शन $sec") }
                        )
                    }
                }

                OutlinedTextField(
                    value = groupUrlInput,
                    onValueChange = { groupUrlInput = it },
                    enabled = canEditGroups,
                    label = { Text("कक्षा $classKey WhatsApp ग्रुप लिंक") },
                    placeholder = { Text("https://chat.whatsapp.com/...") },
                    leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("class_whatsapp_group_link_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canEditGroups) {
                        Button(
                            onClick = { onSaveGroupLink(classKey, groupUrlInput) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_class_whatsapp_group_button")
                        ) {
                            Text("लिंक सेव करें")
                        }
                    }
                    if (groupUrlInput.isNotBlank()) {
                        OutlinedButton(
                            onClick = { onOpenGroupLink(groupUrlInput) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("ग्रुप खोलें")
                        }
                    }
                }

                HorizontalDivider()

                Text(
                    text = "गतिविधि / नोटिस ग्रुप में शेयर करें",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = activityMessage,
                    onValueChange = { activityMessage = it },
                    label = { Text("संदेश (उपस्थिति, गृहकार्य, सूचना या जन्मदिन)") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("whatsapp_group_activity_input")
                )
                Button(
                    onClick = { onShareActivityToWhatsApp(activityMessage) },
                    enabled = activityMessage.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("share_activity_to_whatsapp_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("WhatsApp ग्रुप में शेयर करें")
                }
            }
        }
    }
}

/**
 * Dialog for Teachers to send direct WhatsApp messages to one or multiple selected students.
 */
@Composable
fun DirectWhatsAppComposerDialog(
    selectedStudents: List<Student>,
    schoolName: String,
    onDismiss: () -> Unit,
    onSendToStudent: (Student, String) -> Unit,
    onShareToGroup: (String) -> Unit
) {
    val templates = remember(schoolName) {
        listOf(
            "अनुपस्थिति सूचना" to "नमस्ते अभिभावक जी, $schoolName से सूचना है कि आपका बच्चा आज विद्यालय में अनुपस्थित रहा। कृपया कारण साझा करें।",
            "गृहकार्य / सूचना" to "नमस्ते अभिभावक जी, $schoolName की ओर से कृपया आज का गृहकार्य व कक्षा डायरी अवश्य जांचें।",
            "दस्तावेज़ अपूर्ण" to "नमस्ते अभिभावक जी, $schoolName में विद्यार्थी के आधार / समग्र / APAAR दस्तावेज़ अपूर्ण हैं। कृपया शीघ्र विद्यालय में जमा कराएं।",
            "अभिभावक बैठक (PTM)" to "नमस्ते अभिभावक जी, $schoolName में आगामी अभिभावक बैठक (PTM) में आपकी उपस्थिति अनिवार्य है।"
        )
    }

    var messageBody by remember { mutableStateOf(templates.first().second) }
    var currentIndex by remember { mutableStateOf(0) }
    val validStudents = remember(selectedStudents) {
        selectedStudents.filter { it.mobileNumber.isNotBlank() || it.alternateMobile.isNotBlank() }
    }
    val currentTarget = validStudents.getOrNull(currentIndex)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "WhatsApp संदेश (${selectedStudents.size} चयनित)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "बंद करें")
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(templates) { (label, body) ->
                        FilterChip(
                            selected = messageBody == body,
                            onClick = { messageBody = body },
                            label = { Text(label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = messageBody,
                    onValueChange = { messageBody = it },
                    label = { Text("WhatsApp संदेश लिखें") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direct_whatsapp_message_input")
                )

                if (validStudents.isEmpty()) {
                    Text(
                        text = "चयनित विद्यार्थियों में मान्य मोबाइल नंबर दर्ज नहीं है। आप यह संदेश कक्षा WhatsApp ग्रुप में शेयर कर सकते हैं।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (currentTarget != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "अगला विद्यार्थी (${currentIndex + 1}/${validStudents.size}): ${currentTarget.name}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "कक्षा ${currentTarget.className}-${currentTarget.section} • ${currentTarget.mobileNumber.ifBlank { currentTarget.alternateMobile }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val personalized = "प्रिय ${currentTarget.name} (${currentTarget.className}-${currentTarget.section}) के अभिभावक,\n$messageBody"
                            onSendToStudent(currentTarget, personalized)
                            if (currentIndex < validStudents.lastIndex) {
                                currentIndex++
                            }
                        },
                        enabled = messageBody.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("send_next_whatsapp_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (validStudents.size > 1) {
                                "WhatsApp भेजें (${currentIndex + 1}/${validStudents.size})"
                            } else {
                                "WhatsApp पर भेजें"
                            }
                        )
                    }
                }

                val clipboardManager = LocalClipboardManager.current
                val context = LocalContext.current
                var copyNotice by remember { mutableStateOf<String?>(null) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val textToCopy = if (currentTarget != null) {
                                "प्रिय ${currentTarget.name} (${currentTarget.className}-${currentTarget.section}) के अभिभावक,\n$messageBody"
                            } else {
                                messageBody
                            }
                            clipboardManager.setText(AnnotatedString(textToCopy))
                            copyNotice = "संदेश कॉपी हो गया (Message Copied) — अब आप इसे WhatsApp में पेस्ट कर सकते हैं।"
                        },
                        enabled = messageBody.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_whatsapp_message_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Message", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = {
                            val phone = currentTarget?.let { it.mobileNumber.ifBlank { it.alternateMobile } }.orEmpty()
                            val msg = if (currentTarget != null) {
                                "प्रिय ${currentTarget.name} (${currentTarget.className}-${currentTarget.section}) के अभिभावक,\n$messageBody"
                            } else {
                                messageBody
                            }
                            CommunicationAndLocationHelper.openWhatsAppClickToChatUrl(context, phone, msg)
                                .onFailure { onShareToGroup(msg) }
                        },
                        enabled = messageBody.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_whatsapp_fallback_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open WhatsApp", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (!copyNotice.isNullOrBlank()) {
                    Text(
                        text = copyNotice.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedButton(
                    onClick = { onShareToGroup(messageBody) },
                    enabled = messageBody.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("share_message_to_class_group_button")
                ) {
                    Icon(Icons.Default.Groups, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("कक्षा WhatsApp ग्रुप में शेयर करें")
                }
            }
        }
    }
}

/**
 * Resilient WhatsApp sharing fallback dialog shown when direct sharing fails or mobile number is invalid.
 * Offers: Retry Sharing, Open WhatsApp (wa.me Click-to-Chat), and Copy Message without falsely claiming delivery.
 */
@Composable
fun WhatsAppShareFallbackDialog(
    recipientPhone: String,
    messageText: String,
    errorReason: String,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = "WhatsApp शेयर विकल्प (Sharing Options)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = errorReason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = messageText,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text(
                    text = "नोट: संदेश भेजने की पुष्टि केवल WhatsApp ऐप में 'Send' दबाने के बाद होती है।",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(messageText))
                            onShowMessage("संदेश कॉपी किया गया (Message Copied)।")
                        },
                        modifier = Modifier.testTag("fallback_copy_whatsapp_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy Message")
                    }
                    Button(
                        onClick = {
                            val outcome = CommunicationAndLocationHelper.shareToWhatsAppWithOutcome(
                                context = context,
                                rawPhone = recipientPhone.ifBlank { null },
                                message = messageText
                            )
                            val opened = outcome is WhatsAppShareOutcome.OpenedWhatsApp ||
                                outcome is WhatsAppShareOutcome.OpenedBrowserClickToChat ||
                                outcome is WhatsAppShareOutcome.OpenedSystemShareSheet
                            if (opened) {
                                onDismiss()
                            } else {
                                CommunicationAndLocationHelper.openWhatsAppClickToChatUrl(context, recipientPhone.ifBlank { null }, messageText)
                                    .onSuccess { onDismiss() }
                                    .onFailure {
                                        onShowMessage(it.localizedMessage ?: "कृपया 'Copy Message' दबाकर WhatsApp में पेस्ट करें।")
                                    }
                            }
                        },
                        modifier = Modifier.testTag("fallback_retry_whatsapp_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Open / Retry")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("बंद करें")
            }
        }
    )
}

