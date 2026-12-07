package com.example.util

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.R
import com.example.data.model.LessonPlanFormatMode
import com.example.data.model.LessonPlanRecord
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates clean, A4 print-ready Hindi Teacher Diary PDFs (both Brief Diary & Detailed 19-point layouts)
 * with the official SVBP Sandipani Vidyalaya logo, plus valid Word (.docx) OOXML documents in UTF-8 Hindi.
 */
object LessonPlanExportManager {

    const val MIME_DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun safeSlug(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]+"), "_").trim('_').take(40).ifBlank { "LessonPlan" }

    fun buildExportFileName(
        plan: LessonPlanRecord,
        formatMode: LessonPlanFormatMode,
        extension: String
    ): String {
        val modeTag = if (formatMode == LessonPlanFormatMode.BRIEF_DIARY) "Diary" else "Detailed"
        return "LessonPlan_Class${plan.className}_${safeSlug(plan.subjectName)}_${plan.teachingDateIso}_$modeTag.$extension"
    }

    fun generateLessonPlanPdf(
        context: Context,
        plan: LessonPlanRecord,
        formatMode: LessonPlanFormatMode
    ): Result<ExportedArtifact> = runCatching {
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 Portrait
        val pageHeight = 842
        val margin = 28f
        val contentWidth = pageWidth - margin * 2

        val navyPaint = Paint().apply { color = Color.rgb(24, 52, 122); isAntiAlias = true }
        val saffronPaint = Paint().apply { color = Color.rgb(217, 119, 6); isAntiAlias = true }
        val lightTintPaint = Paint().apply { color = Color.rgb(241, 245, 255); isAntiAlias = true }
        val diaryTintPaint = Paint().apply { color = Color.rgb(255, 251, 235); isAntiAlias = true }
        val borderPaint = Paint().apply {
            color = Color.rgb(186, 198, 219)
            style = Paint.Style.STROKE
            strokeWidth = 0.85f
        }
        val titlePaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subHeaderPaint = TextPaint().apply {
            color = Color.rgb(254, 243, 199)
            textSize = 9.0f
            isAntiAlias = true
        }
        val sectionHeaderPaint = TextPaint().apply {
            color = Color.rgb(24, 52, 122)
            textSize = 10.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val labelPaint = TextPaint().apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = TextPaint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 9.2f
            isAntiAlias = true
        }
        val mutedPaint = TextPaint().apply {
            color = Color.rgb(71, 85, 105)
            textSize = 8.0f
            isAntiAlias = true
        }

        val logoBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
        }.getOrNull()

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = margin

        fun drawFooter() {
            val footerY = pageHeight - 24f
            canvas.drawLine(margin, footerY - 6f, pageWidth - margin, footerY - 6f, borderPaint)
            drawTextWrapped(
                canvas,
                "शिक्षक हस्ताक्षर: _______________    प्राचार्य हस्ताक्षर: _______________    पृष्ठ $pageNumber",
                mutedPaint,
                margin,
                footerY,
                contentWidth.toInt()
            )
        }

