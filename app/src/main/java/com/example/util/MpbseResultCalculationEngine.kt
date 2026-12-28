package com.example.util

import com.example.data.model.AnnualWeightageMode
import com.example.data.model.AttendanceRecord
import com.example.data.model.ExamTermType
import com.example.data.model.MpbseExamPolicyConfig
import com.example.data.model.MpbseStreamGroup
import com.example.data.model.MpbseSubjectBlueprint
import com.example.data.model.MpbseSubjectCatalog
import com.example.data.model.Student
import com.example.data.model.StudentCoScholasticRecord
import com.example.data.model.StudentStreamAssignment
import com.example.data.model.TermExamMarkRecord
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Pure-Kotlin MPBSE / DPI MP Class 9–12 Examination Result, Grading, Grace Marks,
 * Best-of-5, DPI Annual Weightage, Division, Class Rank, Attendance Auto-Fetch &
 * Number-to-Words Calculation Engine.
 */
object MpbseResultCalculationEngine {

    data class SubjectMarkSummary(
        val subjectCode: String,
        val subjectName: String,
        val isNsqfVocational: Boolean,
        val isAdditional: Boolean,
        val theoryMax: Double,
        val practicalMax: Double,
        val totalMax: Double,
        val minPassing: Double,
        val theoryObtained: Double,
        val practicalObtained: Double,
        val rawTotalObtained: Double,
        val graceApplied: Double,
        val finalTotalObtained: Double,
        val absent: Boolean,
        val percentage: Double,
        val grade: String,
        val distinction: Boolean,
        val passed: Boolean,
        val excludedByBestOfFive: Boolean = false,
        val remarkBadge: String = "", // DIST | * | SUPP | AB | BEST-5 EX | PASS
        val totalInWordsEn: String = "",
        val quarterlyObtained: Double? = null,
        val halfYearlyObtained: Double? = null,
        val preBoardObtained: Double? = null,
        val annualObtained: Double? = null
    )

    data class StudentAttendanceSummary(
        val presentDays: Int,
        val totalWorkingDays: Int,
        val percentage: Double
    ) {
        val displayRatio: String
            get() = if (totalWorkingDays > 0) "$presentDays / $totalWorkingDays (${String.format(Locale.US, "%.1f", percentage)}%)"
            else "0 / 0"
    }

    data class StudentMpbseReportCard(
        val student: Student,
        val stream: MpbseStreamGroup,
        val streamAssignment: StudentStreamAssignment?,
        val coScholastic: StudentCoScholasticRecord?,
        val attendance: StudentAttendanceSummary,
        val examTerm: ExamTermType,
        val weightageModeUsed: AnnualWeightageMode,
        val subjects: List<SubjectMarkSummary>,
        val countedSubjectsCount: Int,
        val grandObtained: Double,
        val grandMax: Double,
        val percentage: Double,
        val overallGrade: String,
        val divisionHi: String,
        val divisionEn: String,
        val resultStatus: String, // PASS | SUPPLEMENTARY | FAIL | PROMOTED
        val resultStatusHi: String,
        val failedSubjectNames: List<String>,
        val totalGraceUsed: Double,
        val bestOfFiveApplied: Boolean,
        val classRank: Int = 0,
        val approvalStatus: String = "DRAFT",
        val approvedByName: String = ""
    )

    fun gradeForPercentage(pct: Double): String = when {
        pct >= 90.0 -> "A+"
        pct >= 75.0 -> "A"
        pct >= 60.0 -> "B"
        pct >= 45.0 -> "C"
        pct >= 33.0 -> "D"
        else -> "E"
    }

    fun divisionForResult(percentage: Double, resultStatus: String): Pair<String, String> {
        if (resultStatus != "PASS" && resultStatus != "PROMOTED") {
            return when (resultStatus) {
                "SUPPLEMENTARY" -> "पूरक (Supplementary)" to "Supplementary"
                else -> "अनुत्तीर्ण (Fail)" to "Fail"
            }
        }
        return when {
            percentage >= 60.0 -> "प्रथम श्रेणी" to "First Division"
            percentage >= 45.0 -> "द्वितीय श्रेणी" to "Second Division"
            percentage >= 33.0 -> "तृतीय श्रेणी" to "Third Division"
            else -> "उत्तीर्ण" to "Pass"
        }
    }

