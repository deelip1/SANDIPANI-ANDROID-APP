package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.InstructionMedium
import com.example.data.model.LESSON_PLAN_CLASSES
import com.example.data.model.LessonPlanFormatMode
import com.example.data.model.LessonSourceMode
import com.example.data.model.LessonType
import com.example.data.model.MpBoardNcertSyllabusDefaults
import com.example.data.model.SyllabusVerificationStatus
import com.example.data.model.TeacherPermissionGrant
import com.example.ui.viewmodel.LessonPlanAccessHelper
import com.example.util.ClassSectionKey
import com.example.util.LessonPlanAiGenerator
import com.example.util.LessonPlanExportManager
import com.example.util.LessonPlanGenerationRequest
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
class LessonPlanModuleTest {

    private fun sampleAiJson(chapter: String, topic: String, readable: Boolean = true, feedback: String = ""): String =
        """
        {
          "sourceImageReadable": $readable,
          "imageClarityFeedbackHi": "$feedback",
          "extractedChapterName": "$chapter",
          "extractedTopicName": "$topic",
          "syllabusVerificationNoteHi": "निर्धारित पाठ्यक्रम से मिलान किया गया।",
          "generalObjectives": "विद्यार्थियों में विषय के प्रति रुचि एवं समझ विकसित करना।",
          "specificLearningOutcomes": "विद्यार्थी $topic की अवधारणा को उदाहरण सहित समझा सकेंगे।",
          "previousKnowledge": "दैनिक जीवन के सरल उदाहरणों द्वारा पूर्व ज्ञान की जाँच।",
          "tlmMaterials": "पाठ्यपुस्तक, श्यामपट्ट, चॉक, फ्लैशकार्ड व स्थानीय परिवेश की सामग्री।",
          "teachingMethodAndActivities": "गतिविधि-आधारित प्रदर्शन एवं समूह चर्चा।",
          "teacherRole": "सुगमकर्ता के रूप में मार्गदर्शन और उदाहरण प्रदर्शन।",
          "studentParticipation": "सक्रिय प्रश्नोत्तर, गतिविधि सहभागिता एवं अभ्यास।",
          "teachingProcessIntro": "पूर्व ज्ञान पर आधारित दो रोचक प्रश्नों से पाठ प्रारंभ।",
          "teachingProcessPresentation": "पाठ्यपुस्तक एवं स्थानीय सामग्री से $chapter का प्रस्तुतीकरण।",
          "teachingProcessExplanation": "सरल हिंदी भाषा में मुख्य बिंदुओं की व्याख्या।",
          "teachingProcessPractice": "कक्षा में जोड़ी व समूह अभ्यास।",
          "blackboardWork": "शीर्षक: $chapter — मुख्य बिंदु व उदाहरण।",
          "oralQuestions": ["$topic से संबंधित पहला मौखिक प्रश्न?", "$topic का एक दैनिक उदाहरण बताइए?"],
          "writtenQuestions": ["$topic को संक्षेप में लिखिए।", "$chapter से जुड़ा एक प्रश्न हल कीजिए।"],
          "applicationActivityQuestion": "अपने आसपास से $topic का एक व्यावहारिक उदाहरण खोजकर साझा करें।",
          "homework": "अभ्यास पुस्तिका में 3 सरल प्रश्न हल करके लाएँ।",
          "expectedLearningOutcome": "विद्यार्थी $topic को सही रूप में लागू कर सकेंगे।",
          "diarySubjectAndLesson": "$chapter — $topic",
          "diaryLearningObjective": "छात्र $topic समझकर उदाहरण दे सकेंगे।",
          "diaryPreviousKnowledge": "पूर्व ज्ञान आधारित सरल प्रश्न पूछे गए।",
          "diaryTlm": "चॉक, ब्लैकबोर्ड, पाठ्यपुस्तक, फ्लैशकार्ड।",
          "diaryTeachingProcess": "प्रस्तावना, प्रदर्शन, व्याख्या व कक्षा अभ्यास कराया गया।",
          "diaryActivity": "विद्यार्थियों के साथ संवादात्मक समूह गतिविधि कराई गई।",
          "diaryEvaluation": "2 मौखिक व 2 लिखित प्रश्नों से समझ की जाँच।",
          "diaryHomework": "अध्याय के 3 अभ्यास प्रश्न कॉपी में लिखें।",
          "fastLearnersTask": "अतिरिक्त 2 चुनौतीपूर्ण उदाहरण स्वयं बनाएँ।",
          "remedialSupportTask": "चित्र व सरल कार्ड की सहायता से पुनः अभ्यास कराएँ।",
          "multiLevelSupportNote": "मिश्रित समूह बनाकर सहपाठी शिक्षण द्वारा सहयोग दें।"
        }
        """.trimIndent()

