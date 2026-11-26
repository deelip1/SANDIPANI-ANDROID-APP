package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.ui.components.FontSizePreferenceCard
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.SandipaniSchoolTheme
import com.example.util.AppFontSizeOption

private val ASSIGNABLE_ROLES = listOf(
    StaffRole.TEACHER,
    StaffRole.DRIVER,
    StaffRole.CONDUCTOR,
    StaffRole.STAFF,
    StaffRole.STUDENT,
    StaffRole.PARENT,
    StaffRole.ADMIN
)

private val PREVIEW_ROLES = listOf(
    null to "प्राचार्य (Admin)",
    StaffRole.TEACHER to "शिक्षक (Teacher)",
    StaffRole.DRIVER to "चालक (Driver)",
    StaffRole.CONDUCTOR to "कंडक्टर (Conductor)",
    StaffRole.STAFF to "अन्य स्टाफ (Staff)",
    StaffRole.STUDENT to "विद्यार्थी (Student)",
    StaffRole.PARENT to "अभिभावक (Parent)"
)

@Composable
fun AdminPanelScreen(
    settings: SchoolSettings,
    staffProfile: StaffProfile?,
    currentUserId: String,
    isActualPrincipal: Boolean,
    previewTeacherMode: Boolean,
    isBusy: Boolean,
    onUpdateSettings: (SchoolSettings) -> Unit,
    onToggleTeacherPreview: (Boolean) -> Unit,
    onAuthorizeTeacherUid: (String) -> Unit,
    onRevokeTeacherUid: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    previewRoleOverride: StaffRole? = if (previewTeacherMode) StaffRole.TEACHER else null,
    onSelectPreviewRole: (StaffRole?) -> Unit = { role -> onToggleTeacherPreview(role == StaffRole.TEACHER) },
    onAuthorizeMemberWithRole: (uid: String, role: StaffRole) -> Unit = { uid, _ -> onAuthorizeTeacherUid(uid) },
    onUpdateOwnProfile: (displayName: String, designation: String, dateOfBirth: String, mobileNumber: String) -> Unit = { _, _, _, _ -> },
    onOpenClassWhatsAppGroups: () -> Unit = {},
    onOpenRoleDocumentConsole: () -> Unit = {},
    isTransportOnlyUser: Boolean = false,
    busRoutesCount: Int = 0,
    onOpenAdminBusRoutes: () -> Unit = {},
    onOpenBusRouteMap: () -> Unit = {},
    registeredUsersCount: Int = 0,
    activeRegisteredUserId: String? = null,
    activeRegisteredUserName: String? = null,
    onOpenUserRegistration: () -> Unit = {},
    onOpenCredentialSwitchDialog: () -> Unit = {},
    onClearRegisteredSession: () -> Unit = {},
    fontSizeOption: AppFontSizeOption = AppFontSizeOption.DEFAULT,
    onSelectFontSize: (AppFontSizeOption) -> Unit = {}
) {
    val context = LocalContext.current
    var newMemberUid by remember { mutableStateOf("") }
    var selectedAssignRole by remember { mutableStateOf(StaffRole.TEACHER) }

    var profileName by remember(staffProfile?.displayName) {
        mutableStateOf(staffProfile?.displayName.orEmpty())
    }
    var profileDesignation by remember(staffProfile?.designation) {
        mutableStateOf(staffProfile?.designation.orEmpty())
    }
    var profileDob by remember(staffProfile?.dateOfBirth) {
        mutableStateOf(staffProfile?.dateOfBirth.orEmpty())
    }
    var profileMobile by remember(staffProfile?.mobileNumber) {
        mutableStateOf(staffProfile?.mobileNumber.orEmpty())
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Font Size Increase / Decrease Setting (available to all teachers, staff, and users)
        item {
            FontSizePreferenceCard(
                currentOption = fontSizeOption,
                onSelectOption = onSelectFontSize
            )
        }

        // Staff Identity Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_school_logo),
                                contentDescription = "विद्यालय लोगो",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(3.dp)
                                    .testTag("admin_official_school_logo")
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = staffProfile?.displayName?.ifBlank { "विद्यालय सदस्य" } ?: "विद्यालय सदस्य",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            val activeRoleLabel = StaffRole.safeValueOf(staffProfile?.role).let { role ->
                                if (isActualPrincipal && !role.isAdminOrPrincipal) StaffRole.PRINCIPAL.hindiLabel
                                else role.hindiLabel
                            }
                            Text(
                                text = "${staffProfile?.email ?: ""} • $activeRoleLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    val myUniqueStaffId = staffProfile?.resolvedUniqueId?.ifBlank { null }
                        ?: StaffProfile.generateUniqueId(
                            if (isActualPrincipal) StaffRole.PRINCIPAL else StaffRole.TEACHER,
                            currentUserId
                        )
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "मेरा यूनिक शिक्षक / स्टाफ ID (Unique Staff ID)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = myUniqueStaffId,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "बस रूट या रोल असाइनमेंट हेतु यही यूनिक ID साझा करें",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Unique Staff ID", myUniqueStaffId))
                                    onShowMessage("यूनिक आईडी ($myUniqueStaffId) कॉपी की गई।")
                                },
                                modifier = Modifier.testTag("copy_uid_button")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "यूनिक आईडी कॉपी करें")
                            }
                        }
                    }
                }
            }
        }

        // Active User ID / Email + Password Session Card & Switcher
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("credential_session_switch_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!activeRegisteredUserId.isNullOrBlank()) {
                        Text(
                            text = "सक्रिय यूज़र ID लॉगिन: ${activeRegisteredUserName.orEmpty()} ($activeRegisteredUserId)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(
                            text = "यूज़र ID / ईमेल व पासवर्ड लॉगिन स्विच",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "किसी भी पंजीकृत शिक्षक, चालक या स्टाफ के यूनिक ID (जैसे TCH-1001) या ईमेल व पासवर्ड से सत्र स्विच करें",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenCredentialSwitchDialog,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_credential_switch_dialog_button")
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ID / ईमेल से स्विच करें")
                        }
                        if (!activeRegisteredUserId.isNullOrBlank() && isActualPrincipal) {
                            Button(
                                onClick = onClearRegisteredSession,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("return_to_admin_session_button")
                            ) {
                                Text("एडमिन सत्र")
                            }
                        }
                    }
                }
            }
        }

        // Dedicated Secure Teacher & User Registration Card (Principal/Admin Only)
        if (isActualPrincipal && !isTransportOnlyUser) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_user_registration_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "शिक्षक व यूज़र सुरक्षित पंजीकरण (User Registration)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "$registeredUsersCount पंजीकृत खाते • प्रत्येक शिक्षक को यूनिक Teacher ID, ईमेल व एन्क्रिप्टेड पासवर्ड दें (बिना Firebase UID)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.86f)
                                )
                            }
                        }
                        Button(
                            onClick = onOpenUserRegistration,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_user_registration_button")
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("शिक्षक / यूज़र पंजीकृत करें (Add Teacher ID & Password)")
                        }
                    }
                }
            }

            item {
                val totalAuthorized = settings.authorizedUids.distinct().size.coerceAtLeast(1)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_role_document_console_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "रोल एवं दस्तावेज़ एक्सेस कंसोल (Firestore RBAC)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "$totalAuthorized अधिकृत यूज़र • Student / Teacher / Principal भूमिका बदलें व दस्तावेज़ सुरक्षा नियम नियंत्रित करें",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.82f)
                                )
                            }
                        }
                        Button(
                            onClick = onOpenRoleDocumentConsole,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_role_document_console_button")
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("रोल व दस्तावेज़ नियम प्रबंधित करें (Manage RBAC)")
                        }
                    }
                }
            }

            // Dedicated Admin Bus Routes CRUD Launcher Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_admin_bus_routes_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DirectionsBus,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "स्कूल बस रूट प्रबंधन (Admin Bus Routes)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = "$busRoutesCount रूट • बस नंबर, चालक, कंडक्टर व संपर्क विवरण जोड़ें, एडिट या डिलीट करें",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.84f)
                                )
                            }
                        }
                        Button(
                            onClick = onOpenAdminBusRoutes,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_admin_bus_routes_button")
                        ) {
                            Icon(Icons.Default.DirectionsBus, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("बस रूट प्रबंधित करें (Manage Bus Routes)")
                        }
                        OutlinedButton(
                            onClick = onOpenBusRouteMap,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_admin_bus_route_map_button")
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("लाइव बस रूट मैप देखें (Live GPS Map)")
                        }
                    }
                }
            }
        }

        // Own Profile & Birthday Details (enables Teacher/Staff Birthday Notifications!)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Cake, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Column {
                            Text(
                                text = "मेरी प्रोफ़ाइल एवं जन्मदिन (Birthday Notification)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "अपनी जन्मतिथि और मोबाइल नंबर दर्ज करें ताकि विद्यालय में जन्मदिन सूचना व बधाई मिल सके",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = profileName,
                        onValueChange = { profileName = it },
                        label = { Text("पूरा नाम") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = profileDob,
                            onValueChange = { profileDob = it },
                            label = { Text("जन्मतिथि (DD/MM/YYYY)") },
                            placeholder = { Text("15/08/1990") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_dob_input")
                        )
                        OutlinedTextField(
                            value = profileMobile,
                            onValueChange = { profileMobile = it },
                            label = { Text("मोबाइल नं.") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_mobile_input")
                        )
                    }
                    OutlinedTextField(
                        value = profileDesignation,
                        onValueChange = { profileDesignation = it },
                        label = { Text("पदनाम (जैसे: कक्षा शिक्षक, लेखापाल)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onUpdateOwnProfile(profileName, profileDesignation, profileDob, profileMobile)
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_own_profile_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("प्रोफ़ाइल व जन्मदिन सेव करें")
                    }
                }
            }
        }

        // Class WhatsApp Groups Connector Card (hidden for transport-only Driver/Conductor)
        if (!isTransportOnlyUser) {
            item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "कक्षावार WhatsApp ग्रुप कनेक्शन",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "जुड़े हुए ग्रुप: ${settings.classWhatsAppGroups.count { it.value.isNotBlank() }} • उपस्थिति, नोटिस व जन्मदिन सीधे शेयर करें",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onOpenClassWhatsAppGroups,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("admin_open_whatsapp_groups_button")
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("प्रबंधित करें")
                    }
                }
            }
        }
        }

        // Principal Live Role Preview Switcher
        if (isActualPrincipal) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "लाइव रोल व्यू प्रीव्यू (Test Role Permissions)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "किसी भी भूमिका को चुनकर तुरंत देखें कि आपकी सेट की गई अनुमतियां (Permissions) कैसे काम कर रही हैं:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PREVIEW_ROLES) { (roleOption, label) ->
                                FilterChip(
                                    selected = previewRoleOverride == roleOption,
                                    onClick = { onSelectPreviewRole(roleOption) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("preview_role_${roleOption?.name ?: "PRINCIPAL"}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Role-Based Permission Control (Hidden for transport-only Driver/Conductor accounts)
        if (!isTransportOnlyUser) {
            item {
                SectionHeader(
                    title = "भूमिका-आधारित अधिकार नियंत्रण (Role Permissions)",
                    subtitle = "Admin / Principal द्वारा सेट किए गए अधिकार तुरंत सभी भूमिकाओं पर लागू होते हैं"
                )
            }

            if (!isActualPrincipal) {
                item {
                    PermissionLockedBanner("केवल प्रिंसिपल / एडमिन भूमिका अनुमतियों में बदलाव कर सकते हैं। नीचे आपकी विद्यालय सेटिंग्स दिखाई गई हैं।")
                }
            }

        // 1. Teacher Permissions (All working & persisted to Firestore!)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "शिक्षक अधिकार (Teacher Permissions)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    PermissionSwitchRow(
                        title = "नया विद्यार्थी जोड़ना / बैच इम्पोर्ट",
                        subtitle = "शिक्षक नया पंजीकरण व CSV/Excel इम्पोर्ट कर सकते हैं",
                        checked = settings.teacherCanAddStudent,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_add_student",
                        onCheckedChange = { onUpdateSettings(settings.copy(teacherCanAddStudent = it)) }
                    )
                    HorizontalDivider()
                    PermissionSwitchRow(
                        title = "विद्यार्थी बेसिक जानकारी एडिट करना",
                        subtitle = "नाम, पिता/माता का नाम, कक्षा, सेक्शन, जन्मतिथि अपडेट करना",
                        checked = settings.teacherCanEditBasicInfo,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_teacher_edit_basic",
                        onCheckedChange = { onUpdateSettings(settings.copy(teacherCanEditBasicInfo = it)) }
                    )
                    HorizontalDivider()
                    PermissionSwitchRow(
                        title = "संपर्क व पता एडिट करना (Contact & Address)",
                        subtitle = "मोबाइल नंबर, ईमेल, गांव व पता अपडेट करना",
                        checked = settings.teacherCanEditContactAddress,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_teacher_edit_contact",
                        onCheckedChange = { onUpdateSettings(settings.copy(teacherCanEditContactAddress = it)) }
                    )
                    HorizontalDivider()
                    PermissionSwitchRow(
                        title = "सरकारी आईडी एडिट करना (Aadhaar/Samagra/APAAR)",
                        subtitle = "आधार, समग्र, APAAR, PEN एवं UDISE स्थिति अपडेट करना",
                        checked = settings.teacherCanEditGovernmentIds,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_teacher_edit_gov",
                        onCheckedChange = { onUpdateSettings(settings.copy(teacherCanEditGovernmentIds = it)) }
                    )
                    HorizontalDivider()
                    PermissionSwitchRow(
                        title = "परिवहन व शैक्षणिक विवरण एडिट करना",
                        subtitle = "बस रूट, परिवहन माध्यम व पूर्व विद्यालय विवरण",
                        checked = settings.teacherCanEditAcademicTransport,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_teacher_edit_academic",
                        onCheckedChange = { onUpdateSettings(settings.copy(teacherCanEditAcademicTransport = it)) }
                    )
                    HorizontalDivider()
                    PermissionSwitchRow(
                        title = "विद्यार्थी रिकॉर्ड डिलीट करना (Delete Student)",
                        subtitle = "शिक्षकों को रिकॉर्ड हटाने की अनुमति दें या लॉक रखें",
                        checked = settings.teacherCanDeleteStudent,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_teacher_delete_student",
                        onCheckedChange = { onUpdateSettings(settings.copy(teacherCanDeleteStudent = it)) }
                    )
                    HorizontalDivider()
                    PermissionSwitchRow(
                        title = "दस्तावेज़ अपलोड/एडिट (Documents Vault)",
                        subtitle = "आधार कार्ड, मार्कशीट आदि दस्तावेज़ अपलोड अनुमति (विस्तृत नियम RBAC कंसोल में)",
                        checked = settings.teacherCanUploadDocuments,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_upload_docs",
                        onCheckedChange = {
                            onUpdateSettings(
                                settings.copy(
                                    teacherCanUploadPhotoDocs = it,
                                    teacherCanUploadDocuments = it
                                )
                            )
                        }
                    )
                    HorizontalDivider()
                    PermissionSwitchRow(
                        title = "दैनिक उपस्थिति दर्ज करना (Mark Attendance)",
                        subtitle = "शिक्षक कक्षावार दैनिक उपस्थिति लगा व अपडेट कर सकते हैं",
                        checked = settings.teacherCanMarkAttendance,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_mark_attendance",
                        onCheckedChange = { onUpdateSettings(settings.copy(teacherCanMarkAttendance = it)) }
                    )
                    HorizontalDivider()
                    PermissionSwitchRow(
                        title = "डायरेक्ट WhatsApp व कक्षा ग्रुप प्रबंधन",
                        subtitle = "शिक्षक विद्यार्थियों को WhatsApp भेज व कक्षा ग्रुप लिंक जोड़ सकते हैं",
                        checked = settings.teacherCanSendWhatsApp,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_teacher_whatsapp",
                        onCheckedChange = { onUpdateSettings(settings.copy(teacherCanSendWhatsApp = it)) }
                    )
                    HorizontalDivider()
                    PermissionSwitchRow(
                        title = "मोबाइल GPS लोकेशन ट्रैकिंग",
                        subtitle = "शिक्षक लाइव GPS लोकेशन चेक-इन कर व देख सकते हैं",
                        checked = settings.teacherCanTrackLocation,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_teacher_location",
                        onCheckedChange = { onUpdateSettings(settings.copy(teacherCanTrackLocation = it)) }
                    )
                    HorizontalDivider()
                    PermissionSwitchRow(
                        title = "रिपोर्ट डाउनलोड/एक्सपोर्ट (PDF/Excel/CSV)",
                        subtitle = "शिक्षक उपस्थिति व विद्यार्थी रिपोर्ट डाउनलोड कर सकते हैं",
                        checked = settings.teacherCanExportReports,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_export_reports",
                        onCheckedChange = { onUpdateSettings(settings.copy(teacherCanExportReports = it)) }
                    )
                }
            }
        }

        // 2. Other Staff Permissions
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "अन्य स्टाफ अधिकार (Other Staff Permissions)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    PermissionSwitchRow(
                        title = "विद्यार्थी सूची व उपस्थिति देखना",
                        subtitle = "कार्यालय/अन्य स्टाफ विद्यार्थी रिकॉर्ड देख सकते हैं",
                        checked = settings.staffCanViewStudents,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_staff_view_students",
                        onCheckedChange = { onUpdateSettings(settings.copy(staffCanViewStudents = it)) }
                    )
                    HorizontalDivider()
                    PermissionSwitchRow(
                        title = "संपर्क जानकारी एडिट करना (Edit Contact)",
                        subtitle = "स्टाफ मोबाइल नंबर व पता अपडेट कर सकते हैं",
                        checked = settings.staffCanEditContact,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_staff_edit_contact",
                        onCheckedChange = { onUpdateSettings(settings.copy(staffCanEditContact = it)) }
                    )
                    HorizontalDivider()
                    PermissionSwitchRow(
                        title = "WhatsApp संदेश भेजना",
                        subtitle = "अन्य स्टाफ अभिभावकों को WhatsApp संदेश भेज सकते हैं",
                        checked = settings.staffCanSendWhatsApp,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_staff_whatsapp",
                        onCheckedChange = { onUpdateSettings(settings.copy(staffCanSendWhatsApp = it)) }
                    )
                    HorizontalDivider()
                    PermissionSwitchRow(
                        title = "मोबाइल GPS लोकेशन ट्रैकिंग",
                        subtitle = "स्टाफ लोकेशन चेक-इन व मैप ट्रैकिंग",
                        checked = settings.staffCanTrackLocation,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_staff_location",
                        onCheckedChange = { onUpdateSettings(settings.copy(staffCanTrackLocation = it)) }
                    )
                }
            }
        }

        // 3. Student & Parent Permissions
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "विद्यार्थी / अभिभावक अधिकार (Student & Parent Permissions)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    PermissionSwitchRow(
                        title = "उपस्थिति स्थिति देखना (View Attendance)",
                        subtitle = "विद्यार्थी और अभिभावक उपस्थिति रिकॉर्ड देख सकते हैं",
                        checked = settings.studentParentCanViewAttendance,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_sp_view_attendance",
                        onCheckedChange = { onUpdateSettings(settings.copy(studentParentCanViewAttendance = it)) }
                    )
                    HorizontalDivider()
                    PermissionSwitchRow(
                        title = "लाइव मोबाइल GPS लोकेशन शेयर करना",
                        subtitle = "स्कूल बस / घर से सुरक्षित GPS चेक-इन दर्ज करना",
                        checked = settings.studentParentCanShareLocation,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_sp_share_location",
                        onCheckedChange = { onUpdateSettings(settings.copy(studentParentCanShareLocation = it)) }
                    )
                    HorizontalDivider()
                    PermissionSwitchRow(
                        title = "संपर्क नंबर एडिट करना (Edit Contact)",
                        subtitle = "अभिभावक अपना मोबाइल नंबर व पता अपडेट कर सकते हैं",
                        checked = settings.studentParentCanEditContact,
                        enabled = isActualPrincipal && !isBusy,
                        tag = "perm_sp_edit_contact",
                        onCheckedChange = { onUpdateSettings(settings.copy(studentParentCanEditContact = it)) }
                    )
                }
            }
        }

        // Multi-Role User Access Management (Principal/Admin Only)
        if (isActualPrincipal) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "भूमिका के साथ यूज़र जोड़ें (Assign Role by UID)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "शिक्षक, स्टाफ, विद्यार्थी, अभिभावक या एडमिन को UID व भूमिका सौंपें",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ASSIGNABLE_ROLES) { role ->
                                FilterChip(
                                    selected = selectedAssignRole == role,
                                    onClick = { selectedAssignRole = role },
                                    label = { Text(role.englishLabel) },
                                    modifier = Modifier.testTag("assign_role_chip_${role.name}")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newMemberUid,
                                onValueChange = { newMemberUid = it },
                                label = { Text("यूज़र UID (${selectedAssignRole.englishLabel})") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("authorize_teacher_uid_input")
                            )
                            Button(
                                onClick = {
                                    if (newMemberUid.isNotBlank()) {
                                        onAuthorizeMemberWithRole(newMemberUid.trim(), selectedAssignRole)
                                        newMemberUid = ""
                                    }
                                },
                                enabled = !isBusy && newMemberUid.trim().length >= 6,
                                modifier = Modifier.testTag("authorize_teacher_button")
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = "यूज़र जोड़ें", modifier = Modifier.size(18.dp))
                            }
                        }

                        val otherMembers = settings.authorizedUids.filter { it != settings.ownerId }
                        if (otherMembers.isNotEmpty()) {
                            otherMembers.forEach { memberUid ->
                                val memberRole = StaffRole.safeValueOf(settings.roleByUid[memberUid])
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = memberUid,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = "भूमिका: ${memberRole.hindiLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(onClick = { onRevokeTeacherUid(memberUid) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "एक्सेस हटाएं", tint = CrimsonAbsent)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        // Sign Out Button
        item {
            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAbsent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("लॉगआउट करें (Sign Out)")
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun PermissionSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(tag)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AdminPanelScreenPreview() {
    SandipaniSchoolTheme {
        AdminPanelScreen(
            settings = SchoolSettings(ownerId = "principal_001", authorizedUids = listOf("principal_001")),
            staffProfile = StaffProfile(
                userId = "principal_001",
                ownerId = "principal_001",
                displayName = "दिलीप जायसवाल",
                email = "jaiswaldilip8@gmail.com",
                role = StaffRole.PRINCIPAL.name
            ),
            currentUserId = "principal_001",
            isActualPrincipal = true,
            previewTeacherMode = false,
            isBusy = false,
            onUpdateSettings = {},
            onToggleTeacherPreview = {},
            onAuthorizeTeacherUid = {},
            onRevokeTeacherUid = {},
            onShowMessage = {},
            onSignOut = {}
        )
    }
}
