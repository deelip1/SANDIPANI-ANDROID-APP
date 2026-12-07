package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.SCHOOL_ADDRESS_HI
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.data.model.lessonPlanClassSortOrder
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Exports clean, printable A4 Landscape PDF (single-view or multi-page All Assigned Classes
 * with official school logo & address) and Excel (.xlsx) workbooks for Class-Section, Teacher,
 * or Complete School timetables.
 */
object TimetableExportHelper {

    // A4 Landscape in PostScript points (72 dpi)
    private const val PAGE_W = 842
    private const val PAGE_H = 595

    fun generateTimetablePdf(
        context: Context,
        schoolName: String,
        titleSubtitle: String,
        config: TimetableConfig,
        entries: List<TimetableEntry>,
        showClassInCell: Boolean = false
    ): Result<ExportedArtifact> = runCatching {
        val doc = PdfDocument()
        val logoBmp = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
        }.getOrNull()

        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
        val page = doc.startPage(pageInfo)
        drawTimetablePage(
            canvas = page.canvas,
            logoBmp = logoBmp,
            schoolName = schoolName,
            titleSubtitle = titleSubtitle,
            config = config,
            entries = entries,
            showClassInCell = showClassInCell,
            pageLabel = "Page 1 / 1"
        )
        doc.finishPage(page)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTitle = titleSubtitle.replace(Regex("[^A-Za-z0-9_-]"), "_").take(28)
        val fileName = "Timetable_${safeTitle}_${System.currentTimeMillis()}.pdf"
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()

