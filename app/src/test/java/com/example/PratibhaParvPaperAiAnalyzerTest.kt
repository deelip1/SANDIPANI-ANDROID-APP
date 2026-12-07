package com.example

import com.example.data.model.PratibhaParvLearningOutcome
import com.example.util.PratibhaParvPaperAiAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PratibhaParvPaperAiAnalyzerTest {

    @Test
    fun parsesMpBoardClass6To8NcertJsonDeduplicatesQuestionsAndNormalizesLos() {
        val sampleJson = """
        {
          "detectedClass": "Class 7",
          "detectedSubject": "विज्ञान (Science)",
          "paperTitle": "प्रतिभा पर्व मूल्यांकन (अर्धवार्षिक परीक्षा) 2026",
          "analysisSummaryHi": "कक्षा 7 विज्ञान के 3 प्रश्न और उनके NCERT अधिगम प्रतिफल सफलतापूर्वक पहचाने गए।",
          "questions": [
            {
              "questionNumber": 2,
              "maxMarks": 2.0,
              "questionText": "प्रकाश संश्लेषण के लिए आवश्यक घटकों के नाम लिखिए।",
              "questionType": "अति लघु उत्तरीय (VSA)",
              "chapterOrTopic": "पादपों में पोषण",
              "loCode": " sci 701 ",
              "loDescriptionHi": "पादपों में पोषण की विधियों को पहचानता है।",
              "loDescriptionEn": "Identifies modes of nutrition in plants."
            },
            {
              "questionNumber": 1,
              "maxMarks": 0,
              "questionText": "अमरबेल किस प्रकार का पादप है?",
              "questionType": "बहुविकल्पीय (MCQ)",
              "chapterOrTopic": "पादपों में पोषण",
              "loCode": "SCI701",
              "loDescriptionHi": "पादपों में पोषण की विधियों और परजीवी पौधों को पहचानता है।",
              "loDescriptionEn": "Identifies modes of nutrition and parasitic plants."
            },
            {
              "questionNumber": 2,
              "maxMarks": 2.0,
              "questionText": "छोटा डुप्लिकेट",
              "questionType": "VSA",
              "chapterOrTopic": "",
              "loCode": "SCI701",
              "loDescriptionHi": "",
              "loDescriptionEn": ""
            }
          ]
        }
        """.trimIndent()

        val result = PratibhaParvPaperAiAnalyzer.parseAnalysisJson(
            rawJson = sampleJson,
            fallbackClass = "6",
            fallbackSubject = "गणित",
            modelUsed = PratibhaParvPaperAiAnalyzer.PRIMARY_MODEL
        )

        assertEquals("7", result.detectedClass)
        assertEquals("विज्ञान (Science)", result.detectedSubject)
        assertEquals(2, result.questions.size)
        assertEquals(1, result.questions[0].questionNumber)
        assertEquals(1.0, result.questions[0].maxMarks, 0.01) // fallback default for Q1
        assertEquals(2, result.questions[1].questionNumber)
        assertEquals(2.0, result.questions[1].maxMarks, 0.01)
        assertTrue(result.questions[1].questionText.contains("प्रकाश संश्लेषण"))

        // Distinct LOs deduplicated to 1 entry keeping richer Hindi/English description
        assertEquals(1, result.distinctLearningOutcomes.size)
        val lo = result.distinctLearningOutcomes.first()
        assertEquals("SCI701", lo.loCode)
        assertTrue(lo.descriptionHi.contains("परजीवी"))

        // resolveLosForUpsert preserves existing Firestore doc ID
        val existing = listOf(
            PratibhaParvLearningOutcome(
                id = "doc_sci701",
                className = "7",
                subjectName = "विज्ञान (Science)",
                loCode = "SCI701",
                descriptionHi = "पुराना विवरण"
            )
        )
        val upserts = PratibhaParvPaperAiAnalyzer.resolveLosForUpsert(result.distinctLearningOutcomes, existing)
        assertEquals("doc_sci701", upserts.first().id)
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankJsonThrowsClearError() {
        PratibhaParvPaperAiAnalyzer.parseAnalysisJson("   ", "6", "गणित", "gemini-4-hydrogen")
    }
}
