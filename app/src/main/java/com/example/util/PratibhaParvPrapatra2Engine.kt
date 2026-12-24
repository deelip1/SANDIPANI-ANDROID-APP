package com.example.util

import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSnapshot
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolSettings
import com.example.data.model.Student
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.example.data.model.TeacherSubjectMapping
import java.util.Locale
import kotlin.math.roundToInt

enum class Prapatra2ScopeMode(val labelHi: String) {
    ALL_6_TO_8("समस्त शाला (कक्षा 6–8)"),
    SINGLE_CLASS("चयनित कक्षा"),
    SINGLE_SECTION("चयनित कक्षा-सेक्शन")
}

enum class Prapatra2PaperSize(val labelHi: String) {
    A4_LANDSCAPE("A4 Landscape (अनुशंसित)"),
    A3_LANDSCAPE("A3 Landscape")
}

data class Prapatra2Metadata(
    val schoolNameHi: String,
    val udiseCode: String,
    val blockName: String,
    val districtName: String,
    val clusterName: String,
    val scopeLabelHi: String
)

data class Prapatra2TableARow(
    val rowKey: String,
    val labelHi: String,
    val className: String,
    val sectionName: String,
    val isSectionRow: Boolean,
    val isGrandTotal: Boolean,
    val enrolledCount: Int,
    val appearedCount: Int,
    val absentCount: Int,
    val incompleteCount: Int,
    val gradeCounts: Map<String, Int>,
    val sectionRows: List<Prapatra2TableARow> = emptyList()
) {
    val gradeSum: Int
        get() = PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS.sumOf { gradeCounts[it.grade] ?: 0 }

    val isRowReconciled: Boolean
        get() = (enrolledCount == appearedCount + absentCount + incompleteCount) && (gradeSum == appearedCount)

    val aPlusAndACount: Int
        get() = (gradeCounts["A+"] ?: 0) + (gradeCounts["A"] ?: 0)

    val dAndECount: Int
        get() = (gradeCounts["D"] ?: 0) + (gradeCounts["E"] ?: 0)

    val appearedPercent: Int
        get() = if (enrolledCount > 0) ((appearedCount * 100.0) / enrolledCount).roundToInt() else 0

    val aPlusAndAPercent: Int
        get() = if (appearedCount > 0) ((aPlusAndACount * 100.0) / appearedCount).roundToInt() else 0

    val dAndEPercent: Int
        get() = if (appearedCount > 0) ((dAndECount * 100.0) / appearedCount).roundToInt() else 0

    fun toSnapshotMap(): Map<String, Any> = mapOf(
        "rowKey" to rowKey,
        "labelHi" to labelHi,
        "className" to className,
        "sectionName" to sectionName,
        "enrolledCount" to enrolledCount,
        "appearedCount" to appearedCount,
        "absentCount" to absentCount,
        "incompleteCount" to incompleteCount,
        "gradeSum" to gradeSum,
        "reconciled" to isRowReconciled,
        "gradeCounts" to gradeCounts
    )
}

data class Prapatra2SubjectMatrixRow(
    val rowKey: String,
    val className: String,
    val sectionName: String, // "" when aggregated at class or total level
    val subjectKey: String,
    val subjectLabelHi: String,
    val isClassSubtotal: Boolean = false,
    val isSubjectGrandTotal: Boolean = false,
    val enrolledCount: Int,
    val appearedCount: Int,
    val absentCount: Int,
    val incompleteCount: Int,
    val gradeCounts: Map<String, Int>,
    val linkedExamId: String? = null
) {
    val gradeSum: Int
        get() = PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS.sumOf { gradeCounts[it.grade] ?: 0 }

    val isReconciled: Boolean
        get() = (enrolledCount == appearedCount + absentCount + incompleteCount) && (gradeSum == appearedCount)

    fun toSnapshotMap(): Map<String, Any> = mapOf(
        "rowKey" to rowKey,
        "className" to className,
        "subjectKey" to subjectKey,
        "subjectLabelHi" to subjectLabelHi,
        "enrolledCount" to enrolledCount,
        "appearedCount" to appearedCount,
        "absentCount" to absentCount,
        "incompleteCount" to incompleteCount,
        "gradeSum" to gradeSum,
        "reconciled" to isReconciled,
        "gradeCounts" to gradeCounts
    )
}

