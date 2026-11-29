package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.AppReleaseInfo
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SaffronGold

/**
 * Play-Policy-compliant real-time update banner shown automatically to every user whose installed
 * `BuildConfig.VERSION_CODE` is older than the latest published release in Firestore `app_releases/current`.
 * One tap launches Google Play / the verified HTTPS update portal — zero APK sideloading or DCL.
 */
@Composable
fun AppUpdateNotificationBanner(
    release: AppReleaseInfo,
    installedVersionName: String = BuildConfig.VERSION_NAME,
    onOneTapUpdate: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_update_notification_banner"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = RoyalIndigo),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = "ऐप अपडेट उपलब्ध",
                        tint = SaffronGold,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = release.releaseTitle.ifBlank { "नया ऐप अपडेट उपलब्ध (v${release.latestVersionName})" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "वर्तमान: v$installedVersionName → नया संस्करण: v${release.latestVersionName} (Build ${release.latestVersionCode})",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_app_update_banner_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "बाद में",
                        tint = Color.White
                    )
                }
            }

            if (release.releaseNotes.isNotBlank()) {
                Text(
                    text = release.releaseNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 3
                )
            }

            Button(
                onClick = onOneTapUpdate,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SaffronGold,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("one_tap_app_update_button")
            ) {
                Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "एक टैप में अपडेट करें (One-Tap Update)",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Mandatory update dialog shown when the Principal/Admin publishes a required (`forceUpdate = true`)
 * version update or raises `minSupportedVersionCode` above the user's installed version.
 */
@Composable
fun MandatoryAppUpdateDialog(
    release: AppReleaseInfo,
    installedVersionName: String = BuildConfig.VERSION_NAME,
    onOneTapUpdate: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { /* Mandatory update — keep visible */ },
        icon = {
            Icon(
                imageVector = Icons.Default.NewReleases,
                contentDescription = "अनिवार्य ऐप अपडेट",
                tint = RoyalIndigo,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = release.releaseTitle.ifBlank { "नया संस्करण v${release.latestVersionName} आवश्यक है" },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "स्थापित: v$installedVersionName (Build ${BuildConfig.VERSION_CODE})  →  नया: v${release.latestVersionName} (Build ${release.latestVersionCode})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text(
                    text = release.releaseNotes.ifBlank {
                        "विद्यालय ऐप का नया संस्करण जारी किया गया है। सभी नवीनतम सुविधाओं व सुरक्षा सुधारों के लिए कृपया अभी अपडेट करें।"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onOneTapUpdate,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("mandatory_one_tap_update_button")
            ) {
                Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("अभी अपडेट करें (Update Now)", fontWeight = FontWeight.Bold)
            }
        }
    )
}

/**
 * Principal / Admin dialog to publish a new app version notification to all older installed apps
 * without manually re-sharing the application link every time an update is released.
 */
@Composable
fun AdminAppReleaseManagerDialog(
    currentPublishedRelease: AppReleaseInfo?,
    isBusy: Boolean,
    onPublish: (
        latestVersionCode: Int,
        latestVersionName: String,
        minSupportedVersionCode: Int,
        releaseTitle: String,
        releaseNotes: String,
        updateUrl: String,
        forceUpdate: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val defaultCode = (currentPublishedRelease?.latestVersionCode ?: BuildConfig.VERSION_CODE)
        .coerceAtLeast(BuildConfig.VERSION_CODE)
    var versionCodeText by remember(currentPublishedRelease) { mutableStateOf(defaultCode.toString()) }
    var versionName by remember(currentPublishedRelease) {
        mutableStateOf(currentPublishedRelease?.latestVersionName?.ifBlank { BuildConfig.VERSION_NAME } ?: BuildConfig.VERSION_NAME)
    }
    var releaseTitle by remember(currentPublishedRelease) {
        mutableStateOf(
            currentPublishedRelease?.releaseTitle?.ifBlank { "नया ऐप अपडेट उपलब्ध" }
                ?: "नया ऐप अपडेट उपलब्ध"
        )
    }
    var releaseNotes by remember(currentPublishedRelease) {
        mutableStateOf(
            currentPublishedRelease?.releaseNotes?.ifBlank {
                "मासिक उपस्थिति चार्ट, विद्यार्थी ID कार्ड (बारकोड सहित), एवं भूमिका-आधारित पंजीयन सुधार जोड़े गए हैं।"
            } ?: "मासिक उपस्थिति चार्ट, विद्यार्थी ID कार्ड (बारकोड सहित), एवं भूमिका-आधारित पंजीयन सुधार जोड़े गए हैं।"
        )
    }
    var updateUrl by remember(currentPublishedRelease) {
        mutableStateOf(
            currentPublishedRelease?.updateUrl.orEmpty()
        )
    }
    var forceUpdate by remember(currentPublishedRelease) {
        mutableStateOf(currentPublishedRelease?.forceUpdate ?: false)
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("ऐप वर्ज़न अपडेट नोटिफिकेशन भेजें", fontWeight = FontWeight.Bold)
                Text(
                    text = "Publish App Update Notice to All Older App Users",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "इस डिवाइस का वर्ज़न: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})। " +
                            "जब आप नया Build Number प्रकाशित करेंगे, तो पुराने वर्ज़न वाले सभी उपयोगकर्ताओं को स्वतः एक-टैप अपडेट सूचना मिल जाएगी।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = versionCodeText,
                        onValueChange = { versionCodeText = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("Version Code *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("release_version_code_input")
                    )
                    OutlinedTextField(
                        value = versionName,
                        onValueChange = { versionName = it.take(30) },
                        label = { Text("Version Name *") },
                        placeholder = { Text("2.0") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("release_version_name_input")
                    )
                }

                OutlinedTextField(
                    value = releaseTitle,
                    onValueChange = { releaseTitle = it.take(120) },
                    label = { Text("अपडेट शीर्षक (Update Title) *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("release_title_input")
                )

                OutlinedTextField(
                    value = releaseNotes,
                    onValueChange = { releaseNotes = it.take(1000) },
                    label = { Text("नए बदलाव / Release Notes") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("release_notes_input")
                )

                OutlinedTextField(
                    value = updateUrl,
                    onValueChange = { updateUrl = it.take(480) },
                    label = { Text("Play Store या HTTPS अपडेट लिंक (वैकल्पिक)") },
                    placeholder = { Text("https://play.google.com/store/apps/details?id=...") },
                    supportingText = {
                        Text("खाली छोड़ने पर सीधे Google Play Store से एक-टैप अपडेट खुलेगा। केवल https:// या market:// लिंक मान्य हैं।")
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("release_update_url_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "अनिवार्य अपडेट (Force Update)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "चालू करने पर पुराने वर्ज़न वाले यूज़र को अपडेट किए बिना आगे बढ़ने से रोका जाएगा",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = forceUpdate,
                        onCheckedChange = { forceUpdate = it },
                        modifier = Modifier.testTag("release_force_update_switch")
                    )
                }

                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    val code = versionCodeText.toIntOrNull()
                    val cleanName = versionName.trim()
                    val cleanTitle = releaseTitle.trim()
                    val cleanUrl = updateUrl.trim()
                    when {
                        code == null || code < 1 ->
                            validationError = "कृपया मान्य Version Code (>= 1) दर्ज करें।"
                        cleanName.isBlank() ->
                            validationError = "कृपया Version Name (जैसे 2.0) दर्ज करें।"
                        cleanTitle.isBlank() ->
                            validationError = "कृपया अपडेट शीर्षक दर्ज करें।"
                        !AppReleaseInfo.isValidSafeUpdateUrl(cleanUrl) ->
                            validationError = "अपडेट लिंक केवल https:// या market:// से शुरू होना चाहिए।"
                        else -> {
                            validationError = null
                            val minSupported = if (forceUpdate) code else 1
                            onPublish(
                                code,
                                cleanName,
                                minSupported,
                                cleanTitle,
                                releaseNotes.trim(),
                                cleanUrl,
                                forceUpdate
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("publish_app_release_button")
            ) {
                Text("अपडेट प्रकाशित करें (Publish)")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("बंद करें")
            }
        }
    )
}
