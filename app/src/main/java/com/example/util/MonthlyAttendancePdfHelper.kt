package com.example.util

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import com.example.R
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.Student
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class MonthlyPdfExportAction {
    DOWNLOAD_TO_DEVICE,
    SHARE,
    PREVIEW
}

data class MonthlyStudentAttendanceRow(
    val student: Student,
    val rollNo: String,
    val scholarNo: String,
    val dayStatuses: Map<Int, AttendanceStatus>,
    val presentDays: Int,
    val absentDays: Int,
    val leaveDays: Int,
    val markedDays: Int,
    val attendancePercent: Double
)

data class MonthlyPdfReportData(
    val schoolNameHi: String,
    val schoolNameEn: String,
    val academicSession: String,
    val year: Int,
    val monthZeroBased: Int,
    val monthYearIsoPrefix: String,
    val monthDisplayLabel: String,
    val daysInMonth: Int,
    val scopeLabel: String,
    val fileSlug: String,
    val classNameFilter: String?,
    val sectionFilter: String?,
    val generatedByName: String,
    val generatedAtLabel: String,
    val recordedDaysCount: Int,
    val averageAttendancePercent: Double,
    val totalPresentSum: Int,
    val totalAbsentSum: Int,
    val totalLeaveSum: Int,
    val dailySummaries: List<MonthlyAttendanceDayPoint>,
    val classSummaries: List<MonthlyClassSummary>,
    val studentRows: List<MonthlyStudentAttendanceRow>
) {
    val hasAnyAttendanceData: Boolean
        get() = recordedDaysCount > 0

    val totalStudentsCount: Int
        get() = studentRows.size
}

/**
 * Pure-Kotlin monthly attendance aggregator and multi-page A4 Landscape PDF generator.
 * Produces an official school monthly attendance register with 1..31 daily status grid,
 * student-wise monthly totals (P / A / L / %), class-wise breakdown, and signature blocks.
 */
object MonthlyAttendancePdfHelper {