data class Prapatra2DemographicRow(
    val groupType: String, // "GENDER" | "CATEGORY"
    val labelHi: String,
    val enrolledCount: Int,
    val appearedCount: Int,
    val absentCount: Int,
    val incompleteCount: Int,
    val aPlusACount: Int,
    val bPlusBCount: Int,
    val cPlusCCount: Int,
    val dECount: Int
)

data class Prapatra2PendingItem(
    val className: String,
    val sectionName: String,
    val subjectKey: String,
    val subjectLabelHi: String,
    val incompleteCount: Int,
    val enrolledCount: Int,
    val linkedExamId: String?
)

data class Prapatra2RemedialStudentItem(
    val studentId: String,
    val scholarNo: String,
    val studentName: String,
    val fatherName: String,
    val className: String,
    val sectionName: String,
    val subjectKey: String,
    val subjectLabelHi: String,
    val obtainedMarks: Double,
    val maxMarks: Double,
    val roundedPercent: Int,
    val grade: String,
    val isOverallSummary: Boolean
)

data class Prapatra2Report(
    val academicSession: String,
    val metadata: Prapatra2Metadata,
    val scopeMode: Prapatra2ScopeMode,
    val selectedClassFilter: String,
    val selectedSectionFilter: String,
    val provisionalMode: Boolean,
    val blankRegisterMode: Boolean,
    val hasSchoolWideAccess: Boolean,
    val hasTableAAccess: Boolean,
    val isHomeroomScopedOnly: Boolean,
    val showIncompleteColumnInPrint: Boolean,
    val sectionReports: List<Prapatra1SectionReport>,
    val tableAClassRows: List<Prapatra2TableARow>,
    val tableAGrandTotal: Prapatra2TableARow,
    val tableBSubjectRows: List<Prapatra2SubjectMatrixRow>,
    val tableBSubjectTotals: List<Prapatra2SubjectMatrixRow>,
    val tableCDemographicRows: List<Prapatra2DemographicRow>,
    val pendingItems: List<Prapatra2PendingItem>,
    val dAndERemedialStudents: List<Prapatra2RemedialStudentItem>,
    val isFullyReconciled: Boolean,
    val isFullySyncedWithPrapatra1: Boolean
) {
    val totalEnrolled: Int get() = tableAGrandTotal.enrolledCount
    val totalAppeared: Int get() = tableAGrandTotal.appearedCount
    val totalAbsent: Int get() = tableAGrandTotal.absentCount
    val totalIncomplete: Int get() = tableAGrandTotal.incompleteCount
    val appearedPercent: Int get() = tableAGrandTotal.appearedPercent
    val topGradesCount: Int get() = tableAGrandTotal.aPlusAndACount
    val topGradesPercent: Int get() = tableAGrandTotal.aPlusAndAPercent
    val remedialFocusCount: Int get() = tableAGrandTotal.dAndECount
    val remedialFocusPercent: Int get() = tableAGrandTotal.dAndEPercent
    val pendingSectionCount: Int get() = pendingItems.map { "${it.className}-${it.sectionName}" }.distinct().size
}

/**
 * Live Single-Source-of-Truth Calculation Engine for MP Pratibha Parv
 * **"शैक्षिक मूल्यांकन प्रपत्र-2"** (Consolidated Class-wise & Subject-wise Grade Summary for Classes 6–8).
 *
 * Strictly delegates every section's student totals, grades, Absent handling, Incomplete tracking,
 * and RBAC visibility to [PratibhaParvPrapatra1Engine.calculatePrapatra1Dataset] so Prapatra-1 and
 * Prapatra-2 can never drift out of sync.
 */
