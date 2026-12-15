package com.example.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.EduPortalStatus
import com.example.data.model.MinorityCommunity
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.Student
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.example.data.model.TransportMode
import com.example.data.model.UdiseStatus
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.StringReader
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Target fields on the Firestore [Student] data model that spreadsheet columns can be mapped to.
 */
enum class StudentImportField(
    val hindiLabel: String,
    val englishLabel: String,
    val isRequired: Boolean = false
) {
    NAME("विद्यार्थी का नाम", "Student Name", isRequired = true),
    ROLL_NO("रोल नंबर", "Roll Number"),
    CLASS_NAME("कक्षा", "Class"),
    SECTION("सेक्शन", "Section"),
    SCHOLAR_NO("स्कॉलर नंबर", "Scholar No"),
    FATHER_NAME("पिता का नाम", "Father's Name"),
    MOTHER_NAME("माता का नाम", "Mother's Name"),
    DATE_OF_BIRTH("जन्म तिथि", "Date of Birth"),
    GENDER("लिंग", "Gender"),
    CATEGORY("वर्ग", "Category"),
    IS_MINORITY("अल्पसंख्यक (हाँ/नहीं)", "Is Minority"),
    MINORITY_COMMUNITY("अल्पसंख्यक समुदाय", "Minority Community"),
    BLOOD_GROUP("ब्लड ग्रुप", "Blood Group"),
    MOBILE_NUMBER("मोबाइल नंबर", "Mobile Number"),
    ALTERNATE_MOBILE("वैकल्पिक मोबाइल", "Alternate Mobile"),
    EMAIL("ईमेल आईडी", "Email ID"),
    VILLAGE_NAME("गांव / शहर", "Village Name"),
    ADDRESS("पता", "Address"),
    BUS_ROUTE_NO("बस रूट नंबर", "Bus Route No"),
    BUS_STOP_NAME("बस स्टॉप", "Bus Stop Name"),
    TRANSPORT_MODE("परिवहन माध्यम", "Transport Mode"),
    PREVIOUS_SCHOOL("पिछला विद्यालय", "Previous School"),
    AADHAAR_NUMBER("आधार नंबर", "Aadhaar Number"),
    PEN_NUMBER("PEN नंबर", "PEN Number"),
    SAMAGRA_ID("समग्र आईडी", "Samagra ID"),
    APAAR_ID("APAAR ID", "APAAR ID"),
    UDISE_STATUS("UDISE स्थिति", "UDISE Status"),
    EDU_PORTAL_STATUS("Education Portal 3.0", "Edu Portal Status"),
    STUDENT_PHOTO_URL("विद्यार्थी फोटो URL", "Student Photo URL"),
    PARENTS_PHOTO_URL("माता-पिता फोटो URL", "Parents Photo URL");

    val displayLabel: String
        get() = "$hindiLabel ($englishLabel)"
}

data class ParsedSpreadsheetSheet(
    val sheetName: String,
    val inferredClass: String?,
    val inferredSection: String?,
    val headers: List<String>,
    val dataRows: List<List<String>>,
    val autoMapping: Map<Int, StudentImportField>
)

enum class ImportCompletenessFilter(val label: String) {
    ALL("सभी रिकॉर्ड"),
    HAS_MOBILE("मोबाइल सहित"),
    MISSING_INFO("अपूर्ण आईडी/मोबाइल")
}

enum class ImportBusFilter(val label: String) {
    ALL("सभी"),
    BUS_ONLY("बस छात्र"),
    NON_BUS("बिना बस")
}

data class StudentImportFilterCriteria(
    val selectedClass: String? = null,
    val selectedSection: String? = null,
    val selectedGender: StudentGender? = null,
    val busFilter: ImportBusFilter = ImportBusFilter.ALL,
    val completenessFilter: ImportCompletenessFilter = ImportCompletenessFilter.ALL,
    val hideDuplicates: Boolean = true,
    val searchQuery: String = ""
)

data class IndexedImportStudent(
    val index: Int,
    val student: Student,
    val isDuplicate: Boolean
)

/**
 * Intermediate parsed spreadsheet rows + auto-detected column-to-field mapping so the teacher
 * can review, filter class-wise, and customize mappings before batch importing into Firestore.
 */
data class RawSpreadsheetData(
    val fileName: String,
    val isExcel: Boolean,
    val headers: List<String>,
    val dataRows: List<List<String>>,
    val autoMapping: Map<Int, StudentImportField>,
    val sheets: List<ParsedSpreadsheetSheet> = emptyList()
)

data class ImportParseResult(
    val fileName: String,
    val validStudents: List<Student>,
    val skippedRowsCount: Int,
    val warnings: List<String>,
    val discoveredClassSections: Map<String, List<String>> = emptyMap()
)

object StudentImportHelper {

    fun readSpreadsheetFromUri(context: Context, uri: Uri): Result<RawSpreadsheetData> = runCatching {
        val fileName = resolveFileName(context, uri)
        val mimeType = context.contentResolver.getType(uri).orEmpty().lowercase()
        val isExcel = fileName.endsWith(".xlsx", ignoreCase = true) ||
            mimeType.contains("spreadsheetml")

        context.contentResolver.openInputStream(uri)?.use { stream ->
            readSpreadsheetFromStream(fileName, isExcel, stream).getOrThrow()
        } ?: error("फ़ाइल पढ़ने में असमर्थ।")
    }

    fun readSpreadsheetFromStream(
        fileName: String,
        isExcel: Boolean,
        inputStream: InputStream
    ): Result<RawSpreadsheetData> = runCatching {
        if (isExcel) {
            val parsedSheets = parseAllXlsxSheets(inputStream)
            if (parsedSheets.isEmpty()) {
                error("Excel (.xlsx) फ़ाइल में कोई मान्य विद्यार्थी डेटा नहीं मिला।")
            }
            val primary = parsedSheets.first()
            return@runCatching RawSpreadsheetData(
                fileName = fileName,
                isExcel = true,
                headers = primary.headers,
                dataRows = primary.dataRows,
                autoMapping = primary.autoMapping,
                sheets = parsedSheets
            )
        }

        val rawRows = parseCsvRows(inputStream)
        if (rawRows.isEmpty()) {
            error("चुनी गई फ़ाइल खाली है।")
        }

        val (inferredClass, inferredSection) = inferClassAndSectionFromLabel(fileName.substringBeforeLast('.'))
        val singleSheet = buildParsedSheet(
            sheetName = fileName.substringBeforeLast('.').ifBlank { "Sheet1" },
            rawRows = rawRows,
            inferredClass = inferredClass,
            inferredSection = inferredSection
        ) ?: error("फ़ाइल में हेडर के नीचे कोई विद्यार्थी डेटा पंक्ति नहीं मिली।")

        RawSpreadsheetData(
            fileName = fileName,
            isExcel = false,
            headers = singleSheet.headers,
            dataRows = singleSheet.dataRows,
            autoMapping = singleSheet.autoMapping,
            sheets = listOf(singleSheet)
        )
    }

