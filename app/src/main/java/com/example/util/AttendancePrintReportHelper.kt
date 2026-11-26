package com.example.util

import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.Student
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class AttendancePrintScope(val hindiLabel: String, val englishLabel: String) {
    SPECIFIC_CLASS_AND_DATE("कक्षा + दिनांक", "Class & Date"),
    SPECIFIC_DATE_ALL_CLASSES("संपूर्ण दिनांक", "Date (All Classes)"),
    CLASS_HISTORY_ALL_DATES("कक्षा रिकॉर्ड", "Class (All Dates)")
}

enum class PrintableOutputAction {
    PRINT_DIRECT,
    PDF_PREVIEW_SHARE,
    SAVE_PDF,
    HTML_PRINT_SHEET,
    SAVE_HTML,
    CSV_EXPORT,
    SAVE_CSV
}

data class PrintableStudentAttendanceRow(
    val serialNo: Int,
    val dateIso: String,
    val className: String,
    val section: String,
    val rollNo: String,
    val studentName: String,
    val fatherName: String,
    val mobileNumber: String,
    val status: String,
    val markedByName: String,
    val markedByRole: String
) {
    val statusHindiLabel: String
        get() = when (status.uppercase(Locale.US)) {
            AttendanceStatus.PRESENT.name -> "उपस्थित (P)"
            AttendanceStatus.ABSENT.name -> "अनुपस्थित (A)"
            AttendanceStatus.LEAVE.name -> "अवकाश (L)"
            else -> "अपूर्ण (-)"
        }

    val statusShortCode: String
        get() = when (status.uppercase(Locale.US)) {
            AttendanceStatus.PRESENT.name -> "P"
            AttendanceStatus.ABSENT.name -> "A"
            AttendanceStatus.LEAVE.name -> "L"
            else -> "-"
        }
}

data class PrintableAttendanceReportData(
    val schoolName: String,
    val scope: AttendancePrintScope,
    val reportTitleHi: String,
    val reportTitleEn: String,
    val subtitle: String,
    val dateIso: String,
    val className: String?,
    val section: String?,
    val rows: List<PrintableStudentAttendanceRow>,
    val totalCount: Int,
    val presentCount: Int,
    val absentCount: Int,
    val leaveCount: Int,
    val notMarkedCount: Int,
    val presentPercent: Double,
    val distinctDatesCount: Int,
    val fileSlug: String
)

/**
 * Pure Kotlin builder for printable student attendance exports by specific date or class.
 * Produces structured report data, print-ready A4 HTML sheets, and UTF-8 CSV registers.
 */
object AttendancePrintReportHelper {

    const val STATUS_NOT_MARKED = "NOT_MARKED"
    const val ALL_SECTIONS = "ALL"

    fun availableRecordedDates(
        records: List<AttendanceRecord>,
        currentDateIso: String
    ): List<String> {
        val dates = records
            .map { it.dateIso.trim() }
            .filter { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
            .toMutableSet()
        if (currentDateIso.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
            dates.add(currentDateIso)
        }
        return dates.sortedDescending()
    }

    fun shiftIsoDate(dateIso: String, deltaDays: Int): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = runCatching { sdf.parse(dateIso) }.getOrNull() ?: return dateIso
        val cal = Calendar.getInstance().apply {
            time = parsed
            add(Calendar.DAY_OF_YEAR, deltaDays)
        }
        return sdf.format(cal.time)
    }

    fun utcMillisToIsoDate(utcMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(java.util.Date(utcMillis))
    }

    fun isoDateToUtcMillis(dateIso: String): Long? {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return runCatching { sdf.parse(dateIso)?.time }.getOrNull()
    }

