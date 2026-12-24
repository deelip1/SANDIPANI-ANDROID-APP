package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.layout.ContentScale
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceModificationAudit
import com.example.data.model.AttendanceRecord
import com.example.data.model.ClassTeacherBusConfirmation
import com.example.data.model.DocumentType
import com.example.data.model.EduPortalStatus
import com.example.data.model.EffectivePermissions
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.AttendanceNoticeStatus
import com.example.data.model.Student
import com.example.data.model.StudentAttendanceNotice
import com.example.data.model.StudentDailyTimelineEvent
import com.example.data.model.StudentDocument
import com.example.data.model.StudentGender
import com.example.data.model.StudentTimelineEventType
import com.example.data.model.TransportAttendanceRecord
import com.example.data.model.TransportMode
import com.example.data.model.UdiseStatus
import com.example.ui.viewmodel.SchoolViewModel
import com.example.util.AdvancedAttendanceAndPermissionHelper
import com.example.ui.components.DirectWhatsAppComposerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FullScreenZoomablePhotoDialog
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.components.StudentAttendanceOverviewCard
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.CommunicationAndLocationHelper
import com.example.util.MediaStorageHelper
import com.example.util.PrintableAttendanceReportData
import com.example.util.StudentAttendanceAnalyticsHelper
import com.example.util.StudentContactFilter
import com.example.util.StudentDatabaseHelper
import com.example.util.StudentSortOption
import com.example.util.TeacherClassAccessScope
import java.util.Locale