object PratibhaParvPrapatra2Engine {

    private fun emptyGradeMap(): LinkedHashMap<String, Int> = LinkedHashMap<String, Int>().apply {
        PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS.forEach { put(it.grade, 0) }
    }

    private fun mergeGradeMaps(maps: List<Map<String, Int>>): Map<String, Int> {
        val out = emptyGradeMap()
        maps.forEach { m ->
            out.keys.forEach { g ->
                out[g] = (out[g] ?: 0) + (m[g] ?: 0)
            }
        }
        return out
    }

    fun buildReport(
        academicSession: String,
        schoolNameHi: String,
        udiseCode: String,
        blockName: String = "शाजापुर",
        districtName: String = "शाजापुर",
        clusterName: String = "",
        allStudents: List<Student>,
        exams: List<PratibhaParvExam>,
        sheets: List<PratibhaParvSheet>,
        settings: SchoolSettings = SchoolSettings(),
        teacherMappings: List<TeacherSubjectMapping> = emptyList(),
        resolvedAccess: ResolvedExamAccess? = null,
        scopeMode: Prapatra2ScopeMode = Prapatra2ScopeMode.ALL_6_TO_8,
        selectedClassFilter: String = "ALL",
        selectedSectionFilter: String = "ALL",
        tableBClassFilter: String = "ALL",
        tableBSectionFilter: String = "ALL",
        tableBSubjectFilter: String = "ALL",
        provisionalMode: Boolean = false,
        blankRegisterMode: Boolean = false,
        customThirdLanguage: String = ""
    ): Prapatra2Report {
        val cleanSession = academicSession.trim().ifBlank { settings.academicSession.ifBlank { "2026-27" } }
        val cleanSchool = schoolNameHi.trim().ifBlank { settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI } }
        val cleanUdise = udiseCode.trim().ifBlank { "23220413604" }

        val hasSchoolWide = resolvedAccess?.hasSchoolWideAccess ?: true
        val canManage = resolvedAccess?.canManage ?: false
        val hasAnyHomeroom = if (hasSchoolWide || canManage) {
            true
        } else {
            resolvedAccess?.homeroomSections?.any { it.normalizedClass in PratibhaParvPrapatra1Engine.CLASSES_6_TO_8 } == true ||
                PratibhaParvPrapatra1Engine.CLASSES_6_TO_8.any { cls ->
                    resolvedAccess?.sectionsForClass(cls).orEmpty().any { sec ->
                        resolvedAccess?.isHomeroomClassTeacher(cls, sec) == true
                    }
                }
        }
        val hasTableAAccess = hasSchoolWide || canManage || hasAnyHomeroom

        val accessibleMap = PratibhaParvPrapatra1Engine.resolveAccessibleSectionsByClass(
            students = allStudents,
            settings = settings,
            exams = exams,
            sheets = sheets,
            resolvedAccess = resolvedAccess
        )

        val targetPairs = buildList {
            for (cls in PratibhaParvPrapatra1Engine.CLASSES_6_TO_8) {
                if (scopeMode != Prapatra2ScopeMode.ALL_6_TO_8 &&
                    selectedClassFilter != "ALL" &&
                    !cls.equals(selectedClassFilter.trim(), ignoreCase = true)
                ) {
                    continue
                }
                val secs = accessibleMap[cls].orEmpty()
                for (sec in secs) {
                    if (scopeMode == Prapatra2ScopeMode.SINGLE_SECTION &&
                        selectedSectionFilter != "ALL" &&
                        !sec.equals(selectedSectionFilter.trim(), ignoreCase = true)
                    ) {
                        continue
                    }
                    // For Class Teachers without school-wide scope, Table A only shows their homeroom sections
                    // (while Table B still includes their cross-section subject allocations).
                    add(cls to sec)
                }
            }
        }

