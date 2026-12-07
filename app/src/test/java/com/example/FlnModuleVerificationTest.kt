package com.example

import com.example.data.model.FlnAssessmentPeriod
import com.example.data.model.FlnAssessmentRecord
import com.example.data.model.FlnCompetencyColumn
import com.example.data.model.FlnFrameworkConfig
import com.example.data.model.FlnOriginalFormsCatalog
import com.example.data.model.FlnSubject
import com.example.data.model.FlnSupportRecord
import com.example.data.model.FlnSupportRecordType
import com.example.data.model.Student
import com.example.ui.viewmodel.FlnAccessHelper
import com.example.util.ClassSectionKey
import com.example.util.FlnAiGenerator
import com.example.util.FlnAnalyticsEngine
import com.example.util.FlnMaterialRequest
import com.example.util.FlnOriginalHeaderMetadata
import com.example.util.FlnPdfAndExcelExporter
import com.example.util.FlnProgressStatus
import com.example.util.FlnRemedialPlanRequest
import com.example.util.TeacherClassAccessScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FlnModuleVerificationTest {

    private fun sampleStudent(index: Int, className: String = "1", section: String = "A"): Student =
        Student(
            id = "stu_${className}_${section}_$index",
            ownerId = "principal_uid",
            name = "विद्यार्थी $index",
            className = className,
            section = section,
            rollNo = index.toString(),
            scholarNo = "SCH-$className-$index"
        )

    private fun sampleAssessment(
        student: Student,
        subject: FlnSubject,
        period: FlnAssessmentPeriod,
        assessed: Boolean,
        highestLevel: Int,
        dateIso: String = "2026-07-15"
    ): FlnAssessmentRecord = FlnAssessmentRecord(
        id = "fln_${student.id}_${subject.name}_${period.name}",
        ownerId = "principal_uid",
        academicSession = "2026-27",
        assessmentPeriod = period.name,
        assessmentDateDdMmYyyy = "15-07-2026",
        assessmentDateIso = dateIso,
        monthLabel = "जुलाई",
        className = student.className,
        section = student.section,
        subject = subject.name,
        formCode = "${subject.codePrefix}${student.className}",
        studentId = student.id,
        studentName = student.name,
        scholarNo = student.scholarNo,
        rollNo = student.rollNo,
        assessed = assessed,
        highestLevel = highestLevel,
        teacherUid = "teacher_uid",
        teacherName = "अनिता शर्मा"
    )

    @Test
    fun allSixOriginalOfficialFormsMatchUploadedTrackerPdfExactly() {
        val h1 = FlnOriginalFormsCatalog.resolveTemplate("1", FlnSubject.HINDI)
        val m1 = FlnOriginalFormsCatalog.resolveTemplate("1", FlnSubject.MATH)
        val h2 = FlnOriginalFormsCatalog.resolveTemplate("2", FlnSubject.HINDI)
        val m2 = FlnOriginalFormsCatalog.resolveTemplate("2", FlnSubject.MATH)
        val h3 = FlnOriginalFormsCatalog.resolveTemplate("3", FlnSubject.HINDI)
        val m3 = FlnOriginalFormsCatalog.resolveTemplate("3", FlnSubject.MATH)

        assertTrue(listOf(h1, m1, h2, m2, h3, m3).all { it.officialOriginal })

        // Exact column counts matching all 6 pages of 150 print - tracker.pdf
        assertEquals("H1", h1.formCode)
        assertEquals(8, h1.columns.size) // Levels 0..7
        assertEquals(0, h1.columns.first().level)
        assertEquals(7, h1.columns.last().level)
        assertTrue(h1.exactTopTitleHi.contains("प्रपत्र H1 - कक्षा 1 हिंदी"))
        assertTrue(h1.columns[5].titleHi.contains("सरल शब्द वाक्य स्तर"))

        assertEquals("M1", m1.formCode)
        assertEquals(5, m1.columns.size) // Levels 0..4
        assertEquals(4, m1.maxLevel)
        assertTrue(m1.exactTopTitleHi.contains("प्रपत्र M1 - कक्षा 1 गणित"))

        assertEquals("H2", h2.formCode)
        assertEquals(7, h2.columns.size) // Levels 0..6
        assertTrue(h2.columns[1].titleHi.contains("वर्ण स्तर"))

        assertEquals("M2", m2.formCode)
        assertEquals(7, m2.columns.size) // Levels 0..6
        assertTrue(m2.columns[5].titleHi.contains("दो अंकीय संख्या का हासिल सहित जोड़"))
        assertTrue(m2.columns[6].titleHi.contains("दो अंकीय संख्या का हासिल सहित घटाव"))

        assertEquals("H3", h3.formCode)
        assertEquals(7, h3.columns.size) // Levels 0..6
        assertTrue(h3.exactTopTitleHi.contains("प्रपत्र H3 - कक्षा 3 हिंदी"))

        assertEquals("M3", m3.formCode)
        assertEquals(7, m3.columns.size) // Levels 0..6
        assertTrue(m3.columns[5].titleHi.contains("तीन अंकीय संख्या का हासिल सहित जोड़"))
        assertTrue(m3.columns[6].titleHi.contains("तीन अंकीय संख्या का हासिल सहित घटाव"))

        // Exact instruction & footer constants from uploaded tracker PDF
        assertEquals("विद्यार्थी की केवल उच्चतम दक्षता पर ही टिक (√) करें", FlnOriginalFormsCatalog.EXACT_TICK_INSTRUCTION_HI)
        assertEquals("एफ.एल.एन शिक्षक हस्ताक्षर", FlnOriginalFormsCatalog.EXACT_FOOTER_TEACHER_SIGN_HI)
        assertEquals("संस्था प्रधान टीप :", FlnOriginalFormsCatalog.EXACT_FOOTER_HEAD_NOTE_HI)
        assertEquals("जनशिक्षक टीप :", FlnOriginalFormsCatalog.EXACT_FOOTER_JANSHIKSHAK_NOTE_HI)
        assertEquals("संस्था प्रधान हस्ताक्षर", FlnOriginalFormsCatalog.EXACT_FOOTER_HEAD_SIGN_HI)
        assertEquals("जनशिक्षक हस्ताक्षर", FlnOriginalFormsCatalog.EXACT_FOOTER_JANSHIKSHAK_SIGN_HI)
    }

    @Test
    fun class4And5FrameworksAreConfigurableAndClearlyLabelledWhileClass1To3StayImmutable() {
        val customCols = listOf(
            FlnCompetencyColumn(0, "प्रारंभिक स्तर", "(कस्टम)"),
            FlnCompetencyColumn(1, "बुनियादी समझ", "(कस्टम 1)"),
            FlnCompetencyColumn(2, "उन्नत दक्षता", "(कस्टम 2)")
        )
        val overrides = listOf(
            // Attempted override on Class 1 MUST be ignored so official H1 stays intact
            FlnFrameworkConfig(
                id = "fw_bad_c1",
                ownerId = "principal_uid",
                className = "1",
                subject = FlnSubject.HINDI.name,
                formCode = "H1_MOD",
                titleHi = "Modified H1",
                officialOriginal = false,
                competencies = customCols.map { it.toMap() }
            ),
            // Valid Super Admin override on Class 4 Hindi
            FlnFrameworkConfig(
                id = "fw_c4_h",
                ownerId = "principal_uid",
                className = "4",
                subject = FlnSubject.HINDI.name,
                formCode = "H4_CONFIG",
                titleHi = "कक्षा 4 हिंदी – सांदीपनि कस्टम ढाँचा",
                officialOriginal = false,
                competencies = customCols.map { it.toMap() }
            )
        )

        val h1 = FlnOriginalFormsCatalog.resolveTemplate("1", FlnSubject.HINDI, overrides)
        assertTrue(h1.officialOriginal)
        assertEquals(8, h1.columns.size)

        val h4 = FlnOriginalFormsCatalog.resolveTemplate("4", FlnSubject.HINDI, overrides)
        assertFalse(h4.officialOriginal)
        assertEquals(3, h4.columns.size)
        assertEquals("कक्षा 4 हिंदी – सांदीपनि कस्टम ढाँचा", h4.exactTopTitleHi)
        assertEquals(FlnOriginalFormsCatalog.CLASS_4_5_DISCLAIMER_HI, h4.disclaimerBannerHi)

        val m5 = FlnOriginalFormsCatalog.resolveTemplate("5", FlnSubject.MATH, overrides)
        assertFalse(m5.officialOriginal)
        assertTrue(m5.columns.size >= 10)
        assertEquals(FlnOriginalFormsCatalog.CLASS_4_5_DISCLAIMER_HI, m5.disclaimerBannerHi)
    }

    @Test
    fun notAssessedIsStrictlySeparatedFromLevelZeroAndPaginationUses15RowsPerPage() {
        val students = (1..34).map { sampleStudent(it, "1", "A") }
        val h1 = FlnOriginalFormsCatalog.resolveTemplate("1", FlnSubject.HINDI)

        // Student 1..5 -> Level 0 (Explicitly assessed at Level 0)
        // Student 6..15 -> Level 3
        // Student 16..28 -> Level 7 (Grade-level achieved)
        // Student 29..34 -> Not Assessed (explicit -1 or missing)
        val assessments = buildList {
            for (i in 1..5) add(sampleAssessment(students[i - 1], FlnSubject.HINDI, FlnAssessmentPeriod.BASELINE, true, 0))
            for (i in 6..15) add(sampleAssessment(students[i - 1], FlnSubject.HINDI, FlnAssessmentPeriod.BASELINE, true, 3))
            for (i in 16..28) add(sampleAssessment(students[i - 1], FlnSubject.HINDI, FlnAssessmentPeriod.BASELINE, true, 7))
            add(sampleAssessment(students[28], FlnSubject.HINDI, FlnAssessmentPeriod.BASELINE, false, -1))
        }

        val rows = FlnAnalyticsEngine.buildRegisterRows(
            students = students,
            assessments = assessments,
            template = h1,
            assessmentPeriod = FlnAssessmentPeriod.BASELINE.name
        )
        assertEquals(34, rows.size)

        // Strictly verify Level 0 vs Not Assessed
        val totals = FlnAnalyticsEngine.calculateColumnTotals(rows, h1)
        assertEquals(5, totals[0])
        assertEquals(10, totals[3])
        assertEquals(13, totals[7])
        assertEquals(28, rows.count { it.assessed })
        assertEquals(6, rows.count { !it.assessed && it.highestLevel == -1 })

        val dash = FlnAnalyticsEngine.computeDashboardSummary(
            students = students,
            assessments = assessments,
            selectedClass = "1",
            selectedSubject = FlnSubject.HINDI,
            selectedPeriod = FlnAssessmentPeriod.BASELINE.name
        )
        assertEquals(34, dash.totalEnrolled)
        assertEquals(28, dash.assessedCount)
        assertEquals(6, dash.notAssessedCount)
        assertEquals(5, dash.level0Count)

        // Exact 15 rows per printed page -> 3 pages (15, 15, 4)
        assertEquals(15, FlnOriginalFormsCatalog.ORIGINAL_ROWS_PER_PAGE)
        val pages = FlnAnalyticsEngine.paginateRegisterForOriginalPrint(rows, h1)
        assertEquals(3, pages.size)
        assertEquals(15, pages[0].rows.size)
        assertEquals(15, pages[1].rows.size)
        assertEquals(4, pages[2].rows.size)
        assertEquals(1, pages[0].rows.first().serialNo)
        assertEquals(15, pages[0].rows.last().serialNo)
        assertEquals(16, pages[1].rows.first().serialNo)
        assertEquals(30, pages[1].rows.last().serialNo)
        assertEquals(31, pages[2].rows.first().serialNo)
        assertEquals(34, pages[2].rows.last().serialNo)
        assertEquals(34, pages[0].totalEnrolledCount)
        assertEquals(5, pages[0].pageColumnTotals[0])
        assertEquals(10, pages[0].pageColumnTotals[3])
        assertEquals(13, pages[1].pageColumnTotals[7])
        assertEquals(5, pages[2].grandColumnTotals[0])
        assertEquals(13, pages[2].grandColumnTotals[7])
    }

    @Test
    fun gapAnalysisLearningGroupsManualOverrideReassessmentAndFiveQuestionsWork() {
        val s1 = sampleStudent(1, "2", "A")
        val s2 = sampleStudent(2, "2", "A")
        val s3 = sampleStudent(3, "2", "A")
        val s4 = sampleStudent(4, "2", "A")
        val students = listOf(s1, s2, s3, s4)

        val baselineRecords = listOf(
            sampleAssessment(s1, FlnSubject.MATH, FlnAssessmentPeriod.BASELINE, true, 0, "2026-07-10"),
            sampleAssessment(s2, FlnSubject.MATH, FlnAssessmentPeriod.BASELINE, true, 2, "2026-07-10"),
            sampleAssessment(s3, FlnSubject.MATH, FlnAssessmentPeriod.BASELINE, true, 6, "2026-07-10")
            // s4 Not Assessed
        )
        val monthlyRecords = listOf(
            sampleAssessment(s1, FlnSubject.MATH, FlnAssessmentPeriod.MONTHLY, true, 2, "2026-08-20"), // improved +2
            sampleAssessment(s2, FlnSubject.MATH, FlnAssessmentPeriod.MONTHLY, true, 2, "2026-08-20"), // unchanged
            sampleAssessment(s3, FlnSubject.MATH, FlnAssessmentPeriod.MONTHLY, true, 6, "2026-08-20")  // mastered
        )
        val allAssessments = baselineRecords + monthlyRecords

        // Learning Gaps from BASELINE period: s1 (level 0) and s2 (level 2) have gaps; s3 (level 6 max) & s4 (not assessed) excluded
        val gaps = FlnAnalyticsEngine.analyzeLearningGaps(
            students = students,
            assessments = allAssessments,
            subject = FlnSubject.MATH,
            periodFilter = FlnAssessmentPeriod.BASELINE.name
        )
        assertEquals(2, gaps.size)
        assertEquals(s1.id, gaps.first().student.id)
        assertEquals(1, gaps.first().targetLevel)

        // Manual group override moves s1 into "MA_ADD" group
        val overrideRecord = FlnSupportRecord(
            id = "grp_s1",
            ownerId = "principal_uid",
            recordType = FlnSupportRecordType.LEARNING_GROUP.name,
            className = "2",
            section = "A",
            subject = FlnSubject.MATH.name,
            studentId = s1.id,
            studentName = s1.name,
            groupOrLevelTag = "MA_ADD",
            title = "जोड़ अभ्यास समूह"
        )
        val groups = FlnAnalyticsEngine.buildLearningGroups(
            students = students,
            assessments = allAssessments,
            subject = FlnSubject.MATH,
            manualOverrides = listOf(overrideRecord)
        )
        val addGroup = groups.first { it.groupKey == "MA_ADD" }
        val s1Entry = addGroup.members.firstOrNull { it.student.id == s1.id }
        assertNotNull(s1Entry)
        assertTrue(s1Entry!!.manuallyAdjusted)

        // Periodic reassessment comparison (Baseline -> Monthly)
        val comparisonRows = FlnAnalyticsEngine.compareProgress(
            students = students,
            assessments = allAssessments,
            subject = FlnSubject.MATH
        )
        assertEquals(1, comparisonRows.count { it.progressStatus == FlnProgressStatus.IMPROVED })
        assertEquals(2, comparisonRows.count { it.progressStatus == FlnProgressStatus.NO_PROGRESS })
        assertEquals(1, comparisonRows.count { it.progressStatus == FlnProgressStatus.NOT_ASSESSED })

        val s1Comp = comparisonRows.first { it.student.id == s1.id }
        assertEquals(0, s1Comp.previousLevel)
        assertEquals(2, s1Comp.currentLevel)
        assertEquals(2, s1Comp.levelDelta)

        // Student-wise 5 Key Questions
        val fiveQ = FlnAnalyticsEngine.buildFiveQuestionsForStudent(
            student = s1,
            assessments = allAssessments,
            subject = FlnSubject.MATH
        )
        assertTrue(fiveQ.q1CurrentLevelHi.contains("स्तर 2"))
        assertEquals(3, fiveQ.q2AchievedCompetenciesHi.size) // Levels 0, 1, 2
        assertTrue(fiveQ.q5ReassessmentProgressHi.contains("+2"))
    }

    @Test
    fun teacherRbacRestrictsClasses1To5AndSubjectsWhilePrincipalHasFullAccess() {
        val teacherScope = TeacherClassAccessScope(
            isRestrictedToAssignedClasses = true,
            primaryAssignedClasses = listOf(ClassSectionKey("2", "A"), ClassSectionKey("6", "A")),
            delegatedClasses = emptyList(),
            activeDelegationsForTeacher = emptyList()
        )

        val teacherClasses = FlnAccessHelper.allowedClasses(false, teacherScope, null)
        // Class 6 is outside FLN (1..5), so teacher only gets Class 2
        assertEquals(listOf("2"), teacherClasses)

        val principalClasses = FlnAccessHelper.allowedClasses(true, teacherScope, null)
        assertEquals(listOf("1", "2", "3", "4", "5"), principalClasses)

        assertTrue(
            FlnAccessHelper.canAssessStudent(
                isPrincipalOrAdmin = false,
                className = "2",
                section = "A",
                subject = FlnSubject.HINDI,
                teacherAccessScope = teacherScope,
                assignedSubjectNames = listOf("Hindi"),
                ownPermissionGrant = null
            )
        )
        assertFalse(
            FlnAccessHelper.canAssessStudent(
                isPrincipalOrAdmin = false,
                className = "3",
                section = "A",
                subject = FlnSubject.HINDI,
                teacherAccessScope = teacherScope,
                assignedSubjectNames = listOf("Hindi"),
                ownPermissionGrant = null
            )
        )
    }

    @Test
    fun aiJsonParsersAndValidOoxmlExcelExportWorkEndToEnd() {
        val h1 = FlnOriginalFormsCatalog.resolveTemplate("1", FlnSubject.HINDI)
        val matReq = FlnMaterialRequest(
            className = "1",
            subject = FlnSubject.HINDI,
            competency = h1.columns[2],
            materialCategoryHi = "सरल शब्द कार्ड",
            questionCount = 5
        )
        val rawMaterialJson = """
            {
              "titleHi": "कक्षा 1 हिंदी सरल शब्द पठन कार्ड",
              "teacherInstructionsHi": "शिक्षक प्रत्येक विद्यार्थी से अलग-अलग शब्द पढ़वाकर केवल उच्चतम दक्षता पर टिक करें।",
              "scoringCriteriaHi": "कोई 5 सरल शब्द सही पढ़ने पर स्तर 2 मान्य होगा।",
              "items": ["कमल", "घर", "नल", "फल", "जग"],
              "readingPassageHi": "",
              "comprehensionQuestionsHi": []
            }
        """.trimIndent()
        val parsedMat = FlnAiGenerator.parseMaterialJson(rawMaterialJson, matReq, "gemini-4-hydrogen")
        assertEquals(5, parsedMat.items.size)
        val roundTripMat = FlnAiGenerator.materialFromJson(FlnAiGenerator.materialToJson(parsedMat))
        assertNotNull(roundTripMat)
        assertEquals(parsedMat.titleHi, roundTripMat?.titleHi)

        val remReq = FlnRemedialPlanRequest(
            planScope = "INDIVIDUAL",
            studentOrGroupName = "आरव वर्मा",
            className = "1",
            section = "A",
            subject = FlnSubject.HINDI,
            currentLevel = 1,
            currentLevelTitleHi = "वर्ण स्तर",
            targetLevel = 2,
            targetLevelTitleHi = "सरल शब्द स्तर",
            identifiedGapHi = "अमात्रिक शब्द जोड़कर पढ़ने में अभ्यास आवश्यक",
            reassessmentDateDdMmYyyy = "30-07-2026"
        )
        val rawRemedialJson = """
            {
              "learningDifficultyHi": "अक्षरों को जोड़कर सरल शब्द पढ़ने में समय लगता है।",
              "dailyTeachingActivityHi": "प्रतिदिन 20 मिनट फ्लैश कार्ड व चॉक से दो-अक्षरी शब्द जोड़ने का खेल कराएँ।",
              "tlmMaterialsHi": "अक्षर कार्ड, स्लेट, चॉक, पाठ्यपुस्तक",
              "practiceQuestionsHi": ["क + म = ?", "घ + र = ?", "न + ल = ?"],
              "weeklyScheduleHi": ["दिवस 1: वर्ण दोहराव", "दिवस 2: 2-अक्षरी शब्द", "दिवस 3: पठन खेल"],
              "suggestedDurationHi": "2 सप्ताह",
              "teacherRemarkHi": "निरंतर प्रोत्साहन से विद्यार्थी शीघ्र प्रगति करेगा।"
            }
        """.trimIndent()
        val parsedRem = FlnAiGenerator.parseRemedialPlanJson(rawRemedialJson, remReq, "gemini-4-hydrogen")
        assertEquals("आरव वर्मा", parsedRem.studentName)
        assertEquals(3, parsedRem.practiceQuestionsHi.size)
        val roundTripRem = FlnAiGenerator.remedialPlanFromJson(FlnAiGenerator.remedialPlanToJson(parsedRem))
        assertNotNull(roundTripRem)
        assertEquals(parsedRem.suggestedDurationHi, roundTripRem?.suggestedDurationHi)

        // Verify valid OOXML Excel (.xlsx) ZIP bytes with exact Hindi form headers & tick marks
        val students = listOf(sampleStudent(1, "1", "A"), sampleStudent(2, "1", "A"))
        val assessments = listOf(sampleAssessment(students[0], FlnSubject.HINDI, FlnAssessmentPeriod.BASELINE, true, 2))
        val rows = FlnAnalyticsEngine.buildRegisterRows(
            students = students,
            assessments = assessments,
            template = h1,
            assessmentPeriod = FlnAssessmentPeriod.BASELINE.name
        )
        val xlsxBytes = FlnPdfAndExcelExporter.buildRegisterXlsxBytes(
            template = h1,
            rows = rows,
            meta = FlnOriginalHeaderMetadata(
                schoolName = "सांदीपनि शासकीय विद्यालय",
                janShikshaKendra = "बड़नगर",
                janShikshakName = "राजेश दुबे",
                weekLabel = "सप्ताह 4",
                dayLabel = "दिवस 3",
                monthLabel = "जुलाई",
                dateDdMmYyyy = "15-07-2026"
            ),
            periodLabel = "बेसलाइन (Baseline)"
        )
        assertTrue(xlsxBytes.size > 500)

        var sheetXml = ""
        val entries = mutableSetOf<String>()
        ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries.add(entry.name)
                if (entry.name == "xl/worksheets/sheet1.xml") {
                    sheetXml = zis.readBytes().toString(Charsets.UTF_8)
                }
                entry = zis.nextEntry
            }
        }
        assertTrue(entries.contains("[Content_Types].xml"))
        assertTrue(entries.contains("xl/workbook.xml"))
        assertTrue(entries.contains("xl/worksheets/sheet1.xml"))
        assertTrue(sheetXml.contains("प्रपत्र H1 - कक्षा 1 हिंदी"))
        assertTrue(sheetXml.contains("विद्यार्थी 1"))
        assertTrue(sheetXml.contains("✓"))
        assertTrue(sheetXml.contains("आकलन लंबित"))

        val fileName = FlnPdfAndExcelExporter.buildRegisterFileName(h1, "A", "BASELINE", "pdf")
        assertEquals("FLN_H1_Class1_A_BASELINE.pdf", fileName)
    }
}
