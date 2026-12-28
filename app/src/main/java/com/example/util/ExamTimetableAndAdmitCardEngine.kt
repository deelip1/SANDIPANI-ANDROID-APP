package com.example.util

import com.example.data.model.AdmitCardEligibilityStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.Class10MathLevel
import com.example.data.model.ExamAdmitCardPolicy
import com.example.data.model.ExamShift
import com.example.data.model.ExamTermType
import com.example.data.model.MpbseStreamGroup
import com.example.data.model.MpbseSubjectBlueprint
import com.example.data.model.MpbseSubjectCatalog
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.StudentExamAdmitCardRecord
import com.example.data.model.StudentStreamAssignment
import com.example.data.model.TermExamSchedule
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Pure-Kotlin Examination Time Table Generator, Holiday/Student-Combination Clash Detector,
 * Sequential Roll No. & Room/Seating Allocator, Personalized Admit Card Subject Resolver,
 * and Notice-Board / Seating Chart CSV Builder.
 */
object ExamTimetableAndAdmitCardEngine {

    data class SubjectDraft(
        val subjectCode: String,
        val subjectName: String,
        val theoryMax: Double,
        val practicalMax: Double,
        val totalMax: Double,
        val isPractical: Boolean = practicalMax > 0.0,
        val isNsqfVocational: Boolean = false,
        val streamCode: String = ""
    )

    data class PersonalizedExamEntry(
        val serialNo: Int,
        val examDateIso: String,
        val dateDisplay: String,
        val dayBilingual: String,
        val shiftLabel: String,
        val reportingTime: String,
        val examTimeWindow: String,
        val subjectCode: String,
        val subjectName: String,
        val roomNo: String,
        val isAdditional: Boolean = false
    )

    data class PersonalizedAdmitCardData(
        val student: Student,
        val record: StudentExamAdmitCardRecord,
        val streamAssignment: StudentStreamAssignment?,
        val streamDisplay: String,
        val mediumDisplay: String,
        val termType: ExamTermType,
        val attendance: MpbseResultCalculationEngine.StudentAttendanceSummary,
        val isBelowMinAttendance: Boolean,
        val entries: List<PersonalizedExamEntry>,
        val qrPayload: String
    )

    data class NoticeBoardRow(
        val examDateIso: String,
        val dateDisplay: String,
        val dayBilingual: String,
        val shiftLabel: String,
        val reportingTime: String,
        val timeWindow: String,
        val classSubjectSummaries: List<ClassSubjectCell>
    )

    data class ClassSubjectCell(
        val className: String,
        val section: String,
        val streamCode: String,
        val subjectCode: String,
        val subjectName: String,
        val wing: SchoolWing
    ) {
        val displayLabel: String
            get() {
                val secSuffix = if (section.isNotBlank() && section != "ALL") "-$section" else ""
                val streamSuffix = if (streamCode.isNotBlank() && streamCode != MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code) {
                    " [${shortStreamTag(streamCode)}]"
                } else ""
                val codePrefix = if (subjectCode.isNotBlank()) "($subjectCode) " else ""
                return "कक्षा $className$secSuffix$streamSuffix: $codePrefix$subjectName"
            }
    }

    data class RoomSeatingRow(
        val seatNo: Int,
        val examRollNo: String,
        val studentId: String,
        val studentName: String,
        val fatherName: String,
        val classSection: String,
        val streamTag: String,
        val eligibilityStatus: AdmitCardEligibilityStatus
    )

    data class RoomSeatingSheet(
        val roomNo: String,
        val termType: ExamTermType,
        val rows: List<RoomSeatingRow>
    )

    data class DateWiseClassSubjectCount(
        val className: String,
        val subjectSummary: String,
        val studentCount: Int
    )

    data class DateWiseExamDemandRow(
        val examDateIso: String,
        val dateDisplay: String,
        val dayBilingual: String,
        val shift: ExamShift,
        val reportingTime: String,
        val timeWindow: String,
        val totalAppearingStudents: Int,
        val roomCapacity: Int,
        val roomsRequired: Int,
        val invigilatorsRequired: Int,
        val relieversRequired: Int,
        val classBreakdown: List<DateWiseClassSubjectCount>,
        val scheduledSubjects: List<String>
    ) {
        val breakdownSummary: String
            get() = if (classBreakdown.isEmpty()) {
                "कोई पंजीकृत विद्यार्थी नहीं (0 candidates mapped)"
            } else {
                classBreakdown.joinToString("  •  ") {
                    "कक्षा ${it.className}: ${it.studentCount} (${it.subjectSummary})"
                }
            }
    }

    fun shortStreamTag(streamCode: String): String = when (streamCode.trim().uppercase(Locale.ROOT)) {
        "SCIENCE_PCM" -> "PCM"
        "SCIENCE_PCB" -> "PCB"
        "SCIENCE_PCMB" -> "PCMB"
        "COMMERCE" -> "Commerce"
        "ARTS" -> "Arts"
        "AGRICULTURE" -> "Agri"
        "HOME_SCIENCE" -> "HomeSci"
        "HIGH_SCHOOL_GENERAL" -> "General"
        else -> streamCode.trim()
    }