        // Single-source-of-truth: invoke Prapatra-1 dataset engine once per accessible Class-Section
        val sectionReports = targetPairs.map { (cls, sec) ->
            PratibhaParvPrapatra1Engine.calculatePrapatra1Dataset(
                academicSession = cleanSession,
                className = cls,
                sectionName = sec,
                schoolNameHi = cleanSchool,
                udiseCode = cleanUdise,
                allStudents = allStudents,
                exams = exams,
                sheets = sheets,
                settings = settings,
                teacherMappings = teacherMappings,
                resolvedAccess = resolvedAccess,
                showScholarNo = true,
                padTo30 = false,
                provisionalMode = provisionalMode,
                blankRegisterFormat = blankRegisterMode,
                customThirdLanguage = customThirdLanguage
            )
        }

        // Table A section reports: exclude non-homeroom sections if user is purely a restricted Class Teacher
        // (unless school-wide / canManage), and exclude completely if pure Subject Teacher (no Table A access)
        val tableASectionReports = if (!hasTableAAccess) {
            emptyList()
        } else if (hasSchoolWide || canManage) {
            sectionReports
        } else {
            sectionReports.filter { rep ->
                resolvedAccess?.isHomeroomClassTeacher(rep.className, rep.sectionName) == true
            }
        }

        val tableAClassRows = mutableListOf<Prapatra2TableARow>()
        for (cls in PratibhaParvPrapatra1Engine.CLASSES_6_TO_8) {
            val secReps = tableASectionReports.filter { it.className == cls }
            if (secReps.isEmpty()) continue
            val sectionRows = secReps.map { rep ->
                Prapatra2TableARow(
                    rowKey = "sec_${rep.className}_${rep.sectionName}",
                    labelHi = "कक्षा ${rep.className}-${rep.sectionName}",
                    className = rep.className,
                    sectionName = rep.sectionName,
                    isSectionRow = true,
                    isGrandTotal = false,
                    enrolledCount = rep.actualStudentCount,
                    appearedCount = rep.gradedCount,
                    absentCount = rep.absentCount,
                    incompleteCount = rep.incompleteCount,
                    gradeCounts = rep.gradeCounts
                )
            }
            tableAClassRows += Prapatra2TableARow(
                rowKey = "cls_$cls",
                labelHi = "कक्षा $cls",
                className = cls,
                sectionName = "",
                isSectionRow = false,
                isGrandTotal = false,
                enrolledCount = sectionRows.sumOf { it.enrolledCount },
                appearedCount = sectionRows.sumOf { it.appearedCount },
                absentCount = sectionRows.sumOf { it.absentCount },
                incompleteCount = sectionRows.sumOf { it.incompleteCount },
                gradeCounts = mergeGradeMaps(sectionRows.map { it.gradeCounts }),
                sectionRows = sectionRows
            )
        }

        val tableAGrandTotal = Prapatra2TableARow(
            rowKey = "grand_total",
            labelHi = "महायोग (कुल)",
            className = "ALL",
            sectionName = "",
            isSectionRow = false,
            isGrandTotal = true,
            enrolledCount = tableAClassRows.sumOf { it.enrolledCount },
            appearedCount = tableAClassRows.sumOf { it.appearedCount },
            absentCount = tableAClassRows.sumOf { it.absentCount },
            incompleteCount = tableAClassRows.sumOf { it.incompleteCount },
            gradeCounts = mergeGradeMaps(tableAClassRows.map { it.gradeCounts })
        )

