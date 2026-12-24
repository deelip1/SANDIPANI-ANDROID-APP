package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.LoginPortalChoice
import com.example.auth.PendingPortalCredentials
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoDark
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SandipaniSchoolTheme

enum class AuthLoginMode(val hindiLabel: String) {
    GOOGLE_EMAIL("Google / ईमेल"),
    USER_ID_PASSWORD("यूज़र ID / ईमेल व पासवर्ड")
}

@Composable
fun AuthScreen(
    onAuthSuccess: (LoginPortalChoice, PendingPortalCredentials?) -> Unit,
    currentZoomLabel: String = "100%",
    onOpenZoomDialog: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var selectedPortal by remember { mutableStateOf(LoginPortalChoice.ADMIN_PRINCIPAL) }
    var loginMode by remember { mutableStateOf(AuthLoginMode.GOOGLE_EMAIL) }
    var userIdentifier by remember { mutableStateOf("") }
    var userPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { onAuthSuccess(selectedPortal, null) },
            onUnauthenticated = { /* Remain on sign-in screen */ },
            scope = scope
        )
    }

    AuthScreenContent(
        selectedPortal = selectedPortal,
        onSelectPortal = { portal ->
            selectedPortal = portal
            errorMessage = null
        },
        loginMode = loginMode,
        onSelectLoginMode = { mode ->
            loginMode = mode
            errorMessage = null
        },
        userIdentifier = userIdentifier,
        onUserIdentifierChange = {
            userIdentifier = it
            errorMessage = null
        },
        userPassword = userPassword,
        onUserPasswordChange = {
            userPassword = it
            errorMessage = null
        },
        showPassword = showPassword,
        onToggleShowPassword = { showPassword = !showPassword },
        isLoading = isLoading,
        errorMessage = errorMessage,
        onSignInClick = {
            errorMessage = null
            val pendingCreds = if (loginMode == AuthLoginMode.USER_ID_PASSWORD) {
                val trimmedId = userIdentifier.trim()
                if (trimmedId.isBlank()) {
                    errorMessage = "कृपया अपना यूनिक यूज़र ID (जैसे TCH-1001) या ईमेल दर्ज करें।"
                    return@AuthScreenContent
                }
                if (userPassword.isEmpty()) {
                    errorMessage = "कृपया एडमिन द्वारा दिया गया पासवर्ड दर्ज करें।"
                    return@AuthScreenContent
                }
                PendingPortalCredentials(identifier = trimmedId, password = userPassword)
            } else {
                null
            }
            isLoading = true
            val portalAtClick = selectedPortal
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isLoading = false
                    onAuthSuccess(portalAtClick, pendingCreds)
                },
                onAuthError = { msg ->
                    isLoading = false
                    errorMessage = msg
                },
                scope = scope,
                onAuthCancelled = {
                    isLoading = false
                }
            )
        },
        currentZoomLabel = currentZoomLabel,
        onOpenZoomDialog = onOpenZoomDialog
    )
}

