package com.example.util

import com.example.data.model.AdmitCardEligibilityStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.ExamAdmitCardPolicy
import com.example.data.model.ExamTermType
import com.example.data.model.Student
import com.example.data.model.StudentExamAdmitCardRecord
import com.example.data.model.StudentStreamAssignment
import com.example.data.model.TermExamSchedule
import java.util.Locale

/**
 * Pure-Kotlin Exam Room Entry Admit Card QR Parser & Authoritative Verification Engine.
 *
 * Parses QR payloads generated on Student Admit Cards:
 *   `SVBP-ADMIT|ID=<studentId>|ROLL=<rollNo>|CLS=<cls>-<sec>|EXAM=<term>|SESS=<session>|RM=<room>/S<seat>`
 * as well as fallback Student ID Card QR / Code-128B barcodes or manual Exam Roll No. / Samagra ID lookups,
 * and cross-checks live school records for:
 *  - Authentic student identity
 *  - 75% Attendance / Principal Hold status (`ON_HOLD` vs `ELIGIBLE` / `ALLOWED_OVERRIDE`)
 *  - Assigned Exam Room & Seat verification (catches wrong-room entry immediately)
 *  - Exam Date & Enrolled Subject verification (e.g., Basic vs Standard Maths, PCM vs Arts)
 *  - Duplicate Gate Entry detection within the current invigilator session
 */
object AdmitCardQrVerificationEngine {

    data class ParsedAdmitCardQr(
        val isOfficialAdmitQr: Boolean,
        val studentId: String = "",
        val examRollNo: String = "",
        val classSection: String = "",
        val termTypeRaw: String = "",
        val academicSession: String = "",
        val roomNo: String = "",
        val seatNo: Int = 0,
        val rawLookupQuery: String = ""
    )

    enum class AdmitCardVerificationStatus(
        val hindiTitle: String,
        val englishTitle: String,
        val isEntryAllowed: Boolean
    ) {
        VERIFIED_ENTRY_ALLOWED(
            hindiTitle = "प्रवेश स्वीकृत (VERIFIED)",
            englishTitle = "Entry Approved",
            isEntryAllowed = true
        ),
        WRONG_ROOM_WARNING(
            hindiTitle = "गलत परीक्षा कक्ष (WRONG ROOM)",
            englishTitle = "Assigned to Different Room",
            isEntryAllowed = false
        ),
        NO_PAPER_ON_SELECTED_DATE(
            hindiTitle = "आज इस विषय की परीक्षा नहीं",
            englishTitle = "No Exam Scheduled Today",
            isEntryAllowed = false
        ),
        DENIED_ON_HOLD(
            hindiTitle = "प्रवेश रोका गया (ON HOLD)",
            englishTitle = "Admit Card On Hold",
            isEntryAllowed = false
        ),
        INVALID_OR_UNRECOGNIZED(
            hindiTitle = "अमान्य / अपंजीकृत QR कोड",
            englishTitle = "Invalid or Unknown QR",
            isEntryAllowed = false
        )
    }

    data class AdmitCardVerificationResult(
        val status: AdmitCardVerificationStatus,
        val headlineHi: String,
        val detailMessage: String,
        val rawPayload: String,
        val parsedQr: ParsedAdmitCardQr?,
        val cardData: ExamTimetableAndAdmitCardEngine.PersonalizedAdmitCardData?,
        val matchingDatePaper: ExamTimetableAndAdmitCardEngine.PersonalizedExamEntry?,
        val alreadyCheckedIn: Boolean = false,
        val scannedAtDisplay: String = ""
    )

