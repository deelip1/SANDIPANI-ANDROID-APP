package com.example.util

import com.example.data.model.CompetencyWrittenTest
import com.example.data.model.DakshataExam
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.StudentRubricEvaluationDoc
import com.example.data.model.TermExamMarkRecord
import com.example.data.model.TermExamSchedule
import com.example.data.model.buildStablePratibhaSheetId
import java.util.Locale

enum class SectionCopyDirection(val labelHi: String, val labelEn: String) {
    PUSH_COPY_TO_OTHERS("अन्य सेक्शनों में कॉपी करें", "Copy to Other Sections"),
    PULL_IMPORT_FROM_SECTION("अन्य सेक्शन से इम्पोर्ट करें", "Import from Another Section")
}

enum class SectionCopyMode(
    val wireValue: String,
    val labelHi: String,
    val labelEn: String,
    val descriptionHi: String
) {
    FILL_EMPTY_ONLY(
        wireValue = "FILL_EMPTY_ONLY",
        labelHi = "केवल रिक्त / नया भरें (सुरक्षित डिफ़ॉल्ट)",
        labelEn = "Fill Empty / Missing Only (Safe Default)",
        descriptionHi = "जिन सेक्शनों में पहले से प्रश्न/सेटअप मौजूद है उन्हें नहीं बदला जाएगा; केवल खाली सेक्शन या अनुपलब्ध प्रश्न जोड़े जाएंगे।"
    ),
    REPLACE_EXISTING(
        wireValue = "REPLACE_EXISTING",
        labelHi = "मौजूदा सेटअप बदलें (Replace Existing Setup)",
        labelEn = "Replace Existing Setup",
        descriptionHi = "चयनित सेक्शनों का परीक्षा सेटअप (प्रश्न, LO कोड, पूर्णांक/उत्तीर्णांक, रुब्रिक्स) नए से अपडेट होगा — विद्यार्थियों के दर्ज अंक सुरक्षित रहेंगे।"
    )
}

data class SectionSetupCandidate(
    val section: String,
    val existingDocId: String? = null,
    val label: String,
    val hasExistingSetup: Boolean,
    val setupSummaryText: String,
    val hasExistingStudentMarks: Boolean,
    val existingMarksCount: Int
)

data class SectionCopyPreview(
    val sourceLabel: String,
    val targetLabels: List<String>,
    val itemSummaryText: String,
    val affectedExistingMarksTargets: Int,
    val totalAffectedStudentMarksCount: Int
)

data class PratibhaExamCopyBuildResult(
    val exam: PratibhaParvExam,
    val updatedQuestionsCount: Int,
    val updatedLoCount: Int,
    val skippedCount: Int,
    val isNewTargetExam: Boolean
) {
    val totalTargetQuestions: Int get() = exam.effectiveQuestions.size
    val mappedLoCountAfter: Int get() = exam.effectiveQuestions.count { it.hasMappedLo }
}

/**
 * Pure helper engine for safe cross-section copying & importing of Exam Structure, Questions, LOs, and Rubrics.
 *
 * Strict invariants:
 * - Only targets sections of the exact SAME (academicSession, examKey/termType, className, subjectName, streamCode).
 * - Never copies student marks, attendance, grades, or response rows.
 * - Uses deterministic IDs so repeated copies are idempotent and duplicate docs never appear.
 */
object ExamSectionCopyEngine {

    // =========================================================================
    // 1. PRATIBHA PARV
    // =========================================================================

    fun normalizeAcademicSession(raw: String): String {
        val clean = raw.trim().replace(" ", "")
        if (clean.isBlank()) return ""
        val match = Regex("^(\\d{4})[-/](\\d{2,4})$").matchEntire(clean)
        if (match != null) {
            val start = match.groupValues[1]
            val endRaw = match.groupValues[2]
            val endShort = if (endRaw.length == 4) endRaw.takeLast(2) else endRaw.padStart(2, '0')
            return "$start-$endShort"
        }
        return clean.lowercase(Locale.ROOT)
    }

    fun academicSessionsMatch(a: String, b: String): Boolean {
        val normA = normalizeAcademicSession(a)
        val normB = normalizeAcademicSession(b)
        if (normA.isBlank() || normB.isBlank()) return true
        return normA.equals(normB, ignoreCase = true)
    }