    /**
     * Validates split marks entry in real time so Theory never exceeds TheoryMax and
     * Practical/Project never exceeds PracticalMax.
     */
    fun validateSplitMarks(
        theoryRaw: Double,
        practicalRaw: Double,
        theoryMax: Double,
        practicalMax: Double
    ): String? {
        if (theoryRaw < 0.0 || practicalRaw < 0.0) {
            return "अंक शून्य से कम नहीं हो सकते (Marks cannot be negative)."
        }
        if (theoryMax > 0.0 && theoryRaw > theoryMax) {
            return "सैद्धांतिक (Theory) अंक ${theoryMax.toInt()} से अधिक नहीं हो सकते।"
        }
        if (practicalMax > 0.0 && practicalRaw > practicalMax) {
            return "प्रायोगिक/प्रोजेक्ट (Practical) अंक ${practicalMax.toInt()} से अधिक नहीं हो सकते।"
        }
        return null
    }

    /**
     * Auto-aggregates total working days and present days for a student from existing [AttendanceRecord]s,
     * excluding Sundays and configured [holidayDatesIso] non-working days and deduplicating same-date entries.
     */
    fun computeStudentAttendance(
        studentId: String,
        className: String,
        section: String,
        attendanceRecords: List<AttendanceRecord>,
        holidayDatesIso: Set<String> = emptySet()
    ): StudentAttendanceSummary {
        if (studentId.isBlank() || attendanceRecords.isEmpty()) {
            return StudentAttendanceSummary(0, 0, 0.0)
        }
        val validRecords = SchoolHolidayCalendarHelper.filterWorkingDayAttendanceRecords(
            records = attendanceRecords,
            holidayDatesIso = holidayDatesIso
        )
        var workingDays = 0
        var presentDays = 0
        val cleanClass = className.trim()
        val cleanSection = section.trim()
        validRecords.forEach { rec ->
            val classMatches = rec.className.trim().equals(cleanClass, ignoreCase = true) &&
                (cleanSection.isBlank() || rec.section.trim().equals(cleanSection, ignoreCase = true))
            val status = rec.entries[studentId]
            if (status != null) {
                workingDays++
                if (status.equals("PRESENT", ignoreCase = true) || status.equals("LATE", ignoreCase = true)) {
                    presentDays++
                }
            } else if (classMatches && rec.entries.isNotEmpty()) {
                // Class attendance was taken on this working day, though student entry wasn't marked
                workingDays++
            }
        }
        val pct = if (workingDays > 0) ((presentDays * 1000.0 / workingDays).roundToInt() / 10.0) else 0.0
        return StudentAttendanceSummary(presentDays = presentDays, totalWorkingDays = workingDays, percentage = pct)
    }