    fun dayOfWeekBilingual(dateIso: String): String {
        val cal = IstDateTimeHelper.parseCalendarIst(dateIso) ?: return ""
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> "रविवार / Sunday"
            Calendar.MONDAY -> "सोमवार / Monday"
            Calendar.TUESDAY -> "मंगलवार / Tuesday"
            Calendar.WEDNESDAY -> "बुधवार / Wednesday"
            Calendar.THURSDAY -> "गुरुवार / Thursday"
            Calendar.FRIDAY -> "शुक्रवार / Friday"
            Calendar.SATURDAY -> "शनिवार / Saturday"
            else -> ""
        }
    }

    /**
     * Flags scheduling on Sundays or any configured school holiday in [holidayDatesIso].
     */
    fun validateSundayOrHoliday(
        dateIso: String,
        holidayDatesIso: Set<String>
    ): String? {
        val clean = dateIso.trim()
        if (clean.isBlank()) return "कृपया परीक्षा दिनांक (YYYY-MM-DD) चुनें।"
        if (!IstDateTimeHelper.isValidIsoDate(clean)) {
            return "अमान्य दिनांक प्रारूप: '$clean' (YYYY-MM-DD आवश्यक)।"
        }
        if (IstDateTimeHelper.isSundayIst(clean)) {
            return "चेतावनी: $clean रविवार (Sunday) है — कृपया कार्यदिवस चुनें।"
        }
        val normalizedHolidays = holidayDatesIso.map { it.trim() }.toSet()
        if (clean in normalizedHolidays) {
            return "चेतावनी: $clean विद्यालय अवकाश (Configured School Holiday) है — कृपया अन्य तिथि चुनें।"
        }
        return null
    }

    /**
     * Checks Class 9–12 student subject combinations so NO student's chosen Main + Optional/NSQF
     * subjects are scheduled on the same Date & Shift. Also runs the existing class/invigilator clash check.
     */
    fun detectComprehensiveClash(
        candidate: TermExamSchedule,
        existingSchedules: List<TermExamSchedule>,
        studentStreams: List<StudentStreamAssignment>,
        students: List<Student>,
        holidayDatesIso: Set<String> = emptySet(),
        allowSameClassDifferentStream: Boolean = true
    ): String? {
        // 1. Sunday / Holiday check
        validateSundayOrHoliday(candidate.examDateIso, holidayDatesIso)?.let { return it }

        val date = candidate.examDateIso.trim()
        val sameSlot = existingSchedules.filter {
            it.id != candidate.id &&
                it.examDateIso.trim().equals(date, ignoreCase = true) &&
                it.shift.equals(candidate.shift, ignoreCase = true)
        }
        if (sameSlot.isEmpty()) return null

        // 2. Invigilator cross-wing clash check
        val invUid = candidate.invigilatorUid.trim()
        if (invUid.isNotBlank()) {
            sameSlot.firstOrNull { it.invigilatorUid.trim().equals(invUid, ignoreCase = true) }?.let { invClash ->
                return "पर्यवेक्षक टकराव (Cross-Wing): ${candidate.invigilatorName} पहले से $date (${invClash.shiftEnum.hindiLabel}) को कक्षा ${invClash.className}-${invClash.section} में ड्यूटी पर हैं।"
            }
        }

        // 3. Same class-section check (for Classes 1–10 OR same stream / same subject in 11–12)
        val sameClassSlot = sameSlot.filter {
            it.className.trim().equals(candidate.className.trim(), ignoreCase = true) &&
                (
                    candidate.section.trim().equals("ALL", ignoreCase = true) ||
                        it.section.trim().equals("ALL", ignoreCase = true) ||
                        it.section.trim().equals(candidate.section.trim(), ignoreCase = true)
                    )
        }
        if (sameClassSlot.isNotEmpty()) {
            val isHigherSec = candidate.className.trim() in setOf("11", "12")
            // Same exact subject clash
            sameClassSlot.firstOrNull {
                subjectsMatch(it.subjectCode, it.subjectName, candidate.subjectCode, candidate.subjectName, candidate.className)
            }?.let { dup ->
                return "टकराव: कक्षा ${candidate.className}-${candidate.section} का '${dup.subjectName}' पहले से $date (${dup.shiftEnum.hindiLabel}) को निर्धारित है।"
            }

            if (!isHigherSec || !allowSameClassDifferentStream) {
                val other = sameClassSlot.first()
                // If Class 9–10 and neither is NSQF/different optional, or non-stream class, flag immediately
                val bothCore = !candidate.isNsqfVocational && !other.isNsqfVocational &&
                    !candidate.isAdditionalSubject && !other.isAdditionalSubject
                if (!isHigherSec && bothCore) {
                    return "टकराव: कक्षा ${candidate.className}-${candidate.section} की '${other.subjectName}' परीक्षा पहले से $date (${other.shiftEnum.hindiLabel}) को निर्धारित है।"
                }
            }

            // 4. Student Subject-Combination Clash Check (Classes 9–12 Main + Optional/NSQF)
            val classStudents = students.filter {
                it.className.trim().equals(candidate.className.trim(), ignoreCase = true) &&
                    (
                        candidate.section.trim().equals("ALL", ignoreCase = true) ||
                            it.section.trim().equals(candidate.section.trim(), ignoreCase = true)
                        )
            }
            val streamByStudentId = studentStreams.associateBy { it.studentId }
            val conflictingStudents = mutableListOf<Pair<String, String>>()

            // Check mapped students first
            classStudents.forEach { stu ->
                val assignment = streamByStudentId[stu.id]
                val enrolledSubjects = effectiveEnrolledSubjectsForStudent(stu, assignment)
                val takesCandidate = enrolledSubjects.any { enrolled ->
                    subjectsMatch(enrolled.first, enrolled.second, candidate.subjectCode, candidate.subjectName, stu.className)
                }
                if (takesCandidate) {
                    val conflictingOther = sameClassSlot.firstOrNull { other ->
                        enrolledSubjects.any { enrolled ->
                            subjectsMatch(enrolled.first, enrolled.second, other.subjectCode, other.subjectName, stu.className)
                        }
                    }
                    if (conflictingOther != null) {
                        conflictingStudents += stu.name to conflictingOther.subjectName
                    }
                }
            }

            if (conflictingStudents.isNotEmpty()) {
                val sampleNames = conflictingStudents.take(3).joinToString(", ") { it.first }
                val conflictSub = conflictingStudents.first().second
                val extra = if (conflictingStudents.size > 3) " (+${conflictingStudents.size - 3} अन्य)" else ""
                return "विद्यार्थी विषय-संयोजन टकराव (Student Subject Clash): ${conflictingStudents.size} विद्यार्थियों ($sampleNames$extra) के पास '${candidate.subjectName}' और '$conflictSub' दोनों विषय हैं, अतः $date (${candidate.shiftEnum.hindiLabel}) को एक साथ निर्धारित नहीं किए जा सकते।"
            }

            // Also check same streamCode explicitly if no students enrolled yet in that stream
            if (isHigherSec && candidate.streamCode.isNotBlank()) {
                val sameStreamClash = sameClassSlot.firstOrNull {
                    it.streamCode.equals(candidate.streamCode, ignoreCase = true)
                }
                if (sameStreamClash != null) {
                    return "संकाय टकराव: कक्षा ${candidate.className} (${shortStreamTag(candidate.streamCode)}) में '${sameStreamClash.subjectName}' पहले से $date (${sameStreamClash.shiftEnum.hindiLabel}) को निर्धारित है।"
                }
            }
        }

        return null
    }

    /**
     * Returns default subject drafts for ANY class across all 5 wings (Pre-Primary to 12th) and all 7 streams.
     */
    fun defaultSubjectsForClassAndStream(
        className: String,
        stream: MpbseStreamGroup? = null,
        termType: ExamTermType = ExamTermType.LOCAL_ANNUAL,
        includeNsqfSubject: MpbseSubjectBlueprint? = null
    ): List<SubjectDraft> {
        val clean = className.trim()
        if (clean in setOf("9", "10", "11", "12")) {
            val resolvedStream = stream ?: MpbseStreamGroup.safeValueOf(null, clean)
            val base = MpbseSubjectCatalog.defaultSubjectsForStream(clean, resolvedStream)
            val list = (if (includeNsqfSubject != null) base + includeNsqfSubject else base).map { bp ->
                val scaledTotal = if (termType == ExamTermType.UNIT_TEST) 20.0 else bp.totalMax
                val scaledPractical = if (termType == ExamTermType.UNIT_TEST) 0.0 else bp.practicalMax
                val scaledTheory = (scaledTotal - scaledPractical).coerceAtLeast(0.0)
                SubjectDraft(
                    subjectCode = bp.subjectCode,
                    subjectName = bp.bilingualName,
                    theoryMax = scaledTheory,
                    practicalMax = scaledPractical,
                    totalMax = scaledTotal,
                    isPractical = scaledPractical > 0.0,
                    isNsqfVocational = bp.isNsqfVocational,
                    streamCode = resolvedStream.code
                )
            }
            return list
        }

        val maxM = when (termType) {
            ExamTermType.UNIT_TEST -> 20.0
            ExamTermType.QUARTERLY -> 50.0
            ExamTermType.HALF_YEARLY -> 60.0
            else -> 100.0
        }
        val wing = SchoolWing.wingForClass(clean)
        return when (wing) {
            SchoolWing.PRE_PRIMARY -> listOf(
                SubjectDraft("PP-01", "हिन्दी (Hindi)", maxM, 0.0, maxM),
                SubjectDraft("PP-02", "अंग्रेजी (English)", maxM, 0.0, maxM),
                SubjectDraft("PP-03", "गणित (Mathematics)", maxM, 0.0, maxM),
                SubjectDraft("PP-04", "चित्रकला एवं मौखिक (Drawing & Oral)", maxM, 0.0, maxM)
            )
            SchoolWing.PRIMARY -> listOf(
                SubjectDraft("PR-01", "हिन्दी (Hindi)", maxM, 0.0, maxM),
                SubjectDraft("PR-02", "अंग्रेजी (English)", maxM, 0.0, maxM),
                SubjectDraft("PR-03", "गणित (Mathematics)", maxM, 0.0, maxM),
                SubjectDraft("PR-04", "पर्यावरण अध्ययन (EVS)", maxM, 0.0, maxM)
            )
            else -> listOf(
                SubjectDraft("MD-01", "हिन्दी (Hindi)", maxM, 0.0, maxM),
                SubjectDraft("MD-02", "अंग्रेजी (English)", maxM, 0.0, maxM),
                SubjectDraft("MD-03", "संस्कृत (Sanskrit)", maxM, 0.0, maxM),
                SubjectDraft("MD-04", "गणित (Mathematics)", maxM, 0.0, maxM),
                SubjectDraft("MD-05", "विज्ञान (Science)", maxM, 0.0, maxM),
                SubjectDraft("MD-06", "सामाजिक विज्ञान (Social Science)", maxM, 0.0, maxM)
            )
        }
    }

    /**
     * Quick Auto-Schedule with configurable preparation [gapDays] (e.g., 1 or 2 days between papers),
     * automatically skipping Sundays & configured [holidayDatesIso] and respecting existing schedules.
     */
    fun autoScheduleWithGapDays(
        ownerId: String,
        academicSession: String,
        termType: ExamTermType,
        className: String,
        section: String,
        stream: MpbseStreamGroup?,
        subjects: List<SubjectDraft>,
        startDateIso: String,
        gapDays: Int,
        shift: ExamShift,
        reportingTime: String,
        startTime: String,
        endTime: String,
        holidayDatesIso: Set<String> = emptySet(),
        existingSchedules: List<TermExamSchedule> = emptyList(),
        studentStreams: List<StudentStreamAssignment> = emptyList(),
        students: List<Student> = emptyList(),
        actorName: String = ""
    ): List<TermExamSchedule> {
        if (subjects.isEmpty()) return emptyList()
        val startCal = IstDateTimeHelper.parseCalendarIst(startDateIso) ?: return emptyList()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = IstDateTimeHelper.istTimeZone }
        val wing = SchoolWing.wingForClass(className) ?: SchoolWing.MIDDLE
        val cleanClass = className.trim()
        val cleanSec = section.trim().uppercase(Locale.ROOT).ifBlank { "A" }
        val safeGap = gapDays.coerceIn(0, 7)

        val generated = mutableListOf<TermExamSchedule>()
        val workingCal = startCal.clone() as Calendar

        subjects.forEachIndexed { idx, sub ->
            if (idx > 0) {
                // Advance 1 day + gapDays preparation days
                workingCal.add(Calendar.DAY_OF_MONTH, 1 + safeGap)
            }

            // Advance until we find a valid school working day with no clash
            var guard = 0
            while (guard < 90) {
                val iso = fmt.format(workingCal.time)
                val probe = TermExamSchedule(
                    id = "",
                    ownerId = ownerId,
                    academicSession = academicSession,
                    termType = termType.name,
                    wing = wing.name,
                    className = cleanClass,
                    section = cleanSec,
                    subjectName = sub.subjectName,
                    subjectCode = sub.subjectCode,
                    streamCode = sub.streamCode.ifBlank { stream?.code.orEmpty() },
                    examDateIso = iso,
                    shift = shift.name,
                    reportingTime = reportingTime.ifBlank { if (shift == ExamShift.MORNING) "08:30 AM" else "12:30 PM" },
                    startTime = startTime.ifBlank { shift.defaultStart },
                    endTime = endTime.ifBlank { shift.defaultEnd },
                    maxMarks = sub.totalMax,
                    theoryMaxMarks = sub.theoryMax,
                    practicalMaxMarks = sub.practicalMax,
                    hasPractical = sub.isPractical,
                    isNsqfVocational = sub.isNsqfVocational,
                    isAdditionalSubject = sub.isNsqfVocational,
                    passingMarks = kotlin.math.ceil(sub.totalMax * 0.33),
                    status = "SCHEDULED",
                    createdByName = actorName
                )
                val clash = detectComprehensiveClash(
                    candidate = probe,
                    existingSchedules = existingSchedules + generated,
                    studentStreams = studentStreams,
                    students = students,
                    holidayDatesIso = holidayDatesIso
                )
                if (clash == null) {
                    val safeSub = sub.subjectCode.ifBlank { sub.subjectName.take(10) }
                        .replace(Regex("[^a-zA-Z0-9]"), "")
                    val stableId = "${ownerId.ifBlank { "sch" }}_${termType.name}_${cleanClass}_${cleanSec}_${sub.streamCode.take(6)}_$safeSub".take(115)
                    generated += probe.copy(id = stableId)
                    break
                }
                workingCal.add(Calendar.DAY_OF_MONTH, 1)
                guard++
            }
        }
        return generated
    }

    /**
     * Generates a realistic multi-class sample Local/Annual Exam Time Table across Classes 6–8
     * and Classes 9–12 (PCM, PCB, Commerce, Arts) automatically skipping Sundays & holidays.
     */
    fun generateSampleLocalAnnualTimetable(
        ownerId: String,
        academicSession: String = "2026-27",
        startDateIso: String = "2026-03-02",
        holidayDatesIso: Set<String> = emptySet(),
        actorName: String = ""
    ): List<TermExamSchedule> {
        val all = mutableListOf<TermExamSchedule>()
        // Middle Wing (6, 7, 8) - Morning Shift
        listOf("6", "7", "8").forEach { cls ->
            val subjects = defaultSubjectsForClassAndStream(cls, null, ExamTermType.LOCAL_ANNUAL)
            all += autoScheduleWithGapDays(
                ownerId = ownerId,
                academicSession = academicSession,
                termType = ExamTermType.LOCAL_ANNUAL,
                className = cls,
                section = "A",
                stream = null,
                subjects = subjects,
                startDateIso = startDateIso,
                gapDays = 1,
                shift = ExamShift.MORNING,
                reportingTime = "08:30 AM",
                startTime = "09:00 AM",
                endTime = "12:00 PM",
                holidayDatesIso = holidayDatesIso,
                existingSchedules = all,
                actorName = actorName
            )
        }
        // High School (9, 10) - Morning Shift
        listOf("9", "10").forEach { cls ->
            val term = if (cls == "10") ExamTermType.ANNUAL else ExamTermType.LOCAL_ANNUAL
            val subjects = defaultSubjectsForClassAndStream(cls, MpbseStreamGroup.HIGH_SCHOOL_GENERAL, term)
            all += autoScheduleWithGapDays(
                ownerId = ownerId,
                academicSession = academicSession,
                termType = ExamTermType.LOCAL_ANNUAL,
                className = cls,
                section = "A",
                stream = MpbseStreamGroup.HIGH_SCHOOL_GENERAL,
                subjects = subjects,
                startDateIso = startDateIso,
                gapDays = 1,
                shift = ExamShift.MORNING,
                reportingTime = "08:30 AM",
                startTime = "09:00 AM",
                endTime = "12:00 PM",
                holidayDatesIso = holidayDatesIso,
                existingSchedules = all,
                actorName = actorName
            )
        }
        // Higher Secondary (11, 12) - Afternoon Shift across PCM, PCB, Commerce, Arts
        val hsStreams = listOf(
            MpbseStreamGroup.SCIENCE_PCM,
            MpbseStreamGroup.SCIENCE_PCB,
            MpbseStreamGroup.COMMERCE,
            MpbseStreamGroup.ARTS
        )
        listOf("11", "12").forEach { cls ->
            val addedCodesForClass = mutableSetOf<String>()
            val combinedDrafts = mutableListOf<SubjectDraft>()
            hsStreams.forEach { st ->
                defaultSubjectsForClassAndStream(cls, st, ExamTermType.LOCAL_ANNUAL).forEach { draft ->
                    if (addedCodesForClass.add(draft.subjectCode)) {
                        combinedDrafts += draft
                    }
                }
            }
            all += autoScheduleWithGapDays(
                ownerId = ownerId,
                academicSession = academicSession,
                termType = ExamTermType.LOCAL_ANNUAL,
                className = cls,
                section = "A",
                stream = null,
                subjects = combinedDrafts,
                startDateIso = startDateIso,
                gapDays = 1,
                shift = ExamShift.AFTERNOON,
                reportingTime = "12:30 PM",
                startTime = "01:00 PM",
                endTime = "04:00 PM",
                holidayDatesIso = holidayDatesIso,
                existingSchedules = all,
                actorName = actorName
            )
        }
        return all
    }

    /**
     * Auto-allocates sequential Exam Roll Numbers (or preserves existing student roll numbers)
     * and assigns Exam Rooms (`Room 01..N`) & Seat/Bench numbers (`1..roomCapacity`),
     * while auto-computing each student's attendance % for the 75% eligibility check.
     */
    fun autoAllocateRollNumbersAndRooms(
        ownerId: String,
        academicSession: String,
        termType: ExamTermType,
        students: List<Student>,
        streamByStudentId: Map<String, StudentStreamAssignment>,
        attendanceRecords: List<AttendanceRecord>,
        existingRecordsByStudentId: Map<String, StudentExamAdmitCardRecord>,
        preserveExistingRollNo: Boolean,
        rollPrefix: String,
        startingRollNumber: Int,
        startingRoomNumber: Int,
        roomCapacity: Int,
        minAttendancePercent: Double = 75.0,
        enforceAttendanceFlag: Boolean = true,
        actorName: String = "",
        holidayDatesIso: Set<String> = emptySet()
    ): List<StudentExamAdmitCardRecord> {
        val safeCapacity = roomCapacity.coerceIn(1, 120)
        val safeStartRoom = startingRoomNumber.coerceAtLeast(1)
        val safeStartRoll = startingRollNumber.coerceAtLeast(1)
        val todayIso = IstDateTimeHelper.todayIsoIst()

        val sortedStudents = students.sortedWith(
            compareBy<Student> { it.className.trim().toIntOrNull() ?: 99 }
                .thenBy { it.section.trim().uppercase(Locale.ROOT) }
                .thenBy { it.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.name.trim().lowercase(Locale.ROOT) }
        )

        return sortedStudents.mapIndexed { idx, stu ->
            val existing = existingRecordsByStudentId[stu.id]
            val computedRoll = if (preserveExistingRollNo && stu.rollNo.trim().isNotBlank()) {
                stu.rollNo.trim()
            } else {
                "${rollPrefix.trim()}${safeStartRoll + idx}"
            }
            val roomOffset = idx / safeCapacity
            val seatNo = (idx % safeCapacity) + 1
            val roomNum = safeStartRoom + roomOffset
            val roomLabel = "Room %02d".format(Locale.US, roomNum)

            val attendance = MpbseResultCalculationEngine.computeStudentAttendance(
                studentId = stu.id,
                className = stu.className,
                section = stu.section,
                attendanceRecords = attendanceRecords,
                holidayDatesIso = holidayDatesIso
            )
            val belowThreshold = enforceAttendanceFlag &&
                attendance.totalWorkingDays > 0 &&
                attendance.percentage < minAttendancePercent

            val resolvedEligibility = when {
                existing?.eligibilityEnum == AdmitCardEligibilityStatus.ALLOWED_OVERRIDE -> AdmitCardEligibilityStatus.ALLOWED_OVERRIDE
                existing?.eligibilityEnum == AdmitCardEligibilityStatus.ON_HOLD -> AdmitCardEligibilityStatus.ON_HOLD
                belowThreshold -> AdmitCardEligibilityStatus.ON_HOLD
                else -> AdmitCardEligibilityStatus.ELIGIBLE
            }
            val holdReason = when {
                resolvedEligibility == AdmitCardEligibilityStatus.ON_HOLD -> existing?.holdReason.orEmpty()
                    .ifBlank { "उपस्थिति ${minAttendancePercent.toInt()}% से कम (${attendance.percentage}%)" }
                else -> ""
            }

            val safeStu = stu.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(50)
            val docId = existing?.id?.ifBlank { null }
                ?: "${ownerId.ifBlank { "sch" }}_${termType.name}_$safeStu".take(120)

            StudentExamAdmitCardRecord(
                id = docId,
                ownerId = ownerId,
                academicSession = academicSession,
                termType = termType.name,
                studentId = stu.id,
                studentName = stu.name,
                className = stu.className,
                section = stu.section,
                streamCode = streamByStudentId[stu.id]?.streamCode.orEmpty(),
                examRollNo = computedRoll,
                roomNo = roomLabel,
                seatNo = seatNo,
                attendancePercent = attendance.percentage,
                attendancePresentDays = attendance.presentDays,
                attendanceTotalDays = attendance.totalWorkingDays,
                eligibilityStatus = resolvedEligibility.name,
                holdReason = holdReason,
                issuedAtIso = existing?.issuedAtIso?.ifBlank { todayIso } ?: todayIso,
                updatedByName = actorName
            )
        }
    }

    /**
     * Resolves ONLY the exam schedule entries matching this student's enrolled subjects / stream group.
     * Example: A Class 11 PCB student receives Hindi, English, Physics, Chemistry, Biology (+ optional),
     * and NEVER Mathematics, Accountancy, History, etc.
     */
    fun resolvePersonalizedExamEntriesForStudent(
        student: Student,
        streamAssignment: StudentStreamAssignment?,
        allSchedules: List<TermExamSchedule>,
        termType: ExamTermType,
        fallbackRoomNo: String = ""
    ): List<PersonalizedExamEntry> {
        val classSchedules = allSchedules.filter { sched ->
            sched.termEnum == termType &&
                sched.className.trim().equals(student.className.trim(), ignoreCase = true) &&
                (
                    sched.section.trim().equals("ALL", ignoreCase = true) ||
                        sched.section.trim().isBlank() ||
                        sched.section.trim().equals(student.section.trim(), ignoreCase = true)
                    )
        }
        if (classSchedules.isEmpty()) return emptyList()

        val isClass9To12 = student.className.trim() in setOf("9", "10", "11", "12")
        val enrolled = if (isClass9To12) effectiveEnrolledSubjectsForStudent(student, streamAssignment) else emptyList()
        val studentNsqfTrade = enrolled.firstOrNull { (code, name) -> isNsqfOrAiSubject(code, name) }

        val filtered = if (isClass9To12) {
            if (enrolled.isEmpty()) {
                classSchedules
            } else {
                classSchedules.filter { sched ->
                    if (isNsqfWildcardSchedule(sched)) {
                        studentNsqfTrade != null
                    } else {
                        enrolled.any { (code, name) ->
                            subjectsMatch(code, name, sched.subjectCode, sched.subjectName, student.className)
                        }
                    }
                }
            }
        } else {
            classSchedules
        }

        // Deduplicate by subject code/name in case multiple streams share Hindi/English
        val seenKeys = mutableSetOf<String>()
        val deduped = filtered
            .sortedWith(compareBy<TermExamSchedule> { it.examDateIso.ifBlank { "9999-99-99" } }.thenBy { it.shift }.thenBy { it.subjectCode })
            .filter { sched ->
                val key = if (isNsqfWildcardSchedule(sched)) {
                    "nsqf_slot_${sched.examDateIso}"
                } else {
                    canonicalSubjectKey(sched.subjectCode, sched.subjectName, student.className)
                }
                seenKeys.add(key)
            }

        val addlRaw = streamAssignment?.additionalSubject.orEmpty().trim()
        val isClass10 = student.className.trim() == "10"
        val class10MathTier = streamAssignment?.mathLevelEnum ?: Class10MathLevel.STANDARD

        return deduped.mapIndexed { idx, sched ->
            val isNsqfSlot = isNsqfWildcardSchedule(sched)
            val resolvedCode = when {
                isNsqfSlot && studentNsqfTrade != null && studentNsqfTrade.first.isNotBlank() -> studentNsqfTrade.first
                sched.subjectCode.isNotBlank() -> sched.subjectCode
                else -> MpbseSubjectCatalog.findBlueprint(sched.subjectName, student.className)?.subjectCode ?: "---"
            }
            val resolvedName = when {
                isClass10 && (resolvedCode == "100" || sched.subjectName.contains("गणित") || sched.subjectName.contains("Mathematics", ignoreCase = true)) ->
                    class10MathTier.bilingualLabel
                isNsqfSlot && studentNsqfTrade != null ->
                    "${studentNsqfTrade.second} [NSQF / AI]"
                else -> sched.subjectName
            }
            val isAddl = sched.isAdditionalSubject || isNsqfSlot ||
                (addlRaw.isNotBlank() && subjectsMatch("", addlRaw, resolvedCode, resolvedName, student.className))
            PersonalizedExamEntry(
                serialNo = idx + 1,
                examDateIso = sched.examDateIso,
                dateDisplay = IstDateTimeHelper.formatDateDdMmYyyyIst(sched.examDateIso),
                dayBilingual = dayOfWeekBilingual(sched.examDateIso),
                shiftLabel = sched.shiftEnum.hindiLabel,
                reportingTime = sched.reportingTime.ifBlank { if (sched.shiftEnum == ExamShift.MORNING) "08:30 AM" else "12:30 PM" },
                examTimeWindow = "${sched.startTime} – ${sched.endTime}",
                subjectCode = resolvedCode,
                subjectName = resolvedName,
                roomNo = fallbackRoomNo.ifBlank { sched.roomNo },
                isAdditional = isAddl
            )
        }
    }

    /**
     * Builds the complete Personalized Admit Card model ready for UI preview or A4 PDF rendering.
     */
    fun buildPersonalizedAdmitCardData(
        student: Student,
        record: StudentExamAdmitCardRecord?,
        streamAssignment: StudentStreamAssignment?,
        allSchedules: List<TermExamSchedule>,
        attendanceRecords: List<AttendanceRecord>,
        termType: ExamTermType,
        policy: ExamAdmitCardPolicy,
        academicSession: String = "2026-27",
        holidayDatesIso: Set<String> = emptySet()
    ): PersonalizedAdmitCardData {
        val attendance = MpbseResultCalculationEngine.computeStudentAttendance(
            studentId = student.id,
            className = student.className,
            section = student.section,
            attendanceRecords = attendanceRecords,
            holidayDatesIso = holidayDatesIso
        )
        val effectiveRecord = record ?: StudentExamAdmitCardRecord(
            academicSession = academicSession,
            termType = termType.name,
            studentId = student.id,
            studentName = student.name,
            className = student.className,
            section = student.section,
            streamCode = streamAssignment?.streamCode.orEmpty(),
            examRollNo = student.rollNo.ifBlank { "PENDING" },
            roomNo = "",
            seatNo = 0,
            attendancePercent = attendance.percentage,
            attendancePresentDays = attendance.presentDays,
            attendanceTotalDays = attendance.totalWorkingDays,
            eligibilityStatus = if (
                policy.enforceAttendance75Flag &&
                attendance.totalWorkingDays > 0 &&
                attendance.percentage < policy.minAttendancePercent
            ) AdmitCardEligibilityStatus.ON_HOLD.name else AdmitCardEligibilityStatus.ELIGIBLE.name
        )

        val entries = resolvePersonalizedExamEntriesForStudent(
            student = student,
            streamAssignment = streamAssignment,
            allSchedules = allSchedules,
            termType = termType,
            fallbackRoomNo = effectiveRecord.roomNo
        )

        val isClass9To12 = student.className.trim() in setOf("9", "10", "11", "12")
        val streamDisplay = when {
            streamAssignment != null -> streamAssignment.streamEnum.hindiLabel
            isClass9To12 -> MpbseStreamGroup.safeValueOf(effectiveRecord.streamCode, student.className).hindiLabel
            else -> SchoolWing.wingForClass(student.className)?.hindiLabel ?: "सामान्य (General)"
        }
        val mediumDisplay = streamAssignment?.medium?.ifBlank { "हिन्दी माध्यम" } ?: "हिन्दी माध्यम"
        val isBelow = policy.enforceAttendance75Flag &&
            attendance.totalWorkingDays > 0 &&
            attendance.percentage < policy.minAttendancePercent

        val qrPayload = buildString {
            append("SVBP-ADMIT|")
            append("ID=").append(student.id).append('|')
            append("ROLL=").append(effectiveRecord.examRollNo).append('|')
            append("CLS=").append(student.className).append('-').append(student.section).append('|')
            append("EXAM=").append(termType.name).append('|')
            append("SESS=").append(academicSession)
            if (effectiveRecord.roomNo.isNotBlank()) {
                append("|RM=").append(effectiveRecord.roomNo).append("/S").append(effectiveRecord.seatNo)
            }
        }

        return PersonalizedAdmitCardData(
            student = student,
            record = effectiveRecord,
            streamAssignment = streamAssignment,
            streamDisplay = streamDisplay,
            mediumDisplay = mediumDisplay,
            termType = termType,
            attendance = attendance,
            isBelowMinAttendance = isBelow,
            entries = entries,
            qrPayload = qrPayload
        )
    }

    /**
     * Groups schedules by (Date, Shift, TimeWindow) for the official Notice-Board Time Table view & PDF.
     */
    fun buildNoticeBoardRows(
        schedules: List<TermExamSchedule>,
        termType: ExamTermType,
        wingFilter: SchoolWing? = null,
        classFilter: String? = null,
        streamFilter: MpbseStreamGroup? = null
    ): List<NoticeBoardRow> {
        val filtered = schedules.filter { s ->
            s.termEnum == termType &&
                (wingFilter == null || s.wingEnum == wingFilter) &&
                (classFilter.isNullOrBlank() || s.className.trim().equals(classFilter.trim(), ignoreCase = true)) &&
                (
                    streamFilter == null ||
                        s.streamCode.isBlank() ||
                        s.streamCode.equals(streamFilter.code, ignoreCase = true) ||
                        s.subjectCode in setOf("051", "052")
                    )
        }
        if (filtered.isEmpty()) return emptyList()

        return filtered
            .groupBy { Triple(it.examDateIso.trim(), it.shiftEnum, "${it.startTime} – ${it.endTime}") }
            .entries
            .sortedWith(
                compareBy<Map.Entry<Triple<String, ExamShift, String>, List<TermExamSchedule>>> { it.key.first.ifBlank { "9999-99-99" } }
                    .thenBy { it.key.second.ordinal }
            )
            .map { (key, group) ->
                val (dateIso, shiftEnum, timeWin) = key
                val repTime = group.firstOrNull { it.reportingTime.isNotBlank() }?.reportingTime
                    ?: if (shiftEnum == ExamShift.MORNING) "08:30 AM" else "12:30 PM"
                val cells = group
                    .sortedWith(compareBy<TermExamSchedule> { it.className.toIntOrNull() ?: 99 }.thenBy { it.section }.thenBy { it.streamCode }.thenBy { it.subjectCode })
                    .map { s ->
                        ClassSubjectCell(
                            className = s.className,
                            section = s.section,
                            streamCode = s.streamCode,
                            subjectCode = s.subjectCode,
                            subjectName = s.subjectName,
                            wing = s.wingEnum
                        )
                    }
                NoticeBoardRow(
                    examDateIso = dateIso,
                    dateDisplay = IstDateTimeHelper.formatDateDdMmYyyyIst(dateIso),
                    dayBilingual = dayOfWeekBilingual(dateIso),
                    shiftLabel = shiftEnum.bilingualLabel,
                    reportingTime = repTime,
                    timeWindow = timeWin,
                    classSubjectSummaries = cells
                )
            }
    }

    /**
     * Generates Excel-compatible UTF-8 BOM CSV for the Notice-Board Exam Time Table.
     */
    fun buildNoticeBoardCsv(
        rows: List<NoticeBoardRow>,
        termType: ExamTermType,
        academicSession: String
    ): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("\"स्कूल शिक्षा विभाग, मध्यप्रदेश शासन | SVBP SANDIPANI HSS SHAJAPUR\"")
        sb.appendLine("\"परीक्षा समय-सारिणी (EXAMINATION TIME TABLE) - ${termType.bilingualLabel} | सत्र: $academicSession\"")
        sb.appendLine("Date,Day,Shift,ReportingTime,ExamTime,Class,Section,Stream,SubjectCode,SubjectName")
        rows.forEach { row ->
            row.classSubjectSummaries.forEach { cell ->
                val safeSub = cell.subjectName.replace("\"", "\"\"")
                sb.appendLine(
                    "\"${row.dateDisplay}\",\"${row.dayBilingual}\",\"${row.shiftLabel}\",\"${row.reportingTime}\",\"${row.timeWindow}\",\"${cell.className}\",\"${cell.section}\",\"${shortStreamTag(cell.streamCode)}\",\"${cell.subjectCode}\",\"$safeSub\""
                )
            }
        }
        return sb.toString()
    }

    /**
     * Builds Room-wise Seating Chart & Invigilator Attendance Sheets (`उपस्थिति पत्रक`).
     */
    fun buildRoomSeatingSheets(
        records: List<StudentExamAdmitCardRecord>,
        studentsById: Map<String, Student>,
        termType: ExamTermType
    ): List<RoomSeatingSheet> {
        val termRecords = records.filter { it.termEnum == termType && it.roomNo.isNotBlank() }
        if (termRecords.isEmpty()) return emptyList()
        return termRecords
            .groupBy { it.roomNo.trim() }
            .entries
            .sortedBy { extractLeadingNumber(it.key) }
            .map { (room, list) ->
                val rows = list
                    .sortedWith(compareBy<StudentExamAdmitCardRecord> { it.seatNo }.thenBy { it.examRollNo })
                    .map { rec ->
                        val stu = studentsById[rec.studentId]
                        RoomSeatingRow(
                            seatNo = rec.seatNo,
                            examRollNo = rec.examRollNo,
                            studentId = rec.studentId,
                            studentName = stu?.name?.ifBlank { rec.studentName } ?: rec.studentName,
                            fatherName = stu?.fatherName.orEmpty(),
                            classSection = "${rec.className}-${rec.section}",
                            streamTag = shortStreamTag(rec.streamCode),
                            eligibilityStatus = rec.eligibilityEnum
                        )
                    }
                RoomSeatingSheet(roomNo = room, termType = termType, rows = rows)
            }
    }

    fun buildRoomSeatingCsv(
        sheets: List<RoomSeatingSheet>,
        academicSession: String
    ): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("\"SVBP SANDIPANI HSS SHAJAPUR - कक्ष-वार बैठक व्यवस्था एवं उपस्थिति पत्रक (Seating Chart) | सत्र: $academicSession\"")
        sb.appendLine("RoomNo,SeatNo,ExamRollNo,StudentName,FatherName,ClassSection,Stream,Eligibility,AnswerSheetNo,StudentSignature")
        sheets.forEach { sheet ->
            sheet.rows.forEach { r ->
                val sName = r.studentName.replace("\"", "\"\"")
                val fName = r.fatherName.replace("\"", "\"\"")
                sb.appendLine(
                    "\"${sheet.roomNo}\",\"${r.seatNo}\",\"${r.examRollNo}\",\"$sName\",\"$fName\",\"${r.classSection}\",\"${r.streamTag}\",\"${r.eligibilityStatus.englishLabel}\",\"\",\"\""
                )
            }
        }
        return sb.toString()
    }

    /**
     * Date-Wise Exam Room Seating & Invigilator Duty Demand Calculator.
     * Computes exact candidate count appearing on each exam date across ALL classes & streams
     * (e.g., on 11.01.2027 sums Class 10 English + Class 12 Physics/Economics/Animal Husbandry/Elements of Science)
     * and calculates required exam rooms & invigilators without overcrowding.
     */
    fun computeDateWiseExamDemand(
        schedules: List<TermExamSchedule>,
        students: List<Student>,
        streamByStudentId: Map<String, StudentStreamAssignment>,
        termType: ExamTermType,
        roomCapacity: Int = 24,
        classFilter: String? = null
    ): List<DateWiseExamDemandRow> {
        val safeCapacity = roomCapacity.coerceIn(6, 120)
        val termSchedules = schedules.filter { s ->
            s.termEnum == termType &&
                s.examDateIso.isNotBlank() &&
                (classFilter.isNullOrBlank() || s.className.trim().equals(classFilter.trim(), ignoreCase = true))
        }
        if (termSchedules.isEmpty()) return emptyList()

        return termSchedules
            .groupBy { it.examDateIso.trim() to it.shiftEnum }
            .entries
            .sortedWith(
                compareBy<Map.Entry<Pair<String, ExamShift>, List<TermExamSchedule>>> { it.key.first }
                    .thenBy { it.key.second.ordinal }
            )
            .map { (key, dateSchedules) ->
                val (dateIso, shiftEnum) = key
                val classesOnDate = dateSchedules.map { it.className.trim().lowercase(Locale.ROOT) }.toSet()
                val candidateStudents = students.filter { it.className.trim().lowercase(Locale.ROOT) in classesOnDate }

                // Track per-class appearing students and their appearing subjects
                val appearingByClass = linkedMapOf<String, MutableList<Pair<String, String>>>() // className -> (studentId, subjectShort)
                val distinctStudentIds = linkedSetOf<String>()

                candidateStudents.forEach { stu ->
                    val entries = resolvePersonalizedExamEntriesForStudent(
                        student = stu,
                        streamAssignment = streamByStudentId[stu.id],
                        allSchedules = dateSchedules,
                        termType = termType
                    )
                    if (entries.isNotEmpty() && distinctStudentIds.add(stu.id)) {
                        val subLabel = entries.first().subjectName.substringBefore(" (").trim().ifBlank { entries.first().subjectName }
                        appearingByClass.getOrPut(stu.className.trim()) { mutableListOf() } += (stu.id to subLabel)
                    }
                }

                val breakdown = appearingByClass.entries
                    .sortedBy { it.key.toIntOrNull() ?: 99 }
                    .map { (cls, list) ->
                        val topSubs = list.map { it.second }.distinct().take(3).joinToString(" / ")
                        DateWiseClassSubjectCount(
                            className = cls,
                            subjectSummary = topSubs,
                            studentCount = list.size
                        )
                    }

                val totalAppearing = distinctStudentIds.size
                val roomsNeeded = if (totalAppearing == 0) 0 else kotlin.math.ceil(totalAppearing.toDouble() / safeCapacity).toInt()
                val relievers = if (roomsNeeded == 0) 0 else kotlin.math.ceil(roomsNeeded / 4.0).toInt()
                val invigilators = roomsNeeded + relievers

                val sample = dateSchedules.first()
                val repTime = dateSchedules.firstOrNull { it.reportingTime.isNotBlank() }?.reportingTime
                    ?: if (shiftEnum == ExamShift.MORNING) "08:30 AM" else "12:30 PM"
                val timeWin = "${sample.startTime} – ${sample.endTime}"
                val distinctSubjects = dateSchedules
                    .map { "कक्षा ${it.className}: ${it.subjectName.substringBefore(" (").trim()}" }
                    .distinct()

                DateWiseExamDemandRow(
                    examDateIso = dateIso,
                    dateDisplay = IstDateTimeHelper.formatDateDdMmYyyyIst(dateIso),
                    dayBilingual = dayOfWeekBilingual(dateIso),
                    shift = shiftEnum,
                    reportingTime = repTime,
                    timeWindow = timeWin,
                    totalAppearingStudents = totalAppearing,
                    roomCapacity = safeCapacity,
                    roomsRequired = roomsNeeded,
                    invigilatorsRequired = invigilators,
                    relieversRequired = relievers,
                    classBreakdown = breakdown,
                    scheduledSubjects = distinctSubjects
                )
            }
    }

    fun buildDateWiseDemandCsv(
        rows: List<DateWiseExamDemandRow>,
        termType: ExamTermType,
        academicSession: String
    ): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("\"SVBP SANDIPANI HSS SHAJAPUR - तिथि-वार परीक्षार्थी संख्या, कक्ष एवं पर्यवेक्षक ड्यूटी योजना (Date-Wise Room & Invigilator Duty Plan)\"")
        sb.appendLine("\"परीक्षा: ${termType.bilingualLabel} | सत्र: $academicSession\"")
        sb.appendLine("Date,Day,Shift,ReportingTime,ExamTime,AppearingStudents,RoomCapacity,RoomsRequired,InvigilatorsRequired,RelieversIncluded,ClassSubjectBreakdown")
        rows.forEach { r ->
            val safeBreakdown = r.breakdownSummary.replace("\"", "\"\"")
            sb.appendLine(
                "\"${r.dateDisplay}\",\"${r.dayBilingual}\",\"${r.shift.bilingualLabel}\",\"${r.reportingTime}\",\"${r.timeWindow}\",${r.totalAppearingStudents},${r.roomCapacity},${r.roomsRequired},${r.invigilatorsRequired},${r.relieversRequired},\"$safeBreakdown\""
            )
        }
        return sb.toString()
    }

    internal fun isNsqfWildcardSchedule(sched: TermExamSchedule): Boolean {
        if (sched.isNsqfVocational) return true
        val n = sched.subjectName
        return n.contains("एन.एस.क्यू.एफ.", ignoreCase = true) ||
            n.contains("NSQF", ignoreCase = true) ||
            n.contains("ए.आई.", ignoreCase = true) ||
            n.contains("All NSQF", ignoreCase = true)
    }

    internal fun isNsqfOrAiSubject(code: String, name: String): Boolean {
        val c = code.trim()
        if (c in setOf("801", "802", "803", "804", "805", "806", "807", "808", "809", "810")) return true
        val bp = MpbseSubjectCatalog.findBlueprint(c.ifBlank { name })
        if (bp?.isNsqfVocational == true) return true
        val low = name.lowercase(Locale.ROOT)
        return low.contains("nsqf") ||
            low.contains("व्यावसायिक") ||
            low.contains("artificial intelligence") ||
            low.contains("ए.आई.") ||
            low.contains("it/ites") ||
            Regex("\\bai\\b").containsMatchIn(low)
    }

    /**
     * Resolves a student's enrolled subjects as `(subjectCode, subjectName)` pairs.
     */
    internal fun effectiveEnrolledSubjectsForStudent(
        student: Student,
        streamAssignment: StudentStreamAssignment?
    ): List<Pair<String, String>> {
        val cls = student.className.trim()
        if (streamAssignment != null && streamAssignment.mainSubjects.isNotEmpty()) {
            val list = mutableListOf<Pair<String, String>>()
            streamAssignment.mainSubjects.filter { it.isNotBlank() }.forEach { raw ->
                val bp = MpbseSubjectCatalog.findBlueprint(raw, cls)
                list += (bp?.subjectCode.orEmpty()) to (bp?.bilingualName ?: raw.trim())
            }
            if (streamAssignment.additionalSubject.isNotBlank()) {
                val bp = MpbseSubjectCatalog.findBlueprint(streamAssignment.additionalSubject, cls)
                list += (bp?.subjectCode.orEmpty()) to (bp?.bilingualName ?: streamAssignment.additionalSubject.trim())
            }
            return list
        }
        if (cls in setOf("9", "10", "11", "12")) {
            val stream = streamAssignment?.streamEnum ?: MpbseStreamGroup.safeValueOf(null, cls)
            return MpbseSubjectCatalog.defaultSubjectsForStream(cls, stream).map { it.subjectCode to it.bilingualName }
        }
        return emptyList()
    }

    internal fun subjectsMatch(
        codeA: String,
        nameA: String,
        codeB: String,
        nameB: String,
        className: String
    ): Boolean {
        val ca = codeA.trim()
        val cb = codeB.trim()
        if (ca.isNotBlank() && cb.isNotBlank() && ca.equals(cb, ignoreCase = true)) return true

        val bpA = MpbseSubjectCatalog.findBlueprint(ca.ifBlank { nameA }, className)
        val bpB = MpbseSubjectCatalog.findBlueprint(cb.ifBlank { nameB }, className)
        if (bpA != null && bpB != null) {
            return bpA.subjectCode.equals(bpB.subjectCode, ignoreCase = true)
        }
        val na = normalizeName(nameA)
        val nb = normalizeName(nameB)
        return na.isNotBlank() && nb.isNotBlank() && (na == nb || na.contains(nb) || nb.contains(na))
    }

    private fun canonicalSubjectKey(code: String, name: String, className: String): String {
        val bp = MpbseSubjectCatalog.findBlueprint(code.ifBlank { name }, className)
        if (bp != null) return bp.subjectCode.lowercase(Locale.ROOT)
        if (code.isNotBlank()) return code.trim().lowercase(Locale.ROOT)
        return normalizeName(name)
    }

    private fun normalizeName(raw: String): String =
        raw.trim().lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    private fun extractLeadingNumber(raw: String): Int {
        val digits = Regex("\\d+").find(raw)?.value
        return digits?.toIntOrNull() ?: Int.MAX_VALUE
    }
}
