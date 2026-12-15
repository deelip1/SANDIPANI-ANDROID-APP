package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.model.StaffCategory
import com.example.data.model.StaffEmploymentType
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.StaffServiceStatus
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.example.data.model.todayDdMmYyyyIst
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Locale

enum class StaffRecordColumnField(
    val hindiLabel: String,
    val englishLabel: String,
    val isRequired: Boolean = false
) {
    FULL_NAME("स्टाफ / शिक्षक का नाम", "Full Name", isRequired = true),
    EMPLOYEE_CODE("एम्प्लॉयी कोड", "Employee Code"),
    FATHER_OR_SPOUSE_NAME("पिता / पति का नाम", "Father / Spouse Name"),
    GENDER("लिंग", "Gender"),
    DATE_OF_BIRTH("जन्म तिथि", "Date of Birth"),
    BLOOD_GROUP("ब्लड ग्रुप", "Blood Group"),
    SOCIAL_CATEGORY("वर्ग", "Category"),
    STAFF_CATEGORY("स्टाफ श्रेणी", "Staff Category"),
    ROLE("भूमिका", "Role"),
    DESIGNATION("पदनाम", "Designation"),
    DEPARTMENT("विभाग / विंग", "Department"),
    QUALIFICATION("शैक्षणिक योग्यता", "Qualification"),
    EXPERIENCE_YEARS("अनुभव (वर्ष)", "Experience (Years)"),
    EMPLOYMENT_TYPE("सेवा प्रकार", "Employment Type"),
    JOINING_DATE("कार्यग्रहण तिथि", "Joining Date"),
    STATUS("सेवा स्थिति", "Status"),
    IS_CLASS_TEACHER("कक्षा शिक्षक (हाँ/नहीं)", "Is Class Teacher"),
    ASSIGNED_CLASS("आवंटित कक्षा", "Assigned Class"),
    ASSIGNED_SECTION("सेक्शन", "Section"),
    ASSIGNED_SUBJECTS("पढ़ाए जाने वाले विषय", "Assigned Subjects"),
    BUS_ROUTE_NO("बस रूट नं.", "Bus Route No"),
    MOBILE_NUMBER("मोबाइल नंबर", "Mobile Number"),
    ALTERNATE_MOBILE("वैकल्पिक मोबाइल", "Alternate Mobile"),
    EMAIL("ईमेल आईडी", "Email ID"),
    ADDRESS("पता", "Address"),
    TEACHER_PORTAL_CODE("शिक्षा पोर्टल / यूनिक कोड", "Teacher Portal Code"),
    AADHAAR_LAST4("आधार अंतिम 4 अंक", "Aadhaar Last 4"),
    SAMAGRA_ID("समग्र आईडी", "Samagra ID"),
    REMARKS("टिप्पणी", "Remarks");

    val displayLabel: String
        get() = "$hindiLabel ($englishLabel)"
}

data class StaffRecordRawSheet(
    val fileName: String,
    val isExcel: Boolean,
    val headers: List<String>,
    val dataRows: List<List<String>>,
    val autoMapping: Map<Int, StaffRecordColumnField>
)

data class ParsedStaffRecordRow(
    val rowIndex: Int,
    val record: StaffRecord,
    val isDuplicate: Boolean = false,
    val duplicateReason: String = ""
)

data class StaffRecordImportPreview(
    val rows: List<ParsedStaffRecordRow>,
    val skippedRowsCount: Int,
    val warnings: List<String>
)

/**
 * Spreadsheet (.xlsx / .csv) & Excel/CSV Paste importer plus CSV template & live directory exporter
 * for the `/staff_records` Staff & Teacher Master Directory.
 */
object StaffRecordImportHelper {

    fun readSpreadsheetFromUri(context: Context, uri: Uri): Result<StaffRecordRawSheet> = runCatching {
        val raw = StudentImportHelper.readSpreadsheetFromUri(context, uri).getOrThrow()
        val combinedRows = if (raw.sheets.size > 1) {
            raw.sheets.flatMap { it.dataRows }
        } else {
            raw.dataRows
        }
        StaffRecordRawSheet(
            fileName = raw.fileName,
            isExcel = raw.isExcel,
            headers = raw.headers,
            dataRows = combinedRows,
            autoMapping = autoMapHeaders(raw.headers)
        )
    }