    private fun buildParsedSheet(
        sheetName: String,
        rawRows: List<List<String>>,
        inferredClass: String?,
        inferredSection: String?
    ): ParsedSpreadsheetSheet? {
        if (rawRows.isEmpty()) return null
        val maxCols = rawRows.maxOfOrNull { it.size } ?: 0
        val rawHeaderRow = rawRows.first()
        val headers = (0 until maxCols).map { idx ->
            rawHeaderRow.getOrNull(idx)?.trim()?.takeIf { it.isNotEmpty() } ?: "Column ${idx + 1}"
        }
        val dataRows = rawRows.drop(1).filter { row -> row.any { it.isNotBlank() } }
        if (dataRows.isEmpty()) return null
        return ParsedSpreadsheetSheet(
            sheetName = sheetName,
            inferredClass = inferredClass,
            inferredSection = inferredSection,
            headers = headers,
            dataRows = dataRows,
            autoMapping = autoMapHeaders(headers)
        )
    }

    /**
     * Infers (className, section) from an Excel sheet tab name or filename such as:
     * "Class 8-A", "Class 6-E", "Class 7 Section E", "कक्षा 10", "7E", "Nursery", "KG-1", "12 C".
     */
    fun inferClassAndSectionFromLabel(label: String): Pair<String?, String?> {
        val cleaned = label.trim()
        if (cleaned.isBlank()) return null to null

        val lower = cleaned.lowercase()
        val specialClass = when {
            lower.contains("nursery") || lower.contains("नर्सरी") -> "Nursery"
            lower.contains("lkg") || lower.contains("l.k.g") -> "LKG"
            lower.contains("ukg") || lower.contains("u.k.g") -> "UKG"
            lower.contains("kg-1") || lower.contains("kg1") -> "KG-1"
            lower.contains("kg-2") || lower.contains("kg2") -> "KG-2"
            else -> null
        }
        if (specialClass != null) {
            val secMatch = Regex("(?:section|sec|सेक्शन)?[\\s_-]+([A-Z])$", RegexOption.IGNORE_CASE).find(cleaned)
            val sec = secMatch?.groupValues?.getOrNull(1)?.uppercase()
            return specialClass to sec
        }

        // Match class number 1..12 with optional section letter A..Z (e.g., "Class 6-E", "7E", "Class 7 Section E", "कक्षा 6 E")
        val regex = Regex(
            "(?:class|कक्षा|std|grade)?[\\s_-]*(1[0-2]|[1-9])(?:(?:[\\s_-]+(?:section|sec|सेक्शन)[\\s_-]*|[\\s_-]*)([A-Z]))?(?:\\b|$)",
            RegexOption.IGNORE_CASE
        )
        val match = regex.find(cleaned) ?: return null to null
        val cls = match.groupValues.getOrNull(1)?.takeIf { it in SCHOOL_CLASSES }
        val sec = match.groupValues.getOrNull(2)?.uppercase()?.takeIf { it.isNotBlank() }
        return cls to sec
    }

    /**
     * Normalizes raw section text from CSV/Excel cells (e.g., "E", "Section E", "Sec-E", "सेक्शन E", "6-E")
     * without silently collapsing Section E or other valid sections to "A".
     */
    fun normalizeSection(raw: String, fallback: String = "A"): String {
        val trimmed = raw.trim()
        val safeFallback = fallback.trim().uppercase().takeIf { it.isNotBlank() } ?: "A"
        if (trimmed.isBlank()) return safeFallback

        val cleaned = trimmed
            .replace(Regex("^(?:section|sec\\.?|सेक्शन|वर्ग)[\\s:._\\-]*", RegexOption.IGNORE_CASE), "")
            .trim()
            .uppercase()

        if (cleaned.matches(Regex("^[A-Z]$"))) return cleaned

        // Handle combined class-section cell values like "6-E", "7 E", "Class 6 E"
        val trailingLetter = Regex("(?:^|[\\s_\\-0-9])([A-Z])$").find(cleaned)?.groupValues?.getOrNull(1)
        if (!trailingLetter.isNullOrBlank()) return trailingLetter

        // Preserve short alphanumeric custom section codes (e.g. "E1", "A1", "BLUE") up to 10 chars
        val customCode = cleaned.replace(Regex("[^A-Z0-9\\-]"), "").take(10)
        return customCode.ifBlank { safeFallback }
    }

    fun extractClassSectionsMap(students: List<Student>): Map<String, List<String>> {
        if (students.isEmpty()) return emptyMap()
        return students
            .groupBy { it.className.trim().ifBlank { "1" } }
            .mapValues { (_, list) ->
                list.map { normalizeSection(it.section, "A") }.distinct().sorted()
            }
    }

    /**
     * Builds students from either a single selected sheet (`selectedSheetIndex >= 0`)
     * or merges ALL sheets in a multi-sheet class-wise workbook (`selectedSheetIndex < 0`),
     * automatically applying each sheet's inferred class/section when rows omit Class/Section.
     */
    fun buildStudentsAcrossSheets(
        raw: RawSpreadsheetData,
        selectedSheetIndex: Int,
        activeColumnMapping: Map<Int, StudentImportField>,
        defaultClassName: String = "1",
        defaultSection: String = "A"
    ): ImportParseResult {
        if (raw.sheets.isEmpty()) {
            return buildStudentsWithMapping(
                fileName = raw.fileName,
                dataRows = raw.dataRows,
                columnMapping = activeColumnMapping,
                defaultClassName = defaultClassName,
                defaultSection = defaultSection
            )
        }
        if (selectedSheetIndex in raw.sheets.indices) {
            val sheet = raw.sheets[selectedSheetIndex]
            return buildStudentsWithMapping(
                fileName = "${raw.fileName} (${sheet.sheetName})",
                dataRows = sheet.dataRows,
                columnMapping = activeColumnMapping,
                defaultClassName = sheet.inferredClass ?: defaultClassName,
                defaultSection = sheet.inferredSection ?: defaultSection
            )
        }

        // Merge all sheets class-wise
        val combinedStudents = mutableListOf<Student>()
        val combinedWarnings = mutableListOf<String>()
        var totalSkipped = 0
        raw.sheets.forEachIndexed { idx, sheet ->
            val mappingForSheet = if (idx == 0 && activeColumnMapping.isNotEmpty()) {
                activeColumnMapping
            } else {
                sheet.autoMapping.ifEmpty { activeColumnMapping }
            }
            val res = buildStudentsWithMapping(
                fileName = sheet.sheetName,
                dataRows = sheet.dataRows,
                columnMapping = mappingForSheet,
                defaultClassName = sheet.inferredClass ?: defaultClassName,
                defaultSection = sheet.inferredSection ?: defaultSection
            )
            combinedStudents.addAll(res.validStudents)
            totalSkipped += res.skippedRowsCount
            res.warnings.forEach { w ->
                if (combinedWarnings.size < 10) {
                    combinedWarnings.add("[${sheet.sheetName}] $w")
                }
            }
        }
        return ImportParseResult(
            fileName = raw.fileName,
            validStudents = combinedStudents,
            skippedRowsCount = totalSkipped,
            warnings = combinedWarnings,
            discoveredClassSections = extractClassSectionsMap(combinedStudents)
        )
    }