    @Test
    fun allSevenSpecifiedClass1To8AcceptanceScenariosMatchSyllabusAndPedagogy() {
        val scenarios = listOf(
            Triple("1", "हिंदी (Hindi)", "वर्णमाला"),
            Triple("2", "गणित (Mathematics)", "जोड़"),
            Triple("3", "पर्यावरण अध्ययन (EVS)", "हमारा परिवेश"),
            Triple("5", "अंग्रेजी (English)", "Reading Comprehension"),
            Triple("6", "गणित (Mathematics)", "भिन्न (Fractions)"),
            Triple("7", "विज्ञान (Science)", "पादपों में पोषण (Nutrition in Plants)"),
            Triple("8", "सामाजिक विज्ञान (Social Science)", "भारतीय संविधान (Constitution)")
        )

        for ((cls, subject, expectedChapter) in scenarios) {
            val chapters = MpBoardNcertSyllabusDefaults.mergeChapters(emptyList(), cls, subject)
            val matched = chapters.firstOrNull { it.chapterName.equals(expectedChapter, ignoreCase = true) }
            assertNotNull("Expected curated syllabus match for Class $cls $subject - $expectedChapter", matched)

            val pedagogy = LessonPlanAiGenerator.buildPedagogyGuidance(cls)
            val digit = cls.toInt()
            when (digit) {
                in 1..2 -> assertTrue("Class $cls must use FLN / play-based pedagogy", pedagogy.contains("FLN") && pedagogy.contains("play-based"))
                in 3..5 -> assertTrue("Class $cls must use activity-based pedagogy", pedagogy.contains("Activity-based") || pedagogy.contains("activity-based"))
                else -> assertTrue("Class $cls must use concept/problem-solving pedagogy", pedagogy.contains("Concept-based") || pedagogy.contains("problem-solving"))
            }

            val req = LessonPlanGenerationRequest(
                teachingDateIso = "2026-12-05",
                className = cls,
                section = "A",
                subjectName = subject,
                chapterName = matched!!.chapterName,
                topicName = matched.topics.first(),
                medium = InstructionMedium.HINDI,
                lessonType = LessonType.NEW_TOPIC,
                preferredFormat = LessonPlanFormatMode.BRIEF_DIARY,
                sourceMode = LessonSourceMode.SYLLABUS_PICK,
                matchedSyllabusEntry = matched,
                teacherUid = "tch_1",
                teacherName = "रेखा शर्मा"
            )
            val (status, note) = LessonPlanAiGenerator.determineSyllabusVerification(req, hasUploadedMedia = false)
            assertEquals(SyllabusVerificationStatus.VERIFIED_SYLLABUS, status)

            val parsed = LessonPlanAiGenerator.parseLessonPlanJson(
                rawJson = sampleAiJson(matched.chapterName, matched.topics.first()),
                request = req,
                verificationStatus = status,
                defaultVerificationNote = note,
                modelUsed = LessonPlanAiGenerator.PRIMARY_MODEL
            )
            assertTrue(parsed.sourceImageReadable)
            assertEquals(2, parsed.plan.oralQuestions.size)
            assertEquals(2, parsed.plan.writtenQuestions.size)
            assertTrue(parsed.plan.applicationActivityQuestion.isNotBlank())
            assertTrue(parsed.plan.diarySubjectAndLesson.contains(matched.chapterName))
            assertTrue(parsed.plan.fastLearnersTask.isNotBlank())
            assertTrue(parsed.plan.remedialSupportTask.isNotBlank())
            assertTrue(parsed.plan.multiLevelSupportNote.isNotBlank())
        }
    }

    @Test
    fun unverifiedManualTopicNeverClaimsOfficialApprovalAndUnclearPhotoFlagsCorrectly() {
        val manualReq = LessonPlanGenerationRequest(
            teachingDateIso = "2026-12-05",
            className = "6",
            section = "B",
            subjectName = "गणित (Mathematics)",
            chapterName = "कस्टम अभ्यास विषय",
            topicName = "दशमलव तुलना",
            matchedSyllabusEntry = null
        )
        val (status, note) = LessonPlanAiGenerator.determineSyllabusVerification(manualReq, hasUploadedMedia = false)
        assertEquals(SyllabusVerificationStatus.TEACHER_VERIFY_REQUIRED, status)
        assertTrue("Unverified note must advise teacher verification", note.contains("सत्यापित"))

        val unclearOutcome = LessonPlanAiGenerator.parseLessonPlanJson(
            rawJson = sampleAiJson(
                chapter = "अस्पष्ट पृष्ठ",
                topic = "पुनः प्रयास",
                readable = false,
                feedback = "फोटो धुंधली है। कृपया अच्छी रोशनी में स्पष्ट फोटो खींचें।"
            ),
            request = manualReq.copy(sourceMode = LessonSourceMode.CAMERA_CAPTURE),
            verificationStatus = SyllabusVerificationStatus.SOURCE_UPLOADED,
            defaultVerificationNote = "अपलोड सामग्री आधारित",
            modelUsed = LessonPlanAiGenerator.PRIMARY_MODEL
        )
        assertFalse(unclearOutcome.sourceImageReadable)
        assertTrue(unclearOutcome.imageClarityFeedbackHi.contains("स्पष्ट फोटो"))
    }