    fun findMatchingPratibhaExam(
        exams: List<PratibhaParvExam>,
        examYear: Int,
        academicSession: String,
        className: String,
        section: String,
        subjectName: String
    ): PratibhaParvExam? {
        val cleanClass = className.trim()
        val cleanSec = section.trim().ifBlank { "A" }
        val baseMatches = exams.filter {
            it.examYear == examYear &&
                it.className.trim().equals(cleanClass, ignoreCase = true) &&
                it.section.trim().ifBlank { "A" }.equals(cleanSec, ignoreCase = true) &&
                ExamTeacherAccessResolver.subjectsMatch(it.subjectName, subjectName)
        }
        if (baseMatches.isEmpty()) return null
        val sessionMatches = baseMatches.filter { academicSessionsMatch(it.academicSession, academicSession) }
        val pool = sessionMatches.ifEmpty { baseMatches }
        return pool.maxByOrNull { ex ->
            val mappedScore = ex.effectiveQuestions.count { it.hasMappedLo } * 10
            val persistedBonus = if (ex.id.isNotBlank() && ex.createdAt != null) 5 else 0
            mappedScore + persistedBonus
        }
    }

    fun buildPratibhaCopyCandidates(
        sourceExam: PratibhaParvExam,
        availableSections: List<String>,
        allExams: List<PratibhaParvExam>,
        allSheets: List<PratibhaParvSheet>,
        direction: SectionCopyDirection,
        allowedTargetSections: Set<String>? = null
    ): List<SectionSetupCandidate> {
        val cleanSourceSec = sourceExam.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
        val cleanClass = sourceExam.className.trim()
        val cleanSession = sourceExam.academicSession.trim()

        val allNormalizedSecs = (availableSections + allExams.filter {
            it.className.trim().equals(cleanClass, ignoreCase = true) &&
                it.examYear == sourceExam.examYear &&
                academicSessionsMatch(it.academicSession, cleanSession) &&
                ExamTeacherAccessResolver.subjectsMatch(it.subjectName, sourceExam.subjectName)
        }.map { it.section })
            .map { it.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }
            .distinct()
            .filter { !it.equals(cleanSourceSec, ignoreCase = true) && it != "ALL" }
            .filter { allowedTargetSections == null || it in allowedTargetSections }
            .sorted()

        return allNormalizedSecs.mapNotNull { targetSec ->
            val existingExam = findMatchingPratibhaExam(
                exams = allExams,
                examYear = sourceExam.examYear,
                academicSession = cleanSession,
                className = cleanClass,
                section = targetSec,
                subjectName = sourceExam.subjectName
            )
            val mappedLos = existingExam?.effectiveQuestions?.count { it.hasMappedLo } ?: 0
            val qCount = existingExam?.effectiveQuestions?.size ?: 0
            val hasCustomQuestions = existingExam != null &&
                (existingExam.questions.any { it.hasMappedLo || it.questionText.isNotBlank() } ||
                    existingExam.questions.size != 26)

            if (direction == SectionCopyDirection.PULL_IMPORT_FROM_SECTION && existingExam == null) {
                return@mapNotNull null
            }

            val existingSheet = allSheets.firstOrNull { sheet ->
                (existingExam != null && sheet.examId == existingExam.id) || (
                    sheet.className.trim().equals(cleanClass, ignoreCase = true) &&
                        sheet.section.trim().ifBlank { "A" }.equals(targetSec, ignoreCase = true) &&
                        ExamTeacherAccessResolver.subjectsMatch(sheet.subjectName, sourceExam.subjectName) &&
                        sheet.examYear == sourceExam.examYear &&
                        academicSessionsMatch(sheet.academicSession, cleanSession)
                    )
            }
            val marksCount = existingSheet?.studentEntries?.count { (_, e) ->
                e.absent || e.questionMarks.values.any { it.isNotBlank() }
            } ?: 0

            val summary = if (existingExam != null) {
                "$qCount प्रश्न • $mappedLos LO मैप • पूर्णांक ${existingExam.totalMaxMarks.toInt()}"
            } else {
                "सेटअप खाली (अभी तक पेपर कॉन्फ़िगर नहीं)"
            }
            SectionSetupCandidate(
                section = targetSec,
                existingDocId = existingExam?.id,
                label = "कक्षा $cleanClass-$targetSec",
                hasExistingSetup = hasCustomQuestions || (existingExam != null && mappedLos > 0),
                setupSummaryText = summary,
                hasExistingStudentMarks = marksCount > 0,
                existingMarksCount = marksCount
            )
        }
    }

