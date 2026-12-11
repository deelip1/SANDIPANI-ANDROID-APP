package com.example.util

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import com.example.R
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.EduPortalStatus
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.Student
import com.example.data.model.StudentDocument
import com.example.data.model.UdiseStatus
import com.example.data.model.todayDdMmYyyyIst
import java.io.File
import java.util.Locale

/**
 * Generates official A4 Portrait PDF reports for the Principal to share externally
 * (WhatsApp, Gmail, Google Drive, Telegram, etc.) or save to device via Android SAF:
 *
 * 1. **7-Day Weekly Attendance Summary PDF** — school-wide 7-day rolling summary with KPI cards,
 *    daily Present / Absent / Leave / % table, visual attendance progress bars, and Principal signature.
 * 2. **Individual Student Comprehensive Report PDF** — full student profile, photo, parent & contact details,
 *    Government Portal verification (Aadhaar, Samagra, PEN, APAAR, UDISE+, Edu Portal 3.0),
 *    attendance summary KPIs + recent daily attendance log, and Principal/Class Teacher signatures.
 */
object PrincipalPdfReportGenerator {

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    /**
     * Builds the pure-Kotlin sanitized filename for an individual student PDF report.
     */
    fun buildStudentReportFileName(student: Student, dateStamp: String = todayDdMmYyyyIst()): String {
        val safeName = student.name
            .trim()
            .replace(Regex("[^a-zA-Z0-9]+"), "_")
            .trim('_')
            .take(24)
            .ifBlank { "Student" }
        val safeClass = "${student.className}_${student.section}"
            .replace(Regex("[^a-zA-Z0-9_]+"), "")
            .take(12)
        val safeDate = dateStamp.replace(Regex("[^0-9\\-]"), "").take(12)
        return "Student_Report_${safeName}_C${safeClass}_${safeDate}.pdf"
    }

    /**
     * Builds the pure-Kotlin sanitized filename for a 7-day weekly attendance PDF report.
     */
    fun buildWeeklyAttendanceFileName(endDateIso: String): String {
        val cleanEnd = endDateIso.replace(Regex("[^0-9\\-]"), "").ifBlank { "Weekly" }
        return "Weekly_Attendance_Report_${cleanEnd}.pdf"
    }

    // --- 1. 7-DAY WEEKLY ATTENDANCE SUMMARY PDF ---

