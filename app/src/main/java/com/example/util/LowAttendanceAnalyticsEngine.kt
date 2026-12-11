package com.example.util

import com.example.data.model.AttendanceBand
import com.example.data.model.AttendanceNoticeStatus
import com.example.data.model.AttendancePolicyConfig
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.ClassLowAttendanceStat
import com.example.data.model.EduPortalStatus
import com.example.data.model.LowAttendanceDashboardSummary
import com.example.data.model.LowAttendanceFilterState
import com.example.data.model.NoticeLanguage
import com.example.data.model.PercentageFilterMode
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.Student
import com.example.data.model.StudentAttendanceAnalysisRow
import com.example.data.model.StudentAttendanceDayEntry
import com.example.data.model.StudentAttendanceNotice
import com.example.data.model.StudentDayAttendanceState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Policy-compliant Low Attendance Analytics & Notice Eligibility Engine.
 *
 * Formula:
 *   Attendance Percentage = (Total Days Present / Total Applicable Working Days) × 100
 *
 * Rules enforced:
 * 1. Excludes Sundays and configured non-working holiday dates.
 * 2. Deduplicates attendance records per (dateIso, className, section) keeping the latest entry.
 * 3. Never treats unmarked days (no submitted class register or student not yet enrolled) as Absent.
 * 4. Excludes days prior to a student's first enrolled/admission date in the class.
 * 5. Handles transferred/withdrawn students (EduPortalStatus.TC) cleanly without false notices.
 * 6. Distinguishes Present, Absent, Approved Leave, and Not Marked; respects Super Admin's
 *    `excludeApprovedLeaveFromDenominator` policy flag.
 * 7. Guards against daily duplicate notices using configurable cooldown days and highlights
 *    follow-up when a student remains below threshold after a prior notice.
 */
object LowAttendanceAnalyticsEngine {

    const val DEFAULT_HINDI_HEADING = "न्यून उपस्थिति के संबंध में सूचना"
    const val DEFAULT_ENGLISH_HEADING = "Notice Regarding Low Attendance"