        fun drawHeader(isFirstPage: Boolean) {
            val headerH = if (isFirstPage) 68f else 34f
            canvas.drawRoundRect(RectF(margin, margin, pageWidth - margin, margin + headerH), 8f, 8f, navyPaint)
            canvas.drawRect(margin, margin + headerH - 4f, pageWidth - margin, margin + headerH, saffronPaint)
            var textLeft = margin + 12f
            if (isFirstPage && logoBitmap != null) {
                val logoBox = 44f
                val dst = RectF(margin + 10f, margin + 10f, margin + 10f + logoBox, margin + 10f + logoBox)
                canvas.drawBitmap(logoBitmap, null, dst, null)
                textLeft = margin + 62f
            }
            val titleText = if (formatMode == LessonPlanFormatMode.BRIEF_DIARY) {
                "शिक्षक दैनिक डायरी — संक्षिप्त पाठ योजना (Teacher Diary)"
            } else {
                "दैनिक पाठ योजना — विस्तृत 19-बिंदु प्रारूप (Daily Lesson Plan)"
            }
            drawTextWrapped(canvas, plan.schoolName, titlePaint, textLeft, margin + 8f, (pageWidth - margin - textLeft - 8f).toInt())
            if (isFirstPage) {
                drawTextWrapped(
                    canvas,
                    "$titleText  •  सत्र ${plan.academicSession}",
                    subHeaderPaint,
                    textLeft,
                    margin + 30f,
                    (pageWidth - margin - textLeft - 8f).toInt()
                )
                drawTextWrapped(
                    canvas,
                    "दिनांक: ${plan.teachingDateIso}  |  कक्षा ${plan.className}-${plan.section}  |  विषय: ${plan.subjectName}  |  अवधि: ${plan.durationMinutes} मिनट",
                    subHeaderPaint,
                    textLeft,
                    margin + 46f,
                    (pageWidth - margin - textLeft - 8f).toInt()
                )
            }
            y = margin + headerH + 10f
        }

        fun ensureSpace(requiredHeight: Float) {
            if (y + requiredHeight > pageHeight - 40f) {
                drawFooter()
                pdf.finishPage(page)
                pageNumber += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                drawHeader(isFirstPage = false)
            }
        }

        fun drawLabeledRow(label: String, value: String, tinted: Boolean = false) {
            val safeValue = value.ifBlank { "—" }
            val labelColW = 148
            val valueColW = (contentWidth - labelColW - 18f).toInt().coerceAtLeast(180)
            val labelLayout = staticLayout(label, labelPaint, labelColW - 10)
            val valueLayout = staticLayout(safeValue, bodyPaint, valueColW)
            val rowH = maxOf(labelLayout.height, valueLayout.height).toFloat() + 12f
            ensureSpace(rowH + 4f)
            val rect = RectF(margin, y, pageWidth - margin, y + rowH)
            if (tinted) canvas.drawRect(rect, diaryTintPaint) else canvas.drawRect(rect, lightTintPaint)
            canvas.drawRect(rect, borderPaint)
            canvas.drawLine(margin + labelColW, y, margin + labelColW, y + rowH, borderPaint)

            canvas.save()
            canvas.translate(margin + 6f, y + 6f)
            labelLayout.draw(canvas)
            canvas.restore()

            canvas.save()
            canvas.translate(margin + labelColW + 8f, y + 6f)
            valueLayout.draw(canvas)
            canvas.restore()

            y += rowH
        }

        drawHeader(isFirstPage = true)

        // Metadata Grid
        drawLabeledRow(
            "1–3. विद्यालय / दिनांक / कक्षा",
            "${plan.schoolName}\nदिनांक: ${plan.teachingDateIso}  |  कक्षा ${plan.className}-${plan.section}  |  कालखंड: ${plan.periodNumber.ifBlank { "—" }}  |  अवधि: ${plan.durationMinutes} मिनट",
            tinted = true
        )
        drawLabeledRow(
            "4–6. विषय / पाठ / शिक्षण विषय",
            "विषय: ${plan.subjectName} (${plan.mediumEnum.labelHi} • ${plan.lessonTypeEnum.labelHi})\nपाठ/अध्याय: ${plan.chapterName}\nआज का शिक्षण विषय: ${plan.topicName}",
            tinted = false
        )
        drawLabeledRow(
            "शिक्षक का नाम / स्रोत",
            "${plan.teacherName}${if (plan.teacherUniqueId.isNotBlank()) " (${plan.teacherUniqueId})" else ""}  •  ${plan.sourceModeEnum.labelHi}",
            tinted = true
        )
        y += 8f

