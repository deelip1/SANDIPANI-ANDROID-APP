package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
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
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.AttendanceBand
import com.example.data.model.LowAttendanceDashboardSummary
import com.example.data.model.NoticeLanguage
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StudentAttendanceAnalysisRow
import com.example.data.model.StudentAttendanceNotice
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates official PDF reports, Excel (.xlsx) workbooks, formal Hindi/English Low Attendance
 * Notices (with official school logo, Principal signature & School Seal block), and honest
 * Print / WhatsApp / SMS sharing intents.
 */
object LowAttendanceExportHelper {

    private const val PAGE_W = 595
    private const val PAGE_H = 842

    /**
     * Exports the filtered Low Attendance Analysis Report to an A4 PDF with official school crest.
     */
    fun generateLowAttendanceReportPdf(
        context: Context,
        schoolName: String,
        academicSession: String,
        rows: List<StudentAttendanceAnalysisRow>,
        summary: LowAttendanceDashboardSummary
    ): Result<ExportedArtifact> = runCatching {
        val doc = PdfDocument()
        val logoBmp = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
        }.getOrNull()

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 45, 108)
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 9.5f
        }
        val headerBg = Paint().apply { color = Color.rgb(30, 58, 138) }
        val headerTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 30, 48)
            textSize = 8.2f
        }
        val redBg = Paint().apply { color = Color.rgb(254, 226, 226) }
        val orangeBg = Paint().apply { color = Color.rgb(255, 237, 213) }
        val stripeBg = Paint().apply { color = Color.rgb(248, 250, 252) }
        val linePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.6f
        }

        val rowsPerPage = 28
        val chunks = rows.chunked(rowsPerPage).ifEmpty { listOf(emptyList()) }
        val dateStr = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())

        chunks.forEachIndexed { pageIdx, chunk ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageIdx + 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            // Header with single official school logo
            if (logoBmp != null) {
                canvas.drawBitmap(logoBmp, null, RectF(28f, 22f, 70f, 64f), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            val textX = if (logoBmp != null) 78f else 28f
            canvas.drawText(schoolName.ifBlank { SCHOOL_FULL_NAME_HI }, textX, 36f, titlePaint)
            canvas.drawText(
                "$SCHOOL_FULL_NAME_EN • Session: $academicSession • Date: $dateStr",
                textX, 50f, subPaint
            )
            canvas.drawText(
                "Low Attendance Analysis Report | Total: ${summary.totalStudents} | <70%: ${summary.below70Count} | 70-79%: ${summary.band70To79Count} | 80-89%: ${summary.band80To89Count} | 90%+: ${summary.above90Count}",
                textX, 63f, subPaint
            )

            var y = 78f
            val cols = floatArrayOf(28f, 54f, 184f, 230f, 274f, 314f, 354f, 394f, 444f, 567f)
            canvas.drawRect(28f, y, 567f, y + 20f, headerBg)
            val headers = listOf("#", "Student Name", "Roll", "Class", "Work", "Pres", "Abs", "Att %", "Notice Status")
            headers.forEachIndexed { i, h ->
                canvas.drawText(h, cols[i] + 3f, y + 13f, headerTxt)
            }
            y += 20f

            chunk.forEachIndexed { idx, row ->
                val rowH = 22f
                val bg = when (row.band) {
                    AttendanceBand.LOW_NOTICE_REQUIRED -> redBg
                    AttendanceBand.SATISFACTORY_WATCH -> orangeBg
                    else -> if (idx % 2 == 1) stripeBg else null
                }
                if (bg != null) canvas.drawRect(28f, y, 567f, y + rowH, bg)
                canvas.drawLine(28f, y + rowH, 567f, y + rowH, linePaint)

                val serial = (pageIdx * rowsPerPage + idx + 1).toString()
                val pctStr = if (row.workingDays > 0) String.format(Locale.US, "%.1f%%", row.attendancePercentage) else "N/A"
                val noticeStr = row.effectiveNoticeStatus?.labelEn ?: "OK"
                val vals = listOf(
                    serial,
                    row.student.name.take(24),
                    row.student.rollNo.ifBlank { row.student.scholarNo }.take(8),
                    "${row.student.className}-${row.student.section}",
                    row.workingDays.toString(),
                    row.presentDays.toString(),
                    row.absentDays.toString(),
                    pctStr,
                    noticeStr.take(20)
                )
                vals.forEachIndexed { i, v ->
                    canvas.drawText(v, cols[i] + 3f, y + 14f, cellPaint)
                }
                y += rowH
            }

            canvas.drawText(
                "Page ${pageIdx + 1} of ${chunks.size} • SVBP Sandipani Vidyalaya, Shajapur (M.P.)",
                28f, PAGE_H - 22f, subPaint
            )
            doc.finishPage(page)
        }

        logoBmp?.recycle()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "Low_Attendance_Report_$stamp.pdf"
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()

        ExportedArtifact(file = outFile, displayName = fileName, mimeType = "application/pdf")
    }

    /**
     * Generates a formal A4 Low Attendance Notice PDF (single or bulk multi-page) containing
     * official school crest (drawn once), notice number, date, student/guardian details,
     * attendance summary box, Hindi/English notice body, and Principal signature & School Seal.
     */
    fun generateNoticesPdf(
        context: Context,
        schoolName: String,
        notices: List<StudentAttendanceNotice>
    ): Result<ExportedArtifact> = runCatching {
        require(notices.isNotEmpty()) { "PDF बनाने के लिए कम से कम एक सूचना चुनें।" }
        val doc = PdfDocument()
        val logoBmp = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
        }.getOrNull()

        notices.forEachIndexed { idx, notice ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, idx + 1).create()
            val page = doc.startPage(pageInfo)
            drawSingleNoticePage(page.canvas, logoBmp, schoolName, notice)
            doc.finishPage(page)
        }

        logoBmp?.recycle()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeTag = if (notices.size == 1) {
            notices.first().studentName.replace(Regex("[^a-zA-Z0-9]+"), "_").take(20).ifBlank { "Notice" }
        } else {
            "Bulk_${notices.size}_Notices"
        }
        val fileName = "Attendance_Notice_${safeTag}_$stamp.pdf"
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()

        ExportedArtifact(file = outFile, displayName = fileName, mimeType = "application/pdf")
    }

    private fun drawSingleNoticePage(
        canvas: Canvas,
        logoBmp: android.graphics.Bitmap?,
        schoolName: String,
        notice: StudentAttendanceNotice
    ) {
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 58, 138)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(RectF(24f, 24f, PAGE_W - 24f, PAGE_H - 24f), 10f, 10f, borderPaint)

        // Single official school logo in top-left of formal letterhead
        if (logoBmp != null) {
            canvas.drawBitmap(logoBmp, null, RectF(38f, 36f, 94f, 92f), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val headerX = if (logoBmp != null) 104f else 40f
        val schoolHiPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 45, 108)
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val schoolEnPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        drawWrappedText(canvas, schoolName.ifBlank { SCHOOL_FULL_NAME_HI }, schoolHiPaint, headerX, 42f, (PAGE_W - headerX - 38f).toInt(), Layout.Alignment.ALIGN_CENTER)
        drawWrappedText(canvas, "$SCHOOL_FULL_NAME_EN • DISE: 23220617504", schoolEnPaint, headerX, 66f, (PAGE_W - headerX - 38f).toInt(), Layout.Alignment.ALIGN_CENTER)
        drawWrappedText(canvas, "Academic Session / शैक्षणिक सत्र: ${notice.academicSession}", schoolEnPaint, headerX, 82f, (PAGE_W - headerX - 38f).toInt(), Layout.Alignment.ALIGN_CENTER)

        val dividerPaint = Paint().apply {
            color = Color.rgb(30, 58, 138)
            strokeWidth = 1.2f
        }
        canvas.drawLine(36f, 104f, PAGE_W - 36f, 104f, dividerPaint)

        // Notice Number & Date strip
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("सूचना क्र. / Notice No.: ${notice.noticeNumber}", 40f, 122f, metaPaint)
        metaPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("दिनांक / Date: ${notice.noticeDateIso}", PAGE_W - 40f, 122f, metaPaint)
        metaPaint.textAlign = Paint.Align.LEFT

        // Formal Heading banner
        val bannerRect = RectF(40f, 134f, PAGE_W - 40f, 174f)
        canvas.drawRoundRect(bannerRect, 6f, 6f, Paint().apply { color = Color.rgb(254, 226, 226) })
        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(153, 27, 27)
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headingText = when (notice.languageEnum) {
            NoticeLanguage.HINDI -> notice.noticeTitleHi.ifBlank { LowAttendanceAnalyticsEngine.DEFAULT_HINDI_HEADING }
            NoticeLanguage.ENGLISH -> notice.noticeTitleEn.ifBlank { LowAttendanceAnalyticsEngine.DEFAULT_ENGLISH_HEADING }
            NoticeLanguage.BILINGUAL -> "${notice.noticeTitleHi.ifBlank { LowAttendanceAnalyticsEngine.DEFAULT_HINDI_HEADING }}\n${notice.noticeTitleEn.ifBlank { LowAttendanceAnalyticsEngine.DEFAULT_ENGLISH_HEADING }}"
        }
        drawWrappedText(canvas, headingText, headingPaint, 48f, 140f, PAGE_W - 96, Layout.Alignment.ALIGN_CENTER)

        // Student & Guardian Details Box
        var y = 188f
        val boxBg = Paint().apply { color = Color.rgb(248, 250, 252) }
        val boxStroke = Paint().apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val detailsRect = RectF(40f, y, PAGE_W - 40f, y + 74f)
        canvas.drawRoundRect(detailsRect, 6f, 6f, boxBg)
        canvas.drawRoundRect(detailsRect, 6f, 6f, boxStroke)

        val infoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 10f
        }
        canvas.drawText("विद्यार्थी का नाम / Student: ${notice.studentName}", 50f, y + 18f, infoPaint)
        canvas.drawText("कक्षा एवं वर्ग / Class & Section: ${notice.className} - ${notice.section}", 335f, y + 18f, infoPaint)
        canvas.drawText("पिता/माता/अभिभावक / Guardian: ${notice.guardianName.ifBlank { "—" }}", 50f, y + 38f, infoPaint)
        canvas.drawText("रोल / स्कॉलर नं.: ${notice.rollNo.ifBlank { notice.scholarNo.ifBlank { "—" } }}", 335f, y + 38f, infoPaint)
        canvas.drawText("संपर्क मोबाइल / Contact: ${notice.guardianMobile.ifBlank { "—" }}", 50f, y + 58f, infoPaint)
        canvas.drawText("स्थिति / Status: ${notice.statusEnum.labelEn}", 335f, y + 58f, infoPaint)

        // Attendance Metrics Table
        y += 86f
        val metricsRect = RectF(40f, y, PAGE_W - 40f, y + 54f)
        canvas.drawRoundRect(metricsRect, 6f, 6f, Paint().apply { color = Color.rgb(255, 247, 237) })
        canvas.drawRoundRect(metricsRect, 6f, 6f, boxStroke)
        val metricLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8.5f
            textAlign = Paint.Align.CENTER
        }
        val metricVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val pctValPaint = Paint(metricVal).apply { color = Color.rgb(185, 28, 28) }
        val pctFormatted = String.format(Locale.US, "%.2f%%", notice.attendancePercentage)
        val reqFormatted = "${notice.requiredThresholdPercent.toInt()}%"
        val items = listOf(
            "कार्य दिवस / Working" to notice.workingDays.toString(),
            "उपस्थित / Present" to notice.presentDays.toString(),
            "अनुपस्थित / Absent" to notice.absentDays.toString(),
            "वर्तमान % / Current" to pctFormatted,
            "न्यूनतम आवश्यक / Min" to reqFormatted
        )
        val cellW = (PAGE_W - 80f) / items.size
        items.forEachIndexed { i, (lbl, v) ->
            val cx = 40f + cellW * i + cellW / 2f
            canvas.drawText(lbl, cx, y + 18f, metricLabel)
            canvas.drawText(v, cx, y + 40f, if (i == 3) pctValPaint else metricVal)
        }

        // Notice Body (Hindi / English / Bilingual)
        y += 72f
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(26, 32, 44)
            textSize = if (notice.languageEnum == NoticeLanguage.BILINGUAL) 10.2f else 11.2f
        }
        val bodyText = when (notice.languageEnum) {
            NoticeLanguage.HINDI -> notice.noticeBodyHi
            NoticeLanguage.ENGLISH -> notice.noticeBodyEn
            NoticeLanguage.BILINGUAL -> "${notice.noticeBodyHi}\n\n──────────────────────────\n\n${notice.noticeBodyEn}"
        }
        drawWrappedText(canvas, bodyText, bodyPaint, 44f, y, PAGE_W - 88, Layout.Alignment.ALIGN_NORMAL)

        // Signature & School Seal Block
        val sigY = PAGE_H - 132f
        canvas.drawLine(44f, sigY, 210f, sigY, boxStroke)
        canvas.drawLine(PAGE_W - 220f, sigY, PAGE_W - 44f, sigY, boxStroke)
        val sigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("विद्यालय मुद्रा / School Seal", 70f, sigY + 16f, sigPaint)
        canvas.drawText("हस्ताक्षर प्राचार्य / Principal Signature", PAGE_W - 216f, sigY + 16f, sigPaint)

        val ackY = PAGE_H - 82f
        val ackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 8.8f
        }
        canvas.drawText("अभिभावक पावती / Parent Acknowledgement: ____________________________  दिनांक / Date: ___________", 44f, ackY, ackPaint)
        if (notice.followUpDateIso.isNotBlank()) {
            canvas.drawText("अगली समीक्षा तिथि / Follow-up Date: ${notice.followUpDateIso}  |  Generated By: ${notice.generatedByName}", 44f, ackY + 20f, ackPaint)
        }
    }

    /**
     * Generates a genuine OOXML Excel workbook (`.xlsx`) with all low-attendance columns.
     */
    fun generateLowAttendanceExcel(
        context: Context,
        schoolName: String,
        academicSession: String,
        rows: List<StudentAttendanceAnalysisRow>
    ): Result<ExportedArtifact> = runCatching {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "Low_Attendance_Analysis_$stamp.xlsx"
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, fileName)

        val sheetRows = buildList<List<String>> {
            add(listOf(schoolName.ifBlank { SCHOOL_FULL_NAME_HI }, "Session: $academicSession", "Low Attendance Analysis"))
            add(
                listOf(
                    "S.No.", "Student Name", "Scholar No.", "Roll No.", "Class", "Section",
                    "Gender", "Father/Guardian", "Mobile", "Working Days", "Present Days",
                    "Absent Days", "Approved Leave", "Not Marked", "Attendance %",
                    "Category", "Notice Status", "Last Notice Date", "Follow-Up Required"
                )
            )
            rows.forEachIndexed { index, r ->
                add(
                    listOf(
                        (index + 1).toString(),
                        r.student.name,
                        r.student.scholarNo,
                        r.student.rollNo,
                        r.student.className,
                        r.student.section,
                        r.student.gender,
                        r.student.fatherName.ifBlank { r.student.motherName },
                        r.student.mobileNumber,
                        r.workingDays.toString(),
                        r.presentDays.toString(),
                        r.absentDays.toString(),
                        r.approvedLeaveDays.toString(),
                        r.unmarkedDays.toString(),
                        if (r.workingDays > 0) String.format(Locale.US, "%.2f", r.attendancePercentage) else "N/A",
                        r.band.labelEn,
                        r.effectiveNoticeStatus?.labelEn ?: "OK",
                        r.latestNotice?.noticeDateIso.orEmpty(),
                        if (r.requiresFollowUp) "YES" else "NO"
                    )
                )
            }
        }

        writeSimpleXlsx(outFile, "LowAttendance", sheetRows)
        ExportedArtifact(
            file = outFile,
            displayName = fileName,
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    }

    fun printPdfArtifact(context: Context, artifact: ExportedArtifact, jobTitle: String): Result<Unit> = runCatching {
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
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    FileInputStream(artifact.file).use { input ->
                        FileOutputStream(destination!!.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.localizedMessage)
                }
            }
        }
        printManager.print(jobTitle, adapter, PrintAttributes.Builder().build())
    }

    fun shareArtifact(context: Context, artifact: ExportedArtifact, subject: String): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", artifact.file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = artifact.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, subject).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    }

    /**
     * Opens WhatsApp with pre-filled verified parent/guardian phone number and notice text.
     * IMPORTANT: Opening WhatsApp does NOT prove delivery — the UI explicitly prompts the user
     * to confirm/update status separately.
     */
    fun openWhatsAppForNotice(
        context: Context,
        phoneRaw: String,
        noticeText: String
    ): Result<Unit> = runCatching {
        val digits = phoneRaw.filter { it.isDigit() }
        val normalizedPhone = when {
            digits.length == 10 -> "91$digits"
            digits.length == 12 && digits.startsWith("91") -> digits
            digits.length > 10 -> digits.takeLast(12)
            else -> ""
        }
        val encoded = URLEncoder.encode(noticeText, "UTF-8")
        val url = if (normalizedPhone.isNotBlank()) {
            "https://wa.me/$normalizedPhone?text=$encoded"
        } else {
            "https://wa.me/?text=$encoded"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openSmsForNotice(
        context: Context,
        phoneRaw: String,
        noticeText: String
    ): Result<Unit> = runCatching {
        val digits = phoneRaw.filter { it.isDigit() }
        val uri = Uri.parse("smsto:$digits")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", noticeText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    internal fun writeSimpleXlsx(outFile: File, sheetName: String, rows: List<List<String>>) {
        fun esc(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

        fun colRef(colIndex: Int): String {
            var n = colIndex + 1
            val sb = StringBuilder()
            while (n > 0) {
                val rem = (n - 1) % 26
                sb.insert(0, ('A'.code + rem).toChar())
                n = (n - 1) / 26
            }
            return sb.toString()
        }

        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            rows.forEachIndexed { rIdx, cols ->
                append("""<row r="${rIdx + 1}">""")
                cols.forEachIndexed { cIdx, value ->
                    val ref = "${colRef(cIdx)}${rIdx + 1}"
                    append("""<c r="$ref" t="inlineStr"><is><t>${esc(value)}</t></is></c>""")
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            fun putEntry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            putEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""
            )
            putEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            putEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="${esc(sheetName.take(30))}" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""
            )
            putEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""
            )
            putEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int,
        align: Layout.Alignment
    ): Float {
        val safeW = width.coerceAtLeast(40)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, safeW)
            .setAlignment(align)
            .setLineSpacing(2f, 1.15f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
    }
}