    fun buildAnalysisRows(
        students: List<Student>,
        attendanceRecords: List<AttendanceRecord>,
        notices: List<StudentAttendanceNotice>,
        policy: AttendancePolicyConfig = AttendancePolicyConfig(),
        startDateIso: String = "",
        endDateIso: String = "",
        todayIso: String = currentDateIso()
    ): List<StudentAttendanceAnalysisRow> {
        // 1. Deduplicate attendance records per (dateIso, normalizedClass, normalizedSection)
        //    and filter out Sundays, holidays, and out-of-range dates.
        val validDedupedRecords = deduplicateValidWorkingRecords(
            records = attendanceRecords,
            holidayDatesIso = policy.holidayDatesIso,
            startDateIso = startDateIso,
            endDateIso = endDateIso
        )

        // Group records by (normalizedClass, normalizedSection)
        val recordsByClassSection: Map<ClassSectionKey, List<AttendanceRecord>> =
            validDedupedRecords.groupBy { ClassSectionKey(it.className, it.section) }
                .mapValues { (_, list) -> list.sortedBy { it.dateIso } }

        // Group notices by studentId, sorted newest first
        val noticesByStudent: Map<String, List<StudentAttendanceNotice>> =
            notices.groupBy { it.studentId }
                .mapValues { (_, list) ->
                    list.sortedWith(
                        compareByDescending<StudentAttendanceNotice> { it.noticeDateIso }
                            .thenByDescending { it.updatedAt?.seconds ?: 0L }
                    )
                }

        return students.map { student ->
            val key = ClassSectionKey(student.className, student.section)
            val classRecords = recordsByClassSection[key].orEmpty()
            val isTransferred = EduPortalStatus.safeValueOf(student.eduPortalStatus) == EduPortalStatus.TC

            // Determine earliest applicable enrollment date for this student:
            // If the student was admitted mid-session (appears only from a later date onward),
            // days strictly before their first recorded appearance are excluded from their denominator.
            val firstMarkedDateIso = classRecords.firstOrNull { student.id in it.entries }?.dateIso
            val lastMarkedDateIso = if (isTransferred) {
                classRecords.lastOrNull { student.id in it.entries }?.dateIso
            } else {
                null
            }

            var present = 0
            var absent = 0
            var approvedLeave = 0
            var unmarked = 0
            val history = mutableListOf<StudentAttendanceDayEntry>()

            for (record in classRecords) {
                if (firstMarkedDateIso != null && record.dateIso < firstMarkedDateIso) {
                    // Before student's admission / first enrollment in this class — exclude from working days
                    continue
                }
                if (lastMarkedDateIso != null && record.dateIso > lastMarkedDateIso) {
                    // After student's withdrawal / transfer — exclude from working days
                    continue
                }

                val rawStatus = record.entries[student.id]
                if (rawStatus.isNullOrBlank()) {
                    // Attendance was not marked for this student on this day — never count as absent
                    unmarked++
                    history.add(
                        StudentAttendanceDayEntry(
                            dateIso = record.dateIso,
                            state = StudentDayAttendanceState.NOT_MARKED,
                            markedByName = record.markedByName,
                            markedByRole = record.role
                        )
                    )
                } else {
                    when (AttendanceStatus.safeValueOf(rawStatus)) {
                        AttendanceStatus.PRESENT -> {
                            present++
                            history.add(
                                StudentAttendanceDayEntry(
                                    dateIso = record.dateIso,
                                    state = StudentDayAttendanceState.PRESENT,
                                    markedByName = record.markedByName,
                                    markedByRole = record.role
                                )
                            )
                        }
                        AttendanceStatus.ABSENT -> {
                            absent++
                            history.add(
                                StudentAttendanceDayEntry(
                                    dateIso = record.dateIso,
                                    state = StudentDayAttendanceState.ABSENT,
                                    markedByName = record.markedByName,
                                    markedByRole = record.role
                                )
                            )
                        }
                        AttendanceStatus.LEAVE,
                        AttendanceStatus.APPROVED_LEAVE,
                        AttendanceStatus.SICK -> {
                            approvedLeave++
                            history.add(
                                StudentAttendanceDayEntry(
                                    dateIso = record.dateIso,
                                    state = StudentDayAttendanceState.APPROVED_LEAVE,
                                    markedByName = record.markedByName,
                                    markedByRole = record.role
                                )
                            )
                        }
                    }
                }
            }

            // Applicable working days denominator (excludes unmarked days & optionally approved leaves)
            val workingDays = if (policy.excludeApprovedLeaveFromDenominator) {
                present + absent
            } else {
                present + absent + approvedLeave
            }

            val percentage = if (workingDays > 0) {
                ((present.toDouble() / workingDays.toDouble()) * 10000.0).roundToInt() / 100.0
            } else {
                0.0
            }

            val band = categorize(workingDays = workingDays, percentage = percentage, policy = policy)
            val studentNotices = noticesByStudent[student.id].orEmpty()
            val latestNotice = studentNotices.firstOrNull()

            val effectiveStatus: AttendanceNoticeStatus? = when {
                latestNotice != null -> latestNotice.statusEnum
                band == AttendanceBand.LOW_NOTICE_REQUIRED && !isTransferred -> AttendanceNoticeStatus.NOTICE_REQUIRED
                else -> null
            }

            // Highlight for follow-up if student still remains below threshold after an issued/shared/acknowledged notice
            val requiresFollowUp = !isTransferred &&
                band == AttendanceBand.LOW_NOTICE_REQUIRED &&
                latestNotice != null &&
                latestNotice.statusEnum in setOf(
                    AttendanceNoticeStatus.ISSUED,
                    AttendanceNoticeStatus.SHARED_WITH_PARENT,
                    AttendanceNoticeStatus.ACKNOWLEDGED
                ) &&
                (latestNotice.followUpDateIso.isNotBlank() && todayIso >= latestNotice.followUpDateIso ||
                    daysBetweenIso(latestNotice.noticeDateIso, todayIso) >= policy.noticeFollowUpCooldownDays.coerceAtLeast(1))

            StudentAttendanceAnalysisRow(
                student = student,
                workingDays = workingDays,
                presentDays = present,
                absentDays = absent,
                approvedLeaveDays = approvedLeave,
                unmarkedDays = unmarked,
                attendancePercentage = percentage,
                band = band,
                isTransferredOrWithdrawn = isTransferred,
                effectiveNoticeStatus = effectiveStatus,
                latestNotice = latestNotice,
                noticeHistory = studentNotices,
                requiresFollowUp = requiresFollowUp,
                dayHistory = history.sortedByDescending { it.dateIso }
            )
        }
    }