    fun buildReportData(
        schoolName: String,
        scope: AttendancePrintScope,
        dateIso: String,
        className: String?,
        section: String?,
        students: List<Student>,
        attendanceRecords: List<AttendanceRecord>
    ): PrintableAttendanceReportData {
        val resolvedSchool = schoolName.ifBlank { SCHOOL_FULL_NAME_HI }
        val normalizedClass = className?.trim()?.takeIf { it.isNotEmpty() }
        val normalizedSection = section?.trim()?.takeIf { it.isNotEmpty() && !it.equals(ALL_SECTIONS, ignoreCase = true) }

        val rows = mutableListOf<PrintableStudentAttendanceRow>()
        val includedDates = mutableSetOf<String>()

        when (scope) {
            AttendancePrintScope.SPECIFIC_CLASS_AND_DATE -> {
                val targetClass = normalizedClass ?: AttendanceMarkingHelper.availableClasses(students).firstOrNull() ?: "1"
                val matchingStudents = students
                    .filter { stu ->
                        stu.className.trim().equals(targetClass, ignoreCase = true) &&
                            (normalizedSection == null || stu.section.trim().equals(normalizedSection, ignoreCase = true))
                    }
                    .sortedWith(studentComparator())

                val recordsBySec = attendanceRecords
                    .filter {
                        it.dateIso == dateIso &&
                            it.className.trim().equals(targetClass, ignoreCase = true) &&
                            (normalizedSection == null || it.section.trim().equals(normalizedSection, ignoreCase = true))
                    }
                    .associateBy { it.section.trim().ifBlank { "A" }.uppercase(Locale.US) }

                includedDates.add(dateIso)
                matchingStudents.forEachIndexed { idx, stu ->
                    val secKey = stu.section.trim().ifBlank { "A" }.uppercase(Locale.US)
                    val record = recordsBySec[secKey]
                    val rawStatus = record?.entries?.get(stu.id)?.uppercase(Locale.US)
                    val resolvedStatus = normalizeStatus(rawStatus)
                    rows.add(
                        PrintableStudentAttendanceRow(
                            serialNo = idx + 1,
                            dateIso = dateIso,
                            className = stu.className.trim(),
                            section = stu.section.trim().ifBlank { "A" },
                            rollNo = stu.rollNo.trim().ifBlank { "-" },
                            studentName = stu.name.trim(),
                            fatherName = stu.fatherName.trim(),
                            mobileNumber = stu.mobileNumber.trim(),
                            status = resolvedStatus,
                            markedByName = record?.markedByName.orEmpty(),
                            markedByRole = record?.markedByRole.orEmpty()
                        )
                    )
                }
            }

            AttendancePrintScope.SPECIFIC_DATE_ALL_CLASSES -> {
                val sortedStudents = students.sortedWith(studentComparator())
                val recordsByKey = attendanceRecords
                    .filter { it.dateIso == dateIso }
                    .associateBy {
                        "${it.className.trim().lowercase(Locale.US)}|${it.section.trim().ifBlank { "A" }.lowercase(Locale.US)}"
                    }
                includedDates.add(dateIso)
                sortedStudents.forEachIndexed { idx, stu ->
                    val key = "${stu.className.trim().lowercase(Locale.US)}|${stu.section.trim().ifBlank { "A" }.lowercase(Locale.US)}"
                    val record = recordsByKey[key]
                    val resolvedStatus = normalizeStatus(record?.entries?.get(stu.id)?.uppercase(Locale.US))
                    rows.add(
                        PrintableStudentAttendanceRow(
                            serialNo = idx + 1,
                            dateIso = dateIso,
                            className = stu.className.trim(),
                            section = stu.section.trim().ifBlank { "A" },
                            rollNo = stu.rollNo.trim().ifBlank { "-" },
                            studentName = stu.name.trim(),
                            fatherName = stu.fatherName.trim(),
                            mobileNumber = stu.mobileNumber.trim(),
                            status = resolvedStatus,
                            markedByName = record?.markedByName.orEmpty(),
                            markedByRole = record?.markedByRole.orEmpty()
                        )
                    )
                }
            }

            AttendancePrintScope.CLASS_HISTORY_ALL_DATES -> {
                val targetClass = normalizedClass ?: AttendanceMarkingHelper.availableClasses(students).firstOrNull() ?: "1"
                val classStudents = students
                    .filter { stu ->
                        stu.className.trim().equals(targetClass, ignoreCase = true) &&
                            (normalizedSection == null || stu.section.trim().equals(normalizedSection, ignoreCase = true))
                    }
                    .sortedWith(studentComparator())

                val matchingRecords = attendanceRecords
                    .filter { rec ->
                        rec.className.trim().equals(targetClass, ignoreCase = true) &&
                            (normalizedSection == null || rec.section.trim().equals(normalizedSection, ignoreCase = true))
                    }
                    .sortedWith(compareByDescending<AttendanceRecord> { it.dateIso }.thenBy { it.section })

                var serial = 1
                if (matchingRecords.isEmpty()) {
                    // Fallback to selected date with NOT_MARKED rows so teacher can still print a blank register sheet
                    includedDates.add(dateIso)
                    classStudents.forEach { stu ->
                        rows.add(
                            PrintableStudentAttendanceRow(
                                serialNo = serial++,
                                dateIso = dateIso,
                                className = stu.className.trim(),
                                section = stu.section.trim().ifBlank { "A" },
                                rollNo = stu.rollNo.trim().ifBlank { "-" },
                                studentName = stu.name.trim(),
                                fatherName = stu.fatherName.trim(),
                                mobileNumber = stu.mobileNumber.trim(),
                                status = STATUS_NOT_MARKED,
                                markedByName = "",
                                markedByRole = ""
                            )
                        )
                    }
                } else {
                    matchingRecords.forEach { rec ->
                        includedDates.add(rec.dateIso)
                        val secStudents = classStudents.filter {
                            it.section.trim().ifBlank { "A" }.equals(rec.section.trim().ifBlank { "A" }, ignoreCase = true)
                        }
                        secStudents.forEach { stu ->
                            val resolvedStatus = normalizeStatus(rec.entries[stu.id]?.uppercase(Locale.US))
                            rows.add(
                                PrintableStudentAttendanceRow(
                                    serialNo = serial++,
                                    dateIso = rec.dateIso,
                                    className = stu.className.trim(),
                                    section = stu.section.trim().ifBlank { "A" },
                                    rollNo = stu.rollNo.trim().ifBlank { "-" },
                                    studentName = stu.name.trim(),
                                    fatherName = stu.fatherName.trim(),
                                    mobileNumber = stu.mobileNumber.trim(),
                                    status = resolvedStatus,
                                    markedByName = rec.markedByName,
                                    markedByRole = rec.markedByRole
                                )
                            )
                        }
                    }
                }
            }
        }

        val presentCount = rows.count { it.status == AttendanceStatus.PRESENT.name }
        val absentCount = rows.count { it.status == AttendanceStatus.ABSENT.name }
        val leaveCount = rows.count { it.status == AttendanceStatus.LEAVE.name }
        val notMarkedCount = rows.count { it.status == STATUS_NOT_MARKED }
        val markedTotal = presentCount + absentCount + leaveCount
        val presentPct = if (markedTotal > 0) (presentCount * 100.0) / markedTotal else 0.0

        val secLabel = normalizedSection?.let { "सेक्शन $it" } ?: "सभी सेक्शन"
        val secSlug = normalizedSection ?: "AllSec"
        val clsSlug = (normalizedClass ?: "AllClasses").replace(Regex("[^A-Za-z0-9_-]"), "_")

        val (titleHi, titleEn, subtitle, slug) = when (scope) {
            AttendancePrintScope.SPECIFIC_CLASS_AND_DATE -> Quad(
                "विद्यार्थी उपस्थिति पंजिका — कक्षा ${normalizedClass ?: "-"} ($secLabel)",
                "Student Attendance Register — Class ${normalizedClass ?: "-"} ($secSlug)",
                "दिनांक: $dateIso • कुल विद्यार्थी: ${rows.size}",
                "Attendance_Class_${clsSlug}_${secSlug}_${dateIso}"
            )
            AttendancePrintScope.SPECIFIC_DATE_ALL_CLASSES -> Quad(
                "संपूर्ण विद्यालय विद्यार्थी उपस्थिति पंजिका",
                "Full School Student Attendance Sheet",
                "दिनांक: $dateIso • सभी कक्षाएं • कुल विद्यार्थी: ${rows.size}",
                "Attendance_AllClasses_${dateIso}"
            )
            AttendancePrintScope.CLASS_HISTORY_ALL_DATES -> Quad(
                "कक्षावार उपस्थिति इतिहास — कक्षा ${normalizedClass ?: "-"} ($secLabel)",
                "Class Attendance History — Class ${normalizedClass ?: "-"} ($secSlug)",
                "कुल दर्ज तिथियां: ${includedDates.size} • कुल प्रविष्टियां: ${rows.size}",
                "Attendance_History_Class_${clsSlug}_${secSlug}"
            )
        }

        return PrintableAttendanceReportData(
            schoolName = resolvedSchool,
            scope = scope,
            reportTitleHi = titleHi,
            reportTitleEn = titleEn,
            subtitle = subtitle,
            dateIso = dateIso,
            className = normalizedClass,
            section = normalizedSection,
            rows = rows,
            totalCount = rows.size,
            presentCount = presentCount,
            absentCount = absentCount,
            leaveCount = leaveCount,
            notMarkedCount = notMarkedCount,
            presentPercent = presentPct,
            distinctDatesCount = includedDates.size,
            fileSlug = slug
        )
    }