    /**
     * Detects indices of parsed students that already exist in Firestore [existingStudents]
     * by matching Scholar No (when non-blank) or normalized (name + fatherName + className).
     */
    fun findDuplicateIndices(
        imported: List<Student>,
        existingStudents: List<Student>
    ): Set<Int> {
        if (imported.isEmpty() || existingStudents.isEmpty()) return emptySet()
        val existingScholars = existingStudents
            .map { cleanScholarNo(it.scholarNo).lowercase() }
            .filter { it.isNotBlank() }
            .toSet()
        val existingNameKeys = existingStudents.map { stu ->
            "${stu.name.trim().lowercase()}|${stu.fatherName.trim().lowercase()}|${stu.className.trim().lowercase()}"
        }.toSet()

        val duplicates = mutableSetOf<Int>()
        imported.forEachIndexed { idx, stu ->
            val scholarKey = cleanScholarNo(stu.scholarNo).lowercase()
            val nameKey = "${stu.name.trim().lowercase()}|${stu.fatherName.trim().lowercase()}|${stu.className.trim().lowercase()}"
            if ((scholarKey.isNotBlank() && scholarKey in existingScholars && nameKey in existingNameKeys) || nameKey in existingNameKeys) {
                duplicates.add(idx)
            }
        }
        return duplicates
    }

    /**
     * Returns class-wise counts sorted in canonical school class order.
     */
    fun computeClassCounts(students: List<Student>): List<Pair<String, Int>> {
        val grouped = students.groupingBy { it.className.trim().ifBlank { "1" } }.eachCount()
        return grouped.entries
            .sortedWith(
                compareBy(
                    { SCHOOL_CLASSES.indexOf(it.key).let { idx -> if (idx == -1) 999 else idx } },
                    { it.key.toIntOrNull() ?: 999 },
                    { it.key }
                )
            )
            .map { it.key to it.value }
    }

    /**
     * Filters parsed students class-wise and by section, gender, bus route, completeness, duplicates & search query.
     */
    fun filterImportStudents(
        students: List<Student>,
        existingStudents: List<Student>,
        criteria: StudentImportFilterCriteria
    ): List<IndexedImportStudent> {
        val duplicateSet = findDuplicateIndices(students, existingStudents)
        val q = criteria.searchQuery.trim().lowercase()

        return students.mapIndexedNotNull { idx, stu ->
            val isDup = idx in duplicateSet
            if (criteria.hideDuplicates && isDup) return@mapIndexedNotNull null
            if (!criteria.selectedClass.isNullOrBlank() && !stu.className.equals(criteria.selectedClass, ignoreCase = true)) {
                return@mapIndexedNotNull null
            }
            if (!criteria.selectedSection.isNullOrBlank() && !stu.section.equals(criteria.selectedSection, ignoreCase = true)) {
                return@mapIndexedNotNull null
            }
            if (criteria.selectedGender != null && !stu.gender.equals(criteria.selectedGender.name, ignoreCase = true)) {
                return@mapIndexedNotNull null
            }
            when (criteria.busFilter) {
                ImportBusFilter.ALL -> Unit
                ImportBusFilter.BUS_ONLY -> if (stu.busRouteNo.isBlank()) return@mapIndexedNotNull null
                ImportBusFilter.NON_BUS -> if (stu.busRouteNo.isNotBlank()) return@mapIndexedNotNull null
            }
            when (criteria.completenessFilter) {
                ImportCompletenessFilter.ALL -> Unit
                ImportCompletenessFilter.HAS_MOBILE -> if (stu.mobileNumber.isBlank()) return@mapIndexedNotNull null
                ImportCompletenessFilter.MISSING_INFO -> {
                    val missingSomething = stu.mobileNumber.isBlank() || stu.aadhaarNumber.isBlank() || stu.samagraId.isBlank()
                    if (!missingSomething) return@mapIndexedNotNull null
                }
            }
            if (q.isNotBlank()) {
                val hay = listOf(
                    stu.name,
                    stu.fatherName,
                    stu.motherName,
                    stu.rollNo,
                    stu.scholarNo,
                    stu.mobileNumber,
                    stu.villageName,
                    stu.busRouteNo,
                    stu.className
                ).joinToString(" ").lowercase()
                if (!hay.contains(q)) return@mapIndexedNotNull null
            }
            IndexedImportStudent(index = idx, student = stu, isDuplicate = isDup)
        }
    }

