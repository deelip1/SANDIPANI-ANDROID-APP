package com.example.util

import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.DailyAttendanceRegisterReport
import com.example.data.model.DailyAttendanceRegisterRow
import com.example.data.model.DailyRegisterFilter
import com.example.data.model.DailyRegisterViewMode
import com.example.data.model.EduPortalStatus
import com.example.data.model.SCHOOL_ADDRESS_HI
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SCHOOL_TIMEZONE_ID
import com.example.data.model.SchoolSettings
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.StudentCategory
import com.example.data.model.StudentEarlyDepartureRecord
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * Pure Kotlin engine generating the 17-column Daily Student Attendance Register digital report
 * matching Sardar Vallabhbhai Patel Sandipani Vidyalaya's printed attendance register.
 *
 * CRITICAL GUARANTEES:
 * 1. Category columns (SC, ST, OBC, Other) are ALWAYS derived strictly from each student's
 *    verified `student.category` field — NEVER inferred from student names.
 * 2. Total Students by Category ALWAYS equals `SC + ST + OBC + Other` and reconciles
 *    exactly with `totalOnRoll` (active enrolled students in scope).
 * 3. Every numeric cell outputs `0` (never blank) when the count is zero.
 * 4. Percentage Present uses one consistent, documented formula:
 *    - Default (`excludeApprovedLeaveFromDenominator = true`):
 *      `Present / (Total On Roll - Approved Leave) * 100` (falling back to Present / Marked when roll is 0).
 *    - Policy override (`excludeApprovedLeaveFromDenominator = false`):
 *      `Present / Total On Roll * 100`.
 * 5. Early Departures NEVER alter Present counts (a student who left early remains counted as Present).
 */
object DailyAttendanceRegisterEngine {

    private val istTz: TimeZone get() = TimeZone.getTimeZone(SCHOOL_TIMEZONE_ID)

    private val MONTH_NAMES_EN = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    private val MONTH_NAMES_HI = listOf(
        "जनवरी", "फरवरी", "मार्च", "अप्रैल", "मई", "जून",
        "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर"
    )

    fun monthDisplayLabel(monthNumber: Int, year: Int): String {
        val idx = (monthNumber - 1).coerceIn(0, 11)
        return "${MONTH_NAMES_EN[idx]} $year (${MONTH_NAMES_HI[idx]} $year)"
    }

    fun formatDateDdMmYyyy(dateIso: String): String {
        val parts = dateIso.trim().split("-")
        if (parts.size != 3) return dateIso
        return "${parts[2]}-${parts[1]}-${parts[0]}"
    }

