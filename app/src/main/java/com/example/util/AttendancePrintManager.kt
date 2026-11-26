package com.example.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.BitmapFactory
import android.graphics.Canvas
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
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.R
import com.example.data.model.AttendanceStatus
import com.example.data.model.SCHOOL_FULL_NAME_EN
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale

/**
 * Generates printable A4 student-level attendance PDF registers, print-ready HTML sheets,
 * UTF-8 CSV files, and integrates directly with Android's native PrintManager so teachers
 * and administrators can print wirelessly or Save as PDF with zero extra storage permissions.
 */
object AttendancePrintManager {

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun generatePrintableAttendancePdf(
        context: Context,
        report: PrintableAttendanceReportData
    ): Result<ExportedArtifact> = runCatching {
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 Portrait
        val pageHeight = 842
        val margin = 28f
        val contentWidth = pageWidth - margin * 2

        val primaryPaint = Paint().apply { color = Color.rgb(29, 57, 131); isAntiAlias = true }
        val accentPaint = Paint().apply { color = Color.rgb(217, 119, 6); isAntiAlias = true }
        val lightBgPaint = Paint().apply { color = Color.rgb(241, 245, 255); isAntiAlias = true }
        val altRowPaint = Paint().apply { color = Color.rgb(249, 250, 251); isAntiAlias = true }
        val borderPaint = Paint().apply {
            color = Color.rgb(209, 213, 219)
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
        }
        val presentBgPaint = Paint().apply { color = Color.rgb(209, 250, 229); isAntiAlias = true }
        val absentBgPaint = Paint().apply { color = Color.rgb(254, 226, 226); isAntiAlias = true }
        val leaveBgPaint = Paint().apply { color = Color.rgb(254, 243, 199); isAntiAlias = true }
        val pendingBgPaint = Paint().apply { color = Color.rgb(229, 231, 235); isAntiAlias = true }

        val titleTextPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subHeaderPaint = TextPaint().apply {
            color = Color.rgb(254, 243, 199)
            textSize = 9.2f
            isAntiAlias = true
        }
        val bodyPaint = TextPaint().apply {
            color = Color.rgb(17, 24, 39)
            textSize = 8.6f
            isAntiAlias = true
        }
        val mutedPaint = TextPaint().apply {
            color = Color.rgb(75, 85, 99)
            textSize = 7.8f
            isAntiAlias = true
        }
        val boldBodyPaint = TextPaint().apply {
            color = Color.rgb(17, 24, 39)
            textSize = 8.6f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val tableHeaderTextPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 8.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        // Columns: S.No, Date/Class, Roll, Student & Father, Mobile, Status, Marked By
        val colWidths = floatArrayOf(28f, 68f, 44f, 152f, 70f, 82f, contentWidth - 444f)
        val headers = listOf(
            "क्र.\n#",
            "दिनांक / कक्षा\nDate / Class",
            "रोल नं.\nRoll",
            "विद्यार्थी / पिता का नाम\nStudent / Father",
            "मोबाइल\nMobile",
            "उपस्थिति\nStatus",
            "दर्जकर्ता\nMarked By"
        )

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = margin

        fun drawPageFooter() {
            drawWrappedText(
                canvas = canvas,
                text = "${report.reportTitleEn}  •  Page $pageNumber",
                paint = mutedPaint,
                left = margin,
                top = pageHeight - 22f,
                width = contentWidth.toInt(),
                align = Layout.Alignment.ALIGN_CENTER
            )
        }

        fun drawHeader() {
            val headerRect = RectF(margin, y, pageWidth - margin, y + 74f)
            canvas.drawRoundRect(headerRect, 8f, 8f, primaryPaint)
            canvas.drawRect(margin, y + 70f, pageWidth - margin, y + 74f, accentPaint)

            val logoBmp = runCatching {
                BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
            }.getOrNull()
            if (logoBmp != null) {
                val whiteCircle = Paint().apply { color = Color.WHITE; isAntiAlias = true }
                canvas.drawCircle(margin + 34f, y + 35f, 25f, whiteCircle)
                canvas.drawBitmap(logoBmp, null, RectF(margin + 12f, y + 13f, margin + 56f, y + 57f), null)
                logoBmp.recycle()
            }

            val textLeft = margin + 66f
            val textW = (contentWidth - 74f).toInt()
            drawWrappedText(canvas, report.schoolName, titleTextPaint, textLeft, y + 8f, textW, Layout.Alignment.ALIGN_CENTER)
            drawWrappedText(canvas, SCHOOL_FULL_NAME_EN, subHeaderPaint, textLeft, y + 30f, textW, Layout.Alignment.ALIGN_CENTER)
            drawWrappedText(
                canvas,
                "${report.reportTitleHi}  |  ${report.subtitle}",
                subHeaderPaint,
                textLeft,
                y + 46f,
                textW,
                Layout.Alignment.ALIGN_CENTER
            )
            y += 84f
        }

        fun drawKpiStrip() {
            val boxW = (contentWidth - 18f) / 4f
            val cards = listOf(
                Triple("कुल प्रविष्टियां (Total)", "${report.totalCount}", Color.rgb(29, 57, 131)),
                Triple(
                    "उपस्थित (Present)",
                    "${report.presentCount} (${String.format(Locale.US, "%.1f%%", report.presentPercent)})",
                    Color.rgb(5, 150, 105)
                ),
                Triple("अनुपस्थित (Absent)", "${report.absentCount}", Color.rgb(220, 38, 38)),
                Triple("अवकाश / अपूर्ण", "${report.leaveCount} / ${report.notMarkedCount}", Color.rgb(217, 119, 6))
            )
            cards.forEachIndexed { idx, (label, value, accent) ->
                val left = margin + idx * (boxW + 6f)
                val rect = RectF(left, y, left + boxW, y + 44f)
                canvas.drawRoundRect(rect, 6f, 6f, lightBgPaint)
                canvas.drawRoundRect(rect, 6f, 6f, borderPaint)
                val labelP = TextPaint(mutedPaint).apply { textSize = 7.6f }
                val valP = TextPaint(boldBodyPaint).apply { textSize = 10.5f; color = accent }
                drawWrappedText(canvas, label, labelP, left + 6f, y + 5f, (boxW - 12f).toInt())
                drawWrappedText(canvas, value, valP, left + 6f, y + 21f, (boxW - 12f).toInt())
            }
            y += 54f
        }

        fun drawTableHeader() {
            canvas.drawRect(margin, y, pageWidth - margin, y + 28f, primaryPaint)
            var x = margin
            headers.forEachIndexed { idx, h ->
                drawWrappedText(canvas, h, tableHeaderTextPaint, x + 3f, y + 4f, (colWidths[idx] - 6f).toInt())
                x += colWidths[idx]
            }
            y += 28f
        }

        fun startNextPage() {
            drawPageFooter()
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = margin
            drawTableHeader()
        }

        drawHeader()
        drawKpiStrip()
        drawTableHeader()

        if (report.rows.isEmpty()) {
            val emptyH = 36f
            canvas.drawRect(margin, y, pageWidth - margin, y + emptyH, altRowPaint)
            canvas.drawRect(margin, y, pageWidth - margin, y + emptyH, borderPaint)
            drawWrappedText(
                canvas,
                "इस चयनित दिनांक या कक्षा के लिए कोई विद्यार्थी रिकॉर्ड नहीं मिला।",
                boldBodyPaint,
                margin + 8f,
                y + 11f,
                (contentWidth - 16f).toInt(),
                Layout.Alignment.ALIGN_CENTER
            )
            y += emptyH
        } else {
            report.rows.forEachIndexed { idx, row ->
                val rowH = 28f
                if (y + rowH > pageHeight - 62f) {
                    startNextPage()
                }
                if (idx % 2 == 1) {
                    canvas.drawRect(margin, y, pageWidth - margin, y + rowH, altRowPaint)
                }
                canvas.drawRect(margin, y, pageWidth - margin, y + rowH, borderPaint)

                val dateAndClass = "${row.dateIso}\nकक्षा ${row.className}-${row.section}"
                val studentBlock = if (row.fatherName.isNotBlank()) {
                    "${row.studentName}\nपिता: ${row.fatherName}"
                } else {
                    row.studentName
                }

                var x = margin
                // Col 0: Serial No
                drawWrappedText(canvas, "${row.serialNo}", boldBodyPaint, x + 3f, y + 7f, (colWidths[0] - 6f).toInt())
                x += colWidths[0]

                // Col 1: Date / Class
                drawWrappedText(canvas, dateAndClass, mutedPaint, x + 3f, y + 4f, (colWidths[1] - 6f).toInt())
                x += colWidths[1]

                // Col 2: Roll No
                drawWrappedText(canvas, row.rollNo, boldBodyPaint, x + 3f, y + 7f, (colWidths[2] - 6f).toInt())
                x += colWidths[2]

                // Col 3: Student & Father Name
                drawWrappedText(canvas, studentBlock, bodyPaint, x + 3f, y + 3f, (colWidths[3] - 6f).toInt())
                x += colWidths[3]

                // Col 4: Mobile
                drawWrappedText(canvas, row.mobileNumber.ifBlank { "-" }, mutedPaint, x + 3f, y + 7f, (colWidths[4] - 6f).toInt())
                x += colWidths[4]

                // Col 5: Color-coded status pill
                val (pillBg, pillTextColor) = when (row.status) {
                    AttendanceStatus.PRESENT.name -> presentBgPaint to Color.rgb(6, 95, 70)
                    AttendanceStatus.ABSENT.name -> absentBgPaint to Color.rgb(153, 27, 27)
                    AttendanceStatus.LEAVE.name -> leaveBgPaint to Color.rgb(146, 64, 14)
                    else -> pendingBgPaint to Color.rgb(55, 65, 81)
                }
                val pillRect = RectF(x + 3f, y + 5f, x + colWidths[5] - 4f, y + rowH - 5f)
                canvas.drawRoundRect(pillRect, 5f, 5f, pillBg)
                val statusPaint = TextPaint(boldBodyPaint).apply { textSize = 7.9f; color = pillTextColor }
                drawWrappedText(
                    canvas,
                    row.statusHindiLabel,
                    statusPaint,
                    pillRect.left + 2f,
                    pillRect.top + 3.5f,
                    (pillRect.width() - 4f).toInt(),
                    Layout.Alignment.ALIGN_CENTER
                )
                x += colWidths[5]

                // Col 6: Marked By
                val markerLabel = row.markedByName.ifBlank { "-" }
                drawWrappedText(canvas, markerLabel, mutedPaint, x + 3f, y + 5f, (colWidths[6] - 6f).toInt())

                y += rowH
            }
        }

        // Summary + Signature Block
        if (y + 72f > pageHeight - 36f) {
            startNextPage()
        }
        y += 10f
        canvas.drawRect(margin, y, pageWidth - margin, y + 24f, lightBgPaint)
        canvas.drawRect(margin, y, pageWidth - margin, y + 24f, borderPaint)
        drawWrappedText(
            canvas,
            "सारांश (Summary):  कुल: ${report.totalCount}  |  उपस्थित (P): ${report.presentCount}  |  अनुपस्थित (A): ${report.absentCount}  |  अवकाश (L): ${report.leaveCount}  |  अपूर्ण: ${report.notMarkedCount}",
            boldBodyPaint,
            margin + 8f,
            y + 6f,
            (contentWidth - 16f).toInt()
        )
        y += 44f

        val halfW = (contentWidth / 2f).toInt()
        drawWrappedText(
            canvas,
            "कक्षा शिक्षक हस्ताक्षर (Class Teacher) ________________",
            boldBodyPaint,
            margin,
            y,
            halfW,
            Layout.Alignment.ALIGN_NORMAL
        )
        drawWrappedText(
            canvas,
            "प्राचार्य हस्ताक्षर (Principal) ________________",
            boldBodyPaint,
            margin + halfW,
            y,
            halfW,
            Layout.Alignment.ALIGN_OPPOSITE
        )

        drawPageFooter()
        pdf.finishPage(page)

        val fileName = "${report.fileSlug}.pdf"
        val outFile = File(exportsDir(context), fileName)
        outFile.outputStream().use { pdf.writeTo(it) }
        pdf.close()

        ExportedArtifact(outFile, "application/pdf", fileName)
    }

    fun generatePrintableAttendanceHtml(
        context: Context,
        report: PrintableAttendanceReportData
    ): Result<ExportedArtifact> = runCatching {
        val html = AttendancePrintReportHelper.buildPrintableHtml(report)
        val fileName = "${report.fileSlug}.html"
        val outFile = File(exportsDir(context), fileName)
        outFile.writeText(html, Charsets.UTF_8)
        ExportedArtifact(outFile, "text/html", fileName)
    }

    fun generatePrintableAttendanceCsv(
        context: Context,
        report: PrintableAttendanceReportData
    ): Result<ExportedArtifact> = runCatching {
        val csv = AttendancePrintReportHelper.buildCsv(report)
        val fileName = "${report.fileSlug}.csv"
        val outFile = File(exportsDir(context), fileName)
        outFile.writeText(csv, Charsets.UTF_8)
        ExportedArtifact(outFile, "text/csv", fileName)
    }

    /**
     * Launches Android's native system Print Dialog using [PrintManager] so the user can
     * print directly to any connected/wireless printer or Save as PDF.
     */
    fun printPdfArtifact(
        context: Context,
        artifact: ExportedArtifact,
        jobName: String
    ): Result<Unit> = runCatching {
        val activity = context.findActivity()
        if (activity == null) {
            ExportManager.openPdfPreview(context, artifact)
            return@runCatching
        }
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: error("Android Print सेवा उपलब्ध नहीं है।")
        val adapter = PdfFilePrintDocumentAdapter(artifact.file, artifact.displayName)
        val attributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()
        printManager.print(jobName, adapter, attributes)
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        left: Float,
        top: Float,
        width: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ) {
        val safeWidth = width.coerceAtLeast(10)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, safeWidth)
            .setAlignment(align)
            .setLineSpacing(0f, 1.05f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(left, top)
        layout.draw(canvas)
        canvas.restore()
    }

    private class PdfFilePrintDocumentAdapter(
        private val pdfFile: File,
        private val documentName: String
    ) : PrintDocumentAdapter() {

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
            val info = PrintDocumentInfo.Builder(documentName)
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
            if (cancellationSignal?.isCanceled == true) {
                callback?.onWriteCancelled()
                return
            }
            if (destination == null || !pdfFile.exists()) {
                callback?.onWriteFailed("PDF फ़ाइल प्रिंट करने के लिए उपलब्ध नहीं है।")
                return
            }
            try {
                FileInputStream(pdfFile).use { input ->
                    FileOutputStream(destination.fileDescriptor).use { output ->
                        val buffer = ByteArray(8192)
                        var bytesRead = input.read(buffer)
                        while (bytesRead >= 0) {
                            if (cancellationSignal?.isCanceled == true) {
                                callback?.onWriteCancelled()
                                return
                            }
                            output.write(buffer, 0, bytesRead)
                            bytesRead = input.read(buffer)
                        }
                    }
                }
                callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (t: Throwable) {
                callback?.onWriteFailed(t.localizedMessage ?: "प्रिंटिंग त्रुटि")
            }
        }
    }
}