    fun parseAdmitCardQrPayload(raw: String): ParsedAdmitCardQr? {
        val cleaned = raw.trim()
        if (cleaned.isBlank()) return null

        if (cleaned.startsWith("SVBP-ADMIT|", ignoreCase = true)) {
            val fields = mutableMapOf<String, String>()
            cleaned.split("|").drop(1).forEach { part ->
                val eq = part.indexOf('=')
                if (eq > 0) {
                    val key = part.substring(0, eq).trim().uppercase(Locale.ROOT)
                    val value = part.substring(eq + 1).trim()
                    fields[key] = value
                }
            }
            val rmToken = fields["RM"].orEmpty()
            val roomPart = rmToken.substringBefore("/S").trim()
            val seatPart = rmToken.substringAfter("/S", "").trim().toIntOrNull() ?: 0
            return ParsedAdmitCardQr(
                isOfficialAdmitQr = true,
                studentId = fields["ID"].orEmpty(),
                examRollNo = fields["ROLL"].orEmpty(),
                classSection = fields["CLS"].orEmpty(),
                termTypeRaw = fields["EXAM"].orEmpty(),
                academicSession = fields["SESS"].orEmpty(),
                roomNo = roomPart,
                seatNo = seatPart,
                rawLookupQuery = cleaned
            )
        }

        // Also support standard Student ID QR payloads like "SVBP-STU|ID=...|..." or plain roll/samagra lookup
        if (cleaned.contains("|") && cleaned.contains("ID=", ignoreCase = true)) {
            val idVal = cleaned.split("|")
                .firstOrNull { it.trim().startsWith("ID=", ignoreCase = true) }
                ?.substringAfter("=")
                ?.trim()
                .orEmpty()
            if (idVal.isNotBlank()) {
                return ParsedAdmitCardQr(
                    isOfficialAdmitQr = false,
                    studentId = idVal,
                    rawLookupQuery = cleaned
                )
            }
        }

        return ParsedAdmitCardQr(
            isOfficialAdmitQr = false,
            examRollNo = cleaned,
            rawLookupQuery = cleaned
        )
    }

