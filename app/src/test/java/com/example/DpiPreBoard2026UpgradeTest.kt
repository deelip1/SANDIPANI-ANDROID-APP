package com.example

import com.example.data.model.Class10MathLevel
import com.example.data.model.ExamAdmitCardPolicy
import com.example.data.model.ExamTermType
import com.example.data.model.MpbseStreamGroup
import com.example.data.model.Student
import com.example.data.model.StudentStreamAssignment
import com.example.util.DpiPreBoard2026Preset
import com.example.util.ExamTimetableAndAdmitCardEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DpiPreBoard2026UpgradeTest {

    @Test
    fun officialDpiCircularMetadataAndRowCountsMatchExactly() {
        assertEquals("क्र./असे.सेल/प्रीबोर्ड/2026-27/", DpiPreBoard2026Preset.CIRCULAR_REF_NO)
        assertEquals("I/1482463/2026", DpiPreBoard2026Preset.FILE_REF_NO)
        assertEquals("10:30 AM", DpiPreBoard2026Preset.REPORTING_TIME)
        assertEquals("11:00 AM", DpiPreBoard2026Preset.EXAM_START_TIME)
        assertEquals("02:00 PM", DpiPreBoard2026Preset.EXAM_END_TIME)
        assertEquals(6, DpiPreBoard2026Preset.OFFICIAL_DPI_INSTRUCTIONS_HI.size)
        assertEquals(6, DpiPreBoard2026Preset.OFFICIAL_DPI_INSTRUCTIONS_EN.size)

        // Class 10: exact 7 rows (11.01.2027 - 21.01.2027)
        assertEquals(7, DpiPreBoard2026Preset.CLASS_10_OFFICIAL_ROWS.size)
        assertEquals("2027-01-11", DpiPreBoard2026Preset.CLASS_10_OFFICIAL_ROWS.first().dateIso)
        assertEquals("2027-01-21", DpiPreBoard2026Preset.CLASS_10_OFFICIAL_ROWS.last().dateIso)
        assertEquals(
            listOf("11.01.2027", "13.01.2027", "16.01.2027", "18.01.2027", "19.01.2027", "20.01.2027", "21.01.2027"),
            DpiPreBoard2026Preset.CLASS_10_OFFICIAL_ROWS.map { it.dateDisplayDots }
        )

        // Class 12 परिशिष्ट-2: exact 10 rows (09.01.2027 - 23.01.2027)
        assertEquals(10, DpiPreBoard2026Preset.CLASS_12_OFFICIAL_ROWS.size)
        assertEquals("2027-01-09", DpiPreBoard2026Preset.CLASS_12_OFFICIAL_ROWS.first().dateIso)
        assertEquals("2027-01-23", DpiPreBoard2026Preset.CLASS_12_OFFICIAL_ROWS.last().dateIso)
        assertEquals(
            listOf(
                "09.01.2027", "11.01.2027", "13.01.2027", "16.01.2027", "18.01.2027",
                "19.01.2027", "20.01.2027", "21.01.2027", "22.01.2027", "23.01.2027"
            ),
            DpiPreBoard2026Preset.CLASS_12_OFFICIAL_ROWS.map { it.dateDisplayDots }
        )
    }

    @Test
    fun principalLocalHolidayRescheduleEnforcesOfficialDpiWindowAndBlocksSunday() {
        val schedules = DpiPreBoard2026Preset.buildOfficialPreBoardSchedules(
            ownerId = "svbp_owner",
            sectionsFor10 = listOf("A"),
            sectionsFor12 = listOf("A")
        )
        val class10Sci = schedules.first { it.className == "10" && it.subjectCode == "200" }

        // Valid weekday inside Class 10 window (15.01.2027 is Friday)
        val okRes = DpiPreBoard2026Preset.rescheduleForLocalHoliday(class10Sci, "2027-01-15", "शाजापुर स्थानीय अवकाश")
        assertTrue(okRes.isSuccess)
        assertEquals("2027-01-15", okRes.getOrThrow().examDateIso)

        // Sunday (17.01.2027) must be rejected
        val sunRes = DpiPreBoard2026Preset.rescheduleForLocalHoliday(class10Sci, "2027-01-17", "स्थानीय अवकाश")
        assertTrue(sunRes.isFailure)

        // Outside Class 10 window (22.01.2027 > 21.01.2027) must be rejected
        val outRes = DpiPreBoard2026Preset.rescheduleForLocalHoliday(class10Sci, "2027-01-22", "स्थानीय अवकाश")
        assertTrue(outRes.isFailure)
    }

    @Test
    fun personalizedPreBoardAdmitCardForClass12PcmMatchesOnlyEnrolledSubjectsAndOptionalAi() {
        val schedules = DpiPreBoard2026Preset.buildOfficialPreBoardSchedules(
            ownerId = "svbp_owner",
            sectionsFor10 = listOf("A"),
            sectionsFor12 = listOf("A")
        )
        val pcmWithAiStudent = Student(id = "s12_1", name = "आरव शर्मा", className = "12", section = "A", rollNo = "1201")
        val pcmWithAiStream = StudentStreamAssignment(
            studentId = "s12_1",
            className = "12",
            section = "A",
            streamCode = MpbseStreamGroup.SCIENCE_PCM.code,
            mainSubjects = listOf("051", "052", "210", "220", "150"),
            additionalSubject = "810" // Artificial Intelligence (AI / NSQF)
        )
        val cardWithAi = ExamTimetableAndAdmitCardEngine.buildPersonalizedAdmitCardData(
            student = pcmWithAiStudent,
            record = null,
            streamAssignment = pcmWithAiStream,
            allSchedules = schedules,
            attendanceRecords = emptyList(),
            termType = ExamTermType.PRE_BOARD,
            policy = ExamAdmitCardPolicy()
        )
        // Exact 6 dates: 09.01 Eng, 11.01 Phy, 16.01 Chem, 19.01 Maths, 20.01 Hindi, 22.01 AI/NSQF
        assertEquals(
            listOf("2027-01-09", "2027-01-11", "2027-01-16", "2027-01-19", "2027-01-20", "2027-01-22"),
            cardWithAi.entries.map { it.examDateIso }
        )
        assertEquals(listOf("052", "210", "220", "150", "051", "810"), cardWithAi.entries.map { it.subjectCode })
        assertTrue(cardWithAi.entries.last().subjectName.contains("Artificial Intelligence", ignoreCase = true))

        // PCM student WITHOUT NSQF/AI gets ONLY the 5 core subjects (NO 22.01 slot, NO Biology/History/Sociology)
        val pcmPlainStudent = Student(id = "s12_2", name = "प्रिया वर्मा", className = "12", section = "A", rollNo = "1202")
        val pcmPlainStream = StudentStreamAssignment(
            studentId = "s12_2",
            className = "12",
            section = "A",
            streamCode = MpbseStreamGroup.SCIENCE_PCM.code,
            mainSubjects = listOf("051", "052", "210", "220", "150"),
            additionalSubject = ""
        )
        val cardPlain = ExamTimetableAndAdmitCardEngine.buildPersonalizedAdmitCardData(
            student = pcmPlainStudent,
            record = null,
            streamAssignment = pcmPlainStream,
            allSchedules = schedules,
            attendanceRecords = emptyList(),
            termType = ExamTermType.PRE_BOARD,
            policy = ExamAdmitCardPolicy()
        )
        assertEquals(5, cardPlain.entries.size)
        assertFalse(cardPlain.entries.any { it.examDateIso == "2027-01-22" })
        assertFalse(cardPlain.entries.any { it.subjectCode in setOf("231", "110", "320", "166") })
    }

    @Test
    fun personalizedPreBoardAdmitCardForClass10ReflectsBasicVsStandardMathsAndOptionalNsqf() {
        val schedules = DpiPreBoard2026Preset.buildOfficialPreBoardSchedules(
            ownerId = "svbp_owner",
            sectionsFor10 = listOf("A"),
            sectionsFor12 = listOf("A")
        )
        val stuBasic = Student(id = "s10_basic", name = "राहुल मालवीय", className = "10", section = "A", rollNo = "1001")
        val streamBasic = StudentStreamAssignment(
            studentId = "s10_basic",
            className = "10",
            section = "A",
            streamCode = MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code,
            mainSubjects = listOf("401", "411", "512", "100", "200", "300"),
            additionalSubject = "801", // IT/ITeS (NSQF)
            mathLevel = Class10MathLevel.BASIC.code
        )
        val entriesBasic = ExamTimetableAndAdmitCardEngine.resolvePersonalizedExamEntriesForStudent(
            student = stuBasic,
            streamAssignment = streamBasic,
            allSchedules = schedules,
            termType = ExamTermType.PRE_BOARD
        )
        // 6 core + 1 NSQF = 7 papers (NO Urdu 513)
        assertEquals(7, entriesBasic.size)
        val mathBasicEntry = entriesBasic.first { it.examDateIso == "2027-01-16" }
        assertTrue(mathBasicEntry.subjectName.contains("Basic"))
        assertFalse(mathBasicEntry.subjectName.contains("Standard"))
        assertTrue(entriesBasic.any { it.examDateIso == "2027-01-20" && it.subjectName.contains("IT/ITeS") })
        assertFalse(entriesBasic.any { it.subjectCode == "513" })

        val stuStd = Student(id = "s10_std", name = "नेहा पाटीदार", className = "10", section = "A", rollNo = "1002")
        val streamStd = StudentStreamAssignment(
            studentId = "s10_std",
            className = "10",
            section = "A",
            streamCode = MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code,
            mainSubjects = listOf("401", "411", "512", "100", "200", "300"),
            additionalSubject = "",
            mathLevel = Class10MathLevel.STANDARD.code
        )
        val entriesStd = ExamTimetableAndAdmitCardEngine.resolvePersonalizedExamEntriesForStudent(
            student = stuStd,
            streamAssignment = streamStd,
            allSchedules = schedules,
            termType = ExamTermType.PRE_BOARD
        )
        assertEquals(6, entriesStd.size)
        val mathStdEntry = entriesStd.first { it.examDateIso == "2027-01-16" }
        assertTrue(mathStdEntry.subjectName.contains("Standard"))
        assertFalse(entriesStd.any { it.examDateIso == "2027-01-20" })
    }

    @Test
    fun dateWiseRoomSeatingAndInvigilatorDemandSumsCrossClassCandidatesAccurately() {
        val schedules = DpiPreBoard2026Preset.buildOfficialPreBoardSchedules(
            ownerId = "svbp_owner",
            sectionsFor10 = listOf("A"),
            sectionsFor12 = listOf("A")
        )
        // 30 Class 10 students + 20 Class 12 PCM students + 15 Class 12 Commerce students + 10 Class 12 Arts (History/PolSci/Geo)
        val students = mutableListOf<Student>()
        val streams = mutableMapOf<String, StudentStreamAssignment>()

        repeat(30) { i ->
            val id = "c10_$i"
            students += Student(id = id, name = "Student10_$i", className = "10", section = "A")
        }
        repeat(20) { i ->
            val id = "c12_pcm_$i"
            students += Student(id = id, name = "PCM_$i", className = "12", section = "A")
            streams[id] = StudentStreamAssignment(studentId = id, className = "12", section = "A", streamCode = MpbseStreamGroup.SCIENCE_PCM.code)
        }
        repeat(15) { i ->
            val id = "c12_com_$i"
            students += Student(id = id, name = "COM_$i", className = "12", section = "A")
            streams[id] = StudentStreamAssignment(studentId = id, className = "12", section = "A", streamCode = MpbseStreamGroup.COMMERCE.code)
        }
        repeat(10) { i ->
            val id = "c12_arts_$i"
            students += Student(id = id, name = "ARTS_$i", className = "12", section = "A")
            streams[id] = StudentStreamAssignment(studentId = id, className = "12", section = "A", streamCode = MpbseStreamGroup.ARTS.code)
        }

        val demand = ExamTimetableAndAdmitCardEngine.computeDateWiseExamDemand(
            schedules = schedules,
            students = students,
            streamByStudentId = streams,
            termType = ExamTermType.PRE_BOARD,
            roomCapacity = 24
        )

        // On 11.01.2027: 30 Class 10 (English) + 20 Class 12 PCM (Physics) + 15 Class 12 Commerce (Economics) = 65 students
        // (10 Class 12 Arts students taking History/PolSci/Geo do NOT appear on 11.01!)
        val jan11 = demand.first { it.examDateIso == "2027-01-11" }
        assertEquals(65, jan11.totalAppearingStudents)
        assertEquals(3, jan11.roomsRequired) // ceil(65 / 24) = 3 rooms
        assertEquals(1, jan11.relieversRequired) // ceil(3 / 4) = 1 reliever
        assertEquals(4, jan11.invigilatorsRequired) // 3 rooms + 1 reliever = 4

        // On 09.01.2027: ONLY Class 12 (20 + 15 + 10 = 45 students) for English
        val jan09 = demand.first { it.examDateIso == "2027-01-09" }
        assertEquals(45, jan09.totalAppearingStudents)
        assertEquals(2, jan09.roomsRequired)

        val csv = ExamTimetableAndAdmitCardEngine.buildDateWiseDemandCsv(demand, ExamTermType.PRE_BOARD, "2026-27")
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("11/01/2027") || csv.contains("11-01-2027"))
    }
}
