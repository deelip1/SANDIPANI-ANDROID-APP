package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AttendanceRecord
import com.example.data.model.EffectivePermissions
import com.example.data.model.MissingFieldFilter
import com.example.data.model.OverallAttendanceSummary
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolSettings
import com.example.data.model.Student
import com.example.data.repository.PrincipalAttendanceAggregator
import com.example.data.repository.StudentMissingInfoScanner
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MissingInfoReportScreen
import com.example.ui.theme.SandipaniSchoolTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("सांदीपनि शाजापुर", appName)
    }

    @Test
    fun `missing info report screen renders critical cards and triggers firestore scan`() {
        var scanTriggered = false
        val students = listOf(
            Student(
                id = "s_aadhaar",
                name = "आरव शर्मा",
                rollNo = "1",
                className = "8",
                section = "A",
                aadhaarNumber = "",
                mobileNumber = "9876543210",
                samagraId = "123456789"
            ),
            Student(
                id = "s_mobile",
                name = "प्रिया वर्मा",
                rollNo = "2",
                className = "8",
                section = "A",
                aadhaarNumber = "123456789012",
                mobileNumber = "",
                samagraId = ""
            )
        )
        val report = StudentMissingInfoScanner.analyze(students)

        composeTestRule.setContent {
            SandipaniSchoolTheme {
                MissingInfoReportScreen(
                    report = report,
                    isScanning = false,
                    permissions = EffectivePermissions.from(SchoolSettings(), actingAsPrincipal = true),
                    onScanFirestore = { scanTriggered = true },
                    onExportStudents = { _, _, _, _, _ -> },
                    onEditStudent = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("scan_firestore_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue("Tapping scan button should invoke Firestore scan callback", scanTriggered)

        composeTestRule.onNodeWithTag("missing_critical_card_${MissingFieldFilter.MISSING_AADHAAR.name}")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun `principal dashboard renders class-wise bar chart and inspects tapped class`() {
        val dateIso = "2026-11-21"
        val students = listOf(
            Student(id = "s1", name = "आरव", className = "8", section = "A"),
            Student(id = "s2", name = "प्रिया", className = "10", section = "A")
        )
        val records = listOf(
            AttendanceRecord(
                id = "r1",
                dateIso = dateIso,
                className = "8",
                section = "A",
                totalStudents = 20,
                presentCount = 18,
                absentCount = 2
            ),
            AttendanceRecord(
                id = "r2",
                dateIso = dateIso,
                className = "10",
                section = "A",
                totalStudents = 20,
                presentCount = 13,
                absentCount = 7
            )
        )
        val analytics = PrincipalAttendanceAggregator.aggregate(dateIso, students, records)
        val summary = OverallAttendanceSummary(
            dateIso = dateIso,
            totalEnrolled = 40,
            totalMarkedStudents = 40,
            totalPresent = 31,
            totalAbsent = 9,
            totalLeave = 0,
            markedSectionsCount = 2,
            totalSectionsCount = 2,
            classSummaries = analytics.classAggregates.flatMap { it.sections }
        )

        var openedClass: String? = null
        composeTestRule.setContent {
            SandipaniSchoolTheme {
                DashboardScreen(
                    schoolName = SCHOOL_FULL_NAME_HI,
                    summary = summary,
                    analytics = analytics,
                    permissions = EffectivePermissions.from(SchoolSettings(), actingAsPrincipal = true),
                    isActualPrincipal = true,
                    previewTeacherMode = false,
                    onSelectDate = {},
                    onPrevDay = {},
                    onNextDay = {},
                    onTodayClick = {},
                    onToggleTeacherPreview = {},
                    onOpenClassAttendance = { cls, _ -> openedClass = cls },
                    onExportAttendancePdf = {},
                    onAddFirstStudent = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("principal_class_bar_chart_card"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chart_bar_class_10").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chart_inspect_open_attendance").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("10", openedClass)
    }

    @Test
    fun `principal calendar view selects a specific date and displays consolidated class report`() {
        val dateIso = "2026-11-21"
        val prevIso = "2026-11-20"
        val students = listOf(
            Student(id = "s1", name = "आरव", className = "8", section = "A"),
            Student(id = "s2", name = "प्रिया", className = "10", section = "A")
        )
        val records = listOf(
            AttendanceRecord(
                id = "r1",
                dateIso = dateIso,
                className = "8",
                section = "A",
                totalStudents = 20,
                presentCount = 18,
                absentCount = 2
            ),
            AttendanceRecord(
                id = "r2",
                dateIso = prevIso,
                className = "10",
                section = "A",
                totalStudents = 25,
                presentCount = 22,
                absentCount = 3
            )
        )
        val analytics = PrincipalAttendanceAggregator.aggregate(dateIso, students, records)
        val summary = OverallAttendanceSummary(
            dateIso = dateIso,
            totalEnrolled = 45,
            totalMarkedStudents = 20,
            totalPresent = 18,
            totalAbsent = 2,
            totalLeave = 0,
            markedSectionsCount = 1,
            totalSectionsCount = 2,
            classSummaries = analytics.classAggregates.flatMap { it.sections }
        )

        var selectedDate: String? = null
        composeTestRule.setContent {
            SandipaniSchoolTheme {
                DashboardScreen(
                    schoolName = SCHOOL_FULL_NAME_HI,
                    summary = summary,
                    analytics = analytics,
                    permissions = EffectivePermissions.from(SchoolSettings(), actingAsPrincipal = true),
                    isActualPrincipal = true,
                    previewTeacherMode = false,
                    onSelectDate = { selectedDate = it },
                    onPrevDay = {},
                    onNextDay = {},
                    onTodayClick = {},
                    onToggleTeacherPreview = {},
                    onOpenClassAttendance = { _, _ -> },
                    onExportAttendancePdf = {},
                    onAddFirstStudent = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        // Switch to Calendar Report mode
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("dashboard_mode_calendar"))
        composeTestRule.onNodeWithTag("dashboard_mode_calendar").performClick()
        composeTestRule.waitForIdle()

        // Tap Nov 20 on the calendar
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("principal_calendar_card"))
        composeTestRule.onNodeWithTag("calendar_day_$prevIso").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(prevIso, selectedDate)

        // Verify consolidated day report table renders both classes and grand total
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("consolidated_day_report_card"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("consolidated_row_class_8").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("consolidated_row_class_10").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("consolidated_grand_total_row").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `all AndroidViewModel subclasses expose public Application constructor to prevent startup crash`() {
        val dakshataCtor = com.example.ui.viewmodel.DakshataViewModel::class.java
            .getConstructor(android.app.Application::class.java)
        val staffCtor = com.example.ui.viewmodel.StaffManagementViewModel::class.java
            .getConstructor(android.app.Application::class.java)
        val advCtor = com.example.ui.viewmodel.AdvancedAttendanceViewModel::class.java
            .getConstructor(android.app.Application::class.java)
        assertTrue(dakshataCtor != null && staffCtor != null && advCtor != null)
    }

    @Test
    fun `staff management screen renders directory and switches to bulk import tab`() {
        val sampleStaff = listOf(
            com.example.data.model.StaffRecord(
                id = "stf_1",
                employeeCode = "TCH-1001",
                fullName = "सुनीता वर्मा",
                staffCategory = com.example.data.model.StaffCategory.TEACHING.name,
                role = com.example.data.model.StaffRole.TEACHER.name,
                designation = "माध्यमिक शिक्षक",
                assignedClass = "6",
                assignedSection = "A",
                assignedSubjects = listOf("Mathematics", "Science")
            )
        )
        composeTestRule.setContent {
            SandipaniSchoolTheme {
                com.example.ui.screens.StaffManagementScreen(
                    staffRecords = sampleStaff,
                    canManageStaff = true,
                    isBusy = false,
                    snackbarHostState = androidx.compose.material3.SnackbarHostState(),
                    onBack = {},
                    onAddStaffClick = {},
                    onEditStaffClick = {},
                    onDeleteStaff = {},
                    onBulkImportStaff = { _, _ -> },
                    onSaveCsvArtifact = {},
                    onShareCsvArtifact = {},
                    onShowMessage = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("staff_card_TCH-1001").assertIsDisplayed()
        composeTestRule.onNodeWithTag("staff_hub_tab_import").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("staff_import_upload_file_btn").assertIsDisplayed()
    }
}