    fun buildPrintableHtml(report: PrintableAttendanceReportData): String {
        val sb = StringBuilder()
        sb.appendLine("<!DOCTYPE html>")
        sb.appendLine("<html lang=\"hi\">")
        sb.appendLine("<head>")
        sb.appendLine("<meta charset=\"UTF-8\">")
        sb.appendLine("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">")
        sb.appendLine("<title>${escapeHtml(report.reportTitleEn)}</title>")
        sb.appendLine("<style>")
        sb.appendLine("@page { size: A4 portrait; margin: 12mm; }")
        sb.appendLine("body { font-family: 'Noto Sans Devanagari', 'Segoe UI', Arial, sans-serif; color: #111827; margin: 0; padding: 16px; background: #fff; }")
        sb.appendLine(".header { background: #1D3983; color: #fff; padding: 16px 20px; border-radius: 10px; border-bottom: 4px solid #D97706; text-align: center; }")
        sb.appendLine(".header h1 { margin: 0; font-size: 18px; }")
        sb.appendLine(".header p { margin: 4px 0 0; font-size: 12px; color: #FEF3C7; }")
        sb.appendLine(".meta { margin: 14px 0 10px; display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px; }")
        sb.appendLine(".meta-title { font-size: 14px; font-weight: 700; color: #1D3983; }")
        sb.appendLine(".kpi-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 8px; margin-bottom: 14px; }")
        sb.appendLine(".kpi { border: 1px solid #D1D5DB; border-radius: 8px; padding: 8px 10px; background: #F8FAFC; }")
        sb.appendLine(".kpi .label { font-size: 11px; color: #4B5563; }")
        sb.appendLine(".kpi .val { font-size: 15px; font-weight: 700; margin-top: 2px; }")
        sb.appendLine(".p { color: #059669; } .a { color: #DC2626; } .l { color: #D97706; } .n { color: #6B7280; }")
        sb.appendLine("table { width: 100%; border-collapse: collapse; font-size: 11.5px; }")
        sb.appendLine("thead { display: table-header-group; }")
        sb.appendLine("tr { page-break-inside: avoid; }")
        sb.appendLine("th { background: #1D3983; color: #fff; text-align: left; padding: 7px 6px; border: 1px solid #1D3983; }")
        sb.appendLine("td { padding: 6px; border: 1px solid #D1D5DB; vertical-align: middle; }")
        sb.appendLine("tbody tr:nth-child(even) { background: #F9FAFB; }")
        sb.appendLine(".badge { display: inline-block; padding: 2px 8px; border-radius: 999px; font-weight: 700; font-size: 10.5px; }")
        sb.appendLine(".badge-P { background: #D1FAE5; color: #065F46; }")
        sb.appendLine(".badge-A { background: #FEE2E2; color: #991B1B; }")
        sb.appendLine(".badge-L { background: #FEF3C7; color: #92400E; }")
        sb.appendLine(".badge-N { background: #E5E7EB; color: #374151; }")
        sb.appendLine(".signatures { display: flex; justify-content: space-between; margin-top: 34px; font-size: 12px; font-weight: 600; }")
        sb.appendLine(".print-btn { margin-bottom: 12px; padding: 8px 16px; background: #1D3983; color: #fff; border: none; border-radius: 8px; cursor: pointer; font-weight: 600; }")
        sb.appendLine("@media print { .no-print { display: none; } body { padding: 0; } }")
        sb.appendLine("</style>")
        sb.appendLine("</head>")
        sb.appendLine("<body>")
        sb.appendLine("<button class=\"print-btn no-print\" onclick=\"window.print()\">🖨️ प्रिंट करें / Save as PDF</button>")
        sb.appendLine("<div class=\"header\">")
        sb.appendLine("<h1>${escapeHtml(report.schoolName)}</h1>")
        sb.appendLine("<p>${escapeHtml(SCHOOL_FULL_NAME_EN)}</p>")
        sb.appendLine("<p>${escapeHtml(report.reportTitleHi)} | ${escapeHtml(report.subtitle)}</p>")
        sb.appendLine("</div>")
        sb.appendLine("<div class=\"meta\"><div class=\"meta-title\">${escapeHtml(report.reportTitleEn)}</div></div>")
        sb.appendLine("<div class=\"kpi-grid\">")
        sb.appendLine("<div class=\"kpi\"><div class=\"label\">कुल प्रविष्टियां (Total)</div><div class=\"val\">${report.totalCount}</div></div>")
        sb.appendLine("<div class=\"kpi\"><div class=\"label\">उपस्थित (Present)</div><div class=\"val p\">${report.presentCount} (${String.format(Locale.US, "%.1f%%", report.presentPercent)})</div></div>")
        sb.appendLine("<div class=\"kpi\"><div class=\"label\">अनुपस्थित (Absent)</div><div class=\"val a\">${report.absentCount}</div></div>")
        sb.appendLine("<div class=\"kpi\"><div class=\"label\">अवकाश / अपूर्ण (Leave / Pending)</div><div class=\"val l\">${report.leaveCount} / ${report.notMarkedCount}</div></div>")
        sb.appendLine("</div>")
        sb.appendLine("<table>")
        sb.appendLine("<thead><tr>")
        sb.appendLine("<th>क्र.</th><th>दिनांक</th><th>कक्षा</th><th>रोल नं.</th><th>विद्यार्थी नाम</th><th>पिता का नाम</th><th>मोबाइल</th><th>उपस्थिति</th><th>दर्जकर्ता</th>")
        sb.appendLine("</tr></thead>")
        sb.appendLine("<tbody>")
        if (report.rows.isEmpty()) {
            sb.appendLine("<tr><td colspan=\"9\" style=\"text-align:center; padding:16px;\">कोई विद्यार्थी रिकॉर्ड उपलब्ध नहीं है (No records found)</td></tr>")
        } else {
            report.rows.forEach { row ->
                val badgeClass = when (row.status) {
                    AttendanceStatus.PRESENT.name -> "badge-P"
                    AttendanceStatus.ABSENT.name -> "badge-A"
                    AttendanceStatus.LEAVE.name -> "badge-L"
                    else -> "badge-N"
                }
                sb.appendLine(
                    "<tr>" +
                        "<td>${row.serialNo}</td>" +
                        "<td>${escapeHtml(row.dateIso)}</td>" +
                        "<td>${escapeHtml("${row.className}-${row.section}")}</td>" +
                        "<td>${escapeHtml(row.rollNo)}</td>" +
                        "<td><strong>${escapeHtml(row.studentName)}</strong></td>" +
                        "<td>${escapeHtml(row.fatherName.ifBlank { "-" })}</td>" +
                        "<td>${escapeHtml(row.mobileNumber.ifBlank { "-" })}</td>" +
                        "<td><span class=\"badge $badgeClass\">${escapeHtml(row.statusHindiLabel)}</span></td>" +
                        "<td>${escapeHtml(row.markedByName.ifBlank { "-" })}</td>" +
                        "</tr>"
                )
            }
        }
        sb.appendLine("</tbody>")
        sb.appendLine("</table>")
        sb.appendLine("<div class=\"signatures\">")
        sb.appendLine("<div>कक्षा शिक्षक हस्ताक्षर (Class Teacher) _____________________</div>")
        sb.appendLine("<div>प्राचार्य हस्ताक्षर (Principal) _____________________</div>")
        sb.appendLine("</div>")
        sb.appendLine("</body>")
        sb.appendLine("</html>")
        return sb.toString()
    }

    fun buildCsv(report: PrintableAttendanceReportData): String {
        val sb = StringBuilder()
        sb.append("\uFEFF") // UTF-8 BOM for proper Hindi rendering in Excel
        sb.appendLine("S.No,Date,Class,Section,Roll No,Student Name,Father Name,Mobile,Attendance Status,Marked By,Marked By Role")
        report.rows.forEach { row ->
            val fields = listOf(
                row.serialNo.toString(),
                row.dateIso,
                row.className,
                row.section,
                row.rollNo,
                row.studentName,
                row.fatherName,
                row.mobileNumber,
                row.status,
                row.markedByName,
                row.markedByRole
            )
            sb.appendLine(fields.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    private fun normalizeStatus(raw: String?): String = when (raw) {
        AttendanceStatus.PRESENT.name -> AttendanceStatus.PRESENT.name
        AttendanceStatus.ABSENT.name -> AttendanceStatus.ABSENT.name
        AttendanceStatus.LEAVE.name -> AttendanceStatus.LEAVE.name
        else -> STATUS_NOT_MARKED
    }

    private fun studentComparator(): Comparator<Student> = compareBy(
        { classSortOrder(it.className) },
        { it.className.trim() },
        { it.section.trim() },
        { it.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE },
        { it.rollNo.trim() },
        { it.name.trim().lowercase(Locale.US) }
    )

    private fun classSortOrder(className: String): Int {
        val idx = SCHOOL_CLASSES.indexOfFirst { it.equals(className.trim(), ignoreCase = true) }
        return if (idx >= 0) idx else (className.trim().toIntOrNull()?.plus(100) ?: 999)
    }

    private fun escapeHtml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    private fun escapeCsv(input: String): String {
        val clean = input.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(",") || clean.contains("\"")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