    /**
     * Converts raw spreadsheet rows into validated [Student] records using the user's chosen
     * column-index to [StudentImportField] mapping.
     */
    fun buildStudentsWithMapping(
        fileName: String,
        dataRows: List<List<String>>,
        columnMapping: Map<Int, StudentImportField>,
        defaultClassName: String = "1",
        defaultSection: String = "A"
    ): ImportParseResult {
        val fieldToColIndex = mutableMapOf<StudentImportField, Int>()
        columnMapping.entries.sortedBy { it.key }.forEach { (colIdx, field) ->
            if (!fieldToColIndex.containsKey(field)) {
                fieldToColIndex[field] = colIdx
            }
        }

        if (!fieldToColIndex.containsKey(StudentImportField.NAME)) {
            return ImportParseResult(
                fileName = fileName,
                validStudents = emptyList(),
                skippedRowsCount = dataRows.size,
                warnings = listOf("कृपया 'विद्यार्थी का नाम (Student Name)' कॉलम मैप करें।")
            )
        }

        val students = mutableListOf<Student>()
        val warnings = mutableListOf<String>()
        var skipped = 0
        val safeDefaultClass = normalizeClass(defaultClassName, fallback = "1")
        val safeDefaultSection = normalizeSection(defaultSection, fallback = "A")

        dataRows.forEachIndexed { idx, row ->
            val rowNum = idx + 2
            if (row.all { it.isBlank() }) return@forEachIndexed

            fun cell(field: StudentImportField): String {
                val colIdx = fieldToColIndex[field] ?: return ""
                return row.getOrNull(colIdx)?.trim().orEmpty()
            }

            val name = cell(StudentImportField.NAME)
            if (name.isBlank()) {
                skipped++
                if (warnings.size < 8) {
                    warnings.add("पंक्ति $rowNum: विद्यार्थी का नाम खाली है (छोड़ा गया)")
                }
                return@forEachIndexed
            }

            val rawClass = cell(StudentImportField.CLASS_NAME)
            val rawSection = cell(StudentImportField.SECTION)
            // If Class column itself contains "6-E" or "7 E" and Section column is empty, infer section too!
            val inferredFromClassCell = if (rawSection.isBlank() && rawClass.isNotBlank()) {
                inferClassAndSectionFromLabel(rawClass)
            } else null to null
            val normalizedClass = if (rawClass.isBlank()) {
                safeDefaultClass
            } else {
                normalizeClass(rawClass, inferredFromClassCell.first ?: safeDefaultClass)
            }
            val normalizedSection = when {
                rawSection.isNotBlank() -> normalizeSection(rawSection, safeDefaultSection)
                !inferredFromClassCell.second.isNullOrBlank() -> normalizeSection(inferredFromClassCell.second!!, safeDefaultSection)
                else -> safeDefaultSection
            }

            val rawMinorityFlag = cell(StudentImportField.IS_MINORITY)
            val rawMinorityCommunity = cell(StudentImportField.MINORITY_COMMUNITY)
            val parsedCommunity = MinorityCommunity.safeValueOf(rawMinorityCommunity)
            val flagFromYesNo = MinorityCommunity.parseYesNoFlag(rawMinorityFlag)
            // Also handle combined cell like "Yes - Muslim" or "Muslim" inside Is Minority column
            val inferredCommunityFromFlag = if (parsedCommunity == MinorityCommunity.NOT_APPLICABLE && rawMinorityFlag.isNotBlank()) {
                MinorityCommunity.safeValueOf(rawMinorityFlag)
            } else {
                MinorityCommunity.NOT_APPLICABLE
            }
            val effectiveCommunity = when {
                parsedCommunity != MinorityCommunity.NOT_APPLICABLE -> parsedCommunity
                inferredCommunityFromFlag != MinorityCommunity.NOT_APPLICABLE -> inferredCommunityFromFlag
                else -> MinorityCommunity.NOT_APPLICABLE
            }
            val effectiveIsMinority = when {
                flagFromYesNo == false -> false
                flagFromYesNo == true -> true
                effectiveCommunity != MinorityCommunity.NOT_APPLICABLE -> true
                else -> false
            }
            val finalCommunityName = if (effectiveIsMinority) {
                (if (effectiveCommunity == MinorityCommunity.NOT_APPLICABLE) MinorityCommunity.OTHER_MINORITY else effectiveCommunity).name
            } else {
                ""
            }

            students.add(
                Student(
                    scholarNo = cleanScholarNo(cell(StudentImportField.SCHOLAR_NO)).take(40),
                    rollNo = cleanNumericId(cell(StudentImportField.ROLL_NO)).take(20),
                    name = name.take(120),
                    fatherName = cell(StudentImportField.FATHER_NAME).take(120),
                    motherName = cell(StudentImportField.MOTHER_NAME).take(120),
                    dateOfBirth = parseDateOfBirth(cell(StudentImportField.DATE_OF_BIRTH)),
                    gender = parseGender(cell(StudentImportField.GENDER)).name,
                    category = parseCategory(cell(StudentImportField.CATEGORY)).name,
                    isMinority = effectiveIsMinority,
                    minorityCommunity = finalCommunityName,
                    bloodGroup = parseBloodGroup(cell(StudentImportField.BLOOD_GROUP)),
                    className = normalizedClass,
                    section = normalizedSection,
                    busRouteNo = cleanNumericId(cell(StudentImportField.BUS_ROUTE_NO)).take(40),
                    busStopName = cell(StudentImportField.BUS_STOP_NAME).take(120),
                    transportMode = parseTransport(cell(StudentImportField.TRANSPORT_MODE)).name,
                    previousSchool = cell(StudentImportField.PREVIOUS_SCHOOL).take(200),
                    mobileNumber = cleanPhoneOrMasked(cell(StudentImportField.MOBILE_NUMBER)).take(20),
                    alternateMobile = cleanPhoneOrMasked(cell(StudentImportField.ALTERNATE_MOBILE)).take(20),
                    email = cell(StudentImportField.EMAIL).take(150),
                    villageName = cell(StudentImportField.VILLAGE_NAME).take(100),
                    address = cell(StudentImportField.ADDRESS).take(300),
                    aadhaarNumber = cleanIdOrMasked(cell(StudentImportField.AADHAAR_NUMBER), maxLen = 12),
                    penNumber = cleanNumericId(cell(StudentImportField.PEN_NUMBER)).uppercase().take(24),
                    samagraId = cleanSamagraId(cell(StudentImportField.SAMAGRA_ID)).take(12),
                    apaarId = cleanIdOrMasked(cell(StudentImportField.APAAR_ID), maxLen = 12),
                    udiseStatus = parseUdiseStatus(cell(StudentImportField.UDISE_STATUS)).name,
                    eduPortalStatus = parseEduPortalStatus(cell(StudentImportField.EDU_PORTAL_STATUS)).name,
                    studentPhotoUrl = cell(StudentImportField.STUDENT_PHOTO_URL).take(500),
                    parentsPhotoUrl = cell(StudentImportField.PARENTS_PHOTO_URL).take(500)
                )
            )
        }

        return ImportParseResult(
            fileName = fileName,
            validStudents = students,
            skippedRowsCount = skipped,
            warnings = warnings,
            discoveredClassSections = extractClassSectionsMap(students)
        )
    }

    /** Backwards-compatible one-step parser using automatic column mapping. */
    fun parseStudentsFromUri(context: Context, uri: Uri): Result<ImportParseResult> = runCatching {
        val raw = readSpreadsheetFromUri(context, uri).getOrThrow()
        val result = buildStudentsWithMapping(raw.fileName, raw.dataRows, raw.autoMapping)
        if (result.validStudents.isEmpty()) {
            error(result.warnings.firstOrNull() ?: "कोई मान्य विद्यार्थी रिकॉर्ड नहीं मिला।")
        }
        result
    }

