package com.example.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.LearningLevel
import com.example.data.model.StudentRubricEvaluationDoc
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates clean bilingual Hindi (Noto Sans Devanagari Unicode) + English A4 PDFs,
 * Android Print jobs, and UTF-8 Excel/CSV exports for the MP Board / RSKMP Rubric & LO Module:
 * - A4 Portrait (595 x 842): Individual Student Holistic Progress & Rubric Report Card
 * - A4 Landscape (842 x 595): Class-wise & Subject-wise LO Mastery Matrix + Remedial Action List
 * - Excel-compatible UTF-8 BOM CSV: Class LO Mastery & Remedial Action List
 */
object RubricReportExportManager {

    private const val HEADER_TITLE = "SVBP SANDIPANI HSS SHAJAPUR"
    private const val HEADER_SUB_HI = "शासकीय सांदीपनि उच्चतर माध्यमिक विद्यालय, शाजापुर (म.प्र.) · MP Board / RSKMP"

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun devanagariTypeface(context: Context, bold: Boolean = false): Typeface {
        val base = runCatching { ResourcesCompat.getFont(context, R.font.noto_sans_devanagari) }.getOrNull()
            ?: Typeface.DEFAULT
        return if (bold) Typeface.create(base, Typeface.BOLD) else base
    }

    private fun levelColorInt(level: LearningLevel): Int = when (level) {
        LearningLevel.LEVEL_4 -> Color.rgb(21, 128, 61)
        LearningLevel.LEVEL_3 -> Color.rgb(29, 78, 216)
        LearningLevel.LEVEL_2 -> Color.rgb(217, 119, 6)
        LearningLevel.LEVEL_1 -> Color.rgb(220, 38, 38)
    }

