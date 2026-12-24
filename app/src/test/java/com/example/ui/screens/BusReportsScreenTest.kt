package com.example.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.BusRoute
import com.example.data.model.EffectivePermissions
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TransportMode
import com.example.ui.theme.SandipaniSchoolTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BusReportsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleRoutes() = listOf(
        BusRoute(
            id = "r1",
            routeNo = "Route-1",
            routeName = "Shajapur - Lalghati",
            busNumber = "MP-42-P-0001",
            stops = "Lalghati, AB Road",
            driverName = "RameshDriver",
            driverMobile = "9876500001",
            driverUid = "drv_1",
            busCapacity = 40,
            active = true
        ),
        BusRoute(
            id = "r2",
            routeNo = "Route-2",
            routeName = "Shajapur - Maksi",
            busNumber = "MP-42-P-0002",
            stops = "Maksi",
            driverName = "SureshDriver",
            driverMobile = "9876500002",
            driverUid = "drv_2",
            busCapacity = 30,
            active = true
        )
    )

    private fun sampleStudents() = listOf(
        Student(
            id = "stu_1",
            name = "Aarav Sharma",
            fatherName = "Rajesh Sharma",
            className = "7",
            section = "A",
            rollNo = "1",
            scholarNo = "SCH-101",
            transportMode = TransportMode.SCHOOL_BUS.name,
            busRouteNo = "Route-1",
            busStopName = "Lalghati",
            mobileNumber = "9876543210"
        ),
        Student(
            id = "stu_2",
            name = "Bhavna Verma",
            fatherName = "Suresh Verma",
            className = "10",
            section = "B",
            rollNo = "2",
            scholarNo = "SCH-102",
            transportMode = TransportMode.SCHOOL_BUS.name,
            busRouteNo = "Route-2",
            busStopName = "Maksi",
            mobileNumber = "9123456789"
        )
    )

    @Test
    fun `principal can switch tabs and toggle phone privacy mask`() {
        val settings = SchoolSettings()
        composeTestRule.setContent {
            SandipaniSchoolTheme {
                BusReportsScreen(
                    schoolName = SCHOOL_FULL_NAME_HI,
                    dateIso = "2026-12-24",
                    currentUserId = "p1",
                    currentUserName = "Principal",
                    effectiveRole = StaffRole.PRINCIPAL,
                    staffProfile = null,
                    permissions = EffectivePermissions.from(settings, StaffRole.PRINCIPAL),
                    allStudents = sampleStudents(),
                    scopedStudents = emptyList(),
                    accessibleRoutes = sampleRoutes(),
                    onShowMessage = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Scroll to Route-1 header & confirm student row exists
        composeTestRule.onNodeWithTag("bus_reports_list")
            .performScrollToNode(hasTestTag("bus_route_group_header_route-1"))
        composeTestRule.onNodeWithTag("bus_route_group_header_route-1").assertIsDisplayed()

        // Switch to Class-wise tab
        composeTestRule.onNodeWithTag("bus_reports_list")
            .performScrollToNode(hasTestTag("bus_report_tab_class_wise"))
        composeTestRule.onNodeWithTag("bus_report_tab_class_wise").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("bus_reports_list")
            .performScrollToNode(hasTestTag("bus_class_group_header_7-A"))
        composeTestRule.onNodeWithTag("bus_class_group_header_7-A").assertIsDisplayed()

        // Student 7-A card is rendered directly under Class 7-A header with full mobile visible
        composeTestRule.onNodeWithTag("bus_reports_list")
            .performScrollToNode(hasTestTag("bus_report_student_card_stu_1"))
        composeTestRule.onNodeWithText("9876543210", substring = true).assertIsDisplayed()

        // Toggle privacy switch -> mobile must become masked
        composeTestRule.onNodeWithTag("bus_reports_list")
            .performScrollToNode(hasTestTag("bus_report_privacy_switch"))
        composeTestRule.onNodeWithTag("bus_report_privacy_switch").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("bus_reports_list")
            .performScrollToNode(hasTestTag("bus_report_student_card_stu_1"))
        composeTestRule.onNodeWithText("XXXXXX3210", substring = true).assertIsDisplayed()
    }

    @Test
    fun `student role is denied access to bus reports screen`() {
        val settings = SchoolSettings()
        composeTestRule.setContent {
            SandipaniSchoolTheme {
                BusReportsScreen(
                    schoolName = SCHOOL_FULL_NAME_HI,
                    dateIso = "2026-12-24",
                    currentUserId = "stu_1",
                    currentUserName = "Aarav",
                    effectiveRole = StaffRole.STUDENT,
                    staffProfile = null,
                    permissions = EffectivePermissions.from(settings, StaffRole.STUDENT),
                    allStudents = sampleStudents(),
                    scopedStudents = sampleStudents(),
                    accessibleRoutes = sampleRoutes(),
                    onShowMessage = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bus_report_access_denied_card").assertIsDisplayed()
    }

    @Test
    fun `driver role only sees assigned route and masked numbers by default`() {
        val settings = SchoolSettings()
        val driverProfile = StaffProfile(
            id = "drv_1",
            userId = "drv_1",
            role = StaffRole.DRIVER.name,
            assignedBusRoutes = listOf("Route-1")
        )
        composeTestRule.setContent {
            SandipaniSchoolTheme {
                BusReportsScreen(
                    schoolName = SCHOOL_FULL_NAME_HI,
                    dateIso = "2026-12-24",
                    currentUserId = "drv_1",
                    currentUserName = "RameshDriver",
                    effectiveRole = StaffRole.DRIVER,
                    staffProfile = driverProfile,
                    permissions = EffectivePermissions.from(settings, StaffRole.DRIVER, driverProfile),
                    allStudents = sampleStudents(),
                    scopedStudents = emptyList(),
                    accessibleRoutes = sampleRoutes(),
                    onShowMessage = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("bus_reports_list")
            .performScrollToNode(hasTestTag("bus_route_group_header_route-1"))
        composeTestRule.onNodeWithTag("bus_route_group_header_route-1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bus_route_group_header_route-2").assertDoesNotExist()
        composeTestRule.onNodeWithTag("bus_reports_list")
            .performScrollToNode(hasTestTag("bus_report_student_card_stu_1"))
        composeTestRule.onNodeWithText("XXXXXX3210", substring = true).assertIsDisplayed()
    }
}