    /** Complete ordered template headers covering all 29 importable Student model fields. */
    val TEMPLATE_HEADERS: List<String> = listOf(
        "Roll No",
        "Scholar No",
        "Student Name",
        "Class",
        "Section",
        "Gender",
        "Date of Birth",
        "Category",
        "Is Minority",
        "Minority Community",
        "Blood Group",
        "Father Name",
        "Mother Name",
        "Mobile Number",
        "Alternate Mobile",
        "Email",
        "Village Name",
        "Address",
        "Transport Mode",
        "Bus Route No",
        "Bus Stop Name",
        "Previous School",
        "Aadhaar Number",
        "PEN Number",
        "Samagra ID",
        "APAAR ID",
        "UDISE Status",
        "Education Portal Status",
        "Student Photo URL",
        "Parents Photo URL"
    )

    private val TEMPLATE_SAMPLE_ROWS: List<List<String>> = listOf(
        listOf(
            "1",
            "SC-2026-001",
            "आरव शर्मा",
            "8",
            "A",
            "MALE",
            "15/08/2013",
            "GEN",
            "No",
            "Not Applicable",
            "O+",
            "राजेश शर्मा",
            "सुनीता शर्मा",
            "9876543210",
            "9876543211",
            "aarav@example.com",
            "शाजापुर",
            "एबी रोड शाजापुर",
            "SCHOOL_BUS",
            "Route-01",
            "बस स्टैंड शाजापुर",
            "शासकीय प्राथमिक विद्यालय",
            "123456789012",
            "PEN2026001",
            "123456789",
            "112233445566",
            "COMPLETED",
            "MAPPED",
            "",
            ""
        ),
        listOf(
            "2",
            "SC-2026-002",
            "अयान खान",
            "8",
            "A",
            "MALE",
            "22/11/2013",
            "OBC",
            "Yes",
            "Muslim",
            "B+",
            "मोहम्मद इरफान खान",
            "शबाना खान",
            "9988776655",
            "9988776656",
            "ayaan@example.com",
            "शाजापुर",
            "नई सड़क शाजापुर",
            "SELF",
            "",
            "",
            "सांदीपनि प्राथमिक शाला",
            "987654321098",
            "PEN2026002",
            "987654321",
            "665544332211",
            "PROFILE_INCOMPLETE",
            "UNMAPPED",
            "",
            ""
        )
    )

    /** Generates a ready-to-fill UTF-8 CSV template covering ALL 27 student model fields (including Gender, DOB, Category, Blood Group, Alternate Mobile, Transport Mode, etc.). */
    fun generateSampleTemplateCsv(): String {
        fun csvLine(cols: List<String>) = cols.joinToString(",") { value ->
            val escaped = value.replace("\"", "\"\"")
            if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n')) "\"$escaped\"" else escaped
        }
        val allRows = listOf(TEMPLATE_HEADERS) + TEMPLATE_SAMPLE_ROWS
        return "\uFEFF" + allRows.joinToString("\n") { csvLine(it) }
    }