    fun parsePastedText(rawText: String): Result<StaffRecordRawSheet> = runCatching {
        val trimmed = rawText.trim()
        require(trimmed.isNotBlank()) { "कृपया Excel या CSV से स्टाफ तालिका पेस्ट करें।" }
        val lines = trimmed.lines().filter { it.isNotBlank() }
        val usesTab = lines.first().contains('\t')
        val rows = if (!usesTab) {
            StudentImportHelper.readSpreadsheetFromStream(
                fileName = "pasted_staff_directory.csv",
                isExcel = false,
                inputStream = ByteArrayInputStream(trimmed.toByteArray(Charsets.UTF_8))
            ).getOrThrow().let { listOf(it.headers) + it.dataRows }
        } else {
            lines.map { line -> line.split('\t').map { it.trim() } }
        }
        require(rows.size >= 2) { "हेडर के नीचे कम से कम 1 स्टाफ पंक्ति आवश्यक है।" }
        val headers = rows.first().mapIndexed { idx, h -> h.ifBlank { "Column ${idx + 1}" } }
        val dataRows = rows.drop(1).filter { row -> row.any { it.isNotBlank() } }
        StaffRecordRawSheet(
            fileName = "Pasted_Staff_Directory.csv",
            isExcel = false,
            headers = headers,
            dataRows = dataRows,
            autoMapping = autoMapHeaders(headers)
        )
    }

    fun autoMapHeaders(headers: List<String>): Map<Int, StaffRecordColumnField> {
        val mapping = mutableMapOf<Int, StaffRecordColumnField>()
        val usedFields = mutableSetOf<StaffRecordColumnField>()

        headers.forEachIndexed { idx, rawHeader ->
            val h = rawHeader.trim().lowercase(Locale.ROOT)
                .replace("_", " ")
                .replace("-", " ")
                .replace(".", " ")
                .replace(Regex("\\s+"), " ")
            val matched: StaffRecordColumnField? = when {
                h.contains("father") || h.contains("spouse") || h.contains("husband") || h.contains("पिता") || h.contains("पति") ->
                    StaffRecordColumnField.FATHER_OR_SPOUSE_NAME
                h.contains("emp") && (h.contains("code") || h.contains("id") || h.contains("no")) ||
                    h == "code" || h == "staff id" || h == "employee" || h.contains("एम्प्लॉयी") || h.contains("कर्मचारी कोड") ->
                    StaffRecordColumnField.EMPLOYEE_CODE
                h.contains("portal") || h.contains("unique") || h.contains("e shiksha") || h.contains("पोर्टल") ->
                    StaffRecordColumnField.TEACHER_PORTAL_CODE
                h.contains("alternate") || h.contains("alt ") || h.contains("secondary phone") || h.contains("वैकल्पिक") ->
                    StaffRecordColumnField.ALTERNATE_MOBILE
                h.contains("mobile") || h.contains("phone") || h.contains("contact") || h.contains("मोबाइल") || h.contains("संपर्क") ->
                    StaffRecordColumnField.MOBILE_NUMBER
                h.contains("email") || h.contains("mail") || h.contains("ईमेल") ->
                    StaffRecordColumnField.EMAIL
                h.contains("subject") || h.contains("विषय") ->
                    StaffRecordColumnField.ASSIGNED_SUBJECTS
                h.contains("class teacher") || h.contains("कक्षा शिक्षक") ->
                    StaffRecordColumnField.IS_CLASS_TEACHER
                h.contains("section") || h.contains("सेक्शन") || h == "sec" ->
                    StaffRecordColumnField.ASSIGNED_SECTION
                h.contains("class") || h.contains("grade") || h.contains("कक्षा") ->
                    StaffRecordColumnField.ASSIGNED_CLASS
                h.contains("bus") || h.contains("route") || h.contains("बस") || h.contains("रूट") ->
                    StaffRecordColumnField.BUS_ROUTE_NO
                h.contains("staff cat") || h.contains("category type") || h.contains("स्टाफ श्रेणी") || h.contains("cadre") ->
                    StaffRecordColumnField.STAFF_CATEGORY
                h.contains("social") || h == "category" || h == "caste" || h.contains("वर्ग") ->
                    StaffRecordColumnField.SOCIAL_CATEGORY
                h.contains("role") || h.contains("भूमिका") ->
                    StaffRecordColumnField.ROLE
                h.contains("desig") || h.contains("post") || h.contains("पद") ->
                    StaffRecordColumnField.DESIGNATION
                h.contains("dept") || h.contains("department") || h.contains("wing") || h.contains("विभाग") ->
                    StaffRecordColumnField.DEPARTMENT
                h.contains("qual") || h.contains("degree") || h.contains("education") || h.contains("योग्यता") ->
                    StaffRecordColumnField.QUALIFICATION
                h.contains("exp") || h.contains("अनुभव") ->
                    StaffRecordColumnField.EXPERIENCE_YEARS
                h.contains("employ") || h.contains("job type") || h.contains("regular") || h.contains("guest") || h.contains("सेवा प्रकार") ->
                    StaffRecordColumnField.EMPLOYMENT_TYPE
                h.contains("join") || h.contains("doj") || h.contains("कार्यग्रहण") ->
                    StaffRecordColumnField.JOINING_DATE
                h.contains("dob") || h.contains("birth") || h.contains("जन्म") ->
                    StaffRecordColumnField.DATE_OF_BIRTH
                h.contains("blood") || h.contains("ब्लड") ->
                    StaffRecordColumnField.BLOOD_GROUP
                h.contains("gender") || h == "sex" || h.contains("लिंग") ->
                    StaffRecordColumnField.GENDER
                h.contains("status") || h.contains("स्थिति") ->
                    StaffRecordColumnField.STATUS
                h.contains("aadhaar") || h.contains("aadhar") || h.contains("आधार") ->
                    StaffRecordColumnField.AADHAAR_LAST4
                h.contains("samagra") || h.contains("समग्र") ->
                    StaffRecordColumnField.SAMAGRA_ID
                h.contains("address") || h.contains("पता") ->
                    StaffRecordColumnField.ADDRESS
                h.contains("remark") || h.contains("note") || h.contains("टिप्पणी") ->
                    StaffRecordColumnField.REMARKS
                h.contains("name") || h.contains("teacher") || h.contains("staff") || h.contains("नाम") || h.contains("शिक्षक") ->
                    StaffRecordColumnField.FULL_NAME
                else -> null
            }

            if (matched != null && matched !in usedFields) {
                mapping[idx] = matched
                usedFields.add(matched)
            }
        }
        return mapping
    }

