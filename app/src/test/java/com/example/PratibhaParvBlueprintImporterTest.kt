package com.example

import com.example.util.PratibhaParvBlueprintImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PratibhaParvBlueprintImporterTest {

    @Test
    fun parseCsv_withHeaderAndQuotedCommas_extractsQuestionsAndDistinctLos() {
        val csv = """
            questionNumber,maxMarks,questionText,questionType,chapterOrTopic,loCode,loDescriptionHi,loDescriptionEn
            1,1,"Which fraction is largest, 1/2 or 1/4?",MCQ,Fractions,M701,"भिन्नों की तुलना करता है","Compares fractions"
            2,1,"Find sum of 1/2 and 1/4",MCQ,Fractions,m701,"भिन्नों की तुलना एवं योग करता है","Compares and adds fractions"
            3,2,"Solve simple equation",Short,Algebra,M704,"समीकरण हल करता है","Solves linear equations"
        """.trimIndent()

        val result = PratibhaParvBlueprintImporter.parseCsvOrJson(
            rawContent = csv,
            fallbackClass = "7",
            fallbackSubject = "गणित (Mathematics)",
            sourceLabel = "test.csv"
        ).getOrThrow()

        assertEquals("7", result.detectedClass)
        assertEquals(3, result.questions.size)
        assertEquals(4.0, result.totalMarks, 0.001)
        assertEquals("Which fraction is largest, 1/2 or 1/4?", result.questions[0].questionText)
        assertEquals("M701", result.questions[1].loCode)
        assertEquals(2, result.distinctLearningOutcomes.size)
        assertTrue(result.distinctLearningOutcomes.any { it.loCode == "M701" })
        assertTrue(result.distinctLearningOutcomes.any { it.loCode == "M704" })
    }

    @Test
    fun parseCsv_withoutHeader_usesPositionalColumnsAndEscapedQuotes() {
        val csv = """
            1,2,"Read ""Solar System"" passage",Short,Space,SCI702,"सौर मंडल समझता है","Understands solar system"
            2,3,"Explain eclipses",Short,Space,SCI702,"ग्रहण समझता है","Explains eclipses"
        """.trimIndent()

        val result = PratibhaParvBlueprintImporter.parseCsvOrJson(
            rawContent = csv,
            fallbackClass = "7",
            fallbackSubject = "विज्ञान (Science)"
        ).getOrThrow()

        assertEquals(2, result.questions.size)
        assertEquals("Read \"Solar System\" passage", result.questions[0].questionText)
        assertEquals(5.0, result.totalMarks, 0.001)
        assertEquals(1, result.distinctLearningOutcomes.size)
    }

    @Test
    fun parseJson_objectAndArrayFormats_workCleanly() {
        val objectJson = """
            {
              "detectedClass": "8",
              "detectedSubject": "अंग्रेज़ी (English)",
              "paperTitle": "Pratibha Parv 2026",
              "questions": [
                {"questionNumber": 2, "maxMarks": 2, "questionText": "Write synonym", "loCode": "E802", "loDescriptionEn": "Uses synonyms"},
                {"questionNumber": 1, "maxMarks": 1, "questionText": "Fill article", "loCode": "E801", "loDescriptionEn": "Uses articles"}
              ]
            }
        """.trimIndent()

        val objRes = PratibhaParvBlueprintImporter.parseCsvOrJson(
            rawContent = objectJson,
            fallbackClass = "6",
            fallbackSubject = "English"
        ).getOrThrow()

        assertEquals("8", objRes.detectedClass)
        assertEquals("अंग्रेज़ी (English)", objRes.detectedSubject)
        assertEquals(listOf(1, 2), objRes.questions.map { it.questionNumber })
        assertEquals(3.0, objRes.totalMarks, 0.001)

        val arrayJson = """
            [
              {"questionNumber": 1, "maxMarks": 1, "questionText": "Q1", "loCode": "H701"},
              {"questionNumber": 1, "maxMarks": 1, "questionText": "Duplicate Q1", "loCode": "H701"}
            ]
        """.trimIndent()

        val arrRes = PratibhaParvBlueprintImporter.parseCsvOrJson(
            rawContent = arrayJson,
            fallbackClass = "7",
            fallbackSubject = "हिंदी (Hindi)"
        ).getOrThrow()

        assertEquals(1, arrRes.questions.size)
        assertEquals(1, arrRes.distinctLearningOutcomes.size)
    }

    @Test
    fun parseCsvOrJson_emptyOrMissingQuestions_returnsFailure() {
        assertTrue(PratibhaParvBlueprintImporter.parseCsvOrJson("   ", "7", "Science").isFailure)
        assertTrue(PratibhaParvBlueprintImporter.parseCsvOrJson("""{"paperTitle":"No Q"}""", "7", "Science").isFailure)
        assertTrue(PratibhaParvBlueprintImporter.parseCsvOrJson("questionNumber,maxMarks\n", "7", "Science").isFailure)
    }
}
