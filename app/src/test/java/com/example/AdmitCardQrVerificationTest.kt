package com.example

import com.example.data.model.AdmitCardEligibilityStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.ExamAdmitCardPolicy
import com.example.data.model.ExamTermType
import com.example.data.model.MpbseStreamGroup
import com.example.data.model.Student
import com.example.data.model.StudentExamAdmitCardRecord
import com.example.data.model.StudentStreamAssignment
import com.example.util.AdmitCardQrVerificationEngine
import com.example.util.AdmitCardQrVerificationEngine.AdmitCardVerificationStatus
import com.example.util.DpiPreBoard2026Preset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdmitCardQrVerificationTest {

    private val schedules = DpiPreBoard2026Preset.buildOfficialPreBoardSchedules(
        ownerId = "owner_1",
        academicSession = "2026-27",
        sectionsFor10 = listOf("A"),
        sectionsFor12 = listOf("A"),
        actorName = "Admin"
    )

    private val student10Basic = Student(
        id = "stu_10_basic",
        name = "Aarav Sharma",
        fatherName = "Ramesh Sharma",
        className = "10",
        section = "A",
        rollNo = "101",
        samagraId = "123456789"
    )

    private val student12Arts = Student(
        id = "stu_12_arts",
        name = "Priya Verma",
        fatherName = "Suresh Verma",
        className = "12",
        section = "A",
        rollNo = "201",
        samagraId = "987654321"
    )

    private val studentStreams = listOf(
        StudentStreamAssignment(
            studentId = "stu_10_basic",
            className = "10",
            section = "A",
            streamCode = MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code,
            mainSubjects = listOf("401", "411", "100", "200", "300", "512"),
            mathLevel = "BASIC"
        ),
        StudentStreamAssignment(
            studentId = "stu_12_arts",
            className = "12",
            section = "A",
            streamCode = MpbseStreamGroup.ARTS.code,
            mainSubjects = listOf("051", "052", "110", "130", "120", "166")
        )
    )

    private val admitRecords = listOf(
        StudentExamAdmitCardRecord(
            id = "admit_10_basic",
            studentId = "stu_10_basic",
            termType = ExamTermType.PRE_BOARD.name,
            examRollNo = "2610A001",
            roomNo = "Room 01",
            seatNo = 5,
            eligibilityStatus = AdmitCardEligibilityStatus.ELIGIBLE.name
        ),
        StudentExamAdmitCardRecord(
            id = "admit_12_arts",
            studentId = "stu_12_arts",
            termType = ExamTermType.PRE_BOARD.name,
            examRollNo = "2612A001",
            roomNo = "Room 02",
            seatNo = 12,
            eligibilityStatus = AdmitCardEligibilityStatus.ON_HOLD.name,
            holdReason = "उपस्थिति 64% (<75%) होने के कारण प्राचार्य द्वारा होल्ड"
        )
    )

    private val attendance = emptyList<AttendanceRecord>()

    private val policy = ExamAdmitCardPolicy(minAttendancePercent = 75.0)

    @Test
    fun parseOfficialAdmitCardQr_extractsAllFieldsCleanly() {
        val qr = "SVBP-ADMIT|ID=stu_10_basic|ROLL=2610A001|CLS=10-A|EXAM=PRE_BOARD|SESS=2026-27|RM=Room 01/S5"
        val parsed = AdmitCardQrVerificationEngine.parseAdmitCardQrPayload(qr)
        assertNotNull(parsed)
        assertTrue(parsed!!.isOfficialAdmitQr)
        assertEquals("stu_10_basic", parsed.studentId)
        assertEquals("2610A001", parsed.examRollNo)
        assertEquals("10-A", parsed.classSection)
        assertEquals("PRE_BOARD", parsed.termTypeRaw)
        assertEquals("Room 01", parsed.roomNo)
        assertEquals(5, parsed.seatNo)
    }

    @Test
    fun verifyScannedAdmitCard_approvesValidStudentInCorrectRoomOnExamDate() {
        val qr = "SVBP-ADMIT|ID=stu_10_basic|ROLL=2610A001|CLS=10-A|EXAM=PRE_BOARD|SESS=2026-27|RM=Room 01/S5"
        val result = AdmitCardQrVerificationEngine.verifyScannedAdmitCard(
            rawPayload = qr,
            selectedTerm = ExamTermType.PRE_BOARD,
            expectedRoomNo = "Room 01",
            examDateIso = "2027-01-16", // Class 10 Maths (Basic / Standard)
            students = listOf(student10Basic, student12Arts),
            admitCards = admitRecords,
            studentStreams = studentStreams,
            schedules = schedules,
            attendanceRecords = attendance,
            admitPolicy = policy
        )

        assertEquals(AdmitCardVerificationStatus.VERIFIED_ENTRY_ALLOWED, result.status)
        assertTrue(result.status.isEntryAllowed)
        assertFalse(result.alreadyCheckedIn)
        assertNotNull(result.matchingDatePaper)
        assertTrue(result.matchingDatePaper!!.subjectName.contains("Basic", ignoreCase = true))
    }

    @Test
    fun verifyScannedAdmitCard_flagsWrongRoomEntryImmediately() {
        val qr = "SVBP-ADMIT|ID=stu_10_basic|ROLL=2610A001|CLS=10-A|EXAM=PRE_BOARD|SESS=2026-27|RM=Room 01/S5"
        val result = AdmitCardQrVerificationEngine.verifyScannedAdmitCard(
            rawPayload = qr,
            selectedTerm = ExamTermType.PRE_BOARD,
            expectedRoomNo = "Room 03",
            examDateIso = "2027-01-11",
            students = listOf(student10Basic, student12Arts),
            admitCards = admitRecords,
            studentStreams = studentStreams,
            schedules = schedules,
            attendanceRecords = attendance,
            admitPolicy = policy
        )

        assertEquals(AdmitCardVerificationStatus.WRONG_ROOM_WARNING, result.status)
        assertFalse(result.status.isEntryAllowed)
        assertTrue(result.headlineHi.contains("Room 01"))
    }

    @Test
    fun verifyScannedAdmitCard_blocksOnHoldStudentEvenIfPrintedQrIsScanned() {
        val qr = "SVBP-ADMIT|ID=stu_12_arts|ROLL=2612A001|CLS=12-A|EXAM=PRE_BOARD|SESS=2026-27|RM=Room 02/S12"
        val result = AdmitCardQrVerificationEngine.verifyScannedAdmitCard(
            rawPayload = qr,
            selectedTerm = ExamTermType.PRE_BOARD,
            expectedRoomNo = "Room 02",
            examDateIso = "2027-01-09",
            students = listOf(student10Basic, student12Arts),
            admitCards = admitRecords,
            studentStreams = studentStreams,
            schedules = schedules,
            attendanceRecords = attendance,
            admitPolicy = policy
        )

        assertEquals(AdmitCardVerificationStatus.DENIED_ON_HOLD, result.status)
        assertFalse(result.status.isEntryAllowed)
        assertTrue(result.detailMessage.contains("64%"))
    }

    @Test
    fun verifyScannedAdmitCard_detectsNoPaperOnSelectedDateAndDuplicateCheckIn() {
        // Class 10 student does NOT have an exam on 2027-01-23 (Class 12 Sociology day)
        val qr = "SVBP-ADMIT|ID=stu_10_basic|ROLL=2610A001|CLS=10-A|EXAM=PRE_BOARD|SESS=2026-27|RM=Room 01/S5"
        val noPaperResult = AdmitCardQrVerificationEngine.verifyScannedAdmitCard(
            rawPayload = qr,
            selectedTerm = ExamTermType.PRE_BOARD,
            expectedRoomNo = "Room 01",
            examDateIso = "2027-01-23",
            students = listOf(student10Basic),
            admitCards = admitRecords,
            studentStreams = studentStreams,
            schedules = schedules,
            attendanceRecords = attendance,
            admitPolicy = policy
        )
        assertEquals(AdmitCardVerificationStatus.NO_PAPER_ON_SELECTED_DATE, noPaperResult.status)

        // Manual Roll No. lookup + Duplicate Check-In flag
        val duplicateResult = AdmitCardQrVerificationEngine.verifyScannedAdmitCard(
            rawPayload = "2610A001",
            selectedTerm = ExamTermType.PRE_BOARD,
            expectedRoomNo = "Room 01",
            examDateIso = "2027-01-11",
            students = listOf(student10Basic),
            admitCards = admitRecords,
            studentStreams = studentStreams,
            schedules = schedules,
            attendanceRecords = attendance,
            admitPolicy = policy,
            alreadyCheckedInStudentIds = setOf("stu_10_basic")
        )
        assertEquals(AdmitCardVerificationStatus.VERIFIED_ENTRY_ALLOWED, duplicateResult.status)
        assertTrue(duplicateResult.alreadyCheckedIn)

        // Unknown / tampered QR
        val invalidResult = AdmitCardQrVerificationEngine.verifyScannedAdmitCard(
            rawPayload = "UNKNOWN-QR-999999",
            selectedTerm = ExamTermType.PRE_BOARD,
            students = listOf(student10Basic),
            admitCards = admitRecords,
            studentStreams = studentStreams,
            schedules = schedules,
            attendanceRecords = attendance,
            admitPolicy = policy
        )
        assertEquals(AdmitCardVerificationStatus.INVALID_OR_UNRECOGNIZED, invalidResult.status)
    }
}