    fun deduplicateValidWorkingRecords(
        records: List<AttendanceRecord>,
        holidayDatesIso: Set<String>,
        startDateIso: String = "",
        endDateIso: String = ""
    ): List<AttendanceRecord> {
        val byKey = LinkedHashMap<String, AttendanceRecord>()
        for (rec in records) {
            val d = rec.dateIso.trim()
            if (d.length != 10) continue
            if (startDateIso.isNotBlank() && d < startDateIso) continue
            if (endDateIso.isNotBlank() && d > endDateIso) continue
            if (d in holidayDatesIso) continue
            if (isSundayIso(d)) continue
            if (rec.entries.isEmpty()) continue

            val dedupKey = "${d}_${rec.className.trim().uppercase(Locale.ROOT)}_${rec.section.trim().uppercase(Locale.ROOT)}"
            val existing = byKey[dedupKey]
            if (existing == null || (rec.updatedAt?.seconds ?: 0L) >= (existing.updatedAt?.seconds ?: 0L)) {
                byKey[dedupKey] = rec
            }
        }
        return byKey.values.toList()
    }

    fun categorize(
        workingDays: Int,
        percentage: Double,
        policy: AttendancePolicyConfig
    ): AttendanceBand = when {
        workingDays <= 0 -> AttendanceBand.NOT_ENOUGH_DATA
        percentage >= policy.goodThresholdPercent -> AttendanceBand.EXCELLENT
        percentage >= policy.watchThresholdPercent -> AttendanceBand.GOOD
        percentage >= policy.lowThresholdPercent -> AttendanceBand.SATISFACTORY_WATCH
        else -> AttendanceBand.LOW_NOTICE_REQUIRED
    }

    fun applyFilters(
        rows: List<StudentAttendanceAnalysisRow>,
        filter: LowAttendanceFilterState
    ): List<StudentAttendanceAnalysisRow> {
        val nameQ = filter.studentNameQuery.trim().lowercase(Locale.ROOT)
        val rollQ = filter.rollNumberQuery.trim().lowercase(Locale.ROOT)
        val filtered = rows.filter { row ->
            if (!filter.includeTransferred && row.isTransferredOrWithdrawn) return@filter false
            if (filter.selectedClass.isNotBlank() &&
                !row.student.className.equals(filter.selectedClass, ignoreCase = true)
            ) return@filter false
            if (filter.selectedSection.isNotBlank() &&
                !row.student.section.equals(filter.selectedSection, ignoreCase = true)
            ) return@filter false
            if (nameQ.isNotBlank() &&
                !row.student.name.lowercase(Locale.ROOT).contains(nameQ) &&
                !row.student.fatherName.lowercase(Locale.ROOT).contains(nameQ) &&
                !row.student.scholarNo.lowercase(Locale.ROOT).contains(nameQ)
            ) return@filter false
            if (rollQ.isNotBlank() &&
                !row.student.rollNo.lowercase(Locale.ROOT).contains(rollQ) &&
                !row.student.scholarNo.lowercase(Locale.ROOT).contains(rollQ)
            ) return@filter false
            if (filter.genderFilter.isNotBlank() &&
                !row.student.gender.equals(filter.genderFilter, ignoreCase = true)
            ) return@filter false
            if (filter.noticeStatusFilter.isNotBlank()) {
                val eff = row.effectiveNoticeStatus?.name.orEmpty()
                if (!eff.equals(filter.noticeStatusFilter, ignoreCase = true)) return@filter false
            }
            when (filter.percentageMode) {
                PercentageFilterMode.ALL -> true
                PercentageFilterMode.BELOW_70 -> row.band == AttendanceBand.LOW_NOTICE_REQUIRED
                PercentageFilterMode.BAND_70_79 -> row.band == AttendanceBand.SATISFACTORY_WATCH
                PercentageFilterMode.BAND_80_89 -> row.band == AttendanceBand.GOOD
                PercentageFilterMode.ABOVE_90 -> row.band == AttendanceBand.EXCELLENT
            }
        }
        return if (filter.sortLowestFirst) {
            filtered.sortedWith(
                compareBy<StudentAttendanceAnalysisRow> { it.workingDays == 0 }
                    .thenBy { it.attendancePercentage }
                    .thenBy { it.student.className.toIntOrNull() ?: 99 }
                    .thenBy { it.student.section }
                    .thenBy { it.student.name.lowercase(Locale.ROOT) }
            )
        } else {
            filtered.sortedWith(
                compareByDescending<StudentAttendanceAnalysisRow> { it.workingDays > 0 }
                    .thenByDescending { it.attendancePercentage }
                    .thenBy { it.student.name.lowercase(Locale.ROOT) }
            )
        }
    }