    fun buildPreview(
        rawSheet: StaffRecordRawSheet,
        mapping: Map<Int, StaffRecordColumnField>,
        existingRecords: List<StaffRecord>,
        defaultCategory: StaffCategory = StaffCategory.TEACHING
    ): StaffRecordImportPreview {
        val warnings = mutableListOf<String>()
        if (StaffRecordColumnField.FULL_NAME !in mapping.values) {
            warnings.add("कृपया 'स्टाफ / शिक्षक का नाम (Full Name)' कॉलम मैप करें।")
            return StaffRecordImportPreview(emptyList(), rawSheet.dataRows.size, warnings)
        }

        val existingCodes = existingRecords.map { it.employeeCode.trim().uppercase() }.filter { it.isNotBlank() }.toSet()
        val existingEmails = existingRecords.map { it.email.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
        val existingMobiles = existingRecords.map { it.mobileNumber.filter { c -> c.isDigit() }.takeLast(10) }
            .filter { it.length == 10 }
            .toSet()

        val batchCodes = mutableSetOf<String>()
        val batchEmails = mutableSetOf<String>()
        val batchMobiles = mutableSetOf<String>()
        var autoSeq = (existingRecords.size + 1001).coerceAtLeast(1001)

        val parsed = mutableListOf<ParsedStaffRecordRow>()
        var skipped = 0

        rawSheet.dataRows.forEachIndexed { rowIdx, row ->
            fun cell(field: StaffRecordColumnField): String {
                val colIdx = mapping.entries.firstOrNull { it.value == field }?.key ?: return ""
                return row.getOrNull(colIdx)?.trim().orEmpty()
            }

            val fullName = cell(StaffRecordColumnField.FULL_NAME)
            if (fullName.isBlank()) {
                skipped++
                return@forEachIndexed
            }

            val roleRaw = cell(StaffRecordColumnField.ROLE)
            val desigRaw = cell(StaffRecordColumnField.DESIGNATION)
            val role = parseRole(roleRaw, desigRaw, defaultCategory)
            val category = parseStaffCategory(cell(StaffRecordColumnField.STAFF_CATEGORY), role, defaultCategory)
            val designation = desigRaw.ifBlank { role.hindiLabel }.take(100)

            var empCode = cell(StaffRecordColumnField.EMPLOYEE_CODE).uppercase()
                .replace(Regex("[^A-Z0-9_\\-]"), "")
                .take(40)
            if (empCode.length < 2) {
                val prefix = prefixForCategory(category)
                do {
                    empCode = "$prefix-$autoSeq"
                    autoSeq++
                } while (empCode in existingCodes || empCode in batchCodes)
            }

            val gender = parseGender(cell(StaffRecordColumnField.GENDER))
            val socialCat = parseSocialCategory(cell(StaffRecordColumnField.SOCIAL_CATEGORY))
            val empType = parseEmploymentType(cell(StaffRecordColumnField.EMPLOYMENT_TYPE))
            val serviceStatus = parseServiceStatus(cell(StaffRecordColumnField.STATUS))
            val expYears = cell(StaffRecordColumnField.EXPERIENCE_YEARS)
                .filter { it.isDigit() }
                .toIntOrNull()
                ?.coerceIn(0, 60) ?: 0

            val assignedClass = normalizeClass(cell(StaffRecordColumnField.ASSIGNED_CLASS))
            val assignedSection = cell(StaffRecordColumnField.ASSIGNED_SECTION)
                .uppercase()
                .replace("SECTION", "")
                .trim()
                .take(12)
            val isClassTeacherRaw = cell(StaffRecordColumnField.IS_CLASS_TEACHER)
            val isClassTeacher = parseBooleanFlag(isClassTeacherRaw) ||
                (isClassTeacherRaw.isBlank() && role == StaffRole.TEACHER && assignedClass.isNotBlank())

            val subjects = parseSubjectsList(cell(StaffRecordColumnField.ASSIGNED_SUBJECTS))
            val mobile = cell(StaffRecordColumnField.MOBILE_NUMBER).filter { it.isDigit() || it == '+' }.take(24)
            val altMobile = cell(StaffRecordColumnField.ALTERNATE_MOBILE).filter { it.isDigit() || it == '+' }.take(24)
            val email = cell(StaffRecordColumnField.EMAIL).lowercase().take(160)
            val mobileLast10 = mobile.filter { it.isDigit() }.takeLast(10)

            val dupReason = when {
                empCode in existingCodes -> "पहले से मौजूद एम्प्लॉयी कोड ($empCode)"
                empCode in batchCodes -> "शीट में डुप्लिकेट कोड ($empCode)"
                email.isNotBlank() && email in existingEmails -> "पहले से मौजूद ईमेल ($email)"
                email.isNotBlank() && email in batchEmails -> "शीट में डुप्लिकेट ईमेल ($email)"
                mobileLast10.length == 10 && mobileLast10 in existingMobiles -> "पहले से मौजूद मोबाइल ($mobileLast10)"
                mobileLast10.length == 10 && mobileLast10 in batchMobiles -> "शीट में डुप्लिकेट मोबाइल ($mobileLast10)"
                else -> ""
            }
            val isDup = dupReason.isNotBlank()
            if (!isDup) {
                batchCodes.add(empCode)
                if (email.isNotBlank()) batchEmails.add(email)
                if (mobileLast10.length == 10) batchMobiles.add(mobileLast10)
            }

            val record = StaffRecord(
                employeeCode = empCode,
                fullName = fullName.take(140),
                fatherOrSpouseName = cell(StaffRecordColumnField.FATHER_OR_SPOUSE_NAME).take(140),
                gender = gender.name,
                dateOfBirth = cell(StaffRecordColumnField.DATE_OF_BIRTH).take(24),
                bloodGroup = cell(StaffRecordColumnField.BLOOD_GROUP).uppercase().take(10),
                socialCategory = socialCat.name,
                staffCategory = category.name,
                role = role.name,
                designation = designation,
                department = cell(StaffRecordColumnField.DEPARTMENT).take(80),
                qualification = cell(StaffRecordColumnField.QUALIFICATION).take(140),
                experienceYears = expYears,
                employmentType = empType.name,
                joiningDate = cell(StaffRecordColumnField.JOINING_DATE).take(24),
                status = serviceStatus.name,
                isClassTeacher = isClassTeacher,
                assignedClass = assignedClass,
                assignedSection = assignedSection,
                assignedSubjects = subjects,
                busRouteNo = cell(StaffRecordColumnField.BUS_ROUTE_NO).uppercase().take(40),
                mobileNumber = mobile,
                alternateMobile = altMobile,
                email = email,
                address = cell(StaffRecordColumnField.ADDRESS).take(300),
                teacherPortalCode = cell(StaffRecordColumnField.TEACHER_PORTAL_CODE).take(40),
                aadhaarLast4 = cell(StaffRecordColumnField.AADHAAR_LAST4).filter { it.isDigit() }.takeLast(4),
                samagraId = cell(StaffRecordColumnField.SAMAGRA_ID).take(20),
                remarks = cell(StaffRecordColumnField.REMARKS).take(400)
            )
            parsed.add(
                ParsedStaffRecordRow(
                    rowIndex = rowIdx + 2,
                    record = record,
                    isDuplicate = isDup,
                    duplicateReason = dupReason
                )
            )
        }

        val dupCount = parsed.count { it.isDuplicate }
        if (dupCount > 0) {
            warnings.add("$dupCount डुप्लिकेट स्टाफ प्रविष्टियाँ मिलीं — वे स्वचालित रूप से छोड़ दी जाएँगी।")
        }
        return StaffRecordImportPreview(
            rows = parsed,
            skippedRowsCount = skipped,
            warnings = warnings
        )
    }

    fun generateNextEmployeeCode(
        category: StaffCategory,
        existingRecords: List<StaffRecord>
    ): String {
        val prefix = prefixForCategory(category)
        val existingCodes = existingRecords.map { it.employeeCode.trim().uppercase() }.toSet()
        var seq = (existingRecords.size + 1001).coerceAtLeast(1001)
        while ("$prefix-$seq" in existingCodes) {
            seq++
        }
        return "$prefix-$seq"
    }

    fun buildStaffRecordTemplateCsv(): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine(
            "Employee Code,Full Name,Father/Spouse Name,Gender,DOB,Blood Group,Social Category,Staff Category,Role,Designation,Department,Qualification,Experience Years,Employment Type,Joining Date,Status,Is Class Teacher,Assigned Class,Section,Assigned Subjects,Bus Route No,Mobile Number,Alternate Mobile,Email,Address,Teacher Portal Code,Aadhaar Last 4,Samagra ID,Remarks"
        )
        sb.appendLine(
            "TCH-1001,सुनीता वर्मा,श्री राजेश वर्मा,FEMALE,14-05-1989,B+,OBC,TEACHING,TEACHER,माध्यमिक शिक्षक,Middle Wing (Classes 6–8),M.Sc. B.Ed.,8,REGULAR,01-07-2018,ACTIVE,YES,6,A,\"Mathematics, Science\",,9826012345,,sunita@school.edu,\"एबी रोड, शाजापुर\",MP-TCH-4412,4321,123456789,कक्षा शिक्षक 6-A"
        )
        sb.appendLine(
            "TCH-1002,राजेश पाटीदार,श्री मोहनलाल पाटीदार,MALE,22-08-1986,O+,OBC,TEACHING,TEACHER,प्राथमिक शिक्षक,Primary Wing (Classes 1–5),B.A. D.El.Ed.,11,REGULAR,15-07-2015,ACTIVE,YES,4,A,\"Hindi, Environmental Studies (EVS)\",,9826054321,,rajesh@school.edu,\"मक्सी रोड, शाजापुर\",MP-TCH-4418,7890,987654321,दक्षता प्रभारी"
        )
        sb.appendLine(
            "ADM-2001,अमित जोशी,श्री सुरेश जोशी,MALE,10-03-1993,A+,GEN,ADMINISTRATION,COMPUTER_OPERATOR,कंप्यूटर ऑपरेटर,Administration & Office,BCA PGDCA,5,CONTRACT,01-04-2021,ACTIVE,NO,,,, ,9826099887,,amit.office@school.edu,\"शाजापुर\",,1122,,पोर्टल एवं डेटा एंट्री"
        )
        sb.appendLine(
            "TRN-3001,रमेश मालवीय,श्री बाबूलाल मालवीय,MALE,05-11-1982,AB+,SC,TRANSPORT,DRIVER,स्कूल बस चालक,Transport & Bus Fleet,12th Heavy License,12,REGULAR,10-07-2014,ACTIVE,NO,,,,R-01,9826077665,,,\"लालघाटी, शाजापुर\",,5566,,रूट 01 बस चालक"
        )
        return sb.toString()
    }