        if (formatMode == LessonPlanFormatMode.BRIEF_DIARY) {
            ensureSpace(24f)
            drawTextWrapped(canvas, "संक्षिप्त शिक्षक डायरी एंट्री (Brief Teacher Diary Format)", sectionHeaderPaint, margin, y, contentWidth.toInt())
            y += 18f

            drawLabeledRow("1. विषय एवं पाठ", plan.diarySubjectAndLesson.ifBlank { "${plan.subjectName} — ${plan.chapterName} (${plan.topicName})" }, tinted = true)
            drawLabeledRow("2. अधिगम उद्देश्य", plan.diaryLearningObjective.ifBlank { plan.specificLearningOutcomes }, tinted = false)
            drawLabeledRow("3. पूर्व ज्ञान", plan.diaryPreviousKnowledge.ifBlank { plan.previousKnowledge }, tinted = true)
            drawLabeledRow("4. शिक्षण सामग्री (TLM)", plan.diaryTlm.ifBlank { plan.tlmMaterials }, tinted = false)
            drawLabeledRow("5. शिक्षण प्रक्रिया", plan.diaryTeachingProcess.ifBlank { plan.teachingProcessPresentation }, tinted = true)
            drawLabeledRow("6. गतिविधि", plan.diaryActivity.ifBlank { plan.teachingMethodAndActivities }, tinted = false)
            drawLabeledRow("7. मूल्यांकन", plan.diaryEvaluation.ifBlank { plan.oralQuestions.joinToString("; ") }, tinted = true)
            drawLabeledRow("8. गृहकार्य", plan.diaryHomework.ifBlank { plan.homework }, tinted = false)
        } else {
            ensureSpace(24f)
            drawTextWrapped(canvas, "विस्तृत दैनिक पाठ योजना (Detailed 19-Point Format)", sectionHeaderPaint, margin, y, contentWidth.toInt())
            y += 18f

            drawLabeledRow("8. सामान्य उद्देश्य", plan.generalObjectives, tinted = true)
            drawLabeledRow("9. विशिष्ट अधिगम उद्देश्य", plan.specificLearningOutcomes, tinted = false)
            drawLabeledRow("10. पूर्व ज्ञान की जाँच", plan.previousKnowledge, tinted = true)
            drawLabeledRow("11. शिक्षण-अधिगम सामग्री", plan.tlmMaterials, tinted = false)
            drawLabeledRow("12. शिक्षण विधि एवं गतिविधियाँ", plan.teachingMethodAndActivities, tinted = true)
            drawLabeledRow("13. शिक्षक की भूमिका", plan.teacherRole, tinted = false)
            drawLabeledRow("14. विद्यार्थियों की सहभागिता", plan.studentParticipation, tinted = true)
            drawLabeledRow(
                "15. शिक्षण प्रक्रिया",
                buildString {
                    appendLine("• प्रस्तावना: ${plan.teachingProcessIntro}")
                    appendLine("• प्रस्तुतीकरण: ${plan.teachingProcessPresentation}")
                    appendLine("• व्याख्या: ${plan.teachingProcessExplanation}")
                    append("• अभ्यास: ${plan.teachingProcessPractice}")
                },
                tinted = false
            )
            drawLabeledRow("16. श्यामपट्ट कार्य", plan.blackboardWork, tinted = true)
            drawLabeledRow(
                "17. मौखिक एवं लिखित मूल्यांकन",
                buildString {
                    if (plan.oralQuestions.isNotEmpty()) {
                        appendLine("मौखिक प्रश्न:")
                        plan.oralQuestions.forEachIndexed { idx, q -> appendLine("  ${idx + 1}. $q") }
                    }
                    if (plan.writtenQuestions.isNotEmpty()) {
                        appendLine("लिखित प्रश्न:")
                        plan.writtenQuestions.forEachIndexed { idx, q -> appendLine("  ${idx + 1}. $q") }
                    }
                    if (plan.applicationActivityQuestion.isNotBlank()) {
                        append("अनुप्रयोग / गतिविधि प्रश्न: ${plan.applicationActivityQuestion}")
                    }
                }.trim(),
                tinted = false
            )
            drawLabeledRow("18. गृहकार्य", plan.homework, tinted = true)
            drawLabeledRow("19. अपेक्षित अधिगम निष्पत्ति", plan.expectedLearningOutcome, tinted = false)

            y += 8f
            ensureSpace(24f)
            drawTextWrapped(canvas, "विभेदित शिक्षण एवं उपचारात्मक सहयोग (Differentiated & Remedial Support)", sectionHeaderPaint, margin, y, contentWidth.toInt())
            y += 18f
            drawLabeledRow("शीघ्र सीखने वाले विद्यार्थी", plan.fastLearnersTask, tinted = true)
            drawLabeledRow("अतिरिक्त सहयोग / उपचारात्मक कार्य", plan.remedialSupportTask, tinted = false)
            drawLabeledRow("विभिन्न अधिगम स्तर सुझाव", plan.multiLevelSupportNote, tinted = true)
        }

