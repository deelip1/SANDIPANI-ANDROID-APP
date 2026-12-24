package com.example

import com.example.data.model.PratibhaParvLearningOutcome
import com.example.util.OnDeviceOcrScanner
import com.example.util.PratibhaParvBlueprintImporter
import com.example.util.PratibhaParvLoCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PratibhaParvZeroCostScannerTest {

    @Test
    fun ocrParser_extractsHindiAndEnglishQuestionsWithMarks() {
        val raw = """
            राज्य शिक्षा केंद्र म.प्र. भोपाल
            प्रतिभा पर्व मूल्यांकन पूर्णांक: 60
            प्र.1 सही विकल्प चुनकर लिखिए: प्रकाश संश्लेषण किस अंग में होता है? (1)
            प्रश्न २. अम्ल और क्षार में दो अंतर लिखिए। [3 अंक]
            Q3. Write an application for sick leave to your Principal. (5 marks)
            4. रिक्त स्थान भरिए: लिटमस ____ से प्राप्त होता है = 2
        """.trimIndent()

        val questions = OnDeviceOcrScanner.parseOcrTextToQuestions(
            rawText = raw,
            className = "7",
            subjectName = "विज्ञान (Science)"
        )

        assertEquals(4, questions.size)
        assertEquals(1, questions[0].questionNumber)
        assertEquals(1.0, questions[0].maxMarks, 0.01)
        assertTrue(questions[0].questionType.contains("MCQ"))
        assertEquals(2, questions[1].questionNumber)
        assertEquals(3.0, questions[1].maxMarks, 0.01)
        assertEquals(3, questions[2].questionNumber)
        assertEquals(5.0, questions[2].maxMarks, 0.01)
        assertEquals(4, questions[3].questionNumber)
        assertEquals(2.0, questions[3].maxMarks, 0.01)
        assertTrue(questions[3].questionType.contains("Fill-in-Blank"))
    }

    @Test
    fun offlineLoMatcher_prioritizesSchoolOfficialLosOverSamples() {
        val officialLos = listOf(
            PratibhaParvLearningOutcome(
                id = "pplo_c7_SCI704_abc",
                className = "7",
                subjectName = "विज्ञान (Science)",
                loCode = "SCI704",
                descriptionHi = "अम्ल, क्षार एवं लवण में लिटमस परीक्षण द्वारा अंतर करते हैं",
                descriptionEn = "Distinguishes acids, bases and salts using litmus",
                active = true
            )
        )

        val match = PratibhaParvLoCatalog.suggestLoForQuestion(
            questionText = "लिटमस पत्र से अम्ल और क्षार की पहचान कैसे करते हैं?",
            className = "7",
            subjectName = "विज्ञान (Science)",
            schoolLos = officialLos
        )

        assertNotNull(match)
        assertEquals("SCI704", match!!.loCode)
        assertFalse(match.isSamplePlaceholder)
    }

    @Test
    fun offlineLoMatcher_fallsBackToClearlyTaggedSamplePlaceholder() {
        val match = PratibhaParvLoCatalog.suggestLoForQuestion(
            questionText = "समीकरण 2x + 4 = 10 को हल कीजिए और x का मान ज्ञात कीजिए।",
            className = "7",
            subjectName = "गणित (Mathematics)",
            schoolLos = emptyList()
        )
        assertNotNull(match)
        assertTrue(match!!.loCode.startsWith("SAMPLE-"))
        assertTrue(match.isSamplePlaceholder)
    }

    @Test
    fun blueprintImporter_stripsMarkdownFencesAndSupportsAliases() {
        val pastedFromGemini = """
            यहाँ आपका JSON है:
            ```json
            [
              {
                "questionNo": 1,
                "maxMarks": 2,
                "questionText": "संधि की परिभाषा लिखिए।",
                "chapter": "व्याकरण",
                "loCode": "H703",
                "loHi": "संधि एवं समास पहचानते हैं",
                "loEn": "Identifies sandhi and samas"
              },
              {
                "questionNo": 2,
                "maxMarks": 3,
                "questionText": "विलोम शब्द लिखिए।",
                "chapter": "शब्द ज्ञान",
                "loCode": ""
              }
            ]
            ```
        """.trimIndent()

        val result = PratibhaParvBlueprintImporter.parseCsvOrJson(
            rawContent = pastedFromGemini,
            fallbackClass = "7",
            fallbackSubject = "हिंदी (Hindi)",
            sourceLabel = "Gemini Chat Paste"
        )
        assertTrue(result.isSuccess)
        val parsed = result.getOrThrow()
        assertEquals(2, parsed.questions.size)
        assertEquals("H703", parsed.questions[0].loCode)
        assertEquals("संधि एवं समास पहचानते हैं", parsed.questions[0].loDescriptionHi)
        assertEquals("व्याकरण", parsed.questions[0].chapterOrTopic)

        val validation = PratibhaParvBlueprintImporter.validateBlueprintSummary(parsed.questions, 60.0)
        assertTrue(validation.hasMarksMismatch)
        assertEquals(5.0, validation.totalMarks, 0.01)
        assertEquals(1, validation.missingLoCount)
    }

    @Test
    fun loMasterParser_parsesAdminCsvAndDeduplicates() {
        val csv = """
            className,subjectName,loCode,descriptionHi,descriptionEn
            7,विज्ञान (Science),sci701,पौधों में पोषण समझते हैं,Explains nutrition in plants
            7,विज्ञान (Science),SCI701,पौधों में पोषण समझते हैं,Explains nutrition in plants
            8,गणित (Mathematics),M802,परिमेय संख्याओं की संक्रियाएँ हल करते हैं,Solves rational number operations
        """.trimIndent()

        val res = PratibhaParvLoCatalog.parseLoMasterCsvOrJson(
            rawContent = csv,
            defaultClass = "7",
            defaultSubject = "विज्ञान (Science)"
        )
        assertTrue(res.isSuccess)
        val list = res.getOrThrow()
        assertEquals(2, list.size)
        assertEquals("SCI701", list.first { it.className == "7" }.loCode)
        assertEquals("M802", list.first { it.className == "8" }.loCode)
    }

    @Test
    fun promptBuilder_includesExpectedColumnsAndMarks() {
        val prompt = PratibhaParvBlueprintImporter.buildGeminiExtractionPrompt(
            className = "8",
            subjectName = "अंग्रेज़ी (English)",
            expectedMarks = 60
        )
        assertTrue(prompt.contains("questionNo"))
        assertTrue(prompt.contains("loDescriptionHi"))
        assertTrue(prompt.contains("loDescriptionEn"))
        assertTrue(prompt.contains("60"))
    }
}
