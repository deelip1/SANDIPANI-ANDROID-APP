package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Bilingual Hindi + English School Privacy Charter aligned with India's
 * Digital Personal Data Protection (DPDP) Act, 2023.
 */
@Composable
fun PrivacyCharterDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp)
                .testTag("privacy_charter_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header bar
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Policy,
                            contentDescription = "Privacy Charter",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "डेटा गोपनीयता एवं सुरक्षा चार्टर",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Privacy Charter • DPDP Act, 2023 Aligned",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("privacy_charter_close_icon_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "बंद करें / Close",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                // Scrollable body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "सरदार वल्लभभाई पटेल सांदीपनि विद्यालय, शाजापुर (SVBP Sandipani HSS) विद्यार्थी, अभिभावक एवं स्टाफ के व्यक्तिगत डेटा की गोपनीयता व सुरक्षित उपयोग हेतु प्रतिबद्ध है।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    PrivacyCharterPillarCard(
                        icon = Icons.Filled.Shield,
                        titleHi = "1. अनधिकृत डेटा साझाकरण पर पूर्ण रोक",
                        titleEn = "Zero Unauthorized Data Sharing",
                        body = "छात्रों की पहचान (आधार/समग्र/मोबाइल), उपस्थिति, अंकसूची व काउंसलिंग रिकॉर्ड किसी भी तृतीय-पक्ष या विज्ञापन एजेंसी को साझा/विक्रय नहीं किए जाते। सभी एक्सपोर्टेड PDF/HTML/Excel पर डाउनलोडकर्ता का नाम, समय और SHA-256 सत्यापन कोड (Ref ID) अंकित रहता है।"
                    )

                    PrivacyCharterPillarCard(
                        icon = Icons.Filled.VerifiedUser,
                        titleHi = "2. क्लाइंट-साइड AI प्राइवेसी शील्ड",
                        titleEn = "Client-Side AI Privacy Shield",
                        body = "AI प्रश्नपत्र स्कैनर, पाठ योजना, FLN व सहायक चैट का उपयोग करते समय व्यक्तिगत पहचान विवरण (आधार, समग्र ID, फ़ोन, ईमेल, GPS व गोपनीय नोट्स) भेजने से पहले ही डिवाइस पर स्वतः छुपा दिए जाते हैं।"
                    )

                    PrivacyCharterPillarCard(
                        icon = Icons.Filled.Lock,
                        titleHi = "3. एन्क्रिप्टेड ट्रांसमिशन एवं डिवाइस सुरक्षा",
                        titleEn = "HTTPS-Only, App Check & Excluded Backups",
                        body = "संपूर्ण क्लाउड संचार केवल सुरक्षित HTTPS और Firebase App Check से होता है। स्थानीय कैश, एक्सपोर्ट व कैमरा स्कैन अनएन्क्रिप्टेड क्लाउड बैकअप से बाहर रखे गए हैं। साझा डिवाइस पर साइन-आउट करते समय ऑफ़लाइन डेटा साफ करने का विकल्प उपलब्ध है।"
                    )

                    PrivacyCharterPillarCard(
                        icon = Icons.Filled.AdminPanelSettings,
                        titleHi = "4. भूमिका-आधारित न्यूनतम एक्सेस",
                        titleEn = "Role-Based Least Privilege & Immutable Audit",
                        body = "प्रत्येक शिक्षक, उप-प्राचार्य, बस स्टाफ व अभिभावक को केवल अपनी अधिकृत कक्षा/दायरे का डेटा दिखाई देता है। संवेदनशील अनुमति बदलाव, मार्कशीट अनलॉक और सुरक्षा अवरोध अपरिवर्तनीय ऑडिट लॉग में दर्ज होते हैं।"
                    )

                    PrivacyCharterPillarCard(
                        icon = Icons.Filled.Policy,
                        titleHi = "5. अभिभावक/विद्यार्थी सहमति एवं शिकायत निवारण",
                        titleEn = "DPDP Act, 2023 Consent & Grievance Notice",
                        body = "विद्यार्थी डेटा केवल शैक्षणिक मूल्यांकन, उपस्थिति व सुरक्षित परिवहन हेतु एकत्रित किया जाता है। डेटा सुधार, पहुँच या शिकायत निवारण हेतु विद्यालय प्राचार्य कार्यालय से संपर्क करें।"
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "साइबर सुरक्षा सहायता (National Cyber Helpline)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "किसी भी गंभीर ऑनलाइन धोखाधड़ी या अनाधिकृत डेटा दुरुपयोग की सूचना राष्ट्रीय साइबर क्राइम पोर्टल cybercrime.gov.in अथवा हेल्पलाइन 1930 पर दर्ज की जा सकती है।",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("privacy_charter_accept_btn")
                    ) {
                        Text("समझ गया / Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyCharterPillarCard(
    icon: ImageVector,
    titleHi: String,
    titleEn: String,
    body: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = titleHi,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = titleEn,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