    /**
     * Evaluates a single student's full MPBSE Class 9–12 Report Card, applying:
     * - Split Theory + Practical/Project totals
     * - Optional DPI Weighted Annual Formula (Quarterly + Half-Yearly + Annual)
     * - Optional MPBSE Grace Marks (up to [MpbseExamPolicyConfig.maxGraceMarks], default 5, flagged with `*`)
     * - Optional Class 9–10 "Best of 5" (selects best 5 of 6 subjects)
     * - Distinction (`DIST` >= 75%), Passing status (`PASS`, `SUPPLEMENTARY` for 1–2 failed, `FAIL` for >=3), Division.
     */
    fun buildStudentReportCard(
        student: Student,
        allMarks: List<TermExamMarkRecord>,
        examTerm: ExamTermType,
        policy: MpbseExamPolicyConfig,
        streamAssignment: StudentStreamAssignment?,
        coScholastic: StudentCoScholasticRecord?,
        attendanceRecords: List<AttendanceRecord>,
        holidayDatesIso: Set<String> = emptySet()
    ): StudentMpbseReportCard {
        val studentMarks = allMarks.filter { it.studentId == student.id }
        val stream = streamAssignment?.streamEnum ?: MpbseStreamGroup.safeValueOf(null, student.className)
        val attendance = computeStudentAttendance(
            studentId = student.id,
            className = student.className,
            section = student.section,
            attendanceRecords = attendanceRecords,
            holidayDatesIso = holidayDatesIso
        )

        // Collect all distinct subjects from student's marks for the requested term (or across all terms if DPI weighted Annual)
        val relevantMarks = if (examTerm == ExamTermType.ANNUAL && policy.weightageModeEnum == AnnualWeightageMode.DPI_WEIGHTED) {
            studentMarks.filter {
                it.termEnum in setOf(ExamTermType.QUARTERLY, ExamTermType.HALF_YEARLY, ExamTermType.ANNUAL, ExamTermType.PRE_BOARD)
            }
        } else {
            studentMarks.filter { it.termEnum == examTerm }
        }

        // Index marks by normalized subject name across all terms for exam-wise summary table
        val bySubjectAllTerms = studentMarks.groupBy { normalizeSubjectKey(it.subjectName) }

        // Determine ordered subject keys
        val subjectKeysOrdered = linkedSetOf<String>()
        streamAssignment?.mainSubjects?.forEach { sub ->
            if (sub.isNotBlank()) subjectKeysOrdered.add(normalizeSubjectKey(sub))
        }
        relevantMarks.forEach { mk ->
            if (mk.subjectName.isNotBlank()) subjectKeysOrdered.add(normalizeSubjectKey(mk.subjectName))
        }
        if (streamAssignment?.additionalSubject?.isNotBlank() == true) {
            subjectKeysOrdered.add(normalizeSubjectKey(streamAssignment.additionalSubject))
        }

        // Build raw per-subject summaries
        val rawSummaries = subjectKeysOrdered.mapNotNull { subKey ->
            val allForSub = bySubjectAllTerms[subKey].orEmpty()
            val primaryRec = allForSub.firstOrNull { it.termEnum == examTerm }
                ?: if (examTerm == ExamTermType.ANNUAL && policy.weightageModeEnum == AnnualWeightageMode.DPI_WEIGHTED) {
                    allForSub.firstOrNull { it.termEnum == ExamTermType.ANNUAL }
                        ?: allForSub.firstOrNull { it.termEnum == ExamTermType.HALF_YEARLY }
                        ?: allForSub.firstOrNull()
                } else null

            if (primaryRec == null) return@mapNotNull null

            val blueprint = MpbseSubjectCatalog.findBlueprint(primaryRec.subjectCode.ifBlank { primaryRec.subjectName }, student.className)
            val resolvedCode = primaryRec.subjectCode.ifBlank { blueprint?.subjectCode ?: "---" }
            val resolvedName = primaryRec.subjectName.ifBlank { blueprint?.bilingualName ?: subKey }
            val isNsqf = blueprint?.isNsqfVocational == true ||
                resolvedName.contains("NSQF", ignoreCase = true) ||
                resolvedName.contains("व्यावसायिक", ignoreCase = true)
            val isAdditional = streamAssignment?.additionalSubject?.isNotBlank() == true &&
                normalizeSubjectKey(streamAssignment.additionalSubject) == subKey

            val qRec = allForSub.firstOrNull { it.termEnum == ExamTermType.QUARTERLY }
            val hyRec = allForSub.firstOrNull { it.termEnum == ExamTermType.HALF_YEARLY }
            val pbRec = allForSub.firstOrNull { it.termEnum == ExamTermType.PRE_BOARD }
            val anRec = allForSub.firstOrNull { it.termEnum == ExamTermType.ANNUAL }

            val totalMax = primaryRec.maxMarks.takeIf { it > 0.0 } ?: (blueprint?.totalMax ?: 100.0)
            val practicalMax = when {
                primaryRec.practicalMaxMarks > 0.0 -> primaryRec.practicalMaxMarks
                blueprint != null && totalMax >= 99.0 -> blueprint.practicalMax
                else -> 0.0
            }
            val theoryMax = when {
                primaryRec.theoryMaxMarks > 0.0 -> primaryRec.theoryMaxMarks
                practicalMax > 0.0 -> (totalMax - practicalMax).coerceAtLeast(0.0)
                else -> totalMax
            }
            val minPassing = primaryRec.passingMarks.takeIf { it > 0.0 } ?: ceil(totalMax * 0.33)

            val (computedObtained, theoryObt, practicalObt, isAbsent) = if (
                examTerm == ExamTermType.ANNUAL &&
                policy.weightageModeEnum == AnnualWeightageMode.DPI_WEIGHTED &&
                (qRec != null || hyRec != null) && anRec != null
            ) {
                val qPct = qRec?.let { if (it.absent || it.maxMarks <= 0.0) 0.0 else (it.obtainedMarks / it.maxMarks) * 100.0 }
                val hyPct = hyRec?.let { if (it.absent || it.maxMarks <= 0.0) 0.0 else (it.obtainedMarks / it.maxMarks) * 100.0 }
                val anPct = if (anRec.absent || anRec.maxMarks <= 0.0) 0.0 else (anRec.obtainedMarks / anRec.maxMarks) * 100.0
                val wQ = if (qPct != null) policy.quarterlyWeightPct.coerceAtLeast(0) else 0
                val wHy = if (hyPct != null) policy.halfYearlyWeightPct.coerceAtLeast(0) else 0
                val wAn = policy.annualWeightPct.coerceAtLeast(1)
                val wSum = (wQ + wHy + wAn).coerceAtLeast(1)
                val weightedPct = ((qPct ?: 0.0) * wQ + (hyPct ?: 0.0) * wHy + anPct * wAn) / wSum.toDouble()
                val weightedMarks = ((weightedPct / 100.0) * totalMax).roundToInt().toDouble().coerceIn(0.0, totalMax)
                val pObt = anRec.practicalMarks.coerceIn(0.0, practicalMax)
                val tObt = (weightedMarks - pObt).coerceIn(0.0, theoryMax)
                Quadruple(weightedMarks, tObt, pObt, anRec.absent)
            } else {
                val abs = primaryRec.absent
                val rawTot = if (abs) 0.0 else primaryRec.obtainedMarks.coerceIn(0.0, totalMax)
                val pObt = if (abs) 0.0 else primaryRec.practicalMarks.coerceIn(0.0, practicalMax)
                val tObt = if (abs) 0.0 else if (primaryRec.theoryMarks > 0.0 || practicalMax > 0.0) {
                    primaryRec.theoryMarks.coerceIn(0.0, theoryMax)
                } else {
                    rawTot
                }
                val reconciledTot = if (abs) 0.0 else if (primaryRec.theoryMarks > 0.0 || primaryRec.practicalMarks > 0.0) {
                    (tObt + pObt).coerceIn(0.0, totalMax)
                } else {
                    rawTot
                }
                Quadruple(reconciledTot, tObt, pObt, abs)
            }

            SubjectMarkSummary(
                subjectCode = resolvedCode,
                subjectName = resolvedName,
                isNsqfVocational = isNsqf,
                isAdditional = isAdditional,
                theoryMax = theoryMax,
                practicalMax = practicalMax,
                totalMax = totalMax,
                minPassing = minPassing,
                theoryObtained = theoryObt,
                practicalObtained = practicalObt,
                rawTotalObtained = computedObtained,
                graceApplied = 0.0,
                finalTotalObtained = computedObtained,
                absent = isAbsent,
                percentage = if (totalMax > 0.0) ((computedObtained * 1000.0 / totalMax).roundToInt() / 10.0) else 0.0,
                grade = if (isAbsent) "AB" else gradeForPercentage(if (totalMax > 0.0) (computedObtained * 100.0 / totalMax) else 0.0),
                distinction = !isAbsent && totalMax > 0.0 && ((computedObtained * 100.0 / totalMax) >= 75.0),
                passed = !isAbsent && computedObtained >= minPassing,
                quarterlyObtained = qRec?.takeIf { !it.absent }?.obtainedMarks,
                halfYearlyObtained = hyRec?.takeIf { !it.absent }?.obtainedMarks,
                preBoardObtained = pbRec?.takeIf { !it.absent }?.obtainedMarks,
                annualObtained = anRec?.takeIf { !it.absent }?.obtainedMarks
            )
        }

        // Step 1: Apply Class 9–10 "Best of 5" rule if enabled and student has 6+ non-additional (or core+NSQF) subjects
        val isHighSchool = student.className.trim() in setOf("9", "10")
        val eligibleForBestOfFive = isHighSchool && policy.bestOfFiveEnabled && rawSummaries.size >= 6
        val excludedIndexForBestOf5: Int = if (eligibleForBestOfFive) {
            // Drop the single lowest percentage subject among the 6 subjects (MPBSE Best-of-5 norm)
            rawSummaries.indices.minByOrNull { idx -> rawSummaries[idx].percentage } ?: -1
        } else -1

        // Step 2: Apply MPBSE Grace Marks (up to policy.maxGraceMarks, default 5) on active (non-excluded, non-additional, non-absent) failing subjects
        var graceRemaining = if (policy.graceMarksEnabled) policy.maxGraceMarks.coerceIn(0, 10).toDouble() else 0.0
        var totalGraceUsed = 0.0

        val activeFailingIndices = rawSummaries.indices.filter { idx ->
            val sub = rawSummaries[idx]
            idx != excludedIndexForBestOf5 &&
                !sub.isAdditional &&
                !sub.absent &&
                sub.rawTotalObtained < sub.minPassing
        }.sortedBy { idx -> rawSummaries[idx].minPassing - rawSummaries[idx].rawTotalObtained }

        val graceMap = mutableMapOf<Int, Double>()
        activeFailingIndices.forEach { idx ->
            val sub = rawSummaries[idx]
            val deficit = sub.minPassing - sub.rawTotalObtained
            if (deficit > 0.0 && deficit <= graceRemaining) {
                graceMap[idx] = deficit
                graceRemaining -= deficit
                totalGraceUsed += deficit
            }
        }

        val finalizedSubjects = rawSummaries.mapIndexed { idx, sub ->
            val excluded = idx == excludedIndexForBestOf5
            val grace = graceMap[idx] ?: 0.0
            val finalTot = (sub.rawTotalObtained + grace).coerceAtMost(sub.totalMax)
            val pct = if (sub.totalMax > 0.0) ((finalTot * 1000.0 / sub.totalMax).roundToInt() / 10.0) else 0.0
            val dist = !sub.absent && pct >= 75.0
            val passed = !sub.absent && finalTot >= sub.minPassing
            val badge = when {
                excluded -> "BEST-5 EX"
                sub.absent -> "AB"
                grace > 0.0 -> "*"
                dist -> "DIST"
                !passed -> "SUPP"
                else -> "PASS"
            }
            sub.copy(
                graceApplied = grace,
                finalTotalObtained = finalTot,
                percentage = pct,
                grade = if (sub.absent) "AB" else gradeForPercentage(pct),
                distinction = dist,
                passed = passed,
                excludedByBestOfFive = excluded,
                remarkBadge = badge,
                totalInWordsEn = if (sub.absent) "Absent" else numberToEnglishWords(finalTot.roundToInt())
            )
        }

        val countedSubjects = finalizedSubjects.filter { !it.excludedByBestOfFive && !it.isAdditional }
        val grandObtained = countedSubjects.sumOf { it.finalTotalObtained }
        val grandMax = countedSubjects.sumOf { it.totalMax }
        val overallPct = if (grandMax > 0.0) ((grandObtained * 1000.0 / grandMax).roundToInt() / 10.0) else 0.0

        val failedSubjects = countedSubjects.filter { !it.passed }
        val (statusEn, statusHi) = when {
            countedSubjects.isEmpty() -> "PENDING" to "अंक अपूर्ण (Pending)"
            failedSubjects.isEmpty() -> "PASS" to "उत्तीर्ण (PASS)"
            failedSubjects.size in 1..2 -> "SUPPLEMENTARY" to "पूरक (SUPPLEMENTARY)"
            else -> "FAIL" to "अनुत्तीर्ण (FAIL)"
        }
        val (divHi, divEn) = divisionForResult(overallPct, statusEn)

        val approvedRecord = relevantMarks.firstOrNull { it.approvalStatus == "APPROVED" || it.approvalStatus == "PUBLISHED" }
        val approvalStatus = approvedRecord?.approvalStatus ?: "DRAFT"

        return StudentMpbseReportCard(
            student = student,
            stream = stream,
            streamAssignment = streamAssignment,
            coScholastic = coScholastic,
            attendance = attendance,
            examTerm = examTerm,
            weightageModeUsed = if (examTerm == ExamTermType.ANNUAL) policy.weightageModeEnum else AnnualWeightageMode.DIRECT_ANNUAL,
            subjects = finalizedSubjects,
            countedSubjectsCount = countedSubjects.size,
            grandObtained = grandObtained,
            grandMax = grandMax,
            percentage = overallPct,
            overallGrade = gradeForPercentage(overallPct),
            divisionHi = divHi,
            divisionEn = divEn,
            resultStatus = statusEn,
            resultStatusHi = statusHi,
            failedSubjectNames = failedSubjects.map { it.subjectName },
            totalGraceUsed = totalGraceUsed,
            bestOfFiveApplied = eligibleForBestOfFive,
            approvalStatus = approvalStatus,
            approvedByName = approvedRecord?.approvedByName.orEmpty()
        )
    }