    /** Generates a ready-to-fill Microsoft Excel (.xlsx OOXML) template covering ALL 27 student model fields. */
    fun generateSampleTemplateXlsx(): ByteArray {
        fun xmlEscape(raw: String): String = raw
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

        fun excelColName(index: Int): String {
            var n = index + 1
            val sb = StringBuilder()
            while (n > 0) {
                val rem = (n - 1) % 26
                sb.insert(0, ('A'.code + rem).toChar())
                n = (n - 1) / 26
            }
            return sb.toString()
        }

        fun writeEntry(zos: ZipOutputStream, name: String, content: String) {
            zos.putNextEntry(ZipEntry(name))
            zos.write(content.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            writeEntry(
                zos,
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )
            writeEntry(
                zos,
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            writeEntry(
                zos,
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Students_Template" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""
            )
            writeEntry(
                zos,
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )
            writeEntry(
                zos,
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF1D3983"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""
            )
            val sheetXml = StringBuilder()
            sheetXml.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sheetXml.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            sheetXml.append("""<row r="1">""")
            TEMPLATE_HEADERS.forEachIndexed { colIdx, text ->
                val ref = "${excelColName(colIdx)}1"
                sheetXml.append("""<c r="$ref" t="inlineStr" s="1"><is><t>${xmlEscape(text)}</t></is></c>""")
            }
            sheetXml.append("</row>")
            TEMPLATE_SAMPLE_ROWS.forEachIndexed { rowIdx, cols ->
                val rNum = rowIdx + 2
                sheetXml.append("""<row r="$rNum">""")
                cols.forEachIndexed { colIdx, value ->
                    val ref = "${excelColName(colIdx)}$rNum"
                    sheetXml.append("""<c r="$ref" t="inlineStr" s="0"><is><t>${xmlEscape(value)}</t></is></c>""")
                }
                sheetXml.append("</row>")
            }
            sheetXml.append("</sheetData></worksheet>")
            writeEntry(zos, "xl/worksheets/sheet1.xml", sheetXml.toString())
        }
        return baos.toByteArray()
    }

    fun autoMapHeaders(headers: List<String>): Map<Int, StudentImportField> {
        val assignedFields = mutableSetOf<StudentImportField>()
        val result = mutableMapOf<Int, StudentImportField>()

        headers.forEachIndexed { idx, rawHeader ->
            val h = normalizeHeader(rawHeader)
            val matched = matchHeaderToField(h)
            if (matched != null && matched !in assignedFields) {
                assignedFields += matched
                result[idx] = matched
            }
        }
        return result
    }

    private fun matchHeaderToField(h: String): StudentImportField? = when {
        (h.contains("parent") || h.contains("माता पिता")) && h.contains("photo") && (h.contains("url") || h.contains("link")) ->
            StudentImportField.PARENTS_PHOTO_URL
        h.contains("photo") && (h.contains("url") || h.contains("link")) ->
            StudentImportField.STUDENT_PHOTO_URL
        h.contains("scholar") || h.contains("स्कॉलर") || h.contains("admission") ||
            h.contains("enrollment") || h.contains("enrolment") || h.contains("नामांकन") ||
            h == "student id" || h == "reg no" || h == "registration no" -> StudentImportField.SCHOLAR_NO
        h.contains("roll") || h.contains("रोल") -> StudentImportField.ROLL_NO
        h.contains("father") || h.contains("पिता") -> StudentImportField.FATHER_NAME
        h.contains("mother") || h.contains("माता") -> StudentImportField.MOTHER_NAME
        h.contains("village") || h.contains("गांव") || h.contains("गाँव") -> StudentImportField.VILLAGE_NAME
        h.contains("student name") || h == "name" || h.contains("विद्यार्थी का नाम") ||
            h.contains("छात्र का नाम") || h == "नाम" || h == "student" ||
            h.contains("pupil name") || h.contains("full name") -> StudentImportField.NAME
        h.contains("dob") || h == "d o b" || h.contains("birth") || h.contains("जन्म") -> StudentImportField.DATE_OF_BIRTH
        h.contains("gender") || h == "sex" || h.contains("sex ") || h.endsWith(" sex") ||
            h.contains("लिंग") || h.contains("जेंडर") || h.contains("boy girl") ||
            h.contains("m f") || h.contains("बालक बालिका") -> StudentImportField.GENDER
        (h.contains("minority") || h.contains("अल्पसंख्यक")) &&
            (h.contains("community") || h.contains("group") || h.contains("type") || h.contains("religion") || h.contains("समुदाय") || h.contains("धर्म")) ->
            StudentImportField.MINORITY_COMMUNITY
        h == "religion" || h == "धर्म" || h == "community" || h == "समुदाय" ->
            StudentImportField.MINORITY_COMMUNITY
        h.contains("minority") || h.contains("अल्पसंख्यक") ->
            StudentImportField.IS_MINORITY
        h.contains("category") || h.contains("वर्ग") || h.contains("caste") ||
            h.contains("जाति") || h.contains("श्रेणी") || h == "cat" -> StudentImportField.CATEGORY
        h.contains("blood") || h.contains("ब्लड") || h.contains("रक्त") || h == "bg" -> StudentImportField.BLOOD_GROUP
        h.contains("class") || h.contains("कक्षा") || h == "std" || h == "grade" -> StudentImportField.CLASS_NAME
        h.contains("section") || h.contains("सेक्शन") || h == "sec" -> StudentImportField.SECTION
        (h.contains("bus") || h.contains("pickup") || h.contains("drop") || h.contains("बस")) &&
            (h.contains("stop") || h.contains("स्टॉप") || h.contains("stand") || h.contains("point")) -> StudentImportField.BUS_STOP_NAME
        h.contains("bus") || h.contains("बस") || h.contains("route") || h.contains("रूट") -> StudentImportField.BUS_ROUTE_NO
        h.contains("transport") || h.contains("conveyance") || h.contains("परिवहन") -> StudentImportField.TRANSPORT_MODE
        h.contains("previous") || h.contains("prev school") || h.contains("last school") ||
            h.contains("प्रीवियस") || h.contains("पूर्व विद्यालय") || h.contains("पिछला विद्यालय") -> StudentImportField.PREVIOUS_SCHOOL
        h.contains("alt") || h.contains("emergency") || h.contains("secondary") ||
            h.contains("वैकल्पिक") || h.contains("whatsapp") || h.contains("mobile 2") ||
            h.contains("phone 2") -> StudentImportField.ALTERNATE_MOBILE
        h.contains("mobile") || h.contains("phone") || h.contains("contact") ||
            h.contains("मोबाइल") || h.contains("दूरभाष") -> StudentImportField.MOBILE_NUMBER
        h.contains("email") || h.contains("ईमेल") -> StudentImportField.EMAIL
        h.contains("address") || h.contains("पता") -> StudentImportField.ADDRESS
        h.contains("aadhaar") || h.contains("aadhar") || h.contains("आधार") -> StudentImportField.AADHAAR_NUMBER
        h == "pen" || h.contains("pen ") || h.endsWith(" pen") ||
            h.contains("permanent education") || h.contains("पेन") -> StudentImportField.PEN_NUMBER
        h.contains("samagra") || h.contains("समग्र") || h.contains("sssm") -> StudentImportField.SAMAGRA_ID
        h.contains("apaar") || h.contains("apar") || h.contains("अपार") ||
            h.contains("ahaar") || h.contains("abc id") -> StudentImportField.APAAR_ID
        h.contains("udise") || h.contains("यूडाइस") -> StudentImportField.UDISE_STATUS
        h.contains("portal") || h.contains("3 0") || h.contains("पोर्टल") -> StudentImportField.EDU_PORTAL_STATUS
        else -> null
    }

    private fun parseCsvRows(input: InputStream): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
            var line = reader.readLine()
            var isFirst = true
            while (line != null) {
                if (isFirst) {
                    line = line.removePrefix("\uFEFF")
                    isFirst = false
                }
                if (line.isNotBlank()) {
                    rows.add(splitCsvLine(line))
                }
                line = reader.readLine()
            }
        }
        return rows
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        result.add(current.toString().trim())
        return result
    }