    fun exportStaffTemplateCsv(context: Context): Result<ExportedArtifact> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "Sandipani_Staff_Directory_Template.csv")
        file.writeText(buildStaffRecordTemplateCsv(), Charsets.UTF_8)
        ExportedArtifact(
            file = file,
            mimeType = "text/csv",
            displayName = file.name
        )
    }

    fun exportStaffDirectoryCsv(
        context: Context,
        records: List<StaffRecord>
    ): Result<ExportedArtifact> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = todayDdMmYyyyIst().replace("-", "")
        val file = File(dir, "Sandipani_Staff_Directory_$stamp.csv")
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine(
            "Employee Code,Full Name,Father/Spouse Name,Gender,DOB,Blood Group,Social Category,Staff Category,Role,Designation,Department,Qualification,Experience Years,Employment Type,Joining Date,Status,Is Class Teacher,Assigned Class,Section,Assigned Subjects,Bus Route No,Mobile Number,Alternate Mobile,Email,Address,Teacher Portal Code,Aadhaar Last 4,Samagra ID,Remarks"
        )
        records.forEach { r ->
            sb.appendLine(
                listOf(
                    r.employeeCode,
                    r.fullName,
                    r.fatherOrSpouseName,
                    r.gender,
                    r.dateOfBirth,
                    r.bloodGroup,
                    r.socialCategory,
                    r.staffCategory,
                    r.role,
                    r.designation,
                    r.department,
                    r.qualification,
                    r.experienceYears.toString(),
                    r.employmentType,
                    r.joiningDate,
                    r.status,
                    if (r.isClassTeacher) "YES" else "NO",
                    r.assignedClass,
                    r.assignedSection,
                    r.assignedSubjects.joinToString("; "),
                    r.busRouteNo,
                    r.mobileNumber,
                    r.alternateMobile,
                    r.email,
                    r.address,
                    r.teacherPortalCode,
                    r.aadhaarLast4,
                    r.samagraId,
                    r.remarks
                ).joinToString(",") { csvEscape(it) }
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        ExportedArtifact(
            file = file,
            mimeType = "text/csv",
            displayName = file.name
        )
    }

    fun parseSubjectsList(raw: String): List<String> =
        raw.split(",", ";", "|", "/")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(20)

    fun parseRole(rawRole: String, rawDesig: String, fallbackCategory: StaffCategory): StaffRole {
        val combined = "${rawRole.trim()} ${rawDesig.trim()}".lowercase(Locale.ROOT)
        return when {
            combined.contains("super admin") || combined.contains("super_admin") -> StaffRole.SUPER_ADMIN
            combined.contains("vice principal") || combined.contains("उप प्राचार्य") -> StaffRole.VICE_PRINCIPAL
            combined.contains("principal") || combined.contains("प्राचार्य") -> StaffRole.PRINCIPAL
            combined.contains("admin") || combined.contains("एडमिन") -> StaffRole.ADMIN
            combined.contains("computer") || combined.contains("operator") || combined.contains("ऑपरेटर") -> StaffRole.COMPUTER_OPERATOR
            combined.contains("bus staff") || combined.contains("bus_staff") || combined.contains("बस स्टाफ") -> StaffRole.BUS_STAFF
            combined.contains("bus incharge") || combined.contains("बस प्रभारी") -> StaffRole.BUS_INCHARGE
            combined.contains("driver") || combined.contains("चालक") -> StaffRole.DRIVER
            combined.contains("conductor") || combined.contains("कंडक्टर") || combined.contains("परिचालक") -> StaffRole.CONDUCTOR
            combined.contains("teacher") || combined.contains("faculty") || combined.contains("शिक्षक") || combined.contains("अध्यापक") || combined.contains("अतिथि") -> StaffRole.TEACHER
            combined.contains("peon") || combined.contains("clerk") || combined.contains("guard") || combined.contains("helper") || combined.contains("staff") || combined.contains("सहायक") || combined.contains("चपरासी") || combined.contains("लिपिक") -> StaffRole.STAFF
            else -> when (fallbackCategory) {
                StaffCategory.TEACHING -> StaffRole.TEACHER
                StaffCategory.ADMINISTRATION -> StaffRole.COMPUTER_OPERATOR
                StaffCategory.TRANSPORT -> StaffRole.DRIVER
                StaffCategory.SUPPORT_STAFF -> StaffRole.STAFF
            }
        }
    }

    fun parseStaffCategory(rawCat: String, role: StaffRole, fallback: StaffCategory): StaffCategory {
        val v = rawCat.trim().lowercase(Locale.ROOT)
        return when {
            v.contains("teach") || v.contains("faculty") || v.contains("शिक्षण") -> StaffCategory.TEACHING
            v.contains("admin") || v.contains("office") || v.contains("प्रशासन") -> StaffCategory.ADMINISTRATION
            v.contains("trans") || v.contains("bus") || v.contains("परिवहन") -> StaffCategory.TRANSPORT
            v.contains("support") || v.contains("non") || v.contains("सहायक") -> StaffCategory.SUPPORT_STAFF
            else -> when (role) {
                StaffRole.CLASS_TEACHER, StaffRole.TEACHER -> StaffCategory.TEACHING
                StaffRole.PRINCIPAL, StaffRole.VICE_PRINCIPAL, StaffRole.WING_INCHARGE, StaffRole.ADMIN, StaffRole.SUPER_ADMIN, StaffRole.COMPUTER_OPERATOR, StaffRole.REPORT_VIEWER -> StaffCategory.ADMINISTRATION
                StaffRole.BUS_STAFF, StaffRole.BUS_INCHARGE, StaffRole.DRIVER, StaffRole.CONDUCTOR -> StaffCategory.TRANSPORT
                else -> fallback
            }
        }
    }

    private fun parseGender(raw: String): StudentGender {
        val v = raw.trim().lowercase(Locale.ROOT)
        return when {
            v.startsWith("f") || v.contains("female") || v.contains("महिला") || v.contains("स्त्री") -> StudentGender.FEMALE
            v.startsWith("o") || v.contains("other") || v.contains("अन्य") -> StudentGender.OTHER
            else -> StudentGender.MALE
        }
    }

    private fun parseSocialCategory(raw: String): StudentCategory {
        val v = raw.trim().uppercase(Locale.ROOT)
        return when {
            v.contains("OBC") || v.contains("अन्य पिछड़ा") -> StudentCategory.OBC
            v.contains("SC") || v.contains("अनुसूचित जाति") -> StudentCategory.SC
            v.contains("ST") || v.contains("जनजाति") -> StudentCategory.ST
            v.contains("EWS") -> StudentCategory.EWS
            else -> StudentCategory.GEN
        }
    }

    private fun parseEmploymentType(raw: String): StaffEmploymentType {
        val v = raw.trim().lowercase(Locale.ROOT)
        return when {
            v.contains("guest") || v.contains("अतिथि") -> StaffEmploymentType.GUEST_FACULTY
            v.contains("contract") || v.contains("संविदा") -> StaffEmploymentType.CONTRACT
            v.contains("part") || v.contains("अंशकालिक") -> StaffEmploymentType.PART_TIME
            else -> StaffEmploymentType.REGULAR
        }
    }

    private fun parseServiceStatus(raw: String): StaffServiceStatus {
        val v = raw.trim().lowercase(Locale.ROOT)
        return when {
            v.contains("leave") || v.contains("अवकाश") -> StaffServiceStatus.ON_LEAVE
            v.contains("transfer") || v.contains("स्थानांतर") -> StaffServiceStatus.TRANSFERRED
            v.contains("resign") || v.contains("त्याग") -> StaffServiceStatus.RESIGNED
            v.contains("retire") || v.contains("सेवानिवृत्त") -> StaffServiceStatus.RETIRED
            else -> StaffServiceStatus.ACTIVE
        }
    }

    private fun parseBooleanFlag(raw: String): Boolean {
        val v = raw.trim().lowercase(Locale.ROOT)
        return v in setOf("yes", "y", "true", "1", "हाँ", "हां", "class teacher")
    }

    private fun normalizeClass(raw: String): String {
        val clean = raw.trim()
            .replace("Class", "", ignoreCase = true)
            .replace("कक्षा", "")
            .replace("-", "")
            .trim()
        return clean.take(24)
    }

    private fun prefixForCategory(category: StaffCategory): String = when (category) {
        StaffCategory.TEACHING -> "TCH"
        StaffCategory.ADMINISTRATION -> "ADM"
        StaffCategory.TRANSPORT -> "TRN"
        StaffCategory.SUPPORT_STAFF -> "STF"
    }

    private fun csvEscape(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuote) "\"${value.replace("\"", "\"\"")}\"" else value
    }
}