    fun buildMonthlyPdfData(
        schoolNameHi: String,
        schoolNameEn: String = SCHOOL_FULL_NAME_EN,
        academicSession: String = "2026-27",
        year: Int,
        monthZeroBased: Int,
        students: List<Student>,
        attendanceRecords: List<AttendanceRecord>,
        classNameFilter: String? = null,
        sectionFilter: String? = null,
        generatedByName: String = "",
        generatedAtMillis: Long = System.currentTimeMillis()
    ): MonthlyPdfReportData {
        val safeMonth = monthZeroBased.coerceIn(0, 11)
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, safeMonth)
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val prefix = String.format(Locale.US, "%04d-%02d", year, safeMonth + 1)
        val monthLabel = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)
        val generatedAtLabel = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
            .format(Date(generatedAtMillis))

        val normClass = classNameFilter?.trim()?.takeIf { it.isNotBlank() && !it.equals("ALL", ignoreCase = true) }
        val normSection = sectionFilter?.trim()?.takeIf { it.isNotBlank() && !it.equals("ALL", ignoreCase = true) }

        val filteredStudents = students.filter { stu ->
            val clsMatch = normClass == null || stu.className.equals(normClass, ignoreCase = true)
            val secMatch = normSection == null || stu.section.equals(normSection, ignoreCase = true)
            clsMatch && secMatch
        }.sortedWith(
            compareBy<Student>(
                { it.className.toIntOrNull() ?: 999 },
                { it.className.lowercase(Locale.US) },
                { it.section.uppercase(Locale.US) },
                { it.rollNo.toIntOrNull() ?: 999999 },
                { it.rollNo.lowercase(Locale.US) },
                { it.name.lowercase(Locale.US) }
            )
        )

        val filteredMonthRecords = attendanceRecords.filter { rec ->
            val monthMatch = rec.dateIso.startsWith(prefix)
            val clsMatch = normClass == null || rec.className.equals(normClass, ignoreCase = true)
            val secMatch = normSection == null || rec.section.equals(normSection, ignoreCase = true)
            monthMatch && clsMatch && secMatch
        }

        val monthlySummary = MonthlyAttendanceChartHelper.computeMonthlyReport(
            year = year,
            monthZeroBased = safeMonth,
            attendanceRecords = filteredMonthRecords,
            students = filteredStudents
        )

        // Index per-student day-of-month statuses from real AttendanceRecord.entries
        val statusesByStudent = HashMap<String, MutableMap<Int, AttendanceStatus>>()
        filteredMonthRecords.forEach { rec ->
            val dayOfMonth = parseDayOfMonth(rec.dateIso) ?: return@forEach
            if (dayOfMonth !in 1..daysInMonth) return@forEach
            rec.entries.forEach { (studentId, rawStatus) ->
                if (studentId.isBlank()) return@forEach
                val status = AttendanceStatus.safeValueOf(rawStatus)
                statusesByStudent.getOrPut(studentId) { HashMap() }[dayOfMonth] = status
            }
        }

        val studentRows = filteredStudents.map { student ->
            val dayMap = statusesByStudent[student.id]?.toSortedMap() ?: emptyMap()
            var p = 0
            var a = 0
            var l = 0
            dayMap.values.forEach { status ->
                when (status) {
                    AttendanceStatus.PRESENT -> p++
                    AttendanceStatus.ABSENT -> a++
                    AttendanceStatus.LEAVE, AttendanceStatus.APPROVED_LEAVE, AttendanceStatus.SICK -> l++
                }
            }
            val marked = p + a + l
            val pct = if (marked > 0) (p * 100.0) / marked else 0.0
            MonthlyStudentAttendanceRow(
                student = student,
                rollNo = student.rollNo.trim(),
                scholarNo = student.scholarNo.trim(),
                dayStatuses = dayMap,
                presentDays = p,
                absentDays = a,
                leaveDays = l,
                markedDays = marked,
                attendancePercent = pct.coerceIn(0.0, 100.0)
            )
        }

        val scopeLabel = when {
            normClass != null && normSection != null -> "Class $normClass - Section $normSection"
            normClass != null -> "Class $normClass (All Sections)"
            else -> "All Accessible Classes"
        }

        val slugPart = when {
            normClass != null && normSection != null -> "Class_${sanitizeSlug(normClass)}_${sanitizeSlug(normSection)}"
            normClass != null -> "Class_${sanitizeSlug(normClass)}_All"
            else -> "All_Classes"
        }

        return MonthlyPdfReportData(
            schoolNameHi = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI },
            schoolNameEn = schoolNameEn.ifBlank { SCHOOL_FULL_NAME_EN },
            academicSession = academicSession.ifBlank { "2026-27" },
            year = year,
            monthZeroBased = safeMonth,
            monthYearIsoPrefix = prefix,
            monthDisplayLabel = monthLabel,
            daysInMonth = daysInMonth,
            scopeLabel = scopeLabel,
            fileSlug = "Monthly_Attendance_${prefix}_$slugPart",
            classNameFilter = normClass,
            sectionFilter = normSection,
            generatedByName = generatedByName.trim(),
            generatedAtLabel = generatedAtLabel,
            recordedDaysCount = monthlySummary.recordedDaysCount,
            averageAttendancePercent = monthlySummary.averageAttendancePercent,
            totalPresentSum = monthlySummary.totalPresentSum,
            totalAbsentSum = monthlySummary.totalAbsentSum,
            totalLeaveSum = monthlySummary.totalLeaveSum,
            dailySummaries = monthlySummary.dailyPoints.filter { it.hasData },
            classSummaries = monthlySummary.classSummaries,
            studentRows = studentRows
        )
    }

    private fun parseDayOfMonth(dateIso: String): Int? {
        val parts = dateIso.trim().split("-")
        return if (parts.size >= 3) parts[2].take(2).toIntOrNull() else null
    }

    private fun sanitizeSlug(raw: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "All" }

    /**
     * Generates a polished multi-page A4 Landscape PDF document (842 x 595 pt)
     * containing the complete monthly attendance register (Days 1..31), student totals,
     * class/date summary tables, and institutional signature block.
     */
    fun generateMonthlyAttendancePdf(
        context: Context,
        data: MonthlyPdfReportData
    ): Result<ExportedArtifact> = runCatching {
        val pdf = PdfDocument()
        // A4 Landscape (842 x 595 pt) gives spacious room for 1..31 day columns
        val pageWidth = 842
        val pageHeight = 595
        val marginX = 24f
        val marginTop = 20f
        val footerReserved = 36f
        val contentWidth = pageWidth - marginX * 2f

        val primaryPaint = Paint().apply { color = Color.rgb(29, 57, 131); isAntiAlias = true }
        val accentPaint = Paint().apply { color = Color.rgb(217, 119, 6); isAntiAlias = true }
        val kpiBgPaint = Paint().apply { color = Color.rgb(241, 245, 255); isAntiAlias = true }
        val tableHeaderBgPaint = Paint().apply { color = Color.rgb(30, 64, 175); isAntiAlias = true }
        val subHeaderBgPaint = Paint().apply { color = Color.rgb(238, 242, 255); isAntiAlias = true }
        val altRowPaint = Paint().apply { color = Color.rgb(248, 250, 252); isAntiAlias = true }
        val whitePaint = Paint().apply { color = Color.WHITE; isAntiAlias = true }
        val borderPaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
            isAntiAlias = true
        }
        val strongBorderPaint = Paint().apply {
            color = Color.rgb(148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
            isAntiAlias = true
        }

        val bannerTitlePaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bannerSubPaint = TextPaint().apply {
            color = Color.rgb(254, 243, 199)
            textSize = 8.8f
            isAntiAlias = true
        }
        val bannerMetaPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val sectionTitlePaint = TextPaint().apply {
            color = Color.rgb(29, 57, 131)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val tableHeaderTextPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 7.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = TextPaint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 7.4f
            isAntiAlias = true
        }
        val boldBodyPaint = TextPaint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 7.6f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val mutedPaint = TextPaint().apply {
            color = Color.rgb(100, 116, 139)
            textSize = 7.2f
            isAntiAlias = true
        }
        val presentPaint = TextPaint().apply {
            color = Color.rgb(5, 150, 105)
            textSize = 7.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val absentPaint = TextPaint().apply {
            color = Color.rgb(220, 38, 38)
            textSize = 7.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val leavePaint = TextPaint().apply {
            color = Color.rgb(217, 119, 6)
            textSize = 7.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val kpiValuePaint = TextPaint().apply {
            color = Color.rgb(29, 57, 131)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val kpiLabelPaint = TextPaint().apply {
            color = Color.rgb(71, 85, 105)
            textSize = 7.4f
            isAntiAlias = true
        }

        val emblemBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_id_emblem)
        }.getOrNull()

        var pageNumber = 0
        var currentPage: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = 0f

        fun drawFooter(c: Canvas, pageNo: Int) {
            val lineY = pageHeight - 24f
            c.drawLine(marginX, lineY, pageWidth - marginX, lineY, borderPaint)
            val leftNote = "Sardar Vallabhbhai Patel Sandipani Vidyalaya, Shajapur (M.P.) • Monthly Attendance Register (${data.monthDisplayLabel})"
            c.drawText(leftNote, marginX, lineY + 12f, mutedPaint)
            val pageLabel = "Page $pageNo"
            val pw = mutedPaint.measureText(pageLabel)
            c.drawText(pageLabel, pageWidth - marginX - pw, lineY + 12f, mutedPaint)
        }

        fun startNewPage(isFirstPage: Boolean): Float {
            currentPage?.let { prev ->
                canvas?.let { drawFooter(it, pageNumber) }
                pdf.finishPage(prev)
            }
            pageNumber++
            val newPage = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            currentPage = newPage
            val c = newPage.canvas
            canvas = c

            val bannerHeight = if (isFirstPage) 56f else 42f
            val bannerRect = RectF(marginX, marginTop, pageWidth - marginX, marginTop + bannerHeight)
            c.drawRoundRect(bannerRect, 8f, 8f, primaryPaint)
            c.drawRect(marginX, marginTop + bannerHeight - 4f, pageWidth - marginX, marginTop + bannerHeight, accentPaint)

            var textStartX = marginX + 12f
            if (emblemBitmap != null) {
                val logoSize = if (isFirstPage) 40f else 30f
                val logoTop = marginTop + (bannerHeight - 4f - logoSize) / 2f
                val dst = RectF(marginX + 10f, logoTop, marginX + 10f + logoSize, logoTop + logoSize)
                c.drawBitmap(emblemBitmap, null, dst, null)
                textStartX = marginX + 16f + logoSize
            }

            if (isFirstPage) {
                c.drawText(data.schoolNameEn, textStartX, marginTop + 19f, bannerTitlePaint)
                c.drawText(
                    "${data.schoolNameHi}  |  Session: ${data.academicSession}",
                    textStartX,
                    marginTop + 34f,
                    bannerSubPaint
                )
                val metaLine = "MONTHLY ATTENDANCE REGISTER  •  ${data.monthDisplayLabel}  •  ${data.scopeLabel}"
                c.drawText(metaLine, textStartX, marginTop + 47f, bannerMetaPaint)

                val rightTop = "Generated: ${data.generatedAtLabel}"
                val rtW = bannerSubPaint.measureText(rightTop)
                c.drawText(rightTop, pageWidth - marginX - 10f - rtW, marginTop + 20f, bannerSubPaint)
                if (data.generatedByName.isNotBlank()) {
                    val rightSub = "By: ${data.generatedByName.take(28)}"
                    val rsW = bannerSubPaint.measureText(rightSub)
                    c.drawText(rightSub, pageWidth - marginX - 10f - rsW, marginTop + 34f, bannerSubPaint)
                }
            } else {
                c.drawText(
                    "${data.schoolNameEn} — Monthly Attendance Register (${data.monthDisplayLabel})",
                    textStartX,
                    marginTop + 17f,
                    bannerTitlePaint
                )
                c.drawText(
                    "Scope: ${data.scopeLabel}  •  Session: ${data.academicSession}  •  Continued (Page $pageNumber)",
                    textStartX,
                    marginTop + 31f,
                    bannerSubPaint
                )
            }

            return marginTop + bannerHeight + 10f
        }

        // Start Page 1
        y = startNewPage(isFirstPage = true)
        val c1 = canvas!!

        // Executive KPI Strip on Page 1
        val kpiItems = listOf(
            "Total Students" to "${data.totalStudentsCount}",
            "Recorded Working Days" to "${data.recordedDaysCount} / ${data.daysInMonth}",
            "Monthly Avg Attendance" to if (data.hasAnyAttendanceData) String.format(Locale.US, "%.1f%%", data.averageAttendancePercent) else "—",
            "Total Present (P)" to "${data.totalPresentSum}",
            "Total Absent (A)" to "${data.totalAbsentSum}",
            "Total Leave (L)" to "${data.totalLeaveSum}"
        )
        val kpiGap = 6f
        val kpiBoxW = (contentWidth - kpiGap * (kpiItems.size - 1)) / kpiItems.size
        val kpiBoxH = 36f
        kpiItems.forEachIndexed { idx, (label, value) ->
            val left = marginX + idx * (kpiBoxW + kpiGap)
            val rect = RectF(left, y, left + kpiBoxW, y + kpiBoxH)
            c1.drawRoundRect(rect, 6f, 6f, kpiBgPaint)
            c1.drawRoundRect(rect, 6f, 6f, borderPaint)
            c1.drawText(label, left + 8f, y + 13f, kpiLabelPaint)
            val valPaint = when (idx) {
                3 -> TextPaint(kpiValuePaint).apply { color = Color.rgb(5, 150, 105) }
                4 -> TextPaint(kpiValuePaint).apply { color = Color.rgb(220, 38, 38) }
                5 -> TextPaint(kpiValuePaint).apply { color = Color.rgb(217, 119, 6) }
                else -> kpiValuePaint
            }
            c1.drawText(value, left + 8f, y + 29f, valPaint)
        }
        y += kpiBoxH + 10f

        // Legend Line
        c1.drawText(
            "Student-wise Monthly Register (Legend:  P = Present   |   A = Absent   |   L = Leave   |   · = Not Marked)",
            marginX,
            y + 9f,
            sectionTitlePaint
        )
        y += 15f

        // Calculate Register Table Column Widths (total = contentWidth = 794pt)
        val includeClassCol = data.classNameFilter == null || data.sectionFilter == null
        val colSnW = 22f
        val colRollW = 32f
        val colClassW = if (includeClassCol) 40f else 0f
        val colTotalsW = 22f * 3 + 34f // P, A, L, % = 100pt
        val colNameW = if (includeClassCol) 114f else 142f
        val daysAreaW = contentWidth - (colSnW + colRollW + colClassW + colNameW + colTotalsW)
        val dayColW = daysAreaW / data.daysInMonth.coerceAtLeast(28)

        val headerRowH = 18f
        val dataRowH = 15.5f

        fun drawCenteredText(c: Canvas, text: String, colLeft: Float, colWidth: Float, baselineY: Float, paint: TextPaint) {
            val w = paint.measureText(text)
            c.drawText(text, colLeft + (colWidth - w) / 2f, baselineY, paint)
        }

        fun drawRegisterTableHeader(c: Canvas, topY: Float): Float {
            c.drawRect(marginX, topY, pageWidth - marginX, topY + headerRowH, tableHeaderBgPaint)
            val baseY = topY + 12.2f
            var x = marginX
            drawCenteredText(c, "#", x, colSnW, baseY, tableHeaderTextPaint); x += colSnW
            drawCenteredText(c, "Roll", x, colRollW, baseY, tableHeaderTextPaint); x += colRollW
            c.drawText("Student Name", x + 3f, baseY, tableHeaderTextPaint); x += colNameW
            if (includeClassCol) {
                drawCenteredText(c, "Cls", x, colClassW, baseY, tableHeaderTextPaint); x += colClassW
            }
            for (d in 1..data.daysInMonth) {
                drawCenteredText(c, "$d", x, dayColW, baseY, tableHeaderTextPaint)
                x += dayColW
            }
            drawCenteredText(c, "P", x, 22f, baseY, tableHeaderTextPaint); x += 22f
            drawCenteredText(c, "A", x, 22f, baseY, tableHeaderTextPaint); x += 22f
            drawCenteredText(c, "L", x, 22f, baseY, tableHeaderTextPaint); x += 22f
            drawCenteredText(c, "%", x, 34f, baseY, tableHeaderTextPaint)
            return topY + headerRowH
        }

        y = drawRegisterTableHeader(canvas!!, y)

        if (data.studentRows.isEmpty()) {
            val c = canvas!!
            c.drawRect(marginX, y, pageWidth - marginX, y + 26f, altRowPaint)
            c.drawRect(marginX, y, pageWidth - marginX, y + 26f, borderPaint)
            c.drawText(
                "No students found for ${data.scopeLabel}.",
                marginX + 10f,
                y + 16f,
                mutedPaint
            )
            y += 32f
        } else {
            data.studentRows.forEachIndexed { idx, row ->
                if (y + dataRowH > pageHeight - footerReserved) {
                    y = startNewPage(isFirstPage = false)
                    y = drawRegisterTableHeader(canvas!!, y)
                }
                val c = canvas!!
                val bg = if (idx % 2 == 1) altRowPaint else whitePaint
                c.drawRect(marginX, y, pageWidth - marginX, y + dataRowH, bg)
                c.drawLine(marginX, y + dataRowH, pageWidth - marginX, y + dataRowH, borderPaint)

                val baseY = y + 11f
                var x = marginX

                drawCenteredText(c, "${idx + 1}", x, colSnW, baseY, mutedPaint); x += colSnW
                drawCenteredText(c, row.rollNo.ifBlank { "-" }.take(5), x, colRollW, baseY, bodyPaint); x += colRollW

                val trimmedName = ellipsize(row.student.name.ifBlank { "—" }, bodyPaint, colNameW - 6f)
                c.drawText(trimmedName, x + 3f, baseY, boldBodyPaint); x += colNameW

                if (includeClassCol) {
                    val clsSec = "${row.student.className}-${row.student.section}".take(6)
                    drawCenteredText(c, clsSec, x, colClassW, baseY, mutedPaint)
                    x += colClassW
                }

                // Vertical separator before Day 1
                c.drawLine(x, y, x, y + dataRowH, strongBorderPaint)

                for (d in 1..data.daysInMonth) {
                    val st = row.dayStatuses[d]
                    val (code, paint) = when (st) {
                        AttendanceStatus.PRESENT -> "P" to presentPaint
                        AttendanceStatus.ABSENT -> "A" to absentPaint
                        AttendanceStatus.LEAVE -> "L" to leavePaint
                        AttendanceStatus.APPROVED_LEAVE -> "AL" to leavePaint
                        AttendanceStatus.SICK -> "S" to leavePaint
                        null -> "·" to mutedPaint
                    }
                    drawCenteredText(c, code, x, dayColW, baseY, paint)
                    x += dayColW
                    c.drawLine(x, y, x, y + dataRowH, borderPaint)
                }

                // Totals columns
                drawCenteredText(c, "${row.presentDays}", x, 22f, baseY, presentPaint); x += 22f
                drawCenteredText(c, "${row.absentDays}", x, 22f, baseY, absentPaint); x += 22f
                drawCenteredText(c, "${row.leaveDays}", x, 22f, baseY, leavePaint); x += 22f
                val pctStr = if (row.markedDays > 0) String.format(Locale.US, "%.0f%%", row.attendancePercent) else "—"
                val pctPaint = when {
                    row.markedDays == 0 -> mutedPaint
                    row.attendancePercent >= 75.0 -> presentPaint
                    else -> absentPaint
                }
                drawCenteredText(c, pctStr, x, 34f, baseY, pctPaint)

                // Outer vertical frame lines
                c.drawLine(marginX, y, marginX, y + dataRowH, borderPaint)
                c.drawLine(pageWidth - marginX, y, pageWidth - marginX, y + dataRowH, borderPaint)

                y += dataRowH
            }
        }

        // Section B: Class-wise Summary (when multiple classes present) & Date-wise Breakdown
        if (data.classSummaries.size > 1) {
            y += 14f
            if (y + 60f > pageHeight - footerReserved) {
                y = startNewPage(isFirstPage = false)
            }
            var c = canvas!!
            c.drawText("Class-wise Monthly Attendance Summary (${data.monthDisplayLabel})", marginX, y + 10f, sectionTitlePaint)
            y += 16f

            val clsCols = floatArrayOf(120f, 120f, 120f, 120f, 120f)
            val clsHeaders = listOf("Class", "Sessions Marked", "Total Present", "Total Absent", "Average %")
            val tblW = clsCols.sum()

            fun drawClsHeader(cv: Canvas, top: Float): Float {
                cv.drawRect(marginX, top, marginX + tblW, top + 18f, tableHeaderBgPaint)
                var cx = marginX
                clsHeaders.forEachIndexed { i, h ->
                    drawCenteredText(cv, h, cx, clsCols[i], top + 12f, tableHeaderTextPaint)
                    cx += clsCols[i]
                }
                return top + 18f
            }

            y = drawClsHeader(c, y)
            data.classSummaries.forEachIndexed { i, cs ->
                if (y + 16f > pageHeight - footerReserved) {
                    y = startNewPage(isFirstPage = false)
                    c = canvas!!
                    y = drawClsHeader(c, y)
                }
                val bg = if (i % 2 == 1) altRowPaint else whitePaint
                c.drawRect(marginX, y, marginX + tblW, y + 16f, bg)
                c.drawRect(marginX, y, marginX + tblW, y + 16f, borderPaint)
                var cx = marginX
                val vals = listOf(
                    "Class ${cs.className}",
                    "${cs.recordedSessions}",
                    "${cs.totalPresent}",
                    "${cs.totalAbsent}",
                    String.format(Locale.US, "%.1f%%", cs.averagePercent)
                )
                vals.forEachIndexed { idx, v ->
                    val p = when (idx) {
                        2 -> presentPaint
                        3 -> absentPaint
                        4 -> if (cs.averagePercent >= 75.0) presentPaint else absentPaint
                        else -> boldBodyPaint
                    }
                    drawCenteredText(c, v, cx, clsCols[idx], y + 11.2f, p)
                    cx += clsCols[idx]
                }
                y += 16f
            }
        }

        // Date-wise Summary (compact 2-column grid of recorded days in the month)
        if (data.dailySummaries.isNotEmpty()) {
            y += 14f
            if (y + 54f > pageHeight - footerReserved) {
                y = startNewPage(isFirstPage = false)
            }
            var c = canvas!!
            c.drawText("Date-wise Recorded Attendance Summary (${data.recordedDaysCount} Days)", marginX, y + 10f, sectionTitlePaint)
            y += 16f

            val halfW = (contentWidth - 12f) / 2f
            val subCols = floatArrayOf(82f, 64f, 64f, 64f, 64f, halfW - 338f)
            val subHeaders = listOf("Date", "Marked", "Present", "Absent", "Leave", "Att. %")

            fun drawDailyPairHeader(cv: Canvas, top: Float): Float {
                listOf(marginX, marginX + halfW + 12f).forEach { startX ->
                    cv.drawRect(startX, top, startX + halfW, top + 17f, subHeaderBgPaint)
                    cv.drawRect(startX, top, startX + halfW, top + 17f, borderPaint)
                    var cx = startX
                    subHeaders.forEachIndexed { i, h ->
                        drawCenteredText(cv, h, cx, subCols[i], top + 11.5f, boldBodyPaint)
                        cx += subCols[i]
                    }
                }
                return top + 17f
            }

            y = drawDailyPairHeader(c, y)
            val rowsPairs = data.dailySummaries.chunked(2)
            rowsPairs.forEachIndexed { rIdx, pair ->
                if (y + 15.5f > pageHeight - footerReserved) {
                    y = startNewPage(isFirstPage = false)
                    c = canvas!!
                    y = drawDailyPairHeader(c, y)
                }
                val bg = if (rIdx % 2 == 1) altRowPaint else whitePaint
                pair.forEachIndexed { side, pt ->
                    val startX = if (side == 0) marginX else marginX + halfW + 12f
                    c.drawRect(startX, y, startX + halfW, y + 15.5f, bg)
                    c.drawRect(startX, y, startX + halfW, y + 15.5f, borderPaint)
                    var cx = startX
                    val cells = listOf(
                        pt.dateIso,
                        "${pt.totalMarked}",
                        "${pt.presentCount}",
                        "${pt.absentCount}",
                        "${pt.leaveCount}",
                        String.format(Locale.US, "%.1f%%", pt.attendancePercent)
                    )
                    cells.forEachIndexed { ci, txt ->
                        val p = when (ci) {
                            2 -> presentPaint
                            3 -> absentPaint
                            4 -> leavePaint
                            5 -> if (pt.attendancePercent >= 75.0) presentPaint else absentPaint
                            else -> bodyPaint
                        }
                        drawCenteredText(c, txt, cx, subCols[ci], y + 10.8f, p)
                        cx += subCols[ci]
                    }
                }
                y += 15.5f
            }
        }

        // Official Signature Block at the bottom of the final page
        val sigHeight = 46f
        if (y + sigHeight + 12f > pageHeight - footerReserved) {
            y = startNewPage(isFirstPage = false)
        } else {
            y += 18f
        }
        val finalCanvas = canvas!!
        val sigLineY = (y + 26f).coerceAtMost(pageHeight - footerReserved - 16f)
        val sigWidth = 175f

        // Left: Class Teacher / Prepared By
        finalCanvas.drawLine(marginX + 12f, sigLineY, marginX + 12f + sigWidth, sigLineY, strongBorderPaint)
        finalCanvas.drawText("Class Teacher / Prepared By", marginX + 34f, sigLineY + 12f, boldBodyPaint)

        // Center: School Seal / Verification
        val midLeft = (pageWidth - sigWidth) / 2f
        finalCanvas.drawLine(midLeft, sigLineY, midLeft + sigWidth, sigLineY, strongBorderPaint)
        finalCanvas.drawText("Verified By (Attendance In-Charge)", midLeft + 18f, sigLineY + 12f, boldBodyPaint)

        // Right: Principal Signature
        val rightLeft = pageWidth - marginX - 12f - sigWidth
        finalCanvas.drawLine(rightLeft, sigLineY, rightLeft + sigWidth, sigLineY, strongBorderPaint)
        finalCanvas.drawText("Principal Signature & Seal", rightLeft + 34f, sigLineY + 12f, boldBodyPaint)

        currentPage?.let { prev ->
            drawFooter(finalCanvas, pageNumber)
            pdf.finishPage(prev)
        }

        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "${data.fileSlug}.pdf"
        val outFile = File(exportsDir, fileName)
        outFile.outputStream().use { pdf.writeTo(it) }
        pdf.close()

        ExportedArtifact(
            file = outFile,
            mimeType = "application/pdf",
            displayName = fileName
        )
    }

    private fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }
}