    @Test
    fun teacherRbacRestrictsClassesAndSubjectsWhilePrincipalHasFullAccess() {
        val teacherScope = TeacherClassAccessScope(
            isRestrictedToAssignedClasses = true,
            primaryAssignedClasses = listOf(ClassSectionKey("6", "A"), ClassSectionKey("7", "B")),
            delegatedClasses = emptyList(),
            activeDelegationsForTeacher = emptyList()
        )
        val assignedSubjects = listOf("गणित (Mathematics)", "विज्ञान (Science)")

        // Teacher restricted to assigned classes 6, 7 and subjects Math, Science
        assertEquals(listOf("6", "7"), LessonPlanAccessHelper.allowedClasses(false, teacherScope, null))
        assertTrue(LessonPlanAccessHelper.canGenerateForClassAndSubject(false, "6", "गणित (Mathematics)", teacherScope, assignedSubjects, null))
        assertFalse(LessonPlanAccessHelper.canGenerateForClassAndSubject(false, "8", "गणित (Mathematics)", teacherScope, assignedSubjects, null))
        assertFalse(LessonPlanAccessHelper.canGenerateForClassAndSubject(false, "6", "संस्कृत (Sanskrit)", teacherScope, assignedSubjects, null))

        // Principal has full access to Classes 1..8
        assertEquals(LESSON_PLAN_CLASSES, LessonPlanAccessHelper.allowedClasses(true, teacherScope, null))
        assertTrue(LessonPlanAccessHelper.canGenerateForClassAndSubject(true, "1", "हिंदी (Hindi)", teacherScope, emptyList(), null))

        // Teacher with Admin-granted global permission gets Classes 1..8 access
        val broadGrant = TeacherPermissionGrant(globalMarkAttendance = true)
        assertEquals(LESSON_PLAN_CLASSES, LessonPlanAccessHelper.allowedClasses(false, teacherScope, broadGrant))
    }

    @Test
    fun pdfAndWordDocxExportsGenerateValidHindiArtifactsForBriefAndDetailedModes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val req = LessonPlanGenerationRequest(
            teachingDateIso = "2026-12-05",
            className = "7",
            section = "A",
            subjectName = "विज्ञान (Science)",
            chapterName = "पादपों में पोषण (Nutrition in Plants)",
            topicName = "प्रकाश संश्लेषण की प्रक्रिया",
            teacherUid = "tch_7a",
            teacherName = "दिलीप जायसवाल"
        )
        val outcome = LessonPlanAiGenerator.parseLessonPlanJson(
            rawJson = sampleAiJson(req.chapterName, req.topicName),
            request = req,
            verificationStatus = SyllabusVerificationStatus.VERIFIED_SYLLABUS,
            defaultVerificationNote = "पाठ्यक्रम सत्यापित",
            modelUsed = LessonPlanAiGenerator.PRIMARY_MODEL
        )
        val plan = outcome.plan

        // Test Brief & Detailed Word (.docx) export files, OOXML contents, and PDF filename contracts
        for (mode in LessonPlanFormatMode.entries) {
            val pdfFileName = LessonPlanExportManager.buildExportFileName(plan, mode, "pdf")
            assertTrue("PDF filename must end with .pdf", pdfFileName.endsWith(".pdf"))
            assertTrue("PDF filename must include class number", pdfFileName.contains("Class7"))

            val docxArtifactResult = LessonPlanExportManager.generateLessonPlanDocx(context, plan, mode)
            assertTrue("DOCX file export must succeed for $mode: ${docxArtifactResult.exceptionOrNull()}", docxArtifactResult.isSuccess)
            val docxArtifact = docxArtifactResult.getOrThrow()
            assertTrue("DOCX file must exist and be non-empty", docxArtifact.file.exists() && docxArtifact.file.length() > 500)
            assertEquals(LessonPlanExportManager.MIME_DOCX, docxArtifact.mimeType)

            // Verify valid Word (.docx) OOXML structure and UTF-8 Hindi text
            val docxBytes = docxArtifact.file.readBytes()
            val zipEntries = mutableMapOf<String, String>()
            ZipInputStream(ByteArrayInputStream(docxBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    zipEntries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            assertTrue(zipEntries.containsKey("[Content_Types].xml"))
            assertTrue(zipEntries.containsKey("_rels/.rels"))
            val docXml = zipEntries["word/document.xml"].orEmpty()
            assertTrue("word/document.xml must contain chapter name", docXml.contains("पादपों में पोषण"))
            assertTrue("word/document.xml must contain teacher name", docXml.contains("दिलीप जायसवाल"))
        }

        // Clipboard text contains key diary & detailed fields
        assertTrue(plan.formatForClipboard(LessonPlanFormatMode.BRIEF_DIARY).contains("संक्षिप्त शिक्षक डायरी"))
        assertTrue(plan.formatForClipboard(LessonPlanFormatMode.DETAILED).contains("विस्तृत पाठ योजना"))
    }
}