        if (plan.syllabusVerificationNote.isNotBlank()) {
            y += 8f
            val noteLayout = staticLayout("सत्यापन नोट: ${plan.syllabusVerificationNote}", mutedPaint, contentWidth.toInt())
            ensureSpace(noteLayout.height + 12f)
            canvas.save()
            canvas.translate(margin, y)
            noteLayout.draw(canvas)
            canvas.restore()
            y += noteLayout.height + 8f
        }

        drawFooter()
        pdf.finishPage(page)

        val modeTag = if (formatMode == LessonPlanFormatMode.BRIEF_DIARY) "Diary" else "Detailed"
        val fileName = "LessonPlan_Class${plan.className}_${safeSlug(plan.subjectName)}_${plan.teachingDateIso}_$modeTag.pdf"
        val outFile = File(exportsDir(context), fileName)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()

        ExportedArtifact(
            file = outFile,
            displayName = fileName,
            mimeType = "application/pdf"
        )
    }

    /**
     * Generates a valid UTF-8 OOXML Word document (.docx) containing the Hindi Lesson Plan
     * (works directly in Microsoft Word, Google Docs, and LibreOffice without any extra libraries).
     */
    fun generateLessonPlanDocx(
        context: Context,
        plan: LessonPlanRecord,
        formatMode: LessonPlanFormatMode
    ): Result<ExportedArtifact> = runCatching {
        val bytes = buildDocxBytes(plan, formatMode)
        val modeTag = if (formatMode == LessonPlanFormatMode.BRIEF_DIARY) "Diary" else "Detailed"
        val fileName = "LessonPlan_Class${plan.className}_${safeSlug(plan.subjectName)}_${plan.teachingDateIso}_$modeTag.docx"
        val outFile = File(exportsDir(context), fileName)
        outFile.writeBytes(bytes)
        ExportedArtifact(
            file = outFile,
            displayName = fileName,
            mimeType = MIME_DOCX
        )
    }

    /**
     * Pure JVM-testable OOXML Word (.docx) builder.
     */
    fun buildDocxBytes(
        plan: LessonPlanRecord,
        formatMode: LessonPlanFormatMode
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun putXml(path: String, xml: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            putXml(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""
            )

            putXml(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""
            )

            val paragraphs = buildList {
                add(plan.schoolName to true)
                add(
                    (if (formatMode == LessonPlanFormatMode.BRIEF_DIARY)
                        "शिक्षक दैनिक डायरी — संक्षिप्त पाठ योजना (Brief Teacher Diary)"
                    else
                        "दैनिक पाठ योजना — विस्तृत 19-बिंदु प्रारूप (Detailed Lesson Plan)") to true
                )
                add("दिनांक: ${plan.teachingDateIso} | कक्षा: ${plan.className}-${plan.section} | विषय: ${plan.subjectName} | अवधि: ${plan.durationMinutes} मिनट | शिक्षक: ${plan.teacherName}" to false)
                add("पाठ/अध्याय: ${plan.chapterName} | आज का शिक्षण विषय: ${plan.topicName}" to false)
                add(" " to false)

                if (formatMode == LessonPlanFormatMode.BRIEF_DIARY) {
                    add("1. विषय एवं पाठ: ${plan.diarySubjectAndLesson}" to false)
                    add("2. अधिगम उद्देश्य: ${plan.diaryLearningObjective}" to false)
                    add("3. पूर्व ज्ञान: ${plan.diaryPreviousKnowledge}" to false)
                    add("4. शिक्षण सामग्री (TLM): ${plan.diaryTlm}" to false)
                    add("5. शिक्षण प्रक्रिया: ${plan.diaryTeachingProcess}" to false)
                    add("6. गतिविधि: ${plan.diaryActivity}" to false)
                    add("7. मूल्यांकन: ${plan.diaryEvaluation}" to false)
                    add("8. गृहकार्य: ${plan.diaryHomework}" to false)
                } else {
                    add("8. सामान्य उद्देश्य: ${plan.generalObjectives}" to false)
                    add("9. विशिष्ट अधिगम उद्देश्य: ${plan.specificLearningOutcomes}" to false)
                    add("10. पूर्व ज्ञान की जाँच: ${plan.previousKnowledge}" to false)
                    add("11. शिक्षण-अधिगम सामग्री (TLM): ${plan.tlmMaterials}" to false)
                    add("12. शिक्षण विधि एवं गतिविधियाँ: ${plan.teachingMethodAndActivities}" to false)
                    add("13. शिक्षक की भूमिका: ${plan.teacherRole}" to false)
                    add("14. विद्यार्थियों की सहभागिता: ${plan.studentParticipation}" to false)
                    add("15. शिक्षण प्रक्रिया" to true)
                    add("   प्रस्तावना: ${plan.teachingProcessIntro}" to false)
                    add("   प्रस्तुतीकरण: ${plan.teachingProcessPresentation}" to false)
                    add("   व्याख्या: ${plan.teachingProcessExplanation}" to false)
                    add("   अभ्यास: ${plan.teachingProcessPractice}" to false)
                    add("16. श्यामपट्ट कार्य: ${plan.blackboardWork}" to false)
                    add("17. मूल्यांकन प्रश्न" to true)
                    plan.oralQuestions.forEachIndexed { idx, q -> add("   मौखिक ${idx + 1}: $q" to false) }
                    plan.writtenQuestions.forEachIndexed { idx, q -> add("   लिखित ${idx + 1}: $q" to false) }
                    if (plan.applicationActivityQuestion.isNotBlank()) {
                        add("   अनुप्रयोग / गतिविधि प्रश्न: ${plan.applicationActivityQuestion}" to false)
                    }
                    add("18. गृहकार्य: ${plan.homework}" to false)
                    add("19. अपेक्षित अधिगम निष्पत्ति: ${plan.expectedLearningOutcome}" to false)
                    add("विभेदित शिक्षण एवं उपचारात्मक सहयोग" to true)
                    add("   शीघ्र सीखने वाले विद्यार्थी: ${plan.fastLearnersTask}" to false)
                    add("   उपचारात्मक सहयोग: ${plan.remedialSupportTask}" to false)
                    add("   बहु-स्तरीय कक्षा सुझाव: ${plan.multiLevelSupportNote}" to false)
                }

                if (plan.syllabusVerificationNote.isNotBlank()) {
                    add("नोट: ${plan.syllabusVerificationNote}" to false)
                }
            }

            val bodyXml = paragraphs.joinToString("\n") { (line, bold) ->
                val escaped = xmlEscape(line)
                val rPr = if (bold) "<w:rPr><w:b/><w:sz w:val=\"24\"/></w:rPr>" else "<w:rPr><w:sz w:val=\"22\"/></w:rPr>"
                "<w:p><w:r>$rPr<w:t xml:space=\"preserve\">$escaped</w:t></w:r></w:p>"
            }

            putXml(
                "word/document.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $bodyXml
    <w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1000" w:right="1000" w:bottom="1000" w:left="1000"/></w:sectPr>
  </w:body>
</w:document>"""
            )
        }
        return baos.toByteArray()
    }

    private fun xmlEscape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun staticLayout(text: String, paint: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(40))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.08f)
            .setIncludePad(false)
            .build()

    private fun drawTextWrapped(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int
    ) {
        val layout = staticLayout(text, paint, width)
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
