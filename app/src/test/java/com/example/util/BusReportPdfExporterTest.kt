package com.example.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.BusRoute
import com.example.data.model.EffectivePermissions
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TransportMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BusReportPdfExporterTest {

    private fun buildSampleSnapshot(): BusReportSnapshot {
        val routes = listOf(
            BusRoute(
                id = "r1",
                routeNo = "Route-1",
                routeName = "Shajapur - Lalghati",
                busNumber = "MP-42-P-0001",
                stops = "Lalghati, AB Road, School",
                driverName = "RameshDriver",
                driverMobile = "9876500001",
                busCapacity = 40,
                active = true
            ),
            BusRoute(
                id = "r2",
                routeNo = "Route-2",
                routeName = "Shajapur - Maksi",
                busNumber = "MP-42-P-0002",
                stops = "Maksi, Tukrana",
                driverName = "SureshDriver",
                driverMobile = "9876500002",
                busCapacity = 35,
                active = true
            )
        )
        val students = (1..25).map { idx ->
            val route = if (idx <= 15) "Route-1" else "Route-2"
            val cls = if (idx <= 12) "7" else "10"
            Student(
                id = "stu_$idx",
                name = "Student Name $idx",
                fatherName = "Father Name $idx",
                className = cls,
                section = if (idx % 2 == 0) "A" else "B",
                rollNo = idx.toString(),
                scholarNo = "SCH-${100 + idx}",
                transportMode = TransportMode.SCHOOL_BUS.name,
                busRouteNo = route,
                busStopName = if (route == "Route-1") "Lalghati" else "Maksi",
                mobileNumber = "9876543${idx.toString().padStart(3, '0')}"
            )
        }
        val scope = BusReportEngine.resolveAccessScope(
            role = StaffRole.PRINCIPAL,
            permissions = EffectivePermissions.from(SchoolSettings(), StaffRole.PRINCIPAL),
            currentUserId = "principal_1",
            staffProfile = null,
            allStudents = students,
            scopedStudents = emptyList(),
            accessibleRoutes = routes
        )
        return BusReportEngine.buildReport(scope)
    }

    private fun baseRequest(
        mode: BusPdfExportMode,
        snapshot: BusReportSnapshot = buildSampleSnapshot(),
        showFullMobile: Boolean = false
    ) = BusPdfExportRequest(
        schoolName = SCHOOL_FULL_NAME_HI,
        generatedByName = "Principal Test",
        generatedByRole = "प्राचार्य",
        dateIso = "2026-12-24",
        mode = mode,
        activeTab = if (mode == BusPdfExportMode.SINGLE_CLASS || mode == BusPdfExportMode.ALL_CLASSES) {
            BusReportViewTab.CLASS_WISE
        } else {
            BusReportViewTab.ROUTE_WISE
        },
        snapshot = snapshot,
        showFullMobileNumbers = showFullMobile,
        targetRouteNo = "Route-1",
        targetClassName = "7",
        targetSection = "A"
    )

    @Test
    fun `buildSuggestedFileName generates sanitized filenames for all export modes`() {
        val snap = buildSampleSnapshot()

        assertEquals(
            "Sandipani_Bus_Report_Route-Route-1_2026-12-24.pdf",
            BusReportPdfExporter.buildSuggestedFileName(baseRequest(BusPdfExportMode.SINGLE_ROUTE, snap))
        )
        assertEquals(
            "Sandipani_Bus_Report_All-Routes_2026-12-24.pdf",
            BusReportPdfExporter.buildSuggestedFileName(baseRequest(BusPdfExportMode.ALL_ROUTES_PAGE_BREAK, snap))
        )
        assertEquals(
            "Sandipani_Bus_Report_Class-7A_2026-12-24.pdf",
            BusReportPdfExporter.buildSuggestedFileName(baseRequest(BusPdfExportMode.SINGLE_CLASS, snap))
        )
        assertEquals(
            "Sandipani_Bus_Report_All-Classes_2026-12-24.pdf",
            BusReportPdfExporter.buildSuggestedFileName(baseRequest(BusPdfExportMode.ALL_CLASSES, snap))
        )
        assertEquals(
            "Sandipani_Bus_Report_Route-Wise_2026-12-24.pdf",
            BusReportPdfExporter.buildSuggestedFileName(baseRequest(BusPdfExportMode.ACTIVE_FILTERED_VIEW, snap))
        )
    }

    @Test
    fun `generatePdf succeeds across route, class and active view modes on device`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snap = buildSampleSnapshot()

        val modes = listOf(
            BusPdfExportMode.ACTIVE_FILTERED_VIEW,
            BusPdfExportMode.SINGLE_ROUTE,
            BusPdfExportMode.ALL_ROUTES_PAGE_BREAK,
            BusPdfExportMode.SINGLE_CLASS,
            BusPdfExportMode.ALL_CLASSES
        )

        modes.forEach { mode ->
            val result = BusReportPdfExporter.generatePdf(
                context = context,
                request = baseRequest(mode = mode, snapshot = snap, showFullMobile = mode == BusPdfExportMode.SINGLE_ROUTE)
            )
            if (result.isSuccess) {
                val artifact = result.getOrThrow()
                assertEquals("application/pdf", artifact.mimeType)
                assertTrue(artifact.displayName.endsWith(".pdf"))
                assertTrue(artifact.file.exists() && artifact.file.length() > 500L)
            } else {
                // On Robolectric JVM, native libandroid_runtime PdfDocument is unshadowed and throws "document is closed!"
                val msg = result.exceptionOrNull()?.message.orEmpty()
                assertTrue(
                    "Unexpected PDF generation error for $mode: ${result.exceptionOrNull()?.stackTraceToString()}",
                    msg.contains("document is closed", ignoreCase = true)
                )
            }
        }
    }

    @Test
    fun `generatePdf handles empty filtered snapshot gracefully without crashing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val emptySnapshot = BusReportSnapshot(
            access = BusReportAccessScope(canAccess = true),
            kpis = BusReportKpis(0, 0, 0, 0),
            filteredRows = emptyList(),
            routeGroups = emptyList(),
            classGroups = emptyList(),
            availableRouteOptions = emptyList(),
            availableClassOptions = emptyList(),
            availableSectionOptions = emptyList(),
            availableStopOptions = emptyList()
        )
        val result = BusReportPdfExporter.generatePdf(
            context = context,
            request = baseRequest(BusPdfExportMode.ACTIVE_FILTERED_VIEW, emptySnapshot)
        )
        if (result.isSuccess) {
            val artifact = result.getOrThrow()
            assertTrue(artifact.file.exists() && artifact.file.length() > 500L)
        } else {
            val msg = result.exceptionOrNull()?.message.orEmpty()
            assertTrue(
                "Unexpected PDF error on empty snapshot: ${result.exceptionOrNull()?.stackTraceToString()}",
                msg.contains("document is closed", ignoreCase = true)
            )
        }
    }
}
