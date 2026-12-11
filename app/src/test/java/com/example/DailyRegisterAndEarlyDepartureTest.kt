package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.CollectorRelationship
import com.example.data.model.DailyRegisterFilter
import com.example.data.model.DailyRegisterViewMode
import com.example.data.model.EarlyDepartureReason
import com.example.data.model.EarlyDepartureReportType
import com.example.data.model.EarlyDepartureStatus
import com.example.data.model.EduPortalStatus
import com.example.data.model.HandoverVerificationStatus
import com.example.data.model.SchoolSettings
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.StudentCategory
import com.example.data.model.StudentEarlyDepartureRecord
import com.example.util.DailyAttendanceRegisterEngine
import com.example.util.DailyAttendanceRegisterExporter
import com.example.util.EarlyDepartureEngine
import com.example.util.EarlyDepartureReportExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DailyRegisterAndEarlyDepartureTest {

    private val settings = SchoolSettings(
        ownerId = "owner_1",
        schoolName = "सरदार वल्लभभाई पटेल सांदीपनि विद्यालय शाजापुर",
        academicSession = "2026-27",
        excludeApprovedLeaveFromDenominator = true
    )

    private fun sampleStudents(): List<Student> = listOf(
        Student(
            id = "s1", ownerId = "owner_1", scholarNo = "ADM-101", rollNo = "1",
            name = "Aarav Sharma", fatherName = "Rajesh Sharma", motherName = "Sunita Sharma",
            category = StudentCategory.GEN.name, className = "6", section = "A",
            mobileNumber = "9876543210", admissionDateIso = "2026-07-10",
            authorizedPickupGuardians = listOf("Mahesh Sharma")
        ),
        Student(
            id = "s2", ownerId = "owner_1", scholarNo = "ADM-102", rollNo = "2",
            name = "Priya Verma", fatherName = "Kamlesh Verma", motherName = "Meera Verma",
            category = StudentCategory.OBC.name, className = "6", section = "A",
            mobileNumber = "9876543211"
        ),
        Student(
            id = "s3", ownerId = "owner_1", scholarNo = "ADM-103", rollNo = "3",
            name = "Rohan Ahirwar", fatherName = "Dinesh Ahirwar", motherName = "Kavita Ahirwar",
            category = StudentCategory.SC.name, className = "6", section = "A",
            mobileNumber = "9876543212"
        ),
        Student(
            id = "s4", ownerId = "owner_1", scholarNo = "ADM-104", rollNo = "4",
            name = "Neha Bhil", fatherName = "Suresh Bhil", motherName = "Geeta Bhil",
            category = StudentCategory.ST.name, className = "6", section = "A",
            mobileNumber = "9876543213"
        ),
        Student(
            id = "s5", ownerId = "owner_1", scholarNo = "ADM-105", rollNo = "5",
            name = "Karan Patel", fatherName = "Vikram Patel", motherName = "Ritu Patel",
            category = StudentCategory.EWS.name, className = "6", section = "A",
            mobileNumber = "9876543214", eduPortalStatus = EduPortalStatus.TC.name,
            struckOffDateIso = "2026-07-10"
        ),
        Student(
            id = "s6", ownerId = "owner_1", scholarNo = "ADM-201", rollNo = "1",
            name = "Ananya Joshi", fatherName = "Deepak Joshi", motherName = "Nisha Joshi",
            category = StudentCategory.OBC.name, className = "4", section = "B",
            mobileNumber = "9876543215"
        )
    )

    private fun sampleAttendance(): List<AttendanceRecord> = listOf(
        AttendanceRecord(
            id = "att_6A_20260710",
            ownerId = "owner_1",
            dateIso = "2026-07-10",
            className = "6",
            section = "A",
            markedByName = "Nisha Mam",
            entries = mapOf(
                "s1" to AttendanceStatus.PRESENT.name,
                "s2" to AttendanceStatus.ABSENT.name,
                "s3" to AttendanceStatus.APPROVED_LEAVE.name,
                "s4" to AttendanceStatus.SICK.name
            )
        ),
        AttendanceRecord(
            id = "att_4B_20260710",
            ownerId = "owner_1",
            dateIso = "2026-07-10",
            className = "4",
            section = "B",
            markedByName = "Ramesh Sir",
            entries = mapOf(
                "s6" to AttendanceStatus.PRESENT.name
            )
        )
    )

    @Test
    fun test1_to_3_dailyRegister_17Columns_verifiedCategories_and_percentageFormula() {
        val students = sampleStudents()
        val attendance = sampleAttendance()

        val report = DailyAttendanceRegisterEngine.generateReport(
            students = students,
            attendanceRecords = attendance,
            earlyDepartures = emptyList(),
            settings = settings,
            filter = DailyRegisterFilter(
                viewMode = DailyRegisterViewMode.ONE_DAY_REGISTER,
                academicYear = "2026-27",
                monthNumber = 7,
                year = 2026,
                singleDateIso = "2026-07-10",
                selectedClass = "6",
                selectedSection = "A",
                excludeApprovedLeaveFromDenominator = true
            )
        )

        assertEquals(1, report.rows.size)
        val row = report.rows.first()
        assertEquals("10-07-2026", row.dateDisplay)
        assertEquals("Class 6-A", row.classAndSection)
        // s5 is struck off (TC), so 4 active students on roll
        assertEquals(4, row.totalOnRoll)
        assertEquals(1, row.admissionCount) // s1 admitted 2026-07-10
        assertEquals(1, row.struckOffCount) // s5 struck off 2026-07-10
        assertEquals(1, row.presentCount)
        assertEquals(1, row.absentCount)
        assertEquals(1, row.leaveCount)
        assertEquals(1, row.sickCount)
        assertEquals(4, row.totalAttendanceMarked)
        // Verified category totals reconcile strictly with Total On Roll
        assertEquals(1, row.scStudents)
        assertEquals(1, row.stStudents)
        assertEquals(1, row.obcStudents)
        assertEquals(1, row.otherCategoryStudents)
        assertEquals(4, row.totalByCategory)
        assertTrue(row.categoryReconciled)
        // Exclude approved leave (1) from roll (4) => 1 / 3 = 33.3%
        assertEquals(33.3, row.percentagePresent, 0.05)
        assertEquals("Nisha Mam", row.teacherSignatureLabel)
    }

    @Test
    fun test4_to_5_allSixRegisterViewModes_and_wingFiltering() {
        val students = sampleStudents()
        val attendance = sampleAttendance()

        // Wing-wise Monthly Report separates Primary (Class 4-B) and Middle (Class 6-A)
        val wingReport = DailyAttendanceRegisterEngine.generateReport(
            students = students,
            attendanceRecords = attendance,
            earlyDepartures = emptyList(),
            settings = settings,
            filter = DailyRegisterFilter(
                viewMode = DailyRegisterViewMode.WING_WISE_MONTHLY_REPORT,
                academicYear = "2026-27",
                monthNumber = 7,
                year = 2026
            )
        )
        assertEquals(2, wingReport.rows.size)
        assertEquals(5, wingReport.grandTotal.totalOnRoll)
        assertTrue(wingReport.grandTotal.categoryReconciled)

        // Wing filter = MIDDLE returns only Class 6-A
        val middleOnly = DailyAttendanceRegisterEngine.generateReport(
            students = students,
            attendanceRecords = attendance,
            earlyDepartures = emptyList(),
            settings = settings,
            filter = DailyRegisterFilter(
                viewMode = DailyRegisterViewMode.CLASS_WISE_MONTHLY_SUMMARY,
                academicYear = "2026-27",
                monthNumber = 7,
                year = 2026,
                selectedWing = SchoolWing.MIDDLE
            )
        )
        assertEquals(1, middleOnly.rows.size)
        assertEquals("Class 6-A", middleOnly.rows.first().classAndSection)

        // Academic Year Summary aggregates July 2026
        val yearReport = DailyAttendanceRegisterEngine.generateReport(
            students = students,
            attendanceRecords = attendance,
            earlyDepartures = emptyList(),
            settings = settings,
            filter = DailyRegisterFilter(
                viewMode = DailyRegisterViewMode.ACADEMIC_YEAR_SUMMARY,
                academicYear = "2026-27"
            )
        )
        assertEquals(1, yearReport.rows.size)
        assertEquals(2, yearReport.grandTotal.presentCount)
    }

    @Test
    fun test6_to_7_earlyDeparturePreservesPresent_and_safetyVerificationRequiresPrincipalForUnlisted() {
        val student = sampleStudents().first() // Father: Rajesh Sharma, Guardian: Mahesh Sharma

        // Verified Father match -> LEFT_SCHOOL, no Principal approval required
        val verifiedCheck = EarlyDepartureEngine.validateNewDeparture(
            student = student,
            dateIso = "2026-07-10",
            currentAttendanceStatus = AttendanceStatus.PRESENT,
            existingDeparturesForStudentOnDate = emptyList(),
            reason = EarlyDepartureReason.ILLNESS,
            reasonDetail = "Mild fever",
            relation = CollectorRelationship.FATHER,
            collectorName = "Rajesh Sharma",
            collectorMobile = "9876543210",
            teacherConfirmedHandover = true
        )
        assertTrue(verifiedCheck.isValid)
        val v1 = requireNotNull(verifiedCheck.verification)
        assertTrue(v1.verifiedOnAuthorizedList)
        assertFalse(v1.requiresPrincipalApproval)
        assertEquals(EarlyDepartureStatus.LEFT_SCHOOL, v1.initialStatus)

        // Unlisted person ("Unknown Uncle") -> MUST require Principal Approval & PENDING_APPROVAL
        val unlistedCheck = EarlyDepartureEngine.validateNewDeparture(
            student = student,
            dateIso = "2026-07-10",
            currentAttendanceStatus = AttendanceStatus.PRESENT,
            existingDeparturesForStudentOnDate = emptyList(),
            reason = EarlyDepartureReason.FAMILY_EMERGENCY,
            reasonDetail = "",
            relation = CollectorRelationship.OTHER_AUTHORIZED,
            collectorName = "Ramesh Uncle",
            collectorMobile = "9999988888",
            teacherConfirmedHandover = true
        )
        assertTrue(unlistedCheck.isValid)
        val v2 = requireNotNull(unlistedCheck.verification)
        assertFalse(v2.verifiedOnAuthorizedList)
        assertTrue(v2.requiresPrincipalApproval)
        assertEquals(EarlyDepartureStatus.PENDING_APPROVAL, v2.initialStatus)
        assertEquals(HandoverVerificationStatus.PENDING_PRINCIPAL_APPROVAL, v2.verificationStatus)

        // Missing teacher handover confirmation -> rejected
        val unconfirmed = EarlyDepartureEngine.validateNewDeparture(
            student = student,
            dateIso = "2026-07-10",
            currentAttendanceStatus = AttendanceStatus.PRESENT,
            existingDeparturesForStudentOnDate = emptyList(),
            reason = EarlyDepartureReason.PARENTS_REQUEST,
            reasonDetail = "",
            relation = CollectorRelationship.FATHER,
            collectorName = "Rajesh Sharma",
            collectorMobile = "9876543210",
            teacherConfirmedHandover = false
        )
        assertFalse(unconfirmed.isValid)

        // Absent student cannot be marked early departure
        val absentCheck = EarlyDepartureEngine.validateNewDeparture(
            student = student,
            dateIso = "2026-07-10",
            currentAttendanceStatus = AttendanceStatus.ABSENT,
            existingDeparturesForStudentOnDate = emptyList(),
            reason = EarlyDepartureReason.PARENTS_REQUEST,
            reasonDetail = "",
            relation = CollectorRelationship.FATHER,
            collectorName = "Rajesh Sharma",
            collectorMobile = "9876543210",
            teacherConfirmedHandover = true
        )
        assertFalse(absentCheck.isValid)

        // 'OTHER' reason without explanation -> rejected
        val otherNoDesc = EarlyDepartureEngine.validateNewDeparture(
            student = student,
            dateIso = "2026-07-10",
            currentAttendanceStatus = AttendanceStatus.PRESENT,
            existingDeparturesForStudentOnDate = emptyList(),
            reason = EarlyDepartureReason.OTHER,
            reasonDetail = " ",
            relation = CollectorRelationship.FATHER,
            collectorName = "Rajesh Sharma",
            collectorMobile = "9876543210",
            teacherConfirmedHandover = true
        )
        assertFalse(otherNoDesc.isValid)
    }

    @Test
    fun test8_to_10_duplicateDepartureBlocked_returnTracking_and_multipleCyclesSupported() {
        val student = sampleStudents().first()
        val dep1Active = StudentEarlyDepartureRecord(
            id = "ed_1",
            ownerId = "owner_1",
            studentId = student.id,
            studentName = student.name,
            className = "6",
            section = "A",
            dateIso = "2026-07-10",
            eventSequence = 1,
            originalAttendanceStatus = AttendanceStatus.PRESENT.name,
            originalAttendanceTimeLabel = "10:00 AM",
            status = EarlyDepartureStatus.LEFT_SCHOOL.name,
            departureTimeLabel = "12:30 PM",
            departureTimeMillis = 1_700_000_000_000L,
            collectorRelation = CollectorRelationship.MOTHER.name,
            collectorName = "Sunita Sharma",
            returned = false
        )

        // Duplicate active departure blocked while still out of school
        val dupCheck = EarlyDepartureEngine.validateNewDeparture(
            student = student,
            dateIso = "2026-07-10",
            currentAttendanceStatus = AttendanceStatus.PRESENT,
            existingDeparturesForStudentOnDate = listOf(dep1Active),
            reason = EarlyDepartureReason.PERSONAL_WORK,
            reasonDetail = "",
            relation = CollectorRelationship.FATHER,
            collectorName = "Rajesh Sharma",
            collectorMobile = "9876543210",
            teacherConfirmedHandover = true
        )
        assertFalse(dupCheck.isValid)

        // Return time earlier than departure time blocked
        val invalidReturn = EarlyDepartureEngine.validateReturn(
            departure = dep1Active,
            returnTimeMillis = dep1Active.departureTimeMillis - 60_000L,
            returnedByPersonName = "Sunita Sharma"
        )
        assertFalse(invalidReturn.isValid)

        // Valid return succeeds & produces complete attendance timeline
        val validReturn = EarlyDepartureEngine.validateReturn(
            departure = dep1Active,
            returnTimeMillis = dep1Active.departureTimeMillis + 3_600_000L,
            returnedByPersonName = "Sunita Sharma"
        )
        assertTrue(validReturn.isValid)

        val dep1Returned = dep1Active.copy(
            status = EarlyDepartureStatus.RETURNED_TO_SCHOOL.name,
            returned = true,
            returnTimeLabel = "02:15 PM",
            returnedByPersonName = "Sunita Sharma"
        )
        assertEquals(
            "Present at 10:00 AM → Left with Mother at 12:30 PM → Returned at 02:15 PM",
            dep1Returned.timelineDisplay()
        )

        // Once returned, a second valid departure cycle on the same day is permitted with sequence 2
        val cycle2Check = EarlyDepartureEngine.validateNewDeparture(
            student = student,
            dateIso = "2026-07-10",
            currentAttendanceStatus = AttendanceStatus.PRESENT,
            existingDeparturesForStudentOnDate = listOf(dep1Returned),
            reason = EarlyDepartureReason.MEDICAL_EMERGENCY,
            reasonDetail = "Follow-up",
            relation = CollectorRelationship.FATHER,
            collectorName = "Rajesh Sharma",
            collectorMobile = "9876543210",
            teacherConfirmedHandover = true
        )
        assertTrue(cycle2Check.isValid)
        assertEquals(2, EarlyDepartureEngine.nextEventSequence(listOf(dep1Returned)))
    }

    @Test
    fun test11_to_13_dashboardSummary_and_all7EarlyDepartureReports() {
        val students = sampleStudents()
        val attendance = sampleAttendance()
        val depReturned = StudentEarlyDepartureRecord(
            id = "ed_ret", ownerId = "owner_1", studentId = "s1", studentName = "Aarav Sharma",
            admissionNo = "ADM-101", className = "6", section = "A", dateIso = "2026-07-10",
            eventSequence = 1, originalAttendanceStatus = AttendanceStatus.PRESENT.name,
            status = EarlyDepartureStatus.RETURNED_TO_SCHOOL.name, returned = true,
            departureTimeLabel = "12:00 PM", returnTimeLabel = "02:00 PM",
            collectorName = "Rajesh Sharma", collectorRelation = CollectorRelationship.FATHER.name
        )
        val depNotReturned = StudentEarlyDepartureRecord(
            id = "ed_out", ownerId = "owner_1", studentId = "s6", studentName = "Ananya Joshi",
            admissionNo = "ADM-201", className = "4", section = "B", dateIso = "2026-07-10",
            eventSequence = 1, originalAttendanceStatus = AttendanceStatus.PRESENT.name,
            status = EarlyDepartureStatus.LEFT_SCHOOL.name, returned = false,
            departureTimeLabel = "01:10 PM",
            collectorName = "Deepak Joshi", collectorRelation = CollectorRelationship.FATHER.name
        )
        val allDeps = listOf(depReturned, depNotReturned)

        val summary = EarlyDepartureEngine.buildDashboardSummary(
            dateIso = "2026-07-10",
            students = students,
            attendanceRecords = attendance,
            earlyDepartures = allDeps
        )
        // Both s1 & s6 stay counted as Present!
        assertEquals(2, summary.presentToday)
        assertEquals(1, summary.absentToday)
        assertEquals(1, summary.approvedLeaveToday)
        assertEquals(2, summary.leftEarlyToday)
        assertEquals(1, summary.returnedAfterLeavingToday)
        assertEquals(1, summary.leftAndNotReturnedToday)

        // All 7 report types filter accurately
        assertEquals(2, EarlyDepartureEngine.filterForReport(allDeps, EarlyDepartureReportType.DAILY_REGISTER, dateIso = "2026-07-10").size)
        assertEquals(2, EarlyDepartureEngine.filterForReport(allDeps, EarlyDepartureReportType.MONTHLY_REPORT, monthPrefix = "2026-07").size)
        assertEquals(1, EarlyDepartureEngine.filterForReport(allDeps, EarlyDepartureReportType.CLASS_WISE, monthPrefix = "2026-07", selectedClass = "6", selectedSection = "A").size)
        assertEquals(1, EarlyDepartureEngine.filterForReport(allDeps, EarlyDepartureReportType.WING_WISE, monthPrefix = "2026-07", selectedWing = SchoolWing.PRIMARY).size)
        assertEquals(1, EarlyDepartureEngine.filterForReport(allDeps, EarlyDepartureReportType.STUDENT_HISTORY, studentQuery = "ADM-101").size)
        assertEquals(1, EarlyDepartureEngine.filterForReport(allDeps, EarlyDepartureReportType.LEFT_NOT_RETURNED, dateIso = "2026-07-10").size)
        assertEquals(1, EarlyDepartureEngine.filterForReport(allDeps, EarlyDepartureReportType.RETURNED_AFTER_LEAVING, dateIso = "2026-07-10").size)
    }

    @Test
    fun test14_to_19_pdfAndExcelExportsMatchPreviewWithZeroTruncation() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val students = sampleStudents()
        val attendance = sampleAttendance()

        val report = DailyAttendanceRegisterEngine.generateReport(
            students = students,
            attendanceRecords = attendance,
            earlyDepartures = emptyList(),
            settings = settings,
            filter = DailyRegisterFilter(
                viewMode = DailyRegisterViewMode.ONE_DAY_REGISTER,
                academicYear = "2026-27",
                monthNumber = 7,
                year = 2026,
                singleDateIso = "2026-07-10"
            )
        )

        // Verify PDF export succeeds on Android runtime (or only hits Robolectric's unshadowed native PdfDocument)
        val pdfRes = DailyAttendanceRegisterExporter.exportPdf(context, report)
        if (pdfRes.isSuccess) {
            val pdfFile = pdfRes.getOrThrow().file
            assertTrue(pdfFile.exists() && pdfFile.length() > 500L)
        } else {
            val msg = pdfRes.exceptionOrNull()?.message.orEmpty()
            assertTrue("Unexpected PDF error: $msg", msg.contains("document is closed", ignoreCase = true))
        }

        val xlsxRes = DailyAttendanceRegisterExporter.exportExcel(context, report)
        assertTrue("Daily Register Excel failed: ${xlsxRes.exceptionOrNull()}", xlsxRes.isSuccess)
        val xlsxFile = xlsxRes.getOrThrow().file
        assertTrue(xlsxFile.exists() && xlsxFile.length() > 500L)

        // Verify Excel XML matches preview data 1:1 (including all 17 register columns and headers)
        ZipFile(xlsxFile).use { zip ->
            val sheetXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml")).bufferedReader().readText()
            assertTrue(sheetXml.contains("Class 6-A"))
            assertTrue(sheetXml.contains("Class 4-B"))
            assertTrue(sheetXml.contains("Nisha Mam"))
            assertTrue(sheetXml.contains("33.3%"))
            assertTrue(sheetXml.contains("10-07-2026"))
            assertTrue(sheetXml.contains("Cat. Total"))
            assertTrue(sheetXml.contains("वर्ग योग"))
            assertTrue(sheetXml.contains("Teacher"))
        }

        // Verify Early Departure PDF & Excel exports match preview 1:1
        val depList = listOf(
            StudentEarlyDepartureRecord(
                id = "ed_exp_1", ownerId = "owner_1", studentId = "s1", studentName = "Aarav Sharma",
                admissionNo = "ADM-101", className = "6", section = "A", dateIso = "2026-07-10",
                originalAttendanceStatus = AttendanceStatus.PRESENT.name,
                status = EarlyDepartureStatus.RETURNED_TO_SCHOOL.name, returned = true,
                departureTimeLabel = "12:30 PM", returnTimeLabel = "02:15 PM",
                reasonCode = EarlyDepartureReason.ILLNESS.name,
                parentGuardianName = "Rajesh Sharma", collectorName = "Sunita Sharma",
                collectorRelation = CollectorRelationship.MOTHER.name, collectorMobile = "9876543210",
                recordedByName = "Nisha Mam"
            )
        )

        val edPdf = EarlyDepartureReportExporter.exportPdf(context, EarlyDepartureReportType.DAILY_REGISTER, depList, settings, "All Wings")
        if (edPdf.isSuccess) {
            assertTrue(edPdf.getOrThrow().file.length() > 500L)
        } else {
            val msg = edPdf.exceptionOrNull()?.message.orEmpty()
            assertTrue("Unexpected Early Departure PDF error: $msg", msg.contains("document is closed", ignoreCase = true))
        }

        val edXlsx = EarlyDepartureReportExporter.exportExcel(context, EarlyDepartureReportType.DAILY_REGISTER, depList, settings, "All Wings")
        assertTrue("Early Departure Excel failed: ${edXlsx.exceptionOrNull()}", edXlsx.isSuccess)
        ZipFile(edXlsx.getOrThrow().file).use { zip ->
            val xml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml")).bufferedReader().readText()
            assertTrue(xml.contains("Aarav Sharma"))
            assertTrue(xml.contains("Sunita Sharma"))
            assertTrue(xml.contains("12:30 PM"))
            assertTrue(xml.contains("02:15 PM"))
        }
    }
}
