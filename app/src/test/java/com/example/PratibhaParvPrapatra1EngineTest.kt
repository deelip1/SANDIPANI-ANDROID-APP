package com.example

import com.example.data.model.AppModuleKey
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.EffectivePermissions
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvQuestionItem
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvStudentEntry
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherSubjectMapping
import com.example.util.ClassSectionKey
import com.example.util.ExamTeacherAccessResolver
import com.example.util.Prapatra1PaperSize
import com.example.util.Prapatra1SubjectCellState
import com.example.util.PratibhaParvPrapatra1Engine
import com.example.util.PratibhaParvPrapatra1Exporter
import com.example.util.TeacherClassAccessScope
import com.example.util.TeacherIdentitySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PratibhaParvPrapatra1EngineTest {

    private fun singleQuestion60Sheet(
        className: String = "7",
        section: String = "B",
        subjectName: String,
        entries: Map<String, PratibhaParvStudentEntry>,
        maxMarks: Double = 60.0
    ): PratibhaParvSheet {
        val qs = listOf(PratibhaParvQuestionItem(questionNumber = 1, maxMarks = maxMarks))
        return PratibhaParvSheet(
            id = "sheet_${className}_${section}_${subjectName}",
            examId = "exam_${className}_${section}_${subjectName}",
            academicSession = "2026-27",
            examYear = 2026,
            className = className,
            section = section,
            subjectName = subjectName,
            totalMaxMarks = maxMarks,
            questionsSnapshot = qs,
            studentEntries = entries
        )
    }

    private fun student(id: String, name: String, father: String, scholar: String, roll: String) = Student(
        id = id,
        name = name,
        fatherName = father,
        scholarNo = scholar,
        rollNo = roll,
        className = "7",
        section = "B"
    )

    @Test
    fun roundedPercentageGradingScale_isContinuousAndFixes76To85Boundary() {
        // 51.3 / 60 = 85.5% -> rounds to 86% -> A+ (>85)
        assertEquals(86, PratibhaParvPrapatra1Engine.computeRoundedPercent(51.3, 60.0))
        assertEquals("A+", PratibhaParvPrapatra1Engine.assignGrade(51.3, 60.0))

        // 51.0 / 60 = 85.0% -> rounds to 85% -> A (76 - 85)
        assertEquals(85, PratibhaParvPrapatra1Engine.computeRoundedPercent(51.0, 60.0))
        assertEquals("A", PratibhaParvPrapatra1Engine.assignGrade(51.0, 60.0))

        // 85.2% -> rounds to 85 -> A (no decimal gap between 85 and 86)
        assertEquals("A", PratibhaParvPrapatra1Engine.assignGradeByRoundedPercent(85))
        assertEquals("A+", PratibhaParvPrapatra1Engine.assignGradeByRoundedPercent(86))

        assertEquals("A", PratibhaParvPrapatra1Engine.assignGradeByRoundedPercent(76))
        assertEquals("B+", PratibhaParvPrapatra1Engine.assignGradeByRoundedPercent(75))
        assertEquals("B+", PratibhaParvPrapatra1Engine.assignGradeByRoundedPercent(66))
        assertEquals("B", PratibhaParvPrapatra1Engine.assignGradeByRoundedPercent(65))
        assertEquals("B", PratibhaParvPrapatra1Engine.assignGradeByRoundedPercent(56))
        assertEquals("C+", PratibhaParvPrapatra1Engine.assignGradeByRoundedPercent(55))
        assertEquals("C+", PratibhaParvPrapatra1Engine.assignGradeByRoundedPercent(51))
        assertEquals("C", PratibhaParvPrapatra1Engine.assignGradeByRoundedPercent(50))
        assertEquals("C", PratibhaParvPrapatra1Engine.assignGradeByRoundedPercent(46))
        assertEquals("D", PratibhaParvPrapatra1Engine.assignGradeByRoundedPercent(45))
        assertEquals("D", PratibhaParvPrapatra1Engine.assignGradeByRoundedPercent(33))
        assertEquals("E", PratibhaParvPrapatra1Engine.assignGradeByRoundedPercent(32))
        assertEquals("E", PratibhaParvPrapatra1Engine.assignGradeByRoundedPercent(0))
    }

    @Test
    fun buildsSectionReport_excludesAbsentFromGradeCounts_andKeepsUnenteredBlank() {
        val s1 = student("s1", "AARAV SHARMA", "RAJESH SHARMA", "SC-101", "1")
        val s2 = student("s2", "NEHA VERMA", "MOHAN VERMA", "SC-102", "2")
        val s3 = student("s3", "ROHIT PATEL", "DINESH PATEL", "SC-103", "3")
        val roster = listOf(s1, s2, s3)

        val subjects = listOf(
            "हिंदी (Hindi)",
            "अंग्रेज़ी (English)",
            "संस्कृत (Sanskrit)",
            "गणित (Mathematics)",
            "विज्ञान (Science)",
            "सामाजिक विज्ञान (Social Science)"
        )

        // s1: 52/60 in all 6 subjects -> 312/360 (87%) -> A+
        // s2: Absent in all 6 subjects -> total = "Absent", grade = "—", NOT counted in gradeCounts
        // s3: Entered only in Hindi (48/60 -> A); remaining 5 subjects unentered -> blank (not 0)
        val sheets = subjects.mapIndexed { idx, subj ->
            val map = linkedMapOf(
                "s1" to PratibhaParvStudentEntry("s1", "1", s1.name, absent = false, questionMarks = mapOf("1" to "52")),
                "s2" to PratibhaParvStudentEntry("s2", "2", s2.name, absent = true, questionMarks = emptyMap())
            )
            if (idx == 0) {
                map["s3"] = PratibhaParvStudentEntry("s3", "3", s3.name, absent = false, questionMarks = mapOf("1" to "48"))
            }
            singleQuestion60Sheet(subjectName = subj, entries = map)
        }

        val defaultReport = PratibhaParvPrapatra1Engine.buildSectionReport(
            academicSession = "2026-27",
            className = "7",
            sectionName = "B",
            schoolNameHi = "सीएम राइज सांदीपनि विद्यालय शाजापुर",
            udiseCode = "23220413604",
            allStudents = roster,
            exams = emptyList(),
            sheets = sheets,
            provisionalMode = false
        )

        assertEquals(3, defaultReport.actualStudentCount)
        assertEquals(1, defaultReport.gradedCount)
        assertEquals(1, defaultReport.absentCount)
        assertEquals(1, defaultReport.incompleteCount)
        assertEquals(1, defaultReport.gradeCounts["A+"])
        assertEquals(0, defaultReport.gradeCounts["A"])
        assertEquals(0, defaultReport.gradeCounts["E"])

        val row1 = defaultReport.rows[0]
        assertEquals("312", row1.totalDisplay)
        assertEquals("A+", row1.overallGrade)
        assertFalse(row1.isOverallAbsent)

        val row2 = defaultReport.rows[1]
        assertTrue(row2.isOverallAbsent)
        assertEquals("Absent", row2.totalDisplay)
        assertEquals("—", row2.overallGrade)
        assertTrue(row2.subjectCells.all { it.state == Prapatra1SubjectCellState.ABSENT && it.marksDisplay == "Absent" })

        val row3 = defaultReport.rows[2]
        assertTrue(row3.isIncomplete)
        assertEquals("—", row3.totalDisplay)
        assertEquals("—", row3.overallGrade)
        // Unentered subject stays blank, never "0"
        assertEquals("", row3.subjectCells[1].marksDisplay)
        assertEquals("", row3.subjectCells[1].gradeDisplay)
        assertEquals(Prapatra1SubjectCellState.EMPTY, row3.subjectCells[1].state)

        // Verify Prapatra-2 helper subject counts: Hindi has s1=A+, s3=A, s2=Absent (excluded from grades)
        val hindiP2 = defaultReport.prapatra2SubjectCounts.first { it.subjectKey == "hindi" }
        assertEquals(1, hindiP2.gradeCounts["A+"])
        assertEquals(1, hindiP2.gradeCounts["A"])
        assertEquals(1, hindiP2.absentCount)
        assertEquals(0, hindiP2.incompleteCount)

        // Toggle Provisional mode: s3 now gets provisional total 48 out of entered 60 (80% -> A)
        val provisionalReport = PratibhaParvPrapatra1Engine.buildSectionReport(
            academicSession = "2026-27",
            className = "7",
            sectionName = "B",
            schoolNameHi = "सीएम राइज सांदीपनि विद्यालय शाजापुर",
            udiseCode = "23220413604",
            allStudents = roster,
            exams = emptyList(),
            sheets = sheets,
            provisionalMode = true
        )
        assertEquals(2, provisionalReport.gradedCount)
        assertEquals(1, provisionalReport.absentCount)
        assertEquals(0, provisionalReport.incompleteCount)
        val provRow3 = provisionalReport.rows[2]
        assertTrue(provRow3.isProvisionalTotal)
        assertEquals("48", provRow3.totalDisplay)
        assertEquals("A", provRow3.overallGrade)
    }

    @Test
    fun padTo30AndBlankRegisterMode_andDynamicThirdLanguageAndCustomMaxMarks() {
        val s1 = student("s1", "AMAN", "RAMESH", "101", "1")
        val urduExam = PratibhaParvExam(
            id = "ex_urdu",
            className = "7",
            section = "B",
            subjectName = "उर्दू (Urdu)",
            totalMaxMarks = 100.0,
            questions = listOf(PratibhaParvQuestionItem(questionNumber = 1, maxMarks = 100.0))
        )

        val paddedBlank = PratibhaParvPrapatra1Engine.buildSectionReport(
            academicSession = "2026-27",
            className = "7",
            sectionName = "B",
            schoolNameHi = "सांदीपनि विद्यालय शाजापुर",
            udiseCode = "23220413604",
            allStudents = listOf(s1),
            exams = listOf(urduExam),
            sheets = emptyList(),
            padTo30 = true,
            blankRegisterFormat = true
        )

        assertEquals(30, paddedBlank.rows.size)
        assertEquals(1, paddedBlank.actualStudentCount)
        assertEquals("उर्दू", paddedBlank.thirdLanguageLabel)
        // Custom 100 max marks for Urdu + default 60 for the other 5 subjects = 400
        assertEquals(400.0, paddedBlank.configuredGrandMaxMarks, 0.01)
        assertEquals("", paddedBlank.rows.first().totalDisplay)
        assertTrue(paddedBlank.rows.last().isPaddingRow)
        assertEquals(30, paddedBlank.rows.last().serialNumber)
    }

    @Test
    fun rbacAccessControl_differentiatesSubjectTeacherClassTeacherAndPrincipal() {
        val settings = SchoolSettings(ownerId = "owner_1", teacherCanViewDocuments = false)
        val students = listOf(
            student("s1", "AARAV", "RAJ", "1", "1"),
            Student(id = "s2", name = "PRIYA", fatherName = "SURESH", scholarNo = "2", rollNo = "2", className = "8", section = "A")
        )

        // 1. Subject Teacher teaching ONLY 7-B Maths
        val subjectTeacherResolved = ExamTeacherAccessResolver.resolve(
            module = AppModuleKey.PRATIBHA_PARV,
            effectiveRole = StaffRole.TEACHER,
            permissions = EffectivePermissions.from(settings, StaffRole.TEACHER, null, "uid_math", "math@school.in"),
            settings = settings,
            identity = TeacherIdentitySnapshot(authUid = "uid_math", email = "math@school.in"),
            teacherSubjectMappings = listOf(
                TeacherSubjectMapping(id = "m1", teacherAuthUid = "uid_math", className = "7", section = "B", subjectName = "Mathematics")
            ),
            classTeacherAssignments = emptyList(),
            teacherClassAccessScope = TeacherClassAccessScope(
                isRestrictedToAssignedClasses = true,
                primaryAssignedClasses = emptyList(),
                delegatedClasses = emptyList(),
                activeDelegationsForTeacher = emptyList()
            )
        )

        val subjSections = PratibhaParvPrapatra1Engine.resolveAccessibleSectionsByClass(
            students = students,
            settings = settings,
            exams = emptyList(),
            sheets = emptyList(),
            resolvedAccess = subjectTeacherResolved
        )
        assertEquals(listOf("B"), subjSections["7"])
        assertFalse(subjSections.containsKey("8"))

        val subjReport = PratibhaParvPrapatra1Engine.buildSectionReport(
            academicSession = "2026-27",
            className = "7",
            sectionName = "B",
            schoolNameHi = "सांदीपनि विद्यालय",
            udiseCode = "23220413604",
            allStudents = students,
            exams = emptyList(),
            sheets = emptyList(),
            settings = settings,
            resolvedAccess = subjectTeacherResolved
        )
        val mathCell = subjReport.rows.first().subjectCells.first { it.subjectKey == "mathematics" }
        val hindiCell = subjReport.rows.first().subjectCells.first { it.subjectKey == "hindi" }
        assertTrue(mathCell.canClickToEnterMarks)
        assertEquals(Prapatra1SubjectCellState.EMPTY, mathCell.state)
        // Because teacherCanViewDocuments=false and teacher is NOT class teacher of 7-B, Hindi is masked
        assertEquals(Prapatra1SubjectCellState.MASKED, hindiCell.state)
        assertFalse(hindiCell.canClickToEnterMarks)

        // 2. Class Teacher of 7-B sees ALL 6 subjects unmasked for their homeroom section
        val classTeacherResolved = ExamTeacherAccessResolver.resolve(
            module = AppModuleKey.PRATIBHA_PARV,
            effectiveRole = StaffRole.CLASS_TEACHER,
            permissions = EffectivePermissions.from(settings, StaffRole.CLASS_TEACHER, null, "uid_ct", "ct@school.in"),
            settings = settings,
            identity = TeacherIdentitySnapshot(authUid = "uid_ct", email = "ct@school.in", fallbackAssignedClass = "7", fallbackAssignedSection = "B"),
            teacherSubjectMappings = listOf(
                TeacherSubjectMapping(id = "m2", teacherAuthUid = "uid_ct", className = "7", section = "B", subjectName = "Hindi")
            ),
            classTeacherAssignments = listOf(
                ClassTeacherAssignment(id = "ct7b", className = "7", section = "B", teacherAuthUid = "uid_ct", active = true)
            ),
            teacherClassAccessScope = TeacherClassAccessScope(
                isRestrictedToAssignedClasses = true,
                primaryAssignedClasses = listOf(ClassSectionKey("7", "B")),
                delegatedClasses = emptyList(),
                activeDelegationsForTeacher = emptyList()
            )
        )
        val ctReport = PratibhaParvPrapatra1Engine.buildSectionReport(
            academicSession = "2026-27",
            className = "7",
            sectionName = "B",
            schoolNameHi = "सांदीपनि विद्यालय",
            udiseCode = "23220413604",
            allStudents = students,
            exams = emptyList(),
            sheets = emptyList(),
            settings = settings,
            resolvedAccess = classTeacherResolved
        )
        assertTrue(ctReport.isClassTeacherForSection)
        assertTrue(ctReport.rows.first().subjectCells.none { it.state == Prapatra1SubjectCellState.MASKED })
        assertTrue(ctReport.rows.first().subjectCells.first { it.subjectKey == "hindi" }.canClickToEnterMarks)
        assertFalse(ctReport.rows.first().subjectCells.first { it.subjectKey == "english" }.canClickToEnterMarks)
    }

    @Test
    fun printableHtml_containsOfficialHeadersA3LandscapeCssRedAbsentAndFooterNotes() {
        val s1 = student("s1", "AARAV", "RAJ", "101", "1")
        val s2 = student("s2", "RIYA", "KAMAL", "102", "2")
        val hindiSheet = singleQuestion60Sheet(
            subjectName = "हिन्दी",
            entries = mapOf(
                "s1" to PratibhaParvStudentEntry("s1", "1", "AARAV", absent = false, questionMarks = mapOf("1" to "54")),
                "s2" to PratibhaParvStudentEntry("s2", "2", "RIYA", absent = true)
            )
        )
        val report = PratibhaParvPrapatra1Engine.buildSectionReport(
            academicSession = "2026-27",
            className = "7",
            sectionName = "B",
            schoolNameHi = "सीएम राइज सांदीपनि विद्यालय शाजापुर",
            udiseCode = "23220413604",
            allStudents = listOf(s1, s2),
            exams = emptyList(),
            sheets = listOf(hindiSheet)
        )
        val html = PratibhaParvPrapatra1Exporter.buildPrintableHtml(
            reports = listOf(report),
            paperSize = Prapatra1PaperSize.A3_LANDSCAPE
        )
        assertTrue(html.contains("@page { size: A3 landscape; margin: 8mm; }"))
        assertTrue(html.contains("प्रतिभा पर्व सत्र 2026-27"))
        assertTrue(html.contains("शैक्षिक मूल्यांकन प्रपत्र-1"))
        assertTrue(html.contains("कक्षा- 7 B"))
        assertTrue(html.contains("डाइस कोड- 23220413604"))
        assertTrue(html.contains("class=\"absent-text\">Absent"))
        assertTrue(html.contains("#dc2626"))
        assertTrue(html.contains("ग्रेडवार बच्चों की संख्या"))
        assertTrue(html.contains("76 - 85"))
        assertTrue(html.contains("सत्यापनकर्ता अधिकारी के हस्ताक्षर"))
        assertTrue(html.contains("प्रधानाध्यापक के हस्ताक्षर"))
        assertTrue(html.contains("कक्षा शिक्षक के हस्ताक्षर"))
        assertTrue(html.contains("(अ.अं.-60)"))
        assertTrue(html.contains("(अ.अं.-360)"))
        assertTrue(html.contains("समेकित"))
        assertTrue(html.contains("Internal School Record"))
        assertTrue(html.contains("Ref: DOC-"))
    }
}