    fun buildCopiedPratibhaExamId(
        examYear: Int,
        className: String,
        targetSection: String,
        subjectName: String
    ): String {
        val cleanClass = className.trim().uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]"), "")
        val cleanSec = targetSection.trim().ifBlank { "A" }.uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]"), "")
        val cleanSub = subjectName.trim().lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "sub_${subjectName.hashCode().toUInt().toString(16)}" }
            .take(36)
        return "pp_exam_${examYear}_c${cleanClass}_${cleanSec}_${cleanSub}"
    }

    fun buildCopiedPratibhaExamDetailed(
        sourceExam: PratibhaParvExam,
        targetSection: String,
        existingTargetExam: PratibhaParvExam?,
        mode: SectionCopyMode,
        actorUid: String,
        actorName: String
    ): PratibhaExamCopyBuildResult {
        val cleanSec = targetSection.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
        val deterministicId = existingTargetExam?.id?.takeIf { it.isNotBlank() }
            ?: buildCopiedPratibhaExamId(
                examYear = sourceExam.examYear,
                className = sourceExam.className,
                targetSection = cleanSec,
                subjectName = sourceExam.subjectName
            )

        val sourceQuestions = sourceExam.effectiveQuestions
        var updatedQuestionsCount = 0
        var updatedLoCount = 0
        var skippedCount = 0
        val existingTargetQs = existingTargetExam?.questions.orEmpty()
        val existingByNum = existingTargetQs.associateBy { it.questionNumber }

        val mergedQuestions = if (mode == SectionCopyMode.FILL_EMPTY_ONLY && existingTargetExam != null && existingTargetQs.isNotEmpty()) {
            val mergedFromSource = sourceQuestions.map { srcQ ->
                val cur = existingByNum[srcQ.questionNumber]
                if (cur == null) {
                    updatedQuestionsCount++
                    if (srcQ.hasMappedLo) updatedLoCount++
                    srcQ
                } else {
                    val curHasLo = cur.hasMappedLo
                    val srcHasLo = srcQ.hasMappedLo
                    val shouldFillLo = !curHasLo && srcHasLo

                    val nextLoId = if (shouldFillLo) srcQ.loId else cur.loId
                    val nextLoCode = if (shouldFillLo) srcQ.loCode else cur.loCode
                    val nextLoDescHi = if (shouldFillLo) srcQ.loDescriptionHi else cur.loDescriptionHi
                    val nextLoDescEn = if (shouldFillLo) srcQ.loDescriptionEn else cur.loDescriptionEn
                    val nextQText = cur.questionText.ifBlank { srcQ.questionText }
                    val nextQType = cur.questionType.ifBlank { srcQ.questionType }
                    val nextChapter = cur.chapterOrTopic.ifBlank { srcQ.chapterOrTopic }
                    val nextMaxMarks = if (cur.maxMarks > 0.0) cur.maxMarks else srcQ.maxMarks

                    val merged = cur.copy(
                        maxMarks = nextMaxMarks,
                        loId = nextLoId,
                        loCode = nextLoCode,
                        loDescriptionHi = nextLoDescHi,
                        loDescriptionEn = nextLoDescEn,
                        questionText = nextQText,
                        questionType = nextQType,
                        chapterOrTopic = nextChapter
                    )
                    if (merged != cur) {
                        updatedQuestionsCount++
                        if (!curHasLo && merged.hasMappedLo) {
                            updatedLoCount++
                        }
                    } else {
                        skippedCount++
                    }
                    merged
                }
            }
            val sourceNums = sourceQuestions.map { it.questionNumber }.toSet()
            val extraTargetQs = existingTargetQs.filter { it.questionNumber !in sourceNums }
            (mergedFromSource + extraTargetQs).sortedBy { it.questionNumber }
        } else {
            sourceQuestions.forEach { srcQ ->
                val cur = existingByNum[srcQ.questionNumber]
                if (cur == null || cur != srcQ) {
                    updatedQuestionsCount++
                    if (srcQ.hasMappedLo && cur?.hasMappedLo != true) {
                        updatedLoCount++
                    }
                } else {
                    skippedCount++
                }
            }
            sourceQuestions
        }

        val effectiveBands = if (mode == SectionCopyMode.FILL_EMPTY_ONLY && existingTargetExam != null && existingTargetExam.gradeBands.isNotEmpty()) {
            existingTargetExam.effectiveGradeBands
        } else {
            sourceExam.effectiveGradeBands
        }

        val computedTotalMax = mergedQuestions.sumOf { it.maxMarks }.takeIf { it > 0.0 } ?: sourceExam.totalMaxMarks

        val builtExam = com.example.data.model.PratibhaParvExam(
            id = deterministicId,
            ownerId = existingTargetExam?.ownerId?.ifBlank { sourceExam.ownerId } ?: sourceExam.ownerId,
            academicSession = existingTargetExam?.academicSession?.ifBlank { sourceExam.academicSession } ?: sourceExam.academicSession,
            examYear = sourceExam.examYear,
            examName = sourceExam.examName,
            className = sourceExam.className.trim(),
            section = cleanSec,
            subjectName = existingTargetExam?.subjectName?.ifBlank { sourceExam.subjectName } ?: sourceExam.subjectName,
            examDateIso = existingTargetExam?.examDateIso?.ifBlank { sourceExam.examDateIso } ?: sourceExam.examDateIso,
            teacherUid = existingTargetExam?.teacherUid?.ifBlank { actorUid } ?: actorUid,
            teacherName = existingTargetExam?.teacherName?.ifBlank { actorName } ?: actorName,
            allowDecimalMarks = sourceExam.allowDecimalMarks,
            totalEnrolledCount = existingTargetExam?.totalEnrolledCount ?: 0,
            totalPresentCount = existingTargetExam?.totalPresentCount ?: 0,
            totalAbsentCount = existingTargetExam?.totalAbsentCount ?: 0,
            status = existingTargetExam?.status ?: sourceExam.status,
            totalMaxMarks = computedTotalMax,
            questions = mergedQuestions,
            gradeBands = effectiveBands,
            createdByUid = existingTargetExam?.createdByUid?.ifBlank { actorUid } ?: actorUid,
            updatedByUid = actorUid,
            createdAt = existingTargetExam?.createdAt
        )
        return PratibhaExamCopyBuildResult(
            exam = builtExam,
            updatedQuestionsCount = updatedQuestionsCount,
            updatedLoCount = updatedLoCount,
            skippedCount = skippedCount,
            isNewTargetExam = existingTargetExam == null || existingTargetExam.createdAt == null
        )
    }

    fun buildCopiedPratibhaExam(
        sourceExam: PratibhaParvExam,
        targetSection: String,
        existingTargetExam: PratibhaParvExam?,
        mode: SectionCopyMode,
        actorUid: String,
        actorName: String
    ): PratibhaParvExam = buildCopiedPratibhaExamDetailed(
        sourceExam = sourceExam,
        targetSection = targetSection,
        existingTargetExam = existingTargetExam,
        mode = mode,
        actorUid = actorUid,
        actorName = actorName
    ).exam

    fun buildSyncedPratibhaSheetSetup(
        copiedExam: PratibhaParvExam,
        existingTargetSheet: PratibhaParvSheet?,
        actorUid: String
    ): PratibhaParvSheet? {
        val sheet = existingTargetSheet ?: return null
        if (!sheet.isEditableByTeacher) return null
        return sheet.copy(
            examId = copiedExam.id.ifBlank { sheet.examId },
            allowDecimalMarks = copiedExam.allowDecimalMarks,
            totalMaxMarks = copiedExam.totalMaxMarks,
            questionsSnapshot = copiedExam.effectiveQuestions,
            gradeBandsSnapshot = copiedExam.effectiveGradeBands,
            updatedByUid = actorUid
        )
    }

    // =========================================================================
    // 2. TERM EXAMINATIONS / MP BOARD 9-12 / PRE-BOARD SCHEDULES
    // =========================================================================

    fun buildTermScheduleCopyCandidates(
        sourceSchedule: TermExamSchedule,
        availableSections: List<String>,
        allSchedules: List<TermExamSchedule>,
        allMarks: List<TermExamMarkRecord>,
        direction: SectionCopyDirection,
        allowedTargetSections: Set<String>? = null
    ): List<SectionSetupCandidate> {
        val cleanSourceSec = sourceSchedule.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
        val cleanClass = sourceSchedule.className.trim()
        val cleanStream = sourceSchedule.streamCode.trim()

        val allSecs = (availableSections + allSchedules.filter {
            it.className.trim().equals(cleanClass, ignoreCase = true) &&
                it.termType.equals(sourceSchedule.termType, ignoreCase = true) &&
                it.academicSession.trim().equals(sourceSchedule.academicSession.trim(), ignoreCase = true) &&
                ExamTeacherAccessResolver.subjectsMatch(it.subjectName, sourceSchedule.subjectName) &&
                (cleanStream.isBlank() || it.streamCode.isBlank() || it.streamCode.equals(cleanStream, ignoreCase = true))
        }.map { it.section })
            .map { it.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }
            .distinct()
            .filter { !it.equals(cleanSourceSec, ignoreCase = true) && it != "ALL" }
            .filter { allowedTargetSections == null || it in allowedTargetSections }
            .sorted()

        return allSecs.mapNotNull { targetSec ->
            val existing = allSchedules.firstOrNull {
                it.academicSession.trim().equals(sourceSchedule.academicSession.trim(), ignoreCase = true) &&
                    it.termType.equals(sourceSchedule.termType, ignoreCase = true) &&
                    it.className.trim().equals(cleanClass, ignoreCase = true) &&
                    it.section.trim().ifBlank { "A" }.equals(targetSec, ignoreCase = true) &&
                    ExamTeacherAccessResolver.subjectsMatch(it.subjectName, sourceSchedule.subjectName) &&
                    (cleanStream.isBlank() || it.streamCode.isBlank() || it.streamCode.equals(cleanStream, ignoreCase = true))
            }
            if (direction == SectionCopyDirection.PULL_IMPORT_FROM_SECTION && existing == null) {
                return@mapNotNull null
            }

            val marksCount = allMarks.count { m ->
                m.className.trim().equals(cleanClass, ignoreCase = true) &&
                    m.section.trim().ifBlank { "A" }.equals(targetSec, ignoreCase = true) &&
                    m.termType.equals(sourceSchedule.termType, ignoreCase = true) &&
                    ExamTeacherAccessResolver.subjectsMatch(m.subjectName, sourceSchedule.subjectName)
            }

            val summary = if (existing != null) {
                val splitTxt = if (existing.usesSplitMarks) {
                    "${existing.effectiveTheoryMax.toInt()} Th + ${existing.effectivePracticalMax.toInt()} Pr = ${existing.maxMarks.toInt()}"
                } else {
                    "पूर्णांक ${existing.maxMarks.toInt()} • उत्तीर्ण ${existing.passingMarks.toInt()}"
                }
                "$splitTxt (${existing.examDateIso.ifBlank { "तिथि रिक्त" }})"
            } else {
                "सेटअप/समय-सारिणी अभी नहीं बनी"
            }

            SectionSetupCandidate(
                section = targetSec,
                existingDocId = existing?.id,
                label = "कक्षा $cleanClass-$targetSec",
                hasExistingSetup = existing != null,
                setupSummaryText = summary,
                hasExistingStudentMarks = marksCount > 0,
                existingMarksCount = marksCount
            )
        }
    }

    fun buildDeterministicTermScheduleId(
        ownerId: String,
        termType: String,
        className: String,
        section: String,
        subjectName: String,
        streamCode: String
    ): String {
        val cleanOwner = ownerId.replace(Regex("[^A-Za-z0-9]"), "").take(16)
        val safeClass = className.trim().replace(Regex("[^A-Za-z0-9]"), "")
        val safeSec = section.trim().ifBlank { "A" }.uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]"), "")
        val safeStream = streamCode.trim().uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9_]"), "").take(20).ifBlank { "GEN" }
        val safeSub = subjectName.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "_").take(24)
        return "${cleanOwner}_${termType}_${safeClass}_${safeSec}_${safeStream}_${safeSub}"
    }

    fun buildCopiedTermSchedule(
        source: TermExamSchedule,
        targetSection: String,
        existingTarget: TermExamSchedule?,
        mode: SectionCopyMode,
        actorUid: String
    ): TermExamSchedule {
        val cleanSec = targetSection.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
        val docId = existingTarget?.id?.takeIf { it.isNotBlank() }
            ?: buildDeterministicTermScheduleId(
                ownerId = source.ownerId,
                termType = source.termType,
                className = source.className,
                section = cleanSec,
                subjectName = source.subjectName,
                streamCode = source.streamCode
            )
        if (mode == SectionCopyMode.FILL_EMPTY_ONLY && existingTarget != null) {
            return existingTarget.copy(
                id = docId,
                streamCode = existingTarget.streamCode.ifBlank { source.streamCode },
                subjectCode = existingTarget.subjectCode.ifBlank { source.subjectCode },
                instructions = existingTarget.instructions.ifBlank { source.instructions },
                examDateIso = existingTarget.examDateIso.ifBlank { source.examDateIso },
                updatedByUid = actorUid
            )
        }
        return source.copy(
            id = docId,
            ownerId = existingTarget?.ownerId?.ifBlank { source.ownerId } ?: source.ownerId,
            section = cleanSec,
            roomNo = existingTarget?.roomNo ?: "",
            invigilatorName = existingTarget?.invigilatorName ?: "",
            invigilatorUid = existingTarget?.invigilatorUid ?: "",
            createdByUid = existingTarget?.createdByUid?.ifBlank { actorUid } ?: actorUid,
            updatedByUid = actorUid,
            createdAt = existingTarget?.createdAt
        )
    }

    // =========================================================================
    // 3. DAKSHATA TRACKER
    // =========================================================================

    fun buildDakshataCopyCandidates(
        sourceExam: DakshataExam,
        availableSections: List<String>,
        allExams: List<DakshataExam>,
        allSheets: List<DakshataMarksSheet>,
        direction: SectionCopyDirection,
        allowedTargetSections: Set<String>? = null
    ): List<SectionSetupCandidate> {
        val cleanSourceSec = sourceExam.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
        val cleanClass = sourceExam.className.trim()

        val allSecs = (availableSections + allExams.filter {
            it.className.trim().equals(cleanClass, ignoreCase = true) &&
                it.examType.equals(sourceExam.examType, ignoreCase = true) &&
                ExamTeacherAccessResolver.subjectsMatch(it.subjectName, sourceExam.subjectName)
        }.map { it.section })
            .map { it.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }
            .distinct()
            .filter { !it.equals(cleanSourceSec, ignoreCase = true) && it != "ALL" }
            .filter { allowedTargetSections == null || it in allowedTargetSections }
            .sorted()

        return allSecs.mapNotNull { targetSec ->
            val existing = allExams.firstOrNull {
                it.academicSession.trim().equals(sourceExam.academicSession.trim(), ignoreCase = true) &&
                    it.examType.equals(sourceExam.examType, ignoreCase = true) &&
                    it.className.trim().equals(cleanClass, ignoreCase = true) &&
                    it.section.trim().ifBlank { "A" }.equals(targetSec, ignoreCase = true) &&
                    ExamTeacherAccessResolver.subjectsMatch(it.subjectName, sourceExam.subjectName)
            }
            if (direction == SectionCopyDirection.PULL_IMPORT_FROM_SECTION && existing == null) {
                return@mapNotNull null
            }

            val marksCount = allSheets
                .filter { sheet ->
                    sheet.className.trim().equals(cleanClass, ignoreCase = true) &&
                        sheet.section.trim().ifBlank { "A" }.equals(targetSec, ignoreCase = true) &&
                        sheet.examType.equals(sourceExam.examType, ignoreCase = true) &&
                        ExamTeacherAccessResolver.subjectsMatch(sheet.subjectName, sourceExam.subjectName)
                }
                .sumOf { it.entries.size }

            val summary = if (existing != null) {
                "पूर्णांक ${existing.maxMarks.toInt()} • उत्तीर्ण ${existing.passingMarks.toInt()} • ${existing.competenciesTested.size} दक्षताएँ"
            } else {
                "दक्षता परीक्षा सेटअप खाली"
            }
            SectionSetupCandidate(
                section = targetSec,
                existingDocId = existing?.id,
                label = "कक्षा $cleanClass-$targetSec",
                hasExistingSetup = existing != null,
                setupSummaryText = summary,
                hasExistingStudentMarks = marksCount > 0,
                existingMarksCount = marksCount
            )
        }
    }

    fun buildDeterministicDakshataExamId(
        ownerId: String,
        academicSession: String,
        examType: String,
        unitTestNumber: Int,
        className: String,
        section: String,
        subjectName: String
    ): String {
        val cleanOwner = ownerId.replace(Regex("[^A-Za-z0-9]"), "").take(14)
        val cleanSess = academicSession.replace(Regex("[^A-Za-z0-9]"), "")
        val cleanSec = section.trim().ifBlank { "A" }.uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]"), "")
        val cleanSub = subjectName.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "_").take(24)
        return "dak_exam_${cleanOwner}_${cleanSess}_${examType}_${unitTestNumber}_c${className.trim()}_${cleanSec}_${cleanSub}"
    }

    fun buildCopiedDakshataExam(
        source: DakshataExam,
        targetSection: String,
        existingTarget: DakshataExam?,
        mode: SectionCopyMode,
        actorUid: String,
        actorName: String
    ): DakshataExam {
        val cleanSec = targetSection.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
        val docId = existingTarget?.id?.takeIf { it.isNotBlank() }
            ?: buildDeterministicDakshataExamId(
                ownerId = source.ownerId,
                academicSession = source.academicSession,
                examType = source.examType,
                unitTestNumber = source.unitTestNumber,
                className = source.className,
                section = cleanSec,
                subjectName = source.subjectName
            )
        if (mode == SectionCopyMode.FILL_EMPTY_ONLY && existingTarget != null) {
            return existingTarget.copy(
                id = docId,
                competenciesTested = existingTarget.competenciesTested.ifEmpty { source.competenciesTested },
                topicOrChapter = existingTarget.topicOrChapter.ifBlank { source.topicOrChapter },
                marksDeadlineDdMmYyyy = existingTarget.marksDeadlineDdMmYyyy.ifBlank { source.marksDeadlineDdMmYyyy }
            )
        }
        return source.copy(
            id = docId,
            ownerId = existingTarget?.ownerId?.ifBlank { source.ownerId } ?: source.ownerId,
            section = cleanSec,
            createdByUid = existingTarget?.createdByUid?.ifBlank { actorUid } ?: actorUid,
            createdByName = existingTarget?.createdByName?.ifBlank { actorName } ?: actorName,
            createdAt = existingTarget?.createdAt
        )
    }

    // =========================================================================
    // 4. COMPETENCY WRITTEN TESTS
    // =========================================================================

    fun buildCompetencyWrittenCopyCandidates(
        sourceTest: CompetencyWrittenTest,
        availableSections: List<String>,
        allTests: List<CompetencyWrittenTest>,
        direction: SectionCopyDirection,
        allowedTargetSections: Set<String>? = null
    ): List<SectionSetupCandidate> {
        val cleanSourceSec = sourceTest.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
        val cleanClass = sourceTest.className.trim()
        val allSecs = (availableSections + allTests.filter {
            it.className.trim().equals(cleanClass, ignoreCase = true) &&
                it.assessmentPeriod.equals(sourceTest.assessmentPeriod, ignoreCase = true) &&
                ExamTeacherAccessResolver.subjectsMatch(it.subjectName, sourceTest.subjectName)
        }.map { it.section })
            .map { it.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }
            .distinct()
            .filter { !it.equals(cleanSourceSec, ignoreCase = true) && it != "ALL" }
            .filter { allowedTargetSections == null || it in allowedTargetSections }
            .sorted()

        return allSecs.mapNotNull { targetSec ->
            val existing = allTests.firstOrNull {
                it.academicSession.trim().equals(sourceTest.academicSession.trim(), ignoreCase = true) &&
                    it.assessmentPeriod.equals(sourceTest.assessmentPeriod, ignoreCase = true) &&
                    it.className.trim().equals(cleanClass, ignoreCase = true) &&
                    it.section.trim().ifBlank { "A" }.equals(targetSec, ignoreCase = true) &&
                    ExamTeacherAccessResolver.subjectsMatch(it.subjectName, sourceTest.subjectName)
            }
            if (direction == SectionCopyDirection.PULL_IMPORT_FROM_SECTION && existing == null) {
                return@mapNotNull null
            }
            val scoresCount = existing?.studentScores?.size ?: 0
            val summary = if (existing != null) {
                "${existing.questions.size} प्रश्न • पूर्णांक ${existing.maxMarks.toInt()} • ${existing.assessmentPeriod}"
            } else {
                "लिखित परीक्षण सेटअप खाली"
            }
            SectionSetupCandidate(
                section = targetSec,
                existingDocId = existing?.id,
                label = "कक्षा $cleanClass-$targetSec",
                hasExistingSetup = existing != null && existing.questions.isNotEmpty(),
                setupSummaryText = summary,
                hasExistingStudentMarks = scoresCount > 0,
                existingMarksCount = scoresCount
            )
        }
    }

    fun buildDeterministicWrittenTestId(
        ownerId: String,
        academicSession: String,
        assessmentPeriod: String,
        className: String,
        section: String,
        subjectName: String
    ): String {
        val cleanOwner = ownerId.replace(Regex("[^A-Za-z0-9]"), "").take(14)
        val cleanSess = academicSession.replace(Regex("[^A-Za-z0-9]"), "")
        val cleanPeriod = assessmentPeriod.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "_").take(20)
        val cleanSec = section.trim().ifBlank { "A" }.uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]"), "")
        val cleanSub = subjectName.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "_").take(20)
        return "cw_${cleanOwner}_${cleanSess}_${cleanPeriod}_c${className.trim()}_${cleanSec}_${cleanSub}"
    }

    fun buildCopiedWrittenTest(
        source: CompetencyWrittenTest,
        targetSection: String,
        existingTarget: CompetencyWrittenTest?,
        mode: SectionCopyMode,
        actorUid: String,
        actorName: String
    ): CompetencyWrittenTest {
        val cleanSec = targetSection.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
        val docId = existingTarget?.id?.takeIf { it.isNotBlank() }
            ?: buildDeterministicWrittenTestId(
                ownerId = source.ownerId,
                academicSession = source.academicSession,
                assessmentPeriod = source.assessmentPeriod,
                className = source.className,
                section = cleanSec,
                subjectName = source.subjectName
            )

        val nextQuestions = if (mode == SectionCopyMode.FILL_EMPTY_ONLY && existingTarget != null && existingTarget.questions.isNotEmpty()) {
            existingTarget.questions
        } else {
            source.questions
        }
        return CompetencyWrittenTest(
            id = docId,
            ownerId = source.ownerId,
            academicSession = source.academicSession,
            assessmentPeriod = source.assessmentPeriod,
            testName = if (mode == SectionCopyMode.FILL_EMPTY_ONLY && existingTarget?.testName?.isNotBlank() == true) existingTarget.testName else source.testName,
            writtenType = source.writtenType,
            className = source.className.trim(),
            section = cleanSec,
            subjectName = source.subjectName,
            assessmentDateIso = existingTarget?.assessmentDateIso?.ifBlank { source.assessmentDateIso } ?: source.assessmentDateIso,
            maxMarks = nextQuestions.sumOf { it.maxMarks }.takeIf { it > 0.0 } ?: source.maxMarks,
            timeAllowedMinutes = source.timeAllowedMinutes,
            teacherUid = existingTarget?.teacherUid?.ifBlank { actorUid } ?: actorUid,
            teacherName = existingTarget?.teacherName?.ifBlank { actorName } ?: actorName,
            questions = nextQuestions,
            studentScores = existingTarget?.studentScores ?: emptyMap(),
            reviewStatus = existingTarget?.reviewStatus ?: source.reviewStatus,
            reviewedByUid = existingTarget?.reviewedByUid ?: "",
            reviewedByName = existingTarget?.reviewedByName ?: "",
            reviewRemarks = existingTarget?.reviewRemarks ?: "",
            auditLogs = existingTarget?.auditLogs ?: emptyList(),
            createdByUid = existingTarget?.createdByUid?.ifBlank { actorUid } ?: actorUid,
            updatedByUid = actorUid
        )
    }

    // =========================================================================
    // 5. RUBRICS & LO SHEETS
    // =========================================================================

    fun buildRubricCopyCandidates(
        sourceSheet: StudentRubricEvaluationDoc,
        availableSections: List<String>,
        allSheets: List<StudentRubricEvaluationDoc>,
        direction: SectionCopyDirection,
        allowedTargetSections: Set<String>? = null
    ): List<SectionSetupCandidate> {
        val cleanSourceSec = sourceSheet.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
        val cleanClass = sourceSheet.className.trim()
        val allSecs = (availableSections + allSheets.filter {
            it.className.trim().equals(cleanClass, ignoreCase = true) &&
                it.assessmentType.equals(sourceSheet.assessmentType, ignoreCase = true) &&
                ExamTeacherAccessResolver.subjectsMatch(it.subject, sourceSheet.subject)
        }.map { it.section })
            .map { it.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }
            .distinct()
            .filter { !it.equals(cleanSourceSec, ignoreCase = true) && it != "ALL" }
            .filter { allowedTargetSections == null || it in allowedTargetSections }
            .sorted()

        return allSecs.mapNotNull { targetSec ->
            val existing = allSheets.firstOrNull {
                it.academicYear.trim().equals(sourceSheet.academicYear.trim(), ignoreCase = true) &&
                    it.assessmentType.equals(sourceSheet.assessmentType, ignoreCase = true) &&
                    it.className.trim().equals(cleanClass, ignoreCase = true) &&
                    it.section.trim().ifBlank { "A" }.equals(targetSec, ignoreCase = true) &&
                    ExamTeacherAccessResolver.subjectsMatch(it.subject, sourceSheet.subject)
            }
            if (direction == SectionCopyDirection.PULL_IMPORT_FROM_SECTION && existing == null) {
                return@mapNotNull null
            }
            val evalCount = existing?.evaluatedCount ?: existing?.parsedStudentRows?.count { it.evaluated } ?: 0
            val summary = if (existing != null && existing.rubricTitle.isNotBlank()) {
                "रुब्रिक: ${existing.rubricTitle} (${existing.maxTotalMarks} अंक)"
            } else {
                "अभी कोई रुब्रिक संबद्ध नहीं"
            }
            SectionSetupCandidate(
                section = targetSec,
                existingDocId = existing?.id,
                label = "कक्षा $cleanClass-$targetSec",
                hasExistingSetup = existing != null && existing.rubricId.isNotBlank(),
                setupSummaryText = summary,
                hasExistingStudentMarks = evalCount > 0,
                existingMarksCount = evalCount
            )
        }
    }

    fun buildCopiedRubricSheetId(
        ownerId: String,
        academicYear: String,
        className: String,
        targetSection: String,
        subject: String,
        assessmentType: String
    ): String {
        fun cleanToken(raw: String): String =
            raw.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "na" }
        return listOf(
            ownerId.take(12),
            academicYear.trim(),
            className.trim(),
            targetSection.trim().ifBlank { "A" }.uppercase(Locale.ROOT),
            subject.trim(),
            assessmentType.trim()
        ).joinToString("_") { cleanToken(it) }.take(120)
    }

    fun buildPratibhaSheetIdForTarget(
        examId: String,
        className: String,
        section: String,
        subjectName: String
    ): String = buildStablePratibhaSheetId(examId, className, section, subjectName)
}
