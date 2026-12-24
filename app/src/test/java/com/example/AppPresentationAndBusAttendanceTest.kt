package com.example

import com.example.data.model.AppNotificationType
import com.example.data.model.AttendanceStatus
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusTripType
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TransportAttendanceRecord
import com.example.data.model.TransportMode
import com.example.data.repository.BusAttendanceCrossCheckHelper
import com.example.util.AppPresentationPptxGenerator
import com.example.util.AppPresentationSlideContent
import com.example.util.AttendanceNotificationFormatter
import com.example.util.PresentationDeckContext
import com.example.util.PresentationLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class AppPresentationAndBusAttendanceTest {

    @Test
    fun presentationDeckCoversBilingualWorkflowBenefitsScreenshotsAndCreatorCredit() {
        for (lang in PresentationLanguage.entries) {
            val ctx = PresentationDeckContext(
                academicSession = "2026-27",
                totalStudents = 420,
                totalClasses = 12,
                totalTeachers = 28,
                totalBusRoutes = 6,
                language = lang
            )
            val slides = AppPresentationPptxGenerator.buildSlides(ctx)
            assertEquals("Expected 33 slides for $lang", 33, slides.size)

            // Workflow slide must have 8 visual workflow steps
            val workflowSlide = slides[1]
            assertEquals(8, workflowSlide.workflowNodes.size)

            // Module slides must attach screenshots (template or drawable), sub-modules, and per-module workflow steps
            val slidesWithVisuals = slides.count { it.moduleDrawableRes != null || it.screenshotTemplateKey.isNotBlank() }
            assertTrue("Expected >= 22 slides with attached module screenshots", slidesWithVisuals >= 22)
            assertTrue("Expected >= 20 slides with sub-modules", slides.count { it.subModules.isNotEmpty() } >= 20)
            assertTrue("Expected >= 20 slides with per-module workflows", slides.count { it.moduleWorkflowSteps.isNotEmpty() } >= 20)

            // Creator credit & new features verification
            val combinedText = slides.joinToString("\n") {
                "${it.title} ${it.subtitle} ${it.highlightStrip} ${it.subModules.joinToString(" ")} ${it.moduleWorkflowSteps.joinToString(" ")} ${it.bullets.joinToString(" ")}"
            }
            assertTrue("Creator mobile 9993697276 must appear", combinedText.contains("9993697276"))
            assertTrue(
                "Creator credit must include Deelip Jaiswal or Hindi equivalent",
                combinedText.contains("Deelip Jaiswal") || combinedText.contains("दिलीप जायसवाल")
            )
            assertTrue(
                "Creator school Sandipani Vidyalaya Shajapur must appear",
                combinedText.contains("Sandipani Vidyalaya") || combinedText.contains("सांदीपनि विद्यालय")
            )
            assertTrue("Must cover DPI Pre-Board 2026–27", combinedText.contains("Pre-Board", ignoreCase = true) || combinedText.contains("प्रीबोर्ड"))
            assertTrue("Must cover QR Admit Card Scanner", combinedText.contains("QR", ignoreCase = true))
            assertTrue("Must cover Vico charts", combinedText.contains("Vico", ignoreCase = true))
            assertTrue("Must cover 5 themes", combinedText.contains("Theme", ignoreCase = true) || combinedText.contains("थीम"))
            assertTrue("Must cover Vice Principal governance", combinedText.contains("Vice Principal", ignoreCase = true) || combinedText.contains("उप-प्राचार्य"))
            assertTrue("Must cover Psychometric Counseling", combinedText.contains("Psychometric", ignoreCase = true) || combinedText.contains("मनोवैज्ञानिक"))
            assertTrue("Must cover App Zoom", combinedText.contains("Zoom", ignoreCase = true) || combinedText.contains("ज़ूम"))
            assertTrue("Must cover DPDP Act 2023", combinedText.contains("DPDP", ignoreCase = true))
            assertTrue("Must cover SHA-256 watermarks", combinedText.contains("SHA-256", ignoreCase = true))
            assertTrue("Must not leak internal tool names", !combinedText.contains("SecureCoder", ignoreCase = true) && !combinedText.contains("CWE-", ignoreCase = true))
        }
    }

    @Test
    fun pptxBuilderEmbedsRealImagesAndCreatorCoreProperties() {
        val ctx = PresentationDeckContext(language = PresentationLanguage.BILINGUAL)
        val slides = AppPresentationPptxGenerator.buildSlides(ctx)
        val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10)
        val bytes = AppPresentationPptxGenerator.buildPptxBytesWithSlideProvider(slides, ctx) { fakeJpeg }
        assertTrue("PPTX output must not be empty", bytes.isNotEmpty())

        val entries = mutableMapOf<String, String>()
        val mediaFiles = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name.startsWith("ppt/media/")) {
                    mediaFiles.add(entry.name)
                } else {
                    entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        assertTrue("PPTX must embed module screenshot JPEGs in ppt/media/", mediaFiles.size >= 12)
        assertTrue(
            "Content types must register image/jpeg",
            entries["[Content_Types].xml"].orEmpty().contains("image/jpeg")
        )
        assertTrue(
            "Slide 3 XML must include DrawingML <p:pic> for module screenshot",
            entries["ppt/slides/slide3.xml"].orEmpty().contains("<p:pic>")
        )
        assertTrue(
            "Slide 9 XML must include DrawingML <p:pic> for Pratibha Parv screenshot",
            entries["ppt/slides/slide9.xml"].orEmpty().contains("<p:pic>")
        )
        assertTrue(
            "Slide 3 rels must link image relationship rId2",
            entries["ppt/slides/_rels/slide3.xml.rels"].orEmpty().contains("relationships/image")
        )
        val coreXml = entries["docProps/core.xml"].orEmpty()
        assertTrue("core.xml must credit Deelip Jaiswal", coreXml.contains("Deelip Jaiswal"))
        assertTrue("core.xml must credit 9993697276", coreXml.contains("9993697276"))
        assertEquals("9993697276", AppPresentationSlideContent.CREATOR_MOBILE)
    }

    @Test
    fun busCrossCheckAttributesPresentMarkedByConductorDriverAndBusInchargeForClassTeacherAnalysis() {
        val students = listOf(
            Student(id = "stu1", name = "Aarav", className = "8", section = "A", transportMode = TransportMode.SCHOOL_BUS.name, busRouteNo = "R-01"),
            Student(id = "stu2", name = "Diya", className = "8", section = "A", transportMode = TransportMode.SCHOOL_BUS.name, busRouteNo = "R-01"),
            Student(id = "stu3", name = "Kabir", className = "8", section = "A", transportMode = TransportMode.SCHOOL_BUS.name, busRouteNo = "R-02"),
            Student(id = "stu4", name = "Meera", className = "8", section = "A", transportMode = TransportMode.SELF.name, busRouteNo = "")
        )

        val records = listOf(
            TransportAttendanceRecord(
                id = "r1_morning",
                dateIso = "2026-12-04",
                routeNo = "R-01",
                busNumber = "MP-42-P-1001",
                tripType = BusTripType.MORNING_PICKUP.name,
                entries = mapOf(
                    "stu1" to BusBoardingStatus.BOARDED.name,
                    "stu2" to BusBoardingStatus.ABSENT.name
                ),
                entryTimestamps = mapOf("stu1" to "07:40 AM", "stu2" to "07:42 AM"),
                markedByName = "Rajesh Verma",
                markedByRole = StaffRole.CONDUCTOR.name
            ),
            TransportAttendanceRecord(
                id = "r1_afternoon",
                dateIso = "2026-12-04",
                routeNo = "R-01",
                busNumber = "MP-42-P-1001",
                tripType = BusTripType.AFTERNOON_DROP.name,
                entries = mapOf("stu1" to BusBoardingStatus.ARRIVED_DROPPED.name),
                entryTimestamps = mapOf("stu1" to "02:35 PM"),
                markedByName = "Mahesh Patidar",
                markedByRole = StaffRole.DRIVER.name
            ),
            TransportAttendanceRecord(
                id = "r2_morning",
                dateIso = "2026-12-04",
                routeNo = "R-02",
                busNumber = "MP-42-P-2002",
                tripType = BusTripType.MORNING_PICKUP.name,
                entries = mapOf("stu3" to BusBoardingStatus.ARRIVED_DROPPED.name),
                entryTimestamps = mapOf("stu3" to "07:55 AM"),
                markedByName = "Sunita Sharma",
                markedByRole = StaffRole.BUS_INCHARGE.name
            )
        )

        val summary = BusAttendanceCrossCheckHelper.buildClassCrossCheck(
            dateIso = "2026-12-04",
            classStudents = students,
            transportRecords = records,
            currentClassStatuses = mapOf(
                "stu1" to AttendanceStatus.PRESENT,
                "stu2" to AttendanceStatus.ABSENT,
                "stu3" to AttendanceStatus.PRESENT,
                "stu4" to AttendanceStatus.PRESENT
            )
        )

        assertEquals(3, summary.totalBusAssignedInClass)
        assertEquals(2, summary.pickedUpByBusCount)
        assertEquals(1, summary.busAbsentCount)
        assertEquals(1, summary.departureMarkedCount)
        assertEquals(0, summary.mismatchCount)
        assertEquals(2, summary.routeBreakdowns.size)

        val stu1Badge = summary.studentBadges["stu1"]
        assertNotNull(stu1Badge)
        assertTrue(stu1Badge!!.presentAttributionSummary().contains("Present"))
        assertTrue(stu1Badge.presentAttributionSummary().contains("Rajesh Verma"))
        assertTrue(stu1Badge.presentAttributionSummary().contains("Conductor"))
        assertTrue(stu1Badge.presentAttributionSummary().contains("07:40 AM"))
        val depLabel = stu1Badge.departureAttributionSummary()
        assertNotNull(depLabel)
        assertTrue(depLabel!!.contains("Mahesh Patidar"))
        assertTrue(depLabel.contains("Driver"))
        assertTrue(depLabel.contains("02:35 PM"))

        val stu3Badge = summary.studentBadges["stu3"]
        assertNotNull(stu3Badge)
        assertTrue(stu3Badge!!.presentAttributionSummary().contains("Sunita Sharma"))
        assertTrue(stu3Badge.presentAttributionSummary().contains("Bus In-Charge"))
    }

    @Test
    fun attendanceNotificationFormatterIncludesExactDateTimeAndMarkerRoleForArrivalDepartureAndClass() {
        val sampleMillis = 1764834300000L // deterministic timestamp

        val arrival = AttendanceNotificationFormatter.buildBusAttendanceAlert(
            dateIso = "2026-12-04",
            tripType = BusTripType.MORNING_PICKUP,
            routeNo = "R-01",
            busNumber = "MP-42-P-1001",
            markedByName = "Rajesh",
            markedByRole = StaffRole.CONDUCTOR,
            totalStudents = 32,
            pickedUpOrDroppedCount = 30,
            absentCount = 2,
            nowMillis = sampleMillis,
            affectedClassesSummary = "8-A, 9-B"
        )
        assertEquals(AppNotificationType.BUS_ATTENDANCE_ARRIVAL, arrival.type)
        assertTrue(arrival.title.contains("2026-12-04"))
        assertTrue(arrival.message.contains("Arrival Date & Time"))
        assertTrue(arrival.message.contains("Rajesh"))
        assertTrue(arrival.message.contains("Conductor"))
        assertTrue(arrival.message.contains("8-A, 9-B"))

        val departure = AttendanceNotificationFormatter.buildBusAttendanceAlert(
            dateIso = "2026-12-04",
            tripType = BusTripType.AFTERNOON_DROP,
            routeNo = "R-01",
            busNumber = "MP-42-P-1001",
            markedByName = "Suresh",
            markedByRole = StaffRole.DRIVER,
            totalStudents = 32,
            pickedUpOrDroppedCount = 31,
            absentCount = 1,
            nowMillis = sampleMillis
        )
        assertEquals(AppNotificationType.BUS_ATTENDANCE_DEPARTURE, departure.type)
        assertTrue(departure.message.contains("Departure Date & Time"))
        assertTrue(departure.message.contains("Suresh"))
        assertTrue(departure.message.contains("Driver"))

        val classAlert = AttendanceNotificationFormatter.buildClassAttendanceAlert(
            dateIso = "2026-12-04",
            className = "8",
            section = "A",
            markedByName = "Deelip Jaiswal",
            markedByRole = StaffRole.TEACHER,
            totalStudents = 40,
            presentCount = 38,
            absentCount = 1,
            leaveCount = 1,
            isLocked = true,
            nowMillis = sampleMillis
        )
        assertEquals(AppNotificationType.ATTENDANCE_LOCKED, classAlert.type)
        assertTrue(classAlert.title.contains("8-A"))
        assertTrue(classAlert.message.contains("Attendance Date & Time"))
        assertTrue(classAlert.message.contains("Deelip Jaiswal"))
        assertTrue(classAlert.message.contains("Class Teacher"))
    }
}
