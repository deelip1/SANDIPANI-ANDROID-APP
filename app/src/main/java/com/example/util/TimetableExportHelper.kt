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
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.DailyTeacherAttendanceRecord
import com.example.data.model.SCHOOL_ADDRESS_HI
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.TeacherArrangement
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

    private fun resolveDevanagariTypeface(context: Context, bold: Boolean): Typeface {
        val base = runCatching {
            ResourcesCompat.getFont(context, R.font.noto_sans_devanagari)
        }.getOrNull() ?: Typeface.DEFAULT
        return if (bold) Typeface.create(base, Typeface.BOLD) else base
    }

    /**
     * Generates a single-page Landscape A4 PDF matching the official SVBP SANDIPANI HSS SHAJAPUR
     * Master Timetable layout: Editable Header + Effective Date, Rows = Classes (6A–8D),
     * Vertical Rotated PRAYER & LUNCH TIME columns, P1–P6 + P7 (दक्षता), Teacher (Subject) +
     * weekly activity tags, 0-Clash audit summary, and Principal Signature footer.
     */
    fun generateMasterGridLandscapePdf(
        context: Context,
        config: TimetableConfig,
        entries: List<TimetableEntry>
    ): Result<ExportedArtifact> = runCatching {
        val masterDay = config.activeDayEnums.firstOrNull() ?: SchoolDayOfWeek.MONDAY
        val dayEntries = entries.filter { it.dayEnum == masterDay }.ifEmpty { entries }
        val classRows = dayEntries
            .map { it.className.trim() to it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }
            .distinct()
            .sortedWith(
                compareBy<Pair<String, String>> { lessonPlanClassSortOrder(it.first) }
                    .thenBy { it.first }
                    .thenBy { it.second }
            )
            .ifEmpty { SandipaniMasterTimetableSeed.DEFAULT_CLASSES_6_TO_8 }

        val periodSlots = TimetableAutoGenerator.computePeriodTimeSlots(config)
        val clashSummary = TimetableAutoGenerator.validateFixedMasterGridClashes(entries, config)
        val boldFont = resolveDevanagariTypeface(context, bold = true)
        val regFont = resolveDevanagariTypeface(context, bold = false)

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val logoBmp = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
        }.getOrNull()

        val marginL = 18f
        val marginR = PAGE_W - 18f
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 45, 108)
            textSize = 14f
            typeface = boldFont
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 8.2f
            typeface = regFont
            textAlign = Paint.Align.CENTER
        }
        val headerBg = Paint().apply { color = Color.rgb(30, 58, 138) }
        val breakBg = Paint().apply { color = Color.rgb(254, 243, 199) }
        val dakshataBg = Paint().apply { color = Color.rgb(236, 253, 245) }
        val classBg = Paint().apply { color = Color.rgb(238, 242, 255) }
        val stripeBg = Paint().apply { color = Color.rgb(248, 250, 252) }
        val borderPaint = Paint().apply {
            color = Color.rgb(148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val hdrTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.8f
            typeface = boldFont
            textAlign = Paint.Align.CENTER
        }
        val hdrTimeTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(219, 234, 254)
            textSize = 6.5f
            typeface = regFont
            textAlign = Paint.Align.CENTER
        }
        val classTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 58, 138)
            textSize = 8.5f
            typeface = boldFont
            textAlign = Paint.Align.CENTER
        }
        val cellTeacherTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 6.6f
            typeface = boldFont
            textAlign = Paint.Align.CENTER
        }
        val cellSubjTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 6.0f
            typeface = regFont
            textAlign = Paint.Align.CENTER
        }
        val cellTagTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 83, 9)
            textSize = 5.4f
            typeface = boldFont
            textAlign = Paint.Align.CENTER
        }
        val verticalBreakTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(146, 64, 14)
            textSize = 8.2f
            typeface = boldFont
            textAlign = Paint.Align.CENTER
        }

        // Top Header Banner
        if (logoBmp != null) {
            canvas.drawBitmap(logoBmp, null, RectF(marginL, 10f, marginL + 34f, 44f), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val headerTitle = config.headerTitle.ifBlank { SandipaniMasterTimetableSeed.DEFAULT_HEADER_TITLE }
        canvas.drawText(headerTitle, PAGE_W / 2f, 25f, titlePaint)
        val effDate = config.effectiveDate.ifBlank { SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date()) }
        val modeLabel = if (config.fixedSixDayMode) "Fixed 6-Day Master Timetable (Mon–Sat)" else "School Master Timetable"
        canvas.drawText(
            "$modeLabel  •  Effective Date: $effDate  •  Session: ${config.academicSession}  •  ${clashSummary.statusBarText}",
            PAGE_W / 2f,
            39f,
            subPaint
        )

        val tableTop = 48f
        val footerAreaH = 26f
        val headerH = 28f
        val totalTableH = PAGE_H - tableTop - footerAreaH
        val bodyH = totalTableH - headerH
        val rowH = (bodyH / classRows.size.coerceAtLeast(1)).coerceIn(22f, 40f)
        val actualTableBottom = tableTop + headerH + rowH * classRows.size

        // Compute horizontal column widths: Class | Prayer | P1..P3 | Lunch | P4..P6 | P7
        val classColW = 36f
        val prayerColW = 24f
        val lunchAfter = config.lunchBreakAfterPeriod.coerceIn(1, (periodSlots.size - 1).coerceAtLeast(1))
        val showLunch = config.lunchBreakMinutes > 0 || config.lunchLabel.isNotBlank()
        val lunchColW = if (showLunch) 24f else 0f
        val fixedP = config.fixedSchoolWidePeriod
        val hasFixedLast = fixedP > 0 && periodSlots.any { it.periodNumber == fixedP }
        val fixedPeriodColW = if (hasFixedLast) 56f else 0f
        val regularPeriodCount = (periodSlots.size - if (hasFixedLast) 1 else 0).coerceAtLeast(1)
        val remainingW = (marginR - marginL) - classColW - prayerColW - lunchColW - fixedPeriodColW
        val regularPeriodW = remainingW / regularPeriodCount

        // Draw Table Header
        canvas.drawRect(marginL, tableTop, marginR, tableTop + headerH, headerBg)
        var curX = marginL
        canvas.drawText("Class", curX + classColW / 2f, tableTop + 17f, hdrTxt)
        canvas.drawRect(curX, tableTop, curX + classColW, tableTop + headerH, borderPaint)
        curX += classColW

        // Prayer Header + Full Vertical Spanned Column
        val prayerX = curX
        canvas.drawRect(prayerX, tableTop, prayerX + prayerColW, actualTableBottom, breakBg)
        canvas.drawRect(prayerX, tableTop, prayerX + prayerColW, actualTableBottom, borderPaint)
        canvas.save()
        canvas.rotate(-90f, prayerX + prayerColW / 2f, tableTop + (actualTableBottom - tableTop) / 2f)
        canvas.drawText(
            "${config.prayerLabel.ifBlank { "PRAYER" }}  (${config.prayerStartTime} – ${config.prayerEndTime})",
            prayerX + prayerColW / 2f,
            tableTop + (actualTableBottom - tableTop) / 2f + 3f,
            verticalBreakTxt
        )
        canvas.restore()
        curX += prayerColW

        // Map each period's X start & width
        data class ColPos(val periodNumber: Int, val x: Float, val w: Float, val isFixedSchoolWide: Boolean)
        val periodCols = mutableListOf<ColPos>()
        var lunchX = -1f

        periodSlots.forEach { slot ->
            val isFixed = hasFixedLast && slot.periodNumber == fixedP
            val w = if (isFixed) fixedPeriodColW else regularPeriodW
            periodCols += ColPos(slot.periodNumber, curX, w, isFixed)

            val cx = curX + w / 2f
            canvas.drawText(
                if (isFixed) "P${slot.periodNumber} (${config.fixedSchoolWideLabel})" else "P${slot.periodNumber}",
                cx,
                tableTop + 12f,
                hdrTxt
            )
            canvas.drawText("${slot.startTime}-${slot.endTime}", cx, tableTop + 23f, hdrTimeTxt)
            canvas.drawRect(curX, tableTop, curX + w, tableTop + headerH, borderPaint)
            curX += w

            if (showLunch && slot.periodNumber == lunchAfter) {
                lunchX = curX
                canvas.drawRect(lunchX, tableTop, lunchX + lunchColW, actualTableBottom, breakBg)
                canvas.drawRect(lunchX, tableTop, lunchX + lunchColW, actualTableBottom, borderPaint)
                canvas.save()
                canvas.rotate(-90f, lunchX + lunchColW / 2f, tableTop + (actualTableBottom - tableTop) / 2f)
                canvas.drawText(
                    "${config.lunchLabel.ifBlank { "LUNCH TIME" }}  (${config.lunchStartTime} – ${config.lunchEndTime})",
                    lunchX + lunchColW / 2f,
                    tableTop + (actualTableBottom - tableTop) / 2f + 3f,
                    verticalBreakTxt
                )
                canvas.restore()
                curX += lunchColW
            }
        }

        // Draw Class Rows
        classRows.forEachIndexed { rIdx, (cls, sec) ->
            val y0 = tableTop + headerH + rIdx * rowH
            val y1 = y0 + rowH
            val label = "$cls$sec"

            // Class Cell
            canvas.drawRect(marginL, y0, marginL + classColW, y1, classBg)
            canvas.drawText(label, marginL + classColW / 2f, y0 + rowH / 2f + 3f, classTxt)
            canvas.drawRect(marginL, y0, marginL + classColW, y1, borderPaint)

            // Period Cells
            periodCols.forEach { col ->
                val bg = when {
                    col.isFixedSchoolWide -> dakshataBg
                    rIdx % 2 == 1 -> stripeBg
                    else -> null
                }
                if (bg != null) {
                    canvas.drawRect(col.x, y0, col.x + col.w, y1, bg)
                }
                val cell = dayEntries.firstOrNull {
                    it.className.trim().equals(cls, true) &&
                        it.section.trim().ifBlank { "A" }.equals(sec, true) &&
                        it.periodNumber == col.periodNumber
                }
                val cx = col.x + col.w / 2f
                if (col.isFixedSchoolWide) {
                    val fixedTxt = cell?.subjectName?.ifBlank { config.fixedSchoolWideLabel } ?: config.fixedSchoolWideLabel
                    canvas.drawText(fixedTxt.take(12), cx, y0 + rowH / 2f + 2.5f, cellTeacherTxt)
                } else if (cell != null) {
                    val hasTags = cell.activityTags.isNotBlank()
                    val tName = cell.teacherName.take(22)
                    val sName = "(${cell.subjectName.take(18)})"
                    if (hasTags) {
                        canvas.drawText(tName, cx, y0 + rowH * 0.34f, cellTeacherTxt)
                        canvas.drawText(sName, cx, y0 + rowH * 0.62f, cellSubjTxt)
                        canvas.drawText(cell.activityTags.take(24), cx, y0 + rowH * 0.88f, cellTagTxt)
                    } else {
                        canvas.drawText(tName, cx, y0 + rowH * 0.44f, cellTeacherTxt)
                        canvas.drawText(sName, cx, y0 + rowH * 0.78f, cellSubjTxt)
                    }
                } else {
                    canvas.drawText("—", cx, y0 + rowH / 2f + 2f, cellSubjTxt)
                }
                canvas.drawRect(col.x, y0, col.x + col.w, y1, borderPaint)
            }
        }

        // Footer
        val footerY = PAGE_H - 9f
        val leftFooter = Paint(subPaint).apply { textAlign = Paint.Align.LEFT }
        val rightFooter = Paint(subPaint).apply {
            textAlign = Paint.Align.RIGHT
            typeface = boldFont
            color = Color.rgb(18, 45, 108)
        }
        canvas.drawText(
            "$SCHOOL_FULL_NAME_HI • $SCHOOL_ADDRESS_HI • Classes: ${classRows.size}",
            marginL,
            footerY,
            leftFooter
        )
        canvas.drawText(
            "प्राचार्य हस्ताक्षर / Principal Signature  ______________________",
            marginR,
            footerY,
            rightFooter
        )

        doc.finishPage(page)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "SVBP_Master_Timetable_6Day_${System.currentTimeMillis()}.pdf"
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()

        ExportedArtifact(file = outFile, displayName = fileName, mimeType = "application/pdf")
    }

    /**
     * Generates a printable A4 Portrait Daily Proxy / Arrangement Slip PDF for the Staffroom Notice Board.
     */
    fun generateDailyArrangementSlipPdf(
        context: Context,
        schoolName: String,
        dateIso: String,
        dayOfWeek: SchoolDayOfWeek,
        absentTeachers: List<DailyTeacherAttendanceRecord>,
        arrangements: List<TeacherArrangement>
    ): Result<ExportedArtifact> = runCatching {
        val portraitW = 595
        val portraitH = 842
        val boldFont = resolveDevanagariTypeface(context, bold = true)
        val regFont = resolveDevanagariTypeface(context, bold = false)

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(portraitW, portraitH, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val marginL = 28f
        val marginR = portraitW - 28f
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 45, 108)
            textSize = 14f
            typeface = boldFont
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 9f
            typeface = regFont
            textAlign = Paint.Align.CENTER
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 58, 138)
            textSize = 10.5f
            typeface = boldFont
        }
        val hdrBg = Paint().apply { color = Color.rgb(30, 58, 138) }
        val hdrTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = boldFont
        }
        val cellTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8.5f
            typeface = regFont
        }
        val borderPaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val stripeBg = Paint().apply { color = Color.rgb(248, 250, 252) }

        var y = 38f
        canvas.drawText(schoolName.ifBlank { SandipaniMasterTimetableSeed.DEFAULT_HEADER_TITLE }, portraitW / 2f, y, titlePaint)
        y += 16f
        canvas.drawText(
            "दैनिक प्रॉक्सी / शिक्षक अरेंजमेंट स्लिप (DAILY ARRANGEMENT SLIP)",
            portraitW / 2f,
            y,
            Paint(sectionPaint).apply { textAlign = Paint.Align.CENTER }
        )
        y += 14f
        canvas.drawText(
            "दिनांक / Date: $dateIso (${dayOfWeek.hindiLabel} / ${dayOfWeek.shortEnglish})  •  अनुपस्थित शिक्षक: ${absentTeachers.size}  •  अरेंजमेंट: ${arrangements.size}",
            portraitW / 2f,
            y,
            subPaint
        )
        y += 20f

        // Absent Teachers summary line
        if (absentTeachers.isNotEmpty()) {
            canvas.drawText("अनुपस्थित / अवकाश पर शिक्षक (Absent / On Leave Teachers):", marginL, y, sectionPaint)
            y += 14f
            val namesLine = absentTeachers.joinToString(", ") { "${it.teacherName} (${it.statusEnum.englishLabel})" }
            val chunked = namesLine.chunked(78)
            chunked.take(4).forEach { chunk ->
                canvas.drawText(chunk, marginL, y, cellTxt)
                y += 13f
            }
            y += 8f
        }

        // Arrangement Table
        canvas.drawText("पीरियड-वार अरेंजमेंट सूची (Period-wise Proxy Assignment):", marginL, y, sectionPaint)
        y += 10f

        val colWidths = floatArrayOf(46f, 58f, 92f, 130f, 138f, 75f)
        val colTitles = listOf("Period", "Class", "Subject", "Absent Teacher", "Proxy Teacher", "Sign")
        val rowH = 24f

        canvas.drawRect(marginL, y, marginR, y + rowH, hdrBg)
        var x = marginL
        colTitles.forEachIndexed { idx, title ->
            canvas.drawText(title, x + 5f, y + 15f, hdrTxt)
            canvas.drawRect(x, y, x + colWidths[idx], y + rowH, borderPaint)
            x += colWidths[idx]
        }
        y += rowH

        val sorted = arrangements.sortedWith(compareBy<TeacherArrangement> { it.periodNumber }.thenBy { it.className }.thenBy { it.section })
        if (sorted.isEmpty()) {
            canvas.drawRect(marginL, y, marginR, y + 28f, borderPaint)
            canvas.drawText("आज के लिए कोई प्रॉक्सी अरेंजमेंट दर्ज नहीं है।", marginL + 10f, y + 17f, cellTxt)
            y += 32f
        } else {
            sorted.take(22).forEachIndexed { idx, arr ->
                if (idx % 2 == 1) {
                    canvas.drawRect(marginL, y, marginR, y + rowH, stripeBg)
                }
                val values = listOf(
                    "P${arr.periodNumber}",
                    "${arr.className}${arr.section}",
                    arr.subjectName.take(15),
                    arr.absentTeacherName.take(22),
                    arr.substituteTeacherName.take(22),
                    ""
                )
                var cx = marginL
                values.forEachIndexed { cIdx, v ->
                    canvas.drawText(v, cx + 5f, y + 15f, cellTxt)
                    canvas.drawRect(cx, y, cx + colWidths[cIdx], y + rowH, borderPaint)
                    cx += colWidths[cIdx]
                }
                y += rowH
            }
        }

        val footerY = portraitH - 36f
        canvas.drawText("समय-सारिणी प्रभारी हस्ताक्षर / I/C Timetable", marginL, footerY, cellTxt)
        canvas.drawText(
            "प्राचार्य हस्ताक्षर / Principal Signature",
            marginR,
            footerY,
            Paint(cellTxt).apply {
                textAlign = Paint.Align.RIGHT
                typeface = boldFont
            }
        )

        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "Daily_Arrangement_Slip_${dateIso}_${System.currentTimeMillis()}.pdf"
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()

        ExportedArtifact(file = outFile, displayName = fileName, mimeType = "application/pdf")
    }

    fun exportMasterGridCsvFile(
        context: Context,
        config: TimetableConfig,
        entries: List<TimetableEntry>
    ): Result<ExportedArtifact> = runCatching {
        val csv = SandipaniMasterTimetableSeed.exportMasterGridToCsv(config, entries)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "SVBP_Master_Timetable_${System.currentTimeMillis()}.csv"
        val outFile = File(dir, fileName)
        outFile.writeText(csv, Charsets.UTF_8)
        ExportedArtifact(file = outFile, displayName = fileName, mimeType = "text/csv")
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