    /**
     * Generates an A4 Portrait (595 x 842 pt) Individual Student Holistic Progress & Rubric Report Card PDF.
     */
    fun generateStudentHolisticProgressCardPdf(
        context: Context,
        card: StudentHolisticProgressCard
    ): Result<ExportedArtifact> = runCatching {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 28f
        val contentWidth = pageWidth - margin * 2

        val regularTf = devanagariTypeface(context, bold = false)
        val boldTf = devanagariTypeface(context, bold = true)

        val headerBg = Paint().apply { color = Color.rgb(24, 52, 118); isAntiAlias = true }
        val accentBg = Paint().apply { color = Color.rgb(217, 119, 6); isAntiAlias = true }
        val lightBg = Paint().apply { color = Color.rgb(241, 245, 255); isAntiAlias = true }
        val altRow = Paint().apply { color = Color.rgb(248, 250, 252); isAntiAlias = true }
        val border = Paint().apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val whiteBold = Paint().apply { color = Color.WHITE; typeface = boldTf; textSize = 14f; isAntiAlias = true }
        val whiteSub = Paint().apply { color = Color.rgb(226, 232, 240); typeface = regularTf; textSize = 9.5f; isAntiAlias = true }
        val darkBold = Paint().apply { color = Color.rgb(15, 23, 42); typeface = boldTf; textSize = 10.5f; isAntiAlias = true }
        val darkBody = Paint().apply { color = Color.rgb(30, 41, 59); typeface = regularTf; textSize = 9.2f; isAntiAlias = true }
        val mutedText = Paint().apply { color = Color.rgb(100, 116, 139); typeface = regularTf; textSize = 8.4f; isAntiAlias = true }

        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        // Header banner
        canvas.drawRoundRect(RectF(margin, margin, pageWidth - margin, margin + 62f), 8f, 8f, headerBg)
        canvas.drawRect(margin, margin + 57f, pageWidth - margin, margin + 62f, accentBg)
        canvas.drawText(HEADER_TITLE, margin + 14f, margin + 23f, whiteBold)
        canvas.drawText(HEADER_SUB_HI, margin + 14f, margin + 39f, whiteSub)
        canvas.drawText(
            "Holistic Progress & Rubric Report Card (समग्र प्रगति एवं लर्निंग आउटकम कार्ड) · Session ${card.academicYear}",
            margin + 14f,
            margin + 52f,
            whiteSub
        )

        var y = margin + 74f

        // Student Profile Box
        val profileRect = RectF(margin, y, pageWidth - margin, y + 66f)
        canvas.drawRoundRect(profileRect, 6f, 6f, lightBg)
        canvas.drawRoundRect(profileRect, 6f, 6f, border)
        canvas.drawText("Student Name (विद्यार्थी): ${card.student.name}", margin + 10f, y + 18f, darkBold)
        canvas.drawText("Class/Sec: ${card.student.className}-${card.student.section}  |  Roll: ${card.student.rollNo.ifBlank { "-" }}", margin + 320f, y + 18f, darkBody)
        canvas.drawText("Father's Name (पिता): ${card.student.fatherName.ifBlank { "-" }}", margin + 10f, y + 36f, darkBody)
        canvas.drawText("Scholar No: ${card.student.scholarNo.ifBlank { "-" }}", margin + 320f, y + 36f, darkBody)
        canvas.drawText(
            "Attendance (उपस्थिति): ${card.attendancePercent}% (${card.presentDays}/${card.totalAttendanceDays} दिन)",
            margin + 10f,
            y + 54f,
            darkBold
        )

        // Overall Level + Grade Pill
        val badgePaint = Paint().apply { color = levelColorInt(card.overallLevel); isAntiAlias = true }
        val badgeRect = RectF(margin + 310f, y + 41f, pageWidth - margin - 10f, y + 60f)
        canvas.drawRoundRect(badgeRect, 10f, 10f, badgePaint)
        val badgeText = Paint().apply { color = Color.WHITE; typeface = boldTf; textSize = 8.6f; isAntiAlias = true }
        canvas.drawText(
            "Grade ${card.overallGrade} (${card.overallAveragePercent}%) · ${card.overallLevel.shortBadge}",
            margin + 320f,
            y + 54f,
            badgeText
        )

        y += 80f

        // Subject-wise Rubric Table
        canvas.drawText("1. Subject-Wise Rubric Levels, MP Board Grade & Learning Outcomes", margin, y, darkBold)
        y += 10f

        val colX = floatArrayOf(margin, margin + 96f, margin + 180f, margin + 236f, margin + 286f, margin + 366f, pageWidth - margin)
        val headers = listOf("Subject (विषय)", "Assessment", "Score/%", "Grade", "Learning Level", "Achieved / Pending LOs")
        canvas.drawRect(margin, y, pageWidth - margin, y + 22f, headerBg)
        headers.forEachIndexed { idx, text ->
            canvas.drawText(text, colX[idx] + 4f, y + 14f, whiteSub.apply { typeface = boldTf })
        }
        y += 22f

        if (card.subjects.isEmpty()) {
            canvas.drawRect(margin, y, pageWidth - margin, y + 26f, altRow)
            canvas.drawRect(margin, y, pageWidth - margin, y + 26f, border)
            canvas.drawText("कोई विषय रुब्रिक मूल्यांकन अभी दर्ज नहीं है।", margin + 10f, y + 17f, mutedText)
            y += 28f
        } else {
            card.subjects.take(10).forEachIndexed { idx, entry ->
                val rowH = 30f
                if (idx % 2 == 1) canvas.drawRect(margin, y, pageWidth - margin, y + rowH, altRow)
                canvas.drawRect(margin, y, pageWidth - margin, y + rowH, border)
                canvas.drawText(entry.subject.take(16), colX[0] + 4f, y + 14f, darkBold)
                canvas.drawText(entry.assessmentType.labelEn.take(14), colX[1] + 4f, y + 14f, darkBody)
                canvas.drawText("${entry.totalScore}/${entry.maxTotalScore.toInt()}", colX[2] + 4f, y + 13f, darkBody)
                canvas.drawText("${entry.percentage}%", colX[2] + 4f, y + 24f, mutedText)
                canvas.drawText(entry.mpBoardGrade, colX[3] + 10f, y + 18f, darkBold)

                val lvlPaint = Paint().apply { color = levelColorInt(entry.overallLevel); typeface = boldTf; textSize = 8.4f; isAntiAlias = true }
                canvas.drawText(entry.overallLevel.shortBadge, colX[4] + 4f, y + 17f, lvlPaint)

                val achStr = "✓ " + entry.achievedLoCodes.take(3).joinToString(",")
                val penStr = if (entry.nonAchievedLoCodes.isNotEmpty()) {
                    "✗ " + entry.nonAchievedLoCodes.take(3).joinToString(",")
                } else "All Achieved"
                canvas.drawText(achStr.take(32), colX[5] + 4f, y + 12f, darkBody)
                canvas.drawText(penStr.take(32), colX[5] + 4f, y + 24f, mutedText)
                y += rowH
            }
        }

        y += 16f

        // Achieved vs Pending LO Summary Box
        canvas.drawText("2. Learning Outcomes (LO) Mastery Summary", margin, y, darkBold)
        y += 8f
        val loBox = RectF(margin, y, pageWidth - margin, y + 66f)
        canvas.drawRoundRect(loBox, 6f, 6f, altRow)
        canvas.drawRoundRect(loBox, 6f, 6f, border)
        val achievedText = card.totalAchievedLos.joinToString(", ").ifBlank { "None yet" }
        val pendingText = card.totalPendingLos.joinToString(", ").ifBlank { "None — All assessed LOs mastered!" }
        canvas.drawText("Achieved LOs (प्राप्त दक्षताएँ): ${achievedText.take(78)}", margin + 10f, y + 20f, darkBody)
        canvas.drawText("Pending / Remedial LOs (उपचारात्मक LO): ${pendingText.take(72)}", margin + 10f, y + 40f, darkBody)
        val remedialTag = if (card.needsRemedialSupport) {
            "Status: Remedial / Dakshata Support Recommended (उपचारात्मक शिक्षण आवश्यक)"
        } else {
            "Status: On Track (संतोषजनक / प्रगतिशील)"
        }
        canvas.drawText(remedialTag, margin + 10f, y + 57f, darkBold)

        y += 82f

        // Teacher & Principal Remarks
        canvas.drawText("3. Observations & Action Remarks (शिक्षक एवं प्राचार्य टिप्पणी)", margin, y, darkBold)
        y += 8f
        val remarkBox = RectF(margin, y, pageWidth - margin, y + 68f)
        canvas.drawRoundRect(remarkBox, 6f, 6f, lightBg)
        canvas.drawRoundRect(remarkBox, 6f, 6f, border)
        canvas.drawText("Class/Subject Teacher: ${card.teacherRemarksSummary.take(86)}", margin + 10f, y + 24f, darkBody)
        canvas.drawText("Principal / Review Note: ${card.principalRemarksSummary.take(86)}", margin + 10f, y + 48f, darkBody)

        // Footer Signatures
        val sigY = pageHeight - 54f
        canvas.drawLine(margin, sigY - 14f, margin + 130f, sigY - 14f, border)
        canvas.drawText("Class Teacher Signature", margin + 6f, sigY, mutedText)

        canvas.drawLine(pageWidth / 2f - 65f, sigY - 14f, pageWidth / 2f + 65f, sigY - 14f, border)
        canvas.drawText("Parent / Guardian", pageWidth / 2f - 40f, sigY, mutedText)

        canvas.drawLine(pageWidth - margin - 140f, sigY - 14f, pageWidth - margin, sigY - 14f, border)
        canvas.drawText("Principal · SVBP Sandipani HSS", pageWidth - margin - 138f, sigY, darkBold)

        val dateStr = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.getDefault()).format(Date())
        canvas.drawText("Generated: $dateStr · MP Board / RSKMP Rubric Module", margin, pageHeight - 20f, mutedText)