        // Table B: Subject-wise Grade Distribution Matrix (Class × Subject)
        // Filtered strictly by RBAC (Subject Teacher sees ONLY their allocated (class, section, subject))
        val scopedSectionReportsForTableB = sectionReports.filter { rep ->
            (tableBClassFilter == "ALL" || rep.className.equals(tableBClassFilter.trim(), ignoreCase = true)) &&
                (tableBSectionFilter == "ALL" || rep.sectionName.equals(tableBSectionFilter.trim(), ignoreCase = true))
        }

        val tableBSubjectRows = mutableListOf<Prapatra2SubjectMatrixRow>()
        val subjectSlotAccumulator = LinkedHashMap<String, MutableList<Prapatra2SubjectMatrixRow>>()

        for (cls in PratibhaParvPrapatra1Engine.CLASSES_6_TO_8) {
            val clsReps = scopedSectionReportsForTableB.filter { it.className == cls }
            if (clsReps.isEmpty()) continue

            // Gather subjects in canonical order across sections of this class
            val canonicalOrder = clsReps.first().subjects.map { it.canonicalKey }
            for (subKey in canonicalOrder) {
                val matchingCols = clsReps.mapNotNull { rep ->
                    val spec = rep.subjects.firstOrNull { it.canonicalKey == subKey } ?: return@mapNotNull null
                    val p2 = rep.prapatra2SubjectCounts.firstOrNull { it.subjectKey == subKey } ?: return@mapNotNull null
                    Triple(rep, spec, p2)
                }.filter { (rep, spec, _) ->
                    val allowedBySubjectFilter = tableBSubjectFilter == "ALL" ||
                        spec.canonicalKey.equals(tableBSubjectFilter, ignoreCase = true) ||
                        spec.displayLabelHi.equals(tableBSubjectFilter, ignoreCase = true)
                    val allowedByRbac = hasSchoolWide || canManage ||
                        rep.isClassTeacherForSection || spec.isAllocatedToViewer
                    allowedBySubjectFilter && allowedByRbac
                }

                if (matchingCols.isEmpty()) continue

                val firstSpec = matchingCols.first().second
                val row = Prapatra2SubjectMatrixRow(
                    rowKey = "tb_${cls}_${subKey}",
                    className = cls,
                    sectionName = if (matchingCols.size == 1 && !hasSchoolWide && !canManage) matchingCols.first().first.sectionName else "",
                    subjectKey = subKey,
                    subjectLabelHi = firstSpec.displayLabelHi,
                    isClassSubtotal = false,
                    isSubjectGrandTotal = false,
                    enrolledCount = matchingCols.sumOf { it.third.totalCount },
                    appearedCount = matchingCols.sumOf { it.third.gradedTotal },
                    absentCount = matchingCols.sumOf { it.third.absentCount },
                    incompleteCount = matchingCols.sumOf { it.third.incompleteCount },
                    gradeCounts = mergeGradeMaps(matchingCols.map { it.third.gradeCounts }),
                    linkedExamId = matchingCols.firstOrNull { it.second.linkedExamId != null }?.second?.linkedExamId
                )
                tableBSubjectRows += row
                subjectSlotAccumulator.getOrPut(subKey) { mutableListOf() }.add(row)
            }
        }

        val tableBSubjectTotals = subjectSlotAccumulator.entries.map { (subKey, list) ->
            Prapatra2SubjectMatrixRow(
                rowKey = "tb_total_$subKey",
                className = "कुल योग",
                sectionName = "",
                subjectKey = subKey,
                subjectLabelHi = list.first().subjectLabelHi,
                isClassSubtotal = false,
                isSubjectGrandTotal = true,
                enrolledCount = list.sumOf { it.enrolledCount },
                appearedCount = list.sumOf { it.appearedCount },
                absentCount = list.sumOf { it.absentCount },
                incompleteCount = list.sumOf { it.incompleteCount },
                gradeCounts = mergeGradeMaps(list.map { it.gradeCounts })
            )
        }

