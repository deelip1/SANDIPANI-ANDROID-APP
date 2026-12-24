package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Sleek, compact, non-blocking Material 3 pill indicating fast offline-first local cache mode,
 * queued background writes, or automatic cloud synchronization when connectivity returns.
 */
@Composable
fun OfflineSyncStatusBanner(
    isOnline: Boolean,
    pendingSyncCount: Int,
    isAutoSyncing: Boolean,
    onRetrySyncNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isOnline && pendingSyncCount == 0 && !isAutoSyncing) return

    val colorScheme = MaterialTheme.colorScheme
    val containerColor = when {
        !isOnline -> colorScheme.secondaryContainer
        isAutoSyncing -> colorScheme.primaryContainer
        else -> colorScheme.tertiaryContainer
    }
    val contentColor = when {
        !isOnline -> colorScheme.onSecondaryContainer
        isAutoSyncing -> colorScheme.onPrimaryContainer
        else -> colorScheme.onTertiaryContainer
    }
    val accentBorder = when {
        !isOnline -> colorScheme.secondary.copy(alpha = 0.55f)
        isAutoSyncing -> colorScheme.primary.copy(alpha = 0.50f)
        else -> colorScheme.tertiary.copy(alpha = 0.50f)
    }

    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentBorder),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("offline_sync_status_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isAutoSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = contentColor
                )
            } else {
                Icon(
                    imageVector = if (!isOnline) Icons.Filled.CloudOff else Icons.Filled.CloudSync,
                    contentDescription = if (!isOnline) "Offline mode" else "Pending cloud sync",
                    tint = contentColor,
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        !isOnline -> "ऑफ़लाइन मोड • तेज़ लोकल कैश (Offline • Fast Local Cache)"
                        isAutoSyncing -> "ऑटो-सिंक जारी है (Background Syncing...)"
                        else -> "सिंक के लिए लंबित डेटा ($pendingSyncCount Pending)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        !isOnline && pendingSyncCount > 0 ->
                            "$pendingSyncCount बदलाव लोकल सेव • नेटवर्क आते ही ऑटो-सिंक होंगे"
                        !isOnline ->
                            "तुरंत कार्य जारी रखें — उपस्थिति, अंक, टाइमटेबल व बस डेटा लोकल सेव होगा"
                        isAutoSyncing ->
                            "लोकल डेटा क्लाउड पर बैकग्राउंड में सुरक्षित सिंक हो रहा है..."
                        else ->
                            "$pendingSyncCount लोकल रिकॉर्ड क्लाउड सिंक के लिए तैयार हैं"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.88f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isOnline && !isAutoSyncing && pendingSyncCount > 0) {
                Spacer(modifier = Modifier.width(4.dp))
                FilledTonalButton(
                    onClick = onRetrySyncNow,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("offline_sync_now_button")
                ) {
                    Text(text = "सिंक करें", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

/**
 * Visible warning banner displayed when Firestore returns `RESOURCE_EXHAUSTED` (daily quota reached).
 * Informs the user that cached data is shown safely without retry loops, and provides a dismiss or retry button.
 */
@Composable
fun FirestoreQuotaExceededBanner(
    message: String?,
    onRetrySync: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (message.isNullOrBlank()) return

    val colorScheme = MaterialTheme.colorScheme
    Surface(
        color = colorScheme.errorContainer,
        contentColor = colorScheme.onErrorContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colorScheme.error.copy(alpha = 0.45f)),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("firestore_quota_exceeded_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.WarningAmber,
                contentDescription = "दैनिक डेटाबेस रीड सीमा सूचना",
                tint = colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(
                onClick = onRetrySync,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = colorScheme.error,
                    contentColor = colorScheme.onError
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quota_banner_retry_button")
            ) {
                Text(text = "सिंक", style = MaterialTheme.typography.labelMedium)
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("quota_banner_dismiss_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "रीड सीमा सूचना बंद करें",
                    tint = colorScheme.onErrorContainer
                )
            }
        }
    }
}