    fun verifyScannedAdmitCard(
        rawPayload: String,
        selectedTerm: ExamTermType,
        expectedRoomNo: String = "ALL",
        examDateIso: String = "ALL",
        students: List<Student>,
        admitCards: List<StudentExamAdmitCardRecord>,
        studentStreams: List<StudentStreamAssignment>,
        schedules: List<TermExamSchedule>,
        attendanceRecords: List<AttendanceRecord>,
        admitPolicy: ExamAdmitCardPolicy,
        academicSession: String = "2026-27",
        alreadyCheckedInStudentIds: Set<String> = emptySet(),
        scannedAtDisplay: String = "",
        holidayDatesIso: Set<String> = emptySet()
    ): AdmitCardVerificationResult {
        val parsed = parseAdmitCardQrPayload(rawPayload)
            ?: return AdmitCardVerificationResult(
                status = AdmitCardVerificationStatus.INVALID_OR_UNRECOGNIZED,
                headlineHi = "खाली या अमान्य QR कोड",
                detailMessage = "कृपया विद्यार्थी का आधिकारिक प्रवेश पत्र QR कोड कैमरे के सामने रखें।",
                rawPayload = rawPayload,
                parsedQr = null,
                cardData = null,
                matchingDatePaper = null,
                scannedAtDisplay = scannedAtDisplay
            )

        // Resolve effective term: if official QR specifies an exam term, prefer it when matching
        val qrTerm = parsed.termTypeRaw.takeIf { it.isNotBlank() }?.let { rawTerm ->
            ExamTermType.entries.firstOrNull { it.name.equals(rawTerm, ignoreCase = true) }
        }
        val effectiveTerm = qrTerm ?: selectedTerm

        val termRecords = admitCards.filter { it.termEnum == effectiveTerm }
        val streamByStudentId = studentStreams.associateBy { it.studentId }

        // 1. Match student authoritatively in live directory
        val matchedRecordByRoll = if (parsed.examRollNo.isNotBlank()) {
            termRecords.firstOrNull { it.examRollNo.trim().equals(parsed.examRollNo.trim(), ignoreCase = true) }
        } else null

        val matchedStudent = when {
            parsed.studentId.isNotBlank() -> students.firstOrNull { it.id.trim().equals(parsed.studentId.trim(), ignoreCase = true) }
            matchedRecordByRoll != null -> students.firstOrNull { it.id.trim().equals(matchedRecordByRoll.studentId.trim(), ignoreCase = true) }
            else -> null
        } ?: findStudentByFallbackToken(parsed.rawLookupQuery, students)

        if (matchedStudent == null) {
            return AdmitCardVerificationResult(
                status = AdmitCardVerificationStatus.INVALID_OR_UNRECOGNIZED,
                headlineHi = "विद्यार्थी रिकॉर्ड नहीं मिला (Not Found)",
                detailMessage = "स्कैन किया गया कोड '${rawPayload.take(48)}' विद्यालय की छात्र सूची में पंजीकृत नहीं है।",
                rawPayload = rawPayload,
                parsedQr = parsed,
                cardData = null,
                matchingDatePaper = null,
                scannedAtDisplay = scannedAtDisplay
            )
        }

        val liveRecord = termRecords.firstOrNull { it.studentId.trim().equals(matchedStudent.id.trim(), ignoreCase = true) }
            ?: admitCards.firstOrNull { it.studentId.trim().equals(matchedStudent.id.trim(), ignoreCase = true) }

        val cardData = ExamTimetableAndAdmitCardEngine.buildPersonalizedAdmitCardData(
            student = matchedStudent,
            record = liveRecord,
            streamAssignment = streamByStudentId[matchedStudent.id],
            allSchedules = schedules,
            attendanceRecords = attendanceRecords,
            termType = effectiveTerm,
            policy = admitPolicy,
            academicSession = academicSession,
            holidayDatesIso = holidayDatesIso
        )

        val isDuplicate = matchedStudent.id in alreadyCheckedInStudentIds

        // 2. Check On-Hold / Attendance Eligibility Gate
        if (!cardData.record.eligibilityEnum.isIssuable) {
            val reason = cardData.record.holdReason.ifBlank {
                "उपस्थिति ${admitPolicy.minAttendancePercent.toInt()}% से कम (${cardData.attendance.percentage}%) होने के कारण प्रवेश पत्र होल्ड पर है।"
            }
            return AdmitCardVerificationResult(
                status = AdmitCardVerificationStatus.DENIED_ON_HOLD,
                headlineHi = "प्रवेश वर्जित — प्रवेश पत्र होल्ड पर है",
                detailMessage = "$reason कृपया प्राचार्य / परीक्षा प्रभारी से अनुमति प्राप्त करें।",
                rawPayload = rawPayload,
                parsedQr = parsed,
                cardData = cardData,
                matchingDatePaper = null,
                alreadyCheckedIn = isDuplicate,
                scannedAtDisplay = scannedAtDisplay
            )
        }

        // 3. Check Assigned Exam Room against Teacher's Selected Room Gate (if specific room selected)
        val assignedRoom = cardData.record.roomNo.ifBlank { parsed.roomNo }.trim()
        val assignedSeat = if (cardData.record.seatNo > 0) cardData.record.seatNo else parsed.seatNo
        val cleanExpectedRoom = expectedRoomNo.trim()
        if (cleanExpectedRoom.isNotBlank() &&
            !cleanExpectedRoom.equals("ALL", ignoreCase = true) &&
            assignedRoom.isNotBlank() &&
            !assignedRoom.equals(cleanExpectedRoom, ignoreCase = true)
        ) {
            val seatSuffix = if (assignedSeat > 0) " • सीट #$assignedSeat" else ""
            return AdmitCardVerificationResult(
                status = AdmitCardVerificationStatus.WRONG_ROOM_WARNING,
                headlineHi = "गलत परीक्षा कक्ष — कृपया $assignedRoom में भेजें",
                detailMessage = "यह परीक्षार्थी $cleanExpectedRoom के बजाय $assignedRoom$seatSuffix में आवंटित है।",
                rawPayload = rawPayload,
                parsedQr = parsed,
                cardData = cardData,
                matchingDatePaper = findMatchingDatePaper(cardData, examDateIso),
                alreadyCheckedIn = isDuplicate,
                scannedAtDisplay = scannedAtDisplay
            )
        }

        // 4. Check Exam Date / Subject Enrollment Gate (if teacher selected a specific exam date)
        val cleanDate = examDateIso.trim()
        val matchingPaper = findMatchingDatePaper(cardData, cleanDate)
        if (cleanDate.isNotBlank() && !cleanDate.equals("ALL", ignoreCase = true) && matchingPaper == null) {
            val nextPaper = cardData.entries.firstOrNull { it.examDateIso >= cleanDate } ?: cardData.entries.firstOrNull()
            val nextHint = if (nextPaper != null) {
                " अगला पेपर: ${nextPaper.dateDisplay} (${nextPaper.subjectName})।"
            } else ""
            return AdmitCardVerificationResult(
                status = AdmitCardVerificationStatus.NO_PAPER_ON_SELECTED_DATE,
                headlineHi = "दिनांक ${IstDateTimeHelper.formatDateDdMmYyyyIst(cleanDate)} को कोई पेपर नहीं",
                detailMessage = "${matchedStudent.name} (${cardData.streamDisplay}) के पंजीकृत विषयों में आज की तिथि पर कोई परीक्षा निर्धारित नहीं है।$nextHint",
                rawPayload = rawPayload,
                parsedQr = parsed,
                cardData = cardData,
                matchingDatePaper = null,
                alreadyCheckedIn = isDuplicate,
                scannedAtDisplay = scannedAtDisplay
            )
        }

        // 5. Verified & Approved for Exam Room Entry!
        val roomInfo = buildString {
            if (assignedRoom.isNotBlank()) append(assignedRoom) else append("आवंटित कक्ष")
            if (assignedSeat > 0) append(" • सीट #$assignedSeat")
        }
        val paperDetail = matchingPaper?.let {
            "पेपर: (${it.subjectCode}) ${it.subjectName} • समय: ${it.examTimeWindow}"
        } ?: "${cardData.entries.size} पंजीकृत विषय • ${effectiveTerm.hindiLabel}"

        val dupPrefix = if (isDuplicate) "पुनः स्कैन (पहले प्रवेश दर्ज) • " else ""
        return AdmitCardVerificationResult(
            status = AdmitCardVerificationStatus.VERIFIED_ENTRY_ALLOWED,
            headlineHi = if (isDuplicate) "सत्यापित (पुनः प्रवेश जांच)" else "प्रवेश पत्र सत्यापित — कक्ष प्रवेश स्वीकृत",
            detailMessage = "$dupPrefix$roomInfo | $paperDetail",
            rawPayload = rawPayload,
            parsedQr = parsed,
            cardData = cardData,
            matchingDatePaper = matchingPaper,
            alreadyCheckedIn = isDuplicate,
            scannedAtDisplay = scannedAtDisplay
        )
    }

