package com.example

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.BusRoute
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TransportMode
import com.example.ui.screens.AdminBusRoutesScreen
import com.example.ui.screens.TransportImportExecutionSummary
import com.example.ui.screens.TransportationImportScreen
import com.example.ui.theme.SandipaniSchoolTheme
import com.example.util.AppFontSizeOption
import com.example.util.FontScalePreferenceStore
import com.example.util.StudentImportHelper
import com.example.util.TransportFleetAnalyticsEngine
import com.example.util.TransportImportDatasetType
import com.example.util.TransportImportMode
import com.example.util.TransportRawSheet
import com.example.util.TransportationImportHelper
import com.example.util.TransportationTemplateExporter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TransportationImportVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun allSevenTemplatesRoundTripThroughXlsxAndCsvAndAutoMapCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val existingRoutes = listOf(
            BusRoute(
                id = "route_doc_1",
                routeNo = "Route-01",
                routeName = "Shajapur - Maksi Road",
                busNumber = "MP-42-P-1024",
                active = true
            )
        )
        val existingStudents = listOf(
            Student(
                id = "stu_1",
                scholarNo = "SCH-1001",
                name = "Aarav Sharma",
                className = "6",
                section = "A"
            ),
            Student(
                id = "stu_2",
                scholarNo = "SCH-1002",
                name = "Ananya Verma",
                className = "7",
                section = "B"
            )
        )

        TransportImportDatasetType.entries.forEach { dataset ->
            // 1. Generate Excel (.xlsx) template and parse it right back with StudentImportHelper's XLSX parser
            val xlsxArtifact = TransportationTemplateExporter.generateTemplateXlsx(context, dataset).getOrThrow()
            assertTrue("XLSX template must be non-empty for $dataset", xlsxArtifact.file.length() > 100)

            val parsedXlsx = StudentImportHelper.readSpreadsheetFromStream(
                fileName = xlsxArtifact.displayName,
                isExcel = true,
                inputStream = ByteArrayInputStream(xlsxArtifact.file.readBytes())
            ).getOrThrow()

            val sheet = TransportRawSheet("Sheet1", parsedXlsx.headers, parsedXlsx.dataRows)
            val mapping = TransportationImportHelper.autoMapHeaders(sheet.headers, dataset)
            assertTrue("Auto-mapping should map multiple columns for $dataset", mapping.size >= 4)

            val plan = TransportationImportHelper.buildImportPlan(
                sheet = sheet,
                datasetType = dataset,
                columnMapping = mapping,
                existingRoutes = existingRoutes,
                existingStudents = existingStudents,
                existingStaff = emptyList()
            )
            assertTrue(
                "Sample template for $dataset should yield actionable records, got 0",
                plan.totalActionableCount > 0
            )
            assertEquals("Sample template for $dataset should have 0 skipped rows", 0, plan.skippedRowCount)

            // 2. Also verify CSV template generation
            val csvArtifact = TransportationTemplateExporter.generateTemplateCsv(context, dataset).getOrThrow()
            assertTrue("CSV template must be non-empty for $dataset", csvArtifact.file.readText().lines().size >= 2)
        }
    }

    @Test
    fun busStopMasterSortsStopsAndMergesIntoExistingRouteWithoutDuplicates() {
        val existingRoute = BusRoute(
            id = "rt_1",
            routeNo = "Route-01",
            routeName = "Maksi Road",
            busNumber = "MP-42-P-1024",
            driverName = "Ramesh Patidar"
        )
        val csv = """
            Stop ID,Stop Name,Stop Address,Route ID,Stop Sequence,Pickup Time,Drop Time
            STP-3,School Crossing,Near Gate,Route-01,3,07:40 AM,02:10 PM
            STP-1,Maksi Tiraha,Highway Junction,Route-01,1,07:15 AM,02:35 PM
            STP-2,Tanki Chauraha,Water Tank,Route-01,2,07:25 AM,02:25 PM
        """.trimIndent()

        val raw = TransportationImportHelper.parsePastedText(csv).getOrThrow()
        val sheet = raw.sheets.first()
        val mapping = TransportationImportHelper.autoMapHeaders(sheet.headers, TransportImportDatasetType.BUS_STOP_MASTER)
        val plan = TransportationImportHelper.buildImportPlan(
            sheet = sheet,
            datasetType = TransportImportDatasetType.BUS_STOP_MASTER,
            columnMapping = mapping,
            existingRoutes = listOf(existingRoute),
            existingStudents = emptyList(),
            existingStaff = emptyList()
        )

        assertEquals(0, plan.routesToCreate.size)
        assertEquals(1, plan.routesToUpdate.size)
        val updated = plan.routesToUpdate.first()
        assertEquals("rt_1", updated.id)
        assertEquals("Ramesh Patidar", updated.driverName) // Preserves existing driver!
        assertEquals(listOf("Maksi Tiraha", "Tanki Chauraha", "School Crossing"), updated.routeWaypoints)
        assertEquals(3, updated.stopTimings.size)
        assertTrue(updated.stopTimings.first().contains("Pickup: 07:15 AM"))
    }

    @Test
    fun driverAndStudentMappingPreserveExistingRecordsAndFlagUnmatchedStudents() {
        val existingRoute = BusRoute(
            id = "rt_1",
            routeNo = "Route-01",
            routeName = "Maksi Road",
            busNumber = "MP-42-P-1024"
        )
        val driverCsv = """
            Driver ID,Driver Name,Mobile Number,Driving Licence No,Licence Expiry,Assigned Bus,Assigned Route,Active Status
            DRV-901,Vikram Singh,9826099999,MP42-2020111,2030-01-01,MP-42-P-1024,Route-01,Active
        """.trimIndent()

        val driverRaw = TransportationImportHelper.parsePastedText(driverCsv).getOrThrow()
        val driverMap = TransportationImportHelper.autoMapHeaders(
            driverRaw.sheets.first().headers,
            TransportImportDatasetType.DRIVER_DETAILS
        )
        val driverPlan = TransportationImportHelper.buildImportPlan(
            sheet = driverRaw.sheets.first(),
            datasetType = TransportImportDatasetType.DRIVER_DETAILS,
            columnMapping = driverMap,
            existingRoutes = listOf(existingRoute),
            existingStudents = emptyList(),
            existingStaff = emptyList()
        )
        assertEquals(1, driverPlan.staffToUpsert.size)
        assertEquals(StaffRole.DRIVER.name, driverPlan.staffToUpsert.first().role)
        assertEquals(1, driverPlan.routesToUpdate.size)
        assertEquals("Vikram Singh", driverPlan.routesToUpdate.first().driverName)

        // Student mapping: 1 matched, 1 unmatched (must be skipped, never duplicated)
        val studentCsv = """
            Scholar No,Student Name,Class,Section,Assigned Bus,Assigned Route,Assigned Stop,Transport Status
            SCH-500,Rohan Verma,5,A,MP-42-P-1024,Route-01,Tanki Chauraha,Using Transport
            SCH-999,Unknown Student,5,A,MP-42-P-1024,Route-01,Tanki Chauraha,Using Transport
        """.trimIndent()
        val stuRaw = TransportationImportHelper.parsePastedText(studentCsv).getOrThrow()
        val stuMap = TransportationImportHelper.autoMapHeaders(
            stuRaw.sheets.first().headers,
            TransportImportDatasetType.STUDENT_TRANSPORT_MAPPING
        )
        val stuPlan = TransportationImportHelper.buildImportPlan(
            sheet = stuRaw.sheets.first(),
            datasetType = TransportImportDatasetType.STUDENT_TRANSPORT_MAPPING,
            columnMapping = stuMap,
            existingRoutes = listOf(existingRoute),
            existingStudents = listOf(
                Student(id = "stu_500", scholarNo = "SCH-500", name = "Rohan Verma", className = "5", section = "A")
            ),
            existingStaff = emptyList()
        )
        assertEquals(1, stuPlan.studentAllocations.size)
        assertEquals("stu_500", stuPlan.studentAllocations.first().studentId)
        assertEquals(TransportMode.SCHOOL_BUS, stuPlan.studentAllocations.first().transportMode)
        assertEquals(1, stuPlan.skippedRowCount)
    }

    @Test
    fun adminBusRoutesScreenShowsImportButtonForAdminAndHidesForNonAdmin() {
        var importClicked = false
        composeRule.setContent {
            SandipaniSchoolTheme {
                AdminBusRoutesScreen(
                    routes = emptyList(),
                    students = emptyList(),
                    staffProfiles = emptyList(),
                    canManageRoutes = true,
                    isBusy = false,
                    snackbarHostState = SnackbarHostState(),
                    onBack = {},
                    onSaveRoute = { _, _ -> },
                    onDeleteRoute = {},
                    onShowMessage = {},
                    onOpenTransportationImport = { importClicked = true }
                )
            }
        }
        composeRule.onNodeWithTag("admin_bus_routes_hero_import_button").assertIsDisplayed().performClick()
        assertTrue(importClicked)
    }

    @Test
    fun transportationImportScreenParsesPastedCsvAndExecutesImport() {
        var executedRoutes = 0
        composeRule.setContent {
            SandipaniSchoolTheme {
                TransportationImportScreen(
                    existingRoutes = emptyList(),
                    existingStudents = emptyList(),
                    existingStaff = emptyList(),
                    canManageRoutes = true,
                    isBusy = false,
                    snackbarHostState = SnackbarHostState(),
                    onBack = {},
                    onOpenBusRoutesMaster = {},
                    onSaveTemplateExcel = {},
                    onSaveTemplateCsv = {},
                    onExecuteImport = { plan, _ ->
                        executedRoutes = plan.routesToCreate.size
                        Result.success(
                            TransportImportExecutionSummary(
                                datasetType = plan.datasetType,
                                routesCreated = plan.routesToCreate.size,
                                routesUpdated = plan.routesToUpdate.size,
                                staffCreated = plan.staffToUpsert.size,
                                staffUpdated = 0,
                                studentsMapped = plan.studentAllocations.size
                            )
                        )
                    },
                    onShowMessage = {}
                )
            }
        }

        val list = composeRule.onNodeWithTag("transport_import_list")
        list.performScrollToNode(hasTestTag("transport_toggle_paste_button"))
        composeRule.onNodeWithTag("transport_toggle_paste_button").performClick()
        list.performScrollToNode(hasTestTag("transport_paste_text_input"))
        composeRule.onNodeWithTag("transport_paste_text_input").performTextInput(
            "Route ID,Route Name,Bus Registration No,Driver Name,Driver Mobile\n" +
                "Route-05,Shajapur - Agar Road,MP-42-P-5505,Kailash Yadav,9826055555"
        )
        list.performScrollToNode(hasTestTag("transport_parse_pasted_button"))
        composeRule.onNodeWithTag("transport_parse_pasted_button").performClick()
        composeRule.waitForIdle()
        list.performScrollToNode(hasTestTag("transport_confirm_import_button"))
        composeRule.onNodeWithTag("transport_confirm_import_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, executedRoutes)
        list.performScrollToNode(hasTestTag("transport_import_success_card"))
        composeRule.onNodeWithTag("transport_import_success_card").assertIsDisplayed()
    }

    @Test
    fun addNewOnlySkipsExistingUpdatesAndUpdateModeBuildsOldToNewDiffs() {
        val existingRoute = BusRoute(
            id = "rt_1",
            routeNo = "Route-01",
            routeName = "Old Maksi Road",
            busNumber = "MP-42-P-1001",
            driverName = "Old Driver"
        )
        val csv = """
            Route ID,Route Name,Bus Registration No,Driver Name
            Route-01,New Maksi Express,MP-42-P-1024,New Driver
            Route-02,Agar Road,MP-42-P-2024,Second Driver
        """.trimIndent()
        val sheet = TransportationImportHelper.parsePastedText(csv).getOrThrow().sheets.first()
        val mapping = TransportationImportHelper.autoMapHeaders(sheet.headers, TransportImportDatasetType.BUS_ROUTE_STAFF_MAPPING)

        val addOnlyPlan = TransportationImportHelper.buildImportPlan(
            sheet = sheet,
            datasetType = TransportImportDatasetType.BUS_ROUTE_STAFF_MAPPING,
            columnMapping = mapping,
            existingRoutes = listOf(existingRoute),
            existingStudents = emptyList(),
            existingStaff = emptyList(),
            importMode = TransportImportMode.ADD_NEW_ONLY
        )
        assertEquals(1, addOnlyPlan.routesToCreate.size)
        assertEquals(0, addOnlyPlan.routesToUpdate.size)
        assertEquals(1, addOnlyPlan.skippedRowCount)

        val updatePlan = TransportationImportHelper.buildImportPlan(
            sheet = sheet,
            datasetType = TransportImportDatasetType.BUS_ROUTE_STAFF_MAPPING,
            columnMapping = mapping,
            existingRoutes = listOf(existingRoute),
            existingStudents = emptyList(),
            existingStaff = emptyList(),
            importMode = TransportImportMode.ADD_AND_UPDATE_EXISTING
        )
        assertEquals(1, updatePlan.routesToCreate.size)
        assertEquals(1, updatePlan.routesToUpdate.size)
        val diffs = updatePlan.previewRows.flatMap { it.diffs }
        assertTrue(diffs.any { it.fieldLabel == "बस नंबर" && it.oldValue == "MP-42-P-1001" && it.newValue == "MP-42-P-1024" })
        assertTrue(diffs.any { it.fieldLabel == "चालक" && it.oldValue == "Old Driver" && it.newValue == "New Driver" })
    }

    @Test
    fun ambiguousStudentNamesWithoutScholarNoAreStrictlyRejected() {
        val existingRoute = BusRoute(id = "rt_1", routeNo = "Route-01", busNumber = "MP-42-P-1024")
        val duplicateStudents = listOf(
            Student(id = "stu_a", scholarNo = "SCH-1", name = "Aarav Sharma", className = "6", section = "A"),
            Student(id = "stu_b", scholarNo = "SCH-2", name = "Aarav Sharma", className = "6", section = "A")
        )
        val csv = """
            Student Name,Class,Section,Assigned Bus,Assigned Route,Transport Status
            Aarav Sharma,6,A,MP-42-P-1024,Route-01,Using Transport
        """.trimIndent()
        val sheet = TransportationImportHelper.parsePastedText(csv).getOrThrow().sheets.first()
        val mapping = TransportationImportHelper.autoMapHeaders(sheet.headers, TransportImportDatasetType.STUDENT_TRANSPORT_MAPPING)
        val plan = TransportationImportHelper.buildImportPlan(
            sheet = sheet,
            datasetType = TransportImportDatasetType.STUDENT_TRANSPORT_MAPPING,
            columnMapping = mapping,
            existingRoutes = listOf(existingRoute),
            existingStudents = duplicateStudents,
            existingStaff = emptyList()
        )
        assertEquals(0, plan.studentAllocations.size)
        assertEquals(1, plan.skippedRowCount)
        assertTrue(plan.warnings.any { it.contains("Multiple", ignoreCase = true) || it.contains("ambiguous", ignoreCase = true) || it.contains("Scholar", ignoreCase = true) })
    }

    @Test
    fun transportFleetAnalyticsComputesAllTwelveKpisAndAlertsAccurately() {
        val routes = listOf(
            BusRoute(
                id = "r1",
                routeNo = "Route-01",
                busNumber = "MP-42-P-1001",
                driverName = "Ramesh",
                conductorName = "",
                routeWaypoints = listOf("Stop A", "Stop B"),
                fitnessExpiry = "2020-01-01",
                active = true
            ),
            BusRoute(
                id = "r2",
                routeNo = "Route-02",
                busNumber = "MP-42-P-1001", // Conflict: duplicate active bus!
                driverName = "",
                conductorName = "Suresh",
                routeWaypoints = listOf("Stop C"),
                active = true
            ),
            BusRoute(
                id = "r3",
                routeNo = "Route-03",
                busNumber = "MP-42-P-3003",
                active = false
            )
        )
        val students = listOf(
            Student(id = "s1", name = "A", transportMode = TransportMode.SCHOOL_BUS.name, busRouteNo = "Route-01"),
            Student(id = "s2", name = "B", transportMode = TransportMode.SELF.name)
        )
        val staff = listOf(
            StaffRecord(id = "d1", fullName = "Ramesh", role = StaffRole.DRIVER.name, status = "ACTIVE"),
            StaffRecord(id = "c1", fullName = "Suresh", role = StaffRole.CONDUCTOR.name, status = "ACTIVE")
        )

        val analytics = TransportFleetAnalyticsEngine.compute(routes, students, staff)
        assertEquals(2, analytics.totalBuses) // MP-42-P-1001 & MP-42-P-3003
        assertEquals(1, analytics.activeBuses)
        assertEquals(1, analytics.inactiveBuses)
        assertEquals(3, analytics.totalRoutes)
        assertEquals(3, analytics.totalBusStops)
        assertEquals(1, analytics.activeDrivers)
        assertEquals(1, analytics.activeConductors)
        assertEquals(1, analytics.studentsUsingTransport)
        assertEquals(1, analytics.studentsNotUsingTransport)
        assertEquals(1, analytics.busesWithoutDriver)
        assertEquals(1, analytics.busesWithoutConductor)
        assertTrue(analytics.incompleteOrConflictingMappings >= 2)
        assertTrue(analytics.expiringDocumentsCount >= 1)
    }

    @Test
    fun perUserZoomPreferencesAreStrictlyIsolatedAcrossUsers() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        FontScalePreferenceStore.saveFontSize(context, AppFontSizeOption.ZOOM_150, userId = "uid_teacher_alpha")
        FontScalePreferenceStore.saveFontSize(context, AppFontSizeOption.ZOOM_90, userId = "uid_teacher_beta")

        val alphaZoom = FontScalePreferenceStore.observeFontSize(context, userId = "uid_teacher_alpha").first()
        val betaZoom = FontScalePreferenceStore.observeFontSize(context, userId = "uid_teacher_beta").first()
        val freshUserZoom = FontScalePreferenceStore.observeFontSize(context, userId = "uid_teacher_gamma").first()

        assertEquals(AppFontSizeOption.ZOOM_150, alphaZoom)
        assertEquals(AppFontSizeOption.ZOOM_90, betaZoom)
        assertEquals(AppFontSizeOption.ZOOM_100, freshUserZoom)
    }
}
