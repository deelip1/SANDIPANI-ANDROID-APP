package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Compact Material 3 banner indicating offline local-save mode, pending local records,
 * or live automatic cloud synchronization when connectivity is restored.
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

    val containerColor = when {
        !isOnline -> MaterialTheme.colorScheme.tertiaryContainer
        isAutoSyncing -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = when {
        !isOnline -> MaterialTheme.colorScheme.onTertiaryContainer
        isAutoSyncing -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("offline_sync_status_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isAutoSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.5.dp,
                    color = contentColor
                )
            } else {
                Icon(
                    imageVector = if (!isOnline) Icons.Filled.CloudOff else Icons.Filled.CloudSync,
                    contentDescription = if (!isOnline) "Offline mode" else "Pending cloud sync",
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        !isOnline -> "ऑफ़लाइन मोड सक्रिय (Offline Mode)"
                        isAutoSyncing -> "ऑटो-सिंक जारी है (Auto-Syncing...)"
                        else -> "सिंक के लिए लंबित डेटा ($pendingSyncCount Pending)"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = when {
                        !isOnline && pendingSyncCount > 0 ->
                            "$pendingSyncCount रिकॉर्ड लोकल सेव हैं — सभी मॉड्यूल (उपस्थिति, परीक्षा, अंक, टाइमटेबल, छात्र) ऑफ़लाइन काम कर रहे हैं; नेटवर्क आते ही ऑटो-सिंक होंगे।"
                        !isOnline ->
                            "सभी मॉड्यूल ऑफ़लाइन चालू हैं — उपस्थिति, परीक्षा अंक, टाइमटेबल व सभी बदलाव लोकल सेव होंगे और नेटवर्क आते ही स्वतः सिंक होंगे।"
                        isAutoSyncing ->
                            "सभी मॉड्यूल का लोकल सेव डेटा क्लाउड पर बैकग्राउंड में सुरक्षित सिंक किया जा रहा है..."
                        else ->
                            "$pendingSyncCount लोकल रिकॉर्ड क्लाउड पर सिंक होने बाकी हैं।"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (isOnline && !isAutoSyncing && pendingSyncCount > 0) {
                Spacer(modifier = Modifier.width(4.dp))
                FilledTonalButton(
                    onClick = onRetrySyncNow,
                    modifier = Modifier.testTag("offline_sync_now_button")
                ) {
                    Text(text = "सिंक करें")
                }
            }
        }
    }
}