        // Table C: Optional Demographic Breakup (Boys/Girls + Social Category/Minority)
        val studentLookup = allStudents.associateBy { it.id }
        val tableCSourceRows = tableASectionReports.flatMap { it.rows.filter { r -> !r.isPaddingRow } }
        val tableCDemographicRows = buildDemographicRows(tableCSourceRows, studentLookup)

        // Reconciliation Pending Items (clickable links straight into Prapatra-1 or Marks Entry)
        val pendingItems = mutableListOf<Prapatra2PendingItem>()
        for (rep in sectionReports) {
            rep.prapatra2SubjectCounts.forEachIndexed { idx, subRow ->
                val spec = rep.subjects.getOrNull(idx)
                val visibleToUser = hasSchoolWide || canManage || rep.isClassTeacherForSection || (spec?.isAllocatedToViewer == true)
                if (visibleToUser && subRow.incompleteCount > 0 && !blankRegisterMode) {
                    pendingItems += Prapatra2PendingItem(
                        className = rep.className,
                        sectionName = rep.sectionName,
                        subjectKey = subRow.subjectKey,
                        subjectLabelHi = subRow.subjectLabelHi,
                        incompleteCount = subRow.incompleteCount,
                        enrolledCount = subRow.totalCount,
                        linkedExamId = spec?.linkedExamId
                    )
                }
            }
        }

        // D & E Remedial Focus Students List (on-screen drawer)
        val dAndEStudents = mutableListOf<Prapatra2RemedialStudentItem>()
        for (rep in sectionReports) {
            rep.rows.filter { !it.isPaddingRow }.forEach { row ->
                if (!row.isOverallAbsent && !row.isIncomplete && (row.overallGrade == "D" || row.overallGrade == "E") && row.totalObtained != null) {
                    if (hasSchoolWide || canManage || rep.isClassTeacherForSection) {
                        val pct = PratibhaParvPrapatra1Engine.computeRoundedPercent(row.totalObtained, row.effectiveMaxMarks)
                        dAndEStudents += Prapatra2RemedialStudentItem(
                            studentId = row.studentId,
                            scholarNo = row.scholarNo,
                            studentName = row.studentName,
                            fatherName = row.fatherName,
                            className = rep.className,
                            sectionName = rep.sectionName,
                            subjectKey = "overall",
                            subjectLabelHi = "समग्र महायोग",
                            obtainedMarks = row.totalObtained,
                            maxMarks = row.effectiveMaxMarks,
                            roundedPercent = pct,
                            grade = row.overallGrade,
                            isOverallSummary = true
                        )
                    }
                }
                row.subjectCells.forEachIndexed { sIdx, cell ->
                    val spec = rep.subjects.getOrNull(sIdx)
                    val allowed = hasSchoolWide || canManage || rep.isClassTeacherForSection || (spec?.isAllocatedToViewer == true)
                    if (allowed &&
                        cell.state == Prapatra1SubjectCellState.ENTERED &&
                        (cell.gradeDisplay == "D" || cell.gradeDisplay == "E") &&
                        cell.obtainedMarks != null
                    ) {
                        dAndEStudents += Prapatra2RemedialStudentItem(
                            studentId = row.studentId,
                            scholarNo = row.scholarNo,
                            studentName = row.studentName,
                            fatherName = row.fatherName,
                            className = rep.className,
                            sectionName = rep.sectionName,
                            subjectKey = cell.subjectKey,
                            subjectLabelHi = cell.subjectLabelHi,
                            obtainedMarks = cell.obtainedMarks,
                            maxMarks = cell.maxMarks,
                            roundedPercent = cell.roundedPercent ?: 0,
                            grade = cell.gradeDisplay,
                            isOverallSummary = false
                        )
                    }
                }
            }
        }