    private fun parseAllXlsxSheets(input: InputStream): List<ParsedSpreadsheetSheet> {
        var sharedStringsXml: String? = null
        var workbookXml: String? = null
        var workbookRelsXml: String? = null
        val worksheetXmlByPath = linkedMapOf<String, String>()

        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name
                when {
                    name.equals("xl/sharedStrings.xml", ignoreCase = true) -> {
                        sharedStringsXml = zis.readBytes().toString(Charsets.UTF_8)
                    }
                    name.equals("xl/workbook.xml", ignoreCase = true) -> {
                        workbookXml = zis.readBytes().toString(Charsets.UTF_8)
                    }
                    name.equals("xl/_rels/workbook.xml.rels", ignoreCase = true) -> {
                        workbookRelsXml = zis.readBytes().toString(Charsets.UTF_8)
                    }
                    name.startsWith("xl/worksheets/sheet", ignoreCase = true) && name.endsWith(".xml", ignoreCase = true) -> {
                        worksheetXmlByPath[name.lowercase()] = zis.readBytes().toString(Charsets.UTF_8)
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        if (worksheetXmlByPath.isEmpty()) {
            error("Excel (.xlsx) फ़ाइल में शीट डेटा नहीं मिला। कृपया .xlsx या .csv फ़ाइल चुनें।")
        }

        val sharedStrings = sharedStringsXml?.let { parseSharedStrings(it) }.orEmpty()

        // Resolve sheet display names and paths in workbook order when workbook.xml is present
        val orderedSheets = mutableListOf<Pair<String, String>>()
        val relIdToTarget = mutableMapOf<String, String>()
        if (workbookRelsXml != null) {
            runCatching {
                val relDoc = parseXmlDocument(workbookRelsXml!!)
                val relNodes = relDoc.getElementsByTagName("Relationship")
                for (i in 0 until relNodes.length) {
                    val el = relNodes.item(i) as? Element ?: continue
                    val id = el.getAttribute("Id")
                    val target = el.getAttribute("Target").removePrefix("/")
                    val fullPath = if (target.startsWith("xl/", ignoreCase = true)) target.lowercase() else "xl/${target.lowercase()}"
                    if (id.isNotBlank()) relIdToTarget[id] = fullPath
                }
            }
        }
        if (workbookXml != null) {
            runCatching {
                val wbDoc = parseXmlDocument(workbookXml!!)
                val sheetNodes = wbDoc.getElementsByTagName("sheet")
                for (i in 0 until sheetNodes.length) {
                    val el = sheetNodes.item(i) as? Element ?: continue
                    val sheetTitle = el.getAttribute("name").ifBlank { "Sheet${i + 1}" }
                    val rId = el.getAttribute("r:id").ifBlank { el.getAttribute("id") }
                    val targetPath = relIdToTarget[rId]
                        ?: "xl/worksheets/sheet${i + 1}.xml"
                    val xml = worksheetXmlByPath[targetPath]
                    if (xml != null) {
                        orderedSheets.add(sheetTitle to xml)
                    }
                }
            }
        }
        if (orderedSheets.isEmpty()) {
            worksheetXmlByPath.entries
                .sortedBy { it.key }
                .forEachIndexed { idx, (_, xml) ->
                    orderedSheets.add("Sheet${idx + 1}" to xml)
                }
        }

        val result = mutableListOf<ParsedSpreadsheetSheet>()
        orderedSheets.forEach { (sheetTitle, sheetXml) ->
            val rows = parseSheetXml(sheetXml, sharedStrings)
            val (inferredClass, inferredSection) = inferClassAndSectionFromLabel(sheetTitle)
            buildParsedSheet(
                sheetName = sheetTitle,
                rawRows = rows,
                inferredClass = inferredClass,
                inferredSection = inferredSection
            )?.let { result.add(it) }
        }
        return result
    }

    private fun parseXmlDocument(xml: String): org.w3c.dom.Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isExpandEntityReferences = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        return factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
    }

    private fun parseSharedStrings(xml: String): List<String> {
        val doc = parseXmlDocument(xml)
        val siNodes = doc.getElementsByTagName("si")
        val list = ArrayList<String>(siNodes.length)
        for (i in 0 until siNodes.length) {
            val siElem = siNodes.item(i) as? Element ?: continue
            val tNodes = siElem.getElementsByTagName("t")
            val sb = StringBuilder()
            for (j in 0 until tNodes.length) {
                sb.append(tNodes.item(j).textContent.orEmpty())
            }
            list.add(sb.toString())
        }
        return list
    }

    private fun parseSheetXml(xml: String, sharedStrings: List<String>): List<List<String>> {
        val doc = parseXmlDocument(xml)
        val rowNodes = doc.getElementsByTagName("row")
        val rows = ArrayList<List<String>>(rowNodes.length)

        for (i in 0 until rowNodes.length) {
            val rowElem = rowNodes.item(i) as? Element ?: continue
            val cellNodes = rowElem.getElementsByTagName("c")
            val currentRow = mutableListOf<String>()

            for (j in 0 until cellNodes.length) {
                val cellElem = cellNodes.item(j) as? Element ?: continue
                val cellType = cellElem.getAttribute("t").orEmpty()
                val cellRef = cellElem.getAttribute("r").orEmpty()
                val colIdx = columnIndexFromRef(cellRef)

                val rawText = if (cellType == "inlineStr") {
                    val tNodes = cellElem.getElementsByTagName("t")
                    buildString {
                        for (k in 0 until tNodes.length) {
                            append(tNodes.item(k).textContent.orEmpty())
                        }
                    }
                } else {
                    val vNodes = cellElem.getElementsByTagName("v")
                    if (vNodes.length > 0) {
                        vNodes.item(0).textContent.orEmpty()
                    } else {
                        val tNodes = cellElem.getElementsByTagName("t")
                        buildString {
                            for (k in 0 until tNodes.length) {
                                append(tNodes.item(k).textContent.orEmpty())
                            }
                        }
                    }
                }

                val resolved = if (cellType == "s") {
                    rawText.trim().toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                } else if (cellType == "inlineStr" || cellType == "str") {
                    rawText
                } else {
                    cleanExcelNumericValue(rawText)
                }.trim()

                if (colIdx >= 0) {
                    while (currentRow.size < colIdx) {
                        currentRow.add("")
                    }
                    if (currentRow.size == colIdx) {
                        currentRow.add(resolved)
                    } else {
                        currentRow[colIdx] = resolved
                    }
                } else {
                    currentRow.add(resolved)
                }
            }

            if (currentRow.any { it.isNotBlank() }) {
                rows.add(currentRow.toList())
            }
        }
        return rows
    }

    private fun cleanExcelNumericValue(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        // Handle Excel scientific notation (e.g. 9.87654321E+09) or integer trailing .0
        if (trimmed.contains("E", ignoreCase = true) || trimmed.endsWith(".0")) {
            val bd = runCatching { trimmed.toBigDecimal().stripTrailingZeros() }.getOrNull()
            if (bd != null && bd.scale() <= 0) {
                return bd.toPlainString()
            }
        }
        return trimmed
    }

    private fun cleanNumericId(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.endsWith(".0") && trimmed.dropLast(2).all(Char::isDigit)) {
            trimmed.dropLast(2)
        } else {
            trimmed
        }
    }

    fun isMaskedValue(raw: String): Boolean = raw.contains('*')

    fun isPlaceholderScholarNo(raw: String): Boolean {
        val cleaned = cleanNumericId(raw).trim()
        if (cleaned.isBlank()) return true
        val upper = cleaned.uppercase(Locale.US)
        if (upper in setOf("NIL", "N/A", "NA", "NONE", "-", "--", "NULL")) return true
        val digitsOnly = cleaned.filter { it.isDigit() }
        if (digitsOnly.isNotEmpty() && digitsOnly.all { it == '0' } && cleaned.all { it == '0' || it == '-' || it == '/' }) {
            return true
        }
        return false
    }

    fun cleanScholarNo(raw: String): String {
        val cleaned = cleanNumericId(raw).trim()
        return if (isPlaceholderScholarNo(cleaned)) "" else cleaned
    }

    fun isPlaceholderSamagraId(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return true
        val upper = trimmed.uppercase(Locale.US)
        if (upper in setOf("NIL", "N/A", "NA", "NONE", "-", "--", "NULL")) return true
        val digits = trimmed.filter { it.isDigit() }
        if (digits.isBlank()) return true
        if (digits.all { it == '0' } || digits.all { it == '9' }) return true
        return false
    }

    fun cleanSamagraId(raw: String): String {
        val cleaned = cleanNumericId(raw).trim()
        if (isPlaceholderSamagraId(cleaned)) return ""
        return cleaned.filter { it.isDigit() }
    }

    private fun cleanPhoneOrMasked(raw: String): String {
        val cleaned = cleanNumericId(raw).trim()
        if (cleaned.isBlank()) return ""
        if (cleaned.contains('*')) {
            return cleaned.filter { it.isDigit() || it == '*' || it == '+' }
        }
        return cleanDigits(cleaned, allowPlus = true)
    }