    fun buildDashboardSummary(
        rows: List<StudentAttendanceAnalysisRow>,
        allNotices: List<StudentAttendanceNotice>
    ): LowAttendanceDashboardSummary {
        val activeRows = rows.filterNot { it.isTransferredOrWithdrawn }
        val classStats = activeRows
            .groupBy { it.student.className.trim() }
            .entries
            .sortedWith(compareBy({ it.key.toIntOrNull() ?: 99 }, { it.key }))
            .map { (cls, list) ->
                val marked = list.filter { it.workingDays > 0 }
                val avg = if (marked.isNotEmpty()) {
                    (marked.map { it.attendancePercentage }.average() * 100.0).roundToInt() / 100.0
                } else 0.0
                ClassLowAttendanceStat(
                    className = cls,
                    totalStudents = list.size,
                    lowAttendanceCount = list.count { it.band == AttendanceBand.LOW_NOTICE_REQUIRED },
                    watchCount = list.count { it.band == AttendanceBand.SATISFACTORY_WATCH },
                    goodCount = list.count { it.band == AttendanceBand.GOOD },
                    excellentCount = list.count { it.band == AttendanceBand.EXCELLENT },
                    averagePercentage = avg
                )
            }

        return LowAttendanceDashboardSummary(
            totalStudents = activeRows.size,
            above90Count = activeRows.count { it.band == AttendanceBand.EXCELLENT },
            band80To89Count = activeRows.count { it.band == AttendanceBand.GOOD },
            band70To79Count = activeRows.count { it.band == AttendanceBand.SATISFACTORY_WATCH },
            below70Count = activeRows.count { it.band == AttendanceBand.LOW_NOTICE_REQUIRED },
            unmarkedCount = activeRows.count { it.band == AttendanceBand.NOT_ENOUGH_DATA },
            requiringNoticeCount = activeRows.count {
                it.band == AttendanceBand.LOW_NOTICE_REQUIRED &&
                    (it.latestNotice == null || it.latestNotice.statusEnum == AttendanceNoticeStatus.NOTICE_REQUIRED || it.requiresFollowUp)
            },
            noticesGeneratedCount = allNotices.size,
            noticesPendingCount = allNotices.count { it.statusEnum.isPendingAction },
            noticesAcknowledgedCount = allNotices.count {
                it.statusEnum in setOf(AttendanceNoticeStatus.ACKNOWLEDGED, AttendanceNoticeStatus.RESOLVED)
            },
            followUpRequiredCount = activeRows.count { it.requiresFollowUp },
            classWiseStats = classStats
        )
    }