    fun generateWeeklyAttendanceReportPdf(
        context: Context,
        schoolName: String,
        summary: WeeklyAttendanceSummary
    ): Result<ExportedArtifact> = runCatching {
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 Portrait
        val pageHeight = 842
        val margin = 32f
        val contentWidth = pageWidth - margin * 2

        val primaryPaint = Paint().apply { color = Color.rgb(29, 57, 131); isAntiAlias = true }
        val accentPaint = Paint().apply { color = Color.rgb(217, 119, 6); isAntiAlias = true }
        val lightBgPaint = Paint().apply { color = Color.rgb(241, 245, 255); isAntiAlias = true }
        val altRowPaint = Paint().apply { color = Color.rgb(249, 250, 251); isAntiAlias = true }
        val trackPaint = Paint().apply { color = Color.rgb(229, 231, 235); isAntiAlias = true }
        val greenPaint = Paint().apply { color = Color.rgb(5, 150, 105); isAntiAlias = true }
        val amberPaint = Paint().apply { color = Color.rgb(217, 119, 6); isAntiAlias = true }
        val redPaint = Paint().apply { color = Color.rgb(220, 38, 38); isAntiAlias = true }
        val borderPaint = Paint().apply {
            color = Color.rgb(209, 213, 219)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }

        val titlePaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 14.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subHeaderPaint = TextPaint().apply {
            color = Color.rgb(254, 243, 199)
            textSize = 9.5f
            isAntiAlias = true
        }
        val bodyPaint = TextPaint().apply {
            color = Color.rgb(17, 24, 39)
            textSize = 9.2f
            isAntiAlias = true
        }
        val boldBodyPaint = TextPaint().apply {
            color = Color.rgb(17, 24, 39)
            textSize = 9.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val tableHeaderPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 8.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val canvas = page.canvas
        var y = margin

        // Header banner with school crest
        drawSchoolBanner(
            context = context,
            canvas = canvas,
            margin = margin,
            pageWidth = pageWidth,
            contentWidth = contentWidth,
            y = y,
            schoolName = schoolName,
            subtitleLine = "साप्ताहिक उपस्थिति सारांश रिपोर्ट (7-Day Weekly Attendance Summary)  |  अवधि: ${summary.startDateIso} से ${summary.endDateIso}",
            primaryPaint = primaryPaint,
            accentPaint = accentPaint,
            titlePaint = titlePaint,
            subHeaderPaint = subHeaderPaint
        )
        y += 90f

        // 4 KPI Summary Cards
        val boxW = (contentWidth - 18f) / 4f
        val kpis = listOf(
            Triple("औसत उपस्थिति\nWeekly Avg", formatPct(summary.averageAttendancePercent.toDouble()), Color.rgb(5, 150, 105)),
            Triple("कुल उपस्थित\nTotal Present", "${summary.totalPresent}", Color.rgb(29, 57, 131)),
            Triple("अनुपस्थित/अवकाश\nAbsent + Leave", "${summary.totalAbsent + summary.totalLeave}", Color.rgb(220, 38, 38)),
            Triple("दर्ज दिवस\nRecorded Days", "${summary.markedDaysCount} / 7", Color.rgb(217, 119, 6))
        )
        kpis.forEachIndexed { idx, (label, value, accent) ->
            val left = margin + idx * (boxW + 6f)
            val rect = RectF(left, y, left + boxW, y + 54f)
            canvas.drawRoundRect(rect, 6f, 6f, lightBgPaint)
            canvas.drawRoundRect(rect, 6f, 6f, borderPaint)
            val lPaint = TextPaint(bodyPaint).apply { textSize = 8f; color = Color.rgb(75, 85, 99) }
            val vPaint = TextPaint(boldBodyPaint).apply { textSize = 12f; color = accent }
            drawWrappedText(canvas, label, lPaint, left + 7f, y + 6f, (boxW - 14f).toInt(), maxLines = 2)
            drawWrappedText(canvas, value, vPaint, left + 7f, y + 31f, (boxW - 14f).toInt(), maxLines = 1)
        }
        y += 68f

        // Section Heading
        drawWrappedText(
            canvas,
            "दिवसवार उपस्थिति विवरण एवं प्रगति ग्राफ (Day-by-Day Attendance Breakdown)",
            TextPaint(boldBodyPaint).apply { textSize = 10.5f; color = Color.rgb(29, 57, 131) },
            margin,
            y,
            contentWidth.toInt(),
            maxLines = 1
        )
        y += 18f

        // Table Header
        val cols = floatArrayOf(84f, 52f, 54f, 54f, 48f, 64f, contentWidth - 356f)
        val headers = listOf(
            "दिनांक\nDate",
            "दिन\nDay",
            "उपस्थित\nPresent",
            "अनुपस्थित\nAbsent",
            "अवकाश\nLeave",
            "प्रतिशत\nRate %",
            "दृश्य प्रगति बार\nVisual Attendance Bar"
        )
        canvas.drawRect(margin, y, pageWidth - margin, y + 30f, primaryPaint)
        var hx = margin
        headers.forEachIndexed { i, h ->
            drawWrappedText(canvas, h, tableHeaderPaint, hx + 4f, y + 4f, (cols[i] - 8f).toInt())
            hx += cols[i]
        }
        y += 30f

        // Table Rows
        summary.days.forEachIndexed { idx, day ->
            val rowH = 34f
            if (idx % 2 == 1) {
                canvas.drawRect(margin, y, pageWidth - margin, y + rowH, altRowPaint)
            }
            canvas.drawRect(margin, y, pageWidth - margin, y + rowH, borderPaint)

            val rateColor = when {
                !day.isMarked -> Color.rgb(107, 114, 128)
                day.attendancePercent >= 80f -> greenPaint.color
                day.attendancePercent >= 60f -> amberPaint.color
                else -> redPaint.color
            }

            val cells = listOf(
                day.dateIso,
                day.shortDayLabel,
                if (day.isMarked) "${day.presentCount}" else "-",
                if (day.isMarked) "${day.absentCount}" else "-",
                if (day.isMarked) "${day.leaveCount}" else "-",
                if (day.isMarked) formatPct(day.attendancePercent.toDouble()) else "N/A"
            )
            var cx = margin
            cells.forEachIndexed { cIdx, text ->
                val p = if (cIdx == 5) {
                    TextPaint(boldBodyPaint).apply { color = rateColor; textSize = 9.2f }
                } else bodyPaint
                drawWrappedText(canvas, text, p, cx + 4f, y + 10f, (cols[cIdx] - 8f).toInt(), maxLines = 1)
                cx += cols[cIdx]
            }

            // Visual Progress Bar in last column
            val barLeft = cx + 8f
            val barWidth = (cols.last() - 16f).coerceAtLeast(40f)
            val barTop = y + 12f
            val barBottom = y + 22f
            canvas.drawRoundRect(RectF(barLeft, barTop, barLeft + barWidth, barBottom), 4f, 4f, trackPaint)
            if (day.isMarked && day.attendancePercent > 0f) {
                val fillW = (barWidth * (day.attendancePercent / 100f)).coerceIn(4f, barWidth)
                val fillPaint = Paint().apply { color = rateColor; isAntiAlias = true }
                canvas.drawRoundRect(RectF(barLeft, barTop, barLeft + fillW, barBottom), 4f, 4f, fillPaint)
            }
            y += rowH
        }

        // Highlights Box
        y += 18f
        val bestDay = summary.peakDay
        val lowestDay = summary.days.filter { it.isMarked }.minByOrNull { it.attendancePercent }
        val maxEnrolled = summary.days.maxOfOrNull { it.totalStudents } ?: 0
        val bestDayText = bestDay?.let {
            "${it.shortDayLabel} (${it.dateIso}) — ${formatPct(it.attendancePercent.toDouble())} (${it.presentCount} उपस्थित)"
        } ?: "कोई रिकॉर्ड उपलब्ध नहीं"
        val lowDayText = lowestDay?.let {
            "${it.shortDayLabel} (${it.dateIso}) — ${formatPct(it.attendancePercent.toDouble())} (${it.absentCount} अनुपस्थित)"
        } ?: "कोई रिकॉर्ड उपलब्ध नहीं"

        val noteRect = RectF(margin, y, pageWidth - margin, y + 66f)
        canvas.drawRoundRect(noteRect, 8f, 8f, lightBgPaint)
        canvas.drawRoundRect(noteRect, 8f, 8f, borderPaint)
        drawWrappedText(canvas, "साप्ताहिक मुख्य बिंदु (Weekly Highlights)", boldBodyPaint, margin + 10f, y + 8f, (contentWidth - 20f).toInt(), maxLines = 1)
        drawWrappedText(canvas, "• सर्वाधिक उपस्थिति दिवस (Highest Day): $bestDayText", bodyPaint, margin + 10f, y + 26f, (contentWidth - 20f).toInt(), maxLines = 1)
        drawWrappedText(canvas, "• न्यूनतम उपस्थिति दिवस (Lowest Day): $lowDayText", bodyPaint, margin + 10f, y + 44f, (contentWidth - 20f).toInt(), maxLines = 1)
        y += 96f

        // Footer & Signature
        drawWrappedText(
            canvas,
            "रिपोर्ट जनरेट दिनांक: ${todayDdMmYyyyIst()}   |   अधिकतम दर्ज विद्यार्थी: $maxEnrolled",
            TextPaint(bodyPaint).apply { color = Color.rgb(107, 114, 128); textSize = 8.5f },
            margin,
            y,
            (contentWidth * 0.55f).toInt(),
            maxLines = 1
        )
        drawWrappedText(
            canvas,
            "प्राचार्य हस्ताक्षर (Principal Signature) ___________________",
            boldBodyPaint,
            margin,
            y,
            contentWidth.toInt(),
            Layout.Alignment.ALIGN_OPPOSITE,
            maxLines = 1
        )

        pdf.finishPage(page)
        val fileName = buildWeeklyAttendanceFileName(summary.endDateIso)
        val outFile = File(exportsDir(context), fileName)
        outFile.outputStream().use { pdf.writeTo(it) }
        pdf.close()

        ExportedArtifact(outFile, "application/pdf", fileName)
    }

    // --- 2. INDIVIDUAL STUDENT COMPREHENSIVE REPORT PDF ---

    fun generateIndividualStudentReportPdf(
        context: Context,
        schoolName: String,
        student: Student,
        attendanceRecords: List<AttendanceRecord>,
        documents: List<StudentDocument>
    ): Result<ExportedArtifact> = runCatching {
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 Portrait
        val pageHeight = 842
        val margin = 30f
        val contentWidth = pageWidth - margin * 2

        val primaryPaint = Paint().apply { color = Color.rgb(29, 57, 131); isAntiAlias = true }
        val accentPaint = Paint().apply { color = Color.rgb(217, 119, 6); isAntiAlias = true }
        val lightBgPaint = Paint().apply { color = Color.rgb(241, 245, 255); isAntiAlias = true }
        val altRowPaint = Paint().apply { color = Color.rgb(249, 250, 251); isAntiAlias = true }
        val greenPaint = Paint().apply { color = Color.rgb(5, 150, 105); isAntiAlias = true }
        val amberPaint = Paint().apply { color = Color.rgb(217, 119, 6); isAntiAlias = true }
        val redPaint = Paint().apply { color = Color.rgb(220, 38, 38); isAntiAlias = true }
        val borderPaint = Paint().apply {
            color = Color.rgb(209, 213, 219)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }

        val titlePaint = TextPaint().apply {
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
        val sectionTitlePaint = TextPaint().apply {
            color = Color.rgb(29, 57, 131)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val labelPaint = TextPaint().apply {
            color = Color.rgb(75, 85, 99)
            textSize = 8.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = TextPaint().apply {
            color = Color.rgb(17, 24, 39)
            textSize = 9f
            isAntiAlias = true
        }
        val boldBodyPaint = TextPaint().apply {
            color = Color.rgb(17, 24, 39)
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val tableHeaderPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val attendanceSummary = StudentAttendanceAnalyticsHelper.computeProfileSummary(
            studentId = student.id,
            attendanceRecords = attendanceRecords
        )
        val recentAttendanceRows = attendanceRecords
            .filter { student.id in it.entries }
            .sortedByDescending { it.dateIso }
            .take(12)

        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val canvas = page.canvas
        var y = margin

        // 1. Official School Banner
        drawSchoolBanner(
            context = context,
            canvas = canvas,
            margin = margin,
            pageWidth = pageWidth,
            contentWidth = contentWidth,
            y = y,
            schoolName = schoolName,
            subtitleLine = "विद्यार्थी समग्र प्रगति एवं उपस्थिति रिपोर्ट (Student Comprehensive Report)  |  दिनांक: ${todayDdMmYyyyIst()}",
            primaryPaint = primaryPaint,
            accentPaint = accentPaint,
            titlePaint = titlePaint,
            subHeaderPaint = subHeaderPaint
        )
        y += 88f

        // 2. Student Identity Hero Card (with Photo if available)
        val heroH = 92f
        val heroRect = RectF(margin, y, pageWidth - margin, y + heroH)
        canvas.drawRoundRect(heroRect, 8f, 8f, lightBgPaint)
        canvas.drawRoundRect(heroRect, 8f, 8f, borderPaint)

        val photoRect = RectF(margin + 12f, y + 12f, margin + 76f, y + 80f)
        val decodedPhoto = decodeBase64Bitmap(student.photoBase64)
        if (decodedPhoto != null) {
            canvas.drawBitmap(decodedPhoto, null, photoRect, null)
            canvas.drawRect(photoRect, borderPaint)
            decodedPhoto.recycle()
        } else {
            val initialsBg = Paint().apply { color = Color.rgb(29, 57, 131); isAntiAlias = true }
            canvas.drawRoundRect(photoRect, 8f, 8f, initialsBg)
            val initial = student.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "S"
            drawWrappedText(
                canvas,
                initial,
                TextPaint().apply {
                    color = Color.WHITE
                    textSize = 26f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    isAntiAlias = true
                },
                photoRect.left,
                photoRect.top + 18f,
                photoRect.width().toInt(),
                Layout.Alignment.ALIGN_CENTER,
                maxLines = 1
            )
        }

        val infoLeft = margin + 88f
        val infoWidth = (contentWidth - 100f).toInt()
        drawWrappedText(
            canvas,
            student.name.ifBlank { "-" },
            TextPaint(boldBodyPaint).apply { textSize = 13.5f; color = Color.rgb(29, 57, 131) },
            infoLeft,
            y + 12f,
            infoWidth,
            maxLines = 1
        )
        drawWrappedText(
            canvas,
            "कक्षा (Class): ${student.className}-${student.section}   |   रोल नं. (Roll No): ${student.rollNo.ifBlank { "-" }}   |   स्कॉलर क्र. (Scholar No): ${student.scholarNo.ifBlank { "-" }}",
            boldBodyPaint,
            infoLeft,
            y + 33f,
            infoWidth,
            maxLines = 1
        )
        drawWrappedText(
            canvas,
            "पिता (Father): ${student.fatherName.ifBlank { "-" }}   |   माता (Mother): ${student.motherName.ifBlank { "-" }}",
            bodyPaint,
            infoLeft,
            y + 50f,
            infoWidth,
            maxLines = 1
        )
        drawWrappedText(
            canvas,
            "जन्म तिथि (DOB): ${student.dateOfBirth.ifBlank { "-" }}   |   लिंग: ${student.gender}   |   वर्ग: ${student.category}   |   ब्लड ग्रुप: ${student.bloodGroup.ifBlank { "-" }}",
            bodyPaint,
            infoLeft,
            y + 67f,
            infoWidth,
            maxLines = 1
        )
        y += heroH + 14f

        // 3. Contact, Transport & Government Portal Verification Grid
        drawWrappedText(
            canvas,
            "संपर्क, परिवहन एवं शासकीय पोर्टल विवरण (Contact, Transport & Govt Portal Verification)",
            sectionTitlePaint,
            margin,
            y,
            contentWidth.toInt(),
            maxLines = 1
        )
        y += 16f

        val profilePairs = listOf(
            "मोबाइल नंबर (Mobile)" to student.mobileNumber.ifBlank { "MISSING" } +
                if (student.alternateMobile.isNotBlank()) " / ${student.alternateMobile}" else "",
            "ईमेल (Email)" to student.email.ifBlank { "-" },
            "गांव / पता (Village / Address)" to listOf(student.villageName, student.address).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "-" },
            "परिवहन / बस रूट (Transport)" to "${student.transportMode.ifBlank { "-" }} | रूट: ${student.busRouteNo.ifBlank { "-" }}",
            "आधार नंबर (Aadhaar)" to student.aadhaarNumber.ifBlank { "MISSING" },
            "समग्र आईडी (Samagra ID)" to student.samagraId.ifBlank { "MISSING" },
            "पेन नंबर (PEN Number)" to student.penNumber.ifBlank { "MISSING" },
            "अपार आईडी (APAAR ID)" to student.apaarId.ifBlank { "MISSING" },
            "UDISE+ पोर्टल स्थिति" to UdiseStatus.safeValueOf(student.udiseStatus).englishLabel,
            "Education Portal 3.0 स्थिति" to EduPortalStatus.safeValueOf(student.eduPortalStatus).englishLabel,
            "प्रीवियस स्कूल (Previous School)" to student.previousSchool.ifBlank { "-" },
            "अपलोडेड दस्तावेज़ (Documents)" to "${maxOf(student.documentCount.toInt(), documents.size)} फ़ाइलें (${documents.joinToString(", ") { it.title }.ifBlank { "कोई अपलोड नहीं" }})"
        )

        val colW = contentWidth / 2f
        val rowH = 26f
        for (i in profilePairs.indices step 2) {
            if ((i / 2) % 2 == 1) {
                canvas.drawRect(margin, y, pageWidth - margin, y + rowH, altRowPaint)
            }
            val leftPair = profilePairs[i]
            val rightPair = profilePairs.getOrNull(i + 1)

            canvas.drawRect(margin, y, margin + colW, y + rowH, borderPaint)
            drawKeyValueCell(canvas, margin + 6f, y + 3f, (colW - 12f).toInt(), leftPair.first, leftPair.second, labelPaint, bodyPaint, redPaint.color)

            if (rightPair != null) {
                canvas.drawRect(margin + colW, y, pageWidth - margin, y + rowH, borderPaint)
                drawKeyValueCell(canvas, margin + colW + 6f, y + 3f, (colW - 12f).toInt(), rightPair.first, rightPair.second, labelPaint, bodyPaint, redPaint.color)
            }
            y += rowH
        }
        y += 14f

        // 4. Student Attendance Summary KPIs
        drawWrappedText(
            canvas,
            "विद्यार्थी उपस्थिति सारांश (Attendance Performance Summary)",
            sectionTitlePaint,
            margin,
            y,
            contentWidth.toInt(),
            maxLines = 1
        )
        y += 16f

        val attBoxW = (contentWidth - 18f) / 4f
        val attRateColor = when {
            attendanceSummary.totalRecordedDays == 0 -> Color.rgb(107, 114, 128)
            attendanceSummary.overallAttendancePercent >= 75.0 -> greenPaint.color
            attendanceSummary.overallAttendancePercent >= 60.0 -> amberPaint.color
            else -> redPaint.color
        }
        val attKpis = listOf(
            Triple("कुल उपस्थिति %", if (attendanceSummary.totalRecordedDays > 0) formatPct(attendanceSummary.overallAttendancePercent) else "N/A", attRateColor),
            Triple("उपस्थित दिन (Present)", "${attendanceSummary.presentDays}", greenPaint.color),
            Triple("अनुपस्थित (Absent)", "${attendanceSummary.absentDays}", redPaint.color),
            Triple("अवकाश / कुल दर्ज", "${attendanceSummary.leaveDays} / ${attendanceSummary.totalRecordedDays}", Color.rgb(29, 57, 131))
        )
        attKpis.forEachIndexed { idx, (lbl, value, color) ->
            val left = margin + idx * (attBoxW + 6f)
            val rect = RectF(left, y, left + attBoxW, y + 46f)
            canvas.drawRoundRect(rect, 6f, 6f, lightBgPaint)
            canvas.drawRoundRect(rect, 6f, 6f, borderPaint)
            drawWrappedText(canvas, lbl, labelPaint, left + 6f, y + 6f, (attBoxW - 12f).toInt(), maxLines = 1)
            drawWrappedText(canvas, value, TextPaint(boldBodyPaint).apply { textSize = 11.5f; this.color = color }, left + 6f, y + 23f, (attBoxW - 12f).toInt(), maxLines = 1)
        }
        y += 58f

        // 5. Recent Daily Attendance Log Table
        drawWrappedText(
            canvas,
            "हालिया दैनिक उपस्थिति रिकॉर्ड (Recent Attendance Log — नवीनतम ${recentAttendanceRows.size} दिन)",
            sectionTitlePaint,
            margin,
            y,
            contentWidth.toInt(),
            maxLines = 1
        )
        y += 16f

        val logCols = floatArrayOf(105f, 105f, 125f, contentWidth - 335f)
        val logHeaders = listOf("दिनांक (Date)", "कक्षा (Class)", "स्थिति (Status)", "दर्जकर्ता (Marked By)")
        canvas.drawRect(margin, y, pageWidth - margin, y + 22f, primaryPaint)
        var lx = margin
        logHeaders.forEachIndexed { i, h ->
            drawWrappedText(canvas, h, tableHeaderPaint, lx + 5f, y + 5f, (logCols[i] - 10f).toInt(), maxLines = 1)
            lx += logCols[i]
        }
        y += 22f

        if (recentAttendanceRows.isEmpty()) {
            canvas.drawRect(margin, y, pageWidth - margin, y + 26f, borderPaint)
            drawWrappedText(
                canvas,
                "इस विद्यार्थी के लिए अभी कोई उपस्थिति प्रविष्टि दर्ज नहीं है। (No attendance records yet.)",
                TextPaint(bodyPaint).apply { color = Color.rgb(107, 114, 128) },
                margin + 8f,
                y + 7f,
                (contentWidth - 16f).toInt(),
                Layout.Alignment.ALIGN_CENTER,
                maxLines = 1
            )
            y += 26f
        } else {
            val maxRowsThatFit = ((pageHeight - 88f - y) / 20f).toInt().coerceAtLeast(1)
            recentAttendanceRows.take(maxRowsThatFit).forEachIndexed { idx, rec ->
                val statusEnum = AttendanceStatus.safeValueOf(rec.entries[student.id])
                val statusLabel = when (statusEnum) {
                    AttendanceStatus.PRESENT -> "उपस्थित (Present)"
                    AttendanceStatus.ABSENT -> "अनुपस्थित (Absent)"
                    AttendanceStatus.LEAVE -> "अवकाश (Leave)"
                    AttendanceStatus.APPROVED_LEAVE -> "स्वीकृत अवकाश (Approved Leave)"
                    AttendanceStatus.SICK -> "बीमार (Sick)"
                }
                val statusColor = when (statusEnum) {
                    AttendanceStatus.PRESENT -> greenPaint.color
                    AttendanceStatus.ABSENT -> redPaint.color
                    AttendanceStatus.LEAVE -> amberPaint.color
                    AttendanceStatus.APPROVED_LEAVE -> android.graphics.Color.rgb(15, 118, 110)
                    AttendanceStatus.SICK -> android.graphics.Color.rgb(126, 34, 206)
                }
                val rH = 20f
                if (idx % 2 == 1) canvas.drawRect(margin, y, pageWidth - margin, y + rH, altRowPaint)
                canvas.drawRect(margin, y, pageWidth - margin, y + rH, borderPaint)

                val cells = listOf(
                    rec.dateIso,
                    "कक्षा ${rec.className}-${rec.section}",
                    statusLabel,
                    rec.markedByName.ifBlank { rec.markedByRole }
                )
                var cx = margin
                cells.forEachIndexed { cIdx, v ->
                    val p = if (cIdx == 2) TextPaint(boldBodyPaint).apply { color = statusColor; textSize = 8.6f }
                    else TextPaint(bodyPaint).apply { textSize = 8.6f }
                    drawWrappedText(canvas, v, p, cx + 5f, y + 4f, (logCols[cIdx] - 10f).toInt(), maxLines = 1)
                    cx += logCols[cIdx]
                }
                y += rH
            }
        }

        // 6. Signature Footer anchored near bottom
        val footerY = maxOf(y + 24f, pageHeight - 54f)
        drawWrappedText(
            canvas,
            "कक्षा शिक्षक हस्ताक्षर (Class Teacher) ________________",
            boldBodyPaint,
            margin,
            footerY,
            (contentWidth / 2f).toInt(),
            maxLines = 1
        )
        drawWrappedText(
            canvas,
            "प्राचार्य हस्ताक्षर (Principal) ________________",
            boldBodyPaint,
            margin + contentWidth / 2f,
            footerY,
            (contentWidth / 2f).toInt(),
            Layout.Alignment.ALIGN_OPPOSITE,
            maxLines = 1
        )

        pdf.finishPage(page)
        val fileName = buildStudentReportFileName(student)
        val outFile = File(exportsDir(context), fileName)
        outFile.outputStream().use { pdf.writeTo(it) }
        pdf.close()

        ExportedArtifact(outFile, "application/pdf", fileName)
    }

    private fun drawSchoolBanner(
        context: Context,
        canvas: android.graphics.Canvas,
        margin: Float,
        pageWidth: Int,
        contentWidth: Float,
        y: Float,
        schoolName: String,
        subtitleLine: String,
        primaryPaint: Paint,
        accentPaint: Paint,
        titlePaint: TextPaint,
        subHeaderPaint: TextPaint
    ) {
        val headerRect = RectF(margin, y, pageWidth - margin, y + 74f)
        canvas.drawRoundRect(headerRect, 8f, 8f, primaryPaint)
        canvas.drawRect(margin, y + 70f, pageWidth - margin, y + 74f, accentPaint)

        val logoBmp = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
        }.getOrNull()
        if (logoBmp != null) {
            val whiteCircle = Paint().apply { color = Color.WHITE; isAntiAlias = true }
            canvas.drawCircle(margin + 36f, y + 36f, 26f, whiteCircle)
            canvas.drawBitmap(logoBmp, null, RectF(margin + 12f, y + 12f, margin + 60f, y + 60f), null)
            logoBmp.recycle()
        }

        val textLeft = margin + 70f
        val textWidth = (contentWidth - 82f).toInt()
        drawWrappedText(
            canvas,
            schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
            titlePaint,
            textLeft,
            y + 10f,
            textWidth,
            Layout.Alignment.ALIGN_CENTER,
            maxLines = 1
        )
        drawWrappedText(
            canvas,
            SCHOOL_FULL_NAME_EN,
            subHeaderPaint,
            textLeft,
            y + 32f,
            textWidth,
            Layout.Alignment.ALIGN_CENTER,
            maxLines = 1
        )
        drawWrappedText(
            canvas,
            subtitleLine,
            subHeaderPaint,
            textLeft,
            y + 48f,
            textWidth,
            Layout.Alignment.ALIGN_CENTER,
            maxLines = 2
        )
    }

    private fun drawKeyValueCell(
        canvas: android.graphics.Canvas,
        x: Float,
        y: Float,
        width: Int,
        key: String,
        value: String,
        keyPaint: TextPaint,
        valPaint: TextPaint,
        missingColor: Int
    ) {
        drawWrappedText(canvas, key, keyPaint, x, y, width, maxLines = 1)
        val p = if (value == "MISSING") {
            TextPaint(valPaint).apply { color = missingColor; typeface = Typeface.DEFAULT_BOLD }
        } else valPaint
        drawWrappedText(canvas, value, p, x, y + 11f, width, maxLines = 1)
    }

    private fun decodeBase64Bitmap(rawBase64: String): android.graphics.Bitmap? {
        if (rawBase64.isBlank()) return null
        return runCatching {
            val clean = rawBase64.substringAfter("base64,", rawBase64)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    private fun drawWrappedText(
        canvas: android.graphics.Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        maxLines: Int = 2
    ) {
        val safeW = width.coerceAtLeast(10)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, safeW)
            .setAlignment(alignment)
            .setIncludePad(false)
            .setMaxLines(maxLines)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun formatPct(value: Double): String = String.format(Locale.US, "%.1f%%", value)
}
