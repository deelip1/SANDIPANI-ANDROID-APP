package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.AppNotification
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolAnnouncement
import com.example.data.model.StaffProfile
import com.example.data.model.Student
import com.example.data.model.TeacherRegistration
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TransportAttendanceRecord
import com.example.data.repository.BusAttendanceCrossCheckHelper
import com.example.ui.components.SchoolNoticeBoardHomeCard
import com.example.ui.components.TeacherAttendanceSourceCard
import com.example.util.DailyScheduleSnapshot
import com.example.util.TeacherClassAccessScope

/**
 * Dedicated bilingual Teacher Dashboard (Hindi + English).
 * Shown ONLY to approved Teachers — never displays Principal/Admin controls.
 * Covers all 15 Teacher Dashboard menu actions plus live profile, assigned classes,
 * today's attendance stats, recent notifications, and Change Password dialog.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeacherDashboardScreen(
    schoolName: String,
    academicSession: String,
    teacherProfile: StaffProfile?,
    ownRegistration: TeacherRegistration?,
    teacherAccessScope: TeacherClassAccessScope,
    accessibleStudents: List<Student>,
    todayAttendanceRecords: List<AttendanceRecord>,
    subjectMappings: List<TeacherSubjectMapping>,
    announcements: List<SchoolAnnouncement>,
    notifications: List<AppNotification>,
    unreadNotificationCount: Int,
    onOpenProfile: () -> Unit,
    onOpenStudentsList: () -> Unit,
    onOpenStudentSearch: () -> Unit,
    onOpenDailyAttendance: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenTimetable: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenWhatsAppGroups: () -> Unit,
    onChangePassword: (currentPassword: String, newPassword: String, onDone: () -> Unit) -> Unit,
    onSignOut: () -> Unit,
    onOpenQrAttendanceScanner: (() -> Unit)? = null,
    onOpenMonthlyAttendancePdfExport: (() -> Unit)? = null,
    todayTimetableSnapshot: DailyScheduleSnapshot? = null,
    onOpenDakshataExamSystem: () -> Unit = {},
    onOpenTermExaminationHub: () -> Unit = {},
    onOpenPsychometricCounseling: (() -> Unit)? = null,
    onOpenPratibhaParv: () -> Unit = {},
    onOpenCompetencyAssessment: () -> Unit = {},
    onOpenAiLessonPlan: () -> Unit = {},
    onOpenFlnModule: () -> Unit = {},
    onOpenUserManual: () -> Unit = {},
    todayTransportRecords: List<TransportAttendanceRecord> = emptyList(),
    selectedDateIso: String = "",
    canMarkAnyClassAttendance: Boolean = true,
    pendingLeaveCount: Int = 0,
    onOpenStudentLeaves: () -> Unit = {},
    earlyDepartures: List<com.example.data.model.StudentEarlyDepartureRecord> = emptyList(),
    onOpenDailyAttendanceRegister: () -> Unit = {},
    onOpenEarlyDepartureReports: () -> Unit = {},
    onOpenRubricHub: (Int) -> Unit = {},
    userPhotoBase64: String = "",
    onOpenProfilePhotoEditor: (() -> Unit)? = null,
    onOpenClassTeacherReports: (() -> Unit)? = null,
    fontSizeOption: com.example.util.AppFontSizeOption = com.example.util.AppFontSizeOption.DEFAULT,
    onSelectFontSize: (com.example.util.AppFontSizeOption) -> Unit = {},
    themeOption: com.example.util.AppThemeOption = com.example.util.AppThemeOption.CLASSIC_LIGHT,
    onOpenThemeDialog: (() -> Unit)? = null
) {
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showAssignedClassesDialog by remember { mutableStateOf(false) }
    var showSubjectsDialog by remember { mutableStateOf(false) }
    var showResponsibilitiesDialog by remember { mutableStateOf(false) }

    val teacherName = teacherProfile?.displayName?.ifBlank { ownRegistration?.fullName } ?: "शिक्षक (Teacher)"
    val designation = teacherProfile?.designation?.ifBlank { ownRegistration?.designation } ?: "शिक्षक (Teacher)"
    val staffId = teacherProfile?.resolvedUniqueId.orEmpty()
    val employeeId = teacherProfile?.employeeId?.ifBlank { ownRegistration?.employeeId }.orEmpty()

    val assignedClassLabels = teacherAccessScope.allowedClasses
        .map { "कक्षा ${it.displayKey}" }
        .ifEmpty {
            val fromProf = teacherProfile?.assignedClasses.orEmpty()
            if (fromProf.isNotEmpty()) fromProf.map { "कक्षा $it" } else emptyList()
        }

    val assignedSubjects = (teacherProfile?.assignedSubjects.orEmpty() +
        ownRegistration?.assignedSubjects.orEmpty() +
        subjectMappings.map { "${it.subjectName} (${it.className}-${it.section})" })
        .filter { it.isNotBlank() }
        .distinct()

    val responsibilitiesText = teacherProfile?.responsibilities?.ifBlank {
        ownRegistration?.responsibilities.orEmpty()
    }.orEmpty()

    // Compute today's attendance summary across teacher's accessible classes
    val scopedRecords = teacherAccessScope.filterAccessibleAttendance(todayAttendanceRecords)
    val totalStudentsCount = accessibleStudents.size
    val presentCount = scopedRecords.sumOf { rec ->
        rec.entries.values.count { AttendanceStatus.safeValueOf(it) == AttendanceStatus.PRESENT }
    }
    val absentCount = scopedRecords.sumOf { rec ->
        rec.entries.values.count { AttendanceStatus.safeValueOf(it) == AttendanceStatus.ABSENT }
    }
    val leaveCount = scopedRecords.sumOf { rec ->
        rec.entries.values.count { AttendanceStatus.safeValueOf(it) == AttendanceStatus.LEAVE }
    }
    val markedTotal = presentCount + absentCount + leaveCount
    val attendancePercent = if (markedTotal > 0) (presentCount * 100) / markedTotal else 0
    val attendanceSourceSummary = remember(accessibleStudents, scopedRecords, todayTransportRecords) {
        BusAttendanceCrossCheckHelper.buildDashboardAttendanceSourceSummary(
            accessibleStudents = accessibleStudents,
            todayClassRecords = scopedRecords,
            todayTransportRecords = todayTransportRecords
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .testTag("teacher_dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 0.5 Assigned Class Early Departure & Attendance Register Summary
        item {
            val effDate = selectedDateIso.ifBlank { com.example.util.DailyAttendanceRegisterEngine.todayIsoIst() }
            val scopedDeps = remember(earlyDepartures, effDate, teacherAccessScope) {
                earlyDepartures.filter { dep ->
                    dep.dateIso == effDate &&
                        (!teacherAccessScope.isRestrictedToAssignedClasses ||
                            teacherAccessScope.allowedClasses.any {
                                it.normalizedClass.equals(dep.className.trim(), ignoreCase = true) &&
                                    it.normalizedSection.equals(dep.section.trim(), ignoreCase = true)
                            })
                }
            }
            val leftToday = scopedDeps.count {
                it.statusEnum == com.example.data.model.EarlyDepartureStatus.LEFT_SCHOOL ||
                    it.statusEnum == com.example.data.model.EarlyDepartureStatus.RETURNED_TO_SCHOOL
            }
            val returnedToday = scopedDeps.count { it.isReturnedToday }
            val notReturnedToday = scopedDeps.count { it.isActiveOutOfSchool }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "My Class Early Departure & Attendance Register (${com.example.util.DailyAttendanceRegisterEngine.formatDateDdMmYyyy(effDate)})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$leftToday", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
                                Text("Left Early", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$returnedToday", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF15803D))
                                Text("Returned", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$notReturnedToday", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFFB91C1C))
                                Text("Not Returned", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onOpenDailyAttendanceRegister,
                            modifier = Modifier.weight(1f)
                        ) { Text("Attendance Register", style = MaterialTheme.typography.labelSmall) }
                        FilledTonalButton(
                            onClick = onOpenEarlyDepartureReports,
                            modifier = Modifier.weight(1f)
                        ) { Text("Early Departures", style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        }

        // 1. Teacher Profile Hero Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF0F766E),
                                    Color(0xFF0369A1)
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            com.example.ui.components.UserProfileAvatar(
                                name = teacherName,
                                photoBase64 = userPhotoBase64.ifBlank { teacherProfile?.photoBase64.orEmpty() },
                                size = 56.dp,
                                onClick = onOpenProfilePhotoEditor,
                                showEditBadge = onOpenProfilePhotoEditor != null,
                                borderColor = Color.White.copy(alpha = 0.75f),
                                contentDescription = "शिक्षक प्रोफ़ाइल फ़ोटो बदलें",
                                modifier = Modifier.testTag("teacher_dashboard_avatar")
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "शिक्षक डैशबोर्ड (Teacher Dashboard)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = teacherName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = buildString {
                                        append(designation)
                                        if (staffId.isNotBlank()) append(" • ID: $staffId")
                                        if (employeeId.isNotBlank()) append(" • Emp: $employeeId")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }

                        Text(
                            text = "${schoolName.ifBlank { SCHOOL_FULL_NAME_HI }} ($academicSession)",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Text(
                            text = SCHOOL_FULL_NAME_EN,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )

                        if (assignedClassLabels.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                assignedClassLabels.take(6).forEach { label ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.White.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = label,
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF59E0B).copy(alpha = 0.26f)
                            ) {
                                Text(
                                    text = "आवंटित कक्षा प्रतीक्षारत — प्राचार्य द्वारा कक्षा आवंटित होने पर आपके छात्र यहाँ दिखेंगे।",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Today's Attendance Summary (Shown ONLY when permitted: Class Teacher / Substitute / Special Admin Grant)
        if (canMarkAnyClassAttendance) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "आज की उपस्थिति सारांश (Today's Attendance)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "आवंटित कक्षाएं: ${assignedClassLabels.size} • कुल छात्र: $totalStudentsCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "$attendancePercent%",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TeacherStatTile("कुल छात्र", totalStudentsCount, Color(0xFF0369A1), Modifier.weight(1f))
                            TeacherStatTile("उपस्थित", presentCount, Color(0xFF15803D), Modifier.weight(1f))
                            TeacherStatTile("अनुपस्थित", absentCount, Color(0xFFDC2626), Modifier.weight(1f))
                            TeacherStatTile("अवकाश", leaveCount, Color(0xFFD97706), Modifier.weight(1f))
                        }

                        Button(
                            onClick = onOpenDailyAttendance,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("teacher_dash_mark_attendance_cta"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("दैनिक उपस्थिति दर्ज करें (Mark Daily Attendance)")
                        }
                        if (onOpenQrAttendanceScanner != null) {
                            OutlinedButton(
                                onClick = onOpenQrAttendanceScanner,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("teacher_dash_qr_attendance_cta"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("QR कोड से उपस्थिति स्कैन करें (Scan ID Card QR)")
                            }
                        }
                    }
                }
            }
        }

        // 2.1 Academic, Assessment & AI Lesson Plan Tools (Available to all Teachers)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "शैक्षणिक, मूल्यांकन एवं AI मॉड्यूल (Academic & AI Tools)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = onOpenTermExaminationHub,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teacher_dash_term_exam_cta"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("टर्म-वार परीक्षा शेड्यूल व अंक प्रविष्टि (सभी 5 विंग • स्वतः ग्रेड)")
                    }
                    if (onOpenPsychometricCounseling != null) {
                        Button(
                            onClick = onOpenPsychometricCounseling,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("teacher_dash_psychometric_counseling_cta"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.Psychology,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("मनोवैज्ञानिक परीक्षण, करियर काउंसलिंग व PTM ट्रैकर")
                        }
                    }
                    if (onOpenClassTeacherReports != null) {
                        Button(
                            onClick = onOpenClassTeacherReports,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("teacher_dash_class_teacher_reports_cta"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Assessment,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("कक्षा शिक्षक रिपोर्ट (उपस्थिति <75%, LO, PTM व वर्ग रोस्टर)")
                        }
                    }
                    Button(
                        onClick = onOpenDakshataExamSystem,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teacher_dash_dakshata_cta"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("दक्षता ट्रैकर एवं परीक्षा अंक प्रविष्टि (Classes 1–8)")
                    }
                    OutlinedButton(
                        onClick = onOpenPratibhaParv,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teacher_dash_pratibha_parv_cta"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("प्रतिभा पर्व 2026 — प्रश्नवार अंक एवं LO विश्लेषण (कक्षा 3–8)")
                    }
                    Button(
                        onClick = { onOpenRubricHub(0) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teacher_dash_rubric_lo_cta"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("MP Board / RSKMP रुब्रिक मूल्यांकन, लर्निंग लेवल व LO (कक्षा 6–8)")
                    }
                    OutlinedButton(
                        onClick = onOpenCompetencyAssessment,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teacher_dash_competency_assessment_cta"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("विद्यार्थी दक्षता मूल्यांकन — मौखिक, लिखित, भाषा व रिपोर्ट कार्ड (1–8)")
                    }
                    Button(
                        onClick = onOpenAiLessonPlan,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teacher_dash_ai_lesson_plan_cta"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("AI दैनिक पाठ योजना — शिक्षक डायरी, फोटो/PDF से प्लान (सभी कक्षाएँ: Pre-Primary–12)")
                    }
                    Button(
                        onClick = onOpenFlnModule,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teacher_dash_fln_module_cta"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("FLN – बुनियादी साक्षरता एवं संख्यात्मक ज्ञान (प्रपत्र H1–M3, कक्षा 1–5)")
                    }
                    OutlinedButton(
                        onClick = onOpenStudentLeaves,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teacher_dash_student_leaves_cta"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Assignment, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (pendingLeaveCount > 0) "विद्यार्थी अवकाश आवेदन स्वीकृति ($pendingLeaveCount लंबित)"
                            else "विद्यार्थी अवकाश आवेदन एवं स्वीकृति (Student Leaves)"
                        )
                    }
                }
            }
        }

        // 2.2 Attendance Source Breakdown (Teacher vs Bus Staff with markedBy UID)
        if (canMarkAnyClassAttendance) {
            item {
                TeacherAttendanceSourceCard(
                    summary = attendanceSourceSummary,
                    dateIso = selectedDateIso,
                    onOpenDailyAttendance = onOpenDailyAttendance
                )
            }
        }

        // 2.5 Today's Teaching Timetable Preview (Fetched from Firestore)
        if (todayTimetableSnapshot != null) {
            item {
                TodayTimetableDashboardCard(
                    title = "आज का शिक्षण शेड्यूल (My Timetable)",
                    subtitle = if (assignedSubjects.isNotEmpty()) assignedSubjects.take(2).joinToString(", ") else "मेरे आवंटित विषय व कक्षाएं",
                    snapshot = todayTimetableSnapshot,
                    onOpenFullTimetable = onOpenTimetable
                )
            }
        }

        // 3. Live School Notices & Announcements Card (Teachers can post directly to all users' home screens)
        item {
            SchoolNoticeBoardHomeCard(
                announcements = announcements,
                canPostNotices = true,
                onOpenAnnouncements = onOpenAnnouncements
            )
        }

        // 3.5 Unread System / Bus Notifications Banner
        if (unreadNotificationCount > 0) {
            item {
                Card(
                    onClick = onOpenNotifications,
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$unreadNotificationCount नए नोटिफिकेशन (Unread Notifications)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val previewText = notifications.firstOrNull()?.message?.ifBlank { null }
                                ?: "देखने के लिए टैप करें"
                            Text(
                                text = previewText,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 4. Complete 15-Item Bilingual Teacher Menu Grid
        item {
            Text(
                text = "शिक्षक मॉड्यूल मेनू (Teacher Modules)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            val menuItems = buildList {
                add(TeacherMenuTile("मेरी प्रोफ़ाइल", "My Profile", Icons.Default.Badge, Color(0xFF0F766E), "tmenu_profile", onOpenProfile))
                add(TeacherMenuTile("मेरी आवंटित कक्षाएं", "My Assigned Classes", Icons.Default.Class, Color(0xFF0369A1), "tmenu_classes") { showAssignedClassesDialog = true })
                add(TeacherMenuTile("विद्यार्थी सूची", "Student List", Icons.Default.Groups, Color(0xFF1D4ED8), "tmenu_students", onOpenStudentsList))
                add(TeacherMenuTile("विद्यार्थी खोज", "Student Search", Icons.Default.Search, Color(0xFF4338CA), "tmenu_search", onOpenStudentSearch))
                if (canMarkAnyClassAttendance) {
                    add(TeacherMenuTile("दैनिक उपस्थिति", "Daily Attendance", Icons.Default.Checklist, Color(0xFF15803D), "tmenu_daily_att", onOpenDailyAttendance))
                    add(TeacherMenuTile("कक्षा उपस्थिति", "Class Attendance", Icons.Default.TaskAlt, Color(0xFF047857), "tmenu_class_att", onOpenDailyAttendance))
                    add(TeacherMenuTile("उपस्थिति रिपोर्ट", "Student Attendance Reports", Icons.Default.Assessment, Color(0xFF7C3AED), "tmenu_att_reports", onOpenReports))
                    add(TeacherMenuTile(
                        hindiTitle = "मासिक उपस्थिति PDF",
                        englishTitle = "Monthly Attendance PDF",
                        icon = Icons.Default.PictureAsPdf,
                        tint = Color(0xFF9333EA),
                        testTag = "tmenu_monthly_att_pdf",
                        onClick = onOpenMonthlyAttendancePdfExport ?: onOpenReports
                    ))
                }
                if (onOpenClassTeacherReports != null) {
                    add(TeacherMenuTile(
                        hindiTitle = "कक्षा शिक्षक रिपोर्ट",
                        englishTitle = "Class Teacher Reports",
                        icon = Icons.Default.Assessment,
                        tint = Color(0xFF0F766E),
                        testTag = "tmenu_class_teacher_reports",
                        onClick = onOpenClassTeacherReports
                    ))
                }
                add(TeacherMenuTile(
                    hindiTitle = if (pendingLeaveCount > 0) "अवकाश आवेदन ($pendingLeaveCount)" else "अवकाश आवेदन",
                    englishTitle = "Student Leave Approvals",
                    icon = Icons.AutoMirrored.Filled.Assignment,
                    tint = Color(0xFF0D9488),
                    testTag = "tmenu_student_leaves",
                    onClick = onOpenStudentLeaves
                ))
                add(TeacherMenuTile("शैक्षणिक / समय-सारणी", "Academic Info & Timetable", Icons.Default.CalendarMonth, Color(0xFFB45309), "tmenu_academic", onOpenTimetable))
                add(TeacherMenuTile("सूचनाएं व घोषणाएं", "Notices & Announcements", Icons.Default.Campaign, Color(0xFFDC2626), "tmenu_notices", onOpenAnnouncements))
                add(TeacherMenuTile("नोटिफिकेशन ($unreadNotificationCount)", "Notifications", Icons.Default.Notifications, Color(0xFFD97706), "tmenu_notifications", onOpenNotifications))
                add(TeacherMenuTile("मेरे आवंटित विषय", "My Assigned Subjects", Icons.Default.Book, Color(0xFF0E7490), "tmenu_subjects") { showSubjectsDialog = true })
                add(TeacherMenuTile("मेरी जिम्मेदारियां", "My Responsibilities", Icons.Default.TaskAlt, Color(0xFF4F46E5), "tmenu_responsibilities") { showResponsibilitiesDialog = true })
                add(TeacherMenuTile("कक्षा WhatsApp ग्रुप", "Class WhatsApp Groups", Icons.Default.Share, Color(0xFF16A34A), "tmenu_whatsapp", onOpenWhatsAppGroups))
                add(TeacherMenuTile("ऐप उपयोग गाइड", "User Manual (हिन्दी/Eng)", Icons.AutoMirrored.Filled.MenuBook, Color(0xFF0284C7), "tmenu_user_manual", onOpenUserManual))
                add(TeacherMenuTile("पासवर्ड बदलें", "Change Password", Icons.Default.LockReset, Color(0xFF475569), "tmenu_change_pwd") { showChangePasswordDialog = true })
                add(TeacherMenuTile("लॉगआउट", "Logout", Icons.AutoMirrored.Filled.Logout, Color(0xFFB91C1C), "tmenu_logout", onSignOut))
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                menuItems.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { tile ->
                            Card(
                                onClick = tile.onClick,
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(tile.testTag)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = tile.tint.copy(alpha = 0.14f),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = tile.icon,
                                                contentDescription = tile.englishTitle,
                                                tint = tile.tint,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tile.hindiTitle,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = tile.englishTitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            com.example.ui.components.DisplaySettingsSideBySideCard(
                themeOption = themeOption,
                onOpenThemeDialog = onOpenThemeDialog,
                currentOption = fontSizeOption,
                onSelectOption = onSelectFontSize
            )
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    // Dialog: My Assigned Classes
    if (showAssignedClassesDialog) {
        AlertDialog(
            onDismissRequest = { showAssignedClassesDialog = false },
            title = { Text("मेरी आवंटित कक्षाएं (My Assigned Classes)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (assignedClassLabels.isEmpty()) {
                        Text("अभी कोई कक्षा आवंटित नहीं की गई है। कृपया प्राचार्य से संपर्क करें।")
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            assignedClassLabels.forEach { cls ->
                                AssistChip(onClick = {}, label = { Text(cls) })
                            }
                        }
                        Text(
                            text = if (canMarkAnyClassAttendance) {
                                "आप केवल अपनी आवंटित कक्षाओं एवं स्थानापन्न (Substitute) कक्षाओं के विद्यार्थियों की उपस्थिति और रिकॉर्ड देख व दर्ज कर सकते हैं।"
                            } else {
                                "आप विषय शिक्षक के रूप में अपनी आवंटित कक्षाओं के विद्यार्थियों, समय-सारणी एवं शैक्षणिक रिकॉर्ड देख सकते हैं।"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                if (canMarkAnyClassAttendance) {
                    Button(onClick = { showAssignedClassesDialog = false; onOpenDailyAttendance() }) {
                        Text("उपस्थिति खोलें")
                    }
                } else {
                    Button(onClick = { showAssignedClassesDialog = false; onOpenStudentsList() }) {
                        Text("विद्यार्थी सूची देखें")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showAssignedClassesDialog = false }) { Text("बंद करें") }
            }
        )
    }

    // Dialog: My Assigned Subjects
    if (showSubjectsDialog) {
        AlertDialog(
            onDismissRequest = { showSubjectsDialog = false },
            title = { Text("मेरे आवंटित विषय (My Assigned Subjects)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (assignedSubjects.isEmpty()) {
                        Text("अभी कोई विषय मैप नहीं किया गया है। प्राचार्य द्वारा समय-सारणी व विषय मैपिंग करने पर यहाँ दिखाई देगा।")
                    } else {
                        assignedSubjects.forEach { subj ->
                            Text("• $subj", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showSubjectsDialog = false; onOpenTimetable() }) {
                    Text("समय-सारणी देखें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubjectsDialog = false }) { Text("बंद करें") }
            }
        )
    }

    // Dialog: My Responsibilities
    if (showResponsibilitiesDialog) {
        AlertDialog(
            onDismissRequest = { showResponsibilitiesDialog = false },
            title = { Text("मेरी जिम्मेदारियां (My Responsibilities)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (ownRegistration?.isClassTeacher == true) {
                        Text(
                            text = "• कक्षा शिक्षक (Class Teacher): कक्षा ${ownRegistration.classTeacherClass}-${ownRegistration.classTeacherSection}",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = responsibilitiesText.ifBlank {
                            "• नियमित कक्षा शिक्षण एवं दैनिक छात्र उपस्थिति पंजीयन"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showResponsibilitiesDialog = false }) { Text("ठीक है") }
            }
        )
    }

    // Dialog: Change Password
    if (showChangePasswordDialog) {
        var currentPwd by remember { mutableStateOf("") }
        var newPwd by remember { mutableStateOf("") }
        var confirmPwd by remember { mutableStateOf("") }
        var pwdError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showChangePasswordDialog = false },
            title = { Text("पासवर्ड बदलें (Change Password)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = currentPwd,
                        onValueChange = { currentPwd = it; pwdError = null },
                        label = { Text("वर्तमान पासवर्ड (Current Password)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPwd,
                        onValueChange = { newPwd = it; pwdError = null },
                        label = { Text("नया पासवर्ड (New Password — 6+ chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPwd,
                        onValueChange = { confirmPwd = it; pwdError = null },
                        label = { Text("नए पासवर्ड की पुष्टि करें") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!pwdError.isNullOrBlank()) {
                        Text(pwdError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    when {
                        currentPwd.isBlank() -> pwdError = "वर्तमान पासवर्ड दर्ज करें।"
                        newPwd.length < 6 -> pwdError = "नया पासवर्ड कम से कम 6 अक्षरों का होना चाहिए।"
                        newPwd != confirmPwd -> pwdError = "नया पासवर्ड और पुष्टि मेल नहीं खाते।"
                        else -> {
                            onChangePassword(currentPwd, newPwd) {
                                showChangePasswordDialog = false
                            }
                        }
                    }
                }) {
                    Text("अपडेट करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangePasswordDialog = false }) { Text("रद्द करें") }
            }
        )
    }
}

private data class TeacherMenuTile(
    val hindiTitle: String,
    val englishTitle: String,
    val icon: ImageVector,
    val tint: Color,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
private fun TeacherStatTile(
    label: String,
    value: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.11f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1
            )
        }
    }
}