    private fun findMatchingDatePaper(
        cardData: ExamTimetableAndAdmitCardEngine.PersonalizedAdmitCardData,
        examDateIso: String
    ): ExamTimetableAndAdmitCardEngine.PersonalizedExamEntry? {
        val clean = examDateIso.trim()
        if (clean.isBlank() || clean.equals("ALL", ignoreCase = true)) {
            return cardData.entries.firstOrNull()
        }
        return cardData.entries.firstOrNull { it.examDateIso.trim().equals(clean, ignoreCase = true) }
    }

    private fun findStudentByFallbackToken(token: String, students: List<Student>): Student? {
        val q = token.trim()
        if (q.isBlank()) return null
        return students.firstOrNull { stu ->
            stu.id.trim().equals(q, ignoreCase = true) ||
                stu.rollNo.trim().equals(q, ignoreCase = true) ||
                (stu.samagraId.isNotBlank() && stu.samagraId.trim().equals(q, ignoreCase = true)) ||
                (stu.scholarNo.isNotBlank() && stu.scholarNo.trim().equals(q, ignoreCase = true)) ||
                (stu.penNumber.isNotBlank() && stu.penNumber.trim().equals(q, ignoreCase = true)) ||
                BarcodeGenerator.buildStudentBarcodeValue(stu).equals(q, ignoreCase = true)
        }
    }
}