        val allTableAReconciled = tableAClassRows.all { clsRow ->
            clsRow.isRowReconciled && clsRow.sectionRows.all { it.isRowReconciled }
        } && tableAGrandTotal.isRowReconciled
        val allTableBReconciled = tableBSubjectRows.all { it.isReconciled } && tableBSubjectTotals.all { it.isReconciled }
        val isFullyReconciled = allTableAReconciled && allTableBReconciled
        val isFullySynced = isFullyReconciled && pendingItems.isEmpty() &&
            (tableAGrandTotal.enrolledCount > 0 || tableBSubjectRows.any { it.enrolledCount > 0 })

        val scopeLabelHi = when (scopeMode) {
            Prapatra2ScopeMode.ALL_6_TO_8 -> "समस्त शाला (कक्षा 6–8)"
            Prapatra2ScopeMode.SINGLE_CLASS ->
                if (selectedClassFilter == "ALL") "समस्त शाला (कक्षा 6–8)" else "कक्षा $selectedClassFilter (सभी सेक्शन)"
            Prapatra2ScopeMode.SINGLE_SECTION ->
                if (selectedClassFilter == "ALL") "समस्त शाला (कक्षा 6–8)"
                else "कक्षा $selectedClassFilter-$selectedSectionFilter"
        }