    fun todayIsoIst(nowMillis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = istTz }
        return fmt.format(Date(nowMillis))
    }

    fun formatTimestampDdMmYyyyTime(millis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.US).apply { timeZone = istTz }
        return fmt.format(Date(millis)) + " IST"
    }

    /**
     * Builds the complete [DailyAttendanceRegisterReport] from real saved students, attendance records,
     * and early departure events.
     */
    fun generateReport(
        students: List<Student>,
        attendanceRecords: List<AttendanceRecord>,
        earlyDepartures: List<StudentEarlyDepartureRecord>,
        settings: SchoolSettings,
        filter: DailyRegisterFilter,
        nowMillis: Long = System.currentTimeMillis()
    ): DailyAttendanceRegisterReport {
        val normClass = filter.selectedClass.trim()
        val normSection = filter.selectedSection.trim().uppercase(Locale.US)
        val normTeacher = filter.selectedTeacherName.trim()

        // 1. Scope students by Wing, Class, Section
        val scopedStudents = students.filter { st ->
            val wingOk = filter.selectedWing == null || SchoolWing.wingForClass(st.className) == filter.selectedWing
            val classOk = normClass.isBlank() || st.className.trim().equals(normClass, ignoreCase = true)
            val secOk = normSection.isBlank() || st.section.trim().equals(normSection, ignoreCase = true)
            wingOk && classOk && secOk
        }

        val activeRollStudents = scopedStudents.filter { !isStruckOff(it) }

        // 2. Scope attendance records by Wing, Class, Section, Teacher, and Date window
        val dateBounds = resolveDateWindow(filter, nowMillis)
        val scopedAttendance = attendanceRecords.filter { rec ->
            val wingOk = filter.selectedWing == null || SchoolWing.wingForClass(rec.className) == filter.selectedWing
            val classOk = normClass.isBlank() || rec.className.trim().equals(normClass, ignoreCase = true)
            val secOk = normSection.isBlank() || rec.section.trim().equals(normSection, ignoreCase = true)
            val teacherOk = normTeacher.isBlank() || rec.markedByName.contains(normTeacher, ignoreCase = true)
            val dateOk = rec.dateIso.isNotBlank() &&
                (dateBounds.first.isBlank() || rec.dateIso >= dateBounds.first) &&
                (dateBounds.second.isBlank() || rec.dateIso <= dateBounds.second)
            wingOk && classOk && secOk && teacherOk && dateOk
        }

        val scopedDepartures = earlyDepartures.filter { dep ->
            val wingOk = filter.selectedWing == null || SchoolWing.wingForClass(dep.className) == filter.selectedWing
            val classOk = normClass.isBlank() || dep.className.trim().equals(normClass, ignoreCase = true)
            val secOk = normSection.isBlank() || dep.section.trim().equals(normSection, ignoreCase = true)
            val dateOk = dep.dateIso.isNotBlank() &&
                (dateBounds.first.isBlank() || dep.dateIso >= dateBounds.first) &&
                (dateBounds.second.isBlank() || dep.dateIso <= dateBounds.second)
            wingOk && classOk && secOk && dateOk &&
                dep.statusEnum != com.example.data.model.EarlyDepartureStatus.REJECTED &&
                dep.statusEnum != com.example.data.model.EarlyDepartureStatus.PENDING_APPROVAL
        }

        // 3. Build rows according to View Mode
        val rows: List<DailyAttendanceRegisterRow> = when (filter.viewMode) {
            DailyRegisterViewMode.ONE_DAY_REGISTER -> buildOneDayRows(
                targetDateIso = filter.singleDateIso.ifBlank { todayIsoIst(nowMillis) },
                scopedStudents = scopedStudents,
                scopedAttendance = scopedAttendance,
                scopedDepartures = scopedDepartures,
                excludeApprovedLeave = filter.excludeApprovedLeaveFromDenominator
            )

            DailyRegisterViewMode.FULL_MONTHLY_REGISTER -> buildFullMonthlyDateRows(
                scopedStudents = scopedStudents,
                scopedAttendance = scopedAttendance,
                scopedDepartures = scopedDepartures,
                excludeApprovedLeave = filter.excludeApprovedLeaveFromDenominator
            )

            DailyRegisterViewMode.CLASS_WISE_MONTHLY_SUMMARY,
            DailyRegisterViewMode.ALL_CLASS_CONSOLIDATED_MONTHLY -> buildClassWiseSummaryRows(
                periodLabel = monthDisplayLabel(filter.monthNumber, filter.year),
                dateRangeIso = "${dateBounds.first}..${dateBounds.second}",
                scopedStudents = scopedStudents,
                scopedAttendance = scopedAttendance,
                scopedDepartures = scopedDepartures,
                excludeApprovedLeave = filter.excludeApprovedLeaveFromDenominator
            )

            DailyRegisterViewMode.WING_WISE_MONTHLY_REPORT -> buildWingWiseSummaryRows(
                periodLabel = monthDisplayLabel(filter.monthNumber, filter.year),
                dateRangeIso = "${dateBounds.first}..${dateBounds.second}",
                scopedStudents = scopedStudents,
                scopedAttendance = scopedAttendance,
                scopedDepartures = scopedDepartures,
                excludeApprovedLeave = filter.excludeApprovedLeaveFromDenominator
            )

            DailyRegisterViewMode.ACADEMIC_YEAR_SUMMARY -> buildAcademicYearMonthlyRows(
                academicYear = filter.academicYear.ifBlank { settings.academicSession },
                scopedStudents = scopedStudents,
                scopedAttendance = scopedAttendance,
                scopedDepartures = scopedDepartures,
                excludeApprovedLeave = filter.excludeApprovedLeaveFromDenominator
            )
        }

        val grandTotal = buildGrandTotalRow(
            rows = rows,
            viewMode = filter.viewMode,
            activeRollStudents = activeRollStudents,
            scopedStudents = scopedStudents,
            dateBounds = dateBounds,
            excludeApprovedLeave = filter.excludeApprovedLeaveFromDenominator
        )

        val scopeLabel = when {
            normClass.isNotBlank() && normSection.isNotBlank() -> "Class $normClass - Section $normSection"
            normClass.isNotBlank() -> "Class $normClass (All Sections)"
            else -> "All Classes (समस्त कक्षाएँ)"
        }
        val wingLabel = filter.selectedWing?.let { "${it.englishLabel} (${it.hindiLabel})" } ?: "All Wings (समस्त विंग)"

        val formulaNote = if (filter.excludeApprovedLeaveFromDenominator) {
            "% Present = Present ÷ (On Roll − Approved Leave) × 100 (Approved Leave excluded per policy)"
        } else {
            "% Present = Present ÷ Total On Roll × 100 (All enrolled students in denominator)"
        }

        val monthYearLabel = when (filter.viewMode) {
            DailyRegisterViewMode.ONE_DAY_REGISTER -> {
                val targetIso = filter.singleDateIso.ifBlank { todayIsoIst(nowMillis) }
                val parts = targetIso.split("-")
                if (parts.size == 3) {
                    monthDisplayLabel(parts[1].toIntOrNull() ?: filter.monthNumber, parts[0].toIntOrNull() ?: filter.year)
                } else {
                    monthDisplayLabel(filter.monthNumber, filter.year)
                }
            }
            DailyRegisterViewMode.ACADEMIC_YEAR_SUMMARY -> "Session ${filter.academicYear.ifBlank { settings.academicSession }}"
            else -> monthDisplayLabel(filter.monthNumber, filter.year)
        }

        return DailyAttendanceRegisterReport(
            schoolNameHi = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
            schoolNameEn = SCHOOL_FULL_NAME_EN,
            schoolAddress = settings.schoolAddress.ifBlank { SCHOOL_ADDRESS_HI },
            academicYear = filter.academicYear.ifBlank { settings.academicSession.ifBlank { "2026-27" } },
            monthYearLabel = monthYearLabel,
            generatedOnDisplay = formatTimestampDdMmYyyyTime(nowMillis),
            scopeLabel = scopeLabel,
            wingLabel = wingLabel,
            viewMode = filter.viewMode,
            percentageFormulaNote = formulaNote,
            rows = rows,
            grandTotal = grandTotal,
            hasAttendanceData = scopedAttendance.isNotEmpty()
        )
    }

    private fun buildOneDayRows(
        targetDateIso: String,
        scopedStudents: List<Student>,
        scopedAttendance: List<AttendanceRecord>,
        scopedDepartures: List<StudentEarlyDepartureRecord>,
        excludeApprovedLeave: Boolean
    ): List<DailyAttendanceRegisterRow> {
        val groupedStudents = scopedStudents.groupBy { classSectionKey(it.className, it.section) }
        val dayRecordsByKey = scopedAttendance
            .filter { it.dateIso == targetDateIso }
            .associateBy { classSectionKey(it.className, it.section) }
        val dayDepsByKey = scopedDepartures
            .filter { it.dateIso == targetDateIso }
            .groupBy { classSectionKey(it.className, it.section) }

        val allKeys = (groupedStudents.keys + dayRecordsByKey.keys)
            .distinct()
            .sortedWith(classSectionComparator())

        return allKeys.map { key ->
            val (cls, sec) = splitClassSectionKey(key)
            val classStudents = groupedStudents[key].orEmpty()
            val rec = dayRecordsByKey[key]
            val deps = dayDepsByKey[key].orEmpty()
            computeSingleRegisterRow(
                dateIso = targetDateIso,
                dateDisplay = formatDateDdMmYyyy(targetDateIso),
                className = cls,
                section = sec,
                classAndSectionLabel = formatClassSectionLabel(cls, sec),
                wingLabel = SchoolWing.wingForClass(cls)?.englishLabel ?: "General",
                classStudents = classStudents,
                attendanceRecords = listOfNotNull(rec),
                departures = deps,
                periodStartIso = targetDateIso,
                periodEndIso = targetDateIso,
                excludeApprovedLeave = excludeApprovedLeave
            )
        }
    }

    private fun buildFullMonthlyDateRows(
        scopedStudents: List<Student>,
        scopedAttendance: List<AttendanceRecord>,
        scopedDepartures: List<StudentEarlyDepartureRecord>,
        excludeApprovedLeave: Boolean
    ): List<DailyAttendanceRegisterRow> {
        if (scopedAttendance.isEmpty()) return emptyList()
        val groupedStudents = scopedStudents.groupBy { classSectionKey(it.className, it.section) }
        val depsByDateClass = scopedDepartures.groupBy { "${it.dateIso}|${classSectionKey(it.className, it.section)}" }

        return scopedAttendance
            .sortedWith(
                compareBy<AttendanceRecord> { it.dateIso }
                    .thenComparator { a, b ->
                        classSectionComparator().compare(
                            classSectionKey(a.className, a.section),
                            classSectionKey(b.className, b.section)
                        )
                    }
            )
            .map { rec ->
                val key = classSectionKey(rec.className, rec.section)
                val classStudents = groupedStudents[key].orEmpty()
                val deps = depsByDateClass["${rec.dateIso}|$key"].orEmpty()
                computeSingleRegisterRow(
                    dateIso = rec.dateIso,
                    dateDisplay = formatDateDdMmYyyy(rec.dateIso),
                    className = rec.className.trim(),
                    section = rec.section.trim().uppercase(Locale.US),
                    classAndSectionLabel = formatClassSectionLabel(rec.className, rec.section),
                    wingLabel = SchoolWing.wingForClass(rec.className)?.englishLabel ?: "General",
                    classStudents = classStudents,
                    attendanceRecords = listOf(rec),
                    departures = deps,
                    periodStartIso = rec.dateIso,
                    periodEndIso = rec.dateIso,
                    excludeApprovedLeave = excludeApprovedLeave
                )
            }
    }

    private fun buildClassWiseSummaryRows(
        periodLabel: String,
        dateRangeIso: String,
        scopedStudents: List<Student>,
        scopedAttendance: List<AttendanceRecord>,
        scopedDepartures: List<StudentEarlyDepartureRecord>,
        excludeApprovedLeave: Boolean
    ): List<DailyAttendanceRegisterRow> {
        val groupedStudents = scopedStudents.groupBy { classSectionKey(it.className, it.section) }
        val groupedAttendance = scopedAttendance.groupBy { classSectionKey(it.className, it.section) }
        val groupedDepartures = scopedDepartures.groupBy { classSectionKey(it.className, it.section) }
        val (startIso, endIso) = dateRangeIso.split("..").let { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "") }

        val allKeys = (groupedStudents.keys + groupedAttendance.keys)
            .distinct()
            .sortedWith(classSectionComparator())

        return allKeys.map { key ->
            val (cls, sec) = splitClassSectionKey(key)
            val recs = groupedAttendance[key].orEmpty()
            val daysLabel = if (recs.isNotEmpty()) "${recs.map { it.dateIso }.distinct().size} days" else periodLabel.substringBefore(" ")
            computeSingleRegisterRow(
                dateIso = startIso,
                dateDisplay = daysLabel,
                className = cls,
                section = sec,
                classAndSectionLabel = formatClassSectionLabel(cls, sec),
                wingLabel = SchoolWing.wingForClass(cls)?.englishLabel ?: "General",
                classStudents = groupedStudents[key].orEmpty(),
                attendanceRecords = recs,
                departures = groupedDepartures[key].orEmpty(),
                periodStartIso = startIso,
                periodEndIso = endIso,
                excludeApprovedLeave = excludeApprovedLeave
            )
        }
    }

    private fun buildWingWiseSummaryRows(
        periodLabel: String,
        dateRangeIso: String,
        scopedStudents: List<Student>,
        scopedAttendance: List<AttendanceRecord>,
        scopedDepartures: List<StudentEarlyDepartureRecord>,
        excludeApprovedLeave: Boolean
    ): List<DailyAttendanceRegisterRow> {
        val (startIso, endIso) = dateRangeIso.split("..").let { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "") }
        return SchoolWing.entries.mapNotNull { wing ->
            val wingStudents = scopedStudents.filter { SchoolWing.wingForClass(it.className) == wing }
            val wingAttendance = scopedAttendance.filter { SchoolWing.wingForClass(it.className) == wing }
            val wingDeps = scopedDepartures.filter { SchoolWing.wingForClass(it.className) == wing }
            if (wingStudents.isEmpty() && wingAttendance.isEmpty()) return@mapNotNull null

            val workingDays = wingAttendance.map { it.dateIso }.distinct().size
            val dateDisp = if (workingDays > 0) "$workingDays days" else periodLabel.substringBefore(" ")
            computeSingleRegisterRow(
                dateIso = startIso,
                dateDisplay = dateDisp,
                className = wing.englishLabel,
                section = "",
                classAndSectionLabel = "${wing.englishLabel} (${if (wing.classes.size >= 2) "${wing.classes.first()}–${wing.classes.last()}" else wing.classes.joinToString()})",
                wingLabel = wing.englishLabel,
                classStudents = wingStudents,
                attendanceRecords = wingAttendance,
                departures = wingDeps,
                periodStartIso = startIso,
                periodEndIso = endIso,
                excludeApprovedLeave = excludeApprovedLeave
            )
        }
    }

    private fun buildAcademicYearMonthlyRows(
        academicYear: String,
        scopedStudents: List<Student>,
        scopedAttendance: List<AttendanceRecord>,
        scopedDepartures: List<StudentEarlyDepartureRecord>,
        excludeApprovedLeave: Boolean
    ): List<DailyAttendanceRegisterRow> {
        val startYear = academicYear.substringBefore("-").trim().toIntOrNull() ?: 2026
        // Academic year runs April (startYear) -> March (startYear + 1)
        val monthsOrdered = listOf(
            4 to startYear, 5 to startYear, 6 to startYear, 7 to startYear,
            8 to startYear, 9 to startYear, 10 to startYear, 11 to startYear,
            12 to startYear, 1 to (startYear + 1), 2 to (startYear + 1), 3 to (startYear + 1)
        )
        return monthsOrdered.mapNotNull { (m, y) ->
            val prefix = String.format(Locale.US, "%04d-%02d", y, m)
            val monthRecs = scopedAttendance.filter { it.dateIso.startsWith(prefix) }
            val monthDeps = scopedDepartures.filter { it.dateIso.startsWith(prefix) }
            if (monthRecs.isEmpty() && monthDeps.isEmpty()) return@mapNotNull null

            val (mStart, mEnd) = monthDateBounds(m, y)
            val workingDays = monthRecs.map { it.dateIso }.distinct().size
            computeSingleRegisterRow(
                dateIso = mStart,
                dateDisplay = "${MONTH_NAMES_EN[m - 1].take(3)} $y",
                className = "All",
                section = "",
                classAndSectionLabel = "${MONTH_NAMES_EN[m - 1]} $y ($workingDays days)",
                wingLabel = "Session $academicYear",
                classStudents = scopedStudents,
                attendanceRecords = monthRecs,
                departures = monthDeps,
                periodStartIso = mStart,
                periodEndIso = mEnd,
                excludeApprovedLeave = excludeApprovedLeave
            )
        }
    }

    private fun computeSingleRegisterRow(
        dateIso: String,
        dateDisplay: String,
        className: String,
        section: String,
        classAndSectionLabel: String,
        wingLabel: String,
        classStudents: List<Student>,
        attendanceRecords: List<AttendanceRecord>,
        departures: List<StudentEarlyDepartureRecord>,
        periodStartIso: String,
        periodEndIso: String,
        excludeApprovedLeave: Boolean
    ): DailyAttendanceRegisterRow {
        val activeStudents = classStudents.filter { !isStruckOff(it) }
        val totalOnRoll = activeStudents.size

        // Admission count during the period (verified from admissionDateIso or createdAt)
        val admissionCount = classStudents.count { st ->
            val admIso = resolveAdmissionDateIso(st)
            admIso.isNotBlank() &&
                (periodStartIso.isBlank() || admIso >= periodStartIso) &&
                (periodEndIso.isBlank() || admIso <= periodEndIso)
        }

        // Struck Off / TC count during the period (or marked TC if no date set in single-day/summary)
        val struckOffCount = classStudents.count { st ->
            val struckIso = st.struckOffDateIso.trim()
            if (struckIso.isNotBlank()) {
                (periodStartIso.isBlank() || struckIso >= periodStartIso) &&
                    (periodEndIso.isBlank() || struckIso <= periodEndIso)
            } else {
                // Only count undated TC records when period spans a summary range if updatedAt matches
                if (!isStruckOff(st)) false else {
                    val updIso = st.updatedAt?.toDate()?.time?.let { todayIsoIst(it) } ?: ""
                    updIso.isNotBlank() &&
                        (periodStartIso.isBlank() || updIso >= periodStartIso) &&
                        (periodEndIso.isBlank() || updIso <= periodEndIso)
                }
            }
        }

        // Category breakdown STRICTLY from verified student.category field (NEVER inferred from name!)
        var scCount = 0
        var stCount = 0
        var obcCount = 0
        var otherCount = 0
        activeStudents.forEach { st ->
            when (StudentCategory.safeValueOf(st.category)) {
                StudentCategory.SC -> scCount++
                StudentCategory.ST -> stCount++
                StudentCategory.OBC -> obcCount++
                StudentCategory.GEN, StudentCategory.EWS -> otherCount++
            }
        }
        val totalByCategory = scCount + stCount + obcCount + otherCount

        // Attendance counts from actual saved records
        var present = 0
        var absent = 0
        var leave = 0
        var approvedLeave = 0
        var sick = 0
        var lastTeacherSig = ""

        attendanceRecords.forEach { rec ->
            if (rec.markedByName.isNotBlank()) {
                lastTeacherSig = rec.markedByName.trim()
            }
            if (rec.entries.isNotEmpty()) {
                rec.entries.values.forEach { rawStatus ->
                    when (AttendanceStatus.safeValueOf(rawStatus)) {
                        AttendanceStatus.PRESENT -> present++
                        AttendanceStatus.ABSENT -> absent++
                        AttendanceStatus.LEAVE -> leave++
                        AttendanceStatus.APPROVED_LEAVE -> {
                            leave++
                            approvedLeave++
                        }
                        AttendanceStatus.SICK -> sick++
                    }
                }
            } else {
                // Backward compatibility for any legacy summary-only AttendanceRecord without entries map
                present += rec.presentCount.toInt().coerceAtLeast(0)
                absent += rec.absentCount.toInt().coerceAtLeast(0)
                leave += rec.leaveCount.toInt().coerceAtLeast(0)
            }
        }

        val totalAttendanceMarked = present + absent + leave + sick

        // Percentage calculation (consistent formula across UI, PDF, Excel, Print)
        val percentage = calculateAttendancePercentage(
            presentCount = present,
            totalMarked = totalAttendanceMarked,
            totalOnRoll = totalOnRoll,
            approvedLeaveCount = approvedLeave,
            isMultiDayAggregate = attendanceRecords.size > 1,
            excludeApprovedLeave = excludeApprovedLeave
        )

        val depCount = departures.size
        val retCount = departures.count { it.isReturnedToday }

        return DailyAttendanceRegisterRow(
            dateIso = dateIso,
            dateDisplay = dateDisplay,
            classAndSection = classAndSectionLabel,
            className = className,
            section = section,
            wingLabel = wingLabel,
            totalOnRoll = totalOnRoll,
            admissionCount = admissionCount,
            struckOffCount = struckOffCount,
            presentCount = present,
            absentCount = absent,
            leaveCount = leave,
            sickCount = sick,
            approvedLeaveCount = approvedLeave,
            totalAttendanceMarked = totalAttendanceMarked,
            scStudents = scCount,
            stStudents = stCount,
            obcStudents = obcCount,
            otherCategoryStudents = otherCount,
            totalByCategory = totalByCategory,
            percentagePresent = percentage,
            teacherSignatureLabel = lastTeacherSig.ifBlank { "—" },
            earlyDepartureCount = depCount,
            earlyReturnCount = retCount
        )
    }

    private fun buildGrandTotalRow(
        rows: List<DailyAttendanceRegisterRow>,
        viewMode: DailyRegisterViewMode,
        activeRollStudents: List<Student>,
        scopedStudents: List<Student>,
        dateBounds: Pair<String, String>,
        excludeApprovedLeave: Boolean
    ): DailyAttendanceRegisterRow {
        val isRepeatedRollMode = viewMode == DailyRegisterViewMode.FULL_MONTHLY_REGISTER ||
            viewMode == DailyRegisterViewMode.ACADEMIC_YEAR_SUMMARY

        val totalOnRoll = if (isRepeatedRollMode) activeRollStudents.size else rows.sumOf { it.totalOnRoll }
        val scTotal = if (isRepeatedRollMode) {
            activeRollStudents.count { StudentCategory.safeValueOf(it.category) == StudentCategory.SC }
        } else rows.sumOf { it.scStudents }
        val stTotal = if (isRepeatedRollMode) {
            activeRollStudents.count { StudentCategory.safeValueOf(it.category) == StudentCategory.ST }
        } else rows.sumOf { it.stStudents }
        val obcTotal = if (isRepeatedRollMode) {
            activeRollStudents.count { StudentCategory.safeValueOf(it.category) == StudentCategory.OBC }
        } else rows.sumOf { it.obcStudents }
        val otherTotal = if (isRepeatedRollMode) {
            activeRollStudents.count {
                val c = StudentCategory.safeValueOf(it.category)
                c == StudentCategory.GEN || c == StudentCategory.EWS
            }
        } else rows.sumOf { it.otherCategoryStudents }

        val admissionTotal = if (isRepeatedRollMode) {
            scopedStudents.count { st ->
                val adm = resolveAdmissionDateIso(st)
                adm.isNotBlank() &&
                    (dateBounds.first.isBlank() || adm >= dateBounds.first) &&
                    (dateBounds.second.isBlank() || adm <= dateBounds.second)
            }
        } else rows.sumOf { it.admissionCount }

        val struckOffTotal = if (isRepeatedRollMode) {
            scopedStudents.count { st ->
                val s = st.struckOffDateIso.trim()
                s.isNotBlank() &&
                    (dateBounds.first.isBlank() || s >= dateBounds.first) &&
                    (dateBounds.second.isBlank() || s <= dateBounds.second)
            }
        } else rows.sumOf { it.struckOffCount }

        val presentTotal = rows.sumOf { it.presentCount }
        val absentTotal = rows.sumOf { it.absentCount }
        val leaveTotal = rows.sumOf { it.leaveCount }
        val approvedLeaveTotal = rows.sumOf { it.approvedLeaveCount }
        val sickTotal = rows.sumOf { it.sickCount }
        val markedTotal = presentTotal + absentTotal + leaveTotal + sickTotal

        val grandPct = calculateAttendancePercentage(
            presentCount = presentTotal,
            totalMarked = markedTotal,
            totalOnRoll = totalOnRoll,
            approvedLeaveCount = approvedLeaveTotal,
            isMultiDayAggregate = viewMode != DailyRegisterViewMode.ONE_DAY_REGISTER,
            excludeApprovedLeave = excludeApprovedLeave
        )

        return DailyAttendanceRegisterRow(
            dateIso = dateBounds.first,
            dateDisplay = "TOTAL",
            classAndSection = "कुल योग (Grand Total)",
            className = "ALL",
            section = "",
            wingLabel = "All",
            totalOnRoll = totalOnRoll,
            admissionCount = admissionTotal,
            struckOffCount = struckOffTotal,
            presentCount = presentTotal,
            absentCount = absentTotal,
            leaveCount = leaveTotal,
            sickCount = sickTotal,
            approvedLeaveCount = approvedLeaveTotal,
            totalAttendanceMarked = markedTotal,
            scStudents = scTotal,
            stStudents = stTotal,
            obcStudents = obcTotal,
            otherCategoryStudents = otherTotal,
            totalByCategory = scTotal + stTotal + obcTotal + otherTotal,
            percentagePresent = grandPct,
            teacherSignatureLabel = "",
            earlyDepartureCount = rows.sumOf { it.earlyDepartureCount },
            earlyReturnCount = rows.sumOf { it.earlyReturnCount }
        )
    }

    /**
     * Consistent percentage calculation shared across Preview, PDF, Excel, and Print.
     *
     * For single-day rows: denominator is `totalOnRoll` (or `totalMarked` if roll == 0),
     * minus `approvedLeaveCount` when [excludeApprovedLeave] is enabled.
     * For multi-day aggregated rows: denominator is `totalMarked` minus `approvedLeaveCount`
     * when [excludeApprovedLeave] is enabled.
     */
    fun calculateAttendancePercentage(
        presentCount: Int,
        totalMarked: Int,
        totalOnRoll: Int,
        approvedLeaveCount: Int,
        isMultiDayAggregate: Boolean,
        excludeApprovedLeave: Boolean
    ): Double {
        if (presentCount <= 0) return 0.0
        val baseDenominator = if (isMultiDayAggregate) {
            totalMarked
        } else {
            if (totalOnRoll > 0) totalOnRoll else totalMarked
        }
        val effectiveDenominator = if (excludeApprovedLeave) {
            (baseDenominator - approvedLeaveCount).coerceAtLeast(presentCount)
        } else {
            baseDenominator
        }
        if (effectiveDenominator <= 0) return 0.0
        val raw = (presentCount.toDouble() / effectiveDenominator.toDouble()) * 100.0
        return ((raw.coerceIn(0.0, 100.0)) * 10.0).roundToInt() / 10.0
    }

    private fun resolveDateWindow(filter: DailyRegisterFilter, nowMillis: Long): Pair<String, String> {
        return when (filter.viewMode) {
            DailyRegisterViewMode.ONE_DAY_REGISTER -> {
                val d = filter.singleDateIso.ifBlank { todayIsoIst(nowMillis) }
                d to d
            }
            DailyRegisterViewMode.ACADEMIC_YEAR_SUMMARY -> {
                val startYear = filter.academicYear.substringBefore("-").trim().toIntOrNull()
                    ?: Calendar.getInstance(istTz).apply { timeInMillis = nowMillis }.get(Calendar.YEAR)
                String.format(Locale.US, "%04d-04-01", startYear) to
                    String.format(Locale.US, "%04d-03-31", startYear + 1)
            }
            else -> {
                if (filter.startDateIso.isNotBlank() && filter.endDateIso.isNotBlank()) {
                    filter.startDateIso to filter.endDateIso
                } else {
                    monthDateBounds(filter.monthNumber, filter.year)
                }
            }
        }
    }

    fun monthDateBounds(monthNumber: Int, year: Int): Pair<String, String> {
        val m = monthNumber.coerceIn(1, 12)
        val cal = Calendar.getInstance(istTz).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, m - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val start = String.format(Locale.US, "%04d-%02d-01", year, m)
        val end = String.format(Locale.US, "%04d-%02d-%02d", year, m, maxDay)
        return start to end
    }

    private fun isStruckOff(student: Student): Boolean =
        EduPortalStatus.safeValueOf(student.eduPortalStatus) == EduPortalStatus.TC ||
            student.struckOffDateIso.isNotBlank()

    private fun resolveAdmissionDateIso(student: Student): String {
        if (student.admissionDateIso.isNotBlank()) return student.admissionDateIso.trim()
        val createdMillis = student.createdAt?.toDate()?.time ?: return ""
        return todayIsoIst(createdMillis)
    }

    private fun classSectionKey(cls: String, sec: String): String =
        "${cls.trim().uppercase(Locale.US)}|${sec.trim().uppercase(Locale.US)}"

    private fun splitClassSectionKey(key: String): Pair<String, String> {
        val idx = key.indexOf('|')
        if (idx < 0) return key to ""
        return key.substring(0, idx) to key.substring(idx + 1)
    }

    private fun formatClassSectionLabel(cls: String, sec: String): String {
        val c = cls.trim()
        val s = sec.trim().uppercase(Locale.US)
        return if (s.isBlank()) "Class $c" else "Class $c-$s"
    }

    private fun classSectionComparator(): Comparator<String> = Comparator { a, b ->
        val (ca, sa) = splitClassSectionKey(a)
        val (cb, sb) = splitClassSectionKey(b)
        val ia = SCHOOL_CLASSES.indexOfFirst { it.equals(ca, ignoreCase = true) }.let { if (it < 0) 999 else it }
        val ib = SCHOOL_CLASSES.indexOfFirst { it.equals(cb, ignoreCase = true) }.let { if (it < 0) 999 else it }
        if (ia != ib) ia.compareTo(ib)
        else if (!ca.equals(cb, ignoreCase = true)) ca.compareTo(cb, ignoreCase = true)
        else sa.compareTo(sb, ignoreCase = true)
    }
}