        pdf.finishPage(page)

        val safeName = card.student.name.replace(Regex("[^a-zA-Z0-9]+"), "_").take(28).ifBlank { "Student" }
        val file = File(exportsDir(context), "Holistic_Progress_Card_${safeName}_${card.student.className}${card.student.section}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()

        ExportedArtifact(
            file = file,
            mimeType = "application/pdf",
            displayName = file.name
        )
    }

    /**
     * Generates an A4 Landscape (842 x 595 pt) Class-wise & Subject-wise LO Mastery Matrix PDF.
     */
    fun generateClassLoMatrixLandscapePdf(
        context: Context,
        sheet: StudentRubricEvaluationDoc,
        analytics: SchoolRubricAnalyticsSnapshot
    ): Result<ExportedArtifact> = runCatching {
        val pdf = PdfDocument()
        val pageWidth = 842 // A4 Landscape
        val pageHeight = 595
        val margin = 24f

        val regularTf = devanagariTypeface(context, bold = false)
        val boldTf = devanagariTypeface(context, bold = true)

        val headerBg = Paint().apply { color = Color.rgb(24, 52, 118); isAntiAlias = true }
        val accentBg = Paint().apply { color = Color.rgb(217, 119, 6); isAntiAlias = true }
        val altRow = Paint().apply { color = Color.rgb(248, 250, 252); isAntiAlias = true }
        val border = Paint().apply { color = Color.rgb(203, 213, 225); style = Paint.Style.STROKE; strokeWidth = 0.7f }
        val whiteBold = Paint().apply { color = Color.WHITE; typeface = boldTf; textSize = 13f; isAntiAlias = true }
        val whiteSub = Paint().apply { color = Color.rgb(226, 232, 240); typeface = regularTf; textSize = 9f; isAntiAlias = true }
        val darkBold = Paint().apply { color = Color.rgb(15, 23, 42); typeface = boldTf; textSize = 9.2f; isAntiAlias = true }
        val darkBody = Paint().apply { color = Color.rgb(30, 41, 59); typeface = regularTf; textSize = 8.4f; isAntiAlias = true }
        val muted = Paint().apply { color = Color.rgb(100, 116, 139); typeface = regularTf; textSize = 8f; isAntiAlias = true }

        val rows = sheet.parsedStudentRows
        val rowsPerPage = 16
        val totalPages = ((rows.size.coerceAtLeast(1) + rowsPerPage - 1) / rowsPerPage).coerceAtLeast(1)

        for (pageIndex in 0 until totalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            // Header
            canvas.drawRoundRect(RectF(margin, margin, pageWidth - margin, margin + 52f), 6f, 6f, headerBg)
            canvas.drawRect(margin, margin + 48f, pageWidth - margin, margin + 52f, accentBg)
            canvas.drawText("$HEADER_TITLE — CLASS LO MASTERY MATRIX (A4 LANDSCAPE)", margin + 12f, margin + 20f, whiteBold)
            canvas.drawText(
                "Class ${sheet.className}-${sheet.section} | Subject: ${sheet.subject} | ${sheet.assessmentTypeEnum.bilingualLabel} | Session: ${sheet.academicYear} | Avg: ${sheet.averagePercentage}% | Remedial: ${sheet.remedialCount}",
                margin + 12f,
                margin + 38f,
                whiteSub
            )

            var y = margin + 62f

            // Level Summary Strip
            canvas.drawText(
                "Distribution: L4 Proficient=${sheet.level4Count} | L3 Developing=${sheet.level3Count} | L2 Emerging=${sheet.level2Count} | L1 Remedial=${sheet.level1Count} | Status: ${sheet.statusEnum.labelHi} | Teacher: ${sheet.teacherName}",
                margin,
                y + 10f,
                darkBold
            )
            y += 20f

            // Table Header
            val cols = floatArrayOf(
                margin, margin + 32f, margin + 178f, margin + 236f, margin + 292f,
                margin + 340f, margin + 432f, margin + 576f, margin + 706f, pageWidth - margin
            )
            val colTitles = listOf("S.No", "Student Name", "Scholar", "Score/%", "Grade", "Learning Level", "Achieved LOs", "Pending LOs", "Remedial / Note")
            canvas.drawRect(margin, y, pageWidth - margin, y + 20f, headerBg)
            colTitles.forEachIndexed { i, title ->
                canvas.drawText(title, cols[i] + 4f, y + 13f, whiteSub)
            }
            y += 20f

            val slice = rows.drop(pageIndex * rowsPerPage).take(rowsPerPage)
            slice.forEachIndexed { idx, r ->
                val rowH = 24f
                if (idx % 2 == 1) canvas.drawRect(margin, y, pageWidth - margin, y + rowH, altRow)
                canvas.drawRect(margin, y, pageWidth - margin, y + rowH, border)
                val serial = pageIndex * rowsPerPage + idx + 1
                canvas.drawText("$serial", cols[0] + 6f, y + 15f, darkBody)
                canvas.drawText(r.studentName.take(24), cols[1] + 4f, y + 15f, darkBold)
                canvas.drawText(r.scholarNo.ifBlank { "-" }.take(10), cols[2] + 4f, y + 15f, darkBody)
                canvas.drawText(
                    if (r.evaluated) "${r.totalScore}/${r.maxTotalScore.toInt()} (${r.percentage}%)" else "Pending",
                    cols[3] + 4f,
                    y + 15f,
                    darkBody
                )
                canvas.drawText(r.mpBoardGrade, cols[4] + 10f, y + 15f, darkBold)
                val lvlPaint = Paint().apply {
                    color = levelColorInt(r.overallLevelEnum)
                    typeface = boldTf
                    textSize = 8.2f
                    isAntiAlias = true
                }
                canvas.drawText(if (r.evaluated) r.overallLevelEnum.shortBadge else "—", cols[5] + 4f, y + 15f, lvlPaint)
                canvas.drawText(r.achievedLoCodes.joinToString(",").take(26), cols[6] + 4f, y + 15f, darkBody)
                canvas.drawText(r.nonAchievedLoCodes.joinToString(",").take(24), cols[7] + 4f, y + 15f, darkBody)
                val remTxt = if (r.remedialFlagged) "REMEDIAL · ${r.teacherRemark}".take(22) else r.teacherRemark.ifBlank { "OK" }.take(22)
                canvas.drawText(remTxt, cols[8] + 4f, y + 15f, darkBody)
                y += rowH
            }

            // Footer with weak LOs & Principal Signature
            val weakLosSummary = analytics.bottomNonPerformingLos.take(4)
                .joinToString(" | ") { "${it.loCode} (${it.masteryPercent}%)" }
                .ifBlank { "—" }
            canvas.drawText("Priority Weak LOs (उपचारात्मक फोकस): $weakLosSummary", margin, pageHeight - 36f, darkBody)
            canvas.drawText("Page ${pageIndex + 1}/$totalPages · Teacher: ${sheet.teacherName}", margin, pageHeight - 18f, muted)
            canvas.drawText("Principal Signature · SVBP SANDIPANI HSS SHAJAPUR", pageWidth - margin - 230f, pageHeight - 18f, darkBold)

            pdf.finishPage(page)
        }

        val file = File(
            exportsDir(context),
            "Class_LO_Matrix_${sheet.className}${sheet.section}_${sheet.subject.replace(" ", "_")}.pdf"
        )
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()

        ExportedArtifact(
            file = file,
            mimeType = "application/pdf",
            displayName = file.name
        )
    }