    /**
     * Builds report cards for an entire class-section and assigns dense Class Ranks
     * among PASS students ordered by percentage descending.
     */
    fun buildRankedClassReportCards(
        students: List<Student>,
        allMarks: List<TermExamMarkRecord>,
        examTerm: ExamTermType,
        policy: MpbseExamPolicyConfig,
        streamAssignmentsByStudent: Map<String, StudentStreamAssignment>,
        coScholasticByStudent: Map<String, StudentCoScholasticRecord>,
        attendanceRecords: List<AttendanceRecord>,
        holidayDatesIso: Set<String> = emptySet()
    ): List<StudentMpbseReportCard> {
        val rawCards = students.map { student ->
            buildStudentReportCard(
                student = student,
                allMarks = allMarks,
                examTerm = examTerm,
                policy = policy,
                streamAssignment = streamAssignmentsByStudent[student.id],
                coScholastic = coScholasticByStudent[student.id],
                attendanceRecords = attendanceRecords,
                holidayDatesIso = holidayDatesIso
            )
        }
        val rankedPassedIds = rawCards
            .filter { it.resultStatus == "PASS" && it.grandMax > 0.0 }
            .sortedByDescending { it.percentage }
            .mapIndexed { idx, card -> card.student.id to (idx + 1) }
            .toMap()

        return rawCards.map { card ->
            card.copy(classRank = rankedPassedIds[card.student.id] ?: 0)
        }.sortedWith(
            compareBy<StudentMpbseReportCard> { it.student.rollNo.toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.student.name.lowercase() }
        )
    }