    private fun cleanIdOrMasked(raw: String, maxLen: Int): String {
        val cleaned = cleanNumericId(raw).trim()
        if (cleaned.isBlank()) return ""
        if (cleaned.contains('*')) {
            return cleaned.filter { it.isDigit() || it == '*' }.take(maxLen)
        }
        return cleanDigits(cleaned, allowPlus = false).take(maxLen)
    }

    private fun cleanDigits(raw: String, allowPlus: Boolean): String {
        val cleaned = cleanNumericId(raw)
        return cleaned.filter { it.isDigit() || (allowPlus && it == '+') }
    }

    private fun columnIndexFromRef(ref: String): Int {
        val letters = ref.takeWhile { it.isLetter() }.uppercase()
        if (letters.isEmpty()) return -1
        var col = 0
        for (ch in letters) {
            col = col * 26 + (ch.code - 'A'.code + 1)
        }
        return col - 1
    }

    private fun normalizeHeader(raw: String): String =
        raw.lowercase().replace(Regex("[()\\-_.\\s]+"), " ").trim()

    fun normalizeClass(raw: String, fallback: String = "1"): String {
        val cleaned = cleanNumericId(raw).trim()
            .removePrefix("Class ").removePrefix("class ")
            .removePrefix("कक्षा ").trim()
        val lower = cleaned.lowercase(Locale.US)
        when {
            lower == "lkg" || lower == "l.k.g" || lower == "l.k.g." -> return "LKG"
            lower == "ukg" || lower == "u.k.g" || lower == "u.k.g." -> return "UKG"
            lower == "nursery" || lower == "नर्सरी" -> return "Nursery"
            lower == "kg-1" || lower == "kg1" || lower == "kg 1" -> return "KG-1"
            lower == "kg-2" || lower == "kg2" || lower == "kg 2" -> return "KG-2"
        }
        val exact = SCHOOL_CLASSES.firstOrNull { it.equals(cleaned, ignoreCase = true) }
        if (exact != null) return exact
        val digits = cleaned.filter(Char::isDigit)
        if (digits in SCHOOL_CLASSES) return digits
        return fallback
    }

    private fun parseDateOfBirth(raw: String): String {
        val cleaned = cleanNumericId(raw).trim()
        if (cleaned.isBlank()) return ""
        // Convert Excel serial date numbers (days since 1899-12-30) to DD/MM/YYYY
        val serial = cleaned.toIntOrNull()
        if (serial != null && serial in 15000..65000) {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(1899, Calendar.DECEMBER, 30)
                add(Calendar.DAY_OF_YEAR, serial)
            }
            val dd = cal.get(Calendar.DAY_OF_MONTH)
            val mm = cal.get(Calendar.MONTH) + 1
            val yyyy = cal.get(Calendar.YEAR)
            return String.format(Locale.US, "%02d/%02d/%04d", dd, mm, yyyy)
        }
        return cleaned.take(20)
    }

    private fun parseBloodGroup(raw: String): String =
        raw.trim().uppercase(Locale.US).replace(Regex("\\s+"), "").take(10)

    private fun parseGender(raw: String): StudentGender {
        val u = raw.trim().uppercase(Locale.US)
        if (u.isBlank()) return StudentGender.MALE
        return when {
            u == "F" || u.startsWith("FEM") || u.contains("GIRL") || u == "G" ||
                u.contains("WOMAN") || u.contains("बालिका") || u.contains("महिला") ||
                u.contains("लड़की") || u.contains("लडकी") || u.contains("कन्या") ||
                u.contains("स्त्री") -> StudentGender.FEMALE
            u == "O" || u.startsWith("OTH") || u.contains("TRANS") ||
                u == "TG" || u == "T" || u.contains("अन्य") -> StudentGender.OTHER
            else -> StudentGender.MALE
        }
    }

    private fun parseCategory(raw: String): StudentCategory {
        val u = raw.trim().uppercase(Locale.US)
        if (u.isBlank()) return StudentCategory.GEN
        return when {
            u.contains("OBC") || u.contains("पिछड़ा") || u.contains("पिछडा") -> StudentCategory.OBC
            u.contains("EWS") || u.contains("आर्थिक") -> StudentCategory.EWS
            u == "ST" || u.contains("S.T") || u.contains("TRIBE") ||
                u.contains("जनजाति") || u.contains("अजजा") -> StudentCategory.ST
            u == "SC" || u.contains("S.C") || u.contains("SCHEDULED CASTE") ||
                u.contains("अनुसूचित जाति") || u.contains("अजा") -> StudentCategory.SC
            u.contains("GEN") || u == "UR" || u.contains("UNRESERVED") ||
                u.contains("सामान्य") -> StudentCategory.GEN
            else -> StudentCategory.entries.firstOrNull { u.contains(it.name) } ?: StudentCategory.GEN
        }
    }

    private fun parseTransport(raw: String): TransportMode {
        val u = raw.trim().uppercase(Locale.US)
        return when {
            u.contains("VAN") || u.contains("AUTO") || u.contains("PRIVATE") || u.contains("वैन") -> TransportMode.PRIVATE_VAN
            u.contains("WALK") || u.contains("FOOT") || u.contains("पैदल") -> TransportMode.WALKING
            u.contains("SELF") || u.contains("OWN") || u.contains("PARENT") || u.contains("स्वयं") -> TransportMode.SELF
            u.contains("BUS") || u.contains("बस") -> TransportMode.SCHOOL_BUS
            else -> TransportMode.SCHOOL_BUS
        }
    }

    private fun parseUdiseStatus(raw: String): UdiseStatus {
        val t = raw.trim()
        return when {
            t.contains("अपूर्ण") -> UdiseStatus.PROFILE_INCOMPLETE
            t.contains("पूर्ण") -> UdiseStatus.COMPLETED
            t.contains("इम्पोर्ट") -> UdiseStatus.IMPORTED
            else -> UdiseStatus.safeValueOf(t)
        }
    }

    private fun parseEduPortalStatus(raw: String): EduPortalStatus {
        val t = raw.trim()
        return when {
            t.contains("अनमॅप्ड") || t.contains("अनमैप्ड") -> EduPortalStatus.UNMAPPED
            t.contains("मैप्ड") -> EduPortalStatus.MAPPED
            t.contains("टी.सी") || t.contains("टीसी") -> EduPortalStatus.TC
            else -> EduPortalStatus.safeValueOf(t)
        }
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        var name = "students_import.csv"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { name = it }
            }
        }
        return name
    }
}