import androidx.compose.material.icons.filled.SwapHoriz
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.ui.components.WhatsAppShareFallbackDialog
import com.example.util.CentralizedPermissionService
import com.example.util.WhatsAppShareOutcome

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentsListScreen(
    allStudents: List<Student>,
    filteredStudents: List<Student>,
    searchQuery: String,
    selectedClass: String,
    selectedSection: String,
    onSearchQueryChange: (String) -> Unit,
    onSelectClass: (String) -> Unit,
    onSelectSection: (String) -> Unit,
    onClearFilters: () -> Unit,
    permissions: EffectivePermissions,
    onAddStudent: () -> Unit,
    onBatchImport: () -> Unit = {},
    onSelectStudent: (Student) -> Unit,
    modifier: Modifier = Modifier,
    schoolName: String = SCHOOL_FULL_NAME_HI,
    classWhatsAppGroups: Map<String, String> = emptyMap(),
    onOpenClassWhatsAppGroup: (className: String, section: String, defaultMessage: String) -> Unit = { _, _, _ -> },
    onShowMessage: (String) -> Unit = {},
    isBusy: Boolean = false,
    onQuickCreateStudent: (student: Student, onDone: (Boolean) -> Unit) -> Unit = { _, _ -> },
    onQuickUpdateStudent: (existing: Student, updated: Student, onDone: (Boolean) -> Unit) -> Unit = { _, _, _ -> },
    onDeleteStudent: (student: Student, onDone: (Boolean) -> Unit) -> Unit = { _, _ -> },
    onOpenFullEditForm: (Student) -> Unit = {},
    onOpenStudentIdCards: (String?) -> Unit = {},
    onOpenSectionEAudit: () -> Unit = {},
    teacherAccessScope: TeacherClassAccessScope = TeacherClassAccessScope.UNRESTRICTED,
    canEditStudent: (Student) -> Boolean = { permissions.actingAsPrincipal || permissions.canEditAnyStudentField },
    canAddInCurrentScope: Boolean = permissions.canAddStudent,
    availableSchoolClasses: List<String> = SCHOOL_CLASSES,
    availableSchoolSections: List<String> = SCHOOL_SECTIONS,
    onBulkMoveStudents: ((studentIds: Set<String>, targetClass: String, targetSection: String, onDone: (Boolean) -> Unit) -> Unit)? = null,
    attendanceNotices: List<StudentAttendanceNotice> = emptyList(),
    studentAttendancePctById: Map<String, Double> = emptyMap(),
    lowAttendanceThresholdPct: Double = 70.0,
    onOpenStudentNotices: (String) -> Unit = {},
    onOpenStudentDirectory: (initialClass: String, initialSection: String) -> Unit = { _, _ -> },
    onOpenMinorityAutoIdentify: (() -> Unit)? = null,
    onOpenMinorityReport: (() -> Unit)? = null,
    busRoutes: List<com.example.data.model.BusRoute> = emptyList(),
    resolvedAcademicDataScope: com.example.data.model.AcademicDataScopeOverride? = null
) {
    val context = LocalContext.current
    val availableClasses = remember(allStudents) {
        listOf("ALL") + allStudents.map { it.className }.distinct()
            .sortedWith(compareBy({ it.toIntOrNull() ?: 99 }, { it }))
    }

    val classCounts = remember(allStudents) {
        allStudents.groupingBy { it.className }.eachCount()
    }

    val availableSections = remember(allStudents, selectedClass) {
        val scoped = if (selectedClass == "ALL") allStudents
        else allStudents.filter { it.className.equals(selectedClass, ignoreCase = true) }
        val sections = scoped.map { it.section }.filter { it.isNotBlank() }.distinct().sorted()
        if (sections.isEmpty()) emptyList() else listOf("ALL") + sections
    }

    var contactFilter by remember { mutableStateOf(StudentContactFilter.ALL) }
    var sortOption by remember { mutableStateOf(StudentSortOption.CLASS_ROLL) }
    var quickDialogVisible by remember { mutableStateOf(false) }
    var quickEditingStudent by remember { mutableStateOf<Student?>(null) }
    var deleteTargetStudent by remember { mutableStateOf<Student?>(null) }
    var desktopSelectedStudentId by remember { mutableStateOf<String?>(null) }

    val contactMetrics = remember(filteredStudents) {
        StudentDatabaseHelper.computeContactMetrics(filteredStudents)
    }
    val displayedStudents = remember(filteredStudents, contactFilter, sortOption) {
        StudentDatabaseHelper.filterAndSort(filteredStudents, contactFilter, sortOption)
    }

    val hasActiveFilter = searchQuery.isNotBlank() ||
        selectedClass != "ALL" ||
        selectedSection != "ALL" ||
        contactFilter != StudentContactFilter.ALL
    val canWhatsAppStudent: (Student) -> Boolean = remember(
        permissions,
        teacherAccessScope,
        resolvedAcademicDataScope
    ) {
        { stu ->
            com.example.util.StudentWhatsAppHelper.canTeacherContactStudentViaWhatsApp(
                student = stu,
                permissions = permissions,
                teacherClassAccessScope = teacherAccessScope,
                resolvedAcademicDataScope = resolvedAcademicDataScope
            )
        }
    }
    val canMessage = permissions.isSuperAdminOwner || permissions.canSendWhatsApp
    val overallContactMetrics = remember(allStudents) {
        StudentDatabaseHelper.computeContactMetrics(allStudents)
    }

    var isWhatsAppSelectMode by remember { mutableStateOf(false) }
    var isBulkMoveSelectMode by remember { mutableStateOf(false) }
    val isAnySelectMode = isWhatsAppSelectMode || isBulkMoveSelectMode
    val selectedStudentIds = remember { mutableStateListOf<String>() }
    var composerTargetStudents by remember { mutableStateOf<List<Student>?>(null) }
    var showBulkMoveDialog by remember { mutableStateOf(false) }
    var whatsAppFallbackState by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    val canBulkMove = onBulkMoveStudents != null && (permissions.actingAsPrincipal || permissions.canEditAnyStudentField)

    fun launchEmailIntent(student: Student) {
        val emailAddress = student.email.trim()
        if (emailAddress.isBlank()) {
            onShowMessage("ईमेल आईडी उपलब्ध नहीं है।")
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$emailAddress"))
            context.startActivity(intent)
        }.onFailure {
            onShowMessage("ईमेल ऐप खोलने में त्रुटि।")
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideDesktop = maxWidth >= 840.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = if (selectedStudentIds.isNotEmpty()) 148.dp else 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Student Database Management Dashboard Summary Strip
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_management_dashboard_summary")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "विद्यार्थी डेटाबेस प्रबंधन (Student Database)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "नाम • रोल नंबर • कक्षा • संपर्क विवरण • लाइव Firestore सिंक",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DashboardMiniStat("कुल विद्यार्थी", "${allStudents.size}", Modifier.weight(1f))
                            DashboardMiniStat("कक्षाएं", "${classCounts.size}", Modifier.weight(1f))
                            DashboardMiniStat("मोबाइल उपलब्ध", "${overallContactMetrics.withMobileCount}", Modifier.weight(1f))
                            DashboardMiniStat("ईमेल उपलब्ध", "${overallContactMetrics.withEmailCount}", Modifier.weight(1f))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (canMessage) {
                                OutlinedButton(
                                    onClick = {
                                        isWhatsAppSelectMode = !isWhatsAppSelectMode
                                        if (!isWhatsAppSelectMode) selectedStudentIds.clear()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("toggle_whatsapp_select_mode")
                                ) {
                                    Icon(
                                        imageVector = if (isWhatsAppSelectMode) Icons.Default.Close else Icons.Default.CheckBox,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (isWhatsAppSelectMode) "चयन बंद करें" else "मल्टी WhatsApp",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val cls = if (selectedClass == "ALL") {
                                        allStudents.firstOrNull()?.className ?: "8"
                                    } else {
                                        selectedClass
                                    }
                                    val sec = if (selectedSection == "ALL") "A" else selectedSection
                                    onOpenClassWhatsAppGroup(
                                        cls,
                                        sec,
                                        "📢 कक्षा $cls-$sec सूचना — $schoolName\n"
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_class_whatsapp_group_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Groups,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "कक्षा WhatsApp ग्रुप",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onOpenStudentDirectory(selectedClass, selectedSection) },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("students_open_directory_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.People,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "डायरेक्टरी व्यू (Directory)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = { onOpenStudentIdCards(null) },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("students_open_id_cards_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Badge,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "ID कार्ड + Barcode",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if ((permissions.actingAsPrincipal || permissions.canEditAnyStudentField) && canBulkMove) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        isBulkMoveSelectMode = !isBulkMoveSelectMode
                                        if (isBulkMoveSelectMode) {
                                            isWhatsAppSelectMode = false
                                        }
                                        selectedStudentIds.clear()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("toggle_bulk_move_select_mode_button")
                                ) {
                                    Icon(
                                        imageVector = if (isBulkMoveSelectMode) Icons.Default.Close else Icons.Default.SwapHoriz,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (isBulkMoveSelectMode) "बल्क मूव बंद करें" else "बल्क मूव (Class/Sec)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (onOpenMinorityAutoIdentify != null || onOpenMinorityReport != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (onOpenMinorityAutoIdentify != null) {
                                    OutlinedButton(
                                        onClick = onOpenMinorityAutoIdentify,
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("students_open_minority_auto_identify_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = "अल्पसंख्यक पहचान (Auto)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (onOpenMinorityReport != null) {
                                    OutlinedButton(
                                        onClick = onOpenMinorityReport,
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("students_open_minority_report_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Assessment,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = "अल्पसंख्यक रिपोर्ट",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Search Bar (Name, Class, Section, Roll No, Parent, Mobile, IDs, Village, Bus Route)
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("नाम, कक्षा, सेक्शन (उदा. 8-A), रोल नं. या मोबाइल खोजें...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "खोजें") },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("clear_search_query_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "खोज साफ़ करें")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("students_search_input")
                )
            }

            // Teacher Per-Period View vs Class-Teacher Edit Access Clarity Card
            if (teacherAccessScope.isRestrictedToAssignedClasses) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teacher_student_access_scope_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "शिक्षक एक्सेस नियम (Teacher Access Scope)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (teacherAccessScope.classTeacherClasses.isNotEmpty()) {
                                    "आप अपनी कक्षा-शिक्षक कक्षाओं को एडिट कर सकते हैं तथा आवंटित पीरियड की कक्षाओं के छात्र देख सकते हैं।"
                                } else {
                                    "आवंटित पीरियड / विषय कक्षाओं के विद्यार्थी केवल देखने (View Only) हेतु उपलब्ध हैं। संपादन (Edit) केवल कक्षा शिक्षक कर सकते हैं।"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                teacherAccessScope.classTeacherClasses.forEach { clsKey ->
                                    MiniChip(
                                        icon = Icons.Default.Edit,
                                        text = "कक्षा शिक्षक (Edit): ${clsKey.displayKey}",
                                        bg = EmeraldPresentContainer,
                                        fg = OnEmeraldPresentContainer
                                    )
                                }
                                teacherAccessScope.periodViewOnlyClasses.forEach { clsKey ->
                                    MiniChip(
                                        icon = Icons.Default.Lock,
                                        text = "आवंटित पीरियड (View Only): ${clsKey.displayKey}",
                                        bg = SaffronContainer,
                                        fg = SaffronGold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick Action Bar: Quick Add (Name/Roll/Class/Contact), Full Form & Batch Import
            if (canAddInCurrentScope) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                quickEditingStudent = null
                                quickDialogVisible = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("quick_add_student_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "त्वरित प्रविष्टि",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onAddStudent,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("top_add_student_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "पूर्ण फ़ॉर्म",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onBatchImport,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_batch_import_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.UploadFile,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "CSV / Excel",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Class Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(availableClasses) { cls ->
                        val count = if (cls == "ALL") allStudents.size else (classCounts[cls] ?: 0)
                        FilterChip(
                            selected = selectedClass == cls,
                            onClick = { onSelectClass(cls) },
                            label = { Text(if (cls == "ALL") "सभी कक्षाएं ($count)" else "कक्षा $cls ($count)") },
                            modifier = Modifier.testTag("filter_class_$cls")
                        )
                    }
                }
            }

            // Section Filter Chips
            if (availableSections.size > 1) {
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(availableSections) { sec ->
                            FilterChip(
                                selected = selectedSection == sec,
                                onClick = { onSelectSection(sec) },
                                label = { Text(if (sec == "ALL") "सभी सेक्शन" else "सेक्शन $sec") },
                                modifier = Modifier.testTag("filter_section_$sec")
                            )
                        }
                    }
                }
            }

            // Contact Completeness Filters & Database Sort Bar
            if (allStudents.isNotEmpty()) {
                item {
                    StudentDatabaseFilterStrip(
                        contactMetrics = contactMetrics,
                        selectedContactFilter = contactFilter,
                        selectedSortOption = sortOption,
                        onSelectContactFilter = { contactFilter = it },
                        onSelectSortOption = { sortOption = it }
                    )
                }
            }

            // Active Filter / Match Count Bar
            if (allStudents.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (hasActiveFilter) {
                                    "${displayedStudents.size} / ${allStudents.size} विद्यार्थी मिले"
                                } else {
                                    "कुल ${allStudents.size} विद्यार्थी"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("student_search_results_count")
                            )
                        }
                        if (hasActiveFilter) {
                            TextButton(
                                onClick = {
                                    contactFilter = StudentContactFilter.ALL
                                    onClearFilters()
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("clear_student_filters_button")
                            ) {
                                Text("फ़िल्टर साफ़ करें")
                            }
                        }
                    }
                }
            }

            if (teacherAccessScope.isRestrictedToAssignedClasses && !teacherAccessScope.hasAnyAccess) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Lock,
                        title = "कोई कक्षा या सेक्शन आवंटित नहीं है",
                        description = CentralizedPermissionService.UNASSIGNED_CLASS_MESSAGE,
                        action = null
                    )
                }
            } else if (displayedStudents.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.People,
                        title = if (allStudents.isEmpty()) "कोई विद्यार्थी दर्ज नहीं है" else "खोज के अनुसार कोई विद्यार्थी नहीं मिला",
                        description = if (allStudents.isEmpty())
                            "विद्यार्थियों का नाम, रोल नंबर, कक्षा और संपर्क विवरण Firestore में जोड़ने के लिए '+' या 'त्वरित प्रविष्टि' दबाएं।"
                        else
                            "कृपया अन्य नाम, कक्षा, सेक्शन या संपर्क फ़िल्टर आज़माएं।",
                        action = when {
                            allStudents.isEmpty() && canAddInCurrentScope -> {
                                {
                                    Button(
                                        onClick = {
                                            quickEditingStudent = null
                                            quickDialogVisible = true
                                        },
                                        modifier = Modifier.testTag("empty_add_student_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("नया विद्यार्थी जोड़ें")
                                    }
                                }
                            }
                            hasActiveFilter -> {
                                {
                                    OutlinedButton(
                                        onClick = {
                                            contactFilter = StudentContactFilter.ALL
                                            onClearFilters()
                                        },
                                        modifier = Modifier.testTag("empty_reset_filters_button")
                                    ) {
                                        Text("सभी विद्यार्थी दिखाएं (Reset)")
                                    }
                                }
                            }
                            else -> null
                        }
                    )
                }
            } else if (isWideDesktop && !isAnySelectMode) {
                item {
                    StudentDatabaseDesktopTable(
                        students = displayedStudents,
                        selectedStudentId = desktopSelectedStudentId,
                        permissions = permissions,
                        canSendWhatsApp = canMessage,
                        canWhatsAppStudent = canWhatsAppStudent,
                        schoolNameHi = schoolName,
                        onShowMessage = onShowMessage,
                        canEditStudent = canEditStudent,
                        onSelectRow = { desktopSelectedStudentId = it.id },
                        onOpenFullProfile = onSelectStudent,
                        onQuickEdit = { stu ->
                            quickEditingStudent = stu
                            quickDialogVisible = true
                        },
                        onRequestDelete = { stu -> deleteTargetStudent = stu },
                        onCallStudent = { stu ->
                            val phone = stu.mobileNumber
                                .ifBlank { stu.alternateMobile }
                                .ifBlank { stu.extraPhoneCandidates.firstOrNull { it.isNotBlank() }.orEmpty() }
                            CommunicationAndLocationHelper.openPhoneDialer(context, phone)
                                .onFailure { onShowMessage(it.localizedMessage ?: "मान्य मोबाइल नंबर उपलब्ध नहीं है।") }
                        },
                        onWhatsAppStudent = { stu -> composerTargetStudents = listOf(stu) },
                        onEmailStudent = { stu -> launchEmailIntent(stu) },
                        onOpenMaps = { stu ->
                            val query = listOf(stu.villageName, stu.address, "Shajapur, Madhya Pradesh")
                                .filter { it.isNotBlank() }
                                .joinToString(", ")
                            CommunicationAndLocationHelper.openGoogleMapsAddress(context, query)
                                .onFailure { onShowMessage("Google Maps खोलने में त्रुटि।") }
                        }
                    )
                }
            } else {
                items(displayedStudents, key = { it.id }) { student ->
                    val isSelected = selectedStudentIds.contains(student.id)
                    val studentEditable = canEditStudent(student)
                    val isPeriodReadOnly = teacherAccessScope.isRestrictedToAssignedClasses && !studentEditable
                    val latestStudentNotice = remember(attendanceNotices, student.id) {
                        attendanceNotices.firstOrNull {
                            it.studentId == student.id && it.statusEnum != AttendanceNoticeStatus.RESOLVED
                        } ?: attendanceNotices.firstOrNull { it.studentId == student.id }
                    }
                    val studentPct = studentAttendancePctById[student.id]
                    StudentListCard(
                        student = student,
                        isSelectMode = isAnySelectMode,
                        isSelected = isSelected,
                        canSendWhatsApp = canWhatsAppStudent(student),
                        canQuickEdit = studentEditable,
                        canDelete = permissions.canDeleteStudent && studentEditable,
                        isPeriodViewOnly = isPeriodReadOnly,
                        latestAttendanceNotice = latestStudentNotice,
                        latestAttendancePct = studentPct,
                        lowAttendanceThresholdPct = lowAttendanceThresholdPct,
                        onOpenNoticeHistory = { onOpenStudentNotices(student.id) },
                        onToggleSelect = {
                            if (isSelected) selectedStudentIds.remove(student.id)
                            else selectedStudentIds.add(student.id)
                        },
                        onClick = {
                            if (isAnySelectMode) {
                                if (isSelected) selectedStudentIds.remove(student.id)
                                else selectedStudentIds.add(student.id)
                            } else {
                                onSelectStudent(student)
                            }
                        },
                        onQuickEdit = {
                            quickEditingStudent = student
                            quickDialogVisible = true
                        },
                        onRequestDelete = { deleteTargetStudent = student },
                        onDirectWhatsApp = {
                            if (!com.example.util.StudentWhatsAppHelper.hasValidStudentWhatsAppPhone(student)) {
                                onShowMessage("${student.name}: नंबर दर्ज नहीं (मान्य 10-अंकीय मोबाइल नंबर उपलब्ध नहीं)")
                            } else {
                                composerTargetStudents = listOf(student)
                            }
                        },
                        onCallStudent = {
                            val phone = student.mobileNumber
                                .ifBlank { student.alternateMobile }
                                .ifBlank { student.extraPhoneCandidates.firstOrNull { it.isNotBlank() }.orEmpty() }
                            CommunicationAndLocationHelper.openPhoneDialer(context, phone)
                                .onFailure { onShowMessage(it.localizedMessage ?: "मान्य मोबाइल नंबर उपलब्ध नहीं है।") }
                        },
                        onEmailStudent = { launchEmailIntent(student) },
                        onOpenLocationMap = {
                            val query = listOf(student.villageName, student.address, "Shajapur, Madhya Pradesh")
                                .filter { it.isNotBlank() }
                                .joinToString(", ")
                            CommunicationAndLocationHelper.openGoogleMapsAddress(context, query)
                                .onFailure { onShowMessage("Google Maps खोलने में त्रुटि।") }
                        }
                    )
                }
            }
        }

        if (isAnySelectMode) {
            val selectedObjects = remember(allStudents, selectedStudentIds.size) {
                allStudents.filter { selectedStudentIds.contains(it.id) }
            }
            val visibleIds = remember(displayedStudents) { displayedStudents.map { it.id } }
            val allVisibleSelected = visibleIds.isNotEmpty() && visibleIds.all { selectedStudentIds.contains(it) }
            Surface(
                tonalElevation = 8.dp,
                shadowElevation = 10.dp,
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = {
                            if (allVisibleSelected) {
                                selectedStudentIds.removeAll(visibleIds.toSet())
                            } else {
                                visibleIds.forEach { id ->
                                    if (!selectedStudentIds.contains(id)) selectedStudentIds.add(id)
                                }
                            }
                        },
                        modifier = Modifier.testTag("select_all_visible_students_button")
                    ) {
                        Text(if (allVisibleSelected) "सभी हटाएं" else "सभी चुनें (${visibleIds.size})")
                    }
                    if (isBulkMoveSelectMode) {
                        Button(
                            onClick = { showBulkMoveDialog = true },
                            enabled = selectedObjects.isNotEmpty() && !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_bulk_move_confirm_dialog_button")
                        ) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("बल्क मूव करें (${selectedObjects.size})")
                        }
                    } else {
                        Button(
                            onClick = { composerTargetStudents = selectedObjects },
                            enabled = selectedObjects.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("send_selected_students_whatsapp_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("WhatsApp भेजें (${selectedObjects.size})")
                        }
                    }
                }
            }
        } else if (canAddInCurrentScope) {
            FloatingActionButton(
                onClick = onAddStudent,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
                    .testTag("fab_add_student")
            ) {
                Icon(Icons.Default.Add, contentDescription = "नया विद्यार्थी जोड़ें")
            }
        }
    }

    if (showBulkMoveDialog && onBulkMoveStudents != null && selectedStudentIds.isNotEmpty()) {
        val targetClasses = remember(availableSchoolClasses, allStudents) {
            (availableSchoolClasses + allStudents.map { it.className })
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .sortedWith(compareBy({ it.toIntOrNull() ?: 99 }, { it }))
        }
        val targetSections = remember(availableSchoolSections, allStudents) {
            (availableSchoolSections + listOf("A", "B", "C", "D", "E") + allStudents.map { it.section })
                .map { it.trim().uppercase() }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()
        }
        var targetClass by remember(selectedClass) {
            mutableStateOf(
                selectedClass.takeIf { it != "ALL" && it.isNotBlank() }
                    ?: targetClasses.firstOrNull()
                    ?: "6"
            )
        }
        var targetSection by remember(selectedSection) {
            mutableStateOf(
                selectedSection.takeIf { it != "ALL" && it.isNotBlank() }
                    ?: targetSections.firstOrNull()
                    ?: "A"
            )
        }
        AlertDialog(
            onDismissRequest = { if (!isBusy) showBulkMoveDialog = false },
            icon = { Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = {
                Text(
                    text = "${selectedStudentIds.size} चयनित विद्यार्थी स्थानांतरित करें (Bulk Move)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "इन विद्यार्थियों को नई कक्षा व सेक्शन में मूव किया जाएगा। सभी Student ID, उपस्थिति (Attendance) और परीक्षा अंक (Marks) पूर्णतः सुरक्षित रहेंगे।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("लक्ष्य कक्षा चुनें (Target Class):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(targetClasses) { cls ->
                            FilterChip(
                                selected = targetClass.equals(cls, ignoreCase = true),
                                onClick = { targetClass = cls },
                                label = { Text("कक्षा $cls") },
                                modifier = Modifier.testTag("bulk_move_class_$cls")
                            )
                        }
                    }
                    Text("लक्ष्य सेक्शन चुनें (Target Section):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(targetSections) { sec ->
                            FilterChip(
                                selected = targetSection.equals(sec, ignoreCase = true),
                                onClick = { targetSection = sec },
                                label = { Text("सेक्शन $sec") },
                                modifier = Modifier.testTag("bulk_move_section_$sec")
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idsSnapshot = selectedStudentIds.toSet()
                        onBulkMoveStudents(idsSnapshot, targetClass, targetSection) { ok ->
                            if (ok) {
                                showBulkMoveDialog = false
                                isBulkMoveSelectMode = false
                                selectedStudentIds.clear()
                            }
                        }
                    },
                    enabled = !isBusy && targetClass.isNotBlank() && targetSection.isNotBlank(),
                    modifier = Modifier.testTag("confirm_bulk_move_students_button")
                ) {
                    Text("कक्षा $targetClass-$targetSection में मूव करें")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBulkMoveDialog = false },
                    enabled = !isBusy
                ) {
                    Text("रद्द करें")
                }
            }
        )
    }

    val dialogTargets = composerTargetStudents
    if (dialogTargets != null) {
        DirectWhatsAppComposerDialog(
            selectedStudents = dialogTargets,
            schoolName = schoolName,
            onDismiss = { composerTargetStudents = null },
            onSendToStudent = { stu, text ->
                val phone = com.example.util.StudentWhatsAppHelper.resolveNormalizedStudentWhatsAppPhone(stu)
                    ?: stu.mobileNumber.ifBlank { stu.alternateMobile }
                when (val outcome = CommunicationAndLocationHelper.shareToWhatsAppWithOutcome(context, phone, text)) {
                    is WhatsAppShareOutcome.OpenedWhatsApp,
                    is WhatsAppShareOutcome.OpenedBrowserClickToChat,
                    is WhatsAppShareOutcome.OpenedSystemShareSheet -> Unit
                    is WhatsAppShareOutcome.InvalidPhoneNumber -> {
                        whatsAppFallbackState = Triple("", text, outcome.message)
                    }
                    is WhatsAppShareOutcome.EmptyMessage -> {
                        whatsAppFallbackState = Triple(phone, text, outcome.message)
                    }
                    is WhatsAppShareOutcome.Failed -> {
                        whatsAppFallbackState = Triple(phone, text, outcome.message)
                    }
                }
            },
            onShareToGroup = { text ->
                CommunicationAndLocationHelper.shareTextToWhatsAppGroup(context, text)
                    .onFailure {
                        whatsAppFallbackState = Triple("", text, it.localizedMessage ?: "WhatsApp शेयर विफल। नीचे दिए गए विकल्प उपयोग करें।")
                    }
            }
        )
    }

    val pendingWaFallback = whatsAppFallbackState
    if (pendingWaFallback != null) {
        val (phone, msg, reason) = pendingWaFallback
        WhatsAppShareFallbackDialog(
            recipientPhone = phone,
            messageText = msg,
            errorReason = reason,
            onDismiss = { whatsAppFallbackState = null },
            onShowMessage = onShowMessage
        )
    }

    if (quickDialogVisible) {
        val editing = quickEditingStudent
        StudentQuickDatabaseDialog(
            editingStudent = editing,
            existingStudents = allStudents,
            initialClass = selectedClass,
            initialSection = selectedSection,
            isBusy = isBusy,
            onDismiss = {
                quickDialogVisible = false
                quickEditingStudent = null
            },
            onSave = { student, isEdit ->
                if (isEdit && editing != null) {
                    onQuickUpdateStudent(editing, student) { ok ->
                        if (ok) {
                            quickDialogVisible = false
                            quickEditingStudent = null
                        }
                    }
                } else {
                    onQuickCreateStudent(student) { ok ->
                        if (ok) {
                            quickDialogVisible = false
                            quickEditingStudent = null
                        }
                    }
                }
            },
            onOpenFullProfileForm = {
                quickDialogVisible = false
                quickEditingStudent = null
                if (editing != null) {
                    onOpenFullEditForm(editing)
                } else {
                    onAddStudent()
                }
            },
            busRoutes = busRoutes
        )
    }

    val deleteTarget = deleteTargetStudent
    if (deleteTarget != null) {
        DeleteStudentConfirmDialog(
            student = deleteTarget,
            isBusy = isBusy,
            onDismiss = { deleteTargetStudent = null },
            onConfirmDelete = {
                onDeleteStudent(deleteTarget) { ok ->
                    if (ok) {
                        if (desktopSelectedStudentId == deleteTarget.id) {
                            desktopSelectedStudentId = null
                        }
                        deleteTargetStudent = null
                    }
                }
            }
        )
    }
}

@Composable
private fun DashboardMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentListCard(
    student: Student,
    isSelectMode: Boolean = false,
    isSelected: Boolean = false,
    canSendWhatsApp: Boolean = false,
    canQuickEdit: Boolean = false,
    canDelete: Boolean = false,
    isPeriodViewOnly: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onClick: () -> Unit,
    onQuickEdit: () -> Unit = {},
    onRequestDelete: () -> Unit = {},
    onDirectWhatsApp: () -> Unit = {},
    onCallStudent: () -> Unit = {},
    onEmailStudent: () -> Unit = {},
    onOpenLocationMap: () -> Unit = {},
    latestAttendanceNotice: StudentAttendanceNotice? = null,
    latestAttendancePct: Double? = null,
    lowAttendanceThresholdPct: Double = 70.0,
    onOpenNoticeHistory: () -> Unit = {}
) {
    val missingCount = remember(student) {
        listOf(
            student.aadhaarNumber,
            student.mobileNumber,
            student.samagraId,
            student.apaarId,
            student.email
        ).count { it.isBlank() }
    }
    val hasPhone = com.example.util.StudentWhatsAppHelper.hasValidStudentWhatsAppPhone(student) ||
        student.mobileNumber.isNotBlank() || student.alternateMobile.isNotBlank()
    val hasValidWhatsAppPhone = com.example.util.StudentWhatsAppHelper.hasValidStudentWhatsAppPhone(student)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("student_card_${student.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSelectMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelect() },
                        modifier = Modifier.testTag("student_select_checkbox_${student.id}")
                    )
                    Spacer(Modifier.width(4.dp))
                }
                StudentAvatar(
                    name = student.name,
                    photoBase64 = student.photoBase64,
                    thumbnailBase64 = student.photoThumbnailBase64,
                    size = 52.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = student.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "कक्षा ${student.className}-${student.section}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (student.fatherName.isNotBlank() || student.villageName.isNotBlank()) {
                        Text(
                            text = listOfNotNull(
                                student.fatherName.takeIf { it.isNotBlank() }?.let { "पिता: $it" },
                                student.villageName.takeIf { it.isNotBlank() }
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (student.rollNo.isNotBlank()) {
                            MiniChip(Icons.Default.Numbers, "रोल ${student.rollNo}", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                        if (student.mobileNumber.isNotBlank()) {
                            MiniChip(Icons.Default.Phone, student.mobileNumber, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (student.email.isNotBlank()) {
                            MiniChip(Icons.Default.Email, student.email, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (student.isMinorityEffective) {
                            MiniChip(
                                Icons.Default.Groups,
                                "Minority: ${student.effectiveMinorityCommunity.englishLabel}",
                                MaterialTheme.colorScheme.tertiaryContainer,
                                MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        if (student.busRouteNo.isNotBlank()) {
                            MiniChip(Icons.Default.DirectionsBus, student.busRouteNo, SaffronContainer, SaffronGold)
                        }
                        if (student.documentCount > 0) {
                            MiniChip(Icons.Default.AttachFile, "${student.documentCount} Docs", EmeraldPresentContainer, EmeraldPresent)
                        }
                        if (isPeriodViewOnly) {
                            MiniChip(Icons.Default.Lock, "केवल देखें (Period)", SaffronContainer, SaffronGold)
                        }
                        if (missingCount > 0) {
                            MiniChip(Icons.Default.Warning, "$missingCount अपूर्ण", CrimsonAbsentContainer, CrimsonAbsent)
                        }
                    }

                    // Red Low Attendance Notice Indicator Badge (clickable to open Notice History)
                    val isLowAttendance = latestAttendancePct != null && latestAttendancePct < lowAttendanceThresholdPct
                    val hasActiveNotice = latestAttendanceNotice != null &&
                        latestAttendanceNotice.statusEnum != AttendanceNoticeStatus.RESOLVED
                    if (hasActiveNotice || isLowAttendance) {
                        Surface(
                            onClick = onOpenNoticeHistory,
                            shape = RoundedCornerShape(10.dp),
                            color = CrimsonAbsentContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .testTag("student_low_att_notice_badge_${student.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "कम उपस्थिति सूचना",
                                    tint = CrimsonAbsent,
                                    modifier = Modifier.size(16.dp)
                                )
                                val pctPart = latestAttendancePct?.let {
                                    String.format(Locale.US, "%.1f%%", it)
                                } ?: ""
                                val statusPart = latestAttendanceNotice?.let { n ->
                                    "नोटिस: ${n.statusEnum.labelHi} (${n.noticeDateIso})"
                                } ?: "सूचना आवश्यक (<${lowAttendanceThresholdPct.toInt()}%)"
                                Text(
                                    text = listOf(pctPart, statusPart).filter { it.isNotBlank() }.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CrimsonAbsent,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Quick Contact & Record Management Action Row
            if (!isSelectMode && (canSendWhatsApp || hasPhone || student.email.isNotBlank() || student.villageName.isNotBlank() || canQuickEdit || canDelete)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canSendWhatsApp) {
                        Surface(
                            onClick = onDirectWhatsApp,
                            shape = RoundedCornerShape(10.dp),
                            color = if (hasValidWhatsAppPhone) {
                                EmeraldPresentContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("student_whatsapp_btn_${student.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = if (hasValidWhatsAppPhone) "WhatsApp संदेश" else "नंबर दर्ज नहीं",
                                    tint = if (hasValidWhatsAppPhone) EmeraldPresent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (hasValidWhatsAppPhone) "WhatsApp" else "नंबर नहीं",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasValidWhatsAppPhone) EmeraldPresent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (hasPhone) {
                        Surface(
                            onClick = onCallStudent,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("student_call_btn_${student.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Call, contentDescription = "कॉल करें", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("कॉल", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                            }
                        }
                    }
                    if (student.email.isNotBlank()) {
                        Surface(
                            onClick = onEmailStudent,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("student_email_btn_${student.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Email, contentDescription = "ईमेल भेजें", tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ईमेल", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer, maxLines = 1)
                            }
                        }
                    } else {
                        Surface(
                            onClick = onOpenLocationMap,
                            shape = RoundedCornerShape(10.dp),
                            color = SaffronContainer,
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("student_maps_btn_${student.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.LocationOn, contentDescription = "Google Maps", tint = SaffronGold, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Maps", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = SaffronGold, maxLines = 1)
                            }
                        }
                    }
                    if (canQuickEdit) {
                        IconButton(
                            onClick = onQuickEdit,
                            modifier = Modifier.testTag("student_quick_edit_btn_${student.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "त्वरित एडिट",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (canDelete) {
                        IconButton(
                            onClick = onRequestDelete,
                            modifier = Modifier.testTag("student_quick_delete_btn_${student.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "रिकॉर्ड हटाएं",
                                tint = CrimsonAbsent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    bg: Color,
    fg: Color
) {
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(3.dp))
            Text(text = text, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudentDetailScreen(
    student: Student,
    documents: List<StudentDocument>,
    permissions: EffectivePermissions,
    isBusy: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onUploadDocument: (
        docType: DocumentType,
        title: String,
        fileName: String,
        mimeType: String,
        sizeBytes: Long,
        base64: String
    ) -> Unit,
    onDeleteDocument: (StudentDocument) -> Unit,
    onShowMessage: (String) -> Unit,
    attendanceRecords: List<AttendanceRecord> = emptyList(),
    schoolName: String = SCHOOL_FULL_NAME_HI,
    onPrintStudentAttendance: ((PrintableAttendanceReportData) -> Unit)? = null,
    transportRecords: List<TransportAttendanceRecord> = emptyList(),
    busConfirmations: List<ClassTeacherBusConfirmation> = emptyList(),
    modificationAudits: List<AttendanceModificationAudit> = emptyList(),
    canEditThisStudent: Boolean = permissions.canEditAnyStudentField,
    isSubjectTeacherViewOnly: Boolean = false,
    onGenerateIdCard: () -> Unit = {},
    onViewClassTimetable: (() -> Unit)? = null,
    onExportStudentReportPdf: ((saveToDevice: Boolean) -> Unit)? = null,
    onLoadDocumentContent: (suspend (StudentDocument) -> Result<StudentDocument>)? = null,
    onLoadStudentFullMedia: (suspend (String) -> Result<Pair<String, String>>)? = null,
    canContactWhatsApp: Boolean = permissions.isSuperAdminOwner || permissions.canSendWhatsApp
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val todayIso = remember { SchoolViewModel.todayIso() }
    val timelineDates = remember(student.id, todayIso, attendanceRecords, transportRecords, modificationAudits) {
        val dates = linkedSetOf(todayIso)
        transportRecords.filter { student.id in it.entries }.map { it.dateIso }.sortedDescending().forEach { dates.add(it) }
        attendanceRecords.filter { student.id in it.entries }.map { it.dateIso }.sortedDescending().forEach { dates.add(it) }
        modificationAudits.filter { student.id in it.newEntriesSnapshot || student.id in it.previousEntriesSnapshot }
            .map { it.dateIso }.sortedDescending().forEach { dates.add(it) }
        dates.take(7).toList()
    }
    var selectedTimelineDate by remember(timelineDates) { mutableStateOf(timelineDates.firstOrNull() ?: todayIso) }
    val dailyTimelineEvents = remember(
        student,
        selectedTimelineDate,
        attendanceRecords,
        transportRecords,
        busConfirmations,
        modificationAudits
    ) {
        AdvancedAttendanceAndPermissionHelper.buildStudentDailyTimeline(
            student = student,
            dateIso = selectedTimelineDate,
            classRecords = attendanceRecords,
            transportRecords = transportRecords,
            confirmations = busConfirmations,
            modificationAudits = modificationAudits
        )
    }
    val attendanceSummary = remember(student.id, attendanceRecords) {
        StudentAttendanceAnalyticsHelper.computeProfileSummary(student.id, attendanceRecords)
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showUploadDialog by remember { mutableStateOf(false) }
    var showFullScreenPhoto by remember(student.id) { mutableStateOf(false) }
    var previewDocument by remember { mutableStateOf<StudentDocument?>(null) }
    var loadingDocumentId by remember { mutableStateOf<String?>(null) }
    var hydratedStudentPhotoBase64 by remember(student.id, student.photoBase64) {
        mutableStateOf(student.photoBase64)
    }
    var hydratedParentsPhotoBase64 by remember(student.id, student.parentsPhotoBase64) {
        mutableStateOf(student.parentsPhotoBase64)
    }
    LaunchedEffect(student.id, onLoadStudentFullMedia) {
        if (onLoadStudentFullMedia != null &&
            (hydratedStudentPhotoBase64.isBlank() || hydratedParentsPhotoBase64.isBlank())
        ) {
            onLoadStudentFullMedia(student.id).onSuccess { (fullPhoto, parentsPhoto) ->
                if (fullPhoto.isNotBlank()) hydratedStudentPhotoBase64 = fullPhoto
                if (parentsPhoto.isNotBlank()) hydratedParentsPhotoBase64 = parentsPhoto
            }
        }
    }
    val openOrPreviewDocument: (StudentDocument) -> Unit = { doc ->
        if (doc.contentBase64.isNotBlank() || onLoadDocumentContent == null) {
            if (doc.mimeType.startsWith("image/")) {
                previewDocument = doc
            } else {
                MediaStorageHelper.openStoredDocument(context, doc)
                    .onFailure { err ->
                        onShowMessage(err.localizedMessage ?: "दस्तावेज़ खोलने में त्रुटि")
                    }
            }
        } else {
            loadingDocumentId = doc.id
            coroutineScope.launch {
                val res = onLoadDocumentContent(doc)
                loadingDocumentId = null
                res.onSuccess { hydrated ->
                    if (hydrated.contentBase64.isBlank()) {
                        onShowMessage("दस्तावेज़ फ़ाइल उपलब्ध नहीं है।")
                    } else if (hydrated.mimeType.startsWith("image/")) {
                        previewDocument = hydrated
                    } else {
                        MediaStorageHelper.openStoredDocument(context, hydrated)
                            .onFailure { err ->
                                onShowMessage(err.localizedMessage ?: "दस्तावेज़ खोलने में त्रुटि")
                            }
                    }
                }.onFailure { err ->
                    onShowMessage(err.localizedMessage ?: "दस्तावेज़ लोड करने में त्रुटि")
                }
            }
        }
    }
    val allowedUploadDocTypes = remember(permissions.restrictedDocTypes, permissions.actingAsPrincipal) {
        DocumentType.entries.filter { permissions.canAccessDocType(it.name) }
    }
    var selectedDocType by remember(allowedUploadDocTypes) {
        mutableStateOf(allowedUploadDocTypes.firstOrNull() ?: DocumentType.OTHER)
    }
    var customDocTitle by remember(selectedDocType) { mutableStateOf(selectedDocType.hindiLabel) }

    val handlePickedUri: (android.net.Uri?) -> Unit = { uri ->
        if (uri != null) {
            MediaStorageHelper.processDocumentForUpload(context, uri)
                .onSuccess { processed ->
                    showUploadDialog = false
                    onUploadDocument(
                        selectedDocType,
                        customDocTitle.ifBlank { selectedDocType.hindiLabel },
                        processed.fileName,
                        processed.mimeType,
                        processed.sizeBytes,
                        processed.base64Content
                    )
                }
                .onFailure { err ->
                    onShowMessage(err.localizedMessage ?: "दस्तावेज़ प्रोसेस करने में त्रुटि")
                }
        }
    }

    val photoDocPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
        onResult = handlePickedUri
    )
    val fileDocPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
        onResult = handlePickedUri
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = student.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                },
                actions = {
                    if (onViewClassTimetable != null) {
                        IconButton(
                            onClick = onViewClassTimetable,
                            modifier = Modifier.testTag("detail_view_timetable_button")
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = "कक्षा समय सारिणी देखें")
                        }
                    }
                    if (onExportStudentReportPdf != null && permissions.canExportReports) {
                        IconButton(
                            onClick = { onExportStudentReportPdf(false) },
                            modifier = Modifier.testTag("detail_share_student_pdf_button")
                        ) {
                            Icon(
                                Icons.Default.PictureAsPdf,
                                contentDescription = "विद्यार्थी रिपोर्ट PDF शेयर करें"
                            )
                        }
                    }
                    IconButton(
                        onClick = onGenerateIdCard,
                        modifier = Modifier.testTag("detail_generate_id_card_button")
                    ) {
                        Icon(Icons.Default.Badge, contentDescription = "विद्यार्थी ID कार्ड बनाएं")
                    }
                    if (canEditThisStudent) {
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("detail_edit_button")) {
                            Icon(Icons.Default.Edit, contentDescription = "संपादित करें")
                        }
                    }
                    if (permissions.canDeleteStudent) {
                        IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.testTag("detail_delete_button")) {
                            Icon(Icons.Default.Delete, contentDescription = "हटाएं", tint = CrimsonAbsent)
                        }
                    }
                }
            )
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Profile Hero Header
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showFullScreenPhoto = true }
                                .testTag("detail_student_avatar_zoom_btn")
                        ) {
                            StudentAvatar(
                                name = student.name,
                                photoBase64 = hydratedStudentPhotoBase64.ifBlank { student.photoThumbnailBase64 },
                                size = 74.dp
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = student.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "कक्षा ${student.className} - सेक्शन ${student.section}" +
                                    if (student.rollNo.isNotBlank()) " • रोल नं. ${student.rollNo}" else "",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (student.scholarNo.isNotBlank()) {
                                Text(
                                    text = "स्कॉलर क्र.: ${student.scholarNo}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    color = if (attendanceSummary.totalRecordedDays == 0) {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    } else if (attendanceSummary.overallAttendancePercent >= 75.0) {
                                        EmeraldPresentContainer
                                    } else {
                                        CrimsonAbsentContainer
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.testTag("detail_hero_attendance_pill")
                                ) {
                                    Text(
                                        text = if (attendanceSummary.totalRecordedDays > 0) {
                                            "उपस्थिति: ${String.format(Locale.US, "%.1f%%", attendanceSummary.overallAttendancePercent)} (${attendanceSummary.presentDays}/${attendanceSummary.totalRecordedDays})"
                                        } else {
                                            "उपस्थिति: कोई रिकॉर्ड नहीं"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (attendanceSummary.totalRecordedDays == 0) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else if (attendanceSummary.overallAttendancePercent >= 75.0) {
                                            OnEmeraldPresentContainer
                                        } else {
                                            CrimsonAbsent
                                        },
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                if (student.bloodGroup.isNotBlank()) {
                                    Surface(
                                        color = CrimsonAbsentContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "ब्लड ग्रुप: ${student.bloodGroup}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrimsonAbsent,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick Direct Communication Bar (WhatsApp, Call, Google Maps)
            item {
                val phone = com.example.util.StudentWhatsAppHelper.resolveNormalizedStudentWhatsAppPhone(student)
                    ?: student.mobileNumber.ifBlank { student.alternateMobile }
                val hasValidWa = com.example.util.StudentWhatsAppHelper.hasValidStudentWhatsAppPhone(student)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canContactWhatsApp) {
                        Button(
                            onClick = {
                                com.example.util.StudentWhatsAppHelper.launchStudentWhatsApp(
                                    context = context,
                                    student = student,
                                    schoolNameHi = schoolName,
                                    onMissingPhone = onShowMessage,
                                    onError = onShowMessage
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (hasValidWa) EmeraldPresent else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (hasValidWa) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_whatsapp_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(if (hasValidWa) "WhatsApp" else "नंबर नहीं", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            CommunicationAndLocationHelper.openPhoneDialer(context, phone)
                                .onFailure { onShowMessage(it.localizedMessage ?: "मान्य मोबाइल नंबर उपलब्ध नहीं है।") }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detail_call_button")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("कॉल", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            val query = listOf(student.villageName, student.address, "Shajapur, Madhya Pradesh")
                                .filter { it.isNotBlank() }
                                .joinToString(", ")
                            CommunicationAndLocationHelper.openGoogleMapsAddress(context, query)
                                .onFailure { onShowMessage("Google Maps खोलने में त्रुटि।") }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detail_maps_button")
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Maps", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Overall Attendance Percentage & Date-by-Date History Card
            item {
                val phone = com.example.util.StudentWhatsAppHelper.resolveNormalizedStudentWhatsAppPhone(student)
                    ?: student.mobileNumber.ifBlank { student.alternateMobile }
                StudentAttendanceOverviewCard(
                    summary = attendanceSummary,
                    canExportReports = permissions.canExportReports || permissions.actingAsPrincipal,
                    canSendWhatsApp = canContactWhatsApp,
                    onPrintAttendanceReport = onPrintStudentAttendance?.let { callback ->
                        {
                            val report = StudentAttendanceAnalyticsHelper.buildSingleStudentReportData(
                                schoolName = schoolName,
                                student = student,
                                summary = attendanceSummary
                            )
                            callback(report)
                        }
                    },
                    onShareParentWhatsApp = {
                        val msg = StudentAttendanceAnalyticsHelper.buildParentWhatsAppSummary(
                            schoolName = schoolName,
                            student = student,
                            summary = attendanceSummary
                        )
                        CommunicationAndLocationHelper.openWhatsAppChat(context, phone, msg)
                            .onFailure { onShowMessage(it.localizedMessage ?: "मान्य मोबाइल नंबर दर्ज करें।") }
                    }
                )
            }

            // Student Daily Attendance Timeline Card (Arrival, Class, Review, Departure, Admin Edits)
            item {
                StudentDailyAttendanceTimelineCard(
                    selectedDateIso = selectedTimelineDate,
                    availableDates = timelineDates,
                    events = dailyTimelineEvents,
                    onSelectDate = { selectedTimelineDate = it }
                )
            }

            if (isSubjectTeacherViewOnly && !canEditThisStudent) {
                item {
                    PermissionLockedBanner(
                        "आवंटित पीरियड / विषय शिक्षक — केवल देखने की अनुमति (Assigned Period View-Only): आप इस कक्षा के विद्यार्थी विवरण देख सकते हैं। संपादन (Edit) केवल कक्षा ${student.className}-${student.section} के कक्षा शिक्षक या प्राचार्य कर सकते हैं।"
                    )
                }
            } else if (!canEditThisStudent && !permissions.canDeleteStudent) {
                item {
                    PermissionLockedBanner(
                        "केवल इस कक्षा के कक्षा शिक्षक या प्राचार्य विद्यार्थी रिकॉर्ड Edit / Delete कर सकते हैं।"
                    )
                }
            }

            // Personal & Family Info
            item {
                DetailSectionCard(
                    title = "व्यक्तिगत एवं पारिवारिक जानकारी (Basic Info)",
                    rows = listOf(
                        "पिता का नाम" to student.fatherName,
                        "माता का नाम" to student.motherName,
                        "जन्म तिथि (DOB)" to student.dateOfBirth,
                        "लिंग (Gender)" to StudentGender.safeValueOf(student.gender).hindiLabel,
                        "सामाजिक वर्ग (Category)" to student.category,
                        "अल्पसंख्यक वर्ग (Minority)" to student.minorityFullDisplay,
                        "ब्लड ग्रुप" to student.bloodGroup
                    )
                )
            }

            // Parents Photo (if uploaded)
            val resolvedParentsPhoto = hydratedParentsPhotoBase64
            if (resolvedParentsPhoto.isNotBlank()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StudentAvatar(
                                name = student.fatherName.ifBlank { "P" },
                                photoBase64 = resolvedParentsPhoto,
                                size = 56.dp
                            )
                            Column {
                                Text(
                                    text = "माता-पिता फोटो (Parents Photo)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = listOf(student.fatherName, student.motherName)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" / ")
                                        .ifBlank { "अपलोड किया गया" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Government IDs & Portal Status
            item {
                DetailSectionCard(
                    title = "सरकारी पहचान एवं पोर्टल स्थिति (Gov IDs & Portals)",
                    rows = listOf(
                        "आधार नंबर (Aadhaar)" to student.aadhaarNumber,
                        "समग्र आईडी (Samagra ID)" to student.samagraId,
                        "अपार / आहार आईडी (APAAR / Ahaar)" to student.apaarId,
                        "पेन नंबर (PEN Number)" to student.penNumber,
                        "UDISE+ स्थिति" to UdiseStatus.safeValueOf(student.udiseStatus).hindiLabel,
                        "एजुकेशन पोर्टल 3.0" to EduPortalStatus.safeValueOf(student.eduPortalStatus).hindiLabel
                    )
                )
            }

            // Contact & Address
            item {
                DetailSectionCard(
                    title = "संपर्क एवं पता (Contact & Address)",
                    rows = listOf(
                        "मोबाइल नंबर" to student.mobileNumber,
                        "वैकल्पिक मोबाइल" to student.alternateMobile,
                        "ईमेल आईडी" to student.email,
                        "गांव का नाम" to student.villageName,
                        "पूरा पता" to student.address
                    )
                )
            }

            // Academic & Transport
            item {
                DetailSectionCard(
                    title = "परिवहन एवं पूर्व विद्यालय (Transport & Academic)",
                    rows = listOf(
                        "परिवहन माध्यम" to TransportMode.safeValueOf(student.transportMode).hindiLabel,
                        "बस रूट क्रमांक" to student.busRouteNo,
                        "प्रीवियस स्कूल डिटेल" to student.previousSchool
                    )
                )
            }

            // Secure Documents Vault
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "सुरक्षित दस्तावेज़ वॉल्ट (Documents Vault)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "आधार कार्ड, पिछली मार्कशीट, समग्र कार्ड आदि (${documents.size})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (permissions.canUploadDocuments && allowedUploadDocTypes.isNotEmpty()) {
                                Button(
                                    onClick = { showUploadDialog = true },
                                    enabled = !isBusy,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("upload_document_button")
                                ) {
                                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("अपलोड", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        if (!permissions.canViewDocuments) {
                            PermissionLockedBanner(
                                "Firestore सुरक्षा नीति: आपकी भूमिका (${permissions.activeRole.englishLabel}) के लिए विद्यार्थी दस्तावेज़ देखने की अनुमति बंद है।"
                            )
                        } else {
                            if (!permissions.canUploadDocuments) {
                                PermissionLockedBanner(
                                    "Firestore सुरक्षा नीति: आपकी भूमिका (${permissions.activeRole.englishLabel}) के लिए दस्तावेज़ अपलोड की अनुमति बंद है।"
                                )
                            }
                            if (permissions.restrictedDocTypes.isNotEmpty() && !permissions.actingAsPrincipal) {
                                val blockedLabels = permissions.restrictedDocTypes.joinToString(", ") {
                                    DocumentType.safeValueOf(it).hindiLabel
                                }
                                Surface(
                                    color = SaffronContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "प्रतिबंधित श्रेणियां (Admin Lock): $blockedLabels",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SaffronGold,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            if (documents.isEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "अभी कोई अनुमत दस्तावेज़ उपलब्ध नहीं है।",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            } else {
                                documents.forEach { doc ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = loadingDocumentId != doc.id) {
                                                openOrPreviewDocument(doc)
                                            }
                                            .testTag("student_doc_${doc.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (doc.mimeType.startsWith("image/")) Icons.Default.Image else Icons.Default.Description,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = doc.title.ifBlank { DocumentType.safeValueOf(doc.docType).hindiLabel },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "${DocumentType.safeValueOf(doc.docType).englishLabel} • ${(doc.fileSizeBytes / 1024).coerceAtLeast(1)} KB",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(
                                                enabled = loadingDocumentId != doc.id,
                                                onClick = { openOrPreviewDocument(doc) }
                                            ) {
                                                if (loadingDocumentId == doc.id) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(18.dp),
                                                        strokeWidth = 2.dp
                                                    )
                                                } else {
                                                    Icon(Icons.Default.FolderOpen, contentDescription = "दस्तावेज़ देखें")
                                                }
                                            }
                                            if (permissions.canDeleteDocuments && permissions.canAccessDocType(doc.docType)) {
                                                IconButton(onClick = { onDeleteDocument(doc) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "दस्तावेज़ हटाएं", tint = CrimsonAbsent)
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
        }
        }
    }

    if (showUploadDialog) {
        AlertDialog(
            onDismissRequest = { showUploadDialog = false },
            title = { Text("दस्तावेज़ अपलोड करें (Upload Document)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "दस्तावेज़ का प्रकार चुनें:",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allowedUploadDocTypes.forEach { dt ->
                            FilterChip(
                                selected = selectedDocType == dt,
                                onClick = {
                                    selectedDocType = dt
                                    customDocTitle = dt.hindiLabel
                                },
                                label = { Text(dt.hindiLabel, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customDocTitle,
                        onValueChange = { customDocTitle = it },
                        label = { Text("दस्तावेज़ शीर्षक (Title)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoDocPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_doc_image_button")
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("गैलरी फोटो", style = MaterialTheme.typography.labelSmall)
                        }
                        Button(
                            onClick = {
                                fileDocPicker.launch(arrayOf("application/pdf", "image/*"))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_doc_pdf_button")
                        ) {
                            Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF / फ़ाइल", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showUploadDialog = false }) { Text("बंद करें") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("विद्यार्थी रिकॉर्ड हटाएं?") },
            text = { Text("क्या आप '${student.name}' का रिकॉर्ड स्थायी रूप से हटाना चाहते हैं?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAbsent)
                ) { Text("हटाएं (Delete)") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("रद्द करें") }
            }
        )
    }

    val previewing = previewDocument
    if (previewing != null) {
        val docBitmap = remember(previewing.contentBase64) {
            MediaStorageHelper.decodeBase64ToImageBitmap(previewing.contentBase64)
        }
        AlertDialog(
            onDismissRequest = { previewDocument = null },
            title = { Text(previewing.title.ifBlank { DocumentType.safeValueOf(previewing.docType).hindiLabel }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (docBitmap != null) {
                        Image(
                            bitmap = docBitmap,
                            contentDescription = previewing.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Text("इमेज प्रीव्यू लोड नहीं हो सका।")
                    }
                    Text(
                        text = "${previewing.fileName} • ${(previewing.fileSizeBytes / 1024).coerceAtLeast(1)} KB",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        MediaStorageHelper.openStoredDocument(context, previewing)
                            .onFailure { onShowMessage("दस्तावेज़ खोलने के लिए उपयुक्त ऐप नहीं मिला।") }
                    }
                ) { Text("बाहर खोलें") }
            },
            dismissButton = {
                TextButton(onClick = { previewDocument = null }) { Text("बंद करें") }
            }
        )
    }

    if (showFullScreenPhoto) {
        FullScreenZoomablePhotoDialog(
            personName = student.name,
            subtitle = buildString {
                append("कक्षा ${student.className}-${student.section}")
                if (student.rollNo.isNotBlank()) append(" • रोल नं. ${student.rollNo}")
            },
            photoBase64 = hydratedStudentPhotoBase64.ifBlank { student.photoThumbnailBase64 },
            onDismiss = { showFullScreenPhoto = false }
        )
    }
}

@Composable
private fun DetailSectionCard(
    title: String,
    rows: List<Pair<String, String>>
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            HorizontalDivider()
            rows.forEach { (label, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.45f)
                    )
                    Text(
                        text = value.ifBlank { "दर्ज नहीं (Missing)" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (value.isNotBlank()) FontWeight.Medium else FontWeight.SemiBold,
                        color = if (value.isNotBlank()) MaterialTheme.colorScheme.onSurface else CrimsonAbsent,
                        modifier = Modifier.weight(0.55f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StudentDailyAttendanceTimelineCard(
    selectedDateIso: String,
    availableDates: List<String>,
    events: List<StudentDailyTimelineEvent>,
    onSelectDate: (String) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_daily_attendance_timeline_card"),
        shape = RoundedCornerShape(18.dp),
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
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "दैनिक उपस्थिति टाइमलाइन (Daily Timeline)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "बस आगमन, विद्यालय उपस्थिति, समीक्षा, प्रस्थान व एडमिन संशोधन अलग-अलग दर्ज",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (availableDates.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableDates) { date ->
                        FilterChip(
                            selected = date == selectedDateIso,
                            onClick = { onSelectDate(date) },
                            label = { Text(date, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            HorizontalDivider()

            if (events.isEmpty()) {
                Text(
                    text = "$selectedDateIso के लिए कोई आगमन / विद्यालय / प्रस्थान इवेंट दर्ज नहीं है।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                events.forEach { ev ->
                    val badgeColor = when (ev.eventType) {
                        StudentTimelineEventType.BUS_ARRIVAL -> EmeraldPresentContainer
                        StudentTimelineEventType.SCHOOL_ATTENDANCE -> MaterialTheme.colorScheme.primaryContainer
                        StudentTimelineEventType.CLASS_TEACHER_CONFIRMATION -> EmeraldPresentContainer
                        StudentTimelineEventType.BUS_DEPARTURE -> MaterialTheme.colorScheme.secondaryContainer
                        StudentTimelineEventType.PARENT_PICKUP -> MaterialTheme.colorScheme.tertiaryContainer
                        StudentTimelineEventType.ADMIN_CORRECTION -> CrimsonAbsentContainer
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = badgeColor.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = when (ev.eventType) {
                                            StudentTimelineEventType.BUS_ARRIVAL,
                                            StudentTimelineEventType.BUS_DEPARTURE -> Icons.Default.DirectionsBus
                                            StudentTimelineEventType.CLASS_TEACHER_CONFIRMATION -> Icons.Default.CheckCircle
                                            StudentTimelineEventType.ADMIN_CORRECTION -> Icons.Default.Lock
                                            else -> Icons.Default.EventNote
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = ev.eventType.hindiLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = ev.timeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = ev.statusLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            val meta = buildList {
                                if (ev.markedByName.isNotBlank()) add("द्वारा: ${ev.markedByName}")
                                if (ev.busNumber.isNotBlank()) add("बस: ${ev.busNumber}")
                                if (ev.lockStatus.isLockedForNonAdmin) add("🔒 ${ev.lockStatus.hindiLabel}")
                            }.joinToString(" • ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (ev.remarks.isNotBlank()) {
                                Text(
                                    text = "टिप्पणी: ${ev.remarks}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