        return Prapatra2Report(
            academicSession = cleanSession,
            metadata = Prapatra2Metadata(
                schoolNameHi = cleanSchool,
                udiseCode = cleanUdise,
                blockName = blockName.trim().ifBlank { "शाजापुर" },
                districtName = districtName.trim().ifBlank { "शाजापुर" },
                clusterName = clusterName.trim(),
                scopeLabelHi = scopeLabelHi
            ),
            scopeMode = scopeMode,
            selectedClassFilter = selectedClassFilter,
            selectedSectionFilter = selectedSectionFilter,
            provisionalMode = provisionalMode,
            blankRegisterMode = blankRegisterMode,
            hasSchoolWideAccess = hasSchoolWide,
            hasTableAAccess = hasTableAAccess,
            isHomeroomScopedOnly = !hasSchoolWide && !canManage && hasAnyHomeroom,
            showIncompleteColumnInPrint = tableAGrandTotal.incompleteCount > 0,
            sectionReports = sectionReports,
            tableAClassRows = tableAClassRows,
            tableAGrandTotal = tableAGrandTotal,
            tableBSubjectRows = tableBSubjectRows,
            tableBSubjectTotals = tableBSubjectTotals,
            tableCDemographicRows = tableCDemographicRows,
            pendingItems = pendingItems,
            dAndERemedialStudents = dAndEStudents.sortedWith(
                compareBy<Prapatra2RemedialStudentItem> { !it.isOverallSummary }
                    .thenBy { it.className.toIntOrNull() ?: 99 }
                    .thenBy { it.sectionName }
                    .thenBy { it.roundedPercent }
                    .thenBy { it.studentName }
            ),
            isFullyReconciled = isFullyReconciled,
            isFullySyncedWithPrapatra1 = isFullySynced
        )
    }

    private fun buildDemographicRows(
        rows: List<Prapatra1StudentRow>,
        studentLookup: Map<String, Student>
    ): List<Prapatra2DemographicRow> {
        if (rows.isEmpty()) return emptyList()

        fun accumulate(
            groupType: String,
            labelHi: String,
            subset: List<Prapatra1StudentRow>
        ): Prapatra2DemographicRow {
            var appeared = 0
            var absent = 0
            var incomplete = 0
            var aPlusA = 0
            var bPlusB = 0
            var cPlusC = 0
            var dE = 0
            subset.forEach { r ->
                when {
                    r.isOverallAbsent -> absent++
                    r.isIncomplete -> incomplete++
                    r.totalObtained != null -> {
                        appeared++
                        when (r.overallGrade) {
                            "A+", "A" -> aPlusA++
                            "B+", "B" -> bPlusB++
                            "C+", "C" -> cPlusC++
                            "D", "E" -> dE++
                        }
                    }
                    else -> incomplete++
                }
            }
            return Prapatra2DemographicRow(
                groupType = groupType,
                labelHi = labelHi,
                enrolledCount = subset.size,
                appearedCount = appeared,
                absentCount = absent,
                incompleteCount = incomplete,
                aPlusACount = aPlusA,
                bPlusBCount = bPlusB,
                cPlusCCount = cPlusC,
                dECount = dE
            )
        }

        val out = mutableListOf<Prapatra2DemographicRow>()
        val boys = rows.filter { studentLookup[it.studentId]?.gender?.equals(StudentGender.MALE.name, true) == true }
        val girls = rows.filter { studentLookup[it.studentId]?.gender?.equals(StudentGender.FEMALE.name, true) == true }
        val otherG = rows.filter { studentLookup[it.studentId]?.gender?.equals(StudentGender.OTHER.name, true) == true }
        out += accumulate("GENDER", "बालक (Boys)", boys)
        out += accumulate("GENDER", "बालिका (Girls)", girls)
        if (otherG.isNotEmpty()) out += accumulate("GENDER", "अन्य (Other)", otherG)

        val sc = rows.filter { studentLookup[it.studentId]?.category?.equals(StudentCategory.SC.name, true) == true }
        val st = rows.filter { studentLookup[it.studentId]?.category?.equals(StudentCategory.ST.name, true) == true }
        val obc = rows.filter { studentLookup[it.studentId]?.category?.equals(StudentCategory.OBC.name, true) == true }
        val gen = rows.filter {
            val cat = studentLookup[it.studentId]?.category.orEmpty()
            cat.isBlank() || cat.equals(StudentCategory.GEN.name, true) || cat.equals(StudentCategory.EWS.name, true)
        }
        val minority = rows.filter { studentLookup[it.studentId]?.isMinorityEffective == true }

        if (sc.isNotEmpty()) out += accumulate("CATEGORY", "अनुसूचित जाति (SC)", sc)
        if (st.isNotEmpty()) out += accumulate("CATEGORY", "अनुसूचित जनजाति (ST)", st)
        if (obc.isNotEmpty()) out += accumulate("CATEGORY", "अन्य पिछड़ा वर्ग (OBC)", obc)
        if (gen.isNotEmpty()) out += accumulate("CATEGORY", "सामान्य / EWS (General)", gen)
        if (minority.isNotEmpty()) out += accumulate("CATEGORY", "अल्पसंख्यक (Minority)", minority)

        return out
    }

    fun buildSnapshotRecord(
        report: Prapatra2Report,
        savedByUid: String,
        savedByName: String,
        note: String = ""
    ): PratibhaParvSnapshot {
        val summaryText = if (report.isFullySyncedWithPrapatra1) {
            "प्रपत्र-1 से पूर्णतः मिलान (Synced) • नामांकित: ${report.totalEnrolled}, उपस्थित: ${report.totalAppeared}, अनुपस्थित: ${report.totalAbsent}"
        } else {
            "लंबित/अपूर्ण: ${report.pendingItems.size} विषय-सेक्शन • अपूर्ण विद्यार्थी: ${report.totalIncomplete}"
        }
        return PratibhaParvSnapshot(
            reportType = "prapatra_2",
            academicSession = report.academicSession,
            scopeLabel = report.metadata.scopeLabelHi,
            className = report.selectedClassFilter,
            sectionName = report.selectedSectionFilter,
            subjectName = "समस्त 6 विषय",
            examId = "",
            tableA = (report.tableAClassRows.map { it.toSnapshotMap() } + report.tableAGrandTotal.toSnapshotMap()),
            tableB = (report.tableBSubjectRows.map { it.toSnapshotMap() } + report.tableBSubjectTotals.map { it.toSnapshotMap() }),
            reconciled = report.isFullyReconciled,
            reconciliationSummary = summaryText,
            savedByUid = savedByUid,
            savedByName = savedByName,
            note = note
        )
    }
}