    /**
     * Prevents creating duplicate notices every day for the same student unless the cooldown
     * interval has passed or an authorized Admin/Principal explicitly overrides for follow-up.
     */
    fun canGenerateNewNotice(
        studentId: String,
        existingNotices: List<StudentAttendanceNotice>,
        todayIso: String = currentDateIso(),
        cooldownDays: Int = 7,
        forceAuthorized: Boolean = false
    ): Pair<Boolean, String?> {
        val studentNotices = existingNotices
            .filter { it.studentId == studentId && it.statusEnum != AttendanceNoticeStatus.RESOLVED }
            .sortedByDescending { it.noticeDateIso }

        val latest = studentNotices.firstOrNull() ?: return true to null
        if (latest.noticeDateIso == todayIso) {
            return false to "इस विद्यार्थी के लिए आज ($todayIso) पहले से सूचना (Notice #${latest.noticeNumber}) जारी की जा चुकी है।"
        }
        val daysElapsed = daysBetweenIso(latest.noticeDateIso, todayIso)
        if (!forceAuthorized && daysElapsed < cooldownDays) {
            return false to "पिछली सूचना ${latest.noticeDateIso} को बनी थी (${daysElapsed} दिन पूर्व)। डुप्लिकेट रोकने हेतु $cooldownDays दिन बाद या अधिकृत फॉलो-अप पर ही नई सूचना बनाएं।"
        }
        return true to null
    }

    fun generateNoticeNumber(dateIso: String, sequenceIndex: Int): String {
        val compact = dateIso.replace("-", "").take(8).ifBlank { "20260401" }
        val seq = sequenceIndex.coerceAtLeast(1).toString().padStart(3, '0')
        return "SVBP-ATT-$compact-$seq"
    }

    fun buildDefaultHindiBody(
        student: Student,
        workingDays: Int,
        presentDays: Int,
        absentDays: Int,
        attendancePercentage: Double,
        requiredThreshold: Double = 70.0
    ): String {
        val pctFormatted = String.format(Locale.US, "%.2f", attendancePercentage)
        val reqFormatted = if (requiredThreshold % 1.0 == 0.0) requiredThreshold.toInt().toString() else String.format(Locale.US, "%.1f", requiredThreshold)
        val guardian = student.fatherName.ifBlank { student.motherName }.ifBlank { "अभिभावक महोदय" }
        return buildString {
            appendLine("प्रिय $guardian जी,")
            appendLine()
            appendLine("आपको सूचित किया जाता है कि आपके पाल्य ${student.name} (कक्षा ${student.className}-${student.section}, रोल नं. ${student.rollNo.ifBlank { student.scholarNo.ifBlank { "—" } }}) की विद्यालय में उपस्थिति निर्धारित $reqFormatted% से कम ($pctFormatted%) है।")
            appendLine()
            appendLine("उपस्थिति विवरण: कुल कार्य दिवस: $workingDays | उपस्थित दिवस: $presentDays | अनुपस्थित दिवस: $absentDays | वर्तमान उपस्थिति: $pctFormatted% (न्यूनतम आवश्यक: $reqFormatted%)।")
            appendLine()
            append("नियमित उपस्थिति विद्यार्थी की शैक्षणिक प्रगति के लिए अत्यंत आवश्यक है। अतः कृपया विद्यार्थी की नियमित उपस्थिति सुनिश्चित करें तथा आवश्यकता होने पर विद्यालय में प्राचार्य / कक्षा शिक्षक से संपर्क करें।")
        }
    }