    private fun normalizeSubjectKey(raw: String): String =
        raw.trim().lowercase().replace(Regex("\\s+"), " ")

    private data class Quadruple<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    fun numberToEnglishWords(n: Int): String {
        if (n < 0) return "Zero"
        if (n == 0) return "Zero"
        val ones = arrayOf(
            "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
            "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
            "Seventeen", "Eighteen", "Nineteen"
        )
        val tens = arrayOf("", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety")
        fun convertBelow1000(num: Int): String = when {
            num < 20 -> ones[num]
            num < 100 -> tens[num / 10] + if (num % 10 != 0) " ${ones[num % 10]}" else ""
            else -> "${ones[num / 100]} Hundred" + if (num % 100 != 0) " ${convertBelow1000(num % 100)}" else ""
        }
        return if (n < 1000) convertBelow1000(n)
        else "${convertBelow1000(n / 1000)} Thousand" + if (n % 1000 != 0) " ${convertBelow1000(n % 1000)}" else ""
    }

    /**
     * Converts DOB string (dd/MM/yyyy or yyyy-MM-dd) into formal Marksheet Date in Words.
     */
    fun dateOfBirthToWords(dobRaw: String): String {
        val clean = dobRaw.trim()
        if (clean.isBlank()) return ""
        val parts = clean.split("/", "-", ".")
        if (parts.size != 3) return clean
        val (day, month, year) = if (parts[0].length == 4) {
            Triple(parts[2].toIntOrNull() ?: return clean, parts[1].toIntOrNull() ?: return clean, parts[0].toIntOrNull() ?: return clean)
        } else {
            Triple(parts[0].toIntOrNull() ?: return clean, parts[1].toIntOrNull() ?: return clean, parts[2].toIntOrNull() ?: return clean)
        }
        val months = arrayOf(
            "", "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
        if (month !in 1..12 || day !in 1..31 || year < 1900) return clean
        val dayWords = numberToEnglishWords(day)
        val yearWords = if (year in 2000..2099) {
            "Two Thousand " + numberToEnglishWords(year - 2000)
        } else {
            numberToEnglishWords(year)
        }.trim()
        return "$dayWords ${months[month]} $yearWords"
    }

    fun formatMarkNumber(value: Double): String {
        val rounded = (value * 10.0).roundToInt() / 10.0
        return if (floor(rounded) == rounded) rounded.toInt().toString()
        else String.format(Locale.US, "%.1f", rounded)
    }
}