@Composable
fun AuthScreenContent(
    selectedPortal: LoginPortalChoice,
    onSelectPortal: (LoginPortalChoice) -> Unit,
    isLoading: Boolean,
    errorMessage: String?,
    onSignInClick: () -> Unit,
    modifier: Modifier = Modifier,
    loginMode: AuthLoginMode = AuthLoginMode.GOOGLE_EMAIL,
    onSelectLoginMode: (AuthLoginMode) -> Unit = {},
    userIdentifier: String = "",
    onUserIdentifierChange: (String) -> Unit = {},
    userPassword: String = "",
    onUserPasswordChange: (String) -> Unit = {},
    showPassword: Boolean = false,
    onToggleShowPassword: () -> Unit = {},
    currentZoomLabel: String = "100%",
    onOpenZoomDialog: (() -> Unit)? = null
) {
    val accentCircleColor = SaffronGold.copy(alpha = 0.14f)
    val glowCircleColor = Color.White.copy(alpha = 0.08f)
    var showPrivacyCharter by remember { mutableStateOf(false) }

    if (showPrivacyCharter) {
        com.example.ui.components.PrivacyCharterDialog(
            onDismiss = { showPrivacyCharter = false }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(RoyalIndigoDark, RoyalIndigo, MaterialTheme.colorScheme.background)
                )
            )
            .drawBehind {
                drawCircle(
                    color = accentCircleColor,
                    radius = size.minDimension * 0.42f,
                    center = Offset(size.width * 0.92f, size.height * 0.08f)
                )
                drawCircle(
                    color = glowCircleColor,
                    radius = size.minDimension * 0.34f,
                    center = Offset(size.width * 0.08f, size.height * 0.22f)
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (onOpenZoomDialog != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Surface(
                        onClick = onOpenZoomDialog,
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("auth_zoom_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatSize,
                                contentDescription = "ऐप ज़ूम / टेक्स्ट साइज़ बदलें",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "ज़ूम: $currentZoomLabel",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Compact Official School Banner Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_school_banner),
                        contentDescription = SCHOOL_FULL_NAME_EN,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(114.dp)
                            .testTag("auth_official_school_banner")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(RoyalIndigoDark)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_school_logo),
                                contentDescription = SCHOOL_FULL_NAME_HI,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(3.dp)
                                    .testTag("auth_official_school_logo")
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = SCHOOL_FULL_NAME_HI,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Firebase सुरक्षित स्टाफ लॉगिन • शाजापुर",
                                style = MaterialTheme.typography.labelSmall,
                                color = SaffronContainer
                            )
                        }
                    }
                }
            }

            // Role-Based Firebase Login Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "भूमिका चुनें और लॉगिन करें (Role Login)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Firebase Authentication द्वारा भूमिका-आधारित पहुँच",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Interactive Role Selector: Admin/Principal, Teacher & Staff, Student/Parent
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RolePortalOptionCard(
                            portal = LoginPortalChoice.ADMIN_PRINCIPAL,
                            icon = Icons.Default.AdminPanelSettings,
                            selected = selectedPortal == LoginPortalChoice.ADMIN_PRINCIPAL,
                            accentColor = MaterialTheme.colorScheme.primary,
                            accentContainer = MaterialTheme.colorScheme.primaryContainer,
                            onClick = { onSelectPortal(LoginPortalChoice.ADMIN_PRINCIPAL) },
                            modifier = Modifier.weight(1f)
                        )
                        RolePortalOptionCard(
                            portal = LoginPortalChoice.TEACHER,
                            icon = Icons.Default.School,
                            selected = selectedPortal == LoginPortalChoice.TEACHER,
                            accentColor = SaffronGold,
                            accentContainer = SaffronContainer,
                            onClick = { onSelectPortal(LoginPortalChoice.TEACHER) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RolePortalOptionCard(
                            portal = LoginPortalChoice.STUDENT_PARENT,
                            icon = Icons.Default.Groups,
                            selected = selectedPortal == LoginPortalChoice.STUDENT_PARENT,
                            accentColor = EmeraldPresent,
                            accentContainer = EmeraldPresentContainer,
                            onClick = { onSelectPortal(LoginPortalChoice.STUDENT_PARENT) },
                            modifier = Modifier.weight(1f)
                        )
                        RolePortalOptionCard(
                            portal = LoginPortalChoice.TRANSPORT_CREW,
                            icon = Icons.Default.DirectionsBus,
                            selected = selectedPortal == LoginPortalChoice.TRANSPORT_CREW,
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            accentContainer = MaterialTheme.colorScheme.tertiaryContainer,
                            onClick = { onSelectPortal(LoginPortalChoice.TRANSPORT_CREW) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Login Method Switcher: Google/Email vs Unique User ID / Email + Password
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_login_mode_switcher")
                    ) {
                        AuthLoginMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = loginMode == mode,
                                onClick = { onSelectLoginMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = AuthLoginMode.entries.size
                                ),
                                icon = {
                                    Icon(
                                        imageVector = if (mode == AuthLoginMode.GOOGLE_EMAIL) Icons.Default.Email else Icons.Default.Key,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("auth_mode_${mode.name}")
                            ) {
                                Text(
                                    text = mode.hindiLabel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    if (loginMode == AuthLoginMode.USER_ID_PASSWORD) {
                        OutlinedTextField(
                            value = userIdentifier,
                            onValueChange = onUserIdentifierChange,
                            label = { Text("यूनिक यूज़र ID या ईमेल (User ID / Email)") },
                            placeholder = { Text("TCH-1001 या teacher@gmail.com") },
                            leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_user_id_or_email_input")
                        )
                        OutlinedTextField(
                            value = userPassword,
                            onValueChange = onUserPasswordChange,
                            label = { Text("पासवर्ड (Password)") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = onToggleShowPassword) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "पासवर्ड दिखाएँ / छिपाएँ"
                                    )
                                }
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_password_input")
                        )
                        Text(
                            text = "सुरक्षित सत्यापन: Google सत्र जुड़ने के तुरंत बाद आपका यूनिक ID / ईमेल व पासवर्ड Firestore एन्क्रिप्टेड हैश से सत्यापित होगा।",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_error_banner")
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    // Primary Firebase Auth Google Sign-In CTA (immediately visible above the fold)
                    Button(
                        onClick = onSignInClick,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when (selectedPortal) {
                                LoginPortalChoice.ADMIN_PRINCIPAL -> MaterialTheme.colorScheme.primary
                                LoginPortalChoice.TEACHER -> SaffronGold
                                LoginPortalChoice.STUDENT_PARENT -> EmeraldPresent
                                LoginPortalChoice.TRANSPORT_CREW -> MaterialTheme.colorScheme.tertiary
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Firebase साइन-इन सत्यापन हो रहा है...")
                        } else {
                            Icon(
                                imageVector = Icons.Default.Login,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (loginMode == AuthLoginMode.USER_ID_PASSWORD) {
                                    "सत्यापित कर लॉगिन करें (ID / Email + Password)"
                                } else {
                                    when (selectedPortal) {
                                        LoginPortalChoice.ADMIN_PRINCIPAL -> "Sign in as Admin / Principal (Google Email)"
                                        LoginPortalChoice.TEACHER -> "Sign in as Teacher / Staff (Google Email)"
                                        LoginPortalChoice.STUDENT_PARENT -> "Sign in as Student / Parent (Google Email)"
                                        LoginPortalChoice.TRANSPORT_CREW -> "Sign in as Bus Staff / Driver / Conductor (Google Email)"
                                    }
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Dynamic Role Capability Matrix
                    AnimatedContent(
                        targetState = selectedPortal,
                        label = "role_capabilities_panel"
                    ) { portal ->
                        RoleCapabilitiesCard(portal = portal)
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Surface(
                        color = EmeraldPresentContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = EmeraldPresent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "सर्वर-साइड भूमिका सुरक्षा: लॉगिन के बाद आपका खाता Firestore staff_profiles से सत्यापित होता है। Teacher खाते से Admin/Principal एक्सेस नहीं मिल सकता।",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Text(
                        text = "केवल अधिकृत विद्यालय स्टाफ के लिए Firebase Google प्रमाणीकरण",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    androidx.compose.material3.TextButton(
                        onClick = { showPrivacyCharter = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("auth_privacy_charter_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "Privacy Charter",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "डेटा गोपनीयता चार्टर / Privacy Charter (DPDP Act 2023)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RolePortalOptionCard(
    portal: LoginPortalChoice,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    accentContainer: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accentContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .heightIn(min = 96.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(portal.testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (selected) accentColor else MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) Color.White else accentColor,
                        modifier = Modifier.size(19.dp)
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "चयनित",
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = portal.hindiTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = portal.englishTitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RoleCapabilitiesCard(portal: LoginPortalChoice) {
    val items = when (portal) {
        LoginPortalChoice.ADMIN_PRINCIPAL -> listOf(
            true to "प्रिंसिपल विज़ुअल डैशबोर्ड, चार्ट्स, जन्मदिन सूचना व AI सहायक",
            true to "शिक्षक, अन्य स्टाफ, विद्यार्थी व अभिभावक की अनुमतियां (Permissions) सेट करना",
            true to "विद्यार्थी रिकॉर्ड जोड़ना, CSV/Excel इम्पोर्ट, Edit, Delete और WhatsApp ग्रुप",
            true to "लाइव मोबाइल GPS लोकेशन ट्रैकिंग व PDF / Excel / CSV रिपोर्ट एक्सपोर्ट"
        )
        LoginPortalChoice.TEACHER -> listOf(
            true to "दैनिक कक्षावार उपस्थिति एवं कक्षा WhatsApp ग्रुप में 1-टैप शेयरिंग",
            true to "विद्यार्थी डैशबोर्ड, डायरेक्ट WhatsApp मैसेजिंग व जन्मदिन शुभकामनाएँ",
            true to "लाइव GPS लोकेशन चेक-इन, Gemini AI गाइड व प्रिंसिपल द्वारा प्रदत्त Edit अधिकार",
            false to "एडमिन रोल व परमिशन सेटिंग्स केवल Admin / Principal के लिए सुरक्षित"
        )
        LoginPortalChoice.STUDENT_PARENT -> listOf(
            true to "विद्यालय उपस्थिति स्थिति, कक्षा WhatsApp ग्रुप व जन्मदिन शुभकामनाएँ",
            true to "सुरक्षित लाइव मोबाइल GPS लोकेशन चेक-इन (Google Maps लिंक सहित)",
            true to "Gemini AI विद्यालय सहायक एवं शाजापुर कैंपस/बस रूट गाइड",
            false to "अन्य विद्यार्थियों के रिकॉर्ड बदलना या एडमिन पैनल लॉक"
        )
        LoginPortalChoice.TRANSPORT_CREW -> listOf(
            true to "केवल अपने आवंटित बस रूट के विद्यार्थियों की बोर्डिंग (आगमन/प्रस्थान) उपस्थिति",
            true to "अपने बस रूट में विद्यार्थियों को जोड़ना व रूट असाइनमेंट प्रबंधन",
            true to "अभिभावक व बस प्रभारी शिक्षक को दिनांक-समय सहित WhatsApp व SMS सूचना",
            false to "विद्यालय के अन्य विद्यार्थी डेटाबेस, दस्तावेज़ व एडमिन सेटिंग्स पूर्णतः लॉक"
        )
    }

    val headerTitle = when (portal) {
        LoginPortalChoice.ADMIN_PRINCIPAL -> "Admin / Principal पोर्टल सुविधाएँ:"
        LoginPortalChoice.TEACHER -> "Teacher / Staff पोर्टल सुविधाएँ:"
        LoginPortalChoice.STUDENT_PARENT -> "Student / Parent पोर्टल सुविधाएँ:"
        LoginPortalChoice.TRANSPORT_CREW -> "Bus Staff / Driver / Conductor (केवल परिवहन) सुविधाएँ:"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("login_role_capabilities_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = headerTitle,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            items.forEach { (allowed, label) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (allowed) Icons.Default.CheckCircle else Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (allowed) EmeraldPresent else CrimsonAbsent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (allowed) MaterialTheme.colorScheme.onSurface else CrimsonAbsent
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AuthScreenAdminPreview() {
    SandipaniSchoolTheme {
        AuthScreenContent(
            selectedPortal = LoginPortalChoice.ADMIN_PRINCIPAL,
            onSelectPortal = {},
            isLoading = false,
            errorMessage = null,
            onSignInClick = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AuthScreenTeacherPreview() {
    SandipaniSchoolTheme {
        AuthScreenContent(
            selectedPortal = LoginPortalChoice.TEACHER,
            onSelectPortal = {},
            isLoading = false,
            errorMessage = null,
            onSignInClick = {}
        )
    }
}
