package com.example.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.EduPortalStatus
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
import java.io.InputStream
import java.io.InputStreamReader
import java.io.StringReader
import java.util.zip.ZipInputStream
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
    BLOOD_GROUP("ब्लड ग्रुप", "Blood Group"),
    MOBILE_NUMBER("मोबाइल नंबर", "Mobile Number"),
    ALTERNATE_MOBILE("वैकल्पिक मोबाइल", "Alternate Mobile"),
    EMAIL("ईमेल आईडी", "Email ID"),
    VILLAGE_NAME("गांव / शहर", "Village Name"),
    ADDRESS("पता", "Address"),
    BUS_ROUTE_NO("बस रूट नंबर", "Bus Route No"),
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
            lower.contains("kg-1") || lower.contains("kg1") || lower.contains("lkg") -> "KG-1"
            lower.contains("kg-2") || lower.contains("kg2") || lower.contains("ukg") -> "KG-2"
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
            .map { it.scholarNo.trim().lowercase() }
            .filter { it.isNotBlank() }
            .toSet()
        val existingNameKeys = existingStudents.map { stu ->
            "${stu.name.trim().lowercase()}|${stu.fatherName.trim().lowercase()}|${stu.className.trim().lowercase()}"
        }.toSet()

        val duplicates = mutableSetOf<Int>()
        imported.forEachIndexed { idx, stu ->
            val scholarKey = stu.scholarNo.trim().lowercase()
            val nameKey = "${stu.name.trim().lowercase()}|${stu.fatherName.trim().lowercase()}|${stu.className.trim().lowercase()}"
            if ((scholarKey.isNotBlank() && scholarKey in existingScholars) || nameKey in existingNameKeys) {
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

            students.add(
                Student(
                    scholarNo = cleanNumericId(cell(StudentImportField.SCHOLAR_NO)).take(40),
                    rollNo = cleanNumericId(cell(StudentImportField.ROLL_NO)).take(20),
                    name = name.take(120),
                    fatherName = cell(StudentImportField.FATHER_NAME).take(120),
                    motherName = cell(StudentImportField.MOTHER_NAME).take(120),
                    dateOfBirth = cell(StudentImportField.DATE_OF_BIRTH).take(20),
                    gender = parseGender(cell(StudentImportField.GENDER)).name,
                    category = parseCategory(cell(StudentImportField.CATEGORY)).name,
                    bloodGroup = cell(StudentImportField.BLOOD_GROUP).uppercase().take(10),
                    className = normalizedClass,
                    section = normalizedSection,
                    busRouteNo = cleanNumericId(cell(StudentImportField.BUS_ROUTE_NO)).take(40),
                    transportMode = parseTransport(cell(StudentImportField.TRANSPORT_MODE)).name,
                    previousSchool = cell(StudentImportField.PREVIOUS_SCHOOL).take(200),
                    mobileNumber = cleanDigits(cell(StudentImportField.MOBILE_NUMBER), allowPlus = true).take(20),
                    alternateMobile = cleanDigits(cell(StudentImportField.ALTERNATE_MOBILE), allowPlus = true).take(20),
                    email = cell(StudentImportField.EMAIL).take(150),
                    villageName = cell(StudentImportField.VILLAGE_NAME).take(100),
                    address = cell(StudentImportField.ADDRESS).take(300),
                    aadhaarNumber = cleanDigits(cell(StudentImportField.AADHAAR_NUMBER), allowPlus = false).take(12),
                    penNumber = cleanNumericId(cell(StudentImportField.PEN_NUMBER)).uppercase().take(24),
                    samagraId = cleanDigits(cell(StudentImportField.SAMAGRA_ID), allowPlus = false).take(12),
                    apaarId = cleanDigits(cell(StudentImportField.APAAR_ID), allowPlus = false).take(12),
                    udiseStatus = UdiseStatus.safeValueOf(cell(StudentImportField.UDISE_STATUS)).name,
                    eduPortalStatus = EduPortalStatus.safeValueOf(cell(StudentImportField.EDU_PORTAL_STATUS)).name,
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

    /** Generates a ready-to-fill UTF-8 CSV template covering the school's student model fields. */
    fun generateSampleTemplateCsv(): String {
        val headers = listOf(
            "Roll No", "Student Name", "Class", "Section", "Scholar No",
            "Father Name", "Mother Name", "Mobile Number", "Email",
            "Address", "Village Name", "Bus Route No", "Blood Group",
            "Aadhaar Number", "Samagra ID", "APAAR ID", "PEN Number",
            "Previous School", "UDISE Status", "Education Portal Status"
        )
        val row1 = listOf(
            "1", "आरव शर्मा", "8", "A", "SC-2026-001",
            "राजेश शर्मा", "सुनीता शर्मा", "9876543210", "aarav@example.com",
            "एबी रोड शाजापुर", "शाजापुर", "Route-01", "O+",
            "123456789012", "123456789", "112233445566", "PEN2026001",
            "शासकीय प्राथमिक विद्यालय", "COMPLETED", "MAPPED"
        )
        val row2 = listOf(
            "2", "प्रिया वर्मा", "8", "A", "SC-2026-002",
            "सुरेश वर्मा", "कविता वर्मा", "9988776655", "",
            "गांधी चौक मक्सी", "मक्सी", "Route-02", "B+",
            "987654321098", "987654321", "", "PEN2026002",
            "सांदीपनि प्राथमिक शाला", "PROFILE_INCOMPLETE", "UNMAPPED"
        )
        fun csvLine(cols: List<String>) = cols.joinToString(",") { value ->
            val escaped = value.replace("\"", "\"\"")
            if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n')) "\"$escaped\"" else escaped
        }
        return "\uFEFF" + listOf(csvLine(headers), csvLine(row1), csvLine(row2)).joinToString("\n")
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
        h.contains("scholar") || h.contains("स्कॉलर") || h.contains("admission") ||
            h.contains("enrollment") || h.contains("enrolment") || h.contains("नामांकन") ||
            h == "student id" || h == "reg no" || h == "registration no" -> StudentImportField.SCHOLAR_NO
        h.contains("roll") || h.contains("रोल") -> StudentImportField.ROLL_NO
        h.contains("father") || h.contains("पिता") -> StudentImportField.FATHER_NAME
        h.contains("mother") || h.contains("माता") -> StudentImportField.MOTHER_NAME
        h.contains("village") || h.contains("गांव") || h.contains("गाँव") -> StudentImportField.VILLAGE_NAME
        h.contains("student name") || h == "name" || h.contains("विद्यार्थी का नाम") || h == "नाम" || h == "student" -> StudentImportField.NAME
        h.contains("dob") || h.contains("birth") || h.contains("जन्म") -> StudentImportField.DATE_OF_BIRTH
        h.contains("gender") || h.contains("लिंग") -> StudentImportField.GENDER
        h.contains("category") || h.contains("वर्ग") || h.contains("caste") -> StudentImportField.CATEGORY
        h.contains("blood") || h.contains("ब्लड") -> StudentImportField.BLOOD_GROUP
        h.contains("class") || h.contains("कक्षा") || h == "std" || h == "grade" -> StudentImportField.CLASS_NAME
        h.contains("section") || h.contains("सेक्शन") || h == "sec" -> StudentImportField.SECTION
        h.contains("bus") || h.contains("बस") || h.contains("route") -> StudentImportField.BUS_ROUTE_NO
        h.contains("transport") || h.contains("परिवहन") -> StudentImportField.TRANSPORT_MODE
        h.contains("previous") || h.contains("प्रीवियस") || h.contains("पूर्व विद्यालय") -> StudentImportField.PREVIOUS_SCHOOL
        h.contains("alt") || h.contains("emergency") || h.contains("वैकल्पिक") -> StudentImportField.ALTERNATE_MOBILE
        h.contains("mobile") || h.contains("phone") || h.contains("contact") || h.contains("मोबाइल") -> StudentImportField.MOBILE_NUMBER
        h.contains("email") || h.contains("ईमेल") -> StudentImportField.EMAIL
        h.contains("address") || h.contains("पता") -> StudentImportField.ADDRESS
        h.contains("aadhaar") || h.contains("aadhar") || h.contains("आधार") -> StudentImportField.AADHAAR_NUMBER
        h.contains("pen") || h.contains("पेन") -> StudentImportField.PEN_NUMBER
        h.contains("samagra") || h.contains("समग्र") || h.contains("sssm") -> StudentImportField.SAMAGRA_ID
        h.contains("apaar") || h.contains("apar") || h.contains("अपार") || h.contains("ahaar") -> StudentImportField.APAAR_ID
        h.contains("udise") || h.contains("यूडाइस") -> StudentImportField.UDISE_STATUS
        h.contains("portal") || h.contains("3 0") || h.contains("पोर्टल") -> StudentImportField.EDU_PORTAL_STATUS
        h.contains("parent") && h.contains("photo") -> StudentImportField.PARENTS_PHOTO_URL
        h.contains("photo") && h.contains("url") -> StudentImportField.STUDENT_PHOTO_URL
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

    private fun normalizeClass(raw: String, fallback: String = "1"): String {
        val cleaned = cleanNumericId(raw).trim()
            .removePrefix("Class ").removePrefix("class ")
            .removePrefix("कक्षा ").trim()
        val exact = SCHOOL_CLASSES.firstOrNull { it.equals(cleaned, ignoreCase = true) }
        if (exact != null) return exact
        val digits = cleaned.filter(Char::isDigit)
        if (digits in SCHOOL_CLASSES) return digits
        return fallback
    }

    private fun parseGender(raw: String): StudentGender {
        val u = raw.trim().uppercase()
        return when {
            u.startsWith("F") || u.contains("GIRL") || u.contains("बालिका") -> StudentGender.FEMALE
            u.startsWith("O") || u.contains("अन्य") -> StudentGender.OTHER
            else -> StudentGender.MALE
        }
    }

    private fun parseCategory(raw: String): StudentCategory {
        val u = raw.trim().uppercase()
        return StudentCategory.entries.firstOrNull { u.contains(it.name) } ?: StudentCategory.GEN
    }

    private fun parseTransport(raw: String): TransportMode {
        val u = raw.trim().uppercase()
        return when {
            u.contains("BUS") || u.contains("बस") -> TransportMode.SCHOOL_BUS
            u.contains("VAN") || u.contains("वैन") -> TransportMode.PRIVATE_VAN
            u.contains("WALK") || u.contains("पैदल") -> TransportMode.WALKING
            u.contains("SELF") || u.contains("स्वयं") -> TransportMode.SELF
            else -> TransportMode.SCHOOL_BUS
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