    /**
     * Generates an Excel-compatible UTF-8 BOM CSV for Class LO Mastery & Remedial Action List.
     */
    fun generateClassLoMasteryExcelCsv(
        context: Context,
        sheet: StudentRubricEvaluationDoc
    ): Result<ExportedArtifact> = runCatching {
        fun esc(s: String): String = "\"${s.replace("\"", "\"\"")}\""
        val sb = StringBuilder()
        sb.append("\uFEFF") // UTF-8 BOM so Microsoft Excel renders Hindi Devanagari Unicode properly
        sb.appendLine("School,Class,Section,Subject,Assessment Type,Academic Year,Status")
        sb.appendLine(
            listOf(
                esc(HEADER_TITLE),
                esc(sheet.className),
                esc(sheet.section),
                esc(sheet.subject),
                esc(sheet.assessmentTypeEnum.bilingualLabel),
                esc(sheet.academicYear),
                esc(sheet.statusEnum.labelEn)
            ).joinToString(",")
        )
        sb.appendLine()
        sb.appendLine("Roll No,Scholar No,Student Name,Total Score,Max Score,Percentage,MP Board Grade,Learning Level,Achieved LOs,Pending LOs,Remedial Support,Teacher Remark")
        sheet.parsedStudentRows.forEach { r ->
            sb.appendLine(
                listOf(
                    esc(r.rollNo),
                    esc(r.scholarNo),
                    esc(r.studentName),
                    r.totalScore.toString(),
                    r.maxTotalScore.toString(),
                    "${r.percentage}%",
                    esc(r.mpBoardGrade),
                    esc(r.overallLevelEnum.titleEn),
                    esc(r.achievedLoCodes.joinToString("; ")),
                    esc(r.nonAchievedLoCodes.joinToString("; ")),
                    if (r.remedialFlagged) "YES" else "NO",
                    esc(r.teacherRemark)
                ).joinToString(",")
            )
        }

        val file = File(
            exportsDir(context),
            "LO_Mastery_${sheet.className}${sheet.section}_${sheet.subject.replace(" ", "_")}.csv"
        )
        file.writeText(sb.toString(), Charsets.UTF_8)
        ExportedArtifact(
            file = file,
            mimeType = "text/csv",
            displayName = file.name
        )
    }

    /**
     * Launches Android System Print Dialog directly for any generated PDF artifact.
     */
    fun printPdfArtifact(
        context: Context,
        artifact: ExportedArtifact,
        landscape: Boolean
    ): Result<Unit> = runCatching {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: error("Print service unavailable on this device.")
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(artifact.displayName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                runCatching {
                    FileInputStream(artifact.file).use { input ->
                        FileOutputStream(destination!!.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                }.onFailure { err ->
                    callback?.onWriteFailed(err.localizedMessage)
                }
            }
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(if (landscape) PrintAttributes.MediaSize.ISO_A4.asLandscape() else PrintAttributes.MediaSize.ISO_A4)
            .build()
        printManager.print(artifact.displayName, adapter, attrs)
    }
}
