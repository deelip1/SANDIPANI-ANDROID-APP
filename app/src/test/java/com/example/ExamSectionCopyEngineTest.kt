package com.example

import com.example.data.model.CompetencyAuditEntry
import com.example.data.model.CompetencyWrittenTest
import com.example.data.model.DakshataExam
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.MarkEntryStatus
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvExamStatus
import com.example.data.model.PratibhaParvQuestionItem
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvStudentEntry
import com.example.data.model.StudentMarkCell
import com.example.data.model.TermExamSchedule
import com.example.data.model.WrittenTestQuestionDef
import com.example.data.model.WrittenTestStudentScore
import com.example.util.ExamSectionCopyEngine
import com.example.util.SectionCopyDirection
import com.example.util.SectionCopyMode
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamSectionCopyEngineTest {

    @Test
    fun pratibhaParvCopy_preservesStudentMarks_supportsFillEmptyAndReplace_andUsesDeterministicIds() {
        val sourceQuestions = listOf(
            PratibhaParvQuestionItem(questionNumber = 1, maxMarks = 10.0, loCode = "H701", questionText = "अर्थ लिखिए"),
            PratibhaParvQuestionItem(questionNumber = 2, maxMarks = 10.0, loCode = "H702", questionText = "संक्षेप में उत्तर दें")
        )
        val sourceExam = PratibhaParvExam(
            id = "pp_exam_2026_c7_A_hindi",
            ownerId = "owner_1",
            academicSession = "2026-27",
            examYear = 2026,
            className = "7",
            section = "A",
            subjectName = "Hindi",
            totalMaxMarks = 20.0,
            questions = sourceQuestions,
            status = PratibhaParvExamStatus.CONFIGURED.name
        )
        val existingTargetExamB = PratibhaParvExam(
            id = "pp_exam_2026_c7_B_hindi",
            ownerId = "owner_1",
            academicSession = "2026-27",
            examYear = 2026,
            className = "7",
            section = "B",
            subjectName = "Hindi",
            totalMaxMarks = 20.0,
            questions = listOf(
                PratibhaParvQuestionItem(questionNumber = 1, maxMarks = 5.0, loCode = "EXISTING_LO", questionText = "Existing Q1"),
                PratibhaParvQuestionItem(questionNumber = 2, maxMarks = 10.0, loCode = "", questionText = "")
            )
        )
        val existingSheetB = PratibhaParvSheet(
            id = "sheet_7b",
            ownerId = "owner_1",
            examId = existingTargetExamB.id,
            examYear = 2026,
            className = "7",
            section = "B",
            subjectName = "Hindi",
            status = "DRAFT",
            studentEntries = mapOf(
                "stu_b1" to PratibhaParvStudentEntry(studentId = "stu_b1", questionMarks = mapOf("1" to "4"))
            )
        )

        // Candidates list excludes source section A and respects allowed target sections
        val candidates = ExamSectionCopyEngine.buildPratibhaCopyCandidates(
            sourceExam = sourceExam,
            availableSections = listOf("A", "B", "C"),
            allExams = listOf(sourceExam, existingTargetExamB),
            allSheets = listOf(existingSheetB),
            direction = SectionCopyDirection.PUSH_COPY_TO_OTHERS,
            allowedTargetSections = setOf("B", "C")
        )
        assertEquals(listOf("B", "C"), candidates.map { it.section })
        assertTrue(candidates.first { it.section == "B" }.hasExistingStudentMarks)
        assertEquals(1, candidates.first { it.section == "B" }.existingMarksCount)
        assertFalse(candidates.first { it.section == "C" }.hasExistingSetup)

        // FILL_EMPTY_ONLY keeps non-empty Existing Q1 while filling blank Q2
        val filledB = ExamSectionCopyEngine.buildCopiedPratibhaExam(
            sourceExam = sourceExam,
            targetSection = "B",
            existingTargetExam = existingTargetExamB,
            mode = SectionCopyMode.FILL_EMPTY_ONLY,
            actorUid = "uid_t1",
            actorName = "Teacher"
        )
        assertEquals("EXISTING_LO", filledB.questions[0].loCode)
        assertEquals("H702", filledB.questions[1].loCode)

        // REPLACE_EXISTING updates setup, while buildSyncedPratibhaSheetSetup preserves studentEntries!
        val replacedB = ExamSectionCopyEngine.buildCopiedPratibhaExam(
            sourceExam = sourceExam,
            targetSection = "B",
            existingTargetExam = existingTargetExamB,
            mode = SectionCopyMode.REPLACE_EXISTING,
            actorUid = "uid_t1",
            actorName = "Teacher"
        )
        assertEquals("H701", replacedB.questions[0].loCode)
        val syncedSheetB = ExamSectionCopyEngine.buildSyncedPratibhaSheetSetup(
            copiedExam = replacedB,
            existingTargetSheet = existingSheetB,
            actorUid = "uid_t1"
        )
        assertNotNull(syncedSheetB)
        assertEquals(1, syncedSheetB!!.studentEntries.size)
        assertEquals("4", syncedSheetB.studentEntries["stu_b1"]?.questionMarks?.get("1"))

        // Deterministic IDs prevent duplicate docs on repeated copy into empty section C
        val idC1 = ExamSectionCopyEngine.buildCopiedPratibhaExamId(2026, "7", "C", "Hindi")
        val idC2 = ExamSectionCopyEngine.buildCopiedPratibhaExamId(2026, "7", "c", "Hindi")
        assertEquals(idC1, idC2)
    }

    @Test
    fun pratibhaParvFillEmpty_mergesMissingLosIntoExistingQuestions_andDetectsZeroChanges() {
        val sourceQuestions = (1..26).map { qNo ->
            PratibhaParvQuestionItem(
                questionNumber = qNo,
                maxMarks = if (qNo <= 10) 1.0 else if (qNo <= 16) 2.0 else if (qNo <= 22) 3.0 else 5.0,
                loId = "lo_h_$qNo",
                loCode = "H7%02d".format(qNo),
                loDescriptionHi = "हिंदी अधिगम प्रतिफल $qNo",
                loDescriptionEn = "Hindi LO $qNo",
                questionText = "स्रोत प्रश्न $qNo"
            )
        }
        val sourceExam7A = PratibhaParvExam(
            id = "pp_exam_2026_c7_A_hindi",
            ownerId = "owner_1",
            academicSession = "2026-27",
            examYear = 2026,
            className = "7",
            section = "A",
            subjectName = "हिंदी (Hindi)",
            totalMaxMarks = 60.0,
            questions = sourceQuestions
        )
        // Target 7-D already has 26 questions with existing questionText and 0/26 mapped LOs!
        val existingQuestions7D = (1..26).map { qNo ->
            PratibhaParvQuestionItem(
                questionNumber = qNo,
                maxMarks = if (qNo <= 10) 1.0 else if (qNo <= 16) 2.0 else if (qNo <= 22) 3.0 else 5.0,
                loCode = "",
                loDescriptionHi = "",
                questionText = "7-D पहले से दर्ज प्रश्न $qNo"
            )
        }
        val targetExam7D = PratibhaParvExam(
            id = "pp_exam_2026_c7_D_hindi_hindi",
            ownerId = "owner_1",
            academicSession = "2026-2027",
            examYear = 2026,
            className = "7",
            section = "D",
            subjectName = "Hindi",
            totalMaxMarks = 60.0,
            questions = existingQuestions7D
        )
        val sheet7D = PratibhaParvSheet(
            id = "sheet_7d_hindi",
            ownerId = "owner_1",
            examId = targetExam7D.id,
            academicSession = "2026-27",
            examYear = 2026,
            className = "7",
            section = "D",
            subjectName = "Hindi",
            status = "DRAFT",
            studentEntries = mapOf(
                "stu_d1" to PratibhaParvStudentEntry(studentId = "stu_d1", questionMarks = mapOf("1" to "1", "2" to "1"))
            )
        )

        // Session normalization matches "2026-27" with "2026-2027"
        assertTrue(ExamSectionCopyEngine.academicSessionsMatch("2026-27", "2026-2027"))
        val matchedDonor = ExamSectionCopyEngine.findMatchingPratibhaExam(
            exams = listOf(sourceExam7A, targetExam7D),
            examYear = 2026,
            academicSession = "2026-2027",
            className = "7",
            section = "A",
            subjectName = "Hindi"
        )
        assertNotNull(matchedDonor)
        assertEquals(sourceExam7A.id, matchedDonor!!.id)

        // FILL_EMPTY_ONLY merges all 26 LOs into 7-D while preserving 7-D's custom questionText!
        val detailedResult = ExamSectionCopyEngine.buildCopiedPratibhaExamDetailed(
            sourceExam = sourceExam7A,
            targetSection = "D",
            existingTargetExam = targetExam7D,
            mode = SectionCopyMode.FILL_EMPTY_ONLY,
            actorUid = "uid_t1",
            actorName = "Teacher"
        )
        assertEquals(26, detailedResult.updatedQuestionsCount)
        assertEquals(26, detailedResult.updatedLoCount)
        assertEquals(0, detailedResult.skippedCount)
        assertEquals(26, detailedResult.mappedLoCountAfter)
        assertEquals("H701", detailedResult.exam.questions[0].loCode)
        assertEquals("हिंदी अधिगम प्रतिफल 1", detailedResult.exam.questions[0].loDescriptionHi)
        assertEquals("7-D पहले से दर्ज प्रश्न 1", detailedResult.exam.questions[0].questionText)

        // Synced sheet keeps 100% of existing student marks while updating questionsSnapshot LOs
        val syncedSheet7D = ExamSectionCopyEngine.buildSyncedPratibhaSheetSetup(
            copiedExam = detailedResult.exam,
            existingTargetSheet = sheet7D,
            actorUid = "uid_t1"
        )
        assertNotNull(syncedSheet7D)
        assertEquals(26, syncedSheet7D!!.questionsSnapshot.count { it.hasMappedLo })
        assertEquals("1", syncedSheet7D.studentEntries["stu_d1"]?.questionMarks?.get("1"))

        // Re-running FILL_EMPTY_ONLY on already-26/26 target reports 0 updates and 26 skipped
        val secondRun = ExamSectionCopyEngine.buildCopiedPratibhaExamDetailed(
            sourceExam = sourceExam7A,
            targetSection = "D",
            existingTargetExam = detailedResult.exam,
            mode = SectionCopyMode.FILL_EMPTY_ONLY,
            actorUid = "uid_t1",
            actorName = "Teacher"
        )
        assertEquals(0, secondRun.updatedQuestionsCount)
        assertEquals(0, secondRun.updatedLoCount)
        assertEquals(26, secondRun.skippedCount)
    }

    @Test
    fun copiedExamSetup_preservesTargetImmutableAuditMetadata() {
        val sourceCreatedAt = Timestamp(1_700_000_000L, 0)
        val targetCreatedAt = Timestamp(1_710_000_000L, 0)

        val srcPp = PratibhaParvExam(
            id = "pp_7d_sci",
            ownerId = "owner_school",
            examYear = 2026,
            className = "7",
            section = "D",
            subjectName = "Science",
            questions = listOf(PratibhaParvQuestionItem(questionNumber = 1, maxMarks = 2.0, loCode = "S701")),
            createdByUid = "uid_source",
            createdAt = sourceCreatedAt
        )
        val tgtPp = PratibhaParvExam(
            id = "pp_7e_sci",
            ownerId = "owner_school",
            examYear = 2026,
            className = "7",
            section = "E",
            subjectName = "Science",
            questions = listOf(PratibhaParvQuestionItem(questionNumber = 1, maxMarks = 2.0, loCode = "")),
            createdByUid = "uid_target",
            createdAt = targetCreatedAt
        )
        val copiedPp = ExamSectionCopyEngine.buildCopiedPratibhaExam(
            sourceExam = srcPp,
            targetSection = "E",
            existingTargetExam = tgtPp,
            mode = SectionCopyMode.REPLACE_EXISTING,
            actorUid = "uid_admin",
            actorName = "Principal"
        )
        assertEquals("owner_school", copiedPp.ownerId)
        assertEquals("uid_target", copiedPp.createdByUid)
        assertEquals(targetCreatedAt, copiedPp.createdAt)
        assertEquals("uid_admin", copiedPp.updatedByUid)

        val srcTerm = TermExamSchedule(
            id = "t_src",
            ownerId = "owner_school",
            termType = "QUARTERLY",
            className = "9",
            section = "A",
            subjectName = "Math",
            createdByUid = "uid_source",
            createdAt = sourceCreatedAt
        )
        val tgtTerm = TermExamSchedule(
            id = "t_tgt",
            ownerId = "owner_school",
            termType = "QUARTERLY",
            className = "9",
            section = "B",
            subjectName = "Math",
            createdByUid = "uid_target",
            createdAt = targetCreatedAt
        )
        val copiedTerm = ExamSectionCopyEngine.buildCopiedTermSchedule(
            source = srcTerm,
            targetSection = "B",
            existingTarget = tgtTerm,
            mode = SectionCopyMode.REPLACE_EXISTING,
            actorUid = "uid_admin"
        )
        assertEquals("uid_target", copiedTerm.createdByUid)
        assertEquals(targetCreatedAt, copiedTerm.createdAt)

        val srcDak = DakshataExam(
            id = "d_src",
            ownerId = "owner_school",
            className = "7",
            section = "A",
            subjectName = "Hindi",
            createdByUid = "uid_source",
            createdAt = sourceCreatedAt
        )
        val tgtDak = DakshataExam(
            id = "d_tgt",
            ownerId = "owner_school",
            className = "7",
            section = "B",
            subjectName = "Hindi",
            createdByUid = "uid_target",
            createdAt = targetCreatedAt
        )
        val copiedDak = ExamSectionCopyEngine.buildCopiedDakshataExam(
            source = srcDak,
            targetSection = "B",
            existingTarget = tgtDak,
            mode = SectionCopyMode.REPLACE_EXISTING,
            actorUid = "uid_admin",
            actorName = "Principal"
        )
        assertEquals("uid_target", copiedDak.createdByUid)
        assertEquals(targetCreatedAt, copiedDak.createdAt)
    }

    @Test
    fun termScheduleCandidates_filterBySameStreamSessionTermClassAndSubject() {
        val pcmSource = TermExamSchedule(
            id = "term_11a_pcm",
            ownerId = "owner_1",
            academicSession = "2026-27",
            termType = "QUARTERLY",
            className = "11",
            section = "A",
            subjectName = "Physics",
            streamCode = "MATHEMATICS_PCM",
            maxMarks = 70.0,
            practicalMaxMarks = 30.0,
            hasPractical = true,
            examDateIso = "2026-10-12"
        )
        val otherStreamDoc = pcmSource.copy(id = "term_11b_bio", section = "B", streamCode = "BIOLOGY_PCB")

        val copiedToB = ExamSectionCopyEngine.buildCopiedTermSchedule(
            source = pcmSource,
            targetSection = "B",
            existingTarget = null,
            mode = SectionCopyMode.REPLACE_EXISTING,
            actorUid = "uid_t1"
        )
        assertEquals("B", copiedToB.section)
        assertEquals("MATHEMATICS_PCM", copiedToB.streamCode)
        assertEquals("", copiedToB.roomNo)
        assertEquals("", copiedToB.invigilatorName)

        // PULL_IMPORT excludes target section B when only a different stream matches or if no schedule exists
        val pullCandidates = ExamSectionCopyEngine.buildTermScheduleCopyCandidates(
            sourceSchedule = pcmSource,
            availableSections = listOf("A", "B", "C"),
            allSchedules = listOf(pcmSource, otherStreamDoc),
            allMarks = emptyList(),
            direction = SectionCopyDirection.PULL_IMPORT_FROM_SECTION
        )
        assertTrue(pullCandidates.isEmpty())
    }

    @Test
    fun competencyWrittenCopy_neverCopiesStudentScoresOrAuditLogs() {
        val source = CompetencyWrittenTest(
            id = "cw_src",
            ownerId = "owner_1",
            academicSession = "2026-27",
            assessmentPeriod = "Unit-1",
            testName = "Fractions Check",
            className = "6",
            section = "A",
            subjectName = "Maths",
            questions = listOf(WrittenTestQuestionDef(questionNumber = 1, maxMarks = 10.0, competencyTitle = "Add fractions")),
            studentScores = mapOf("stu_a1" to WrittenTestStudentScore(studentId = "stu_a1", totalObtained = 9.0)),
            auditLogs = listOf(CompetencyAuditEntry(action = "CREATED", actorUid = "u1"))
        )
        val copied = ExamSectionCopyEngine.buildCopiedWrittenTest(
            source = source,
            targetSection = "B",
            existingTarget = null,
            mode = SectionCopyMode.REPLACE_EXISTING,
            actorUid = "uid_t1",
            actorName = "Teacher"
        )
        assertEquals("B", copied.section)
        assertEquals(1, copied.questions.size)
        assertTrue(copied.studentScores.isEmpty())
        assertTrue(copied.auditLogs.isEmpty())
    }

    @Test
    fun dakshataCopy_buildsTargetCountsWithoutTouchingMarksSheets() {
        val src = DakshataExam(
            id = "dak_a",
            ownerId = "owner_1",
            academicSession = "2026-27",
            examName = "UT-1",
            examType = "UNIT_TEST",
            unitTestNumber = 1,
            className = "8",
            section = "A",
            subjectName = "Science",
            maxMarks = 20.0,
            passingMarks = 7.0,
            competenciesTested = listOf("C1", "C2")
        )
        val sheetB = DakshataMarksSheet(
            id = "sheet_b",
            ownerId = "owner_1",
            examId = "dak_b",
            examType = "UNIT_TEST",
            className = "8",
            section = "B",
            subjectName = "Science",
            entries = mapOf("s1" to StudentMarkCell(status = MarkEntryStatus.PRESENT, marks = 16.0).toFirestoreMap())
        )
        val candidates = ExamSectionCopyEngine.buildDakshataCopyCandidates(
            sourceExam = src,
            availableSections = listOf("A", "B"),
            allExams = listOf(src),
            allSheets = listOf(sheetB),
            direction = SectionCopyDirection.PUSH_COPY_TO_OTHERS
        )
        assertEquals(1, candidates.size)
        assertEquals(1, candidates.first().existingMarksCount)
        val copiedB = ExamSectionCopyEngine.buildCopiedDakshataExam(
            source = src,
            targetSection = "B",
            existingTarget = null,
            mode = SectionCopyMode.FILL_EMPTY_ONLY,
            actorUid = "u1",
            actorName = "Teacher"
        )
        assertEquals(listOf("C1", "C2"), copiedB.competenciesTested)
        assertEquals("B", copiedB.section)
    }
}