    fun buildDefaultEnglishBody(
        student: Student,
        workingDays: Int,
        presentDays: Int,
        absentDays: Int,
        attendancePercentage: Double,
        requiredThreshold: Double = 70.0
    ): String {
        val pctFormatted = String.format(Locale.US, "%.2f", attendancePercentage)
        val reqFormatted = if (requiredThreshold % 1.0 == 0.0) requiredThreshold.toInt().toString() else String.format(Locale.US, "%.1f", requiredThreshold)
        val guardian = student.fatherName.ifBlank { student.motherName }.ifBlank { "Parent / Guardian" }
        return buildString {
            appendLine("Dear $guardian,")
            appendLine()
            appendLine("This is to respectfully inform you that your ward ${student.name} (Class ${student.className}-${student.section}, Roll No. ${student.rollNo.ifBlank { student.scholarNo.ifBlank { "—" } }}) currently has an attendance of $pctFormatted%, which is below the required minimum of $reqFormatted%.")
            appendLine()
            appendLine("Attendance Summary: Applicable Working Days: $workingDays | Present Days: $presentDays | Absent Days: $absentDays | Current Attendance: $pctFormatted% (Minimum Required: $reqFormatted%).")
            appendLine()
            append("Regular attendance is essential for the student's academic progress and examination eligibility. You are kindly requested to ensure regular attendance and contact the Class Teacher or Principal's office if any support is needed.")
        }
    }

    fun buildShareableNoticeText(
        notice: StudentAttendanceNotice,
        schoolName: String = SCHOOL_FULL_NAME_HI
    ): String = buildString {
        appendLine(schoolName.ifBlank { SCHOOL_FULL_NAME_HI })
        appendLine(SCHOOL_FULL_NAME_EN)
        appendLine("────────────────────────")
        appendLine("सूचना क्रमांक / Notice No.: ${notice.noticeNumber}")
        appendLine("दिनांक / Date: ${notice.noticeDateIso}")
        appendLine("विद्यार्थी / Student: ${notice.studentName} (कक्षा ${notice.className}-${notice.section}, रोल: ${notice.rollNo.ifBlank { notice.scholarNo.ifBlank { "—" } }})")
        if (notice.guardianName.isNotBlank()) {
            appendLine("अभिभावक / Guardian: ${notice.guardianName}")
        }
        appendLine("उपस्थिति / Attendance: ${String.format(Locale.US, "%.2f", notice.attendancePercentage)}% (${notice.presentDays}/${notice.workingDays} दिन, अनुपस्थित: ${notice.absentDays})")
        appendLine("────────────────────────")
        when (notice.languageEnum) {
            NoticeLanguage.HINDI -> {
                appendLine(notice.noticeTitleHi.ifBlank { DEFAULT_HINDI_HEADING })
                appendLine()
                appendLine(notice.noticeBodyHi)
            }
            NoticeLanguage.ENGLISH -> {
                appendLine(notice.noticeTitleEn.ifBlank { DEFAULT_ENGLISH_HEADING })
                appendLine()
                appendLine(notice.noticeBodyEn)
            }
            NoticeLanguage.BILINGUAL -> {
                appendLine(notice.noticeTitleHi.ifBlank { DEFAULT_HINDI_HEADING })
                appendLine(notice.noticeBodyHi)
                appendLine()
                appendLine(notice.noticeTitleEn.ifBlank { DEFAULT_ENGLISH_HEADING })
                appendLine(notice.noticeBodyEn)
            }
        }
        appendLine()
        append("प्राचार्य / Principal — ${schoolName.ifBlank { SCHOOL_FULL_NAME_HI }}")
    }

    fun isSundayIso(dateIso: String): Boolean {
        val parsed = parseIsoDate(dateIso) ?: return false
        val cal = Calendar.getInstance().apply { time = parsed }
        return cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
    }

    fun daysBetweenIso(earlierIso: String, laterIso: String): Int {
        val d1 = parseIsoDate(earlierIso) ?: return 999
        val d2 = parseIsoDate(laterIso) ?: return 999
        return ((d2.time - d1.time) / 86_400_000L).toInt().coerceAtLeast(0)
    }

    fun addDaysToIso(dateIso: String, days: Int): String {
        val base = parseIsoDate(dateIso) ?: Date()
        val cal = Calendar.getInstance().apply {
            time = base
            add(Calendar.DAY_OF_YEAR, days)
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun currentDateIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun parseIsoDate(raw: String): Date? = runCatching {
        if (raw.length < 10) return null
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        sdf.parse(raw.substring(0, 10))
    }.getOrNull()
}
