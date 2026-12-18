package com.example.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SCHOOL_FULL_NAME_HI

import androidx.compose.foundation.layout.ColumnScope

/**
 * Top-level destinations for the Sandipani Vidyalaya Shajapur navigation scaffold.
 */
enum class MainTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    DASHBOARD("dashboard", "होम", Icons.Default.Dashboard, "nav_dashboard"),
    TIMETABLE("timetable", "सारिणी", Icons.Default.Schedule, "nav_timetable"),
    ATTENDANCE("attendance", "उपस्थिति", Icons.Default.FactCheck, "nav_attendance"),
    STUDENTS("students", "छात्र", Icons.Default.Groups, "nav_students"),
    BIRTHDAYS("birthdays", "जन्मदिन", Icons.Default.Cake, "nav_birthdays"),
    TRANSPORT("transport", "बस", Icons.Default.DirectionsBus, "nav_transport"),
    REPORTS("reports", "रिपोर्ट", Icons.Default.Assessment, "nav_reports"),
    ADMIN("admin", "एडमिन", Icons.Default.AdminPanelSettings, "nav_admin")
}

/**
 * Adaptive Material 3 root navigation scaffold for the authenticated school workspace.
 * Automatically switches between a bottom [NavigationBar] on compact phones and a side
 * [NavigationRail] on medium/expanded foldables and tablets while respecting [WindowInsets.safeDrawing].
 */
@Composable
fun SchoolNavigationScaffold(
    visibleTabs: List<MainTab>,
    currentTab: MainTab,
    actingAsPrincipal: Boolean,
    onSelectTab: (MainTab) -> Unit,
    snackbarHostState: SnackbarHostState,
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(effectiveTab: MainTab) -> Unit
) {
    val safeTabs = visibleTabs.ifEmpty { listOf(MainTab.DASHBOARD) }
    val effectiveTab = if (currentTab in safeTabs) currentTab else safeTabs.first()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("school_navigation_scaffold")
    ) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = topBar,
            bottomBar = {
                if (!useNavRail) {
                    val currentDensity = androidx.compose.ui.platform.LocalDensity.current
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                            density = currentDensity.density,
                            fontScale = currentDensity.fontScale.coerceIn(0.85f, 1.12f)
                        )
                    ) {
                        NavigationBar(
                            tonalElevation = 4.dp,
                            modifier = Modifier.testTag("school_bottom_nav_bar")
                        ) {
                            safeTabs.forEach { tab ->
                                val tabLabel = resolveTabLabel(tab, actingAsPrincipal)
                                val tabIcon = resolveTabIcon(tab, actingAsPrincipal)
                                NavigationBarItem(
                                    selected = effectiveTab == tab,
                                    onClick = { onSelectTab(tab) },
                                    icon = { Icon(tabIcon, contentDescription = tabLabel) },
                                    label = {
                                        Text(
                                            text = tabLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    alwaysShowLabel = true,
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    val currentDensity = androidx.compose.ui.platform.LocalDensity.current
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                            density = currentDensity.density,
                            fontScale = currentDensity.fontScale.coerceIn(0.85f, 1.18f)
                        )
                    ) {
                        NavigationRail(
                            modifier = Modifier.testTag("school_navigation_rail")
                        ) {
                            safeTabs.forEach { tab ->
                                val tabLabel = resolveTabLabel(tab, actingAsPrincipal)
                                val tabIcon = resolveTabIcon(tab, actingAsPrincipal)
                                NavigationRailItem(
                                    selected = effectiveTab == tab,
                                    onClick = { onSelectTab(tab) },
                                    icon = { Icon(tabIcon, contentDescription = tabLabel) },
                                    label = {
                                        Text(
                                            text = tabLabel,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    content(effectiveTab)
                }
            }
        }
    }
}

/**
 * Resilient Material 3 fallback UI root rendered if cloud/Firebase startup throws an unexpected error,
 * preventing blank screens or hard crashes on launch and allowing instant user retry.
 */
@Composable
fun AppStartupRecoveryScaffold(
    errorMessage: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        modifier = modifier
            .fillMaxSize()
            .testTag("startup_recovery_scaffold")
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            ElevatedCard(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = "Startup warning",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    Text(
                        text = SCHOOL_FULL_NAME_HI,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = "ऐप प्रारंभ करने में अस्थायी समस्या आई है",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = errorMessage.ifBlank {
                            "कृपया इंटरनेट कनेक्शन जांचें और पुनः प्रयास करें।"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("startup_retry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(text = "पुनः प्रयास करें / Retry")
                    }
                }
            }
        }
    }
}

private fun resolveTabLabel(tab: MainTab, actingAsPrincipal: Boolean): String =
    if (tab == MainTab.ADMIN && !actingAsPrincipal) "प्रोफ़ाइल" else tab.label

private fun resolveTabIcon(tab: MainTab, actingAsPrincipal: Boolean): ImageVector =
    if (tab == MainTab.ADMIN && !actingAsPrincipal) Icons.Default.ManageAccounts else tab.icon