        ExportedArtifact(file = outFile, displayName = fileName, mimeType = "application/pdf")
    }

    data class TimetablePdfPageSpec(
        val pageNumber: Int,
        val totalPages: Int,
        val titleSubtitle: String,
        val entries: List<TimetableEntry>,
        val showClassInCell: Boolean
    )

    /**
     * Pure-Kotlin page planner for multi-page All Assigned Classes Timetable PDF exports.
     */
    fun buildMultiClassPdfPages(
        allEntries: List<TimetableEntry>,
        classSections: List<ClassSectionKey>,
        teacherMasterEntries: List<TimetableEntry> = emptyList(),
        teacherMasterTitle: String? = null
    ): List<TimetablePdfPageSpec> {
        val resolvedSections = classSections
            .distinct()
            .ifEmpty {
                allEntries
                    .filter { it.className.isNotBlank() }
                    .map { ClassSectionKey(it.className, it.section.ifBlank { "A" }) }
                    .distinct()
            }
            .sortedWith(
                compareBy<ClassSectionKey> { lessonPlanClassSortOrder(it.normalizedClass) }
                    .thenBy { it.normalizedClass }
                    .thenBy { it.normalizedSection }
            )

        val includeTeacherPage = teacherMasterEntries.isNotEmpty() && !teacherMasterTitle.isNullOrBlank()
        val totalPages = resolvedSections.size + (if (includeTeacherPage) 1 else 0)
        if (totalPages == 0) return emptyList()

        val pages = mutableListOf<TimetablePdfPageSpec>()
        var pageNum = 1
        if (includeTeacherPage) {
            pages += TimetablePdfPageSpec(
                pageNumber = pageNum++,
                totalPages = totalPages,
                titleSubtitle = "${teacherMasterTitle.orEmpty()} (मेरा मास्टर शेड्यूल)",
                entries = teacherMasterEntries,
                showClassInCell = true
            )
        }
        resolvedSections.forEach { key ->
            val sectionEntries = allEntries.filter { key.matches(it.className, it.section) }
            pages += TimetablePdfPageSpec(
                pageNumber = pageNum++,
                totalPages = totalPages,
                titleSubtitle = "कक्षा ${key.displayKey} (Class ${key.displayKey})",
                entries = sectionEntries,
                showClassInCell = false
            )
        }
        return pages
    }

    /**
     * Generates a multi-page A4 Landscape PDF containing one clean page per assigned Class-Section
     * (plus an optional leading Teacher Master Schedule page if [teacherMasterEntries] is non-empty).
     */
    fun generateMultiClassTimetablePdf(
        context: Context,
        schoolName: String,
        config: TimetableConfig,
        allEntries: List<TimetableEntry>,
        classSections: List<ClassSectionKey>,
        titlePrefix: String = "All_Assigned_Classes",
        teacherMasterEntries: List<TimetableEntry> = emptyList(),
        teacherMasterTitle: String? = null
    ): Result<ExportedArtifact> = runCatching {
        val pageSpecs = buildMultiClassPdfPages(
            allEntries = allEntries,
            classSections = classSections,
            teacherMasterEntries = teacherMasterEntries,
            teacherMasterTitle = teacherMasterTitle
        )
        require(pageSpecs.isNotEmpty()) {
            "PDF बनाने के लिए कोई कक्षा समय-सारिणी उपलब्ध नहीं है।"
        }

        val doc = PdfDocument()
        val logoBmp = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
        }.getOrNull()

        pageSpecs.forEach { spec ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, spec.pageNumber).create()
            val page = doc.startPage(pageInfo)
            drawTimetablePage(
                canvas = page.canvas,
                logoBmp = logoBmp,
                schoolName = schoolName,
                titleSubtitle = spec.titleSubtitle,
                config = config,
                entries = spec.entries,
                showClassInCell = spec.showClassInCell,
                pageLabel = "Page ${spec.pageNumber} / ${spec.totalPages}"
            )
            doc.finishPage(page)
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTitle = titlePrefix.replace(Regex("[^A-Za-z0-9_-]"), "_").take(28)
        val fileName = "Timetable_${safeTitle}_${System.currentTimeMillis()}.pdf"
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()

        ExportedArtifact(file = outFile, displayName = fileName, mimeType = "application/pdf")
    }

    fun openPdfInExternalViewer(context: Context, artifact: ExportedArtifact): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", artifact.file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "PDF खोलें (Open Timetable PDF)"))
    }

    private fun drawTimetablePage(
        canvas: Canvas,
        logoBmp: Bitmap?,
        schoolName: String,
        titleSubtitle: String,
        config: TimetableConfig,
        entries: List<TimetableEntry>,
        showClassInCell: Boolean,
        pageLabel: String
    ) {
        val days = config.activeDayEnums
        val periodSlots = TimetableAutoGenerator.computePeriodTimeSlots(config)
        val dateStr = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 45, 108)
            textSize = 14.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 9f
        }
        val headerBg = Paint().apply { color = Color.rgb(30, 58, 138) }
        val headerTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val dayCellBg = Paint().apply { color = Color.rgb(238, 242, 255) }
        val dayTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 58, 138)
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subjectPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 7.4f
            textAlign = Paint.Align.CENTER
        }
        val gridLine = Paint().apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val stripeBg = Paint().apply { color = Color.rgb(248, 250, 252) }

        // Header with single official school logo & address
        if (logoBmp != null) {
            canvas.drawBitmap(logoBmp, null, RectF(28f, 18f, 70f, 60f), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val textX = if (logoBmp != null) 80f else 28f
        canvas.drawText(schoolName.ifBlank { SCHOOL_FULL_NAME_HI }, textX, 31f, titlePaint)
        canvas.drawText(
            "$SCHOOL_ADDRESS_HI • $SCHOOL_FULL_NAME_EN",
            textX, 44f, subPaint
        )
        canvas.drawText(
            "समय सारिणी / Timetable: $titleSubtitle • Session: ${config.academicSession} • ${config.schoolStartTime}–${config.schoolEndTime} • Date: $dateStr",
            textX, 57f, subPaint
        )

        val marginL = 28f
        val marginR = PAGE_W - 28f
        val tableTop = 70f
        val dayColW = 76f
        val availW = (marginR - marginL) - dayColW
        val periodColW = availW / periodSlots.size.coerceAtLeast(1)
        val headerH = 34f
        val rowH = ((PAGE_H - tableTop - headerH - 54f) / days.size.coerceAtLeast(1)).coerceIn(40f, 68f)

        // Header Row
        canvas.drawRect(marginL, tableTop, marginR, tableTop + headerH, headerBg)
        canvas.drawText("Day / दिन", marginL + dayColW / 2f, tableTop + 21f, headerTxt)
        periodSlots.forEachIndexed { idx, slot ->
            val x0 = marginL + dayColW + idx * periodColW
            val cx = x0 + periodColW / 2f
            canvas.drawText("P${slot.periodNumber}", cx, tableTop + 14f, headerTxt)
            val timePaint = Paint(headerTxt).apply {
                textSize = 6.8f
                typeface = Typeface.DEFAULT
            }
            canvas.drawText("${slot.startTime}-${slot.endTime}", cx, tableTop + 26f, timePaint)
            canvas.drawLine(x0, tableTop, x0, tableTop + headerH, gridLine)
        }

        // Day Rows
        days.forEachIndexed { rIdx, day ->
            val y0 = tableTop + headerH + rIdx * rowH
            val y1 = y0 + rowH
            if (rIdx % 2 == 1) {
                canvas.drawRect(marginL + dayColW, y0, marginR, y1, stripeBg)
            }
            canvas.drawRect(marginL, y0, marginL + dayColW, y1, dayCellBg)
            canvas.drawText(day.shortEnglish, marginL + 8f, y0 + rowH / 2f - 2f, dayTxt)
            val hiDayPaint = Paint(detailPaint).apply { textAlign = Paint.Align.LEFT }
            canvas.drawText(day.hindiLabel, marginL + 8f, y0 + rowH / 2f + 10f, hiDayPaint)

            periodSlots.forEachIndexed { cIdx, slot ->
                val x0 = marginL + dayColW + cIdx * periodColW
                val cx = x0 + periodColW / 2f
                val matched = entries.filter { it.dayEnum == day && it.periodNumber == slot.periodNumber }
                if (matched.isEmpty()) {
                    canvas.drawText("—", cx, y0 + rowH / 2f + 3f, detailPaint)
                } else {
                    val primary = matched.first()
                    val line1 = if (showClassInCell) {
                        "Cls ${primary.className}-${primary.section}"
                    } else {
                        primary.subjectName.take(15)
                    }
                    val line2 = if (showClassInCell) {
                        primary.subjectName.take(15)
                    } else {
                        primary.teacherName.take(15)
                    }
                    canvas.drawText(line1, cx, y0 + rowH / 2f - 4f, subjectPaint)
                    canvas.drawText(line2, cx, y0 + rowH / 2f + 8f, detailPaint)
                    if (primary.roomNo.isNotBlank()) {
                        canvas.drawText(primary.roomNo.take(10), cx, y0 + rowH / 2f + 18f, detailPaint)
                    }
                }
                canvas.drawRect(x0, y0, x0 + periodColW, y1, gridLine)
            }
            canvas.drawRect(marginL, y0, marginL + dayColW, y1, gridLine)
        }

        // Footer with Breaks, Page Count & Principal Signature
        val footerY = PAGE_H - 20f
        val footerText = buildString {
            append("Assembly: ${config.assemblyMinutes}m")
            if (config.shortBreakMinutes > 0) append(" | Short Break: ${config.shortBreakMinutes}m after P${config.shortBreakAfterPeriod}")
            if (config.lunchBreakMinutes > 0) append(" | Lunch Break: ${config.lunchBreakMinutes}m after P${config.lunchBreakAfterPeriod}")
            append("  •  $pageLabel")
        }
        canvas.drawText(footerText, marginL, footerY, subPaint)
        val sigPaint = Paint(subPaint).apply {
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("प्राचार्य हस्ताक्षर / Principal Signature", marginR, footerY, sigPaint)
    }

    fun generateTimetableExcel(
        context: Context,
        titleSubtitle: String,
        config: TimetableConfig,
        entries: List<TimetableEntry>
    ): Result<ExportedArtifact> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTitle = titleSubtitle.replace(Regex("[^A-Za-z0-9_-]"), "_").take(28)
        val fileName = "Timetable_${safeTitle}_${System.currentTimeMillis()}.xlsx"
        val outFile = File(dir, fileName)

        val headers = listOf(
            "Day", "Period", "Start Time", "End Time", "Class", "Section",
            "Subject", "Teacher Name", "Teacher ID", "Room No."
        )
        val sorted = entries.sortedWith(
            compareBy<TimetableEntry> { it.dayEnum.sortOrder }
                .thenBy { it.periodNumber }
                .thenBy { it.className.toIntOrNull() ?: 99 }
                .thenBy { it.section }
        )
        val rows = sorted.map { e ->
            listOf(
                e.dayEnum.shortEnglish,
                e.periodNumber.toString(),
                e.startTime,
                e.endTime,
                e.className,
                e.section,
                e.subjectName,
                e.teacherName,
                e.teacherUserId,
                e.roomNo
            )
        }

        writeSimpleXlsx(outFile, "Timetable", headers, rows)
        ExportedArtifact(
            file = outFile,
            displayName = fileName,
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    }

    private fun writeSimpleXlsx(
        file: File,
        sheetName: String,
        headers: List<String>,
        dataRows: List<List<String>>
    ) {
        fun esc(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        fun colLetter(index: Int): String {
            var n = index
            val sb = StringBuilder()
            while (n >= 0) {
                sb.insert(0, ('A' + (n % 26)))
                n = n / 26 - 1
            }
            return sb.toString()
        }

        val allRows = listOf(headers) + dataRows
        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            allRows.forEachIndexed { rIdx, row ->
                val rowNum = rIdx + 1
                append("""<row r="$rowNum">""")
                row.forEachIndexed { cIdx, cell ->
                    val ref = "${colLetter(cIdx)}$rowNum"
                    append("""<c r="$ref" t="inlineStr"><is><t>${esc(cell)}</t></is></c>""")
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        ZipOutputStream(FileOutputStream(file)).use { zos ->
            fun put(path: String, content: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""
            )
            put(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            put(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="${esc(sheetName.take(31))}" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""
            )
            put(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""
            )
            put("xl/worksheets/sheet1.xml", sheetXml)
        }
    }
}
