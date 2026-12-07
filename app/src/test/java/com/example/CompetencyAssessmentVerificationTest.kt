package com.example

import com.example.data.model.CompetencyAchievementLevel
import com.example.data.model.CompetencyAssessmentMode
import com.example.data.model.CompetencyDomainColumn
import com.example.data.model.CompetencyRemedialPlan
import com.example.data.model.CompetencyRemedialStatus
import com.example.data.model.CompetencyRubricEntry
import com.example.data.model.CompetencyWrittenTest
import com.example.data.model.DefaultCompetencyFramework
import com.example.data.model.ProgressTrend
import com.example.data.model.Student
import com.example.data.model.StudentCompetencyAssessment
import com.example.data.model.WrittenTestQuestionDef
import com.example.data.model.applicableDomainsForSubject
import com.example.util.CompetencyAssessmentAnalyticsEngine
import com.example.util.CompetencyDashboardFilter
import com.example.util.CompetencyReportPdfExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompetencyAssessmentVerificationTest {

    @Test
    fun subjectSpecificCompetencyCatalogCoversAllCoreSubjectsAndClasses1To8() {
        val catalog = DefaultCompetencyFramework.buildSeedCatalog(ownerId = "owner_1", actorUid = "admin_1")
        val bySubject = catalog.groupBy { it.subjectName }

        assertTrue("English competencies must be seeded", (bySubject["English"]?.size ?: 0) >= 25)
        assertTrue("Hindi competencies must be seeded", (bySubject["Hindi"]?.size ?: 0) >= 20)
        assertEquals("Mathematics must have all 17 core competencies", 17, bySubject["Mathematics"]?.size)
        assertEquals("EVS must have all 11 core competencies", 11, bySubject["EVS"]?.size)
        assertEquals("Science must have all 12 core competencies", 12, bySubject["Science"]?.size)
        assertEquals("Social Science must have all 11 core competencies", 11, bySubject["Social Science"]?.size)
        // Verify no fabricated government codes
        assertTrue(catalog.all { it.schoolConfiguredTag == "SCHOOL_CONFIGURED" })
    }

    @Test
    fun notAssessedIsNeverTreatedAsZeroInRubricAggregation() {
        val mixed = listOf(
            CompetencyAchievementLevel.LEVEL_4,
            CompetencyAchievementLevel.NOT_ASSESSED,
            CompetencyAchievementLevel.NOT_ASSESSED
        )
        assertEquals(CompetencyAchievementLevel.LEVEL_4, CompetencyAssessmentAnalyticsEngine.deriveOverallLevelFromRubrics(mixed))

        val onlyUnassessed = listOf(CompetencyAchievementLevel.NOT_ASSESSED, CompetencyAchievementLevel.NOT_ASSESSED)
        assertEquals(CompetencyAchievementLevel.NOT_ASSESSED, CompetencyAssessmentAnalyticsEngine.deriveOverallLevelFromRubrics(onlyUnassessed))
    }

    @Test
    fun writtenTestCalculationExcludesAbsentAndComputesLevelAccurately() {
        val student = Student(id = "s1", name = "Aarav", className = "6", section = "A", rollNo = "01")
        val questions = listOf(
            WrittenTestQuestionDef(1, 5.0, "c1", "Addition", CompetencyDomainColumn.CONCEPTUAL.name),
            WrittenTestQuestionDef(2, 5.0, "c2", "Fractions", CompetencyDomainColumn.CONCEPTUAL.name)
        )
        val presentScore = CompetencyAssessmentAnalyticsEngine.computeWrittenStudentScore(
            student = student,
            questions = questions,
            questionMarks = mapOf("1" to 5.0, "2" to 4.0),
            absent = false,
            observation = "Accurate steps"
        )
        assertEquals(9.0, presentScore.totalObtained, 0.01)
        assertEquals(90.0, presentScore.percentage, 0.01)
        assertEquals(CompetencyAchievementLevel.LEVEL_4, presentScore.levelEnum)

        val absentScore = CompetencyAssessmentAnalyticsEngine.computeWrittenStudentScore(
            student = student,
            questions = questions,
            questionMarks = mapOf("1" to 5.0),
            absent = true,
            observation = "Sick leave"
        )
        assertTrue(absentScore.absent)
        assertEquals(CompetencyAchievementLevel.NOT_ASSESSED, absentScore.levelEnum)
    }

    @Test
    fun holisticProfileUsesNaForNonApplicableDomainsAndTracksRealProgressComparison() {
        val student = Student(id = "stu_1", name = "Meera Sharma", className = "6", section = "A", rollNo = "04")
        val mathDomains = applicableDomainsForSubject("Mathematics")
        assertFalse("Mathematics should not force Listening column", CompetencyDomainColumn.LISTENING in mathDomains)
        assertTrue("English must include Listening column", CompetencyDomainColumn.LISTENING in applicableDomainsForSubject("English"))

        val prevOral = StudentCompetencyAssessment(
            id = "a1",
            academicSession = "2026-27",
            assessmentPeriod = "September",
            assessmentDateIso = "2026-09-10",
            className = "6",
            section = "A",
            subjectName = "English",
            studentId = "stu_1",
            studentName = "Meera Sharma",
            assessmentMode = CompetencyAssessmentMode.ORAL.name,
            competencyScores = listOf(
                CompetencyRubricEntry("c_read", "Reads sentences fluently", CompetencyDomainColumn.READING.name, CompetencyAchievementLevel.LEVEL_2.name, 2)
            ),
            overallLevel = CompetencyAchievementLevel.LEVEL_2.name,
            teacherObservation = "Needs reading fluency practice"
        )
        val currOral = prevOral.copy(
            id = "a2",
            assessmentPeriod = "October",
            assessmentDateIso = "2026-10-15",
            competencyScores = listOf(
                CompetencyRubricEntry("c_read", "Reads sentences fluently", CompetencyDomainColumn.READING.name, CompetencyAchievementLevel.LEVEL_4.name, 4)
            ),
            overallLevel = CompetencyAchievementLevel.LEVEL_4.name,
            teacherObservation = "Reads passages confidently",
            recommendations = listOf("Additional Reading Practice")
        )
        val wt = CompetencyWrittenTest(
            id = "wt1",
            academicSession = "2026-27",
            testName = "Unit 1 Math",
            className = "6",
            section = "A",
            subjectName = "Mathematics",
            assessmentDateIso = "2026-10-16",
            maxMarks = 20.0,
            questions = listOf(WrittenTestQuestionDef(1, 20.0, "m1", "Fractions", CompetencyDomainColumn.CONCEPTUAL.name)),
            studentScores = mapOf(
                "stu_1" to CompetencyAssessmentAnalyticsEngine.computeWrittenStudentScore(
                    student = student,
                    questions = listOf(WrittenTestQuestionDef(1, 20.0, "m1", "Fractions", CompetencyDomainColumn.CONCEPTUAL.name)),
                    questionMarks = mapOf("1" to 7.0),
                    absent = false,
                    observation = ""
                )
            )
        )
        val remedial = CompetencyRemedialPlan(
            id = "r1",
            academicSession = "2026-27",
            studentId = "stu_1",
            studentName = "Meera Sharma",
            className = "6",
            section = "A",
            subjectName = "Mathematics",
            competencyTitle = "Fractions",
            identifiedLearningGap = "Difficulty comparing unlike fractions",
            remedialStrategy = "Visual fraction strips worksheet",
            status = CompetencyRemedialStatus.IN_PROGRESS.name
        )

        val profile = CompetencyAssessmentAnalyticsEngine.buildStudentHolisticProfile(
            student = student,
            academicSession = "2026-27",
            assessments = listOf(prevOral, currOral),
            writtenTests = listOf(wt),
            remedialPlans = listOf(remedial)
        )

        val mathRow = profile.subjectRows.first { it.subjectName == "Mathematics" }
        assertNull("Math Listening must render as N/A (null)", mathRow.domainLevels[CompetencyDomainColumn.LISTENING])
        assertEquals(CompetencyAchievementLevel.LEVEL_1, mathRow.overallLevel)

        val engComparison = profile.progressComparisons.first { it.subjectName == "English" }
        assertEquals(ProgressTrend.IMPROVED, engComparison.trend)
        assertTrue(profile.strengths.any { it.contains("Reads passages confidently") })
        assertTrue(profile.areasRequiringImprovement.any { it.contains("Fractions") || it.contains("unlike fractions") })
        assertTrue(profile.teacherRecommendations.any { it.contains("Visual fraction strips") })

        // Verify Dashboard keeps Oral and Written averages strictly separate
        val dash = CompetencyAssessmentAnalyticsEngine.computeDashboardSummary(
            allStudents = listOf(student),
            assessments = listOf(prevOral, currOral),
            writtenTests = listOf(wt),
            remedialPlans = listOf(remedial),
            filter = CompetencyDashboardFilter()
        )
        assertEquals(2, dash.oralTestsCompleted)
        assertEquals(1, dash.writtenTestsCompleted)
        assertEquals(75.0, dash.oralAverageScorePercent, 0.1)
        assertEquals(35.0, dash.writtenAverageScorePercent, 0.1)
        assertEquals(1, CompetencyReportPdfExporter.LOGOS_DRAWN_PER_PAGE)
    }
}
